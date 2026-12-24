package dev.koth.visuals.mixin;

import dev.koth.visuals.client.nickhider.TextProcessor;
import net.minecraft.client.util.NarratorManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({NarratorManager.class})
public abstract class NarratorManagerMixin {
   @ModifyVariable(
      method = {"say(Ljava/lang/String;Z)V"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private String kothv$hideNames(String name) {
      return TextProcessor.plain(name);
   }
}
