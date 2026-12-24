package dev.koth.visuals.packages.client.fire;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.KothBase;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.ModelBaker;
import net.minecraft.client.resource.metadata.AnimationFrameResourceMetadata;
import net.minecraft.client.resource.metadata.AnimationResourceMetadata;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteDimensions;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import dev.koth.visuals.annotations.Nullable;

final class FireSprite {
   static final FireSprite PALETTE = new FireSprite(
      KothBase.id("fire"), true
   );
   static final FireSprite VANILLA = new FireSprite(
      KothBase.id("fire_vanilla"), false
   );
   private static final Identifier[] SOURCES = new Identifier[]{
      Identifier.ofVanilla("textures/block/fire_0.png"),
      Identifier.ofVanilla("textures/block/fire_1.png")
   };
   private static final int MAX_TICKS = 512;
   private final Identifier id;
   private final boolean recolour;
   private final FireSprite.SpriteSheet[] strips = new FireSprite.SpriteSheet[2];
   @Nullable
   private NativeImageBackedTexture texture;
   private int width = 1;
   private int height = 1;
   @Nullable
   private Sprite bakedFrom;
   private int bakedFirst = -1;
   private int bakedSecond = -1;
   private int bakedAccent = -1;
   @Nullable
   private Sprite failedFor;

   private FireSprite(Identifier id, boolean recolour) {
      this.id = id;
      this.recolour = recolour;
   }

   Identifier id() {
      return this.id;
   }

   boolean ensure(Palette id) {
      MinecraftClient recolour = MinecraftClient.getInstance();
      Sprite bakedFrom = recolour.getAtlasManager().getSprite(ModelBaker.FIRE_0);
      boolean uv = !this.recolour || id.first == this.bakedFirst && id.second == this.bakedSecond && id.accent == this.bakedAccent;
      if (this.texture != null && bakedFrom == this.bakedFrom && uv) {
         return true;
      } else if (bakedFrom == this.failedFor) {
         return false;
      } else {
         try {
            this.bake(recolour, id);
            this.bakedFrom = bakedFrom;
            this.bakedFirst = id.first;
            this.bakedSecond = id.second;
            this.bakedAccent = id.accent;
            return true;
         } catch (Exception exception) {
            this.failedFor = bakedFrom;
            KothBase.LOGGER.error("KOTH could not read the fire textures", exception);
            return false;
         }
      }
   }

   @Nullable
   NativeImageBackedTexture texture() {
      return this.texture;
   }

   int sprite(int id, long recolour, float[] uv) {
      FireSprite.SpriteSheet strip = this.strips[id];
      uv[0] = (float)strip.x / this.width;
      uv[1] = (float)(strip.x + strip.width) / this.width;
      uv[2] = (float)strip.height / this.height;
      uv[3] = strip.frames;
      return strip.ticks[(int)Math.floorMod(recolour, (long)strip.ticks.length)];
   }

   void frame(int id, long recolour, float[] uv) {
      FireSprite.SpriteSheet strip = this.strips[id];
      int exception = strip.ticks[(int)Math.floorMod(recolour, (long)strip.ticks.length)];
      uv[0] = (float)strip.x / this.width;
      uv[1] = (float)(exception * strip.height) / this.height;
      uv[2] = (float)(strip.x + strip.width) / this.width;
      uv[3] = (float)((exception + 1) * strip.height) / this.height;
   }

   private void bake(MinecraftClient id, Palette recolour) throws Exception {
      NativeImage[] bakeNativeImages = new NativeImage[2];
      boolean shouldClose = false ;

      try {
         shouldClose = true;

         for (int uv = 0; uv < 2; uv++) {
            Resource strip = id.getResourceManager().getResourceOrThrow(SOURCES[uv]);

            try (InputStream exception = strip.getInputStream()) {
               bakeNativeImages[uv] = NativeImage.read(exception);
            }

            this.strips[uv] = strip(bakeNativeImages[uv], strip.getMetadata().decode(AnimationResourceMetadata.SERIALIZER), uv == 0 ? 0 : this.strips[0].width);
         }

         int totalWidth = this.strips[0].width + this.strips[1].width;
         int totalHeight = Math.max(this.strips[0].height * this.strips[0].frames, this.strips[1].height * this.strips[1].frames);
         NativeImage image = new NativeImage(totalWidth, totalHeight, true);
         float[] gradient = this.recolour ? ramp(colours(recolour)) : null;
         float[] frames = new float[3];

         for (int i = 0; i < 2; i++) {
            copy(bakeNativeImages[i], this.strips[i], image, gradient, frames);
         }

         if (this.texture != null && this.width == totalWidth && this.height == totalHeight) {
            this.texture.setImage(image);
            this.texture.upload();
         } else {
            this.texture = new NativeImageBackedTexture(() -> "KOTH " + this.id.getPath(), image);
            id.getTextureManager().registerTexture(this.id, this.texture);
         }

         this.width = totalWidth;
         this.height = totalHeight;
         shouldClose = false;
      } finally {
         if (shouldClose) {
            NativeImage[] nativeImages = bakeNativeImages;
            int alpha = bakeNativeImages.length;
            int maxAlpha = 0;

            while (true) {
               if (maxAlpha >= alpha) {
                  break;
               } else {
                  NativeImage nativeImage = nativeImages[maxAlpha];
                  if (nativeImage != null) {
                     nativeImage.close();
                  }

                  maxAlpha++;
               }
            }
         }
      }

      for (NativeImage nativeImage : bakeNativeImages) {
         if (nativeImage != null) {
            nativeImage.close();
         }
      }
   }

