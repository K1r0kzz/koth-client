package dev.koth.visuals.render.chroma;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.Arrays;
import dev.koth.visuals.annotations.Nullable;

public final class PaintGrid {
   public static final int SIZE = 512;
   public static final int REGION = 32;
   static final int REGIONS = 16;
   public static final int TICKS_PER_SECOND = 8;
   public static final int FOREVER = 65535;
   public static final int PERIOD = 65534;
   public static final float FEATHER = 4.0F;
   static final int MAX_REGIONS = 6000;
   private final Long2ObjectMap<byte[]> regions = new Long2ObjectOpenHashMap();
   private final LongLinkedOpenHashSet uploads = new LongLinkedOpenHashSet();
   private int windowX = Integer.MIN_VALUE;
   private int windowZ = Integer.MIN_VALUE;
   private final LongArrayList sweepOrder = new LongArrayList();
   private int sweepAt;
   private int fade = 1;

   public static int expiry(int tick) {
      return Math.floorMod(tick, 65534) + 1;
   }

   public static int remaining(int endTick, int nowTick) {
      if (endTick == 0) {
         return Integer.MIN_VALUE;
      } else if (endTick == 65535) {
         return Integer.MAX_VALUE;
      } else {
         int floorMod = Math.floorMod(endTick - 1 - nowTick, 65534);
         return floorMod > 32767 ? floorMod - 65534 : floorMod;
      }
   }

   public static int height(double y) {
      return Math.clamp(Math.round((y + 64.0) / 1.5), 0, 255);
   }

   public static float heightOf(int packedHeight) {
      return packedHeight * 1.5F - 64.0F;
   }

   public static float band(float distance) {
      return distance > 0.0F ? 1.0F - smoothstep(9.0F, 18.0F, distance) : 1.0F - smoothstep(4.0F, 10.0F, -distance);
   }

   public static float time(int remainingTicks, int fade) {
      if (remainingTicks == Integer.MIN_VALUE) {
         return 0.0F;
      } else {
         return remainingTicks == Integer.MAX_VALUE ? 1.0F : Math.clamp((float)remainingTicks / Math.max(fade, 1), 0.0F, 1.0F);
      }
   }

   static long key(int x, int z) {
      return (long)x << 32 | z & 4294967295L;
   }

   static int keyX(long packedKey) {
      return (int)(packedKey >> 32);
   }

   static int keyZ(long packedKey) {
      return (int)packedKey;
   }

   public void paint(double x, double y, double z, float radius, int tick, int lifetime) {
      if (!(radius <= 0.0F)) {
         int yLevel = height(y);
         float reach = radius + 2.0F;
         int minX = (int)Math.floor(x - reach);
         int maxX = (int)Math.floor(x + reach);
         int minZ = (int)Math.floor(z - reach);
         int maxZ = (int)Math.floor(z + reach);

         for (int blockZ = minZ; blockZ <= maxZ; blockZ++) {
            for (int blockX = minX; blockX <= maxX; blockX++) {
               double dx = blockX + 0.5 - x;
               double dz = blockZ + 0.5 - z;
               float distance = (float)Math.sqrt(dx * dx + dz * dz);
               float falloff = strength(radius, distance);
               if (!(falloff <= 0.0F)) {
                  float norm = Math.min(distance / reach, 1.0F);
                  int expiryTick = lifetime <= 0 ? '\uffff' : expiry(tick + Math.round(lifetime * (1.0F - 0.4F * norm * norm)));
                  this.column(blockX, blockZ, Math.round(falloff * 255.0F), expiryTick, yLevel, tick);
               }
            }
         }
      }
   }

   public static float strength(float radius, float distance) {
      return Math.clamp((radius - distance) / 4.0F + 0.5F, 0.0F, 1.0F);
   }

