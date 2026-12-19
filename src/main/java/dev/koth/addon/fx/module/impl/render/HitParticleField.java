package dev.koth.addon.fx.module.impl.render;

import java.nio.ByteBuffer;

/**
 * The points of Hit Particles: a fixed pool of plain arrays, advanced in steps of {@link #STEP} and drawn in between.
 * Free of Minecraft classes, so a preview can run the very same code. Positions are relative to their burst, whose
 * origin may move (Orbit follows its target).
 */
public final class HitParticleField {
   public static final int CAPACITY = 4096;
   public static final int VERTEX_BYTES = 32;
   public static final int QUAD_BYTES = VERTEX_BYTES * 4;
   public static final int RAMP = 32;
   static final float STEP = 1.0F / 60.0F;
   private static final int BURSTS = 128;

   static final int POINT = 0, STAR = 1, SHARD = 2, RING = 3;
   private static final int ORBIT = 4;
   private static final float TAU = (float)(Math.PI * 2);

   /** Whether the block space at a place is solid. */
   public interface Solid {
      boolean at(double x, double y, double z);
   }

   /** What a burst looks like; one reused instance, filled by the module. */
   public static final class Burst {
      public String type = "Points";
      public int amount = 60;
      public float size = 1, spread = 1, lifetime = 0.7F, speed = 1, gravity = 2, glow = 0.5F;
      public boolean crit;
      /** {@link #RAMP} opaque colours over a point's life: light, main, second. */
      public int[] ramp;
      public int light;
      /** Where it starts, and the unit direction from the attacker to the target. */
      public double x, y, z;
      public float awayX, awayY, awayZ = 1;
      /** Points start at random places in a box of this half size (0 = all at the impact). */
      public float boxX, boxY, boxZ;
      /** Orbit: the target's half width and height; the burst's origin is then its centre. */
      public float targetRadius = 0.3F, targetHeight = 1.8F;
      public float impactAngle;
   }

   private final double[] originX = new double[BURSTS], originY = new double[BURSTS], originZ = new double[BURSTS];
   private final int[] rampOf = new int[BURSTS * RAMP];
   private final int[] lightOf = new int[BURSTS];
   private final float[] gravityOf = new float[BURSTS], glowOf = new float[BURSTS];
   private final float[] orbitRadius = new float[BURSTS], orbitHeight = new float[BURSTS], orbitStart = new float[BURSTS], orbitTurn = new float[BURSTS];
   private int nextBurst;

   private final byte[] kind = new byte[CAPACITY];
   private final short[] burst = new short[CAPACITY];
   private final float[] x = new float[CAPACITY], y = new float[CAPACITY], z = new float[CAPACITY];
   private final float[] lastX = new float[CAPACITY], lastY = new float[CAPACITY], lastZ = new float[CAPACITY];
   private final float[] vx = new float[CAPACITY], vy = new float[CAPACITY], vz = new float[CAPACITY];
   private final float[] age = new float[CAPACITY], life = new float[CAPACITY], size = new float[CAPACITY];
   private final float[] drag = new float[CAPACITY], heat = new float[CAPACITY], seed = new float[CAPACITY];
   private int count, recycled;
   private float pending;
   private long random = 0x9E3779B97F4A7C15L;

   public int count() { return this.count; }

   public void seed(long value) { this.random = value * 0x9E3779B97F4A7C15L | 1L; }

   public void clear() {
      this.count = 0;
      this.pending = 0;
   }

   /** Moves a burst's origin; {@code id} comes from {@link #burst}. */
   public void follow(int id, double x, double y, double z) {
      this.originX[id] = x;
      this.originY[id] = y;
      this.originZ[id] = z;
   }

