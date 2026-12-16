package dev.koth.engine.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.engine.gui.MatrixPeekUtilsRender;
import dev.koth.engine.utils.AmountPreviewUtils;
import dev.koth.engine.utils.GrassDarkUtils;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

public final class TextureImageUtils {
   private static final NativeImageBackedTexture[] kothengineNativeImageBackedTextures = new NativeImageBackedTexture[4];
   public static final int UNUSED_ONE = 1;
   private static final long[] kothengineTimes = new long[4];
   private static final CompletableFuture<int[]>[] completableFutures = new CompletableFuture[4];
   private static boolean futuresCompletableActive;

   public static void updateFuturesCompletable() {
      if (!futuresCompletableActive) {
         for (int i = 0; i < 4; i++) {
            if (kothengineNativeImageBackedTextures[i] == null && completableFutures[i] == null) {
               int futuresCompletableValue = i;

               try {
                  completableFutures[i] = CompletableFuture.supplyAsync(() -> getValuesForInt(futuresCompletableValue));
               } catch (Throwable var3) {
                  handleFlag(var3);
                  return;
               }
            }
         }
      }
   }

   public static void renderBackdropZoom(
      DrawContext context, int index, float backdropZoomValue, float configsLikeValue, float materialFactor, float backdropZoomDivisor, float kothLicenseLimit
   ) {
      if (!(materialFactor <= 0.0F) && !(backdropZoomDivisor <= 0.0F)) {
         index = getValue(index);
         int matrixStackValue = GrassDarkUtils.backdropZoomValues[index];
         float kothengineBacked = getKothengineBacked(index);
         if (kothengineBacked < 0.999F) {
            MatrixPeekUtilsRender.renderMatrixPeek(
               context, backdropZoomValue, configsLikeValue, materialFactor, backdropZoomDivisor, kothLicenseLimit, matrixStackValue
            );
         }

         if (!(kothengineBacked <= 0.001F)) {
            try {
               GpuTextureView glTextureView = kothengineNativeImageBackedTextures[index].getGlTextureView();
               float grassDarkLimit = materialFactor / backdropZoomDivisor;
               float max7 = GrassDarkUtils.getMax(grassDarkLimit);
               float maxForFloat = GrassDarkUtils.getMaxForFloat(grassDarkLimit);
               float backdropZoomValue9 = (1.0F - max7) / 2.0F;
               float backdropZoomValue10 = (1.0F - maxForFloat) / 2.0F;
               KothRoundedUtils.handleTextureColor(
                  MatrixPeekUtilsRender.getMatrixStack().peek().getPositionMatrix(),
                  backdropZoomValue,
                  configsLikeValue,
                  backdropZoomValue + materialFactor,
                  configsLikeValue + backdropZoomDivisor,
                  backdropZoomValue9,
                  backdropZoomValue10,
                  backdropZoomValue9 + max7,
                  backdropZoomValue10 + maxForFloat,
                  glTextureView,
                  kothLicenseLimit,
                  kothengineBacked
               );
            } catch (Throwable var15) {
               handleFlag(var15);
            }
         }
      }
   }

   static int[] getValuesForInt(int textureImageValue) {
      short textureImageFactor = 256;
      short textureImageFactor2 = 160;
      int[] ints = new int[textureImageFactor * textureImageFactor2];

      for (int i = 0; i < textureImageFactor2; i++) {
         for (int j = 0; j < textureImageFactor; j++) {
            ints[i * textureImageFactor + j] = GrassDarkUtils.getValue(textureImageValue, j, i, textureImageFactor, textureImageFactor2);
         }
      }

      return ints;
   }

   public static int getBackdropZoom(int backdropZoomValue) {
      return GrassDarkUtils.backdropZoomValues[getValue(backdropZoomValue)];
   }

   private static float getKothengineBacked(int index) {
      if (futuresCompletableActive) {
         return 0.0F;
      } else if (kothengineNativeImageBackedTextures[index] == null && !canKothengineFutures(index)) {
         return 0.0F;
      } else {
         long kothengineBackedValue = kothengineTimes[index];
         float millis = (float)(System.nanoTime() - kothengineBackedValue) / 1000000.0F;
         return AmountPreviewUtils.getAmount6(millis / 220.0F);
      }
   }

   private TextureImageUtils() {
   }

   private static int getValue(int textureImageLimit) {
      return textureImageLimit < 0 ? 0 : (textureImageLimit >= 4 ? 3 : textureImageLimit);
   }

   public static String formatGrassLight(int grassLightValue) {
      return GrassDarkUtils.grassLightTexts[getValue(grassLightValue)];
   }

   private static boolean canKothengineFutures(int index) {
      CompletableFuture completableFuture = completableFutures[index];
      if (completableFuture == null) {
         updateFuturesCompletable();
         return false;
      } else if (!completableFuture.isDone()) {
         return false;
      } else {
         completableFutures[index] = null;

         try {
            int[] join = (int[])completableFuture.join();
            NativeImage nativeImage = new NativeImage(256, 160, false);

            for (int i = 0; i < join.length; i++) {
               nativeImage.setColorArgb(i % 256, i / 256, join[i]);
            }

            String kothengineFuturesText = "koth_preview_backdrop_" + index;
            NativeImageBackedTexture nativeImageBackedTexture = new NativeImageBackedTexture(() -> kothengineFuturesText, nativeImage);
            Identifier of = Identifier.of("kothengine", "gen/preview_backdrop_" + index);
            MinecraftClient.getInstance().getTextureManager().registerTexture(of, nativeImageBackedTexture);
            kothengineNativeImageBackedTextures[index] = nativeImageBackedTexture;
            kothengineTimes[index] = System.nanoTime();
            return true;
         } catch (Throwable var7) {
            handleFlag(var7);
            return false;
         }
      }
   }

   private static void handleFlag(Throwable throwable) {
      if (!futuresCompletableActive) {
         futuresCompletableActive = true;
      }
   }
}
