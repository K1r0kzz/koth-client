package dev.koth.engine.mixins;

import dev.koth.engine.utils.visualfx.ShulkerPreviewRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({HandledScreen.class})
public abstract class MixinShulkerPreview extends Screen {
   @Shadow
   protected Slot field_2787;
   @Unique
   private final ShulkerPreviewRenderer koth$preview = new ShulkerPreviewRenderer();

   protected MixinShulkerPreview(Text title) {
      super(title);
   }

   @Inject(
      method = {"drawMouseoverTooltip"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void koth$preview(DrawContext g, int mx, int my, CallbackInfo ci) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      if (this.koth$preview.render(g, this.field_2787, mx, my, this.width, this.height, ((HandledScreen)(Object)this).getScreenHandler().getCursorStack().isEmpty())) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"mouseClicked"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void koth$click(Click click, boolean doubled, CallbackInfoReturnable<Boolean> ci) {
      if (this.koth$preview.blocksInput(click.x(), click.y())) {
         ci.setReturnValue(true);
      }
   }

   @Inject(
      method = {"mouseDragged"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void koth$drag(Click click, double x, double y, CallbackInfoReturnable<Boolean> ci) {
      if (this.koth$preview.blocksInput(click.x(), click.y())) {
         ci.setReturnValue(true);
      }
   }

   @Inject(
      method = {"mouseReleased"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void koth$release(Click click, CallbackInfoReturnable<Boolean> ci) {
      if (this.koth$preview.blocksInput(click.x(), click.y())) {
         ci.setReturnValue(true);
      }
   }

   @Inject(
      method = {"mouseScrolled"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void koth$scroll(double x, double y, double horizontal, double vertical, CallbackInfoReturnable<Boolean> ci) {
      if (this.koth$preview.blocksInput(x, y)) {
         ci.setReturnValue(true);
      }
   }

   @Inject(
      method = {"keyPressed"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void koth$key(KeyInput key, CallbackInfoReturnable<Boolean> ci) {
      if (key.key() != 256 && this.koth$preview.blocksInput()) {
         ci.setReturnValue(true);
      }
   }
}
