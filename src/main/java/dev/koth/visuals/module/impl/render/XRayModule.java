package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.preview.PreviewStudio;
import dev.koth.visuals.render.xray.KothXRay;
import dev.koth.visuals.gui.StudioPanel;
import dev.koth.visuals.annotations.Nullable;

public final class XRayModule extends Module {
   public static final String RADIOGRAPH = "Radiograph";
   public static final String NEON = "Neon";
   public static final String WIRE = "Wire";
   public final ModeSetting style = this.section("Look").mode("style", "Style", "How the bones are shown", "Radiograph", "Radiograph", "Neon", "Wire");
   public final ModeSetting palette = this.mode("palette", "Palette", "The colours of the light", "Accent", Palette.names()).renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final NumberSetting glow = this.number("glow", "Glow", "A soft light around the bones", 0.55, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting skin = this.number(
      "skin", "Skin", "How much of their skin still shows through the film", 0.08, 0.0, 0.6, 0.02, NumberSetting.NumberFormat.PERCENT
   );
   public final BooleanSetting scan = this.bool("scan", "Scan", "Now and then a line of light sweeps down over them", true);
   public final BooleanSetting self = this.section("Who").bool("self", "You", "Your own bones, in third person", true);
   public final BooleanSetting players = this.bool("players", "Other players", "Everyone else around you", true);
   public final BooleanSetting mobs = this.bool("mobs", "Mobs", "Zombies, piglins and others shaped like a player", false);
   public final BooleanSetting walls = this.bool("walls", "Through walls", "Their bones stay softly visible behind blocks", false);

   public XRayModule() {
      super("xray", "X-Ray", "See the bones of every player", "bone", ModuleCategory.RENDER);
      this.color.visibleWhen(() -> this.palette.is("Custom"));
      this.skin.visibleWhen(() -> this.style.is("Radiograph"));
   }

   public int styleIndex() {
      return Math.max(0, this.style.modes().indexOf(this.style.get()));
   }

   @Override
   protected void onEnable() {
      KothXRay.moduleChanged(true);
   }

   @Override
   protected void onDisable() {
      KothXRay.moduleChanged(false);
   }

   @Nullable
   @Override
   public StudioPanel studio() {
      return PreviewStudio.of(this);
   }
}
