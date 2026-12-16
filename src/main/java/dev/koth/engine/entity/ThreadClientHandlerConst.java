package dev.koth.engine.entity;

import net.minecraft.entity.Entity;

public interface ThreadClientHandlerConst {
   ThreadClientHandlerConst.Result resolveAttackIntercept(Object var1, Entity var2);

   default int getHandlerPriority() {
      return 500;
   }

   public static enum Result {
      PASS,
      BLOCK,
      HANDLED;
   }
}
