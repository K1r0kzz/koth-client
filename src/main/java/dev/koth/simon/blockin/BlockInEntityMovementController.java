package dev.koth.simon.blockin;

import dev.koth.mixin.SimonEntityAccessor;
import dev.koth.mixin.SimonLivingEntityAccessor;
import dev.koth.mixin.SimonPlayerEntityAccessor;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.PowderSnowBlock;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * chat-v4 gg.simon.module.blatant.blockin.BlockInEntityMovementController (the 1.21.4+ player movement simulation,
 * with AbstractBlockInMovementController's state), on Yarn 1.21.11. Each chat-v4 wrapper call is the vanilla member
 * its mapping names (noted where it is not obvious).
 */
public class BlockInEntityMovementController {
   protected boolean backwardKeyDown;
   protected final PlayerEntity simulatedPlayer;
   protected final ClientWorld world;
   protected boolean jumpKeyDown;
   protected int sprintToggleTimer;
   protected boolean sprintKeyDown;
   protected float moveForward;
   protected boolean rightKeyDown;
   protected final PlayerEntity sourcePlayer;
   protected boolean jumpInput;
   protected int sprintingTicksLeft;
   protected final ClientPlayerEntity localPlayer;
   protected boolean sneakKeyDown;
   protected boolean sneakInput;
   protected float moveStrafe;
   protected boolean leftKeyDown;
   protected boolean forwardKeyDown;

   private SimonEntityAccessor entity() {
      return (SimonEntityAccessor)this.simulatedPlayer;
   }

   private SimonLivingEntityAccessor living() {
      return (SimonLivingEntityAccessor)this.simulatedPlayer;
   }

   private SimonPlayerEntityAccessor player() {
      return (SimonPlayerEntityAccessor)this.simulatedPlayer;
   }

   private void updateMovementInput() {
      this.jumpInput = this.jumpKeyDown;
      this.sneakInput = this.sneakKeyDown;
      this.moveForward = getAxisInput(this.forwardKeyDown, this.backwardKeyDown);
      this.moveStrafe = getAxisInput(this.leftKeyDown, this.rightKeyDown);
   }

   private void tickIfPlayerActive() {
      // chat-v4 hasClientLoaded: on 1.21.11 the client-loaded flag lives on the play network handler
      net.minecraft.client.network.ClientPlayNetworkHandler handler = net.minecraft.client.MinecraftClient.getInstance().getNetworkHandler();
      if (handler != null && handler.isLoaded()) {
         this.simulatePlayerTick();
      }
   }

   private boolean isMovingToward(Vec3d movement) {
      float yawRadians = this.simulatedPlayer.getYaw() * (float) (Math.PI / 180.0);
      double sinYaw = MathHelper.sin(yawRadians);
      double cosYaw = MathHelper.cos(yawRadians);
      double inputX = this.simulatedPlayer.sidewaysSpeed * cosYaw - this.simulatedPlayer.forwardSpeed * sinYaw;
      double inputZ = this.simulatedPlayer.forwardSpeed * cosYaw + this.simulatedPlayer.sidewaysSpeed * sinYaw;
      double inputLengthSquared = MathHelper.square(inputX) + MathHelper.square(inputZ);
      double movementLengthSquared = MathHelper.square(movement.x) + MathHelper.square(movement.z);
      if (inputLengthSquared >= 1.0E-5F && movementLengthSquared >= 1.0E-5F) {
         double dotProduct = inputX * movement.x + inputZ * movement.z;
         double angle = Math.acos(dotProduct / Math.sqrt(inputLengthSquared * movementLengthSquared));
         return angle < 0.13962634F;
      } else {
         return false;
      }
   }

   private boolean isSwimming() {
      return this.player().simon$isSubmergedInWater();
   }

   private void applyMovementInputToPlayer() {
      this.simulatedPlayer.sidewaysSpeed = this.moveStrafe;
      this.simulatedPlayer.forwardSpeed = this.moveForward;
      this.simulatedPlayer.setJumping(this.jumpKeyDown);
   }

   private void applySneakDownwardMotion() {
      this.simulatedPlayer.setVelocity(this.simulatedPlayer.getVelocity().add(0.0, -0.04F, 0.0));
   }

   public BlockInEntityMovementController(PlayerEntity simulatedPlayer, ClientPlayerEntity localPlayer, PlayerEntity sourcePlayer, ClientWorld world) {
      this.simulatedPlayer = simulatedPlayer;
      this.localPlayer = localPlayer;
      this.sourcePlayer = sourcePlayer;
      this.world = world;
   }

   public void tick() {
      this.tickIfPlayerActive();
   }

   private void travelGliding() {
      Vec3d motion = this.simulatedPlayer.getVelocity();
      this.simulatedPlayer.setVelocity(this.applyGlidingPhysics(motion));
      this.moveEntity(MovementType.SELF, this.simulatedPlayer.getVelocity());
   }

   private void updateMovementAndSprinting() {
      if (this.sprintToggleTimer > 0) {
         this.sprintToggleTimer--;
      }

      boolean wasSneaking = this.sneakInput;
      boolean hadEnoughForwardInput = this.hasEnoughForwardInput();
      this.updateMovementInput();
      if (this.shouldCancelSprintForMovementState()) {
         this.simulatedPlayer.setSprinting(false);
      }

      if (this.shouldSlowMovementInput()) {
         float slowdownFactor = (float)this.simulatedPlayer.getAttributeValue(EntityAttributes.SNEAKING_SPEED);
         this.moveStrafe *= slowdownFactor;
         this.moveForward *= slowdownFactor;
      }

      if (!this.simulatedPlayer.noClip) {
         double positionX = this.simulatedPlayer.getX();
         double positionZ = this.simulatedPlayer.getZ();
         double collisionOffset = this.simulatedPlayer.getWidth() * 0.35;
         this.pushOutOfBlocks(positionX - collisionOffset, positionZ + collisionOffset);
         this.pushOutOfBlocks(positionX - collisionOffset, positionZ - collisionOffset);
         this.pushOutOfBlocks(positionX + collisionOffset, positionZ - collisionOffset);
         this.pushOutOfBlocks(positionX + collisionOffset, positionZ + collisionOffset);
      }

      if (wasSneaking) {
         this.sprintToggleTimer = 0;
      } else {
         boolean onGround = this.simulatedPlayer.hasVehicle() ? this.simulatedPlayer.getVehicle().isOnGround() : this.simulatedPlayer.isOnGround();
         if ((onGround || this.isSwimming()) && !hadEnoughForwardInput && this.canStartSprinting()) {
            if (this.sprintToggleTimer <= 0 && !this.sprintKeyDown) {
               this.sprintToggleTimer = 7;
            } else {
               this.simulatedPlayer.setSprinting(true);
            }
         }
      }

      if ((!this.simulatedPlayer.isTouchingWater() || this.isSwimming()) && this.canStartSprinting() && this.sprintKeyDown) {
         this.simulatedPlayer.setSprinting(true);
      }

      if (this.simulatedPlayer.isSprinting()) {
         boolean lacksForwardInput = !this.hasForwardInput() || !this.hasEnoughFoodToSprint();
         boolean shouldStopSprinting = lacksForwardInput
            || this.simulatedPlayer.horizontalCollision && !this.simulatedPlayer.collidedSoftly
            || this.simulatedPlayer.isTouchingWater() && !this.isSwimming();
         if (this.simulatedPlayer.isSwimming()) {
            if (!this.simulatedPlayer.isOnGround() && !this.sneakKeyDown && lacksForwardInput || !this.simulatedPlayer.isTouchingWater()) {
               this.simulatedPlayer.setSprinting(false);
            }
         } else if (shouldStopSprinting) {
            this.simulatedPlayer.setSprinting(false);
         }
      }

      if (this.simulatedPlayer.isTouchingWater() && this.sneakKeyDown && this.simulatedPlayer.shouldSwimInFluids()) {
         this.applySneakDownwardMotion();
      }

      this.updateLivingMotion();
   }

   private void pushOutOfBlocks(double positionX, double positionZ) {
      BlockPos blockPos = BlockPos.ofFloored(positionX, this.simulatedPlayer.getY(), positionZ);
      if (this.isPositionClear(blockPos)) {
         double localX = positionX - blockPos.getX();
         double localZ = positionZ - blockPos.getZ();
         Direction nearestDirection = null;
         double nearestDistance = Double.MAX_VALUE;
         Direction[] horizontalFacings = new Direction[]{Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH};

         for (Direction direction : horizontalFacings) {
            double axisPosition = direction.getAxis().choose(localX, 0.0, localZ);
            double edgeDistance = direction.getDirection() == Direction.AxisDirection.POSITIVE ? 1.0 - axisPosition : axisPosition;
            if (!(edgeDistance >= nearestDistance) && !this.isPositionClear(blockPos.offset(direction))) {
               nearestDistance = edgeDistance;
               nearestDirection = direction;
            }
         }

         if (nearestDirection != null) {
            Vec3d motion = this.simulatedPlayer.getVelocity();
            if (nearestDirection.getAxis() == Direction.Axis.X) {
               this.simulatedPlayer.setVelocity(0.1 * nearestDirection.getOffsetX(), motion.y, motion.z);
            } else {
               this.simulatedPlayer.setVelocity(motion.x, motion.y, 0.1 * nearestDirection.getOffsetZ());
            }
         }
      }
   }

   private boolean shouldCancelSprintForMovementState() {
      return this.simulatedPlayer.isGliding() || this.hasBlindness() || this.shouldSlowMovementInput() || this.simulatedPlayer.hasVehicle();
   }

   public void applySnapshot(BlockPlacementGraph blockPlacementGraph) {
      this.sprintToggleTimer = blockPlacementGraph.sprintToggleTimer;
      this.moveForward = blockPlacementGraph.moveForward;
      this.moveStrafe = blockPlacementGraph.moveStrafe;
      this.jumpInput = blockPlacementGraph.jumpInput;
      this.sneakInput = blockPlacementGraph.sneakInput;
      this.simulatedPlayer.setPos(blockPlacementGraph.positionX, blockPlacementGraph.positionY, blockPlacementGraph.positionZ);
      this.simulatedPlayer.lastX = blockPlacementGraph.previousPositionX;
      this.simulatedPlayer.lastY = blockPlacementGraph.previousPositionY;
      this.simulatedPlayer.lastZ = blockPlacementGraph.previousPositionZ;
      Vec3d motion = new Vec3d(blockPlacementGraph.motionX, blockPlacementGraph.motionY, blockPlacementGraph.motionZ);
      this.simulatedPlayer.setVelocity(motion);
      this.simulatedPlayer.setYaw(blockPlacementGraph.yaw);
      this.simulatedPlayer.setPitch(blockPlacementGraph.pitch);
      this.simulatedPlayer.lastYaw = blockPlacementGraph.previousYaw;
      this.simulatedPlayer.lastPitch = blockPlacementGraph.previousPitch;
      this.simulatedPlayer.setOnGround(blockPlacementGraph.onGround);
      this.simulatedPlayer.setSneaking(blockPlacementGraph.sneaking);
      this.simulatedPlayer.setSprinting(blockPlacementGraph.sprinting);
      this.living().simon$setJumpingCooldown(blockPlacementGraph.jumpTicks);
      this.simulatedPlayer.setMovementSpeed(blockPlacementGraph.jumpMovementFactor);
      this.simulatedPlayer.setMovementSpeed(blockPlacementGraph.aiMoveSpeed);
      EntityAttributeInstance movementSpeed = this.simulatedPlayer.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
      movementSpeed.clearModifiers();

      for (EntityAttributeModifier modifier : blockPlacementGraph.movementSpeedModifiers) {
         movementSpeed.addTemporaryModifier(modifier);
      }

      this.forwardKeyDown = blockPlacementGraph.forwardKeyDown;
      this.backwardKeyDown = blockPlacementGraph.backwardKeyDown;
      this.leftKeyDown = blockPlacementGraph.leftKeyDown;
      this.rightKeyDown = blockPlacementGraph.rightKeyDown;
      this.sneakKeyDown = blockPlacementGraph.sneakKeyDown;
      this.jumpKeyDown = blockPlacementGraph.jumpKeyDown;
      this.sprintKeyDown = blockPlacementGraph.sprintKeyDown;
   }

   private void swimUp() {
      this.simulatedPlayer.setVelocity(this.simulatedPlayer.getVelocity().add(0.0, 0.04F, 0.0));
   }

   private void simulatePlayerTick() {
      this.tickPlayer();
   }

   public void setInput(boolean forward, boolean backward, boolean left, boolean right, boolean jump, boolean sneak) {
      this.forwardKeyDown = forward;
      this.backwardKeyDown = backward;
      this.leftKeyDown = left;
      this.rightKeyDown = right;
      this.jumpKeyDown = jump;
      this.sneakKeyDown = sneak;
   }

   private boolean isCrouchingOutOfWater() {
      // chat-v4 isVisuallySwimming (Yarn isInSwimmingPose)
      return this.simulatedPlayer.isInSwimmingPose() && !this.simulatedPlayer.isTouchingWater();
   }

   private Vec3d applyGroundMovement(Vec3d movementInput, float slipperiness) {
      this.simulatedPlayer.updateVelocity(this.living().simon$getMovementSpeed(slipperiness), movementInput);
      this.simulatedPlayer.setVelocity(this.living().simon$applyClimbingSpeed(this.simulatedPlayer.getVelocity()));
      this.moveEntity(MovementType.SELF, this.simulatedPlayer.getVelocity());
      Vec3d resultingMotion = this.simulatedPlayer.getVelocity();
      if ((this.simulatedPlayer.horizontalCollision || this.simulatedPlayer.isJumping())
         && (
            this.simulatedPlayer.isClimbing()
               || this.simulatedPlayer.getBlockStateAtPos().isOf(Blocks.POWDER_SNOW) && PowderSnowBlock.canWalkOnPowderSnow(this.simulatedPlayer)
         )) {
         resultingMotion = new Vec3d(resultingMotion.x, 0.2, resultingMotion.z);
      }

      return resultingMotion;
   }

   private void updatePreviousState() {
      this.entity().simon$setStateAtPos(null);
      this.simulatedPlayer.wasInPowderSnow = this.simulatedPlayer.inPowderSnow;
      this.simulatedPlayer.inPowderSnow = false;
      this.entity().simon$updateWaterState();
      this.entity().simon$updateSubmergedInWaterState();
      this.simulatedPlayer.updateSwimming();
      if (this.simulatedPlayer.isInLava()) {
         this.simulatedPlayer.fallDistance = (float)this.simulatedPlayer.fallDistance * 0.5F;
      }

      this.simulatedPlayer.attemptTickInVoid();
   }

   private float getMovementSpeedAttribute() {
      return (float)this.simulatedPlayer.getAttributeValue(EntityAttributes.MOVEMENT_SPEED);
   }

   private void travelInFluid(Vec3d movementInput) {
      boolean descending = this.simulatedPlayer.getVelocity().y <= 0.0;
      double previousY = this.simulatedPlayer.getY();
      double gravity = this.living().simon$getEffectiveGravity();
      if (this.simulatedPlayer.isTouchingWater()) {
         float waterDrag = this.simulatedPlayer.isSprinting() ? 0.9F : this.living().simon$getBaseWaterMovementSpeedMultiplier();
         float waterAcceleration = 0.02F;
         float fluidEfficiency = (float)this.simulatedPlayer.getAttributeValue(EntityAttributes.WATER_MOVEMENT_EFFICIENCY);
         if (!this.simulatedPlayer.isOnGround()) {
            fluidEfficiency *= 0.5F;
         }

         if (fluidEfficiency > 0.0F) {
            waterDrag += (0.54600006F - waterDrag) * fluidEfficiency;
            waterAcceleration += (this.getMovementSpeedAttribute() - waterAcceleration) * fluidEfficiency;
         }

         if (this.simulatedPlayer.hasStatusEffect(StatusEffects.DOLPHINS_GRACE)) {
            waterDrag = 0.96F;
         }

         this.simulatedPlayer.updateVelocity(waterAcceleration, movementInput);
         this.moveEntity(MovementType.SELF, this.simulatedPlayer.getVelocity());
         Vec3d motion = this.simulatedPlayer.getVelocity();
         if (this.simulatedPlayer.horizontalCollision && this.simulatedPlayer.isClimbing()) {
            motion = new Vec3d(motion.x, 0.2, motion.z);
         }

         motion = motion.multiply(waterDrag, 0.8F, waterDrag);
         this.simulatedPlayer.setVelocity(this.simulatedPlayer.applyFluidMovingSpeed(gravity, descending, motion));
      } else {
         this.simulatedPlayer.updateVelocity(0.02F, movementInput);
         this.moveEntity(MovementType.SELF, this.simulatedPlayer.getVelocity());
         if (this.simulatedPlayer.getFluidHeight(FluidTags.LAVA) <= this.getFluidJumpThreshold()) {
            this.simulatedPlayer.setVelocity(this.simulatedPlayer.getVelocity().multiply(0.5, 0.8F, 0.5));
            Vec3d adjustedMotion = this.simulatedPlayer.applyFluidMovingSpeed(gravity, descending, this.simulatedPlayer.getVelocity());
            this.simulatedPlayer.setVelocity(adjustedMotion);
         } else {
            this.simulatedPlayer.setVelocity(this.simulatedPlayer.getVelocity().multiply(0.5));
         }

         if (gravity != 0.0) {
            this.simulatedPlayer.setVelocity(this.simulatedPlayer.getVelocity().add(0.0, -gravity / 4.0, 0.0));
         }
      }

      Vec3d motion = this.simulatedPlayer.getVelocity();
      if (this.simulatedPlayer.horizontalCollision
         && this.simulatedPlayer.doesNotCollide(motion.x, motion.y + 0.6F - this.simulatedPlayer.getY() + previousY, motion.z)) {
         this.simulatedPlayer.setVelocity(motion.x, 0.3F, motion.z);
      }
   }

   private boolean shouldSlowMovementInput() {
      // chat-v4 P(): MCP isSneaking (the sneaking flag)
      return this.simulatedPlayer.isSneaking() || this.isCrouchingOutOfWater();
   }

   private void tickPlayer() {
      this.simulatedPlayer.noClip = false;
      if (this.simulatedPlayer.isSpectator() || this.simulatedPlayer.hasVehicle()) {
         this.simulatedPlayer.setOnGround(false);
      }

      this.player().simon$updateWaterSubmersionState();
      this.updatePlayer();
      double clampedX = MathHelper.clamp(this.simulatedPlayer.getX(), -2.9999999E7, 2.9999999E7);
      double clampedZ = MathHelper.clamp(this.simulatedPlayer.getZ(), -2.9999999E7, 2.9999999E7);
      if (clampedX != this.simulatedPlayer.getX() || clampedZ != this.simulatedPlayer.getZ()) {
         this.simulatedPlayer.setPosition(clampedX, this.simulatedPlayer.getY(), clampedZ);
      }

      this.player().simon$updatePose();
   }

   private Vec3d applyGlidingPhysics(Vec3d motion) {
      Vec3d lookVector = this.simulatedPlayer.getRotationVector();
      float pitchRadians = this.simulatedPlayer.getPitch() * (float) (Math.PI / 180.0);
      double horizontalLookLength = lookVector.horizontalLength();
      double horizontalMotionLength = motion.horizontalLength();
      double gravity = this.living().simon$getEffectiveGravity();
      double pitchFactor = MathHelper.square(Math.cos(pitchRadians));
      motion = motion.add(0.0, gravity * (-1.0 + pitchFactor * 0.75), 0.0);
      if (motion.y < 0.0 && horizontalLookLength > 0.0) {
         double diveLift = motion.y * -0.1 * pitchFactor;
         motion = motion.add(lookVector.x * diveLift / horizontalLookLength, diveLift, lookVector.z * diveLift / horizontalLookLength);
      }

      if (pitchRadians < 0.0F && horizontalLookLength > 0.0) {
         double climbLift = horizontalMotionLength * -MathHelper.sin(pitchRadians) * 0.04;
         motion = motion.add(-lookVector.x * climbLift / horizontalLookLength, climbLift * 3.2, -lookVector.z * climbLift / horizontalLookLength);
      }

      if (horizontalLookLength > 0.0) {
         motion = motion.add(
            (lookVector.x / horizontalLookLength * horizontalMotionLength - motion.x) * 0.1,
            0.0,
            (lookVector.z / horizontalLookLength * horizontalMotionLength - motion.z) * 0.1
         );
      }

      return motion.multiply(0.99F, 0.98F, 0.99F);
   }

   private boolean hasForwardInput() {
      return this.moveForward > 1.0E-5F;
   }

   /** chat-v4 World.M(entity, box) = collidesWithSuffocatingBlock (Yarn CollisionView.canCollide). */
   private boolean isPositionClear(BlockPos blockPos) {
      Box playerBounds = this.simulatedPlayer.getBoundingBox();
      Box blockColumn = new Box(blockPos.getX(), playerBounds.minY, blockPos.getZ(), blockPos.getX() + 1.0, playerBounds.maxY, blockPos.getZ() + 1.0)
         .contract(1.0E-7);
      return this.world.canCollide(this.simulatedPlayer, blockColumn);
   }

   private static float getAxisInput(boolean positive, boolean negative) {
      if (positive == negative) {
         return 0.0F;
      } else {
         return positive ? 1.0F : -1.0F;
      }
   }

   private void updateMovementPhysics() {
      if (this.living().simon$getJumpingCooldown() > 0) {
         this.living().simon$setJumpingCooldown(this.living().simon$getJumpingCooldown() - 1);
      }

      Vec3d motion = this.simulatedPlayer.getVelocity();
      double motionX = Math.abs(motion.x) < 0.003 ? 0.0 : motion.x;
      double motionY = Math.abs(motion.y) < 0.003 ? 0.0 : motion.y;
      double motionZ = Math.abs(motion.z) < 0.003 ? 0.0 : motion.z;
      this.simulatedPlayer.setVelocity(motionX, motionY, motionZ);
      if (this.living().simon$isImmobile()) {
         this.simulatedPlayer.setJumping(false);
         this.simulatedPlayer.sidewaysSpeed = 0.0F;
         this.simulatedPlayer.forwardSpeed = 0.0F;
      } else {
         this.applyMovementInputToPlayer();
      }

      if (this.simulatedPlayer.isJumping() && this.simulatedPlayer.shouldSwimInFluids()) {
         double fluidHeight = this.simulatedPlayer.isInLava()
            ? this.simulatedPlayer.getFluidHeight(FluidTags.LAVA)
            : this.simulatedPlayer.getFluidHeight(FluidTags.WATER);
         boolean submergedInWater = this.simulatedPlayer.isTouchingWater() && fluidHeight > 0.0;
         double jumpThreshold = this.getFluidJumpThreshold();
         if (!submergedInWater || this.simulatedPlayer.isOnGround() && fluidHeight <= jumpThreshold) {
            if (!this.simulatedPlayer.isInLava() || this.simulatedPlayer.isOnGround() && fluidHeight <= jumpThreshold) {
               if ((this.simulatedPlayer.isOnGround() || submergedInWater && fluidHeight <= jumpThreshold) && this.living().simon$getJumpingCooldown() == 0) {
                  this.simulatedPlayer.jump();
                  this.living().simon$setJumpingCooldown(10);
               }
            } else {
               this.swimUp();
            }
         } else {
            this.swimUp();
         }
      } else {
         this.living().simon$setJumpingCooldown(0);
      }

      this.simulatedPlayer.sidewaysSpeed = this.simulatedPlayer.sidewaysSpeed * 0.98F;
      this.simulatedPlayer.forwardSpeed = this.simulatedPlayer.forwardSpeed * 0.98F;
      Vec3d movementInput = new Vec3d(this.simulatedPlayer.sidewaysSpeed, 0.0, this.simulatedPlayer.forwardSpeed);
      this.travelWithFlightHandling(movementInput);
      this.living().simon$removePowderSnowSlow();
      this.living().simon$addPowderSnowSlowIfNeeded();
      this.pushNearbyEntities();
   }

   private boolean hasEnoughForwardInput() {
      return this.isSwimming() ? this.hasForwardInput() : this.moveForward >= 0.8F;
   }

   private void updateLivingMotion() {
      this.updateMovementPhysics();
      this.simulatedPlayer.setMovementSpeed((float)this.simulatedPlayer.getAttributeValue(EntityAttributes.MOVEMENT_SPEED));
   }

   private void travelOnGround(Vec3d movementInput) {
      BlockPos groundPos = this.simulatedPlayer.getVelocityAffectingPos();
      float slipperiness = this.simulatedPlayer.isOnGround() ? this.world.getBlockState(groundPos).getBlock().getSlipperiness() : 1.0F;
      float horizontalDrag = slipperiness * 0.91F;
      Vec3d resultingMotion = this.applyGroundMovement(movementInput, slipperiness);
      double verticalMotion = resultingMotion.y;
      if (this.simulatedPlayer.hasStatusEffect(StatusEffects.LEVITATION)) {
         StatusEffectInstance levitation = this.simulatedPlayer.getStatusEffect(StatusEffects.LEVITATION);
         verticalMotion += (0.05 * (levitation.getAmplifier() + 1) - resultingMotion.y) * 0.2;
      } else {
         verticalMotion -= this.living().simon$getEffectiveGravity();
      }

      // chat-v4 shouldDiscardFriction (Yarn hasNoDrag)
      if (this.simulatedPlayer.hasNoDrag()) {
         this.simulatedPlayer.setVelocity(resultingMotion.x, verticalMotion, resultingMotion.z);
      } else {
         this.simulatedPlayer.setVelocity(resultingMotion.x * horizontalDrag, verticalMotion * 0.98F, resultingMotion.z * horizontalDrag);
      }
   }

   private boolean hasEnoughFoodToSprint() {
      return this.simulatedPlayer.hasVehicle()
         || this.simulatedPlayer.getHungerManager().getFoodLevel() > 6.0F
         || this.simulatedPlayer.getAbilities().allowFlying;
   }

   public void initialize() {
      this.sprintToggleTimer = ((dev.koth.mixin.SimonClientPlayerAccessor)this.localPlayer).simon$getTicksLeftToDoubleTapSprint();
      EntityAttributeInstance sourceMovementSpeed = this.sourcePlayer.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
      EntityAttributeInstance simulatedMovementSpeed = this.simulatedPlayer.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
      simulatedMovementSpeed.clearModifiers();

      for (EntityAttributeModifier modifier : sourceMovementSpeed.getModifiers()) {
         simulatedMovementSpeed.addTemporaryModifier(modifier);
      }
   }

   private void moveEntity(MovementType moverType, Vec3d requestedMovement) {
      if (this.simulatedPlayer.noClip) {
         this.simulatedPlayer
            .setPosition(
               this.simulatedPlayer.getX() + requestedMovement.x,
               this.simulatedPlayer.getY() + requestedMovement.y,
               this.simulatedPlayer.getZ() + requestedMovement.z
            );
      } else {
         if (moverType == MovementType.PISTON) {
            requestedMovement = this.entity().simon$adjustMovementForPiston(requestedMovement);
            if (requestedMovement.equals(Vec3d.ZERO)) {
               return;
            }
         }

         if (this.entity().simon$getMovementMultiplier().lengthSquared() > 1.0E-7) {
            requestedMovement = requestedMovement.multiply(this.entity().simon$getMovementMultiplier());
            this.entity().simon$setMovementMultiplier(Vec3d.ZERO);
            this.simulatedPlayer.setVelocity(Vec3d.ZERO);
         }

         requestedMovement = this.entity().simon$adjustMovementForSneaking(requestedMovement, moverType);
         Vec3d adjustedMovement = this.entity().simon$adjustMovementForCollisions(requestedMovement);
         double adjustedLengthSquared = adjustedMovement.lengthSquared();
         if (adjustedLengthSquared > 1.0E-7 || requestedMovement.lengthSquared() - adjustedLengthSquared < 1.0E-7) {
            if (this.simulatedPlayer.fallDistance != 0.0F && adjustedLengthSquared >= 1.0) {
               BlockHitResult rayTrace = this.world
                  .raycast(
                     new RaycastContext(
                        this.simulatedPlayer.getEntityPos(),
                        this.simulatedPlayer.getEntityPos().add(adjustedMovement),
                        RaycastContext.ShapeType.FALLDAMAGE_RESETTING,
                        RaycastContext.FluidHandling.WATER,
                        this.simulatedPlayer
                     )
                  );
               if (rayTrace.getType() != HitResult.Type.MISS) {
                  this.simulatedPlayer.fallDistance = 0.0F;
               }
            }

            this.simulatedPlayer
               .setPosition(
                  this.simulatedPlayer.getX() + adjustedMovement.x,
                  this.simulatedPlayer.getY() + adjustedMovement.y,
                  this.simulatedPlayer.getZ() + adjustedMovement.z
               );
         }

         boolean collidedX = !MathHelper.approximatelyEquals(requestedMovement.x, adjustedMovement.x);
         boolean collidedZ = !MathHelper.approximatelyEquals(requestedMovement.z, adjustedMovement.z);
         this.simulatedPlayer.horizontalCollision = collidedX || collidedZ;
         if (Math.abs(requestedMovement.y) > 0.0) {
            this.simulatedPlayer.verticalCollision = requestedMovement.y != adjustedMovement.y;
            this.simulatedPlayer.groundCollision = this.simulatedPlayer.verticalCollision && requestedMovement.y < 0.0;
            this.simulatedPlayer.setMovement(this.simulatedPlayer.groundCollision, this.simulatedPlayer.horizontalCollision, adjustedMovement);
         }

         this.simulatedPlayer.collidedSoftly = this.simulatedPlayer.horizontalCollision && this.isMovingToward(adjustedMovement);
         if (this.simulatedPlayer.horizontalCollision) {
            Vec3d motion = this.simulatedPlayer.getVelocity();
            this.simulatedPlayer.setVelocity(collidedX ? 0.0 : motion.x, motion.y, collidedZ ? 0.0 : motion.z);
         }

         BlockPos landingPos = this.simulatedPlayer.getLandingPos();
         Block landingBlock = this.world.getBlockState(landingPos).getBlock();
         if (requestedMovement.y != adjustedMovement.y) {
            landingBlock.onEntityLand(this.world, this.simulatedPlayer);
         }

         float velocityMultiplier = this.entity().simon$getVelocityMultiplier();
         this.simulatedPlayer.setVelocity(this.simulatedPlayer.getVelocity().multiply(velocityMultiplier, 1.0, velocityMultiplier));
      }
   }

   private double getFluidJumpThreshold() {
      return this.simulatedPlayer.getStandingEyeHeight() < 0.4 ? 0.0 : 0.4;
   }

   private void travel(Vec3d movementInput) {
      FluidState fluidState = this.world.getFluidState(this.simulatedPlayer.getBlockPos());
      if ((this.simulatedPlayer.isTouchingWater() || this.simulatedPlayer.isInLava())
         && this.simulatedPlayer.shouldSwimInFluids()
         && !this.simulatedPlayer.canWalkOnFluid(fluidState)) {
         this.travelInFluid(movementInput);
      } else if (this.simulatedPlayer.isGliding()) {
         this.travelGliding();
      } else {
         this.travelOnGround(movementInput);
      }
   }

   private void updatePlayer() {
      this.updatePreviousState();
      if (!this.simulatedPlayer.isRemoved()) {
         this.updateMovementAndSprinting();
      }

      if (this.simulatedPlayer.isGliding()) {
      }

      if (this.simulatedPlayer.isSleeping()) {
         this.simulatedPlayer.setPitch(0.0F);
      }

      // chat-v4 appliedScale / refreshDimensions: 1.21.11 LivingEntity keeps no applied-scale field to compare with
   }

   private boolean canStartSprinting() {
      return !this.simulatedPlayer.isSprinting()
         && this.hasEnoughForwardInput()
         && this.hasEnoughFoodToSprint()
         && !this.hasBlindness()
         && !this.simulatedPlayer.hasVehicle()
         && !this.simulatedPlayer.isGliding()
         && (!this.shouldSlowMovementInput() || this.isSwimming());
   }

   private void pushNearbyEntities() {
      List<Entity> nearbyEntities = this.world
         .getOtherEntities(this.simulatedPlayer, this.simulatedPlayer.getBoundingBox(), EntityPredicates.canBePushedBy(this.localPlayer));
      if (!nearbyEntities.isEmpty()) {
         for (Entity entityObject : nearbyEntities) {
            if (!(entityObject instanceof ClientPlayerEntity) && entityObject != this.simulatedPlayer && entityObject != this.sourcePlayer) {
               this.living().simon$pushAway(entityObject);
            }
         }
      }
   }

   private boolean hasBlindness() {
      return this.simulatedPlayer.hasStatusEffect(StatusEffects.BLINDNESS);
   }

   private void travelWithFlightHandling(Vec3d movementInput) {
      if (this.simulatedPlayer.hasVehicle()) {
         this.travel(movementInput);
      } else {
         if (this.simulatedPlayer.isSwimming()) {
            double targetVerticalMotion = this.simulatedPlayer.getRotationVector().y;
            double interpolationRate = targetVerticalMotion < -0.2 ? 0.085 : 0.06;
            BlockPos headBlock = BlockPos.ofFloored(this.simulatedPlayer.getX(), this.simulatedPlayer.getY() + 0.9, this.simulatedPlayer.getZ());
            if (targetVerticalMotion <= 0.0 || this.simulatedPlayer.isJumping() || !this.world.getFluidState(headBlock).isEmpty()) {
               Vec3d motion = this.simulatedPlayer.getVelocity();
               this.simulatedPlayer.setVelocity(motion.add(0.0, (targetVerticalMotion - motion.y) * interpolationRate, 0.0));
            }
         }

         if (this.simulatedPlayer.getAbilities().flying) {
            double previousVerticalMotion = this.simulatedPlayer.getVelocity().y;
            this.travel(movementInput);
            this.simulatedPlayer.setVelocity(this.simulatedPlayer.getVelocity().withAxis(Direction.Axis.Y, previousVerticalMotion * 0.6));
         } else {
            this.travel(movementInput);
         }
      }
   }

   public PlayerEntity getSimulatedPlayer() {
      return this.simulatedPlayer;
   }
}
