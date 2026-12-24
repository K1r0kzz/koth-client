package dev.koth.visuals.module.impl.cosmetics.knives;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.joml.Vector3fc;

public final class KnifeClip {
   public static final int RATE = 240;
   public final String name;
   public final KnifeClip.ClipKind sort;
   public final float length;
   public final boolean rare;
   public final float weight;
   public final String label;
   public final List<KnifeClip.SoundCue> sounds;
   public final List<KnifeClip.Keyframe> flights;
   public final float strike;
   final float springHz;
   final float springZeta;
   final float[][] times = new float[18][];
   final float[][] values = new float[18][];
   private float[][] baked;
   private int samples;

   KnifeClip(
      String name,
      KnifeClip.ClipKind sort,
      float length,
      boolean rare,
      float weight,
      String text,
      List<KnifeClip.SoundCue> knifeClipList,
      List<KnifeClip.Keyframe> flights,
      float strike,
      float springHz,
      float springZeta
   ) {
      this.name = name;
      this.sort = sort;
      this.length = length;
      this.rare = rare;
      this.weight = weight;
      this.label = text;
      this.sounds = List.copyOf(knifeClipList);
      this.flights = List.copyOf(flights);
      this.strike = strike;
      this.springHz = springHz;
      this.springZeta = springZeta;
   }

   public KnifeClip.Keyframe flight(float min) {
      for (KnifeClip.Keyframe keyframe : this.flights) {
         if (min > keyframe.from && min < keyframe.to) {
            return keyframe;
         }
      }

      return null;
   }

   public void sample(float time, float[] pose) {
      float length = Math.clamp(time, 0.0F, this.length) * 240.0F;
      int samples = Math.min((int)length, this.samples - 2);
      float deltaLength = length - samples;

      for (int i = 0; i < 18; i++) {
         float[] track = this.baked[i];
         pose[i] = RigChannel.stepped(i) ? track[deltaLength < 0.999F ? samples : samples + 1] : track[samples] + (track[samples + 1] - track[samples]) * deltaLength;
      }
   }

   public boolean moves(int timeIndex) {
      return this.times[timeIndex] != null;
   }

   void bake(float springHz, float springZeta, float[] rest) {
      if (!Float.isNaN(this.springHz)) {
         springHz = this.springHz;
         springZeta = this.springZeta;
      }

      this.samples = Math.max(2, (int)Math.ceil(this.length * 240.0F) + 1);
      this.baked = new float[18][this.samples];

      for (int i = 0; i < 18; i++) {
         float[] samples = this.baked[i];
         float[] time = this.times[i];
         float[] keys = this.values[i];
         if (time == null) {
            Arrays.fill(samples, rest[i]);
         } else if (RigChannel.stepped(i)) {
            for (int j = 0; j < this.samples; j++) {
               float moment = j / 240.0F;
               int count = 0;

               while (count < time.length - 1 && time[count + 1] <= moment + 1.0E-6F) {
                  count++;
               }

               samples[j] = keys[count];
            }
         } else {
            float[] slopes = slopes(time, keys);

            for (int k = 0; k < this.samples; k++) {
               samples[k] = curve(time, keys, slopes, Math.min(this.length, k / 240.0F));
            }

            if (springHz > 0.0F && RigChannel.body(i)) {
               spring(samples, springHz, springZeta);
            }
         }
      }
   }

   private static void spring(float[] samples, float springHz, float springZeta) {
      double angle = (Math.PI * 2) * springHz;
      double step = 0.0010416666666666667;
      double position = samples[0];
      double totalDeltaAngle = 0.0;

      for (int i = 0; i < samples.length; i++) {
         double goal = samples[i];

         for (int j = 0; j < 4; j++) {
            double deltaAngle = angle * angle * (goal - position) - 2.0F * springZeta * angle * totalDeltaAngle;
            totalDeltaAngle += deltaAngle * step;
            position += totalDeltaAngle * step;
         }

         samples[i] = (float)position;
      }
   }

   static float[] slopes(float[] time, float[] keys) {
      int length = time.length;
      float[] slopes = new float[length];

      for (int i = 1; i < length - 1; i++) {
         float before = time[i] - time[i - 1];
         float after = time[i + 1] - time[i];
         float slopeIn = (keys[i] - keys[i - 1]) / before;
         float slopeOut = (keys[i + 1] - keys[i]) / after;
         if (slopeIn * slopeOut <= 0.0F) {
            slopes[i] = 0.0F;
         } else {
            float weightIn = 2.0F * after + before;
            float weightOut = after + 2.0F * before;
            slopes[i] = (weightIn + weightOut) / (weightIn / slopeIn + weightOut / slopeOut);
         }
      }

      return slopes;
   }

   static float curve(float[] time, float[] keys, float[] slopes, float length) {
      int curveLength = time.length;
      if (length <= time[0]) {
         return keys[0];
      } else if (length >= time[curveLength - 1]) {
         return keys[curveLength - 1];
      } else {
         int slopeIndex = 0;

         while (slopeIndex < curveLength - 2 && length > time[slopeIndex + 1]) {
            slopeIndex++;
         }

         float span = time[slopeIndex + 1] - time[slopeIndex];
         float otherLength = (length - time[slopeIndex]) / span;
         float nextLength = otherLength * otherLength;
         float deltaLength = nextLength * otherLength;
         return (2.0F * deltaLength - 3.0F * nextLength + 1.0F) * keys[slopeIndex]
            + (deltaLength - 2.0F * nextLength + otherLength) * span * slopes[slopeIndex]
            + (-2.0F * deltaLength + 3.0F * nextLength) * keys[slopeIndex + 1]
            + (deltaLength - nextLength) * span * slopes[slopeIndex + 1];
      }
   }

   public record SoundCue(float time, String name, float volume, float pitch) {
   }

   public static enum ClipKind {
      DRAW,
      INSPECT,
      IDLE,
      WALK,
      SLASH,
      STAB,
      QUICK;
   }

   public record Keyframe(float from, float to, float height, float tumble, float spin, float roll, Vector3fc at) {
      public float progress(float min) {
         return Math.clamp((min - this.from) / (this.to - this.from), 0.0F, 1.0F);
      }
   }

   static final class KeyTracks {
      final List<float[]> keys = new ArrayList<>();

      void put(float length, float keyValue) {
         for (int i = 0; i < this.keys.size(); i++) {
            float[] key = this.keys.get(i);
            if (Math.abs(key[0] - length) < 1.0E-5F) {
               key[1] = keyValue;
               return;
            }

            if (key[0] > length) {
               this.keys.add(i, new float[]{length, keyValue});
               return;
            }
         }

         this.keys.add(new float[]{length, keyValue});
      }

      boolean has(float length) {
         for (float[] key : this.keys) {
            if (Math.abs(key[0] - length) < 1.0E-5F) {
               return true;
            }
         }

         return false;
      }
   }
}
