package dev.koth.engine.categories.donutsmp;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.mixins.AccessorBiomeAccess;
import dev.koth.engine.utils.IconsPngType;
import net.minecraft.text.Text;

public class SeedAnalyzer extends Module {
   private final BooleanSetting showHex;
   private final BooleanSetting copyToClipboard = new BooleanSetting(
      "Copy To Clipboard", "Copy the seed to the clipboard so it can be pasted straight into a seed map.", true
   );

   private void sendChatMessage(String messageLiteralText) {
      if (mc.player != null) {
         mc.player.sendMessage(Text.literal(messageLiteralText), false);
      }
   }

   public SeedAnalyzer() {
      super("SeedAnalyzer", IconsPngType.DONUTSMP);
      this.showHex = new BooleanSetting("Show Hex", "Also print the seed in hexadecimal.", true);
      this.addSettings(new ConfigSetting[]{this.copyToClipboard, this.showHex});
   }

   @Override
   protected void onEnable() {
      if (mc.player != null && mc.world != null) {
         long seed = ((AccessorBiomeAccess)mc.world.getBiomeAccess()).getSeed();
         boolean inSingleplayer = mc.isInSingleplayer();
         String seedAnalyzerText = inSingleplayer ? "world seed" : "server biome seed (hashed — not the true world seed)";
         this.sendChatMessage("§b[SeedAnalyzer]§r " + seedAnalyzerText);
         this.sendChatMessage("  §7decimal §f" + seed);
         if (this.showHex.isEnabled()) {
            this.sendChatMessage("  §7hex §f0x" + Long.toHexString(seed));
         }

         if (this.copyToClipboard.isEnabled()) {
            mc.keyboard.setClipboard(Long.toString(seed));
            this.sendChatMessage("  §7copied to clipboard — paste it into a seed map");
            DisabledEnabled.getInstance().handleDisabledEnabled("SeedAnalyzer", "Seed copied · " + seed, true);
         } else {
            DisabledEnabled.getInstance().handleDisabledEnabled("SeedAnalyzer", "Seed · " + seed, true);
         }

         this.setEnabled(false);
      } else {
         DisabledEnabled.getInstance().handleDisabledEnabled("SeedAnalyzer", "Join a world first", false);
         this.setEnabled(false);
      }
   }
}
