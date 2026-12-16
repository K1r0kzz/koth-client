package dev.koth.engine.utils.sus.automatic;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.List;

final class C1447 {
   final boolean IIlliillIi;
   final List<C1668> IIlliillIl;
   int IIlliilliI;
   int IIlliillll;
   long IIlliilllI;
   boolean IIlliillil;
   final String IIlliilIii;
   final Long2ObjectLinkedOpenHashMap<C0916> IIlliillII = new Long2ObjectLinkedOpenHashMap();
   int IIlliillli;

   C1447(String key) {
      this.IIlliillIl = new ArrayList<>();
      this.IIlliilIii = key;
      this.IIlliillIi = !key.endsWith("|minecraft:the_nether") && !key.endsWith("|minecraft:the_end");
   }
}
