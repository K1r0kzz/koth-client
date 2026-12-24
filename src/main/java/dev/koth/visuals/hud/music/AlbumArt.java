package dev.koth.visuals.hud.music;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.render.ColorUtil;
import dev.koth.visuals.render.Texture;
import dev.koth.visuals.gui.ThemePalette;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImage.Format;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

final class AlbumArt {
   private static final int MAX = 256;
   private static final float WAIT = 1.6F;
   private static final ExecutorService DECODER = Executors.newSingleThreadExecutor(command -> {
      Thread thread = new Thread(command, "KOTH Album Art");
      thread.setDaemon(true);
      thread.setPriority(4);
      return thread;
   });
   @Nullable
   private Texture current;
   private String currentKey = "";
   @Nullable
   private Texture previous;
   private float fade = 1.0F;
   @Nullable
   private CompletableFuture<AlbumArt.DecodedArt> pending;
   private String pendingKey = "";
   private String wanted = "";
   private float waited;
   private int accent = ThemePalette.PURPLE;
   private int accentTarget = ThemePalette.PURPLE;

   void want(String wanted) {
      if (!wanted.equals(this.wanted)) {
         this.wanted = wanted;
         this.waited = 0.0F;
      }
   }

   void offer(String pendingKey, byte[] bytes) {
      if (!pendingKey.equals(this.currentKey) && !pendingKey.equals(this.pendingKey)) {
         this.pendingKey = pendingKey;
         var future = this.pending;
         this.pending = CompletableFuture.supplyAsync(() -> decode(pendingKey, bytes), DECODER);
         if (future != null) {
            future.thenAccept(discarded -> discarded.image().close());
         }
      }
   }

   void update(float amount) {
      var future = this.pending;
      if (future != null && future.isDone()) {
         this.pending = null;
         this.pendingKey = "";

         try {
            AlbumArt.DecodedArt decodedArt = future.join();
            if (decodedArt.key().equals(this.wanted)) {
               this.show(Texture.of("album art", decodedArt.image()), decodedArt.key(), decodedArt.accent());
            } else {
               decodedArt.image().close();
            }
         } catch (Exception exception) {
            KothBase.LOGGER.debug("Could not decode album art", exception);
         }
      }

      if (!this.wanted.equals(this.currentKey)) {
         this.waited += amount;
         if (this.waited > 1.6F && this.current != null) {
            this.show(null, this.wanted, ThemePalette.PURPLE);
         }
      }

      if (this.fade < 1.0F) {
         this.fade = Math.min(1.0F, this.fade + amount / 0.45F);
         if (this.fade >= 1.0F && this.previous != null) {
            this.previous.close();
            this.previous = null;
         }
      }

      if (this.current == null) {
         this.accentTarget = ThemePalette.PURPLE;
      }

      this.accent = ColorUtil.lerp(this.accent, this.accentTarget, Math.min(1.0F, amount * 3.5F));
   }

   private void show(@Nullable Texture current, String currentKey, int targetAccent) {
      if (this.previous != null) {
         this.previous.close();
      }

      this.previous = this.current;
      this.current = current;
      this.currentKey = currentKey;
      this.fade = this.previous == null && current == null ? 1.0F : 0.0F;
      this.accentTarget = targetAccent;
   }

   void clear() {
      this.wanted = "";
      if (this.current != null || this.previous != null) {
         this.show(null, "", ThemePalette.PURPLE);
      }
   }

   @Nullable
   Texture current() {
      return this.current;
   }

   @Nullable
   Texture previous() {
      return this.previous;
   }

   float fade() {
      return this.fade;
   }

   int accent() {
      return this.accent;
   }

