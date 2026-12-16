package dev.koth.engine.utils;

import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.block.AbstractPlantBlock;
import net.minecraft.block.AmethystClusterBlock;
import net.minecraft.block.BambooBlock;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CactusBlock;
import net.minecraft.block.CocoaBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FireBlock;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.SnowBlock;
import net.minecraft.block.SugarCaneBlock;
import net.minecraft.block.VineBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public final class SusLiveBlockHook {
   private static final SusSharedOwnActions SHARED_ACTIONS = new SusSharedOwnActions();
   private static final CopyOnWriteArrayList<SusLiveTracker> TRACKERS = new CopyOnWriteArrayList<>();
   private static final Direction[] FRUIT_NEIGHBORS = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

   private SusLiveBlockHook() {
   }

   public static void register(SusLiveTracker tracker) {
      TRACKERS.addIfAbsent(tracker);
   }

   public static void unregister(SusLiveTracker tracker) {
      TRACKERS.remove(tracker);
   }

   static void publishBlockEvent(Object world, int kind, int x, int y, int z, String name, long now, boolean nether) {
      for (SusLiveTracker tracker : TRACKERS) {
         tracker.acceptBlockEventFromWorld(world, kind, x, y, z, name, now, nether);
      }
   }

   public static void bindSharedActions(Object world, Object connection) {
      SHARED_ACTIONS.bind(world, connection, System.currentTimeMillis());
   }

   static boolean sharedSuppressNear(Object world, Object connection, int kind, String detail, int x, int y, int z) {
      return SHARED_ACTIONS.suppressNear(world, connection, kind, detail, x, y, z);
   }

   public static void onOutgoingAction(Object connection, Packet<?> packet) {
      long now = System.currentTimeMillis();
      BlockPos pos;
      boolean mining;
      if (packet instanceof PlayerInteractBlockC2SPacket use) {
         pos = use.getBlockHitResult().getBlockPos();
         mining = false;
      } else {
         if (!(packet instanceof PlayerActionC2SPacket action)
            || action.getAction() != Action.START_DESTROY_BLOCK && action.getAction() != Action.STOP_DESTROY_BLOCK) {
            SusOwnCheck.observeCommand(connection, packet, now);
            return;
         }

         pos = action.getPos();
         mining = true;
      }

      SusOwnCheck.observeInteraction(connection, pos, now, mining);
      SHARED_ACTIONS.record(connection, mining, pos.getX(), pos.getY(), pos.getZ(), now);

      for (SusLiveTracker tracker : TRACKERS) {
         tracker.recordOwnAction(connection, mining, pos.getX(), pos.getY(), pos.getZ(), now);
      }
   }

   public static void onRespawnReceived(Object connection, Object packet) {
      SusOwnCheck.beginRespawn(connection, packet);
      SHARED_ACTIONS.beginRespawn(connection, packet);

      for (SusLiveTracker tracker : TRACKERS) {
         tracker.beginRespawn(connection, packet);
      }
   }

   public static void onRespawnApplied(Object connection, Object packet, Object world) {
      SusOwnCheck.finishRespawn(connection, packet);
      SHARED_ACTIONS.finishRespawn(connection, packet, world);

      for (SusLiveTracker tracker : TRACKERS) {
         tracker.finishRespawn(connection, packet, world);
      }
   }

   private static <T extends Comparable<T>> boolean changed(BlockState before, BlockState after, Property<T> property) {
      return before.contains(property) && after.contains(property) && !before.get(property).equals(after.get(property));
   }

   static boolean naturalBlockClass(Class<?> blockClass) {
      return PlantBlock.class.isAssignableFrom(blockClass)
         || AbstractPlantBlock.class.isAssignableFrom(blockClass)
         || CactusBlock.class.isAssignableFrom(blockClass)
         || SugarCaneBlock.class.isAssignableFrom(blockClass)
         || BambooBlock.class.isAssignableFrom(blockClass)
         || VineBlock.class.isAssignableFrom(blockClass)
         || CocoaBlock.class.isAssignableFrom(blockClass)
         || LeavesBlock.class.isAssignableFrom(blockClass)
         || FireBlock.class.isAssignableFrom(blockClass)
         || SnowBlock.class.isAssignableFrom(blockClass)
         || AmethystClusterBlock.class.isAssignableFrom(blockClass);
   }

   public static void onBlockChange(Object world, BlockPos pos, BlockState before, BlockState after) {
      if (!TRACKERS.isEmpty() && before != null && after != null && before != after) {
         if (world instanceof ClientWorld clientWorld && pos != null) {
            SusSyntheticZoneAnalyzer.invalidate(clientWorld, pos.getX() >> 4, pos.getZ() >> 4);
         }

         long now = System.currentTimeMillis();
         String name = SusLiveEventCodec.blockIdentifier(Registries.BLOCK.getId(after.getBlock()));
         int kind = -1;
         boolean beforeFluid = before.getBlock() instanceof FluidBlock || before.isOf(Blocks.BUBBLE_COLUMN);
         boolean afterFluid = after.getBlock() instanceof FluidBlock || after.isOf(Blocks.BUBBLE_COLUMN);
         boolean beforeHardening = before.isOf(Blocks.COBBLESTONE) || before.isOf(Blocks.STONE) || before.isOf(Blocks.OBSIDIAN) || before.isOf(Blocks.BASALT);
         if (SusBlockTransition.fluidChange(beforeFluid, afterFluid, before.isAir(), after.isAir(), beforeHardening)) {
            kind = 9;
         } else if (before.getBlock() == after.getBlock()) {
            boolean increased = false;
            boolean kind10Changed = false;

            for (Property<?> property : before.getProperties()) {
               if (after.contains(property)) {
                  String propertyName = property.getName();
                  if (SusBlockTransition.kind10PropertyChanged(propertyName, before.get(property), after.get(property))) {
                     kind10Changed = true;
                  }

                  if (property instanceof IntProperty integer
                     && SusBlockTransition.growthPropertyIncreased(propertyName, (Integer)before.get(integer), (Integer)after.get(integer))) {
                     increased = true;
                  }
               }
            }

            boolean berries = before.contains(Properties.BERRIES)
               && after.contains(Properties.BERRIES)
               && !(Boolean)before.get(Properties.BERRIES)
               && (Boolean)after.get(Properties.BERRIES);
            kind = SusBlockTransition.sameBlock(
               changed(before, after, Properties.WATERLOGGED),
               before.getBlock() instanceof BarrelBlock && before.contains(Properties.OPEN),
               changed(before, after, Properties.OPEN),
               kind10Changed,
               berries,
               increased
            );
         } else if (!SusBlockTransition.naturalAppearance(before.isAir(), naturalBlockClass(after.getBlock().getClass()))
            && (!(before.getBlock() instanceof AmethystClusterBlock) || !(after.getBlock() instanceof AmethystClusterBlock))) {
            if (SusBlockTransition.naturalDisappearance(after.isAir(), naturalBlockClass(before.getBlock().getClass()))) {
               kind = 8;
               name = SusLiveEventCodec.blockIdentifier(Registries.BLOCK.getId(before.getBlock()));
            } else {
               boolean solidRender = world instanceof BlockView view && after.isSolidBlock(view, pos);
               Boolean beforeC0684 = referenceSolidPredicate(before, world, pos);
               Boolean afterC0684 = referenceSolidPredicate(after, world, pos);
               boolean changedToSolidShape = Boolean.FALSE.equals(beforeC0684) && Boolean.TRUE.equals(afterC0684);
               kind = SusBlockTransition.differentBlock(
                  after.isAir(),
                  after.isReplaceable(),
                  solidRender,
                  before.isAir(),
                  beforeFluid,
                  naturalBlockClass(before.getBlock().getClass()),
                  naturalBlockClass(after.getBlock().getClass()),
                  changedToSolidShape
               );
               if (kind == 11) {
                  boolean nearbyEvent19 = false;
                  boolean backed = false;

                  for (SusLiveTracker tracker : TRACKERS) {
                     nearbyEvent19 |= tracker.hasRecentMobEvidence(world, pos.getX(), pos.getY(), pos.getZ(), now, 3000L);
                     backed |= tracker.hasTransitionBacking(world, 11, pos.getX(), pos.getY(), pos.getZ(), now);
                  }

                  boolean clientWorld = world instanceof ClientWorld;
                  boolean isDoor = after.getBlock() instanceof DoorBlock;
                  boolean mobOnly = clientWorld
                     && !nearbyEvent19
                     && (backed || isDoor)
                     && SusMobActivityFilter.mobOnly((ClientWorld)world, MinecraftClient.getInstance().player, pos.getX(), pos.getY(), pos.getZ(), 1.5);
                  kind = SusDoorMobOnly.classify(kind, nearbyEvent19, clientWorld, backed, isDoor, mobOnly);
               }

               if (kind != 11) {
                  if (kind == 12) {
                     int fruitKind = fruitTransitionKind(world, pos, before, now);
                     if (fruitKind == 8) {
                        kind = 8;
                        name = SusLiveEventCodec.blockIdentifier(Registries.BLOCK.getId(before.getBlock()));
                     }
                  }
               } else {
                  kind = SusFruitCorrelation.classifyPlacement(kind, after.isOf(Blocks.MELON) || after.isOf(Blocks.PUMPKIN));
               }

               if (kind == 11 || kind == 12 && after.isAir()) {
                  name = SusLiveEventCodec.blockIdentifier(Registries.BLOCK.getId(before.getBlock()));
               }
            }
         } else {
            kind = 8;
         }

         if (kind >= 0) {
            boolean nether = world instanceof ClientWorld clientWorld && clientWorld.getRegistryKey().equals(World.NETHER);
            if (nether && (kind == 11 || kind == 12)) {
               boolean backed = false;

               for (SusLiveTracker tracker : TRACKERS) {
                  if (tracker.hasTransitionBacking(world, kind, pos.getX(), pos.getY(), pos.getZ(), now)) {
                     backed = true;
                     break;
                  }
               }

               String beforeId = SusLiveEventCodec.blockIdentifier(Registries.BLOCK.getId(before.getBlock()));
               String afterId = SusLiveEventCodec.blockIdentifier(Registries.BLOCK.getId(after.getBlock()));
               kind = SusNetherTransition.classify(kind, true, backed, beforeId, afterId);
            }

            publishBlockEvent(world, kind, pos.getX(), pos.getY(), pos.getZ(), name, now, nether);
         }
      }
   }

   private static Boolean referenceSolidPredicate(BlockState state, Object world, BlockPos pos) {
      if (!(world instanceof BlockView view)) {
         return null;
      } else {
         String id = SusLiveEventCodec.blockIdentifier(Registries.BLOCK.getId(state.getBlock()));
         boolean hasAxis = state.contains(Properties.AXIS);
         boolean verticalAxis = hasAxis && state.get(Properties.AXIS) == Axis.Y;
         return SusC0684Classifier.predicate(id, state.isSolidBlock(view, pos), hasAxis, verticalAxis);
      }
   }

   private static int fruitTransitionKind(Object world, BlockPos pos, BlockState before, long now) {
      SusFruitCorrelation.Fruit fruit = before.isOf(Blocks.MELON)
         ? SusFruitCorrelation.Fruit.MELON
         : (before.isOf(Blocks.PUMPKIN) ? SusFruitCorrelation.Fruit.PUMPKIN : SusFruitCorrelation.Fruit.NONE);
      if (fruit != SusFruitCorrelation.Fruit.NONE && world instanceof BlockView view) {
         for (SusLiveTracker tracker : TRACKERS) {
            if (tracker.hasRecentPlaceEvidence(world, pos.getX(), pos.getY(), pos.getZ(), now, 1500L)) {
               return 12;
            }
         }

         for (Direction direction : FRUIT_NEIGHBORS) {
            BlockState neighbor = view.getBlockState(pos.offset(direction));
            SusFruitCorrelation.Stem stem = SusFruitCorrelation.Stem.NONE;
            boolean attachedFacesFruit = false;
            int age = 0;
            if (fruit == SusFruitCorrelation.Fruit.MELON && neighbor.isOf(Blocks.ATTACHED_MELON_STEM)) {
               stem = SusFruitCorrelation.Stem.MELON_ATTACHED;
               attachedFacesFruit = neighbor.contains(Properties.HORIZONTAL_FACING) && neighbor.get(Properties.HORIZONTAL_FACING) == direction.getOpposite();
            } else if (fruit == SusFruitCorrelation.Fruit.PUMPKIN && neighbor.isOf(Blocks.ATTACHED_PUMPKIN_STEM)) {
               stem = SusFruitCorrelation.Stem.PUMPKIN_ATTACHED;
               attachedFacesFruit = neighbor.contains(Properties.HORIZONTAL_FACING) && neighbor.get(Properties.HORIZONTAL_FACING) == direction.getOpposite();
            } else if (fruit == SusFruitCorrelation.Fruit.MELON && neighbor.isOf(Blocks.MELON_STEM)) {
               stem = SusFruitCorrelation.Stem.MELON_GROWING;
               if (neighbor.contains(Properties.AGE_7)) {
                  age = (Integer)neighbor.get(Properties.AGE_7);
               }
            } else if (fruit == SusFruitCorrelation.Fruit.PUMPKIN && neighbor.isOf(Blocks.PUMPKIN_STEM)) {
               stem = SusFruitCorrelation.Stem.PUMPKIN_GROWING;
               if (neighbor.contains(Properties.AGE_7)) {
                  age = (Integer)neighbor.get(Properties.AGE_7);
               }
            }

            int result = SusFruitCorrelation.classify(12, fruit, stem, attachedFacesFruit, age, false);
            if (result == 8) {
               return result;
            }
         }

         return 12;
      } else {
         return 12;
      }
   }
}
