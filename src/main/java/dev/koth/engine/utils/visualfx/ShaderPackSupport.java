package dev.koth.engine.utils.visualfx;

import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;

public final class ShaderPackSupport {
   private static final boolean IRIS_LOADED = FabricLoader.getInstance().isModLoaded("iris");
   private static Method instance;
   private static Method active;

   public static boolean active() {
      if (!IRIS_LOADED) {
         return false;
      } else {
         try {
            if (instance == null) {
               Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
               Method getter = api.getMethod("getInstance");
               Method query = api.getMethod("isShaderPackInUse");
               active = query;
               instance = getter;
            }

            return (Boolean)active.invoke(instance.invoke(null));
         } catch (LinkageError | ReflectiveOperationException var3) {
            return true;
         }
      }
   }

   private ShaderPackSupport() {
   }
}
