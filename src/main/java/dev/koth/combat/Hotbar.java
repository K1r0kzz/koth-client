package dev.koth.combat;

import java.util.HashMap;
import java.util.Map;

/**
 * Keeps the combat modules from fighting over the hotbar. The module that changes the held slot owns the hotbar until
 * it goes back to the slot it started from, or {@link #HOLD_TICKS} ticks after it last swapped or acted. While it owns
 * it, another module can only take it over with a higher {@link #priority}; a module that is turned away, or that lost
 * the hotbar to a stronger one, cannot use, place or hit until it gets the hotbar again, so it never acts with the item
 * another module is holding. Swaps from outside the ported modules (your own keys, the engine) are left alone.
 */
public final class Hotbar {
  /** Ticks the owner keeps the hotbar after its last swap or action. */
  private static final int HOLD_TICKS = 4;
  /** A module that lost the hotbar may act again after this long even if it never swaps again. */
  private static final int LOST_TICKS = 20;

  private static final Map<String, Integer> PRIORITY = new HashMap<>();

  static {
    // Staying alive first.
    put(100, "Auto Totem");
    put(90, "Auto Shield", "Instant Shield", "Anti Web", "Wind No Fall");
    // Getting away / catching pearls.
    put(80, "Auto Pearl Catch", "Fast Pearl Catch", "Diagonal Pearl Catch", "Anchor Pearl Catch", "Cart Pearl Catch",
        "Pearl Follow", "Pearl Wind Charge", "Elytra Wind Charge", "Short Wind Charge", "Key Wind Charge", "Wind Pearl Launch");
    // Combos you start yourself.
    put(70, "Mace Pot", "Breach Swap", "Triple Tap", "Spear Mace Double Tap", "Auto Mace", "Auto Re Mace", "Shield Drain",
        "Totem Hit", "Instant Crossbow", "Extended Reach", "Instant Lunge", "Hit Flick");
    // Auras that run on their own (Crystal Aura holds higher priority than Silent Aura, matching Vape V4).
    put(65, "Crystal Aura");
    put(60, "Anchor Placer", "Anchor Exploder", "Auto Anchor", "Double Anchor", "Safe Anchor", "Auto Cart", "AutoCart",
        "Cart Aura", "Xbow Cart", "Auto Safe Cart", "Cobweb Placer", "Auto Drain", "Kill Aura", "Silent Aura", "Wind Charge Aura");
    // Flying helpers give way to everything else.
    put(40, "Auto Elytra", "Elytra Helper");
  }

  private static PortModule owner;
  private static int ownerPriority, home = -1;
  private static long tick, ownerTouched;
  /** Modules turned away this tick. */
  private static final Map<PortModule, Long> refused = new HashMap<>();
  /** Modules that lost the hotbar to a stronger one, and when. */
  private static final Map<PortModule, Long> lost = new HashMap<>();

  private Hotbar() {}

  private static void put(int priority, String... names) {
    for (String name : names) PRIORITY.put(name, priority);
  }

  public static int priority(PortModule module) {
    return module == null ? 0 : PRIORITY.getOrDefault(module.name, 50);
  }

  /** Start of every client tick. */
  static void tick() {
    tick++;
    refused.clear();
    lost.values().removeIf(since -> tick - since > LOST_TICKS);
    if (owner != null && (!owner.active || tick - ownerTouched > HOLD_TICKS)) release();
  }

  static void reset() {
    release();
    refused.clear();
    lost.clear();
  }

  private static void release() {
    owner = null;
    ownerPriority = 0;
    home = -1;
  }

  /**
   * Whether the calling module may switch the held slot to {@code slot} now. Grants (and records) the hotbar when it
   * may; when it may not, the module is blocked from acting for the rest of this tick.
   */
  static boolean claim(int slot, int current) {
    PortModule caller = Port.current();
    if (caller == null) return true;
    if (owner == null || owner == caller || priority(caller) > ownerPriority) {
      if (owner != caller) {
        if (owner != null) lost.put(owner, tick);
        owner = caller;
        ownerPriority = priority(caller);
        home = current;
      }
      lost.remove(caller);
      refused.remove(caller);
      ownerTouched = tick;
      // Back on the slot it started from: done with the hotbar.
      if (slot == home) release();
      return true;
    }
    refused.put(caller, tick);
    return false;
  }

  /** Whether the calling module must not use, place or hit right now (see the class comment). */
  public static boolean blocked() {
    PortModule caller = Port.current();
    if (caller == null) return false;
    if (refused.containsKey(caller) || lost.containsKey(caller)) return true;
    if (caller == owner) ownerTouched = tick;
    return false;
  }

  /** The module holding the hotbar, or null. */
  public static String owner() {
    return owner == null ? null : owner.name;
  }
}
