package dev.koth.engine.skylyrics;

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
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;

/** Draws the {@link WorldLyricsPage}s: one texture and one draw call per line. */
@Environment(EnvType.CLIENT)
public final class WorldLyricsRenderer {
   /** Vertex layout written by {@link WorldLyricsPage#write}. */
   private static final VertexFormat FORMAT = VertexFormat.builder()
      .add("Position", VertexFormatElement.POSITION).add("UV0", VertexFormatElement.UV0).add("Color", VertexFormatElement.COLOR)
      .add("UV1", VertexFormatElement.UV1).add("UV2", VertexFormatElement.UV2).build();
   private static final RenderPipeline BEHIND_BLOCKS = pipeline("world_lyrics", DepthTestFunction.LEQUAL_DEPTH_TEST);
   private static final RenderPipeline THROUGH_WALLS = pipeline("world_lyrics_through", DepthTestFunction.NO_DEPTH_TEST);
   private static final int FRAMES = 3, MAX_QUADS = 8192;
   private final GpuBuffer[] buffers = new GpuBuffer[FRAMES];
   private final Map<WorldLyricsText, SkyTexture> textures = new IdentityHashMap<>();
   private final List<Run> runs = new ArrayList<>();
   private ByteBuffer data;
   private int frame, serial;

   private record Run(SkyTexture texture, int first, int count) {
   }

   private static RenderPipeline pipeline(String name, DepthTestFunction depth) {
      return RenderPipeline.builder(new Snippet[]{RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET})
         .withLocation(Identifier.of("kothfx", "pipeline/" + name))
         .withVertexShader(Identifier.of("kothfx", "core/world_lyrics"))
         .withFragmentShader(Identifier.of("kothfx", "core/world_lyrics"))
         .withSampler("Sampler0")
         .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
         .withDepthWrite(false)
         .withDepthTestFunction(depth)
         .withCull(false)
         .withVertexFormat(FORMAT, DrawMode.QUADS)
         .build();
   }

   /** Pages back to front. Song time in ms, now in seconds. */
   public void draw(List<WorldLyricsPage> pages, Vec3d eye, double song, double now, float linger, int argb, float opacity, int light, float glow, boolean throughWalls) {
      if (this.data == null) {
         this.data = BufferUtils.createByteBuffer(MAX_QUADS * WorldLyricsPage.QUAD_BYTES);
      }
      this.data.clear();
      this.runs.clear();
      int quads = 0;
      for (WorldLyricsPage page : pages) {
         if (page.gone() || quads + page.mostQuads() > MAX_QUADS) {
            continue;
         }
         int added = page.write(this.data, eye.x, eye.y, eye.z, song, now, linger, argb, opacity, light, glow);
         if (added > 0) {
            this.runs.add(new Run(this.textures.computeIfAbsent(page.text, this::upload), quads, added));
            quads += added;
         }
      }
      if (quads == 0) {
         return;
      }
      this.frame = (this.frame + 1) % FRAMES;
      GpuBuffer buffer = this.buffers[this.frame];
      if (buffer == null || buffer.isClosed()) {
         buffer = this.buffers[this.frame] = RenderSystem.getDevice()
            .createBuffer(() -> "KOTH world lyrics", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, (long)MAX_QUADS * WorldLyricsPage.QUAD_BYTES);
      }
      int bytes = this.data.position();
      this.data.flip();
      RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(0L, bytes), this.data);
      RenderSystem.ShapeIndexBuffer order = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
      GpuBuffer indices = order.getIndexBuffer(quads * 6);
      GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
         .write(RenderSystem.getModelViewMatrix(), new Vector4f(1, 1, 1, 1), new Vector3f(), new Matrix4f());
      Framebuffer target = MinecraftClient.getInstance().getFramebuffer();
      try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KOTH world lyrics",
         target.getColorAttachmentView(), OptionalInt.empty(), target.getDepthAttachmentView(), OptionalDouble.empty())) {
         pass.setPipeline(throughWalls ? THROUGH_WALLS : BEHIND_BLOCKS);
         RenderSystem.bindDefaultUniforms(pass);
         pass.setUniform("DynamicTransforms", transforms);
         pass.setVertexBuffer(0, buffer);
         pass.setIndexBuffer(indices, order.getIndexType());
         for (Run run : this.runs) {
            pass.bindTexture("Sampler0", run.texture.view(), run.texture.sampler());
            pass.drawIndexed(0, run.first * 6, run.count * 6, 1);
         }
      }
   }

   private SkyTexture upload(WorldLyricsText text) {
      return SkyTexture.upload("world_lyrics_" + this.serial++, text.atlasWidth, text.atlasHeight, text.levels);
   }

   /** Lets go of the textures no page in {@code pages} uses. */
   public void keep(List<WorldLyricsPage> pages) {
      this.textures.entrySet().removeIf(entry -> {
         for (WorldLyricsPage page : pages) {
            if (page.text == entry.getKey()) {
               return false;
            }
         }
         entry.getValue().close();
         return true;
      });
   }

   public void close() {
      this.textures.values().forEach(SkyTexture::close);
      this.textures.clear();
      for (int i = 0; i < FRAMES; i++) {
         if (this.buffers[i] != null) {
            this.buffers[i].close();
            this.buffers[i] = null;
         }
      }
      this.data = null;
   }
}
