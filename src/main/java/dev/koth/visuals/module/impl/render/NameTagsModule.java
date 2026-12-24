package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.render.nametags.TagCardRenderer;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;

public final class NameTagsModule extends Module {
   public final ModeSetting style = this.mode(
      "style", "Style", "Frosted glass, a solid pill or only the name", "Glass", new String[]{"Glass", "Solid", "Minimal"}
   );
   public final BooleanSetting faces;
   public final ModeSetting health;
   public final BooleanSetting belowName;
   public final BooleanSetting own;
   public final BooleanSetting mobs;
   public final ModeSetting items;
   public final NumberSetting itemRange;
   public final BooleanSetting piles;
   public final NumberSetting size;
   public final NumberSetting shrink;
   public final NumberSetting opacity;
   public final ModeSetting font;
   public final BooleanSetting teamColours;
   public final ModeSetting walls;
   public final NumberSetting entityRange;

   public NameTagsModule() {
      super("name_tags", "Name Tags", "Clean tags for players, pets and the items around you", "tag", ModuleCategory.RENDER);
      this.section("Players");
      this.faces = this.bool("faces", "Faces", "Their face next to the name (mobs get an icon)", true);
      this.health = this.mode("health", "Health", "A line along the tag, or hearts as a number", "Bar", new String[]{"Off", "Bar", "Hearts"});
      this.belowName = this.bool("below_name", "Below name", "The line a server shows under names, like a score", true);
      this.own = this.bool("own", "Your own tag", "See your own tag in third person", true);
      this.section("Mobs & items");
      this.mobs = this.bool("mobs", "Named mobs", "Pets and every other mob with a name", true);
      this.items = this.mode("items", "Dropped items", "Name and amount above items on the ground", "Nearby", new String[]{"Off", "Looking at", "Nearby"});
      this.itemRange = this.number(
         "item_range", "Item range", "How far away loaded item tags show, including through walls", 12.0, 4.0, 128.0, 1.0, NumberSetting.NumberFormat.unit(" blocks")
      );
      this.itemRange.visibleWhen(() -> !this.items.is("Off"));
      this.piles = this.bool("piles", "Group piles", "Items lying together share one card", true);
      this.piles.visibleWhen(() -> !this.items.is("Off"));
      this.section("Look");
      this.size = this.number("size", "Size", null, 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.PERCENT);
      this.shrink = this.number("shrink", "Shrink with distance", "At 0% every tag keeps the same size", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
      this.opacity = this.number("opacity", "Background opacity", null, 0.8, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
      this.opacity.visibleWhen(() -> !this.style.is("Minimal"));
      this.font = this.mode("font", "Font", "KOTH's Inter or Minecraft's own letters", "KOTH", new String[]{"KOTH", "Minecraft"});
      this.teamColours = this.bool("team_colours", "Team colours", "Names in the colours the server gives them", true);
      this.section("Visibility");
      this.walls = this.mode(
         "walls", "Through walls", "Players, mobs and dropped items behind blocks; sneaking tags stay hidden", "Dim", new String[]{"Hide", "Dim", "Show"}
      );
      this.entityRange = this.number(
         "entity_range", "Player & mob range", "Maximum distance for player and mob tags", 128.0, 4.0, 512.0, 1.0, NumberSetting.NumberFormat.unit(" blocks")
      );
      this.enabledByDefault();
   }

   public TagCardRenderer.Style look() {
      String text = this.style.get();

      return switch (text) {
         case "Solid" -> TagCardRenderer.Style.SOLID;
         case "Minimal" -> TagCardRenderer.Style.MINIMAL;
         default -> TagCardRenderer.Style.GLASS;
      };
   }

   @Override
   protected void onDisable() {
      ClientBridge.nameTagsClear();
   }
}
