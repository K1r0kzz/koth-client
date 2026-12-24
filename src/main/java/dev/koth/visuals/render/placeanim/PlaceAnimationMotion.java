package dev.koth.visuals.render.placeanim;
import dev.koth.visuals.render.placeanim.PlaceAnimationMotion;

public final class PlaceAnimationMotion {
   private static final float MAX_OVERSHOOT = 0.24F;
   private static final float LAUNCH = 3.0F;
   public static final float MIN_SCALE = 0.002F;
   private static final float DROP_HEIGHT = 1.15F;
   private static final float DROP_FALL = 0.42F;

   private PlaceAnimationMotion() {
   }

   public static PlaceAnimationMotion.Pose placed(PlaceAnimationMotion.Style style, float max, float bounce, PlaceAnimationMotion.Pose pose) {
      if (max >= 1.0F) {
         return pose.rest();
      } else {
         max = Math.max(max, 0.0F);
         float glow = placedGlow(max);
         switch (style) {
            case GROW:
               float spring = spring(max, bounce);
               float placedSpring = 0.5F + 0.5F * spring(Math.min(max * 1.12F, 1.0F), bounce * 0.6F);
               return pose.set(spring, placedSpring, 0.0F, 0.0F, glow);
            case TWIST:
               float otherSpring = spring(max, bounce);
               float placedMax = 1.0F - max;
               float angle = (float) (-Math.PI / 2) * placedMax * placedMax * placedMax;
               return pose.set(otherSpring, otherSpring, angle, 0.0F, glow);
            case DROP:
               if (max < 0.42F) {
                  float otherMax = max / 0.42F;
                  float grow = 0.55F + 0.45F * (1.0F - (1.0F - otherMax) * (1.0F - otherMax));
                  float nextMax = 0.14F * otherMax * otherMax * (0.4F + 0.6F * bounce);
                  return pose.set(grow * (1.0F + nextMax), grow * (1.0F - 0.5F * nextMax), 0.0F, 1.15F * (1.0F - otherMax * otherMax), glow);
               }

               float otherMax = (max - 0.42F) / 0.58000004F;
               float placedBounce = (0.07F + 0.2F * bounce) * (float)Math.exp(-4.2F * otherMax) * (float)Math.cos(8.482300314495253 * otherMax);
               placedBounce *= 1.0F - smoothstep(0.72F, 1.0F, otherMax);
               return pose.set(1.0F - placedBounce, 1.0F + 0.5F * placedBounce, 0.0F, 0.0F, glow);
            default:
               float nextSpring = spring(max, bounce);
               return pose.set(nextSpring, nextSpring, 0.0F, 0.0F, glow);
         }
      }
   }

   public static PlaceAnimationMotion.Pose broken(float breakProgress, PlaceAnimationMotion.Pose pose) {
      breakProgress = Math.clamp(breakProgress, 0.0F, 1.0F);
      float angle;
      if (breakProgress < 0.22F) {
         angle = 1.0F + 0.07F * (float)Math.sin(Math.PI * breakProgress / 0.22F);
      } else {
         float brokenBreakProgress = (breakProgress - 0.22F) / 0.78F;
         angle = 1.0F - (float)Math.pow(brokenBreakProgress, 1.6);
      }

      return pose.set(angle, angle, 0.0F, 0.0F, 0.85F * smoothstep(0.05F, 0.7F, breakProgress));
   }

   static float placedGlow(float max) {
      float placedGlow = 1.0F - smoothstep(0.0F, 0.85F, max);
      return placedGlow * (float)Math.sqrt(placedGlow);
   }

   public static float spring(float max, float bounce) {
      if (max <= 0.0F) {
         return 0.0F;
      } else if (max >= 1.0F) {
         return 1.0F;
      } else {
         float springBounce = 0.24F * Math.clamp(bounce, 0.0F, 1.0F);
         float distance;
         if (springBounce < 0.001F) {
            distance = 1.0F;
         } else {
            double logBounce = Math.log(springBounce);
            distance = (float)(-logBounce / Math.sqrt(9.869604401089358 + logBounce * logBounce));
         }

         float springDistance = Math.max(5.4F / distance, 8.0F);
         double cos;
         if (distance >= 0.999F) {
            cos = (-1.0 + (3.0F - springDistance) * max) * Math.exp(-springDistance * max);
         } else {
            double otherDistance = springDistance * Math.sqrt(1.0 - distance * distance);
            cos = Math.exp(-distance * springDistance * max) * (-Math.cos(otherDistance * max) + (3.0F - distance * springDistance) / otherDistance * Math.sin(otherDistance * max));
         }

         float length = (float)(1.0 + cos);
         return length + (1.0F - length) * smoothstep(0.8F, 1.0F, max);
      }
   }

   static float smoothstep(float lowerEdge, float upperEdge, float max) {
      float deltaMax = Math.clamp((max - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return deltaMax * deltaMax * (3.0F - 2.0F * deltaMax);
   }

   public static final class Pose {
      public float along = 1.0F;
      public float across = 1.0F;
      public float turn;
      public float lift;
      public float glow;

      public PlaceAnimationMotion.Pose set(float amount, float spring, float turn, float lift, float glow) {
         this.along = Math.max(amount, 0.002F);
         this.across = Math.max(spring, 0.002F);
         this.turn = turn;
         this.lift = lift;
         this.glow = glow;
         return this;
      }

      public PlaceAnimationMotion.Pose rest() {
         return this.set(1.0F, 1.0F, 0.0F, 0.0F, 0.0F);
      }
   }

   public static enum Style {
      POP,
      GROW,
      TWIST,
      DROP;

      public boolean fromFace() {
         return this == GROW || this == DROP;
      }
   }
}
