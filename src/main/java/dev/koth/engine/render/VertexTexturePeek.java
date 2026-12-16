package dev.koth.engine.render;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.engine.KothEngine;
import dev.koth.engine.config.MsdfFontData;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

public final class VertexTexturePeek {
   private boolean textureReadActive;
   private float fontScale;
   private final String descriptor;
   private boolean parsedKothfontActive;
   private final Identifier kothengine;
   private VertexTexturePeek.Glyph[] kothengineClass137sParsedCor;
   private boolean kothengineFlag;
   private static final Map<String, VertexTexturePeek> INSTANCES = new HashMap<>();
   private final Map<Integer, VertexTexturePeek.Glyph> parsedKothfontGlyphMap = new HashMap<>();
   private float parsedKothfontAmount;
   private final Map<Long, Float> parsedKothfontFloatMap = new HashMap<>();
   private int hashShift;
   private long[] kothengineTimes;
   private NativeImage readParsedKothfont;
   private int parsedKothfontValue;
   private float[] kothengineAmounts;

   public static VertexTexturePeek getIfAbsent(String ifAbsentText) {
      return INSTANCES.computeIfAbsent(ifAbsentText, VertexTexturePeek::new);
   }

   public static VertexTexturePeek getWave() {
      return getIfAbsent("wave");
   }

   private void updateParsedKothfont() throws IOException {
      String parsedKothfontText = "assets/kothengine/fonts/hud/" + this.descriptor + "/";

      MsdfFontData fromJson4;
      try (InputStream asStream = getAsStream(parsedKothfontText + "font.json")) {
         if (asStream == null) {
            throw new IllegalStateException("missing " + parsedKothfontText + "font.json");
         }

         fromJson4 = (MsdfFontData)new Gson().fromJson(new InputStreamReader(asStream, StandardCharsets.UTF_8), MsdfFontData.class);
      }

      if (fromJson4 != null && fromJson4.class172 != null && fromJson4.class245 != null && fromJson4.parsedKothfontItems != null) {
         this.fontScale = fromJson4.class245.parsedKothfontAmount;
         this.parsedKothfontAmount = fromJson4.class245.parsedKothfontAmount2;
         float parsedKothfontAmount = fromJson4.class172.parsedKothfontAmount;
         float parsedKothfontAmount2 = fromJson4.class172.parsedKothfontAmount2;

         for (MsdfFontData.Glyph glyph : fromJson4.parsedKothfontItems) {
            this.parsedKothfontGlyphMap.put(glyph.value, new VertexTexturePeek.Glyph(glyph, parsedKothfontAmount, parsedKothfontAmount2));
         }

         if (fromJson4.items != null) {
            for (MsdfFontData.Kerning kerning : fromJson4.items) {
               this.parsedKothfontFloatMap.put(getTime(kerning.value, kerning.value2), kerning.amount);
            }
         }

         try (InputStream asStream2 = getAsStream(parsedKothfontText + "font.png")) {
            if (asStream2 == null) {
               throw new IllegalStateException("missing " + parsedKothfontText + "font.png");
            }

            this.readParsedKothfont = NativeImage.read(asStream2);
         }

         int parsedKothfontValue = -1;

         for (int parsedKothfontLimit : this.parsedKothfontGlyphMap.keySet()) {
            if (parsedKothfontLimit >= 0 && parsedKothfontLimit <= 65535 && parsedKothfontLimit > parsedKothfontValue) {
               parsedKothfontValue = parsedKothfontLimit;
            }
         }

         VertexTexturePeek.Glyph[] kothengineClass137s = new VertexTexturePeek.Glyph[parsedKothfontValue + 1];

         for (Entry entry : this.parsedKothfontGlyphMap.entrySet()) {
            int index = (Integer)entry.getKey();
            if (index >= 0 && index <= 65535) {
               kothengineClass137s[index] = (VertexTexturePeek.Glyph)entry.getValue();
            }
         }

         this.kothengineClass137sParsedCor = kothengineClass137s;
         int value = 0;

         for (long keyItem : this.parsedKothfontFloatMap.keySet()) {
            if (keyItem >>> 32 <= 65535L && (keyItem & 4294967295L) <= 65535L) {
               value++;
            }
         }

         int parsedKothfontSize = 2;

         while (parsedKothfontSize < value * 2) {
            parsedKothfontSize <<= 1;
         }

         long[] kothengineTimes = new long[parsedKothfontSize];
         float[] kothengineAmounts = new float[parsedKothfontSize];
         Arrays.fill(kothengineTimes, Long.MIN_VALUE);
         int value2 = 64 - Integer.numberOfTrailingZeros(parsedKothfontSize);

         for (Entry entryItem : this.parsedKothfontFloatMap.entrySet()) {
            long parsedKothfontValue3 = (Long)entryItem.getKey();
            if (parsedKothfontValue3 >>> 32 <= 65535L && (parsedKothfontValue3 & 4294967295L) <= 65535L) {
               int index2 = (int)(parsedKothfontValue3 * -7046029254386353131L >>> value2);

               while (kothengineTimes[index2] != Long.MIN_VALUE) {
                  index2 = index2 + 1 & parsedKothfontSize - 1;
               }

               kothengineTimes[index2] = parsedKothfontValue3;
               kothengineAmounts[index2] = (Float)entryItem.getValue();
            }
         }

         this.kothengineTimes = kothengineTimes;
         this.kothengineAmounts = kothengineAmounts;
         this.hashShift = value2;
         this.parsedKothfontValue = value;
         this.parsedKothfontActive = true;
      } else {
         throw new IllegalStateException("empty descriptor: " + this.descriptor);
      }
   }

