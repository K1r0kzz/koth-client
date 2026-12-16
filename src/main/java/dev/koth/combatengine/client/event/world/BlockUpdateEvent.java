package dev.koth.combatengine.client.event.world;

import dev.koth.combatengine.client.event.Event;
import java.lang.invoke.MethodHandles;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;

public class BlockUpdateEvent extends Event {
   private final BlockPos position;
   private final BlockState state;

   public BlockUpdateEvent(BlockPos position, BlockState state) {
      this.position = position;
      this.state = state;
   }

   public BlockPos getPosition() {
      initializePayloadClass(BlockPos.class);
      return this.position;
   }

   public BlockState getState() {
      initializePayloadClass(BlockState.class);
      return this.state;
   }

   private static void initializePayloadClass(Class<?> type) {
      try {
         MethodHandles.lookup().ensureInitialized(type);
      } catch (IllegalAccessException var2) {
         throw new IllegalStateException("Minecraft payload class is not accessible", var2);
      }
   }
}
