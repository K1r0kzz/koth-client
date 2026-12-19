package dev.koth.addon.fx.module.impl.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;

/** Draws a {@link HitParticleField} in one call: all its quads go into one vertex buffer per frame. */
@Environment(EnvType.CLIENT)
final class HitParticleRenderer {
   /** Vertex layout written by {@link HitParticleField#write}. */
   private static final VertexFormat FORMAT = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION).add("UV0", VertexFormatElement.UV0).add("Color", VertexFormatElement.COLOR)
      .add("UV1", VertexFormatElement.UV1).add("UV2", VertexFormatElement.UV2).build();
   private static final RenderPipeline BEHIND_BLOCKS = pipeline("hit_particle", DepthTestFunction.LEQUAL_DEPTH_TEST);
   private static final RenderPipeline THROUGH_WALLS = pipeline("hit_particle_through", DepthTestFunction.NO_DEPTH_TEST);
   /** The graphics card may still read the buffer of the frame before, so three take turns. */
   private static final int FRAMES = 3;
   private final GpuBuffer[] buffers = new GpuBuffer[FRAMES];
   private final HitParticleField.View view = new HitParticleField.View();
   private ByteBuffer data;
   private int frame;

   private static RenderPipeline pipeline(String name, DepthTestFunction depth) {
      return RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("kothfx", "pipeline/" + name))
         .withVertexShader(Identifier.of("kothfx", "core/hit_particle"))
         .withFragmentShader(Identifier.of("kothfx", "core/hit_particle"))
         .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
         .withDepthWrite(false)
         .withDepthTestFunction(depth)
         .withCull(false)
         .withVertexFormat(FORMAT, DrawMode.QUADS)
         .build();
   }

   void draw(HitParticleField field, boolean throughWalls) {
      if (field.count() == 0) {
         return;
      }
      MinecraftClient mc = MinecraftClient.getInstance();
      Framebuffer target = mc.getFramebuffer();
      Camera camera = mc.gameRenderer.getCamera();
      Vec3d eye = camera.getCameraPos();
      Vector3fc look = camera.getHorizontalPlane(), up = camera.getVerticalPlane(), left = camera.getDiagonalPlane();
      HitParticleField.View v = this.view;
      v.x = eye.x;
      v.y = eye.y;
      v.z = eye.z;
      v.lookX = look.x();
      v.lookY = look.y();
      v.lookZ = look.z();
      v.upX = up.x();
      v.upY = up.y();
      v.upZ = up.z();
      v.rightX = -left.x();
      v.rightY = -left.y();
      v.rightZ = -left.z();
      v.pixel = (float)(2 * Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2) / Math.max(1, target.textureHeight));

      if (this.data == null) {
         this.data = BufferUtils.createByteBuffer(HitParticleField.CAPACITY * HitParticleField.QUAD_BYTES);
      }
      int quads = field.write(this.data, v);
      if (quads == 0) {
         return;
      }
      this.frame = (this.frame + 1) % FRAMES;
      GpuBuffer buffer = this.buffers[this.frame];
      if (buffer == null || buffer.isClosed()) {
         buffer = this.buffers[this.frame] = RenderSystem.getDevice().createBuffer(() -> "KothVisuals hit particles", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
            (long)HitParticleField.CAPACITY * HitParticleField.QUAD_BYTES);
      }
      int bytes = quads * HitParticleField.QUAD_BYTES, indices = quads * 6;
      this.data.clear().limit(bytes);
      RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(0L, bytes), this.data);
      this.data.clear();
      RenderSystem.ShapeIndexBuffer order = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
      GpuBuffer indexBuffer = order.getIndexBuffer(indices);
      GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), new Vector4f(1, 1, 1, 1), new Vector3f(), new Matrix4f());
      try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
         .createRenderPass(() -> "KothVisuals hit particles", target.getColorAttachmentView(), OptionalInt.empty(), target.getDepthAttachmentView(), OptionalDouble.empty())) {
         pass.setPipeline(throughWalls ? THROUGH_WALLS : BEHIND_BLOCKS);
         RenderSystem.bindDefaultUniforms(pass);
         pass.setUniform("DynamicTransforms", transforms);
         pass.setVertexBuffer(0, buffer);
         pass.setIndexBuffer(indexBuffer, order.getIndexType());
         pass.drawIndexed(0, 0, indices, 1);
      }
   }

   void close() {
      for (int i = 0; i < FRAMES; i++) {
         if (this.buffers[i] != null) {
            this.buffers[i].close();
            this.buffers[i] = null;
         }
      }
      this.data = null;
   }
}
