package dev.koth.visuals.player.hand;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;

final class HandTrailPipelines {
   static final RenderPipeline GHOSTS = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/hand_trail"))
      .withVertexShader(KothBase.id("core/hand_trail"))
      .withFragmentShader(KothBase.id("core/hand_trail"))
      .withUniform("KothHandTrail", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withSampler("Sampler2")
      .withoutBlend()
      .withDepthWrite(true)
      .withDepthTestFunction(DepthTestFunction.LESS_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, DrawMode.QUADS)
      .build();
   static final RenderPipeline COMPOSITE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/hand_trail_composite"))
      .withVertexShader(KothBase.id("core/hand_trail_composite"))
      .withFragmentShader(KothBase.id("core/hand_trail_composite"))
      .withUniform("KothHandTrail", UniformType.UNIFORM_BUFFER)
      .withSampler("TrailSampler")
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   static final RenderPipeline MASK = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/hand_trail_mask"))
      .withVertexShader(KothBase.id("core/hand_trail"))
      .withFragmentShader(KothBase.id("core/hand_trail"))
      .withShaderDefine("MASK")
      .withUniform("KothHandTrail", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withSampler("Sampler2")
      .withoutBlend()
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, DrawMode.QUADS)
      .build();
   static final RenderPipeline COMPOSITE_MASKED = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/hand_trail_composite_masked"))
      .withVertexShader(KothBase.id("core/hand_trail_composite"))
      .withFragmentShader(KothBase.id("core/hand_trail_composite"))
      .withShaderDefine("MASKED")
      .withUniform("KothHandTrail", UniformType.UNIFORM_BUFFER)
      .withSampler("TrailSampler")
      .withSampler("MaskSampler")
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();

   private HandTrailPipelines() {
   }
}
