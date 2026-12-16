package dev.koth.engine.render;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.engine.KothEngine;
import dev.koth.engine.config.MsdfFontData;
import dev.koth.engine.utils.CardStatusUtilsFlag;
import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

public class KothfontAbcdefghijklmnopqrstuvwxyzTexture extends VertexTextureFont {
   private float abcdefghijklmnopqrstuvwxyzBrownAmount;
   private static float kothfontParsedAmount;
   private static final Identifier identifier = Identifier.of("kothengine", "font/msdf_kothfont");
   private static KothfontAbcdefghijklmnopqrstuvwxyzTexture.Glyph kothfontParsedGlyph;
   private static NativeImage readKothfontParsed;
   private static final Map<Integer, KothfontAbcdefghijklmnopqrstuvwxyzTexture.Glyph> KOTHFONT_KOTHENGINE_MAP = new HashMap<>();
   private boolean fontBufferActive;
   private final boolean brownActive;
   private float brownAmount;
   private static final Map<Long, Float> KOTHFONT_PNG_MAP = new HashMap<>();
   private static float parsedKothfontAmount;
   private static final String QUICK_BROWN_FOX = "The quick brown fox ABCDEFGHIJKLMNOPQRSTUVWXYZ abcdefghijklmnopqrstuvwxyz 0123456789";
   private static final KothfontAbcdefghijklmnopqrstuvwxyzTexture.Glyph[] kothfontKothengineGlyphs = new KothfontAbcdefghijklmnopqrstuvwxyzTexture.Glyph[256];
   private static boolean kothfontPngFlag;
   private static boolean kothfontJsonFlag = false;
   private BufferBuilder bufferBuilder;
   private static boolean kothfontParsedActive = false;
   private float metricsFont;
   private static boolean fontMsdfFlag = false;

   private void handleFontBuffer(String[] strings, float[] fontBufferValues, float[] fontBufferValues2, float fontBufferValue, int fontBufferLimit, Color color) {
      MatrixStack matrixStack = KothEngine.fontManager.getMatrixStack();
      Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
      float redScaled = color.getRed() / 255.0F;
      float greenScaled = color.getGreen() / 255.0F;
      float blueScaled = color.getBlue() / 255.0F;
      float fontBufferValue2 = color.getAlpha() / 255.0F * KothRoundedUtils.panelOverlayAmount;
      BufferBuilder bufferBuilder = this.fontBufferActive ? this.bufferBuilder : null;

      for (int i = 0; i < fontBufferLimit; i++) {
         String orDefault = CardStatusUtilsFlag.getOrDefault(strings[i]);
         if (orDefault != null && !orDefault.isEmpty()) {
            updateMsdfTexture();
            if (!fontMsdfFlag) {
               break;
            }

            bufferBuilder = this.getAmountAbcdefghijklmnopqrstuvwxyz(
               bufferBuilder,
               positionMatrix,
               orDefault,
               fontBufferValues[i],
               fontBufferValues2 == null ? fontBufferValue : fontBufferValues2[i],
               redScaled,
               greenScaled,
               blueScaled,
               fontBufferValue2
            );
         }
      }

      if (this.fontBufferActive) {
         this.bufferBuilder = bufferBuilder;
      } else if (bufferBuilder != null) {
         KothRoundedUtils.handleTextureView(bufferBuilder.end(), identifier);
      }
   }

