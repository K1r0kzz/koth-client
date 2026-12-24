package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.module.setting.Setting;
import dev.koth.visuals.client.sound.UiSound;

public final class CustomCrosshair extends Module {
   public final ModeSetting style = this.mode(
      "style", "Style", "Six signatures. One perfect centre.", "Vesper", new String[]{"Vesper", "Cross", "Halo", "Diamond", "Brackets", "Dot"}
   );
   public final ModeSetting palette;
   public final ModeSetting animation;
   public final ModeSetting cooldown;
   public final ModeSetting sound;
   public final NumberSetting size = this.number("size", "Size", "Independent of HUD and GUI scale", 1.0, 0.6, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final NumberSetting thickness = this.number(
      "thickness", "Thickness", "Bold strokes with a precise centre", 2.4, 1.0, 5.0, 0.2, NumberSetting.NumberFormat.unit(" px")
   );
   public final NumberSetting gap;
   public final NumberSetting length;
   public final NumberSetting outline;
   public final NumberSetting glow;
   public final NumberSetting opacity;
   public final NumberSetting speed;
   public final NumberSetting breathing;
   public final NumberSetting spread;
   public final NumberSetting kick;
   public final NumberSetting volume;
   public final BooleanSetting advanced;
   public final BooleanSetting dot;
   public final BooleanSetting targetTint;
   public final BooleanSetting hitMarker;
   public final BooleanSetting thirdPerson;
   public final BooleanSetting hideUsing;
   public final ColorSetting primary;
   public final ColorSetting secondary;
   public final ColorSetting targetColor;

   public CustomCrosshair() {
      super("custom_crosshair", "Custom Crosshair", "Your aim, in KOTH colours. Make it yours.", "crosshair", ModuleCategory.RENDER);
      this.palette = this.mode("palette", "Palette", "Colours from the KOTH night sky", "KOTH", new String[]{"KOTH", "Frost", "Rose", "Custom"});
      this.animation = this.mode("animation", "Idle animation", "The centre always stays still", "Breathe", new String[]{"Off", "Breathe", "Orbit"});
      this.advanced = this.bool("advanced", "Advanced settings", "Shape, light and reactions", false);
      this.section("Shape & light");
      this.gap = this.number("gap", "Centre gap", "Clear space around your aim", 3.5, 1.0, 10.0, 0.5, NumberSetting.NumberFormat.unit(" px"));
      this.length = this.number("length", "Arm length", "Also changes the radius of closed shapes", 4.5, 2.0, 12.0, 0.5, NumberSetting.NumberFormat.unit(" px"));
      this.dot = this.bool("dot", "Centre dot", "A fixed, bright aiming point", true);
      this.outline = this.number("outline", "Outline", "Dark edge for bright backgrounds", 1.0, 0.0, 3.0, 0.25, NumberSetting.NumberFormat.unit(" px"));
      this.glow = this.number("glow", "Glow", "A soft violet halo around the strokes", 0.25, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
      this.opacity = this.number("opacity", "Opacity", "Keep the crosshair clearly visible", 1.0, 0.25, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
      this.primary = this.color("primary", "Primary colour", "Inner stroke", -1782273, false).followsAccent();
      this.secondary = this.color("secondary", "Secondary colour", "Outer stroke and orbit", -3243009, false).followsAccent();
      this.section("Motion & feedback");
      this.speed = this.number("speed", "Animation speed", "Zero freezes the decorative animation", 1.0, 0.0, 3.0, 0.1, NumberSetting.NumberFormat.MULTIPLIER);
      this.breathing = this.number("breathing", "Breathing amount", "Gentle movement of the outer strokes", 0.3, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
      this.spread = this.number("spread", "Movement spread", "Visual response to walking; not weapon accuracy", 0.0, 0.0, 6.0, 0.5, NumberSetting.NumberFormat.unit(" px"));
      this.kick = this.number("kick", "Attack pulse", "Outer strokes open as you swing", 1.5, 0.0, 6.0, 0.5, NumberSetting.NumberFormat.unit(" px"));
      this.targetTint = this.bool("target_tint", "Target highlight", "Tint when aiming at a visible living entity", true);
      this.targetColor = this.color("target_color", "Target colour", "Soft rose when a target is in your sights", -21809, false);
      this.hitMarker = this.bool("hit_marker", "Hit confirmation", "A brief sparkle on server-confirmed damage you deal", true);
      this.cooldown = this.mode(
         "cooldown", "Attack indicator", "Auto follows Minecraft's crosshair indicator option", "Auto", new String[]{"Auto", "Ring", "Bar", "Off"}
      );
      this.sound = this.mode("sound", "Hit sound", "Only for confirmed hits; respects Client > Sound", "Off", new String[]{"Off", "Soft", "Chime"});
      this.volume = this.number("volume", "Hit volume", "Keep combat feedback subtle", 0.45, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
      this.section("Visibility");
      this.thirdPerson = this.bool("third_person", "Third person", "Also show the reticle in third person", false);
      this.hideUsing = this.bool("hide_using", "Hide while using items", "Fade while eating, blocking or drawing a bow", false);
      boolean shouldVisibleWhen = false;

      for (Setting setting : this.settings()) {
         if (shouldVisibleWhen) {
            setting.visibleWhen(this.advanced::enabled);
         }

         if (setting == this.advanced) {
            shouldVisibleWhen = true;
         }
      }

      this.primary.visibleWhen(() -> this.advanced.enabled() && this.palette.is("Custom"));
      this.secondary.visibleWhen(() -> this.advanced.enabled() && this.palette.is("Custom"));
      this.targetColor.visibleWhen(() -> this.advanced.enabled() && this.targetTint.enabled());
      this.volume.visibleWhen(() -> this.advanced.enabled() && !this.sound.is("Off"));
      this.speed.visibleWhen(() -> this.advanced.enabled() && !this.animation.is("Off"));
      this.breathing.visibleWhen(() -> this.advanced.enabled() && this.animation.is("Breathe"));
   }

   public void applyPreset(int presetIndex) {
      boolean enabled = this.advanced.enabled();
      this.settings().forEach(setting -> setting.reset());
      this.advanced.set(enabled);
      if (presetIndex == 0) {
         this.style.set("Cross");
         this.animation.set("Off");
         this.size.set(0.85);
         this.glow.set(0.0);
         this.kick.set(0.0);
         this.targetTint.set(false);
      } else if (presetIndex == 2) {
         this.style.set("Halo");
         this.animation.set("Orbit");
         this.glow.set(0.55);
         this.spread.set(2.0);
         this.kick.set(3.0);
         this.sound.set("Chime");
      }
   }

   public int primaryColor() {
      String text = this.palette.get();

      return switch (text) {
         case "Frost" -> -1967361;
         case "Rose" -> -9747;
         case "Custom" -> this.primary.get();
         default -> ClientBridge.themeTint(-1782273);
      };
   }

   public int secondaryColor() {
      String text = this.palette.get();

      return switch (text) {
         case "Frost" -> -7946241;
         case "Rose" -> -32568;
         case "Custom" -> this.secondary.get();
         default -> ClientBridge.themeTint(-3243009);
      };
   }

   public void playHitSound() {
      if (!this.sound.is("Off")) {
         ClientBridge.uiSoundsPlayWith(this.sound.is("Chime") ? UiSound.ORBIT_TICK : UiSound.CLICK, this.sound.is("Chime") ? 1.45F : 1.15F, this.volume.floatValue());
      }
   }

   @Override
   protected void onEnable() {
      ClientBridge.crosshairReset();
   }

   @Override
   protected void onDisable() {
      ClientBridge.crosshairReset();
   }
}
