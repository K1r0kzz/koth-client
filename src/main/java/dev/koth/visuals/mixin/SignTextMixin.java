package dev.koth.visuals.mixin;

import dev.koth.visuals.client.nickhider.NickHiderManager;
import java.util.function.Function;
import net.minecraft.block.entity.SignText;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import dev.koth.visuals.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({SignText.class})
public abstract class SignTextMixin {
   @Shadow
   @Nullable
   private OrderedText[] orderedMessages;
   @Unique
   private int kothv$nickGeneration;

   @Inject(
      method = {"getOrderedMessages(ZLjava/util/function/Function;)[Lnet/minecraft/text/OrderedText;"},
      at = {@At("HEAD")}
   )
   private void kothv$refresh(boolean filtered, Function<Text, OrderedText> mapper, CallbackInfoReturnable<OrderedText[]> entries) {
      int generation = NickHiderManager.generation();
      if (generation != this.kothv$nickGeneration) {
         this.kothv$nickGeneration = generation;
         this.orderedMessages = null;
      }
   }
}
