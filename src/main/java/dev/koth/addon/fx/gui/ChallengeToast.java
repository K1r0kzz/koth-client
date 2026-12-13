package dev.koth.addon.fx.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** KothVisuals's finder toasts, shown as a chat line in KOTH. */
public final class ChallengeToast {
   private ChallengeToast() {}
   public static void addOrUpdate(ItemStack icon, String title, Text message, boolean sound) {
      var client = MinecraftClient.getInstance();
      if (client.inGameHud == null) return;
      client.inGameHud.getChatHud().addMessage(Text.literal("[" + title + "] ").formatted(Formatting.GOLD).append(message));
   }
}