   public KothfontAbcdefghijklmnopqrstuvwxyzTexture(float kothfontTextureValue) {
      super(getAsStream(), kothfontTextureValue);

      boolean flag;
      try {
         updateKothfontParsed();
         float kothfontTextureValue2 = super.getAbcdefghijklmnopqrstuvwxyzKothfont(
            "The quick brown fox ABCDEFGHIJKLMNOPQRSTUVWXYZ abcdefghijklmnopqrstuvwxyz 0123456789"
         );
         float kothfontKothengine = getKothfontKothengine("The quick brown fox ABCDEFGHIJKLMNOPQRSTUVWXYZ abcdefghijklmnopqrstuvwxyz 0123456789");
         this.brownAmount = (
               kothfontKothengine > 0.0F ? kothfontTextureValue2 / kothfontKothengine : super.getAbcdefghijklmnopqrstuvwxyzBrown() / kothfontParsedAmount
            )
            * 1.0F;
         this.abcdefghijklmnopqrstuvwxyzBrownAmount = super.getAbcdefghijklmnopqrstuvwxyzBrown();
         this.metricsFont = this.getMetricsFont();
         flag = !kothfontParsedActive;
      } catch (Throwable var5) {
         var5.printStackTrace();
         flag = false;
      }

      this.brownActive = flag;
   }

   @Override
   public float getAbcdefghijklmnopqrstuvwxyzBrownBrownActive() {
      return this.brownActive ? 0.716F * this.brownAmount : super.getAbcdefghijklmnopqrstuvwxyzBrownBrownActive();
   }

   @Override
   public void handleFlag(String[] texts, float[] kothfontTextureValues, int kothfontTextureValue, float vertexTextureValue, Color color) {
      if (!this.brownActive) {
         super.handleFlag(texts, kothfontTextureValues, kothfontTextureValue, vertexTextureValue, color);
      } else {
         this.handleFontBuffer(texts, kothfontTextureValues, null, vertexTextureValue, kothfontTextureValue, color);
      }
   }

   @Override
   public void handleForStringFloat(String kothfontTextureText, float kothfontTextureValue, float f13, Color color) {
      this.handleFontBuffer(kothfontTextureText, kothfontTextureValue, f13, color);
   }

   public void updateBufferBuilder() {
      BufferBuilder bufferBuilder = this.bufferBuilder;
      this.fontBufferActive = false;
      this.bufferBuilder = null;
      if (bufferBuilder != null) {
         KothRoundedUtils.handleTextureView(bufferBuilder.end(), identifier);
      }
   }

   @Override
   public void handleFlag(String[] strings, float[] kothfontTextureValues, float[] kothfontTextureValues2, int kothfontTextureValue, Color color) {
      if (!this.brownActive) {
         super.handleFlag(strings, kothfontTextureValues, kothfontTextureValues2, kothfontTextureValue, color);
      } else {
         this.handleFontBuffer(strings, kothfontTextureValues, kothfontTextureValues2, 0.0F, kothfontTextureValue, color);
      }
   }

   public boolean isFlagBuffer() {
      if (this.brownActive && !this.fontBufferActive) {
         this.fontBufferActive = true;
         this.bufferBuilder = null;
         return true;
      } else {
         return false;
      }
   }

   @Override
   public int getAbcdefghijklmnopqrstuvwxyzBrown(int brownValue, int boxHeight) {
      return !this.brownActive
         ? super.getAbcdefghijklmnopqrstuvwxyzBrown(brownValue, boxHeight)
         : Math.round(brownValue + boxHeight / 2.0F - (this.metricsFont - 0.716F * this.brownAmount / 2.0F));
   }

   private static long getTime(int kothfontTextureValue, int charAt) {
      return (long)kothfontTextureValue << 32 | charAt & 4294967295L;
   }

   @Override
   public float getAbcdefghijklmnopqrstuvwxyzKothfont(String kothfontText) {
      kothfontText = CardStatusUtilsFlag.getOrDefault(kothfontText);
      if (!this.brownActive) {
         return super.getAbcdefghijklmnopqrstuvwxyzKothfont(kothfontText);
      } else if (kothfontText != null && !kothfontText.isEmpty()) {
         float kothfontTotal = 0.0F;
         int kothfontValue = -1;

         for (int i = 0; i < kothfontText.length(); i++) {
            char charAt = kothfontText.charAt(i);
            KothfontAbcdefghijklmnopqrstuvwxyzTexture.Glyph kothfontKothengine = getKothfontKothengine(charAt);
            if (kothfontKothengine == null) {
               kothfontValue = charAt;
            } else {
               if (kothfontPngFlag && kothfontValue != -1) {
                  Float kothfont_png_map = KOTHFONT_PNG_MAP.get(getTime(kothfontValue, charAt));
                  if (kothfont_png_map != null) {
                     kothfontTotal += kothfont_png_map * this.brownAmount;
                  }
               }

               kothfontTotal += kothfontKothengine.kothfontAmount * this.brownAmount;
               kothfontValue = charAt;
            }
         }

         return kothfontTotal;
      } else {
         return 0.0F;
      }
   }

