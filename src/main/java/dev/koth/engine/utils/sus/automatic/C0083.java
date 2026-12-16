/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils.sus.automatic;

import dev.koth.engine.utils.sus.automatic.C0100;
import dev.koth.engine.utils.sus.automatic.C1615;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public final class C0083 {
    public static final int IIIIiliIiII = 16384;
    public static final int IIIIiliIlil = 4000;
    private final C1615 IIIIiliIiiI;
    public static final long IIIIiliIlll = 1800000L;
    private C0100 IIIIiliIiii;
    private final ArrayDeque<C0100> IIIIiliIill = new ArrayDeque();
    public static final long IIIIiliIliI = 5000L;
    private final long IIIIiliIilI;
    public static final int IIIIiliIlii = 16384;
    private static final int IIIIiliIiIl = 3;
    public static final long IIIIiliIlli = Long.MAX_VALUE;
    private final C1615 IIIIiliIiil;
    private final Long2ObjectOpenHashMap<List<C0100>> IIIIiliIili = new Long2ObjectOpenHashMap();
    private static final int IIIIiliIiIi = 96;

    public boolean IIIII(int minX, int r, int minY, int maxY, int maxX, int maxZ, int minZ) {
        return C0083.IIIIl(this.IIIIiliIili, this.IIIIiliIill, this.IIIIiliIill.isEmpty(), minX - minZ, r - minZ, minY - minZ, maxY + minZ, maxX + minZ, maxZ + minZ, Long.MIN_VALUE, Long.MAX_VALUE);
    }

    public C0083() {
        this(1800000L);
    }

    public boolean IIli(int z, int x, int slackMs, long t, int r, long y) {
        return C0083.IIIIl(this.IIIIiliIili, this.IIIIiliIill, this.IIIIiliIill.isEmpty(), z - r, x - r, slackMs - r, z + r, x + r, slackMs + r, t - y, t + y);
    }

    public boolean IIil(int r, int z, int x, int y) {
        return this.IIIIiliIiiI.IIi(r - y, z - y, x - y, r + y, z + y, x + y);
    }

    public boolean IIii(int x, int z, int y, int r) {
        return this.IIIIiliIiil.IIi(x - r, z - r, y - r, x + r, z + r, y + r);
    }

    static void IIlI(Long2ObjectOpenHashMap<List<C0100>> m, C0100 cells) {
        long var2;
        List var4;
        if (cells != null && (var4 = (List)m.get(var2 = C0083.IIl(cells.IIIlllIliil, cells.IIIlllIliii, cells.IIIlllIiIII))) != null) {
            var4.remove(cells);
            if (var4.isEmpty()) {
                m.remove(var2);
            }
        }
    }

    public int IIIil() {
        return this.IIIIiliIiil.IIliiIlIllI.size();
    }

    public void IIIl(long t, int z, int y, int x) {
        this.IIIIiliIiiI.III(t, z, y, x);
    }

    public int IIIli() {
        return this.IIIIiliIiiI.IIliiIlIllI.size() + this.IIIIiliIiil.IIliiIlIllI.size();
    }

    static boolean IIIIl(Long2ObjectOpenHashMap<List<C0100>> x0, Iterable<C0100> z1, boolean z0, int x1, int y1, int order, int cells, int t0, int t1, long y0, long empty) {
        long var19;
        long var33 = -8793411911166158950L;
        long var35 = 2865349625832060008L;
        long var27 = -1103283935805457313L;
        long var29 = -1934110429347363521L;
        long var31 = 8409890927918919953L;
        if (z0) {
            return false;
        }
        var27 ^= ((long)(x1 >> 3) << 32 ^ var27) & 0xFFFFFFFF00000000L;
        var27 ^= ((long)(y1 >> 3) ^ var27) & 0xFFFFFFFFL;
        var29 ^= ((long)(order >> 3) << 32 ^ var29) & 0xFFFFFFFF00000000L;
        var29 ^= ((long)(cells >> 3) ^ var29) & 0xFFFFFFFFL;
        var31 ^= ((long)(t0 >> 3) << 32 ^ var31) & 0xFFFFFFFF00000000L;
        if ((var19 = (long)((int)var29 - (int)(var27 >>> 32) + 1) * (long)((int)((var31 ^= ((long)(t1 >> 3) ^ var31) & 0xFFFFFFFFL) >>> 32) - (int)var27 + 1) * (long)((int)var31 - (int)(var29 >>> 32) + 1)) > 96L) {
            for (C0100 var22 : z1) {
                if (!C0083.IIIIi(var22, x1, y1, order, cells, t0, t1, y0, empty)) continue;
                return true;
            }
            return false;
        }
        var33 ^= ((long)((int)(var27 >>> 32)) << 32 ^ var33) & 0xFFFFFFFF00000000L;
        while ((int)(var33 >>> 32) <= (int)var29) {
            var33 ^= ((long)((int)var27) ^ var33) & 0xFFFFFFFFL;
            while ((int)var33 <= (int)(var31 >>> 32)) {
                var35 ^= ((long)((int)(var29 >>> 32)) << 32 ^ var35) & 0xFFFFFFFF00000000L;
                while ((int)(var35 >>> 32) <= (int)var31) {
                    List var24 = (List)x0.get(C0083.III((int)(var33 >>> 32), (int)var33, (int)(var35 >>> 32)));
                    if (var24 != null) {
                        for (C0100 var26 : (Iterable<C0100>)(Object)(var24)) {
                            if (!C0083.IIIIi(var26, x1, y1, order, cells, t0, t1, y0, empty)) continue;
                            return true;
                        }
                    }
                    var35 += 0x100000000L;
                }
                var33 ^= (var33 ^ var33 + 1L) & 0xFFFFFFFFL;
            }
            var33 += 0x100000000L;
        }
        return false;
    }

    public int IIIll() {
        return this.IIIIiliIill.size();
    }

    static long IIi(int x, int z, int y) {
        return ((long)x & 0x3FFFFFFL) << 38 | ((long)y & 0x3FFFFFFL) << 12 | (long)z & 0xFFFL;
    }

    public boolean IIiI(int r, int z, int y, int x) {
        return this.IIil(r, z, y, x) || this.IIii(r, z, y, x);
    }

    public void IIIi(long z, int t, int y, int x) {
        this.IIIIiliIiil.III(z, t, y, x);
    }

    private static boolean IIIIi(C0100 y0, int z1, int y1, int t0, int m, int z0, int x1, long t1, long x0) {
        return y0.IIIlllIliil >= z1 && y0.IIIlllIliil <= m && y0.IIIlllIliii >= y1 && y0.IIIlllIliii <= z0 && y0.IIIlllIiIII >= t0 && y0.IIIlllIiIII <= x1 && y0.IIIlllIliiI >= t1 && y0.IIIlllIliiI <= x0;
    }

    public void IIIii() {
        this.IIIIiliIill.clear();
        this.IIIIiliIili.clear();
        this.IIIIiliIiiI.IIII();
        this.IIIIiliIiil.IIII();
        this.IIIIiliIiii = null;
    }

    public void IIII(long x, double z, double y, double t) {
        long var13 = 5651295046179477037L;
        long var15 = -4912998924294033315L;
        var13 ^= ((long)((int)Math.floor(z)) << 32 ^ var13) & 0xFFFFFFFF00000000L;
        var13 ^= ((long)((int)Math.floor(y)) ^ var13) & 0xFFFFFFFFL;
        var15 ^= ((long)((int)Math.floor(t)) << 32 ^ var15) & 0xFFFFFFFF00000000L;
        if (this.IIIIiliIiii == null || this.IIIIiliIiii.IIIlllIliil != (int)(var13 >>> 32) || this.IIIIiliIiii.IIIlllIliii != (int)var13 || this.IIIIiliIiii.IIIlllIiIII != (int)(var15 >>> 32) || x - this.IIIIiliIiii.IIIlllIliiI >= 5000L) {
            C0100 var12;
            this.IIIIiliIiii = var12 = new C0100(x, (int)(var13 >>> 32), (int)var13, (int)(var15 >>> 32));
            this.IIIIiliIill.addLast(var12);
            ((List)this.IIIIiliIili.computeIfAbsent(C0083.IIl((int)(var13 >>> 32), (int)var13, (int)(var15 >>> 32)), k -> new ArrayList(4))).add(var12);
            while (this.IIIIiliIill.size() > 4000) {
                C0083.IIlI(this.IIIIiliIili, this.IIIIiliIill.pollFirst());
            }
        }
    }

    private static long III(int cx, int cz, int cy) {
        return ((long)cx & 0x3FFFFFL) << 42 | (long)cz & 0xFFFFFL | ((long)cy & 0x3FFFFFL) << 20;
    }

    public void IIIlI(long nowMs) {
        while (!this.IIIIiliIill.isEmpty() && nowMs - this.IIIIiliIill.peekFirst().IIIlllIliiI > 1800000L) {
            C0083.IIlI(this.IIIIiliIili, this.IIIIiliIill.pollFirst());
        }
        this.IIIIiliIiiI.IIl(nowMs, this.IIIIiliIilI);
        this.IIIIiliIiil.IIl(nowMs, this.IIIIiliIilI);
    }

    static long IIl(int y, int z, int x) {
        return C0083.III(y >> 3, z >> 3, x >> 3);
    }

    public boolean IIll(int z, int y, int r, int x) {
        return C0083.IIIIl(this.IIIIiliIili, this.IIIIiliIill, this.IIIIiliIill.isEmpty(), z - x, y - x, r - x, z + x, y + x, r + x, Long.MIN_VALUE, Long.MAX_VALUE);
    }

    public int IIIiI() {
        return this.IIIIiliIiiI.IIliiIlIllI.size();
    }

    public C0083(long touchKeepMs) {
        this.IIIIiliIiiI = new C1615(16384);
        this.IIIIiliIiil = new C1615(16384);
        this.IIIIiliIilI = touchKeepMs;
    }
}