   private void column(int x, int z, int alpha, int expiryTick, int tint, int nowTick) {
      byte[] pixels = this.region(x >> 5, z >> 5, true);
      int index = ((z & 31) << 5 | x & 31) << 2;
      int storedExpiry = (pixels[index] & 255) << 8 | pixels[index + 1] & 255;
      int remainingTicks = remaining(storedExpiry, nowTick);
      if (remainingTicks > 0) {
         int fadedAlpha = Math.round((pixels[index + 3] & 255) * time(remainingTicks, this.fade));
         if (fadedAlpha > alpha) {
            alpha = fadedAlpha;
            tint = pixels[index + 2] & 255;
         }

         if (storedExpiry == 65535 || remaining(expiryTick, nowTick) < remainingTicks) {
            expiryTick = storedExpiry;
         }
      }

      pixels[index] = (byte)(expiryTick >> 8);
      pixels[index + 1] = (byte)expiryTick;
      pixels[index + 2] = (byte)tint;
      pixels[index + 3] = (byte)alpha;
      this.changed(x >> 5, z >> 5);
   }

   public void setFade(int fade) {
      this.fade = Math.max(fade, 1);
   }

   public int fade() {
      return this.fade;
   }

   public float colour(int x, int z, double y, int nowTick) {
      byte[] pixels = this.region(x >> 5, z >> 5, false);
      if (pixels == null) {
         return 0.0F;
      } else {
         int index = ((z & 31) << 5 | x & 31) << 2;
         int storedExpiry = (pixels[index] & 255) << 8 | pixels[index + 1] & 255;
         float alpha = (pixels[index + 3] & 255) / 255.0F;
         return alpha * time(remaining(storedExpiry, nowTick), this.fade) * band((float)(y - heightOf(pixels[index + 2] & 255)));
      }
   }

   @Nullable
   private byte[] region(int regionX, int regionZ, boolean create) {
      long packedKey = key(regionX, regionZ);
      byte[] pixels = this.regions.get(packedKey);
      if (pixels == null && create) {
         pixels = new byte[4096];
         this.regions.put(packedKey, pixels);
      }

      return pixels;
   }

   private void changed(int regionX, int regionZ) {
      if (this.inWindow(regionX, regionZ)) {
         this.uploads.add(key(regionX, regionZ));
      }
   }

   private boolean inWindow(int regionX, int regionZ) {
      return this.windowX != Integer.MIN_VALUE && regionX >= this.windowX && regionX < this.windowX + 16 && regionZ >= this.windowZ && regionZ < this.windowZ + 16;
   }

   public void follow(double x, double z) {
      int newWindowX = Math.floorDiv((int)Math.floor(x), 32) - 8;
      int newWindowZ = Math.floorDiv((int)Math.floor(z), 32) - 8;
      if (newWindowX != this.windowX || newWindowZ != this.windowZ) {
         int oldWindowX = this.windowX;
         int oldWindowZ = this.windowZ;
         this.windowX = newWindowX;
         this.windowZ = newWindowZ;

         for (int cellZ = newWindowZ; cellZ < newWindowZ + 16; cellZ++) {
            for (int cellX = newWindowX; cellX < newWindowX + 16; cellX++) {
               boolean inOldWindow = oldWindowX != Integer.MIN_VALUE && cellX >= oldWindowX && cellX < oldWindowX + 16 && cellZ >= oldWindowZ && cellZ < oldWindowZ + 16;
               if (!inOldWindow) {
                  this.uploads.add(key(cellX, cellZ));
               }
            }
         }
      }
   }

   public void resend() {
      if (this.windowX != Integer.MIN_VALUE) {
         for (int regionZ = this.windowZ; regionZ < this.windowZ + 16; regionZ++) {
            for (int regionX = this.windowX; regionX < this.windowX + 16; regionX++) {
               this.uploads.add(key(regionX, regionZ));
            }
         }
      }
   }

   public int windowX() {
      return this.windowX == Integer.MIN_VALUE ? Integer.MIN_VALUE : this.windowX * 32;
   }

   public int windowZ() {
      return this.windowZ == Integer.MIN_VALUE ? Integer.MIN_VALUE : this.windowZ * 32;
   }

