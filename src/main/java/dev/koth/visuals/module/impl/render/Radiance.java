package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;

public final class Radiance extends Module {
   public static final String GLOW = "Glow";
   public static final String AURA = "Aura";
   public static final String OUTLINE = "Outline";
   public static final String MOBS_OFF = "Off";
   public static final String MOBS_MONSTERS = "Monsters";
   public static final String MOBS_ALL = "All";
   public final ModeSetting style = this.section("Look")
      .mode("style", "Style", "A glowing line, rising light, or only the line", "Glow", "Glow", "Aura", "Outline");
   public final ModeSetting palette = this.mode("palette", "Palette", "The colours of the light", "Accent", Palette.names()).renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final BooleanSetting hand = this.section("What glows").bool("hand", "Your hand", "Your arm in first person", true);
   public final BooleanSetting items = this.bool("items", "Held items", "What you hold, in first person", true);
   public final BooleanSetting players = this.bool("players", "Players", "Other players, and you in third person", true);
   public final ModeSetting mobs = this.mode("mobs", "Mobs", "Only monsters, or every creature", "All", new String[]{"Off", "Monsters", "All"});
   public final BooleanSetting drops = this.bool("drops", "Dropped items", "Items lying on the ground", true);
   public final NumberSetting width = this.section("Fine-tuning")
      .number("width", "Line width", "How thick the line around them is", 2.0, 0.5, 4.0, 0.5, NumberSetting.NumberFormat.unit(" px"));
   public final NumberSetting glow = this.number("glow", "Glow", "How far the soft light reaches", 0.6, 0.05, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting fill = this.number("fill", "Fill", "A soft tint over them, lit at the edges", 0.2, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting speed = this.number(
      "speed", "Animation speed", "How fast the colours flow (0 = still)", 1.0, 0.0, 3.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final NumberSetting range = this.number("range", "Range", "How far away things still glow", 48.0, 8.0, 128.0, 4.0, NumberSetting.NumberFormat.unit(" blocks"));
   public final BooleanSetting sparkles = this.section("Extras").bool("sparkles", "Sparkles", "Tiny stars twinkle along the edge", true);
   public final BooleanSetting hits = this.bool("hits", "Hit flash", "A flash and a ripple when something is hit", true);
   public final BooleanSetting health = this.bool("health", "Health colours", "The hurt glow warmer, towards rose", false);
   public final BooleanSetting rarity = this.bool("rarity", "Rarity colours", "Rare items glow in their rarity's colour", false);

   public Radiance() {
      super("radiance", "Radiance", "Glowing outlines on hands, items and mobs", "user-star", ModuleCategory.RENDER);
      this.color.visibleWhen(() -> this.palette.is("Custom"));
      this.glow.visibleWhen(() -> !this.style.is("Outline"));
   }
}
