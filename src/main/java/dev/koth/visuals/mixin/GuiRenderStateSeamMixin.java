package dev.koth.visuals.mixin;

import dev.koth.visuals.render.HudBlur;
import java.util.List;
import net.minecraft.client.gui.render.state.GuiRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GuiRenderState.class})
public abstract class GuiRenderStateSeamMixin implements HudBlur.BlurPass {
   @Shadow
   private int blurLayer;
   @Shadow
   @Final
   private List<?> rootLayers;

   @Override
   public int kothv$blurStratum() {
      return this.blurLayer;
   }

   @Override
   public void kothv$setBlurStratum(int blurLayer) {
      this.blurLayer = blurLayer;
   }

   @Override
   public int kothv$stratumCount() {
      return this.rootLayers.size();
   }

   @Inject(
      method = {"applyBlur()V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$seamBlur(CallbackInfo info) {
      if (HudBlur.blur((GuiRenderState)(Object)this)) {
         info.cancel();
      }
   }
}
