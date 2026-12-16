package dev.koth.engine.world;

import dev.koth.engine.utils.HandleTime;
import net.minecraft.util.math.Vec3d;

public interface ChargeAmountApi {
   default boolean canSelectedInventory(int selectedInventoryValue) {
      return this.canSelectedInventoryForInt(selectedInventoryValue);
   }

   float getAmount();

   default void update() {
   }

   default float[] getEyeAction(Vec3d vec) {
      return null;
   }

   boolean isLedgerHandswap();

   boolean isFlag();

   boolean canAmountAbsorption(float var1, float var2, boolean var3);

   HandleTime getSupplier();

   double getAmountDouble();

   default boolean isFlag2() {
      return false;
   }

   float getAmountFloat();

   void handleBlock(float var1, float var2);

   long getTime();

   boolean canSelectedInventoryForInt(int var1);

   boolean isSprintSneak();

   void handleEyeAction(Vec3d var1, boolean var2);

   long getTimeLong();

   double getAmount4();
}
