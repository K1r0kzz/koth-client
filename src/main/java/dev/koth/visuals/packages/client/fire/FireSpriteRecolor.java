package dev.koth.visuals.packages.client.fire;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.mixin.SpriteContentsAnimationMixin2;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.player.LowFire;
import dev.koth.visuals.render.SpriteContentsAccess;
import dev.koth.visuals.gui.HsvColorPicker;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.model.ModelBaker;
import net.minecraft.client.texture.MipmapHelper;
import net.minecraft.client.texture.MipmapStrategy;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.texture.SpriteContents.Animator;
import net.minecraft.client.util.SpriteIdentifier;

public final class FireSpriteRecolor {
   private static final SpriteIdentifier[] SPRITES = new SpriteIdentifier[]{
      ModelBaker.FIRE_0,
      ModelBaker.FIRE_1,
      TexturedRenderLayers.BLOCK_SPRITE_MAPPER
         .mapVanilla("soul_fire_0"),
      TexturedRenderLayers.BLOCK_SPRITE_MAPPER
         .mapVanilla("soul_fire_1")
   };
   private static final double TAU = Math.PI * 2;
   private static final float SOUL_HUE = -0.11F;
   private static final float SOUL_SATURATION = 1.1F;
   private static final Sprite[] applied = new Sprite[SPRITES.length];
   private static int appliedKey;
   private static final Sprite[] failed = new Sprite[SPRITES.length];
   private static int failedKey;

   private FireSpriteRecolor() {
   }

   public static boolean active() {
      return appliedKey != 0;
   }

   static void update() {
      LowFire lowFire = ModuleManager.LOW_FIRE;
      MinecraftClient client = MinecraftClient.getInstance();
      boolean enabled = lowFire.enabled() && lowFire.ground.enabled();
      Palette resolve = Palette.resolve(lowFire.palette.get(), lowFire.color.argb());
      float floatValue = lowFire.groundHeight.floatValue();
      int updateAppliedKey = enabled ? Objects.hash(resolve.first, resolve.second, resolve.accent, Float.floatToIntBits(floatValue)) | 1 : 0;
      Sprite[] sprites = new Sprite[SPRITES.length];

      for (int i = 0; i < SPRITES.length; i++) {
         sprites[i] = client.getAtlasManager().getSprite(SPRITES[i]);
      }

      if (!Arrays.equals(sprites, applied)) {
         appliedKey = 0;
      }

      if (updateAppliedKey != appliedKey && (updateAppliedKey != failedKey || !Arrays.equals(sprites, failed))) {
         try {
            if (enabled) {
               float[] ramp = FireSprite.ramp(FireSprite.colours(resolve));
               int[] stops = stops(ramp, 0.0F, 1.0F);
               int[] updateStops = stops(ramp, -0.11F, 1.1F);

               for (int j = 0; j < SPRITES.length; j++) {
                  write(sprites[j], j < 2 ? stops : updateStops, floatValue, j + 1);
               }
            } else {
               for (Sprite sprite : sprites) {
                  restore(sprite);
               }
            }

            appliedKey = updateAppliedKey;
            System.arraycopy(sprites, 0, applied, 0, SPRITES.length);
         } catch (Throwable error) {
            failedKey = updateAppliedKey;
            System.arraycopy(sprites, 0, failed, 0, SPRITES.length);
            KothBase.LOGGER.error("KOTH could not rewrite the fire on the ground", error);
         }
      }
   }

   private static void write(Sprite sprite, int[] stops, float floatValue, int y) {
      SpriteContents contents = sprite.getContents();
      SpriteContentsAccess spriteContentsAccess = (SpriteContentsAccess)contents;
      int length = spriteContentsAccess.kothv$images().length;
      int width = contents.getWidth();
      int height = contents.getHeight();
      CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
      Animator kothv$animation = spriteContentsAccess.kothv$animation();
      if (kothv$animation == null) {
         NativeImage[] mipImages = mips(contents, frame(width, height, 0, 1, floatValue, y, stops), length);

         try {
            writeSlot(commandEncoder, sprite, mipImages);
         } finally {
            close(mipImages);
         }
      } else {
         Int2ObjectMap kothv$frames = ((SpriteContentsAnimationMixin2)kothv$animation).kothv$frames();
         int firstKey = kothv$frames.keySet().intStream().min().orElse(0);
         ObjectIterator iterator = kothv$frames.int2ObjectEntrySet().iterator();

         while (iterator.hasNext()) {
            Entry entry = (Entry)iterator.next();
            NativeImage[] nativeImages = mips(contents, frame(width, height, entry.getIntKey(), kothv$frames.size(), floatValue, y, stops), length);

            try {
               GpuTexture texture = ((GpuTextureView)entry.getValue()).texture();

               for (int i = 0; i < nativeImages.length; i++) {
                  commandEncoder.writeToTexture(texture, nativeImages[i], i, 0, 0, 0, nativeImages[i].getWidth(), nativeImages[i].getHeight(), 0, 0);
               }

               if (entry.getIntKey() == firstKey) {
                  writeSlot(commandEncoder, sprite, nativeImages);
               }
            } finally {
               close(nativeImages);
            }
         }
      }
   }

