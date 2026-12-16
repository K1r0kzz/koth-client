package dev.koth.combatengine.client.gfx.pipeline;

import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.shader.wgsl.WgslParser;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.vertex.VertexFormat;
import dev.koth.combatnative.natives.NativeModule;
import java.util.ArrayList;
import java.util.List;

public final class GraphicsPipelineInfo {
   public final NativeModule Module;
   public final List<VertexFormat.VertexAttribute> vertexAttributes = new ArrayList<>();
   public int vertexStride;
   public int pushConstantBytes;
   public boolean cullEnabled;
   public boolean depthTestEnabled = true;
   public boolean depthWriteEnabled = true;
   public boolean blendEnabled = true;
   public float lineWidth = 1.0F;
   public TextureInfo.TextureFormat colorFormat = TextureInfo.TextureFormat.BGRA8Unorm;
   public TextureInfo.TextureFormat depthFormat;
   public GraphicsPipelineInfo.PrimitiveTopology topology = GraphicsPipelineInfo.PrimitiveTopology.TRIANGLE_STRIP;
   public GraphicsPipelineInfo.DepthCompare depthCompare;
   public GraphicsPipelineInfo.BlendMode blendMode = GraphicsPipelineInfo.BlendMode.SRC_ALPHA;
   public GraphicsPipelineInfo.CullFace cullFace = GraphicsPipelineInfo.CullFace.BACK;
   public GraphicsPipelineInfo.FrontFace frontFace;
   public VertexFormat.VertexStepMode vertexStepMode = VertexFormat.VertexStepMode.INSTANCE;

   public GraphicsPipelineInfo(RenderDevice device, String shaderResource) {
      this.Module = WgslParser.parseSource(device.resourceLoader.loadText(shaderResource));
      this.depthFormat = device.depthFormat();
      this.depthCompare = device.NativeCapabilities().reversedDepth()
         ? GraphicsPipelineInfo.DepthCompare.GREATER_OR_EQUAL
         : GraphicsPipelineInfo.DepthCompare.LESS_OR_EQUAL;
      this.frontFace = GraphicsPipelineInfo.FrontFace.COUNTER_CLOCKWISE;
   }

   public GraphicsPipelineInfo vertexAttribute(int location, VertexFormat format) {
      switch (format) {
         case Mat2:
            this.appendVertexAttributes(location, VertexFormat.Float2, 2);
            break;
         case Mat3:
            this.appendVertexAttributes(location, VertexFormat.Float3, 3);
            break;
         case Mat4:
            this.appendVertexAttributes(location, VertexFormat.Float4, 4);
            break;
         default:
            this.vertexAttributes.add(new VertexFormat.VertexAttribute(location, format, this.vertexStride));
            this.vertexStride = this.vertexStride + format.bytes;
      }

      return this;
   }

   private void appendVertexAttributes(int location, VertexFormat format, int columns) {
      for (int column = 0; column < columns; column++) {
         this.vertexAttributes.add(new VertexFormat.VertexAttribute(location + column, format, this.vertexStride));
         this.vertexStride = this.vertexStride + format.bytes;
      }
   }

   public GraphicsPipelineInfo vertexStepMode(VertexFormat.VertexStepMode mode) {
      this.vertexStepMode = mode;
      return this;
   }

   public static enum BlendMode {
      ADDITIVE,
      SRC_ALPHA,
      PREMULTIPLIED_ALPHA;
   }

   public static enum CullFace {
      FRONT,
      BACK;
   }

   public static enum DepthCompare {
      LESS_OR_EQUAL,
      GREATER_OR_EQUAL;
   }

   public static enum FrontFace {
      CLOCKWISE,
      COUNTER_CLOCKWISE;
   }

   public static enum PrimitiveTopology {
      POINT_LIST,
      LINE_LIST,
      LINE_STRIP,
      TRIANGLE_LIST,
      TRIANGLE_STRIP,
      TRIANGLE_FAN;
   }
}
