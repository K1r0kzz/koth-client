package dev.koth.engine.mixins;

import dev.koth.engine.categories.misc.NameProtect;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({TextRenderer.class})
public class MixinTextRendererNameProtect {
   @ModifyVariable(
      method = {"method_27525(Lnet/minecraft/class_5348;)I"},
      at = {@At("HEAD")},
      argsOnly = true,
      require = 0
   )
   private StringVisitable koth_maskMeasuredName(StringVisitable stringVisitable) {
      return (StringVisitable)(stringVisitable instanceof Text t && NameProtect.isFlag() ? NameProtect.getDisplayName(t) : stringVisitable);
   }
}
