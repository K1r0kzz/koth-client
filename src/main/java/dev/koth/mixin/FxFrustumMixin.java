package dev.koth.mixin;

import dev.koth.client.KothVisuals;
import dev.koth.event.FrustumSetupEvent;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** KothVisuals WorldRendererMixin: FrustumSetupEvent (Ore Simulation, 2D ESP). */
@Mixin(WorldRenderer.class)
public class FxFrustumMixin {
    @Inject(method = "setupFrustum", at = @At("RETURN"))
    private void kothFx$frustum(Matrix4f positionMatrix, Matrix4f projectionMatrix, Vec3d pos, CallbackInfoReturnable<Frustum> cir) {
        if (KothVisuals.eventBus.hasListeners(FrustumSetupEvent.class)) new FrustumSetupEvent(cir.getReturnValue()).post();
    }
}
