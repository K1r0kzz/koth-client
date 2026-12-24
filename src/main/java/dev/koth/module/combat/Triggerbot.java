package dev.koth.module.combat;

import dev.koth.combat.Inv;
import dev.koth.combat.Port;
import dev.koth.combat.PortModule;
import dev.koth.combat.Targets;
import dev.koth.combat.Timer;
import dev.koth.module.spear.ExtendedReach;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/** Pvp Triggerbot (shown as Trigger Bot): attacks what is under your crosshair at the right cooldown. */
public final class Triggerbot extends PortModule {
    private final Range delay = range("Delay"), cooldown = range("Cooldown"), customCooldown = range("Custom Cooldown");
    private final Timer delayTimer = new Timer(), customTimer = new Timer();
    private int stickyId = -1, missedId = -1, debugId = -1;
    private boolean missed, missedSpear;
    private long lastTick, debugTime;
    private double tps = 20.0;

    public Triggerbot() { super("Trigger Bot"); }

    @Override public void onDisable() { stickyId = -1; clearMiss(); }
    @Override public void onJoin() { stickyId = -1; clearMiss(); }
    @Override public boolean onPacketIn(Packet<?> packet) { if (packet instanceof PlayerRespawnS2CPacket) { stickyId = -1; clearMiss(); } return false; }
    /** Player age at the last click or hit that went out, whoever sent it. */
    private int clickedAge = -1;
    @Override public boolean onPacketOut(Packet<?> packet) {
        if (mc.player != null && (packet instanceof PlayerInteractBlockC2SPacket || packet instanceof PlayerInteractItemC2SPacket
            || packet instanceof PlayerInteractEntityC2SPacket)) clickedAge = mc.player.age;
        return false;
    }

    /**
     * Crystal Aura or Anchor Aura is at work. A hit in the tick of one of their clicks is out of order (Grim MultiActionsF,
     * PacketOrderI and J), and a hit at the wrong moment spoils theirs.
     */
    private boolean leaveToAuras(Entity target) {
        if (dev.koth.combatengine.client.modules.impl.combat.AutoAnchor.wantsHands()) return true;
        LivingEntity theirs = CrystalAura.currentTarget();
        return theirs != null && (clickedAge == mc.player.age || dev.koth.combat.TotemFirst.needsHands()) || CrystalAura.takesHit(target);
    }

    private void clearMiss() { missedId = -1; missed = false; missedSpear = false; }

    private double tpsSynced(float value) {
        double clamped = MathHelper.clamp(tps, 10.0, 20.0);
        return value + (1.0F - value) * ((20.0 - clamped) / 10.0);
    }

