package dev.koth.engine.utils.sus.automatic;

public final class C1750 {
   private boolean IIiilliIIli;
   private int IIiillliiiI = -1;
   public static final double IIiillliiIl = 16.0;
   private int IIiillliiil;
   private double IIiilliIlll;
   private boolean IIiilliIIil;
   private long IIiilliIIlI;
   public static final long IIiillliiII = 30000L;
   public static final int IIiillliiIi = 100;
   private int IIiilliIIIl;
   public static final double IIiillliili = 4.0;
   private boolean IIiilliIIiI;
   public static final long IIiillliill = 2000L;
   private double IIiilliIlII;
   private double IIiilliIlil;
   private double IIiilliIliI;
   private int IIiillliiii = -1;
   private boolean IIiilliIIii;
   private double IIiilliIlii;
   private double IIiilliIiII;
   private double IIiilliIlli;
   private long IIiilliIIIi;
   private double IIiilliIlIl;
   private double IIiilliIllI;
   private double IIiilliIiIl;
   private boolean IIiilliIIll;
   private int IIiilliIIII = -1;
   public static final int IIiillliilI = 2;
   private double IIiilliIlIi;

   public boolean IIli() {
      return this.IIiilliIIiI;
   }

   public boolean IIIl(String timeMs, long conn, int command) {
      long var7 = 6052375730801726449L;
      String var5 = C0072.IIlI(timeMs);
      var7 ^= ((long)C0072.IIil(var5) << 32 ^ var7) & -4294967296L;
      if ((int)(var7 >>> 32) < 0) {
         return false;
      } else if ((int)(var7 >>> 32) == 0 && "team".equals(var5) && !"home".equals(C0072.IIll(timeMs))) {
         return false;
      } else {
         this.IIiilliIIII = (int)(var7 >>> 32);
         this.IIiilliIIIi = conn;
         this.IIiilliIIIl = command;
         this.IIiilliIIii = this.IIiilliIIll;
         this.IIiilliIiII = this.IIiilliIlII;
         this.IIiilliIiIl = this.IIiilliIlIi;
         return true;
      }
   }

   public C0786 IIil(double now, double z, double y, long conn, int x) {
      long var13 = 3218429929499170415L;
      this.IIiilliIIil = false;
      if (this.IIiillliiiI >= 0) {
         this.IIiilliIIiI = false;
         if (this.IIiillliiii > 0) {
            this.IIiillliiii--;
         }

         if (this.IIiillliiii != 0 && ++this.IIiillliiil < 100) {
            return null;
         } else {
            var13 ^= ((long)this.IIIIl(conn, x, this.IIiilliIIll ? this.IIiilliIlII : now, this.IIiilliIIll ? this.IIiilliIlIi : y, conn) << 32 ^ var13)
               & -4294967296L;
            var13 ^= (((int)(var13 >>> 32) >= 0 ? (int)(var13 >>> 32) : (this.IIiillliiiI == 3 && !this.IIiilliIIli ? 6 : this.IIiillliiiI)) ^ var13)
               & 4294967295L;
            C0786 var12 = IIIll(
               this.IIiilliIIll ? this.IIiilliIlII : now,
               this.IIiilliIIll ? this.IIiilliIlIl : z,
               this.IIiilliIIll ? this.IIiilliIlIi : y,
               now,
               z,
               y,
               (int)var13,
               conn
            );
            this.IIiillliiiI = -1;
            this.IIiillliiii = -1;
            this.IIiillliiil = 0;
            this.IIiilliIIli = false;
            this.IIIlI(now, z, y);
            return var12;
         }
      } else {
         C0786 var10 = null;
         if (this.IIiilliIIll && (Math.abs(now - this.IIiilliIlII) > 16.0 || Math.abs(z - this.IIiilliIlIl) > 16.0 || Math.abs(y - this.IIiilliIlIi) > 16.0)) {
            if (this.IIiilliIIiI) {
               var10 = this.IIIII(false, conn, x);
            }

            this.IIiilliIIiI = true;
            this.IIiilliIIil = true;
            this.IIiilliIllI = this.IIiilliIlII;
            this.IIiilliIlll = this.IIiilliIlIl;
            this.IIiilliIlli = this.IIiilliIlIi;
            this.IIiilliIliI = now;
            this.IIiilliIlil = z;
            this.IIiilliIlii = y;
            this.IIiilliIIlI = conn;
         }

         this.IIIlI(now, z, y);
         return var10;
      }
   }

