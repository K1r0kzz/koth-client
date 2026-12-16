package dev.koth.combatengine.client.runtime.api;

import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;

public class BlockStateView {
   private final BlockState state;

   public BlockStateView(BlockState state) {
      this.state = state;
   }

   public boolean isAir() {
      return this.state.isAir();
   }

   public String getId() {
      return Registries.BLOCK.getId(this.state.getBlock()).toString();
   }
}
