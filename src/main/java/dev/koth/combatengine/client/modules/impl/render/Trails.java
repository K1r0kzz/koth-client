package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.render.WorldRenderEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.world.WorldGeometry;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.utils.MathRng;
import java.util.ArrayDeque;
import java.util.Objects;

public class Trails extends Module {
   public static Trails instance;
   private static final long SAMPLE_INTERVAL_MILLIS = 25L;
   private static final double MIN_SAMPLE_DISTANCE_SQUARED = 4.0E-4;
   private static final double TELEPORT_DISTANCE_SQUARED = 64.0;
   private ArrayDeque<Trails.Point> trailSamples;
   private long lastTrailSampleTimeMillis;
   private static ColorSetting color;
   private static FloatSetting lifetime;
   private static FloatSetting height;
   private static BooleanSetting gradient;
   private static final String COLOR_SECTION = "Appearance";

   public Trails() {
      super(new ModuleInfo(CatalogText.literal("Trails"), CatalogText.literal("Leaves a fading ribbon wall behind you as you move"), ModuleCategory.RENDER));
   }

   @Override
   public void postInitialize() {
      this.trailSamples = new ArrayDeque<>();
      instance = this;
      color.tooltip("Appearance");
   }

   @Override
   public void onEnable() {
      super.onEnable();
      Objects.requireNonNull(this.trailSamples, "object reference is null").clear();
      this.lastTrailSampleTimeMillis = 0L;
   }

   @Override
   public void onDisable() {
      super.onDisable();
      Objects.requireNonNull(this.trailSamples, "object reference is null").clear();
   }

   @Subscribe
   private void onWorldRender(WorldRenderEvent event) {
      if (!this.isOutsideWorld()) {
         long nowMillis = System.currentTimeMillis();
         long lifetimeMillis = (long)(lifetime.getValue() * 1000.0F);
         float tickDelta = event.getTickProgress();
         double x = MathRng.lerp(client.player.lastX, client.player.getX(), (double)tickDelta);
         double y = MathRng.lerp(client.player.lastY, client.player.getY(), (double)tickDelta);
         double z = MathRng.lerp(client.player.lastZ, client.player.getZ(), (double)tickDelta);

         while (!this.trailSamples.isEmpty() && nowMillis - this.trailSamples.peekLast().timeMillis() > lifetimeMillis) {
            this.trailSamples.removeLast();
         }

         Trails.Point newest = this.trailSamples.peekFirst();
         if (newest != null && TrailMath.squaredDistance(newest.x(), newest.y(), newest.z(), x, y, z) > 64.0) {
            this.trailSamples.clear();
            newest = null;
         }

         if (nowMillis - this.lastTrailSampleTimeMillis >= 25L
            && (newest == null || TrailMath.squaredDistance(newest.x(), newest.y(), newest.z(), x, y, z) > 4.0E-4)) {
            this.trailSamples.addFirst(new Trails.Point(x, y, z, nowMillis));
            this.lastTrailSampleTimeMillis = nowMillis;
         }

         if (!this.trailSamples.isEmpty()) {
            WorldGeometry triangles = event.getRenderContext().getDepthTestedGeometry();
            double ribbonHeight = height.getValue();
            int red = color.getRed();
            int green = color.getGreen();
            int blue = color.getBlue();
            int alpha = color.getAlpha();
            float topAlphaScale = gradient.getValue() ? 0.1F : 1.0F;
            double previousX = x;
            double previousY = y;
            double previousZ = z;
            long previousTime = nowMillis;

            for (Trails.Point point : this.trailSamples) {
               int previousAlpha = fadeAlpha(alpha, nowMillis, previousTime, lifetimeMillis);
               int pointAlpha = fadeAlpha(alpha, nowMillis, point.timeMillis(), lifetimeMillis);
               if (previousAlpha >= 4 || pointAlpha >= 4) {
                  appendRibbonSegment(
                     triangles,
                     ribbonHeight,
                     red,
                     green,
                     blue,
                     topAlphaScale,
                     previousX,
                     previousY,
                     previousZ,
                     previousAlpha,
                     point.x(),
                     point.y(),
                     point.z(),
                     pointAlpha
                  );
               }

               previousX = point.x();
               previousY = point.y();
               previousZ = point.z();
               previousTime = point.timeMillis();
            }
         }
      }
   }

   private static void appendRibbonSegment(
      WorldGeometry triangles,
      double height,
      int red,
      int green,
      int blue,
      float topAlphaScale,
      double x1,
      double y1,
      double z1,
      int alpha1,
      double x2,
      double y2,
      double z2,
      int alpha2
   ) {
      if (!(TrailMath.squaredDistance(x1, y1, z1, x2, y2, z2) < 1.0E-6)) {
         int bottom1 = TrailMath.packArgb(red, green, blue, alpha1);
         int top1 = TrailMath.packArgb(red, green, blue, Math.round(alpha1 * topAlphaScale));
         int bottom2 = TrailMath.packArgb(red, green, blue, alpha2);
         int top2 = TrailMath.packArgb(red, green, blue, Math.round(alpha2 * topAlphaScale));
         triangles.drawTriangle(x1, y1, z1, bottom1, x2, y2, z2, bottom2, x1, y1 + height, z1, top1);
         triangles.drawTriangle(x1, y1 + height, z1, top1, x2, y2, z2, bottom2, x2, y2 + height, z2, top2);
      }
   }

   private static int fadeAlpha(int alpha, long nowMillis, long sampleMillis, long lifetimeMillis) {
      float remaining = 1.0F - (float)(nowMillis - sampleMillis) / (float)lifetimeMillis;
      return Math.round(alpha * MathRng.clamp(remaining, 0.0F, 1.0F));
   }

   public static void appendBootstrapSettings(Trails Module) {
      CatalogSettings.append(Module, color);
      CatalogSettings.append(Module, lifetime);
      CatalogSettings.append(Module, height);
      CatalogSettings.append(Module, gradient);
   }

   public static void assignBootstrapSettings(
      Trails Module, BooleanSetting preparedGradient, FloatSetting preparedHeight, FloatSetting preparedLifetime, ColorSetting preparedColor
   ) {
      gradient = preparedGradient;
      height = preparedHeight;
      lifetime = preparedLifetime;
      color = preparedColor;
   }

   private record Point(double x, double y, double z, long timeMillis) {
   }
}
