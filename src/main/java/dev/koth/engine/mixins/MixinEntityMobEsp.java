package dev.koth.engine.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.koth.engine.categories.visuals.MobESP;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({Entity.class})
public abstract class MixinEntityMobEsp {
   @ModifyReturnValue(
      method = {"method_5851()Z"},
      at = {@At("RETURN")}
   )
   private boolean kothe$mobEspGlow(boolean originalGlowing) {
      return originalGlowing || MobESP.getCornersOutline((Entity)(Object)this) != 0;
   }

   @ModifyReturnValue(
      method = {"method_22861()I"},
      at = {@At("RETURN")}
   )
   private int kothe$mobEspColor(int originalColor) {
      int color = MobESP.getCornersOutline((Entity)(Object)this);
      return color != 0 ? color : originalColor;
   }
}
