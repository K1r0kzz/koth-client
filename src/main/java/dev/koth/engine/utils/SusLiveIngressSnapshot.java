package dev.koth.engine.utils;

record SusLiveIngressSnapshot(Object world, Object connection, long epoch, double playerX, double playerY, double playerZ, int simulationDistance) {
   int effectiveSimulationDistance() {
      return this.simulationDistance > 0 ? this.simulationDistance : 8;
   }

   boolean far(int x, int z) {
      return Math.max(Math.abs((x >> 4) - ((int)Math.floor(this.playerX) >> 4)), Math.abs((z >> 4) - ((int)Math.floor(this.playerZ) >> 4)))
         > this.effectiveSimulationDistance() + 1;
   }

   boolean near(int x, int y, int z) {
      double dx = x + 0.5 - this.playerX;
      double dy = y + 0.5 - this.playerY;
      double dz = z + 0.5 - this.playerZ;
      return dx * dx + dy * dy + dz * dz <= 64.0;
   }

   boolean belongsTo(Object activeWorld, Object activeConnection, long activeEpoch) {
      return this.world == activeWorld && this.connection == activeConnection && this.epoch == activeEpoch;
   }
}
