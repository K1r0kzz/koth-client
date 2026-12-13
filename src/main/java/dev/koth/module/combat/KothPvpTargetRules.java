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

import java.util.*;
import java.util.function.*;

/** Pvp TargetManager's seen set, per-Tick19 identity cache and event predicates. */
public final class KothPvpTargetRules<T> {
    public interface Signals<T> {
        boolean hasCheckListeners(); boolean checkCancelled();
        boolean hasPlayerListeners(); boolean playerCancelled(T player);
    }
    private final Set<T> seen = new HashSet<>();
    private final Map<T, Boolean> cache = new IdentityHashMap<>();
    private final Predicate<T> alive;
    private final Supplier<T> self;
    private final Signals<T> signals;
    public KothPvpTargetRules(Predicate<T> alive, Supplier<T> self, Signals<T> signals) {
        this.alive = Objects.requireNonNull(alive);
        this.self = Objects.requireNonNull(self);
        this.signals = Objects.requireNonNull(signals);
    }
    public void tick19() { cache.clear(); if (!seen.isEmpty()) seen.removeIf(player -> !alive.test(player)); }
    public void worldReset() { seen.clear(); }
    public void seen(T player) { seen.add(player); }
    public boolean valid(T player) {
        if (player == self.get()) return false;
        Boolean previous = cache.get(player);
        if (previous != null) return previous;
        boolean result;
        if (!signals.hasCheckListeners() || !signals.checkCancelled()) result = true;
        else if (signals.hasPlayerListeners() && signals.playerCancelled(player)) result = false;
        else result = seen.contains(player) && alive.test(player);
        cache.put(player, result);
        return result;
    }

    /** Listener hooks for source dependencies that post TickEvent6 and PlayerEvent. */
    public static final class Listeners<T> implements Signals<T> {
        private final List<BooleanSupplier> checks = new ArrayList<>();
        private final List<Predicate<T>> players = new ArrayList<>();
        public AutoCloseable check(BooleanSupplier callback) { checks.add(callback); return () -> checks.remove(callback); }
        public AutoCloseable player(Predicate<T> callback) { players.add(callback); return () -> players.remove(callback); }
        public boolean hasCheckListeners() { return !checks.isEmpty(); }
        public boolean checkCancelled() { boolean cancelled = false; for (var listener : List.copyOf(checks)) cancelled |= listener.getAsBoolean(); return cancelled; }
        public boolean hasPlayerListeners() { return !players.isEmpty(); }
        public boolean playerCancelled(T player) { boolean cancelled = false; for (var listener : List.copyOf(players)) cancelled |= listener.test(player); return cancelled; }
    }
}
