package dev.koth.engine.mixins;

import dev.koth.engine.categories.visuals.CustomWorld;
import net.minecraft.client.render.LightmapTextureManager;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LightmapTextureManager.class})
public class MixinLightmapCustomWorld {
   @Shadow
   private boolean field_4135;

   @Inject(
      method = {"method_3314()V"},
      at = {@At("HEAD")},
      require = 0
   )
   private void kothe$keepDirty(CallbackInfo callbackInfo) {
      CustomWorld cw = CustomWorld.getCustomWorld();
      if (cw != null && cw.isCustomLightColor()) {
         this.field_4135 = true;
      }
   }

   @ModifyVariable(
      method = {"method_3313(F)V"},
      at = {@At("STORE")},
      ordinal = 0,
      require = 0
   )
   private Vector3f kothe$tintLight(Vector3f kothtintLight) {
      CustomWorld cw = CustomWorld.getCustomWorld();
      if (cw != null && cw.isCustomLightColor()) {
         int c = cw.getColorBase();
         return new Vector3f((c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F, (c & 0xFF) / 255.0F);
      } else {
         return kothtintLight;
      }
   }
}
