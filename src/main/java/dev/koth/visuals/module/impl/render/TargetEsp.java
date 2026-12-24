package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.render.targetesp.TargetEspRenderer;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.preview.PreviewStudio;
import dev.koth.visuals.gui.StudioPanel;
import dev.koth.visuals.annotations.Nullable;

public final class TargetEsp extends Module {
   public static final String ORBIT = "Orbit";
   public static final String GHOSTS = "Ghosts";
   public static final String CIRCLE = "Circle";
   public static final String MARKER = "Marker";
   public static final String CRYSTALS = "Crystals";
   public static final String SQUARE = "Square";
   public static final String HELIX = "Helix";
   public static final String FOCUS = "Focus";
   public static final String PULSE = "Pulse";
   public static final String SPARKLES = "Sparkles";
   public final ModeSetting style = this.section("Look")
      .mode(
         "style",
         "Style",
         "How the light moves around them",
         "Orbit",
         "Orbit",
         "Ghosts",
         "Circle",
         "Marker",
         "Crystals",
         "Square",
         "Helix",
         "Focus",
         "Pulse",
         "Sparkles"
      );
   public final ModeSetting palette = this.mode("palette", "Palette", "The colours of the light", "Accent", Palette.names()).renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final NumberSetting size = this.number("size", "Size", "How far around them the light moves", 1.0, 0.6, 1.6, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final NumberSetting speed = this.number("speed", "Speed", "How fast it moves", 1.0, 0.25, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final NumberSetting glow = this.number("glow", "Glow", "A soft halo of light around it", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting hits = this.bool("hits", "Hit flash", "A bright pulse whenever they take a hit", true);
   public final BooleanSetting players = this.section("Targets").bool("players", "Players", "Players you fight", true);
   public final BooleanSetting mobs = this.bool("mobs", "Mobs", "Mobs you fight", true);
   public final BooleanSetting aim = this.bool("aim", "Aim lock", "Also mark whoever you aim at, before the first hit", false);
   public final NumberSetting hold = this.number(
      "hold", "Hold time", "How long the mark stays after your last hit", 5.0, 1.0, 15.0, 0.5, NumberSetting.NumberFormat.unit("s")
   );
   public final BooleanSetting walls = this.bool("walls", "Through walls", "Keep them softly marked behind blocks", false);

   public TargetEsp() {
      super("target_esp", "Target ESP", "A clean animation of light around your target", "target", ModuleCategory.RENDER);
      this.color.visibleWhen(() -> this.palette.is("Custom"));
   }

   @Override
   protected void onDisable() {
      TargetEspRenderer.clear();
   }

   @Nullable
   @Override
   public StudioPanel studio() {
      return PreviewStudio.of(this);
   }
}
