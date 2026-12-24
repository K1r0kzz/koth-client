package dev.koth.visuals.mixin;

import dev.koth.visuals.client.nickhider.NickHiderManager;
import dev.koth.visuals.client.nickhider.TextProcessor;
import net.minecraft.client.font.TextHandler;
import net.minecraft.client.font.TextHandler.WidthRetriever;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import dev.koth.visuals.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({TextHandler.class})
public abstract class TextHandlerMixin {
   @Shadow
   @Final
   WidthRetriever widthRetriever;

   @Inject(
      method = {"getWidth(Ljava/lang/String;)F"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$widthOfString(@Nullable String text, CallbackInfoReturnable<Float> cir) {
      if (text != null && NickHiderManager.active()) {
         cir.setReturnValue(TextProcessor.width(text, this.widthRetriever));
      }
   }

   @Inject(
      method = {"getWidth(Lnet/minecraft/text/StringVisitable;)F"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$widthOfText(StringVisitable stringVisitable, CallbackInfoReturnable<Float> cir) {
      if (!(stringVisitable instanceof TextProcessor.ReplacementSource) && NickHiderManager.active()) {
         cir.setReturnValue(TextProcessor.width(stringVisitable, this.widthRetriever));
      }
   }

   @ModifyVariable(
      method = {"getWidth(Lnet/minecraft/text/OrderedText;)F"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private OrderedText kothv$widthOfSequence(OrderedText orderedText) {
      return TextProcessor.sequence(orderedText);
   }

   @ModifyVariable(
      method = {"trimToWidth(Lnet/minecraft/text/StringVisitable;ILnet/minecraft/text/Style;)Lnet/minecraft/text/StringVisitable;"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private StringVisitable kothv$cut(StringVisitable stringVisitable) {
      return TextProcessor.text(stringVisitable);
   }

   @ModifyVariable(
      method = {"wrapLines(Lnet/minecraft/text/StringVisitable;ILnet/minecraft/text/Style;Ljava/util/function/BiConsumer;)V"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private StringVisitable kothv$wrap(StringVisitable stringVisitable) {
      return TextProcessor.text(stringVisitable);
   }
}
