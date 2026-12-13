package dev.koth.donut;

public final class LookupSupport2 {
  public double value;
  public double value2;
  public double value3;
  public double value4;
  public float amount = 16.0F;
  public float amount2 = 16.0F;
  public float amount3;
  public float amount4 = 1.0F;
  /** Estimated chance (0..1) that the zone really hides something; -1 when unknown. */
  public float chance = -1;
  public boolean enabled;

  public LookupSupport2(double value32, double value42) {
    this.value = this.value3 = value32;
    this.value2 = this.value4 = value42;
  }
}
