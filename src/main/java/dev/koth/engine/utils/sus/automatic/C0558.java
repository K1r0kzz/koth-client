package dev.koth.engine.utils.sus.automatic;

import java.util.ArrayList;
import java.util.List;

public final class C0558 {
   private double IIIllIiili;
   private static final double IIIllIilii = 0.8;
   private static final long IIIllIiiII = 50L;
   private static final double IIIllIilil = 0.99;
   private double IIIllIiilI;
   public static final int IIIllIilli = 16;
   public static final int IIIllIiIil = 1;
   public static final int IIIllIillI = 20;
   private final List<C1864> IIIllIiiIl = new ArrayList<>();
   public static final int IIIllIilll = 3;
   public static final double IIIllIilIl = 4.0;
   public static final long IIIllIilIi = 10000L;
   public static final int IIIllIiIiI = 0;
   private int IIIllIiiiI;
   public static final double IIIllIilII = 0.01;
   public static final int IIIllIiIii = 2;
   private static final double IIIllIiliI = 0.03;
   private boolean IIIllIiiIi;
   private double IIIllIiill;

   private C1864 IIii(long now) {
      long var9 = -3115759049181971446L;
      C1864 var3 = null;

      for (C1864 var5 : this.IIIllIiiIl) {
         if (var5.IIiillIlIlI != Long.MIN_VALUE && now - var5.IIiillIlIlI <= 10000L) {
            long var6 = Math.max(0L, Math.min(10000L, now - var5.IIiillIlIIi));
            var9 ^= ((long)((int)(var6 / 50L) + 20) << 32 ^ var9) & -4294967296L;
            if (IIIII(
               var5.IIiillIIilI,
               var5.IIiillIIill,
               var5.IIiillIIili,
               var5.IIiillIIiiI,
               var5.IIiillIIiil,
               var5.IIiillIIiii,
               var5.IIiillIlIII,
               (int)(var9 >>> 32),
               this.IIIllIiilI,
               this.IIIllIiill,
               this.IIIllIiili
            )) {
               if (!var5.IIiillIlIIl) {
                  return var5;
               }

               if (var3 == null) {
                  var3 = var5;
               }
            }
         }
      }

      return var3;
   }

   public int IIli() {
      return (int)Math.floor(this.IIIllIiili);
   }

   public int IIll() {
      return (int)Math.floor(this.IIIllIiill);
   }

   public int IIIi(long now) {
      if (!this.IIIllIiiIi) {
         return 0;
      } else {
         C1864 var3 = this.IIii(now);
         if (var3 == null) {
            this.IIIllIiiIi = false;
            return 1;
         } else if (!var3.IIiillIlIIl) {
            this.IIIllIiiIi = false;
            this.IIIllIiiIl.remove(var3);
            return 2;
         } else if (++this.IIIllIiiiI > 3) {
            this.IIIllIiiIi = false;
            return 1;
         } else {
            return 0;
         }
      }
   }

   public int IIlI() {
      return (int)Math.floor(this.IIIllIiilI);
   }

   private static double IIIIl(double x, double tz, double tx, double z, double y, double ty) {
      double var12 = x - z;
      double var14 = tz - y;
      double var16 = tx - ty;
      return var12 * var12 + var14 * var14 + var16 * var16;
   }

   private static double IIIIi(double z0, double ty, double y0, double y1, double x1, double tx, double z1, double x0, double tz) {
      double var18 = y1 - z0;
      double var20 = x1 - ty;
      double var22 = tx - y0;
      double var24 = var18 * var18 + var20 * var20 + var22 * var22;
      double var26 = var24 <= 0.0 ? 0.0 : ((z1 - z0) * var18 + (x0 - ty) * var20 + (tz - y0) * var22) / var24;
      var26 = Math.max(0.0, Math.min(1.0, var26));
      return IIIIl(z0 + var18 * var26, ty + var20 * var26, y0 + var22 * var26, z1, x0, tz);
   }

   public void IIil() {
      this.IIIllIiiIl.clear();
      this.IIIllIiiIi = false;
      this.IIIllIiiiI = 0;
   }

   public boolean IIII() {
      if (this.IIIllIiiIi) {
         return true;
      } else {
         for (C1864 var2 : this.IIIllIiiIl) {
            if (var2.IIiillIlIIl && var2.IIiillIlIlI == var2.IIiillIlIIi) {
               return true;
            }
         }

         return false;
      }
   }

   public void IIi(long now) {
      this.IIIllIiiIl.removeIf(nowxx -> now - nowxx.IIiillIlIIi > 10000L || !nowxx.IIiillIlIIl && nowxx.IIiillIlIlI == Long.MIN_VALUE);
   }

   public void IIl(int vy, double water, double y, double vx, double z, double x, double now, boolean vz, long id) {
      C1864 var17 = null;

      for (C1864 var19 : this.IIIllIiiIl) {
         if (var19.IIiillIIiIi == vy) {
            var17 = var19;
            break;
         }
      }

      if (var17 == null) {
         if (this.IIIllIiiIl.size() >= 16) {
            this.IIIllIiiIl.remove(0);
         }

         var17 = new C1864(vy);
         this.IIIllIiiIl.add(var17);
      }

      var17.IIiillIIilI = water;
      var17.IIiillIIill = y;
      var17.IIiillIIili = vx;
      var17.IIiillIIiiI = z;
      var17.IIiillIIiil = x;
      var17.IIiillIIiii = now;
      var17.IIiillIlIII = vz;
      var17.IIiillIlIIl = true;
      var17.IIiillIlIIi = id;
      if (!vz && z * z + x * x + now * now > 0.01) {
         var17.IIiillIlIlI = id;
      }
   }

   public void III() {
      for (C1864 var2 : this.IIIllIiiIl) {
         var2.IIiillIlIIl = false;
      }
   }

   public void IIIl(double z, double y, double x) {
      this.IIIllIiiIi = true;
      this.IIIllIiilI = z;
      this.IIIllIiill = y;
      this.IIIllIiili = x;
      this.IIIllIiiiI = 0;
   }

   static boolean IIIII(double z, double vy, double x, double tx, double water, double ticks, boolean y, int vx, double tz, double ty, double vz) {
      long var31 = 5064590304357284599L;
      double var20 = 16.0;
      if (IIIIl(z, vy, x, tz, ty, vz) <= var20) {
         return true;
      } else {
         double var22 = y ? 0.8 : 0.99;

         for (long var34 = var31 ^ (0L ^ var31) & -4294967296L; (int)(var34 >>> 32) < vx; var34 += 4294967296L) {
            double var33 = water - 0.03;
            tx *= var22;
            water = var33 * var22;
            ticks *= var22;
            double var25 = z + tx;
            double var27 = vy + water;
            double var29 = x + ticks;
            if (IIIIi(z, vy, x, var25, var27, var29, tz, ty, vz) <= var20) {
               return true;
            }

            z = var25;
            vy = var27;
            x = var29;
            if (water < 0.0 && var27 < ty - 4.0) {
               return false;
            }
         }

         return false;
      }
   }

   public int IIiI() {
      return this.IIIllIiiIl.size();
   }
}
