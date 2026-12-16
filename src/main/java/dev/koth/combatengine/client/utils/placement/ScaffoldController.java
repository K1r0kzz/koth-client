package dev.koth.combatengine.client.utils.placement;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.event.Event;
import dev.koth.combatengine.client.event.input.HotbarKeyEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.input.UseKeyEvent;
import dev.koth.combatengine.client.event.interaction.BlockInteractEvent;
import dev.koth.combatengine.client.event.movement.MovementPacketEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationManager;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.mixin.accessor.PlayerEntityAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.impl.world.Scaffold;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.Setting;
import dev.koth.combatengine.client.utils.Rotation;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.simulation.PlayerPrediction;
import dev.koth.combatengine.client.utils.simulation.SimulatedPlayer;
import dev.koth.combatengine.client.utils.targeting.BlockRaycasts;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.math.Direction.AxisDirection;
import net.minecraft.util.math.Direction.Type;

public class ScaffoldController {
   private static Event[] inputMarker = new Event[2];
   private static final CharSequence NEVER = CatalogText.literal("Never");
   private static final CharSequence ON_DEPLETION = CatalogText.literal("On Depletion");
   private static final CharSequence ALWAYS = CatalogText.literal("Always");
   private static final float MIN_ROTATION_SPEED = 150.0F;
   private static final float MAX_ROTATION_SPEED = 600.0F;
   private static final float MIN_PITCH = 30.0F;
   private static final float MAX_PITCH = 85.0F;
   private static final float PITCH_STEP = 1.0F;
   private static final double FACE_MARGIN = 0.1;
   private static final float ALIGNED_YAW_EPSILON = 0.3F;
   private static final float YAW_NUDGE = 0.5F;
   private static final float LARGE_YAW_CHANGE = 30.0F;
   private static final int YAW_SETTLE_TICKS = 5;
   private static final double MOTION_THRESHOLD = 0.05;
   private static final double LATERAL_HYSTERESIS = 0.1;
   private static final double FACE_HEIGHT_STEP = 0.1;
   public final FloatSetting edgeOffset = new FloatSetting(CatalogText.literal("Edge Offset"), 0.25F, 0.05F, 1.0F, 0.05F, CatalogText.literal(" blocks"));
   public final IntSetting unsneakDelay = new IntSetting(CatalogText.literal("Unsneak"), 2, 0, 20, CatalogText.literal(" ticks"));
   public final BooleanSetting requireSneak = new BooleanSetting(CatalogText.literal("Require Sneak"), false);
   public final BooleanSetting notMovingForward = new BooleanSetting(CatalogText.literal("Not Moving Forward"), false);
   public final BooleanSetting holdingBlocks = new BooleanSetting(CatalogText.literal("Holding Blocks"), true);
   public final ChoiceSetting blockSelection = new ChoiceSetting(CatalogText.literal("Block Selection"), NEVER, NEVER, ON_DEPLETION, ALWAYS);
   public final BooleanSetting autoRotate = new BooleanSetting(CatalogText.literal("Auto Rotate"), false);
   public final BooleanSetting autoPlace = new BooleanSetting(CatalogText.literal("Auto Place"), false);
   public final BooleanSetting increaseY = new BooleanSetting(CatalogText.literal("Increase Y"), true);
   private final Module owner;
   private int lastPlacedTick = -1073741824;
   private int blockSlot = -1;
   private boolean sneakLatched;
   private boolean canAssist;
   private float inputYaw = Float.NaN;
   private float movementYaw = Float.NaN;
   private float desiredYaw = Float.NaN;
   private float diagonalOffset;
   private boolean cardinalMovement;
   private BlockPos lastSupport;
   private float previousYaw = Float.NaN;
   private int lastLargeYawChangeTick = -1073741824;
   private int bridgeY = Integer.MAX_VALUE;
   private PlacementTarget target;
   private float retainedPitch = Float.NaN;
   private float predictedPitch = Float.NaN;