   public int burst(Burst b) {
      int id = this.nextBurst;
      this.nextBurst = (id + 1) % BURSTS;
      this.forget(id);
      this.follow(id, b.x, b.y, b.z);
      System.arraycopy(b.ramp, 0, this.rampOf, id * RAMP, RAMP);
      this.lightOf[id] = b.light;
      this.gravityOf[id] = b.gravity;
      this.glowOf[id] = b.glow;
      switch (b.type) {
         case "Orbit" -> this.orbit(b, id);
         case "Stars" -> this.spray(b, id, STAR, 0.5F);
         case "Shards" -> this.spray(b, id, SHARD, 0.34F);
         default -> this.spray(b, id, POINT, 0);
      }
      if (b.crit) this.critical(b, id);
      return id;
   }

   /** A slot about to be reused may still own long-lived points. */
   private void forget(int id) {
      for (int i = this.count - 1; i >= 0; i--) if (this.burst[i] == id) this.remove(i);
   }

   private void spray(Burst b, int id, int shape, float share) {
      int special = Math.round(b.amount * share), shell = Math.round((b.amount - special) * 0.24F);
      for (int n = 0; n < b.amount; n++) {
         boolean glint = n < special, inShell = !glint && n < special + shell;
         int i = this.add(glint ? shape : POINT, id);
         this.start(i, b);
         // Uniform on the sphere; the burst then leans away from the attacker and a little up.
         float dz = 1 - 2 * this.next(), a = TAU * this.next(), flat = (float)Math.sqrt(1 - dz * dz);
         float dx = flat * (float)Math.cos(a), dy = flat * (float)Math.sin(a);
         float lean = inShell ? 0.10F : 0.62F / Math.max(0.4F, b.spread);
         float ux = dx + b.awayX * lean, uy = dy + b.awayY * lean + (inShell ? 0 : 0.22F), uz = dz + b.awayZ * lean;
         float length = Math.max(1.0E-3F, (float)Math.sqrt(ux * ux + uy * uy + uz * uz));
         float u = this.next(), speed;
         if (inShell) speed = 5.2F + 0.35F * this.signed();
         else speed = 1.1F + 7.4F * u * u;
         speed *= b.speed * (0.65F + 0.35F * b.spread) * (b.crit ? 1.15F : 1) * (glint && shape == STAR ? 0.8F : 1) / length;
         this.vx[i] = ux * speed;
         this.vy[i] = uy * speed;
         this.vz[i] = uz * speed;
         this.age[i] = -0.03F * this.next();
         this.heat[i] = b.crit ? 1 : 0.78F;
         float lifeRoll = this.next();
         if (glint && shape == SHARD) {
            this.size[i] = (0.055F + 0.085F * this.next() * this.next()) * b.size;
            this.life[i] = b.lifetime * (0.75F + 0.55F * lifeRoll);
            this.drag[i] = 4.6F + this.next();
         } else if (glint) {
            this.size[i] = (0.055F + 0.12F * this.next() * this.next()) * b.size;
            this.life[i] = b.lifetime * (0.6F + 0.75F * lifeRoll);
            this.drag[i] = 6.2F + this.next();
         } else if (inShell) {
            this.size[i] = (0.0085F + 0.0045F * this.next()) * b.size;
            this.life[i] = b.lifetime * (0.45F + 0.25F * lifeRoll);
            this.drag[i] = 6.4F;
         } else {
            float s = this.next();
            boolean hero = this.next() < 0.12F;
            this.size[i] = (hero ? 0.030F + 0.012F * s : 0.0095F + 0.0135F * s * s) * b.size;
            this.life[i] = b.lifetime * (0.5F + 0.85F * lifeRoll * lifeRoll + (hero ? 0.15F : 0));
            this.drag[i] = (hero ? 5.2F : 6.0F) + 1.6F * this.next();
         }
      }
   }

