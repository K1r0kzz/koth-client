package dev.koth.addon.fx.gui;

/** KothVisuals colour helper (ARGB to ImGui ABGR); kept so ported code compiles unchanged. */
public final class GuiPalette {
   private GuiPalette() {}
   public static int abgr(int argb) { return argb & -16711936 | argb >> 16 & 0xFF | (argb & 0xFF) << 16; }
}
