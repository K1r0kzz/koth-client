package dev.koth.visuals.render.esp;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.setting.NumberSetting;

public interface EspSettings {
   NumberSetting glow();

   NumberSetting fill();

   ModeSetting walls();

   BooleanSetting tracers();
}
