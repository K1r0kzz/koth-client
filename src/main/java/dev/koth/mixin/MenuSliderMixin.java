package dev.koth.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.koth.ui.menu.KothMenuStyle;
import dev.koth.ui.menu.KothMenus;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Slider track and handle in the KOTH style; the label is still drawn by vanilla. */
@Mixin(SliderWidget.class)
abstract class MenuSliderMixin {
    @Redirect(method = "renderWidget", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIIII)V"),
        require = 0)
    private void koth$glassSlider(DrawContext context, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int color) {
        if (!KothMenus.styled()) {
            context.drawGuiTexture(pipeline, sprite, x, y, w, h, color);
            return;
        }
        ClickableWidget self = (ClickableWidget)(Object)this;
        float opacity = (color >>> 24) / 255f;
        if (w >= self.getWidth()) KothMenuStyle.sliderTrack(context, self, x, y, w, h, self.isHovered() || self.isFocused(), opacity);
        else KothMenuStyle.sliderHandle(context, x, y, w, h, opacity);
    }
}
