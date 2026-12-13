package dev.koth.donut.finder;

/** A rectangle of chunks, both corners included. */
public record ChunkBounds(int minX, int minZ, int maxX, int maxZ) {
  /** The overlap of the two, or null when they do not overlap. */
  public ChunkBounds meet(ChunkBounds other) {
    int x0 = Math.max(minX, other.minX), x1 = Math.min(maxX, other.maxX);
    int z0 = Math.max(minZ, other.minZ), z1 = Math.min(maxZ, other.maxZ);
    return x0 <= x1 && z0 <= z1 ? new ChunkBounds(x0, z0, x1, z1) : null;
  }

  /** The square of chunks within {@code radius} of (cx, cz). */
  public static ChunkBounds around(int cx, int cz, int radius) {
    return new ChunkBounds(cx - radius, cz - radius, cx + radius, cz + radius);
  }

  public boolean holds(int cx, int cz) {
    return cx >= minX && cx <= maxX && cz >= minZ && cz <= maxZ;
  }
}