   @Override
   public float getAbcdefghijklmnopqrstuvwxyzBrown() {
      return this.brownActive ? this.abcdefghijklmnopqrstuvwxyzBrownAmount : super.getAbcdefghijklmnopqrstuvwxyzBrown();
   }

   private static KothfontAbcdefghijklmnopqrstuvwxyzTexture.Glyph getKothfontKothengine(int index) {
      KothfontAbcdefghijklmnopqrstuvwxyzTexture.Glyph kothfontKothengine = index < 256 ? kothfontKothengineGlyphs[index] : KOTHFONT_KOTHENGINE_MAP.get(index);
      if (kothfontKothengine == null && index != 32) {
         kothfontKothengine = kothfontParsedGlyph;
      }

      return kothfontKothengine;
   }

   private static synchronized void updateKothfontParsed() throws IOException {
      if (!kothfontJsonFlag && !kothfontParsedActive) {
         try {
            MsdfFontData fromJson4;
            try (InputStream resourceAsStream = KothEngine.class.getClassLoader().getResourceAsStream("assets/kothengine/fonts/kothfont.json")) {
               if (resourceAsStream == null) {
                  throw new IllegalStateException("kothfont.json missing from resources");
               }

               fromJson4 = (MsdfFontData)new Gson().fromJson(new InputStreamReader(resourceAsStream, StandardCharsets.UTF_8), MsdfFontData.class);
            }

            if (fromJson4 == null || fromJson4.class172 == null || fromJson4.class245 == null || fromJson4.parsedKothfontItems == null) {
               throw new IllegalStateException("kothfont.json parsed empty");
            }

            kothfontParsedAmount = fromJson4.class245.parsedKothfontAmount;
            parsedKothfontAmount = fromJson4.class245.parsedKothfontAmount2;
            float parsedKothfontAmount2 = fromJson4.class172.parsedKothfontAmount;
            float parsedKothfontAmount22 = fromJson4.class172.parsedKothfontAmount2;

            for (MsdfFontData.Glyph glyph : fromJson4.parsedKothfontItems) {
               KOTHFONT_KOTHENGINE_MAP.put(
                  glyph.value, new KothfontAbcdefghijklmnopqrstuvwxyzTexture.Glyph(glyph, parsedKothfontAmount2, parsedKothfontAmount22)
               );
            }

            if (fromJson4.items != null) {
               for (MsdfFontData.Kerning kerning : fromJson4.items) {
                  KOTHFONT_PNG_MAP.put(getTime(kerning.value, kerning.value2), kerning.amount);
               }
            }

            for (int i = 0; i < kothfontKothengineGlyphs.length; i++) {
               kothfontKothengineGlyphs[i] = KOTHFONT_KOTHENGINE_MAP.get(i);
            }

            kothfontParsedGlyph = KOTHFONT_KOTHENGINE_MAP.get(63);
            kothfontPngFlag = !KOTHFONT_PNG_MAP.isEmpty();

            try (InputStream resourceAsStream2 = KothEngine.class.getClassLoader().getResourceAsStream("assets/kothengine/fonts/kothfont.png")) {
               if (resourceAsStream2 == null) {
                  throw new IllegalStateException("kothfont.png missing from resources");
               }

               readKothfontParsed = NativeImage.read(resourceAsStream2);
            }

            kothfontJsonFlag = true;
         } catch (Throwable var10) {
            kothfontParsedActive = true;
            throw var10;
         }
      }
   }

