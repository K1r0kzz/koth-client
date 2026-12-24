package dev.koth.visuals.module.impl.cosmetics;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.KeybindSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.module.setting.Setting;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.koth.visuals.module.impl.cosmetics.knives.KnifeKind;
import dev.koth.visuals.module.impl.cosmetics.knives.KnifeRegistry;
public final class KnivesModule extends Module {
   public final ModeSetting knife = this.mode(
      "knife",
      "Knife",
      "The knife your swords become",
      KnifeRegistry.KINDS.getFirst().name(),
      KnifeRegistry.KINDS.stream().map(KnifeKind::name).toArray(String[]::new)
   );
   private final Map<String, ModeSetting> camos = new HashMap<>();
   public final KeybindSetting inspectKey = this.add(
      new KeybindSetting("inspect_key", "Inspect key", "Inspect your knife; press again to line up the next", 73)
   );
   public final BooleanSetting idleTricks = this.section("Tricks").bool("idle_tricks", "Idle tricks", "Plays with your knife while you stand still", true);
   public final NumberSetting interval = this.number(
      "interval", "Trick interval", "Seconds of standing still between tricks", 8.0, 3.0, 30.0, 1.0, value -> Math.round(value) + " s"
   );
   public final BooleanSetting autoInspect = this.bool("auto_inspect", "Auto inspect", "Now and then you look your knife over by yourself", true);
   public final BooleanSetting walkTricks = this.bool("walk_tricks", "Walking tricks", "Plays with your knife as you walk: tosses, spins, a look at it", true);
   public final NumberSetting walkInterval = this.number(
      "walk_interval", "Walk interval", "Seconds of walking between tricks", 3.0, 1.0, 20.0, 1.0, value -> Math.round(value) + " s"
   );
   public final BooleanSetting rare = this.bool("rare", "Rare animations", "Now and then a rare draw or inspect instead of the usual one", true);
   public final NumberSetting speed = this.number("speed", "Animation speed", "Tempo of every trick", 1.0, 0.65, 1.5, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final BooleanSetting draw = this.bool("draw", "Draw animation", "A flourish when a sword comes into your hand", true);
   public final NumberSetting walkSway = this.number(
      "walk_sway", "Walk sway", "How far your knife sways as you walk and run", 1.0, 0.0, 2.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final BooleanSetting slashes = this.bool("slashes", "Knife attacks", "Your attacks cut, hook and stab with the knife", true);
   public final BooleanSetting sounds = this.section("Sound").bool("sounds", "Trick sounds", "Clean steel sounds for every flip, spin and catch", true);
   public final ModeSetting attackSounds = this.mode(
      "attack_sounds", "Attack sounds", "A swish on every attack, a cut when it hits", "Knife", new String[]{"Knife", "Knife and sword", "Sword"}
   );
   public final NumberSetting volume = this.number("volume", "Volume", "Of the knife's sounds", 0.7, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting offhand = this.section("Placement").bool("offhand", "Off-hand knives", "Swords in your other hand become knives too", true);
   public final NumberSetting size = this.number("size", "Knife size", "How large the knife is drawn", 1.0, 0.7, 1.3, 0.05, NumberSetting.NumberFormat.PERCENT);

   public KnivesModule() {
      super("knives", "Knives", "Your swords as a butterfly knife and more: tricks and camos", "sword", ModuleCategory.COSMETICS);
      this.interval.visibleWhen(this.idleTricks::enabled);
      this.autoInspect.visibleWhen(this.idleTricks::enabled);
      this.walkInterval.visibleWhen(this.walkTricks::enabled);
      this.volume.visibleWhen(() -> this.sounds.enabled() || !this.attackSounds.is("Sword"));

      for (KnifeKind knifeKind : KnifeRegistry.KINDS) {
         List camos = knifeKind.camos();
         ModeSetting modeSetting = this.add(new ModeSetting("camo_" + knifeKind.id(), knifeKind.name() + " camo", "Remembered for this knife", (String)camos.getFirst(), camos));
         this.camos.put(knifeKind.id(), modeSetting);
      }
   }

   public ModeSetting camoSetting(KnifeKind selectedKind) {
      return this.camos.get(selectedKind.id());
   }

   public boolean pickerSetting(Setting<?> setting) {
      return setting == this.knife || this.camos.containsValue(setting);
   }

   @Override
   protected void onDisable() {
      ClientBridge.swingControllerReset();
   }
}