   private static void restore(Sprite sprite) {
      SpriteContents contents = sprite.getContents();
      SpriteContentsAccess spriteContentsAccess = (SpriteContentsAccess)contents;
      NativeImage[] kothv$images = spriteContentsAccess.kothv$images();
      int width = contents.getWidth();
      int height = contents.getHeight();
      int restoreWidth = Math.max(1, kothv$images[0].getWidth() / width);
      CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
      Animator kothv$animation = spriteContentsAccess.kothv$animation();
      if (kothv$animation != null) {
         ObjectIterator iterator = ((SpriteContentsAnimationMixin2)kothv$animation).kothv$frames().int2ObjectEntrySet().iterator();

         while (iterator.hasNext()) {
            Entry entry = (Entry)iterator.next();
            int intKey = entry.getIntKey();
            int restoreIntKey = intKey % restoreWidth * width;
            int otherIntKey = intKey / restoreWidth * height;

            for (int i = 0; i < kothv$images.length; i++) {
               commandEncoder.writeToTexture(
                  ((GpuTextureView)entry.getValue()).texture(), kothv$images[i], i, 0, 0, 0, width >> i, height >> i, restoreIntKey >> i, otherIntKey >> i
               );
            }
         }
      }

      writeSlot(commandEncoder, sprite, kothv$images);
   }

   private static void writeSlot(CommandEncoder commandEncoder, Sprite sprite, NativeImage[] mipImages) {
      GpuTexture glTexture = MinecraftClient.getInstance().getTextureManager().getTexture(sprite.getAtlasId()).getGlTexture();
      SpriteContents contents = sprite.getContents();
      int width = contents.getWidth();
      int height = contents.getHeight();
      int minU = Math.round(sprite.getMinU() * glTexture.getWidth(0)) - sprite.getX();
      int mipLevels = Math.min(mipImages.length, glTexture.getMipLevels());

      for (int i = 0; i < mipLevels; i++) {
         int mipWidth = Math.max(1, width >> i);
         int mipHeight = Math.max(1, height >> i);
         int originU = minU >> i;
         int writeSlotWidth = width + 2 * minU >> i;
         int writeSlotHeight = height + 2 * minU >> i;
         if (writeSlotWidth <= 0 || writeSlotHeight <= 0) {
            break;
         }

         NativeImage nativeImage = new NativeImage(writeSlotWidth, writeSlotHeight, false);

         try {
            for (int j = 0; j < writeSlotHeight; j++) {
               int y = Math.clamp((long)(j - originU), 0, mipHeight - 1);

               for (int k = 0; k < writeSlotWidth; k++) {
                  nativeImage.setColorArgb(k, j, mipImages[i].getColorArgb(Math.clamp((long)(k - originU), 0, mipWidth - 1), y));
               }
            }

            commandEncoder.writeToTexture(glTexture, nativeImage, i, 0, sprite.getX() >> i, sprite.getY() >> i, writeSlotWidth, writeSlotHeight, 0, 0);
         } catch (Throwable error) {
            try {
               nativeImage.close();
            } catch (Throwable writeSlotError) {
               error.addSuppressed(writeSlotError);
            }

            throw error;
         }

         nativeImage.close();
      }
   }

   private static NativeImage[] mips(SpriteContents contents, NativeImage nativeImage, int length) {
      return MipmapHelper.getMipmapLevelsImages(contents.getId(), new NativeImage[]{nativeImage}, length - 1, MipmapStrategy.AUTO, 0.0F);
   }

   private static void close(NativeImage[] mipImages) {
      for (NativeImage image : mipImages) {
         image.close();
      }
   }

