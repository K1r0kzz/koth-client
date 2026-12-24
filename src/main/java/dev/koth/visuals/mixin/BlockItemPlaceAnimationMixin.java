package dev.koth.visuals.mixin;

import dev.koth.visuals.render.placeanim.PlaceAnimationRenderer;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.util.ActionResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({BlockItem.class})
public abstract class BlockItemPlaceAnimationMixin {
   @Inject(
      method = {"place(Lnet/minecraft/item/ItemPlacementContext;)Lnet/minecraft/util/ActionResult;"},
      at = {@At("HEAD")}
   )
   private void kothv$placeStarted(ItemPlacementContext context, CallbackInfoReturnable<ActionResult> cir) {
      PlaceAnimationRenderer.placeStarted(context);
   }

   @Inject(
      method = {"place(Lnet/minecraft/item/ItemPlacementContext;)Lnet/minecraft/util/ActionResult;"},
      at = {@At("RETURN")}
   )
   private void kothv$placeEnded(ItemPlacementContext context, CallbackInfoReturnable<ActionResult> cir) {
      PlaceAnimationRenderer.placeEnded(context, cir.getReturnValue());
   }
}
