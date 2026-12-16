package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.gfx.FullscreenEffects;
import dev.koth.combatengine.client.modules.impl.render.SkyShaders;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.SkyRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({SkyRendering.class})
public class SkyRenderingStarsMixin {
   @Unique
   private static boolean kothc$hasCustomSky() {
      if (KothCombatClient.eventsDisabled) {
         return false;
      } else {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null && client.world != null && KothCombatClient.ModuleManager != null) {
            SkyShaders sky = (SkyShaders)KothCombatClient.ModuleManager.findFeature(SkyShaders.class);
            return sky != null && sky.isEnabled();
         } else {
            return false;
         }
      }
   }

   @Inject(
      method = {"renderTopSky"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void replaceTopSky(int color, CallbackInfo callback) {
      if (kothc$hasCustomSky() && FullscreenEffects.renderCustomSky()) {
         callback.cancel();
      }
   }

   @Inject(
      method = {"renderEndSky"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void replaceEndSky(CallbackInfo callback) {
      if (kothc$hasCustomSky() && SkyShaders.shouldRenderInEnd() && FullscreenEffects.renderCustomSky()) {
         callback.cancel();
      }
   }

   @Inject(
      method = {"renderGlowingSky"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void suppressGlowingSky(CallbackInfo callback) {
      if (kothc$hasCustomSky()) {
         callback.cancel();
      }
   }

   @Inject(
      method = {"renderCelestialBodies"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void controlCelestialBodies(CallbackInfo callback) {
      if (kothc$hasCustomSky() && !SkyShaders.shouldRenderSunAndMoon()) {
         callback.cancel();
      }
   }

   @Inject(
      method = {"drawEndLightFlash"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void suppressEndLightFlash(CallbackInfo callback) {
      if (kothc$hasCustomSky() && SkyShaders.shouldRenderInEnd()) {
         callback.cancel();
      }
   }
}