   private static NativeImage frame(int width, int height, int intKey, int kothv$framesCount, float floatValue, int y, int[] stops) {
      NativeImage nativeImage = new NativeImage(width, height, true);
      float frameWidth = width / 16.0F;
      double frameIntKey = (double)intKey / kothv$framesCount;
      float frameFloatValue = Math.max(2.5F * frameWidth, floatValue * height);
      float otherWidth = width / 3.0F;
      float[] heat = new float[width * height];
      Arrays.fill(heat, -1.0F);

      for (int i = 0; i < 3; i++) {
         float hash = LowFireRenderer.hash(i, y, 1);
         float frameHash = LowFireRenderer.hash(i, y, 2);
         float otherHash = LowFireRenderer.hash(i, y, 3);
         float nextWidth = (i + 0.5F) * otherWidth + (hash - 0.5F) * otherWidth * 0.35F;
         int cycles = 1 + (i + y) % 2;
         float angle = frameFloatValue
            * (
               0.68F
                  + 0.14F * otherHash
                  + 0.18F * (float)Math.sin((Math.PI * 2) * (frameIntKey * cycles + frameHash))
                  + 0.06F * (float)Math.sin((Math.PI * 2) * (frameIntKey * 3.0 + hash))
            );
         float localWidth = otherWidth * (0.56F + 0.12F * frameHash);
         float frameAngle = (float)Math.sin((Math.PI * 2) * (frameIntKey * cycles + hash)) * 1.1F * frameWidth;

         for (int j = 0; j < height; j++) {
            float frameHeight = height - 1 - j + 0.5F;
            float otherHeight = frameHeight / angle;
            if (!(otherHeight >= 1.0F)) {
               float secondWidth = localWidth * (float)Math.pow(1.0F - otherHeight, 0.75);
               float thirdWidth = nextWidth + frameAngle * otherHeight * otherHeight;

               for (int k = 0; k < width; k++) {
                  for (int index = -width; index <= width; index += width) {
                     float deltaWidth = secondWidth - Math.abs(k + 0.5F + index - thirdWidth);
                     if (deltaWidth > 0.0F) {
                        int fourthWidth = j * width + k;
                        heat[fourthWidth] = Math.max(heat[fourthWidth], Math.min(deltaWidth, (angle - frameHeight) * 0.7F));
                     }
                  }
               }
            }
         }
      }

      for (int value = 0; value < height; value++) {
         float frameHeight = (height - 1 - value) / frameWidth;

         for (int x = 0; x < width; x++) {
            float otherHeight = heat[value * width + x];
            if (!(otherHeight < 0.0F)) {
               otherHeight = otherHeight / frameWidth + Math.max(0.0F, 0.7F - frameHeight * 0.5F);
               int stop = otherHeight < 0.9F ? stops[0] : (otherHeight < 1.9F ? stops[1] : (otherHeight < 3.1F ? stops[2] : stops[3]));
               nativeImage.setColorArgb(x, value, 0xFF000000 | stop);
            }
         }
      }

      int maxI = Math.max(1, Math.round(frameWidth));

      for (int value = 0; value < 2; value++) {
         double frac = LowFireRenderer.frac(frameIntKey * (1 + value) + LowFireRenderer.hash(value, y, 7));
         if (!(frac >= 0.35)) {
            double frameFrac = frac / 0.35;
            int floorMod = Math.floorMod((int)((value + 0.5F) * otherWidth * 1.5F + LowFireRenderer.hash(value, y, 8) * otherWidth), width);
            int deltaHeight = (int)Math.round(height - 1 - (frameFloatValue * 0.9 + frameFrac * frameFloatValue * 0.8));
            int color = 0xFF000000 | (frameFrac < 0.5 ? stops[2] : stops[1]);

            for (int frameValue = 0; frameValue < maxI; frameValue++) {
               for (int otherValue = 0; otherValue < maxI; otherValue++) {
                  int frameFloorMod = floorMod + otherValue;
                  int frameDeltaHeight = deltaHeight - frameValue;
                  if (frameFloorMod < width && frameDeltaHeight >= 0 && frameDeltaHeight < height && nativeImage.getColorArgb(frameFloorMod, frameDeltaHeight) >>> 24 == 0) {
                     nativeImage.setColorArgb(frameFloorMod, frameDeltaHeight, color);
                  }
               }
            }
         }
      }

      return nativeImage;
   }

   private static int[] stops(float[] ramp, float hueShift, float saturationScale) {
      int[] stops = new int[4];

      for (int i = 0; i < 4; i++) {
         int color = FireSprite.channel(ramp[i * 3]) << 16 | FireSprite.channel(ramp[i * 3 + 1]) << 8 | FireSprite.channel(ramp[i * 3 + 2]);
         if (hueShift != 0.0F || saturationScale != 1.0F) {
            float[] rgbToHsv = HsvColorPicker.rgbToHsv(color);
            float hue = rgbToHsv[0] + hueShift;
            color = HsvColorPicker.hsvToRgb(hue - (float)Math.floor(hue), Math.min(1.0F, rgbToHsv[1] * saturationScale), rgbToHsv[2]) & 16777215;
         }

         stops[i] = color;
      }

      return stops;
   }
}
