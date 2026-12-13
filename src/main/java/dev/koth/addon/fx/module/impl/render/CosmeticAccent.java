package dev.koth.addon.fx.module.impl.render;

/** Cosmetics in "Theme" colour follow the KOTH accent. */
final class CosmeticAccent {
   private CosmeticAccent() {}
   static int argb() { return dev.koth.client.KothClient.accent() | 0xFF000000; }
}
