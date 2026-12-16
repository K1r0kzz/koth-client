package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HotbarKeyEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.input.UseKeyEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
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
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.utils.Rotation;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.placement.BlockPlacement;
import dev.koth.combatengine.client.utils.placement.PlacementTarget;
import dev.koth.combatengine.client.utils.targeting.BlockAimRotation;
import dev.koth.combatengine.client.utils.targeting.BlockRaycasts;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.AbstractRailBlock;
import net.minecraft.block.Block;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class XBow extends Module {
   private static final float AIM_SPEED = 350.0F;
   private static final int TIMEOUT_TICKS = 40;
   private static final double FIRE_MARGIN = 0.2;
   private static final double SEARCH_STEP = 0.1;
   private static final double CART_INSET = 0.05;
   private static final int FIRE = 0;
   private static final int RAIL = 1;
   private static final int CART = 2;
   private static final int SHOOT = 3;
   private static final CharSequence placeOption2 = CatalogText.literal("Fire");
   private static final CharSequence placeOption4 = CatalogText.literal("Rail");
   private static final CharSequence placeOption3 = CatalogText.literal("Cart");
   private static final CharSequence placeOption = CatalogText.literal("Shoot");
   private static KeybindSetting activateKey;
   private static MultiChoiceSetting place;
   private static BooleanSetting autoAim;
   private static BooleanSetting silentRotations;
   private BlockPos targetBlockPosition;
   private BlockPos supportBlockPosition;
   private Vec3d cachedTargetPosition;
   private Vec3d targetHitPosition;
   private long activationTick;
   private BlockHitResult pendingBlockHit;
   private int placementStep;
   private int selectedPlacementSlot;
   private boolean interactionSubmitted;
   private boolean activationKeyHeld;
   private boolean waitingForRotationRelease;

   public XBow() {
      super(
         new ModuleInfo(
            CatalogText.literal("XBow"), CatalogText.literal("Lights a fire, lays a TNT cart and shoots your crossbow through it"), ModuleCategory.COMBAT
         )
      );
   }

   public static void appendBootstrapSettings(XBow Module) {
      CatalogSettings.append(Module, activateKey);
      CatalogSettings.append(Module, place);
      CatalogSettings.append(Module, autoAim);
      CatalogSettings.append(Module, silentRotations);
   }

   public static CharSequence bootstrapPlaceOption2() {
      return placeOption2;
   }

   public static CharSequence bootstrapPlaceOption4() {
      return placeOption4;
   }

   public static CharSequence bootstrapPlaceOption3() {
      return placeOption3;
   }

   public static CharSequence bootstrapPlaceOption() {
      return placeOption;
   }

   public static void assignBootstrapSettings(
      XBow Module, MultiChoiceSetting preparedPlace, KeybindSetting preparedActivateKey, BooleanSetting preparedAutoAim, BooleanSetting preparedSilentRotations
   ) {
      place = preparedPlace;
      activateKey = preparedActivateKey;
      autoAim = preparedAutoAim;
      silentRotations = preparedSilentRotations;
   }

   @Override
   public void postInitialize() {
      place.setSelected(placeOption2, true);
      place.setSelected(placeOption4, true);
      place.setSelected(placeOption3, true);
      place.setSelected(placeOption, true);
      silentRotations.setVisibilityPredicate(ignored -> autoAim.getValue());
   }

   @Override
   public void onEnable() {
      try {
         Class.forName(BlockPos.class.getName(), true, BlockPos.class.getClassLoader());
      } catch (ClassNotFoundException var3) {
         throw new IllegalStateException("Resolved class initialization failed", var3);
      }

      this.targetBlockPosition = null;
      this.supportBlockPosition = null;

      try {
         Class.forName(Vec3d.class.getName(), true, Vec3d.class.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }

      this.cachedTargetPosition = null;
      this.targetHitPosition = null;
      this.pendingBlockHit = null;
      this.selectedPlacementSlot = -1;
      this.interactionSubmitted = false;
      this.activationKeyHeld = false;
      this.waitingForRotationRelease = false;
      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.clearPlacementState();
      DeferredActionQueue.finish(this, true);

      try {
         Class.forName(BooleanSetting.class.getName(), true, BooleanSetting.class.getClassLoader());
      } catch (ClassNotFoundException var4) {
         throw new IllegalStateException("Resolved class initialization failed", var4);
      }

      if (silentRotations.getValue()) {
         try {
            Class.forName(RotationManager.class.getName(), true, RotationManager.class.getClassLoader());
         } catch (ClassNotFoundException var3) {
            throw new IllegalStateException("Resolved class initialization failed", var3);
         }

         if (this.rotations().isOwnedBy(this)) {
            this.waitingForRotationRelease = true;
            return;
         }
      }

      this.waitingForRotationRelease = false;

      try {
         Class.forName(RotationManager.class.getName(), true, RotationManager.class.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }

      this.rotations().cancel(this);
      super.onDisable();
   }

   @Subscribe
   private void onUseKey(UseKeyEvent event) {
      boolean pressed = activateKey.getKey().isPressed();
      boolean risingEdge = pressed && !this.activationKeyHeld;
      this.activationKeyHeld = pressed;
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         if (this.targetBlockPosition == null) {
            if (risingEdge) {
               this.beginSequence();
            }
         } else if (this.placementStep == 3) {
            if (this.selectedPlacementSlot == -1) {
               if (!InventoryItems.isChargedCrossbow(client.player.getOffHandStack())) {
                  return;
               }
            } else if (DeferredActionQueue.selectedSlot() != this.selectedPlacementSlot) {
               return;
            }

            if (this.canShootThroughFire()) {
               event.addClick();
               this.finishSequence();
            }
         } else if (this.pendingBlockHit != null
            && DeferredActionQueue.selectedSlot() == this.selectedPlacementSlot
            && BlockRaycasts.matchesHit(this.pendingBlockHit, this.placementStep != 2)) {
            if (this.placementStep == 2) {
               if (this.interactionSubmitted) {
                  return;
               }

               this.interactionSubmitted = true;
            }

            event.addClick();
         }
      }
   }

   @Subscribe
   private void onHotbarKey(HotbarKeyEvent event) {
      if (this.targetBlockPosition != null && !this.isOutsideWorld() && this.selectedPlacementSlot != -1 && event.slot == this.selectedPlacementSlot) {
         if (DeferredActionQueue.selectedSlot() != this.selectedPlacementSlot && DeferredActionQueue.ensureSelected(this, this.selectedPlacementSlot, -1, true)
            )
          {
            event.addClick();
         }
      }
   }

   @Subscribe
   private void afterMouseMovement(MouseMovementEvent.Post event) {
      if (this.waitingForRotationRelease) {
         this.finishDisableAfterReturn();
      } else if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         if (this.targetBlockPosition == null) {
            this.releaseRotation();
         } else if (client.player.age - this.activationTick > 40L) {
            this.abortSequence();
         } else if (this.prepareStep()) {
            if (autoAim.getValue()
               && !this.rotations()
                  .aim(
                     this,
                     RotationPriority.HIGH,
                     this.placementStep == 3 ? this.targetHitPosition : this.pendingBlockHit.getPos(),
                     RotationSettings.uniform(silentRotations.getValue() ? RotationVisibility.SILENT : RotationVisibility.VISIBLE, AimTransition.EASED, 350.0F)
                  )) {
               this.abortSequence();
            }
         }
      } else {
         if (this.targetBlockPosition != null) {
            this.abortSequence();
         } else {
            this.releaseRotation();
         }
      }
   }

   private void beginSequence() {
      if (place.isSelected(placeOption2) || place.isSelected(placeOption4) || place.isSelected(placeOption3) || place.isSelected(placeOption)) {
         if (client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK) {
            BlockPos target = AbstractRailBlock.isRail(client.world, hit.getBlockPos()) ? hit.getBlockPos() : BlockPlacement.placementPosition(hit);
            Vec3d hitPoint = hit.getPos();
            Vec3d eye = client.player.getCameraPosVec(1.0F);
            double reachSquared = MathHelper.square(client.player.getBlockInteractionRange());
            boolean railPresent = AbstractRailBlock.isRail(client.world, target);
            if (place.isSelected(placeOption4) && !railPresent) {
               if (!BlockPlacement.isReplaceable(target) || !Block.hasTopRim(client.world, target.down())) {
                  return;
               }

               if (findStepSlot(1) == -1) {
                  return;
               }

               BlockHitResult railHit = BlockAimRotation.findHit(target, hitPoint);
               if (railHit == null || eye.squaredDistanceTo(railHit.getPos()) > reachSquared) {
                  return;
               }
            }

            if (place.isSelected(placeOption3)) {
               if (!railPresent && !place.isSelected(placeOption4)) {
                  return;
               }

               if (findStepSlot(2) == -1) {
                  return;
               }

               if (eye.squaredDistanceTo(BlockAimRotation.insetBottomPoint(target, hitPoint)) > reachSquared) {
                  return;
               }
            }

            if (!place.isSelected(placeOption) || hasCrossbow(findStepSlot(3))) {
               this.supportBlockPosition = null;
               this.targetHitPosition = Vec3d.add(target, 0.5, 0.35, 0.5);
               if (place.isSelected(placeOption2)) {
                  if (findStepSlot(0) == -1) {
                     return;
                  }

                  if (!this.findAdjacentFirePosition(target, eye, reachSquared) && !this.findFirePositionAlongShot(target, eye, reachSquared)) {
                     return;
                  }
               }

               this.targetBlockPosition = target;
               this.cachedTargetPosition = hitPoint;
               this.activationTick = client.player.age;
            }
         }
      }
   }

   private boolean findAdjacentFirePosition(BlockPos target, Vec3d eye, double reachSquared) {
      Vec3d offset = eye.subtract(Vec3d.ofCenter(target));
      Direction bestDirection = null;
      double bestAlignment = 0.5;

      for (Direction direction : net.minecraft.util.math.Direction.Type.HORIZONTAL) {
         double alignment = direction.getOffsetX() * offset.x + direction.getOffsetZ() * offset.z;
         if (!(alignment <= bestAlignment)) {
            BlockPos candidate = target.offset(direction);
            if (AbstractFireBlock.canPlaceAt(client.world, candidate, client.player.getHorizontalFacing())
               && !client.player.getBoundingBox().intersects(new Box(candidate))) {
               PlacementTarget placement = BlockPlacement.find(candidate, true);
               if (placement != null && !(eye.squaredDistanceTo(placement.hitResult().getPos()) > reachSquared)) {
                  bestDirection = direction;
                  bestAlignment = alignment;
               }
            }
         }
      }

      if (bestDirection == null) {
         return false;
      } else {
         this.supportBlockPosition = target.offset(bestDirection);
         this.targetHitPosition = Vec3d.add(target, 0.5 + bestDirection.getOffsetX() * 0.3, 0.35, 0.5 + bestDirection.getOffsetZ() * 0.3);
         return true;
      }
   }

   private boolean findFirePositionAlongShot(BlockPos target, Vec3d eye, double reachSquared) {
      Vec3d delta = this.targetHitPosition.subtract(eye);
      double distance = delta.length();
      Vec3d direction = delta.multiply(1.0 / distance);
      Set<BlockPos> visited = new HashSet<>();

      for (double along = distance; along > 0.0; along -= 0.1) {
         BlockPos candidate = BlockPos.ofFloored(eye.add(direction.multiply(along)));
         if (this.tryFirePosition(candidate, target, eye, reachSquared, visited) || this.tryFirePosition(candidate.down(), target, eye, reachSquared, visited)) {
            return true;
         }
      }

      return false;
   }

   private boolean tryFirePosition(BlockPos candidate, BlockPos target, Vec3d eye, double reachSquared, Set<BlockPos> visited) {
      if (!candidate.equals(target) && visited.add(candidate)) {
         Box bounds = new Box(candidate).expand(0.2);
         if (!bounds.contains(eye) && bounds.raycast(eye, this.targetHitPosition).isEmpty()) {
            return false;
         } else if (!AbstractFireBlock.canPlaceAt(client.world, candidate, client.player.getHorizontalFacing())) {
            return false;
         } else {
            PlacementTarget placement = BlockPlacement.find(candidate, true);
            if (placement != null && !(eye.squaredDistanceTo(placement.hitResult().getPos()) > reachSquared)) {
               this.supportBlockPosition = candidate;
               return true;
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   private boolean prepareStep() {
      this.placementStep = this.nextStep();
      if (this.placementStep == -1) {
         this.abortSequence();
         return false;
      } else {
         if (this.placementStep != 2) {
            this.interactionSubmitted = false;
         }

         this.pendingBlockHit = null;
         this.selectedPlacementSlot = findStepSlot(this.placementStep);
         boolean awaitingCart = this.placementStep == 2 && this.selectedPlacementSlot == -1 && this.interactionSubmitted;
         if (awaitingCart || (this.placementStep == 3 ? hasCrossbow(this.selectedPlacementSlot) : this.selectedPlacementSlot != -1)) {
            if (this.placementStep == 3) {
               return true;
            } else {
               this.pendingBlockHit = this.findStepHit();
               return this.pendingBlockHit != null;
            }
         } else {
            this.abortSequence();
            return false;
         }
      }
   }

   private static int findStepSlot(int step) {
      return switch (step) {
         case 0 -> InventoryItems.findStackInHotbar(XBow::isIgnitionItem);
         case 1 -> InventoryItems.findStackInHotbar(InventoryItems::isRail);
         case 2 -> InventoryItems.findStackInHotbar(XBow::isTntCart);
         default -> InventoryItems.findStackInHotbar(InventoryItems::isChargedCrossbow);
      };
   }

   private static boolean isIgnitionItem(ItemStack stack) {
      return stack.isOf(Items.FLINT_AND_STEEL);
   }

   private static boolean isTntCart(ItemStack stack) {
      return stack.isOf(Items.TNT_MINECART);
   }

   private static boolean hasCrossbow(int slot) {
      return slot != -1 || InventoryItems.isChargedCrossbow(client.player.getOffHandStack());
   }

   private int nextStep() {
      boolean railPresent = AbstractRailBlock.isRail(client.world, this.targetBlockPosition);
      if (place.isSelected(placeOption4) && !railPresent) {
         return 1;
      } else {
         boolean cartPresent = this.findCart(this.targetBlockPosition) != null;
         if (place.isSelected(placeOption3) && railPresent && !cartPresent) {
            return 2;
         } else if (place.isSelected(placeOption2) && !client.world.getBlockState(this.supportBlockPosition).isIn(BlockTags.FIRE)) {
            return 0;
         } else {
            return place.isSelected(placeOption) && cartPresent ? 3 : -1;
         }
      }
   }

   private BlockHitResult findStepHit() {
      Vec3d eye = client.player.getCameraPosVec(1.0F);
      double reachSquared = MathHelper.square(client.player.getBlockInteractionRange());
      if (this.placementStep == 0) {
         if (!AbstractFireBlock.canPlaceAt(client.world, this.supportBlockPosition, client.player.getHorizontalFacing())) {
            return null;
         } else {
            PlacementTarget placement = BlockPlacement.find(this.supportBlockPosition, true);
            return placement != null && eye.squaredDistanceTo(placement.hitResult().getPos()) <= reachSquared ? placement.hitResult() : null;
         }
      } else if (this.placementStep != 1) {
         BlockHitResult hit = new BlockHitResult(
            BlockAimRotation.insetBottomPoint(this.targetBlockPosition, this.cachedTargetPosition), Direction.UP, this.targetBlockPosition, false
         );
         return eye.squaredDistanceTo(hit.getPos()) <= reachSquared ? hit : null;
      } else if (BlockPlacement.isReplaceable(this.targetBlockPosition) && Block.hasTopRim(client.world, this.targetBlockPosition.down())) {
         BlockHitResult hit = BlockAimRotation.findHit(this.targetBlockPosition, this.cachedTargetPosition);
         return hit != null && eye.squaredDistanceTo(hit.getPos()) <= reachSquared ? hit : null;
      } else {
         return null;
      }
   }

   private boolean canShootThroughFire() {
      Vec3d start = client.player.getCameraPosVec(1.0F).subtract(0.0, 0.1, 0.0);
      Rotation rotation = this.rotations().effectiveRotation();
      Vec3d direction = Vec3d.fromPolar(rotation.pitch(), rotation.yaw());
      Vec3d end = start.add(direction.multiply(client.player.getBlockInteractionRange() + 2.0));
      if (place.isSelected(placeOption2)) {
         Box fireBounds = new Box(this.supportBlockPosition).expand(0.2);
         if (!fireBounds.contains(start) && fireBounds.raycast(start, end).isEmpty()) {
            return false;
         }
      }

      TntMinecartEntity cart = this.findCart(this.targetBlockPosition);
      return cart != null && cart.getBoundingBox().contract(0.05).raycast(start, end).isPresent();
   }

   private TntMinecartEntity findCart(BlockPos position) {
      List<TntMinecartEntity> carts = client.world.getNonSpectatingEntities(TntMinecartEntity.class, new Box(position));
      return carts.isEmpty() ? null : carts.getFirst();
   }

   private void finishSequence() {
      DeferredActionQueue.select(this, DeferredActionQueue.selectedSlot(), 1);
      this.clearPlacementState();
      this.releaseRotation();
   }

   private void abortSequence() {
      this.clearPlacementState();
      DeferredActionQueue.finish(this, true);
      this.releaseRotation();
   }

   private void clearPlacementState() {
      try {
         Class.forName(BlockPos.class.getName(), true, BlockPos.class.getClassLoader());
      } catch (ClassNotFoundException var5) {
         throw new IllegalStateException("Resolved class initialization failed", var5);
      }

      this.targetBlockPosition = null;

      try {
         Class.forName(BlockPos.class.getName(), true, BlockPos.class.getClassLoader());
      } catch (ClassNotFoundException var4) {
         throw new IllegalStateException("Resolved class initialization failed", var4);
      }

      this.supportBlockPosition = null;

      try {
         Class.forName(Vec3d.class.getName(), true, Vec3d.class.getClassLoader());
      } catch (ClassNotFoundException var3) {
         throw new IllegalStateException("Resolved class initialization failed", var3);
      }

      this.cachedTargetPosition = null;

      try {
         Class.forName(Vec3d.class.getName(), true, Vec3d.class.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }

      this.targetHitPosition = null;
      this.pendingBlockHit = null;
      this.selectedPlacementSlot = -1;
      this.interactionSubmitted = false;
   }

   private void releaseRotation() {
      if (silentRotations.getValue()) {
         this.rotations().beginReturn(this);
      } else {
         this.rotations().cancel(this);
      }
   }

   private void finishDisableAfterReturn() {
      if (!this.rotations().beginReturn(this)) {
         this.waitingForRotationRelease = false;
         super.onDisable();
      }
   }
}
