package dev.koth.mixin;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.FramePass;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.ObjectAllocator;
import dev.koth.client.KothClient;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.koth.module.visual.sky.SkyEffectController;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = WorldRenderer.class)
abstract class SkyPassMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void koth$projection(ObjectAllocator allocator, RenderTickCounter ticks, boolean outline, Camera camera,
                                 Matrix4f view, Matrix4f basic, Matrix4f projection, GpuBufferSlice fog,
                                 Vector4f fogColor, boolean sky, CallbackInfo callback) {
        SkyEffectController.captureSteadyProjection(basic, new Matrix4f());
        SkyEffectController.captureProjection(projection);
    }

    @Redirect(method = "renderSky",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/FramePass;setRenderer(Ljava/lang/Runnable;)V"),
        require = 0)
    private void koth$renderSky(FramePass pass, Runnable vanilla, FrameGraphBuilder graph, Camera camera, GpuBufferSlice fog) {
        pass.setRenderer(() -> {
            RenderSystem.setShaderFog(fog);
            if (dev.koth.render.RenderCompat.limited()) {
                vanilla.run(); // macOS / mobile: vanilla sky only
            } else if (!SkyEffectController.replaceVanilla()) {
                vanilla.run();
                SkyEffectController.drawOverVanilla();
            }
        });
    }
}
