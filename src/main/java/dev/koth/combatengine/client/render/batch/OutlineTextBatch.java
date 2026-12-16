package dev.koth.combatengine.client.render.batch;

import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.buffer.BufferAccess;
import dev.koth.combatengine.client.gfx.buffer.BufferInfo;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.RenderPass;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipeline;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipelineInfo;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.vertex.VertexFormat;
import dev.koth.combatengine.client.render.NativeMemoryWrites;
import dev.koth.combatengine.client.render.font.GlyphAtlas;
import dev.koth.combatengine.client.render.font.GlyphCoverageGrid;

public class OutlineTextBatch implements RenderBatch {
   private static final int STRIDE = 32;
   private static final int VERTEX_USAGE = 1;
   private static final int VERTEX_STAGE = 1;
   private static final int FRAGMENT_STAGE = 2;
   private static final String SHADER = "shaders/wgsl/slug_text.wgsl";
   private final RenderDevice device;
   private final Buffer cameraUniforms;
   private final GraphicsPipeline pipeline;
   private final GlyphAtlas atlas;
   private Buffer instances;
   private int capacity = 1024;
   private int firstInstance;
   private int pendingCount;

   public OutlineTextBatch(RenderDevice device, Buffer cameraUniforms) {
      this.device = device;
      this.cameraUniforms = cameraUniforms;
      this.atlas = new GlyphAtlas(device);
      GraphicsPipelineInfo info = new GraphicsPipelineInfo(device, "shaders/wgsl/slug_text.wgsl")
         .vertexAttribute(0, VertexFormat.Float2)
         .vertexAttribute(1, VertexFormat.Float2)
         .vertexAttribute(2, VertexFormat.Int2)
         .vertexAttribute(3, VertexFormat.Int)
         .vertexAttribute(4, VertexFormat.Float);
      this.pipeline = device.createGraphicsPipeline(info);
      this.instances = device.createBuffer(BufferInfo.builder().usage(1).size(32L * this.capacity).dynamic(true).mapped(true).build());
   }

   public float draw(int fontOrdinal, CharSequence text, float x, float y, float size, int color, float depth) {
      GlyphCoverageGrid font = this.atlas.font(fontOrdinal);
      float lineStart = x;
      float baseline = y + font.ascent * size;
      int previous = -1;

      for (int index = 0; index < text.length(); index++) {
         char character = text.charAt(index);
         if (character == '\n') {
            x = lineStart;
            baseline += font.lineHeight * size;
            previous = -1;
         } else {
            int glyph = font.indexOf(character);
            if (glyph >= 0) {
               if (font.kerningAdvances != null && previous >= 0) {
                  x += font.kerningAdvances[previous][glyph] * size;
               }

               previous = glyph;
               if (!font.hasOutline[glyph]) {
                  x += font.advanceWidths[glyph] * size;
               } else {
                  if (this.firstInstance + this.pendingCount >= this.capacity) {
                     this.grow();
                  }

                  long address = this.instances.mappedAddress() + (this.firstInstance + this.pendingCount) * 32L;
                  NativeMemoryWrites.putFloat2(address, x + font.glyphOffsets[0][glyph] * size, baseline - font.glyphOffsets[1][glyph] * size);
                  NativeMemoryWrites.putFloat2(address + 8L, font.glyphSizes[0][glyph] * size, font.glyphSizes[1][glyph] * size);
                  NativeMemoryWrites.putInt2(address + 16L, font.coverageBandReferences[0][glyph], font.coverageBandReferences[1][glyph]);
                  NativeMemoryWrites.putInt(address + 24L, color);
                  NativeMemoryWrites.putFloat(address + 28L, depth);
                  this.pendingCount++;
                  x += font.advanceWidths[glyph] * size;
               }
            }
         }
      }

      return x;
   }

   public float fontHeight(int fontOrdinal, float size) {
      return this.atlas.font(fontOrdinal).lineHeight * size;
   }

   public float measureText(int fontOrdinal, CharSequence text, float size) {
      GlyphCoverageGrid font = this.atlas.font(fontOrdinal);
      float width = 0.0F;
      float maximum = 0.0F;
      int previous = -1;

      for (int index = 0; index < text.length(); index++) {
         char character = text.charAt(index);
         if (character == '\n') {
            maximum = Math.max(maximum, width);
            width = 0.0F;
            previous = -1;
         } else {
            int glyph = font.indexOf(character);
            if (glyph >= 0) {
               if (font.kerningAdvances != null && previous >= 0) {
                  width += font.kerningAdvances[previous][glyph] * size;
               }

               previous = glyph;
               width += font.advanceWidths[glyph] * size;
            }
         }
      }

      return Math.max(maximum, width);
   }

   public float advanceX(int fontOrdinal, CharSequence text, float x, float size) {
      GlyphCoverageGrid font = this.atlas.font(fontOrdinal);
      float lineStart = x;
      int previous = -1;

      for (int index = 0; index < text.length(); index++) {
         char character = text.charAt(index);
         if (character == '\n') {
            x = lineStart;
            previous = -1;
         } else {
            int glyph = font.indexOf(character);
            if (glyph >= 0) {
               if (font.kerningAdvances != null && previous >= 0) {
                  x += font.kerningAdvances[previous][glyph] * size;
               }

               previous = glyph;
               x += font.advanceWidths[glyph] * size;
            }
         }
      }

      return x;
   }

   private void grow() {
      this.capacity *= 2;
      this.instances = this.device.reallocateMappedBuffer(this.instances, 32L * this.capacity, (this.firstInstance + this.pendingCount) * 32L);
   }

   @Override
   public void reset() {
      this.firstInstance = 0;
      this.pendingCount = 0;
   }

   @Override
   public void prepare(CommandEncoder commands) {
      commands.transitionTexture(this.atlas.curvesTexture.views[0], 2, TextureInfo.TextureAccess.SAMPLED, TextureInfo.TextureLayout.SHADER_READ_ONLY);
      commands.transitionTexture(this.atlas.bandTableTexture.views[0], 2, TextureInfo.TextureAccess.SAMPLED, TextureInfo.TextureLayout.SHADER_READ_ONLY);
      commands.transitionTexture(this.atlas.bandIndicesTexture.views[0], 2, TextureInfo.TextureAccess.SAMPLED, TextureInfo.TextureLayout.SHADER_READ_ONLY);
      commands.transitionBuffer(this.instances.wholeSlice(), 1, BufferAccess.VERTEX_READ);
   }

   @Override
   public void draw(CommandEncoder commands, RenderPass pass) {
      if (this.pendingCount != 0) {
         pass.setPipeline(this.pipeline);
         pass.setVertexBuffer(this.instances.slice(this.firstInstance * 32L, this.pendingCount * 32L));
         pass.setBuffer(0, this.cameraUniforms.wholeSlice());
         pass.setTexture(1, this.atlas.curvesTexture.views[0]);
         pass.setTexture(2, this.atlas.bandTableTexture.views[0]);
         pass.setTexture(3, this.atlas.bandIndicesTexture.views[0]);
         pass.draw(4, this.pendingCount, 0);
         this.firstInstance = this.firstInstance + this.pendingCount;
         this.pendingCount = 0;
      }
   }

   @Override
   public void destroy() {
      this.pipeline.destroy();
      this.device.release(this.instances);
      this.atlas.destroy(this.device);
   }
}
