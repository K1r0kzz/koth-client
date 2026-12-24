package dev.koth.visuals.render.afterglow;

import net.minecraft.util.math.MathHelper;

final class DissolveMath {
   static final float FIELD_NOISE = 0.3F;
   static final float TEXEL_JITTER = 0.12F;
   private static final float NOISE_SCALE = 3.1F;

   private DissolveMath() {
   }

   static int hash(int x, int y, int z, int seed) {
      int hash = x * -1918454973 + y * -669632447 + z * -887442657 + seed * -1640531527;
      hash ^= hash >>> 16;
      hash *= 2146121005;
      hash ^= hash >>> 15;
      hash *= -2073254261;
      return hash ^ hash >>> 16;
   }

   static float random(int x, int y, int z, int seed) {
      return (hash(x, y, z, seed) >>> 8) / 1.6777215E7F;
   }

   static float noise(float x, float y, float z, int seed) {
      int cellX = MathHelper.floor(x);
      int cellY = MathHelper.floor(y);
      int cellZ = MathHelper.floor(z);
      float fracX = x - cellX;
      float fracY = y - cellY;
      float fracZ = z - cellZ;
      float progress = fracX * fracX * (3.0F - 2.0F * fracX);
      float noiseDelta = fracY * fracY * (3.0F - 2.0F * fracY);
      float noise = fracZ * fracZ * (3.0F - 2.0F * fracZ);
      float start = MathHelper.lerp(progress, random(cellX, cellY, cellZ, seed), random(cellX + 1, cellY, cellZ, seed));
      float end = MathHelper.lerp(progress, random(cellX, cellY + 1, cellZ, seed), random(cellX + 1, cellY + 1, cellZ, seed));
      float random = MathHelper.lerp(progress, random(cellX, cellY, cellZ + 1, seed), random(cellX + 1, cellY, cellZ + 1, seed));
      float noiseRandom = MathHelper.lerp(progress, random(cellX, cellY + 1, cellZ + 1, seed), random(cellX + 1, cellY + 1, cellZ + 1, seed));
      return MathHelper.lerp(noise, MathHelper.lerp(noiseDelta, start, end), MathHelper.lerp(noiseDelta, random, noiseRandom));
   }

   static float field(float x, float y, float z, float bottom, float height, int seed) {
      float fieldBottom = Math.clamp((y - bottom) / Math.max(height, 0.1F), 0.0F, 1.0F);
      float noise = noise(x * 3.1F, y * 3.1F, z * 3.1F, seed);
      return Math.clamp((1.0F - fieldBottom) * 0.7F + noise * 0.3F, 0.0F, 1.0F);
   }

   static void toBody(float vertexX, float vertexY, float vertexZ, float amount, float flip, float[] body) {
      float cos = (float)Math.cos(amount);
      float sin = (float)Math.sin(amount);
      float deltaVertexX = vertexX * cos - vertexZ * sin;
      float endVertexX = vertexX * sin + vertexZ * cos;
      float toBodyCos = (float)Math.cos(flip);
      float toBodySin = (float)Math.sin(flip);
      body[0] = deltaVertexX * toBodyCos + vertexY * toBodySin;
      body[1] = -deltaVertexX * toBodySin + vertexY * toBodyCos;
      body[2] = endVertexX;
   }
}
