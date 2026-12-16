package dev.koth.engine.utils;

import dev.koth.engine.utils.sus.automatic.C0072;
import dev.koth.engine.utils.sus.automatic.C0558;
import dev.koth.engine.utils.sus.automatic.C0786;
import dev.koth.engine.utils.sus.automatic.C1750;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.function.Supplier;

final class SusOwnRegionRelocations {
   private final C1750 position = new C1750();
   private final C0558 pearls = new C0558();
   private final Int2LongOpenHashMap stationarySince = new Int2LongOpenHashMap();
   private final IntOpenHashSet recordedStasis = new IntOpenHashSet();
   private final IntOpenHashSet seenPearls = new IntOpenHashSet();
   private long cooldownUntil;

   void setRespawning() {
      this.position.IIl();
   }

   void positionPacket() {
      this.position.IIi();
   }

   void command(String command, long now, int connection) {
      this.position.IIIl(command, now, connection);
   }

   void tick(
      C0072 engine,
      double x,
      double y,
      double z,
      boolean dead,
      boolean cooldown,
      Supplier<? extends Iterable<SusOwnRegionRelocations.Pearl>> samples,
      int connection,
      int tick,
      long now
   ) {
      if (dead) {
         this.position.IIII();
      }

      if (cooldown) {
         this.cooldownUntil = now + 10000L;
      }

      record(engine, this.position.IIil(x, y, z, now, connection));
      boolean jumped = this.position.IIiI();
      boolean active = this.pearls.IIII() || this.position.IIli() || now < this.cooldownUntil;
      if (jumped || tick % (active ? 2 : 20) == 0) {
         this.scanPearls(engine, (Iterable<SusOwnRegionRelocations.Pearl>)samples.get(), now);
      }

      if (jumped) {
         this.pearls.IIIl(x, y, z);
      }

      if (this.position.IIli()) {
         int result = this.pearls.IIIi(now);
         if (result != 0) {
            record(engine, this.position.IIii(result == 2, now, connection));
         }
      }
   }

   private void scanPearls(C0072 engine, Iterable<SusOwnRegionRelocations.Pearl> samples, long now) {
      this.pearls.III();
      this.seenPearls.clear();

      for (SusOwnRegionRelocations.Pearl pearl : samples) {
         this.seenPearls.add(pearl.id);
         this.pearls.IIl(pearl.id, pearl.x, pearl.y, pearl.z, pearl.vx, pearl.vy, pearl.vz, pearl.inWater, now);
         double speedSquared = pearl.vx * pearl.vx + pearl.vy * pearl.vy + pearl.vz * pearl.vz;
         if (pearl.inWater && speedSquared <= 0.01) {
            long since = this.stationarySince.putIfAbsent(pearl.id, now);
            if (since != 0L && now - since >= 8000L && this.recordedStasis.add(pearl.id)) {
               engine.IIlIl((int)Math.floor(pearl.x), (int)Math.floor(pearl.y), (int)Math.floor(pearl.z), true, now);
            }
         } else {
            this.stationarySince.remove(pearl.id);
         }
      }

      this.stationarySince.keySet().removeIf(id -> !this.seenPearls.contains(id));
      this.recordedStasis.removeIf(id -> !this.seenPearls.contains(id));
      this.pearls.IIi(now);
   }

   private static void record(C0072 engine, C0786 relocation) {
      if (relocation != null) {
         engine.IIIiI(
            relocation.IIIIililiIIl(),
            relocation.IIIIililiIIi(),
            relocation.IIIIililiIlI(),
            relocation.IIIIililiIll(),
            relocation.IIIIililiIli(),
            relocation.IIIIililiIiI(),
            relocation.IIIIililiIil(),
            relocation.IIIIililiIii()
         );
      }
   }

   record Pearl(int id, double x, double y, double z, double vx, double vy, double vz, boolean inWater) {
   }
}
