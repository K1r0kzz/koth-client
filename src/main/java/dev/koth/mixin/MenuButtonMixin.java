package dev.koth.mixin;

import dev.koth.ui.menu.KothMenuStyle;
import dev.koth.ui.menu.KothMenus;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The standard button plate (only widgets that ask for the vanilla sprite call this) becomes a KOTH glass plate. */
@Mixin(PressableWidget.class)
abstract class MenuButtonMixin {
    @Inject(method = "drawButton", at = @At("HEAD"), cancellable = true)
    private void koth$glassButton(DrawContext context, CallbackInfo callback) {
        if (!KothMenus.styled()) return;
        ClickableWidget self = (ClickableWidget)(Object)this;
        KothMenuStyle.button(context, self, self.getX(), self.getY(), self.getWidth(), self.getHeight(),
            self.isHovered(), self.isFocused() && !self.isHovered(), self.active, self.getAlpha());
        callback.cancel();
    }
}
