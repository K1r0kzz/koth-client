package dev.koth.engine.utils;

final class SusMobProximityPolicy {
   private SusMobProximityPolicy() {
   }

   static SusMobProximityPolicy.Bounds mobBounds(int x, int y, int z, double radius) {
      return new SusMobProximityPolicy.Bounds(x - radius, y - radius, z - radius, x + 1 + radius, y + 1 + radius, z + 1 + radius);
   }

   static SusMobProximityPolicy.Bounds playerBounds(int x, int y, int z) {
      return new SusMobProximityPolicy.Bounds(x - 8.0, y - 8.0, z - 8.0, x + 9.0, y + 9.0, z + 9.0);
   }

   static boolean includesPlayer(boolean self, boolean spectator) {
      return !self && !spectator;
   }

   record Bounds(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
   }
}
