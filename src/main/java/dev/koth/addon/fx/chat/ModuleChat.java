package dev.koth.addon.fx.chat;

import dev.koth.addon.fx.module.ClientModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Module chat lines ("[Module] text"), as in KothVisuals. */
public final class ModuleChat {
   private ModuleChat() {}
   public static ModuleChat.Body body() { return new ModuleChat.Body(); }
   public static void send(ClientModule module, ModuleChat.Body body) { send(module, body.root); }
   public static void send(ClientModule module, String text) { send(module, Text.literal(text)); }
   public static void send(ClientModule module, Text text) {
      var client = MinecraftClient.getInstance();
      if (client.inGameHud == null) return;
      MutableText line = Text.literal("[" + module.name() + "] ").formatted(Formatting.GRAY);
      client.inGameHud.getChatHud().addMessage(line.append(text));
   }

   public static final class Body {
      private final MutableText root = Text.empty().withColor(11184810);
      private Body() {}
      public Body text(String value) { this.root.append(Text.literal(value)); return this; }
      public Body name(String value) { this.root.append(Text.literal(value).formatted(Formatting.WHITE)); return this; }
      public Body value(String value) { this.root.append(Text.literal(value).formatted(Formatting.WHITE)); return this; }
      public Body warn(String value) { this.root.append(Text.literal(value).formatted(Formatting.GOLD)); return this; }
      public Body good(String value) { this.root.append(Text.literal(value).formatted(Formatting.GREEN)); return this; }
      public Body coords(int x, int y, int z) { return this.name(x + ", " + y + ", " + z); }
      public Body danger(String value) { this.root.append(Text.literal(value).formatted(Formatting.RED)); return this; }
   }
}