   private void orbit(Burst b, int id) {
      this.orbitRadius[id] = b.targetRadius + 0.30F;
      this.orbitHeight[id] = b.targetHeight;
      this.orbitStart[id] = b.impactAngle;
      this.orbitTurn[id] = this.next() < 0.5F ? -1 : 1;
      for (int n = 0; n < b.amount; n++) {
         int i = this.add(ORBIT, id);
         int strand = n & 1;
         float along = this.next();
         along *= along;
         // Orbit keeps its path in the velocity arrays: strand, height within it, radius offset.
         this.vx[i] = strand;
         this.vy[i] = this.signed() * (0.02F + 0.10F * along) * b.spread;
         this.vz[i] = this.signed() * (0.02F + 0.09F * along) * b.spread;
         this.life[i] = b.lifetime * 1.45F / Math.max(0.25F, b.speed) * (0.92F + 0.16F * this.next());
         this.age[i] = -0.30F * along * this.life[i] - 0.02F * this.next();
         boolean hero = this.next() < 0.10F;
         this.size[i] = (hero ? 0.026F + 0.010F * this.next() : 0.0090F + 0.0120F * this.next() * (1 - 0.6F * along)) * b.size;
         this.heat[i] = (b.crit ? 1 : 0.8F) * (1 - 0.5F * along);
         this.path(i, this.age[i]);
         this.lastX[i] = this.x[i];
         this.lastY[i] = this.y[i];
         this.lastZ[i] = this.z[i];
      }
   }

   /** A crit adds a thin ring and a few long sparks. */
   private void critical(Burst b, int id) {
      if (!b.type.equals("Orbit")) {
         int ring = this.add(RING, id);
         this.vx[ring] = b.awayX;
         this.vy[ring] = b.awayY;
         this.vz[ring] = b.awayZ;
         this.size[ring] = 0.95F * (0.6F + 0.4F * b.size);
         this.life[ring] = 0.34F;
         this.heat[ring] = 1;
      }
      for (int n = 0; n < 7 && !b.type.equals("Orbit"); n++) {
         int i = this.add(POINT, id);
         float a = TAU * (n + 0.7F * this.next()) / 7;
         // Around the hit direction, so the sparks read as rays from the attacker's side.
         float rx = -b.awayZ, rz = b.awayX, flat = Math.max(1.0E-3F, (float)Math.sqrt(rx * rx + rz * rz));
         rx /= flat;
         rz /= flat;
         float cos = (float)Math.cos(a), sin = (float)Math.sin(a), speed = (10.5F + 3 * this.next()) * b.speed;
         this.vx[i] = (rx * cos + b.awayX * 0.3F) * speed;
         this.vy[i] = sin * speed;
         this.vz[i] = (rz * cos + b.awayZ * 0.3F) * speed;
         this.size[i] = 0.013F * b.size;
         this.life[i] = 0.24F + 0.08F * this.next();
         this.drag[i] = 9;
         this.heat[i] = 1;
      }
   }

   private void start(int i, Burst b) {
      float jitter = b.boxX > 0 ? 0 : 0.035F * b.spread;
      this.x[i] = this.lastX[i] = b.boxX * this.signed() + jitter * this.signed();
      this.y[i] = this.lastY[i] = b.boxY * this.signed() + jitter * this.signed();
      this.z[i] = this.lastZ[i] = b.boxZ * this.signed() + jitter * this.signed();
   }

   private int add(int kind, int id) {
      int i;
      if (this.count < CAPACITY) i = this.count++;
      else {
         i = this.recycled;
         this.recycled = (i + 1) % CAPACITY;
      }
      this.kind[i] = (byte)kind;
      this.burst[i] = (short)id;
      this.x[i] = this.y[i] = this.z[i] = this.lastX[i] = this.lastY[i] = this.lastZ[i] = 0;
      this.vx[i] = this.vy[i] = this.vz[i] = this.age[i] = this.drag[i] = 0;
      this.seed[i] = this.next();
      return i;
   }

   private void remove(int i) {
      int last = --this.count;
      if (i == last) return;
      this.kind[i] = this.kind[last];
      this.burst[i] = this.burst[last];
      this.x[i] = this.x[last];
      this.y[i] = this.y[last];
      this.z[i] = this.z[last];
      this.lastX[i] = this.lastX[last];
      this.lastY[i] = this.lastY[last];
      this.lastZ[i] = this.lastZ[last];
      this.vx[i] = this.vx[last];
      this.vy[i] = this.vy[last];
      this.vz[i] = this.vz[last];
      this.age[i] = this.age[last];
      this.life[i] = this.life[last];
      this.size[i] = this.size[last];
      this.drag[i] = this.drag[last];
      this.heat[i] = this.heat[last];
      this.seed[i] = this.seed[last];
   }

