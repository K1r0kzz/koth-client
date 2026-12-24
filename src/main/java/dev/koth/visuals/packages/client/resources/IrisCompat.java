package dev.koth.visuals.packages.client.resources;

import dev.koth.visuals.KothBase;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.fabricmc.loader.api.FabricLoader;
import dev.koth.visuals.annotations.Nullable;

public final class IrisCompat {
   @Nullable
   private static final Object IRIS;
   @Nullable
   private static final MethodHandle IN_USE;

   private IrisCompat() {
   }

   public static boolean inUse() {
      if (IRIS != null && IN_USE != null) {
         try {
            return (boolean)IN_USE.invoke((Object)IRIS);
         } catch (Throwable error) {
            return false;
         }
      } else {
         return false;
      }
   }

   static {
      Object invoke = null;
      MethodHandle virtual = null;
      if (FabricLoader.getInstance().isModLoaded("iris")) {
         try {
            Class classValue = Class.forName(
               "net.irisshaders.iris.api.v0.IrisApi"
            );
            invoke = classValue.getMethod("getInstance").invoke(null);
            virtual = MethodHandles.publicLookup()
               .findVirtual(
                  classValue,
                  "isShaderPackInUse",
                  MethodType.methodType(boolean.class)
               );
         } catch (LinkageError | ReflectiveOperationException exception) {
            KothBase.LOGGER
               .warn(
                  "KOTH could not ask Iris whether a shader pack is in use",
                  exception
               );
            invoke = null;
            virtual = null;
         }
      }

      IRIS = invoke;
      IN_USE = virtual;
   }
}
