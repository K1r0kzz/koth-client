package dev.koth.combatengine.client.gfx.opengl;

import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipeline;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipelineInfo;
import dev.koth.combatengine.client.gfx.shader.ShaderResourceLayout;
import dev.koth.combatengine.client.gfx.shader.ShaderStage;
import dev.koth.combatengine.client.gfx.shader.glsl.GlslOptions;
import dev.koth.combatengine.client.gfx.shader.glsl.GlslPipelineOptions;
import dev.koth.combatengine.client.gfx.shader.glsl.GlslWriter;
import dev.koth.combatengine.client.gfx.vertex.VertexFormat;
import dev.koth.combatnative.natives.NativeModuleInfo;
import dev.koth.combatnative.natives.NativeValidator;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.opengl.GL42C;
import org.lwjgl.opengl.GL43C;

public class OpenGlGraphicsPipeline extends GraphicsPipeline {
   private final int programId;
   private final int vertexArrayId;
   public final int[] textureUnits;
   public final int[] samplerUnits;
   public final int[] unitCounts;
   public final List<PushConstantUniform> pushConstantUniforms = new ArrayList<>();
   private int flipUniformLocation;

   public OpenGlGraphicsPipeline(OpenGlDevice device, GraphicsPipelineInfo info) {
      super(info);

      GlslWriter vertexWriter;
      GlslWriter fragmentWriter;
      String vertexSource;
      String fragmentSource;
      try (NativeModuleInfo validated = new NativeValidator(63, 68619L).validate(info.Module)) {
         GlslOptions options = new GlslOptions();
         options.version = device.glslVersion;
         GlslPipelineOptions vertexOptions = new GlslPipelineOptions();
         vertexOptions.stage = ShaderStage.Vertex;
         vertexOptions.entryPoint = "vs_main";
         vertexWriter = new GlslWriter(options, vertexOptions);
         vertexSource = vertexWriter.write(info.Module, validated);
         GlslPipelineOptions fragmentOptions = new GlslPipelineOptions();
         fragmentOptions.stage = ShaderStage.Fragment;
         fragmentOptions.entryPoint = "fs_main";
         fragmentWriter = new GlslWriter(options, fragmentOptions);
         fragmentSource = fragmentWriter.write(info.Module, validated);
      }

      vertexSource = patchVertexShader(vertexSource);
      int vertexShader = OpenGlShaderCompiler.compileShader(35633, vertexSource);
      int fragmentShader = OpenGlShaderCompiler.compileShader(35632, fragmentSource);
      this.programId = GL33C.glCreateProgram();
      GL33C.glAttachShader(this.programId, vertexShader);
      GL33C.glAttachShader(this.programId, fragmentShader);
      GL33C.glLinkProgram(this.programId);
      if (GL33C.glGetProgrami(this.programId, 35714) == 0) {
         String log = GL33C.glGetProgramInfoLog(this.programId);
         GL33C.glDeleteProgram(this.programId);
         GL33C.glDeleteShader(vertexShader);
         GL33C.glDeleteShader(fragmentShader);
         throw new RuntimeException("GL program link failed: " + log);
      } else {
         GL33C.glDetachShader(this.programId, vertexShader);
         GL33C.glDetachShader(this.programId, fragmentShader);
         GL33C.glDeleteShader(vertexShader);
         GL33C.glDeleteShader(fragmentShader);
         this.vertexArrayId = GL33C.glGenVertexArrays();
         GL33C.glBindVertexArray(this.vertexArrayId);
         GL33C.glBindVertexArray(0);
         ShaderResourceLayout layout = ShaderResourceLayout.reflect(info.Module);
         int count = layout.bindingKinds().length;
         this.textureUnits = new int[count];
         this.samplerUnits = new int[count];
         this.unitCounts = new int[count];
         int[] allocatedUnits = OpenGlShaderCompiler.allocateTextureUnits(layout);
         GL33C.glUseProgram(this.programId);
         OpenGlShaderCompiler.bindUniformBlocks(this.programId, layout);
         OpenGlShaderCompiler.bindTextureUniforms(
            this.programId, vertexWriter.reflection, layout, allocatedUnits, this.textureUnits, this.samplerUnits, this.unitCounts
         );
         OpenGlShaderCompiler.bindTextureUniforms(
            this.programId, fragmentWriter.reflection, layout, allocatedUnits, this.textureUnits, this.samplerUnits, this.unitCounts
         );
         OpenGlShaderCompiler.resolvePushConstantUniforms(this.programId, this.pushConstantUniforms, vertexWriter.reflection);
         OpenGlShaderCompiler.resolvePushConstantUniforms(this.programId, this.pushConstantUniforms, fragmentWriter.reflection);
         this.flipUniformLocation = GL33C.glGetUniformLocation(this.programId, "_chimera_flip");
         GL33C.glUseProgram(0);
      }
   }

