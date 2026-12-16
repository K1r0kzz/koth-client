package dev.koth.engine.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.koth.engine.categories.misc.FakeCoordinates;
import net.minecraft.client.gui.hud.debug.PlayerPositionDebugHudEntry;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({PlayerPositionDebugHudEntry.class})
public abstract class MixinPlayerPositionDebugHudEntryFakeCoords {
   @ModifyExpressionValue(
      method = {"method_72751(Lnet/minecraft/class_11630;Lnet/minecraft/class_1937;Lnet/minecraft/class_2818;Lnet/minecraft/class_2818;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_1297;method_23317()D"
      )}
   )
   private double kothe$fakeX(double kothfakeXValue) {
      return FakeCoordinates.getX(kothfakeXValue);
   }

   @ModifyExpressionValue(
      method = {"method_72751(Lnet/minecraft/class_11630;Lnet/minecraft/class_1937;Lnet/minecraft/class_2818;Lnet/minecraft/class_2818;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_1297;method_23321()D"
      )}
   )
   private double kothe$fakeZ(double kothfakeZValue) {
      return FakeCoordinates.getZ(kothfakeZValue);
   }

   @ModifyExpressionValue(
      method = {"method_72751(Lnet/minecraft/class_11630;Lnet/minecraft/class_1937;Lnet/minecraft/class_2818;Lnet/minecraft/class_2818;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_1297;method_24515()Lnet/minecraft/class_2338;"
      )}
   )
   private BlockPos kothe$fakeBlock(BlockPos pos2) {
      return FakeCoordinates.getAdd(pos2);
   }
}
