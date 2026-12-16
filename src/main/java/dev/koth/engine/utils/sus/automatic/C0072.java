package dev.koth.engine.utils.sus.automatic;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectBidirectionalIterator;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class C0072 {
   public static final int IIIIiIilIiI = 1;
   private static final int IIIIiIiiliI = 2;
   private static final int IIIIiIiiili = 16;
   public static final int IIIIiIilIii = 3;
   public static final long IIIIiIiliii = 300000L;
   public static final int IIIIiIililI = 128;
   public static final int IIIIiIiliII = 16;
   public static final int IIIIiIiliIi = 1024;
   private static final int IIIIiIiilIi = 32;
   private static final int IIIIiIiillI = 4;
   private static final int IIIIilIIIlI = 2;
   private static final int IIIIiIiilIl = 1024;
   public static final String IIIIiIillii = "friend's base";
   private static final int IIIIiIiilii = 4;
   public static final int IIIIiIilill = 8;
   private static final int IIIIiIiilII = 64;
   public static final int IIIIiIilIil = 2;
   public static final long IIIIiIiiIll = 30000L;
   public static final int IIIIiIillIl = 5;
   public static final long IIIIiIiiIII = 120000L;
   private C1447 IIIIilIIIli;
   private static final int IIIIilIIIII = 256;
   public static final int IIIIiIillIi = 6;
   public static final int IIIIiIilIli = 0;
   private static final int IIIIiIiilil = 3;
   public static final String IIIIiIilliI = "you teleported here";
   public static final String IIIIiIillli = "you live here";
   private static final int IIIIiIiilli = 1;
   private static final int IIIIiIiilll = 0;
   public static final int IIIIiIiliiI = 8;
   public static final long IIIIiIiiIiI = 600000L;
   private static final int IIIIiIiiiil = 64;
   public static final int IIIIiIilili = 64;
   private static final int IIIIiIiiiII = 5;
   public static final long IIIIiIiiIil = 300000L;
   private static final long IIIIiIiiIii = 360000L;
   public static final long IIIIiIiiIli = 1000L;
   private static final int IIIIilIIIIi = 1;
   private boolean IIIIilIIIil;
   private static final int IIIIiIiiill = 8;
   public static final String IIIIiIillll = "yours";
   private static final int IIIIiIiiiIl = 1;
   private static final int IIIIiIiiilI = 4;
   public static final long IIIIiIiliil = 60000L;
   public static final int IIIIiIiliIl = 64;
   public static final long IIIIiIiiIlI = 10000L;
   public static final long IIIIiIiiIIl = 21600000L;
   private C0786 IIIIilIIIiI;
   public static final String IIIIiIilllI = "marked";
   private static final int IIIIiIiiiii = 128;
   private boolean IIIIilIIIii;
   public static final String IIIIiIillil = "seen up close";
   private static final int IIIIiIiiiIi = 2;
   public static final C0072 IIIIiIilIll = new C0072();
   private static final int IIIIilIIIIl = 0;
   private static final int IIIIiIiiiiI = 32;
   public static final int IIIIiIillII = 4;
   public static final long IIIIiIiiIIi = 600000L;
   private final LinkedHashMap<String, C1447> IIIIilIIIll = new LinkedHashMap<>();

   private C0916 IIIliI(C1447 sy, int maxTier, int sx, int now, int sz, long p) {
      long var8 = III(maxTier, sx, now);
      C0916 var10 = (C0916)sy.IIlliillII.getAndMoveToLast(var8);
      if (var10 != null) {
         return var10;
      } else if (sy.IIlliillII.size() >= 1024 && !IIIlil(sy, sz, p)) {
         return null;
      } else {
         var10 = new C0916(maxTier, sx, now);
         sy.IIlliillII.put(var8, var10);
         return var10;
      }
   }

   private static int IIIiII(String level) {
      long var3 = -3764343495111255729L;
      if (level == null) {
         return 1;
      } else {
         var3 ^= (-4294967296L ^ var3) & -4294967296L;
         switch (level.hashCode()) {
            case -1266283874:
               if (level.equals("friend")) {
                  var3 ^= (17179869184L ^ var3) & -4294967296L;
               }
               break;
            case -1081306068:
               if (level.equals("marked")) {
                  var3 ^= (0L ^ var3) & -4294967296L;
               }
               break;
            case -979797550:
               if (level.equals("proven")) {
                  var3 ^= (8589934592L ^ var3) & -4294967296L;
               }
               break;
            case -891980137:
               if (level.equals("strong")) {
                  var3 ^= (12884901888L ^ var3) & -4294967296L;
               }
               break;
            case -804109473:
               if (level.equals("confirmed")) {
                  var3 ^= (4294967296L ^ var3) & -4294967296L;
               }
         }
         return switch ((int)(var3 >>> 32)) {
            case 0, 1 -> 4;
            case 2, 3 -> 3;
            case 4 -> 2;
            default -> 1;
         };
      }
   }

   public synchronized int IIiii() {
      return this.IIIIilIIIll.size();
   }

   public static int IIl(long k) {
      return (int)(k >> 42);
   }

   private int IIlIii(C1447 sy, int now, int sz, int sx, long p) {
      long var12 = 3960665178868913267L;
      long var14 = 8688225914544095405L;
      var12 ^= (0L ^ var12) & -4294967296L;

      for (var12 ^= ~var12 & 4294967295L; (int)var12 <= 1; var12 ^= (var12 ^ var12 + 1L) & 4294967295L) {
         var14 ^= (-4294967296L ^ var14) & -4294967296L;

         while ((int)(var14 >>> 32) <= 1) {
            for (var14 ^= ~var14 & 4294967295L; (int)var14 <= 1; var14 ^= (var14 ^ var14 + 1L) & 4294967295L) {
               C0916 var11 = (C0916)sy.IIlliillII.get(III(now + (int)var12, sz + (int)(var14 >>> 32), sx + (int)var14));
               if (var11 != null && var11.IIIIIilillii != 0L && p - var11.IIIIIilillii < 21600000L && !this.IIlIIi(var11, p) && !IIiIil(var11, p)) {
                  var11.IIIIIilillii = 0L;
                  var12 += 4294967296L;
               }
            }

            var14 += 4294967296L;
         }
      }

      if ((int)(var12 >>> 32) > 0) {
         this.IIIIilIIIii = true;
      }

      return (int)(var12 >>> 32);
   }

   public static boolean IIIl(int cause) {
      return cause == 0 || cause == 1 || cause == 2 || cause == 3;
   }

   public C0072() {
      this.IIIIilIIIiI = C0786.IIlIliiIllI;
   }

   private boolean IIllII(C1447 p, C0916 s) {
      long var9 = 4536095400393129297L;
      long var11 = -7185660057599052299L;
      long var3 = s.IIIIIilililI - 120000L;
      var9 ^= (-4294967296L ^ var9) & -4294967296L;

      while ((int)(var9 >>> 32) <= 1) {
         for (var9 ^= ~var9 & 4294967295L; (int)var9 <= 1; var9 ^= (var9 ^ var9 + 1L) & 4294967295L) {
            for (var11 ^= (-4294967296L ^ var11) & -4294967296L; (int)(var11 >>> 32) <= 1; var11 += 4294967296L) {
               C0916 var8 = (C0916)p.IIlliillII.get(III(s.IIIIIililIli + (int)(var9 >>> 32), s.IIIIIililIiI + (int)var9, s.IIIIIililIil + (int)(var11 >>> 32)));
               if (var8 != null && var8.IIIIIililill != 0L && var8.IIIIIililill >= var3) {
                  return true;
               }
            }
         }

         var9 += 4294967296L;
      }

      return false;
   }

   private static C0569 IIiIli(C0916 now, long s) {
      if ((now.IIIIIililIii & 64) != 0) {
         return C0569.IIIliIIIil;
      } else if (IIillI(now, s)) {
         return C0569.IIIliIIIiI;
      } else if (IIilIi(now, s)) {
         return C0569.IIIliIIIli;
      } else if (IIilIl(now, s)) {
         return C0569.IIIliIIIll;
      } else if (IIiIii(now, s)) {
         return C0569.IIIliIIIlI;
      } else if (IIilII(now, s)) {
         return C0569.IIIliIIIIi;
      } else {
         return IIiIiI(now, s) ? C0569.IIIliIIIIl : C0569.IIIliIIIII;
      }
   }

   private static int[] IIllil(int anchor, int lo, int hi) {
      long var8 = -206296240231522724L;
      long var10 = -3436416066272456107L;
      long var12 = -9140462725724894719L;
      var8 ^= ((long)(anchor >> 4) << 32 ^ var8) & -4294967296L;
      var8 ^= (lo >> 4 ^ var8) & 4294967295L;
      if ((int)var8 - (int)(var8 >>> 32) + 1 <= 8) {
         return new int[]{anchor, lo};
      } else {
         var10 ^= ((long)(IIllli(hi, anchor, lo) >> 4) << 32 ^ var10) & -4294967296L;
         var10 ^= ((int)(var10 >>> 32) - 4 ^ var10) & 4294967295L;
         if ((int)var10 < (int)(var8 >>> 32)) {
            var10 ^= ((int)(var8 >>> 32) ^ var10) & 4294967295L;
         }

         var12 ^= ((long)((int)var10 + 8 - 1) << 32 ^ var12) & -4294967296L;
         if ((int)(var12 >>> 32) > (int)var8) {
            var12 ^= ((long)((int)var8) << 32 ^ var12) & -4294967296L;
            var10 ^= ((int)(var12 >>> 32) - 8 + 1 ^ var10) & 4294967295L;
         }

         return new int[]{Math.max(anchor, (int)var10 << 4), Math.min(lo, ((int)(var12 >>> 32) << 4) + 15)};
      }
   }

   public static int IIil(String root) {
      long var3 = -3198376094237712841L;
      if (root == null) {
         return -1;
      } else {
         var3 ^= (-4294967296L ^ var3) & -4294967296L;
         switch (root.hashCode()) {
            case -1360201941:
               if (root.equals("teleport")) {
                  var3 ^= (42949672960L ^ var3) & -4294967296L;
               }
               break;
            case -1124509995:
               if (root.equals("tpahere")) {
                  var3 ^= (68719476736L ^ var3) & -4294967296L;
               }
               break;
            case -504760700:
               if (root.equals("tpaccept")) {
                  var3 ^= (64424509440L ^ var3) & -4294967296L;
               }
               break;
            case 3708:
               if (root.equals("tp")) {
                  var3 ^= (38654705664L ^ var3) & -4294967296L;
               }
               break;
            case 96486:
               if (root.equals("afk")) {
                  var3 ^= (30064771072L ^ var3) & -4294967296L;
               }
               break;
            case 113262:
               if (root.equals("rtp")) {
                  var3 ^= (0L ^ var3) & -4294967296L;
               }
               break;
            case 115045:
               if (root.equals("tpa")) {
                  var3 ^= (60129542144L ^ var3) & -4294967296L;
               }
               break;
            case 115062:
               if (root.equals("tpr")) {
                  var3 ^= (12884901888L ^ var3) & -4294967296L;
               }
               break;
            case 3015911:
               if (root.equals("back")) {
                  var3 ^= (34359738368L ^ var3) & -4294967296L;
               }
               break;
            case 3208415:
               if (root.equals("home")) {
                  var3 ^= (47244640256L ^ var3) & -4294967296L;
               }
               break;
            case 3555933:
               if (root.equals("team")) {
                  var3 ^= (55834574848L ^ var3) & -4294967296L;
               }
               break;
            case 3641992:
               if (root.equals("warp")) {
                  var3 ^= (17179869184L ^ var3) & -4294967296L;
               }
               break;
            case 3649482:
               if (root.equals("wild")) {
                  var3 ^= (4294967296L ^ var3) & -4294967296L;
               }
               break;
            case 99460980:
               if (root.equals("homes")) {
                  var3 ^= (51539607552L ^ var3) & -4294967296L;
               }
               break;
            case 109638523:
               if (root.equals("spawn")) {
                  var3 ^= (25769803776L ^ var3) & -4294967296L;
               }
               break;
            case 110584555:
               if (root.equals("tpyes")) {
                  var3 ^= (73014444032L ^ var3) & -4294967296L;
               }
               break;
            case 112901867:
               if (root.equals("warps")) {
                  var3 ^= (21474836480L ^ var3) & -4294967296L;
               }
               break;
            case 250400383:
               if (root.equals("randomtp")) {
                  var3 ^= (8589934592L ^ var3) & -4294967296L;
               }
         }
         return switch ((int)(var3 >>> 32)) {
            case 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10 -> 4;
            case 11, 12, 13 -> 0;
            case 14, 15, 16, 17 -> 1;
            default -> -1;
         };
      }
   }

   private boolean IIiIlI(C1447 s, C0916 now, long p) {
      long var9 = 7489554321416358178L;
      long var11 = 6783821287138861407L;
      var9 ^= (-4294967296L ^ var9) & -4294967296L;

      while ((int)(var9 >>> 32) <= 1) {
         for (var9 ^= ~var9 & 4294967295L; (int)var9 <= 1; var9 ^= (var9 ^ var9 + 1L) & 4294967295L) {
            for (var11 ^= (-4294967296L ^ var11) & -4294967296L; (int)(var11 >>> 32) <= 1; var11 += 4294967296L) {
               C0916 var8 = (C0916)s.IIlliillII
                  .get(III(now.IIIIIililIli + (int)(var9 >>> 32), now.IIIIIililIiI + (int)var9, now.IIIIIililIil + (int)(var11 >>> 32)));
               if (var8 != null && ((var8.IIIIIililIii & 64) != 0 || IIilIi(var8, p) || IIiIil(var8, p))) {
                  return true;
               }
            }
         }

         var9 += 4294967296L;
      }

      return IIIlIl(s, now.IIIIIililIli, now.IIIIIililIiI, now.IIIIIililIil, p);
   }

   private static boolean IIillI(C0916 s, long now) {
      return (s.IIIIIililIii & 32) != 0 && !C1387.IIl("confirmed", s.IIIIIililliI, now);
   }

   private boolean IIlIll(C1447 p, C0916 s, long now) {
      if (IIiIil(s, now)) {
         return true;
      } else {
         return !IIiIiI(s, now) && !IIilII(s, now) ? false : !this.IIIili(p, s.IIIIIililIli, s.IIIIIililIiI, s.IIIIIililIil, now) || this.IIIill(s, now);
      }
   }

   public synchronized String IIIll() {
      return this.IIIIilIIIli == null ? "" : this.IIIIilIIIli.IIlliilIii;
   }

   public static String IIlI(String command) {
      long var4 = 7980500843737963411L;
      String var1 = IIiI(command);
      var4 ^= ((long)var1.indexOf(32) << 32 ^ var4) & -4294967296L;
      if ((int)(var4 >>> 32) >= 0) {
         var1 = var1.substring(0, (int)(var4 >>> 32));
      }

      var4 ^= (var1.lastIndexOf(58) ^ var4) & 4294967295L;
      if ((int)var4 >= 0) {
         var1 = var1.substring((int)var4 + 1);
      }

      if (var1.length() > 32) {
         var1 = var1.substring(0, 32);
      }

      return var1.toLowerCase(Locale.ROOT);
   }

   private static boolean IIIlil(C1447 maxTier, int p, long now) {
      long var10 = 7775134891831065770L;
      long var4 = 0L;
      var10 ^= ((long)(Math.min(p, 4) + 1) << 32 ^ var10) & -4294967296L;
      ObjectBidirectionalIterator var7 = maxTier.IIlliillII.long2ObjectEntrySet().iterator();

      while (var7.hasNext()) {
         Entry var8 = (Entry)var7.next();
         var10 ^= (IIIlii((C0916)var8.getValue(), now) ^ var10) & 4294967295L;
         if ((int)var10 < (int)(var10 >>> 32)) {
            var10 ^= ((long)((int)var10) << 32 ^ var10) & -4294967296L;
            var4 = var8.getLongKey();
            if ((int)var10 == 0) {
               break;
            }
         }
      }

      if ((int)(var10 >>> 32) > Math.min(p, 4)) {
         return false;
      } else {
         maxTier.IIlliillII.remove(var4);
         return true;
      }
   }

   public synchronized int IIiil() {
      return this.IIIIilIIIli == null ? 0 : this.IIIIilIIIli.IIlliillIl.size();
   }

   public synchronized String IIIIIi(long now) {
      ArrayList var3 = new ArrayList();

      for (C1447 var5 : this.IIIIilIIIll.values()) {
         C1074 var6 = new C1074(var5.IIlliilIii);
         ObjectIterator var7 = var5.IIlliillII.values().iterator();

         while (var7.hasNext()) {
            C0916 var8 = (C0916)var7.next();
            if ((var8.IIIIIililIii & 64) != 0) {
               var6.IIIIlIIIIli.add(IIIllI(var8, var8.IIIIIilillil, "marked"));
            }

            if ((var8.IIIIIililIii & 32) != 0) {
               var6.IIIIlIIIIli.add(IIIllI(var8, var8.IIIIIililliI, "confirmed"));
            }

            if ((var8.IIIIIililIii & 8) != 0) {
               var6.IIIIlIIIIli.add(IIIllI(var8, var8.IIIIIilillli, (var8.IIIIIililIii & 16) != 0 ? "strong" : "proven"));
            }

            if ((var8.IIIIIililIii & 4) != 0) {
               var6.IIIIlIIIIli.add(IIIllI(var8, var8.IIIIIilillll, "friend"));
            }

            if (var8.IIIIIilillii != 0L) {
               var6.IIIIlIIIIli.add(IIIllI(var8, var8.IIIIIilillii, "lived"));
            }
         }

         for (C1668 var10 : var5.IIlliillIl) {
            if (var10.IIillIlIiIl != 0) {
               var6.IIIIlIIIIiI
                  .add(
                     new C1491(
                        var10.IIillIlIlll,
                        var10.IIillIlIlli,
                        var10.IIillIlIliI,
                        var10.IIillIlIlil,
                        var10.IIillIlIlii,
                        var10.IIillIlIiII,
                        var10.IIillIlIiIi,
                        var10.IIillIlIiIl == 2 ? "away" : "confirmed"
                     )
                  );
            }
         }

         if (!var6.III()) {
            var3.add(var6);
         }
      }

      return C1387.IIIl(var3, now);
   }

   private boolean IIIili(C1447 sz, int sx, int p, int now, long sy) {
      long var10 = 5500417107099975218L;
      long var12 = -6376167493200260701L;
      var10 ^= ((long)(sx << 4) << 32 ^ var10) & -4294967296L;
      var10 ^= (p << 4 ^ var10) & 4294967295L;
      var12 ^= ((long)(now << 4) << 32 ^ var12) & -4294967296L;
      return IIIiiI(sz, (int)(var10 >>> 32), (int)var10, (int)(var12 >>> 32), (int)(var10 >>> 32) + 15, (int)var10 + 15, (int)(var12 >>> 32) + 15, sy);
   }

   private boolean IIlIIi(C0916 now, long s) {
      return (now.IIIIIililIii & 64) != 0 || IIillI(now, s) || IIilIi(now, s);
   }

   public synchronized void IIllI(int x, int y, int z, long now) {
      C1447 var6 = this.IIIIilIIIli;
      if (var6 != null) {
         C0916 var7 = this.IIIliI(var6, x >> 4, y >> 4, z >> 4, 1, now);
         if (var7 != null) {
            this.IIlIil(var6, var7, now);
         }
      }
   }

   public synchronized void IIlIi(int y, int x, int z, long now) {
      C1447 var6 = this.IIIIilIIIli;
      if (var6 != null) {
         C0916 var7 = this.IIIliI(var6, y >> 4, x >> 4, z >> 4, 1, now);
         if (var7 != null) {
            this.IIlIil(var6, var7, now);
            if (var7.IIIIIilillII < Integer.MAX_VALUE) {
               var7.IIIIIilillII++;
            }

            if ((var7.IIIIIililIii & 2) != 0 && !IIillI(var7, now) && var7.IIIIIilillII >= 8 && this.IIiIlI(var6, var7, now)) {
               this.IIIilI(var6, var7, now, "placed");
            }
         }
      }
   }

   private int IIllIl(C1447 p, int x1, int x0, int y0, int y1, int z1, int z0, long now) {
      long var23 = 3603975198346177508L;
      long var25 = -2736207971154548315L;
      long var27 = -776796345022034028L;
      long var29 = -5383848351452943395L;
      long var31 = -7788219871299413377L;
      var23 ^= ((long)(x1 >> 4) << 32 ^ var23) & -4294967296L;
      var23 ^= (x0 >> 4 ^ var23) & 4294967295L;
      var25 ^= ((long)(y0 >> 4) << 32 ^ var25) & -4294967296L;
      var25 ^= (y1 >> 4 ^ var25) & 4294967295L;
      var27 ^= ((long)(z1 >> 4) << 32 ^ var27) & -4294967296L;
      var27 ^= (z0 >> 4 ^ var27) & 4294967295L;
      long var16 = (long)((int)var25 - (int)(var23 >>> 32) + 1) * ((int)(var27 >>> 32) - (int)var23 + 1) * ((int)var27 - (int)(var25 >>> 32) + 1);
      var29 ^= (0L ^ var29) & -4294967296L;
      if (var16 <= 64L) {
         for (var29 ^= ((int)(var23 >>> 32) ^ var29) & 4294967295L; (int)var29 <= (int)var25; var29 ^= (var29 ^ var29 + 1L) & 4294967295L) {
            var31 ^= ((long)((int)var23) << 32 ^ var31) & -4294967296L;

            while ((int)(var31 >>> 32) <= (int)(var27 >>> 32)) {
               for (var31 ^= ((int)(var25 >>> 32) ^ var31) & 4294967295L; (int)var31 <= (int)var27; var31 ^= (var31 ^ var31 + 1L) & 4294967295L) {
                  C0916 var22 = (C0916)p.IIlliillII.get(III((int)var29, (int)(var31 >>> 32), (int)var31));
                  if (var22 != null && this.IIllIi(var22, now)) {
                     var29 += 4294967296L;
                  }
               }

               var31 += 4294967296L;
            }
         }
      } else {
         ObjectIterator var19 = p.IIlliillII.values().iterator();

         while (var19.hasNext()) {
            C0916 var20 = (C0916)var19.next();
            if (var20.IIIIIililIli >= (int)(var23 >>> 32)
               && var20.IIIIIililIli <= (int)var25
               && var20.IIIIIililIiI >= (int)var23
               && var20.IIIIIililIiI <= (int)(var27 >>> 32)
               && var20.IIIIIililIil >= (int)(var25 >>> 32)
               && var20.IIIIIililIil <= (int)var27
               && this.IIllIi(var20, now)) {
               var29 += 4294967296L;
            }
         }
      }

      return (int)(var29 >>> 32);
   }

   private static C0628 IIIllI(C0916 ms, long level, String s) {
      return new C0628(ms.IIIIIililIli, ms.IIIIIililIiI, ms.IIIIIililIil, level, s);
   }

   public static String IIli(String command) {
      String var1 = IIlI(command);
      if (!IIii(var1) && IIil(var1) != 0) {
         return var1;
      } else {
         String var2 = IIll(command);
         return var2.isEmpty() ? var1 : var1 + " " + var2;
      }
   }

   public synchronized int IIIIll(String text, long now) {
      long var5 = -2286490868873447718L;
      var5 ^= ((long)this.IIIIil(C1387.IIlI(text, now), true, now) << 32 ^ var5) & -4294967296L;
      if ((int)(var5 >>> 32) > 0) {
         this.IIIIilIIIii = true;
      }

      return (int)(var5 >>> 32);
   }

   public synchronized boolean IIIIII() {
      long var2 = 5129024863681533177L;
      var2 ^= ((this.IIIIilIIIii ? 1L : 0L) << 32 ^ var2) & -4294967296L;
      this.IIIIilIIIii = false;
      return (int)(var2 >>> 32) != 0;
   }

   private void IIIilI(C1447 now, C0916 s, long p, String why) {
      long var10 = -8740062780654866064L;
      long var12 = 8027849333616825383L;
      if (!this.IIIili(now, s.IIIIIililIli, s.IIIIIililIiI, s.IIIIIililIil, p) || this.IIIill(s, p)) {
         var10 ^= ((long)(!IIillI(s, p) ? 1 : 0) << 32 ^ var10) & -4294967296L;
         s.IIIIIililIii |= 32;
         s.IIIIIililliI = p;
         this.IIIIilIIIii = true;
         if ((int)(var10 >>> 32) != 0) {
            var10 ^= (s.IIIIIililIli << 4 ^ var10) & 4294967295L;
            var12 ^= ((long)(s.IIIIIililIiI << 4) << 32 ^ var12) & -4294967296L;
            var12 ^= (s.IIIIIililIil << 4 ^ var12) & 4294967295L;
            this.IIliii(now, (int)var10, (int)(var12 >>> 32), (int)var12, (int)var10 + 15, (int)(var12 >>> 32) + 15, (int)var12 + 15, this.IIIill(s, p), p);
         }
      }
   }

   private static void IIlilI(C1668 life, int b) {
      life.IIillIlIilI = b == 0;
      life.IIillIlIill = b == 1;
   }

   private static boolean IIilIl(C0916 now, long s) {
      return (now.IIIIIililIii & 4) != 0 && !C1387.IIl("friend", now.IIIIIilillll, s);
   }

   public synchronized C0569 IIili(int z, int x, int now, long y) {
      return this.IIiIIi(this.IIIIilIIIli, z, x, now, z, x, now, y, false, true);
   }

   private static boolean IIIiii(C1447 z1, int p, int x0, int after, int y0, int until, int y1, long now, long x1, long z0) {
      for (C1668 var14 : z1.IIlliillIl) {
         if (var14.IIillIlIiIl == 2
            && var14.IIillIlIiIi > now
            && var14.IIillIlIiIi <= x1
            && !C1387.IIl("away", var14.IIillIlIiIi, z0)
            && var14.III(p - 16, x0 - 16, after - 16, y0 + 16, until + 16, y1 + 16)) {
            return true;
         }
      }

      return false;
   }

   public static int IIi(long k) {
      return (int)(k << 44 >> 44);
   }

   public synchronized void IIIIIl() {
      this.IIIIilIIIii = true;
   }

   private static boolean IIiIil(C0916 now, long s) {
      return (now.IIIIIililIii & 128) != 0 && s - now.IIIIIilillIi <= 600000L;
   }

   private static int[] IIlliI(int ax, int y1, int z1, int z0, int ay, int az, int x1, int x0, int y0) {
      int[] var9 = IIllil(ax, z0, x1);
      int[] var10 = IIllil(y1, ay, x0);
      int[] var11 = IIllil(z1, az, y0);
      return new int[]{var9[0], var10[0], var11[0], var9[1], var10[1], var11[1]};
   }

   public synchronized void IIlll(long now) {
      long var5 = -1240198686364885327L;
      C1447 var3 = this.IIIIilIIIli;
      if (var3 != null && var3.IIlliillil) {
         var5 ^= ((long)this.IIlIii(var3, var3.IIlliillll, var3.IIlliillli, var3.IIlliilliI, now) << 32 ^ var5) & -4294967296L;
      }
   }

   public synchronized String IIIIiI(long now) {
      long var17 = 7124005973917355925L;
      long var19 = 7580200755389271351L;
      long var21 = 2504098890875964128L;
      long var23 = -3021915206628631207L;
      long var25 = -8586326663895365049L;
      long var27 = 3220983648073958762L;
      C1447 var3 = this.IIIIilIIIli;
      if (var3 == null) {
         return "place=none";
      } else {
         var17 ^= (0L ^ var17) & -4294967296L;
         var17 ^= (0L ^ var17) & 4294967295L;
         var19 ^= (0L ^ var19) & -4294967296L;
         var19 ^= (0L ^ var19) & 4294967295L;
         var21 ^= (0L ^ var21) & -4294967296L;
         var21 ^= (0L ^ var21) & 4294967295L;
         var23 ^= (0L ^ var23) & -4294967296L;
         var23 ^= (0L ^ var23) & 4294967295L;
         ObjectIterator var12 = var3.IIlliillII.values().iterator();

         while (var12.hasNext()) {
            C0916 var13 = (C0916)var12.next();
            if (IIiIiI(var13, now)) {
               var17 += 4294967296L;
            }

            if ((var13.IIIIIililIii & 2) != 0) {
               var17 ^= (var17 ^ var17 + 1L) & 4294967295L;
            }

            if (IIilIl(var13, now)) {
               var19 += 4294967296L;
            }

            if (IIilIi(var13, now)) {
               var19 ^= (var19 ^ var19 + 1L) & 4294967295L;
            }

            if (IIilIi(var13, now) && (var13.IIIIIililIii & 16) != 0) {
               var21 += 4294967296L;
            }

            if (IIillI(var13, now)) {
               var21 ^= (var21 ^ var21 + 1L) & 4294967295L;
            }

            if ((var13.IIIIIililIii & 64) != 0) {
               var23 += 4294967296L;
            }

            if (var13.IIIIIilillii != 0L) {
               var23 ^= (var23 ^ var23 + 1L) & 4294967295L;
            }
         }

         var25 ^= (0L ^ var25) & -4294967296L;
         var25 ^= (0L ^ var25) & 4294967295L;
         var27 ^= (0L ^ var27) & -4294967296L;

         for (C1668 var16 : var3.IIlliillIl) {
            if (var16.IIillIlIiIl == 0) {
               var25 += 4294967296L;
            } else if (var16.IIillIlIiIl == 1) {
               var25 ^= (var25 ^ var25 + 1L) & 4294967295L;
            } else {
               var27 += 4294967296L;
            }
         }

         C0786 var29 = this.IIIIilIIIiI;
         return "place="
            + var3.IIlliilIii
            + " sections="
            + var3.IIlliillII.size()
            + " arrived="
            + (int)(var17 >>> 32)
            + " lived="
            + (int)var17
            + " visited="
            + (int)var23
            + " friend="
            + (int)(var19 >>> 32)
            + " proven="
            + (int)var19
            + " strong="
            + (int)(var21 >>> 32)
            + " confirmed="
            + (int)var21
            + " marked="
            + (int)(var23 >>> 32)
            + " boxes="
            + var3.IIlliillIl.size()
            + " session="
            + (int)(var25 >>> 32)
            + " kept="
            + (int)var25
            + " away="
            + (int)(var27 >>> 32)
            + " jump="
            + (var29.III() ? "none" : IIIi(var29.IIIIililiIil()) + "@" + var29.IIIIililiIll() + "," + var29.IIIIililiIli() + "," + var29.IIIIililiIiI())
            + " settling="
            + this.IIIii(now);
      }
   }

   private boolean IIIlli() {
      Iterator var1 = this.IIIIilIIIll.entrySet().iterator();

      while (var1.hasNext()) {
         C1447 var2 = (C1447)((java.util.Map.Entry)var1.next()).getValue();
         if (var2 != this.IIIIilIIIli) {
            var1.remove();
            return true;
         }
      }

      return false;
   }

   public synchronized void IIIIli() {
      String var1 = this.IIIIilIIIli == null ? null : this.IIIIilIIIli.IIlliilIii;
      this.IIIIilIIIll.clear();
      this.IIIIilIIIli = var1 == null ? null : this.IIIlll(var1, true);
      this.IIIIilIIIiI = C0786.IIlIliiIllI;
      this.IIIIilIIIil = false;
      this.IIIIilIIIii = true;
   }

   private void IIIiIi(C1447 now, C0916 p, long s) {
      long var8 = 8621033420466495784L;
      long var10 = 7223739537647947591L;
      if (!this.IIIili(now, p.IIIIIililIli, p.IIIIIililIiI, p.IIIIIililIil, s) || this.IIIill(p, s)) {
         var8 ^= ((long)((p.IIIIIililIii & 2) == 0 ? 1 : 0) << 32 ^ var8) & -4294967296L;
         p.IIIIIililIii |= 2;
         var8 ^= ((p.IIIIIilillii != 0L && !C1387.IIl("lived", p.IIIIIilillii, s) ? 1 : 0) ^ var8) & 4294967295L;
         var10 ^= ((this.IIllII(now, p) ? 1L : 0L) << 32 ^ var10) & -4294967296L;
         if (now.IIlliillIi && (int)(var10 >>> 32) == 0) {
            if ((int)var8 == 0) {
               p.IIIIIilillii = s;
               this.IIIIilIIIii = true;
            } else if (s - p.IIIIIilillii >= 21600000L) {
               this.IIIilI(now, p, s, "visits");
            }
         }

         if (IIilIi(p, s)) {
            this.IIIilI(now, p, s, "proven");
         }

         if (p.IIIIIilillII >= 8 && this.IIiIlI(now, p, s)) {
            this.IIIilI(now, p, s, "placed");
         }
      }
   }

   public synchronized C0786 IIIil() {
      return this.IIIIilIIIiI;
   }

   private static boolean IIIiil(C1447 after, int now, int p, int sx, long until, long sz, long sy) {
      long var13 = -8539461228594828007L;
      long var15 = -5313721109844718823L;
      var13 ^= ((long)(now << 4) << 32 ^ var13) & -4294967296L;
      var13 ^= (p << 4 ^ var13) & 4294967295L;
      var15 ^= ((long)(sx << 4) << 32 ^ var15) & -4294967296L;
      return IIIiii(
         after, (int)(var13 >>> 32), (int)var13, (int)(var15 >>> 32), (int)(var13 >>> 32) + 15, (int)var13 + 15, (int)(var15 >>> 32) + 15, until, sz, sy
      );
   }

   private void IIliii(C1447 z1, int y1, int now, int z0, int x1, int p, int strong, boolean x0, long y0) {
      for (C1668 var12 : z1.IIlliillIl) {
         if (var12.IIillIlIiIl == 0
            && !IIlill(var12, y0)
            && var12.III(y1, now, z0, x1, p, strong)
            && (x0 || !IIIiiI(z1, var12.IIillIlIlll, var12.IIillIlIlli, var12.IIillIlIliI, var12.IIillIlIlil, var12.IIillIlIlii, var12.IIillIlIiII, y0))) {
            var12.IIillIlIiIl = 1;
            var12.IIillIlIilI = false;
            var12.IIillIlIill = false;
            var12.IIillIlIiIi = y0;
            this.IIIIilIIIii = true;
         }
      }
   }

   private static int IIliIi(C1668 b) {
      return IIliIl(b.IIillIlIilI, b.IIillIlIill);
   }

   private boolean IIIill(C0916 now, long s) {
      return (now.IIIIIililIii & 64) != 0 || IIilIi(now, s) && (now.IIIIIililIii & 16) != 0;
   }

   private static int[] IIllll(C0916 y0, int y1, int z1, int x1, int x0, int z0, int s) {
      return new int[]{IIllli((y0.IIIIIililIli << 4) + 8, y1, x0), IIllli((y0.IIIIIililIiI << 4) + 8, z1, z0), IIllli((y0.IIIIIililIil << 4) + 8, x1, s)};
   }

   private void IIlIil(C1447 now, C0916 at, long p) {
      long var6 = -936464215585028606L;
      at.IIIIIililill = p;
      var6 ^= ((long)this.IIlIii(now, at.IIIIIililIli, at.IIIIIililIiI, at.IIIIIililIil, p) << 32 ^ var6) & -4294967296L;
   }

   private static int IIliIl(boolean brief, boolean home) {
      return brief ? 0 : (home ? 1 : 2);
   }

   private void IIiIII(C1447 start, C0916 now, long p) {
      long var21 = -8531454987596353228L;
      long var23 = -5653321641911293768L;
      long var25 = 4416884975793243764L;
      long var27 = -707872545565836764L;
      LongOpenHashSet var5 = new LongOpenHashSet();
      LongArrayFIFOQueue var6 = new LongArrayFIFOQueue();
      LongArrayList var7 = new LongArrayList();
      long var8 = III(now.IIIIIililIli, now.IIIIIililIiI, now.IIIIIililIil);
      var5.add(var8);
      var6.enqueue(var8);

      while (!var6.isEmpty() && var7.size() < 1024) {
         long var10 = var6.dequeueLong();
         C0916 var12 = (C0916)start.IIlliillII.get(var10);
         if (var12 != null && (var12.IIIIIililIii & 64) != 0) {
            var12.IIIIIililIii &= -65;
            var7.add(var10);
            var21 ^= ((long)var12.IIIIIililIli << 32 ^ var21) & -4294967296L;
            var21 ^= (var12.IIIIIililIiI ^ var21) & 4294967295L;
            var23 ^= ((long)var12.IIIIIililIil << 32 ^ var23) & -4294967296L;

            for (var23 ^= ~var23 & 4294967295L; (int)var23 <= 1; var23 ^= (var23 ^ var23 + 1L) & 4294967295L) {
               var25 ^= (-4294967296L ^ var25) & -4294967296L;

               while ((int)(var25 >>> 32) <= 1) {
                  for (var25 ^= ~var25 & 4294967295L; (int)var25 <= 1; var25 ^= (var25 ^ var25 + 1L) & 4294967295L) {
                     long var19 = III((int)(var21 >>> 32) + (int)var23, (int)var21 + (int)(var25 >>> 32), (int)(var23 >>> 32) + (int)var25);
                     if (var5.add(var19)) {
                        var6.enqueue(var19);
                     }
                  }

                  var25 += 4294967296L;
               }
            }
         }
      }

      Iterator var29 = start.IIlliillIl.iterator();

      while (var29.hasNext()) {
         C1668 var11 = (C1668)var29.next();
         if (var11.IIillIlIiIl != 2) {
            var27 ^= (0L ^ var27) & -4294967296L;

            for (var21 ^= (0L ^ var21) & -4294967296L; (int)(var21 >>> 32) < var7.size() && (int)(var27 >>> 32) == 0; var21 += 4294967296L) {
               long var14 = var7.getLong((int)(var21 >>> 32));
               var23 ^= (IIl(var14) << 4 ^ var23) & 4294967295L;
               long var33 = var25 ^ ((long)(IIi(var14) << 4) << 32 ^ var25) & -4294967296L;
               var25 = var33 ^ (IIII(var14) << 4 ^ var33) & 4294967295L;
               var27 ^= (
                     (var11.III((int)var23, (int)(var25 >>> 32), (int)var25, (int)var23 + 15, (int)(var25 >>> 32) + 15, (int)var25 + 15) ? 1L : 0L) << 32
                        ^ var27
                  )
                  & -4294967296L;
            }

            if ((int)(var27 >>> 32) != 0 && !this.IIiIIl(start, var11, p)) {
               var29.remove();
            }
         }
      }
   }

   private boolean IIlIli(C1447 p, int sy, int sz, int sx, long now) {
      long var11 = 3929558702413144381L;
      long var13 = -3779094532699797998L;
      var11 ^= (-4294967296L ^ var11) & -4294967296L;

      while ((int)(var11 >>> 32) <= 1) {
         for (var11 ^= ~var11 & 4294967295L; (int)var11 <= 1; var11 ^= (var11 ^ var11 + 1L) & 4294967295L) {
            for (var13 ^= (-4294967296L ^ var13) & -4294967296L; (int)(var13 >>> 32) <= 1; var13 += 4294967296L) {
               C0916 var10 = (C0916)p.IIlliillII.get(III(sy + (int)(var11 >>> 32), sz + (int)var11, sx + (int)(var13 >>> 32)));
               if (var10 != null) {
                  if (IIillI(var10, now) || this.IIIill(var10, now) || IIiIil(var10, now)) {
                     return true;
                  }

                  if (p.IIlliillIi && var10.IIIIIilillii != 0L && now - var10.IIIIIilillii >= 21600000L && !C1387.IIl("lived", var10.IIIIIilillii, now)) {
                     return true;
                  }
               }
            }
         }

         var11 += 4294967296L;
      }

      return IIIlIl(p, sy, sz, sx, now);
   }

   public static boolean IIii(String root) {
      return "sethome".equals(root);
   }

   private void IIlIiI(C1447 sx, int p, int now, int sy, long sz) {
      long var12 = 7617230795921986943L;
      long var14 = -8457696875392583186L;
      C0916 var7 = this.IIIliI(sx, p, now, sy, 1, sz);
      if (var7 != null) {
         this.IIlIil(sx, var7, sz);
      }

      var12 ^= (-4294967296L ^ var12) & -4294967296L;

      while ((int)(var12 >>> 32) <= 1) {
         for (var12 ^= ~var12 & 4294967295L; (int)var12 <= 1; var12 ^= (var12 ^ var12 + 1L) & 4294967295L) {
            for (var14 ^= (-4294967296L ^ var14) & -4294967296L; (int)(var14 >>> 32) <= 1; var14 += 4294967296L) {
               if (!this.IIIili(sx, p + (int)(var12 >>> 32), now + (int)var12, sy + (int)(var14 >>> 32), sz)) {
                  C0916 var11 = this.IIIliI(sx, p + (int)(var12 >>> 32), now + (int)var12, sy + (int)(var14 >>> 32), 1, sz);
                  if (var11 != null) {
                     var11.IIIIIililIii |= 256;
                     var11.IIIIIililllI = sz;
                  }
               }
            }
         }

         var12 += 4294967296L;
      }
   }

   public synchronized void IIIlI(String now, long placeKey) {
      String var4 = now != null && !now.isEmpty() ? now : "?";
      this.IIIIilIIIli = this.IIIlll(var4, true);
      this.IIIIilIIIli.IIlliilllI = 0L;
   }

   private C0569 IIiIIi(C1447 z0, int friends, int z1, int mute, int x1, int y1, int now, long p, boolean y0, boolean x0) {
      long var33 = 291950455048407122L;
      long var25 = 5483963616899437469L;
      long var27 = 5692180086624839093L;
      long var29 = -2575882118834282380L;
      long var31 = -5294366889667952L;
      if (z0 == null) {
         return C0569.IIIliIIIII;
      } else {
         var25 ^= (0L ^ var25) & -4294967296L;
         var25 ^= (friends >> 4 ^ var25) & 4294967295L;
         var27 ^= ((long)(z1 >> 4) << 32 ^ var27) & -4294967296L;
         var27 ^= (mute >> 4 ^ var27) & 4294967295L;
         var29 ^= ((long)(x1 >> 4) << 32 ^ var29) & -4294967296L;
         var29 ^= (y1 >> 4 ^ var29) & 4294967295L;
         var31 ^= ((long)(now >> 4) << 32 ^ var31) & -4294967296L;
         long var19 = (long)((int)(var29 >>> 32) - (int)var25 + 1) * ((int)var29 - (int)(var27 >>> 32) + 1) * ((int)(var31 >>> 32) - (int)var27 + 1);
         if (var19 <= 64L) {
            for (long var44 = var31 ^ ((int)var25 ^ var31) & 4294967295L; (int)var44 <= (int)(var29 >>> 32); var44 ^= (var44 ^ var44 + 1L) & 4294967295L) {
               var33 ^= ((long)((int)(var27 >>> 32)) << 32 ^ var33) & -4294967296L;

               while ((int)(var33 >>> 32) <= (int)var29) {
                  for (var33 ^= ((int)var27 ^ var33) & 4294967295L; (int)var33 <= (int)(var44 >>> 32); var33 ^= (var33 ^ var33 + 1L) & 4294967295L) {
                     C0916 var24 = (C0916)z0.IIlliillII.get(III((int)var44, (int)(var33 >>> 32), (int)var33));
                     if (var24 != null) {
                        var25 ^= ((long)Math.max((int)(var25 >>> 32), (y0 ? IIiIll(z0, var24, x0, p) : IIiIli(var24, p)).ordinal()) << 32 ^ var25)
                           & -4294967296L;
                     }
                  }

                  var33 += 4294967296L;
               }
            }
         } else {
            ObjectIterator var21 = z0.IIlliillII.values().iterator();

            while (var21.hasNext()) {
               C0916 var22 = (C0916)var21.next();
               if (var22.IIIIIililIli >= (int)var25
                  && var22.IIIIIililIli <= (int)(var29 >>> 32)
                  && var22.IIIIIililIiI >= (int)(var27 >>> 32)
                  && var22.IIIIIililIiI <= (int)var29
                  && var22.IIIIIililIil >= (int)var27
                  && var22.IIIIIililIil <= (int)(var31 >>> 32)) {
                  var25 ^= ((long)Math.max((int)(var25 >>> 32), (y0 ? IIiIll(z0, var22, x0, p) : IIiIli(var22, p)).ordinal()) << 32 ^ var25) & -4294967296L;
                  if ((int)(var25 >>> 32) == C0569.IIIliIIIil.ordinal()) {
                     break;
                  }
               }
            }
         }

         if ((int)(var25 >>> 32) == C0569.IIIliIIIil.ordinal()) {
            return C0569.IIIliIIIil;
         } else {
            for (C1668 var36 : z0.IIlliillIl) {
               if (var36.IIillIlIiIl != 2 && !IIlill(var36, p) && var36.III(friends, z1, mute, x1, y1, now)) {
                  if (var36.IIillIlIiIl == 1) {
                     if (!C1387.IIl("confirmed", var36.IIillIlIiIi, p)) {
                        var25 ^= ((long)Math.max((int)(var25 >>> 32), C0569.IIIliIIIiI.ordinal()) << 32 ^ var25) & -4294967296L;
                     }
                  } else if (!y0 || !var36.IIillIlIilI) {
                     var25 ^= ((long)Math.max((int)(var25 >>> 32), C0569.IIIliIIIlI.ordinal()) << 32 ^ var25) & -4294967296L;
                  }
               }
            }

            return C0569.values()[(int)(var25 >>> 32)];
         }
      }
   }

   public static String IIll(String command) {
      long var5 = -4981515134503127812L;
      String var1 = IIiI(command);
      var5 ^= ((long)var1.indexOf(32) << 32 ^ var5) & -4294967296L;
      if ((int)(var5 >>> 32) < 0) {
         return "";
      } else {
         String var3 = var1.substring((int)(var5 >>> 32) + 1).trim();
         var5 ^= (var3.indexOf(32) ^ var5) & 4294967295L;
         if ((int)var5 >= 0) {
            var3 = var3.substring(0, (int)var5);
         }

         if (var3.length() > 32) {
            var3 = var3.substring(0, 32);
         }

         return var3.toLowerCase(Locale.ROOT);
      }
   }

   public static long III(int sy, int sz, int sx) {
      return (sy & 4194303L) << 42 | sz & 1048575L | (sx & 4194303L) << 20;
   }

   private void IIIiIl(C1447 sx, int y, int sz, int z, int x, int p, int sy, long now) {
      long var16 = 7737780350386033198L;
      long var14 = 214940509115085384L;
      var14 ^= (-4294967296L ^ var14) & -4294967296L;

      while ((int)(var14 >>> 32) <= 1) {
         for (var14 ^= ~var14 & 4294967295L; (int)var14 <= 1; var14 ^= (var14 ^ var14 + 1L) & 4294967295L) {
            for (var16 ^= (-4294967296L ^ var16) & -4294967296L; (int)(var16 >>> 32) <= 1; var16 += 4294967296L) {
               C0916 var13 = (C0916)sx.IIlliillII.get(III(y + (int)(var14 >>> 32), sz + (int)var14, z + (int)(var16 >>> 32)));
               if (var13 != null) {
                  if (IIiIiI(var13, now)) {
                     var13.IIIIIilillIl = now;
                  }

                  if (IIiIil(var13, now)) {
                     var13.IIIIIilillIi = now;
                  }

                  if (IIiIii(var13, now)) {
                     var13.IIIIIililllI = now;
                  }

                  if ((int)(var14 >>> 32) == 0 && (int)var14 == 0 && (int)(var16 >>> 32) == 0) {
                     if (IIillI(var13, now) && now - var13.IIIIIililliI >= 600000L) {
                        var13.IIIIIililliI = now;
                        this.IIIIilIIIii = true;
                     }

                     if (IIilIi(var13, now) && now - var13.IIIIIilillli >= 600000L) {
                        var13.IIIIIilillli = now;
                        this.IIIIilIIIii = true;
                     }
                  }
               }
            }
         }

         var14 += 4294967296L;
      }

      for (C1668 var11 : sx.IIlliillIl) {
         if (var11.IIillIlIiIl == 1 && var11.III(x, p, sy, x, p, sy) && now - var11.IIillIlIiIi >= 600000L && !C1387.IIl("confirmed", var11.IIillIlIiIi, now)) {
            var11.IIillIlIiIi = now;
            this.IIIIilIIIii = true;
         } else if ((var11.IIillIlIilI || var11.IIillIlIill) && !IIlill(var11, now) && var11.III(x, p, sy, x, p, sy)) {
            var11.IIillIlIiIi = now;
         }
      }
   }

   private static boolean IIilIi(C0916 now, long s) {
      return (now.IIIIIililIii & 8) != 0 && !C1387.IIl("proven", now.IIIIIilillli, s);
   }

   public static boolean IIIII(String command, boolean silentRunning, String silentName) {
      if (!silentRunning && IIii(IIlI(command))) {
         String var3 = silentName == null ? "" : silentName.trim().toLowerCase(Locale.ROOT);
         return var3.isEmpty() || !var3.equals(IIll(command));
      } else {
         return false;
      }
   }

   private List<C0628> IIIIii(C1447 p, List<C0628> now, long rows) {
      ArrayList var5 = new ArrayList();

      for (C0628 var7 : now) {
         C0916 var8 = (C0916)p.IIlliillII.get(III(var7.IIIIliIiilii(), var7.IIIIliIiiiII(), var7.IIIIliIiiiIl()));
         if ((!this.IIIili(p, var7.IIIIliIiilii(), var7.IIIIliIiiiII(), var7.IIIIliIiiiIl(), rows) || var8 != null && this.IIIill(var8, rows))
            && this.IIIlII(p, var7.IIIIliIiilii(), var7.IIIIliIiiiII(), var7.IIIIliIiiiIl(), rows)) {
            var5.add(var7);
         }
      }

      return var5;
   }

   public synchronized boolean IIiIi(int x, int y, int now, long z) {
      long var17 = -4654549895528182996L;
      long var19 = -5732233453020265439L;
      long var15 = -8444161324312688578L;
      C1447 var6 = this.IIIIilIIIli;
      if (var6 == null) {
         return false;
      } else {
         var15 ^= ((long)(x >> 4) << 32 ^ var15) & -4294967296L;
         var15 ^= (y >> 4 ^ var15) & 4294967295L;
         var17 ^= ((long)(now >> 4) << 32 ^ var17) & -4294967296L;
         C0916 var10 = (C0916)var6.IIlliillII.get(III((int)(var15 >>> 32), (int)var15, (int)(var17 >>> 32)));
         if (var10 != null && (var10.IIIIIililIii & 64) != 0) {
            this.IIiIII(var6, var10, z);
            this.IIIIilIIIii = true;
            return false;
         } else {
            for (var17 ^= (-2L ^ var17) & 4294967295L; (int)var17 <= 2; var17 ^= (var17 ^ var17 + 1L) & 4294967295L) {
               var19 ^= (-4294967296L ^ var19) & -4294967296L;

               while ((int)(var19 >>> 32) <= 1) {
                  for (var19 ^= (-2L ^ var19) & 4294967295L; (int)var19 <= 2; var19 ^= (var19 ^ var19 + 1L) & 4294967295L) {
                     C0916 var14 = this.IIIliI(var6, (int)(var15 >>> 32) + (int)var17, (int)var15 + (int)(var19 >>> 32), (int)(var17 >>> 32) + (int)var19, 4, z);
                     if (var14 != null) {
                        var14.IIIIIililIii |= 64;
                        var14.IIIIIilillil = z;
                     }
                  }

                  var19 += 4294967296L;
               }
            }

            this.IIIIilIIIii = true;
            this.IIliii(
               var6,
               (int)(var15 >>> 32) - 2 << 4,
               (int)var15 - 1 << 4,
               (int)(var17 >>> 32) - 2 << 4,
               ((int)(var15 >>> 32) + 3 << 4) - 1,
               ((int)var15 + 2 << 4) - 1,
               ((int)(var17 >>> 32) + 3 << 4) - 1,
               true,
               z
            );
            return true;
         }
      }
   }

   public static int IIII(long k) {
      return (int)(k << 22 >> 42);
   }

   private static int[] IIlllI(C0916 x1, int z1, int z0, int s, int y0, int x0, int y1) {
      return new int[]{
         Math.max(z1, x1.IIIIIililIli - 1 << 4),
         Math.max(z0, x1.IIIIIililIiI - 1 << 4),
         Math.max(s, x1.IIIIIililIil - 1 << 4),
         Math.min(y0, (x1.IIIIIililIli + 2 << 4) - 1),
         Math.min(x0, (x1.IIIIIililIiI + 2 << 4) - 1),
         Math.min(y1, (x1.IIIIIililIil + 2 << 4) - 1)
      };
   }

   public synchronized String IIilI(int minX, int maxY, int minY, int maxX, int maxZ, int minZ, int now, long margin) {
      long var19 = 4773274647894462795L;
      long var21 = 2994920995868460558L;
      long var23 = 203130469236077271L;
      long var25 = 1284626145029948379L;
      var19 ^= ((long)Math.max(0, now) << 32 ^ var19) & -4294967296L;
      var19 ^= (Math.min(minX, maxX) ^ var19) & 4294967295L;
      var21 ^= ((long)Math.min(maxY, maxZ) << 32 ^ var21) & -4294967296L;
      var21 ^= (Math.min(minY, minZ) ^ var21) & 4294967295L;
      var23 ^= ((long)Math.max(minX, maxX) << 32 ^ var23) & -4294967296L;
      var23 ^= (Math.max(maxY, maxZ) ^ var23) & 4294967295L;
      var25 ^= ((long)Math.max(minY, minZ) << 32 ^ var25) & -4294967296L;
      C0569 var17 = (int)(var19 >>> 32) == 0
         ? C0569.IIIliIIIII
         : this.IIiIIi(
            this.IIIIilIIIli,
            (int)var19 - (int)(var19 >>> 32),
            (int)(var21 >>> 32) - (int)(var19 >>> 32),
            (int)var21 - (int)(var19 >>> 32),
            (int)(var23 >>> 32) + (int)(var19 >>> 32),
            (int)var23 + (int)(var19 >>> 32),
            (int)(var25 >>> 32) + (int)(var19 >>> 32),
            margin,
            true,
            false
         );
      if (var17 == C0569.IIIliIIIil) {
         return IIIIi(var17);
      } else {
         C0569 var18 = this.IIiIIi(
            this.IIIIilIIIli, (int)var19, (int)(var21 >>> 32), (int)var21, (int)(var23 >>> 32), (int)var23, (int)(var25 >>> 32), margin, true, true
         );
         return IIIIi(var18.ordinal() > var17.ordinal() ? var18 : var17);
      }
   }

   private int[] IIlIIl(C1447 z1, int x0, int p, int y0, int whole, int z0, int now, boolean x1, long y1) {
      long var23 = 928648345032756476L;
      long var25 = -2869017646301531824L;
      long var27 = -497230576226895680L;
      long var29 = -8999348029754209585L;
      long var31 = -8515974827910250381L;
      var23 ^= ((long)(x0 >> 4) << 32 ^ var23) & -4294967296L;
      var23 ^= (p >> 4 ^ var23) & 4294967295L;
      var25 ^= ((long)(y0 >> 4) << 32 ^ var25) & -4294967296L;
      var25 ^= (whole >> 4 ^ var25) & 4294967295L;
      var27 ^= ((long)(z0 >> 4) << 32 ^ var27) & -4294967296L;
      var27 ^= (now >> 4 ^ var27) & 4294967295L;
      long var17 = (long)((int)var25 - (int)(var23 >>> 32) + 1) * ((int)(var27 >>> 32) - (int)var23 + 1) * ((int)var27 - (int)(var25 >>> 32) + 1);
      if (var17 <= 64L) {
         var29 ^= ((long)((int)(var23 >>> 32)) << 32 ^ var29) & -4294967296L;

         while ((int)(var29 >>> 32) <= (int)var25) {
            for (var29 ^= ((int)var23 ^ var29) & 4294967295L; (int)var29 <= (int)(var27 >>> 32); var29 ^= (var29 ^ var29 + 1L) & 4294967295L) {
               for (var31 ^= ((long)((int)(var25 >>> 32)) << 32 ^ var31) & -4294967296L; (int)(var31 >>> 32) <= (int)var27; var31 += 4294967296L) {
                  C0916 var22 = (C0916)z1.IIlliillII.get(III((int)(var29 >>> 32), (int)var29, (int)(var31 >>> 32)));
                  if (var22 != null && this.IIlIIi(var22, y1)) {
                     return IIllll(var22, x0, p, y0, whole, z0, now);
                  }
               }
            }

            var29 += 4294967296L;
         }
      } else {
         ObjectIterator var19 = z1.IIlliillII.values().iterator();

         while (var19.hasNext()) {
            C0916 var20 = (C0916)var19.next();
            if (var20.IIIIIililIli >= (int)(var23 >>> 32)
               && var20.IIIIIililIli <= (int)var25
               && var20.IIIIIililIiI >= (int)var23
               && var20.IIIIIililIiI <= (int)(var27 >>> 32)
               && var20.IIIIIililIil >= (int)(var25 >>> 32)
               && var20.IIIIIililIil <= (int)var27
               && this.IIlIIi(var20, y1)) {
               return IIllll(var20, x0, p, y0, whole, z0, now);
            }
         }
      }

      for (C1668 var34 : z1.IIlliillIl) {
         if (var34.IIillIlIiIl == 1
            && !C1387.IIl("confirmed", var34.IIillIlIiIi, y1)
            && (x1 ? var34.IIl(x0, p, y0, whole, z0, now) : var34.III(x0, p, y0, whole, z0, now))) {
            return new int[]{
               Math.max(var34.IIillIlIlll, x0) + Math.min(var34.IIillIlIlil, whole) >> 1,
               Math.max(var34.IIillIlIlli, p) + Math.min(var34.IIillIlIlii, z0) >> 1,
               Math.max(var34.IIillIlIliI, y0) + Math.min(var34.IIillIlIiII, now) >> 1
            };
         }
      }

      return null;
   }

   public static String IIIi(int cause) {
      return switch (cause) {
         case 0 -> "home";
         case 1 -> "tpa";
         case 2 -> "login";
         case 3 -> "respawn";
         case 4 -> "public";
         case 5 -> "own_pearl";
         default -> "unknown";
      };
   }

   private C1447 IIIlll(String create, boolean key) {
      C1447 var3 = this.IIIIilIIIll.remove(create);
      if (var3 != null) {
         this.IIIIilIIIll.put(create, var3);
         return var3;
      } else if (!key) {
         return null;
      } else {
         if (this.IIIIilIIIll.size() >= 64) {
            this.IIIlli();
         }

         var3 = new C1447(create);
         this.IIIIilIIIll.put(create, var3);
         return var3;
      }
   }

   private static boolean IIIiiI(C1447 x0, int x1, int p, int now, int z1, int z0, int y0, long y1) {
      return IIIiii(x0, x1, p, now, z1, z0, y0, Long.MIN_VALUE, Long.MAX_VALUE, y1);
   }

   private boolean IIIlIi(C1447 r, int kind, C1491 p) {
      for (C1668 var5 : r.IIlliillIl) {
         if (var5.IIillIlIiIl == kind
            && var5.IIillIlIlll == p.IIIIiiiiIIIl()
            && var5.IIillIlIlli == p.IIIIiiiiIIIi()
            && var5.IIillIlIliI == p.IIIIiiiiIIlI()
            && var5.IIillIlIlil == p.IIIIiiiiIIll()
            && var5.IIillIlIlii == p.IIIIiiiiIIli()
            && var5.IIillIlIiII == p.IIIIiiiiIIiI()) {
            var5.IIillIlIiIi = Math.max(var5.IIillIlIiIi, p.IIIIiiiiIIil());
            return false;
         }
      }

      if (r.IIlliillIl.size() >= 128 && !IIliil(r)) {
         return false;
      } else {
         r.IIlliillIl
            .add(new C1668(p.IIIIiiiiIIIl(), p.IIIIiiiiIIIi(), p.IIIIiiiiIIlI(), p.IIIIiiiiIIll(), p.IIIIiiiiIIli(), p.IIIIiiiiIIiI(), kind, p.IIIIiiiiIIil()));
         return true;
      }
   }

   public static String IIIIi(C0569 level) {
      if (level == null) {
         return null;
      } else {
         return switch (level) {
            case IIIliIIIll -> "you teleported here";
            case IIIliIIIlI -> "you live here";
            case IIIliIIIIi -> "seen up close";
            case IIIliIIIiI -> "friend's base";
            case IIIliIIIli -> "yours";
            case IIIliIIIil -> "marked";
            default -> null;
         };
      }
   }

   public synchronized boolean IIIii(long now) {
      C0786 var3 = this.IIIIilIIIiI;
      if (var3.III()) {
         return false;
      } else {
         long var4 = now - var3.IIIIililiIii();
         return var4 < 10000L || var4 < 30000L && !this.IIIIilIIIil;
      }
   }

   public synchronized int IIiiI() {
      return this.IIIIilIIIli == null ? 0 : this.IIIIilIIIli.IIlliillII.size();
   }

   private static void IIliiI(C1668 b, int y1, int x0, int now, int z1, int kind, int x1, int z0, long y0) {
      b.IIillIlIlll = y1;
      b.IIillIlIlli = x0;
      b.IIillIlIliI = now;
      b.IIillIlIlil = z1;
      b.IIillIlIlii = kind;
      b.IIillIlIiII = x1;
      b.IIillIlIiIl = z0;
      b.IIillIlIiIi = y0;
   }

   public synchronized void IIIli(int now, int z, int x, long y) {
      long var13 = -7248931368399516921L;
      long var15 = 1933374554977204881L;
      C1447 var6 = this.IIIIilIIIli;
      if (var6 != null) {
         long var7 = var6.IIlliilllI == 0L ? 0L : Math.max(0L, Math.min(1000L, y - var6.IIlliilllI));
         var6.IIlliilllI = y;
         var13 ^= ((long)(now >> 4) << 32 ^ var13) & -4294967296L;
         var13 ^= (z >> 4 ^ var13) & 4294967295L;
         var15 ^= ((long)(x >> 4) << 32 ^ var15) & -4294967296L;
         var6.IIlliillll = (int)(var13 >>> 32);
         var6.IIlliillli = (int)var13;
         var6.IIlliilliI = (int)(var15 >>> 32);
         var6.IIlliillil = true;
         this.IIIiIl(var6, (int)(var13 >>> 32), (int)var13, (int)(var15 >>> 32), now, z, x, y);
         if (var7 != 0L) {
            C0916 var12 = this.IIIliI(var6, (int)(var13 >>> 32), (int)var13, (int)(var15 >>> 32), 1, y);
            if (var12 != null) {
               if (var12.IIIIIililiIl == 0L || y - var12.IIIIIililiIl >= 120000L) {
                  if (var12.IIIIIililiIl != 0L && y - var12.IIIIIililiIl > 600000L) {
                     var12.IIIIIililIii &= -3;
                  }

                  var12.IIIIIililiII = 0L;
                  var12.IIIIIililili = false;
                  var12.IIIIIilililI = y;
               }

               var12.IIIIIililiII += var7;
               var12.IIIIIililiIi += var7;
               var12.IIIIIililiIl = y;
               if (!var12.IIIIIililili && var12.IIIIIililiII >= 60000L) {
                  var12.IIIIIililili = true;
                  this.IIIiIi(var6, var12, y);
               }

               if ((var12.IIIIIililIii & 2) != 0 && !IIillI(var12, y) && var12.IIIIIililiIi >= 300000L && this.IIiIlI(var6, var12, y)) {
                  this.IIIilI(var6, var12, y, "dwell");
               }
            }
         }
      }
   }

   private static C0569 IIiIll(C1447 p, C0916 friends, boolean now, long s) {
      if ((friends.IIIIIililIii & 64) != 0) {
         return C0569.IIIliIIIil;
      } else if (IIillI(friends, s)) {
         return C0569.IIIliIIIiI;
      } else if (IIilIi(friends, s)) {
         return C0569.IIIliIIIli;
      } else if (now
         && IIilIl(friends, s)
         && !IIIiil(p, friends.IIIIIililIli, friends.IIIIIililIiI, friends.IIIIIililIil, friends.IIIIIilillll, Long.MAX_VALUE, s)) {
         return C0569.IIIliIIIll;
      } else {
         return !IIiIiI(friends, s) && !IIiIil(friends, s) ? C0569.IIIliIIIII : C0569.IIIliIIIIl;
      }
   }

   public synchronized void IIlli(int x, int z, int now, long y) {
      long var32 = -5064816784997932240L;
      long var22 = -686775923180592760L;
      long var24 = -3030422918288442421L;
      long var26 = 8747693723211795633L;
      long var28 = -3650090101685048550L;
      long var30 = 832015731149447180L;
      C1447 var6 = this.IIIIilIIIli;
      if (var6 != null) {
         var22 ^= ((long)(x >> 4) << 32 ^ var22) & -4294967296L;
         var22 ^= (z >> 4 ^ var22) & 4294967295L;
         var24 ^= ((long)(now >> 4) << 32 ^ var24) & -4294967296L;
         var24 ^= (0L ^ var24) & 4294967295L;
         var26 ^= (-4294967296L ^ var26) & -4294967296L;

         while ((int)(var26 >>> 32) <= 1) {
            for (var26 ^= ~var26 & 4294967295L; (int)var26 <= 1; var26 ^= (var26 ^ var26 + 1L) & 4294967295L) {
               var28 ^= (-4294967296L ^ var28) & -4294967296L;

               while ((int)(var28 >>> 32) <= 1) {
                  var28 ^= ((int)(var22 >>> 32) + (int)(var26 >>> 32) ^ var28) & 4294967295L;
                  long var41 = var30 ^ ((long)((int)var22 + (int)var26) << 32 ^ var30) & -4294967296L;
                  var30 = var41 ^ ((int)(var24 >>> 32) + (int)(var28 >>> 32) ^ var41) & 4294967295L;
                  C0916 var17 = (C0916)var6.IIlliillII.get(III((int)var28, (int)(var30 >>> 32), (int)var30));
                  long var18 = var17 != null && IIilIl(var17, y) ? var17.IIIIIilillll : Long.MIN_VALUE;
                  var32 ^= ((IIIiil(var6, (int)var28, (int)(var30 >>> 32), (int)var30, var18, Long.MAX_VALUE, y) ? 1L : 0L) << 32 ^ var32) & -4294967296L;
                  if ((int)(var32 >>> 32) != 0 && (int)(var26 >>> 32) == 0 && (int)var26 == 0 && (int)(var28 >>> 32) == 0) {
                     var32 ^= ((IIIiil(var6, (int)var28, (int)(var30 >>> 32), (int)var30, var18, y - 360000L - 1L, y) ? 1L : 0L) << 32 ^ var32) & -4294967296L;
                  }

                  if ((int)(var32 >>> 32) == 0) {
                     C0916 var21 = this.IIIliI(var6, (int)var28, (int)(var30 >>> 32), (int)var30, 2, y);
                     if (var21 != null) {
                        var21.IIIIIililIii |= 4;
                        var21.IIIIIilillll = y;
                        var24 ^= (var24 ^ var24 + 1L) & 4294967295L;
                     }
                  }

                  var28 += 4294967296L;
               }
            }

            var26 += 4294967296L;
         }

         if ((int)var24 != 0) {
            this.IIIIilIIIii = true;
         }
      }
   }

   private static boolean IIlill(C1668 b, long now) {
      return (b.IIillIlIilI || b.IIillIlIill) && b.IIillIlIiIl == 0 && now - b.IIillIlIiIi > 600000L;
   }

   public synchronized boolean IIiII(int maxZ, int minX, int minZ, int maxY, int now, int maxX, long minY) {
      long var18 = -7667647818279229283L;
      long var20 = 1204150621801794087L;
      long var22 = -5404519830584342045L;
      long var24 = 3136270935634757902L;
      C1447 var9 = this.IIIIilIIIli;
      if (var9 == null) {
         return false;
      } else {
         var18 ^= ((long)Math.min(maxZ, maxY) << 32 ^ var18) & -4294967296L;
         var18 ^= (Math.min(minX, now) ^ var18) & 4294967295L;
         var20 ^= ((long)Math.min(minZ, maxX) << 32 ^ var20) & -4294967296L;
         var20 ^= (Math.max(maxZ, maxY) ^ var20) & 4294967295L;
         var22 ^= ((long)Math.max(minX, now) << 32 ^ var22) & -4294967296L;
         var22 ^= (Math.max(minZ, maxX) ^ var22) & 4294967295L;
         if (this.IIlIIl(var9, (int)(var18 >>> 32), (int)var18, (int)(var20 >>> 32), (int)var20, (int)(var22 >>> 32), (int)var22, false, minY) != null) {
            return false;
         } else {
            int[] var16 = IIlliI(
               (int)(var18 >>> 32),
               (int)var18,
               (int)(var20 >>> 32),
               (int)var20,
               (int)(var22 >>> 32),
               (int)var22,
               (int)(var18 >>> 32) + (int)var20 >> 1,
               (int)var18 + (int)(var22 >>> 32) >> 1,
               (int)(var20 >>> 32) + (int)var22 >> 1
            );
            this.IIliII(var9, 2, var16[0], var16[1], var16[2], var16[3], var16[4], var16[5], false, false, minY);
            var24 ^= ((long)this.IIllIl(var9, var16[0] - 16, var16[1] - 16, var16[2] - 16, var16[3] + 16, var16[4] + 16, var16[5] + 16, minY) << 32 ^ var24)
               & -4294967296L;
            this.IIIIilIIIii = true;
            return true;
         }
      }
   }

   private static boolean IIliil(C1447 p) {
      long var6 = 70608618236004307L;
      long var8 = 6725267472939557434L;
      int[] var1 = new int[]{0, 2, 1};
      var6 ^= ((long)var1.length << 32 ^ var6) & -4294967296L;

      for (long var11 = var6 ^ (0L ^ var6) & 4294967295L; (int)var11 < (int)(var11 >>> 32); var11 ^= (var11 ^ var11 + 1L) & 4294967295L) {
         var8 ^= ((long)var1[(int)var11] << 32 ^ var8) & -4294967296L;
         Iterator var5 = p.IIlliillIl.iterator();

         while (var5.hasNext()) {
            if (((C1668)var5.next()).IIillIlIiIl == (int)(var8 >>> 32)) {
               var5.remove();
               return true;
            }
         }
      }

      return false;
   }

   public synchronized C0569 IIiIl(int minZ, int now, int minX, int persist, int maxY, int maxX, boolean minY, long maxZ) {
      long var33 = 8726900467094229230L;
      long var35 = 6554268284367128982L;
      long var25 = -83255225845700685L;
      long var27 = -4819398061230890902L;
      long var29 = -7540988131246593334L;
      long var31 = -6197594510321538964L;
      C1447 var10 = this.IIIIilIIIli;
      if (var10 == null) {
         return C0569.IIIliIIIII;
      } else {
         var25 ^= ((long)Math.min(minZ, persist) << 32 ^ var25) & -4294967296L;
         var25 ^= (Math.min(now, maxY) ^ var25) & 4294967295L;
         var27 ^= ((long)Math.min(minX, maxX) << 32 ^ var27) & -4294967296L;
         var27 ^= (Math.max(minZ, persist) ^ var27) & 4294967295L;
         var29 ^= ((long)Math.max(now, maxY) << 32 ^ var29) & -4294967296L;
         var29 ^= (Math.max(minX, maxX) ^ var29) & 4294967295L;
         int[] var17 = this.IIlIIl(var10, (int)(var25 >>> 32), (int)var25, (int)(var27 >>> 32), (int)var27, (int)(var29 >>> 32), (int)var29, true, maxZ);
         var31 ^= ((long)(var17 != null ? 1 : 0) << 32 ^ var31) & -4294967296L;
         C0916 var19 = (int)(var31 >>> 32) != 0
            ? null
            : this.IIlIlI(var10, (int)(var25 >>> 32), (int)var25, (int)(var27 >>> 32), (int)var27, (int)(var29 >>> 32), (int)var29, maxZ);
         if ((int)(var31 >>> 32) == 0 && var19 == null) {
            return C0569.IIIliIIIII;
         } else {
            var31 ^= (((int)(var31 >>> 32) == 0 && !IIiIil(var19, maxZ) ? 1 : 0) ^ var31) & 4294967295L;
            var33 ^= ((long)((int)(var31 >>> 32) == 0 && (int)var31 == 0 ? 1 : 0) << 32 ^ var33) & -4294967296L;
            if ((int)(var31 >>> 32) == 0) {
               var17 = IIllll(var19, (int)(var25 >>> 32), (int)var25, (int)(var27 >>> 32), (int)var27, (int)(var29 >>> 32), (int)var29);
            }

            int[] var22 = (int)var31 != 0
               ? IIlllI(var19, (int)(var25 >>> 32), (int)var25, (int)(var27 >>> 32), (int)var27, (int)(var29 >>> 32), (int)var29)
               : IIlliI((int)(var25 >>> 32), (int)var25, (int)(var27 >>> 32), (int)var27, (int)(var29 >>> 32), (int)var29, var17[0], var17[1], var17[2]);
            var33 ^= (
                  (
                        minY
                              && (int)(var31 >>> 32) != 0
                              && (
                                 !IIIiiI(var10, var22[0], var22[1], var22[2], var22[3], var22[4], var22[5], maxZ)
                                    || this.IIlIII(var10, var22[0], var22[1], var22[2], var22[3], var22[4], var22[5], maxZ)
                              )
                           ? 1
                           : 0
                     )
                     ^ var33
               )
               & 4294967295L;
            var35 ^= ((long)((int)var33 != 0 ? 1 : 0) << 32 ^ var35) & -4294967296L;
            this.IIliII(var10, (int)(var35 >>> 32), var22[0], var22[1], var22[2], var22[3], var22[4], var22[5], (int)var31 != 0, (int)(var33 >>> 32) != 0, maxZ);
            if ((int)var33 != 0) {
               this.IIIIilIIIii = true;
            }

            return (int)var33 != 0 ? C0569.IIIliIIIiI : C0569.IIIliIIIlI;
         }
      }
   }

   public synchronized void IIIiI(int fz, int tz, int tx, int fy, int fx, int cause, int ty, long now) {
      long var22 = -361280548854193485L;
      long var24 = 8433464781519666879L;
      long var26 = -8582263433183595333L;
      long var28 = -6728048290306812107L;
      long var30 = 6236985822461261118L;
      C1447 var10 = this.IIIIilIIIli;
      String var11 = var10 == null ? "" : var10.IIlliilIii;
      this.IIIIilIIIiI = new C0786(fz, tz, tx, fy, fx, cause, ty, now, var11, false);
      this.IIIIilIIIil = false;
      var22 ^= ((long)(fy >> 4) << 32 ^ var22) & -4294967296L;
      var22 ^= (fx >> 4 ^ var22) & 4294967295L;
      var24 ^= ((long)(cause >> 4) << 32 ^ var24) & -4294967296L;
      var24 ^= ((ty == 0 ? 1 : 0) ^ var24) & 4294967295L;
      var26 ^= (0L ^ var26) & -4294967296L;
      var26 ^= (
            (
                  var10 == null
                        || !IIIl(ty)
                        || (ty == 1 || ty == 2) && !this.IIlIli(var10, (int)(var22 >>> 32), (int)var22, (int)(var24 >>> 32), now)
                        || ty == 3 && !this.IIIlII(var10, (int)(var22 >>> 32), (int)var22, (int)(var24 >>> 32), now)
                     ? 1
                     : 0
               )
               ^ var26
         )
         & 4294967295L;
      var28 ^= (-4294967296L ^ var28) & -4294967296L;

      while ((int)(var28 >>> 32) <= 1 && (int)var26 == 0) {
         for (var28 ^= ~var28 & 4294967295L; (int)var28 <= 1; var28 ^= (var28 ^ var28 + 1L) & 4294967295L) {
            for (var30 ^= (-4294967296L ^ var30) & -4294967296L; (int)(var30 >>> 32) <= 1; var30 += 4294967296L) {
               if ((int)var24 == 0
                  && this.IIIili(var10, (int)(var22 >>> 32) + (int)(var28 >>> 32), (int)var22 + (int)var28, (int)(var24 >>> 32) + (int)(var30 >>> 32), now)) {
                  C0916 var21 = (C0916)var10.IIlliillII
                     .get(III((int)(var22 >>> 32) + (int)(var28 >>> 32), (int)var22 + (int)var28, (int)(var24 >>> 32) + (int)(var30 >>> 32)));
                  if (var21 == null || !this.IIIill(var21, now)) {
                     continue;
                  }
               }

               C0916 var32 = this.IIIliI(
                  var10, (int)(var22 >>> 32) + (int)(var28 >>> 32), (int)var22 + (int)var28, (int)(var24 >>> 32) + (int)(var30 >>> 32), 1, now
               );
               if (var32 != null) {
                  var32.IIIIIililIii |= 1;
                  var32.IIIIIilillIl = now;
                  var26 += 4294967296L;
                  if ((int)var24 != 0) {
                     var32.IIIIIililIii |= 128;
                     var32.IIIIIilillIi = now;
                  }
               }
            }
         }

         var28 += 4294967296L;
      }

      if ((int)(var26 >>> 32) != 0) {
         this.IIIIilIIIiI = new C0786(fz, tz, tx, fy, fx, cause, ty, now, var11, true);
      }
   }

   private boolean IIiIIl(C1447 p, C1668 now, long b) {
      long var17 = 3492777071545940861L;
      long var13 = -7552671298640784398L;
      long var15 = -4455960918588748529L;
      var13 ^= ((long)(now.IIillIlIlll >> 4) << 32 ^ var13) & -4294967296L;
      var13 ^= (now.IIillIlIlli >> 4 ^ var13) & 4294967295L;
      var15 ^= ((long)(now.IIillIlIliI >> 4) << 32 ^ var15) & -4294967296L;
      var15 ^= (now.IIillIlIlil >> 4 ^ var15) & 4294967295L;
      var17 ^= ((long)(now.IIillIlIlii >> 4) << 32 ^ var17) & -4294967296L;
      var17 ^= (now.IIillIlIiII >> 4 ^ var17) & 4294967295L;
      ObjectIterator var11 = p.IIlliillII.values().iterator();

      while (var11.hasNext()) {
         C0916 var12 = (C0916)var11.next();
         if (var12.IIIIIililIli >= (int)(var13 >>> 32)
            && var12.IIIIIililIli <= (int)var15
            && var12.IIIIIililIiI >= (int)var13
            && var12.IIIIIililIiI <= (int)(var17 >>> 32)
            && var12.IIIIIililIil >= (int)(var15 >>> 32)
            && var12.IIIIIililIil <= (int)var17
            && this.IIlIIi(var12, b)) {
            return true;
         }
      }

      return false;
   }

   private boolean IIlIII(C1447 p, int y1, int now, int x0, int y0, int z1, int x1, long z0) {
      long var18 = -1343038303935835223L;
      long var20 = -2957120513000254320L;
      long var22 = 3259386059841466092L;
      var18 ^= ((long)(y1 >> 4) << 32 ^ var18) & -4294967296L;
      var18 ^= (now >> 4 ^ var18) & 4294967295L;
      var20 ^= ((long)(x0 >> 4) << 32 ^ var20) & -4294967296L;
      var20 ^= (y0 >> 4 ^ var20) & 4294967295L;
      var22 ^= ((long)(z1 >> 4) << 32 ^ var22) & -4294967296L;
      var22 ^= (x1 >> 4 ^ var22) & 4294967295L;
      ObjectIterator var16 = p.IIlliillII.values().iterator();

      while (var16.hasNext()) {
         C0916 var17 = (C0916)var16.next();
         if (var17.IIIIIililIli >= (int)(var18 >>> 32)
            && var17.IIIIIililIli <= (int)var20
            && var17.IIIIIililIiI >= (int)var18
            && var17.IIIIIililIiI <= (int)(var22 >>> 32)
            && var17.IIIIIililIil >= (int)(var20 >>> 32)
            && var17.IIIIIililIil <= (int)var22
            && this.IIIill(var17, z0)) {
            return true;
         }
      }

      return false;
   }

   public synchronized boolean IIlil(int x, int now, int y, long z) {
      long var16 = -2396081460228164613L;
      long var18 = 1247668598194186921L;
      long var14 = -6000914903473222379L;
      C1447 var6 = this.IIIIilIIIli;
      if (var6 == null) {
         return false;
      } else {
         var14 ^= ((long)(x >> 4) << 32 ^ var14) & -4294967296L;
         var14 ^= (now >> 4 ^ var14) & 4294967295L;
         var16 ^= ((long)(y >> 4) << 32 ^ var16) & -4294967296L;

         for (long var23 = var16 ^ ~var16 & 4294967295L; (int)var23 <= 1; var23 ^= (var23 ^ var23 + 1L) & 4294967295L) {
            var18 ^= (-4294967296L ^ var18) & -4294967296L;

            while ((int)(var18 >>> 32) <= 1) {
               for (var18 ^= ~var18 & 4294967295L; (int)var18 <= 1; var18 ^= (var18 ^ var18 + 1L) & 4294967295L) {
                  C0916 var13 = (C0916)var6.IIlliillII
                     .get(III((int)(var14 >>> 32) + (int)var23, (int)var14 + (int)(var18 >>> 32), (int)(var23 >>> 32) + (int)var18));
                  if (var13 != null && IIilIl(var13, z)) {
                     return true;
                  }
               }

               var18 += 4294967296L;
            }
         }

         return false;
      }
   }

   private static int IIIlii(C0916 now, long s) {
      if ((now.IIIIIililIii & 64) != 0) {
         return 5;
      } else if (IIillI(now, s)) {
         return 4;
      } else if (IIilIi(now, s)) {
         return 3;
      } else if (IIilIl(now, s)) {
         return 2;
      } else {
         return IIilII(now, s) || IIiIiI(now, s) || IIiIii(now, s) || now.IIIIIilillii != 0L && !C1387.IIl("lived", now.IIIIIilillii, s) ? 1 : 0;
      }
   }

   public static boolean IIIIl(String silentRunning, boolean command, String silentName) {
      if (IIil(IIlI(silentRunning)) != 0) {
         return false;
      } else if (command) {
         return true;
      } else {
         String var3 = silentName == null ? "" : silentName.trim().toLowerCase(Locale.ROOT);
         return !var3.isEmpty() && var3.equals(IIll(silentRunning));
      }
   }

   private void IIliII(C1447 z1, int brief, int x0, int y0, int home, int p, int z0, int y1, boolean now, boolean kind, long x1) {
      long var22 = 5717188551394462596L;
      long var24 = -1122898699379357554L;
      long var26 = 676168884223079060L;
      long var28 = -5118086505146366289L;
      z1.IIlliillIl.removeIf(b -> IIlill(b, x1));
      var22 ^= ((long)IIliIl(now, kind) << 32 ^ var22) & -4294967296L;

      for (C1668 var15 : z1.IIlliillIl) {
         if (var15.IIillIlIiIl == 2 == (brief == 2)) {
            if (var15.IIl(x0, y0, home, p, z0, y1)) {
               if (brief > var15.IIillIlIiIl) {
                  var15.IIillIlIiIl = brief;
               }

               IIlilI(var15, var15.IIillIlIiIl == 0 ? Math.max(IIliIi(var15), (int)(var22 >>> 32)) : 2);
               var15.IIillIlIiIi = x1;
               return;
            }

            if (var15.III(x0, y0, home, p, z0, y1)
               && (brief > var15.IIillIlIiIl || brief == var15.IIillIlIiIl && (int)(var22 >>> 32) >= IIliIi(var15))
               && IIlili(x0, y0, home, p, z0, y1, var15)) {
               IIliiI(var15, x0, y0, home, p, z0, y1, brief, x1);
               IIlilI(var15, (int)(var22 >>> 32));
               return;
            }

            if (var15.IIillIlIiIl == brief && IIliIi(var15) == (int)(var22 >>> 32) && var15.III(x0 - 1, y0 - 1, home - 1, p + 1, z0 + 1, y1 + 1)) {
               var22 ^= (Math.min(var15.IIillIlIlll, x0) ^ var22) & 4294967295L;
               var24 ^= ((long)Math.min(var15.IIillIlIlli, y0) << 32 ^ var24) & -4294967296L;
               var24 ^= (Math.min(var15.IIillIlIliI, home) ^ var24) & 4294967295L;
               var26 ^= ((long)Math.max(var15.IIillIlIlil, p) << 32 ^ var26) & -4294967296L;
               var26 ^= (Math.max(var15.IIillIlIlii, z0) ^ var26) & 4294967295L;
               var28 ^= ((long)Math.max(var15.IIillIlIiII, y1) << 32 ^ var28) & -4294967296L;
               if (IIllii((int)var22, (int)(var24 >>> 32), (int)var24, (int)(var26 >>> 32), (int)var26, (int)(var28 >>> 32))) {
                  IIliiI(var15, (int)var22, (int)(var24 >>> 32), (int)var24, (int)(var26 >>> 32), (int)var26, (int)(var28 >>> 32), brief, x1);
                  return;
               }
            }
         }
      }

      if (z1.IIlliillIl.size() < 128 || IIliil(z1)) {
         C1668 var30 = new C1668(x0, y0, home, p, z0, y1, brief, x1);
         IIlilI(var30, (int)(var22 >>> 32));
         z1.IIlliillIl.add(var30);
      }
   }

   private static boolean IIilII(C0916 now, long s) {
      return (now.IIIIIililIii & 2) != 0 && s - now.IIIIIililiIl <= 600000L;
   }

   private boolean IIllIi(C0916 now, long s) {
      if ((now.IIIIIililIii & 258) != 0 && !this.IIIill(now, s)) {
         now.IIIIIililIii &= -259;
         now.IIIIIililiII = 0L;
         now.IIIIIililiIi = 0L;
         now.IIIIIililili = false;
         return true;
      } else {
         return false;
      }
   }

   public synchronized boolean IIlIl(int z, int strong, int x, boolean now, long y) {
      long var17 = -5817541849627318648L;
      long var19 = 3283543680346142650L;
      long var15 = -2416734746206545032L;
      C1447 var7 = this.IIIIilIIIli;
      if (var7 == null) {
         return false;
      } else {
         var15 ^= ((long)(z >> 4) << 32 ^ var15) & -4294967296L;
         var15 ^= (strong >> 4 ^ var15) & 4294967295L;
         var17 ^= ((long)(x >> 4) << 32 ^ var17) & -4294967296L;
         if (!now && this.IIIili(var7, (int)(var15 >>> 32), (int)var15, (int)(var17 >>> 32), y)) {
            return false;
         } else if (!now && !this.IIlIli(var7, (int)(var15 >>> 32), (int)var15, (int)(var17 >>> 32), y)) {
            this.IIlIiI(var7, (int)(var15 >>> 32), (int)var15, (int)(var17 >>> 32), y);
            return true;
         } else {
            for (var17 ^= ~var17 & 4294967295L; (int)var17 <= 1; var17 ^= (var17 ^ var17 + 1L) & 4294967295L) {
               var19 ^= (-4294967296L ^ var19) & -4294967296L;

               while ((int)(var19 >>> 32) <= 1) {
                  for (var19 ^= ~var19 & 4294967295L; (int)var19 <= 1; var19 ^= (var19 ^ var19 + 1L) & 4294967295L) {
                     if (now || !this.IIIili(var7, (int)(var15 >>> 32) + (int)var17, (int)var15 + (int)(var19 >>> 32), (int)(var17 >>> 32) + (int)var19, y)) {
                        C0916 var14 = this.IIIliI(
                           var7, (int)(var15 >>> 32) + (int)var17, (int)var15 + (int)(var19 >>> 32), (int)(var17 >>> 32) + (int)var19, 3, y
                        );
                        if (var14 != null) {
                           var14.IIIIIililIii |= 8 | (now ? 16 : 0);
                           var14.IIIIIilillli = y;
                           if ((var14.IIIIIililIii & 2) != 0) {
                              this.IIIilI(var7, var14, y, "proven");
                           }
                        }
                     }
                  }

                  var19 += 4294967296L;
               }
            }

            this.IIIIilIIIii = true;
            this.IIliii(
               var7,
               (int)(var15 >>> 32) - 1 << 4,
               (int)var15 - 1 << 4,
               (int)(var17 >>> 32) - 1 << 4,
               ((int)(var15 >>> 32) + 2 << 4) - 1,
               ((int)var15 + 2 << 4) - 1,
               ((int)(var17 >>> 32) + 2 << 4) - 1,
               now,
               y
            );
            return true;
         }
      }
   }

   private static boolean IIllii(int x1, int y1, int z0, int x0, int y0, int z1) {
      return (x0 >> 4) - (x1 >> 4) < 8 && (y0 >> 4) - (y1 >> 4) < 8 && (z1 >> 4) - (z0 >> 4) < 8;
   }

   private static boolean IIlili(int y0, int z0, int x1, int b, int x0, int y1, C1668 z1) {
      return y0 <= z1.IIillIlIlll && b >= z1.IIillIlIlil && z0 <= z1.IIillIlIlli && x0 >= z1.IIillIlIlii && x1 <= z1.IIillIlIliI && y1 >= z1.IIillIlIiII;
   }

   private static String IIiI(String command) {
      long var7 = -8985471592409811553L;
      long var9 = 2320790029224778639L;
      if (command == null) {
         return "";
      } else {
         String var1 = command.trim();
         var7 ^= (0L ^ var7) & -4294967296L;

         while ((int)(var7 >>> 32) < 4) {
            while (var1.startsWith("/")) {
               var1 = var1.substring(1).trim();
            }

            var7 ^= (var1.indexOf(32) ^ var7) & 4294967295L;
            String var4 = (int)var7 < 0 ? var1 : var1.substring(0, (int)var7);
            var9 ^= ((long)var4.lastIndexOf(58) << 32 ^ var9) & -4294967296L;
            if ((int)(var9 >>> 32) >= 0) {
               var4 = var4.substring((int)(var9 >>> 32) + 1);
            }

            if (!"execute".equalsIgnoreCase(var4)) {
               break;
            }

            var9 ^= (var1.indexOf(" run ") ^ var9) & 4294967295L;
            if ((int)var9 < 0) {
               break;
            }

            var1 = var1.substring((int)var9 + 5).trim();
            var7 += 4294967296L;
         }

         return var1;
      }
   }

   private static boolean IIiIii(C0916 now, long s) {
      return (now.IIIIIililIii & 256) != 0 && s - now.IIIIIililllI <= 600000L;
   }

   private static boolean IIiIiI(C0916 s, long now) {
      return (s.IIIIIililIii & 1) != 0 && now - s.IIIIIilillIl <= 600000L;
   }

   private boolean IIIlII(C1447 sz, int p, int sy, int now, long sx) {
      long var11 = -4416038725807990723L;
      long var13 = -3891688477989852270L;
      var11 ^= (-4294967296L ^ var11) & -4294967296L;

      while ((int)(var11 >>> 32) <= 1) {
         for (var11 ^= ~var11 & 4294967295L; (int)var11 <= 1; var11 ^= (var11 ^ var11 + 1L) & 4294967295L) {
            for (var13 ^= (-4294967296L ^ var13) & -4294967296L; (int)(var13 >>> 32) <= 1; var13 += 4294967296L) {
               C0916 var10 = (C0916)sz.IIlliillII.get(III(p + (int)(var11 >>> 32), sy + (int)var11, now + (int)(var13 >>> 32)));
               if (var10 != null && this.IIlIIi(var10, sx)) {
                  return true;
               }
            }
         }

         var11 += 4294967296L;
      }

      return IIIlIl(sz, p, sy, now, sx);
   }

   private C0916 IIlIlI(C1447 x0, int p, int x1, int y1, int y0, int now, int z1, long z0) {
      long var23 = 630662331522551632L;
      long var25 = -5078549787178854426L;
      long var27 = 4846674768708575053L;
      long var29 = 8951212286804054374L;
      long var31 = 5802324216158680757L;
      var23 ^= ((long)(p - 16 >> 4) << 32 ^ var23) & -4294967296L;
      var23 ^= (x1 - 16 >> 4 ^ var23) & 4294967295L;
      var25 ^= ((long)(y1 - 16 >> 4) << 32 ^ var25) & -4294967296L;
      var25 ^= (y0 + 16 >> 4 ^ var25) & 4294967295L;
      var27 ^= ((long)(now + 16 >> 4) << 32 ^ var27) & -4294967296L;
      var27 ^= (z1 + 16 >> 4 ^ var27) & 4294967295L;
      long var16 = (long)((int)var25 - (int)(var23 >>> 32) + 1) * ((int)(var27 >>> 32) - (int)var23 + 1) * ((int)var27 - (int)(var25 >>> 32) + 1);
      C0916 var18 = null;
      if (var16 <= 64L) {
         var29 ^= ((long)((int)(var23 >>> 32)) << 32 ^ var29) & -4294967296L;

         while ((int)(var29 >>> 32) <= (int)var25) {
            for (var29 ^= ((int)var23 ^ var29) & 4294967295L; (int)var29 <= (int)(var27 >>> 32); var29 ^= (var29 ^ var29 + 1L) & 4294967295L) {
               for (var31 ^= ((long)((int)(var25 >>> 32)) << 32 ^ var31) & -4294967296L; (int)(var31 >>> 32) <= (int)var27; var31 += 4294967296L) {
                  C0916 var22 = (C0916)x0.IIlliillII.get(III((int)(var29 >>> 32), (int)var29, (int)(var31 >>> 32)));
                  if (var22 != null && this.IIlIll(x0, var22, z0)) {
                     if (IIiIil(var22, z0)) {
                        return var22;
                     }

                     if (var18 == null) {
                        var18 = var22;
                     }
                  }
               }
            }

            var29 += 4294967296L;
         }
      } else {
         ObjectIterator var19 = x0.IIlliillII.values().iterator();

         while (var19.hasNext()) {
            C0916 var20 = (C0916)var19.next();
            if (var20.IIIIIililIli >= (int)(var23 >>> 32)
               && var20.IIIIIililIli <= (int)var25
               && var20.IIIIIililIiI >= (int)var23
               && var20.IIIIIililIiI <= (int)(var27 >>> 32)
               && var20.IIIIIililIil >= (int)(var25 >>> 32)
               && var20.IIIIIililIil <= (int)var27
               && this.IIlIll(x0, var20, z0)) {
               if (IIiIil(var20, z0)) {
                  return var20;
               }

               if (var18 == null) {
                  var18 = var20;
               }
            }
         }
      }

      return var18;
   }

   public synchronized void IIliI(int y, int now, int z, long x) {
      long var17 = 29482162354888100L;
      long var19 = -6913934883995046006L;
      long var21 = -3838416989937389075L;
      long var15 = 5452558840963967507L;
      C1447 var6 = this.IIIIilIIIli;
      if (var6 != null) {
         var15 ^= ((long)(y >> 4) << 32 ^ var15) & -4294967296L;
         var15 ^= (now >> 4 ^ var15) & 4294967295L;
         var17 ^= ((long)(z >> 4) << 32 ^ var17) & -4294967296L;
         var17 ^= (0L ^ var17) & 4294967295L;
         var19 ^= (-4294967296L ^ var19) & -4294967296L;

         while ((int)(var19 >>> 32) <= 1) {
            for (var19 ^= ~var19 & 4294967295L; (int)var19 <= 1; var19 ^= (var19 ^ var19 + 1L) & 4294967295L) {
               for (var21 ^= (-4294967296L ^ var21) & -4294967296L; (int)(var21 >>> 32) <= 1; var21 += 4294967296L) {
                  C0916 var14 = (C0916)var6.IIlliillII
                     .get(III((int)(var15 >>> 32) + (int)(var19 >>> 32), (int)var15 + (int)var19, (int)(var17 >>> 32) + (int)(var21 >>> 32)));
                  if (var14 != null
                     && IIilIl(var14, x)
                     && !IIIiil(var6, var14.IIIIIililIli, var14.IIIIIililIiI, var14.IIIIIililIil, var14.IIIIIilillll, Long.MAX_VALUE, x)) {
                     var14.IIIIIilillll = x;
                     var17 ^= (var17 ^ var17 + 1L) & 4294967295L;
                  }
               }
            }

            var19 += 4294967296L;
         }

         if ((int)var17 != 0) {
            this.IIIIilIIIii = true;
         }
      }
   }

   public synchronized int IIIIlI(String text, long now) {
      return this.IIIIil(C1387.IIIi(text, now), false, now);
   }

   private static int IIllli(int lo, int hi, int v) {
      return Math.max(hi, Math.min(v, lo));
   }

   private int IIIIil(Map<String, C1074> homeStore, boolean now, long loaded) {
      long var16 = -1729688283304476273L;
      long var14 = -4752077785322782954L;
      var14 ^= (0L ^ var14) & -4294967296L;
      Iterator var6 = homeStore.values().iterator();

      while (true) {
         C1074 var7;
         C1447 var8;
         while (true) {
            if (!var6.hasNext()) {
               return (int)(var14 >>> 32);
            }

            var7 = (C1074)var6.next();
            var8 = this.IIIIilIIIll.get(var7.IIIIlIIIIll);
            if (var8 != null || !now) {
               if (var8 != null) {
                  break;
               }

               if (this.IIIIilIIIll.size() < 64 || this.IIIlli()) {
                  var8 = new C1447(var7.IIIIlIIIIll);
                  this.IIIIilIIIll.put(var7.IIIIlIIIIll, var8);
                  break;
               }
            }
         }

         for (C0628 var10 : now ? this.IIIIii(var8, var7.IIIIlIIIIli, loaded) : var7.IIIIlIIIIli) {
            C0916 var11 = this.IIIliI(var8, var10.IIIIliIiilii(), var10.IIIIliIiiiII(), var10.IIIIliIiiiIl(), IIIiII(var10.IIIIliIiiilI()), loaded);
            if (var11 != null) {
               String var12 = var10.IIIIliIiiilI();
               var14 ^= ~var14 & 4294967295L;
               switch (var12.hashCode()) {
                  case -1266283874:
                     if (var12.equals("friend")) {
                        var14 ^= (4L ^ var14) & 4294967295L;
                     }
                     break;
                  case -1081306068:
                     if (var12.equals("marked")) {
                        var14 ^= (0L ^ var14) & 4294967295L;
                     }
                     break;
                  case -979797550:
                     if (var12.equals("proven")) {
                        var14 ^= (2L ^ var14) & 4294967295L;
                     }
                     break;
                  case -891980137:
                     if (var12.equals("strong")) {
                        var14 ^= (3L ^ var14) & 4294967295L;
                     }
                     break;
                  case -804109473:
                     if (var12.equals("confirmed")) {
                        var14 ^= (1L ^ var14) & 4294967295L;
                     }
                     break;
                  case 102984952:
                     if (var12.equals("lived")) {
                        var14 ^= (5L ^ var14) & 4294967295L;
                     }
               }

               switch ((int)var14) {
                  case 0:
                     var11.IIIIIililIii |= 64;
                     var11.IIIIIilillil = Math.max(var11.IIIIIilillil, var10.IIIIliIiiiIi());
                     break;
                  case 1:
                     var11.IIIIIililIii |= 32;
                     var11.IIIIIililliI = Math.max(var11.IIIIIililliI, var10.IIIIliIiiiIi());
                     break;
                  case 2:
                  case 3:
                     var11.IIIIIililIii = var11.IIIIIililIii | 8 | ("strong".equals(var10.IIIIliIiiilI()) ? 16 : 0);
                     var11.IIIIIilillli = Math.max(var11.IIIIIilillli, var10.IIIIliIiiiIi());
                     break;
                  case 4:
                     var11.IIIIIililIii |= 4;
                     var11.IIIIIilillll = Math.max(var11.IIIIIilillll, var10.IIIIliIiiiIi());
                     break;
                  case 5:
                     var11.IIIIIilillii = var11.IIIIIilillii == 0L ? var10.IIIIliIiiiIi() : Math.min(var11.IIIIIilillii, var10.IIIIliIiiiIi());
                     break;
                  default:
                     continue;
               }

               var14 += 4294967296L;
            }
         }

         for (C1491 var19 : var7.IIIIlIIIIiI) {
            var16 ^= ((long)("away".equals(var19.IIIIiiiiIIii()) ? 2 : 1) << 32 ^ var16) & -4294967296L;
            if (this.IIIlIi(var8, (int)(var16 >>> 32), var19)) {
               var14 += 4294967296L;
            }
         }
      }
   }

   public synchronized String IIill(int cz, int cx, int yLo, int yHi, long now) {
      return this.IIilI(cz << 4, yLo, cx << 4, (cz << 4) + 15, yHi, (cx << 4) + 15, 16, now);
   }

   public synchronized void IIlII() {
      this.IIIIilIIIil = true;
   }

   public synchronized int IIlii(int z, int y, int now, long x) {
      long var19 = -6688662677611612211L;
      long var21 = -1883085345610208307L;
      long var23 = -7087851090000636639L;
      long var25 = -432296435571333055L;
      long var27 = -7297238458027324594L;
      C1447 var6 = this.IIIIilIIIli;
      if (var6 == null) {
         return 0;
      } else {
         var19 ^= ((long)(z >> 4) << 32 ^ var19) & -4294967296L;
         var19 ^= (y >> 4 ^ var19) & 4294967295L;
         var21 ^= ((long)(now >> 4) << 32 ^ var21) & -4294967296L;
         var21 ^= (0L ^ var21) & 4294967295L;
         var23 ^= (-4294967296L ^ var23) & -4294967296L;

         while ((int)(var23 >>> 32) <= 1) {
            for (var23 ^= ~var23 & 4294967295L; (int)var23 <= 1; var23 ^= (var23 ^ var23 + 1L) & 4294967295L) {
               for (var25 ^= (-4294967296L ^ var25) & -4294967296L; (int)(var25 >>> 32) <= 1; var25 += 4294967296L) {
                  C0916 var14 = (C0916)var6.IIlliillII
                     .get(III((int)(var19 >>> 32) + (int)(var23 >>> 32), (int)var19 + (int)var23, (int)(var21 >>> 32) + (int)(var25 >>> 32)));
                  if (var14 != null && (var14.IIIIIililIii & 259) != 0) {
                     var14.IIIIIililIii &= -388;
                     var14.IIIIIililiII = 0L;
                     var14.IIIIIililiIi = 0L;
                     var14.IIIIIililili = false;
                     var21 ^= (var21 ^ var21 + 1L) & 4294967295L;
                  }
               }
            }

            var23 += 4294967296L;
         }

         var23 ^= ((long)((int)(var19 >>> 32) - 1 << 4) << 32 ^ var23) & -4294967296L;
         var23 ^= ((int)var19 - 1 << 4 ^ var23) & 4294967295L;
         var25 ^= ((long)((int)(var21 >>> 32) - 1 << 4) << 32 ^ var25) & -4294967296L;
         var25 ^= (((int)(var19 >>> 32) + 2 << 4) - 1 ^ var25) & 4294967295L;
         var27 ^= ((long)(((int)var19 + 2 << 4) - 1) << 32 ^ var27) & -4294967296L;
         var27 ^= (((int)(var21 >>> 32) + 2 << 4) - 1 ^ var27) & 4294967295L;
         Iterator var17 = var6.IIlliillIl.iterator();

         while (var17.hasNext()) {
            C1668 var18 = (C1668)var17.next();
            if (var18.IIillIlIiIl == 0 && var18.III((int)(var23 >>> 32), (int)var23, (int)(var25 >>> 32), (int)var25, (int)(var27 >>> 32), (int)var27)) {
               var17.remove();
               var21 ^= (var21 ^ var21 + 1L) & 4294967295L;
            }
         }

         return (int)var21;
      }
   }

   private static boolean IIIlIl(C1447 sy, int sz, int p, int sx, long now) {
      long var11 = -2308391600819978441L;
      long var13 = 761490602255031263L;
      var11 ^= ((long)(sz << 4) << 32 ^ var11) & -4294967296L;
      var11 ^= (p << 4 ^ var11) & 4294967295L;
      var13 ^= ((long)(sx << 4) << 32 ^ var13) & -4294967296L;

      for (C1668 var10 : sy.IIlliillIl) {
         if (var10.IIillIlIiIl == 1
            && !C1387.IIl("confirmed", var10.IIillIlIiIi, now)
            && var10.III((int)(var11 >>> 32), (int)var11, (int)(var13 >>> 32), (int)(var11 >>> 32) + 15, (int)var11 + 15, (int)(var13 >>> 32) + 15)) {
            return true;
         }
      }

      return false;
   }
}
