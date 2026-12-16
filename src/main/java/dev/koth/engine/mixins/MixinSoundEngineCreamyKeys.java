package dev.koth.engine.mixins;

import dev.koth.engine.categories.misc.CreamyKeys;
import net.minecraft.client.sound.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({SoundEngine.class})
public class MixinSoundEngineCreamyKeys {
   @Inject(
      method = {"method_19664()V"},
      at = {@At("HEAD")}
   )
   private void kothe$creamyKeysRelease(CallbackInfo callbackInfo) {
      CreamyKeys.updateClickPlayer();
   }
}
