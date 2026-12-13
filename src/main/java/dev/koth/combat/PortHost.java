package dev.koth.combat;

import com.google.gson.JsonElement;

/** Implemented by KOTH: the port never touches KOTH classes directly, only this bridge. */
public interface PortHost {
    /** Current value of a module setting (the saved one, or the default from the catalog). */
    JsonElement value(String module, String key);

    /** Whether the module is switched on in KOTH. */
    boolean enabled(String module);

    /** Switches a module on/off through KOTH (GUI state, notice and config stay in sync). */
    void setEnabled(String module, boolean enabled);

    /** Short in-game notice (KOTH toast). */
    void notify(String module, String message);

    /** 3D box in world coordinates (drawn through KOTH's world batch). Colors are ARGB; 0 skips that part. */
    void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int fill, int outline);

    /** Quad in world coordinates with one ARGB colour per vertex (chat-v4 fillGradientQuad). */
    default void quad(double x1, double y1, double z1, int c1, double x2, double y2, double z2, int c2,
                      double x3, double y3, double z3, int c3, double x4, double y4, double z4, int c4) {}

    /** 3D line in world coordinates. */
    void line(double x1, double y1, double z1, double x2, double y2, double z2, int color, float width);

    /** Whether a player is on the KOTH friend list. */
    boolean friend(String name);
    /** KOTH accent colour (ARGB), for ported visuals that follow the theme. */
    default int accent() { return 0xFF9B7BFF; }
}
