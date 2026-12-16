package dev.koth.engine.categories.visuals;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;

public final class ShulkerPreview extends Module {
   public final EnumSetting mode = new EnumSetting("Preview Mode", "Choose when to display the preview.", "Shift + Hover", "Hover", "Shift + Hover");
   public final BooleanSetting empty = new BooleanSetting("Show Empty Slots", "Display empty slots.", true);
   public final BooleanSetting counts = new BooleanSetting("Show Item Counts", "Display stack counts.", true);
   public final BooleanSetting tooltips = new BooleanSetting("Show Item Tooltips", "Inspect items in the preview.", true);
   public final BooleanSetting name = new BooleanSetting("Show Shulker Name", "Display the shulker name.", true);
   public final BooleanSetting tint = new BooleanSetting("Match Shulker Color", "Tint the panel to match the box.", true);
   public final DoubleSetting opacity = new DoubleSetting("Background Opacity", "Panel opacity.", 0.94, 0.2, 1.0, 0.02);
   public final DoubleSetting scale = new DoubleSetting("Preview Scale", "Scale of the preview.", 1.0, 0.5, 2.0, 0.1);

   public ShulkerPreview() {
      super("Shulker Preview", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.mode, this.empty, this.counts, this.tooltips, this.name, this.opacity, this.scale, this.tint});
   }
}
