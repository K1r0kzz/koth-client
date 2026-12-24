package dev.koth.visuals.module.impl.client;

import dev.koth.visuals.module.ModuleCategory;

import dev.koth.visuals.module.Module;

import dev.koth.visuals.module.setting.BooleanSetting;

import dev.koth.visuals.module.setting.NumberSetting;
public final class SoundSettings extends Module {
   public final BooleanSetting enabled = this.bool("enabled", "Interface sounds", "Soft sounds for every interaction", true);
   public final NumberSetting volume = this.number("volume", "Volume", null, 0.6, 0.0, 1.0, 0.01, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting hover = this.bool("hover", "Hover ticks", "A faint tick when your cursor finds something", true);
   public final BooleanSetting ticks = this.bool("ticks", "Slider & typing ticks", "Tiny detents while dragging and typing", true);
   public final BooleanSetting transitions = this.bool("transitions", "Transitions", "Opening, closing and panel sounds", true);

   public SoundSettings() {
      super("sound", "Sound", "Volume and which sounds you hear", "volume-2", ModuleCategory.CLIENT, false);
      this.volume.visibleWhen(this.enabled::enabled);
      this.hover.visibleWhen(this.enabled::enabled);
      this.ticks.visibleWhen(this.enabled::enabled);
      this.transitions.visibleWhen(this.enabled::enabled);
   }
}
