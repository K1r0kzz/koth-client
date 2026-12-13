package dev.koth.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.koth.FxVisuals;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WorldRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals WorldRendererMixin: the KothVisuals world pass right after the frame graph has run. */
@Mixin(WorldRenderer.class)
public class FxWorldRendererMixin {
    @Inject(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/FrameGraphBuilder;run(Lnet/minecraft/client/util/ObjectAllocator;Lnet/minecraft/client/render/FrameGraphBuilder$Profiler;)V",
        shift = At.Shift.AFTER))
    private void kothFx$worldPass(CallbackInfo ci, @Local(argsOnly = true) Camera camera, @Local(argsOnly = true, ordinal = 1) Matrix4f projection) {
        FxVisuals.renderWorld(projection, camera);
    }
}
