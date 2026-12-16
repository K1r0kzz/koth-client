package dev.koth.module.combat;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.util.ArrayDeque;
import java.util.function.LongSupplier;

/**
 * Lifecycle/queue/timer extracted from OpenPvp AutoCrystal and RenderHelper27.
 * Geometry and interaction remain the caller's responsibility, as in the source.
 * This is not registered until the complete Pvp module adapter is ready.
 */
public final class KothPvpCrystalCycle<T> {
    public record Hit<T>(T entity, float yaw, float pitch) {}
    private final ArrayDeque<Hit<T>> deferred = new ArrayDeque<>();
    private final LongSupplier clock;
    private long lastAction;
    private boolean sprintingAtPost;
    private boolean finishing;
    private int finishTicks;

    public KothPvpCrystalCycle(LongSupplier clock) {
        this.clock = clock;
        lastAction = clock.getAsLong();
    }

    public void enable() { finishing = false; finishTicks = 0; }

    public void disable() {
        finishing = false;
        deferred.clear();
        sprintingAtPost = false;
    }

    public void missingWorld() { deferred.clear(); sprintingAtPost = false; }

    /** Returns true when the source would call the base module's toggle. */
    public boolean requestDisable(boolean alwaysBreakLast, boolean eligibleCrosshairEntity) {
        if (!finishing && alwaysBreakLast && eligibleCrosshairEntity) {
            finishing = true;
            finishTicks = 0;
            return false;
        }
        finishing = false;
        return true;
    }

    public boolean finishing() { return finishing; }

    /** Called on PRE only; the source expires after 20 eligible PRE events. */
    public boolean finishExpired(boolean eligibleCrosshairEntity) {
        if (!eligibleCrosshairEntity || ++finishTicks > 20) {
            finishing = false;
            return true;
        }
        return false;
    }

    public void movementPost(boolean sprinting) { sprintingAtPost = sprinting; }

    /** False means attack immediately; true means the source uses its queue. */
    public boolean defer(T entity, float yaw, float pitch) {
        if (!sprintingAtPost) return false;
        if (deferred.size() < 4 && deferred.stream().noneMatch(hit -> hit.entity() == entity))
            deferred.addLast(new Hit<>(entity, yaw, pitch));
        return true;
    }

    /** A blocked controller preserves the queue; at most one hit is removed per tick. */
    public Hit<T> poll(boolean controllerBlocked) { return controllerBlocked ? null : deferred.poll(); }
    public int queued() { return deferred.size(); }

    /**
     * The clock counts client ticks. A delay in ms becomes whole ticks, rounded up (an action can only happen in a tick):
     * 0 = the next action may come in the next tick, 50 = one more tick, 51-100 = two... Comparing milliseconds against
     * ticks that do not arrive exactly every 50 ms added a random extra tick.
     */
    public boolean delayReady(float currentValue, float rolledValue) {
        long elapsed = clock.getAsLong() - lastAction;
        return elapsed >= ticks(currentValue) && elapsed >= ticks(rolledValue);
    }

    private static long ticks(float millis) {
        return millis > 0 && Float.isFinite(millis) ? (long)Math.ceil(millis / 50.0) : 0;
    }

    /** The next action does not wait: it is the first one of a new crystal, not the next one of the last. */
    public void skipDelay() { lastAction = clock.getAsLong() - 1000; }

    public void resetDelay() { lastAction = clock.getAsLong(); }
}
