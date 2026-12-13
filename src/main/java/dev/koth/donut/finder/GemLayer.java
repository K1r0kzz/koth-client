package dev.koth.donut.finder;

import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

/**
 * Found blocks with their fade: each one fades and grows in when found and fades out when it is gone, so the view
 * never pops. {@link #update} once per frame with what is found now, then draw each {@link Shown}.
 */
public final class GemLayer {
  public static final class Shown {
    public final long key;
    public final int x, y, z;
    public final float seed;
    public float fade, age;
    boolean on;

    Shown(long key) {
      this.key = key;
      this.x = BlockPos.unpackLongX(key);
      this.y = BlockPos.unpackLongY(key);
      this.z = BlockPos.unpackLongZ(key);
      this.seed = FinderRenderer.seed(key);
    }
  }

  private final Map<Long, Shown> shown = new LinkedHashMap<>();
  private final int max;

  public GemLayer(int max) {
    this.max = max;
  }

  public void reset() {
    shown.clear();
  }

  public Collection<Shown> all() {
    return shown.values();
  }

  /** Found now: packed block positions (BlockPos.asLong). */
  public void update(Collection<Long> found) {
    float dt = FinderRenderer.delta();
    Set<Long> wanted = found instanceof Set<Long> set ? set : new HashSet<>(found);
    for (long key : wanted) {
      if (shown.size() >= max && !shown.containsKey(key)) break;
      shown.computeIfAbsent(key, Shown::new);
    }
    Iterator<Shown> iterator = shown.values().iterator();
    while (iterator.hasNext()) {
      Shown s = iterator.next();
      s.on = wanted.contains(s.key);
      s.fade = MathHelper.clamp(s.fade + (s.on ? dt / 0.4F : -dt / 0.6F), 0, 1);
      s.age += dt;
      if (!s.on && s.fade <= 0) iterator.remove();
    }
  }
}
