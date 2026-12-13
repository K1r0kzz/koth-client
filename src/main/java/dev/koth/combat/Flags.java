package dev.koth.combat;

/** Static cross-module flags Pvp modules read from each other (e.g. AutoObbyCrystal.R). */
public final class Flags {
    private Flags() {}
    /** Auto Obby Crystal is running a place/explode sequence (AutoObbyCrystal.R). */
    public static volatile boolean obbyCrystalBusy;
    /** An anchor sequence (Auto Anchor / Double Anchor / Anchor Placer) owns the hotbar. */
    public static volatile boolean anchorBusy;
    /** Auto Mace is mid-sequence. */
    public static volatile boolean maceBusy;
    /** A pearl catch module is mid-sequence. */
    public static volatile boolean pearlCatchBusy;
}
