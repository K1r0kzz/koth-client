package dev.koth.visuals.render.esp;

import java.util.ArrayList;
import java.util.List;

public final class TracerLines {
   private static final double TRACE_Y = 63.0;
   private static final float GLIDE = 7.0F;
   private static final float FADE_SECONDS = 0.25F;
   private static final double SAME_AREA = 128.0;
   private static final EspStyle LOOK = new EspStyle();
   private static final List<TracerLines.Line> LINES = new ArrayList<>();

   private TracerLines() {
   }

   public static void show(List<TracerLines.Point> points) {
      ArrayList<TracerLines.Point> showPoints = new ArrayList<>(points);

      for (TracerLines.Line line : LINES) {
         line.gone = true;
      }

      while (!showPoints.isEmpty()) {
         TracerLines.Line bestLine = null;
         TracerLines.Point bestPoint = null;
         double bestDistSq = SAME_AREA * SAME_AREA;

         for (TracerLines.Line line : LINES) {
            if (line.gone) {
               for (TracerLines.Point point : showPoints) {
                  double distSq = (point.x - line.x) * (point.x - line.x) + (point.z - line.z) * (point.z - line.z);
                  if (distSq < bestDistSq) {
                     bestDistSq = distSq;
                     bestLine = line;
                     bestPoint = point;
                  }
               }
            }
         }

         if (bestLine == null) {
            break;
         }

         bestLine.gone = false;
         bestLine.to = bestPoint;
         showPoints.remove(bestPoint);
      }

      for (TracerLines.Point to : showPoints) {
         LINES.add(new TracerLines.Line(to));
      }
   }

   public static void clear() {
      LINES.clear();
   }

   static boolean active() {
      return !LINES.isEmpty();
   }

   static void collect(VertexBatch batch, EspFrame frame, int color) {
      float blend = 1.0F - (float)Math.exp(-frame.dt * GLIDE);

      for (TracerLines.Line line : LINES) {
         line.strength = Math.clamp(line.strength + (line.gone ? -frame.dt : frame.dt) / FADE_SECONDS, 0.0F, 1.0F);
         line.x = line.x + (line.to.x - line.x) * blend;
         line.z = line.z + (line.to.z - line.z) * blend;
         if (line.strength > 0.0F) {
            EspGeometry.tracer(batch, frame, LOOK, line.x, TRACE_Y, line.z, color, line.strength);
         }
      }

      LINES.removeIf(line -> line.gone && line.strength <= 0.0F);
   }

   private static final class Line {
      double x;
      double z;
      TracerLines.Point to;
      float strength;
      boolean gone;

      Line(TracerLines.Point to) {
         this.x = to.x;
         this.z = to.z;
         this.to = to;
      }
   }

   public record Point(double x, double z) {
   }
}
