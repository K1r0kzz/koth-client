package dev.koth.visuals.module.impl.cosmetics.wings;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.koth.visuals.KothBase;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.OptionalDouble;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import dev.koth.visuals.annotations.Nullable;

public final class WingTextures {
   public static final Identifier ALBEDO = KothBase.id("wings/feathers");
   public static final Identifier GLOW = KothBase.id("wings/glow");
   private static final int LEVELS = 5;
   @Nullable
   private static CompletableFuture<WingTextures.TexturePair> painting;
   private static long paintedFrom;
   private static volatile long paintMillis;
   @Nullable
   private static WingTextures.WingTexture albedo;
   @Nullable
   private static WingTextures.WingTexture glow;
   @Nullable
   private static GpuSampler sampler;
   private static boolean broken;

   private WingTextures() {
   }

   public static void prepare() {
      if (painting == null && albedo == null && !broken) {
         paintedFrom = System.nanoTime();
         painting = CompletableFuture.supplyAsync(() -> {
            long now = System.nanoTime();
            int[][] nativeImageArray = WingAtlas.paint();
            WingTextures.TexturePair texturePair = new WingTextures.TexturePair(levels(nativeImageArray[0], 2048, 1024), levels(nativeImageArray[1], 1024, 512));
            paintMillis = (System.nanoTime() - now) / 1000000L;
            return texturePair;
         });
      }
   }

   public static boolean ready() {
      if (albedo != null) {
         return true;
      } else if (broken) {
         return false;
      } else {
         prepare();
         if (painting != null && painting.isDone()) {
            try {
               WingTextures.TexturePair texturePair = painting.join();
               painting = null;
               GpuDevice device = RenderSystem.getDevice();
               if (sampler == null) {
                  int maxSupportedAnisotropy = Math.max(1, Math.min(8, device.getMaxSupportedAnisotropy()));
                  sampler = device.createSampler(
                     AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, maxSupportedAnisotropy, OptionalDouble.empty()
                  );
               }

               try {
                  albedo = new WingTextures.WingTexture("KOTH wing feathers", texturePair.albedo, sampler);
                  glow = new WingTextures.WingTexture("KOTH wing glow", texturePair.glow, sampler);
               } finally {
                  texturePair.close();
               }

               MinecraftClient client = MinecraftClient.getInstance();
               client.getTextureManager().registerTexture(ALBEDO, albedo);
               client.getTextureManager().registerTexture(GLOW, glow);
               KothBase.LOGGER
                  .info(
                     "KOTH wings: feathers painted in {} ms, on the GPU {} ms after they were asked for",
                     paintMillis,
                     (System.nanoTime() - paintedFrom) / 1000000L
                  );
               return true;
            } catch (Exception exception) {
               KothBase.LOGGER.error("KOTH wings: the feathers could not be made", exception);
               broken = true;
               return false;
            }
         } else {
            return false;
         }
      }
   }

   @Nullable
   static GpuTextureView albedoView() {
      return albedo == null ? null : albedo.getGlTextureView();
   }

   @Nullable
   static GpuTextureView glowView() {
      return glow == null ? null : glow.getGlTextureView();
   }

   @Nullable
   static GpuSampler sampler() {
      return sampler;
   }

   static void dump(Path path) throws IOException {
      int[][] nativeImageArray = WingAtlas.paint();
      Files.createDirectories(path);
      save(nativeImageArray[0], 2048, 1024, path.resolve("feathers.png"));
      save(nativeImageArray[1], 1024, 512, path.resolve("glow.png"));
   }

   private static void save(int[] pixels, int width, int height, Path resolve) throws IOException {
      NativeImage nativeImage = new NativeImage(width, height, false);

      try {
         for (int i = 0; i < height; i++) {
            for (int j = 0; j < width; j++) {
               nativeImage.setColorArgb(j, i, pixels[i * width + j]);
            }
         }

         nativeImage.writeTo(resolve);
      } catch (Throwable error) {
         try {
            nativeImage.close();
         } catch (Throwable saveError) {
            error.addSuppressed(saveError);
         }

         throw error;
      }

      nativeImage.close();
   }

   private static NativeImage[] levels(int[] pixels, int fullWidth, int fullHeight) {
      NativeImage[] nativeImages = new NativeImage[5];
      int width = fullWidth;
      int height = fullHeight;
      int[] halve = pixels;

      for (int i = 0; i < 5; i++) {
         NativeImage nativeImage = new NativeImage(width, height, false);

         for (int j = 0; j < height; j++) {
            for (int k = 0; k < width; k++) {
               nativeImage.setColorArgb(k, j, halve[j * width + k]);
            }
         }

         nativeImages[i] = nativeImage;
         if (i + 1 < 5) {
            halve = WingAtlas.halve(halve, width, height);
            width = Math.max(1, width / 2);
            height = Math.max(1, height / 2);
         }
      }

      return nativeImages;
   }

   private static final class WingTexture extends AbstractTexture {
      WingTexture(String text, NativeImage[] albedo, GpuSampler sampler) {
         GpuDevice device = RenderSystem.getDevice();
         this.glTexture = device.createTexture(() -> text, 5, TextureFormat.RGBA8, albedo[0].getWidth(), albedo[0].getHeight(), 1, albedo.length);
         this.glTextureView = device.createTextureView(this.glTexture);
         this.sampler = sampler;
         CommandEncoder commandEncoder = device.createCommandEncoder();

         for (int i = 0; i < albedo.length; i++) {
            NativeImage nativeImage = albedo[i];
            commandEncoder.writeToTexture(this.glTexture, nativeImage, i, 0, 0, 0, nativeImage.getWidth(), nativeImage.getHeight(), 0, 0);
         }
      }
   }

   private record TexturePair(NativeImage[] albedo, NativeImage[] glow) {
      void close() {
         for (NativeImage nativeImage : this.albedo) {
            nativeImage.close();
         }

         for (NativeImage nativeImage : this.glow) {
            nativeImage.close();
         }
      }
   }
}
