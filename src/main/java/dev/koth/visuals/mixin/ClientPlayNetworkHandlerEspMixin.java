package dev.koth.visuals.mixin;

import dev.koth.visuals.render.esp.EspRenderer;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockEventS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.UnloadChunkS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPlayNetworkHandler.class})
public abstract class ClientPlayNetworkHandlerEspMixin {
   @Inject(
      method = {"onChunkData(Lnet/minecraft/network/packet/s2c/play/ChunkDataS2CPacket;)V"},
      at = {@At("RETURN")}
   )
   private void kothv$espChunk(ChunkDataS2CPacket chunkDataS2CPacket, CallbackInfo info) {
      EspRenderer.chunkPacket(chunkDataS2CPacket);
   }

   @Inject(
      method = {"onBlockEntityUpdate(Lnet/minecraft/network/packet/s2c/play/BlockEntityUpdateS2CPacket;)V"},
      at = {@At("RETURN")}
   )
   private void kothv$espBlockEntity(BlockEntityUpdateS2CPacket blockEntityUpdateS2CPacket, CallbackInfo info) {
      EspRenderer.blockEntityPacket(blockEntityUpdateS2CPacket);
   }

   @Inject(
      method = {"onBlockEvent(Lnet/minecraft/network/packet/s2c/play/BlockEventS2CPacket;)V"},
      at = {@At("RETURN")}
   )
   private void kothv$espBlockEvent(BlockEventS2CPacket blockEventS2CPacket, CallbackInfo info) {
      EspRenderer.blockEventPacket(blockEventS2CPacket);
   }

   @Inject(
      method = {"onUnloadChunk(Lnet/minecraft/network/packet/s2c/play/UnloadChunkS2CPacket;)V"},
      at = {@At("RETURN")}
   )
   private void kothv$espForget(UnloadChunkS2CPacket unloadChunkS2CPacket, CallbackInfo info) {
      EspRenderer.forgetPacket(unloadChunkS2CPacket);
   }
}
