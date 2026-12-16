package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.render.FireOverlayEvent;
import dev.koth.combatengine.client.event.render.FloatingItemOverlayEvent;
import dev.koth.combatengine.client.event.render.NauseaOverlayEvent;
import dev.koth.combatengine.client.event.render.PortalOverlayEvent;
import dev.koth.combatengine.client.event.render.SpyglassOverlayEvent;
import dev.koth.combatengine.client.event.render.VignetteOverlayEvent;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;

public class NoRender extends Module {
   public static BooleanSetting noFireOverlay;
   public static BooleanSetting noNausea;
   public static BooleanSetting noVignette;
   public static BooleanSetting noFloatingItem;
   public static BooleanSetting noSpyglassOverlay;
   public static BooleanSetting noPortalOverlay;
   public static BooleanSetting noCrystalBounce;
   private boolean renderSuppressionActive;

   public NoRender() {
      super(new ModuleInfo(CatalogText.literal("No Render"), CatalogText.literal("Disables certain rendering"), ModuleCategory.RENDER, false));
   }

   @Override
   public void postInitialize() {
      this.renderSuppressionActive = false;
      super.postInitialize();
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.renderSuppressionActive = true;
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.renderSuppressionActive = false;
   }

   @Subscribe
   public final void onFireOverlay(FireOverlayEvent event) {
      if (!this.isOutsideWorld() && this.renderSuppressionActive) {
         if (noFireOverlay.getValue()) {
            event.cancel();
         }
      }
   }

   @Subscribe
   public final void onNauseaOverlay(NauseaOverlayEvent event) {
      if (!this.isOutsideWorld() && this.renderSuppressionActive) {
         if (noNausea.getValue()) {
            event.cancel();
         }
      }
   }

   @Subscribe
   public final void onVignetteOverlay(VignetteOverlayEvent event) {
      if (!this.isOutsideWorld() && this.renderSuppressionActive) {
         if (noVignette.getValue()) {
            event.cancel();
         }
      }
   }

   @Subscribe
   public final void onFloatingItemOverlay(FloatingItemOverlayEvent event) {
      if (!this.isOutsideWorld() && this.renderSuppressionActive) {
         if (noFloatingItem.getValue()) {
            event.cancel();
         }
      }
   }

   @Subscribe
   public final void onSpyglassOverlay(SpyglassOverlayEvent event) {
      if (!this.isOutsideWorld() && this.renderSuppressionActive) {
         if (noSpyglassOverlay.getValue()) {
            event.cancel();
         }
      }
   }

   @Subscribe
   public final void onPortalOverlay(PortalOverlayEvent event) {
      if (!this.isOutsideWorld() && this.renderSuppressionActive) {
         if (noPortalOverlay.getValue()) {
            event.cancel();
         }
      }
   }
}
