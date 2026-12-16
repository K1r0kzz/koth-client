package dev.koth.engine.utils;

import dev.koth.engine.core.Module;

public final class ScissorTgtUtils {
   public static ScissorTgtHandler.Snapshot getInstance(ScissorTgtHandler scissorTgtHandler) {
      if (scissorTgtHandler == null) {
         return ScissorTgtHandler.Snapshot.INSTANCE;
      } else {
         try {
            ScissorTgtHandler.Snapshot instanceMenu = scissorTgtHandler.getStatusSnapshot();
            return instanceMenu != null ? instanceMenu : ScissorTgtHandler.Snapshot.INSTANCE;
         } catch (RuntimeException var2) {
            return ScissorTgtHandler.Snapshot.INSTANCE;
         }
      }
   }

   private ScissorTgtUtils() {
   }

   public static ScissorTgtHandler.Snapshot getMenuTurnData(Module Module) {
      return Module instanceof ScissorTgtHandler scissorTgtHandler ? getInstance(scissorTgtHandler) : null;
   }
}
