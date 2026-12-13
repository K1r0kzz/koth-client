package dev.koth.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import dev.koth.client.KothVisuals;
import dev.koth.event.FullBrightEvent;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.profiler.Profilers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals LightmapTextureManagerMixin: FullBrightEvent lights the lightmap fully (Render Optimizer). */
@Mixin(LightmapTextureManager.class)
public class FxLightmapMixin {
    @Shadow @Final private GpuTexture glTexture;

    @Inject(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/profiler/Profiler;push(Ljava/lang/String;)V", shift = At.Shift.AFTER), cancellable = true)
    private void kothFx$fullBright(float tickProgress, CallbackInfo ci) {
        if (!KothVisuals.eventBus.hasListeners(FullBrightEvent.class) || !new FullBrightEvent().post()) return;
        RenderSystem.getDevice().createCommandEncoder().clearColorTexture(this.glTexture, ColorHelper.getArgb(255, 255, 255, 255));
        Profilers.get().pop();
        ci.cancel();
    }
}
