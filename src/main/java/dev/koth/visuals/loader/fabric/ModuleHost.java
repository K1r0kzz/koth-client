package dev.koth.visuals.loader.fabric;

import dev.koth.visuals.packages.client.ClientImpl;

/** Relleno: el loader no se porta; solo entrega la implementación local del puente. */
public final class ModuleHost {
   private static ClientImpl client;

   public static Object current(String id) {
      if (!"client".equals(id)) {
         return null;
      }

      if (client == null) {
         client = new ClientImpl();
      }

      return client;
   }
}
