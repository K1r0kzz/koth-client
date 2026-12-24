package dev.koth.visuals.module.impl.cosmetics.wings;

import dev.koth.visuals.KothBase;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.fabricmc.loader.api.FabricLoader;
import dev.koth.visuals.annotations.Nullable;

final class IrisShadowCompat {
   @Nullable
   private static final Object IRIS;
   @Nullable
   private static final MethodHandle SHADOW_PASS;

   private IrisShadowCompat() {
   }

   static boolean drawing() {
      if (IRIS != null && SHADOW_PASS != null) {
         try {
            return (boolean)SHADOW_PASS.invoke((Object)IRIS);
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
            Class classValue = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            invoke = classValue.getMethod("getInstance").invoke(null);
            virtual = MethodHandles.publicLookup().findVirtual(classValue, "isRenderingShadowPass", MethodType.methodType(boolean.class));
         } catch (LinkageError | ReflectiveOperationException exception) {
            KothBase.LOGGER.warn("KOTH could not ask Iris whether it draws its shadows", exception);
            invoke = null;
            virtual = null;
         }
      }

      IRIS = invoke;
      SHADOW_PASS = virtual;
   }
}
