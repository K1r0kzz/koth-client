package dev.koth.combatengine.client.render.world;

import dev.koth.combatengine.client.particle.ParticleUv;

public abstract class WorldGeometry {
   public abstract void beginFrame();

   public abstract void destroy();

   public abstract void drawBox(double var1, double var3, double var5, double var7, double var9, double var11, int var13);

   public abstract void drawTracer(double var1, double var3, double var5, int var7);

   public abstract void drawLine(double var1, double var3, double var5, double var7, double var9, double var11, int var13);

   public abstract void drawTriangle(
      double var1, double var3, double var5, int var7, double var8, double var10, double var12, int var14, double var15, double var17, double var19, int var21
   );

   public abstract void drawParticle(double var1, double var3, double var5, float var7, int var8, ParticleUv var9, float var10);
}
