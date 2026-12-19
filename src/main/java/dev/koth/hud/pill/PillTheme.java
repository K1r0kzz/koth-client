package dev.koth.hud.pill;

import dev.koth.render.Colorway;

/** The colours of the HUD: everything the elements draw asks here, so one "Colorway" choice restyles all of them. */
public final class PillTheme {
    private PillTheme() {}

    /** The colorway picked for the HUD. */
    public static Colorway way() { return Colorway.of(Colorway.DEFAULT, Colorway::theme); }

    /** Main accent (ARGB, opaque). */
    public static int accent() { return way().main(); }
    public static int second() { return way().second(); }
    public static int light() { return way().light(); }
    /** Colour of the slowly moving gradient at {@code offset} (0..1 along an element); still when motion is off. */
    public static int flow(float offset) { return way().at(offset); }

    /** Surfaces (ARGB, translucent) and the hairline on their edge. */
    public static int fill() { return PillKit.FILL; }
    public static int fillDark() { return PillKit.FILL_DARK; }
    public static int edge() { return 0x16FFFFFF; }

    public static int ink() { return PillKit.INK; }
    public static int muted() { return PillKit.MUTED; }
    public static int dot() { return PillKit.DOT; }
}
