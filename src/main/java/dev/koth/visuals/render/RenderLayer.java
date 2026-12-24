package dev.koth.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import java.nio.ByteBuffer;
import org.joml.Matrix4f;

final class RenderLayer {
   final String label;
   final QuadBuffer quads = new QuadBuffer();
   final Canvas canvas = new Canvas(this.quads);
   final Matrix4f projection = new Matrix4f();
   final Renderer.FrameStats stats = new Renderer.FrameStats();
   float userScale = 1.0F;
   float pixelScale = 1.0F;
   boolean open;
   GpuBuffer vertexBuffer;
   GpuBuffer frameUniforms;
   ByteBuffer frameStaging;

   RenderLayer(String text) {
      this.label = text;
   }
}
