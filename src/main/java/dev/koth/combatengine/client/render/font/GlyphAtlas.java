package dev.koth.combatengine.client.render.font;

import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.buffer.BufferInfo;
import dev.koth.combatengine.client.gfx.command.TransferPass;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.texture.Texture;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.util.ClientResources;
import dev.koth.combatengine.client.render.NativeMemoryWrites;
import dev.koth.combatengine.client.utils.IntLists;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

public class GlyphAtlas {
   private static final int WIDTH = 2048;
   private static final float PADDING = 0.05F;
   private static final float DOUBLE_PADDING = 0.1F;
   private static final int TEXEL_BYTES = 16;
   private static final int CURVE_BYTES = 32;
   private static final int TRANSFER_SOURCE_USAGE = 4;
   private static final int SAMPLED_TRANSFER_DESTINATION_USAGE = 5;
   private final List<float[]> curves = new ArrayList<>();
   private final List<int[]> bands = new ArrayList<>();
   private final IntArrayList bandIndices = new IntArrayList();
   private final GlyphCoverageGrid[] fonts;
   public Texture curvesTexture;
   public Texture bandTableTexture;
   public Texture bandIndicesTexture;

   public GlyphAtlas(RenderDevice device) {
      FontAsset[] assets = FontAsset.values();
      this.fonts = new GlyphCoverageGrid[assets.length];

      for (int index = 0; index < assets.length; index++) {
         this.fonts[index] = this.loadFont(assets[index]);
      }

      this.upload(device);
   }

   public GlyphCoverageGrid font(int ordinal) {
      return this.fonts[ordinal];
   }

