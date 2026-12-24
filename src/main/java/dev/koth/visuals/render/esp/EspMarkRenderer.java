package dev.koth.visuals.render.esp;

import dev.koth.visuals.render.ColorUtil;
import java.util.Arrays;
import java.util.List;

final class EspMarkRenderer {
   static final int MAX_BOXES = 4096;
   private static long[] order = new long[256];

   private EspMarkRenderer() {
   }

   static void marks(VertexBatch batch, EspFrame frame, EspStyle style, List<EspMark> espMarks, float range) {
      int espMarksCount = espMarks.size();
      if (order.length < espMarksCount) {
         order = new long[Math.max(espMarksCount, order.length * 2)];
      }

      for (int i = 0; i < espMarksCount; i++) {
         order[i] = (long)Float.floatToRawIntBits((float)Math.max(0.0, (espMarks.get(i)).distance)) << 32 | i;
      }

      Arrays.sort(order, 0, espMarksCount);
      int count = 0;

      for (int j = 0; j < espMarksCount; j++) {
         EspMark espMark = espMarks.get((int)order[j]);
         float strength = espMark.strength * (1.0F - EspGeometry.smoothstep(range * 0.85F, range, (float)espMark.distance));
         if (!(strength <= 0.001F)) {
            int withAlpha = ColorUtil.withAlpha(espMark.color, strength);
            if (count < 4096 && frame.inView(espMark.minX, espMark.minY, espMark.minZ, espMark.maxX, espMark.maxY, espMark.maxZ, espMark.distance)) {
               EspGeometry.filled(batch, frame, style, espMark.minX, espMark.minY, espMark.minZ, espMark.maxX, espMark.maxY, espMark.maxZ, withAlpha, espMark.flash);
               count++;
            }

            if (style.tracers) {
               EspGeometry.tracer(batch, frame, style, espMark.tx, espMark.ty, espMark.tz, withAlpha, 1.0F);
            }
         }
      }
   }
}
