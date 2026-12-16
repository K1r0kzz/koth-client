/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils.sus.automatic;

import dev.koth.engine.utils.sus.automatic.C0072;
import dev.koth.engine.utils.sus.automatic.C0628;
import dev.koth.engine.utils.sus.automatic.C1074;
import dev.koth.engine.utils.sus.automatic.C1491;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class C1387 {
    public static final String IIlliIiilI = "lived";
    public static final long IIlliIiiII = 5184000000L;
    public static final int IIlliIillI = 64;
    public static final String IIlliIiiil = "confirmed";
    public static final String IIllilIIII = "away";
    private static final String IIllilIIIi = "local";
    private static final int IIllilIIll = 524287;
    public static final int IIlliIilll = 1024;
    public static final String IIlliIiili = "proven";
    public static final long IIlliIiiIl = 2592000000L;
    public static final long IIlliIiliI = 86400000L;
    public static final String IIlliIiiiI = "strong";
    private static final String IIllilIIIl = "box";
    public static final String IIlliIiiii = "marked";
    public static final long IIlliIilii = 604800000L;
    private static final int IIllilIIlI = 0x1FFFFF;
    public static final long IIlliIilil = 1209600000L;
    public static final int IIlliIilli = 128;
    public static final String IIlliIiill = "friend";
    public static final long IIlliIiiIi = 2592000000L;

    private static boolean IIii(int sz, int sx, int sy) {
        return Math.abs(sz) <= 0x1FFFFF && Math.abs(sy) <= 0x1FFFFF && Math.abs(sx) <= 524287;
    }

    public static long III(String level) {
        long var3 = -800772895132750008L;
        if (level == null) {
            return -1L;
        }
        var3 ^= (0xFFFFFFFF00000000L ^ var3) & 0xFFFFFFFF00000000L;
        switch (level.hashCode()) {
            case -1266283874: {
                if (!level.equals(IIlliIiill)) break;
                var3 ^= (0x100000000L ^ var3) & 0xFFFFFFFF00000000L;
                break;
            }
            case -1081306068: {
                if (!level.equals(IIlliIiiii)) break;
                var3 ^= (0x600000000L ^ var3) & 0xFFFFFFFF00000000L;
                break;
            }
            case -979797550: {
                if (!level.equals(IIlliIiili)) break;
                var3 ^= (0x200000000L ^ var3) & 0xFFFFFFFF00000000L;
                break;
            }
            case -891980137: {
                if (!level.equals(IIlliIiiiI)) break;
                var3 ^= (0x300000000L ^ var3) & 0xFFFFFFFF00000000L;
                break;
            }
            case -804109473: {
                if (!level.equals(IIlliIiiil)) break;
                var3 ^= (0x400000000L ^ var3) & 0xFFFFFFFF00000000L;
                break;
            }
            case 0x2DE2EE: {
                if (!level.equals(IIllilIIII)) break;
                var3 ^= (0x500000000L ^ var3) & 0xFFFFFFFF00000000L;
                break;
            }
            case 102984952: {
                if (!level.equals(IIlliIiilI)) break;
                var3 ^= (0L ^ var3) & 0xFFFFFFFF00000000L;
            }
        }
        return switch ((int)(var3 >>> 32)) {
            case 0 -> 1209600000L;
            case 1 -> 604800000L;
            case 2, 3 -> 5184000000L;
            case 4 -> 2592000000L;
            case 5 -> 2592000000L;
            case 6 -> Long.MAX_VALUE;
            default -> -1L;
        };
    }

    public static boolean IIIII(String key) {
        return key != null && !key.equals(IIllilIIIi) && !key.startsWith("local:") && !key.startsWith("local|");
    }

    private static void IIli(String p, C1074 now, LongOpenHashSet body, long secs) {
        long var19 = 4467241024910033086L;
        long var21 = 7986026616540290339L;
        long var23 = 4055327045949777541L;
        long var25 = -5172812096877200233L;
        if (!p.isEmpty()) {
            String[] var5 = p.split(";");
            var19 ^= ((long)var5.length << 32 ^ var19) & 0xFFFFFFFF00000000L;
            long var31 = var19 ^ (0L ^ var19) & 0xFFFFFFFFL;
            while ((int)var31 < (int)(var31 >>> 32)) {
                String var8 = var5[(int)var31];
                String[] var9 = var8.trim().split(",");
                try {
                    long var11;
                    String var10;
                    if (var9.length == 9 && IIllilIIIl.equals(var9[0].trim())) {
                        long var29;
                        String var28 = var9[8].trim();
                        if (C1387.IIII(var28) && now.IIIIlIIIIiI.size() < 128 && !C1387.IIl(var28, var29 = Long.parseLong(var9[7].trim()), secs)) {
                            var21 ^= ((long)Integer.parseInt(var9[1].trim()) << 32 ^ var21) & 0xFFFFFFFF00000000L;
                            var21 ^= ((long)Integer.parseInt(var9[2].trim()) ^ var21) & 0xFFFFFFFFL;
                            var23 ^= ((long)Integer.parseInt(var9[3].trim()) << 32 ^ var23) & 0xFFFFFFFF00000000L;
                            var23 ^= ((long)Integer.parseInt(var9[4].trim()) ^ var23) & 0xFFFFFFFFL;
                            var25 ^= ((long)Integer.parseInt(var9[5].trim()) << 32 ^ var25) & 0xFFFFFFFF00000000L;
                            var25 ^= ((long)Integer.parseInt(var9[6].trim()) ^ var25) & 0xFFFFFFFFL;
                            now.IIIIlIIIIiI.add(new C1491(Math.min((int)(var21 >>> 32), (int)var23), Math.min((int)var21, (int)(var25 >>> 32)), Math.min((int)(var23 >>> 32), (int)var25), Math.max((int)(var21 >>> 32), (int)var23), Math.max((int)var21, (int)(var25 >>> 32)), Math.max((int)(var23 >>> 32), (int)var25), var29, var28));
                        }
                    } else if (var9.length == 5 && C1387.IIi(var10 = var9[4].trim()) && !C1387.IIl(var10, var11 = Long.parseLong(var9[3].trim()), secs)) {
                        var21 ^= ((long)Integer.parseInt(var9[0].trim()) << 32 ^ var21) & 0xFFFFFFFF00000000L;
                        if (C1387.IIii((int)((var21 ^= ((long)Integer.parseInt(var9[1].trim()) ^ var21) & 0xFFFFFFFFL) >>> 32), (int)var21, (int)((var23 ^= ((long)Integer.parseInt(var9[2].trim()) << 32 ^ var23) & 0xFFFFFFFF00000000L) >>> 32)) && C1387.IIil(body, (int)(var21 >>> 32), (int)var21, (int)(var23 >>> 32))) {
                            now.IIIIlIIIIli.add(new C0628((int)(var21 >>> 32), (int)var21, (int)(var23 >>> 32), var11, var10));
                        }
                    }
                } catch (NumberFormatException numberFormatException) {
                    // empty catch block
                }
                var31 ^= (var31 ^ var31 + 1L) & 0xFFFFFFFFL;
            }
        }
    }

    private static void IIiI(String secs, C1074 body, LongOpenHashSet p, long now) {
        long var17 = -1749137192544285801L;
        long var19 = -3392931841192307319L;
        long var15 = -6710351115435864080L;
        if (!secs.isEmpty()) {
            String[] var5 = secs.split(";");
            var15 ^= ((long)var5.length << 32 ^ var15) & 0xFFFFFFFF00000000L;
            long var23 = var15 ^ (0L ^ var15) & 0xFFFFFFFFL;
            while ((int)var23 < (int)(var23 >>> 32)) {
                String var8 = var5[(int)var23];
                String[] var9 = var8.trim().split(",");
                if (var9.length == 5) {
                    try {
                        long var10;
                        if (Integer.parseInt(var9[4].trim()) >= 2 && !C1387.IIl(IIlliIiiil, var10 = Long.parseLong(var9[3].trim()), now)) {
                            var17 ^= ((long)Integer.parseInt(var9[0].trim()) << 32 ^ var17) & 0xFFFFFFFF00000000L;
                            if (C1387.IIii((int)((var17 ^= ((long)Integer.parseInt(var9[1].trim()) ^ var17) & 0xFFFFFFFFL) >>> 32), (int)var17, (int)((var19 ^= ((long)Integer.parseInt(var9[2].trim()) << 32 ^ var19) & 0xFFFFFFFF00000000L) >>> 32)) && C1387.IIil(p, (int)(var17 >>> 32), (int)var17, (int)(var19 >>> 32))) {
                                body.IIIIlIIIIli.add(new C0628((int)(var17 >>> 32), (int)var17, (int)(var19 >>> 32), var10, IIlliIiiil));
                            }
                        }
                    } catch (NumberFormatException numberFormatException) {
                        // empty catch block
                    }
                }
                var23 ^= (var23 ^ var23 + 1L) & 0xFFFFFFFFL;
            }
        }
    }

    private C1387() {
    }

    public static Map<String, C1074> IIIi(String now, long text) {
        return C1387.IIll(now, text, false);
    }

    public static String IIIl(Iterable<C1074> places, long now) {
        long var13 = -469336012127948894L;
        StringBuilder var3 = new StringBuilder();
        var13 ^= (0L ^ var13) & 0xFFFFFFFF00000000L;
        for (C1074 var6 : places) {
            if (var6 == null || !C1387.IIIIl(var6.IIIIlIIIIll) || !C1387.IIIII(var6.IIIIlIIIIll)) continue;
            StringBuilder var7 = new StringBuilder();
            LongOpenHashSet var8 = new LongOpenHashSet();
            for (C0628 var10 : var6.IIIIlIIIIli) {
                if (var10 == null || !C1387.IIi(var10.IIIIliIiiilI()) || C1387.IIl(var10.IIIIliIiiilI(), var10.IIIIliIiiiIi(), now) || !C1387.IIii(var10.IIIIliIiilii(), var10.IIIIliIiiiII(), var10.IIIIliIiiiIl())) continue;
                long var11 = C0072.III(var10.IIIIliIiilii(), var10.IIIIliIiiiII(), var10.IIIIliIiiiIl());
                if (!var8.contains(var11)) {
                    if (var8.size() >= 1024) continue;
                    var8.add(var11);
                }
                if (var7.length() > 0) {
                    var7.append(';');
                }
                var7.append(var10.IIIIliIiilii()).append(',').append(var10.IIIIliIiiiII()).append(',').append(var10.IIIIliIiiiIl()).append(',').append(var10.IIIIliIiiiIi()).append(',').append(var10.IIIIliIiiilI());
            }
            var13 ^= (0L ^ var13) & 0xFFFFFFFFL;
            for (C1491 var16 : var6.IIIIlIIIIiI) {
                if (var16 == null || !C1387.IIII(var16.IIIIiiiiIIii()) || C1387.IIl(var16.IIIIiiiiIIii(), var16.IIIIiiiiIIil(), now)) continue;
                if ((int)var13 >= 128) break;
                var13 ^= (var13 ^ var13 + 1L) & 0xFFFFFFFFL;
                if (var7.length() > 0) {
                    var7.append(';');
                }
                var7.append(IIllilIIIl).append(',').append(var16.IIIIiiiiIIIl()).append(',').append(var16.IIIIiiiiIIIi()).append(',').append(var16.IIIIiiiiIIlI()).append(',').append(var16.IIIIiiiiIIll()).append(',').append(var16.IIIIiiiiIIli()).append(',').append(var16.IIIIiiiiIIiI()).append(',').append(var16.IIIIiiiiIIil()).append(',').append(var16.IIIIiiiiIIii());
            }
            if (var7.length() == 0) continue;
            var3.append(var6.IIIIlIIIIll).append('\t').append((CharSequence)var7).append('\n');
            if ((int)((var13 += 0x100000000L) >>> 32) < 64) continue;
            break;
        }
        return var3.toString();
    }

    private static boolean IIII(String level) {
        return IIlliIiiil.equals(level) || IIllilIIII.equals(level);
    }

    public static boolean IIIIl(String key) {
        long var3 = -5778967813586607845L;
        if (key != null && !key.isEmpty() && key.length() <= 256) {
            var3 ^= (0L ^ var3) & 0xFFFFFFFF00000000L;
            while ((int)(var3 >>> 32) < key.length()) {
                if ((int)(var3 ^= ((long)key.charAt((int)(var3 >>> 32)) ^ var3) & 0xFFFFFFFFL) == 9 || (int)var3 == 10 || (int)var3 == 13 || (int)var3 == 59) {
                    return false;
                }
                var3 += 0x100000000L;
            }
            return true;
        }
        return false;
    }

    private static boolean IIi(String level) {
        return IIlliIiilI.equals(level) || IIlliIiill.equals(level) || IIlliIiili.equals(level) || IIlliIiiiI.equals(level) || IIlliIiiil.equals(level) || IIlliIiiii.equals(level);
    }

    private static Map<String, C1074> IIll(String homeStore, long now, boolean text) {
        LinkedHashMap<String, C1074> var4;
        block7: {
            long var17 = 2364267694788432833L;
            long var19 = -2884576852442706813L;
            var4 = new LinkedHashMap<String, C1074>();
            if (homeStore == null || homeStore.isEmpty()) break block7;
            HashMap<Object, Object> var5 = new HashMap<Object, Object>();
            String[] var6 = homeStore.split("\n");
            var17 ^= ((long)var6.length << 32 ^ var17) & 0xFFFFFFFF00000000L;
            long var22 = var17 ^ (0L ^ var17) & 0xFFFFFFFFL;
            while ((int)var22 < (int)(var22 >>> 32)) {
                block8: {
                    C1074 var13;
                    String var12;
                    String var10;
                    block9: {
                        String var9 = var6[(int)var22];
                        var10 = var9.endsWith("\r") ? var9.substring(0, var9.length() - 1) : var9;
                        if ((int)((var19 ^= ((long)var10.indexOf(9) << 32 ^ var19) & 0xFFFFFFFF00000000L) >>> 32) <= 0 || !C1387.IIIIl(var12 = var10.substring(0, (int)(var19 >>> 32))) || !C1387.IIIII(var12)) break block8;
                        var13 = var4.get(var12);
                        if ((int)(var19 ^= ((long)(var13 == null ? 1 : 0) ^ var19) & 0xFFFFFFFFL) == 0) break block9;
                        if (var4.size() >= 64) break block8;
                        var13 = new C1074(var12);
                    }
                    LongOpenHashSet var15 = (LongOpenHashSet)var5.computeIfAbsent(var12, k -> new LongOpenHashSet());
                    String var16 = var10.substring((int)(var19 >>> 32) + 1).trim();
                    if (text) {
                        C1387.IIiI(var16, var13, var15, now);
                    } else {
                        C1387.IIli(var16, var13, var15, now);
                    }
                    if ((int)var19 != 0 && !var13.III()) {
                        var4.put(var12, var13);
                    }
                }
                var22 ^= (var22 ^ var22 + 1L) & 0xFFFFFFFFL;
            }
            return var4;
        }
        return var4;
    }

    private static boolean IIil(LongOpenHashSet sy, int sx, int sz, int secs) {
        long var4 = C0072.III(sx, sz, secs);
        if (sy.contains(var4)) {
            return true;
        }
        if (sy.size() >= 1024) {
            return false;
        }
        sy.add(var4);
        return true;
    }

    public static Map<String, C1074> IIlI(String text, long now) {
        return C1387.IIll(text, now, true);
    }

    public static boolean IIl(String ms, long level, long now) {
        long var5 = C1387.III(ms);
        if (var5 < 0L) {
            return true;
        }
        return var5 == Long.MAX_VALUE ? false : now - level > var5;
    }
}

