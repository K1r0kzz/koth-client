package dev.koth.engine.utils;

import net.minecraft.network.packet.Packet;

public interface DisconnectMultiplayerHandler {
   long getKnockbackWater(Packet<?> var1, boolean var2, long var3);
}
