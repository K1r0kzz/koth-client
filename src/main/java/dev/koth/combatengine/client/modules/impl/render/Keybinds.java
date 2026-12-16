package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.hud.HudElementLayout;
import dev.koth.combatengine.client.hud.HudElementType;
import dev.koth.combatengine.client.hud.HudIcon;
import dev.koth.combatengine.client.hud.HudLayout;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.hud.KeybindRow;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.hud.HudElement;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.ui.UiSize;
import java.util.List;

public class Keybinds extends HudElement {
   private static final float ROW_HEIGHT = 23.0F;

   public Keybinds() {
      super(new ModuleInfo(CatalogText.literal("Keybinds"), CatalogText.literal("Compact active-key overview"), ModuleCategory.RENDER), HudElementType.KEYBINDS);
   }

   @Override
   protected void renderContents(HudElementLayout layout) {
      HudRenderer hud = HudRenderer.INSTANCE;
      float x = HudElementType.KEYBINDS.defaultX();
      float y = HudElementType.KEYBINDS.defaultY();
      float width = layout.getWidth();
      hud.drawPanel(layout, x, y, width, layout.getHeight(), 12.0F, 1.0F, 14.0F);
      layout.drawHeaderHighlight(x + (width - 56.0F) * 0.5F, y + 5.0F, 56.0F, 2.0F, 1.0F, 1.0F);
      layout.drawText(FontAsset.INTER_SEMI_BOLD, "Keybinds", x + 16.0F, y + 14.0F, 13.0F, -1, 1.0F);
      layout.drawIcon(HudIcon.KEYBOARD, x + width - 30.0F, y + 14.5F, 14.0F, 14.0F, -1, 1.0F);
      List<KeybindRow> entries = hud.getKeybindRows();

      for (int index = 0; index < entries.size(); index++) {
         KeybindRow entry = entries.get(index);
         float progress = hud.entryProgress("keybind/" + entry.id(), 300L + index * 24L, false);
         if (!(progress <= 0.002F)) {
            float rowY = y + 47.0F + index * 23.0F;
            float slide = 6.0F * (1.0F - progress);
            int color = entry.enabled() ? -1 : -1711276033;
            layout.drawIcon(entry.icon(), x + 16.0F - slide, rowY + 1.0F, 12.0F, 12.0F, color, progress);
            layout.drawText(FontAsset.INTER, entry.name(), x + 38.0F - slide, rowY, 12.5F, color, progress);
            layout.drawTextRight(FontAsset.INTER, "[" + entry.binding() + "]", x + width - 16.0F, rowY, 12.0F, -1711276033, progress);
         }
      }
   }

   @Override
   public UiSize measure(HudElementLayout layout) {
      List<KeybindRow> entries = HudRenderer.INSTANCE.getKeybindRows();
      float width = HudElementType.KEYBINDS.defaultWidth();

      for (KeybindRow entry : entries) {
         float nameWidth = layout.textWidth(FontAsset.INTER, entry.name(), 12.5F);
         float bindingWidth = layout.textWidth(FontAsset.INTER, "[" + entry.binding() + "]", 12.0F);
         float rowWidth = HudLayout.roundWidth(
            Math.max((float)HudElementType.KEYBINDS.defaultWidth(), 38.0F + Math.max(0.0F, nameWidth) + 12.0F + Math.max(0.0F, bindingWidth) + 16.0F)
         );
         width = Math.max(width, rowWidth);
      }

      return new UiSize(width, HudLayout.effectsPanelHeight(entries.size()));
   }
}
