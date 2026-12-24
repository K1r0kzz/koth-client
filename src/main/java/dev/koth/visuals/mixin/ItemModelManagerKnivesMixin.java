package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.HeldItemContext;
import net.minecraft.world.World;
import dev.koth.visuals.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ItemModelManager.class})
public abstract class ItemModelManagerKnivesMixin {
   @Inject(
      method = {"update(Lnet/minecraft/client/render/item/ItemRenderState;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/world/World;Lnet/minecraft/util/HeldItemContext;I)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$knifeItem(
      ItemRenderState itemRenderState, ItemStack stack, ItemDisplayContext itemDisplayContext, @Nullable World world, @Nullable HeldItemContext heldItemContext, int seed, CallbackInfo info
   ) {
      if (ClientBridge.swordHudUpdate(itemRenderState, stack, itemDisplayContext, heldItemContext)) {
         info.cancel();
      }
   }
}
