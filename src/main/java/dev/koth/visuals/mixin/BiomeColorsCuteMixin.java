package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.color.world.BiomeColors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({BiomeColors.class})
public abstract class BiomeColorsCuteMixin {
   @Inject(
      method = {"getGrassColor(Lnet/minecraft/world/BlockRenderView;Lnet/minecraft/util/math/BlockPos;)I"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private static void kothv$grass(CallbackInfoReturnable<Integer> cir) {
      cir.setReturnValue(ClientBridge.cuteWorldNature(cir.getReturnValueI(), "grass"));
   }

   @Inject(
      method = {"getFoliageColor(Lnet/minecraft/world/BlockRenderView;Lnet/minecraft/util/math/BlockPos;)I", "getDryFoliageColor(Lnet/minecraft/world/BlockRenderView;Lnet/minecraft/util/math/BlockPos;)I"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private static void kothv$leaves(CallbackInfoReturnable<Integer> cir) {
      cir.setReturnValue(ClientBridge.cuteWorldNature(cir.getReturnValueI(), "leaves"));
   }

   @Inject(
      method = {"getWaterColor(Lnet/minecraft/world/BlockRenderView;Lnet/minecraft/util/math/BlockPos;)I"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private static void kothv$water(CallbackInfoReturnable<Integer> cir) {
      cir.setReturnValue(ClientBridge.cuteWorldNature(cir.getReturnValueI(), "water"));
   }
}
