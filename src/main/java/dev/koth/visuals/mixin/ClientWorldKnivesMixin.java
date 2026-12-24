package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientWorld.class})
public abstract class ClientWorldKnivesMixin {
   @Inject(
      method = {"playSound(Lnet/minecraft/entity/Entity;DDDLnet/minecraft/registry/entry/RegistryEntry;Lnet/minecraft/sound/SoundCategory;FFJ)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$knifeQuietSword(
      Entity entity,
      double x,
      double y,
      double z,
      RegistryEntry<SoundEvent> soundEventRegistryEntry,
      SoundCategory soundCategory,
      float volume,
      float pitch,
      long time,
      CallbackInfo info
   ) {
      if (ClientBridge.swingControllerMutes(soundEventRegistryEntry, x, y, z)) {
         info.cancel();
      }
   }
}
