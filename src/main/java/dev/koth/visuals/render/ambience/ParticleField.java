package dev.koth.visuals.render.ambience;

import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.LightType;
import net.minecraft.world.Heightmap.Type;

final class ParticleField {
   static final int CAPACITY = 2400;
   static final byte WAITING = 0;
   static final byte FLYING = 1;
   static final byte RESTING = 2;
   static final byte FLOATING = 3;
   private static final float TAU = (float) (Math.PI * 2);
   private static final float SPAWN_CLEARANCE = 2.6F;
   private static final float WAKE = 1.8F;
   private static final float MAX_IMPULSE = 3.0F;
   private static final float CURIOUS = 0.08F;
   private static final float CURIOUS_REACH = 12.0F;
   private static final float FLOW_STEP = 0.05F;
   final double[] x = new double[2400];
   final double[] y = new double[2400];
   final double[] z = new double[2400];
   final float[] vx = new float[2400];
   final float[] vy = new float[2400];
   final float[] vz = new float[2400];
   final byte[] state = new byte[2400];
   final byte[] style = new byte[2400];
   private final boolean[] retiring = new boolean[2400];
   private final boolean[] fresh = new boolean[2400];
   final float[] age = new float[2400];
   final float[] life = new float[2400];
   final float[] rest = new float[2400];
   final float[] restTotal = new float[2400];
   private final float[] wait = new float[2400];
   private final float[] fade = new float[2400];
   private final float[] shown = new float[2400];
   final float[] visibility = new float[2400];
   final float[] size = new float[2400];
   final float[] hue = new float[2400];
   final float[] seed = new float[2400];
   final float[] shy = new float[2400];
   final float[] phase = new float[2400];
   final float[] rate = new float[2400];
   final float[] turn = new float[2400];
   final float[] spin = new float[2400];
   final float[] skyLight = new float[2400];
   final float[] blockLight = new float[2400];
   final float[] qx = new float[2400];
   final float[] qy = new float[2400];
   final float[] qz = new float[2400];
   final float[] qw = new float[2400];
   private final float[] wx = new float[2400];
   private final float[] wy = new float[2400];
   private final float[] wz = new float[2400];
   private final long[] cell = new long[2400];
   private final float[] solidLo = new float[2400];
   private final float[] solidHi = new float[2400];
   private final boolean[] liquid = new boolean[2400];
   private final float[] airX = new float[2400];
   private final float[] airY = new float[2400];
   private final float[] airZ = new float[2400];
   private final float[] airAge = new float[2400];
   int count;
   private long random = -7046029254386353131L;
   private final Mutable pos = new Mutable();
   private float wantX;
   private float wantY;
   private float wantZ;

   void clear() {
      this.count = 0;
   }

   void scatter() {
      for (int i = 0; i < this.count; i++) {
         if (!this.retiring[i]) {
            this.state[i] = 0;
            this.wait[i] = 0.0F;
            this.fresh[i] = true;
         }
      }
   }

   void populate(ParticleStyle byName, int target) {
      byte styleIndex = (byte)byName.index();
      int live = 0;

      for (int i = 0; i < this.count; i++) {
         if (!this.retiring[i] && this.style[i] != styleIndex) {
            this.retiring[i] = true;
         }

         if (!this.retiring[i]) {
            live++;
         }
      }

      target = Math.min(target, 2400);

      for (int index = this.count - 1; index >= 0 && live > target; index--) {
         if (!this.retiring[index]) {
            this.retiring[index] = true;
            live--;
         }
      }

      while (live < target && this.count < 2400) {
         int slot = this.count++;
         this.style[slot] = styleIndex;
         this.state[slot] = 0;
         this.retiring[slot] = false;
         this.fresh[slot] = true;
         this.wait[slot] = 0.0F;
         this.fade[slot] = 0.0F;
         live++;
      }
   }

