package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.koth.visuals.client.nickhider.NickHiderManager;
import dev.koth.visuals.client.nickhider.TextProcessor;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({TextRenderer.class})
public abstract class TextRendererMixin {
   @ModifyVariable(
      method = {"prepare(Lnet/minecraft/text/OrderedText;FFIZZI)Lnet/minecraft/client/font/TextRenderer$GlyphDrawable;"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private OrderedText kothv$hideNames(OrderedText orderedText) {
      return TextProcessor.sequence(orderedText);
   }

   @WrapOperation(
      method = {"prepare(Ljava/lang/String;FFIZI)Lnet/minecraft/client/font/TextRenderer$GlyphDrawable;"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/text/TextVisitFactory;visitFormatted(Ljava/lang/String;Lnet/minecraft/text/Style;Lnet/minecraft/text/CharacterVisitor;)Z"
      )}
   )
   private boolean kothv$hideNames(String text, Style style, CharacterVisitor visitor, Operation<Boolean> operation) {
      return NickHiderManager.active() ? TextProcessor.iterate(text, style, visitor) : operation.call(new Object[]{text, style, visitor});
   }

   @ModifyVariable(
      method = {"drawWithOutline(Lnet/minecraft/text/OrderedText;FFIILorg/joml/Matrix4f;Lnet/minecraft/client/render/VertexConsumerProvider;I)V"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private OrderedText kothv$hideOutlined(OrderedText orderedText) {
      return TextProcessor.sequence(orderedText);
   }
}