   private void handleFontBuffer(String fontBufferText, float fontBufferValue, float f13, Color color) {
      fontBufferText = CardStatusUtilsFlag.getOrDefault(fontBufferText);
      if (!this.brownActive) {
         super.handleForStringFloat(fontBufferText, fontBufferValue, f13, color);
      } else if (fontBufferText != null && !fontBufferText.isEmpty()) {
         updateMsdfTexture();
         if (fontMsdfFlag) {
            MatrixStack matrixStack = KothEngine.fontManager.getMatrixStack();
            Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
            float redScaled = color.getRed() / 255.0F;
            float greenScaled = color.getGreen() / 255.0F;
            float blueScaled = color.getBlue() / 255.0F;
            float fontBufferValue3 = color.getAlpha() / 255.0F * KothRoundedUtils.panelOverlayAmount;
            BufferBuilder bufferBuilder = this.getAmountAbcdefghijklmnopqrstuvwxyz(
               this.fontBufferActive ? this.bufferBuilder : null,
               positionMatrix,
               fontBufferText,
               fontBufferValue,
               f13,
               redScaled,
               greenScaled,
               blueScaled,
               fontBufferValue3
            );
            if (this.fontBufferActive) {
               this.bufferBuilder = bufferBuilder;
            } else if (bufferBuilder != null) {
               KothRoundedUtils.handleTextureView(bufferBuilder.end(), identifier);
            }
         }
      }
   }

