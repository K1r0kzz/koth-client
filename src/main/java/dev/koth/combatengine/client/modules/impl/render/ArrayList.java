package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.hud.HudElementLayout;
import dev.koth.combatengine.client.hud.HudElementType;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.hud.KeybindRow;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.ModuleManager;
import dev.koth.combatengine.client.modules.hud.HudElement;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.ui.UiId;
import dev.koth.combatengine.client.ui.UiSize;
import dev.koth.combatengine.client.utils.strings.Concat;
import java.util.List;

public class ArrayList extends HudElement {
   private static final CharSequence BLACKLIST = CatalogText.literal("Blacklist");
   private static final float ROW_SPACING = 39.5F;
   private static final CharSequence WHITELIST = CatalogText.literal("Whitelist");
   private BooleanSetting suffixEnabled;
   private BooleanSetting lowercase;
   private ChoiceSetting visibilityFilter;
   private final MultiChoiceSetting blacklistedFeatures = new MultiChoiceSetting(CatalogText.literal("Blacklisted features")).selectionMode();
   private final MultiChoiceSetting whitelistedFeatures = new MultiChoiceSetting(CatalogText.literal("Whitelisted features")).selectionMode();
   private static final String ANIMATION_PREFIX = "hud/overlay/array/";

   public ArrayList() {
      super(
         new ModuleInfo(CatalogText.literal("Array List"), CatalogText.literal("Enabled modules and their binds"), ModuleCategory.RENDER),
         HudElementType.ARRAY_LIST
      );
   }

   @Override
   public void postInitialize() {
      super.postInitialize();

      for (Module Module : ModuleManager.allFeatures()) {
         this.whitelistedFeatures.getMutableOptions().put(Module.getName(), false);
         this.blacklistedFeatures.getMutableOptions().put(Module.getName(), false);
      }

      this.whitelistedFeatures.setVisibilityPredicate(context -> this.visibilityFilter.isSelected(WHITELIST));
      this.blacklistedFeatures.setVisibilityPredicate(context -> this.visibilityFilter.isSelected(BLACKLIST));
   }

   public boolean isFeatureVisible(Module Module) {
      if (Module == this) {
         return false;
      } else {
         return this.visibilityFilter.isSelected(WHITELIST)
            ? this.whitelistedFeatures.isSelected(Module.getName())
            : !this.blacklistedFeatures.isSelected(Module.getName());
      }
   }

   public CharSequence normalizeLabel(Module Module, CharSequence label) {
      return (CharSequence)(this.lowercase.getValue() ? Concat.sequences(label).lowercaseView() : label);
   }

   public CharSequence getFeatureSuffix(Module Module) {
      if (!this.suffixEnabled.getValue()) {
         return "";
      } else {
         CharSequence suffix = Module.getSuffix();
         if (suffix != null && !suffix.isEmpty()) {
            return (CharSequence)(this.lowercase.getValue() ? Concat.sequences(suffix).lowercaseView() : suffix);
         } else {
            return "";
         }
      }
   }

   @Override
   protected boolean shouldRender() {
      return !client.debugHudEntryList.isF3Enabled();
   }

   @Override
   public UiSize measure(HudElementLayout layout) {
      return HudRenderer.INSTANCE.measureElement(layout, HudElementType.ARRAY_LIST);
   }

   @Override
   protected void renderContents(HudElementLayout layout) {
      HudRenderer hud = HudRenderer.INSTANCE;
      boolean rightAligned = this.isRightOfScreenCenter();
      List<KeybindRow> rows = hud.getArrayListRows();
      List<String> order = hud.orderArrayListRows(layout);
      java.util.ArrayList<String> completed = new java.util.ArrayList<>();

      for (KeybindRow row : rows) {
         UiId identity = UiId.ROOT.child("hud/overlay/array/" + row.id());
         float opacity = hud.arrayRowOpacity(identity, row.enabled());
         if (opacity <= 0.002F) {
            if (!row.enabled()) {
               completed.add(row.id());
            }
         } else {
            int index = order.indexOf(row.id());
            if (index >= 0) {
               float rowY = hud.arrayRowY(identity, HudElementType.ARRAY_LIST.defaultY() + index * 39.5F);
               String binding = hud.formatArrayRowBinding(row);
               float bindingWidth = binding.isEmpty() ? 0.0F : layout.textWidth(FontAsset.INTER, "[" + binding + "]", 12.0F);
               float width = hud.measureArrayListRow(layout, row);
               float x = HudElementType.ARRAY_LIST.defaultX()
                  + (rightAligned ? layout.getWidth() - width : 0.0F)
                  + hud.arrayRowHorizontalOffset(identity, row.enabled(), rightAligned);
               hud.drawPanel(layout, x, rowY, width, 35.0F, 10.0F, opacity, 28.0F);
               layout.drawIcon(row.icon(), x + 12.0F, rowY + 9.5F, 16.0F, 16.0F, -1, opacity);
               layout.drawText(FontAsset.INTER_SEMI_BOLD, row.name(), x + 36.0F, rowY + 10.0F, 13.0F, -1, opacity);
               if (!row.detail().isEmpty()) {
                  float nameWidth = layout.textWidth(FontAsset.INTER_SEMI_BOLD, row.name(), 13.0F);
                  layout.drawText(FontAsset.INTER_SEMI_BOLD, row.detail(), x + 36.0F + nameWidth + 5.0F, rowY + 10.0F, 13.0F, -1711276033, opacity);
               }

               if (!binding.isEmpty()) {
                  float separatorX = x + width - 14.0F - bindingWidth - 9.0F;
                  layout.drawRoundedRect(separatorX, rowY + 13.0F, 1.0F, 9.0F, 0.0F, 1090519039, opacity);
                  layout.drawText(FontAsset.INTER, "[" + binding + "]", separatorX + 9.0F, rowY + 10.5F, 12.0F, -1711276033, opacity);
               }
            }
         }
      }

      hud.removeCompletedArrayRows(completed);
   }

   public static void appendBootstrapSettings(ArrayList Module) {
      CatalogSettings.append(Module, Module.suffixEnabled);
      CatalogSettings.append(Module, Module.lowercase);
      CatalogSettings.append(Module, Module.visibilityFilter);
      CatalogSettings.append(Module, Module.blacklistedFeatures);
      CatalogSettings.append(Module, Module.whitelistedFeatures);
   }

   public static void assignBootstrapSettings(
      ArrayList Module, ChoiceSetting preparedVisibilityFilter, BooleanSetting preparedLowercase, BooleanSetting preparedSuffixEnabled
   ) {
      Module.visibilityFilter = preparedVisibilityFilter;
      Module.lowercase = preparedLowercase;
      Module.suffixEnabled = preparedSuffixEnabled;
   }
}
