package dev.koth.combatengine.client.utils;

import dev.koth.combatengine.client.runtime.api.BlockStateView;
import dev.koth.combatengine.client.runtime.api.EntityView;
import dev.koth.combatengine.client.runtime.api.PlayerView;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;

public class WorldView {
   private final ClientWorld world;

   public WorldView(ClientWorld world) {
      this.world = world;
   }

   public EntityView[] getPlayers() {
      List<? extends PlayerEntity> players = this.world.getPlayers();
      EntityView[] result = new EntityView[players.size()];

      for (int index = 0; index < players.size(); index++) {
         result[index] = new PlayerView(players.get(index));
      }

      return result;
   }

   public EntityView[] getEntities() {
      ArrayList<EntityView> result = new ArrayList<>();

      for (Entity entity : this.world.getEntities()) {
         result.add(new EntityView(entity));
      }

      return result.toArray(new EntityView[0]);
   }

   public BlockStateView getBlock(int x, int y, int z) {
      return new BlockStateView(this.world.getBlockState(new BlockPos(x, y, z)));
   }
}
