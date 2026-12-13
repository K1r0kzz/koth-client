package dev.koth.mixin;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import dev.koth.module.combat.KothPvpCombat;
import net.minecraft.*;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Source PacketEvent/PacketEvent2 positions, before packet application and outbound send. */
@Mixin(ClientConnection.class)
public abstract class PvpCombatConnectionMixin {
    @Inject(method="send(Lnet/minecraft/network/packet/Packet;)V",at=@At("HEAD"))
    private void koth$pvpOutbound(Packet<?> packet,CallbackInfo ci) { KothPvpCombat.outbound(packet); }
    @Inject(method="handlePacket",at=@At("HEAD"))
    private static void koth$pvpInbound(Packet<?> packet,PacketListener listener,CallbackInfo ci) { KothPvpCombat.inbound(packet); }
}
