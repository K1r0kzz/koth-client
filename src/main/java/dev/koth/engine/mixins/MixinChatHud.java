package dev.koth.engine.mixins;

import dev.koth.engine.categories.bots.AutoAuctionFlipper;
import dev.koth.engine.categories.bots.AutoBuilder;
import dev.koth.engine.categories.bots.AutoTpaHere;
import dev.koth.engine.categories.misc.NameProtect;
import dev.koth.engine.utils.ConfirmScreenHelper;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({ChatHud.class})
public class MixinChatHud {
   @ModifyVariable(
      method = {"method_44811(Lnet/minecraft/class_2561;Lnet/minecraft/class_7469;Lnet/minecraft/class_7591;)V"},
      at = {@At("HEAD")},
      argsOnly = true,
      index = 1
   )
   private Text koth_maskChatName(Text text) {
      if (text != null && AutoBuilder.isLowerCaseAvailable()) {
         AutoBuilder.onChatPurchaseMessage(text.getString());
      }

      if (text != null && AutoAuctionFlipper.hasActiveMessageMatchers()) {
         AutoAuctionFlipper.onChatMessageReceived(text.getString());
      }

      if (text != null && ConfirmScreenHelper.isLowerCase()) {
         ConfirmScreenHelper.setMoneyEnoughText(text.getString());
      }

      if (text != null && AutoTpaHere.isRunning()) {
         AutoTpaHere.recordOverlayMessage(text.getString());
      }

      return NameProtect.getDisplayName(text);
   }
}