    @Override public void onTick() {
        long now = System.nanoTime();
        if (lastTick != 0 && now - lastTick > 0) tps = Math.min(20.0, 1.0 / ((now - lastTick) / 1.0E9));
        lastTick = now;
        if (stickyId != -1) {
            Entity sticky = mc.world.getEntityById(stickyId);
            if (sticky == null || !sticky.isAlive() || mc.player.distanceTo(sticky) > num("Sticky Range")) stickyId = -1;
        }
        if (mc.crosshairTarget == null) { clearMiss(); return; }
        if (bool("Pause In Screen") && mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem() || Inv.blocking()) return;
        if (bool("Require Left Click") && GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), 0) != GLFW.GLFW_PRESS) { clearMiss(); return; }
        Entity spearTarget = null;
        if (missed) {
            if (missedSpear) {
                spearTarget = ExtendedReach.target();
                if (spearTarget == null || spearTarget.getId() != missedId) { clearMiss(); spearTarget = null; }
            } else if (!(mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity().getId() == missedId)) clearMiss();
        }
        if (!delayTimer.passed(delay)) return;
        Entity spear = spearTarget != null ? spearTarget : ExtendedReach.target();
        HitResult hit = mc.crosshairTarget;
        if ((hit == null || hit.getType() != HitResult.Type.ENTITY) && spear == null) { clearMiss(); delay.reroll(); delayTimer.reset(); return; }
        Entity target = spear != null ? spear : ((EntityHitResult)hit).getEntity();
        track(target, spear != null);
        if (leaveToAuras(target)) return;
        if (!valid(target)) { clearMiss(); if (bool("Debug Targets")) debug(target); return; }
        var stack = mc.player.getMainHandStack();
        boolean weapon = Inv.sword(stack) || stack.getItem() instanceof AxeItem || Inv.mace(stack);
        boolean crystal = target instanceof EndCrystalEntity;
        if (!(target instanceof PlayerEntity) && (!multi("Targets", "Any") || crystal) || !multi("Sword Settings", "Weapon Only") || weapon) {
            if (crystal && multi("Crystal Settings", "Crystal Only") && stack.getItem() != Items.END_CRYSTAL) return;
            float needed = (cooldown.low() + PortModule.RANDOM.nextFloat() * (cooldown.high() - cooldown.low())) / 100.0F;
            if (bool("TPS Sync")) needed = (float)tpsSynced(needed);
            if (!crystal) {
                if (multi("Sword Settings", "Weapon Only")) { if (mc.player.getAttackCooldownProgress(0.0F) < needed) return; }
                else if (!customTimer.passed(customCooldown)) return;
            }
            if (multi("Crystal Settings", "On Ground Only") && crystal && !mc.player.isOnGround()) return;
            if (target instanceof PlayerEntity player && Targets.shielding(player) && !(stack.getItem() instanceof AxeItem)) return;
            boolean player = target instanceof PlayerEntity;
            if (multi("Sword Settings", "Criticals Timing") && player && weapon && !mc.player.isOnGround()
                && (mc.player.fallDistance <= 0.0 || mc.player.getVelocity().y >= 0.0)) return;
            if (multi("Sword Settings", "Crit Only") && player && weapon
                && (mc.player.isOnGround() || mc.player.fallDistance <= 0.0 || mc.player.getVelocity().y >= 0.0)) return;
            if (multi("Crystal Settings", "Pause On Kill") && crystal && lootNear(target.getBlockPos())) return;
            if (bool("Sticky Target") && player) {
                if (stickyId == -1) stickyId = target.getId(); else if (target.getId() != stickyId) return;
            }
            if (player) {
                if (num("Miss Chance") <= 0.0F) missed = false;
                else {
                    if (missed) return;
                    if (PortModule.RANDOM.nextFloat() * 100.0F < num("Miss Chance")) { missed = true; delay.reroll(); delayTimer.reset(); return; }
                }
                Port.preAttack();
            }
            if (spear != null) {
                // Pvp: a spear reach hit is a real left click (press + release) so vanilla does the attack.
                Port.spearAttack();
                var mouse = (dev.koth.mixin.MouseAccessor)mc.mouse;
                long window = mc.getWindow().getHandle();
                mouse.kothPort$onMouseButton(window, new net.minecraft.client.input.MouseInput(0, 0), 1);
                mouse.kothPort$onMouseButton(window, new net.minecraft.client.input.MouseInput(0, 0), 0);
            } else Inv.attack(target);
            delay.reroll();
            delayTimer.reset();
            customCooldown.reroll();
            customTimer.reset();
        }
    }

    /** Pvp InventoryUtil3.a: more than 3 valuable drops within 15 blocks at or above the crystal. */
    private static boolean lootNear(net.minecraft.util.math.BlockPos pos) {
        int count = 0;
        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof net.minecraft.entity.ItemEntity item && !(item.getY() < pos.getY()) && valuable(item.getStack().getItem())
                && !(Math.sqrt(item.squaredDistanceTo(pos.toCenterPos())) > 15.0)) count++;
        }
        return count > 3;
    }
    private static boolean valuable(net.minecraft.item.Item item) {
        return item == Items.DIAMOND_HELMET || item == Items.DIAMOND_CHESTPLATE || item == Items.DIAMOND_LEGGINGS || item == Items.DIAMOND_BOOTS
            || item == Items.NETHERITE_HELMET || item == Items.NETHERITE_CHESTPLATE || item == Items.NETHERITE_LEGGINGS || item == Items.NETHERITE_BOOTS
            || item == Items.DIAMOND_PICKAXE || item == Items.NETHERITE_PICKAXE || item == Items.DIAMOND_SWORD || item == Items.NETHERITE_SWORD
            || item == Items.DIAMOND_AXE || item == Items.NETHERITE_AXE || item == Items.TOTEM_OF_UNDYING || item == Items.GOLDEN_APPLE
            || item == Items.ENCHANTED_GOLDEN_APPLE || item == Items.ENDER_PEARL || item == Items.EXPERIENCE_BOTTLE || item == Items.END_CRYSTAL
            || item == Items.RESPAWN_ANCHOR || item == Items.GLOWSTONE;
    }

    private void track(Entity target, boolean spear) {
        if (!Targets.playerLike(target)) { clearMiss(); return; }
        if (target.getId() != missedId || spear != missedSpear) { missedId = target.getId(); missed = false; missedSpear = spear; }
    }
    private boolean valid(Entity entity) {
        if (bool("Ignore Friends") && entity instanceof PlayerEntity player && Targets.friend(player)) return false;
        if (entity instanceof PlayerEntity player && (player.isSpectator() || player.isDead() || player.isRemoved() || player.getAbilities().invulnerable)) return false;
        return entity != null && entity != mc.player && (multi("Sword Settings", "Attack Invisibles") || !entity.isInvisible())
            && (multi("Targets", "Any") || multi("Targets", "Players") && Targets.playerLike(entity) || multi("Targets", "Crystals") && entity instanceof EndCrystalEntity);
    }
    private void debug(Entity entity) {
        long now = System.currentTimeMillis();
        if (entity.getId() == debugId && now - debugTime < 3000L) return;
        debugId = entity.getId();
        debugTime = now;
        StringBuilder why = new StringBuilder();
        if (entity instanceof PlayerEntity player) {
            if (bool("Ignore Friends") && Targets.friend(player)) why.append("friend ");
            if (player.isSpectator()) why.append("spectator ");
            if (player.isDead()) why.append("dead ");
            if (player.isRemoved()) why.append("removed ");
            if (player.getAbilities().invulnerable) why.append("invulnerable ");
            if (!multi("Targets", "Any") && !multi("Targets", "Players")) why.append("targets-filter ");
            why.append("uuid-v").append(player.getUuid().version()).append(' ');
        } else why.append("not-a-player-type ");
        if (entity instanceof EndCrystalEntity && !multi("Targets", "Crystals") && !multi("Targets", "Any")) why.append("crystals-off ");
        if (!multi("Sword Settings", "Attack Invisibles") && entity.isInvisible()) why.append("invisible ");
        if (why.isEmpty()) why.append("unknown");
        notice(entity.getName().getString() + " (" + entity.getClass().getSimpleName() + ") rejected: " + why);
    }
}
