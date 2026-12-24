package dev.koth.visuals.packages.client.fire;

import com.mojang.blaze3d.buffers.Std140Builder;
import java.util.SplittableRandom;

final class EmberParticles {
   private static final int MAX = 96;
   private final float[] x = new float[96];
   private final float[] y = new float[96];
   private final float[] vx = new float[96];
   private final float[] vy = new float[96];
   private final float[] age = new float[96];
   private final float[] life = new float[96];
   private final float[] size = new float[96];
   private final float[] depth = new float[96];
   private final float[] seed = new float[96];
   private final float[] heat = new float[96];
   private final float[] cooling = new float[96];
   private final float[] sx = new float[96];
   private final float[] sy = new float[96];
   private final SplittableRandom random = new SplittableRandom();
   private int count;
   private float debt;
   private float clock;

   int count() {
      return this.count;
   }

   void clear() {
      this.count = 0;
      this.debt = 0.0F;
   }

   void update(float deltaTime, float spawnRate, float width, float height, float windX, float windY, float driftX, float driftY) {
      this.clock += deltaTime;
      this.debt += spawnRate * deltaTime;

      while (this.debt >= 1.0F) {
         this.debt--;
         this.spawn(width, height, 1.0F);
      }

      for (int i = 0; i < this.count; i++) {
         this.age[i] = this.age[i] + deltaTime;
         float particleDepth = this.depth[i];
         this.vy[i] = this.vy[i] + 0.035F * deltaTime;
         float sway = (float)Math.sin(this.age[i] * (1.7F + 2.2F * this.seed[i]) + this.seed[i] * 40.0F) * 0.055F;
         this.vx[i] = this.vx[i] + (sway - this.vx[i]) * (1.0F - (float)Math.exp(-deltaTime * 1.8F));
         float velocityX = this.vx[i] + windX * particleDepth;
         float velocityY = this.vy[i] + windY * particleDepth;
         this.x[i] = this.x[i] + (velocityX * deltaTime + driftX * particleDepth);
         this.y[i] = this.y[i] + (velocityY * deltaTime + driftY * particleDepth);
         float step = Math.max(deltaTime, 0.004166667F);
         this.sx[i] = velocityX + driftX * particleDepth / step;
         this.sy[i] = velocityY + driftY * particleDepth / step;
         this.heat[i] = Math.max(0.0F, this.heat[i] - deltaTime * this.cooling[i]);
      }

      for (int index = this.count - 1; index >= 0; index--) {
         if (this.age[index] >= this.life[index] || this.y[index] > 1.15F || this.y[index] < -0.1F || this.x[index] < -0.08F || this.x[index] > width + 0.08F) {
            this.remove(index);
         }
      }
   }

   void burst(int floatValue, float width, float height, float energy) {
      for (int i = 0; i < floatValue; i++) {
         this.spawn(width, height, 1.0F + energy * (0.6F + this.random.nextFloat() * 0.9F));
      }
   }

   void quench() {
      for (int i = 0; i < this.count; i++) {
         this.life[i] = Math.min(this.life[i], this.age[i] + 0.25F + 0.35F * this.seed[i]);
         this.heat[i] = this.heat[i] * 0.25F;
         this.vy[i] = this.vy[i] * 0.6F;
      }
   }

   private void spawn(float width, float height, float speed) {
      if (this.count < 96) {
         int index = this.count++;
         SplittableRandom random = this.random;
         float depthFactor = 0.35F + 0.65F * random.nextFloat();
         this.depth[index] = depthFactor;
         this.x[index] = random.nextFloat() * width;
         this.y[index] = random.nextFloat() * Math.max(height, 0.03F) * 0.55F;
         this.vx[index] = (random.nextFloat() - 0.5F) * 0.05F;
         this.vy[index] = (0.09F + 0.15F * random.nextFloat()) * (0.6F + 0.4F * depthFactor) * speed;
         this.age[index] = 0.0F;
         this.life[index] = 1.2F + 1.5F * random.nextFloat();
         this.size[index] = (1.3F + 2.1F * random.nextFloat()) * (0.55F + 0.45F * depthFactor);
         this.seed[index] = random.nextFloat();
         this.heat[index] = 0.55F + 0.45F * random.nextFloat();
         this.cooling[index] = 0.25F + 0.3F * random.nextFloat();
         this.sx[index] = this.vx[index];
         this.sy[index] = this.vy[index];
      }
   }

   private void remove(int index) {
      int last = --this.count;
      this.x[index] = this.x[last];
      this.y[index] = this.y[last];
      this.vx[index] = this.vx[last];
      this.vy[index] = this.vy[last];
      this.age[index] = this.age[last];
      this.life[index] = this.life[last];
      this.size[index] = this.size[last];
      this.depth[index] = this.depth[last];
      this.seed[index] = this.seed[last];
      this.heat[index] = this.heat[last];
      this.cooling[index] = this.cooling[last];
      this.sx[index] = this.sx[last];
      this.sy[index] = this.sy[last];
   }

   void write(Std140Builder putVec, float positionScale, float sizeScale) {
      for (int i = 0; i < 96; i++) {
         if (i >= this.count) {
            putVec.putVec4(0.0F, 0.0F, 0.0F, 0.0F).putVec4(0.0F, 0.0F, 0.0F, 0.0F);
         } else {
            float lifeFraction = this.age[i] / this.life[i];
            float fade = smoothstep(0.0F, 0.08F, lifeFraction) * (1.0F - smoothstep(0.55F, 1.0F, lifeFraction));
            float flicker = 0.78F + 0.22F * (float)Math.sin(this.clock * (9.0F + 7.0F * this.seed[i]) + this.seed[i] * 23.0F);
            float alpha = fade * flicker * (0.55F + 0.45F * this.depth[i]);
            putVec.putVec4(this.x[i] * positionScale, this.y[i] * positionScale, this.size[i] * sizeScale, alpha);
            putVec.putVec4(this.sx[i] * positionScale, this.sy[i] * positionScale, this.heat[i], this.seed[i]);
         }
      }
   }

   private static float smoothstep(float lowerEdge, float upperEdge, float lifeFraction) {
      float deltaLifeFraction = Math.clamp((lifeFraction - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return deltaLifeFraction * deltaLifeFraction * (3.0F - 2.0F * deltaLifeFraction);
   }
}
