package dev.koth.mixin;

import dev.koth.client.KothVisuals;
import dev.koth.event.ChunkDataEvent;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals ClientPlayNetworkHandlerMixin: ChunkDataEvent (Ore Simulation). */
@Mixin(ClientPlayNetworkHandler.class)
public class FxChunkDataMixin {
    @Shadow private ClientWorld world;

    @Inject(method = "onChunkData", at = @At("TAIL"))
    private void kothFx$chunk(ChunkDataS2CPacket packet, CallbackInfo ci) {
        if (this.world == null || !KothVisuals.eventBus.hasListeners(ChunkDataEvent.class)) return;
        var chunk = this.world.getChunk(packet.getChunkX(), packet.getChunkZ());
        if (chunk != null) new ChunkDataEvent(chunk).post();
    }
}
