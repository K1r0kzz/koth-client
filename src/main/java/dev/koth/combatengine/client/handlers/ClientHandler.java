package dev.koth.combatengine.client.handlers;

import dev.koth.combatengine.client.MinecraftAccess;
import net.minecraft.client.MinecraftClient;

public class ClientHandler implements MinecraftAccess {
   protected static final MinecraftClient CLIENT = MinecraftClient.getInstance();
}