   private void remove(int index) {
      int last = --this.count;
      if (index != last) {
         this.x[index] = this.x[last];
         this.y[index] = this.y[last];
         this.z[index] = this.z[last];
         this.vx[index] = this.vx[last];
         this.vy[index] = this.vy[last];
         this.vz[index] = this.vz[last];
         this.state[index] = this.state[last];
         this.style[index] = this.style[last];
         this.retiring[index] = this.retiring[last];
         this.fresh[index] = this.fresh[last];
         this.age[index] = this.age[last];
         this.life[index] = this.life[last];
         this.rest[index] = this.rest[last];
         this.restTotal[index] = this.restTotal[last];
         this.wait[index] = this.wait[last];
         this.fade[index] = this.fade[last];
         this.shown[index] = this.shown[last];
         this.visibility[index] = this.visibility[last];
         this.size[index] = this.size[last];
         this.hue[index] = this.hue[last];
         this.seed[index] = this.seed[last];
         this.shy[index] = this.shy[last];
         this.phase[index] = this.phase[last];
         this.rate[index] = this.rate[last];
         this.turn[index] = this.turn[last];
         this.spin[index] = this.spin[last];
         this.skyLight[index] = this.skyLight[last];
         this.blockLight[index] = this.blockLight[last];
         this.qx[index] = this.qx[last];
         this.qy[index] = this.qy[last];
         this.qz[index] = this.qz[last];
         this.qw[index] = this.qw[last];
         this.wx[index] = this.wx[last];
         this.wy[index] = this.wy[last];
         this.wz[index] = this.wz[last];
         this.cell[index] = this.cell[last];
         this.solidLo[index] = this.solidLo[last];
         this.solidHi[index] = this.solidHi[last];
         this.liquid[index] = this.liquid[last];
         this.airX[index] = this.airX[last];
         this.airY[index] = this.airY[last];
         this.airZ[index] = this.airZ[last];
         this.airAge[index] = this.airAge[last];
      }
   }

   void update(ParticleField.Environment environment, float deltaSeconds) {
      float damping = (float)Math.exp(-deltaSeconds * 1.6);
      float fadeIn = deltaSeconds / 0.7F;
      float fadeOut = deltaSeconds / 0.8F;
      float blend = 1.0F - (float)Math.exp(-deltaSeconds * 2.5);
      float settleBlend = 1.0F - (float)Math.exp(-deltaSeconds * 9.0);

      for (int i = this.count - 1; i >= 0; i--) {
         if (this.retiring[i]) {
            this.fade[i] = this.fade[i] - fadeOut;
            if (this.fade[i] <= 0.0F || this.state[i] == 0) {
               this.remove(i);
               continue;
            }
         } else if (this.fade[i] < 1.0F) {
            this.fade[i] = Math.min(1.0F, this.fade[i] + fadeIn);
         }

         ParticleStyle particleStyle = ParticleStyle.ALL.get(this.style[i]);
         switch (this.state[i]) {
            case 0:
               this.visibility[i] = 0.0F;
               this.wait[i] = this.wait[i] - deltaSeconds;
               if (this.wait[i] <= 0.0F && !this.spawn(i, particleStyle, environment)) {
                  this.wait[i] = 0.4F + this.random();
               }
               continue;
            case 1:
               this.fly(i, particleStyle, environment, deltaSeconds, damping);
               break;
            case 2:
            case 3:
               this.settle(i, particleStyle, environment, deltaSeconds, settleBlend);
         }

         if (this.state[i] == 0) {
            this.visibility[i] = 0.0F;
         } else if (!this.contain(i, environment)) {
            this.visibility[i] = 0.0F;
         } else {
            this.visibility[i] = this.measure(i, particleStyle, environment, blend);
         }
      }
   }

