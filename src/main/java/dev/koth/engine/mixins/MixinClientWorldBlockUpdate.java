package dev.koth.engine.mixins;

import dev.koth.engine.categories.bots.AutoBuilder;
import dev.koth.engine.categories.donutsmp.Bloodhound;
import dev.koth.engine.categories.donutsmp.ChunkFinder;
import dev.koth.engine.categories.donutsmp.ChunkFinderV2;
import dev.koth.engine.categories.visuals.HoleESP;
import dev.koth.engine.categories.visuals.SpawnerFinder;
import dev.koth.engine.render.BlockStateHelper;
import dev.koth.engine.utils.SusLiveBlockHook;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientWorld.class})
public class MixinClientWorldBlockUpdate {
   @Inject(
      method = {"method_41928(Lnet/minecraft/class_2338;Lnet/minecraft/class_2680;I)V"},
      at = {@At("HEAD")}
   )
   private void kothChunkFinderBlockUpdate(BlockPos pos2, BlockState blockState, int kothChunkValue, CallbackInfo callbackInfo) {
      ClientWorld self = (ClientWorld)(Object)this;
      BlockState oldState = self.getBlockState(pos2);
      SusLiveBlockHook.onBlockChange(self, pos2, oldState, blockState);
      ChunkFinder.onBlockStateChanged(self, pos2, oldState, blockState);
      ChunkFinderV2.onBlockStateChanged(pos2, oldState, blockState);
      Bloodhound.onBlockStateChanged(pos2, oldState, blockState);
      HoleESP.handleScanRender(pos2, oldState, blockState);
      SpawnerFinder.handleInstance(self, pos2, oldState, blockState);
      AutoBuilder.recordBlockStateChange(pos2, oldState, blockState);
      if (oldState != blockState) {
         BlockStateHelper.handleHashOpenForBlockPos(pos2);
      }
   }

   @Inject(
      method = {"method_41926(Lnet/minecraft/class_2338;Lnet/minecraft/class_2680;Lnet/minecraft/class_243;)V"},
      at = {@At("HEAD")}
   )
   private void kothServerBlockAck(BlockPos pos2, BlockState blockState, Vec3d vec, CallbackInfo callbackInfo) {
      AutoBuilder.recordTickedBlockState(pos2, blockState);
   }
}
