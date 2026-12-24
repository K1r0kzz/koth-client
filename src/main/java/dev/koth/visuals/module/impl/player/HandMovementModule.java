package dev.koth.visuals.module.impl.player;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.KeybindSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.gui.StudioPanel;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.client.MinecraftClient;

import dev.koth.visuals.player.hand.HandStudio;
import dev.koth.visuals.player.hand.PlacementPreset;
import dev.koth.visuals.player.hand.SwingStyle;
public final class HandMovementModule extends Module {
   public static final String MAIN = "Main hand";
   public static final String OFF = "Off hand";
   public static final String SWING_VANILLA = "Vanilla";
   public static final String SWING_SMOOTH = "Smooth";
   public static final String SWING_CHOP = "Chop";
   public static final String SWING_SLASH = "Slash";
   public static final String SWING_PUNCH = "Punch";
   public static final String EQUIP_VANILLA = "Vanilla";
   public static final String EQUIP_SMOOTH = "Smooth";
   public static final String EQUIP_OFF = "Instant";
   private static final NumberSetting.NumberFormat OFFSET = value -> Math.abs(value) < 0.005 ? "0" : String.format(Locale.ROOT, "%+.2f", value).replace('-', '−');
   private static final NumberSetting.NumberFormat ANGLE = value -> (Math.abs(value) < 0.5 ? "0" : String.format(Locale.ROOT, "%+d", Math.round(value)).replace('-', '−'))
      + "°";
   public final ModeSetting preset = this.section("Placement")
      .mode("preset", "Placement", "A starting point: the studio fine-tunes it", "Vanilla", "Vanilla", "Low", "Compact", "Wide", "Centred", "Custom");
   public final ModeSetting editing = this.mode("editing", "Editing", "Which hand the sliders move", "Main hand", new String[]{"Main hand", "Off hand"});
   public final BooleanSetting mirror = this.bool("mirror", "Mirror off hand", "Off hand follows, mirrored", true);
   public final HandMovementModule.HandTransform main = new HandMovementModule.HandTransform(this, "main");
   public final HandMovementModule.HandTransform off = new HandMovementModule.HandTransform(this, "off");
   public final ModeSetting swing = this.section("Swing")
      .mode("swing", "Style", "How you hit, chop and mine", "Smooth", "Vanilla", "Smooth", "Chop", "Slash", "Punch");
   public final NumberSetting swingSpeed = this.number(
      "swing_speed", "Speed", "How quick it looks (only to you)", 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final NumberSetting swingAmount = this.number("swing_amount", "Intensity", "How far your hand swings", 1.0, 0.0, 1.5, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting blur = this.section("Swing blur").bool("blur", "Swing blur", "A clean trail as you chop or hit", true);
   public final NumberSetting blurLength = this.number("blur_length", "Length", "How far back the trail reaches", 0.35, 0.1, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting blurStrength = this.number(
      "blur_strength", "Strength", "How clearly the trail shows", 0.6, 0.1, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final BooleanSetting blurRadiance = this.bool("blur_radiance", "Radiance light", "With Radiance, the trail glows too", true);
   public final NumberSetting sway = this.section("Movement")
      .number("sway", "Sway", "Your hand trails as you look around", 1.0, 0.0, 2.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting bobbing = this.number("bobbing", "Bobbing", "As you walk (with View Bobbing on)", 1.0, 0.0, 1.5, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting momentum = this.number(
      "momentum", "Momentum", "Leans as you strafe, dips as you land", 0.5, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final NumberSetting breathing = this.number(
      "breathing", "Breathing", "A slow float while you stand still", 0.4, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final ModeSetting equip = this.section("Items").mode("equip", "Switching", "How a new item comes up", "Smooth", "Vanilla", "Smooth", "Instant");
   public final BooleanSetting cooldownDip = this.bool("cooldown_dip", "Cooldown dip", "Lowered while your attack recharges", true);
   public final BooleanSetting emptyHand = this.bool("empty_hand", "Empty hand", "Show your arm when you hold nothing", true);
   public final KeybindSetting studioKey = this.keybind("studio_key", "Studio key", "Opens the Hand Studio in game");
   private final HandStudio studio = new HandStudio(this);

   public HandMovementModule() {
      super("hand_movement", "Hand Movement", "Place, swing and move your hand your way", "hand", ModuleCategory.PLAYER);
      this.editing.visibleWhen(() -> !this.mirror.enabled());
      this.main.visibleWhen(() -> this.mirror.enabled() || this.editing.is("Main hand"));
      this.off.visibleWhen(() -> !this.mirror.enabled() && this.editing.is("Off hand"));
      this.blurLength.visibleWhen(this.blur::enabled);
      this.blurStrength.visibleWhen(this.blur::enabled);
      this.blurRadiance.visibleWhen(this.blur::enabled);
      this.enabledByDefault();
   }

   @Override
   public StudioPanel studio() {
      return this.studio;
   }

   public void onKey(int key) {
      if (this.studioKey.matches(key)) {
         HandStudio.open(MinecraftClient.getInstance());
      }
   }

   public void choosePreset(String name) {
      PlacementPreset.Preset selected = PlacementPreset.byName(name);
      if (selected != null) {
         this.edited().set(selected.values());
         this.preset.set(name);
      }
   }

   public HandMovementModule.HandTransform offPlacement() {
      return this.mirror.enabled() ? this.main : this.off;
   }

   public HandMovementModule.HandTransform edited() {
      return !this.mirror.enabled() && !this.editing.is("Main hand") ? this.off : this.main;
   }

   public SwingStyle swingStyle() {
      String text = this.swing.get();

      return switch (text) {
         case "Vanilla" -> SwingStyle.VANILLA;
         case "Chop" -> SwingStyle.CHOP;
         case "Slash" -> SwingStyle.SLASH;
         case "Punch" -> SwingStyle.PUNCH;
         default -> SwingStyle.SMOOTH;
      };
   }

   public static final class HandTransform {
      public final NumberSetting x;
      public final NumberSetting y;
      public final NumberSetting z;
      public final NumberSetting pitch;
      public final NumberSetting yaw;
      public final NumberSetting roll;
      public final NumberSetting size;

      HandTransform(HandMovementModule module, String text) {
         this.x = module.number(text + "_x", "Sideways", "Towards the middle, or out", 0.0, -0.6, 0.6, 0.01, HandMovementModule.OFFSET);
         this.y = module.number(text + "_y", "Height", "Up, or down out of the way", 0.0, -0.6, 0.6, 0.01, HandMovementModule.OFFSET);
         this.z = module.number(text + "_z", "Depth", "Closer, or further away", 0.0, -0.6, 0.6, 0.01, HandMovementModule.OFFSET);
         this.pitch = module.number(text + "_pitch", "Tilt", "Tipped forwards or back", 0.0, -90.0, 90.0, 1.0, HandMovementModule.ANGLE);
         this.yaw = module.number(text + "_yaw", "Turn", "Turned in or out", 0.0, -90.0, 90.0, 1.0, HandMovementModule.ANGLE);
         this.roll = module.number(text + "_roll", "Roll", "Rolled around your view", 0.0, -90.0, 90.0, 1.0, HandMovementModule.ANGLE);
         this.size = module.number(text + "_size", "Size", "Smaller or larger", 1.0, 0.4, 1.6, 0.01, NumberSetting.NumberFormat.PERCENT);
      }

      void visibleWhen(BooleanSupplier booleanSupplier) {
         for (NumberSetting setting : this.all()) {
            setting.visibleWhen(booleanSupplier);
         }
      }

      public NumberSetting[] all() {
         return new NumberSetting[]{this.x, this.y, this.z, this.pitch, this.yaw, this.roll, this.size};
      }

      public boolean matches(double[] snapshot) {
         NumberSetting[] settings = this.all();

         for (int index = 0; index < settings.length; index++) {
            if (Math.abs(settings[index].get() - snapshot[index]) > 1.0E-4) {
               return false;
            }
         }

         return true;
      }

      public void set(double[] snapshot) {
         NumberSetting[] settings = this.all();

         for (int index = 0; index < settings.length; index++) {
            settings[index].set(snapshot[index]);
         }
      }

      public void reset() {
         for (NumberSetting setting : this.all()) {
            setting.reset();
         }
      }

      public boolean isDefault() {
         for (NumberSetting setting : this.all()) {
            if (!setting.isDefault()) {
               return false;
            }
         }

         return true;
      }
   }
}