   private void fly(int index, ParticleStyle particleStyle, ParticleField.Environment environment, float deltaSeconds, float damping) {
      this.age[index] = this.age[index] + deltaSeconds;
      if (this.age[index] >= this.life[index]) {
         this.die(index);
      } else {
         float time = environment.time;
         float speed = environment.speed;
         this.airAge[index] = this.airAge[index] - deltaSeconds;
         if (this.airAge[index] <= 0.0F) {
            this.airAge[index] = 0.05F;
            float phase = this.phase[index];
            float rate = this.rate[index];
            double px = this.x[index];
            double py = this.y[index];
            double pz = this.z[index];
            float noiseX = 0.5F * MathHelper.sin(pz * 0.23 + time * 0.05)
               + 0.5F * MathHelper.cos(py * 0.23 - time * 0.043)
               + 0.22F * MathHelper.sin(pz * 0.57 - time * 0.091)
               + 0.22F * MathHelper.cos(py * 0.57 + time * 0.077);
            float noiseY = 0.5F * MathHelper.sin(px * 0.23 + time * 0.061)
               + 0.5F * MathHelper.cos(pz * 0.23 + time * 0.037)
               + 0.22F * MathHelper.sin(px * 0.57 + time * 0.083)
               + 0.22F * MathHelper.cos(pz * 0.57 - time * 0.069);
            float noiseZ = 0.5F * MathHelper.sin(py * 0.23 - time * 0.047)
               + 0.5F * MathHelper.cos(px * 0.23 + time * 0.055)
               + 0.22F * MathHelper.sin(py * 0.57 + time * 0.073)
               + 0.22F * MathHelper.cos(px * 0.57 - time * 0.087);
            float wander = particleStyle.wander * (0.6F + 0.8F * this.seed[index]);
            this.airX[index] = noiseX * particleStyle.wind + wander * MathHelper.sin(phase + time * rate * 0.7F);
            this.airY[index] = noiseY * particleStyle.wind * (particleStyle.falls ? 0.35F : 0.6F) + wander * 0.5F * MathHelper.sin(phase * 0.7F + time * rate * 0.9F);
            this.airZ[index] = noiseZ * particleStyle.wind + wander * MathHelper.cos(phase * 1.3F + time * rate * 0.6F);
         }

         float airVX = this.airX[index] + environment.breezeX * particleStyle.breeze;
         float airVY = this.airY[index];
         float airVZ = this.airZ[index] + environment.breezeZ * particleStyle.breeze;
         if (particleStyle.rise >= 0.0F) {
            airVY += particleStyle.rise * (0.6F + 0.8F * this.seed[index]);
         } else {
            float fall = -particleStyle.rise * (0.75F + 0.5F * this.seed[index]) * (1.0F + environment.rain * 0.6F);
            if (particleStyle.shape == 2) {
               float lateralX = 2.0F * (this.qx[index] * this.qz[index] + this.qw[index] * this.qy[index]);
               float up = 1.0F - 2.0F * (this.qx[index] * this.qx[index] + this.qy[index] * this.qy[index]);
               float lateralZ = 2.0F * (this.qy[index] * this.qz[index] - this.qw[index] * this.qx[index]);
               fall *= 1.2F - 0.45F * Math.abs(up);
               float push = Math.signum(up) * 0.35F * fall;
               airVX += lateralX * push;
               airVZ += lateralZ * push;
               this.tumble(index, deltaSeconds * speed);
            }

            airVY -= fall;
         }

         if (particleStyle.shape == 1 || particleStyle.shape == 3) {
            this.turn[index] = (this.turn[index] + this.spin[index] * deltaSeconds * speed) % (float) (Math.PI * 2);
         }

         if (!particleStyle.falls && environment.gather > 0.0F && this.shy[index] < 0.08F) {
            float pull = this.gather(index, environment);
            if (pull > 0.0F) {
               airVX += (this.wantX - airVX) * pull;
               airVY += (this.wantY - airVY) * pull;
               airVZ += (this.wantZ - airVZ) * pull;
               this.age[index] = this.age[index] - deltaSeconds * pull;
            }
         }

         if (environment.react) {
            this.wake(index, environment, deltaSeconds);
         }

         float velX = this.vx[index] = this.vx[index] * damping;
         float velY = this.vy[index] = this.vy[index] * damping;
         float velZ = this.vz[index] = this.vz[index] * damping;
         float stepX = (airVX * speed + velX) * deltaSeconds;
         float stepY = (airVY * speed + velY) * deltaSeconds;
         float stepZ = (airVZ * speed + velZ) * deltaSeconds;
         this.x[index] = this.x[index] + stepX;
         this.y[index] = this.y[index] + stepY;
         this.z[index] = this.z[index] + stepZ;
         this.collide(index, particleStyle, environment.level, stepX, stepY, stepZ);
      }
   }

