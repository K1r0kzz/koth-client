package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.AttackKeyEvent;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.input.HotbarKeyEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.input.UseKeyEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.ServerFallDistanceTracker;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.utils.CooldownTimer;
import dev.koth.combatengine.client.utils.interaction.ActionReadiness;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.simulation.FallSample;
import dev.koth.combatengine.client.utils.simulation.MovementSimulation;
import dev.koth.combatengine.client.utils.simulation.TickWindow;
import dev.koth.combatengine.client.utils.strings.Concat;
import dev.koth.combatengine.client.utils.targeting.AimPointMode;
import dev.koth.combatengine.client.utils.targeting.AimPointSettings;
import dev.koth.combatengine.client.utils.targeting.EntityRaycasts;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import java.util.List;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public class AutoMace extends Module {
   private static final CharSequence BLATANT = CatalogText.literal("Blatant");
   private static final CharSequence LATE = CatalogText.literal("Late");
   private static final CharSequence CLOSEST = CatalogText.literal("Closest");
   private static final CharSequence NATURAL = CatalogText.literal("Natural");
   private static final CharSequence RANGE_SEPARATOR = CatalogText.literal("-");
   private static final int EQUIPMENT_USE_TICK = 2;
   private static final int EQUIPMENT_FINISH_TICK = 4;
   private static final int MINIMUM_PREDICTED_HIT_TICK = 3;
   private static final int AIM_PREDICTION_TICKS = 6;
   private static final int GLIDE_END_TIMEOUT_TICKS = 8;
   private static final double MINIMUM_SMASH_DISTANCE = 1.5;
   private static FloatSetting fallDistance;
   private static FloatRangeSetting cps;
   private static BooleanSetting workWithMaceSwap;
   private static BooleanSetting autoAim;
   private static ChoiceSetting aimMath;
   private static ChoiceSetting aimVector;
   private static ChoiceSetting targetPriority;
   private static BooleanSetting random;
   private static BooleanSetting silentRotations;
   private static BooleanSetting throughWalls;
   private static FloatSetting horizontalSpeed;
   private static FloatSetting verticalSpeed;
   private static FloatSetting range;
   private static FloatSetting yawFOV;
   private static FloatSetting pitchFOV;
   private static FloatSetting multipoint;
   private static BooleanSetting automaticallyUnequipElytra;
   private static ChoiceSetting unequipTiming;
   private static FloatSetting lateWindow;
   private static BooleanSetting reEquipElytra;
   private CooldownTimer attackTimer;
   private long attackDelayMillis;
   private boolean disablePending;
   private int originalSlot;
   private int equipmentSlot;
   private int equipmentStageTicks;
   private boolean reEquippingElytra;
   private boolean equipmentUseIssued;
   private boolean chestplateSwapObserved;
   private ActionReadiness actionReadiness;
   private ClientPlayerEntity trackedPlayer;
   private MaceFlightState flightState;
   private int glideEndWaitTicks;

   public AutoMace() {
      super(new ModuleInfo(CatalogText.literal("Auto Mace"), CatalogText.literal("Automatically attacks while holding a mace"), ModuleCategory.COMBAT));
   }

   @Override
   public void postInitialize() {
      this.attackTimer = new CooldownTimer();
      this.attackDelayMillis = 0L;
      this.disablePending = false;
      this.originalSlot = -1;
      this.equipmentSlot = -1;
      this.actionReadiness = new ActionReadiness();
      this.flightState = MaceFlightState.IDLE;
      this.configureSettings();
   }

   private void configureSettings() {
      workWithMaceSwap.description(
         CatalogText.literal("With the mace swap Module enabled it will allow you to hold allowed items to automatically swap to a mace.")
      );
      aimMath.setVisibilityPredicate(ignored -> autoAim.getValue());
      aimVector.setVisibilityPredicate(ignored -> autoAim.getValue());
      targetPriority.setVisibilityPredicate(ignored -> autoAim.getValue());
      random.setVisibilityPredicate(ignored -> autoAim.getValue());
      silentRotations.setVisibilityPredicate(ignored -> autoAim.getValue());
      throughWalls.setVisibilityPredicate(ignored -> autoAim.getValue());
      horizontalSpeed.setVisibilityPredicate(ignored -> autoAim.getValue() && !aimMath.isSelected(BLATANT));
      verticalSpeed.setVisibilityPredicate(ignored -> autoAim.getValue() && !aimMath.isSelected(BLATANT));
      range.setVisibilityPredicate(ignored -> autoAim.getValue() || automaticallyUnequipElytra.getValue());
      yawFOV.setVisibilityPredicate(ignored -> autoAim.getValue());
      pitchFOV.setVisibilityPredicate(ignored -> autoAim.getValue());
      multipoint.setVisibilityPredicate(ignored -> autoAim.getValue());
      cps.tooltip("Timing");
      horizontalSpeed.tooltip("Timing");
      verticalSpeed.tooltip("Timing");
      automaticallyUnequipElytra.description(CatalogText.literal("Equips a chestplate when the predicted fall can reach a mace target."));
      unequipTiming.description(
         CatalogText.literal("Normal starts at the first predicted opportunity. Late keeps gliding until a hit is inside the Late Window.")
      );
      unequipTiming.setVisibilityPredicate(ignored -> automaticallyUnequipElytra.getValue());
      lateWindow.description(
         CatalogText.literal(
            "Maximum ticks from starting the armor swap to the predicted hit. Lower swaps later; higher gives more preparation time. Includes the stun follow-up when needed."
         )
      );
      lateWindow.setVisibilityPredicate(ignored -> automaticallyUnequipElytra.getValue() && unequipTiming.isSelected(LATE));
      reEquipElytra.description(
         CatalogText.literal("Puts the elytra back on after a smash bounce or when the dive ends on the ground, in liquid, or on a climbable block.")
      );
      reEquipElytra.setVisibilityPredicate(ignored -> automaticallyUnequipElytra.getValue());
      automaticallyUnequipElytra.tooltip("Elytra");
      unequipTiming.tooltip("Elytra");
      lateWindow.tooltip("Elytra");
      reEquipElytra.tooltip("Elytra");
   }

   @Override
   public CharSequence getSuffix() {
      return Concat.sequences(Concat.formattedFloat(cps.getLower(), 1), RANGE_SEPARATOR, Concat.formattedFloat(cps.getUpper(), 1));
   }

   @Override
   public void onEnable() {
      this.disablePending = false;
      this.resetFlightState(true);
      super.onEnable();
   }

   @Override
   public void onDisable() {
      if (client == null) {
         throw new NullPointerException("object reference is null");
      } else {
         if (client.player != null) {
            this.restoreEquipmentSlot();
         }

         this.resetFlightState(true);
         if (silentRotations.getValue() && this.rotations().isOwnedBy(this)) {
            this.disablePending = true;
         } else {
            this.disablePending = false;
            this.rotations().cancel(this);
            super.onDisable();
         }
      }
   }

   @Subscribe
   private void onMouseMovement(MouseMovementEvent.Post event) {
      if (this.disablePending) {
         this.finishDeferredDisable();
      } else if (!autoAim.getValue()) {
         if (this.rotations().isOwnedBy(this)) {
            this.releaseOrCancelRotation();
         }
      } else if (this.isOutsideWorld() || MinecraftRenderState.getScreen() != null) {
         this.rotations().beginReturn(this);
      } else if (client.player.isGliding() || client.player.isOnGround() || !(client.player.getVelocity().y < 0.0) || this.hasEquipmentSwap()) {
         this.releaseOrCancelRotation();
      } else if (!this.canUseMace()) {
         if (!silentRotations.getValue() || !this.rotations().isOwnedBy(this) || !MaceSwap.hasPendingSwap() && !SpearReach.hasPendingSwap()) {
            this.releaseOrCancelRotation();
         }
      } else {
         boolean ready = this.isSmashReady();
         MaceImpactPrediction prediction = ready ? null : this.predictImpact(6);
         if (!ready && prediction == null) {
            this.releaseOrCancelRotation();
         } else {
            LivingEntity target = prediction == null ? null : TargetSelection.resolveTarget(prediction.target());
            if (target == null) {
               target = this.selectAimTarget();
            }

            if (target == null) {
               this.releaseOrCancelRotation();
            } else {
               boolean accepted;
               if (prediction != null && prediction.target() == target) {
                  accepted = this.rotations()
                     .aim(this, RotationPriority.HIGH, MovementSimulation.predictedAimPoint(target, prediction.impactTick()), this.rotationSettings());
               } else {
                  accepted = this.rotations().aim(this, RotationPriority.HIGH, target, this.aimPointSettings(), this.rotationSettings());
               }

               if (!accepted) {
                  this.releaseOrCancelRotation();
               }
            }
         }
      }
   }

   @Subscribe(
      priority = EventPriority.HIGH
   )
   private void onHandleInput(HandleInputEvent.Pre event) {
      if (this.trackedPlayer != client.player) {
         this.resetFlightState(true);
         this.trackedPlayer = client.player;
      }

      if (!this.disablePending && !this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         if (!client.player.isAlive()) {
            this.resetFlightState(true);
         } else {
            this.updateDive();
         }
      }
   }

   @Subscribe(
      priority = EventPriority.HIGH
   )
   private void onHotbarKey(HotbarKeyEvent event) {
      if (event.slot == 0 && !this.disablePending && !this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         if (workWithMaceSwap.getValue()
            && !InventoryItems.mainHandStack().isOf(Items.MACE)
            && !this.hasEquipmentSwap()
            && !DeferredActionQueue.hasPendingActions()) {
            if (!client.player.isUsingItem() || !InventoryItems.isSpear(client.player.getActiveItem().getItem())) {
               if (this.isSmashReady() && this.attackTimer.hasElapsedMillis((double)this.attackDelayMillis)) {
                  LivingEntity target = this.attackTarget();
                  if (target != null) {
                     MaceSwap swap = (MaceSwap)KothCombatClient.ModuleManager.findFeature(MaceSwap.class);
                     if (swap != null && swap.isEnabled() && swap.requestMaceSwap(target)) {
                        this.resetAttackTimer();
                     }
                  }
               }
            }
         }
      }
   }

   @Subscribe
   private void onAttackKey(AttackKeyEvent event) {
      if (!this.isOutsideWorld()
         && MinecraftRenderState.getScreen() == null
         && !this.hasEquipmentSwap()
         && !DeferredActionQueue.hasPendingActions()
         && this.isSmashReady()) {
         if (this.attackTarget() != null && this.canUseMace() && this.attackTimer.hasElapsedMillis((double)this.attackDelayMillis)) {
            event.addClick();
            this.resetAttackTimer();
         }
      }
   }

   @Subscribe
   private void onUseKey(UseKeyEvent event) {
      if (this.hasEquipmentSwap()
         && !this.isOutsideWorld()
         && this.equipmentStageTicks == 2
         && !this.equipmentUseIssued
         && client.player.getInventory().getSelectedSlot() == this.equipmentSlot) {
         boolean matches = this.reEquippingElytra ? InventoryItems.mainHandStack().isOf(Items.ELYTRA) : InventoryItems.holdsChestplateInMainHand();
         if (matches) {
            if (!event.hasClicks()) {
               event.addClick();
            }

            this.equipmentUseIssued = true;
         }
      }
   }

   private void updateDive() {
      if (!automaticallyUnequipElytra.getValue()) {
         this.restoreEquipmentSlot();
         this.resetFlightState(true);
      } else {
         this.updateReequipReadiness();
         if (this.hasEquipmentSwap(false)) {
            this.updateUnequip();
         } else if (this.hasEquipmentSwap(true)) {
            this.updateReequip();
         } else if (!client.player.isGliding()) {
            this.tryReequip();
            this.resetFlightState(false);
         } else if (this.flightState == MaceFlightState.WAITING_FOR_GLIDE_END) {
            if (++this.glideEndWaitTicks > 8) {
               this.flightState = MaceFlightState.ABORTED_THIS_FLIGHT;
            }
         } else if (this.flightState != MaceFlightState.ABORTED_THIS_FLIGHT) {
            if (!DeferredActionQueue.hasPendingActions() && !client.player.isUsingItem() && !client.player.isTouchingWater() && !client.player.isInLava()) {
               if (InventoryItems.findMaceWithEnchantmentInHotbar(null, true) != -1) {
                  int chestplate = InventoryItems.findChestplateInHotbar();
                  if (chestplate != -1 && this.shouldStartUnequip()) {
                     this.startEquipmentSwap(chestplate, false);
                     if (!this.hasEquipmentSwap()) {
                        this.flightState = MaceFlightState.ABORTED_THIS_FLIGHT;
                     }
                  }
               }
            }
         }
      }
   }

   private void updateUnequip() {
      if (client.player.getInventory().getSelectedSlot() != this.equipmentSlot) {
         boolean observed = this.observeChestplateSwap();
         this.clearEquipmentSwapState();
         this.finishUnequip(observed);
      } else {
         this.observeChestplateSwap();
         if (!client.player.isGliding() && !this.chestplateSwapObserved && this.equipmentStageTicks < 2) {
            this.restoreEquipmentSlot();
            this.resetFlightState(false);
         } else if (++this.equipmentStageTicks >= 4) {
            boolean observed = this.chestplateSwapObserved;
            this.restoreEquipmentSlot();
            this.finishUnequip(observed);
         }
      }
   }

   private boolean observeChestplateSwap() {
      if (!this.chestplateSwapObserved && this.equipmentSlot >= 0) {
         this.chestplateSwapObserved = !InventoryItems.wearsElytra() && client.player.getInventory().getStack(this.equipmentSlot).isOf(Items.ELYTRA);
         if (this.chestplateSwapObserved && reEquipElytra.getValue()) {
            this.actionReadiness.beginWaiting();
            this.updateReequipReadiness();
         }

         return this.chestplateSwapObserved;
      } else {
         return this.chestplateSwapObserved;
      }
   }

   private void finishUnequip(boolean observed) {
      this.flightState = observed ? MaceFlightState.WAITING_FOR_GLIDE_END : MaceFlightState.ABORTED_THIS_FLIGHT;
      this.glideEndWaitTicks = 0;
      if (!observed) {
         this.actionReadiness.reset();
      }

      if (!client.player.isGliding()) {
         this.resetFlightState(false);
      }
   }

   private void updateReequip() {
      if (client.player.getInventory().getSelectedSlot() != this.equipmentSlot) {
         this.clearEquipmentSwapState();
         this.actionReadiness.reset();
      } else if (++this.equipmentStageTicks >= 4) {
         this.restoreEquipmentSlot();
         this.actionReadiness.reset();
      }
   }

   private void updateReequipReadiness() {
      if (!reEquipElytra.getValue() || InventoryItems.wearsElytra()) {
         this.actionReadiness.reset();
      } else if (!client.player.isGliding()) {
         boolean supported = client.player.isOnGround() || client.player.isTouchingWater() || client.player.isInLava() || client.player.isClimbing();
         this.actionReadiness.update(client.player.getY() - client.player.lastY, supported);
      }
   }

   private void tryReequip() {
      if (this.actionReadiness.isReady() && !DeferredActionQueue.hasPendingActions() && !client.player.isUsingItem()) {
         int elytra = InventoryItems.findStackInHotbar(stack -> stack.isOf(Items.ELYTRA));
         if (elytra == -1) {
            this.actionReadiness.reset();
         } else {
            this.startEquipmentSwap(elytra, true);
         }
      }
   }

   private void startEquipmentSwap(int slot, boolean reEquip) {
      if (!this.hasEquipmentSwap() && !DeferredActionQueue.hasPendingActions()) {
         int currentSlot = client.player.getInventory().getSelectedSlot();
         if (currentSlot == slot || DeferredActionQueue.select(this, slot, -1, false)) {
            this.originalSlot = currentSlot;
            this.equipmentSlot = slot;
            this.equipmentStageTicks = 0;
            this.reEquippingElytra = reEquip;
            this.equipmentUseIssued = false;
            this.chestplateSwapObserved = false;
         }
      }
   }

   private boolean shouldStartUnequip() {
      if (unequipTiming.isSelected(LATE)) {
         return this.shouldStartLateUnequip();
      } else {
         List<FallSample> immediate = MovementSimulation.fallSamples(0);
         List<FallSample> delayed = MovementSimulation.fallSamples(1);
         if (immediate.size() > 1 && delayed.size() > 1) {
            Box bounds = MovementSimulation.sampleBounds(immediate).union(MovementSimulation.sampleBounds(delayed));
            double minimumFall = Math.max(1.5, (double)fallDistance.getValue());
            double targetRange = range.getValue();

            for (LivingEntity target : this.predictionTargets(bounds)) {
               if ((
                     MovementSimulation.isHorizontallyReachable(immediate, target, targetRange)
                        || MovementSimulation.isHorizontallyReachable(delayed, target, targetRange)
                  )
                  && MovementSimulation.firstImpactTick(immediate, target, minimumFall) >= 3
                  && MovementSimulation.firstImpactTick(delayed, target, minimumFall) >= 3) {
                  return true;
               }
            }

            return false;
         } else {
            return false;
         }
      }
   }

   private boolean shouldStartLateUnequip() {
      List<FallSample> first = MovementSimulation.fallSamples(2);
      List<FallSample> second = MovementSimulation.fallSamples(3);
      if (first.size() > 1 && second.size() > 1) {
         Box bounds = MovementSimulation.sampleBounds(first).union(MovementSimulation.sampleBounds(second));
         double minimumFall = Math.max(1.5, (double)fallDistance.getValue());
         int lastTick = Math.round(lateWindow.getValue());
         MaceSwap swap = (MaceSwap)KothCombatClient.ModuleManager.findFeature(MaceSwap.class);

         for (LivingEntity target : this.predictionTargets(bounds)) {
            int followupTicks = swap == null ? 0 : swap.getStunDelayTicks(target);
            TickWindow window = new TickWindow(4, lastTick, followupTicks);
            if (MovementSimulation.canHitWithinWindow(first, target, minimumFall, range.getValue(), window)
               && MovementSimulation.canHitWithinWindow(second, target, minimumFall, range.getValue(), window)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private MaceImpactPrediction predictImpact(int latestTick) {
      List<FallSample> samples = MovementSimulation.fallSamples(0);
      if (samples.size() <= 1) {
         return null;
      } else {
         double minimumFall = fallDistance.getValue();
         MaceImpactPrediction best = null;

         for (LivingEntity target : this.predictionTargets(MovementSimulation.sampleBounds(samples))) {
            int tick = MovementSimulation.firstImpactTick(samples, target, minimumFall);
            if (tick >= 0 && tick <= latestTick && (best == null || tick < best.impactTick())) {
               best = new MaceImpactPrediction(target, tick);
            }
         }

         return best;
      }
   }

   private List<LivingEntity> predictionTargets(Box bounds) {
      return client.world.getEntitiesByClass(LivingEntity.class, bounds.expand(MovementSimulation.attackRange() + 1.0), this::isPredictionTarget);
   }

   private boolean isPredictionTarget(LivingEntity entity) {
      return entity != client.player
         && entity.isAlive()
         && !entity.isRemoved()
         && !entity.isInvulnerable()
         && TargetSelection.isValidTarget(entity)
         && entity.getY() <= client.player.getY() + 1.0;
   }

   private boolean hasEquipmentSwap() {
      return this.equipmentSlot >= 0;
   }

   private boolean hasEquipmentSwap(boolean reEquip) {
      return this.hasEquipmentSwap() && this.reEquippingElytra == reEquip;
   }

   private void restoreEquipmentSlot() {
      if (this.hasEquipmentSwap()) {
         if (this.originalSlot >= 0 && client.player.getInventory().getSelectedSlot() == this.equipmentSlot) {
            InventoryItems.selectHotbarSlot(this.originalSlot);
         }

         this.clearEquipmentSwapState();
      }
   }

   private void clearEquipmentSwapState() {
      DeferredActionQueue.finish(this, false);
      this.originalSlot = -1;
      this.equipmentSlot = -1;
      this.equipmentStageTicks = 0;
      this.reEquippingElytra = false;
      this.equipmentUseIssued = false;
      this.chestplateSwapObserved = false;
   }

   private void resetFlightState(boolean clearEquipmentState) {
      this.flightState = MaceFlightState.IDLE;
      this.glideEndWaitTicks = 0;
      this.chestplateSwapObserved = false;
      if (clearEquipmentState) {
         this.actionReadiness.reset();
         this.clearEquipmentSwapState();
      }
   }

   private LivingEntity selectAimTarget() {
      double targetRange = range.getValue();
      double rangeSquared = targetRange * targetRange;
      Vec3d eye = client.player.getCameraPosVec(1.0F);
      List<LivingEntity> candidates = client.world
         .getEntitiesByClass(LivingEntity.class, client.player.getBoundingBox().expand(targetRange), entity -> this.isAimCandidate(eye, rangeSquared, entity));
      LivingEntity target = TargetSelection.resolveTarget(EntityRaycasts.selectTarget(client.player, candidates, eye, targetPriority));
      if (target != null && !(eye.squaredDistanceTo(target.getEntityPos()) > rangeSquared)) {
         return this.isWithinFov(target) ? target : null;
      } else {
         return null;
      }
   }

   private AimPointSettings aimPointSettings() {
      return new AimPointSettings(
         aimVector.isSelected(CLOSEST) ? AimPointMode.CLOSEST : AimPointMode.STRAIGHT, multipoint.getValue(), random.getValue(), throughWalls.getValue()
      );
   }

   private RotationSettings rotationSettings() {
      return new RotationSettings(
         silentRotations.getValue() ? RotationVisibility.SILENT : RotationVisibility.VISIBLE,
         this.aimTransition(),
         horizontalSpeed.getValue() * 20.0F,
         verticalSpeed.getValue() * 20.0F
      );
   }

   private LivingEntity attackTarget() {
      LivingEntity target = this.crosshairLivingTarget();
      if (target != null && TargetSelection.isValidTarget(target)) {
         LivingEntity locked = TargetSelection.resolveTarget(target);
         return locked != null && locked == target && !target.isInvulnerable() && !target.isDead() && target.isAlive() ? target : null;
      } else {
         return null;
      }
   }

   private void resetAttackTimer() {
      float sampledCps = cps.sampleGaussian();
      this.attackDelayMillis = sampledCps <= 0.0F ? 0L : (long)(1000.0F / sampledCps);
      this.attackTimer.reset();
   }

   private boolean isSmashReady() {
      return !client.player.isGliding() && ServerFallDistanceTracker.fallDistance(client.player) > fallDistance.getValue();
   }

   private LivingEntity crosshairLivingTarget() {
      if (client.crosshairTarget != null && client.crosshairTarget.getType() == Type.ENTITY) {
         if (!(((EntityHitResult)client.crosshairTarget).getEntity() instanceof LivingEntity target)) {
            return null;
         } else {
            return target.isAlive() && !target.isRemoved() ? target : null;
         }
      } else {
         return null;
      }
   }

   private boolean canUseMace() {
      ItemStack held = InventoryItems.mainHandStack();
      if (held.isOf(Items.MACE)) {
         return true;
      } else if (!workWithMaceSwap.getValue()) {
         return false;
      } else {
         MaceSwap swap = (MaceSwap)KothCombatClient.ModuleManager.findFeature(MaceSwap.class);
         if (swap == null || !swap.isEnabled()) {
            return false;
         } else {
            return MaceSwap.itemWhitelist.acceptsHeldItem() && MaceSwap.hotbarWhitelist.permitsCurrentSlot()
               ? InventoryItems.findMaceWithEnchantmentInHotbar(null, true) != -1
               : false;
         }
      }
   }

   private void releaseOrCancelRotation() {
      if (silentRotations.getValue()) {
         this.rotations().beginReturn(this);
      } else {
         this.rotations().cancel(this);
      }
   }

   private void finishDeferredDisable() {
      if (!this.rotations().beginReturn(this)) {
         this.disablePending = false;
         super.onDisable();
      }
   }

   private AimTransition aimTransition() {
      if (aimMath.isSelected(NATURAL)) {
         return AimTransition.NATURAL;
      } else {
         return aimMath.isSelected(BLATANT) ? AimTransition.SNAP : AimTransition.EASED;
      }
   }

   private boolean isWithinFov(LivingEntity entity) {
      return EntityRaycasts.isWithinFov(client.player, entity, yawFOV.getValue(), pitchFOV.getValue());
   }

   private boolean isAimCandidate(Vec3d eye, double rangeSquared, LivingEntity entity) {
      return entity != client.player
         && !entity.isDead()
         && entity.isAlive()
         && TargetSelection.isValidTarget(entity)
         && eye.squaredDistanceTo(entity.getEntityPos()) <= rangeSquared
         && this.isWithinFov(entity);
   }

   public static void appendBootstrapSettings(AutoMace Module) {
      CatalogSettings.append(Module, fallDistance);
      CatalogSettings.append(Module, cps);
      CatalogSettings.append(Module, workWithMaceSwap);
      CatalogSettings.append(Module, autoAim);
      CatalogSettings.append(Module, aimMath);
      CatalogSettings.append(Module, aimVector);
      CatalogSettings.append(Module, targetPriority);
      CatalogSettings.append(Module, random);
      CatalogSettings.append(Module, silentRotations);
      CatalogSettings.append(Module, throughWalls);
      CatalogSettings.append(Module, horizontalSpeed);
      CatalogSettings.append(Module, verticalSpeed);
      CatalogSettings.append(Module, range);
      CatalogSettings.append(Module, yawFOV);
      CatalogSettings.append(Module, pitchFOV);
      CatalogSettings.append(Module, multipoint);
      CatalogSettings.append(Module, automaticallyUnequipElytra);
      CatalogSettings.append(Module, unequipTiming);
      CatalogSettings.append(Module, lateWindow);
      CatalogSettings.append(Module, reEquipElytra);
   }

   public static void assignBootstrapSettings(
      AutoMace Module,
      FloatRangeSetting preparedCps,
      BooleanSetting preparedWorkWithMaceSwap,
      FloatSetting preparedMultipoint,
      FloatSetting preparedPitchFOV,
      ChoiceSetting preparedTargetPriority,
      FloatSetting preparedRange,
      BooleanSetting preparedReEquipElytra,
      BooleanSetting preparedSilentRotations,
      FloatSetting preparedFallDistance,
      BooleanSetting preparedAutomaticallyUnequipElytra,
      BooleanSetting preparedAutoAim,
      BooleanSetting preparedRandom,
      FloatSetting preparedVerticalSpeed,
      BooleanSetting preparedThroughWalls,
      FloatSetting preparedYawFOV,
      ChoiceSetting preparedUnequipTiming,
      FloatSetting preparedHorizontalSpeed,
      FloatSetting preparedLateWindow,
      ChoiceSetting preparedAimMath,
      ChoiceSetting preparedAimVector
   ) {
      cps = preparedCps;
      workWithMaceSwap = preparedWorkWithMaceSwap;
      multipoint = preparedMultipoint;
      pitchFOV = preparedPitchFOV;
      targetPriority = preparedTargetPriority;
      range = preparedRange;
      reEquipElytra = preparedReEquipElytra;
      silentRotations = preparedSilentRotations;
      fallDistance = preparedFallDistance;
      automaticallyUnequipElytra = preparedAutomaticallyUnequipElytra;
      autoAim = preparedAutoAim;
      random = preparedRandom;
      verticalSpeed = preparedVerticalSpeed;
      throughWalls = preparedThroughWalls;
      yawFOV = preparedYawFOV;
      unequipTiming = preparedUnequipTiming;
      horizontalSpeed = preparedHorizontalSpeed;
      lateWindow = preparedLateWindow;
      aimMath = preparedAimMath;
      aimVector = preparedAimVector;
   }
}
