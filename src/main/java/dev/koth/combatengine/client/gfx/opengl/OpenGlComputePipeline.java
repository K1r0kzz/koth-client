package dev.koth.combatengine.client.gfx.opengl;

import dev.koth.combatengine.client.gfx.pipeline.ComputePipeline;
import dev.koth.combatengine.client.gfx.pipeline.ComputePipelineInfo;
import dev.koth.combatengine.client.gfx.shader.ResourceBindingKind;
import dev.koth.combatengine.client.gfx.shader.ShaderResourceLayout;
import dev.koth.combatengine.client.gfx.shader.ShaderStage;
import dev.koth.combatengine.client.gfx.shader.glsl.GlslOptions;
import dev.koth.combatengine.client.gfx.shader.glsl.GlslPipelineOptions;
import dev.koth.combatengine.client.gfx.shader.glsl.GlslWriter;
import dev.koth.combatnative.natives.NativeModuleInfo;
import dev.koth.combatnative.natives.NativeValidator;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.opengl.GL20C;

class OpenGlComputePipeline extends ComputePipeline {
   private final int programId;
   final int[] textureUnits;
   final int[] samplerUnits;
   final int[] unitCounts;
   final ResourceBindingKind[] bindingKinds;
   final List<PushConstantUniform> pushConstantUniforms = new ArrayList<>();

   public OpenGlComputePipeline(OpenGlDevice device, ComputePipelineInfo info) {
      super(info);

      String source;
      GlslWriter writer;
      try (NativeModuleInfo validated = new NativeValidator(63, 68619L).validate(info.Module)) {
         GlslOptions options = new GlslOptions();
         options.version = device.glslVersion;
         GlslPipelineOptions pipelineOptions = new GlslPipelineOptions();
         pipelineOptions.stage = ShaderStage.Compute;
         pipelineOptions.entryPoint = "cs_main";
         writer = new GlslWriter(options, pipelineOptions);
         source = writer.write(info.Module, validated);
      }

      int shader = OpenGlShaderCompiler.compileShader(37305, source);
      this.programId = GL20C.glCreateProgram();
      GL20C.glAttachShader(this.programId, shader);
      GL20C.glLinkProgram(this.programId);
      if (GL20C.glGetProgrami(this.programId, 35714) == 0) {
         String log = GL20C.glGetProgramInfoLog(this.programId);
         GL20C.glDeleteProgram(this.programId);
         GL20C.glDeleteShader(shader);
         throw new RuntimeException("GL compute program link failed: " + log);
      } else {
         GL20C.glDetachShader(this.programId, shader);
         GL20C.glDeleteShader(shader);
         ShaderResourceLayout layout = ShaderResourceLayout.reflect(info.Module);
         int count = layout.bindingKinds().length;
         this.textureUnits = new int[count];
         this.samplerUnits = new int[count];
         this.unitCounts = new int[count];
         this.bindingKinds = layout.bindingKinds();
         int[] allocatedUnits = OpenGlShaderCompiler.allocateTextureUnits(layout);
         GL20C.glUseProgram(this.programId);
         OpenGlShaderCompiler.bindUniformBlocks(this.programId, layout);
         OpenGlShaderCompiler.bindTextureUniforms(
            this.programId, writer.reflection, layout, allocatedUnits, this.textureUnits, this.samplerUnits, this.unitCounts
         );
         OpenGlShaderCompiler.resolvePushConstantUniforms(this.programId, this.pushConstantUniforms, writer.reflection);
         GL20C.glUseProgram(0);
      }
   }

   public void bind() {
      OpenGlPipelineOperations.bindComputeProgram(this.programId);
   }

   public void dispatch(int x, int y, int z) {
      OpenGlPipelineOperations.dispatchCompute(x, y, z);
   }

   @Override
   public void destroy() {
      OpenGlPipelineOperations.deleteComputeProgram(this.programId);
   }
}