   private float gather(int index, ParticleField.Environment environment) {
      double dx = this.x[index] - environment.homeX;
      double dz = this.z[index] - environment.homeZ;
      if (dx * dx + dz * dz > 144.0) {
         return 0.0F;
      } else {
         float seed = this.seed[index];
         float phase = this.phase[index];
         float time = environment.time;
         float direction = seed < 0.5F ? -0.22F : 0.22F;
         float angle = phase + time * direction;
         float orbit = 2.3F + 1.1F * seed;
         float cos = MathHelper.cos(angle);
         float sin = MathHelper.sin(angle);
         double towardX = environment.homeX + orbit * cos - this.x[index];
         double towardY = environment.homeY + 1.0 + 0.9 * seed + 0.25 * MathHelper.sin(time * 0.7F + phase) - this.y[index];
         double towardZ = environment.homeZ + orbit * sin - this.z[index];
         float desiredX = -orbit * direction * sin + (float)towardX * 0.5F;
         float desiredY = (float)towardY * 0.5F;
         float desiredZ = orbit * direction * cos + (float)towardZ * 0.5F;
         float length = (float)Math.sqrt(desiredX * desiredX + desiredY * desiredY + desiredZ * desiredZ);
         float scale = length > 0.9F ? 0.9F / length : 1.0F;
         this.wantX = desiredX * scale;
         this.wantY = desiredY * scale;
         this.wantZ = desiredZ * scale;
         return environment.gather;
      }
   }

   private void wake(int index, ParticleField.Environment environment, float deltaSeconds) {
      for (int i = 0; i < environment.players; i++) {
         double dx = this.x[index] - environment.playerX[i];
         double dz = this.z[index] - environment.playerZ[i];
         if (!(Math.abs(dx) > 1.8F) && !(Math.abs(dz) > 1.8F)) {
            double playerY = environment.playerY[i];
            double playerTop = playerY + environment.playerHeight[i];
            double closestY = Math.min(Math.max(this.y[index], Math.min(playerY + 0.2, playerTop)), playerTop);
            double dy = this.y[index] - closestY;
            double distanceSq = dx * dx + dy * dy + dz * dz;
            if (!(distanceSq >= 3.2399998F) && !(distanceSq < 1.0E-6)) {
               float distance = (float)Math.sqrt(distanceSq);
               float strength = 1.0F - distance / 1.8F;
               strength *= strength;
               float playerVX = environment.playerVX[i];
               float playerVY = environment.playerVY[i];
               float playerVZ = environment.playerVZ[i];
               float playerSpeed = (float)Math.sqrt(playerVX * playerVX + playerVY * playerVY + playerVZ * playerVZ);
               float push = (0.8F + 2.6F * playerSpeed) * strength * deltaSeconds / distance;
               float carry = 1.4F * strength * deltaSeconds;
               float swirl = (this.seed[index] < 0.5F ? -0.9F : 0.9F) * playerSpeed * strength * deltaSeconds / distance;
               this.vx[index] = this.vx[index] + ((float)dx * push + playerVX * carry - (float)dz * swirl);
               this.vy[index] = this.vy[index] + ((float)dy * push * 0.6F + playerVY * carry * 0.5F);
               this.vz[index] = this.vz[index] + ((float)dz * push + playerVZ * carry + (float)dx * swirl);
            }
         }
      }

      float speedSq = this.vx[index] * this.vx[index] + this.vy[index] * this.vy[index] + this.vz[index] * this.vz[index];
      if (speedSq > 9.0F) {
         float scale = 3.0F / (float)Math.sqrt(speedSq);
         this.vx[index] = this.vx[index] * scale;
         this.vy[index] = this.vy[index] * scale;
         this.vz[index] = this.vz[index] * scale;
      }
   }

