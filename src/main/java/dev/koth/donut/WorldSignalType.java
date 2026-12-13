package dev.koth.donut;

public enum WorldSignalType {
  AMETHYST(6.0, 16),
  KELP(2.0, 6),
  BAMBOO(2.0, 6),
  BERRIES(2.0, 5),
  VINES(2.0, 6),
  DRIPSTONE(2.0, 5),
  /** Bee nest or hive full of honey: bees worked there for a long time, so someone stayed nearby. */
  BEEHIVE(16.0, 3);

  public final double weight;
  public final int count;

  WorldSignalType(double weight2, int count2) {
    this.weight = weight2;
    this.count = count2;
  }
}
