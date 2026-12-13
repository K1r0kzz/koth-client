package dev.koth.simon.input;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

/**
 * chat-v4 gg.simon.input.AttackKeyController: presses / releases the vanilla attack key, so the attack itself is the
 * game's own doAttack on the next input pass.
 */
public class AttackKeyController {
   private static boolean syntheticPressPending;

   public static void pressAttackKey() {
      KeyBinding attack = MinecraftClient.getInstance().options.attackKey;
      attack.setPressed(true);
      KeyBinding.onKeyPressed(InputUtil.fromTranslationKey(attack.getBoundKeyTranslationKey()));
      syntheticPressPending = true;
   }

   public static void releaseAttackKey() {
      KeyBinding attack = MinecraftClient.getInstance().options.attackKey;
      attack.setPressed(false);
   }

   public static boolean requestSyntheticAttack(Object module) {
      SyntheticAttackRequestEvent event = new SyntheticAttackRequestEvent(module);
      if (event.fire()) {
         return false;
      } else {
         pressAttackKey();
         return true;
      }
   }

   /** True once for the doAttack that a synthetic press caused (chat-v4 fires no EventMouseButton for it). */
   public static boolean takeSyntheticPress() {
      boolean pending = syntheticPressPending;
      syntheticPressPending = false;
      return pending;
   }
}