   private void collide(int index, ParticleStyle particleStyle, ClientWorld world, float stepX, float stepY, float stepZ) {
      this.enter(index, world);
      float solidLo = this.solidLo[index];
      float solidHi = this.solidHi[index];
      if (!Float.isNaN(solidLo) && !(this.y[index] < solidLo) && !(this.y[index] >= solidHi)) {
         double previousY = this.y[index] - stepY;
         if (previousY >= solidHi - 0.001) {
            if (particleStyle.falls) {
               this.land(index, particleStyle, solidHi);
            } else {
               this.y[index] = solidHi + 0.02;
               this.vy[index] = Math.max(this.vy[index], 0.08F);
            }
         } else if (previousY < solidLo) {
            this.y[index] = solidLo - 0.02;
            this.vy[index] = Math.min(this.vy[index], 0.0F);
         } else {
            this.x[index] = this.x[index] - stepX;
            this.z[index] = this.z[index] - stepZ;
            this.vx[index] = 0.0F;
            this.vz[index] = 0.0F;
            this.enter(index, world);
            if (!Float.isNaN(this.solidLo[index]) && this.y[index] >= this.solidLo[index] && this.y[index] < this.solidHi[index]) {
               this.die(index);
            }
         }
      }
   }

   private void land(int index, ParticleStyle particleStyle, float floorY) {
      boolean inLiquid = this.liquid[index];
      this.y[index] = floorY + (particleStyle.shape == 2 ? 0.012 : this.size[index] * 0.6);
      this.vx[index] = 0.0F;
      this.vy[index] = 0.0F;
      this.vz[index] = 0.0F;
      float rest = particleStyle.restMin + (particleStyle.restMax - particleStyle.restMin) * this.random();
      if (inLiquid && particleStyle.shape == 2) {
         this.state[index] = 3;
         rest += 2.0F;
      } else {
         this.state[index] = 2;
      }

      this.rest[index] = rest;
      this.restTotal[index] = rest;
   }

   private void settle(int index, ParticleStyle particleStyle, ParticleField.Environment environment, float deltaSeconds, float blend) {
      this.rest[index] = this.rest[index] - deltaSeconds;
      if (this.rest[index] <= 0.0F) {
         this.die(index);
      } else if (particleStyle.shape == 2) {
         this.flatten(index, blend);
         if (this.state[index] == 3) {
            this.x[index] = this.x[index] + environment.breezeX * 0.12F * environment.speed * deltaSeconds;
            this.z[index] = this.z[index] + environment.breezeZ * 0.12F * environment.speed * deltaSeconds;
            this.enter(index, environment.level);
            if (!this.liquid[index]) {
               this.state[index] = 2;
            } else {
               this.y[index] = this.solidHi[index] + 0.012;
            }
         } else if (environment.react) {
            for (int i = 0; i < environment.players; i++) {
               double dx = this.x[index] - environment.playerX[i];
               double dz = this.z[index] - environment.playerZ[i];
               double dy = this.y[index] - environment.playerY[i];
               float playerSpeed = (float)Math.sqrt(environment.playerVX[i] * environment.playerVX[i] + environment.playerVZ[i] * environment.playerVZ[i]);
               double distanceSq = dx * dx + dz * dz;
               if (playerSpeed > 1.2F && distanceSq < 0.8 && Math.abs(dy) < 0.7) {
                  float distance = (float)Math.sqrt(Math.max(distanceSq, 1.0E-4));
                  this.state[index] = 1;
                  this.airAge[index] = 0.0F;
                  this.age[index] = Math.min(this.age[index], this.life[index] * 0.5F);
                  this.vx[index] = (float)dx / distance * 0.9F + environment.playerVX[i] * 0.35F;
                  this.vy[index] = 1.2F + 0.8F * this.random();
                  this.vz[index] = (float)dz / distance * 0.9F + environment.playerVZ[i] * 0.35F;
                  this.y[index] = this.y[index] + 0.05;
                  return;
               }
            }
         }
      }
   }