   /** Moves time on by {@code seconds}; {@code solid} may be null (no collisions). */
   public void advance(float seconds, Solid solid) {
      this.pending += Math.min(seconds, 0.1F);
      while (this.pending >= STEP) {
         this.pending -= STEP;
         this.step(solid);
      }
   }

   private void step(Solid solid) {
      for (int i = this.count - 1; i >= 0; i--) {
         float t = this.age[i] += STEP;
         if (t >= this.life[i]) {
            this.remove(i);
            continue;
         }
         if (t < 0 && this.kind[i] != ORBIT || this.kind[i] == RING) continue;
         this.lastX[i] = this.x[i];
         this.lastY[i] = this.y[i];
         this.lastZ[i] = this.z[i];
         if (this.kind[i] == ORBIT) {
            this.path(i, t);
            continue;
         }
         // Drag and gravity are solved exactly for the step.
         float k = this.drag[i], keep = 1 - k * STEP * (1 - k * STEP * (0.5F - k * STEP / 6)), glide = (1 - keep) / k;
         float fall = -this.gravityOf[this.burst[i]] / k;
         float dx = this.vx[i] * glide, dy = fall * STEP + (this.vy[i] - fall) * glide, dz = this.vz[i] * glide;
         this.vx[i] *= keep;
         this.vy[i] = fall + (this.vy[i] - fall) * keep;
         this.vz[i] *= keep;
         if (t > 0.10F) {
            // A divergence-free swirl (ABC flow) takes over while the initial speed dies.
            float w = Math.min(1, (t - 0.10F) * 5) * STEP * 0.42F, p = this.seed[i] * 1.3F;
            float sx = sin(this.x[i] * 4.6F + p), cx = sin(this.x[i] * 4.6F + p + 1.5708F);
            float sy = sin(this.y[i] * 4.6F + p), cy = sin(this.y[i] * 4.6F + p + 1.5708F);
            float sz = sin(this.z[i] * 4.6F + t * 2), cz = sin(this.z[i] * 4.6F + t * 2 + 1.5708F);
            dx += (sz + cy) * w;
            dy += (sx + cz) * w;
            dz += (sy + cx) * w;
         }
         if (solid != null) {
            int b = this.burst[i];
            double ox = this.originX[b], oy = this.originY[b], oz = this.originZ[b];
            if (solid.at(ox + this.x[i] + dx, oy + this.y[i] + dy, oz + this.z[i] + dz) && !solid.at(ox + this.x[i], oy + this.y[i], oz + this.z[i])) {
               if (solid.at(ox + this.x[i], oy + this.y[i] + dy, oz + this.z[i])) {
                  dy = 0;
                  this.vy[i] *= -0.35F;
                  this.vx[i] *= 0.7F;
                  this.vz[i] *= 0.7F;
               }
               if (solid.at(ox + this.x[i] + dx, oy + this.y[i], oz + this.z[i])) {
                  dx = 0;
                  this.vx[i] *= -0.45F;
               }
               if (solid.at(ox + this.x[i], oy + this.y[i], oz + this.z[i] + dz)) {
                  dz = 0;
                  this.vz[i] *= -0.45F;
               }
            }
         }
         this.x[i] += dx;
         this.y[i] += dy;
         this.z[i] += dz;
      }
   }

