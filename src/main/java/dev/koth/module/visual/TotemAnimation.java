package dev.koth.module.visual;

import dev.koth.IntSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.FloatingItemTickEvent;

public class TotemAnimation extends Module {
    public TotemAnimation() {
        dev.koth.ui.bridge.Bootstrap.pre(this);
    }

    private IntSetting speed;

    @Subscribe
    public void onFloatingItemTick(FloatingItemTickEvent event) {
        if (this.speed.getValue() != null) {
            event.setExtraTicks(Math.max(0, this.speed.getValue()));
        }
    }
}
