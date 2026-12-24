package dev.koth.visuals.render.fullbright;

import dev.koth.visuals.annotations.Nullable;

public final class Lamp {
   public static final int STREET = 0;
   public static final int WALL = 1;
   public static final int LANTERN = 2;
   public final int kind;
   public final LampAssets.LampModel model;
   public final double x;
   public final double y;
   public final double z;
   public final float yaw;
   public final int chain;
   public final float scale;
   final long cell;
   public final float seed;
   final float[] heads;
   long born;
   long gone;
   boolean onTarget = true;
   float on = 1.0F;
   long switchedAt;
   int blockLight;
   int skyLight = 15;
   @Nullable
   volatile LightField.LightSpread spread;
   int stamp;
   int spreadStamp = -1;
   int pendingStamp = -1;

   Lamp(int kind, LampAssets.LampModel model, double x, double y, double z, float angle, int chain, float scale, long cell, float seed) {
      this.kind = kind;
      this.model = model;
      this.x = x;
      this.y = y;
      this.z = z;
      this.yaw = angle;
      this.chain = chain;
      this.scale = scale;
      this.cell = cell;
      this.seed = seed;
      this.heads = new float[model.heads.size() * 3];
      float sinYaw = (float)Math.sin(angle);
      float cosYaw = (float)Math.cos(angle);
      float yOffset = kind == 2 ? -chain : 0.0F;

      for (int i = 0; i < model.heads.size(); i++) {
         LampAssets.LampBounds head = model.heads.get(i);
         float localX = head.x() * scale;
         float localY = head.y() * scale;
         float localZ = head.z() * scale;
         this.heads[i * 3] = (float)(x + localX * cosYaw + localZ * sinYaw);
         this.heads[i * 3 + 1] = (float)(y + localY + yOffset);
         this.heads[i * 3 + 2] = (float)(z - localX * sinYaw + localZ * cosYaw);
      }
   }

   public int headCount() {
      return this.heads.length / 3;
   }

   public double lightX() {
      return this.mean(0, this.x);
   }

   public double lightY() {
      return this.mean(1, this.y);
   }

   public double lightZ() {
      return this.mean(2, this.z);
   }

   private double mean(int axis, double fallback) {
      int count = this.headCount();
      if (count == 0) {
         return fallback;
      } else {
         double sum = 0.0;

         for (int i = 0; i < count; i++) {
            sum += this.heads[i * 3 + axis];
         }

         return sum / count;
      }
   }

   boolean same(Lamp lamp) {
      return lamp.kind == this.kind
         && lamp.model == this.model
         && lamp.chain == this.chain
         && lamp.scale == this.scale
         && Math.abs(lamp.x - this.x) < 0.001
         && Math.abs(lamp.y - this.y) < 0.001
         && Math.abs(lamp.z - this.z) < 0.001
         && Math.abs(lamp.yaw - this.yaw) < 0.001;
   }

   public boolean street() {
      return this.kind == 0;
   }

   boolean small() {
      return this.scale < 0.99F;
   }
}
