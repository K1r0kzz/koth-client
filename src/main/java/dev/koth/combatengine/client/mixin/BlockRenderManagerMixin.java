package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.event.render.FluidRenderEvent;
import dev.koth.combatnative.natives.SodiumBridge;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({BlockRenderManager.class})
public class BlockRenderManagerMixin {
   @Inject(
      method = {"renderFluid"},
      at = {@At("HEAD")},
      cancellable = true
   )
   public void onRenderFluidHead(
      BlockPos position, BlockRenderView world, VertexConsumer vertices, BlockState blockState, FluidState fluidState, CallbackInfo callback
   ) {
      if (!KothCombatClient.eventsDisabled && !SodiumBridge.isLoaded() && EventBus.hasSubscribers(FluidRenderEvent.class) && new FluidRenderEvent().post()) {
         callback.cancel();
      }
   }
}
