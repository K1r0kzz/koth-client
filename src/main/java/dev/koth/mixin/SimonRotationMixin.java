package dev.koth.mixin;

import dev.koth.simon.rotation.RotationManager;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * chat-v4 Silent Aim hooks the injector places: EventPreRenderTick / EventPostRenderTick around each frame, and
 * EventPreEntityRendererMouseUpdate, and EventMouseOverUpdate (crosshair target replaced by the managed one).
 */
@Mixin(GameRenderer.class)
public class SimonRotationMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void koth$simonPreRender(CallbackInfo ci) { RotationManager.INSTANCE.onPreRenderTick(); }

    @Inject(method = "render", at = @At("TAIL"))
    private void koth$simonPostRender(CallbackInfo ci) { RotationManager.INSTANCE.onPostRenderTick(); }

    /** chat-v4 1.21.11: EventPreEntityRendererMouseUpdate at the entry of GameRenderer.updateCamera(DeltaTracker). */
    @Inject(method = "updateCamera", at = @At("HEAD"))
    private void koth$simonPreMouseUpdate(CallbackInfo ci) { RotationManager.INSTANCE.onPreEntityRendererMouseUpdate(); }

    /** chat-v4 EventMouseOverUpdate: injected at the exit of getMouseOver (Yarn updateCrosshairTarget). */
    @Inject(method = "updateCrosshairTarget", at = @At("RETURN"))
    private void koth$simonMouseOverReturn(CallbackInfo ci) { RotationManager.INSTANCE.onMouseOverUpdate(); }
}