   public boolean synced() {
      return this.windowX != Integer.MIN_VALUE && this.uploads.isEmpty();
   }

   public int upload(PaintGrid.PaintSink writer, int limit) {
      int count = 0;

      while (!this.uploads.isEmpty() && count < limit) {
         long packedKey = this.uploads.removeFirstLong();
         int regionX = keyX(packedKey);
         int regionZ = keyZ(packedKey);
         if (this.inWindow(regionX, regionZ)) {
            writer.write(regionX * 32 & 511, regionZ * 32 & 511, this.regions.get(packedKey));
            count++;
         }
      }

      return count;
   }

   public void sweep(int nowTick, int maxRemaining, int limit, double x, double z) {
      if (this.sweepAt >= this.sweepOrder.size()) {
         this.sweepOrder.clear();
         this.sweepOrder.addAll(this.regions.keySet());
         this.sweepAt = 0;
         if (this.regions.size() > 6000) {
            this.trim(x, z);
         }
      }

      int cap = maxRemaining <= 0 ? Integer.MAX_VALUE : maxRemaining;

      for (int i = 0; i < limit && this.sweepAt < this.sweepOrder.size(); i++) {
         long packedKey = this.sweepOrder.getLong(this.sweepAt++);
         byte[] pixels = this.regions.get(packedKey);
         if (pixels != null) {
            boolean dirty = false;
            boolean alive = false;

            for (int index = 0; index < pixels.length; index += 4) {
               int storedExpiry = (pixels[index] & 255) << 8 | pixels[index + 1] & 255;
               if (storedExpiry != 0) {
                  int remainingTicks = remaining(storedExpiry, nowTick);
                  if (remainingTicks <= 0) {
                     pixels[index] = pixels[index + 1] = pixels[index + 2] = pixels[index + 3] = 0;
                     dirty = true;
                  } else {
                     if (remainingTicks > cap) {
                        int newExpiry = expiry(nowTick + cap);
                        pixels[index] = (byte)(newExpiry >> 8);
                        pixels[index + 1] = (byte)newExpiry;
                        dirty = true;
                     }

                     alive = true;
                  }
               }
            }

            int regionX = keyX(packedKey);
            int regionZ = keyZ(packedKey);
            if (!alive) {
               this.regions.remove(packedKey);
               dirty = true;
            }

            if (dirty) {
               this.changed(regionX, regionZ);
            }
         }
      }
   }

   private void trim(double x, double z) {
      int centerX = Math.floorDiv((int)Math.floor(x), 32);
      int centerZ = Math.floorDiv((int)Math.floor(z), 32);
      long[] keys = this.regions.keySet().toLongArray();
      long[] distances = new long[keys.length];

      for (int i = 0; i < keys.length; i++) {
         long dx = keyX(keys[i]) - centerX;
         long dz = keyZ(keys[i]) - centerZ;
         distances[i] = dx * dx + dz * dz;
      }

      long[] sorted = distances.clone();
      Arrays.sort(sorted);
      long threshold = sorted[4500];

      for (int j = 0; j < keys.length; j++) {
         if (distances[j] > threshold) {
            this.regions.remove(keys[j]);
            this.changed(keyX(keys[j]), keyZ(keys[j]));
         }
      }

      this.sweepOrder.clear();
      this.sweepOrder.addAll(this.regions.keySet());
   }

   public void clear() {
      this.regions.clear();
      this.uploads.clear();
      this.sweepOrder.clear();
      this.sweepAt = 0;
      this.windowX = this.windowZ = Integer.MIN_VALUE;
   }

   public int regionCount() {
      return this.regions.size();
   }

   private static float smoothstep(float lowerEdge, float upperEdge, float distance) {
      float deltaDistance = Math.clamp((distance - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return deltaDistance * deltaDistance * (3.0F - 2.0F * deltaDistance);
   }

   @FunctionalInterface
   public interface PaintSink {
      void write(int x, int z, @Nullable byte[] pixels);
   }
}