   private GlyphCoverageGrid loadFont(FontAsset asset) {
      GlyphCoverageGrid grid = new GlyphCoverageGrid(asset.firstCodePoint, asset.glyphCount, asset.kerning);
      byte[] bytes = ClientResources.readBytes(asset.path);
      ByteBuffer fontBytes = MemoryUtil.memAlloc(bytes.length);
      fontBytes.put(bytes).flip();
      STBTTFontinfo font = STBTTFontinfo.create();
      STBTruetype.stbtt_InitFont(font, fontBytes);
      float scale = STBTruetype.stbtt_ScaleForMappingEmToPixels(font, 1.0F);
      MemoryStack stack = MemoryStack.stackPush();

      try {
         IntBuffer ascent = stack.mallocInt(1);
         IntBuffer descent = stack.mallocInt(1);
         IntBuffer lineGap = stack.mallocInt(1);
         STBTruetype.stbtt_GetFontVMetrics(font, ascent, descent, lineGap);
         grid.ascent = ascent.get(0) * scale;
         grid.lineHeight = (ascent.get(0) - descent.get(0) + lineGap.get(0)) * scale;
      } catch (Throwable var12) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var11) {
               var12.addSuppressed(var11);
            }
         }

         throw var12;
      }

      if (stack != null) {
         stack.close();
      }

      for (int codePoint = grid.firstCodePoint; codePoint < grid.firstCodePoint + grid.glyphCount; codePoint++) {
         this.loadGlyph(font, codePoint, scale, grid);
      }

      if (grid.kerningAdvances != null) {
         for (int left = 0; left < grid.glyphCount; left++) {
            for (int right = 0; right < grid.glyphCount; right++) {
               grid.kerningAdvances[left][right] = STBTruetype.stbtt_GetCodepointKernAdvance(font, grid.firstCodePoint + left, grid.firstCodePoint + right)
                  * scale;
            }
         }
      }

      MemoryUtil.memFree(fontBytes);
      return grid;
   }

   private void loadGlyph(STBTTFontinfo font, int codePoint, float scale, GlyphCoverageGrid grid) {
      int glyph = grid.indexOf(codePoint);
      MemoryStack stack = MemoryStack.stackPush();

      label51: {
         label52: {
            try {
               IntBuffer advance = stack.mallocInt(1);
               IntBuffer leftBearing = stack.mallocInt(1);
               STBTruetype.stbtt_GetCodepointHMetrics(font, codePoint, advance, leftBearing);
               grid.advanceWidths[glyph] = advance.get(0) * scale;
               IntBuffer minX = stack.mallocInt(1);
               IntBuffer minY = stack.mallocInt(1);
               IntBuffer maxX = stack.mallocInt(1);
               IntBuffer maxY = stack.mallocInt(1);
               if (!STBTruetype.stbtt_GetCodepointBox(font, codePoint, minX, minY, maxX, maxY)) {
                  break label51;
               }

               float left = minX.get(0);
               float top = maxY.get(0);
               float width = (maxX.get(0) - minX.get(0)) * scale + 0.1F;
               float height = (maxY.get(0) - minY.get(0)) * scale + 0.1F;
               GlyphOutline outline = new GlyphOutline(scale, left, top, width, height, 0.05F);
               if (!outline.readCodepoint(font, codePoint)) {
                  break label52;
               }

               int firstCurve = this.curves.size();
               this.curves.addAll(outline.curves);
               grid.hasOutline[glyph] = true;
               grid.coverageBandReferences[0][glyph] = IntLists.appendBins(outline.curves, firstCurve, 1, this.bands, this.bandIndices);
               grid.coverageBandReferences[1][glyph] = IntLists.appendBins(outline.curves, firstCurve, 0, this.bands, this.bandIndices);
               grid.glyphOffsets[0][glyph] = left * scale - 0.05F;
               grid.glyphOffsets[1][glyph] = top * scale + 0.05F;
               grid.glyphSizes[0][glyph] = width;
               grid.glyphSizes[1][glyph] = height;
            } catch (Throwable var20) {
               if (stack != null) {
                  try {
                     stack.close();
                  } catch (Throwable var19) {
                     var20.addSuppressed(var19);
                  }
               }

               throw var20;
            }

            if (stack != null) {
               stack.close();
            }

            return;
         }

         if (stack != null) {
            stack.close();
         }

         return;
      }

      if (stack != null) {
         stack.close();
      }
   }

   private void upload(RenderDevice device) {
      if (this.curves.isEmpty()) {
         this.curves.add(new float[6]);
      }

      if (this.bands.isEmpty()) {
         this.bands.add(new int[]{0, 0});
      }

      if (this.bandIndices.isEmpty()) {
         this.bandIndices.add(0);
      }

      int curveRows = GlyphAtlasRows.rowsFor(this.curves.size() * 2);
      int bandRows = GlyphAtlasRows.rowsFor(this.bands.size());
      int indexRows = GlyphAtlasRows.rowsFor(this.bandIndices.size());
      this.curvesTexture = device.createTexture(
         TextureInfo.builder().width(2048).height(curveRows).format(TextureInfo.TextureFormat.RGBA32Float).usage(5).build()
      );
      this.bandTableTexture = device.createTexture(
         TextureInfo.builder().width(2048).height(bandRows).format(TextureInfo.TextureFormat.RGBA32Float).usage(5).build()
      );
      this.bandIndicesTexture = device.createTexture(
         TextureInfo.builder().width(2048).height(indexRows).format(TextureInfo.TextureFormat.RGBA32Float).usage(5).build()
      );
      Buffer curveUpload = this.curveUpload(device, curveRows);
      Buffer bandUpload = this.bandUpload(device, bandRows);
      Buffer indexUpload = this.indexUpload(device, indexRows);
      TransferPass transfer = device.beginTransfer();
      transfer.uploadTexture(this.curvesTexture.views[0], curveUpload.wholeSlice());
      transfer.uploadTexture(this.bandTableTexture.views[0], bandUpload.wholeSlice());
      transfer.uploadTexture(this.bandIndicesTexture.views[0], indexUpload.wholeSlice());
      transfer.end();
      device.release(curveUpload);
      device.release(bandUpload);
      device.release(indexUpload);
   }

   private Buffer curveUpload(RenderDevice device, int rows) {
      long bytes = 2048L * rows * 16L;
      Buffer upload = device.createBuffer(BufferInfo.builder().usage(4).size(bytes).mapped(true).build());
      long address = upload.mappedAddress();
      NativeMemoryWrites.fill(address, (byte)0, bytes);

      for (int index = 0; index < this.curves.size(); index++) {
         float[] curve = this.curves.get(index);
         long target = address + index * 32L;
         NativeMemoryWrites.putFloat4(target, curve[0], curve[1], curve[2], curve[3]);
         NativeMemoryWrites.putFloat4(target + 16L, curve[4], curve[5], 0.0F, 0.0F);
      }

      return upload;
   }

   private Buffer bandUpload(RenderDevice device, int rows) {
      long bytes = 2048L * rows * 16L;
      Buffer upload = device.createBuffer(BufferInfo.builder().usage(4).size(bytes).mapped(true).build());
      long address = upload.mappedAddress();
      NativeMemoryWrites.fill(address, (byte)0, bytes);

      for (int index = 0; index < this.bands.size(); index++) {
         int[] band = this.bands.get(index);
         NativeMemoryWrites.putFloat2(address + index * 16L, band[0], band[1]);
      }

      return upload;
   }

   private Buffer indexUpload(RenderDevice device, int rows) {
      long bytes = 2048L * rows * 16L;
      Buffer upload = device.createBuffer(BufferInfo.builder().usage(4).size(bytes).mapped(true).build());
      long address = upload.mappedAddress();
      NativeMemoryWrites.fill(address, (byte)0, bytes);

      for (int index = 0; index < this.bandIndices.size(); index++) {
         NativeMemoryWrites.putFloat(address + index * 16L, this.bandIndices.getInt(index));
      }

      return upload;
   }

   public void destroy(RenderDevice device) {
      device.release(this.curvesTexture);
      device.release(this.bandTableTexture);
      device.release(this.bandIndicesTexture);
   }
}
