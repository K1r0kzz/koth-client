package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.keyboard.KeybindingCache;
import dev.koth.combatengine.client.mixin.accessor.MinecraftClientAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.utils.CooldownTimer;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;

public class KeyCharge extends Module {
   private static BooleanSetting autoJump;
   private static BooleanSetting autoAim;
   private static BooleanSetting silentAim;
   private static BooleanSetting switchback;
   private static BooleanSetting silentSwap;
   private static KeybindSetting activateKey;
   private boolean activationPending;
   private boolean previousActivationPressed;
   private CooldownTimer chargeTimer;
   private boolean chargeRotationActive;

   public KeyCharge() {
      super(new ModuleInfo(CatalogText.literal("Key Charge"), CatalogText.literal("Charge attacks with key"), ModuleCategory.MOVEMENT));
   }

   public static void appendBootstrapSettings(KeyCharge Module) {
      CatalogSettings.append(Module, autoJump);
      CatalogSettings.append(Module, autoAim);
      CatalogSettings.append(Module, silentAim);
      CatalogSettings.append(Module, switchback);
      CatalogSettings.append(Module, silentSwap);
      CatalogSettings.append(Module, activateKey);
   }

   public static void assignBootstrapSettings(
      KeyCharge Module,
      BooleanSetting preparedSwitchback,
      KeybindSetting preparedActivateKey,
      BooleanSetting preparedSilentSwap,
      BooleanSetting preparedAutoJump,
      BooleanSetting preparedSilentAim,
      BooleanSetting preparedAutoAim
   ) {
      switchback = preparedSwitchback;
      activateKey = preparedActivateKey;
      silentSwap = preparedSilentSwap;
      autoJump = preparedAutoJump;
      silentAim = preparedSilentAim;
      autoAim = preparedAutoAim;
   }

   @Override
   public void postInitialize() {
      this.activationPending = false;
      this.previousActivationPressed = false;
      this.chargeTimer = new CooldownTimer();
      this.chargeRotationActive = false;
      silentAim.setVisibilityPredicate(ignored -> autoAim.getValue());
      silentSwap.setVisibilityPredicate(ignored -> switchback.getValue());
   }

   @Override
   public void onDisable() {
      if (this.chargeRotationActive && this.rotations().isOwnedBy(this)) {
         this.rotations().cancel(this);
      }

      this.chargeRotationActive = false;
      this.activationPending = false;
      this.previousActivationPressed = false;
      DeferredActionQueue.finish(this, false);
      this.chargeTimer.reset();
      super.onDisable();
   }

   private boolean hasWindCharge() {
      return InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.WIND_CHARGE) != -1;
   }

   private void finishChargeRotation() {
      if (this.chargeRotationActive) {
         if (!silentAim.getValue() || !this.rotations().beginReturn(this)) {
            this.chargeRotationActive = false;
         }
      }
   }

   @Subscribe
   public void onPlayerInput(PlayerInputEvent event) {
      if (this.hasWindCharge()) {
         if (!this.isOutsideWorld()) {
            if (client.currentScreen == null) {
               event.jump = KeybindingCache.isPressed(client.options.jumpKey);
               boolean activationPressed = activateKey.getKey().isPressed();
               if (activationPressed && !this.previousActivationPressed) {
                  if (this.rotations().snapshot().target() != null && !this.rotations().canRequest(this, RotationPriority.CRITICAL)) {
                     return;
                  }

                  this.activationPending = true;
               }

               this.previousActivationPressed = activationPressed;
               if (this.activationPending) {
                  if (!client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.WIND_CHARGE))) {
                     if (autoAim.getValue()) {
                        if (!this.rotations().isAiming()) {
                           return;
                        }

                        float pitch = silentAim.getValue() ? this.rotations().effectiveRotation().pitch() : client.player.getPitch();
                        if (pitch < 88.0F) {
                           return;
                        }
                     }

                     int slot = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.WIND_CHARGE);
                     if (slot != -1) {
                        if (DeferredActionQueue.ensureSelected(this, slot, -1, false)) {
                           ((MinecraftClientAccessor)client).invokeDoItemUse();
                           if (silentSwap.getValue()) {
                              DeferredActionQueue.finish(this, switchback.getValue());
                           } else if (!switchback.getValue()) {
                              DeferredActionQueue.finish(this, false);
                           }

                           this.chargeTimer.reset();
                           if (autoJump.getValue() && client.player.isOnGround() && (autoAim.getValue() || !(client.player.getPitch() < 80.0F))) {
                              event.jump = true;
                           }

                           this.activationPending = false;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Subscribe
   public void onMouseMovement(MouseMovementEvent.Post event) {
      if (!this.isOutsideWorld()) {
         if (client.currentScreen == null) {
            if (!this.hasWindCharge() && this.chargeRotationActive) {
               if (this.chargeTimer.hasElapsedTicks(1)) {
                  this.finishChargeRotation();
               }
            } else if (this.hasWindCharge()) {
               if (autoAim.getValue()) {
                  if (this.activationPending) {
                     float yaw;
                     if (this.rotations().isAiming() && this.rotations().isSilentRotationActive()) {
                        yaw = this.rotations().effectiveRotation().yaw();
                     } else {
                        yaw = silentAim.getValue() ? this.rotations().effectiveRotation().yaw() : client.player.getYaw();
                     }

                     Vec3d aimPoint = client.player.getEyePos().add(Vec3d.fromPolar(89.9F, yaw));
                     this.rotations()
                        .aim(
                           this,
                           RotationPriority.CRITICAL,
                           aimPoint,
                           RotationSettings.uniform(silentAim.getValue() ? RotationVisibility.SILENT : RotationVisibility.VISIBLE, AimTransition.EASED, 450.0F)
                        );
                     this.chargeRotationActive = true;
                  } else if (this.chargeRotationActive) {
                     this.finishChargeRotation();
                  }
               }
            }
         }
      }
   }

   @Subscribe
   public void beforeInput(HandleInputEvent.Pre event) {
      if (!this.isOutsideWorld()) {
         if (client.currentScreen == null) {
            if (switchback.getValue() && !silentSwap.getValue()) {
               if (DeferredActionQueue.contains(this)) {
                  if (this.chargeTimer.hasElapsedTicks(1)) {
                     DeferredActionQueue.finish(this);
                  }
               }
            }
         }
      }
   }

   public static boolean hasPendingSlotChange() {
      return DeferredActionQueue.contains(KeyCharge.class);
   }
}
