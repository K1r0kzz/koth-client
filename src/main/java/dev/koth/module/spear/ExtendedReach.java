package dev.koth.module.spear;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.Port;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.module.mace.EngineModule;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp ExtendedReach: when you swing at someone just out of normal reach, swaps to a spear without Lunge
 * for the hit (spears reach further), then swaps back next tick. Works with Auto Mace: it never swaps while the
 * combat engine is swapping, and doesn't swap back if Auto Mace / Mace Swap moved to the mace meanwhile.
 */
public final class ExtendedReach extends PortModule {
    private int previousSlot = -1, wait;

    public ExtendedReach() { super("Extended Reach"); }

    @Override public void onTick() {
        if (wait == 0) {
            if (previousSlot != -1 && !EngineModule.engineSwapping()) {
                // Auto Mace / Mace Swap moved off the spear meanwhile: keep their slot instead of swapping back over it.
                if (mc.player.getMainHandStack().isIn(ItemTags.SPEARS)) Inv.select(previousSlot);
                previousSlot = -1;
            }
        } else wait--;
    }
    @Override public void onSpearAttack() { trySwap(); }
    @Override public boolean onAttackKey() {
        if (rideReach()) return true;
        trySwap();
        return false;
    }

    /**
     * Grim's Reach (and Hitboxes, which only Reach flags) returns before any check while the attacker is in a vehicle
     * or the target is riding something (Reach.onInteract: inVehicle() / entity.riding). The vanilla 1.21.11 server
     * still limits the hit to the interaction range plus 3 blocks (canInteractWithEntityIn(..., 3.0)), so the range
     * setting stays below that. Sent from doAttack like a vanilla hit: attack, then swing.
     */
    private boolean rideReach() {
        if (!bool("Ride Reach") || mc.crosshairTarget instanceof EntityHitResult) return false;
        if (mc.player.getAttackCooldownProgress(0.0F) < 1.0F) return false;
        float range = Math.min(num("Ride Reach Range"), (float)mc.player.getEntityInteractionRange() + 2.9F);
        Vec3d eyes = mc.player.getEyePos();
        Vec3d look = Aim.vector(new Rotation(mc.player.getYaw(), mc.player.getPitch()));
        HitResult block = Aim.raycast(new Rotation(mc.player.getYaw(), mc.player.getPitch()), range);
        double limit = block.getType() == HitResult.Type.MISS ? range : eyes.distanceTo(block.getPos());
        Vec3d end = eyes.add(look.multiply(limit));
        boolean inVehicle = mc.player.hasVehicle();
        Entity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player || !entity.isAlive() || !entity.isAttackable() || entity == mc.player.getVehicle()) continue;
            if (!inVehicle && !entity.hasVehicle()) continue;
            var hit = entity.getBoundingBox().raycast(eyes, end);
            if (hit.isEmpty()) continue;
            double distance = eyes.distanceTo(hit.get());
            if (distance < bestDistance) { bestDistance = distance; best = entity; }
        }
        if (best == null) return false;
        mc.interactionManager.attackEntity(mc.player, best);
        mc.player.swingHand(Hand.MAIN_HAND);
        return true;
    }

    private void trySwap() {
        if (target() == null) return;
        if (RANDOM.nextFloat() * 100.0F > num("Chance")) wait = 1;
        if (wait > 0 || mc.player.fallDistance > 1.5 || previousSlot != -1 || !weapon() || EngineModule.engineSwapping()) return;
        previousSlot = Inv.selected();
        int slot = spearSlot();
        if (slot != -1) { Inv.select(slot); wait = 1; }
    }
    private boolean weapon() {
        var stack = mc.player.getMainHandStack();
        return multi("Weapons", "Sword") && Inv.sword(stack) || multi("Weapons", "Axe") && Inv.axe(stack)
            || multi("Weapons", "Mace") && Inv.mace(stack);
    }
    private static int spearSlot() {
        for (int slot = 0; slot < 9; slot++) {
            var stack = mc.player.getInventory().getStack(slot);
            if (stack.isIn(ItemTags.SPEARS) && Inv.level(stack, Enchantments.LUNGE) == 0) return slot;
        }
        return -1;
    }

    /** The entity a spear would reach under the crosshair (null if none or the module is off). Used by Triggerbot too. */
    public static Entity target() {
        if (!Port.enabled("Extended Reach") || spearSlot() == -1 || mc.player.getAttackCooldownProgress(0.0F) < 1.0F) return null;
        if (mc.crosshairTarget instanceof EntityHitResult) return null;
        HitResult hit = Aim.raycast(new Rotation(mc.player.getYaw(), mc.player.getPitch()), 4.75F);
        if (hit.getType() != HitResult.Type.MISS) return null;
        var end = hit.getPos();
        for (Entity entity : mc.world.getEntities()) {
            if (entity != mc.player && !(entity.distanceTo(mc.player) > 6.0F) && mc.player.canSee(entity)
                && entity.getBoundingBox().intersects(mc.player.getEyePos(), end)) return entity;
        }
        return null;
    }
}
