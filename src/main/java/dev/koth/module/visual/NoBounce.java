package dev.koth.module.visual;

import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.ItemBobbingEvent;

public class NoBounce extends Module {
    public NoBounce() {
        dev.koth.ui.bridge.Bootstrap.pre(this);
    }

    @Subscribe
    public void onItemBobbing(ItemBobbingEvent event) {
        event.cancel();
    }
}
