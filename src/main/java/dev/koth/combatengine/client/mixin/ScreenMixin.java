package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.platform.Platform;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Screen.class})
public class ScreenMixin {
   @Inject(
      method = {"renderWithTooltip"},
      at = {@At("HEAD")}
   )
   private void onRenderWithTooltipHead(DrawContext context, int mouseX, int mouseY, float tickProgress, CallbackInfo callback) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      ((Platform.GuiState)context.state).markScreenLayerStart();
   }
}
