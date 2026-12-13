package dev.koth.mixin;

import dev.koth.donut.LightSectionCache;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.LightUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the light data the server sends, for Sus Chunk Scanner and Deepscan Chunk Finder. */
@Mixin(ClientPlayNetworkHandler.class)
abstract class DonutLightMixin {
    @Inject(method = "onLightUpdate", at = @At("TAIL"), require = 0)
    private void koth$donutLight(LightUpdateS2CPacket packet, CallbackInfo callback) {
        LightSectionCache.getInstance().apply(packet.getChunkX(), packet.getChunkZ(), packet.getData(), MinecraftClient.getInstance().world);
    }

    @Inject(method = "onChunkData", at = @At("TAIL"), require = 0)
    private void koth$donutChunkLight(ChunkDataS2CPacket packet, CallbackInfo callback) {
        LightSectionCache.getInstance().apply(packet.getChunkX(), packet.getChunkZ(), packet.getLightData(), MinecraftClient.getInstance().world);
    }
}
