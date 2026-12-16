package dev.koth.engine.mixins;

import dev.koth.engine.categories.misc.FakeCoordinates;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({ClientPlayerEntity.class})
public abstract class MixinClientPlayerEntityFakeCoords {
   @ModifyVariable(
      method = {"method_7353(Lnet/minecraft/class_2561;Z)V"},
      at = {@At("HEAD")},
      argsOnly = true
   )
   private Text kothe$fakeCoordsInClientChat(Text text) {
      return FakeCoordinates.getLiteral(text);
   }
}
