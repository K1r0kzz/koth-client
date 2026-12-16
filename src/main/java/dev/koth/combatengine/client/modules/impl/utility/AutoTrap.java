package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HotbarKeyEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.input.UseKeyEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.movement.MovementPacketEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.LatencyTracker;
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
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.RegistryListSetting;
import dev.koth.combatengine.client.utils.Rotation;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.placement.FilteredPlacementSearch;
import dev.koth.combatengine.client.utils.placement.NearestPlacementSearch;
import dev.koth.combatengine.client.utils.placement.PlacementBounds;
import dev.koth.combatengine.client.utils.placement.PlacementFilter;
import dev.koth.combatengine.client.utils.placement.PlacementSearch;
import dev.koth.combatengine.client.utils.placement.PlacementTarget;
import dev.koth.combatengine.client.utils.placement.PlacementTargets;
import dev.koth.combatengine.client.utils.placement.PlacementWorldQueries;
import dev.koth.combatengine.client.utils.simulation.PlayerPrediction;
import dev.koth.combatengine.client.utils.simulation.SimulatedPlayer;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult.Success;
import net.minecraft.util.ActionResult.SwingSource;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public class AutoTrap extends Module {
   private static final float ROTATION_SPEED = 200.0F;
   private static final float UNUSED_FLOAT_CONSTANT = 1.7F;
   private static final double TARGET_RANGE_PADDING = 2.0;
   private static final int COMPLETION_GRACE_TICKS = 2;
   private static final double TARGET_PREDICTION_EXTRA_TICKS = 4.0;
   private static final double MINIMUM_PREDICTED_MOVEMENT_SQUARED = 0.01;
   private static final int MAX_BELOW_EYE_WITHOUT_PRIMARY = 2;
   private static final double STATIONARY_DISTANCE_SQUARED = 9.0E-4;
   private static final double GRAVITY = 0.08;
   private static final double VERTICAL_DRAG = 0.98;
   private static final double JUMP_VELOCITY = 0.42;
   private static final double PREDICTION_BASE_TICKS = 4.0;
   private static final CharSequence modeOption2 = CatalogText.literal("Block");
   private static final CharSequence modeOption = CatalogText.literal("Walls");
   private static ChoiceSetting mode;
   private static RegistryListSetting<Block> blocks = new AutoTrapBlockSelectionSetting(
      CatalogText.literal("Blocks"), () -> Registries.BLOCK, () -> mode, () -> modeOption2
   );
   private static BooleanSetting silentRotations;
   private static BooleanSetting onlyStationary;
   private static IntSetting placeDelay;
   private PlacementSearch fullBlockSearch;
   private PlacementSearch wallSearch;
   private LivingEntity target;
   private TrapPlacementPlan primaryPlacement;
   private TrapPlacementPlan secondaryPlacement;
   private TrapPlacementPlan pendingPlacement;
   private TrapPlacementPlan lastPlacement;
   private Set<BlockPos> candidatePositions;
   private int placementCooldownTicks;
   private boolean disablePending;
   private boolean jumpRequested;
   private boolean trapComplete;
   private BlockHitResult pendingInteractionHit;
   private int completionTicks;

   public AutoTrap() {
      super(new ModuleInfo(CatalogText.literal("Auto Trap"), CatalogText.literal("Automatically surrounds targets with blocks"), ModuleCategory.UTILITY));
   }

   @Override
   public void postInitialize() {
      this.fullBlockSearch = new FilteredPlacementSearch(AutoTrap::matchesTrapBlock);
      this.wallSearch = new NearestPlacementSearch();
      this.candidatePositions = Set.of();
      blocks.description(CatalogText.literal("Full blocks to trap with. An empty selection allows every full block"));
      onlyStationary.description(CatalogText.literal("Only traps targets that are standing still or stuck in a cobweb"));
      placeDelay.tooltip("Timing");
   }

   private PlacementSearch placementSearch() {
      return mode.isSelected(modeOption2) ? this.fullBlockSearch : this.wallSearch;
   }

   private static boolean matchesTrapBlock(ItemStack stack) {
      if (stack.getItem() instanceof BlockItem item) {
         Block block = item.getBlock();
         return !block.getDefaultState().isFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN)
            ? false
            : blocks.getSelectedCount() == 0 || blocks.isEntrySelected(block);
      } else {
         return false;
      }
   }

   @Override
   public void onEnable() {
      this.target = null;
      this.primaryPlacement = null;
      this.secondaryPlacement = null;
      this.pendingPlacement = null;
      this.lastPlacement = null;
      this.candidatePositions = Set.of();
      this.placementCooldownTicks = 0;
      this.disablePending = false;
      this.jumpRequested = false;
      this.trapComplete = false;
      this.completionTicks = 0;
      this.pendingInteractionHit = null;
      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.target = null;
      this.primaryPlacement = null;
      this.secondaryPlacement = null;
      this.pendingPlacement = null;
      this.lastPlacement = null;
      this.jumpRequested = false;
      DeferredActionQueue.finish(this, true);
      if (silentRotations.getValue() && this.rotations().isOwnedBy(this)) {
         this.disablePending = true;
      } else {
         this.disablePending = false;
         this.rotations().cancel(this);
         super.onDisable();
      }
   }

   @Subscribe
   private void onTick(ClientTickEvent event) {
      if (this.placementCooldownTicks > 0) {
         this.placementCooldownTicks--;
      }

      this.jumpRequested = false;
      if (!this.disablePending) {
         if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
            this.updatePlan();
            this.completionTicks = this.trapComplete ? this.completionTicks + 1 : 0;
            if (this.completionTicks > 2 + LatencyTracker.milliseconds() / 50) {
               this.setEnabled(false);
            }
         }
      }
   }

   private void updatePlan() {
      if (!this.isCurrentTargetValid(this.target)) {
         this.target = this.findTarget();
      }

      if (this.target == null) {
         this.primaryPlacement = null;
         this.trapComplete = false;
      } else {
         this.trapComplete = this.placementSearch().plan(this.target, Vec3d.ZERO).isEmpty();
         if (this.trapComplete) {
            this.primaryPlacement = null;
         } else if (!isStationaryTarget(this.target)) {
            this.primaryPlacement = null;
            this.secondaryPlacement = null;
         } else {
            Vec3d displacement = predictHorizontalOffset(this.target, 4.0);
            List<PlacementFilter> plan = displacement.horizontalLengthSquared() > 0.01
               ? this.placementSearch().planPredicted(this.target, displacement)
               : this.placementSearch().plan(this.target, Vec3d.ZERO);
            this.primaryPlacement = this.choosePlacement(plan, null);
            this.candidatePositions = plan.stream().map(PlacementFilter::position).collect(Collectors.toSet());
            this.secondaryPlacement = this.primaryPlacement == null ? null : this.choosePlacement(plan, this.primaryPlacement.target().position());
            if (this.secondaryPlacement == null && this.primaryPlacement != null) {
               this.secondaryPlacement = this.placementAbove(this.primaryPlacement, this.candidatePositions);
            }

            this.jumpRequested = this.hasPlacementAboveEye(plan) && (this.primaryPlacement != null || this.countPlacementsBelowEye(plan) <= 2);
         }
      }
   }

   @Subscribe
   private void onPlayerInput(PlayerInputEvent event) {
      if (this.jumpRequested && !this.isOutsideWorld() && client.player.isOnGround()) {
         event.jump = true;
      }
   }

   @Subscribe
   private void onMouseMovement(MouseMovementEvent.Post event) {
      if (this.disablePending) {
         this.finishDeferredDisable();
      } else if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         TrapPlacementPlan first = this.primaryPlacement;
         if (first != null && !PlacementWorldQueries.isReplaceable(first.target().position())) {
            this.updatePlan();
            first = this.primaryPlacement;
         }

         if (first == null) {
            this.pendingPlacement = null;
            this.releaseOrCancelRotation();
         } else {
            this.pendingPlacement = this.secondaryPlacement != null && samePosition(first, this.lastPlacement) ? this.secondaryPlacement : first;
            Vec3d point = this.pendingPlacement.target().hitResult().getPos().subtract(this.predictionVelocity());
            if (!this.rotations()
               .aim(
                  this,
                  RotationPriority.HIGH,
                  point,
                  RotationSettings.uniform(silentRotations.getValue() ? RotationVisibility.SILENT : RotationVisibility.VISIBLE, AimTransition.SNAP, 200.0F)
               )) {
               this.pendingPlacement = null;
               this.releaseOrCancelRotation();
            }
         }
      } else {
         this.rotations().beginReturn(this);
      }
   }

   private void releaseOrCancelRotation() {
      if (silentRotations.getValue()) {
         this.rotations().beginReturn(this);
      } else {
         this.rotations().cancel(this);
      }
   }

   @Subscribe
   private void onHotbarKey(HotbarKeyEvent event) {
      TrapPlacementPlan first = this.primaryPlacement;
      if (first != null && !this.isOutsideWorld() && !this.disablePending && event.slot == first.hotbarSlot()) {
         if (DeferredActionQueue.selectedSlot() != first.hotbarSlot()) {
            if (DeferredActionQueue.ensureSelected(this, first.hotbarSlot(), -1, true)) {
               event.addClick();
            }
         }
      }
   }

   @Subscribe
   private void onUseKey(UseKeyEvent event) {
      TrapPlacementPlan plan = this.lastPlacement;
      if (plan != null && !this.isOutsideWorld() && !this.disablePending && MinecraftRenderState.getScreen() == null) {
         if (this.placementCooldownTicks <= 0 && !event.hasClicks()) {
            if (plan.itemFilter().test(client.player.getMainHandStack()) && this.isStillValid(plan)) {
               if (this.rotations().isRotationReady()) {
                  BlockHitResult hit = this.interactionHit(plan);
                  if (hit != null) {
                     this.pendingInteractionHit = hit;
                     this.placementCooldownTicks = placeDelay.getValue();
                     this.rotations().acknowledgeRotation();
                  }
               }
            }
         }
      }
   }

   @Subscribe
   private void onMovementPacket(MovementPacketEvent.Pre event) {
      BlockHitResult hit = this.pendingInteractionHit;
      this.pendingInteractionHit = null;
      this.lastPlacement = this.pendingPlacement;
      if (hit != null && !this.isOutsideWorld()) {
         if (client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND, hit) instanceof Success success
            && success.swingSource() == SwingSource.CLIENT) {
            client.player.swingHand(Hand.MAIN_HAND);
         }
      }
   }

   private TrapPlacementPlan placementAbove(TrapPlacementPlan first, Set<BlockPos> positions) {
      BlockPos base = first.target().position();
      BlockPos above = base.up();
      if (positions.contains(above) && PlacementWorldQueries.isReplaceable(above)) {
         Vec3d point = Vec3d.ofCenter(base).add(0.0, 0.5, 0.0);
         Vec3d eye = client.player.getEyePos();
         if (!(eye.y < point.y) && !(eye.squaredDistanceTo(point) > MathHelper.square(client.player.getBlockInteractionRange()))) {
            BlockHitResult hit = new BlockHitResult(point, Direction.UP, base, false);
            return new TrapPlacementPlan(new PlacementTarget(above, hit), first.itemFilter(), first.hotbarSlot(), false);
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private boolean isStillValid(TrapPlacementPlan plan) {
      BlockPos position = plan.target().position();
      return this.candidatePositions.contains(position) && PlacementWorldQueries.isReplaceable(position)
         ? PlacementWorldQueries.canPlaceStack(client.player.getMainHandStack(), plan.target().hitResult()) || this.isClearOnArrival(position)
         : false;
   }

   private static boolean samePosition(TrapPlacementPlan first, TrapPlacementPlan second) {
      return second != null && first.target().position().equals(second.target().position());
   }

   private BlockHitResult interactionHit(TrapPlacementPlan plan) {
      Rotation rotation = this.rotations().serverRotation();
      if (rotation == null) {
         return null;
      } else {
         BlockHitResult expected = plan.target().hitResult();
         Vec3d eye = client.player.getCameraPosVec(1.0F);
         Vec3d end = eye.add(rotationVector(rotation.yaw(), rotation.pitch()).multiply(client.player.getBlockInteractionRange()));
         if (plan.ignoreInterveningBlocks()) {
            return new Box(expected.getBlockPos()).expand(1.0E-4).raycast(eye, end).isPresent() ? expected : null;
         } else {
            BlockHitResult actual = client.world.raycast(new RaycastContext(eye, end, ShapeType.OUTLINE, FluidHandling.NONE, client.player));
            return actual != null
                  && actual.getType() == Type.BLOCK
                  && actual.getBlockPos().equals(expected.getBlockPos())
                  && actual.getSide() == expected.getSide()
               ? actual
               : null;
         }
      }
   }

   private TrapPlacementPlan choosePlacement(List<PlacementFilter> candidates, BlockPos excluded) {
      TrapPlacementPlan visible = this.choosePlacement(candidates, excluded, true);
      return visible != null ? visible : this.choosePlacement(candidates, excluded, false);
   }

   private TrapPlacementPlan choosePlacement(List<PlacementFilter> candidates, BlockPos excluded, boolean requireVisible) {
      Vec3d eye = client.player.getEyePos();
      double reachSquared = MathHelper.square(client.player.getBlockInteractionRange());

      for (PlacementFilter candidate : candidates) {
         if (!candidate.position().equals(excluded)) {
            int slot = InventoryItems.findStackInHotbar(candidate.acceptsStack());
            if (slot != -1) {
               PlacementTarget placement = PlacementTargets.find(candidate.position(), requireVisible, this.placementSearch().allowsPartialSupport(), true);
               if (placement != null
                  && !(eye.squaredDistanceTo(placement.hitResult().getPos()) > reachSquared)
                  && (
                     PlacementWorldQueries.canPlaceStack(client.player.getInventory().getStack(slot), placement.hitResult())
                        || this.isClearOnArrival(candidate.position())
                  )) {
                  return new TrapPlacementPlan(placement, candidate.acceptsStack(), slot, !requireVisible);
               }
            }
         }
      }

      return null;
   }

   private boolean isClearOnArrival(BlockPos position) {
      Box block = new Box(position);
      return !this.target.getBoundingBox().intersects(block) && !predictedVerticalBounds(this.target).intersects(block)
         ? client.world.getOtherEntities(this.target, block, entity -> entity.intersectionChecked).isEmpty()
         : false;
   }

   private static Box predictedVerticalBounds(LivingEntity entity) {
      int ticks = (int)Math.round(4.0 + LatencyTracker.milliseconds() / 50.0);
      double floor = PlacementBounds.around(entity, Vec3d.ZERO, PlacementWorldQueries::isReplaceable).minY();
      double y = entity.getY();
      double velocityY = entity.getY() - entity.lastY;

      for (int tick = 0; tick < ticks; tick++) {
         velocityY = (velocityY - 0.08) * 0.98;
         y += velocityY;
         if (y <= floor) {
            y = floor;
            velocityY = 0.0;
         }
      }

      return entity.getBoundingBox().offset(0.0, y - entity.getY(), 0.0);
   }

   private static Vec3d predictHorizontalOffset(LivingEntity entity, double extraTicks) {
      int ticks = (int)Math.round(4.0 + extraTicks + LatencyTracker.milliseconds() / 50.0);
      Vec3d displacement = predictBounds(entity, ticks, !entity.isOnGround()).getCenter().subtract(entity.getBoundingBox().getCenter());
      return new Vec3d(displacement.x, 0.0, displacement.z);
   }

   private static Box predictBounds(LivingEntity entity, int ticks, boolean jump) {
      Vec3d velocity = entity.getEntityPos().subtract(entity.lastX, entity.lastY, entity.lastZ);
      if (entity instanceof PlayerEntity player && client.world != null) {
         try {
            SimulatedPlayer simulation = PlayerPrediction.forWorld(client.world);
            boolean moving = velocity.horizontalLengthSquared() > 9.0E-4;
            float yaw = moving ? (float)Math.toDegrees(Math.atan2(-velocity.x, velocity.z)) : player.getYaw();
            simulation.copyFrom(player, velocity, yaw, 0.0F, moving ? 1.0F : 0.0F, 0.0F, jump);

            for (int tick = 0; tick < ticks; tick++) {
               simulation.tickPrediction();
            }

            return simulation.getBoundingBox();
         } catch (Throwable var9) {
         }
      }

      return entity.getBoundingBox().offset(velocity.x * ticks, 0.0, velocity.z * ticks);
   }

   private Vec3d predictionVelocity() {
      Vec3d velocity = client.player.getVelocity();
      double y = client.player.isOnGround() ? (this.jumpRequested ? 0.42 : 0.0) : velocity.y;
      return new Vec3d(velocity.x, y, velocity.z);
   }

   private boolean hasPlacementAboveEye(List<PlacementFilter> positions) {
      double eyeY = client.player.getEyeY();
      return positions.stream().anyMatch(position -> position.position().getY() > eyeY - 0.03);
   }

   private int countPlacementsBelowEye(List<PlacementFilter> positions) {
      double eyeY = client.player.getEyeY();
      return (int)positions.stream().filter(position -> position.position().getY() <= eyeY - 0.03).count();
   }

   private LivingEntity findTarget() {
      List<LivingEntity> candidates = client.world
         .getEntitiesByClass(
            LivingEntity.class,
            client.player.getBoundingBox().expand(this.targetRange()),
            entity -> entity != client.player && entity.isAlive() && TargetSelection.isValidTarget(entity) && isStationaryTarget(entity)
         );
      LivingEntity closest = candidates.stream().min(Comparator.comparingDouble(client.player::squaredDistanceTo)).orElse(null);
      return TargetSelection.resolveTarget(closest);
   }

   private static boolean isStationaryTarget(LivingEntity entity) {
      if (!onlyStationary.getValue()) {
         return true;
      } else {
         double distance = MathHelper.square(entity.getX() - entity.lastX) + MathHelper.square(entity.getZ() - entity.lastZ);
         return distance < 9.0E-4 || isWebbed(entity);
      }
   }

   private static boolean isWebbed(LivingEntity entity) {
      return BlockPos.stream(entity.getBoundingBox().contract(1.0E-4)).anyMatch(position -> client.world.getBlockState(position).isOf(Blocks.COBWEB));
   }

   private boolean isCurrentTargetValid(LivingEntity entity) {
      return entity != null && entity.isAlive() && client.player.squaredDistanceTo(entity) <= MathHelper.square(this.targetRange());
   }

   private double targetRange() {
      return client.player.getBlockInteractionRange() + 2.0;
   }

   private void finishDeferredDisable() {
      if (!this.rotations().beginReturn(this)) {
         this.disablePending = false;
         super.onDisable();
      }
   }

   private static Vec3d rotationVector(float yaw, float pitch) {
      float pitchRadians = pitch * (float) (Math.PI / 180.0);
      float yawRadians = -yaw * (float) (Math.PI / 180.0);
      float cosineYaw = MathHelper.cos(yawRadians);
      float sineYaw = MathHelper.sin(yawRadians);
      float cosinePitch = MathHelper.cos(pitchRadians);
      float sinePitch = MathHelper.sin(pitchRadians);
      return new Vec3d(sineYaw * cosinePitch, -sinePitch, cosineYaw * cosinePitch);
   }

   public static void appendBootstrapSettings(AutoTrap Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, blocks);
      CatalogSettings.append(Module, silentRotations);
      CatalogSettings.append(Module, onlyStationary);
      CatalogSettings.append(Module, placeDelay);
   }

   public static CharSequence bootstrapModeOption2() {
      return modeOption2;
   }

   public static CharSequence bootstrapModeOption() {
      return modeOption;
   }

   public static void assignBootstrapSettings(
      AutoTrap Module, BooleanSetting preparedSilentRotations, IntSetting preparedPlaceDelay, BooleanSetting preparedOnlyStationary, ChoiceSetting preparedMode
   ) {
      silentRotations = preparedSilentRotations;
      placeDelay = preparedPlaceDelay;
      onlyStationary = preparedOnlyStationary;
      mode = preparedMode;
   }
}