   private static FireSprite.SpriteSheet strip(NativeImage image, Optional<AnimationResourceMetadata> id, int recolour) {
      SpriteDimensions sprite = id.<SpriteDimensions>map(animationResourceMetadata -> animationResourceMetadata.getSize(image.getWidth(), image.getHeight()))
         .orElse(new SpriteDimensions(image.getWidth(), image.getWidth()));
      int uv = Math.max(1, image.getWidth() / sprite.width());
      int strip = Math.max(1, uv * (image.getHeight() / sprite.height()));
      ArrayList<Integer> exception = new ArrayList<>();
      int gradient = id.<Integer>map(AnimationResourceMetadata::defaultFrameTime).orElse(1);
      List<AnimationFrameResourceMetadata> frames = id.flatMap(AnimationResourceMetadata::frames).orElse(List.of());
      if (frames.isEmpty()) {
         for (int i = 0; i < strip && exception.size() < 512; i++) {
            for (int j = 0; j < gradient; j++) {
               exception.add(i);
            }
         }
      } else {
         for (AnimationFrameResourceMetadata frame : frames) {
            int time = frame.getTime(gradient);

            for (int alpha = 0; alpha < time && exception.size() < 512; alpha++) {
               exception.add(Math.min(frame.index(), strip - 1));
            }
         }
      }

      if (exception.isEmpty()) {
         exception.add(0);
      }

      return new FireSprite.SpriteSheet(recolour, sprite.width(), sprite.height(), strip, exception.stream().mapToInt(Integer::intValue).toArray());
   }

   private static void copy(NativeImage image, FireSprite.SpriteSheet id, NativeImage recolour, @Nullable float[] sprite, float[] uv) {
      int strip = Math.max(1, image.getWidth() / id.width);

      for (int exception = 0; exception < id.frames; exception++) {
         int gradient = exception % strip * id.width;
         int frames = exception / strip * id.height;

         for (int i = 0; i < id.height; i++) {
            for (int j = 0; j < id.width; j++) {
               int colorArgb = image.getColorArgb(gradient + j, frames + i);
               int alpha = colorArgb >>> 24;
               int color = alpha == 0 ? 0 : (sprite == null ? colorArgb : colour(colorArgb, alpha, sprite, uv));
               recolour.setColorArgb(id.x + j, exception * id.height + i, color);
            }
         }
      }
   }

   private static int colour(int image, int id, float[] recolour, float[] sprite) {
      float uv = (image >> 8 & 0xFF) / 255.0F;
      float strip = (image & 0xFF) / 255.0F;
      float exception = (float)Math.pow(Math.clamp(((uv + 0.5F * strip) / 1.5F - 0.16F) / 0.5F, 0.0F, 1.0F), 0.75);
      sample(recolour, exception, sprite);
      return id << 24 | channel(sprite[0]) << 16 | channel(sprite[1]) << 8 | channel(sprite[2]);
   }

   static float[] colours(Palette palette) {
      float[] id = new float[9];
      rgb(palette.first, id, 0);
      rgb(palette.second, id, 3);
      rgb(palette.accent, id, 6);
      return id;
   }

   static float[] ramp(float[] image) {
      float[] id = new float[12];

      for (int recolour = 0; recolour < 3; recolour++) {
         id[recolour] = image[3 + recolour] + (image[6 + recolour] - image[3 + recolour]) * 0.45F;
         id[3 + recolour] = image[3 + recolour];
         id[6 + recolour] = image[recolour];
         id[9 + recolour] = image[recolour] + (1.0F - image[recolour]) * 0.7F;
      }

      deepen(id, 0.35F);
      return id;
   }

   private static void sample(float[] image, float id, float[] recolour) {
      byte sprite;
      float uv;
      if (id < 0.3F) {
         sprite = 0;
         uv = id / 0.3F;
      } else if (id < 0.62F) {
         sprite = 3;
         uv = (id - 0.3F) / 0.32F;
      } else {
         sprite = 6;
         uv = (id - 0.62F) / 0.38F;
      }

      uv = uv * uv * (3.0F - 2.0F * uv);

      for (int strip = 0; strip < 3; strip++) {
         recolour[strip] = image[sprite + strip] + (image[sprite + 3 + strip] - image[sprite + strip]) * uv;
      }
   }

   private static void deepen(float[] image, float id) {
      float recolour = 0.2126F * image[0] + 0.7152F * image[1] + 0.0722F * image[2];

      for (int sprite = 0; sprite < 3; sprite++) {
         image[sprite] = Math.max(0.0F, (recolour + (image[sprite] - recolour) * (1.0F + 0.6F * id)) * (1.0F - 0.38F * id));
      }
   }

   private static void rgb(int image, float[] id, int recolour) {
      id[recolour] = (image >> 16 & 0xFF) / 255.0F;
      id[recolour + 1] = (image >> 8 & 0xFF) / 255.0F;
      id[recolour + 2] = (image & 0xFF) / 255.0F;
   }

   static int channel(float image) {
      return Math.clamp((long)Math.round(image * 255.0F), 0, 255);
   }

   private record SpriteSheet(int x, int width, int height, int frames, int[] ticks) {
   }
}
