package dev.koth.visuals.render.xray;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;

final class XRayPipelines {
   private static final BlendFunction HOLD_BACK = new BlendFunction(SourceFactor.ZERO, DestFactor.SRC_COLOR, SourceFactor.ZERO, DestFactor.SRC_ALPHA);
   static final RenderPipeline DEPTH = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/xray_depth"))
      .withVertexShader(KothBase.id("core/xray_film"))
      .withFragmentShader(KothBase.id("core/xray_film"))
      .withShaderDefine("DEPTH")
      .withUniform("KothXRay", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withSampler("SceneDepthSampler")
      .withoutBlend()
      .withDepthWrite(true)
      .withDepthTestFunction(DepthTestFunction.LESS_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, DrawMode.QUADS)
      .build();
   static final RenderPipeline FILM = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/xray_film"))
      .withVertexShader(KothBase.id("core/xray_film"))
      .withFragmentShader(KothBase.id("core/xray_film"))
      .withUniform("KothXRay", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withSampler("SceneDepthSampler")
      .withSampler("TerrainDepthSampler")
      .withSampler("BodyDepthSampler")
      .withSampler("BodySampler")
      .withBlend(HOLD_BACK)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, DrawMode.QUADS)
      .build();
   static final RenderPipeline BONES = skeleton("xray_bones");
   static final RenderPipeline LINES = skeleton("xray_lines");
   static final RenderPipeline HALO_SOURCE = halo("xray_halo_source", "SOURCE");
   static final RenderPipeline HALO_BLUR_X = halo("xray_halo_blur_x", "BLUR_X");
   static final RenderPipeline HALO_BLUR_Y = halo("xray_halo_blur_y", "BLUR_Y");
   static final RenderPipeline COMPOSITE = composite("xray_composite", false);
   static final RenderPipeline COMPOSITE_HAND = composite("xray_composite_hand", true);
   static final RenderPipeline STAGE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/xray_stage"))
      .withVertexShader(KothBase.id("core/xray_post"))
      .withFragmentShader(KothBase.id("core/xray_stage"))
      .withUniform("KothXRay", UniformType.UNIFORM_BUFFER)
      .withUniform("KothTheme", UniformType.UNIFORM_BUFFER)
      .withoutBlend()
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   static final RenderPipeline SKIN = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/xray_skin"))
      .withVertexShader(KothBase.id("core/xray_film"))
      .withFragmentShader(KothBase.id("core/xray_skin"))
      .withUniform("KothXRay", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withoutBlend()
      .withDepthWrite(true)
      .withDepthTestFunction(DepthTestFunction.LESS_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, DrawMode.QUADS)
      .build();

   private XRayPipelines() {
   }

   private static RenderPipeline skeleton(String text) {
      return RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + text))
         .withVertexShader(KothBase.id("core/" + text))
         .withFragmentShader(KothBase.id("core/" + text))
         .withShaderDefine("SOLIDS", XRayBones.solids().size())
         .withShaderDefine("LINES", XRayBones.lines().size())
         .withShaderDefine("JOINTS", XRayBones.joints().size())
         .withUniform("KothXRay", UniformType.UNIFORM_BUFFER)
         .withUniform("KothXRayBones", UniformType.UNIFORM_BUFFER)
         .withSampler("SceneDepthSampler")
         .withSampler("TerrainDepthSampler")
         .withSampler("BodyDepthSampler")
         .withSampler("BodySampler")
         .withBlend(HOLD_BACK)
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .build();
   }

   private static RenderPipeline halo(String name, String define) {
      return RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + name))
         .withVertexShader(KothBase.id("core/xray_post"))
         .withFragmentShader(KothBase.id("core/xray_halo"))
         .withShaderDefine(define)
         .withSampler("HaloSampler")
         .withoutBlend()
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .build();
   }

   private static RenderPipeline composite(String text, boolean shouldWithShaderDefine) {
      Builder withSampler = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + text))
         .withVertexShader(KothBase.id("core/xray_post"))
         .withFragmentShader(KothBase.id("core/xray_composite"))
         .withUniform("KothXRay", UniformType.UNIFORM_BUFFER)
         .withSampler("AccumSampler")
         .withSampler("HaloSampler");
      if (shouldWithShaderDefine) {
         withSampler.withShaderDefine("HAND").withSampler("HandMaskSampler");
      }

      return withSampler.withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .build();
   }

   static boolean ready() {
      GpuDevice device = RenderSystem.getDevice();
      return device.precompilePipeline(DEPTH).isValid()
         && device.precompilePipeline(FILM).isValid()
         && device.precompilePipeline(BONES).isValid()
         && device.precompilePipeline(LINES).isValid()
         && device.precompilePipeline(HALO_SOURCE).isValid()
         && device.precompilePipeline(HALO_BLUR_X).isValid()
         && device.precompilePipeline(HALO_BLUR_Y).isValid()
         && device.precompilePipeline(COMPOSITE).isValid()
         && device.precompilePipeline(COMPOSITE_HAND).isValid();
   }
}
