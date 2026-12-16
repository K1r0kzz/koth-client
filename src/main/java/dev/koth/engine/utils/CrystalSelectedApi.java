package dev.koth.engine.utils;

import dev.koth.engine.entity.ImmutablePos;

public interface CrystalSelectedApi {
   boolean isFlag();

   boolean canLedgerHandswap(ImmutablePos var1);

   void handleSelectedInventory(int var1);

   default void update() {
   }

   default boolean isFlag2() {
      return false;
   }

   default boolean canSelectedInventory(int selectedInventoryValue) {
      return false;
   }

   default float[] getActionCrystal(float actionCrystalValue, float actionCrystalValue2) {
      return null;
   }

   void handleCrystal(float var1, float var2);

   float[] getTrackAction(float var1, float var2, float var3, float var4, boolean var5);
}
