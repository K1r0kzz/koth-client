package dev.koth.simon.blockin;

import dev.koth.simon.utils.PlayerSimulationUtil;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;

/**
 * chat-v4 gg.simon.module.blatant.blockin.BlockPathPlanner, the part AutoMace uses: a copy of the player run through
 * the 1.21.4+ movement controller. AutoMace sets no rotation controller on it, so chat-v4's rotation update and the
 * adaptive-rotation movement adjustment never run (rotationController stays null).
 */
public class BlockPathPlanner {
   private final PlayerEntity sourcePlayer;
   private final ClientPlayerEntity localPlayer;
   private final PlayerEntity simulatedPlayer;
   private final BlockPlacementGraph initialSnapshot;
   private final BlockInEntityMovementController movementController;
   private boolean restoreYawPending;
   private boolean movementKeysAdjusted;
   private float savedYaw;

   public BlockPathPlanner(PlayerEntity entityPlayer, ClientPlayerEntity entityPlayerSP, ClientWorld world, BlockPlacementGraph blockPlacementGraph) {
      this.sourcePlayer = entityPlayer;
      this.localPlayer = entityPlayerSP;
      this.simulatedPlayer = PlayerSimulationUtil.I(entityPlayer);
      this.initialSnapshot = blockPlacementGraph;
      this.movementController = new BlockInEntityMovementController(this.simulatedPlayer, entityPlayerSP, entityPlayer, world);
      this.initializeMovementController();
   }

   public void applySnapshot(BlockPlacementGraph snapshot) {
      this.movementController.applySnapshot(snapshot);
   }

   public void initializeMovementController() {
      this.movementController.initialize();
   }

   public PlayerEntity getSimulatedPlayer() {
      return this.simulatedPlayer;
   }

   public void restoreSnapshotInput() {
      this.movementController
         .setInput(
            this.initialSnapshot.forwardKeyDown,
            this.initialSnapshot.backwardKeyDown,
            this.initialSnapshot.leftKeyDown,
            this.initialSnapshot.rightKeyDown,
            this.initialSnapshot.jumpKeyDown,
            this.initialSnapshot.sneakKeyDown
         );
   }

   public void simulateTick() {
      this.simulateTick(true);
   }

   public void simulateTick(boolean updateRotation) {
      // chat-v4 updateRotation(): no rotation controller set
      this.simulatedPlayer.lastYaw = this.simulatedPlayer.getYaw();
      this.simulatedPlayer.lastPitch = this.simulatedPlayer.getPitch();
      this.simulatedPlayer.lastX = this.simulatedPlayer.getX();
      this.simulatedPlayer.lastY = this.simulatedPlayer.getY();
      this.simulatedPlayer.lastZ = this.simulatedPlayer.getZ();
      this.movementController.tick();
      if (this.restoreYawPending) {
         this.simulatedPlayer.setYaw(this.savedYaw);
         this.simulatedPlayer.setHeadYaw(this.savedYaw);
         this.restoreYawPending = false;
      }

      if (this.movementKeysAdjusted) {
         this.restoreSnapshotInput();
         this.movementKeysAdjusted = false;
      }
   }
}
