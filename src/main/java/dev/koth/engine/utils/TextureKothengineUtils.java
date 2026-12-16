package dev.koth.engine.utils;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

public final class TextureKothengineUtils {
   private static final Map<String, Identifier> KOTHENGINE_MAP = new HashMap<>();

   public static Identifier getKothengineTexture(WarmBrainrotBase warmBrainrotBase, KothengineWarm kothengineWarm) {
      Identifier kothengine_map = KOTHENGINE_MAP.get(warmBrainrotBase.formatTungDin());
      if (kothengine_map != null) {
         return kothengine_map;
      } else {
         Identifier kothengineTexture = Identifier.of("kothengine", "brainrot/" + warmBrainrotBase.formatTungDin());
         NativeImage nativeImage = new NativeImage(kothengineWarm.kothengineValue, kothengineWarm.kothengineTextureValue, false);
         int[] kothengineValues = kothengineWarm.kothengineValues;

         for (int i = 0; i < kothengineWarm.kothengineTextureValue; i++) {
            for (int j = 0; j < kothengineWarm.kothengineValue; j++) {
               nativeImage.setColorArgb(j, i, kothengineValues[i * kothengineWarm.kothengineValue + j]);
            }
         }

         String kothengineTextureText = "koth_brainrot_" + warmBrainrotBase.formatTungDin();
         MinecraftClient.getInstance()
            .getTextureManager()
            .registerTexture(kothengineTexture, new NativeImageBackedTexture(() -> kothengineTextureText, nativeImage));
         KOTHENGINE_MAP.put(warmBrainrotBase.formatTungDin(), kothengineTexture);
         return kothengineTexture;
      }
   }

   private TextureKothengineUtils() {
   }
}
