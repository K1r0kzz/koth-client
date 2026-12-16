package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.mixin.accessor.MinecraftClientAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.utils.CooldownTimer;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.items.PotionItems;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.Vec3d;

public class SmartPot extends Module {
   private static BooleanSetting angleCheck;
   private static FloatRangeSetting fov;
   private static FloatRangeSetting minHealth;
   private static BooleanSetting throwPotion;
   private static BooleanSetting autoAim;
   private static BooleanSetting silentAim;
   private static FloatRangeSetting throwDelay;
   private static BooleanSetting autoBuff;
   private static BooleanSetting swapBack;
   private static FloatRangeSetting swapBackDelay;
   private CooldownTimer throwTimer;
   private CooldownTimer restoreTimer;
   private int speedAttemptTick;
   private int strengthAttemptTick;
   private boolean aimingForPotion;
   private boolean ownsRotation;

   public SmartPot() {
      super(new ModuleInfo(CatalogText.literal("Smart Pot"), CatalogText.literal("Intelligent potion usage"), ModuleCategory.UTILITY));
   }

   @Override
   public void postInitialize() {
      this.throwTimer = new CooldownTimer();
      this.restoreTimer = new CooldownTimer();
      this.speedAttemptTick = -1;
      this.strengthAttemptTick = -1;
      this.aimingForPotion = false;
      this.ownsRotation = false;
      fov.setVisibilityPredicate(ignored -> angleCheck.getValue());
      autoAim.setVisibilityPredicate(ignored -> throwPotion.getValue());
      silentAim.setVisibilityPredicate(ignored -> throwPotion.getValue() && autoAim.getValue());
      throwDelay.setVisibilityPredicate(ignored -> throwPotion.getValue());
      swapBackDelay.setVisibilityPredicate(ignored -> swapBack.getValue());
      throwDelay.tooltip("Timing");
      swapBackDelay.tooltip("Timing");
   }

   @Subscribe
   private void afterMouseMovement(MouseMovementEvent.Post event) {
      if (autoAim.getValue() && throwPotion.getValue() && this.canAct()) {
         boolean needsAim = this.hasHealingPotion() && this.needsHealing();
         if (needsAim) {
            this.beginAim();
            this.aimDownward();
         } else if (this.aimingForPotion) {
            this.finishAim();
         }
      } else {
         if (this.aimingForPotion) {
            this.finishAim();
         }
      }
   }

   @Subscribe
   private void beforeInput(HandleInputEvent.Pre event) {
      if (this.canAct()) {
         this.updatePotions();
      }
   }

   private void updatePotions() {
      this.selectHealingPotion();
      this.selectBuffPotions();
      if (swapBack.getValue() && DeferredActionQueue.contains(this) && this.restoreTimer.hasElapsedMillis((double)swapBackDelay.sampleGaussian())) {
         this.restoreSlot();
      }
   }

   private void selectHealingPotion() {
      if (this.canUseHealingPotion()) {
         if (PotionItems.holdsHealingPotion()) {
            this.useHeldPotionIfEnabled();
         } else {
            int slot = PotionItems.findHealingPotion();
            if (slot != -1) {
               this.selectPotion(slot);
            }
         }
      }
   }

   private void selectBuffPotions() {
      if (autoBuff.getValue()) {
         if (!angleCheck.getValue() || !(client.player.getPitch() < 90.0F - fov.sampleUniform())) {
            if (!client.player.hasStatusEffect(StatusEffects.SPEED) || !client.player.hasStatusEffect(StatusEffects.STRENGTH)) {
               if (this.speedAttemptTick != -1 && client.player.age <= this.speedAttemptTick) {
                  this.speedAttemptTick = -1;
               }

               if (this.strengthAttemptTick != -1 && client.player.age <= this.strengthAttemptTick) {
                  this.strengthAttemptTick = -1;
               }

               if (!client.player.hasStatusEffect(StatusEffects.SPEED) && client.player.age > this.speedAttemptTick) {
                  if (this.useMatchingHeldPotion(PotionItems.holdsSpeedPotion())) {
                     this.speedAttemptTick = client.player.age;
                  } else {
                     int slot = PotionItems.findSpeedPotion();
                     if (slot != -1 && this.selectPotion(slot)) {
                        this.speedAttemptTick = client.player.age;
                     }
                  }
               }

               if (!client.player.hasStatusEffect(StatusEffects.STRENGTH) && client.player.age > this.strengthAttemptTick) {
                  if (this.useMatchingHeldPotion(PotionItems.holdsStrengthPotion())) {
                     this.strengthAttemptTick = client.player.age;
                  } else {
                     int slot = PotionItems.findStrengthPotion();
                     if (slot != -1 && this.selectPotion(slot)) {
                        this.strengthAttemptTick = client.player.age;
                     }
                  }
               }
            }
         }
      }
   }

