package dev.koth.visuals.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import net.minecraft.client.gl.UniformType;

public final class RenderPipelines {
   public static final RenderPipeline UI = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/ui"))
      .withVertexShader(KothBase.id("core/ui"))
      .withFragmentShader(KothBase.id("core/ui"))
      .withUniform("KothFrame", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withSampler("Sampler1")
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.UI, DrawMode.QUADS)
      .build();
   public static final RenderPipeline UI_SHEET = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/ui_sheet"))
      .withVertexShader(KothBase.id("core/ui"))
      .withFragmentShader(KothBase.id("core/ui"))
      .withShaderDefine("SHEET")
      .withUniform("KothFrame", UniformType.UNIFORM_BUFFER)
      .withUniform("KothSheet", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withSampler("Sampler1")
      .withSampler("DepthSampler")
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.UI, DrawMode.QUADS)
      .build();
   public static final RenderPipeline BLUR_DOWN = blur("blur_down");
   public static final RenderPipeline BLUR_UP = blur("blur_up");
   public static final RenderPipeline AMBIENCE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/ambience"))
      .withVertexShader(KothBase.id("core/ambience"))
      .withFragmentShader(KothBase.id("core/ambience"))
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("Fog", UniformType.UNIFORM_BUFFER)
      .withUniform("KothAmbience", UniformType.UNIFORM_BUFFER)
      .withSampler("DepthSampler")
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.AMBIENCE, DrawMode.QUADS)
      .build();
   public static final RenderPipeline OUTLINE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/outline"))
      .withVertexShader(KothBase.id("core/outline"))
      .withFragmentShader(KothBase.id("core/outline"))
      .withUniform("Fog", UniformType.UNIFORM_BUFFER)
      .withUniform("KothOutline", UniformType.UNIFORM_BUFFER)
      .withSampler("DepthSampler")
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(net.minecraft.client.render.VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   public static final RenderPipeline AFTERGLOW = afterglow("afterglow", false, false);
   public static final RenderPipeline AFTERGLOW_TRANSLUCENT = afterglow("afterglow_translucent", true, false);
   public static final RenderPipeline AFTERGLOW_EMISSIVE = afterglow("afterglow_emissive", true, true);
   public static final RenderPipeline RADIANCE_MASK = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/radiance_mask"))
      .withVertexShader(KothBase.id("core/radiance_mask"))
      .withFragmentShader(KothBase.id("core/radiance_mask"))
      .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withoutBlend()
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthBias(-1.0F, -10.0F)
      .withCull(false)
      .withVertexFormat(net.minecraft.client.render.VertexFormats.POSITION_TEXTURE, DrawMode.QUADS)
      .build();
   public static final RenderPipeline RADIANCE_SEED = radiance("radiance_seed", "MaskSampler");
   public static final RenderPipeline RADIANCE_FLOOD = radiance("radiance_flood", "FloodSampler");
   public static final RenderPipeline RADIANCE_REFINE = radiance("radiance_refine", "MaskSampler", "FloodSampler");
   public static final RenderPipeline RADIANCE = radiance("radiance", "MaskSampler", "FieldSampler");
   public static final RenderPipeline FIRE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/fire"))
      .withVertexShader(KothBase.id("core/fire"))
      .withFragmentShader(KothBase.id("core/fire"))
      .withUniform("KothFire", UniformType.UNIFORM_BUFFER)
      .withSampler("PixelSampler")
      .withSampler("SceneSampler")
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(net.minecraft.client.render.VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final RenderPipeline[] SKY_SPACE = new RenderPipeline[]{buildSky("sky_space", 0), buildSky("sky_space", 1), buildSky("sky_space", 2)};
   private static final RenderPipeline[] SKY = new RenderPipeline[]{buildSky("sky", 0), buildSky("sky", 1), buildSky("sky", 2)};
   private static final RenderPipeline[] SKY_BODIES = new RenderPipeline[]{buildSky("sky_body", 0), buildSky("sky_body", 1), buildSky("sky_body", 2)};

   private RenderPipelines() {
   }

   public static RenderPipeline sky(int candidate) {
      return SKY[Math.clamp((long)candidate, 0, SKY.length - 1)];
   }

   public static RenderPipeline skySpace(int candidate) {
      return SKY_SPACE[Math.clamp((long)candidate, 0, SKY_SPACE.length - 1)];
   }

   public static RenderPipeline skyBodies(int candidate) {
      return SKY_BODIES[Math.clamp((long)candidate, 0, SKY_BODIES.length - 1)];
   }

   private static RenderPipeline buildSky(String name, int quality) {
      Builder withSampler = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + name + "_" + quality))
         .withVertexShader(KothBase.id(name.equals("sky_body") ? "core/sky_body" : "core/sky"))
         .withFragmentShader(KothBase.id("core/" + name))
         .withShaderDefine("QUALITY", quality)
         .withUniform("KothSky", UniformType.UNIFORM_BUFFER)
         .withSampler("NoiseSampler");
      switch (name) {
         case "sky_space":
            withSampler.withoutBlend();
            break;
         case "sky":
            withSampler.withUniform("Fog", UniformType.UNIFORM_BUFFER).withSampler("SpaceSampler").withBlend(BlendFunction.TRANSLUCENT);
            break;
         default:
            withSampler.withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA);
      }

      return withSampler.withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(net.minecraft.client.render.VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .build();
   }

   private static RenderPipeline afterglow(String text, boolean shouldWithBlend, boolean shouldWithShaderDefine) {
      Builder withVertexFormat = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + text))
         .withVertexShader(KothBase.id("core/afterglow"))
         .withFragmentShader(KothBase.id("core/afterglow"))
         .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
         .withUniform("Projection", UniformType.UNIFORM_BUFFER)
         .withUniform("Fog", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withCull(false)
         .withVertexFormat(net.minecraft.client.render.VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, DrawMode.QUADS);
      if (shouldWithShaderDefine) {
         withVertexFormat.withShaderDefine("EMISSIVE").withDepthWrite(false);
      } else {
         withVertexFormat.withUniform("Lighting", UniformType.UNIFORM_BUFFER).withSampler("Sampler2");
      }

      if (shouldWithBlend) {
         withVertexFormat.withBlend(BlendFunction.TRANSLUCENT);
      }

      return withVertexFormat.build();
   }

   private static RenderPipeline radiance(String text, String... samplers) {
      Builder withUniform = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + text))
         .withVertexShader(KothBase.id("core/radiance_rect"))
         .withFragmentShader(KothBase.id("core/" + text))
         .withUniform("KothRadiance", UniformType.UNIFORM_BUFFER)
         .withUniform("KothRadianceSlots", UniformType.UNIFORM_BUFFER);

      for (String sampler : samplers) {
         withUniform.withSampler(sampler);
      }

      if (text.equals("radiance_flood")) {
         withUniform.withUniform("RadianceStep", UniformType.UNIFORM_BUFFER);
      }

      if (text.equals("radiance")) {
         withUniform.withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA);
      } else {
         withUniform.withoutBlend();
      }

      return withUniform.withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(net.minecraft.client.render.VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .build();
   }

   private static RenderPipeline blur(String text) {
      return RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + text))
         .withVertexShader("core/screenquad")
         .withFragmentShader(KothBase.id("core/" + text))
         .withSampler("InSampler")
         .withUniform("BlurInfo", UniformType.UNIFORM_BUFFER)
         .withoutBlend()
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(net.minecraft.client.render.VertexFormats.EMPTY, DrawMode.TRIANGLES)
         .build();
   }
}
