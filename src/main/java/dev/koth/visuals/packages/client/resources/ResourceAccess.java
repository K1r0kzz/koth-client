package dev.koth.visuals.packages.client.resources;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.lwjgl.system.MemoryUtil;

public final class ResourceAccess {
   private ResourceAccess() {
   }

   public static Path path(String text) throws IOException {
      ModContainer modContainer = FabricLoader.getInstance()
         .getModContainer("kothclient")
         .orElseThrow(() -> new IOException("KOTH mod container not found"));
      return modContainer.findPath(text).orElseThrow(() -> new IOException("Missing bundled resource: " + text));
   }

   public static InputStream open(String text) throws IOException {
      return Files.newInputStream(path(text));
   }

   public static byte[] bytes(String text) throws IOException {
      return Files.readAllBytes(path(text));
   }

   public static ByteBuffer direct(String text) throws IOException {
      byte[] bytes = bytes(text);
      ByteBuffer memAlloc = MemoryUtil.memAlloc(bytes.length);
      memAlloc.put(bytes).flip();
      return memAlloc;
   }
}
