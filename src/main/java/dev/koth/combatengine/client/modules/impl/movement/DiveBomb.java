package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationManager;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.mixin.accessor.MinecraftClientAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.utils.CooldownTimer;
import dev.koth.combatengine.client.utils.WeakRefSet;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;

public class DiveBomb extends Module {
   private static BooleanSetting autoJump;
   private static BooleanSetting silentAim;
   private static BooleanSetting switchback;
   private static IntSetting tickDelay;
   private static KeybindSetting diveBomb;
   private static KeybindSetting instantDiveBomb;
   private boolean throwActive;
   private boolean previousNormalPress;
   private boolean previousInstantPress;
   private CooldownTimer throwTimer;
   private boolean rotationRequested;
   private int throwStage;
   private DiveBombSequence instantSequence;
   private static int sharedControlState;

   public DiveBomb() {
      super(new ModuleInfo(CatalogText.literal("Dive Bomb"), CatalogText.literal("Tp to the sky with a wind charge and enderpearl"), ModuleCategory.MOVEMENT));
   }

   @Override
   public void postInitialize() {
      this.throwActive = false;
      this.previousNormalPress = false;
      this.previousInstantPress = false;
      this.throwTimer = new CooldownTimer();
      this.rotationRequested = false;
      this.throwStage = 0;
      this.instantSequence = null;
      tickDelay.tooltip("Timing");
   }

   @Override
   public void onDisable() {
      WeakRefSet.remove(this);
      this.releaseRotationIfRequested();
      this.throwActive = false;
      this.previousNormalPress = false;
      this.previousInstantPress = false;
      this.instantSequence = null;
      DeferredActionQueue.finish(this, false);
      this.throwTimer.reset();
      this.throwStage = 0;
      super.onDisable();
   }

