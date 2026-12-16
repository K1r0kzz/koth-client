package dev.koth.engine.utils.visualfx;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class MeteorField {
   private final ArrayList<MeteorField.Meteor> active = new ArrayList<>();
   private final List<MeteorField.Meteor> view = Collections.unmodifiableList(this.active);
   private Random random = new Random(0L);
   private double time;
   private double spawnCredit;

   public void reset(long seed) {
      this.random = new Random(seed);
      this.active.clear();
      this.time = 0.0;
      this.spawnCredit = 0.0;
   }

   public List<MeteorField.Meteor> meteors() {
      return this.view;
   }

   public double time() {
      return this.time;
   }

   public void update(double dt, double rate, int cap, double speed) {
      if (Double.isFinite(dt) && !(dt <= 0.0)) {
         dt = Math.min(dt, 0.25);
         rate = Double.isFinite(rate) ? Math.max(0.0, Math.min(64.0, rate)) : 0.0;
         speed = Double.isFinite(speed) ? Math.max(0.1, Math.min(8.0, speed)) : 1.0;
         cap = Math.max(0, Math.min(64, cap));

         while (this.active.size() > cap) {
            this.active.removeFirst();
         }

         double end = this.time + dt;
         if (rate > 0.0 && cap > 0) {
            double next;
            for (next = this.time + (1.0 - this.spawnCredit) / rate; next <= end + 1.0E-10; next += 1.0 / rate) {
               this.expire(next);
               if (this.active.size() < cap) {
                  this.active.add(this.create(next, speed));
               }
            }

            this.spawnCredit = Math.max(0.0, Math.min(0.999999999999, 1.0 - (next - end) * rate));
         } else {
            this.spawnCredit = 0.0;
         }

         this.time = end;
         this.expire(this.time);

         for (MeteorField.Meteor meteor : this.active) {
            meteor.age = Math.max(0.0, this.time - meteor.birth);
         }
      }
   }

   public void emit(int count, int cap, double speed) {
      cap = Math.clamp((long)cap, 0, 64);
      count = Math.clamp((long)count, 0, 64);
      speed = Double.isFinite(speed) ? Math.clamp(speed, 0.1, 8.0) : 1.0;

      while (this.active.size() > cap) {
         this.active.removeFirst();
      }

      for (int i = 0; i < count && this.active.size() < cap; i++) {
         this.active.add(this.create(this.time, speed * (0.8 + this.random.nextDouble() * 0.4)));
      }
   }

   private void expire(double now) {
      this.active.removeIf(meteor -> now - meteor.birth >= meteor.duration);
   }

   private MeteorField.Meteor create(double birth, double speed) {
      double azimuth = this.random.nextDouble() * Math.PI * 2.0;
      double elevation = 0.48 + this.random.nextDouble() * 0.82;
      MeteorField.Direction start = new MeteorField.Direction(
         Math.cos(elevation) * Math.cos(azimuth), Math.sin(elevation), Math.cos(elevation) * Math.sin(azimuth)
      );
      MeteorField.Direction down = new MeteorField.Direction(
         Math.sin(elevation) * Math.cos(azimuth), -Math.cos(elevation), Math.sin(elevation) * Math.sin(azimuth)
      );
      double sideways = (this.random.nextBoolean() ? 1 : -1) * (0.45 + this.random.nextDouble() * 0.55);
      double norm = Math.sqrt(1.0 + sideways * sideways);
      MeteorField.Direction tangent = new MeteorField.Direction(
         (down.x - Math.sin(azimuth) * sideways) / norm, down.y / norm, (down.z + Math.cos(azimuth) * sideways) / norm
      );
      double baseDuration = 1.6 + this.random.nextDouble() * 1.6;
      double arc = 0.28 + this.random.nextDouble() * 0.16;
      return new MeteorField.Meteor(start, tangent, birth, baseDuration / speed, arc, this.random.nextLong());
   }

   public record Direction(double x, double y, double z) {
   }

   public static final class Meteor {
      private final MeteorField.Direction start;
      private final MeteorField.Direction tangent;
      private final double birth;
      private final double duration;
      private final double arc;
      private final long seed;
      private double age;

      private Meteor(MeteorField.Direction start, MeteorField.Direction tangent, double birth, double duration, double arc, long seed) {
         this.start = start;
         this.tangent = tangent;
         this.birth = birth;
         this.duration = duration;
         this.arc = arc;
         this.seed = seed;
      }

      public MeteorField.Direction start() {
         return this.start;
      }

      public double age() {
         return this.age;
      }

      public double duration() {
         return this.duration;
      }

      public long seed() {
         return this.seed;
      }

      public boolean fireball() {
         return Math.floorMod(this.seed, 7) == 0;
      }

      public double wakeOffset(double fraction, double strength) {
         double u = Math.clamp(fraction, 0.0, 1.0);
         double phase = (this.seed & 1023L) * 0.017;
         return Math.sin(u * 11.0 - this.age * 2.8 + phase) * u * u * 0.7 * strength;
      }

      public MeteorField.Direction direction() {
         return this.direction(0.0);
      }

      public MeteorField.Direction direction(double secondsBehindHead) {
         double offset = Double.isFinite(secondsBehindHead) ? Math.max(0.0, secondsBehindHead) : 0.0;
         double angle = this.arc * Math.max(0.0, Math.min(1.0, (this.age - offset) / this.duration));
         double c = Math.cos(angle);
         double s = Math.sin(angle);
         return new MeteorField.Direction(this.start.x * c + this.tangent.x * s, this.start.y * c + this.tangent.y * s, this.start.z * c + this.tangent.z * s);
      }

      public double alpha() {
         return fade(this.age / this.duration);
      }

      public static double fade(double progress) {
         return Double.isFinite(progress) && !(progress <= 0.0) && !(progress >= 1.0)
            ? smooth(Math.min(1.0, progress / 0.12)) * smooth(Math.min(1.0, (1.0 - progress) / 0.32))
            : 0.0;
      }

      private static double smooth(double x) {
         return x * x * (3.0 - 2.0 * x);
      }
   }
}
