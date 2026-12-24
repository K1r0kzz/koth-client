package dev.koth.visuals;

import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Relleno: el arranque del cliente KOTH no se porta; KOTH arranca los visuales. */
public final class KothBase {
   public static final String MOD_ID = "kothgfx";
   public static final Logger LOGGER = LoggerFactory.getLogger("KOTH/Visuals");
   public static final boolean DEV = false;

   private KothBase() {
   }

   public static Identifier id(String path) {
      return Identifier.of(MOD_ID, path);
   }
}
