package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({PlayerListHud.class})
public abstract class PlayerListHudRolesMixin {
   @Inject(
      method = {"getPlayerName(Lnet/minecraft/client/network/PlayerListEntry;)Lnet/minecraft/text/Text;"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void kothv$roles(PlayerListEntry playerListEntry, CallbackInfoReturnable<Text> cir) {
      Text returnValue = cir.getReturnValue();
      Text rolesText = ClientBridge.rolesPrefixTab(playerListEntry, returnValue);
      if (rolesText != returnValue) {
         cir.setReturnValue(rolesText);
      }
   }
}
