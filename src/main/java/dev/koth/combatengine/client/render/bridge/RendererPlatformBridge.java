package dev.koth.combatengine.client.render.bridge;

import dev.koth.combatengine.client.gfx.resource.ResourceLoader;
import dev.koth.combatengine.client.gfx.util.ClientResources;

public final class RendererPlatformBridge implements ResourceLoader {
   @Override
   public String loadText(String path) {
      return ClientResources.readText(path);
   }

   @Override
   public byte[] loadBytes(String path) {
      return ClientResources.readBytes(path);
   }
}
