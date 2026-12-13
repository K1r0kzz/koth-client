package dev.koth.donut;

import dev.koth.donut.module.DeepscanChunkFinderModule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;

/**
 * Deepscan's found chunks, drawn with the Sus Chunk Scanner light look in their own colours: the chunk lights up with
 * its grid, pulse and light curtains, and a slim beam with rings, ripples and sparks stands on it. Chunks fade in when
 * found and out when dropped from the route; the first chunk of the route (the next one to visit) is the brightest.
 */
public final class DeepscanChunkRenderer {
  private static final Map<Long, Float> FADE = new HashMap<>();
  private static final SusFlagRenderer.Style STYLE = new SusFlagRenderer.Style();
  private static long last;

  static {
    STYLE.ownsLabels = false;
    STYLE.label = false;
    STYLE.crystals = false;
    STYLE.helix = false;
    STYLE.crown = true;
    STYLE.sunburst = false;
    STYLE.streaks = true;
    STYLE.orbiters = 2;
    STYLE.beamWidth = 0.8F;
  }

  private DeepscanChunkRenderer() {}

  public static void apply(Immediate immediate, MatrixStack matrixStack, Vec3d vec3d, DeepscanChunkFinderModule module) {
    long now = System.nanoTime();
    float dt = last == 0 ? 0.016F : Math.min(0.1F, (now - last) / 1.0E9F);
    last = now;
    List<?> route = module.deepscanWorker.getList();
    Set<Long> wanted = new HashSet<>();
    long first = route.isEmpty() ? Long.MIN_VALUE : ((ChunkPos) route.getFirst()).toLong();
    for (Object entry : route) wanted.add(((ChunkPos) entry).toLong());
    for (long key : wanted) FADE.putIfAbsent(key, 0.0F);
    List<SusFlagRenderer.Flag> flags = new ArrayList<>();
    Iterator<Map.Entry<Long, Float>> iterator = FADE.entrySet().iterator();
    while (iterator.hasNext()) {
      Map.Entry<Long, Float> entry = iterator.next();
      boolean on = wanted.contains(entry.getKey());
      float fade = Math.clamp(entry.getValue() + (on ? dt / 0.35F : -dt / 0.5F), 0.0F, 1.0F);
      if (!on && fade <= 0) {
        iterator.remove();
        continue;
      }
      entry.setValue(fade);
      long key = entry.getKey();
      double x = ChunkPos.getPackedX(key) * 16.0 + 8.0, z = ChunkPos.getPackedZ(key) * 16.0 + 8.0;
      flags.add(new SusFlagRenderer.Flag(x, z, 8.0, key == first ? 1.0F : 0.7F, fade, false));
    }
    STYLE.color = module.colorSetting.rgb();
    STYLE.color2 = module.secondColorSetting.rgb();
    STYLE.beamHeight = module.beamSetting.getValue() ? 45 : 0;
    STYLE.crown = module.beamSetting.getValue();
    STYLE.walls = module.wallsSetting.getValue();
    SusFlagRenderer.render(immediate, matrixStack, vec3d, flags, STYLE);
  }

  /** New world or module off: forget the drawn chunks. */
  public static void reset() {
    FADE.clear();
    last = 0;
  }
}