   private boolean contain(int index, ParticleField.Environment environment) {
      double nx = (this.x[index] - environment.camX) / environment.radius;
      double ny = (this.y[index] - environment.camY) / environment.height;
      double nz = (this.z[index] - environment.camZ) / environment.radius;
      double distanceSq = nx * nx + ny * ny + nz * nz;
      if (distanceSq <= 1.0) {
         return true;
      } else {
         if (this.state[index] == 1 && distanceSq < 2.25) {
            double scale = -0.97 / Math.sqrt(distanceSq);
            double targetX = environment.camX + nx * scale * environment.radius;
            double targetY = environment.camY + ny * scale * environment.height;
            double targetZ = environment.camZ + nz * scale * environment.radius;
            if (this.open(environment.level, targetX, targetY, targetZ, ParticleStyle.ALL.get(this.style[index]).falls)) {
               this.x[index] = targetX;
               this.y[index] = targetY;
               this.z[index] = targetZ;
               this.cell[index] = Long.MIN_VALUE;
               return true;
            }
         }

         this.die(index);
         return false;
      }
   }

   private float measure(int index, ParticleStyle particleStyle, ParticleField.Environment environment, float blend) {
      float alpha = this.fade[index];
      if (this.state[index] == 1) {
         float age = this.age[index];
         float life = this.life[index];
         alpha *= smoothstep(0.0F, particleStyle.fadeIn, age) * (1.0F - smoothstep(life - particleStyle.fadeOut, life, age));
      } else {
         alpha *= Math.min(1.0F, this.rest[index] / Math.min(1.5F, this.restTotal[index] * 0.6F));
      }

      double dx = this.x[index] - environment.camX;
      double dy = this.y[index] - environment.camY;
      double dz = this.z[index] - environment.camZ;
      double nx = dx / environment.radius;
      double ny = dy / environment.height;
      double nz = dz / environment.radius;
      float norm = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
      float distance = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
      alpha *= (1.0F - smoothstep(0.72F, 1.0F, norm)) * smoothstep(0.7F, 1.7F, distance);
      this.shown[index] = this.shown[index] + (this.outInTheOpen(index, environment) - this.shown[index]) * blend;
      return alpha * this.shown[index];
   }

   private float outInTheOpen(int index, ParticleField.Environment environment) {
      float exposure = 1.0F - environment.day * this.skyLight[index] * (1.0F - environment.daylight);
      return Math.clamp((exposure - this.shy[index]) / 0.12F + 0.5F, 0.0F, 1.0F);
   }

   private void die(int index) {
      this.state[index] = 0;
      this.wait[index] = 0.2F + 1.2F * this.random();
   }

