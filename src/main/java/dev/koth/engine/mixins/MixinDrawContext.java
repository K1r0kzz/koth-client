package dev.koth.engine.mixins;

import dev.koth.engine.categories.misc.NameProtect;
import dev.koth.engine.render.MatrixWindowUtils;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({DrawContext.class})
public class MixinDrawContext {
   @Inject(
      method = {"method_44379(IIII)V"},
      at = {@At("HEAD")}
   )
   private void koth_enableScissor(int kothEnableValue, int kothEnableValue2, int kothEnableValue3, int kothEnableValue4, CallbackInfo callbackInfo) {
      MatrixWindowUtils.handleDequeWindow(kothEnableValue, kothEnableValue2, kothEnableValue3, kothEnableValue4);
   }

   @Inject(
      method = {"method_44380()V"},
      at = {@At("HEAD")}
   )
   private void koth_disableScissor(CallbackInfo callbackInfo) {
      MatrixWindowUtils.updateDeque();
   }

   @ModifyVariable(
      method = {"method_51439(Lnet/minecraft/class_327;Lnet/minecraft/class_2561;IIIZ)V"},
      at = {@At("HEAD")},
      argsOnly = true,
      index = 2
   )
   private Text koth_maskDrawnName(Text displayName) {
      return NameProtect.getDisplayName(displayName);
   }
}
