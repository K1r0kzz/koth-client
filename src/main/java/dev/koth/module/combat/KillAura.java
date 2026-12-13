package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Flags;
import dev.koth.combat.Inv;
import dev.koth.combat.Port;
import dev.koth.combat.PortModule;
import dev.koth.combat.Render3D;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import dev.koth.combat.Timer;
import dev.koth.combat.World;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp KillAura: hits the closest valid target in range at your chosen cooldown, aiming server-side at the body
 * part closest to your eyes, with sticky targeting, miss chance and shield handling.
 */
public final class KillAura extends PortModule implements Rotation.Source {
    private static final String[] PARTS = {"Head", "Neck", "Chest", "Waist", "Thighs", "Legs"};
    private static final double[] HEIGHTS = {0.95, 0.85, 0.7, 0.55, 0.35, 0.1};
    private final Range cooldown = range("Cooldown Range");
    private final Timer timer = new Timer(), released = new Timer();
    private Entity target;
    /** Pvp PacketManager: a slot held only on the server (client hand unchanged) until the next use or sword hit. */
    private int serverSlot = -1;
    private boolean sendingSlot;

    public KillAura() { super("Kill Aura"); }

    @Override public void onEnable() { Rotations.add(this); }

    @Override public Rotation rotation() {
        if (mc.player.isUsingItem() || Flags.obbyCrystalBusy || Rotations.actedThisTick()) return null;
        if (!Inv.sword(mc.player.getMainHandStack()) && !(mc.player.getMainHandStack().getItem() instanceof AxeItem) && bool("Weapon Only")) return null;
        float needed = switch (mode("Cooldown Mode")) {
            case "Vanilla" -> 1.0F;
            case "Range" -> Aim.rand(cooldown.low(), cooldown.high()) / 100.0F;
            default -> cooldown.low() / 100.0F;
        };
        boolean wait = !timer.passed(100.0F) || mc.player.getAttackCooldownProgress(0.0F) < needed
            || !mc.player.isOnGround() && mc.player.fallDistance <= 0.0;
        float maxYaw = num("Max Yaw") * 2.0F;
        if (target != null) {
            if (!target.isAlive()) { target = null; return null; }
            Vec3d eyes = target.getEyePos();
            if (Math.sqrt(mc.player.squaredDistanceTo(eyes.x, eyes.y, eyes.z)) > 5.0) target = null;
            if (!Aim.within(Aim.current(), Aim.to(eyes), maxYaw)) target = null;
        }
        if (!bool("Sticky Targeting") || target == null) target = find(bool("Player Only"), num("Target FOV"));
        if (target == null) return null;
        Vec3d point = aimPoint(target);
        Rotation rotation = Rotations.limitedTowards(point);
        if (bool("Humanized Aim") && !rotation.flag) rotation = Aim.jitter(rotation, point);
        if (rotation.yaw - mc.player.getYaw() > maxYaw || rotation.yaw - mc.player.getYaw() < -maxYaw) return null;
        if (!mc.player.canSee(target) || World.webBetween(target) || reach(target) > num("Reach") || wait) return null;
        if (rotation.flag) return rotation;
        if (num("Miss Chance") > 0.0F && Aim.rand(0.0F, 100.0F) < num("Miss Chance")) { timer.reset(); return null; }
        Port.preAttack();
        if (target instanceof PlayerEntity player && Targets.shielding(player)) {
            String shield = mode("On Shielding");
            if (shield.equals("Skip")) return null;
            if (shield.equals("Prefer Axe") && !(mc.player.getMainHandStack().getItem() instanceof AxeItem)) {
                int axe = axeSlot();
                if (axe != -1) serverSwap(axe);
            }
        }
        Inv.attack(target);
        timer.reset();
        return rotation;
    }