   private boolean spawn(int index, ParticleStyle particleStyle, ParticleField.Environment environment) {
      float up = this.random() * 2.0F - 1.0F;
      float angle = this.random() * (float) (Math.PI * 2);
      float ring = (float)Math.sqrt(1.0F - up * up);
      float clearance = 2.6F / environment.radius;
      float spread = clearance + (1.0F - clearance) * this.random();
      double spawnX = environment.camX + ring * MathHelper.cos(angle) * spread * environment.radius;
      double spawnY = environment.camY + up * spread * environment.height;
      double spawnZ = environment.camZ + ring * MathHelper.sin(angle) * spread * environment.radius;
      double dx = spawnX - environment.camX;
      double dy = spawnY - environment.camY;
      double dz = spawnZ - environment.camZ;
      if (!(dx * dx + dy * dy + dz * dz < 6.7599993F) && this.open(environment.level, spawnX, spawnY, spawnZ, particleStyle.falls)) {
         this.x[index] = spawnX;
         this.y[index] = spawnY;
         this.z[index] = spawnZ;
         this.vx[index] = 0.0F;
         this.vy[index] = 0.0F;
         this.vz[index] = 0.0F;
         this.life[index] = particleStyle.lifeMin + (particleStyle.lifeMax - particleStyle.lifeMin) * this.random();
         this.age[index] = this.fresh[index] ? this.random() * this.life[index] * 0.8F : 0.0F;
         if (this.fresh[index]) {
            this.fade[index] = 0.0F;
            this.fresh[index] = false;
         }

         float scale = particleStyle.shape == 0 && this.random() < 0.08F ? 1.5F : 1.0F;
         float unit = this.random();
         this.size[index] = (particleStyle.sizeMin + (particleStyle.sizeMax - particleStyle.sizeMin) * unit * unit) * scale;
         this.hue[index] = (float)Math.pow(this.random(), 1.35);
         this.seed[index] = this.random();
         this.shy[index] = this.random();
         this.phase[index] = this.random() * (float) (Math.PI * 2);
         this.rate[index] = 0.5F + 0.9F * this.random();
         this.turn[index] = this.random() * (float) (Math.PI * 2);
         this.spin[index] = (particleStyle.spinMin + (particleStyle.spinMax - particleStyle.spinMin) * this.random()) * (this.random() < 0.5F ? -1.0F : 1.0F);
         if (particleStyle.shape == 2) {
            this.randomOrientation(index);
            float axisX = this.random() * 2.0F - 1.0F;
            float axisY = (this.random() * 2.0F - 1.0F) * 0.45F;
            float axisZ = this.random() * 2.0F - 1.0F;
            float angularSpeed = Math.abs(this.spin[index]) / Math.max(1.0E-4F, (float)Math.sqrt(axisX * axisX + axisY * axisY + axisZ * axisZ));
            this.wx[index] = axisX * angularSpeed;
            this.wy[index] = axisY * angularSpeed;
            this.wz[index] = axisZ * angularSpeed;
         }

         this.state[index] = 1;
         this.airAge[index] = 0.0F;
         this.cell[index] = Long.MIN_VALUE;
         this.enter(index, environment.level);
         this.shown[index] = this.outInTheOpen(index, environment);
         return true;
      } else {
         return false;
      }
   }

   private boolean open(ClientWorld world, double x, double y, double z, boolean falls) {
      Mutable mutable = this.pos.set(x, y, z);
      if (falls && y < world.getTopY(Type.MOTION_BLOCKING, mutable.getX(), mutable.getZ())) {
         return false;
      } else {
         BlockState blockState = world.getBlockState(mutable);
         if (!blockState.getFluidState().isEmpty()) {
            return false;
         } else {
            VoxelShape collisionShape = blockState.getCollisionShape(world, mutable);
            return collisionShape.isEmpty() || y < mutable.getY() + collisionShape.getMin(Axis.Y) || y >= mutable.getY() + collisionShape.getMax(Axis.Y);
         }
      }
   }

   private void enter(int index, ClientWorld world) {
      Mutable mutable = this.pos.set(this.x[index], this.y[index], this.z[index]);
      long cellKey = mutable.asLong();
      if (cellKey != this.cell[index]) {
         this.cell[index] = cellKey;
         BlockState blockState = world.getBlockState(mutable);
         VoxelShape collisionShape = blockState.getCollisionShape(world, mutable);
         FluidState fluidState = blockState.getFluidState();
         if (!collisionShape.isEmpty()) {
            this.solidLo[index] = (float)(mutable.getY() + collisionShape.getMin(Axis.Y));
            this.solidHi[index] = (float)(mutable.getY() + collisionShape.getMax(Axis.Y));
            this.liquid[index] = false;
         } else if (!fluidState.isEmpty()) {
            this.solidLo[index] = mutable.getY();
            this.solidHi[index] = mutable.getY() + fluidState.getHeight(world, mutable);
            this.liquid[index] = true;
         } else {
            this.solidLo[index] = Float.NaN;
            this.solidHi[index] = Float.NaN;
            this.liquid[index] = false;
         }

         this.skyLight[index] = world.getLightLevel(LightType.SKY, mutable) / 15.0F;
         this.blockLight[index] = world.getLightLevel(LightType.BLOCK, mutable) / 15.0F;
      }
   }

