package dev.koth.visuals.packages.client.crosshair;

import dev.koth.visuals.hud.animation.AnimationTiming;
import dev.koth.visuals.module.impl.render.CustomCrosshair;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.Renderer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.debug.DebugHudEntries;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;

public final class Crosshair {
   private static long extractedFrame = -1L;
   private static long hitAt;
   private static ClientWorld level;
   private static float time;
   private static float movement;
   private static float target;
   private static float visibility = 1.0F;

   private Crosshair() {
   }

   public static void init() {
      HudElementRegistry.replaceElement(
         VanillaHudElements.CROSSHAIR,
         hudElement -> (context, renderTickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            CustomCrosshair crosshair = ModuleManager.CUSTOM_CROSSHAIR;
            if (crosshair.enabled()
               && client.player != null
               && !client.player.isSpectator()
               && !client.debugHudEntryList.isEntryVisible(DebugHudEntries.THREE_DIMENSIONAL_CROSSHAIR)) {
               if (visible(client, crosshair)) {
                  extractedFrame = Renderer.get().frame();
               }
            } else {
               hudElement.render(context, renderTickCounter);
            }
         }
      );
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         if (level != client.world) {
            reset();
            level = client.world;
         }
      });
   }

   private static boolean visible(MinecraftClient client, CustomCrosshair crosshair) {
      return client.world != null
         && client.player != null
         && client.player.isAlive()
         && !client.player.isSpectator()
         && !client.options.hudHidden
         && client.currentScreen == null
         && client.getOverlay() == null
         && !client.player.isUsingSpyglass()
         && (
            ModuleManager.FREECAM.detached()
               ? ModuleManager.FREECAM.showsCrosshair()
               : (
                  ModuleManager.FREELOOK.active()
                     ? ModuleManager.FREELOOK.inHead()
                     : client.options.getPerspective().isFirstPerson() || crosshair.thirdPerson.enabled()
               )
         );
   }

   public static void render() {
      MinecraftClient client = MinecraftClient.getInstance();
      CustomCrosshair crosshair = ModuleManager.CUSTOM_CROSSHAIR;
      Renderer renderer = Renderer.get();
      if (crosshair.enabled() && extractedFrame == renderer.frame() && visible(client, crosshair)) {
         float deltaTime = client.isPaused() ? 0.0F : renderer.delta();
         time = time + AnimationTiming.HOVER.dt(deltaTime) * crosshair.speed.floatValue();
         float blend = 1.0F - (float)Math.exp(-deltaTime * 16.0F);
         float horizontalLength = (float)Math.min(1.0, client.player.getVelocity().horizontalLength() / 0.22);
         movement = movement + (horizontalLength - movement) * blend;
         boolean onEntity = client.crosshairTarget instanceof EntityHitResult entityHitResult
            && entityHitResult.getEntity() instanceof LivingEntity living
            && living.isAlive()
            && !living.isInvisibleTo(client.player);
         target = target + ((onEntity ? 1 : 0) - target) * blend;
         float wanted = crosshair.hideUsing.enabled() && client.player.isUsingItem() ? 0.0F : 1.0F;
         visibility = visibility + (wanted - visibility) * blend;
         float tickProgress = client.getRenderTickCounter().getTickProgress(true);
         float sin = (float)Math.sin(client.player.getHandSwingProgress(tickProgress) * Math.PI);
         float hitMarker = hitAt == 0L ? 0.0F : Math.max(0.0F, 1.0F - (float)(System.nanoTime() - hitAt) / 3.2E8F);
         boolean cooldownVisible = !crosshair.cooldown.is("Off") && (!crosshair.cooldown.is("Auto") || client.options.getAttackIndicator().getValue() == AttackIndicator.CROSSHAIR);
         Canvas hudCanvas = renderer.hudCanvas();
         hudCanvas.pushAlpha(visibility);
         CrosshairDraw.draw(
            hudCanvas,
            crosshair,
            crosshair.style.get(),
            hudCanvas.width() / 2.0F,
            hudCanvas.height() / 2.0F,
            hudCanvas.height() / 720.0F,
            time,
            movement,
            sin,
            target,
            hitMarker,
            client.player.getAttackCooldownProgress(tickProgress),
            cooldownVisible
         );
         hudCanvas.popAlpha();
      }
   }

   public static void onDamage(Entity entity, int attackerId) {
      MinecraftClient client = MinecraftClient.getInstance();
      CustomCrosshair crosshair = ModuleManager.CUSTOM_CROSSHAIR;
      if (crosshair.enabled()
         && visible(client, crosshair)
         && client.player != null
         && attackerId == client.player.getId()
         && entity instanceof LivingEntity
         && entity != client.player
         && !entity.isInvisibleTo(client.player)) {
         hitAt = System.nanoTime();
         crosshair.playHitSound();
      }
   }

   public static void reset() {
      extractedFrame = -1L;
      hitAt = 0L;
      target = 0.0F;
      movement = 0.0F;
      time = 0.0F;
      visibility = 1.0F;
   }
}
