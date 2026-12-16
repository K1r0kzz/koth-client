package dev.koth.combatengine.client.utils.chat;

import dev.koth.combatengine.client.MinecraftAccess;
import net.minecraft.text.Text;

public final class ChatHudMessages implements MinecraftAccess {
   private ChatHudMessages() {
   }

   public static void addMessage(Text message) {
      if (CLIENT.inGameHud != null) {
         CLIENT.inGameHud.getChatHud().addMessage(message);
      }
   }
}
