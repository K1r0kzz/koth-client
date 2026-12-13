package dev.koth.donut;

public final class LookupSupport {
  public float amount;
  public float amount2 = 1.0F;
  /** Estimated chance (0..1) that the chunk really hides something; -1 when unknown. */
  public float chance = -1;
  public boolean enabled;
}
