package dev.koth.engine.mixins;

import dev.koth.engine.categories.visuals.Fullbright;
import dev.koth.engine.core.ModuleRegistry;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin({LightmapTextureManager.class})
public class MixinLightmapTextureManager {
   @ModifyArg(
      method = {"method_3313(F)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
         ordinal = 0
      )}
   )
   private float kothe$forceAmbientLightFactor(float kothforceAmbientValue) {
      Fullbright fullbright = (Fullbright)ModuleRegistry.getModule(Fullbright.class);
      return fullbright != null && fullbright.isEnabled() ? 1.0F : kothforceAmbientValue;
   }
}
