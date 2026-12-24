package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;

public final class BlockOutline extends Module {
   public final ModeSetting style = this.mode("style", "Style", "Every edge, or only the corners", "Outline", new String[]{"Outline", "Corners"});
   public final ColorSetting color = this.color("color", "Colour", null, -4907020, true).followsAccent();
   public final BooleanSetting gradient = this.bool("gradient", "Gradient", "Blend into a second colour towards the top", true);
   public final ColorSetting secondColor = this.color("color2", "Second colour", null, -42279, true).followsAccent();
   public final NumberSetting width = this.number("width", "Line width", null, 2.0, 0.5, 5.0, 0.5, NumberSetting.NumberFormat.unit(" px"));
   public final NumberSetting glow = this.number("glow", "Glow", "A soft halo of light around the lines", 0.7, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting fill = this.number("fill", "Fill", "Tint the faces as well", 0.0, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting aimLight = this.number(
      "aim_light", "Aim light", "A soft light that follows your crosshair over the block", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final BooleanSetting glide = this.bool("glide", "Glide", "Slide smoothly from block to block", true);
   public final NumberSetting speed = this.number(
      "speed", "Animation speed", "How fast the outline glides, fades and shimmers", 1.0, 0.25, 3.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final NumberSetting shimmer = this.number(
      "shimmer", "Shimmer", "Now and then, a sheen of light sweeps over the edges", 0.4, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final BooleanSetting mining = this.bool("mining", "Mining progress", "The outline draws itself in while you break a block", true);
   public final BooleanSetting feedback = this.bool("feedback", "Feedback", "A flash when you place a block, a ripple when one breaks", true);
   public final BooleanSetting hiddenEdges = this.bool("hidden_edges", "Hidden edges", "Faintly dashed edges behind the block, like a blueprint", false);

   public BlockOutline() {
      super("block_outline", "Block Outline", "A cleaner outline for the block you target", "square-dashed", ModuleCategory.RENDER);
      this.secondColor.visibleWhen(this.gradient::enabled);
   }

   public boolean corners() {
      return this.style.is("Corners");
   }
}
