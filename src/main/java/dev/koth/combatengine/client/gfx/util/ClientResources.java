package dev.koth.combatengine.client.gfx.util;

import dev.koth.combatengine.client.KothCombatClient;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

public final class ClientResources {
   private ClientResources() {
   }

   public static byte[] readBytes(String path) {
      Identifier loc = resolve(path);

      try {
         byte[] var3;
         try (InputStream in = MinecraftClient.getInstance().getResourceManager().open(loc)) {
            var3 = in.readAllBytes();
         }

         return var3;
      } catch (IOException var7) {
         throw new RuntimeException("Failed to read resource: " + loc, var7);
      }
   }

   public static String readText(String path) {
      return new String(readBytes(path), StandardCharsets.UTF_8);
   }

   private static Identifier resolve(String path) {
      if (path != null && !path.isEmpty()) {
         return path.indexOf(58) >= 0 ? Identifier.of(path) : Identifier.of(KothCombatClient.ID, path);
      } else {
         throw new IllegalArgumentException("Resource path is empty");
      }
   }
}
