package dev.koth.visuals.profile;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.module.impl.cosmetics.cape.CapeRuntime;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import dev.koth.visuals.annotations.Nullable;

public final class SkinHelper {
   @Nullable
   private static Supplier<SkinTextures> lookup;
   @Nullable
   private static UUID lookupFor;

   private SkinHelper() {
   }

   @Nullable
   public static SkinTextures skin() {
      SkinTextures skinTextures = plain();
      return skinTextures == null ? null : CapeRuntime.dress(skinTextures);
   }

   @Nullable
   private static SkinTextures plain() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player != null) {
         return client.player.getSkin();
      } else {
         UUID uuidOrNull = client.getSession().getUuidOrNull();
         if (lookup == null || !uuidOrNull.equals(lookupFor)) {
            lookup = client.getSkinProvider().supplySkinTextures(client.getGameProfile(), false);
            lookupFor = uuidOrNull;
         }

         return lookup.get();
      }
   }

   @Nullable
   static GpuTextureView view(@Nullable Identifier texturePath) {
      if (texturePath == null) {
         return null;
      } else {
         try {
            AbstractTexture texture = MinecraftClient.getInstance().getTextureManager().getTexture(texturePath);
            return texture.getGlTextureView();
         } catch (IllegalStateException illegalStateException) {
            return null;
         }
      }
   }

   static GpuSampler pixels() {
      return RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
   }

   static GpuSampler capeSampler(SkinTextures skin) {
      return CapeRuntime.wears(skin) ? CapeRuntime.sampler() : pixels();
   }

   public static boolean face(Canvas canvas, float y, float width, float size, float cornerRadius, int color) {
      if (false && ClientBridge.profilePhotoDraw(canvas, y, width, size, cornerRadius, color)) {
         return true;
      } else {
         SkinTextures skinTextures = plain();
         GpuTextureView texture = skinTextures == null ? null : view(skinTextures.body().texturePath());
         if (texture == null) {
            return false;
         } else {
            GpuSampler sampler = pixels();
            canvas.image(texture, sampler, false, y, width, size, size, 0.125F, 0.125F, 0.25F, 0.25F, cornerRadius, color);
            canvas.image(texture, sampler, false, y, width, size, size, 0.625F, 0.125F, 0.75F, 0.25F, cornerRadius, color);
            return true;
         }
      }
   }
}