   /** Orbit: two strands wind once around the target, rise a little and drift apart at the end. */
   private void path(int i, float t) {
      int b = this.burst[i];
      float u = clamp(t / this.life[i]), strand = this.vx[i];
      float slow = 1 - u, turn = 1 - slow * slow * (0.55F + 0.45F * slow);
      float angle = this.orbitStart[b] + strand * (TAU / 2) + this.orbitTurn[b] * turn * TAU * 1.08F;
      float open = 1 - (1 - clamp(u * 2.6F)) * (1 - clamp(u * 2.6F)), leave = smooth((u - 0.66F) / 0.34F);
      float radius = this.orbitRadius[b] * (0.62F + 0.38F * open) + this.vz[i] * (0.4F + 1.2F * u) + 0.16F * leave * (0.4F + this.seed[i]);
      float tilt = (strand * 2 - 1) * 0.17F * this.orbitHeight[b];
      this.x[i] = cos(angle) * radius;
      this.z[i] = sin(angle) * radius;
      this.y[i] = tilt * sin(angle - this.orbitStart[b] + 0.6F) + this.vy[i] * (0.4F + 1.2F * u)
         + this.orbitHeight[b] * 0.13F * (u - 0.35F) + 0.18F * leave * this.seed[i];
   }

   /** The camera a frame is written for. All vectors are units; {@code pixel} is the size of a pixel one block away. */
   public static final class View {
      public double x, y, z;
      public float rightX, rightY, rightZ, upX, upY, upZ, lookX, lookY, lookZ, pixel;
   }

   /**
    * Writes the visible points as quads, camera-relative, and returns how many. Vertex: position (3 floats), place in
    * the sprite (2 floats, in radii), colour (RGBA bytes), then four shorts: light red and green, light blue and
    * shape, heat and glow, half length of the streak in 1/128 radii.
    */
   public int write(ByteBuffer out, View v) {
      int quads = 0;
      float between = this.pending / STEP;
      for (int i = 0; i < this.count; i++) {
         float t = this.age[i] + this.pending;
         if (t <= 0) continue;
         float life = this.life[i], u = t / life;
         if (u >= 1) continue;
         int b = this.burst[i], shape = this.kind[i] == ORBIT ? POINT : this.kind[i];
         float px = (float)(this.originX[b] - v.x) + this.lastX[i] + (this.x[i] - this.lastX[i]) * between;
         float py = (float)(this.originY[b] - v.y) + this.lastY[i] + (this.y[i] - this.lastY[i]) * between;
         float pz = (float)(this.originZ[b] - v.z) + this.lastZ[i] + (this.z[i] - this.lastZ[i]) * between;
         float depth = px * v.lookX + py * v.lookY + pz * v.lookZ;
         if (depth < 0.12F || depth > 64) continue;
         float alpha = clamp((depth - 0.25F) / 0.55F) * clamp((64 - depth) / 16);
         if (shape == RING) {
            quads += this.ring(out, quads, i, b, u, px, py, pz, depth, alpha, v);
            continue;
         }
         float shrink = u * u, pop = clamp(t / 0.045F);
         pop *= 2 - pop;
         float r = this.size[i] * pop * (1 - shrink * shrink * 0.55F - 0.35F * u);
         alpha *= 1 - smooth((u - 0.42F) / 0.58F);
         float hot = this.heat[i] * (0.30F + 0.70F * (1 - smooth(u / 0.55F)));
         if (this.seed[i] > 0.78F || shape == STAR) alpha *= 0.82F + 0.18F * sin(t * (34 + 26 * this.seed[i]) + this.seed[i] * 40);
         int tone = this.rampOf[b * RAMP + Math.min(RAMP - 1, (int)((u * 0.92F + (this.seed[i] - 0.5F) * 0.18F * u) * RAMP))];
         float speedX = (this.x[i] - this.lastX[i]) / STEP, speedY = (this.y[i] - this.lastY[i]) / STEP, speedZ = (this.z[i] - this.lastZ[i]) / STEP;
         float ax, ay, half = 0, extent, wide;
         if (shape == POINT) {
            float least = depth * v.pixel * 0.75F;
            if (r < least) {
               alpha *= (r / least) * (0.4F + 0.6F * r / least);
               r = least;
            }
            float sr = speedX * v.rightX + speedY * v.rightY + speedZ * v.rightZ, su = speedX * v.upX + speedY * v.upY + speedZ * v.upZ;
            float fast = (float)Math.sqrt(sr * sr + su * su), streak = Math.max(0, fast - 0.7F) * 0.0125F;
            if (fast > 1.0E-3F) {
               ax = sr / fast;
               ay = su / fast;
            } else {
               ax = 1;
               ay = 0;
            }
            half = Math.min(streak / r, 12);
            // The same light spread over a longer streak: thinner, not bigger.
            float slim = 1 / (1 + half * 0.055F);
            r *= slim;
            half = half / slim;
            px -= (v.rightX * ax + v.upX * ay) * half * r;
            py -= (v.rightY * ax + v.upY * ay) * half * r;
            pz -= (v.rightZ * ax + v.upZ * ay) * half * r;
            extent = 1.35F + 2.65F * this.glowOf[b];
            wide = half + extent;
         } else if (shape == STAR) {
            float least = depth * v.pixel * 3;
            if (r < least) {
               alpha *= r / least;
               r = least;
            }
            float lean = (this.seed[i] - 0.5F) * 0.5F;
            ax = cos(lean);
            ay = sin(lean);
            extent = wide = 1;
         } else {
            quads += this.shard(out, quads, i, b, t, u, r, hot, tone, alpha, px, py, pz, depth, v);
            continue;
         }
         if (alpha < 0.004F) continue;
         float lx = (v.rightX * ax + v.upX * ay) * r * wide, ly = (v.rightY * ax + v.upY * ay) * r * wide, lz = (v.rightZ * ax + v.upZ * ay) * r * wide;
         float wx = (v.upX * ax - v.rightX * ay) * r * extent, wy = (v.upY * ax - v.rightY * ay) * r * extent, wz = (v.upZ * ax - v.rightZ * ay) * r * extent;
         this.quad(out, quads++, px, py, pz, lx, ly, lz, wx, wy, wz, wide, extent, tone, alpha, this.lightOf[b], shape, hot, this.glowOf[b], half);
      }
      return quads;
   }

