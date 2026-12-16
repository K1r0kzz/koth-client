package dev.koth.combatengine.client.modules.impl.world;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.AttackKeyEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.interaction.BlockBreakingEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationManager;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public class Tunneler extends Module {
   private static final CharSequence SINGLE_BLOCK = CatalogText.literal("1x1");
   private static ChoiceSetting mode;
   private static BooleanSetting silent;
   private boolean breakingBlock;
   private boolean targetUpperBlock;
   private boolean aimingAtBlock;

   public Tunneler() {
      super(
         new ModuleInfo(CatalogText.literal("Tunneler"), CatalogText.literal("Automatically mines tunnels while walking forward"), ModuleCategory.WORLD, false)
      );
   }

   public static void appendBootstrapSettings(Tunneler Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, silent);
   }

   public static void assignBootstrapSettings(Tunneler Module, BooleanSetting preparedSilent, ChoiceSetting preparedMode) {
      silent = preparedSilent;
      mode = preparedMode;
   }

   @Override
   public void postInitialize() {
      this.breakingBlock = false;
      this.targetUpperBlock = true;
      this.aimingAtBlock = false;
      super.postInitialize();
   }

   @Subscribe
   private void onTick(ClientTickEvent event) {
      if (!this.isOutsideWorld()) {
         if (client.crosshairTarget instanceof BlockHitResult hit) {
            BlockPos position = hit.getBlockPos();
            Direction side = hit.getSide();
            if (client.world.getBlockState(position).isAir()) {
               this.breakingBlock = false;
               return;
            }

            if (client.interactionManager != null) {
               if (client.interactionManager.updateBlockBreakingProgress(position, side)) {
                  client.player.swingHand(Hand.MAIN_HAND);
                  this.breakingBlock = true;
               } else {
                  this.breakingBlock = false;
               }
            }
         }
      }
   }

   @Subscribe
   private void onPlayerInput(PlayerInputEvent event) {
      if (!this.isOutsideWorld()) {
         event.forward = true;
         event.backward = false;
         event.left = false;
         event.right = false;
         event.jump = false;
         event.sneak = false;
         event.allowMovementInFreecam = true;
      }
   }

   @Subscribe
   private void onMouseMovement(MouseMovementEvent.Post event) {
      if (!this.isOutsideWorld()) {
         Vec3d target = this.findTarget();
         if (target != null) {
            RotationManager manager = this.rotations();
            RotationSettings settings = RotationSettings.uniform(
               silent.getValue() ? RotationVisibility.SILENT : RotationVisibility.VISIBLE, AimTransition.EASED, 100.0F
            );
            if (manager.aim(this, RotationPriority.HIGH, target, settings)) {
               this.aimingAtBlock = true;
            }
         } else {
            if (this.aimingAtBlock && this.rotations().isAiming() && this.rotations().isOwnedBy(this)) {
               if (!this.rotations().beginReturn(this)) {
                  this.aimingAtBlock = false;
               }
            } else if (this.rotations().isOwnedBy(this)) {
               this.rotations().cancel(this);
               this.aimingAtBlock = false;
            }
         }
      }
   }

   private Vec3d findTarget() {
      if (client.player != null && client.world != null) {
         float yaw = client.player.getYaw();
         double radians = Math.toRadians(yaw);
         double forwardX = -Math.sin(radians);
         double forwardZ = Math.cos(radians);
         Vec3d playerPosition = client.player.getEntityPos();
         int y = (int)Math.floor(playerPosition.y);
         double x = playerPosition.x + forwardX;
         double z = playerPosition.z + forwardZ;
         if (mode.isSelected(SINGLE_BLOCK)) {
            BlockPos block = new BlockPos((int)Math.floor(x), y, (int)Math.floor(z));
            return client.world.getBlockState(block).isAir() ? null : Vec3d.ofCenter(block);
         } else {
            BlockPos lower = new BlockPos((int)Math.floor(x), y, (int)Math.floor(z));
            BlockPos upper = new BlockPos((int)Math.floor(x), y + 1, (int)Math.floor(z));
            boolean upperSolid = !client.world.getBlockState(upper).isAir();
            boolean lowerSolid = !client.world.getBlockState(lower).isAir();
            if (!upperSolid && !lowerSolid) {
               return null;
            } else {
               if (upperSolid && !lowerSolid) {
                  this.targetUpperBlock = true;
               } else if (!upperSolid && lowerSolid) {
                  this.targetUpperBlock = false;
               } else if (!this.breakingBlock) {
                  this.targetUpperBlock = !this.targetUpperBlock;
               }

               return Vec3d.ofCenter(this.targetUpperBlock ? upper : lower);
            }
         }
      } else {
         return null;
      }
   }

   @Subscribe
   private void onAttackKey(AttackKeyEvent event) {
      if (!this.isOutsideWorld()) {
         event.cancel();
      }
   }

   @Subscribe
   private void onBlockBreaking(BlockBreakingEvent.Pre event) {
      event.cancel();
   }

   @Override
   public void onDisable() {
      if (this.rotations().isOwnedBy(this)) {
         this.rotations().cancel(this);
      }

      this.aimingAtBlock = false;
      this.breakingBlock = false;
      this.targetUpperBlock = true;
      super.onDisable();
   }
}
