package dev.koth.engine.categories.combat;

import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.InventoryPlayer;
import dev.koth.engine.utils.PlayerCrystalUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.Entity.RemovalReason;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;

public class CrystalOptimizer extends Module {
   public CrystalOptimizer() {
      super("Crystal Optimizer", IconsPngType.COMBAT);
   }

   @Override
   public void onPacketSend(InventoryPlayer inventoryPlayer) {
      if (inventoryPlayer.packet instanceof PlayerInteractEntityC2SPacket playerInteractEntityC2SPacke
         && mc.world != null
         && mc.player != null
         && PlayerCrystalUtils.canHandleFlag(playerInteractEntityC2SPacke)) {
         Entity entityById = mc.world.getEntityById(PlayerCrystalUtils.getEntityId(playerInteractEntityC2SPacke));
         if (entityById instanceof EndCrystalEntity && mc.player.getStatusEffect(StatusEffects.WEAKNESS) == null) {
            entityById.setRemoved(RemovalReason.KILLED);
            entityById.onRemoved();
         }
      }
   }
}
