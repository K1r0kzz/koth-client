package dev.koth.visuals.render;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.concurrent.Executor;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

public final class Font implements AutoCloseable {
   public static final float DISTANCE_RANGE = 0.25F;
   public final String name;
   public final float ascent;
   public final float descent;
   public final float lineGap;
   public final float capHeight;
   public final float xHeight;
   private final ByteBuffer data;
   private final STBTTFontinfo info;
   private final float emScale;
   private final GlyphAtlas atlas;
   private final Executor workers;
   private final Int2ObjectOpenHashMap<Glyph> glyphs = new Int2ObjectOpenHashMap();
   private final Long2FloatOpenHashMap kerning = new Long2FloatOpenHashMap();
   private static final int DIRECT = 256;
   private final Glyph[] direct = new Glyph[256];

   Font(String name, String text, GlyphAtlas atlas, Executor workers) throws IOException {
      this.name = name;
      this.atlas = atlas;
      this.workers = workers;
      this.data = ClientBridge.resourceAccessDirect(text);
      this.info = STBTTFontinfo.malloc();
      if (!STBTruetype.stbtt_InitFont(this.info, this.data)) {
         this.close();
         throw new IOException("Not a valid TrueType font: " + text);
      } else {
         this.emScale = STBTruetype.stbtt_ScaleForMappingEmToPixels(this.info, 1.0F);
         this.kerning.defaultReturnValue(Float.NaN);
         MemoryStack stackPush = MemoryStack.stackPush();

         try {
            IntBuffer ascentMetric = stackPush.mallocInt(1);
            IntBuffer descentMetric = stackPush.mallocInt(1);
            IntBuffer lineGapMetric = stackPush.mallocInt(1);
            STBTruetype.stbtt_GetFontVMetrics(this.info, ascentMetric, descentMetric, lineGapMetric);
            this.ascent = ascentMetric.get(0) * this.emScale;
            this.descent = -descentMetric.get(0) * this.emScale;
            this.lineGap = lineGapMetric.get(0) * this.emScale;
         } catch (Throwable error) {
            if (stackPush != null) {
               try {
                  stackPush.close();
               } catch (Throwable suppressed) {
                  error.addSuppressed(suppressed);
               }
            }

            throw error;
         }

         if (stackPush != null) {
            stackPush.close();
         }

         float capTop = this.inkTop(72);
         float xTop = this.inkTop(120);
         this.capHeight = capTop > 0.0F ? capTop : this.ascent * 0.72F;
         this.xHeight = xTop > 0.0F ? xTop : this.capHeight * 0.75F;
      }
   }

   private float inkTop(int codepoint) {
      MemoryStack stackPush = MemoryStack.stackPush();

      float top;
      label43: {
         try {
            IntBuffer mallocInt = stackPush.mallocInt(1);
            IntBuffer intBuffer = stackPush.mallocInt(1);
            IntBuffer inkTopMallocInt = stackPush.mallocInt(1);
            IntBuffer otherMallocInt = stackPush.mallocInt(1);
            if (!STBTruetype.stbtt_GetCodepointBox(this.info, codepoint, mallocInt, intBuffer, inkTopMallocInt, otherMallocInt)) {
               top = 0.0F;
               break label43;
            }

            top = otherMallocInt.get(0) * this.emScale;
         } catch (Throwable error) {
            if (stackPush != null) {
               try {
                  stackPush.close();
               } catch (Throwable suppressed) {
                  error.addSuppressed(suppressed);
               }
            }

            throw error;
         }

         if (stackPush != null) {
            stackPush.close();
         }

         return top;
      }

      if (stackPush != null) {
         stackPush.close();
      }

      return top;
   }

   public float[] inkExtent(CharSequence charSequence) {
      float top = 0.0F;
      float bottom = 0.0F;
      MemoryStack stackPush = MemoryStack.stackPush();

      try {
         IntBuffer mallocInt = stackPush.mallocInt(1);
         IntBuffer intBuffer = stackPush.mallocInt(1);
         IntBuffer inkExtentMallocInt = stackPush.mallocInt(1);
         IntBuffer otherMallocInt = stackPush.mallocInt(1);
         int index = 0;

         while (index < charSequence.length()) {
            int codepoint = Character.codePointAt(charSequence, index);
            index += Character.charCount(codepoint);
            if (STBTruetype.stbtt_GetCodepointBox(this.info, codepoint, mallocInt, intBuffer, inkExtentMallocInt, otherMallocInt)) {
               top = Math.max(top, -intBuffer.get(0) * this.emScale);
               bottom = Math.max(bottom, otherMallocInt.get(0) * this.emScale);
            }
         }
      } catch (Throwable error) {
         if (stackPush != null) {
            try {
               stackPush.close();
            } catch (Throwable suppressed) {
               error.addSuppressed(suppressed);
            }
         }

         throw error;
      }

      if (stackPush != null) {
         stackPush.close();
      }

      return new float[]{top, bottom};
   }

   public float lineHeight() {
      return this.ascent + this.descent + this.lineGap;
   }

