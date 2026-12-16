package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HotbarKeyEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.input.UseKeyEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.targeting.BlockRaycasts;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.Item;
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
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public class MLG extends Module {
   private static final float MAX_ROTATION_STEP = 250.0F;
   private static final int SNEAK_LOOKAHEAD_TICKS = 5;
   private static final Item[] fallBreakingItems = new Item[]{
      Items.WATER_BUCKET, Items.LADDER, Items.VINE, Items.SLIME_BLOCK, Items.HAY_BLOCK, Items.HONEY_BLOCK
   };
   private static final CharSequence[] itemsOptionSet = new CharSequence[]{
      CatalogText.literal("Water Bucket"),
      CatalogText.literal("Ladder"),
      CatalogText.literal("Vine"),
      CatalogText.literal("Slime Block"),
      CatalogText.literal("Hay Bale"),
      CatalogText.literal("Honey Block")
   };
   private static IntSetting fallDistanceThreshold;
   private static IntSetting distanceToGround;
   private static MultiChoiceSetting items;
   private static BooleanSetting autoAim;
   private static BooleanSetting silent;
   private BlockHitResult placementHit;
   private Item placementItem;
   private int placementSlot;
   private boolean disablePending;

   public MLG() {
      super(new ModuleInfo(CatalogText.literal("MLG"), CatalogText.literal("Uses hotbar items to break your fall"), ModuleCategory.UTILITY));
   }

   @Override
   public void postInitialize() {
      silent.setVisibilityPredicate(ignored -> autoAim.getValue());
      items.setSelected(CatalogText.literal("Water Bucket"), true);
      distanceToGround.setAllowOutOfRange(true);
      fallDistanceThreshold.setAllowOutOfRange(true);
   }

   @Override
   public void onEnable() {
      this.placementHit = null;
      this.disablePending = false;
      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.placementHit = null;
      DeferredActionQueue.finish(this, true);
      if (silent.getValue() && this.rotations().isOwnedBy(this)) {
         this.disablePending = true;
      } else {
         this.disablePending = false;
         this.rotations().cancel(this);
         super.onDisable();
      }
   }

   @Subscribe
   private void afterMouseMovement(MouseMovementEvent.Post event) {
      if (this.disablePending) {
         this.finishPendingDisable();
      } else if (!this.isOutsideWorld() && currentScreen() == null) {
         this.placementHit = this.findLandingHit();
         if (this.placementHit == null) {
            this.releasePlacement();
         } else if (autoAim.getValue()) {
            if (!this.rotations()
               .aim(
                  this,
                  RotationPriority.HIGH,
                  this.adjustPlacementPoint(this.placementHit),
                  RotationSettings.uniform(silent.getValue() ? RotationVisibility.SILENT : RotationVisibility.VISIBLE, AimTransition.EASED, 250.0F)
               )) {
               this.releasePlacement();
            }
         }
      } else {
         this.placementHit = null;
         this.releasePlacement();
      }
   }

   @Subscribe
   private void onHotbarKey(HotbarKeyEvent event) {
      if (this.placementHit != null && !this.isOutsideWorld() && event.slot == this.placementSlot) {
         if (DeferredActionQueue.selectedSlot() != this.placementSlot && DeferredActionQueue.ensureSelected(this, this.placementSlot, -1, true)) {
            event.addClick();
         }
      }
   }

   @Subscribe
   private void onUseKey(UseKeyEvent event) {
      if (this.placementHit != null && !this.isOutsideWorld() && currentScreen() == null) {
         if (client.player.getMainHandStack().isOf(this.placementItem)) {
            if (BlockRaycasts.matchesHit(this.placementHit, true)) {
               if (client.player.isSneaking()) {
                  event.addClick();
               }
            }
         }
      }
   }

   @Subscribe
   private void onPlayerInput(PlayerInputEvent event) {
      if (!this.isOutsideWorld() && this.placementHit != null) {
         double fallingSpeed = Math.max(0.1, -client.player.getVelocity().y);
         if (client.player.getY() - this.placementHit.getPos().y <= fallingSpeed * 5.0) {
            event.sneak = true;
         }
      }
   }

   private BlockHitResult findLandingHit() {
      if (!client.player.isOnGround() && !client.player.isTouchingWater() && !(client.player.getVelocity().y >= 0.0)) {
         Box bounds = client.player.getBoundingBox().contract(0.001, 0.0, 0.001);
         Vec3d center = bounds.getCenter();
         double rayDepth = Math.max((double)distanceToGround.getValue(), bounds.minY - client.world.getBottomY());
         BlockHitResult highestHit = null;
         double[][] origins = new double[][]{
            {center.x, center.z}, {bounds.minX, bounds.minZ}, {bounds.minX, bounds.maxZ}, {bounds.maxX, bounds.minZ}, {bounds.maxX, bounds.maxZ}
         };

         for (double[] origin : origins) {
            Vec3d from = new Vec3d(origin[0], bounds.minY, origin[1]);
            Vec3d to = from.subtract(0.0, rayDepth, 0.0);
            BlockHitResult hit = client.world.raycast(new RaycastContext(from, to, ShapeType.COLLIDER, FluidHandling.ANY, client.player));
            if (hit.getType() == Type.BLOCK && (highestHit == null || hit.getPos().y > highestHit.getPos().y)) {
               highestHit = hit;
            }
         }

         if (highestHit == null) {
            return this.findSideSupportedHit();
         } else if (client.player.fallDistance < fallDistanceThreshold.getValue()) {
            return null;
         } else if (bounds.minY - highestHit.getPos().y > distanceToGround.getValue()) {
            return null;
         } else if (this.alreadyBreaksFall(highestHit.getBlockPos())) {
            return null;
         } else {
            return this.resolvePlacementItem(highestHit.getBlockPos()) ? highestHit : this.findSideSupportedHit();
         }
      } else {
         return null;
      }
   }

   private BlockHitResult findSideSupportedHit() {
      if (!this.resolvePlacementItem(null)) {
         return null;
      } else {
         for (int depth = 1; depth <= distanceToGround.getValue(); depth++) {
            BlockPos position = client.player.getBlockPos().down(depth);
            if (!client.world.getBlockState(position).isReplaceable()) {
               return null;
            }

            Direction support = this.findHorizontalSupport(position);
            if (support != null) {
               return new BlockHitResult(Vec3d.ofCenter(position).offset(support, 0.5), support.getOpposite(), position.offset(support), false);
            }
         }

         return null;
      }
   }

   private boolean alreadyBreaksFall(BlockPos position) {
      BlockState state = client.world.getBlockState(position);
      return !state.getFluidState().isEmpty()
         || state.isOf(Blocks.SLIME_BLOCK)
         || state.isOf(Blocks.HAY_BLOCK)
         || state.isOf(Blocks.HONEY_BLOCK)
         || client.world.getBlockState(position.up()).isIn(BlockTags.CLIMBABLE);
   }

   private boolean resolvePlacementItem(BlockPos landingBlock) {
      for (int index = 0; index < fallBreakingItems.length; index++) {
         Item item = fallBreakingItems[index];
         boolean requiresSideSupport = item == Items.LADDER || item == Items.VINE;
         if ((landingBlock == null ? requiresSideSupport : !requiresSideSupport || this.findHorizontalSupport(landingBlock.up()) != null)
            && items.isSelected(itemsOptionSet[index])) {
            int slot = InventoryItems.findStackInHotbar(stack -> matchesItem(item, stack));
            if (slot != -1) {
               this.placementItem = item;
               this.placementSlot = slot;
               return true;
            }
         }
      }

      return false;
   }

   private Direction findHorizontalSupport(BlockPos position) {
      for (Direction direction : net.minecraft.util.math.Direction.Type.HORIZONTAL) {
         BlockPos neighbor = position.offset(direction);
         if (client.world.getBlockState(neighbor).isSideSolidFullSquare(client.world, neighbor, direction.getOpposite())) {
            return direction;
         }
      }

      return null;
   }

   private Vec3d adjustPlacementPoint(BlockHitResult hit) {
      Vec3d point = hit.getPos();
      if (hit.getSide() != Direction.UP) {
         return point;
      } else {
         Vec3d forward = client.player.getRotationVector(0.0F, client.player.getYaw());
         BlockPos block = hit.getBlockPos();
         double x = MathHelper.clamp(point.x + forward.x * 0.3, block.getX() + 0.05, block.getX() + 0.95);
         double z = MathHelper.clamp(point.z + forward.z * 0.3, block.getZ() + 0.05, block.getZ() + 0.95);
         return new Vec3d(x, point.y, z);
      }
   }

   private void releasePlacement() {
      DeferredActionQueue.finish(this, true);
      if (silent.getValue()) {
         this.rotations().beginReturn(this);
      } else {
         this.rotations().cancel(this);
      }
   }

   private void finishPendingDisable() {
      if (!this.rotations().beginReturn(this)) {
         this.disablePending = false;
         super.onDisable();
      }
   }

   private static boolean matchesItem(Item item, ItemStack stack) {
      return stack.isOf(item);
   }

   private static Screen currentScreen() {
      try {
         Class.forName(Screen.class.getName(), true, Screen.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }

      return MinecraftClient.getInstance().currentScreen;
   }

   public static void appendBootstrapSettings(MLG Module) {
      CatalogSettings.append(Module, fallDistanceThreshold);
      CatalogSettings.append(Module, distanceToGround);
      CatalogSettings.append(Module, items);
      CatalogSettings.append(Module, autoAim);
      CatalogSettings.append(Module, silent);
   }

   public static CharSequence[] bootstrapItemsOptionSet() {
      return itemsOptionSet;
   }

   public static void assignBootstrapSettings(
      MLG Module,
      IntSetting preparedDistanceToGround,
      MultiChoiceSetting preparedItems,
      IntSetting preparedFallDistanceThreshold,
      BooleanSetting preparedAutoAim,
      BooleanSetting preparedSilent
   ) {
      distanceToGround = preparedDistanceToGround;
      items = preparedItems;
      fallDistanceThreshold = preparedFallDistanceThreshold;
      autoAim = preparedAutoAim;
      silent = preparedSilent;
   }
}
