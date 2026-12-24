package dev.koth.visuals.render.glass;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;

final class GlassPipelines {
   private static final int BACK = 0;
   private static final int DEPTH = 1;
   private static final int GLASS = 2;
   static final RenderPipeline BACK_WORLD = surface("glass_back_world", 0, true);
   static final RenderPipeline BACK_HAND = surface("glass_back_hand", 0, false);
   static final RenderPipeline DEPTH_WORLD = surface("glass_depth_world", 1, true);
   static final RenderPipeline DEPTH_HAND = surface("glass_depth_hand", 1, false);
   static final RenderPipeline GLASS_WORLD = surface("glass_world", 2, true);
   static final RenderPipeline GLASS_HAND = surface("glass_hand", 2, false);
   static final RenderPipeline HALO_SOURCE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/glass_halo_source"))
      .withVertexShader(KothBase.id("core/glass_halo"))
      .withFragmentShader(KothBase.id("core/glass_halo"))
      .withShaderDefine("SOURCE")
      .withUniform("KothGlass", UniformType.UNIFORM_BUFFER)
      .withSampler("GlassDepthSampler")
      .withoutBlend()
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   static final RenderPipeline HALO_BLUR_X = blur("glass_halo_blur_x", "BLUR_X");
   static final RenderPipeline HALO_BLUR_Y = blur("glass_halo_blur_y", "BLUR_Y");
   static final RenderPipeline HALO = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/glass_halo"))
      .withVertexShader(KothBase.id("core/glass_halo"))
      .withFragmentShader(KothBase.id("core/glass_halo"))
      .withUniform("KothGlass", UniformType.UNIFORM_BUFFER)
      .withSampler("GlassDepthSampler")
      .withSampler("HaloSampler")
      .withBlend(BlendFunction.ADDITIVE)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   static final RenderPipeline STAGE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/glass_stage"))
      .withVertexShader(KothBase.id("core/glass_halo"))
      .withFragmentShader(KothBase.id("core/glass_stage"))
      .withUniform("GlassStage", UniformType.UNIFORM_BUFFER)
      .withUniform("KothTheme", UniformType.UNIFORM_BUFFER)
      .withoutBlend()
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();

   private GlassPipelines() {
   }

   private static RenderPipeline blur(String name, String define) {
      return RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + name))
         .withVertexShader(KothBase.id("core/glass_halo"))
         .withFragmentShader(KothBase.id("core/glass_halo"))
         .withShaderDefine(define)
         .withSampler("HaloSampler")
         .withoutBlend()
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .build();
   }

   private static RenderPipeline surface(String name, int layer, boolean shouldWithShaderDefine) {
      Builder withSampler = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + name))
         .withVertexShader(KothBase.id("core/glass"))
         .withFragmentShader(KothBase.id("core/glass"))
         .withUniform("KothGlass", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0");
      if (shouldWithShaderDefine) {
         withSampler.withShaderDefine("WORLD").withSampler("DepthSampler");
      }

      if (layer == 1) {
         return withSampler.withShaderDefine("DEPTH")
            .withoutBlend()
            .withColorWrite(false)
            .withDepthWrite(true)
            .withDepthTestFunction(DepthTestFunction.LESS_DEPTH_TEST)
            .withCull(false)
            .withVertexFormat(GlassLayerRenderer.FORMAT, DrawMode.QUADS)
            .build();
      } else {
         if (shouldWithShaderDefine) {
            withSampler.withUniform("Fog", UniformType.UNIFORM_BUFFER);
         }

         withSampler.withSampler("Sampler2").withDepthWrite(false);
         if (layer == 0) {
            withSampler.withShaderDefine("BACK").withBlend(BlendFunction.ADDITIVE).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST);
         } else {
            withSampler.withSampler("SceneSampler").withSampler("FrostSampler").withoutBlend().withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST);
         }

         return withSampler.withCull(false).withVertexFormat(GlassLayerRenderer.FORMAT, DrawMode.QUADS).build();
      }
   }
}
