package dev.koth.visuals.module.impl.christmas;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.render.preview.PreviewStudio;
import dev.koth.visuals.gui.StudioPanel;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.christmas.christmas.HatDesign;
public final class ChristmasHat extends Module {
   public final ModeSetting design = this.mode("design", "Hat", "Which hat you wear", HatDesign.SANTA.label, HatDesign.labels());
   public final ColorSetting colour = this.color("tint", "Colour", "The frosty hat's brim and glowing pompom, and the beanie's wool", -4222985, false)
      .followsAccent();
   public final BooleanSetting floppy = this.bool("floppy", "Floppy", "The tip and the bobble swing as you move", true);

   public ChristmasHat() {
      super("christmas_hat", "Christmas Hat", "A Santa hat with a floppy tip, antlers or a beanie", "candy-cane", ModuleCategory.CHRISTMAS);
      this.colour.visibleWhen(() -> this.selected().tinted);
   }

   public HatDesign selected() {
      return HatDesign.byLabel(this.design.get());
   }

   public boolean wearing() {
      return true;
   }

   @Nullable
   @Override
   public StudioPanel studio() {
      return PreviewStudio.of(this);
   }
}
