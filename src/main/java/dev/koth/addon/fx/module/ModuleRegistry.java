package dev.koth.addon.fx.module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The ported KothVisuals modules. KOTH owns enable state and settings (see dev.koth.addon.fx.KothFxVisuals). */
public final class ModuleRegistry {
   private static final List<ClientModule> MODULES = new ArrayList<>();
   private ModuleRegistry() {}

   public static synchronized void add(ClientModule module) { MODULES.add(module); }
   public static List<ClientModule> all() { return Collections.unmodifiableList(MODULES); }
   public static ClientModule byName(String name) {
      for (ClientModule module : MODULES) if (module.name().equals(name)) return module;
      return null;
   }
   public static <T extends ClientModule> T get(Class<T> type) {
      for (ClientModule module : MODULES) if (type.isInstance(module)) return type.cast(module);
      return null;
   }
   public static List<ClientModule> enabled() {
      List<ClientModule> list = new ArrayList<>();
      for (ClientModule module : MODULES) if (module.isEnabled()) list.add(module);
      return list;
   }
   static void switched(ClientModule module) {}
}
