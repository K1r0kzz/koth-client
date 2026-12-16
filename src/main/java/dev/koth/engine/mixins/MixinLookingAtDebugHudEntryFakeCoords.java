package dev.koth.engine.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.koth.engine.categories.misc.FakeCoordinates;
import net.minecraft.client.gui.hud.debug.LookingAtBlockDebugHudEntry;
import net.minecraft.client.gui.hud.debug.LookingAtFluidDebugHudEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({LookingAtBlockDebugHudEntry.class, LookingAtFluidDebugHudEntry.class})
public abstract class MixinLookingAtDebugHudEntryFakeCoords {
   @ModifyExpressionValue(
      method = {"method_72751(Lnet/minecraft/class_11630;Lnet/minecraft/class_1937;Lnet/minecraft/class_2818;Lnet/minecraft/class_2818;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_2338;method_10263()I"
      )}
   )
   private int kothe$fakeX(int kothfakeXValue) {
      return FakeCoordinates.getInstance(kothfakeXValue);
   }

   @ModifyExpressionValue(
      method = {"method_72751(Lnet/minecraft/class_11630;Lnet/minecraft/class_1937;Lnet/minecraft/class_2818;Lnet/minecraft/class_2818;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_2338;method_10260()I"
      )}
   )
   private int kothe$fakeZ(int kothfakeZValue) {
      return FakeCoordinates.getInstanceForInt(kothfakeZValue);
   }
}
