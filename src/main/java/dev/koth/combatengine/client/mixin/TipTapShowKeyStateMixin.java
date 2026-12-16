package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.keyboard.KeyStateOverrides;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(
   targets = {"com/spyxar/tiptapshow/components/RenderableButton"},
   remap = false
)
public class TipTapShowKeyStateMixin {
   public static final String EXTERNAL_TIPTAP_RENDERABLE_BUTTON = "com/spyxar/tiptapshow/components/RenderableButton";

   @Redirect(
      method = {"render"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/option/KeyBinding;isPressed()Z",
         remap = true
      ),
      remap = false,
      require = 0
   )
   private boolean redirectDisplayedKeyState(KeyBinding binding) {
      return KothCombatClient.eventsDisabled ? binding.isPressed() : KeyStateOverrides.isPressed(binding);
   }
}
