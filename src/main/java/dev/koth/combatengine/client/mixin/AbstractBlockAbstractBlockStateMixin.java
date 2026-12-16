package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.event.render.BlockCullingEvent;
import dev.koth.combatengine.client.event.render.BlockLightingEvent;
import dev.koth.combatengine.client.event.render.BlockRenderSeedEvent;
import dev.koth.combatengine.client.event.render.BlockRenderTypeEvent;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.AbstractBlock.AbstractBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({AbstractBlockState.class})
public abstract class AbstractBlockAbstractBlockStateMixin {
   @Shadow
   public abstract Block getBlock();

   @Shadow
   protected abstract BlockState asBlockState();

   @Inject(
      method = {"getRenderType"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onGetRenderTypeHead(CallbackInfoReturnable<BlockRenderType> callback) {
      if (EventBus.hasSubscribers(BlockRenderTypeEvent.class) && new BlockRenderTypeEvent(this.getBlock()).post()) {
         callback.setReturnValue(BlockRenderType.INVISIBLE);
      }
   }

   @Inject(
      method = {"getRenderingSeed"},
      at = {@At("HEAD")}
   )
   private void onGetRenderingSeedHead(BlockPos position, CallbackInfoReturnable<Long> callback) {
      if (EventBus.hasSubscribers(BlockRenderSeedEvent.class)) {
         new BlockRenderSeedEvent(this.asBlockState(), position).post();
      }
   }

   @Inject(
      method = {"getCullingFace", "getCullingShape"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onGetCullingFaceHead(CallbackInfoReturnable<VoxelShape> callback) {
      if (EventBus.hasSubscribers(BlockCullingEvent.class) && new BlockCullingEvent().post()) {
         callback.setReturnValue(VoxelShapes.empty());
      }
   }

   @Inject(
      method = {"hasEmissiveLighting"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onHasEmissiveLightingHead(CallbackInfoReturnable<Boolean> callback) {
      if (EventBus.hasSubscribers(BlockLightingEvent.class)) {
         BlockLightingEvent event = new BlockLightingEvent();
         event.post();
         if (event.fullBrightness) {
            callback.setReturnValue(true);
         }
      }
   }

   @Inject(
      method = {"getAmbientOcclusionLightLevel"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onGetAmbientOcclusionLightLevelHead(CallbackInfoReturnable<Float> callback) {
      if (EventBus.hasSubscribers(BlockLightingEvent.class)) {
         BlockLightingEvent event = new BlockLightingEvent();
         event.post();
         if (event.fullBrightness) {
            callback.setReturnValue(1.0F);
         }
      }
   }
}