   public boolean hasGlyph(int codepoint) {
      return STBTruetype.stbtt_FindGlyphIndex(this.info, codepoint) != 0;
   }

   public Glyph glyph(int codepoint) {
      if (codepoint >= 0 && codepoint < 256) {
         Glyph lookup = this.direct[codepoint];
         if (lookup == null) {
            lookup = this.lookup(codepoint);
            this.direct[codepoint] = lookup;
         }

         return lookup;
      } else {
         return this.lookup(codepoint);
      }
   }

   private Glyph lookup(int codepoint) {
      Glyph glyph = this.glyphs.get(codepoint);
      if (glyph == null) {
         glyph = this.create(codepoint);
         this.glyphs.put(codepoint, glyph);
      }

      return glyph;
   }

   private Glyph create(int codepoint) {
      int glyphIndex = STBTruetype.stbtt_FindGlyphIndex(this.info, codepoint);
      MemoryStack stackPush = MemoryStack.stackPush();

      float advance;
      try {
         IntBuffer advanceWidth = stackPush.mallocInt(1);
         IntBuffer leftSideBearing = stackPush.mallocInt(1);
         STBTruetype.stbtt_GetGlyphHMetrics(this.info, glyphIndex, advanceWidth, leftSideBearing);
         advance = advanceWidth.get(0) * this.emScale;
      } catch (Throwable error) {
         if (stackPush != null) {
            try {
               stackPush.close();
            } catch (Throwable suppressed) {
               error.addSuppressed(suppressed);
            }
         }

         throw error;
      }

      if (stackPush != null) {
         stackPush.close();
      }

      Glyph glyph = new Glyph(codepoint, glyphIndex, advance);
      if (!Character.isWhitespace(codepoint) && !Character.isISOControl(codepoint)) {
         this.workers.execute(() -> {
            try {
               GlyphRasterizer.Raster rasterize = GlyphRasterizer.rasterize(this.info, glyphIndex);
               if (rasterize == null) {
                  glyph.state = 2;
                  return;
               }

               float fixedScale = 64.0F;
               glyph.x0 = rasterize.originX() / fixedScale;
               glyph.y0 = rasterize.originY() / fixedScale;
               glyph.x1 = (rasterize.originX() + rasterize.width()) / fixedScale;
               glyph.y1 = (rasterize.originY() + rasterize.height()) / fixedScale;
               this.atlas.enqueue(glyph, rasterize);
            } catch (Throwable error) {
               glyph.state = 2;
               KothBase.LOGGER.error("Failed to rasterize glyph U+{} of {}", new Object[]{Integer.toHexString(codepoint), this.name, error});
            }
         });
         return glyph;
      } else {
         glyph.state = 2;
         return glyph;
      }
   }

   public float kerning(Glyph left, Glyph right) {
      if (right.codepoint >= 0 && right.codepoint < 256) {
         float[] kerningAfter = left.kerningAfter;
         if (kerningAfter == null) {
            kerningAfter = new float[256];
            Arrays.fill(kerningAfter, Float.NaN);
            left.kerningAfter = kerningAfter;
         }

         float kern = kerningAfter[right.codepoint];
         if (Float.isNaN(kern)) {
            kern = this.pairKerning(left, right);
            kerningAfter[right.codepoint] = kern;
         }

         return kern;
      } else {
         return this.pairKerning(left, right);
      }
   }

   private float pairKerning(Glyph left, Glyph right) {
      long key = (long)left.index << 32 | right.index & 4294967295L;
      float kern = this.kerning.get(key);
      if (Float.isNaN(kern)) {
         kern = STBTruetype.stbtt_GetGlyphKernAdvance(this.info, left.index, right.index) * this.emScale;
         this.kerning.put(key, kern);
      }

      return kern;
   }

   public float width(CharSequence display, float scale, float letterSpacing) {
      return this.measure(ClientBridge.translationsDisplay(display), scale, letterSpacing);
   }

   public float measure(CharSequence charSequence, float scale, float letterSpacing) {
      float width = 0.0F;
      Glyph previous = null;
      int count = 0;
      int index = 0;

      while (index < charSequence.length()) {
         int codepoint = Character.codePointAt(charSequence, index);
         index += Character.charCount(codepoint);
         Glyph glyph = this.glyph(codepoint);
         if (previous != null) {
            width += this.kerning(previous, glyph);
         }

         width += glyph.advance;
         count++;
         previous = glyph;
      }

      if (count > 1) {
         width += letterSpacing * (count - 1);
      }

      return width * scale;
   }

   public float width(CharSequence display, float scale) {
      return this.width(display, scale, 0.0F);
   }

   public void preload(CharSequence charSequence) {
      int index = 0;

      while (index < charSequence.length()) {
         int codepoint = Character.codePointAt(charSequence, index);
         index += Character.charCount(codepoint);
         this.glyph(codepoint);
      }
   }

   @Override
   public void close() {
      this.info.free();
      MemoryUtil.memFree(this.data);
   }
}
