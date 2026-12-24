package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.chroma.ChromaEngine;
import dev.koth.visuals.render.chroma.ChromaTone;
import dev.koth.visuals.render.chroma.ChromaEngine;
import dev.koth.visuals.render.chroma.ChromaTone;

public final class ChromaModule extends Module {
   private static final int[] MEMORY_SECONDS = new int[]{30, 120, 600, 0};
   public final ModeSetting tone = this.section("The grey world").mode("tone", "Tone", "The shade the world waits in", "Lilac", ChromaTone.names());
   public final NumberSetting hint = this.number(
      "hint", "Hint of colour", "How much colour the grey world keeps", 0.06, 0.0, 0.5, 0.01, NumberSetting.NumberFormat.PERCENT
   );
   public final BooleanSetting living = this.bool("living", "Living colour", "Players, mobs and items keep their colour", true);
   public final NumberSetting brush = this.section("Your brush")
      .number("brush", "Brush size", "How far colour blooms around you", 6.0, 3.0, 12.0, 0.5, NumberSetting.NumberFormat.unit(" blocks"));
   public final ModeSetting memory = this.mode(
      "memory", "Memory", "How long colour stays where you have been", "2 min", new String[]{"30 s", "2 min", "10 min", "Forever"}
   );
   public final BooleanSetting splashes = this.bool("splashes", "Splashes", "Landings, hits and blasts splash colour", true);
   public final BooleanSetting others = this.bool("others", "Other players", "Colour blooms where they walk too", false);

   public ChromaModule() {
      super("chroma", "Chroma", "The world waits in grey, and colour blooms wherever you walk", "paintbrush", ModuleCategory.RENDER);
   }

   public int memorySeconds() {
      int index = this.memory.index();
      return index >= 0 && index < MEMORY_SECONDS.length ? MEMORY_SECONDS[index] : 120;
   }

   @Override
   protected void onEnable() {
      ChromaEngine.onEnable();
   }
}