   public void IIl() {
      if (this.IIiillliiiI != 2) {
         this.IIIIi(3);
      }
   }

   public void IIlI() {
      this.IIiilliIIll = false;
      this.IIiilliIIiI = false;
      this.IIiilliIIil = false;
      this.IIiilliIIli = false;
   }

   public void IIIi() {
      this.IIiilliIIiI = false;
      if (this.IIiillliiiI < 0) {
         this.IIIIi(6);
      }
   }

   public boolean IIll() {
      return this.IIiillliiiI >= 0;
   }

   public C0786 IIii(boolean now, long ownPearl, int conn) {
      return this.IIiilliIIiI && this.IIiillliiiI < 0 ? this.IIIII(now, ownPearl, conn) : null;
   }

   public void III() {
      this.IIIIi(2);
   }

   public boolean IIiI() {
      return this.IIiilliIIil;
   }

   private void IIIIi(int cause) {
      this.IIiillliiiI = cause;
      this.IIiillliiil = 0;
      this.IIiillliiii = -1;
   }

   public void IIi() {
      if (this.IIiillliiiI >= 0 && this.IIiillliiii < 0) {
         this.IIiillliiii = 2;
      }
   }

   private int IIIIl(long fx, int now, double jumpMs, double fz, long conn) {
      long var16 = 2152761765298062772L;
      if (this.IIiilliIIII < 0) {
         return -1;
      } else {
         var16 ^= ((long)this.IIiilliIIII << 32 ^ var16) & -4294967296L;
         var16 ^= ((fx - this.IIiilliIIIi <= 30000L && this.IIiilliIIIl == now ? 1 : 0) ^ var16) & 4294967295L;
         this.IIiilliIIII = -1;
         if ((int)var16 == 0) {
            return -1;
         } else {
            if (((int)(var16 >>> 32) == 0 || (int)(var16 >>> 32) == 1) && this.IIiilliIIii && conn - this.IIiilliIIIi > 2000L) {
               double var12 = jumpMs - this.IIiilliIiII;
               double var14 = fz - this.IIiilliIiIl;
               if (var12 * var12 + var14 * var14 > 16.0) {
                  return -1;
               }
            }

            return (int)(var16 >>> 32);
         }
      }
   }

   private static C0786 IIIll(double fz, double ty, double fx, double timeMs, double tz, double cause, int fy, long tx) {
      return new C0786(IIIli(fz), IIIli(ty), IIIli(fx), IIIli(timeMs), IIIli(tz), IIIli(cause), fy, tx, "");
   }

   private void IIIlI(double y, double z, double x) {
      this.IIiilliIlII = y;
      this.IIiilliIlIl = z;
      this.IIiilliIlIi = x;
      this.IIiilliIIll = true;
   }

   public void IIII() {
      this.IIiilliIIli = true;
   }

   private static int IIIli(double v) {
      return (int)Math.floor(v);
   }

   private C0786 IIIII(boolean ownPearl, long conn, int now) {
      long var7 = -2605502919121570098L;
      this.IIiilliIIiI = false;
      if (ownPearl) {
         var7 ^= (21474836480L ^ var7) & -4294967296L;
      } else {
         var7 ^= (this.IIIIl(conn, now, this.IIiilliIllI, this.IIiilliIlli, this.IIiilliIIlI) ^ var7) & 4294967295L;
         var7 ^= ((long)((int)var7 >= 0 ? (int)var7 : 6) << 32 ^ var7) & -4294967296L;
      }

      return IIIll(
         this.IIiilliIllI, this.IIiilliIlll, this.IIiilliIlli, this.IIiilliIliI, this.IIiilliIlil, this.IIiilliIlii, (int)(var7 >>> 32), this.IIiilliIIlI
      );
   }
}
