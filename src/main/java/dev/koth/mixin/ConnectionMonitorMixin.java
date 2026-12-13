package dev.koth.mixin;

import dev.koth.hud.KothConnection;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.network.packet.s2c.query.PingResultS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds the Connection HUD card: server time updates (TPS) and ping results (ping, jitter). */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class ConnectionMonitorMixin {
    // TAIL: the handler first bounces the packet to the main thread, so only that second call gets here.
    @Inject(method = "onWorldTimeUpdate", at = @At("TAIL"))
    private void koth$timeUpdate(WorldTimeUpdateS2CPacket packet, CallbackInfo callback) {
        KothConnection.timeUpdate(packet.time());
    }

    @Inject(method = "onPingResult", at = @At("HEAD"))
    private void koth$pingResult(PingResultS2CPacket packet, CallbackInfo callback) {
        KothConnection.pingResult(packet.startTime());
    }
}
