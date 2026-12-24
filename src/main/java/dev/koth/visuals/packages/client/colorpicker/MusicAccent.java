package dev.koth.visuals.packages.client.colorpicker;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.hud.music.MusicController;
import dev.koth.visuals.hud.music.media.MediaManager;
import dev.koth.visuals.hud.music.media.NowPlaying;
import dev.koth.visuals.render.ColorUtil;
import dev.koth.visuals.render.Renderer;
import dev.koth.visuals.render.Texture;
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

public final class MusicAccent {
   private static final int SIZE = 96;
   private static final ExecutorService DECODER = Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "KOTH music colour");
      thread.setDaemon(true);
      return thread;
   });
   private static long frame = -1L;
   private static long track = Long.MIN_VALUE;
   @Nullable
   private static byte[] data;
   @Nullable
   private static CompletableFuture<MusicAccent.AccentImage> decoding;
   private static int colour;
   @Nullable
   private static Texture cover;
   @Nullable
   private static MusicAccent.CachedAccent song;
   @Nullable
   private static MusicAccent.CachedAccent fake;

   private MusicAccent() {
   }

   public static int target(int fallback) {
      if (!ModuleManager.INTERFACE.followMusic.enabled()) {
         return fallback;
      } else {
         update();
         MusicAccent.CachedAccent current = song();
         return current != null && current.colour() != 0 ? current.colour() | 0xFF000000 : fallback;
      }
   }

   public static boolean active() {
      if (!ModuleManager.INTERFACE.followMusic.enabled()) {
         return false;
      } else {
         MusicAccent.CachedAccent current = song();
         return current != null && current.colour() != 0;
      }
   }

   public static void picked() {
      if (ModuleManager.INTERFACE.followMusic.enabled()) {
         ModuleManager.INTERFACE.followMusic.set(false);
      }
   }

   @Nullable
   static MusicAccent.CachedAccent song() {
      return fake != null ? fake : song;
   }

   static void watch() {
      update();
   }

   private static void update() {
      Renderer renderer = Renderer.get();
      if (renderer.frame() != frame) {
         frame = renderer.frame();
         MediaManager mediaManager = MediaManager.get();
         mediaManager.keepAlive(false);
         NowPlaying nowPlaying = mediaManager.state();
         if (nowPlaying != null && !nowPlaying.title().isBlank()) {
            if (nowPlaying.track() != track) {
               forget();
               track = nowPlaying.track();
            }

            CompletableFuture future = decoding;
            if (future != null && future.isDone()) {
               decoding = null;

               try {
                  MusicAccent.AccentImage decoded = (MusicAccent.AccentImage)future.join();
                  if (decoded.track() == track) {
                     if (cover != null) {
                        cover.close();
                     }

                     cover = Texture.of("KOTH music cover", decoded.image());
                     colour = decoded.colour();
                  } else {
                     decoded.image().close();
                  }
               } catch (RuntimeException exception) {
                  KothBase.LOGGER.debug("Could not decode a cover for the music colour", exception);
               }
            }

            MediaManager.ArtData artwork = mediaManager.artwork();
            if (artwork != null && artwork.track() == track && artwork.data() != data && decoding == null) {
               byte[] coverData = artwork.data();
               data = coverData;
               long trackKey = track;
               decoding = CompletableFuture.supplyAsync(() -> decode(trackKey, coverData), DECODER);
            }

            MusicController musicController = MusicController.get();
            song = new MusicAccent.CachedAccent(track, musicController.shown(nowPlaying.title()), musicController.shown(nowPlaying.artist()), nowPlaying.playing(), colour, cover);
         } else {
            forget();
            song = null;
         }
      }
   }

   private static void forget() {
      track = Long.MIN_VALUE;
      data = null;
      colour = 0;
      if (cover != null) {
         cover.close();
         cover = null;
      }

      CompletableFuture future = decoding;
      decoding = null;
      if (future != null) {
         future.thenAccept(decoded -> ((MusicAccent.AccentImage)decoded).image().close());
      }
   }

   private static MusicAccent.AccentImage decode(long trackKey, byte[] encoded) {
      ByteBuffer buffer = MemoryUtil.memAlloc(encoded.length);

      MusicAccent.AccentImage accentImage;
      try {
         MemoryStack stackPush = MemoryStack.stackPush();

         try {
            buffer.put(encoded).flip();
            IntBuffer widthBuffer = stackPush.mallocInt(1);
            IntBuffer heightBuffer = stackPush.mallocInt(1);
            IntBuffer channelsBuffer = stackPush.mallocInt(1);
            ByteBuffer pixels = STBImage.stbi_load_from_memory(buffer, widthBuffer, heightBuffer, channelsBuffer, 4);
            if (pixels == null) {
               throw new IllegalStateException("Unreadable cover: " + STBImage.stbi_failure_reason());
            }

            try {
               NativeImage nativeImage = square(pixels, widthBuffer.get(0), heightBuffer.get(0));
               accentImage = new MusicAccent.AccentImage(trackKey, nativeImage, vivid(nativeImage));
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

      return accentImage;
   }

   private static NativeImage square(ByteBuffer pixels, int sourceWidth, int sourceHeight) {
      int side = Math.min(sourceWidth, sourceHeight);
      int offsetX = (sourceWidth - side) / 2;
      int offsetY = (sourceHeight - side) / 2;
      int size = Math.min(96, side);
      NativeImage nativeImage = new NativeImage(Format.RGBA, size, size, false);
      double scale = (double)side / size;

      for (int i = 0; i < size; i++) {
         int sourceYStart = offsetY + (int)(i * scale);
         int sourceYEnd = Math.max(sourceYStart + 1, offsetY + (int)((i + 1) * scale));

         for (int j = 0; j < size; j++) {
            int sourceXStart = offsetX + (int)(j * scale);
            int sourceXEnd = Math.max(sourceXStart + 1, offsetX + (int)((j + 1) * scale));
            long sumRed = 0L;
            long sumGreen = 0L;
            long sumBlue = 0L;
            long count = 0L;

            for (int sourceY = sourceYStart; sourceY < sourceYEnd; sourceY++) {
               for (int sourceX = sourceXStart; sourceX < sourceXEnd; sourceX++) {
                  int offset = (sourceY * sourceWidth + sourceX) * 4;
                  sumRed += pixels.get(offset) & 255;
                  sumGreen += pixels.get(offset + 1) & 255;
                  sumBlue += pixels.get(offset + 2) & 255;
                  count++;
               }
            }

            nativeImage.setColorArgb(j, i, 0xFF000000 | (int)(sumRed / count) << 16 | (int)(sumGreen / count) << 8 | (int)(sumBlue / count));
         }
      }

      return nativeImage;
   }

   private static int vivid(NativeImage nativeImage) {
      int bins = 24;
      float[] weights = new float[bins];
      float[] redSum = new float[bins];
      float[] greenSum = new float[bins];
      float[] blueSum = new float[bins];
      float[] hsvComponents = new float[3];
      float totalWeight = 0.0F;

      for (int i = 0; i < nativeImage.getHeight(); i++) {
         for (int j = 0; j < nativeImage.getWidth(); j++) {
            int argb = nativeImage.getColorArgb(j, i);
            float red = (argb >> 16 & 0xFF) / 255.0F;
            float green = (argb >> 8 & 0xFF) / 255.0F;
            float blue = (argb & 0xFF) / 255.0F;
            hsv(red, green, blue, hsvComponents);
            if (!(hsvComponents[1] < 0.2F) && !(hsvComponents[2] < 0.18F)) {
               float weight = hsvComponents[1] * hsvComponents[1] * hsvComponents[2];
               int bin = Math.min(bins - 1, (int)(hsvComponents[0] * bins));
               weights[bin] += weight;
               redSum[bin] += red * weight;
               greenSum[bin] += green * weight;
               blueSum[bin] += blue * weight;
               totalWeight += weight;
            }
         }
      }

      int bestBin = -1;
      float bestScore = 0.0F;

      for (int k = 0; k < bins; k++) {
         float score = weights[k] + 0.5F * (weights[(k + bins - 1) % bins] + weights[(k + 1) % bins]);
         if (score > bestScore) {
            bestScore = score;
            bestBin = k;
         }
      }

      if (bestBin >= 0 && !(weights[bestBin] <= 0.0F) && !(totalWeight < nativeImage.getWidth() * nativeImage.getHeight() * 0.012F)) {
         hsv(redSum[bestBin] / weights[bestBin], greenSum[bestBin] / weights[bestBin], blueSum[bestBin] / weights[bestBin], hsvComponents);
         return hsvToRgb(hsvComponents[0], Math.max(0.42F, Math.min(0.82F, hsvComponents[1])), Math.max(0.8F, Math.min(0.98F, hsvComponents[2])));
      } else {
         return 0;
      }
   }

   private static void hsv(float red, float green, float blue, float[] out) {
      float max = Math.max(red, Math.max(green, blue));
      float min = Math.min(red, Math.min(green, blue));
      float deltaMax = max - min;
      float hue;
      if (deltaMax <= 1.0E-6F) {
         hue = 0.0F;
      } else if (max == red) {
         hue = ((green - blue) / deltaMax + (green < blue ? 6 : 0)) / 6.0F;
      } else if (max == green) {
         hue = ((blue - red) / deltaMax + 2.0F) / 6.0F;
      } else {
         hue = ((red - green) / deltaMax + 4.0F) / 6.0F;
      }

      out[0] = hue;
      out[1] = max <= 0.0F ? 0.0F : deltaMax / max;
      out[2] = max;
   }

   private static int hsvToRgb(float hue, float saturation, float hsvComponent) {
      int sector = (int)Math.floor(hue * 6.0F) % 6;
      float fraction = hue * 6.0F - (float)Math.floor(hue * 6.0F);
      float hsvToRgbHsvComponent = hsvComponent * (1.0F - saturation);
      float otherHsvComponent = hsvComponent * (1.0F - fraction * saturation);
      float nextHsvComponent = hsvComponent * (1.0F - (1.0F - fraction) * saturation);
      float red;
      float green;
      float blue;
      switch (sector) {
         case 0:
            red = hsvComponent;
            green = nextHsvComponent;
            blue = hsvToRgbHsvComponent;
            break;
         case 1:
            red = otherHsvComponent;
            green = hsvComponent;
            blue = hsvToRgbHsvComponent;
            break;
         case 2:
            red = hsvToRgbHsvComponent;
            green = hsvComponent;
            blue = nextHsvComponent;
            break;
         case 3:
            red = hsvToRgbHsvComponent;
            green = otherHsvComponent;
            blue = hsvComponent;
            break;
         case 4:
            red = nextHsvComponent;
            green = hsvToRgbHsvComponent;
            blue = hsvComponent;
            break;
         default:
            red = hsvComponent;
            green = hsvToRgbHsvComponent;
            blue = otherHsvComponent;
      }

      return 0xFF000000 | Math.round(red * 255.0F) << 16 | Math.round(green * 255.0F) << 8 | Math.round(blue * 255.0F);
   }

   static void devSong(@Nullable String title, String artist, int colour, boolean playing) {
      if (fake != null && fake.cover() != null) {
         fake.cover().close();
      }

      if (title == null) {
         fake = null;
      } else {
         NativeImage nativeImage = new NativeImage(Format.RGBA, 96, 96, false);
         int dark = 0xFF000000 | (int)((colour >> 16 & 0xFF) * 0.22F) << 16 | (int)((colour >> 8 & 0xFF) * 0.22F) << 8 | (int)((colour & 0xFF) * 0.22F);

         for (int i = 0; i < 96; i++) {
            for (int j = 0; j < 96; j++) {
               float dx = j - 59.52F;
               float dy = i - 36.48F;
               float discMask = (float)Math.sqrt(dx * dx + dy * dy) < 19.2F ? 1.0F : 0.0F;
               float gradient = Math.min(1.0F, Math.max(0.0F, (i - 9.6F) / 86.399994F));
               int rowColour = ColorUtil.lerp(colour | 0xFF000000, dark, gradient);
               nativeImage.setColorArgb(j, i, discMask > 0.0F ? ColorUtil.lerp(colour | 0xFF000000, -1, 0.55F) : rowColour);
            }
         }

         fake = new MusicAccent.CachedAccent(title.hashCode(), title, artist, playing, vivid(nativeImage), Texture.of("KOTH dev cover", nativeImage));
      }
   }

   record CachedAccent(long key, String title, String artist, boolean playing, int colour, @Nullable Texture cover) {
   }

   private record AccentImage(long track, NativeImage image, int colour) {
   }
}
