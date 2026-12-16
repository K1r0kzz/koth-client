package dev.koth.combatengine.client.render.player;

import dev.koth.combatengine.client.event.render.WorldRenderEvent;
import dev.koth.combatengine.client.render.math.RenderMath;
import dev.koth.combatengine.client.render.world.DepthTestedWorldGeometry;
import dev.koth.combatengine.client.render.world.WorldGeometry;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import java.util.ArrayDeque;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;

public class TargetMotionTrail {
   private static final MinecraftClient CLIENT = MinecraftClient.getInstance();
   private static final double FULL_CIRCLE = Math.PI * 2;
   private static final double HEIGHT_PERIOD_SECONDS = 1.7;
   private static final double HEIGHT_FRACTION = 0.9;
   private static final long HISTORY_LIFETIME_MILLIS = 420L;
   private static final long SAMPLE_INTERVAL_MILLIS = 20L;
   private static final double BAND_HALF_HEIGHT = 0.025;
   private static final double UPPER_GLOW_HEIGHT = 0.11;
   private static final double LOWER_GLOW_HEIGHT = 0.55;
   private static ColorSetting sharedColor;
   private final int segments;
   private final float angularSpeedDegrees;
   private final ArrayDeque<TrailSample> samples = new ArrayDeque<>();
   private LivingEntity selectedTarget;
   private long targetAcquiredMillis;
   private long lastSampleMillis;

   public TargetMotionTrail(ColorSetting color, int segments, float angularSpeedDegrees) {
      sharedColor = color;
      this.segments = segments;
      this.angularSpeedDegrees = angularSpeedDegrees;
   }

   public void clearHistory() {
      this.selectedTarget = null;
      this.samples.clear();
   }

   public void render(WorldRenderEvent event) {
      if (CLIENT.player != null && CLIENT.world != null) {
         LivingEntity target = TargetSelection.recentlyAttacked(400);
         if (target == null) {
            this.clearHistory();
         } else {
            long now = System.currentTimeMillis();
            if (target != this.selectedTarget) {
               this.selectedTarget = target;
               this.samples.clear();
               this.targetAcquiredMillis = now;
               this.lastSampleMillis = 0L;
            }

            float tickProgress = event.getTickProgress();
            double previousX = target.lastX;
            double currentX = target.getX();
            double x = previousX + (currentX - previousX) * tickProgress;
            double previousY = target.lastY;
            double currentY = target.getY();
            double y = previousY + (currentY - previousY) * tickProgress;
            double previousZ = target.lastZ;
            double currentZ = target.getZ();
            double z = previousZ + (currentZ - previousZ) * tickProgress;
            double radius = target.getWidth() * 0.85 / Math.cos(Math.PI / this.segments);
            double targetHeight = target.getHeight();
            double elapsedSeconds = (now - this.targetAcquiredMillis) / 1000.0;
            double heightPhase = (1.0 - Math.cos(elapsedSeconds / 1.7 * (Math.PI * 2))) * 0.5;
            double height = heightPhase * targetHeight * 0.9;
            double angle = Math.toRadians(elapsedSeconds * this.angularSpeedDegrees);
            if (now - this.lastSampleMillis >= 20L) {
               this.samples.addFirst(new TrailSample(height, angle, now));
               this.lastSampleMillis = now;
            }

            while (!this.samples.isEmpty() && now - this.samples.peekLast().createdMillis() > 420L) {
               this.samples.removeLast();
            }

            DepthTestedWorldGeometry geometry = event.getRenderContext().getDepthTestedGeometry();
            int red = sharedColor.getRed();
            int green = sharedColor.getGreen();
            int blue = sharedColor.getBlue();
            int alpha = sharedColor.getAlpha();
            double previousHeight = height;
            double previousAngle = angle;
            long previousMillis = now;

            for (TrailSample sample : this.samples) {
               int previousAlpha = RenderMath.trailAlpha(alpha, now, previousMillis);
               int sampleAlpha = RenderMath.trailAlpha(alpha, now, sample.createdMillis());
               if (previousAlpha >= 4 || sampleAlpha >= 4) {
                  this.drawRibbon(
                     geometry,
                     x,
                     y,
                     z,
                     radius,
                     previousHeight,
                     previousAngle,
                     RenderMath.packArgb(red, green, blue, previousAlpha),
                     sample.heightOffset(),
                     sample.angleRadians(),
                     RenderMath.packArgb(red, green, blue, sampleAlpha)
                  );
               }

               previousHeight = sample.heightOffset();
               previousAngle = sample.angleRadians();
               previousMillis = sample.createdMillis();
            }

            int coreColor = RenderMath.packArgb(red, green, blue, Math.round(alpha * 0.9F));
            int upperColor = RenderMath.packArgb(red, green, blue, Math.round(alpha * 0.4F));
            int lowerColor = RenderMath.packArgb(red, green, blue, Math.round(alpha * 0.25F));
            int transparentColor = RenderMath.packArgb(red, green, blue, 0);
            double lowerHeight = Math.max(0.0, height - 0.55);
            this.drawRibbon(geometry, x, y, z, radius, height - 0.025, angle, lowerColor, lowerHeight, angle, transparentColor);
            this.drawRibbon(geometry, x, y, z, radius, height + 0.025 + 0.11, angle, transparentColor, height + 0.025, angle, upperColor);
            this.drawRibbon(geometry, x, y, z, radius, height + 0.025, angle, coreColor, height - 0.025, angle, coreColor);
         }
      }
   }

   private void drawRibbon(
      WorldGeometry geometry,
      double x,
      double y,
      double z,
      double radius,
      double firstHeight,
      double firstAngle,
      int firstColor,
      double secondHeight,
      double secondAngle,
      int secondColor
   ) {
      if (!(Math.abs(firstHeight - secondHeight) < 1.0E-4) || !(Math.abs(firstAngle - secondAngle) < 1.0E-4)) {
         double firstY = y + firstHeight;
         double secondY = y + secondHeight;

         for (int segment = 0; segment < this.segments; segment++) {
            double firstStartAngle = firstAngle + (Math.PI * 2) * segment / this.segments;
            double firstEndAngle = firstAngle + (Math.PI * 2) * (segment + 1) / this.segments;
            double secondStartAngle = secondAngle + (Math.PI * 2) * segment / this.segments;
            double secondEndAngle = secondAngle + (Math.PI * 2) * (segment + 1) / this.segments;
            double firstStartX = x + Math.cos(firstStartAngle) * radius;
            double firstStartZ = z + Math.sin(firstStartAngle) * radius;
            double firstEndX = x + Math.cos(firstEndAngle) * radius;
            double firstEndZ = z + Math.sin(firstEndAngle) * radius;
            double secondStartX = x + Math.cos(secondStartAngle) * radius;
            double secondStartZ = z + Math.sin(secondStartAngle) * radius;
            double secondEndX = x + Math.cos(secondEndAngle) * radius;
            double secondEndZ = z + Math.sin(secondEndAngle) * radius;
            geometry.drawTriangle(
               firstStartX, firstY, firstStartZ, firstColor, secondStartX, secondY, secondStartZ, secondColor, firstEndX, firstY, firstEndZ, firstColor
            );
            geometry.drawTriangle(
               firstEndX, firstY, firstEndZ, firstColor, secondStartX, secondY, secondStartZ, secondColor, secondEndX, secondY, secondEndZ, secondColor
            );
         }
      }
   }
}
