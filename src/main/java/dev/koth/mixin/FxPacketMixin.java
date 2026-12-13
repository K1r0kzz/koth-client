package dev.koth.mixin;

import dev.koth.FxVisuals;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals ClientConnectionMixin: PacketReceiveEvent (ported visuals only read packets). */
@Mixin(ClientConnection.class)
public class FxPacketMixin {
    @Inject(method = "handlePacket", at = @At("HEAD"))
    private static void kothFx$packet(Packet<?> packet, PacketListener listener, CallbackInfo ci) { FxVisuals.packet(packet); }
}
