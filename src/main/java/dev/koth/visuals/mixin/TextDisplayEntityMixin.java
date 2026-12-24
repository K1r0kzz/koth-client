package dev.koth.visuals.mixin;

import dev.koth.visuals.client.nickhider.NickHiderManager;
import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity;
import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity.LineSplitter;
import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity.TextLines;
import dev.koth.visuals.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({TextDisplayEntity.class})
public abstract class TextDisplayEntityMixin {
   @Shadow
   @Nullable
   private TextLines textLines;
   @Unique
   private int kothv$nickGeneration;

   @Inject(
      method = {"splitLines(Lnet/minecraft/entity/decoration/DisplayEntity$TextDisplayEntity$LineSplitter;)Lnet/minecraft/entity/decoration/DisplayEntity$TextDisplayEntity$TextLines;"},
      at = {@At("HEAD")}
   )
   private void kothv$refresh(LineSplitter lineSplitter, CallbackInfoReturnable<TextLines> cir) {
      int generation = NickHiderManager.generation();
      if (generation != this.kothv$nickGeneration) {
         this.kothv$nickGeneration = generation;
         this.textLines = null;
      }
   }
}