   private static AlbumArt.DecodedArt decode(String pendingKey, byte[] bytes) {
      ByteBuffer buffer = MemoryUtil.memAlloc(bytes.length);

      AlbumArt.DecodedArt decodedArt;
      try {
         MemoryStack stackPush = MemoryStack.stackPush();

         try {
            buffer.put(bytes).flip();
            IntBuffer widthBuffer = stackPush.mallocInt(1);
            IntBuffer heightBuffer = stackPush.mallocInt(1);
            IntBuffer channelsBuffer = stackPush.mallocInt(1);
            ByteBuffer pixels = STBImage.stbi_load_from_memory(buffer, widthBuffer, heightBuffer, channelsBuffer, 4);
            if (pixels == null) {
               throw new IllegalStateException(new IOException("Unreadable cover: " + STBImage.stbi_failure_reason()));
            }

            try {
               NativeImage nativeImage = squareAndScale(pixels, widthBuffer.get(0), heightBuffer.get(0));
               decodedArt = new AlbumArt.DecodedArt(pendingKey, nativeImage, accentOf(nativeImage));
            } finally {
               STBImage.stbi_image_free(pixels);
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
      } finally {
         MemoryUtil.memFree(buffer);
      }

      return decodedArt;
   }

   private static NativeImage squareAndScale(ByteBuffer pixels, int width, int height) {
      int size = Math.min(width, height);
      int offsetX = (width - size) / 2;
      int offsetY = (height - size) / 2;
      int targetSize = Math.min(256, size);
      NativeImage nativeImage = new NativeImage(Format.RGBA, targetSize, targetSize, false);
      double scale = (double)size / targetSize;

      for (int i = 0; i < targetSize; i++) {
         int startSourceY = offsetY + (int)Math.floor(i * scale);
         int endSourceY = Math.max(startSourceY + 1, offsetY + (int)Math.floor((i + 1) * scale));

         for (int j = 0; j < targetSize; j++) {
            int startSourceX = offsetX + (int)Math.floor(j * scale);
            int endSourceX = Math.max(startSourceX + 1, offsetX + (int)Math.floor((j + 1) * scale));
            long sumRed = 0L;
            long sumGreen = 0L;
            long sumBlue = 0L;
            long sumAlpha = 0L;
            int samples = 0;

            for (int sy = startSourceY; sy < endSourceY; sy++) {
               for (int sx = startSourceX; sx < endSourceX; sx++) {
                  int index = (sy * width + sx) * 4;
                  sumRed += pixels.get(index) & 255;
                  sumGreen += pixels.get(index + 1) & 255;
                  sumBlue += pixels.get(index + 2) & 255;
                  sumAlpha += pixels.get(index + 3) & 255;
                  samples++;
               }
            }

            nativeImage.setColorArgb(j, i, (int)(sumAlpha / samples) << 24 | (int)(sumRed / samples) << 16 | (int)(sumGreen / samples) << 8 | (int)(sumBlue / samples));
         }
      }

      return nativeImage;
   }

   private static int accentOf(NativeImage nativeImage) {
      int bins = 24;
      float[] weights = new float[bins];
      float[] redSums = new float[bins];
      float[] greenSums = new float[bins];
      float[] blueSums = new float[bins];
      float[] hsvResult = new float[3];
      float totalWeight = 0.0F;

      for (int y = 0; y < nativeImage.getHeight(); y += 2) {
         for (int x = 0; x < nativeImage.getWidth(); x += 2) {
            int argb = nativeImage.getColorArgb(x, y);
            float red = (argb >> 16 & 0xFF) / 255.0F;
            float green = (argb >> 8 & 0xFF) / 255.0F;
            float blue = (argb & 0xFF) / 255.0F;
            hsv(red, green, blue, hsvResult);
            if (!(hsvResult[1] < 0.2F) && !(hsvResult[2] < 0.18F)) {
               float weight = hsvResult[1] * hsvResult[1] * hsvResult[2];
               int bin = Math.min(bins - 1, (int)(hsvResult[0] * bins));
               weights[bin] += weight;
               redSums[bin] += red * weight;
               greenSums[bin] += green * weight;
               blueSums[bin] += blue * weight;
               totalWeight += weight;
            }
         }
      }

      int bestBin = -1;
      float bestScore = 0.0F;

      for (int i = 0; i < bins; i++) {
         float score = weights[i] + 0.5F * (weights[(i + bins - 1) % bins] + weights[(i + 1) % bins]);
         if (score > bestScore) {
            bestScore = score;
            bestBin = i;
         }
      }

      int quarterArea = nativeImage.getWidth() / 2 * (nativeImage.getHeight() / 2);
      if (bestBin >= 0 && !(weights[bestBin] <= 0.0F) && !(totalWeight < quarterArea * 0.012F)) {
         float avgRed = redSums[bestBin] / weights[bestBin];
         float avgGreen = greenSums[bestBin] / weights[bestBin];
         float avgBlue = blueSums[bestBin] / weights[bestBin];
         hsv(avgRed, avgGreen, avgBlue, hsvResult);
         return hsvToArgb(hsvResult[0], Math.max(0.42F, Math.min(0.82F, hsvResult[1])), Math.max(0.8F, Math.min(0.98F, hsvResult[2])));
      } else {
         return ThemePalette.PURPLE;
      }
   }

   private static void hsv(float red, float green, float blue, float[] out) {
      float maxComponent = Math.max(red, Math.max(green, blue));
      float minComponent = Math.min(red, Math.min(green, blue));
      float chroma = maxComponent - minComponent;
      float hue;
      if (chroma <= 1.0E-6F) {
         hue = 0.0F;
      } else if (maxComponent == red) {
         hue = ((green - blue) / chroma + (green < blue ? 6 : 0)) / 6.0F;
      } else if (maxComponent == green) {
         hue = ((blue - red) / chroma + 2.0F) / 6.0F;
      } else {
         hue = ((red - green) / chroma + 4.0F) / 6.0F;
      }

      out[0] = hue;
      out[1] = maxComponent <= 0.0F ? 0.0F : chroma / maxComponent;
      out[2] = maxComponent;
   }

   private static int hsvToArgb(float hue, float saturation, float brightness) {
      int sector = (int)Math.floor(hue * 6.0F) % 6;
      float fraction = hue * 6.0F - (float)Math.floor(hue * 6.0F);
      float low = brightness * (1.0F - saturation);
      float falling = brightness * (1.0F - fraction * saturation);
      float rising = brightness * (1.0F - (1.0F - fraction) * saturation);
      float red;
      float green;
      float blue;
      switch (sector) {
         case 0:
            red = brightness;
            green = rising;
            blue = low;
            break;
         case 1:
            red = falling;
            green = brightness;
            blue = low;
            break;
         case 2:
            red = low;
            green = brightness;
            blue = rising;
            break;
         case 3:
            red = low;
            green = falling;
            blue = brightness;
            break;
         case 4:
            red = rising;
            green = low;
            blue = brightness;
            break;
         default:
            red = brightness;
            green = low;
            blue = falling;
      }

      return ColorUtil.argb(1.0F, red, green, blue);
   }

   private record DecodedArt(String key, NativeImage image, int accent) {
   }
}
