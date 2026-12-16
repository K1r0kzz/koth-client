package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.hud.HudElementLayout;
import dev.koth.combatengine.client.hud.HudElementType;
import dev.koth.combatengine.client.hud.HudLayout;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.hud.StatusEffectRow;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.hud.HudElement;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.ui.UiSize;
import java.util.List;

public class PotionEffects extends HudElement {
   private static final float ROW_SPACING = 45.7F;
   private static final String ANIMATION_PREFIX = "effect/";

   public PotionEffects() {
      super(
         new ModuleInfo(CatalogText.literal("Potion Effects"), CatalogText.literal("Active effects, levels and timers"), ModuleCategory.RENDER),
         HudElementType.POTION_EFFECTS
      );
   }

   @Override
   protected void renderContents(HudElementLayout layout) {
      HudRenderer hud = HudRenderer.INSTANCE;
      float x = HudElementType.POTION_EFFECTS.defaultX();
      float y = HudElementType.POTION_EFFECTS.defaultY();
      List<StatusEffectRow> effects = hud.getEffectRows();

      for (int index = 0; index < effects.size(); index++) {
         StatusEffectRow effect = effects.get(index);
         float progress = hud.entryProgress("effect/" + index, 210L + index * 34L, false);
         if (!(progress <= 0.002F)) {
            float rowY = y + index * 45.7F;
            float nameWidth = layout.textWidth(FontAsset.INTER_SEMI_BOLD, effect.name(), 13.0F);
            float amplifierWidth = effect.amplifier().isEmpty() ? 0.0F : layout.textWidth(FontAsset.INTER, effect.amplifier(), 12.0F);
            layout.textWidth(FontAsset.INTER, "[" + effect.duration() + "]", 12.0F);
            float slide = 24.0F * (1.0F - progress);
            hud.drawPanel(layout, x - slide, rowY, measureEffect(layout, effect), 41.0F, 10.0F, progress, 14.0F);
            layout.drawIcon(effect.icon(), x + 12.0F - slide, rowY + 12.5F, 16.0F, 16.0F, -1, progress);
            float cursor = x + 36.0F - slide;
            layout.drawText(FontAsset.INTER_SEMI_BOLD, effect.name(), cursor, rowY + 13.0F, 13.0F, -1, progress);
            cursor += nameWidth + 8.0F;
            if (!effect.amplifier().isEmpty()) {
               layout.drawText(FontAsset.INTER, effect.amplifier(), cursor, rowY + 13.5F, 12.0F, -1929379841, progress);
               cursor += amplifierWidth + 8.0F;
            }

            layout.drawText(FontAsset.INTER, "[" + effect.duration() + "]", cursor, rowY + 13.5F, 12.0F, -1711276033, progress);
            float pulse = 0.82F + 0.18F * hud.pulse(3.2F + index * 0.07F);
            layout.drawAccentRect(x + 36.0F - slide, rowY + 35.0F, Math.max(6.0F, 74.0F * effect.remainingFraction() * pulse), 2.0F, 1.0F, progress);
         }
      }
   }

   @Override
   public UiSize measure(HudElementLayout layout) {
      List<StatusEffectRow> effects = HudRenderer.INSTANCE.getEffectRows();
      if (effects.isEmpty()) {
         return UiSize.fromDefaults(HudElementType.POTION_EFFECTS);
      } else {
         float width = 0.0F;

         for (StatusEffectRow effect : effects) {
            width = Math.max(width, measureEffect(layout, effect));
         }

         return new UiSize(width, 41.0F + (effects.size() - 1) * 45.7F);
      }
   }

   private static float measureEffect(HudElementLayout layout, StatusEffectRow effect) {
      float amplifierWidth = effect.amplifier().isEmpty() ? 0.0F : 8.0F + layout.textWidth(FontAsset.INTER, effect.amplifier(), 12.0F);
      return HudLayout.roundWidth(
         36.0F
            + layout.textWidth(FontAsset.INTER_SEMI_BOLD, effect.name(), 13.0F)
            + amplifierWidth
            + 8.0F
            + layout.textWidth(FontAsset.INTER, "[" + effect.duration() + "]", 12.0F)
            + 14.0F
      );
   }
}