   public static VertexTexturePeek getSuisse() {
      return getIfAbsent("suisse");
   }

   public float getKothengineAmounts(String kothengineText, float kothengineValue) {
      if (this.parsedKothfontActive && kothengineText != null && !kothengineText.isEmpty()) {
         float kothengineFactor = getAmount(kothengineValue);
         float kothengineAmounts = 0.0F;
         int vertexTextureValue = -1;

         for (int i = 0; i < kothengineText.length(); i++) {
            char charAt = kothengineText.charAt(i);
            VertexTexturePeek.Glyph kothengine = this.getKothengine(charAt);
            if (kothengine == null) {
               vertexTextureValue = charAt;
            } else {
               if (vertexTextureValue != -1) {
                  int kothengineTimes = this.getKothengineTimes(getTime(vertexTextureValue, charAt));
                  if (kothengineTimes >= 0) {
                     kothengineAmounts += this.kothengineAmounts[kothengineTimes] * kothengineFactor;
                  }
               }

               kothengineAmounts += kothengine.kothengineAmount * kothengineFactor;
               vertexTextureValue = charAt;
            }
         }

         return kothengineAmounts;
      } else {
         return 0.0F;
      }
   }

   public void handleAmountPosition(
      String positionText, float positionValue, float positionValue2, int vertexTextureValue, int positionValue4, float kothengineValue
   ) {
      if (this.isKothengineFlag() && positionText != null && !positionText.isEmpty()) {
         this.updateTextureRead();
         if (this.textureReadActive) {
            float kothengineAmounts = this.getKothengineAmounts(positionText, kothengineValue);
            if (kothengineAmounts <= 0.0F) {
               this.handlePeekEnd(positionText, positionValue, positionValue2, vertexTextureValue, kothengineValue);
            } else {
               MatrixStack matrixStack = KothEngine.fontManager.getMatrixStack();
               Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
               float positionFactor = getAmount(kothengineValue);
               float positionValue6 = positionValue2 + this.parsedKothfontAmount * positionFactor;
               float positionTotal = positionValue;
               int charAt7 = -1;
               BufferBuilder bufferBuilder = null;

               for (int i = 0; i < positionText.length(); i++) {
                  char charAt = positionText.charAt(i);
                  VertexTexturePeek.Glyph kothengine = this.getKothengine(charAt);
                  if (kothengine == null) {
                     charAt7 = charAt;
                  } else {
                     if (charAt7 != -1) {
                        int kothengineTimes = this.getKothengineTimes(getTime(charAt7, charAt));
                        if (kothengineTimes >= 0) {
                           positionTotal += this.kothengineAmounts[kothengineTimes] * positionFactor;
                        }
                     }

                     if (kothengine.isAmount()) {
                        if (bufferBuilder == null) {
                           bufferBuilder = Tessellator.getInstance().begin(DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
                        }

                        float positionValue8 = positionValue6 - kothengine.glyphOffsetY * positionFactor;
                        float positionValue9 = kothengine.glyphAmount * positionFactor;
                        float positionValue10 = kothengine.positionAmount * positionFactor;
                        int positionValue11 = getValue(vertexTextureValue, positionValue4, (positionTotal - positionValue) / kothengineAmounts);
                        int positionValue12 = getValue(vertexTextureValue, positionValue4, (positionTotal + positionValue9 - positionValue) / kothengineAmounts);
                        handleVertexTexture(
                           bufferBuilder,
                           positionMatrix,
                           positionTotal,
                           positionValue8 + positionValue10,
                           kothengine.uvLeft,
                           kothengine.textureAmount,
                           positionValue11
                        );
                        handleVertexTexture(
                           bufferBuilder,
                           positionMatrix,
                           positionTotal + positionValue9,
                           positionValue8 + positionValue10,
                           kothengine.uvRight,
                           kothengine.textureAmount,
                           positionValue12
                        );
                        handleVertexTexture(
                           bufferBuilder, positionMatrix, positionTotal + positionValue9, positionValue8, kothengine.uvRight, kothengine.uvTop, positionValue12
                        );
                        handleVertexTexture(bufferBuilder, positionMatrix, positionTotal, positionValue8, kothengine.uvLeft, kothengine.uvTop, positionValue11);
                     }

                     positionTotal += kothengine.kothengineAmount * positionFactor;
                     charAt7 = charAt;
                  }
               }

               if (bufferBuilder != null) {
                  KothRoundedUtils.handleTextureView(bufferBuilder.end(), this.kothengine);
               }
            }
         }
      }
   }

   private static void handleVertexTexture(
      BufferBuilder buffer,
      Matrix4f matrix,
      float vertexTextureValue,
      float vertexTextureValue2,
      float vertexTextureValue3,
      float vertexTextureValue4,
      int vertexTextureValue5
   ) {
      float vertexTextureValue6 = (vertexTextureValue5 >>> 24 & 0xFF) / 255.0F * KothRoundedUtils.panelOverlayAmount;
      buffer.vertex(matrix, vertexTextureValue, vertexTextureValue2, 0.0F)
         .texture(vertexTextureValue3, vertexTextureValue4)
         .color(
            (vertexTextureValue5 >> 16 & 0xFF) / 255.0F, (vertexTextureValue5 >> 8 & 0xFF) / 255.0F, (vertexTextureValue5 & 0xFF) / 255.0F, vertexTextureValue6
         );
   }

   public float getAmountFlag(char ch, float vertexTextureValue) {
      if (!this.parsedKothfontActive) {
         return 0.0F;
      } else {
         VertexTexturePeek.Glyph kothengine = this.getKothengine(ch);
         if (kothengine == null) {
            return 0.0F;
         } else {
            float vertexTextureValue2 = 0.0F;
            return vertexTextureValue2 + kothengine.kothengineAmount * getAmount(vertexTextureValue);
         }
      }
   }

   public static VertexTexturePeek getRegular() {
      return getIfAbsent("sf_regular");
   }

   private BufferBuilder getAmountTexture(
      BufferBuilder amountTexture,
      Matrix4f matrix4f,
      String textureText,
      int textureValue,
      int textureLimit,
      float peekEndValue,
      float textureValue3,
      float textureFactor,
      float textureValue4,
      float textureValue5,
      float textureValue6,
      float textureValue7
   ) {
      float x2 = peekEndValue;
      int vertexTextureValue = -1;

      for (int i = textureValue; i < textureLimit; i++) {
         char charAt = textureText.charAt(i);
         VertexTexturePeek.Glyph kothengine = this.getKothengine(charAt);
         if (kothengine == null) {
            vertexTextureValue = charAt;
         } else {
            if (vertexTextureValue != -1) {
               int kothengineTimes = this.getKothengineTimes(getTime(vertexTextureValue, charAt));
               if (kothengineTimes >= 0) {
                  x2 += this.kothengineAmounts[kothengineTimes] * textureFactor;
               }
            }

            if (kothengine.isAmount()) {
               if (amountTexture == null) {
                  amountTexture = Tessellator.getInstance().begin(DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
               }

               float textureValue9 = textureValue3 - kothengine.glyphOffsetY * textureFactor;
               float textureValue10 = kothengine.glyphAmount * textureFactor;
               float textureValue11 = kothengine.positionAmount * textureFactor;
               amountTexture.vertex(matrix4f, x2, textureValue9 + textureValue11, 0.0F)
                  .texture(kothengine.uvLeft, kothengine.textureAmount)
                  .color(textureValue4, textureValue5, textureValue6, textureValue7);
               amountTexture.vertex(matrix4f, x2 + textureValue10, textureValue9 + textureValue11, 0.0F)
                  .texture(kothengine.uvRight, kothengine.textureAmount)
                  .color(textureValue4, textureValue5, textureValue6, textureValue7);
               amountTexture.vertex(matrix4f, x2 + textureValue10, textureValue9, 0.0F)
                  .texture(kothengine.uvRight, kothengine.uvTop)
                  .color(textureValue4, textureValue5, textureValue6, textureValue7);
               amountTexture.vertex(matrix4f, x2, textureValue9, 0.0F)
                  .texture(kothengine.uvLeft, kothengine.uvTop)
                  .color(textureValue4, textureValue5, textureValue6, textureValue7);
            }

            x2 += kothengine.kothengineAmount * textureFactor;
            vertexTextureValue = charAt;
         }
      }

      return amountTexture;
   }

   private int getKothengineTimes(long kothengineValue) {
      if (this.parsedKothfontValue == 0) {
         return -1;
      } else {
         long[] kothengineTimes = this.kothengineTimes;
         int kothengineValue2 = kothengineTimes.length - 1;
         int index = (int)(kothengineValue * -7046029254386353131L >>> this.hashShift);

         while (true) {
            long kothengineValue3 = kothengineTimes[index];
            if (kothengineValue3 == kothengineValue) {
               return index;
            }

            if (kothengineValue3 == Long.MIN_VALUE) {
               return -1;
            }

            index = index + 1 & kothengineValue2;
         }
      }
   }

   private VertexTexturePeek.Glyph getKothengine(int index) {
      return index < this.kothengineClass137sParsedCor.length ? this.kothengineClass137sParsedCor[index] : null;
   }

   public static VertexTexturePeek getIcon() {
      return getIfAbsent("icon");
   }

   public void handlePeekEnd(String peekEndText, float[] peekEndValues, int peekEndLimit, float peekEndValue, int peekEndValue2, float vertexTextureValue) {
      if (this.isKothengineFlag() && peekEndText != null && peekEndLimit > 0) {
         this.updateTextureRead();
         if (this.textureReadActive) {
            MatrixStack matrixStack = KothEngine.fontManager.getMatrixStack();
            Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
            float peekEndFactor = getAmount(vertexTextureValue);
            float peekEndValue4 = (peekEndValue2 >>> 24 & 0xFF) / 255.0F * KothRoundedUtils.panelOverlayAmount;
            float peekEndValue5 = (peekEndValue2 >> 16 & 0xFF) / 255.0F;
            float peekEndValue6 = (peekEndValue2 >> 8 & 0xFF) / 255.0F;
            float peekEndValue7 = (peekEndValue2 & 0xFF) / 255.0F;
            float peekEndValue8 = peekEndValue + this.parsedKothfontAmount * peekEndFactor;
            BufferBuilder bufferBuilder = null;

            for (int i = 0; i < peekEndLimit; i++) {
               bufferBuilder = this.getAmountTexture(
                  bufferBuilder,
                  positionMatrix,
                  peekEndText,
                  i,
                  i + 1,
                  peekEndValues[i],
                  peekEndValue8,
                  peekEndFactor,
                  peekEndValue5,
                  peekEndValue6,
                  peekEndValue7,
                  peekEndValue4
               );
            }

            if (bufferBuilder != null) {
               KothRoundedUtils.handleTextureView(bufferBuilder.end(), this.kothengine);
            }
         }
      }
   }

   private static float getAmount(float vertexTextureValue) {
      return vertexTextureValue * 0.5F;
   }

   private static long getTime(int vertexTextureValue, int charAt) {
      return (long)vertexTextureValue << 32 | charAt & 4294967295L;
   }

   private VertexTexturePeek(String descriptor) {
      this.kothengineClass137sParsedCor = new VertexTexturePeek.Glyph[0];
      this.kothengineTimes = new long[0];
      this.kothengineAmounts = new float[0];
      this.descriptor = descriptor;
      this.kothengine = Identifier.of("kothengine", "font/hud_" + descriptor);

      try {
         this.updateParsedKothfont();
      } catch (Throwable var3) {
         this.kothengineFlag = true;
         var3.printStackTrace();
      }
   }

   private static int getValue(int vertexTextureValue, int vertexTextureValue2, float vertexTextureFactor) {
      vertexTextureFactor = vertexTextureFactor < 0.0F ? 0.0F : (vertexTextureFactor > 1.0F ? 1.0F : vertexTextureFactor);
      int vertexTextureValue3 = vertexTextureValue >>> 24 & 0xFF;
      int vertexTextureValue4 = vertexTextureValue >> 16 & 0xFF;
      int vertexTextureValue5 = vertexTextureValue >> 8 & 0xFF;
      int vertexTextureValue6 = vertexTextureValue & 0xFF;
      int vertexTextureValue7 = vertexTextureValue2 >>> 24 & 0xFF;
      int vertexTextureValue8 = vertexTextureValue2 >> 16 & 0xFF;
      int vertexTextureValue9 = vertexTextureValue2 >> 8 & 0xFF;
      int vertexTextureValue10 = vertexTextureValue2 & 0xFF;
      return (int)(vertexTextureValue3 + (vertexTextureValue7 - vertexTextureValue3) * vertexTextureFactor) << 24
         | (int)(vertexTextureValue4 + (vertexTextureValue8 - vertexTextureValue4) * vertexTextureFactor) << 16
         | (int)(vertexTextureValue5 + (vertexTextureValue9 - vertexTextureValue5) * vertexTextureFactor) << 8
         | (int)(vertexTextureValue6 + (vertexTextureValue10 - vertexTextureValue6) * vertexTextureFactor);
   }

   private void updateTextureRead() {
      if (!this.textureReadActive && this.readParsedKothfont != null) {
         NativeImageBackedTexture nativeImageBackedTexture = new NativeImageBackedTexture(() -> "hud_font_" + this.descriptor, this.readParsedKothfont);
         MinecraftClient.getInstance().getTextureManager().registerTexture(this.kothengine, nativeImageBackedTexture);
         this.textureReadActive = true;
      }
   }

   public void handlePeekEnd(String peekEndText, float peekEndValue, float peekEndValue2, int peekEndValue3, float vertexTextureValue) {
      if (this.isKothengineFlag() && peekEndText != null && !peekEndText.isEmpty()) {
         this.updateTextureRead();
         if (this.textureReadActive) {
            MatrixStack matrixStack = KothEngine.fontManager.getMatrixStack();
            Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
            float peekEndFactor = getAmount(vertexTextureValue);
            float peekEndValue5 = (peekEndValue3 >>> 24 & 0xFF) / 255.0F * KothRoundedUtils.panelOverlayAmount;
            float peekEndValue6 = (peekEndValue3 >> 16 & 0xFF) / 255.0F;
            float peekEndValue7 = (peekEndValue3 >> 8 & 0xFF) / 255.0F;
            float peekEndValue8 = (peekEndValue3 & 0xFF) / 255.0F;
            float peekEndValue9 = peekEndValue2 + this.parsedKothfontAmount * peekEndFactor;
            BufferBuilder amountTexture = this.getAmountTexture(
               null,
               positionMatrix,
               peekEndText,
               0,
               peekEndText.length(),
               peekEndValue,
               peekEndValue9,
               peekEndFactor,
               peekEndValue6,
               peekEndValue7,
               peekEndValue8,
               peekEndValue5
            );
            if (amountTexture != null) {
               KothRoundedUtils.handleTextureView(amountTexture.end(), this.kothengine);
            }
         }
      }
   }

   public void handlePeekEnd(String[] strings, float[] peekEndValues, float[] peekEndValues2, int[] peekEndValues3, int peekEndLimit, float peekEndValue) {
      if (this.isKothengineFlag()) {
         MatrixStack matrixStack = KothEngine.fontManager.getMatrixStack();
         Matrix4f positionMatrix = matrixStack.peek().getPositionMatrix();
         float peekEndFactor = getAmount(peekEndValue);
         BufferBuilder bufferBuilder = null;

         for (int i = 0; i < peekEndLimit; i++) {
            String peekEndText = strings[i];
            if (peekEndText != null && !peekEndText.isEmpty()) {
               this.updateTextureRead();
               if (!this.textureReadActive) {
                  break;
               }

               int peekEndValue2 = peekEndValues3[i];
               float peekEndValue3 = (peekEndValue2 >>> 24 & 0xFF) / 255.0F * KothRoundedUtils.panelOverlayAmount;
               float peekEndValue4 = (peekEndValue2 >> 16 & 0xFF) / 255.0F;
               float peekEndValue5 = (peekEndValue2 >> 8 & 0xFF) / 255.0F;
               float peekEndValue6 = (peekEndValue2 & 0xFF) / 255.0F;
               float peekEndValue7 = peekEndValues2[i] + this.parsedKothfontAmount * peekEndFactor;
               bufferBuilder = this.getAmountTexture(
                  bufferBuilder,
                  positionMatrix,
                  peekEndText,
                  0,
                  peekEndText.length(),
                  peekEndValues[i],
                  peekEndValue7,
                  peekEndFactor,
                  peekEndValue4,
                  peekEndValue5,
                  peekEndValue6,
                  peekEndValue3
               );
            }
         }

         if (bufferBuilder != null) {
            KothRoundedUtils.handleTextureView(bufferBuilder.end(), this.kothengine);
         }
      }
   }

   public boolean isKothengineFlag() {
      return this.parsedKothfontActive && !this.kothengineFlag;
   }

   public float getAmountForFloat(float vertexTextureValue) {
      return this.fontScale * getAmount(vertexTextureValue);
   }

   private static InputStream getAsStream(String streamText) {
      return KothEngine.class.getClassLoader().getResourceAsStream(streamText);
   }

   public static VertexTexturePeek getIconsminced() {
      return getIfAbsent("iconsminced");
   }

   public float getAmountParsedKothfontAmount(float vertexTextureValue) {
      return this.parsedKothfontAmount * getAmount(vertexTextureValue);
   }

   private static final class Glyph {
      final float uvRight;
      final float positionAmount;
      final float textureAmount;
      final float kothengineAmount;
      final float glyphAmount;
      final float uvTop;
      final float uvLeft;
      final float glyphOffsetY;

      Glyph(MsdfFontData.Glyph glyph, float glyphDivisor, float glyphDivisor2) {
         this.kothengineAmount = glyph.amount;
         MsdfFontData.Bounds class1912 = glyph.class1912;
         if (class1912 != null) {
            this.uvLeft = class1912.amount4 / glyphDivisor;
            this.uvRight = class1912.amount3 / glyphDivisor;
            this.uvTop = 1.0F - class1912.amount2 / glyphDivisor2;
            this.textureAmount = 1.0F - class1912.amount / glyphDivisor2;
         } else {
            this.uvLeft = this.uvRight = this.uvTop = this.textureAmount = 0.0F;
         }

         MsdfFontData.Bounds class191 = glyph.class191;
         if (class191 != null) {
            this.glyphAmount = class191.amount3 - class191.amount4;
            this.positionAmount = class191.amount2 - class191.amount;
            this.glyphOffsetY = class191.amount2;
         } else {
            this.glyphAmount = this.positionAmount = this.glyphOffsetY = 0.0F;
         }
      }

      boolean isAmount() {
         return this.glyphAmount > 0.0F && this.positionAmount > 0.0F && (this.uvRight != this.uvLeft || this.textureAmount != this.uvTop);
      }
   }
}