   private int ring(ByteBuffer out, int at, int i, int b, float u, float px, float py, float pz, float depth, float alpha, View v) {
      float e = 1 - u, grow = 1 - e * e * e * e, r = this.size[i] * (0.16F + 0.84F * grow);
      alpha *= 0.75F * e * e * (float)Math.sqrt(clamp(u * 12));
      if (alpha < 0.004F) return 0;
      float nx = this.vx[i], ny = this.vy[i], nz = this.vz[i], flat = (float)Math.sqrt(nx * nx + nz * nz);
      float sx = flat < 1.0E-3F ? 1 : nz / flat, sz = flat < 1.0E-3F ? 0 : -nx / flat;
      float tx = ny * sz, ty = nz * sx - nx * sz, tz = -ny * sx;
      // Line width in ring radii: thinner as it grows, never below a pixel and a half.
      float line = Math.max(0.011F * (1 - 0.55F * u), depth * v.pixel * 0.75F) / r;
      float reach = 1.0F + line * 2 + 0.16F;
      float rr = r * reach;
      this.quad(out, at, px, py, pz, sx * rr, 0, sz * rr, tx * rr, ty * rr, tz * rr, reach, reach, this.rampOf[b * RAMP + (int)(u * 0.6F * RAMP)], alpha,
         this.lightOf[b], RING, e, this.glowOf[b], line * 64);
      return 1;
   }

