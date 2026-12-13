package dev.koth.mixin;

import dev.koth.combat.Port;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pvp EntityMixin: getBoundingBox (EntityEvent2), updateVelocity and getRotationVec (Renderer2D rotation). */
@Mixin(Entity.class)
public class EntityMixin {
    @Inject(method = "getBoundingBox", at = @At("RETURN"), cancellable = true)
    private void kothPort$box(CallbackInfoReturnable<Box> cir) {
        Box box = cir.getReturnValue();
        Box result = Port.boundingBox((Entity)(Object)this, box);
        if (result != box) cir.setReturnValue(result);
    }

    /** Pvp EntityMixin.a: movement input turned by the server rotation's yaw (FloatPositionEvent). */
    @Inject(method = "updateVelocity", at = @At("HEAD"), cancellable = true)
    private void kothPort$updateVelocity(float speed, Vec3d movementInput, CallbackInfo ci) {
        Entity entity = (Entity)(Object)this;
        MinecraftClient mc = MinecraftClient.getInstance();
        Rotation rotation = Rotations.current();
        if (entity != mc.player || rotation == null) return;
        float yaw = rotation.yaw;
        Vec3d input = movementInput;
        double d = input.lengthSquared();
        Vec3d vec3d;
        if (d < 1.0E-7) {
            vec3d = Vec3d.ZERO;
        } else {
            Vec3d scaled = (d > 1.0 ? input.normalize() : input).multiply(speed);
            float f = MathHelper.sin(yaw * (float)(Math.PI / 180.0));
            float g = MathHelper.cos(yaw * (float)(Math.PI / 180.0));
            vec3d = new Vec3d(scaled.x * g - scaled.z * f, scaled.y, scaled.z * g + scaled.x * f);
        }
        entity.setVelocity(entity.getVelocity().add(vec3d));
        ci.cancel();
    }

    /** Pvp EntityMixin.d: the player's look vector is the server rotation. */
    @Inject(method = "getRotationVec", at = @At("HEAD"), cancellable = true)
    private void kothPort$rotationVec(float tickDelta, CallbackInfoReturnable<Vec3d> cir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null || (Object)this != mc.player) return;
        Rotation rotation = Rotations.current();
        if (rotation != null) cir.setReturnValue(mc.player.getRotationVector(rotation.pitch, rotation.yaw));
    }
}
