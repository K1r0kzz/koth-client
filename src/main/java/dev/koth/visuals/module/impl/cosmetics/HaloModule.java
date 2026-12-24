package dev.koth.visuals.module.impl.cosmetics;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.preview.PreviewStudio;
import dev.koth.visuals.gui.StudioPanel;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.cosmetics.halo.HaloDesign;
public final class HaloModule extends Module {
   public final ModeSetting design = this.mode("design", "Halo", "Which halo you wear", HaloDesign.SERAPH.label, HaloDesign.labels());
   public final BooleanSetting skin = this.section("Look").bool("skin_colour", "Match your skin", "Its colour comes from the skin you wear", false);
   public final ColorSetting colour = this.color("tint", "Colour", "The colour of its light", -4222985, false).followsAccent();
   public final NumberSetting size = this.number("size", "Size", "How wide the ring is", 1.0, 0.7, 1.4, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting glow = this.number("glow", "Glow", "How brightly it shines", 0.7, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting height = this.number("height", "Height", "How far it floats above your head", 1.0, 0.6, 1.8, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting follow = this.section("Movement")
      .number("follow", "Follow your head", "How far it tilts as you look up and down", 0.4, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting floats = this.bool("float", "Float", "It bobs and sways softly over your head", true);

   public HaloModule() {
      super("halo", "Halo", "A gently glowing halo", "circle-dashed", ModuleCategory.COSMETICS);
      this.colour.visibleWhen(() -> !this.skin.enabled());
   }

   public HaloDesign selected() {
      return HaloDesign.byLabel(this.design.get());
   }

   @Nullable
   @Override
   public StudioPanel studio() {
      return PreviewStudio.of(this);
   }
}
