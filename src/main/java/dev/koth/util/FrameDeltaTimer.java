package dev.koth.util;

import dev.koth.Subscribe;
import dev.koth.client.KothVisuals;
import dev.koth.event.FrameEvent;

public class FrameDeltaTimer {
    private long lastFrameTime;
    private long frameTimeMs;

    public FrameDeltaTimer() {
        super();
        this.lastFrameTime = 0L;
        this.frameTimeMs = 0L;
        KothVisuals.eventBus.register(this);
    }

    @Subscribe
    public void onFrame(FrameEvent event) {
        this.frameTimeMs = System.currentTimeMillis() - this.lastFrameTime;
        this.lastFrameTime = System.currentTimeMillis();
        if ((float)this.frameTimeMs > 30.0F) {
            this.frameTimeMs = 0L;
        }
    }

    public float getAnimationDelta() {
        return (float)this.frameTimeMs * 0.005F;
    }
}
