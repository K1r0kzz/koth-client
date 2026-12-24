package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.render.placeanim.PlaceAnimationRenderer;

import dev.koth.visuals.render.placeanim.PlaceAnimationMotion;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import java.util.Locale;

public final class PlaceAnimationModule extends Module {
   public static final String POP = "Pop";
   public static final String GROW = "Grow";
   public static final String TWIST = "Twist";
   public static final String DROP = "Drop";
   public final ModeSetting style = this.section("Animation").mode("style", "Style", "How a block comes into place", "Pop", "Pop", "Grow", "Twist", "Drop");
   public final NumberSetting duration = this.number(
      "duration", "Duration", "How long a block takes to settle", 0.34, 0.12, 1.0, 0.02, value -> String.format(Locale.ROOT, "%.2fs", value)
   );
   public final NumberSetting bounce = this.number(
      "bounce", "Bounce", "How far it springs past its full size before it settles", 0.5, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final NumberSetting glow = this.section("Look")
      .number("glow", "Glow", "Soft light on the block as it appears", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final ModeSetting palette = this.mode("palette", "Palette", "The colours of the glow", "Accent", Palette.names()).renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final BooleanSetting breaking = this.section("Which blocks").bool("breaking", "Broken blocks", "Blocks you break shrink away", true);
   public final BooleanSetting others = this.bool("others", "Other players", "Blocks other players place grow in too", false);

   public PlaceAnimationModule() {
      super("place_animation", "Place Animation", "Blocks grow into place as you build", "boxes", ModuleCategory.RENDER);
      this.color.visibleWhen(() -> this.palette.is("Custom"));
   }

   public PlaceAnimationMotion.Style motionStyle() {
      String text = this.style.get();

      return switch (text) {
         case "Grow" -> PlaceAnimationMotion.Style.GROW;
         case "Twist" -> PlaceAnimationMotion.Style.TWIST;
         case "Drop" -> PlaceAnimationMotion.Style.DROP;
         default -> PlaceAnimationMotion.Style.POP;
      };
   }

   @Override
   protected void onDisable() {
      PlaceAnimationRenderer.clear();
   }
}
