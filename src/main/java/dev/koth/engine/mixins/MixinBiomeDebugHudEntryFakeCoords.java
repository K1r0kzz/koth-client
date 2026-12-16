package dev.koth.engine.mixins;

import dev.koth.engine.categories.misc.FakeCoordinates;
import net.minecraft.client.gui.hud.debug.BiomeDebugHudEntry;
import net.minecraft.client.gui.hud.debug.DebugHudLines;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({BiomeDebugHudEntry.class})
public abstract class MixinBiomeDebugHudEntryFakeCoords {
   @Inject(
      method = {"method_72751(Lnet/minecraft/class_11630;Lnet/minecraft/class_1937;Lnet/minecraft/class_2818;Lnet/minecraft/class_2818;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothe$hideBiome(DebugHudLines debugHudLines, World world, WorldChunk worldChunk, WorldChunk worldChunk2, CallbackInfo callbackInfo) {
      if (FakeCoordinates.isBaseInstance()) {
         callbackInfo.cancel();
      }
   }
}
