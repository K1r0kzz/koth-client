package dev.koth.mixin;

import dev.koth.combat.Port;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pvp LivingEntityMixin: travel (FloatEvent3), handleStatus (LivingEvent) and jump (FloatPositionEvent). */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    @Unique private static float kothPort$yaw, kothPort$pitch;
    @Unique private static boolean kothPort$swapped;

    /** Pvp LivingEntityMixin.a: travel with the server rotation, own one stored (FloatEvent3.c/d). */
    @Inject(method = "travel", at = @At("HEAD"))
    private void kothPort$travelPre(Vec3d movementInput, CallbackInfo ci) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (MinecraftClient.getInstance().player == null || !self.equals(MinecraftClient.getInstance().player)) return;
        Rotation rotation = Rotations.current();
        if (rotation == null) return;
        kothPort$yaw = self.getYaw();
        kothPort$pitch = self.getPitch();
        kothPort$swapped = true;
        self.setYaw(rotation.yaw);
        self.setPitch(rotation.pitch);
    }

    /** Pvp LivingEntityMixin.b: put the player's own rotation back. */
    @Inject(method = "travel", at = @At("RETURN"))
    private void kothPort$travelPost(Vec3d movementInput, CallbackInfo ci) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (MinecraftClient.getInstance().player == null || !self.equals(MinecraftClient.getInstance().player)) return;
        if (Rotations.current() == null && !kothPort$swapped) return;
        if (!kothPort$swapped) return;
        kothPort$swapped = false;
        self.setYaw(kothPort$yaw);
        self.setPitch(kothPort$pitch);
    }

    @Inject(method = "handleStatus", at = @At("HEAD"))
    private void kothPort$status(byte status, CallbackInfo ci) {
        if (status == 30) Port.entityStatus((LivingEntity)(Object)this, status);
        if (status == 3) dev.koth.combat.Loot.died((LivingEntity)(Object)this);
    }

    /** Pvp LivingEntityMixin.e: sprint-jump boost along the server yaw. */
    @Inject(method = "jump", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;addVelocityInternal(Lnet/minecraft/util/math/Vec3d;)V"), cancellable = true)
    private void kothPort$jump(CallbackInfo ci) {
        LivingEntity entity = (LivingEntity)(Object)this;
        Rotation rotation = Rotations.current();
        if (entity != MinecraftClient.getInstance().player || rotation == null) return;
        float f = rotation.yaw * (float)(Math.PI / 180.0);
        entity.setVelocity(entity.getVelocity().add(-MathHelper.sin(f) * 0.2F, 0.0, MathHelper.cos(f) * 0.2F));
        entity.velocityDirty = true;
        ci.cancel();
    }
}
