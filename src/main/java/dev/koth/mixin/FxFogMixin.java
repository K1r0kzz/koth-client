package dev.koth.mixin;

import com.mojang.blaze3d.buffers.Std140Builder;
import dev.koth.client.KothVisuals;
import dev.koth.event.FogEvent;
import java.awt.Color;
import java.nio.ByteBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.world.ClientWorld;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** KothVisuals FogRendererMixin: FogEvent for the fog buffer and the fog colour (Ambience). */
@Mixin(FogRenderer.class)
public class FxFogMixin {
    @Inject(method = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V", at = @At("HEAD"), cancellable = true)
    private void kothFx$fogBuffer(ByteBuffer buffer, int bufPos, Vector4f fogColor, float environmentalStart, float environmentalEnd,
                                  float renderDistanceStart, float renderDistanceEnd, float skyEnd, float cloudEnd, CallbackInfo ci) {
        if (!KothVisuals.eventBus.hasListeners(FogEvent.class)) return;
        FogEvent event = new FogEvent(0.0F, 0.0F, Color.WHITE);
        if (!event.post()) return;
        Color color = event.getColor();
        Float skyOverride = event.getSkyEnd();
        buffer.position(bufPos);
        Std140Builder.intoBuffer(buffer)
            .putVec4(new Vector4f(color.getRed() / 255.0F, color.getGreen() / 255.0F, color.getBlue() / 255.0F, color.getAlpha() / 255.0F))
            .putFloat(event.getStart()).putFloat(event.getEnd())
            .putFloat(event.getStart()).putFloat(event.getEnd())
            .putFloat(skyOverride == null ? skyEnd : skyOverride)
            .putFloat(cloudEnd);
        ci.cancel();
    }

    @Inject(method = "applyFog(Lnet/minecraft/client/render/Camera;ILnet/minecraft/client/render/RenderTickCounter;FLnet/minecraft/client/world/ClientWorld;)Lorg/joml/Vector4f;",
        at = @At("TAIL"), cancellable = true)
    private void kothFx$fogColor(Camera camera, int viewDistance, RenderTickCounter tickCounter, float tickProgress, ClientWorld world, CallbackInfoReturnable<Vector4f> cir) {
        if (!KothVisuals.eventBus.hasListeners(FogEvent.class)) return;
        FogEvent event = new FogEvent(0.0F, 0.0F, Color.WHITE);
        if (!event.post()) return;
        Color color = event.getColor();
        cir.setReturnValue(new Vector4f(color.getRed() / 255.0F, color.getGreen() / 255.0F, color.getBlue() / 255.0F, color.getAlpha() / 255.0F));
    }
}
