package dev.koth.addon.fx.module;

import java.util.concurrent.atomic.AtomicLong;

/** Bumped whenever a ported module or setting changes; renderers use it to refresh cached looks. */
public final class ModuleRevision {
   private static final AtomicLong VALUE = new AtomicLong();
   public static final Runnable CHANGED = ModuleRevision::changed;
   private ModuleRevision() {}
   public static long current() { return VALUE.get(); }
   public static void changed() { VALUE.incrementAndGet(); }
}
