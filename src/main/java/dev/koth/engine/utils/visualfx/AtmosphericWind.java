package dev.koth.engine.utils.visualfx;

import net.minecraft.client.MinecraftClient;

public final class AtmosphericWind {
   private static AtmosphericWind.Source source;

   public static void setSource(AtmosphericWind.Source controller) {
      source = controller;
   }

   public static AtmosphericWind.Flow sample(double seconds) {
      return source != null ? source.sample(seconds) : fallback(seconds);
   }

   public static AtmosphericWind.Flow fallback(double seconds) {
      MinecraftClient c = MinecraftClient.getInstance();
      double rain = c.world == null ? 0.0 : c.world.getRainGradient(1.0F);
      double strength = (0.12 + rain * 0.23) * (1.0 + 0.2 * Math.sin(seconds * 0.31));
      double angle = 0.55 + Math.sin(seconds * 0.06) * 0.22;
      return new AtmosphericWind.Flow(Math.cos(angle) * strength, Math.sin(angle) * strength);
   }

   private AtmosphericWind() {
   }

   public record Flow(double x, double z) {
      public Flow(double x, double z) {
         if (!Double.isFinite(x) || !Double.isFinite(z)) {
            x = 0.0;
            z = 0.0;
         }

         x = Math.clamp(x, -3.0, 3.0);
         z = Math.clamp(z, -3.0, 3.0);
         this.x = x;
         this.z = z;
      }
   }

   @FunctionalInterface
   public interface Source {
      AtmosphericWind.Flow sample(double var1);
   }
}
