package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.interaction.BlockInteractEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.lifecycle.ScreenChangeEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.utils.strings.Concat;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.gui.screen.ingame.ShulkerBoxScreen;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public class HighJump extends Module {
   private static final CharSequence NORMAL_MODE = Concat.strings("Normal");
   private static final CharSequence SHULKER_MODE = Concat.strings("Shulker");
   private static final int PLACEMENT_TIMEOUT = 20;
   private static ChoiceSetting mode;
   private static FloatSetting lift;
   private static IntSetting ticks;
   private BlockPos pendingPlacement;
   private int placementTimeoutTicks;
   private int remainingJumpTicks;

   public HighJump() {
      super(new ModuleInfo(CatalogText.literal("High Jump"), CatalogText.literal("Boosts upward when jumping"), ModuleCategory.MOVEMENT, false));
   }

   @Override
   public void postInitialize() {
      ticks.tooltip("Timing");
   }

   @Override
   public CharSequence getSuffix() {
      return mode.getValue();
   }

   @Subscribe
   private void onPlayerInput(PlayerInputEvent event) {
      if (!this.isOutsideWorld() && mode.isSelected(NORMAL_MODE)) {
         if (event.jump && client.player.isOnGround()) {
            this.remainingJumpTicks = ticks.getValue();
         }
      }
   }

   @Subscribe
   private void onBlockInteract(BlockInteractEvent.Post event) {
      if (!this.isOutsideWorld() && mode.isSelected(SHULKER_MODE)) {
         BlockPos position = event.getHit().getBlockPos();
         if (this.isShulkerBox(position) && this.isPlayerNear(position)) {
            this.pendingPlacement = position.toImmutable();
            this.placementTimeoutTicks = 20;
         }
      }
   }

   @Subscribe
   private void onScreenChange(ScreenChangeEvent event) {
      if (mode.isSelected(SHULKER_MODE) && event.getScreen() instanceof ShulkerBoxScreen) {
         if (this.pendingPlacement != null && this.placementTimeoutTicks > 0) {
            if (this.isShulkerBox(this.pendingPlacement) && this.isPlayerNear(this.pendingPlacement)) {
               this.remainingJumpTicks = ticks.getValue();
               this.pendingPlacement = null;
               this.placementTimeoutTicks = 0;
            }
         }
      }
   }

   @Subscribe
   private void onClientTick(ClientTickEvent event) {
      if (this.isOutsideWorld()) {
         this.clearJumpState();
      } else {
         if (this.placementTimeoutTicks > 0 && --this.placementTimeoutTicks == 0) {
            this.pendingPlacement = null;
         }

         if (this.remainingJumpTicks > 0) {
            if (!client.player.hasVehicle() && !client.player.isTouchingWater() && !client.player.isInLava()) {
               Vec3d velocity = client.player.getVelocity();
               client.player.setVelocity(velocity.x, Math.max(velocity.y, (double)lift.getValue()), velocity.z);
               client.player.setOnGround(false);
               this.remainingJumpTicks--;
            } else {
               this.remainingJumpTicks = 0;
            }
         }
      }
   }

   @Override
   public void onDisable() {
      super.onDisable();

      try {
         Class.forName(BlockPos.class.getName(), true, BlockPos.class.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }

      this.pendingPlacement = null;
      this.placementTimeoutTicks = 0;
      this.remainingJumpTicks = 0;
   }

   private boolean isShulkerBox(BlockPos position) {
      return client.world.getBlockState(position).getBlock() instanceof ShulkerBoxBlock;
   }

   private boolean isPlayerNear(BlockPos position) {
      return client.player.getBoundingBox().intersects(new Box(position).expand(0.25));
   }

   private void clearJumpState() {
      try {
         Class.forName(BlockPos.class.getName(), true, BlockPos.class.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }

      this.pendingPlacement = null;
      this.placementTimeoutTicks = 0;
      this.remainingJumpTicks = 0;
   }

   public static void appendBootstrapSettings(HighJump Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, lift);
      CatalogSettings.append(Module, ticks);
   }

   public static void assignBootstrapSettings(HighJump Module, ChoiceSetting preparedMode, IntSetting preparedTicks, FloatSetting preparedLift) {
      mode = preparedMode;
      ticks = preparedTicks;
      lift = preparedLift;
   }
}
