package dev.koth.event;

import dev.koth.client.KothVisuals;
import dev.koth.type.EventPhase;

public class Event {
    private final EventPhase phase;
    private boolean cancelled = false;

    public Event(EventPhase eventPhase) {
        this.phase = eventPhase;
    }

    public Event() {
        this(EventPhase.NONE);
    }

    public boolean isCancelled() {
        return this.cancelled;
    }

    public EventPhase getPhase() {
        return this.phase;
    }

    public void cancel() {
        this.cancelled = true;
    }

    public boolean post() {
        return KothVisuals.eventBus == null ? false : KothVisuals.eventBus.post(this);
    }
}
