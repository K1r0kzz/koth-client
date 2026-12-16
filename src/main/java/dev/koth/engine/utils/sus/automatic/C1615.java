package dev.koth.engine.utils.sus.automatic;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;

final class C1615 {
   final Long2ObjectOpenHashMap<List<C0100>> IIliiIlIlll;
   final Long2ObjectLinkedOpenHashMap<C0100> IIliiIlIllI = new Long2ObjectLinkedOpenHashMap();
   final int IIliiIlIlIi;

   boolean IIi(int z1, int z0, int y0, int x0, int y1, int x1) {
      return C0083.IIIIl(this.IIliiIlIlll, this.IIliiIlIllI.values(), this.IIliiIlIllI.isEmpty(), z1, z0, y0, x0, y1, x1, Long.MIN_VALUE, Long.MAX_VALUE);
   }

   C1615(int cap) {
      this.IIliiIlIlll = new Long2ObjectOpenHashMap();
      this.IIliiIlIlIi = cap;
   }

   void IIl(long keepMs, long nowMs) {
      while (!this.IIliiIlIllI.isEmpty() && keepMs - ((C0100)this.IIliiIlIllI.get(this.IIliiIlIllI.firstLongKey())).IIIlllIliiI > nowMs) {
         C0083.IIlI(this.IIliiIlIlll, (C0100)this.IIliiIlIllI.removeFirst());
      }
   }

   void III(long z, int y, int t, int x) {
      long var6 = C0083.IIi(y, t, x);
      C0100 var8 = (C0100)this.IIliiIlIllI.getAndMoveToLast(var6);
      if (var8 != null) {
         var8.IIIlllIliiI = Math.max(var8.IIIlllIliiI, z);
      } else {
         var8 = new C0100(z, y, t, x);
         this.IIliiIlIllI.putAndMoveToLast(var6, var8);
         ((List)this.IIliiIlIlll.computeIfAbsent(C0083.IIl(y, t, x), k -> new ArrayList(4))).add(var8);

         while (this.IIliiIlIllI.size() > this.IIliiIlIlIi) {
            C0083.IIlI(this.IIliiIlIlll, (C0100)this.IIliiIlIllI.removeFirst());
         }
      }
   }

   void IIII() {
      this.IIliiIlIllI.clear();
      this.IIliiIlIlll.clear();
   }
}