   private static String patchVertexShader(String source) {
      int directivesEnd = 0;

      while (source.startsWith("#", directivesEnd)) {
         directivesEnd = source.indexOf(10, directivesEnd) + 1;
      }

      int insertion = source.lastIndexOf("return;");
      if (insertion < 0) {
         insertion = source.lastIndexOf(125);
      }

      return source.substring(0, directivesEnd)
         + "uniform float _chimera_flip;\n"
         + source.substring(directivesEnd, insertion)
         + "gl_Position.y *= _chimera_flip;\n"
         + source.substring(insertion);
   }

   public void bind(OpenGlRenderPass pass) {
      GL33C.glUseProgram(this.programId);
      GL33C.glBindVertexArray(this.vertexArrayId);
      if (this.flipUniformLocation >= 0) {
         GL33C.glUniform1f(this.flipUniformLocation, pass.isYFlipped() ? 1.0F : -1.0F);
      }

      pass.setBlendEnabled(this.info.blendEnabled);
      pass.setCullEnabled(this.info.cullEnabled);
      pass.setDepthTestEnabled(this.info.depthTestEnabled);
      pass.setDepthWriteEnabled(this.info.depthTestEnabled && this.info.depthWriteEnabled);
      pass.setBlendMode(this.info.blendMode);
      pass.setCullFace(this.info.cullFace);
      pass.setDepthCompare(this.info.depthCompare);
      pass.setFrontFace(this.info.frontFace);
      pass.setLineWidth(this.info.lineWidth);
   }

   public void setVertexBufferPointer(long offset) {
      for (VertexFormat.VertexAttribute attribute : this.info.vertexAttributes) {
         VertexFormat format = attribute.format();

         int type = switch (format.kind) {
            case Float -> 5126;
            case Int -> 5124;
         };
         GL33C.glEnableVertexAttribArray(attribute.location());
         GL33C.glVertexAttribDivisor(attribute.location(), this.info.vertexStepMode == VertexFormat.VertexStepMode.INSTANCE ? 1 : 0);
         if (format.kind == VertexFormat.VertexScalarKind.Float) {
            GL33C.glVertexAttribPointer(attribute.location(), format.components, type, false, this.info.vertexStride, offset + attribute.offset());
         } else {
            GL33C.glVertexAttribIPointer(attribute.location(), format.components, type, this.info.vertexStride, offset + attribute.offset());
         }
      }
   }

   public boolean isInstanced() {
      return this.info.vertexStepMode == VertexFormat.VertexStepMode.INSTANCE;
   }

   public int vertexStride() {
      return this.info.vertexStride;
   }

   public void draw(int count, int instances, int first, int baseInstance) {
      int topology = glTopology(this.info.topology);
      if (this.info.vertexStepMode == VertexFormat.VertexStepMode.INSTANCE) {
         if (baseInstance != 0) {
            GL42C.glDrawArraysInstancedBaseInstance(topology, first, count, instances, baseInstance);
            return;
         }

         GL33C.glDrawArraysInstanced(topology, first, count, instances);
      } else {
         GL33C.glDrawArrays(topology, first, count);
      }
   }

   public void drawIndexed(int count, int instances, long offset) {
      int topology = glTopology(this.info.topology);
      if (this.info.vertexStepMode == VertexFormat.VertexStepMode.INSTANCE) {
         GL33C.glDrawElementsInstanced(topology, count, 5125, offset, instances);
      } else {
         GL33C.glDrawElements(topology, count, 5125, offset);
      }
   }

   public void drawIndirect(long offset, int count, int stride) {
      GL43C.glMultiDrawArraysIndirect(glTopology(this.info.topology), offset, count, stride);
   }

   private static int glTopology(GraphicsPipelineInfo.PrimitiveTopology topology) {
      return switch (topology) {
         case POINT_LIST -> 0;
         case LINE_LIST -> 1;
         case LINE_STRIP -> 3;
         case TRIANGLE_LIST -> 4;
         case TRIANGLE_STRIP -> 5;
         case TRIANGLE_FAN -> 6;
      };
   }

   @Override
   public void destroy() {
      OpenGlPipelineOperations.deleteGraphicsPipeline(this.vertexArrayId, this.programId);
   }
}
