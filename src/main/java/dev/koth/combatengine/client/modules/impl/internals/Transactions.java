package dev.koth.combatengine.client.modules.impl.internals;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.utils.chat.ChatHudMessages;
import dev.koth.combatengine.client.utils.strings.Concat;
import net.minecraft.network.packet.s2c.common.CommonPingS2CPacket;
import net.minecraft.text.Text;

public class Transactions extends Module {
   private static final String TRANSACTION_PREFIX = "Transaction Packet: ";

   public Transactions() {
      super(
         new ModuleInfo(
            CatalogText.literal("Transactions"),
            CatalogText.literal("Transaction packet logging. Useful for figuring out the anticheat of a server"),
            ModuleCategory.INTERNALS,
            false
         )
      );
   }

   @Subscribe
   private void onPacketReceive(PacketReceiveEvent event) {
      if (event.getPacket() instanceof CommonPingS2CPacket) {
         client.execute(() -> logTransaction(event));
      }
   }

   private static void logTransaction(PacketReceiveEvent event) {
      int parameter = ((CommonPingS2CPacket)event.getPacket()).getParameter();
      Text message = Text.of(Concat.sequences("Transaction Packet: ", Concat.integer(parameter)).toString());
      ChatHudMessages.addMessage(message);
   }
}
