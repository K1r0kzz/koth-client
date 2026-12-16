package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.gfx.HandChamsRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({OrderedRenderCommandQueueImpl.class})
public class OrderedRenderCommandQueueImplMixin {
   @ModifyVariable(
      method = {"submitModel"},
      at = @At("HEAD"),
      ordinal = 3,
      argsOnly = true
   )
   private int modifySubmitModel(int outlineColor) {
      return HandChamsRenderer.overrideOutlineColor(outlineColor);
   }

   @ModifyVariable(
      method = {"submitModelPart"},
      at = @At("HEAD"),
      ordinal = 3,
      argsOnly = true
   )
   private int modifySubmitModelPart(int outlineColor) {
      return HandChamsRenderer.overrideOutlineColor(outlineColor);
   }

   @ModifyVariable(
      method = {"submitItem"},
      at = @At("HEAD"),
      ordinal = 2,
      argsOnly = true
   )
   private int modifySubmitItem(int outlineColor) {
      return HandChamsRenderer.overrideOutlineColor(outlineColor);
   }
}
