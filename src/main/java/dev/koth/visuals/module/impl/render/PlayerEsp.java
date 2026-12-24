package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.render.esp.PlayerEspRenderer;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;

import dev.koth.visuals.render.esp.EspSettings;
public final class PlayerEsp extends Module implements EspSettings {
   public static final String FRAME = "Frame";
   public static final String BOX = "Box";
   public static final String CORNERS = "Corners";
   public static final String HEALTH = "Health";
   public static final String TEAM = "Team";
   public static final String FRIENDS_OWN = "Own colour";
   public static final String FRIENDS_HIDE = "Hide";
   public static final String FRIENDS_NORMAL = "Like others";
   public static final String LINE = "Line";
   public static final String ARROW = "Arrow";
   public final ModeSetting style = this.section("Look")
      .mode("style", "Style", "A frame on your screen, a box around them, or its corners", "Frame", "Frame", "Box", "Corners");
   public final ModeSetting colours = this.mode(
         "colours", "Colours", "A palette, or warmer as their health drops, or their team's colour", "Accent", colourModes()
      )
      .renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final NumberSetting fill = this.number(
      "fill", "Fill", "A soft tint inside the box, stronger at its edges", 0.2, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final NumberSetting glow = this.number("glow", "Glow", "A soft halo of light around the lines", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting width = this.number("width", "Line width", null, 1.75, 1.0, 4.0, 0.25, NumberSetting.NumberFormat.unit(" px"));
   public final BooleanSetting health = this.section("Info").bool("health", "Health bar", "A slim bar beside each frame", true);
   public final BooleanSetting distance = this.bool("distance", "Distance", "How far away they are, under them", true);
   public final BooleanSetting names = this.bool("names", "Names", "Their name under them (Name Tags already shows it above)", false);
   public final BooleanSetting tracers = this.section("Tracers").bool("tracers", "Tracers", "Which way every player is, from your crosshair", true);
   public final ModeSetting tracerStyle = this.mode("tracer_style", "Style", "A line to each player, or a small arrow", "Line", new String[]{"Line", "Arrow"});
   public final NumberSetting arrowDistance = this.number(
      "arrow_distance", "Arrow distance", "How far from your crosshair they sit", 64.0, 24.0, 240.0, 4.0, NumberSetting.NumberFormat.unit(" px")
   );
   public final NumberSetting arrowSize = this.number("arrow_size", "Arrow size", null, 14.0, 8.0, 28.0, 1.0, NumberSetting.NumberFormat.unit(" px"));
   public final ModeSetting friends = this.section("Who")
      .mode("friends", "Friends", "Your friends in a colour of their own, left out, or like anyone", "Own colour", "Own colour", "Hide", "Like others");
   public final ColorSetting friendColor = this.color("friend_color", "Friend colour", null, -8523576, false);
   public final BooleanSetting invisible = this.bool("invisible", "Invisible players", "Also players who drank invisibility", true);
   public final ModeSetting walls = this.section("Visibility")
      .mode("walls", "Behind blocks", "How players behind blocks show", "Soft", "Soft", "Bright", "Hide");
   public final NumberSetting range = this.number("range", "Range", "How far away players still show", 128.0, 16.0, 256.0, 8.0, NumberSetting.NumberFormat.unit(" blocks"));

   public PlayerEsp() {
      super("player_esp", "Player ESP", "Every player around you, through walls", "user-round-search", ModuleCategory.RENDER);
      this.color.visibleWhen(() -> this.colours.is("Custom"));
      this.fill.visibleWhen(() -> !this.style.is("Frame"));
      this.health.visibleWhen(() -> this.style.is("Frame"));
      this.friendColor.visibleWhen(() -> this.friends.is("Own colour"));
      this.tracerStyle.visibleWhen(this.tracers::enabled);
      this.arrowDistance.visibleWhen(this::arrows);
      this.arrowSize.visibleWhen(this::arrows);
   }

   public boolean arrows() {
      return this.tracers.enabled() && this.tracerStyle.is("Arrow");
   }

   private static String[] colourModes() {
      String[] names = Palette.names();
      String[] colourModes = new String[names.length + 2];
      System.arraycopy(names, 0, colourModes, 0, names.length);
      colourModes[names.length] = "Health";
      colourModes[names.length + 1] = "Team";
      return colourModes;
   }

   @Override
   protected void onDisable() {
      PlayerEspRenderer.letGo();
   }

   @Override
   public NumberSetting glow() {
      return this.glow;
   }

   @Override
   public NumberSetting fill() {
      return this.fill;
   }

   @Override
   public ModeSetting walls() {
      return this.walls;
   }

   @Override
   public BooleanSetting tracers() {
      return this.tracers;
   }
}
