package dev.koth.mixin;

import dev.koth.module.misc.KothFreecam;
import dev.koth.module.misc.KothFreelook;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Freelook turns the third-person camera on its own; Freecam moves the whole camera away from the body. */
@Mixin(Camera.class)
abstract class FreecamCameraMixin {
    @Shadow protected abstract void setPos(Vec3d pos);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @ModifyArgs(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"))
    private void koth$freelookRotation(Args args) {
        if (!KothFreelook.steersCamera()) return;
        args.set(0, KothFreelook.yaw());
        args.set(1, KothFreelook.pitch());
    }

    @Inject(method = "clipToSpace", at = @At("HEAD"), cancellable = true)
    private void koth$freelookThroughWalls(float distance, CallbackInfoReturnable<Float> cir) {
        if (KothFreelook.seeThroughWalls()) cir.setReturnValue(distance);
    }

    @Inject(method = "update", at = @At("TAIL"))
    private void koth$freecam(World world, Entity entity, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
        KothFreecam freecam = KothFreecam.get();
        if (freecam == null || !freecam.isActive()) return;
        setRotation(freecam.yaw(tickDelta), freecam.pitch(tickDelta));
        setPos(freecam.position(tickDelta));
    }
}
