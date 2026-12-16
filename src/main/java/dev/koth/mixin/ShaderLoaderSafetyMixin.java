package dev.koth.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.GpuDevice;
import dev.koth.render.RenderCompat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gl.ShaderLoader;
import net.minecraft.client.gl.ShaderSourceGetter;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Minecraft compiles every registered pipeline while it loads and gives up on all resources (a black screen) when a
 * single one fails. KOTH's pipelines are decoration: if a driver rejects one it is only logged, and that effect is
 * not drawn. On macOS and phones they are not compiled up front either, only when an effect first needs them.
 */
@Mixin(ShaderLoader.class)
abstract class ShaderLoaderSafetyMixin {
    @WrapOperation(method = "apply(Lnet/minecraft/client/gl/ShaderLoader$Definitions;Lnet/minecraft/resource/ResourceManager;Lnet/minecraft/util/profiler/Profiler;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gl/RenderPipelines;getAll()Ljava/util/List;"))
    private List<RenderPipeline> koth$leaveOwnForLater(Operation<List<RenderPipeline>> original) {
        List<RenderPipeline> all = original.call();
        if (!RenderCompat.limited()) return all;
        List<RenderPipeline> required = new ArrayList<>(all.size());
        for (RenderPipeline pipeline : all) if (!koth$own(pipeline)) required.add(pipeline);
        return required;
    }

    @WrapOperation(method = "apply(Lnet/minecraft/client/gl/ShaderLoader$Definitions;Lnet/minecraft/resource/ResourceManager;Lnet/minecraft/util/profiler/Profiler;)V",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/GpuDevice;precompilePipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/gl/ShaderSourceGetter;)Lcom/mojang/blaze3d/pipeline/CompiledRenderPipeline;"))
    private CompiledRenderPipeline koth$ownNeverFatal(GpuDevice device, RenderPipeline pipeline,
            ShaderSourceGetter source, Operation<CompiledRenderPipeline> original) {
        if (!koth$own(pipeline)) return original.call(device, pipeline, source);
        try {
            CompiledRenderPipeline compiled = original.call(device, pipeline, source);
            if (compiled.isValid()) return compiled;
            LoggerFactory.getLogger("KOTH").error("This graphics driver rejected {}; that effect is not drawn", pipeline.getLocation());
        } catch (RuntimeException error) {
            LoggerFactory.getLogger("KOTH").error("Could not compile {}; that effect is not drawn", pipeline.getLocation(), error);
        }
        return () -> true;
    }

    @Unique
    private static boolean koth$own(RenderPipeline pipeline) {
        return pipeline.getLocation().getNamespace().startsWith("koth");
    }
}
