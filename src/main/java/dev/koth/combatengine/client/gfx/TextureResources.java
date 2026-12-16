package dev.koth.combatengine.client.gfx;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;

public class TextureResources {
   private static final MinecraftClient CLIENT = MinecraftClient.getInstance();
   private static final Map<String, TextureView> playerHeads = new HashMap<>();

   private TextureResources() {
   }

   public static TextureView playerHead(PlayerListEntry player) {
      if (player == null) {
         return null;
      } else {
         Identifier skin = player.getSkinTextures().body().texturePath();
         String key = skin.toString();
         TextureView cached = playerHeads.get(key);
         if (cached != null) {
            return cached;
         } else {
            TextureView head = createPlayerHead(skin);
            if (head == null) {
               return null;
            } else {
               playerHeads.put(key, head);
               return head;
            }
         }
      }
   }

   private static TextureView createPlayerHead(Identifier skin) {
      NativeImage image = readImage(skin);
      if (image == null) {
         return null;
      } else {
         Object var3;
         try {
            ByteBuffer pixels = extractFaceRgba(image);
            if (pixels != null) {
               return ImageDecoder.uploadRgba(KothCombatClient.renderDevice, pixels, 8, 8);
            }

            var3 = null;
         } finally {
            image.close();
         }

         return (TextureView)var3;
      }
   }

   private static NativeImage readImage(Identifier skin) {
      if (CLIENT.getTextureManager().getTexture(skin) instanceof NativeImageBackedTexture imageTexture && imageTexture.getImage() != null) {
         return copyImage(imageTexture.getImage());
      } else {
         try {
            Optional<Resource> resource = CLIENT.getResourceManager().getResource(skin);
            if (resource.isEmpty()) {
               return null;
            } else {
               NativeImage var4;
               try (InputStream input = resource.get().getInputStream()) {
                  var4 = NativeImage.read(input);
               }

               return var4;
            }
         } catch (Exception var8) {
            return null;
         }
      }
   }

   private static NativeImage copyImage(NativeImage source) {
      NativeImage copy = new NativeImage(source.getWidth(), source.getHeight(), true);

      for (int y = 0; y < source.getHeight(); y++) {
         for (int x = 0; x < source.getWidth(); x++) {
            copy.setColorArgb(x, y, source.getColorArgb(x, y));
         }
      }

      return copy;
   }

   private static ByteBuffer extractFaceRgba(NativeImage skin) {
      if (skin.getWidth() >= 64 && skin.getHeight() >= 32) {
         ByteBuffer pixels = MemoryUtil.memAlloc(256);

         for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
               int base = skin.getColorArgb(8 + x, 8 + y);
               int overlay = skin.getColorArgb(40 + x, 8 + y);
               TexturePixelWriter.putRgba(pixels, blendArgb(base, overlay));
            }
         }

         pixels.flip();
         return pixels;
      } else {
         return null;
      }
   }

   private static int blendArgb(int base, int overlay) {
      int overlayAlpha = overlay >>> 24 & 0xFF;
      if (overlayAlpha == 0) {
         return base;
      } else {
         float weight = overlayAlpha / 255.0F;
         int baseAlpha = base >>> 24 & 0xFF;
         int baseRed = base >>> 16 & 0xFF;
         int baseGreen = base >>> 8 & 0xFF;
         int baseBlue = base & 0xFF;
         int overlayRed = overlay >>> 16 & 0xFF;
         int overlayGreen = overlay >>> 8 & 0xFF;
         int overlayBlue = overlay & 0xFF;
         int alpha = Math.min(255, Math.round(baseAlpha + (255 - baseAlpha) * weight));
         int red = Math.round(baseRed * (1.0F - weight) + overlayRed * weight);
         int green = Math.round(baseGreen * (1.0F - weight) + overlayGreen * weight);
         int blue = Math.round(baseBlue * (1.0F - weight) + overlayBlue * weight);
         return alpha << 24 | red << 16 | green << 8 | blue;
      }
   }
}
