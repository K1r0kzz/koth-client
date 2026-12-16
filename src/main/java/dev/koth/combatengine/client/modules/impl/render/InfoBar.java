package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.handlers.LatencyTracker;
import dev.koth.combatengine.client.hud.HudElementLayout;
import dev.koth.combatengine.client.hud.HudElementType;
import dev.koth.combatengine.client.hud.HudIcon;
import dev.koth.combatengine.client.hud.HudLayout;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.hud.HudElement;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.ui.UiSize;
import dev.koth.combatnative.natives.OfflineSession;
import java.util.List;
import java.util.Locale;

public class InfoBar extends HudElement {
   private BooleanSetting showFPS;
   private BooleanSetting showFrameTime;
   private BooleanSetting showPing;
   private BooleanSetting showUsername;
   private String cachedUid;
   private String cachedUsername;

   public InfoBar() {
      super(
         new ModuleInfo(CatalogText.literal("Info Bar"), CatalogText.literal("Client, FPS, profile and UID"), ModuleCategory.RENDER), HudElementType.INFO_BAR
      );
   }

   @Override
   protected boolean shouldRender() {
      return !client.debugHudEntryList.isF3Enabled();
   }

   @Override
   protected void renderContents(HudElementLayout layout) {
      HudRenderer hud = HudRenderer.INSTANCE;
      float x = HudElementType.INFO_BAR.defaultX();
      float y = HudElementType.INFO_BAR.defaultY();
      hud.drawPanel(layout, x, y, layout.getWidth(), 41.0F, 10.0F, 1.0F, 14.0F);
      float cursor = x + 14.0F;
      layout.drawIcon(HudIcon.LOGO, cursor, y + 10.5F, 20.0F, 20.0F, -1, 1.0F);
      cursor += 32.0F;
      layout.drawText(FontAsset.INTER_SEMI_BOLD, "KOTH", cursor, y + 12.5F, 13.5F, -1, 1.0F);
      cursor += layout.textWidth(FontAsset.INTER_SEMI_BOLD, "KOTH", 13.5F) + 4.0F;
      layout.drawText(FontAsset.INTER_SEMI_BOLD, "Client", cursor, y + 12.5F, 13.5F, -4144960, 1.0F);
      cursor += layout.textWidth(FontAsset.INTER_SEMI_BOLD, "Client", 13.5F);

      for (InfoBarSegment segment : this.collectSegments()) {
         cursor += 13.0F;
         layout.drawSeparator(cursor, y + 16.0F, 1.0F);
         cursor += 14.0F;
         layout.drawIcon(segment.icon(), cursor, y + 14.5F, 12.0F, 12.0F, -1, 1.0F);
         cursor += 18.0F;
         layout.drawText(FontAsset.INTER_SEMI_BOLD, segment.label(), cursor, y + 13.0F, 13.0F, -1, 1.0F);
         cursor += layout.textWidth(FontAsset.INTER_SEMI_BOLD, segment.label(), 13.0F);
         if (!segment.value().isEmpty()) {
            cursor += 4.0F;
            layout.drawText(FontAsset.INTER, segment.value(), cursor, y + 13.0F, 13.0F, -1929379841, 1.0F);
            cursor += layout.textWidth(FontAsset.INTER, segment.value(), 13.0F);
         }
      }

      layout.drawHeaderHighlight(x + 64.0F, y + 5.0F, 41.0F, 1.0F, 0.5F, 1.0F);
   }

   @Override
   public UiSize measure(HudElementLayout layout) {
      float width = 46.0F
         + layout.textWidth(FontAsset.INTER_SEMI_BOLD, "KOTH", 13.5F)
         + 4.0F
         + layout.textWidth(FontAsset.INTER_SEMI_BOLD, "Client", 13.5F)
         + 14.0F;

      for (InfoBarSegment segment : this.collectSegments()) {
         width += 45.0F + layout.textWidth(FontAsset.INTER_SEMI_BOLD, segment.label(), 13.0F);
         if (!segment.value().isEmpty()) {
            width += 4.0F + layout.textWidth(FontAsset.INTER, segment.value(), 13.0F);
         }
      }

      return new UiSize(HudLayout.roundWidth(width), 41.0F);
   }

   private List<InfoBarSegment> collectSegments() {
      HudRenderer hud = HudRenderer.INSTANCE;
      java.util.ArrayList<InfoBarSegment> segments = new java.util.ArrayList<>();
      if (this.showFPS.getValue()) {
         segments.add(new InfoBarSegment(HudIcon.FLASH, Integer.toString(hud.getFramesPerSecond()), "FPS"));
      }

      if (this.showFrameTime.getValue()) {
         segments.add(new InfoBarSegment(HudIcon.FLASH, String.format(Locale.ROOT, "%.1f", hud.getFrameTimeMillis()), "MS"));
      }

      if (this.showPing.getValue()) {
         int latency = this.getLatency();
         segments.add(new InfoBarSegment(HudIcon.GLOBAL, latency < 0 ? "-" : Integer.toString(latency), "MS"));
      }

      if (this.showUsername.getValue()) {
         segments.add(new InfoBarSegment(HudIcon.PROFILE, this.getUsername(), ""));
      }

      segments.add(new InfoBarSegment(HudIcon.TAG, this.getUid(), "UID"));
      return segments;
   }

   private String getUid() {
      if (this.cachedUid == null) {
         String value = OfflineSession.shared().call("uid", new String[0]);
         if (value == null || value.isEmpty()) {
            return "-";
         }

         this.cachedUid = value;
      }

      return this.cachedUid;
   }

   private String getUsername() {
      if (this.cachedUsername == null) {
         String value = OfflineSession.shared().call("username", new String[0]);
         if (value == null || value.isEmpty()) {
            return HudRenderer.INSTANCE.getUsernameFallback();
         }

         this.cachedUsername = value;
      }

      return this.cachedUsername;
   }

   private int getLatency() {
      return client.player != null && client.getNetworkHandler() != null ? LatencyTracker.milliseconds() : -1;
   }

   public static void appendBootstrapSettings(InfoBar Module) {
      CatalogSettings.append(Module, Module.showFPS);
      CatalogSettings.append(Module, Module.showFrameTime);
      CatalogSettings.append(Module, Module.showPing);
      CatalogSettings.append(Module, Module.showUsername);
   }

   public static void assignBootstrapSettings(
      InfoBar Module,
      BooleanSetting preparedShowFrameTime,
      BooleanSetting preparedShowFPS,
      BooleanSetting preparedShowPing,
      BooleanSetting preparedShowUsername
   ) {
      Module.showFrameTime = preparedShowFrameTime;
      Module.showFPS = preparedShowFPS;
      Module.showPing = preparedShowPing;
      Module.showUsername = preparedShowUsername;
   }
}