   public ScaffoldController(Module owner, Predicate<Object> visibility) {
      this.owner = owner;
      this.edgeOffset.description(CatalogText.literal("How far beyond where you will be next tick missing ground is detected"));
      this.unsneakDelay.description(CatalogText.literal("Delay after placing a block before sneak is released"));
      this.requireSneak.description(CatalogText.literal("Assist while you hold the sneak key."));
      this.notMovingForward.description(CatalogText.literal("Assist while the forward key is not pressed"));
      this.holdingBlocks.description(CatalogText.literal("Assist while holding an allowed block"));
      this.blockSelection.description(CatalogText.literal("When to switch your hotbar to an allowed block"));
      this.autoRotate
         .description(CatalogText.literal("Silently look down at the block you bridge from, diagonally backward on the ground and straight back in the air"));
      this.autoPlace.description(CatalogText.literal("Place when your view lands on the missing block under you"));
      this.increaseY.description(CatalogText.literal("Let the bridge level rise with you while jumping"));
      this.edgeOffset.tooltip("Sneak");
      this.unsneakDelay.tooltip("Sneak");
      this.requireSneak.tooltip("Conditions");
      this.notMovingForward.tooltip("Conditions");
      this.holdingBlocks.tooltip("Conditions");
      this.blockSelection.tooltip("Blocks");
      this.autoRotate.tooltip("Automation");
      this.autoPlace.tooltip("Automation");
      this.increaseY.tooltip("Automation");

      for (Setting setting : this.getSettings()) {
         setting.setVisibilityPredicate(visibility);
      }
   }

   public List<Setting> getSettings() {
      return List.of(
         this.edgeOffset,
         this.unsneakDelay,
         this.requireSneak,
         this.notMovingForward,
         this.holdingBlocks,
         this.blockSelection,
         this.autoRotate,
         this.autoPlace,
         this.increaseY
      );
   }

   public void reset() {
      this.lastPlacedTick = -1073741824;
      this.blockSlot = -1;
      this.sneakLatched = false;
      this.canAssist = false;
      this.inputYaw = Float.NaN;
      this.movementYaw = Float.NaN;
      this.desiredYaw = Float.NaN;
      this.diagonalOffset = 0.0F;
      this.previousYaw = Float.NaN;
      this.lastLargeYawChangeTick = -1073741824;
      this.bridgeY = Integer.MAX_VALUE;
      this.target = null;
      this.retainedPitch = Float.NaN;
      this.predictedPitch = Float.NaN;
      this.lastSupport = null;
      if (Event.getEventCounterFallbackValue() == 0) {
         setInputMarker(new Event[1]);
      }
   }

