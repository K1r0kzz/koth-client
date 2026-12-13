package dev.koth.mixin;

import dev.koth.combat.Port;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pvp ClientConnectionMixin: PacketEvent (in) and PacketEvent2 (out). */
@Mixin(ClientConnection.class)
public abstract class ClientConnectionMixin {
    @Shadow public abstract void send(Packet<?> packet);

    @Inject(method = "handlePacket", at = @At("HEAD"), cancellable = true)
    private static <T extends PacketListener> void kothPort$in(Packet<T> packet, PacketListener listener, CallbackInfo ci) {
        if (Port.packetIn(packet)) ci.cancel();
    }

    /** True while a replacement packet is being sent, so it goes out as is instead of being replaced again (which recursed until StackOverflowError). */
    private static boolean kothPort$resending;

    @Inject(method = "send(Lnet/minecraft/network/packet/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void kothPort$out(Packet<?> packet, CallbackInfo ci) {
        if (kothPort$resending) return;
        var result = Port.packetOut(packet);
        if (result == packet) return;
        ci.cancel();
        if (result == null) return;
        kothPort$resending = true;
        try { send(result); } finally { kothPort$resending = false; }
    }
}