   private boolean canUseHealingPotion() {
      float minimumPitch = 90.0F - fov.sampleUniform();
      float pitch;
      if (autoAim.getValue() && silentAim.getValue()) {
         pitch = this.rotations().effectiveRotation().pitch();
      } else {
         pitch = client.player.getPitch();
      }

      boolean angleAllowed = !angleCheck.getValue() || pitch >= minimumPitch;
      return client.player.isOnGround() && this.needsHealing() && angleAllowed;
   }

   private boolean selectPotion(int slot) {
      if (swapBack.getValue()) {
         if (!DeferredActionQueue.ensureSelected(this, slot, -1, false, null)) {
            return false;
         }
      } else {
         InventoryItems.selectHotbarSlot(slot);
      }

      this.restoreTimer.reset();
      if (throwPotion.getValue()) {
         this.tryThrowPotion();
         return true;
      } else {
         return false;
      }
   }

   private void tryThrowPotion() {
      if (this.throwTimer.hasElapsedMillis((double)throwDelay.sampleGaussian())) {
         this.throwTimer.reset();
         ((MinecraftClientAccessor)client).invokeDoItemUse();
      }
   }

   private void useHeldPotionIfEnabled() {
      if (throwPotion.getValue()) {
         this.tryThrowPotion();
      }
   }

   private boolean useMatchingHeldPotion(boolean matches) {
      if (!matches) {
         return false;
      } else {
         this.useHeldPotionIfEnabled();
         return true;
      }
   }

   private boolean canAct() {
      return !this.isOutsideWorld() && client.currentScreen == null;
   }

   private boolean hasHealingPotion() {
      return PotionItems.holdsHealingPotion() || PotionItems.findHealingPotion() != -1;
   }

   private boolean needsHealing() {
      return client.player.getHealth() <= minHealth.sampleUniform();
   }

   private void beginAim() {
      if (!this.aimingForPotion) {
         this.aimingForPotion = true;
      }
   }

   private void aimDownward() {
      float minimumPitch = 90.0F - fov.sampleUniform();
      Vec3d point = client.player.getEyePos().add(Vec3d.fromPolar(Math.max(minimumPitch, 89.9F), client.player.getYaw()));
      RotationSettings settings = RotationSettings.uniform(
         silentAim.getValue() ? RotationVisibility.SILENT : RotationVisibility.VISIBLE, AimTransition.EASED, 450.0F
      );
      if (this.rotations().aim(this, RotationPriority.CRITICAL, point, settings)) {
         this.ownsRotation = true;
      }
   }

   private void finishAim() {
      if (!this.ownsRotation) {
         this.aimingForPotion = false;
      } else if (!silentAim.getValue() || !this.rotations().beginReturn(this)) {
         this.ownsRotation = false;
         this.aimingForPotion = false;
      }
   }

   private void restoreSlot() {
      DeferredActionQueue.finish(this);
      this.restoreTimer.reset();
   }

   @Override
   public void onDisable() {
      DeferredActionQueue.finish(this, false);
      this.speedAttemptTick = -1;
      this.strengthAttemptTick = -1;
      this.aimingForPotion = false;
      this.ownsRotation = false;
      this.rotations().cancel(this);
      this.throwTimer.reset();
      this.restoreTimer.reset();
      super.onDisable();
   }

   public static void appendBootstrapSettings(SmartPot Module) {
      CatalogSettings.append(Module, angleCheck);
      CatalogSettings.append(Module, fov);
      CatalogSettings.append(Module, minHealth);
      CatalogSettings.append(Module, throwPotion);
      CatalogSettings.append(Module, autoAim);
      CatalogSettings.append(Module, silentAim);
      CatalogSettings.append(Module, throwDelay);
      CatalogSettings.append(Module, autoBuff);
      CatalogSettings.append(Module, swapBack);
      CatalogSettings.append(Module, swapBackDelay);
   }

   public static void assignBootstrapSettings(
      SmartPot Module,
      BooleanSetting preparedAutoBuff,
      FloatRangeSetting preparedThrowDelay,
      BooleanSetting preparedThrowPotion,
      FloatRangeSetting preparedSwapBackDelay,
      BooleanSetting preparedSwapBack,
      BooleanSetting preparedSilentAim,
      BooleanSetting preparedAngleCheck,
      FloatRangeSetting preparedFov,
      FloatRangeSetting preparedMinHealth,
      BooleanSetting preparedAutoAim
   ) {
      autoBuff = preparedAutoBuff;
      throwDelay = preparedThrowDelay;
      throwPotion = preparedThrowPotion;
      swapBackDelay = preparedSwapBackDelay;
      swapBack = preparedSwapBack;
      silentAim = preparedSilentAim;
      angleCheck = preparedAngleCheck;
      fov = preparedFov;
      minHealth = preparedMinHealth;
      autoAim = preparedAutoAim;
   }
}
