package dev.koth.visuals.render;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.texture.NativeImage.Format;
import org.lwjgl.system.MemoryUtil;

public final class GlyphAtlas implements AutoCloseable {
   static final int SIZE = 2048;
   private static final int GUTTER = 1;
   private static final int SHELF_STEP = 8;
   private final List<GlyphAtlas.Atlas> pages = new ArrayList<>();
   private final ConcurrentLinkedQueue<GlyphAtlas.Slot> pending = new ConcurrentLinkedQueue<>();
   private int uploadedGlyphs;

   void enqueue(Glyph glyph, GlyphRasterizer.Raster rasterize) {
      this.pending.add(new GlyphAtlas.Slot(glyph, rasterize));
   }

   public void flushUploads() {
      if (!this.pending.isEmpty()) {
         CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
         ByteBuffer memAlloc = null;

         GlyphAtlas.Slot slot;
         try {
            while ((slot = this.pending.poll()) != null) {
               GlyphRasterizer.Raster raster = slot.field();
               GlyphAtlas.Atlas allocate = this.allocate(raster.width(), raster.height());
               int[] lastSlot = allocate.lastSlot;
               int width = raster.width() * raster.height();
               if (memAlloc == null || memAlloc.capacity() < width) {
                  if (memAlloc != null) {
                     MemoryUtil.memFree(memAlloc);
                  }

                  memAlloc = MemoryUtil.memAlloc(Math.max(width, 16384));
               }

               memAlloc.clear();
               memAlloc.put(raster.data(), 0, width).flip();
               commandEncoder.writeToTexture(allocate.texture, memAlloc, Format.LUMINANCE, 0, 0, lastSlot[0], lastSlot[1], raster.width(), raster.height());
               Glyph glyph = slot.glyph();
               glyph.page = allocate.view;
               glyph.u0 = lastSlot[0] / 2048.0F;
               glyph.v0 = lastSlot[1] / 2048.0F;
               glyph.u1 = (lastSlot[0] + raster.width()) / 2048.0F;
               glyph.v1 = (lastSlot[1] + raster.height()) / 2048.0F;
               glyph.state = 1;
               this.uploadedGlyphs++;
            }
         } finally {
            if (memAlloc != null) {
               MemoryUtil.memFree(memAlloc);
            }
         }
      }
   }

   public GpuSampler sampler() {
      return RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
   }

   public int glyphCount() {
      return this.uploadedGlyphs;
   }

   public int pageCount() {
      return this.pages.size();
   }

   private GlyphAtlas.Atlas allocate(int width, int height) {
      for (GlyphAtlas.Atlas page : this.pages) {
         if (page.tryPlace(width, height)) {
            return page;
         }
      }

      GlyphAtlas.Atlas atlas = new GlyphAtlas.Atlas(this.pages.size());
      this.pages.add(atlas);
      if (!atlas.tryPlace(width, height)) {
         throw new IllegalStateException("Glyph of " + width + "x" + height + " does not fit an empty atlas page");
      } else {
         return atlas;
      }
   }

   @Override
   public void close() {
      for (GlyphAtlas.Atlas atlas : this.pages) {
         atlas.view.close();
         atlas.texture.close();
      }

      this.pages.clear();
   }

   private record Slot(Glyph glyph, GlyphRasterizer.Raster field) {
   }

   private static final class Atlas {
      final GpuTexture texture;
      final GpuTextureView view;
      final List<int[]> shelves = new ArrayList<>();
      int bottom;
      final int[] lastSlot = new int[2];

      Atlas(int pagesCount) {
         GpuDevice device = RenderSystem.getDevice();
         this.texture = device.createTexture(() -> "KOTH glyph atlas " + pagesCount, 13, TextureFormat.RED8, 2048, 2048, 1, 1);
         this.view = device.createTextureView(this.texture);
         device.createCommandEncoder().clearColorTexture(this.texture, 0);
      }

      boolean tryPlace(int width, int height) {
         int tryPlaceWidth = width + 1;
         int rowHeight = (height + 1 + 8 - 1) / 8 * 8;

         for (int[] shelve : this.shelves) {
            if (shelve[1] == rowHeight && shelve[2] + tryPlaceWidth <= 2048) {
               this.lastSlot[0] = shelve[2];
               this.lastSlot[1] = shelve[0];
               shelve[2] += tryPlaceWidth;
               return true;
            }
         }

         if (this.bottom + rowHeight <= 2048 && tryPlaceWidth <= 2048) {
            int[] values = new int[]{this.bottom, rowHeight, tryPlaceWidth};
            this.shelves.add(values);
            this.lastSlot[0] = 0;
            this.lastSlot[1] = this.bottom;
            this.bottom += rowHeight;
            return true;
         } else {
            return false;
         }
      }
   }
}
