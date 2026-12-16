package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HotbarKeyEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.input.UseKeyEvent;
import dev.koth.combatengine.client.event.network.PacketSendEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.LatencyTracker;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationManager;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.mixin.accessor.PersistentProjectileEntityAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.utils.Rotation;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.items.ItemProperties;
import dev.koth.combatengine.client.utils.placement.PlacementTarget;
import dev.koth.combatengine.client.utils.placement.PlacementTargets;
import dev.koth.combatengine.client.utils.placement.PlacementWorldQueries;
import dev.koth.combatengine.client.utils.targeting.BlockAimRotation;
import dev.koth.combatengine.client.utils.targeting.BlockRaycasts;
import dev.koth.combatengine.client.utils.trajectory.BlockImpactProjectileSimulation;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.block.AbstractRailBlock;
import net.minecraft.block.Block;
import net.minecraft.block.SlabBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public class AutoCart extends Module {
   private static final float ROTATION_SPEED = 200.0F;
   private static final int MAX_SIMULATION_TICKS = 300;
   private static final int FRESH_ARROW_AGE = 3;
   private static final int LATENCY_MARGIN_TICKS = 5;
   private static final int PREDICTED_SHOT_LEAD_TICKS = 2;
   private static final int RELEASE_LOOKAHEAD_TICKS = 5;
   private static final int PLACE_RAIL = 0;
   private static final int PLACE_CART = 1;
   private static final int PLACE_PROTECTION = 2;
   private static final CharSequence placeOption = CatalogText.literal("Rail");
   private static final CharSequence placeOption2 = CatalogText.literal("Cart");
   private static final CharSequence placeOption3 = CatalogText.literal("Protect");
   private static final CharSequence returnToOption3 = CatalogText.literal("Bow");
   private static final CharSequence returnToOption2 = CatalogText.literal("Slot");
   private static final CharSequence returnToOption = CatalogText.literal("Item");
   private static MultiChoiceSetting place;
   private static BooleanSetting silentRotations;
   private static BooleanSetting freshArrowsOnly;
   private static ChoiceSetting returnTo;
   private static HotbarSlotsSetting returnSlots;
   private static ItemListSetting returnItems;
   private Set<Integer> trackedProjectileIds;
   private PersistentProjectileEntity trackedProjectile;
   private PersistentProjectileEntity lastSeenProjectile;
   private BlockPos railPosition;
   private BlockPos supportBlockPosition;
   private Vec3d targetHitPosition;
   private BlockHitResult pendingBlockHit;
   private int placementStep;
   private int selectedPlacementSlot;
   private boolean waitingForProjectile;
   private boolean interactionSubmitted;
   private int projectileWaitUntilTick;
   private Vec3d lastProjectilePosition;
   private Vec3d lastProjectileVelocity;
   private boolean disablePending;

   public AutoCart() {
      super(new ModuleInfo(CatalogText.literal("Auto Cart"), CatalogText.literal("Lands your flame arrow on a freshly placed TNT cart"), ModuleCategory.COMBAT));
   }

   @Override
   public void postInitialize() {
      this.trackedProjectileIds = new HashSet<>();
      this.projectileWaitUntilTick = -1;
      place.setSelected(placeOption, true);
      place.setSelected(placeOption2, true);
      returnSlots.setVisibilityPredicate(ignored -> returnTo.isSelected(returnToOption2));
      returnItems.setVisibilityPredicate(ignored -> returnTo.isSelected(returnToOption));
   }

   @Override
   public void onEnable() {
      try {
         Class.forName(PersistentProjectileEntity.class.getName(), true, PersistentProjectileEntity.class.getClassLoader());
      } catch (ClassNotFoundException var4) {
         throw new IllegalStateException("Resolved class initialization failed", var4);
      }

      this.trackedProjectile = null;

      try {
         Class.forName(BlockPos.class.getName(), true, BlockPos.class.getClassLoader());
      } catch (ClassNotFoundException var3) {
         throw new IllegalStateException("Resolved class initialization failed", var3);
      }

      this.railPosition = null;
      this.supportBlockPosition = null;

      try {
         Class.forName(Vec3d.class.getName(), true, Vec3d.class.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }

      this.targetHitPosition = null;
      this.pendingBlockHit = null;
      this.selectedPlacementSlot = -1;
      this.interactionSubmitted = false;
      this.projectileWaitUntilTick = -1;
      this.lastProjectilePosition = null;
      this.lastProjectileVelocity = null;
      Objects.requireNonNull(this.trackedProjectileIds, "object reference is null").clear();
      this.lastSeenProjectile = null;
      this.disablePending = false;
      super.onEnable();
   }

   @Override
   public void onDisable() {
      String[] controlState = SpearReach.readSharedControlState();
      this.resetSequence();
      if (controlState == null) {
         DeferredActionQueue.finish(this, true);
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
      String[] controlState = SpearReach.readSharedControlState();
      if (controlState != null) {
         this.releaseRotation();
      } else if (this.disablePending) {
         this.completeDisable();
      } else if (!this.isOutsideWorld() && MinecraftClient.getInstance().currentScreen == null) {
         this.scanProjectiles();
         if (!this.isSequenceActive()) {
            this.releaseRotation();
         } else {
            if (this.trackedProjectile != null) {
               if (this.trackedProjectile.isRemoved() || ((PersistentProjectileEntityAccessor)this.trackedProjectile).invokeIsInGround()) {
                  this.finishSequence(false);
                  return;
               }
            } else if (client.player.age > this.projectileWaitUntilTick) {
               this.finishSequence(false);
               return;
            }

            if (this.updatePlacementStep()) {
               RotationManager rotationManager = this.rotations();
               Vec3d aimPoint = this.pendingBlockHit.getPos();
               RotationSettings settings = silentRotations.getValue()
                  ? RotationSettings.uniform(RotationVisibility.SILENT, AimTransition.SNAP, 200.0F)
                  : RotationSettings.uniform(RotationVisibility.VISIBLE, AimTransition.EASED, 200.0F);
               if (!rotationManager.aim(this, RotationPriority.HIGH, aimPoint, settings)) {
                  this.finishSequence(false);
               }
            }
         }
      } else {
         if (this.isSequenceActive()) {
            this.finishSequence(false);
         } else {
            this.releaseRotation();
         }
      }
   }

   @Subscribe
   private void onHotbarKey(HotbarKeyEvent event) {
      String[] controlState = SpearReach.readSharedControlState();
      int requestedSlot;
      if (controlState == null) {
         if (!this.isSequenceActive()) {
            return;
         }

         if (this.isOutsideWorld()) {
            return;
         }

         if (this.selectedPlacementSlot == -1) {
            return;
         }

         requestedSlot = event.slot;
      } else {
         requestedSlot = this.selectedPlacementSlot;
      }

      if (controlState != null || requestedSlot == this.selectedPlacementSlot) {
         int currentSlot = controlState == null ? DeferredActionQueue.selectedSlot() : requestedSlot;
         if (currentSlot != this.selectedPlacementSlot) {
            if (DeferredActionQueue.ensureSelected(this, this.selectedPlacementSlot, -1, true)) {
               event.addClick();
            }
         }
      }
   }

   @Subscribe
   private void onUseKey(UseKeyEvent event) {
      String[] controlState = SpearReach.readSharedControlState();
      if (controlState == null) {
         if (!this.isSequenceActive()) {
            return;
         }

         if (this.pendingBlockHit == null) {
            return;
         }

         if (this.waitingForProjectile) {
            return;
         }
      }

      if (!this.isOutsideWorld() && MinecraftClient.getInstance().currentScreen == null) {
         if (DeferredActionQueue.selectedSlot() == this.selectedPlacementSlot) {
            boolean requireSameFace = controlState == null ? this.placementStep == 0 : (this.placementStep & 1) != 0;
            boolean canUse = BlockRaycasts.matchesHit(this.pendingBlockHit, requireSameFace);
            if (controlState == null) {
               if (!canUse) {
                  return;
               }

               canUse = this.rotations().isRotationReady();
            }

            if (canUse) {
               event.addClick();
               if (controlState == null) {
                  this.rotations().acknowledgeRotation();
                  if (this.placementStep != 1) {
                     return;
                  }
               }

               this.interactionSubmitted = true;
            }
         }
      }
   }

   @Subscribe
   private void onPacketSend(PacketSendEvent event) {
      String[] controlState = SpearReach.readSharedControlState();
      Packet<?> packet = event.getPacket();
      if (controlState != null || packet instanceof PlayerActionC2SPacket) {
         PlayerActionC2SPacket action = (PlayerActionC2SPacket)packet;
         if (action.getAction() == Action.RELEASE_USE_ITEM) {
            if (controlState != null || !this.isOutsideWorld()) {
               boolean active = this.isSequenceActive();
               if (controlState == null) {
                  if (active) {
                     return;
                  }

                  active = place.isSelected(placeOption2);
               }

               if (active) {
                  ItemStack bow = client.player.getActiveItem();
                  if (controlState != null || bow.getItem() instanceof BowItem) {
                     boolean flame = ItemProperties.hasEnchantment(bow, Enchantments.FLAME);
                     int useTicks;
                     if (controlState == null) {
                        if (!flame) {
                           return;
                        }

                        useTicks = client.player.getItemUseTime();
                     } else {
                        useTicks = flame ? 1 : 0;
                     }

                     float pull = BowItem.getPullProgress(useTicks);
                     if (!(pull < 0.1F)) {
                        Rotation rotation = this.rotations().serverRotation();
                        if (rotation == null) {
                           rotation = new Rotation(client.player.getYaw(), client.player.getPitch());
                        }

                        Vec3d origin = client.player.getCameraPosVec(1.0F).subtract(0.0, 0.1, 0.0);
                        Vec3d velocity = launchVelocity(rotation, pull);
                        BlockImpactProjectileSimulation simulation = new BlockImpactProjectileSimulation(origin, velocity);
                        int flightTicks = countFlightTicks(simulation);
                        BlockHitResult bestHit = simulation.getBlockImpact();
                        if (bestHit != null && bestHit.getSide() == Direction.UP) {
                           if (flightTicks <= LatencyTracker.milliseconds() / 50 + 5 + 5) {
                              List<Vec3d> velocities = new ArrayList<>();
                              velocities.add(velocity);

                              for (int adjustment : new int[]{-1, 1}) {
                                 float adjustedPull = BowItem.getPullProgress(useTicks + adjustment);
                                 if (adjustedPull >= 0.1F) {
                                    velocities.add(launchVelocity(rotation, adjustedPull));
                                 }
                              }

                              int bestScore = 0;
                              int bestCollisionTick = -1;

                              for (Vec3d candidateVelocity : velocities) {
                                 BlockHitResult hit = new BlockImpactProjectileSimulation(origin, candidateVelocity).findBlockHit(300);
                                 if (hit != null && hit.getSide() == Direction.UP) {
                                    BlockPos rail = hit.getBlockPos().up();
                                    int collisionTick = findCartCollisionTick(origin, velocity, 0, rail);
                                    if (collisionTick != -1) {
                                       int minimumLead = 2 + (client.world.getBlockState(rail).getBlock() instanceof AbstractRailBlock ? 0 : 1);
                                       int score = 0;

                                       for (Vec3d testVelocity : velocities) {
                                          if (findCartCollisionTick(origin, testVelocity, 0, rail) >= minimumLead) {
                                             score++;
                                          }
                                       }

                                       if (score > bestScore) {
                                          bestScore = score;
                                          bestCollisionTick = collisionTick;
                                          bestHit = hit;
                                       }
                                    }
                                 }
                              }

                              if (bestCollisionTick != -1) {
                                 if (this.startSequence(null, bestHit, bestCollisionTick)) {
                                    this.projectileWaitUntilTick = client.player.age + flightTicks;
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void scanProjectiles() {
      String[] controlState = SpearReach.readSharedControlState();
      boolean mayStart = this.isSequenceActive();
      if (controlState == null) {
         mayStart = !mayStart && (place.isSelected(placeOption) || place.isSelected(placeOption2) || place.isSelected(placeOption3));
      }

      Iterator<Entity> entities = client.world.getEntities().iterator();
      if (controlState != null) {
         boolean continueScan = entities.hasNext();

         while (continueScan) {
            continueScan = ((PersistentProjectileEntity)entities.next()).isOnFire();
         }
      } else {
         while (entities.hasNext()) {
            Entity entity = entities.next();
            if (entity instanceof PersistentProjectileEntity projectile && projectile.getOwner() == client.player) {
               if (((PersistentProjectileEntityAccessor)projectile).invokeIsInGround()) {
                  this.trackedProjectileIds.remove(projectile.getId());
               } else {
                  if (projectile.age < 3) {
                     this.trackedProjectileIds.add(projectile.getId());
                  }

                  if (this.trackedProjectile == null && this.projectileWaitUntilTick != -1 && this.lastProjectileVelocity == null && projectile.age == 0) {
                     this.lastProjectilePosition = projectile.getEntityPos();
                     this.lastProjectileVelocity = projectile.getVelocity();
                  }

                  if (projectile.isOnFire()
                     && mayStart
                     && projectile != this.lastSeenProjectile
                     && (!freshArrowsOnly.getValue() || this.trackedProjectileIds.contains(projectile.getId()))) {
                     BlockHitResult hit = new BlockImpactProjectileSimulation(projectile.getEntityPos(), projectile.getVelocity(), projectile)
                        .findBlockHit(300);
                     if (hit != null
                        && hit.getSide() == Direction.UP
                        && findCartCollisionTick(projectile.getEntityPos(), projectile.getVelocity(), projectile.age, hit.getBlockPos().up()) != -1
                        && this.startSequence(projectile, hit, projectileFlightTicks(projectile))) {
                        this.lastSeenProjectile = projectile;
                        mayStart = false;
                     }
                  }
               }
            }
         }
      }
   }

   private boolean startSequence(PersistentProjectileEntity projectile, BlockHitResult hit, int flightTicks) {
      this.railPosition = hit.getBlockPos().up();
      this.targetHitPosition = hit.getPos();
      double range = client.player.getBlockInteractionRange();
      double rangeSquared = range * range;
      Vec3d eye = client.player.getCameraPosVec(1.0F);
      String[] controlState = SpearReach.readSharedControlState();
      boolean railPresent = client.world.getBlockState(this.railPosition).getBlock() instanceof AbstractRailBlock;
      boolean placeRail = place.isSelected(placeOption);
      if (controlState != null) {
         if (placeRail) {
            return railPresent;
         } else {
            this.supportBlockPosition = null;
            return place.isSelected(placeOption3);
         }
      } else {
         if (placeRail && !railPresent) {
            if (!PlacementWorldQueries.isReplaceable(this.railPosition) || !Block.hasTopRim(client.world, this.railPosition.down())) {
               return false;
            }

            if (InventoryItems.findStackInHotbar(InventoryItems::isRail) == -1) {
               return false;
            }

            BlockHitResult railHit = BlockAimRotation.findHit(this.railPosition, this.targetHitPosition);
            if (railHit == null) {
               return false;
            }

            if (eye.squaredDistanceTo(railHit.getPos()) > rangeSquared) {
               return false;
            }
         }

         if (place.isSelected(placeOption2)) {
            if (!railPresent && !place.isSelected(placeOption)) {
               return false;
            }

            if (InventoryItems.findStackInHotbar(AutoCart::isTntMinecart) == -1) {
               return false;
            }

            if (eye.squaredDistanceTo(BlockAimRotation.insetBottomPoint(this.railPosition, this.targetHitPosition)) > rangeSquared) {
               return false;
            }
         }

         this.supportBlockPosition = null;
         if (place.isSelected(placeOption3)) {
            if (findProtectionSlot() == -1) {
               return false;
            }

            Vec3d towardRail = Vec3d.ofCenter(this.railPosition).subtract(client.player.getEntityPos());
            BlockPos protection = client.player.getBlockPos().offset(Direction.getFacing(towardRail.x, 0.0, towardRail.z));
            if (!protection.equals(this.railPosition)
               && PlacementWorldQueries.isReplaceable(protection)
               && !PlacementWorldQueries.intersectsPlayer(protection)
               && !PlacementWorldQueries.hasBlockingEntity(protection)
               && new Box(protection).raycast(eye, BlockAimRotation.insetBottomPoint(this.railPosition, this.targetHitPosition)).isEmpty()) {
               this.supportBlockPosition = protection;
            }
         }

         if (projectile == null) {
            this.supportBlockPosition = null;
         }

         int extraSteps = (place.isSelected(placeOption) && !railPresent ? 1 : 0) + (this.supportBlockPosition != null ? 1 : 0);
         int leadTicks = projectile == null ? 2 : LatencyTracker.milliseconds() / 50 + 5;
         if (place.isSelected(placeOption2) && flightTicks < leadTicks + extraSteps) {
            return false;
         } else {
            this.trackedProjectile = projectile;
            return true;
         }
      }
   }

   private boolean updatePlacementStep() {
      String[] controlState = SpearReach.readSharedControlState();
      this.placementStep = this.nextPlacementStep();
      if (controlState == null) {
         if (this.placementStep == -1) {
            this.finishSequence(true);
            return false;
         }

         this.pendingBlockHit = null;
      }

      int leadTicks = LatencyTracker.milliseconds() / 50 + 5;
      int remainingTicks = controlState == null && (this.placementStep != 1 || this.trackedProjectile == null)
         ? 0
         : projectileFlightTicks(this.trackedProjectile);
      if (controlState == null) {
         if (this.placementStep == 1 && this.trackedProjectile != null && remainingTicks < leadTicks - 1) {
            this.finishSequence(false);
            return false;
         }

         if (this.placementStep == 1
            && this.trackedProjectile == null
            && this.lastProjectileVelocity != null
            && findCartCollisionTick(this.lastProjectilePosition, this.lastProjectileVelocity, 0, this.railPosition) < 3) {
            this.finishSequence(false);
            return false;
         }

         this.waitingForProjectile = this.placementStep == 1 && this.trackedProjectile != null && remainingTicks > leadTicks;

         this.selectedPlacementSlot = switch (this.placementStep) {
            case 0 -> InventoryItems.findStackInHotbar(InventoryItems::isRail);
            case 1 -> InventoryItems.findStackInHotbar(AutoCart::isTntMinecart);
            default -> findProtectionSlot();
         };
         if (this.selectedPlacementSlot != -1) {
            if (this.placementStep == 1) {
               this.pendingBlockHit = new BlockHitResult(
                  BlockAimRotation.insetBottomPoint(this.railPosition, this.targetHitPosition), Direction.UP, this.railPosition, false
               );
            } else if (this.placementStep == 0) {
               this.pendingBlockHit = BlockAimRotation.findHit(this.railPosition, this.targetHitPosition);
            } else {
               PlacementTarget target = PlacementTargets.find(this.supportBlockPosition, true);
               if (target != null) {
                  this.pendingBlockHit = target.hitResult();
               }
            }
         }

         if (this.pendingBlockHit != null) {
            return true;
         }

         if (this.placementStep == 2) {
            this.supportBlockPosition = null;
            return this.updatePlacementStep();
         }
      } else {
         this.waitingForProjectile = this.trackedProjectile != null && (remainingTicks & 1) != 0;
         this.selectedPlacementSlot = this.placementStep;
      }

      this.finishSequence(false);
      return false;
   }

   private int nextPlacementStep() {
      String[] controlState = SpearReach.readSharedControlState();
      if (controlState != null) {
         return place.isSelected(placeOption2) ? 1 : 0;
      } else if (place.isSelected(placeOption3) && this.supportBlockPosition != null && PlacementWorldQueries.isReplaceable(this.supportBlockPosition)) {
         return 2;
      } else if (place.isSelected(placeOption) && !(client.world.getBlockState(this.railPosition).getBlock() instanceof AbstractRailBlock)) {
         return 0;
      } else {
         return place.isSelected(placeOption2)
               && !this.interactionSubmitted
               && client.world.getNonSpectatingEntities(TntMinecartEntity.class, new Box(this.railPosition)).isEmpty()
            ? 1
            : -1;
      }
   }

   private static int projectileFlightTicks(PersistentProjectileEntity projectile) {
      return countFlightTicks(new BlockImpactProjectileSimulation(projectile.getEntityPos(), projectile.getVelocity(), projectile));
   }

   private static Vec3d launchVelocity(Rotation rotation, float pull) {
      Vec3d movement = client.player.getVelocity();
      Vec3d launch = Vec3d.fromPolar(rotation.pitch(), rotation.yaw()).multiply(pull * 3.0F);
      return launch.add(movement.x, client.player.isOnGround() ? 0.0 : movement.y, movement.z);
   }

   private static int findCartCollisionTick(Vec3d origin, Vec3d velocity, int elapsedTicks, BlockPos rail) {
      Box cart = new Box(rail.getX() + 0.01, rail.getY() + 0.0625, rail.getZ() + 0.01, rail.getX() + 0.99, rail.getY() + 0.7625, rail.getZ() + 0.99);
      String[] controlState = SpearReach.readSharedControlState();
      BlockImpactProjectileSimulation simulation = new BlockImpactProjectileSimulation(origin, velocity);

      for (int tick = 1; tick <= 300; tick++) {
         boolean stopped = simulation.isStopped();
         if (controlState != null) {
            return stopped ? 1 : 0;
         }

         if (stopped) {
            break;
         }

         Vec3d previous = simulation.getPosition();
         simulation.step();
         double margin = Math.max(0.0, Math.min(0.3, (elapsedTicks + tick - 2) / 20.0));
         if (cart.expand(margin).raycast(previous, simulation.getPosition()).isPresent()) {
            return tick;
         }
      }

      return -1;
   }

   private static int countFlightTicks(BlockImpactProjectileSimulation simulation) {
      int ticks = 0;

      for (String[] controlState = SpearReach.readSharedControlState(); !simulation.isStopped(); ticks++) {
         if (controlState != null) {
            return ticks;
         }

         if (ticks >= 300) {
            break;
         }

         simulation.step();
      }

      return ticks;
   }

   private static int findProtectionSlot() {
      int slabSlot = InventoryItems.findStackInHotbar(AutoCart::isSlabBlockItem);
      String[] controlState = SpearReach.readSharedControlState();
      return controlState == null && slabSlot == -1 ? InventoryItems.findStackInHotbar(AutoCart::isProtectiveBlockItem) : slabSlot;
   }

   private void finishSequence(boolean selectReturnItem) {
      String[] controlState = SpearReach.readSharedControlState();
      if (controlState == null) {
         this.resetSequence();
      }

      int returnSlot = controlState == null && !selectReturnItem ? -1 : this.resolveReturnSlot();
      if (controlState == null) {
         if (returnSlot == -1) {
            DeferredActionQueue.finish(this, true);
         } else {
            DeferredActionQueue.finish(this, false);
            InventoryItems.selectHotbarSlot(returnSlot);
         }
      } else {
         InventoryItems.selectHotbarSlot(returnSlot);
      }

      this.releaseRotation();
   }

   private int resolveReturnSlot() {
      String[] controlState = SpearReach.readSharedControlState();
      boolean slotsSelected = returnTo.isSelected(returnToOption2);
      if (controlState != null) {
         return slotsSelected ? 1 : 0;
      } else if (slotsSelected) {
         return returnSlots.chooseSelectedSlot();
      } else {
         return returnTo.isSelected(returnToOption)
            ? InventoryItems.findStackInHotbar(stack -> returnItems.isEntrySelected(stack.getItem()))
            : InventoryItems.findStackInHotbar(AutoCart::isBow);
      }
   }

   private void resetSequence() {
      initializeProjectileType();
      this.trackedProjectile = null;
      initializePositionType();
      this.railPosition = null;
      initializePositionType();
      this.supportBlockPosition = null;
      initializeVectorType();
      this.targetHitPosition = null;
      this.pendingBlockHit = null;
      this.selectedPlacementSlot = -1;
      this.interactionSubmitted = false;
      this.projectileWaitUntilTick = -1;
      initializeVectorType();
      this.lastProjectilePosition = null;
      initializeVectorType();
      this.lastProjectileVelocity = null;
   }

   private boolean isSequenceActive() {
      String[] controlState = SpearReach.readSharedControlState();
      if (controlState == null) {
         initializeProjectileType();
         return this.trackedProjectile != null ? true : this.projectileWaitUntilTick != -1;
      } else {
         return (this.projectileWaitUntilTick & 1) != 0;
      }
   }

   private void releaseRotation() {
      String[] controlState = SpearReach.readSharedControlState();
      boolean silent = silentRotations.getValue();
      if (controlState == null && silent) {
         this.rotations().beginReturn(this);
      } else {
         this.rotations().cancel(this);
      }
   }

   private void completeDisable() {
      String[] controlState = SpearReach.readSharedControlState();
      if (controlState == null) {
         if (this.rotations().beginReturn(this)) {
            return;
         }

         this.disablePending = false;
      }

      super.onDisable();
   }

   private static boolean isTntMinecart(ItemStack stack) {
      return stack.isOf(Items.TNT_MINECART);
   }

   private static boolean isBow(ItemStack stack) {
      return stack.getItem() instanceof BowItem;
   }

   private static boolean isSlabBlockItem(ItemStack stack) {
      Item item = stack.getItem();
      String[] controlState = SpearReach.readSharedControlState();
      if (controlState == null && !(item instanceof BlockItem)) {
         return false;
      } else {
         BlockItem blockItem = (BlockItem)item;
         return blockItem.getBlock() instanceof SlabBlock;
      }
   }

   private static boolean isProtectiveBlockItem(ItemStack stack) {
      Item item = stack.getItem();
      String[] controlState = SpearReach.readSharedControlState();
      if (controlState == null && !(item instanceof BlockItem)) {
         return false;
      } else {
         BlockItem blockItem = (BlockItem)item;
         boolean rail = blockItem.getBlock() instanceof AbstractRailBlock;
         return controlState != null ? rail : !rail;
      }
   }

   private static void initializeProjectileType() {
      try {
         Class.forName(PersistentProjectileEntity.class.getName(), true, PersistentProjectileEntity.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializePositionType() {
      try {
         Class.forName(BlockPos.class.getName(), true, BlockPos.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializeVectorType() {
      try {
         Class.forName(Vec3d.class.getName(), true, Vec3d.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   public static void appendBootstrapSettings(AutoCart Module) {
      CatalogSettings.append(Module, place);
      CatalogSettings.append(Module, silentRotations);
      CatalogSettings.append(Module, freshArrowsOnly);
      CatalogSettings.append(Module, returnTo);
      CatalogSettings.append(Module, returnSlots);
      CatalogSettings.append(Module, returnItems);
   }

   public static CharSequence bootstrapReturnToOption3() {
      return returnToOption3;
   }

   public static CharSequence bootstrapReturnToOption2() {
      return returnToOption2;
   }

   public static CharSequence bootstrapReturnToOption() {
      return returnToOption;
   }

   public static CharSequence bootstrapPlaceOption() {
      return placeOption;
   }

   public static CharSequence bootstrapPlaceOption2() {
      return placeOption2;
   }

   public static CharSequence bootstrapPlaceOption3() {
      return placeOption3;
   }

   public static void assignBootstrapSettings(
      AutoCart Module,
      ItemListSetting preparedReturnItems,
      ChoiceSetting preparedReturnTo,
      BooleanSetting preparedSilentRotations,
      BooleanSetting preparedFreshArrowsOnly,
      HotbarSlotsSetting preparedReturnSlots,
      MultiChoiceSetting preparedPlace
   ) {
      returnItems = preparedReturnItems;
      returnTo = preparedReturnTo;
      silentRotations = preparedSilentRotations;
      freshArrowsOnly = preparedFreshArrowsOnly;
      returnSlots = preparedReturnSlots;
      place = preparedPlace;
   }
}
