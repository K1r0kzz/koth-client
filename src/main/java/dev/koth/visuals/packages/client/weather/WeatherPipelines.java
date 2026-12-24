package dev.koth.visuals.packages.client.weather;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.render.VertexFormats;
import net.minecraft.client.gl.UniformType;

final class WeatherPipelines {
   static final RenderPipeline PARTICLES = RenderPipeline.builder(new Snippet[0])
      .withLocation(
         KothBase.id("pipeline/weather_particles")
      )
      .withVertexShader(
         KothBase.id("core/weather_particles")
      )
      .withFragmentShader(
         KothBase.id("core/weather_particles")
      )
      .withUniform(
         "DynamicTransforms", UniformType.UNIFORM_BUFFER
      )
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("Fog", UniformType.UNIFORM_BUFFER)
      .withUniform(
         "KothWeatherParticles", UniformType.UNIFORM_BUFFER
      )
      .withSampler("DepthSampler")
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.AMBIENCE, DrawMode.QUADS)
      .build();
   static final RenderPipeline PARTICLES_MASKED = RenderPipeline.builder(new Snippet[0])
      .withLocation(
         KothBase.id(
            "pipeline/weather_particles_masked"
         )
      )
      .withVertexShader(
         KothBase.id("core/weather_particles")
      )
      .withFragmentShader(
         KothBase.id("core/weather_particles")
      )
      .withShaderDefine("MASKED")
      .withUniform(
         "DynamicTransforms", UniformType.UNIFORM_BUFFER
      )
      .withUniform("Projection", UniformType.UNIFORM_BUFFER)
      .withUniform("Fog", UniformType.UNIFORM_BUFFER)
      .withUniform(
         "KothWeatherParticles", UniformType.UNIFORM_BUFFER
      )
      .withSampler("DepthSampler")
      .withSampler("HandMaskSampler")
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.AMBIENCE, DrawMode.QUADS)
      .build();

   private WeatherPipelines() {
   }
}