   /** A splinter of glass: a tumbling, long kite that flashes when a face catches the light. */
   private int shard(ByteBuffer out, int at, int i, int b, float t, float u, float r, float hot, int tone, float alpha, float px, float py, float pz, float depth, View v) {
      float s = this.seed[i], spin = (3 + 9 * s) * (0.35F + 0.65F * (float)Math.exp(-3 * t)) * t * 2, yaw = s * 61, roll = s * 37 + spin;
      float cy = cos(yaw + spin * 0.35F), sy = sin(yaw + spin * 0.35F), tilt = (s * 7.3F % 1 - 0.5F) * 2.2F + spin * 0.22F, cp = cos(tilt), sp = sin(tilt);
      float ax = cy * cp, ay = sp, az = sy * cp;
      float bx = -sy, bz = cy, cx = -sp * cy, cyy = cp, cz = -sp * sy, cr = cos(roll), sr = sin(roll);
      float wx = bx * cr + cx * sr, wy = cyy * sr, wz = bz * cr + cz * sr;
      float nx = ay * wz - az * wy, ny = az * wx - ax * wz, nz = ax * wy - ay * wx;
      float facing = Math.abs(nx * v.lookX + ny * v.lookY + nz * v.lookZ);
      float light = Math.abs(nx * 0.36F + ny * 0.80F + nz * 0.48F), glint = light * light;
      glint *= glint;
      glint *= glint;
      float thin = Math.max(r * (0.13F + 0.09F * (s * 13 % 1)), depth * v.pixel * 0.9F), margin = 1.25F;
      alpha *= 0.45F + 0.55F * facing;
      if (alpha < 0.004F) return 0;
      this.quad(out, at, px, py, pz, ax * r * margin, ay * r * margin, az * r * margin, wx * thin * margin, wy * thin * margin, wz * thin * margin,
         margin, margin, tone, alpha, this.lightOf[b], SHARD, clamp(hot * 0.35F + glint), this.glowOf[b], r / thin);
      return 1;
   }

   private void quad(ByteBuffer out, int at, float px, float py, float pz, float lx, float ly, float lz, float wx, float wy, float wz, float u, float v,
      int argb, float alpha, int light, int shape, float heat, float glow, float half) {
      int p = at * QUAD_BYTES;
      int colour = argb >> 16 & 0xFF | argb & 0xFF00 | (argb & 0xFF) << 16 | (int)(clamp(alpha) * 255 + 0.5F) << 24;
      int first = light >> 16 & 0xFF | light & 0xFF00 | (light & 0xFF) << 16 | shape << 24;
      int second = (int)(clamp(heat) * 255) | (int)(clamp(glow) * 127) << 8 | Math.min(32767, (int)(half * 128)) << 16;
      vertex(out, p, px - lx - wx, py - ly - wy, pz - lz - wz, -u, -v, colour, first, second);
      vertex(out, p + VERTEX_BYTES, px + lx - wx, py + ly - wy, pz + lz - wz, u, -v, colour, first, second);
      vertex(out, p + VERTEX_BYTES * 2, px + lx + wx, py + ly + wy, pz + lz + wz, u, v, colour, first, second);
      vertex(out, p + VERTEX_BYTES * 3, px - lx + wx, py - ly + wy, pz - lz + wz, -u, v, colour, first, second);
   }

   private static void vertex(ByteBuffer out, int p, float x, float y, float z, float u, float v, int colour, int first, int second) {
      out.putFloat(p, x).putFloat(p + 4, y).putFloat(p + 8, z).putFloat(p + 12, u).putFloat(p + 16, v);
      out.putInt(p + 20, colour).putInt(p + 24, first).putInt(p + 28, second);
   }

   private float next() {
      this.random ^= this.random << 13;
      this.random ^= this.random >>> 7;
      this.random ^= this.random << 17;
      return (this.random >>> 40) * 0x1p-24F;
   }

   private float signed() { return this.next() * 2 - 1; }

   private static float clamp(float v) { return v < 0 ? 0 : Math.min(v, 1); }

   private static float smooth(float v) {
      v = clamp(v);
      return v * v * (3 - 2 * v);
   }

   private static float cos(float a) { return sin(a + (float)(Math.PI / 2)); }

   /** A parabola with one correction: at most 0.001 off, several times faster than Math.sin. */
   private static float sin(float a) {
      a *= 1 / TAU;
      a -= (float)Math.floor(a + 0.5F);
      float s = 8 * a - 16 * a * Math.abs(a);
      return s * (0.775F + 0.225F * Math.abs(s));
   }
}