   public void onPlayerInput(PlayerInputEvent event) {
      this.blockSlot = -1;
      this.canAssist = false;
      this.target = null;
      this.predictedPitch = Float.NaN;
      if (!this.owner.isOutsideWorld()) {
         this.trackYawChange();
         if (Scaffold.passesPitchCheck()) {
            if (this.lastPlacedTick > MinecraftAccess.CLIENT.player.age) {
               this.lastPlacedTick = -1073741824;
            }

            if (!this.requireSneak.getValue() || event.originalInput.sneak()) {
               if (!this.notMovingForward.getValue() || !event.originalInput.forward()) {
                  boolean onGround = MinecraftAccess.CLIENT.player.isOnGround();
                  if (onGround) {
                     if (this.needsSneak(event)) {
                        this.sneakLatched = true;
                     } else if (MinecraftAccess.CLIENT.player.age - this.lastPlacedTick >= this.unsneakDelay.getValue()) {
                        this.sneakLatched = false;
                     }
                  }

                  ItemStack mainHand = MinecraftAccess.CLIENT.player.getMainHandStack();
                  if (this.sneakLatched && !this.blockSelection.isSelected(NEVER)) {
                     boolean shouldSelect = this.blockSelection.isSelected(ALWAYS) ? !Scaffold.isAllowedStack(mainHand) : mainHand.isEmpty();
                     if (shouldSelect) {
                        this.blockSlot = InventoryItems.findStackInHotbar(Scaffold::isAllowedStack);
                     }
                  }

                  if (!this.holdingBlocks.getValue() || this.blockSlot != -1 || Scaffold.isAllowedStack(mainHand)) {
                     this.canAssist = true;
                     this.updateMovementAim(event, onGround && !event.jump);
                     if (onGround) {
                        if (this.sneakLatched) {
                           event.sneak = true;
                        } else if (this.requireSneak.getValue()) {
                           event.sneak = false;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public void onMovementPacket(MovementPacketEvent.Post event) {
      if (!this.owner.isOutsideWorld() && this.canAssist) {
         boolean onGround = MinecraftAccess.CLIENT.player.isOnGround();
         int level = onGround
            ? MinecraftAccess.CLIENT.player.getSteppingPos().getY()
            : MathHelper.floor(MinecraftAccess.CLIENT.player.getBoundingBox().minY) - 1;
         boolean descending = MinecraftAccess.CLIENT.player.getVelocity().y < 0.0;
         this.bridgeY = !onGround && (!this.increaseY.getValue() || !descending) ? Math.min(this.bridgeY, level) : level;
         if (onGround) {
            this.lastSupport = MinecraftAccess.CLIENT.player.getSteppingPos();
         }

         this.target = this.findPlacement(MinecraftAccess.CLIENT.player.getEntityPos(), MinecraftAccess.CLIENT.player.getEyePos());
         if (this.target == null && this.autoRotate.getValue()) {
            this.predictedPitch = this.predictNextPitch();
         }
      }
   }

   public void onMouseMovement(MouseMovementEvent.Post event) {
      if (!this.owner.isOutsideWorld()) {
         RotationManager rotations = KothCombatClient.handlerManager.getRotationManager();
         if (this.canAssist && this.autoRotate.getValue() && MinecraftRenderState.getScreen() == null) {
            RotationSettings settings = new RotationSettings(RotationVisibility.SILENT, AimTransition.EASED, 150.0F, 600.0F);
            Vec3d point = this.aimPoint();
            if (point == null || !rotations.aim(this.owner, RotationPriority.NORMAL, point, settings)) {
               rotations.release(this.owner);
            }
         } else {
            rotations.release(this.owner);
         }
      }
   }

   public void onHotbarKey(HotbarKeyEvent event) {
      if (!this.owner.isOutsideWorld() && this.blockSlot != -1 && event.slot == this.blockSlot) {
         if (DeferredActionQueue.selectedSlot() != this.blockSlot) {
            if (DeferredActionQueue.ensureSelected(this.owner, this.blockSlot, 0, false)) {
               event.addClick();
            }
         }
      }
   }

   public void onUseKey(UseKeyEvent event) {
      if (!this.owner.isOutsideWorld() && this.autoPlace.getValue() && this.target != null && !event.hasClicks() && MinecraftRenderState.getScreen() == null) {
         ItemStack stack = MinecraftAccess.CLIENT.player.getMainHandStack();
         if (Scaffold.isAllowedStack(stack) && PlacementWorldQueries.canPlaceStack(stack, this.target.hitResult())) {
            RotationManager rotations = KothCombatClient.handlerManager.getRotationManager();
            if (rotations.isRotationReady() && BlockRaycasts.matchesHit(this.target.hitResult(), true)) {
               if (MinecraftAccess.CLIENT.player.age - this.lastLargeYawChangeTick >= 5) {
                  event.addClick();
                  rotations.acknowledgeRotation();
                  this.lastSupport = this.target.position();
               }
            }
         }
      }
   }

   public void onBlockInteract(BlockInteractEvent.Post event) {
      if (!this.owner.isOutsideWorld() && event.getPlayer() == MinecraftAccess.CLIENT.player && event.getHand() == Hand.MAIN_HAND) {
         this.lastPlacedTick = MinecraftAccess.CLIENT.player.age;
      }
   }

   private void trackYawChange() {
      float yaw = KothCombatClient.handlerManager.getRotationManager().effectiveRotation().yaw();
      if (this.lastLargeYawChangeTick > MinecraftAccess.CLIENT.player.age) {
         this.lastLargeYawChangeTick = -1073741824;
      }

      if (!Float.isNaN(this.previousYaw) && Math.abs(MathHelper.wrapDegrees(yaw - this.previousYaw)) > 30.0F) {
         this.lastLargeYawChangeTick = MinecraftAccess.CLIENT.player.age;
      }

      this.previousYaw = yaw;
   }

   private void updateMovementAim(PlayerInputEvent event, boolean groundWithoutJump) {
      float strafe = PlayerInputEvent.movementMultiplier(event.left, event.right);
      float forward = PlayerInputEvent.movementMultiplier(event.forward, event.backward);
      if (strafe != 0.0F || forward != 0.0F) {
         this.inputYaw = MinecraftAccess.CLIENT.player.getYaw() + (float)Math.toDegrees(MathHelper.atan2(-strafe, forward));
      } else if (Float.isNaN(this.inputYaw)) {
         this.inputYaw = MinecraftAccess.CLIENT.player.getYaw();
      }

      this.movementYaw = this.inputYaw;
      Vec3d velocity = MinecraftAccess.CLIENT.player.getVelocity();
      if (!groundWithoutJump && velocity.horizontalLengthSquared() > 0.0025000000000000005) {
         this.movementYaw = (float)Math.toDegrees(Math.atan2(-velocity.x, velocity.z));
      }

      float remainder = Math.abs(MathHelper.wrapDegrees(this.movementYaw) % 90.0F);
      this.cardinalMovement = Math.min(remainder, 90.0F - remainder) <= 22.5F;
      boolean outsideColumn = false;
      if (this.cardinalMovement) {
         BlockPos position = this.targetPosition(MinecraftAccess.CLIENT.player.getEntityPos());
         Direction sideways = Direction.fromHorizontalDegrees(this.movementYaw).rotateYCounterclockwise();
         Vec3d relative = MinecraftAccess.CLIENT.player.getEntityPos().subtract(Vec3d.ofCenter(position));
         double lateral = relative.x * sideways.getOffsetX() + relative.z * sideways.getOffsetZ();
         outsideColumn = Math.abs(lateral) > 0.5;
         if ((groundWithoutJump || outsideColumn) && (Math.abs(lateral) > 0.1 || this.diagonalOffset == 0.0F)) {
            this.diagonalOffset = lateral > 0.0 ? -45.0F : 45.0F;
         }
      }

      this.desiredYaw = avoidAlignedYaw(
         this.movementYaw + 180.0F + (!this.cardinalMovement || !groundWithoutJump && !outsideColumn ? 0.0F : this.diagonalOffset)
      );
   }

   private static float avoidAlignedYaw(float yaw) {
      yaw = MathHelper.wrapDegrees(yaw);
      float remainder = Math.abs(yaw % 45.0F);
      return Math.min(remainder, 45.0F - remainder) < 0.3F ? MathHelper.wrapDegrees(yaw + 0.5F) : yaw;
   }

   private float predictNextPitch() {
      SimulatedPlayer simulation = PlayerPrediction.forWorld(MinecraftAccess.CLIENT.world);
      Rotation rotation = KothCombatClient.handlerManager.getRotationManager().effectiveRotation();
      simulation.copyFrom(
         MinecraftAccess.CLIENT.player,
         MinecraftAccess.CLIENT.player.getVelocity(),
         rotation.yaw(),
         rotation.pitch(),
         MinecraftAccess.CLIENT.player.forwardSpeed,
         MinecraftAccess.CLIENT.player.sidewaysSpeed,
         MinecraftAccess.CLIENT.player.input.playerInput.jump()
      );
      simulation.tickPrediction();
      Vec3d eye = simulation.getEyePos();
      PlacementTarget predicted = this.findPlacement(simulation.getEntityPos(), eye);
      return predicted == null ? Float.NaN : Rotation.lookingAt(eye, predicted.hitResult().getPos()).pitch();
   }

   private BlockPos targetPosition(Vec3d position) {
      BlockPos target = BlockPos.ofFloored(position.x, this.bridgeY, position.z);
      if (this.lastSupport != null && this.cardinalMovement) {
         Axis across = Direction.fromHorizontalDegrees(this.movementYaw).rotateYClockwise().getAxis();
         int column = this.lastSupport.getComponentAlongAxis(across);
         double halfWidth = MinecraftAccess.CLIENT.player.getWidth() / 2.0;
         double component = position.getComponentAlongAxis(across);
         return !(component + halfWidth <= column) && !(component - halfWidth >= column + 1)
            ? target.offset(across, column - target.getComponentAlongAxis(across))
            : target;
      } else {
         return target;
      }
   }

   private PlacementTarget findPlacement(Vec3d position, Vec3d eye) {
      BlockPos target = this.targetPosition(position);
      if (!PlacementWorldQueries.isReplaceable(target)) {
         return null;
      } else {
         for (BlockPos candidate : PlacementTargets.hasSupport(target, true) ? List.of(target) : this.nearbyTargets(target, position)) {
            BlockHitResult hit = this.searchPitch(eye, this.desiredYaw, candidate);
            if (hit == null) {
               hit = this.searchSideFaces(eye, candidate);
            }

            if (hit != null) {
               return new PlacementTarget(candidate, hit);
            }
         }

         return null;
      }
   }

   private BlockHitResult searchSideFaces(Vec3d eye, BlockPos target) {
      Vec3d heading = Vec3d.fromPolar(0.0F, this.desiredYaw);
      float referencePitch = MathHelper.clamp(KothCombatClient.handlerManager.getRotationManager().effectiveRotation().pitch(), 30.0F, 85.0F);
      BlockHitResult best = null;
      float bestDifference = Float.MAX_VALUE;

      for (Direction side : Type.HORIZONTAL) {
         BlockPos neighbor = target.offset(side);
         Direction face = side.getOpposite();
         if (PlacementTargets.supportsFace(neighbor, face, true)) {
            Axis axis = side.getAxis();
            Axis across = axis == Axis.X ? Axis.Z : Axis.X;
            double plane = target.getComponentAlongAxis(axis) + (side.getDirection() == AxisDirection.POSITIVE ? 1.0 : 0.0);
            double distance = (eye.getComponentAlongAxis(axis) - plane) * face.getDirection().offset();
            if (!(distance <= 0.0)) {
               double lateral = eye.getComponentAlongAxis(across);
               double approach = -heading.getComponentAlongAxis(axis) * face.getDirection().offset();
               if (approach > 0.0) {
                  lateral += distance / approach * heading.getComponentAlongAxis(across);
               }

               lateral = MathHelper.clamp(lateral, target.getComponentAlongAxis(across) + 0.1, target.getComponentAlongAxis(across) + 1.0 - 0.1);

               for (double height = 0.9; height >= 0.1; height -= 0.1) {
                  double y = neighbor.getY() + height;
                  Vec3d point = axis == Axis.X ? new Vec3d(plane, y, lateral) : new Vec3d(lateral, y, plane);
                  Rotation rotation = Rotation.lookingAt(eye, point);
                  if (!(rotation.pitch() < 30.0F) && !(rotation.pitch() > 85.0F)) {
                     BlockHitResult hit = BlockRaycasts.raycast(eye, avoidAlignedYaw(rotation.yaw()), rotation.pitch());
                     if (hit != null
                        && hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK
                        && hit.getBlockPos().equals(neighbor)
                        && hit.getSide() == face) {
                        float difference = Math.abs(rotation.pitch() - referencePitch);
                        if (difference < bestDifference) {
                           bestDifference = difference;
                           best = hit;
                        }
                        break;
                     }
                  }
               }
            }
         }
      }

      return best;
   }

   private List<BlockPos> nearbyTargets(BlockPos target, Vec3d position) {
      return Type.HORIZONTAL
         .stream()
         .<BlockPos>map(target::offset)
         .filter(candidate -> PlacementWorldQueries.isReplaceable(candidate) && PlacementTargets.hasSupport(candidate, true))
         .sorted(Comparator.comparingDouble(candidate -> candidate.getSquaredDistance(position)))
         .toList();
   }

   private BlockHitResult searchPitch(Vec3d eye, float yaw, BlockPos target) {
      float reference = MathHelper.clamp(KothCombatClient.handlerManager.getRotationManager().effectiveRotation().pitch(), 30.0F, 85.0F);

      for (float offset = 0.0F; offset <= 55.0F; offset++) {
         for (float pitch : new float[]{reference + offset, reference - offset}) {
            if (!(pitch < 30.0F) && !(pitch > 85.0F)) {
               BlockHitResult hit = BlockRaycasts.raycast(eye, yaw, pitch);
               if (hit != null && hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK) {
                  BlockPos support = hit.getBlockPos();
                  if (PlacementTargets.supportsFace(support, hit.getSide(), true) && support.offset(hit.getSide()).equals(target)) {
                     return hit;
                  }
               }
            }
         }
      }

      return null;
   }

   private Vec3d aimPoint() {
      Vec3d eye = MinecraftAccess.CLIENT.player.getEyePos();
      if (this.target != null) {
         Vec3d point = this.target.hitResult().getPos();
         this.retainedPitch = Rotation.lookingAt(eye, point).pitch();
         return point;
      } else {
         if (!Float.isNaN(this.predictedPitch)) {
            this.retainedPitch = this.predictedPitch;
         }

         if (Float.isNaN(this.retainedPitch)) {
            BlockPos position = this.targetPosition(MinecraftAccess.CLIENT.player.getEntityPos());
            if (PlacementWorldQueries.isReplaceable(position)) {
               return null;
            }

            Vec3d edge = Vec3d.ofCenter(position).offset(Direction.fromHorizontalDegrees(this.movementYaw), 0.5);
            this.retainedPitch = Rotation.lookingAt(eye, edge).pitch();
         }

         return eye.add(Vec3d.fromPolar(this.retainedPitch, this.desiredYaw).multiply(2.0));
      }
   }

   private boolean needsSneak(PlayerInputEvent event) {
      Vec3d motion = PlayerPrediction.predictDisplacement(
         MinecraftAccess.CLIENT.player,
         PlayerInputEvent.movementMultiplier(event.forward, event.backward),
         PlayerInputEvent.movementMultiplier(event.left, event.right)
      );
      if (this.canFallAtOffset(motion.x, motion.z)) {
         return true;
      } else {
         double radius = this.edgeOffset.getValue();

         for (int sample = 0; sample < 8; sample++) {
            double angle = sample * (Math.PI / 4);
            if (this.canFallAtOffset(motion.x + Math.cos(angle) * radius, motion.z + Math.sin(angle) * radius)) {
               return true;
            }
         }

         return false;
      }
   }

   private boolean canFallAtOffset(double offsetX, double offsetZ) {
      return ((PlayerEntityAccessor)MinecraftAccess.CLIENT.player)
         .invokeIsSpaceAroundPlayerEmpty(offsetX, offsetZ, MinecraftAccess.CLIENT.player.getStepHeight());
   }

   public static void setInputMarker(Event[] marker) {
      inputMarker = marker;
   }

   public static Event[] getInputMarker() {
      return inputMarker;
   }
}
