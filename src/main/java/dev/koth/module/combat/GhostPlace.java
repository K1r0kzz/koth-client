package dev.koth.module.combat;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Pvp GhostPlace: lets you place cobwebs (or blocks) through a player standing in front of your crosshair. */
public final class GhostPlace extends PortModule {
    private long placedTick = -1L;

    public GhostPlace() { super("Ghost Place"); }

    @Override public void onMotion(Motion motion) {
        if (!motion.pre || mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem()) return;
        if (Rotations.actedThisTick() || !mc.options.useKey.isPressed()) return;
        Hand hand = hand();
        if (hand == null || !throughTarget(mc.crosshairTarget)) return;
        BlockHitResult hit = blockBehind();
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            Inv.interactBlock(hit, hand);
            placedTick = mc.world.getTime();
        }
    }

    @Override public boolean onUseKey() {
        if (!throughTarget(mc.crosshairTarget) || hand() == null) return false;
        if (placedTick == mc.world.getTime()) return true;
        if (mc.options.useKey.isPressed()) {
            BlockHitResult hit = blockBehind();
            return hit != null && hit.getType() == HitResult.Type.BLOCK;
        }
        return false;
    }

    private Hand hand() {
        if (placeable(mc.player.getMainHandStack())) return Hand.MAIN_HAND;
        return bool("Use Offhand") && placeable(mc.player.getOffHandStack()) ? Hand.OFF_HAND : null;
    }
    private boolean placeable(ItemStack stack) {
        return bool("Cobweb Only") ? stack.getItem() == Items.COBWEB : stack.getItem() instanceof BlockItem;
    }
    private static boolean throughTarget(HitResult hit) {
        if (!(hit instanceof EntityHitResult entityHit) || !(entityHit.getEntity() instanceof LivingEntity living)) return false;
        return !Targets.friend(living) && Targets.valid(living);
    }
    private BlockHitResult blockBehind() {
        Vec3d eyes = mc.player.getEyePos();
        var rotation = Rotations.last();
        Vec3d look = rotation != null ? mc.player.getRotationVector(rotation.pitch, rotation.yaw) : mc.player.getRotationVec(1.0F);
        Vec3d end = eyes.add(look.multiply(Inv.reach()));
        return mc.world.raycast(new RaycastContext(eyes, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
    }
}
