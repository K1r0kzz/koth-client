package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.interaction.ItemUseEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.event.network.PacketSendEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationScope;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.mixin.accessor.MinecraftClientAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.ModuleManager;
import dev.koth.combatengine.client.modules.impl.movement.ThrowInventoryOperations;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.utils.Rotation;
import dev.koth.combatengine.client.utils.WeakRefSet;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.trajectory.LaunchCandidate;
import dev.koth.combatengine.client.utils.trajectory.LaunchTrajectoryMath;
import dev.koth.combatengine.client.utils.trajectory.LaunchTrajectorySearch;
import dev.koth.combatengine.client.utils.trajectory.ProjectileState;
import dev.koth.module.combat.HitCrystalBind;
import dev.koth.module.mace.AutoMace;
import dev.koth.module.mace.automace.SmoothTurn;
import dev.koth.simon.rotation.RotationManager;
import net.minecraft.entity.EntityType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.TeleportConfirmC2SPacket;
import net.minecraft.network.packet.s2c.play.BundleS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PearlCatch extends Module {
   /** One line per step of a catch in latest.log, tag [PearlCatch]. */
   private static final Logger LOG = LoggerFactory.getLogger("KOTH");
   private static final double LAUNCH_HEIGHT_OFFSET = 0.1;
   private static final double SPAWN_MATCH_DISTANCE = 0.05;
   private static final double REQUIRED_HIT_FRACTION = 0.5;
   private static final double LAST_CHANCE_HIT_FRACTION = 0.2;
   private static final int AIM_WAIT_TICKS = 8;
   private static final int RETRY_DELAY_TICKS = 10;
   private static final int MAX_RETRIES = 2;
   private static final int CONFIRM_GRACE_TICKS = 3;
   private static final float MIN_AIM_SPEED = 40.0F;
   private static final float MAX_AIM_SPEED = 300.0F;
   private static final float IMMEDIATE_AIM_SPEED = 1000.0F;
   private static final double VISIBLE_AIM_TOLERANCE = 0.1;
   private static final double AIM_DISTANCE = 100.0;
   private static final String HIGH_DELAY_TOOLTIP = "Timing";
   /** A press this many ticks before the items are ready still counts. */
   private static final int QUEUED_PRESS_TICKS = 10;
   /** In the air height is lost while looking up, so "Look Time" counts as at most this many ticks there. */
   private static final int AIR_LOOK_TICKS = 4;
   /** Tries to hold and throw an item before the catch is given up (another module or a block can be in the way). */
   private static final int THROW_ATTEMPTS = 4;
   /** Other pearl angles tried around "Look Angle", in degrees. */
   private static final float[] ANGLE_STEPS = new float[]{0.0F, 6.0F, -6.0F, 12.0F, -14.0F, -22.0F, -31.0F, -46.0F};
   /** A flatter or steeper pearl than "Look Angle" has to be this much better per degree. */
   private static final double ANGLE_COST = 0.002;
   /** Without news of the wind charge from the server, the smooth look goes back after this many ticks. */
   private static final int LOOK_HOLD_TICKS = 6;
   /**
    * Fastest silent turn in degrees per tick, and the most speed it gains and loses in a tick. Only a very long turn gets
    * there: at a constant speed the look seems slow and stiff.
    */
   private static final float LOOK_TOP_TURN = 45.0F;
   private static final float LOOK_PICK_UP = 26.0F;
   private static final float LOOK_BRAKING = 26.0F;
   /** Shortest time in ticks for the turn up, for following the catch angle between the two throws, and for the way back. */
   private static final float SHORTEST_LOOK = 3.0F;
   private static final float SHORTEST_FOLLOW = 1.75F;
   private static final float SHORTEST_RETURN = 4.0F;
   /** The look moves in steps of at most this many ticks, so it is the same turn at any frame rate. */
   private static final double LOOK_STEP = 0.05;
   private static BooleanSetting autoAim;
   private static BooleanSetting silentAim;
   private static BooleanSetting smoothLook;
   private static FloatSetting lookTime;
   private static FloatSetting lookAngle;
   private static FloatRangeSetting highDelay;
   private static BooleanSetting retry;
   private static BooleanSetting switchBack;
   private static KeybindSetting highPearlCatch;
   private static KeybindSetting lowPearlCatch;
   private static KeybindSetting instantPearlCatch;
   private PearlCatchStage normalStage;
   private PearlCatchInstantPhase instantPhase;
   private boolean previousHighPress;
   private boolean previousLowPress;
   private boolean previousInstantPress;
   private int normalStageTicks;
   private int pearlThrowTick;
   private int scheduledCatchTick;
   private int catchDelayTicks;
   private boolean lowTrajectory;
   private int pearlFlightTicks;
   private ProjectileState trajectory;
   private LaunchCandidate pendingPlan;
   private LaunchCandidate activePlan;
   private Vec3d planningOrigin;
   private Vec3d planningVelocity;
   private int planningElapsedTicks;
   private int plannedPlayerTick;
   private volatile boolean awaitingPearlSpawn;
   private volatile Vec3d pearlSpawnPosition;
   private volatile Vec3d pearlSpawnVelocity;
   private volatile int pearlSpawnPlayerAge;
   private volatile int pearlEntityId;
   private volatile boolean pearlDestroyed;
   private volatile boolean awaitingWindChargeSpawn;
   private volatile Vec3d windChargeSpawnPosition;
   private volatile Vec3d windChargeSpawnVelocity;
   private volatile boolean positionCorrectionReceived;
   private LaunchCandidate thrownPlan;
   private int windChargeThrowTick;
   private int retryCount;
   private boolean retryPending;
   private Vec3d capturedOrigin;
   private Vec3d capturedVelocity;
   private boolean capturedOnGround;
   private boolean movementPacketSent;
   private int originalSlot;
   private int windChargeSlot;
   private int pearlSlot;
   private boolean movedWindChargeToOffhand;
   private int instantPhaseTick;
   private PearlCatchMode queuedMode;
   private int queuedUntilTick;
   private boolean throwing;
   /** This sequence looks up and back with one smooth silent turn instead of snapping for the wind charge. */
   private boolean smoothSequence;
   private boolean lookActive;
   /** Whether the look goes to its target or back to your camera. */
   private boolean lookUp;
   private float lookYaw;
   private float lookPitch;
   private Rotation lookGoal;
   private SmoothTurn lookTurn = new SmoothTurn();
   private double lookTicksLeft;
   private long lookFrameNanos;
   private float lookCameraYaw;
   private float lookCameraPitch;
   /** How long the turn up takes, in ticks. */
   private float lookTicks = 1.0F;
   private float pearlAngle;
   private int throwAttempts;
   private static PearlCatch active;
   private static int lastThrowAge = -1;

   public PearlCatch() {
      super(
         new ModuleInfo(
            CatalogText.literal("Pearl Catch"), CatalogText.literal("Automatically catches ender pearls thrown by the player"), ModuleCategory.UTILITY
         )
      );
   }

   @Override
   public void postInitialize() {
      this.normalStage = PearlCatchStage.IDLE;
      this.instantPhase = PearlCatchInstantPhase.IDLE;
      this.previousHighPress = false;
      this.previousLowPress = false;
      this.previousInstantPress = false;
      this.normalStageTicks = 0;
      this.pearlThrowTick = -1;
      this.scheduledCatchTick = -1;
      this.catchDelayTicks = 1;
      this.lowTrajectory = false;
      this.pearlFlightTicks = 0;
      this.plannedPlayerTick = -1;
      this.awaitingPearlSpawn = false;
      this.pearlSpawnPlayerAge = -1;
      this.pearlEntityId = -1;
      this.pearlDestroyed = false;
      this.awaitingWindChargeSpawn = false;
      this.positionCorrectionReceived = false;
      this.windChargeThrowTick = -1;
      this.retryCount = 0;
      this.retryPending = false;
      this.capturedVelocity = Vec3d.ZERO;
      this.capturedOnGround = true;
      this.movementPacketSent = false;
      this.originalSlot = -1;
      this.windChargeSlot = -1;
      this.pearlSlot = -1;
      this.movedWindChargeToOffhand = false;
      this.instantPhaseTick = -1;
      silentAim.setVisibilityPredicate(ignored -> autoAim.getValue());
      retry.setVisibilityPredicate(ignored -> autoAim.getValue());
      smoothLook.setVisibilityPredicate(ignored -> autoAim.getValue() && silentAim.getValue());
      lookTime.setVisibilityPredicate(ignored -> smoothAimEnabled());
      lookAngle.setVisibilityPredicate(ignored -> smoothAimEnabled());
      highDelay.tooltip("Timing");
   }

   @Subscribe
   public void onTick(ClientTickEvent event) {
      if (!this.isOutsideWorld() && client.currentScreen == null) {
         this.giveHandBack();
         this.handleKeyPresses();
         if (this.instantPhase != PearlCatchInstantPhase.IDLE) {
            this.advanceInstantSequence();
         } else {
            switch (this.normalStage) {
               case LOOK_UP:
                  this.handleLookUp();
                  break;
               case THROW_PEARL:
                  this.handlePearlThrow();
                  break;
               case WAIT:
                  this.handleWait();
                  break;
               case CONFIRM:
                  this.handleConfirm();
                  break;
               case SWITCH_BACK:
                  this.handleSwitchBack();
            }
         }
      }
   }

   @Subscribe
   public void onPacketSent(PacketSendEvent event) {
      if (client.player != null) {
         if (event.getPacket() instanceof PlayerMoveC2SPacket movement) {
            if (movement.changesPosition()) {
               Vec3d position = new Vec3d(movement.getX(0.0), movement.getY(0.0), movement.getZ(0.0));
               this.capturedVelocity = this.capturedOrigin == null ? Vec3d.ZERO : position.subtract(this.capturedOrigin);
               this.capturedOrigin = position;
            } else {
               this.capturedVelocity = Vec3d.ZERO;
            }

            this.capturedOnGround = movement.isOnGround();
            this.movementPacketSent = true;
         } else if (event.getPacket() instanceof ClientTickEndC2SPacket) {
            if (!this.movementPacketSent) {
               this.capturedVelocity = Vec3d.ZERO;
            }

            this.movementPacketSent = false;
            if (this.needsCatchPlan() && client.player.age >= this.scheduledCatchTick) {
               this.prepareCatchPlan();
            } else {
               if (this.needsCatchPlan() && (this.usesVisibleAim() || this.smoothSequence)) {
                  this.activePlan = this.planForTick(this.scheduledCatchTick);
               }
            }
         } else {
            if (event.getPacket() instanceof TeleportConfirmC2SPacket) {
               this.capturedOrigin = null;
               this.capturedVelocity = Vec3d.ZERO;
            }
         }
      }
   }

   @Subscribe
   public void onPacketReceived(PacketReceiveEvent event) {
      if (this.normalStage != PearlCatchStage.IDLE || this.instantPhase != PearlCatchInstantPhase.IDLE) {
         this.observeIncoming(event.getPacket());
      }
   }

   private void observeIncoming(Packet<?> packet) {
      if (!(packet instanceof BundleS2CPacket bundle)) {
         if (packet instanceof PlayerPositionLookS2CPacket) {
            this.positionCorrectionReceived = true;
         } else if (packet instanceof EntitiesDestroyS2CPacket destroyed) {
            if (this.pearlEntityId != -1 && destroyed.getEntityIds().contains(this.pearlEntityId)) {
               this.pearlDestroyed = true;
            }
         } else {
            this.observeSpawn(packet);
         }
      } else {
         for (Packet<?> inner : bundle.getPackets()) {
            this.observeIncoming(inner);
         }
      }
   }

   private void observeSpawn(Packet<?> packet) {
      if (packet instanceof EntitySpawnS2CPacket spawn) {
         if (client.player != null && spawn.getEntityData() == client.player.getId()) {
            Vec3d position = new Vec3d(spawn.getX(), spawn.getY(), spawn.getZ());
            if (this.awaitingPearlSpawn && spawn.getEntityType() == EntityType.ENDER_PEARL) {
               this.pearlSpawnPosition = position;
               this.pearlSpawnVelocity = spawn.getVelocity();
               this.pearlSpawnPlayerAge = client.player.age;
               this.pearlEntityId = spawn.getEntityId();
               this.awaitingPearlSpawn = false;
            } else if (this.awaitingWindChargeSpawn && spawn.getEntityType() == EntityType.WIND_CHARGE) {
               this.windChargeSpawnPosition = position;
               this.windChargeSpawnVelocity = spawn.getVelocity();
               this.awaitingWindChargeSpawn = false;
            }
         }
      }
   }

   @Subscribe
   public void afterMouseMovement(MouseMovementEvent.Post event) {
      if (this.lookActive) {
         this.updateLook();
      } else if (!this.isOutsideWorld() && this.usesVisibleAim() && this.needsCatchPlan() && this.activePlan != null) {
         Vec3d target = client.player.getEyePos().add(LaunchTrajectoryMath.direction(this.activePlan.yaw(), this.activePlan.pitch()).multiply(100.0));
         boolean immediate = !this.retryPending && this.scheduledCatchTick - this.pearlThrowTick <= 1 && this.scheduledCatchTick - client.player.age <= 1;
         RotationSettings settings = immediate
            ? RotationSettings.uniform(RotationVisibility.VISIBLE, AimTransition.EASED, 1000.0F)
            : RotationSettings.uniform(RotationVisibility.VISIBLE, AimTransition.NATURAL, this.aimSpeed());
         this.rotations().aim(this, RotationPriority.HIGH, target, settings);
      }
   }

   private float aimSpeed() {
      return PearlCatchCalculations.aimSpeed(
         this.activePlan.yaw(), this.activePlan.pitch(), client.player.getYaw(), client.player.getPitch(), this.scheduledCatchTick, client.player.age
      );
   }

   private boolean needsCatchPlan() {
      return this.normalStage == PearlCatchStage.WAIT
         || this.normalStage == PearlCatchStage.CONFIRM && this.retryPending
         || this.instantPhase == PearlCatchInstantPhase.THROW_FOLLOW_UP;
   }

   private boolean usesVisibleAim() {
      return autoAim.getValue() && !silentAim.getValue();
   }

   @Override
   public void onDisable() {
      WeakRefSet.remove(this);
      this.resetNormalSequence(false);
      this.resetInstantSequence();
      this.endLook();
      this.queuedMode = null;
      this.capturedOrigin = null;
      this.capturedVelocity = Vec3d.ZERO;
      super.onDisable();
   }

   private void handleKeyPresses() {
      boolean highPressed = highPearlCatch.getKey().isPressed();
      boolean lowPressed = lowPearlCatch.getKey().isPressed();
      boolean instantPressed = instantPearlCatch.getKey().isPressed();
      if (highPressed && !this.previousHighPress) {
         this.queuePress(PearlCatchMode.HIGH);
      }

      if (lowPressed && !this.previousLowPress) {
         this.queuePress(PearlCatchMode.LOW);
      }

      this.startQueuedPress();

      if (instantPressed && !this.previousInstantPress) {
         this.startInstantSequence();
      }

      this.previousHighPress = highPressed;
      this.previousLowPress = lowPressed;
      this.previousInstantPress = instantPressed;
   }

   private void queuePress(PearlCatchMode mode) {
      this.queuedMode = mode;
      this.queuedUntilTick = client.player.age + QUEUED_PRESS_TICKS;
   }

   /** Starts the pressed catch as soon as the cooldowns allow it, so a press just before that is not lost. */
   private void startQueuedPress() {
      if (this.queuedMode != null) {
         int ticksLeft = this.queuedUntilTick - client.player.age;
         if (ticksLeft < 0 || ticksLeft > QUEUED_PRESS_TICKS) {
            this.queuedMode = null;
         } else {
            // The last catch is only being watched for a retry: a new press replaces it.
            if (this.normalStage == PearlCatchStage.CONFIRM && !this.isThrowCoolingDown()) {
               this.resetNormalSequence(switchBack.getValue());
            }

            this.startNormalSequence(this.queuedMode);
            if (this.normalStage != PearlCatchStage.IDLE && this.normalStage != PearlCatchStage.CONFIRM) {
               this.queuedMode = null;
            }
         }
      }
   }

   private void startNormalSequence(PearlCatchMode mode) {
      if (this.normalStage == PearlCatchStage.IDLE && this.instantPhase == PearlCatchInstantPhase.IDLE) {
         // A mace or stun slam hit on its way goes first: a throw in the same tick would turn it away.
         if (!this.isThrowCoolingDown() && !AutoMace.hitPending()) {
            int pearl = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.ENDER_PEARL);
            if (pearl != -1) {
               int windCharge = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.WIND_CHARGE);
               if (windCharge != -1) {
                  active = this;
                  this.throwAttempts = 0;
                  HitCrystalBind.giveWay();
                  LOG.info("[PearlCatch] start {}: on ground={}, speed y={}, slot={}, smooth={}", mode, this.capturedOnGround,
                     round(this.capturedVelocity.y), client.player.getInventory().getSelectedSlot(), smoothAimEnabled());
                  if (mode == PearlCatchMode.HIGH && smoothAimEnabled()) {
                     // In the air every tick between the two throws costs accuracy.
                     this.catchDelayTicks = this.capturedOnGround ? Math.max(1, Math.round(highDelay.sampleGaussian())) : 1;
                     this.lowTrajectory = false;
                     float wanted = this.capturedOnGround ? lookTime.getValue() : Math.min(lookTime.getValue(), AIR_LOOK_TICKS);
                     this.lookTicks = turnTicks(this.rotations().effectiveRotation().pitch() + lookAngle.getValue(), wanted);
                     this.pearlAngle = this.bestPearlAngle(Math.round(this.lookTicks));
                     this.smoothSequence = true;
                     this.normalStage = PearlCatchStage.LOOK_UP;
                     this.normalStageTicks = 0;
                     this.turnLook(true, wanted);
                  } else if (DeferredActionQueue.ensureSelected(this, pearl, -1, false)) {
                     this.catchDelayTicks = mode == PearlCatchMode.HIGH ? Math.max(1, Math.round(highDelay.sampleGaussian())) : 1;
                     this.lowTrajectory = mode == PearlCatchMode.LOW;
                     this.normalStage = PearlCatchStage.THROW_PEARL;
                     this.normalStageTicks = 0;
                  }
               }
            }
         }
      }
   }

   private void handlePearlThrow() {
      int pearl = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.ENDER_PEARL);
      if (pearl != -1 && this.holdSlot(pearl)) {
         Vec3d origin = this.sequenceOrigin();
         Vec3d velocity = this.sequenceVelocity();
         Rotation rotation = this.rotations().effectiveRotation();
         this.pearlSpawnPosition = null;
         this.pearlSpawnVelocity = null;
         this.pearlSpawnPlayerAge = -1;
         this.pearlEntityId = -1;
         this.pearlDestroyed = false;
         this.positionCorrectionReceived = false;
         this.retryCount = 0;
         this.awaitingPearlSpawn = true;
         if (this.smoothSequence) {
            this.useIgnoringCrosshair();
         } else {
            this.useItem();
         }

         if (!client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.ENDER_PEARL))) {
            this.awaitingPearlSpawn = false;
            this.throwFailed();
         } else {
            this.throwAttempts = 0;
            Vec3d launchPosition = new Vec3d(origin.x, origin.y + client.player.getStandingEyeHeight() - 0.1, origin.z);
            this.trajectory = new ProjectileState(
               launchPosition, LaunchTrajectoryMath.direction(rotation.yaw(), rotation.pitch()).multiply(1.5).add(velocity), false
            );
            this.pearlFlightTicks = LaunchTrajectorySearch.flightTicks(this.trajectory);
            this.pearlThrowTick = client.player.age;
            this.scheduledCatchTick = this.pearlThrowTick + this.catchDelayTicks;
            LOG.info("[PearlCatch] pearl thrown: pitch={}, speed={} {} {}, wind charge in {} ticks", round(rotation.pitch()),
               round(velocity.x), round(velocity.y), round(velocity.z), this.catchDelayTicks);
            this.normalStage = PearlCatchStage.WAIT;
         }
      } else {
         this.throwFailed();
      }
   }

   private static double round(double value) {
      return Math.round(value * 100.0) / 100.0;
   }

   /**
    * Whether a module on the same key has to leave this press to the catch: High or Low is on that key and both items are
    * in the hotbar. During the cooldown too, or the press would start the other module instead.
    */
   public static boolean takesKey(int key) {
      if (key < 0 || client.player == null || highPearlCatch == null
         || !ModuleManager.find(PearlCatch.class).map(Module::isEnabled).orElse(false)) {
         return false;
      }

      return (highPearlCatch.getKey().code() == key || lowPearlCatch.getKey().code() == key)
         && InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.ENDER_PEARL) != -1
         && InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.WIND_CHARGE) != -1;
   }

   /** The item was not in hand or the game dropped the use: once more next tick, up to THROW_ATTEMPTS times. */
   private void throwFailed() {
      LOG.info("[PearlCatch] {} not thrown, try {} of {}: held={}, use cooldown pearl={} wind={}",
         this.normalStage == PearlCatchStage.THROW_PEARL ? "pearl" : "wind charge", this.throwAttempts + 1, THROW_ATTEMPTS,
         client.player.getMainHandStack().getItem(), client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.ENDER_PEARL)),
         client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.WIND_CHARGE)));
      HitCrystalBind.giveWay();
      if (++this.throwAttempts >= THROW_ATTEMPTS) {
         this.resetNormalSequence(true);
      }
   }

   /** Selects the slot and makes sure it is the one in hand, also when something else changed it meanwhile. */
   private boolean holdSlot(int slot) {
      if (DeferredActionQueue.selectedSlot(this) != slot
         && client.player.getInventory().getSelectedSlot() != slot
         && !DeferredActionQueue.select(this, slot, -1, false)) {
         return false;
      }

      if (client.player.getInventory().getSelectedSlot() != slot) {
         client.player.getInventory().setSelectedSlot(slot);
      }

      return true;
   }

   /**
    * How far up (degrees) the pearl should go so the wind charge can catch it best, from where you will be in this many
    * ticks. On the ground that is "Look Angle"; falling fast or jumping forward another angle can be much safer.
    */
   private float bestPearlAngle(int ticks) {
      Vec3d origin = this.sequenceOrigin();
      Vec3d velocity = this.sequenceVelocity();
      for (int tick = 0; tick < ticks; tick++) {
         velocity = this.afterTick(velocity);
         origin = origin.add(velocity);
      }

      Vec3d nextVelocity = this.afterTick(velocity);
      double eyeHeight = client.player.getStandingEyeHeight();
      Vec3d nextEye = origin.add(nextVelocity).add(0.0, eyeHeight, 0.0);
      Vec3d launch = origin.add(0.0, eyeHeight - 0.1, 0.0);
      float preferred = lookAngle.getValue();
      float best = preferred;
      double bestScore = Double.NEGATIVE_INFINITY;

      for (float step : ANGLE_STEPS) {
         float angle = MathHelper.clamp(preferred + step, 30.0F, 88.0F);
         ProjectileState state = new ProjectileState(
            launch, LaunchTrajectoryMath.direction(client.player.getYaw(), -angle).multiply(1.5).add(velocity), false
         );
         LaunchCandidate plan = LaunchTrajectorySearch.findCatch(state, nextEye, nextVelocity, 1, LaunchTrajectorySearch.flightTicks(state), false);
         if (plan != null) {
            double score = plan.robustnessScore() - Math.abs(angle - preferred) * ANGLE_COST;
            if (score > bestScore) {
               bestScore = score;
               best = angle;
            }
         }
      }

      return best;
   }

   private Vec3d afterTick(Vec3d velocity) {
      return this.capturedOnGround ? velocity : new Vec3d(velocity.x, (velocity.y - 0.08) * 0.98, velocity.z);
   }

   private void prepareCatchPlan() {
      this.reconcilePearlSpawn();
      Vec3d origin = this.sequenceOrigin();
      this.planningOrigin = new Vec3d(origin.x, origin.y + client.player.getStandingEyeHeight(), origin.z);
      this.planningVelocity = this.sequenceVelocity();
      this.planningElapsedTicks = client.player.age - this.pearlThrowTick;
      this.pendingPlan = autoAim.getValue()
         ? LaunchTrajectorySearch.findCatch(
            this.trajectory, this.planningOrigin, this.planningVelocity, this.planningElapsedTicks, this.pearlFlightTicks, this.lowTrajectory
         )
         : null;
      this.plannedPlayerTick = client.player.age;
      if (this.pendingPlan != null) {
         this.activePlan = this.pendingPlan;
      }
   }

   private LaunchCandidate planForTick(int tick) {
      this.reconcilePearlSpawn();
      Vec3d origin = this.sequenceOrigin();
      Vec3d eye = new Vec3d(origin.x, origin.y + client.player.getStandingEyeHeight(), origin.z);
      LaunchCandidate plan = LaunchTrajectorySearch.findCatch(
         this.trajectory, eye, this.sequenceVelocity(), tick - this.pearlThrowTick, this.pearlFlightTicks, this.lowTrajectory
      );
      return plan != null ? plan : this.activePlan;
   }

   private LaunchCandidate usablePlan(boolean lastChance) {
      LaunchCandidate plan = this.pendingPlan;
      if (plan == null) {
         return null;
      } else if (!this.usesVisibleAim()) {
         return !(plan.hitFraction() < 0.5) || lastChance && !(plan.hitFraction() < 0.2) ? plan : null;
      } else {
         float yaw = client.player.getYaw();
         float pitch = client.player.getPitch();
         double hitFraction = LaunchTrajectorySearch.hitFraction(
            this.trajectory, this.planningOrigin, this.planningVelocity, this.planningElapsedTicks, yaw, pitch, this.pearlFlightTicks - 1
         );
         return !(hitFraction < Math.max(0.5, plan.hitFraction() - 0.1)) || lastChance && !(hitFraction < 0.2)
            ? new LaunchCandidate(yaw, pitch, hitFraction, hitFraction, plan.meanHitTick())
            : null;
      }
   }

   /** False when nothing was thrown: another module holds the rotation, so the item would fly the wrong way. */
   private boolean useWithPlan(LaunchCandidate plan) {
      if (!silentAim.getValue()) {
         this.useItem();
         return true;
      }

      // The look is a few degrees at most from the catch angle here; this tick's use and movement packets both carry the
      // exact one. The look goes on from it in the next frame.
      Rotation exact = new Rotation(plan.yaw(), plan.pitch());
      this.rotations().cancel(this);
      RotationScope scope = this.rotations().override(this, RotationPriority.HIGH, exact).orElse(null);
      if (scope == null) {
         return false;
      }

      scope.commit();
      if (this.lookActive) {
         this.lookGoal = exact;
         this.lookYaw = exact.yaw();
         this.lookPitch = exact.pitch();
      }

      this.useIgnoringCrosshair();
      return true;
   }

   private void handleWait() {
      int slot = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.WIND_CHARGE);
      if (slot == -1) {
         this.resetNormalSequence(true);
      } else if (client.player.age >= this.scheduledCatchTick && this.plannedPlayerTick == client.player.age) {
         int lateTicks = client.player.age - this.scheduledCatchTick;
         if (!autoAim.getValue()) {
            this.throwWindCharge(slot, null);
         } else {
            LaunchCandidate plan = this.usablePlan(lateTicks >= 8);
            if (plan != null) {
               this.throwWindCharge(slot, plan);
            } else if (lateTicks >= 8 || client.player.age - this.pearlThrowTick >= this.pearlFlightTicks) {
               LOG.info("[PearlCatch] given up: no angle reaches the pearl (flight {} ticks, plan {})", this.pearlFlightTicks,
                  this.pendingPlan == null ? "none" : Math.round(this.pendingPlan.hitFraction() * 100.0) + "%");
               this.resetNormalSequence(true);
            }
         }
      }
   }

   private void handleConfirm() {
      int tick = client.player.age;
      if (!this.positionCorrectionReceived && !this.pearlDestroyed && tick - this.pearlThrowTick < this.pearlFlightTicks) {
         if (switchBack.getValue() && !this.retryPending && tick > this.windChargeThrowTick && DeferredActionQueue.contains(this)) {
            DeferredActionQueue.finish(this, true);
         }

         boolean missed = false;
         Vec3d position = this.windChargeSpawnPosition;
         Vec3d velocity = this.windChargeSpawnVelocity;
         if (position != null && velocity != null) {
            int delay = this.windChargeThrowTick - this.pearlThrowTick;
            missed = LaunchTrajectorySearch.interceptTick(this.trajectory, position, velocity, delay, this.pearlFlightTicks - 1) < 0;
         }

         int latencyTicks = this.pearlSpawnPlayerAge >= 0 ? Math.max(0, this.pearlSpawnPlayerAge - this.pearlThrowTick) : 2;
         boolean expired = tick > this.pearlThrowTick + this.thrownPlan.meanHitTick() + latencyTicks + 3;
         if (this.smoothSequence && !missed && !expired) {
            boolean seen = position != null && tick > this.windChargeThrowTick + 1;
            if (this.lookUp && (seen || tick - this.windChargeThrowTick >= LOOK_HOLD_TICKS)) {
               this.turnLook(false, lookTime.getValue());
            }
         }

         if (missed || expired) {
            if (!this.retryPending) {
               LOG.info("[PearlCatch] {} after {} ticks", missed ? "the wind charge will miss" : "no catch seen", tick - this.pearlThrowTick);
            }

            this.retryPending = true;
            if (this.smoothSequence && !this.lookUp && retry.getValue() && this.retryCount < 2) {
               this.turnLook(true, 0.0F);
            }

            if (!retry.getValue() || this.retryCount >= 2) {
               this.resetNormalSequence(switchBack.getValue());
            } else if (this.plannedPlayerTick == tick) {
               if (!client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.WIND_CHARGE))) {
                  int slot = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.WIND_CHARGE);
                  LaunchCandidate plan = this.usablePlan(true);
                  if (slot != -1 && plan != null) {
                     this.retryCount++;
                     this.throwWindCharge(slot, plan);
                  } else {
                     if (tick - this.windChargeThrowTick > 18) {
                        this.resetNormalSequence(switchBack.getValue());
                     }
                  }
               }
            }
         }
      } else {
         LOG.info("[PearlCatch] over after {} ticks: {}", tick - this.pearlThrowTick,
            this.positionCorrectionReceived ? "teleported" : this.pearlDestroyed ? "the pearl is gone" : "the pearl should have landed");
         this.resetNormalSequence(switchBack.getValue());
      }
   }

   private void reconcilePearlSpawn() {
      Vec3d position = this.pearlSpawnPosition;
      Vec3d velocity = this.pearlSpawnVelocity;
      if (!this.trajectory.exactVelocity() && position != null && velocity != null) {
         if (!(position.distanceTo(this.trajectory.position()) > 0.05)) {
            this.trajectory = new ProjectileState(this.trajectory.position(), velocity, true);
            this.pearlFlightTicks = LaunchTrajectorySearch.flightTicks(this.trajectory);
         }
      }
   }

   private void throwWindCharge(int slot, LaunchCandidate plan) {
      if (!this.holdSlot(slot)) {
         this.throwFailed();
      } else {
         this.windChargeSpawnPosition = null;
         this.windChargeSpawnVelocity = null;
         this.awaitingWindChargeSpawn = plan != null;
         if (plan != null) {
            if (!this.useWithPlan(plan) || !client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.WIND_CHARGE))) {
               this.awaitingWindChargeSpawn = false;
               this.throwFailed();
               return;
            }

            this.throwAttempts = 0;
         } else {
            this.useItem();
         }

         this.activePlan = null;
         if (plan != null) {
            LOG.info("[PearlCatch] wind charge thrown {} ticks after the pearl: pitch={}, chance={}%, meets it at tick {}",
               client.player.age - this.pearlThrowTick, round(plan.pitch()), Math.round(plan.hitFraction() * 100.0), plan.meanHitTick());
            this.thrownPlan = plan;
            this.retryPending = false;
            this.windChargeThrowTick = client.player.age;
            this.scheduledCatchTick = this.windChargeThrowTick + 10;
            this.normalStage = PearlCatchStage.CONFIRM;
         } else if (switchBack.getValue()) {
            this.normalStage = PearlCatchStage.SWITCH_BACK;
            this.normalStageTicks = 0;
         } else {
            this.resetNormalSequence(false);
         }
      }
   }

   private void useIgnoringCrosshair() {
      HitResult previousHit = client.crosshairTarget;
      Vec3d eye = client.player.getEyePos();
      client.crosshairTarget = BlockHitResult.createMissed(eye, Direction.UP, client.player.getBlockPos());
      this.useItem();
      client.crosshairTarget = previousHit;
   }

   private void useItem() {
      this.throwing = true;
      try {
         lastThrowAge = client.player.age;
         ((MinecraftClientAccessor)client).invokeDoItemUse();
      } finally {
         this.throwing = false;
      }
   }

   // ---- smooth look ----

   private static boolean smoothAimEnabled() {
      return autoAim.getValue() && silentAim.getValue() && smoothLook.getValue();
   }

   private void handleLookUp() {
      this.normalStageTicks++;
      boolean pearl = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.ENDER_PEARL) != -1;
      boolean windCharge = InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.WIND_CHARGE) != -1;
      if (!pearl || !windCharge || !this.lookActive) {
         this.resetNormalSequence(false);
      } else if (this.normalStageTicks > 3 && !this.rotations().isOwnedBy(this)) {
         // Another module keeps the rotation: the pearl would go where that one looks.
         LOG.info("[PearlCatch] given up: another module holds the rotation");
         this.resetNormalSequence(false);
      } else if (Math.abs(MathHelper.wrapDegrees(this.lookCameraYaw - this.lookYaw)) < 2.0F
         && Math.abs(this.rotations().effectiveRotation().pitch() + this.pearlAngle) < 2.0F) {
         this.normalStage = PearlCatchStage.THROW_PEARL;
         this.handlePearlThrow();
      } else if (this.normalStageTicks > this.lookTicks + 10.0F) {
         LOG.info("[PearlCatch] given up: the look never reached {} (at {})", -this.pearlAngle, round(this.rotations().effectiveRotation().pitch()));
         this.resetNormalSequence(false);
      } else if (this.normalStageTicks == Math.max(1, Math.round(this.lookTicks) - 2)) {
         // Two ticks before the throw the speed is known better than at the key press.
         this.pearlAngle = this.bestPearlAngle(2);
      }
   }

   /** Starts turning up (or back to your camera) from wherever the look is now, spread over this many ticks if it can be. */
   private void turnLook(boolean up, float ticks) {
      this.lookUp = up;
      this.lookTicksLeft = ticks;
      if (!this.lookActive) {
         this.lookActive = true;
         this.lookFrameNanos = System.nanoTime();
         this.lookYaw = this.lookCameraYaw = client.player.getYaw();
         this.lookPitch = this.lookCameraPitch = client.player.getPitch();
         this.lookGoal = new Rotation(this.lookYaw, -this.pearlAngle);
         this.lookTurn = new SmoothTurn();
         this.takeOverSilentAim();
      }
   }

   /** How many ticks a turn by this angle takes when it should take {@code wanted}: longer if that is too fast to be smooth. */
   private static float turnTicks(float angle, float wanted) {
      SmoothTurn turn = new SmoothTurn();
      double left = Math.abs(angle);
      double ticks = 0.0;
      while (left > 1.5 && ticks < 30.0) {
         turn.update(left, 0.0, Math.max(SHORTEST_LOOK, wanted - ticks), LOOK_TOP_TURN, LOOK_PICK_UP, LOOK_BRAKING, LOOK_STEP);
         left -= turn.yawSpeed() * LOOK_STEP;
         ticks += LOOK_STEP;
      }

      return (float)Math.max(1.0, Math.ceil(ticks));
   }

   /**
    * Auto Mace's silent aim writes its rotation into every packet, so a pearl thrown meanwhile flew at the target and its
    * use packet did not match the movement packet. It is switched off here and the look starts from where it was.
    */
   private void takeOverSilentAim() {
      RotationManager mace = RotationManager.INSTANCE;
      if (mace.hasAdaptiveController()) {
         Rotation left = new Rotation(mace.getManagedYaw(), mace.getManagedPitch());
         this.lookYaw = client.player.getYaw() + MathHelper.wrapDegrees(left.yaw() - client.player.getYaw());
         this.lookPitch = left.pitch();
         mace.reset();
         this.rotations().override(this, RotationPriority.HIGH, left).ifPresent(RotationScope::commit);
      }
   }

   /** Auto Mace waits meanwhile: a pearl catch is about to throw, or its look is still up. */
   public static boolean holdsRotation() {
      PearlCatch pearlCatch = active;
      if (pearlCatch == null || client.player == null) {
         return false;
      }

      return pearlCatch.lookActive && pearlCatch.lookUp
         || pearlCatch.instantPhase != PearlCatchInstantPhase.IDLE
         || pearlCatch.normalStage != PearlCatchStage.IDLE
            && (pearlCatch.normalStage != PearlCatchStage.CONFIRM || pearlCatch.retryPending || pearlCatch.usedThisTick());
   }

   /** Ends a look that is only on its way back and returns where it was as {yaw, pitch}, or null when there is none. */
   public static float[] yieldLook() {
      PearlCatch pearlCatch = active;
      if (pearlCatch == null || !pearlCatch.lookActive || client.player == null) {
         return null;
      }

      Rotation left = pearlCatch.rotations().effectiveRotation();
      pearlCatch.endLook();
      return new float[]{left.yaw(), left.pitch()};
   }

   /** An item was thrown in this tick: an attack after it would be out of order for the server. */
   public static boolean threwThisTick() {
      return active != null && client.player != null && active.usedThisTick();
   }

   private boolean usedThisTick() {
      return lastThrowAge == client.player.age;
   }

   /** Every frame: one step of the silent turn, see {@link SmoothTurn}. Your own camera is never moved. */
   private void updateLook() {
      if (this.isOutsideWorld()) {
         this.endLook();
         return;
      }

      long now = System.nanoTime();
      double ticks = Math.min((now - this.lookFrameNanos) / 5.0E7, 4.0);
      this.lookFrameNanos = now;
      float cameraYaw = client.player.getYaw();
      float cameraPitch = client.player.getPitch();
      boolean lookingUp = this.normalStage == PearlCatchStage.LOOK_UP;
      // Your own mouse movement goes straight through where the look follows your camera, so it never trails behind it.
      if (!this.lookUp || lookingUp) {
         this.lookYaw += cameraYaw - this.lookCameraYaw;
      }

      if (!this.lookUp) {
         this.lookPitch += cameraPitch - this.lookCameraPitch;
      }

      this.lookCameraYaw = cameraYaw;
      this.lookCameraPitch = cameraPitch;
      float shortest;
      if (!this.lookUp) {
         this.lookGoal = new Rotation(cameraYaw, cameraPitch);
         shortest = SHORTEST_RETURN;
      } else if (lookingUp) {
         this.lookGoal = new Rotation(cameraYaw, -this.pearlAngle);
         shortest = SHORTEST_LOOK;
      } else {
         shortest = SHORTEST_FOLLOW;
         if (this.smoothSequence && this.needsCatchPlan() && this.activePlan != null) {
            // Straight up every yaw is the same direction, so the body keeps the one it has.
            float yaw = this.activePlan.pitch() < -88.0F ? this.lookYaw : this.activePlan.yaw();
            this.lookGoal = new Rotation(yaw, this.activePlan.pitch());
         }
      }

      int steps = Math.max(1, (int)Math.ceil(ticks / LOOK_STEP));
      double step = ticks / steps;
      for (int i = 0; i < steps; i++) {
         this.lookTurn.update(
            MathHelper.wrapDegrees(this.lookGoal.yaw() - this.lookYaw), this.lookGoal.pitch() - this.lookPitch,
            Math.max(shortest, this.lookTicksLeft), LOOK_TOP_TURN, LOOK_PICK_UP, LOOK_BRAKING, step
         );
         this.lookYaw += (float)(this.lookTurn.yawSpeed() * step);
         this.lookPitch = MathHelper.clamp(this.lookPitch + (float)(this.lookTurn.pitchSpeed() * step), -90.0F, 90.0F);
         this.lookTicksLeft -= step;
      }

      if (!this.lookUp && Math.abs(MathHelper.wrapDegrees(cameraYaw - this.lookYaw)) < 0.3F && Math.abs(cameraPitch - this.lookPitch) < 0.3F
         && Math.abs(this.lookTurn.yawSpeed()) < 0.5 && Math.abs(this.lookTurn.pitchSpeed()) < 0.5) {
         this.endLook();
         return;
      }

      Vec3d point = client.player.getCameraPosVec(1.0F).add(LaunchTrajectoryMath.direction(this.lookYaw, this.lookPitch).multiply(100.0));
      this.rotations()
         .aim(this, RotationPriority.HIGH, point, RotationSettings.uniform(RotationVisibility.SILENT, AimTransition.SNAP, 1000.0F));
      if (this.rotations().isOwnedBy(this)) {
         this.rotations().show(new Rotation(this.lookYaw, this.lookPitch));
      } else {
         this.rotations().stopShowing();
      }
   }

   private void endLook() {
      if (this.lookActive) {
         this.lookActive = false;
         this.lookUp = false;
         this.rotations().stopShowing();
         this.rotations().cancel(this);
      }
   }

   /** Both throws are done and only a retry or the way back is left. */
   private boolean handIsYours() {
      return this.instantPhase == PearlCatchInstantPhase.IDLE
         && (this.normalStage == PearlCatchStage.IDLE || this.normalStage == PearlCatchStage.CONFIRM);
   }

   /** Your own click comes first: no retry takes the slot from you and the look stops where your camera is. */
   private void giveHandBack() {
      if (this.handIsYours()) {
         boolean use = client.options.useKey.isPressed();
         if (use || this.lookActive && client.options.attackKey.isPressed()) {
            if (this.normalStage == PearlCatchStage.CONFIRM) {
               this.resetNormalSequence(switchBack.getValue());
            }

            this.endLook();
         }
      }
   }

   /** A click shorter than a tick is only seen here: it must go where your camera looks, not where the silent look is. */
   @Subscribe
   private void beforeItemUse(ItemUseEvent.Pre event) {
      if (!this.throwing && this.lookActive && this.handIsYours()) {
         if (this.normalStage == PearlCatchStage.CONFIRM) {
            this.resetNormalSequence(switchBack.getValue());
         }

         this.endLook();
         client.gameRenderer.updateCrosshairTarget(1.0F);
      }
   }

   private void handleSwitchBack() {
      this.normalStageTicks++;
      if (this.normalStageTicks >= 1) {
         this.resetNormalSequence(switchBack.getValue());
      }
   }

   private Vec3d sequenceOrigin() {
      return this.capturedOrigin != null ? this.capturedOrigin : client.player.getEntityPos();
   }

   private Vec3d sequenceVelocity() {
      return PearlCatchCalculations.restoredVelocity(this.capturedVelocity, this.capturedOnGround);
   }

   private void resetNormalSequence(boolean restore) {
      DeferredActionQueue.finish(this, restore);
      this.smoothSequence = false;
      if (this.lookActive && this.lookUp) {
         this.turnLook(false, lookTime.getValue());
      }

      this.normalStage = PearlCatchStage.IDLE;
      this.normalStageTicks = 0;
      this.pearlThrowTick = -1;
      this.scheduledCatchTick = -1;
      this.catchDelayTicks = 1;
      this.lowTrajectory = false;
      this.trajectory = null;
      this.pendingPlan = null;
      this.activePlan = null;
      this.plannedPlayerTick = -1;
      this.awaitingPearlSpawn = false;
      this.awaitingWindChargeSpawn = false;
      this.thrownPlan = null;
      this.windChargeThrowTick = -1;
      this.retryCount = 0;
      this.retryPending = false;
   }

   private void startInstantSequence() {
      if (this.normalStage == PearlCatchStage.IDLE && this.instantPhase == PearlCatchInstantPhase.IDLE) {
         if (!this.isThrowCoolingDown()) {
            if (client.interactionManager != null && !client.player.isSpectator()) {
               int selected = client.player.getInventory().getSelectedSlot();
               int pearl = client.player.getMainHandStack().isOf(Items.ENDER_PEARL)
                  ? selected
                  : InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.ENDER_PEARL);
               if (pearl != -1) {
                  boolean swap = !client.player.getOffHandStack().isOf(Items.WIND_CHARGE);
                  int windCharge = swap ? InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.WIND_CHARGE) : -1;
                  if (!swap || windCharge != -1) {
                     WeakRefSet.add(this);
                     this.originalSlot = selected;
                     this.windChargeSlot = windCharge;
                     this.pearlSlot = pearl;
                     this.movedWindChargeToOffhand = swap;
                     if (swap) {
                        this.enterInstantPhase(PearlCatchInstantPhase.SELECT_WIND_CHARGE);
                     } else if (pearl != selected) {
                        this.enterInstantPhase(PearlCatchInstantPhase.SELECT_PEARL);
                     } else {
                        this.enterInstantPhase(PearlCatchInstantPhase.THROW);
                     }

                     this.instantPhaseTick = client.player.age;
                     this.advanceInstantSequence();
                  }
               }
            }
         }
      }
   }

   private void advanceInstantSequence() {
      if (client.player.age >= this.instantPhaseTick) {
         switch (this.instantPhase) {
            case SELECT_WIND_CHARGE:
               InventoryItems.selectHotbarSlot(this.windChargeSlot);
               this.enterInstantPhase(PearlCatchInstantPhase.SWAP_OFFHAND);
               break;
            case SWAP_OFFHAND:
               this.swapHands();
               this.enterInstantPhase(PearlCatchInstantPhase.SELECT_PEARL);
               break;
            case SELECT_PEARL:
               InventoryItems.selectHotbarSlot(this.pearlSlot);
               this.enterInstantPhase(PearlCatchInstantPhase.THROW);
               break;
            case THROW:
               this.throwInstant();
               break;
            case THROW_FOLLOW_UP:
               this.throwInstantFollowUp();
               break;
            case RESTORE_SELECT_WIND_CHARGE:
               InventoryItems.selectHotbarSlot(this.windChargeSlot);
               this.enterInstantPhase(PearlCatchInstantPhase.RESTORE_SWAP_OFFHAND);
               break;
            case RESTORE_SWAP_OFFHAND:
               this.swapHands();
               this.enterInstantPhase(PearlCatchInstantPhase.RESTORE_SLOT);
               break;
            case RESTORE_SLOT:
               InventoryItems.selectHotbarSlot(this.originalSlot);
               this.resetInstantSequence();
               break;
            default:
               this.resetInstantSequence();
         }
      }
   }

   private void throwInstant() {
      if (client.player.getMainHandStack().isOf(Items.ENDER_PEARL) && client.player.getOffHandStack().isOf(Items.WIND_CHARGE) && !this.isThrowCoolingDown()) {
         Vec3d origin = this.sequenceOrigin();
         Vec3d velocity = this.sequenceVelocity();
         Rotation rotation = this.rotations().effectiveRotation();
         Vec3d launchPosition = new Vec3d(origin.x, origin.y + client.player.getStandingEyeHeight() - 0.1, origin.z);
         ProjectileState launched = new ProjectileState(
            launchPosition, LaunchTrajectoryMath.direction(rotation.yaw(), rotation.pitch()).multiply(1.5).add(velocity), false
         );
         int flightTicks = LaunchTrajectorySearch.flightTicks(launched);
         Vec3d eye = new Vec3d(origin.x, origin.y + client.player.getStandingEyeHeight(), origin.z);
         double hitFraction = LaunchTrajectorySearch.hitFraction(launched, eye, velocity, 0, rotation.yaw(), rotation.pitch(), flightTicks - 1);
         if (autoAim.getValue() && !(hitFraction >= 0.5)) {
            this.pearlSpawnPosition = null;
            this.pearlSpawnVelocity = null;
            this.pearlSpawnPlayerAge = -1;
            this.awaitingPearlSpawn = true;
            ((MinecraftClientAccessor)client).invokeDoItemUse();
            if (!client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.ENDER_PEARL))) {
               this.beginInstantRestoration();
            } else {
               this.trajectory = launched;
               this.pearlFlightTicks = flightTicks;
               this.lowTrajectory = true;
               this.pearlThrowTick = client.player.age;
               this.scheduledCatchTick = this.pearlThrowTick + 1;
               this.enterInstantPhase(PearlCatchInstantPhase.THROW_FOLLOW_UP);
            }
         } else {
            ((MinecraftClientAccessor)client).invokeDoItemUse();
            ((MinecraftClientAccessor)client).invokeDoItemUse();
            this.usePendingOffhand();
            this.beginInstantRestoration();
         }
      } else {
         this.beginInstantRestoration();
      }
   }

   private void throwInstantFollowUp() {
      int tick = client.player.age;
      if (this.plannedPlayerTick == tick) {
         LaunchCandidate plan = this.usablePlan(tick - this.scheduledCatchTick >= 8);
         if (plan != null && client.player.getOffHandStack().isOf(Items.WIND_CHARGE)) {
            this.useWithPlan(plan);
            this.usePendingOffhand();
            this.finishInstantFollowUp();
         } else if (tick - this.scheduledCatchTick >= 8 || tick - this.pearlThrowTick >= this.pearlFlightTicks) {
            this.finishInstantFollowUp();
         }
      }
   }

   private void finishInstantFollowUp() {
      this.trajectory = null;
      this.pendingPlan = null;
      this.activePlan = null;
      this.plannedPlayerTick = -1;
      this.awaitingPearlSpawn = false;
      this.beginInstantRestoration();
   }

   private void usePendingOffhand() {
      PearlCatchCalculations.usePendingOffhandWindCharge(client);
   }

   private void beginInstantRestoration() {
      if (this.movedWindChargeToOffhand) {
         this.enterInstantPhase(PearlCatchInstantPhase.RESTORE_SELECT_WIND_CHARGE);
      } else if (this.originalSlot != client.player.getInventory().getSelectedSlot()) {
         this.enterInstantPhase(PearlCatchInstantPhase.RESTORE_SLOT);
      } else {
         this.resetInstantSequence();
      }
   }

   private void enterInstantPhase(PearlCatchInstantPhase phase) {
      this.instantPhase = phase;
      this.instantPhaseTick = client.player.age + 1;
   }

   private void swapHands() {
      ThrowInventoryOperations.swapHands(client);
   }

   private boolean isThrowCoolingDown() {
      return client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.ENDER_PEARL))
         || client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.WIND_CHARGE));
   }

   private void resetInstantSequence() {
      WeakRefSet.remove(this);
      this.instantPhase = PearlCatchInstantPhase.IDLE;
      this.instantPhaseTick = -1;
      this.originalSlot = -1;
      this.windChargeSlot = -1;
      this.pearlSlot = -1;
      this.movedWindChargeToOffhand = false;
   }

   public static void appendBootstrapSettings(PearlCatch Module) {
      CatalogSettings.append(Module, autoAim);
      CatalogSettings.append(Module, silentAim);
      CatalogSettings.append(Module, smoothLook);
      CatalogSettings.append(Module, lookTime);
      CatalogSettings.append(Module, lookAngle);
      CatalogSettings.append(Module, highDelay);
      CatalogSettings.append(Module, retry);
      CatalogSettings.append(Module, switchBack);
      CatalogSettings.append(Module, highPearlCatch);
      CatalogSettings.append(Module, lowPearlCatch);
      CatalogSettings.append(Module, instantPearlCatch);
   }

   public static void assignBootstrapSettings(
      PearlCatch Module,
      KeybindSetting preparedLowPearlCatch,
      BooleanSetting preparedAutoAim,
      KeybindSetting preparedInstantPearlCatch,
      FloatRangeSetting preparedHighDelay,
      BooleanSetting preparedSwitchBack,
      BooleanSetting preparedRetry,
      KeybindSetting preparedHighPearlCatch,
      BooleanSetting preparedSilentAim,
      BooleanSetting preparedSmoothLook,
      FloatSetting preparedLookTime,
      FloatSetting preparedLookAngle
   ) {
      lowPearlCatch = preparedLowPearlCatch;
      autoAim = preparedAutoAim;
      instantPearlCatch = preparedInstantPearlCatch;
      highDelay = preparedHighDelay;
      switchBack = preparedSwitchBack;
      retry = preparedRetry;
      highPearlCatch = preparedHighPearlCatch;
      silentAim = preparedSilentAim;
      smoothLook = preparedSmoothLook;
      lookTime = preparedLookTime;
      lookAngle = preparedLookAngle;
   }
}