   private void randomOrientation(int index) {
      float random = this.random();
      float angleA = this.random() * (float) (Math.PI * 2);
      float angleB = this.random() * (float) (Math.PI * 2);
      float radialA = (float)Math.sqrt(1.0F - random);
      float radialB = (float)Math.sqrt(random);
      this.qx[index] = radialA * MathHelper.sin(angleA);
      this.qy[index] = radialA * MathHelper.cos(angleA);
      this.qz[index] = radialB * MathHelper.sin(angleB);
      this.qw[index] = radialB * MathHelper.cos(angleB);
   }

   private void tumble(int index, float deltaSeconds) {
      float curX = this.qx[index];
      float curY = this.qy[index];
      float curZ = this.qz[index];
      float curW = this.qw[index];
      float halfX = this.wx[index] * 0.5F * deltaSeconds;
      float halfY = this.wy[index] * 0.5F * deltaSeconds;
      float halfZ = this.wz[index] * 0.5F * deltaSeconds;
      this.setOrientation(
         index,
         curX + curW * halfX + (halfY * curZ - halfZ * curY),
         curY + curW * halfY + (halfZ * curX - halfX * curZ),
         curZ + curW * halfZ + (halfX * curY - halfY * curX),
         curW - (halfX * curX + halfY * curY + halfZ * curZ)
      );
   }

   private void flatten(int index, float blend) {
      float angle = this.seed[index] * (float) Math.PI;
      float diagonal = 0.70710677F;
      float cos = MathHelper.cos(angle);
      float sin = MathHelper.sin(angle);
      float targetX = -diagonal * cos;
      float targetY = diagonal * sin;
      float targetZ = diagonal * sin;
      float targetW = diagonal * cos;
      float dot = targetX * this.qx[index] + targetY * this.qy[index] + targetZ * this.qz[index] + targetW * this.qw[index];
      if (dot < 0.0F) {
         targetX = -targetX;
         targetY = -targetY;
         targetZ = -targetZ;
         targetW = -targetW;
      }

      if (!(Math.abs(dot) > 0.999999F)) {
         this.setOrientation(
            index,
            this.qx[index] + (targetX - this.qx[index]) * blend,
            this.qy[index] + (targetY - this.qy[index]) * blend,
            this.qz[index] + (targetZ - this.qz[index]) * blend,
            this.qw[index] + (targetW - this.qw[index]) * blend
         );
      }
   }

   private void setOrientation(int index, float qx, float qy, float qz, float qw) {
      float scale = (float)(1.0 / Math.sqrt(qx * qx + qy * qy + qz * qz + qw * qw));
      this.qx[index] = qx * scale;
      this.qy[index] = qy * scale;
      this.qz[index] = qz * scale;
      this.qw[index] = qw * scale;
   }

   private float random() {
      long random = this.random;
      random ^= random << 13;
      random ^= random >>> 7;
      random ^= random << 17;
      this.random = random;
      return (float)(random >>> 40) * 5.9604645E-8F;
   }

   static float smoothstep(float lowerEdge, float upperEdge, float input) {
      float ratio = Math.clamp((input - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return ratio * ratio * (3.0F - 2.0F * ratio);
   }

   static final class Environment {
      static final int MAX_PLAYERS = 8;
      ClientWorld level;
      double camX;
      double camY;
      double camZ;
      float radius;
      float height;
      float time;
      float speed;
      float rain;
      float day;
      float daylight;
      float breezeX;
      float breezeZ;
      boolean react;
      float gather;
      double homeX;
      double homeY;
      double homeZ;
      int players;
      final double[] playerX = new double[8];
      final double[] playerY = new double[8];
      final double[] playerZ = new double[8];
      final float[] playerHeight = new float[8];
      final float[] playerVX = new float[8];
      final float[] playerVY = new float[8];
      final float[] playerVZ = new float[8];
   }
}