   private BufferBuilder getAmountAbcdefghijklmnopqrstuvwxyz(
      BufferBuilder begin2,
      Matrix4f matrix4f,
      String kothfontTextureText,
      float kothfontTextureValue,
      float f13,
      float redScaled,
      float greenScaled,
      float blueScaled,
      float kothfontTextureValue6
   ) {
      float kothfontTextureValue7 = f13 + this.metricsFont;
      float kothfontTextureTotal = kothfontTextureValue;
      int charAt8 = -1;

      for (int i = 0; i < kothfontTextureText.length(); i++) {
         char charAt = kothfontTextureText.charAt(i);
         KothfontAbcdefghijklmnopqrstuvwxyzTexture.Glyph kothfontKothengine = getKothfontKothengine(charAt);
         if (kothfontKothengine == null) {
            charAt8 = charAt;
         } else {
            if (kothfontPngFlag && charAt8 != -1) {
               Float kothfont_png_map = KOTHFONT_PNG_MAP.get(getTime(charAt8, charAt));
               if (kothfont_png_map != null) {
                  kothfontTextureTotal += kothfont_png_map * this.brownAmount;
               }
            }

            if (kothfontKothengine.isAmount()) {
               if (begin2 == null) {
                  begin2 = Tessellator.getInstance().begin(DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
               }

               float kothfontTextureValue9 = kothfontTextureValue7 - kothfontKothengine.planeTop * this.brownAmount;
               float kothfontTextureValue10 = kothfontKothengine.planeWidth * this.brownAmount;
               float kothfontTextureValue11 = kothfontKothengine.planeHeight * this.brownAmount;
               begin2.vertex(matrix4f, kothfontTextureTotal, kothfontTextureValue9 + kothfontTextureValue11, 0.0F)
                  .texture(kothfontKothengine.textureULeft, kothfontKothengine.glyphAmount)
                  .color(redScaled, greenScaled, blueScaled, kothfontTextureValue6);
               begin2.vertex(matrix4f, kothfontTextureTotal + kothfontTextureValue10, kothfontTextureValue9 + kothfontTextureValue11, 0.0F)
                  .texture(kothfontKothengine.textureURight, kothfontKothengine.glyphAmount)
                  .color(redScaled, greenScaled, blueScaled, kothfontTextureValue6);
               begin2.vertex(matrix4f, kothfontTextureTotal + kothfontTextureValue10, kothfontTextureValue9, 0.0F)
                  .texture(kothfontKothengine.textureURight, kothfontKothengine.textureVTop)
                  .color(redScaled, greenScaled, blueScaled, kothfontTextureValue6);
               begin2.vertex(matrix4f, kothfontTextureTotal, kothfontTextureValue9, 0.0F)
                  .texture(kothfontKothengine.textureULeft, kothfontKothengine.textureVTop)
                  .color(redScaled, greenScaled, blueScaled, kothfontTextureValue6);
            }

            kothfontTextureTotal += kothfontKothengine.kothfontAmount * this.brownAmount;
            charAt8 = charAt;
         }
      }

      return begin2;
   }

   private static InputStream getAsStream() {
      return KothEngine.class.getClassLoader().getResourceAsStream("assets/kothengine/font/font.ttf");
   }

   @Override
   public void handle(String kothfontTextureText, float kothfontTextureValue, float f13, Color color) {
      this.handleFontBuffer(kothfontTextureText, kothfontTextureValue, f13, color);
   }

   private static float getKothfontKothengine(String kothfontKothengineText) {
      float kothfontKothengine = 0.0F;
      int kothfontKothengineValue = -1;

      for (int i = 0; i < kothfontKothengineText.length(); i++) {
         char charAt = kothfontKothengineText.charAt(i);
         KothfontAbcdefghijklmnopqrstuvwxyzTexture.Glyph kothfont_kothengine_map = KOTHFONT_KOTHENGINE_MAP.get(Integer.valueOf(charAt));
         if (kothfont_kothengine_map == null && charAt != ' ') {
            kothfont_kothengine_map = KOTHFONT_KOTHENGINE_MAP.get(63);
         }

         if (kothfont_kothengine_map == null) {
            kothfontKothengineValue = charAt;
         } else {
            if (kothfontKothengineValue != -1) {
               Float kothfont_png_map = KOTHFONT_PNG_MAP.get(getTime(kothfontKothengineValue, charAt));
               if (kothfont_png_map != null) {
                  kothfontKothengine += kothfont_png_map;
               }
            }

            kothfontKothengine += kothfont_kothengine_map.kothfontAmount;
            kothfontKothengineValue = charAt;
         }
      }

      return kothfontKothengine;
   }

   private static void updateMsdfTexture() {
      if (!fontMsdfFlag && readKothfontParsed != null) {
         NativeImageBackedTexture nativeImageBackedTexture = new NativeImageBackedTexture(() -> "koth_msdf_kothfont", readKothfontParsed);
         MinecraftClient.getInstance().getTextureManager().registerTexture(identifier, nativeImageBackedTexture);
         fontMsdfFlag = true;
      }
   }

   private static final class Glyph {
      final float textureVTop;
      final float kothfontAmount;
      final float glyphAmount;
      final float textureULeft;
      final float planeHeight;
      final float textureURight;
      final float planeWidth;
      final float planeTop;

      boolean isAmount() {
         return this.planeWidth > 0.0F && this.planeHeight > 0.0F && (this.textureURight != this.textureULeft || this.glyphAmount != this.textureVTop);
      }

      Glyph(MsdfFontData.Glyph glyph, float glyphDivisor, float glyphDivisor2) {
         this.kothfontAmount = glyph.amount;
         MsdfFontData.Bounds class1912 = glyph.class1912;
         if (class1912 != null) {
            this.textureULeft = class1912.amount4 / glyphDivisor;
            this.textureURight = class1912.amount3 / glyphDivisor;
            this.textureVTop = 1.0F - class1912.amount2 / glyphDivisor2;
            this.glyphAmount = 1.0F - class1912.amount / glyphDivisor2;
         } else {
            this.textureULeft = this.textureURight = this.textureVTop = this.glyphAmount = 0.0F;
         }

         MsdfFontData.Bounds class191 = glyph.class191;
         if (class191 != null) {
            this.planeWidth = class191.amount3 - class191.amount4;
            this.planeHeight = class191.amount2 - class191.amount;
            this.planeTop = class191.amount2;
         } else {
            this.planeWidth = this.planeHeight = this.planeTop = 0.0F;
         }
      }
   }
}