   @Subscribe
   public void onPlayerInput(PlayerInputEvent event) {
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         if (autoJump.getValue() && this.throwActive && this.instantSequence == null && client.player.isOnGround()) {
            event.jump = true;
         }

         if (this.throwActive) {
            event.forward = false;
            event.backward = false;
            event.left = false;
            event.right = false;
         }

         this.handleInstantPress();
         if (this.instantSequence != null) {
            if (this.instantSequence.tick()) {
               this.finishInstantSequence();
            }
         } else if (this.throwActive || this.hasRequiredHotbarItems() && !this.hasItemCooldown()) {
            boolean pressed = diveBomb.getKey().isPressed();
            if (pressed && !this.previousNormalPress) {
               if (this.rotations().snapshot().target() != null && !this.rotations().canRequest(this, RotationPriority.HIGH)) {
                  return;
               }

               this.throwActive = true;
               this.throwStage = 0;
            }

            this.previousNormalPress = pressed;
            if (this.throwActive && this.rotations().isAiming()) {
               float pitch = silentAim.getValue() ? this.rotations().effectiveRotation().pitch() : client.player.getPitch();
               if (!(pitch >= -89.5F)) {
                  if (this.throwStage == 0) {
                     if (this.hasItemCooldown()) {
                        return;
                     }

                     int pearlSlot = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.ENDER_PEARL);
                     if (pearlSlot == -1 || !DeferredActionQueue.ensureSelected(this, pearlSlot, -1, false)) {
                        this.finishNormalSequence();
                        return;
                     }

                     this.useItem();
                     this.throwTimer.reset();
                     this.throwStage = 1;
                  } else if (this.throwStage == 1) {
                     if (this.throwTimer.hasElapsedTicks(tickDelay.getValue())) {
                        this.throwStage = 2;
                     }
                  } else if (this.throwStage == 2) {
                     int chargeSlot = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.WIND_CHARGE);
                     if (chargeSlot == -1 || !DeferredActionQueue.ensureSelected(this, chargeSlot, -1, false)) {
                        this.finishNormalSequence();
                        return;
                     }

                     this.useItem();
                     this.throwTimer.reset();
                     this.throwStage = 3;
                  } else if (this.throwStage == 3 && this.throwTimer.hasElapsedTicks(1)) {
                     this.finishNormalSequence();
                  }
               }
            }
         }
      }
   }

   private boolean hasRequiredHotbarItems() {
      return InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.WIND_CHARGE) != -1
         && InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.ENDER_PEARL) != -1;
   }

   private boolean hasItemCooldown() {
      return client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.ENDER_PEARL))
         || client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.WIND_CHARGE));
   }

   private void handleInstantPress() {
      boolean pressed = instantDiveBomb.getKey().isPressed();
      if (pressed && !this.previousInstantPress) {
         this.startInstantSequence();
      }

      this.previousInstantPress = pressed;
   }

   private void startInstantSequence() {
      if (!this.throwActive && this.instantSequence == null && !this.hasItemCooldown()) {
         if (client.interactionManager != null && !client.player.isSpectator()) {
            int originalSlot = client.player.getInventory().getSelectedSlot();
            boolean moveCharge = !client.player.getOffHandStack().isOf(Items.WIND_CHARGE);
            int chargeSlot = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.WIND_CHARGE);
            int pearlSlot = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.ENDER_PEARL);
            if (!moveCharge || chargeSlot != -1) {
               if (client.player.getMainHandStack().isOf(Items.ENDER_PEARL) || pearlSlot != -1) {
                  if (this.rotations().snapshot().target() == null || this.rotations().canRequest(this, RotationPriority.HIGH)) {
                     this.throwActive = true;
                     this.throwStage = 0;
                     WeakRefSet.add(this);
                     this.instantSequence = new DiveBombSequence(
                        client,
                        originalSlot,
                        chargeSlot,
                        pearlSlot,
                        moveCharge,
                        () -> ThrowInventoryOperations.swapHands(client),
                        this::useItem,
                        () -> silentAim.getValue() ? this.rotations().effectiveRotation().pitch() : client.player.getPitch()
                     );
                  }
               }
            }
         }
      }
   }

   private void finishInstantSequence() {
      WeakRefSet.remove(this);
      this.instantSequence = null;
      this.throwActive = false;
      this.throwStage = 0;
      this.releaseRotationIfRequested();
   }

   private void finishNormalSequence() {
      this.throwActive = false;
      this.throwStage = 0;
      if (!switchback.getValue()) {
         DeferredActionQueue.finish(this, false);
      }

      this.releaseRotationIfRequested();
   }

   private void releaseRotationIfRequested() {
      if (this.rotationRequested) {
         if (!silentAim.getValue() || !this.rotations().beginReturn(this)) {
            this.rotationRequested = false;
         }
      }
   }

   @Subscribe
   public void onMouseMovement(MouseMovementEvent.Post event) {
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         if (!this.throwActive && this.rotationRequested) {
            if (this.throwTimer.hasElapsedTicks(1)) {
               this.releaseRotationIfRequested();
            }
         } else if (this.throwActive) {
            RotationManager manager = this.rotations();
            float yaw;
            if (manager.isAiming() && manager.isSilentRotationActive()) {
               yaw = manager.effectiveRotation().yaw();
            } else {
               yaw = silentAim.getValue() ? manager.effectiveRotation().yaw() : client.player.getYaw();
            }

            Vec3d aimPoint = client.player.getEyePos().add(Vec3d.fromPolar(-89.9F, yaw).multiply(10.0));
            manager.aim(
               this,
               RotationPriority.HIGH,
               aimPoint,
               RotationSettings.uniform(silentAim.getValue() ? RotationVisibility.SILENT : RotationVisibility.VISIBLE, AimTransition.EASED, 450.0F)
            );
            this.rotationRequested = true;
         }
      }
   }

   @Subscribe
   public void onHandleInput(HandleInputEvent.Pre event) {
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         if (switchback.getValue()) {
            if (!this.throwActive && DeferredActionQueue.contains(this) && this.throwTimer.hasElapsedTicks(1)) {
               DeferredActionQueue.finish(this);
            }
         }
      }
   }

   private void useItem() {
      ((MinecraftClientAccessor)client).invokeDoItemUse();
   }

   public static void appendBootstrapSettings(DiveBomb Module) {
      CatalogSettings.append(Module, autoJump);
      CatalogSettings.append(Module, silentAim);
      CatalogSettings.append(Module, switchback);
      CatalogSettings.append(Module, tickDelay);
      CatalogSettings.append(Module, diveBomb);
      CatalogSettings.append(Module, instantDiveBomb);
   }

   public static void assignBootstrapSettings(
      DiveBomb Module,
      IntSetting preparedTickDelay,
      BooleanSetting preparedAutoJump,
      KeybindSetting preparedInstantDiveBomb,
      BooleanSetting preparedSilentAim,
      KeybindSetting preparedDiveBomb,
      BooleanSetting preparedSwitchback
   ) {
      tickDelay = preparedTickDelay;
      autoJump = preparedAutoJump;
      instantDiveBomb = preparedInstantDiveBomb;
      silentAim = preparedSilentAim;
      diveBomb = preparedDiveBomb;
      switchback = preparedSwitchback;
   }

   public static int readSharedControlState() {
      return sharedControlState;
   }

   public static void writeSharedControlState(int value) {
      sharedControlState = value;
   }

   public static int getSharedControlFallbackValue() {
      int state = readSharedControlState();
      return state == 0 ? 73 : 0;
   }

   static {
      if (readSharedControlState() != 0) {
         writeSharedControlState(6);
      }
   }
}