    private Entity find(boolean playersOnly, float fov) {
        Entity best = null;
        double bestDistance = Double.MAX_VALUE;
        Rotation look = Aim.current();
        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player || !entity.isAlive() || playersOnly && !Targets.playerLike(entity) || !Targets.valid(entity)) continue;
            if (entity instanceof PlayerEntity && Targets.friend(entity)) continue;
            Vec3d eyes = entity.getEyePos();
            double distance = mc.player.squaredDistanceTo(eyes.x, eyes.y, eyes.z);
            if (Math.sqrt(distance) > 5.0) continue;
            if (fov < 360.0F && !Aim.within(look, Aim.to(eyes), fov)) continue;
            if (distance < bestDistance) { best = entity; bestDistance = distance; }
        }
        return best;
    }

    /** The selected body part whose point (clamped to the hitbox) is closest to your eyes. */
    private Vec3d aimPoint(Entity entity) {
        Vec3d eyes = mc.player.getEyePos();
        Box box = entity.getBoundingBox();
        double height = box.maxY - box.minY;
        if (height <= 0.0) return entity.getEyePos();
        double x = MathHelper.clamp(eyes.x, box.minX, box.maxX), z = MathHelper.clamp(eyes.z, box.minZ, box.maxZ);
        double horizontal = (eyes.x - x) * (eyes.x - x) + (eyes.z - z) * (eyes.z - z);
        double best = Double.POSITIVE_INFINITY;
        Vec3d point = null;
        for (int i = 0; i < PARTS.length; i++) {
            if (!multi("Aim Points", PARTS[i])) continue;
            double y = box.minY + HEIGHTS[i] * height, dy = eyes.y - y, distance = horizontal + dy * dy;
            if (distance < best) { best = distance; point = new Vec3d(x, y, z); }
        }
        return point != null ? point : entity.getEyePos();
    }
    private double reach(Entity entity) {
        Vec3d eyes = mc.player.getEyePos();
        Box box = entity.getBoundingBox();
        double x = eyes.x - MathHelper.clamp(eyes.x, box.minX, box.maxX);
        double y = eyes.y - MathHelper.clamp(eyes.y, box.minY, box.maxY);
        double z = eyes.z - MathHelper.clamp(eyes.z, box.minZ, box.maxZ);
        return Math.sqrt(x * x + y * y + z * z);
    }
    private int axeSlot() {
        for (int slot = 0; slot <= 8; slot++) if (mc.player.getInventory().getStack(slot).getItem() instanceof AxeItem) return slot;
        return -1;
    }

    private void serverSwap(int slot) {
        serverSlot = slot;
        sendingSlot = true;
        Inv.send(new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(slot));
        sendingSlot = false;
    }
    private void serverRestore() {
        if (serverSlot == -1) return;
        sendingSlot = true;
        Inv.send(new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(Inv.selected()));
        sendingSlot = false;
        serverSlot = -1;
    }
    @Override public void onDisable() { serverRestore(); Rotations.remove(this); }
    @Override public boolean onUseKey() { if (serverSlot != -1) serverRestore(); return false; }

    @Override public boolean onPacketOut(Packet<?> packet) {
        if (packet instanceof PlayerActionC2SPacket action && action.getAction() == PlayerActionC2SPacket.Action.RELEASE_USE_ITEM) released.reset();
        if (serverSlot != -1) {
            if (packet instanceof net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket && !sendingSlot) return true;
            if (packet instanceof net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket
                || packet instanceof net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket
                || packet instanceof net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket && Inv.sword(mc.player.getMainHandStack())) serverRestore();
        }
        return false;
    }

    @Override public void onRenderWorld(float tickDelta) {
        if (!bool("Render Dot") || target == null || !target.isAlive()) return;
        Vec3d last = World.lastPos(target);
        double eye = target.getEyeY() - target.getY();
        double x = last.x + (target.getX() - last.x) * tickDelta, y = last.y + (target.getY() - last.y) * tickDelta + eye, z = last.z + (target.getZ() - last.z) * tickDelta;
        float size = num("Dot Size");
        int color = color("Dot Color");
        int outline = (Math.min(255, ((color >>> 24) & 255) + 55) << 24) | (color & 0xFFFFFF);
        Render3D.box(new Box(x - size, y - size, z - size, x + size, y + size, z + size), color, outline);
    }
}
