package dev.koth.ui;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

/** Frame-rate independent scrolling with bounded, interruptible deceleration. */
public final class KothScrollMotion {
    private double position;
    private long lastFrame;

    public void reset(int offset, long now) {
        position = offset;
        lastFrame = now;
    }

    public int offset(int target, int maximum, long now, boolean animated) {
        int limit = Math.max(0, maximum);
        target = Math.clamp(target, 0, limit);
        position = Math.clamp(position, 0, limit);
        if (!animated || lastFrame == 0) {
            position = target;
        } else {
            double seconds = Math.clamp((now - lastFrame) / 1_000_000_000.0, 0, .05);
            position += (target - position) * -Math.expm1(-19 * seconds);
            if (Math.abs(target - position) < .25) position = target;
        }
        lastFrame = now;
        return (int)Math.round(position);
    }
}
