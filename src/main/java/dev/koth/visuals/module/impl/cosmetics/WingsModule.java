package dev.koth.visuals.module.impl.cosmetics;

import dev.koth.visuals.module.impl.cosmetics.wings.WingTextures;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.preview.PreviewStudio;
import dev.koth.visuals.gui.StudioPanel;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.cosmetics.wings.WingDesign;
public final class WingsModule extends Module {
   public static final String FOLDED = "Folded";
   public static final String UNFOLDED = "Unfolded";
   public final ModeSetting design = this.mode("design", "Wings", "Which wings you wear", WingDesign.SERAPH.label, WingDesign.labels());
   public final ColorSetting colour = this.section("Look").color("tint", "Colour", "The colour in your wings", -4222985, false).followsAccent();
   public final NumberSetting size = this.number(
      "size", "Size", "How large they are (drag a wingtip in the wardrobe)", 1.0, 0.5, 1.6, 0.01, NumberSetting.NumberFormat.PERCENT
   );
   public final NumberSetting glow = this.number("glow", "Glow", "How brightly they shine in the dark", 0.7, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final ModeSetting rest = this.section("Movement").mode("rest", "At rest", "How they rest while you stand", "Folded", "Folded", "Unfolded");
   public final BooleanSetting jump = this.bool("jump", "Beat as you jump", "Two strong beats lift you off the ground", true);
   public final BooleanSetting elytra = this.bool("elytra", "In place of your elytra", "Gliding, your wings carry you instead", true);

   public WingsModule() {
      super("wings", "Wings", "Real, living wings on your back", "feather", ModuleCategory.COSMETICS);
   }

   public WingDesign selected() {
      return WingDesign.byLabel(this.design.get());
   }

   public boolean restsOpen() {
      return this.rest.is("Unfolded");
   }

   public boolean flapOnJump() {
      return this.jump.enabled();
   }

   public float size() {
      return this.size.get().floatValue();
   }

   @Override
   protected void onEnable() {
      WingTextures.prepare();
   }

   @Nullable
   @Override
   public StudioPanel studio() {
      return PreviewStudio.of(this);
   }
}
