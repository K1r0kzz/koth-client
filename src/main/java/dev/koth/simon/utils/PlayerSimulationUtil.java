package dev.koth.simon.utils;

import dev.koth.mixin.SimonLivingEntityAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;

/** chat-v4 gg.simon.utils.PlayerSimulationUtil (the copy used by the movement simulation). */
public class PlayerSimulationUtil {
   /** chat-v4 I(EntityPlayer): a remote-player copy of the given player. */
   public static OtherClientPlayerEntity I(PlayerEntity entityPlayer) {
      OtherClientPlayerEntity entityOtherPlayerMP = new OtherClientPlayerEntity(MinecraftClient.getInstance().world, entityPlayer.getGameProfile());
      // chat-v4 copyDataFrom(player, true); the 1.21.11 entity copy is Entity.copyFrom
      entityOtherPlayerMP.copyFrom(entityPlayer);
      s(entityOtherPlayerMP, entityPlayer);
      return entityOtherPlayerMP;
   }

   /** chat-v4 s(target, source). */
   public static void s(PlayerEntity entityPlayer, PlayerEntity entityPlayer2) {
      entityPlayer.setPos(entityPlayer2.getX(), entityPlayer2.getY(), entityPlayer2.getZ());
      entityPlayer.lastX = entityPlayer2.lastX;
      entityPlayer.lastY = entityPlayer2.lastY;
      entityPlayer.lastZ = entityPlayer2.lastZ;
      entityPlayer.lastRenderX = entityPlayer2.lastRenderX;
      entityPlayer.lastRenderY = entityPlayer2.lastRenderY;
      entityPlayer.lastRenderZ = entityPlayer2.lastRenderZ;
      entityPlayer.setBoundingBox(entityPlayer2.getBoundingBox().expand(0.0, 0.0, 0.0));
      entityPlayer.setVelocity(entityPlayer2.getVelocity());
      // chat-v4 FreeLook branch: KOTH has no chat-v4 FreeLook
      entityPlayer.setYaw(entityPlayer2.getYaw());
      entityPlayer.lastYaw = entityPlayer2.lastYaw;
      entityPlayer.setPitch(entityPlayer2.getPitch());
      entityPlayer.lastPitch = entityPlayer2.lastPitch;
      entityPlayer.forwardSpeed = entityPlayer2.forwardSpeed;
      entityPlayer.sidewaysSpeed = entityPlayer2.sidewaysSpeed;
      entityPlayer.setSprinting(entityPlayer2.isSprinting());
      entityPlayer.setMovementSpeed(entityPlayer2.getMovementSpeed());
      // chat-v4 ForgeVersion.MC_1_17.v() (version < 1.17) guards t(y()): false on 1.21.11, so it is not applied.
      ((SimonLivingEntityAccessor)entityPlayer).simon$setJumpingCooldown(((SimonLivingEntityAccessor)entityPlayer2).simon$getJumpingCooldown());
      // chat-v4 1.20.6+ K(u()) copies stepHeight; 1.21.11 step height is the STEP_HEIGHT attribute (copied by copyFrom)
   }
}
