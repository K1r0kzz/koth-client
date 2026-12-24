package dev.koth.visuals.render.placeanim;
import dev.koth.visuals.render.placeanim.PlaceAnimationMotion;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.mixin.WorldRendererInvokerMixin;
import dev.koth.visuals.module.ModuleManager;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.Vector2f;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.ReadableContainer;
import org.joml.Vector3fc;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.render.PlaceAnimationModule;
public final class PlaceAnimationRenderer {
   private static final int MAX_GROUPS = 96;
   private static final int MAX_PIECES = 8;
   private static final double OTHERS_RANGE = 48.0;
   private static final double REACH = 7.5;
   private static final long HANDOFF_LIMIT = 4000000000L;
   private static final float HANDOFF_INSET = 0.9985F;
   private static final float GLOW_SHELL = 1.006F;
   private static final float GLOW_TEXTURED = 0.95F;
   private static final float BREAK_PART = 0.8F;
   @Nullable
   private static RenderLayer glowType;
   private static final Map<SpriteContents, Boolean> solidTextures = new WeakHashMap<>();
   private static final List<PlaceAnimationRenderer.Group> groups = new ArrayList<>();
   private static volatile PlaceAnimationRenderer.HiddenBlocks hidden = PlaceAnimationRenderer.HiddenBlocks.NONE;
   private static int awaiting;
   private static int placing;
   @Nullable
   private static ItemPlacementContext placeContext;
   private static final List<PlaceAnimationRenderer.PlacedBlock> placed = new ArrayList<>();
   @Nullable
   private static BlockPos breakingPos;
   @Nullable
   private static BlockState breakingState;
   @Nullable
   private static BlockState serverOld;
   @Nullable
   private static ClientWorld lastLevel;
   private static long frameNanos;
   private static final PlaceAnimationMotion.Pose pose = new PlaceAnimationMotion.Pose();
   @Nullable
   private static String lastError;
   private static float frozen = -1.0F;
   private static boolean trace;
   private static boolean checking;
   private static final Long2ObjectOpenHashMap<long[]> copiedHidden = new Long2ObjectOpenHashMap();
   private static final Long2ObjectOpenHashMap<long[]> meshedHidden = new Long2ObjectOpenHashMap();
   private static int gaps;
   private static int checkedFrames;
   private static boolean rush;
   private static final int[] QUAD_AS_TRIANGLES = new int[]{0, 1, 2, 0, 2, 3};
   private static final Direction[] FACES = new Direction[]{
      Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null
   };

   private PlaceAnimationRenderer() {
   }

   public static void placeStarted(ItemPlacementContext context) {
      if (context.getWorld().isClient()) {
         if (placing++ == 0) {
            placed.clear();
            placeContext = context;
         }
      }
   }

   public static void placeEnded(ItemPlacementContext context, ActionResult result) {
      if (context.getWorld().isClient() && placing != 0) {
         if (--placing <= 0) {
            ItemPlacementContext itemPlacementContext = placeContext;
            placeContext = null;
            if (trace) {
               KothBase.LOGGER
                  .info("Place animation trace: placed {} -> {}, module {}", new Object[]{placed, result, ModuleManager.PLACE_ANIMATION.enabled()});
            }

            if (!placed.isEmpty() && result.isAccepted() && itemPlacementContext != null && ModuleManager.PLACE_ANIMATION.enabled()) {
               Direction direction = itemPlacementContext.canReplaceExisting() ? Direction.DOWN : itemPlacementContext.getSide().getOpposite();

               try {
                  startPlaced(new ArrayList<>(placed), direction);
               } catch (RuntimeException exception) {
                  report(exception);
               }
            }

            placed.clear();
         }
      }
   }

   public static void blockChanged(BlockPos pos, BlockState state, BlockState newState) {
      if (trace) {
         KothBase.LOGGER.info("Place animation trace: {} {} -> {} (placing {})", new Object[]{pos.toShortString(), state, newState, placing});
      }

      if (placing > 0) {
         if (animatable(state, newState) && placed.size() < 8) {
            placed.add(new PlaceAnimationRenderer.PlacedBlock(pos.toImmutable(), newState));
         }
      } else {
         if (!groups.isEmpty()) {
            changedUnder(pos, newState);
         }
      }
   }

   public static void destroyStarted(BlockPos pos) {
      MinecraftClient client = MinecraftClient.getInstance();
      breakingPos = null;
      breakingState = null;
      if (client.world != null && ModuleManager.PLACE_ANIMATION.enabled() && ModuleManager.PLACE_ANIMATION.breaking.enabled()) {
         BlockState newState = client.world.getBlockState(pos);
         if (newState.getRenderType() == BlockRenderType.MODEL && !newState.isAir()) {
            breakingPos = pos.toImmutable();
            breakingState = newState;
         }
      }
   }

   public static void destroyEnded(boolean returnValueZ) {
      BlockPos pos = breakingPos;
      BlockState newState = breakingState;
      breakingPos = null;
      breakingState = null;
      MinecraftClient client = MinecraftClient.getInstance();
      if (returnValueZ && pos != null && newState != null && client.world != null && client.world.getBlockState(pos).getBlock() != newState.getBlock()) {
         try {
            startBroken(client.world, pos, newState);
         } catch (RuntimeException exception) {
            report(exception);
         }
      }
   }

   public static void serverUpdateStarted(BlockPos pos) {
      MinecraftClient client = MinecraftClient.getInstance();
      serverOld = client.world != null && ModuleManager.PLACE_ANIMATION.enabled() ? client.world.getBlockState(pos) : null;
   }

   public static void serverUpdateEnded(BlockPos pos) {
      BlockState state = serverOld;
      serverOld = null;
      MinecraftClient client = MinecraftClient.getInstance();
      if (state != null && client.world != null && client.player != null) {
         BlockState blockState = client.world.getBlockState(pos);
         if (blockState != state && animatable(state, blockState) && (state.isAir() || state.isReplaceable())) {
            try {
               if (join(client.world, pos.toImmutable(), blockState)) {
                  return;
               }

               if (!ModuleManager.PLACE_ANIMATION.others.enabled()) {
                  return;
               }

               Vec3d position = Vec3d.ofCenter(pos);
               if (position.squaredDistanceTo(client.player.getEyePos()) > 2304.0) {
                  return;
               }

               AbstractClientPlayerEntity abstractClientPlayerEntity = placer(client, position);
               if (abstractClientPlayerEntity != null) {
                  startPlaced(List.of(new PlaceAnimationRenderer.PlacedBlock(pos.toImmutable(), blockState)), guessFace(client.world, pos, abstractClientPlayerEntity.getEyePos()));
               }
            } catch (RuntimeException exception) {
               report(exception);
            }
         }
      }
   }

   private static boolean join(ClientWorld context, BlockPos pos, BlockState newState) {
      for (PlaceAnimationRenderer.Group group : groups) {
         if (!group.breaking && group.phase == PlaceAnimationRenderer.Phase.GROWING && group.pieces.size() < 8 && !(group.age(frameTime()) > 0.9F)) {
            for (PlaceAnimationRenderer.Piece piece : group.pieces) {
               if (piece.pos.getManhattanDistance(pos) == 1 && !piece.pos.equals(pos)) {
                  group.pieces.add(new PlaceAnimationRenderer.Piece(pos, newState, context));
                  publish();
                  return true;
               }
            }
         }
      }

      return false;
   }

   @Nullable
   private static AbstractClientPlayerEntity placer(MinecraftClient client, Vec3d position) {
      for (AbstractClientPlayerEntity abstractClientPlayerEntity : client.world.getPlayers()) {
         if (abstractClientPlayerEntity != client.player && abstractClientPlayerEntity.handSwinging && abstractClientPlayerEntity.getEyePos().squaredDistanceTo(position) < 56.25) {
            return abstractClientPlayerEntity;
         }
      }

      return null;
   }

   private static Direction guessFace(ClientWorld context, BlockPos pos, Vec3d position) {
      if (context.getBlockState(pos.down()).isSideSolidFullSquare(context, pos.down(), Direction.UP)) {
         return Direction.DOWN;
      } else {
         Direction direction = Direction.DOWN;
         double center = Double.MAX_VALUE;

         for (Direction value : Direction.values()) {
            BlockPos offset = pos.offset(value);
            if (context.getBlockState(offset).isSideSolidFullSquare(context, offset, value.getOpposite())) {
               double distanceSq = Vec3d.ofCenter(offset).squaredDistanceTo(position);
               if (distanceSq < center) {
                  center = distanceSq;
                  direction = value;
               }
            }
         }

         return direction;
      }
   }

   private static boolean animatable(BlockState state, BlockState newState) {
      return !newState.isAir() && state.getBlock() != newState.getBlock() && (newState.getRenderType() == BlockRenderType.MODEL || newState.hasBlockEntity());
   }

   private static void startPlaced(List<PlaceAnimationRenderer.PlacedBlock> placedBlocks, Direction direction) {
      MinecraftClient client = MinecraftClient.getInstance();
      ClientWorld world = client.world;
      if (world != null) {
         for (PlaceAnimationRenderer.PlacedBlock placedBlock : placedBlocks) {
            drop(placedBlock.pos);
         }

         ArrayList<PlaceAnimationRenderer.Piece> pieces = new ArrayList<>(placedBlocks.size());
         Box box = null;

         label47:
         for (PlaceAnimationRenderer.PlacedBlock placedBlock : placedBlocks) {
            BlockState state = world.getBlockState(placedBlock.pos);
            if (state.getBlock() == placedBlock.state.getBlock()) {
               for (PlaceAnimationRenderer.Piece piece : pieces) {
                  if (piece.pos.equals(placedBlock.pos)) {
                     continue label47;
                  }
               }

               pieces.add(new PlaceAnimationRenderer.Piece(placedBlock.pos, state, world));
               Box startPlacedBox = shapeBounds(world, placedBlock.pos, state);
               box = box == null ? startPlacedBox : box.union(startPlacedBox);
            }
         }

         if (!pieces.isEmpty() && box != null) {
            PlaceAnimationModule module = ModuleManager.PLACE_ANIMATION;
            PlaceAnimationMotion.Style motionStyle = module.motionStyle();
            Vec3d position = pivot(box, direction, motionStyle.fromFace());
            add(new PlaceAnimationRenderer.Group(pieces, position, direction, motionStyle, module.bounce.floatValue(), module.duration.floatValue(), false, System.nanoTime()));
            publish();
         }
      }
   }

   private static void startBroken(ClientWorld context, BlockPos pos, BlockState newState) {
      drop(pos);
      PlaceAnimationModule placeAnimationModule = ModuleManager.PLACE_ANIMATION;
      Box box = shapeBounds(context, pos, newState);
      List list = List.of(new PlaceAnimationRenderer.Piece(pos, newState, context));
      add(
         new PlaceAnimationRenderer.Group(
            list,
            box.getCenter(),
            Direction.DOWN,
            PlaceAnimationMotion.Style.POP,
            placeAnimationModule.bounce.floatValue(),
            placeAnimationModule.duration.floatValue() * 0.8F,
            true,
            System.nanoTime()
         )
      );
   }

   private static void add(PlaceAnimationRenderer.Group group) {
      if (groups.size() >= 96) {
         finish(groups.removeFirst());
      }

      groups.add(group);
   }

   private static Vec3d pivot(Box box, Direction direction, boolean newState) {
      Vec3d position = box.getCenter();
      if (!newState) {
         return position;
      } else {
         return switch (direction) {
            case DOWN -> new Vec3d(position.x, box.minY, position.z);
            case UP -> new Vec3d(position.x, box.maxY, position.z);
            case NORTH -> new Vec3d(position.x, position.y, box.minZ);
            case SOUTH -> new Vec3d(position.x, position.y, box.maxZ);
            case WEST -> new Vec3d(box.minX, position.y, position.z);
            case EAST -> new Vec3d(box.maxX, position.y, position.z);
            default -> throw new MatchException(null, null);
         };
      }
   }

   private static Box shapeBounds(ClientWorld context, BlockPos pos, BlockState newState) {
      VoxelShape voxelShape = newState.getOutlineShape(context, pos);
      return voxelShape.isEmpty() ? new Box(pos) : voxelShape.getBoundingBox().offset(pos);
   }

   private static void changedUnder(BlockPos pos, BlockState state) {
      boolean newState = false;

      for (int face = groups.size() - 1; face >= 0; face--) {
         PlaceAnimationRenderer.Group group = groups.get(face);

         for (int placer = group.pieces.size() - 1; placer >= 0; placer--) {
            PlaceAnimationRenderer.Piece piece = group.pieces.get(placer);
            if (piece.pos.equals(pos)) {
               if (group.breaking) {
                  if (!state.isAir()) {
                     groups.remove(face);
                  }
                  break;
               }

               if (state.getBlock() == piece.state.getBlock()) {
                  newState |= piece.restate(state);
               } else {
                  group.pieces.remove(placer);
                  if (group.phase == PlaceAnimationRenderer.Phase.HANDOFF && !piece.meshed) {
                     awaiting--;
                  }

                  newState = true;
               }
            }
         }

         if (group.pieces.isEmpty()) {
            groups.remove(face);
         }
      }

      if (newState) {
         publish();
      }
   }

   private static void drop(BlockPos pos) {
      boolean result = false;

      for (int newState = groups.size() - 1; newState >= 0; newState--) {
         PlaceAnimationRenderer.Group group = groups.get(newState);
         if (group.pieces.removeIf(piece -> {
            if (piece.pos.equals(pos)) {
               if (group.phase == PlaceAnimationRenderer.Phase.HANDOFF && !piece.meshed) {
                  awaiting--;
               }

               return true;
            } else {
               return false;
            }
         })) {
            result = true;
         }

         if (group.pieces.isEmpty()) {
            groups.remove(newState);
         }
      }

      if (result) {
         publish();
      }
   }

   public static void clear() {
      MinecraftClient client = MinecraftClient.getInstance();

      for (PlaceAnimationRenderer.Group group : groups) {
         if (!group.breaking && group.phase == PlaceAnimationRenderer.Phase.GROWING) {
            dirty(client, group);
         }
      }

      groups.clear();
      awaiting = 0;
      placing = 0;
      placed.clear();
      placeContext = null;
      publish();
   }

   private static void finish(PlaceAnimationRenderer.Group group) {
      if (!group.breaking && group.phase == PlaceAnimationRenderer.Phase.GROWING) {
         publish();
         dirty(MinecraftClient.getInstance(), group);
      }

      if (group.phase == PlaceAnimationRenderer.Phase.HANDOFF) {
         for (PlaceAnimationRenderer.Piece piece : group.pieces) {
            if (!piece.meshed) {
               awaiting--;
            }
         }
      }
   }

   private static void publish() {
      hidden = collect(groups);
   }

   private static PlaceAnimationRenderer.HiddenBlocks collect(List<PlaceAnimationRenderer.Group> groups) {
      int result = 0;

      for (PlaceAnimationRenderer.Group group : groups) {
         if (!group.breaking && group.phase == PlaceAnimationRenderer.Phase.GROWING) {
            result += group.pieces.size();
         }
      }

      if (result == 0) {
         return PlaceAnimationRenderer.HiddenBlocks.NONE;
      } else {
         long[] bounds = new long[result];
         BlockState[] states = new BlockState[result];
         byte[] center = new byte[result];
         byte[] placer = new byte[result];
         ClientWorld world = MinecraftClient.getInstance().world;
         int entry = 0;

         for (PlaceAnimationRenderer.Group group : groups) {
            if (!group.breaking && group.phase == PlaceAnimationRenderer.Phase.GROWING) {
               for (PlaceAnimationRenderer.Piece piece : group.pieces) {
                  bounds[entry] = piece.pos.asLong();
                  states[entry] = piece.replacement;
                  if (world != null) {
                     center[entry] = (byte)openLight(world, piece.pos, LightType.SKY);
                     placer[entry] = (byte)openLight(world, piece.pos, LightType.BLOCK);
                  }

                  entry++;
               }
            }
         }

         return new PlaceAnimationRenderer.HiddenBlocks(bounds, states, center, placer);
      }
   }

   public static void hideIn(@Nullable ReadableContainer<BlockState> readableContainer, int result, int newState, int face) {
      PlaceAnimationRenderer.HiddenBlocks hiddenBlocks = hidden;
      if (hiddenBlocks.positions.length != 0 && readableContainer instanceof PalettedContainer palettedContainer) {
         for (int piece = 0; piece < hiddenBlocks.positions.length; piece++) {
            long entry = hiddenBlocks.positions[piece];
            int side = BlockPos.unpackLongX(entry);
            int neighbor = BlockPos.unpackLongY(entry);
            int distanceSq = BlockPos.unpackLongZ(entry);
            if (ChunkSectionPos.getSectionCoord(side) == result
               && ChunkSectionPos.getSectionCoord(neighbor) == newState
               && ChunkSectionPos.getSectionCoord(distanceSq) == face) {
               palettedContainer.swapUnsafe(side & 15, neighbor & 15, distanceSq & 15, hiddenBlocks.replacements[piece]);
            }
         }
      }
   }

   private static int openLight(ClientWorld context, BlockPos pos, LightType lightType) {
      int face = 0;

      for (Direction direction : Direction.values()) {
         int state = context.getLightLevel(lightType, pos.offset(direction));
         if (lightType == LightType.SKY && direction == Direction.UP && state == 15) {
            return 15;
         }

         face = Math.max(face, state - 1);
      }

      return face;
   }

   @Nullable
   public static PlaceAnimationRenderer.LightSample lightIn(int baseX, int result, int newState) {
      PlaceAnimationRenderer.HiddenBlocks hiddenBlocks = hidden;
      if (hiddenBlocks.positions.length == 0) {
         return null;
      } else {
         int center = 0;
         long[] placer = new long[hiddenBlocks.positions.length];
         byte[] piece = new byte[hiddenBlocks.positions.length];
         byte[] entry = new byte[hiddenBlocks.positions.length];

         for (int state = 0; state < hiddenBlocks.positions.length; state++) {
            long side = hiddenBlocks.positions[state];
            int distanceSq = ChunkSectionPos.getSectionCoord(BlockPos.unpackLongX(side)) - baseX;
            int bounds = ChunkSectionPos.getSectionCoord(BlockPos.unpackLongY(side)) - result;
            int deltaSectionCoord = ChunkSectionPos.getSectionCoord(BlockPos.unpackLongZ(side)) - newState;
            if (distanceSq >= 0 && distanceSq < 3 && bounds >= 0 && bounds < 3 && deltaSectionCoord >= 0 && deltaSectionCoord < 3) {
               placer[center] = side;
               piece[center] = hiddenBlocks.sky[state];
               entry[center] = hiddenBlocks.block[state];
               center++;
            }
         }

         return center == 0 ? null : new PlaceAnimationRenderer.LightSample(Arrays.copyOf(placer, center), Arrays.copyOf(piece, center), Arrays.copyOf(entry, center));
      }
   }

   public static void lightIn(ChunkNibbleArray[] chunkNibbleArrays, int result, int newState, int face) {
      PlaceAnimationRenderer.HiddenBlocks hiddenBlocks = hidden;
      if (hiddenBlocks.positions.length != 0) {
         boolean[] placer = new boolean[chunkNibbleArrays.length];

         for (int piece = 0; piece < hiddenBlocks.positions.length; piece++) {
            long entry = hiddenBlocks.positions[piece];
            int side = BlockPos.unpackLongX(entry);
            int neighbor = BlockPos.unpackLongY(entry);
            int distanceSq = BlockPos.unpackLongZ(entry);
            if (ChunkSectionPos.getSectionCoord(side) == result
               && ChunkSectionPos.getSectionCoord(neighbor) == newState
               && ChunkSectionPos.getSectionCoord(distanceSq) == face) {
               for (int bounds = 0; bounds < chunkNibbleArrays.length && bounds < 2; bounds++) {
                  ChunkNibbleArray chunkNibbleArray = chunkNibbleArrays[bounds];
                  byte style = bounds == LightType.SKY.ordinal() ? hiddenBlocks.sky[piece] : hiddenBlocks.block[piece];
                  if (chunkNibbleArray != null && chunkNibbleArray.get(side & 15, neighbor & 15, distanceSq & 15) != style) {
                     if (!placer[bounds]) {
                        chunkNibbleArray = chunkNibbleArray.copy();
                        chunkNibbleArrays[bounds] = chunkNibbleArray;
                        placer[bounds] = true;
                     }

                     chunkNibbleArray.set(side & 15, neighbor & 15, distanceSq & 15, style);
                  }
               }
            }
         }
      }
   }

   public static void sectionCopied(int unpackX, int result, int newState) {
      if (checking) {
         copiedHidden.put(ChunkSectionPos.asLong(unpackX, result, newState), hiddenIn(unpackX, result, newState));
      }

      if (awaiting > 0) {
         for (PlaceAnimationRenderer.Group group : groups) {
            if (group.phase == PlaceAnimationRenderer.Phase.HANDOFF) {
               for (PlaceAnimationRenderer.Piece piece : group.pieces) {
                  if (!piece.copied && piece.in(unpackX, result, newState)) {
                     piece.copied = true;
                  }
               }
            }
         }
      }
   }

   public static void sectionMeshed(int unpackX, int result, int newState) {
      if (checking) {
         long face = ChunkSectionPos.asLong(unpackX, result, newState);
         long[] placer = copiedHidden.get(face);
         if (placer != null) {
            meshedHidden.put(face, placer);
         }
      }

      if (awaiting > 0) {
         for (PlaceAnimationRenderer.Group group : groups) {
            if (group.phase == PlaceAnimationRenderer.Phase.HANDOFF) {
               for (PlaceAnimationRenderer.Piece piece : group.pieces) {
                  if (piece.copied && !piece.meshed && piece.in(unpackX, result, newState)) {
                     piece.meshed = true;
                     awaiting--;
                  }
               }
            }
         }
      }
   }

   private static void dirty(MinecraftClient client, PlaceAnimationRenderer.Group group) {
      if (client.worldRenderer instanceof WorldRendererInvokerMixin worldRendererInvokerMixin) {
         for (PlaceAnimationRenderer.Piece piece : group.pieces) {
            worldRendererInvokerMixin.kothv$setBlockDirty(piece.pos, true);
         }
      }
   }

   public static void beginFrame() {
      frameNanos = System.nanoTime();
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.world != lastLevel) {
         lastLevel = client.world;
         groups.clear();
         awaiting = 0;
         publish();
      } else if (!groups.isEmpty()) {
         if (!ModuleManager.PLACE_ANIMATION.enabled()) {
            clear();
         } else {
            boolean result = false;

            for (int newState = groups.size() - 1; newState >= 0; newState--) {
               PlaceAnimationRenderer.Group group = groups.get(newState);
               if (!client.world.isPosLoaded(group.pieces.getFirst().pos)) {
                  if (group.phase == PlaceAnimationRenderer.Phase.HANDOFF) {
                     for (PlaceAnimationRenderer.Piece piece : group.pieces) {
                        if (!piece.meshed) {
                           awaiting--;
                        }
                     }
                  }

                  result |= group.phase == PlaceAnimationRenderer.Phase.GROWING && !group.breaking;
                  groups.remove(newState);
               } else if (group.phase == PlaceAnimationRenderer.Phase.GROWING) {
                  if (!(group.age(frameNanos) < 1.0F)) {
                     if (group.breaking) {
                        groups.remove(newState);
                     } else {
                        group.phase = PlaceAnimationRenderer.Phase.HANDOFF;
                        group.releasedAt = frameNanos;
                        awaiting = awaiting + group.pieces.size();
                        result = true;
                        if (rush) {
                           dirty(client, group);
                           awaiting = awaiting - group.pieces.size();
                           groups.remove(newState);
                        }
                     }
                  }
               } else {
                  boolean center = true;

                  for (PlaceAnimationRenderer.Piece piece : group.pieces) {
                     if (piece.meshed) {
                        piece.settledFrames++;
                     }

                     center &= piece.meshed && piece.settledFrames >= 2;
                  }

                  if (center || frameNanos - group.releasedAt > 4000000000L) {
                     for (PlaceAnimationRenderer.Piece piece : group.pieces) {
                        if (!piece.meshed) {
                           awaiting--;
                        }
                     }

                     groups.remove(newState);
                  }
               }
            }

            if (result) {
               publish();

               for (PlaceAnimationRenderer.Group group : groups) {
                  if (group.phase == PlaceAnimationRenderer.Phase.HANDOFF && group.releasedAt == frameNanos) {
                     dirty(client, group);
                  }
               }
            }

            if (awaiting < 0) {
               awaiting = 0;
            }
         }
      }
   }

   public static void submit(MatrixStack matrices, WorldRenderState worldRenderState, OrderedRenderCommandQueueImpl orderedRenderCommandQueueImpl) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (checking && client.world != null) {
         check(client.world);
      }

      if (!groups.isEmpty() && client.world != null) {
         try {
            Vec3d position = worldRenderState.cameraRenderState.pos;
            PlaceAnimationModule placeAnimationModule = ModuleManager.PLACE_ANIMATION;
            Palette palette = Palette.resolve(placeAnimationModule.palette.get(), placeAnimationModule.color.argb());
            float entry = placeAnimationModule.glow.floatValue();
            BlockEntityRenderManager blockEntityRenderManager = client.getBlockEntityRenderDispatcher();
            float side = client.getRenderTickCounter().getTickProgress(false);

            for (PlaceAnimationRenderer.Group group : groups) {
               float bounds = group.phase == PlaceAnimationRenderer.Phase.HANDOFF ? 1.0F : Math.min(group.age(frameNanos), 1.0F);
               if (group.breaking) {
                  PlaceAnimationMotion.broken(bounds, pose);
               } else {
                  PlaceAnimationMotion.placed(group.style, bounds, group.bounce, pose);
               }

               float center = group.phase == PlaceAnimationRenderer.Phase.HANDOFF ? 0.9985F : 1.0F;
               float style = entry * pose.glow;

               for (PlaceAnimationRenderer.Piece piece : group.pieces) {
                  matrices.push();
                  transform(matrices, group, piece, position, center);
                  if (piece.model) {
                     orderedRenderCommandQueueImpl.submitMovingBlock(matrices, piece.render);
                  }

                  if (piece.blockEntity && !group.breaking) {
                     BlockEntity blockEntity = client.world.getBlockEntity(piece.pos);
                     if (blockEntity != null) {
                        BlockEntityRenderState renderState = blockEntityRenderManager.getRenderState(blockEntity, side, null);
                        if (renderState != null) {
                           blockEntityRenderManager.render(renderState, matrices, orderedRenderCommandQueueImpl, worldRenderState.cameraRenderState);
                        }
                     }
                  }

                  if (style > 0.004F && piece.model) {
                     List parts = piece.parts(client);
                     int firstColor = palette.first;
                     int secondColor = palette.second;
                     orderedRenderCommandQueueImpl.submitCustom(matrices, RenderLayers.dragonRays(), (context, vertexConsumer) -> shell(context, vertexConsumer, parts, style, firstColor, secondColor, true));
                     if (piece.seeThrough(parts)) {
                        if (glowType == null) {
                           glowType = RenderLayers.energySwirl(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE, 0.0F, 0.0F);
                        }

                        orderedRenderCommandQueueImpl.submitCustom(matrices, glowType, (submitCustomEntry, vertexConsumer) -> shell(submitCustomEntry, vertexConsumer, parts, style, firstColor, secondColor, false));
                     }
                  }

                  matrices.pop();
               }
            }
         } catch (RuntimeException exception) {
            report(exception);
         }
      }
   }

   private static long[] hiddenIn(int unpackX, int result, int newState) {
      PlaceAnimationRenderer.HiddenBlocks hiddenBlocks = hidden;
      long[] center = new long[0];

      for (long state : hiddenBlocks.positions) {
         if (ChunkSectionPos.getSectionCoord(BlockPos.unpackLongX(state)) == unpackX
            && ChunkSectionPos.getSectionCoord(BlockPos.unpackLongY(state)) == result
            && ChunkSectionPos.getSectionCoord(BlockPos.unpackLongZ(state)) == newState) {
            center = Arrays.copyOf(center, center.length + 1);
            center[center.length - 1] = state;
         }
      }

      return center;
   }

   private static void check(ClientWorld context) {
      checkedFrames++;
      ObjectIterator objectIterator = meshedHidden.values().iterator();

      while (objectIterator.hasNext()) {
         long[] newState = (long[])objectIterator.next();

         for (long piece : newState) {
            BlockPos pos = BlockPos.fromLong(piece);
            if (!context.getBlockState(pos).isAir() && !drawn(pos)) {
               gaps++;
               KothBase.LOGGER
                  .warn("Place animation check: {} is missing this frame (frame {}, {} gaps so far)", new Object[]{pos.toShortString(), checkedFrames, gaps});
            }
         }
      }
   }

   private static boolean drawn(BlockPos pos) {
      for (PlaceAnimationRenderer.Group group : groups) {
         for (PlaceAnimationRenderer.Piece piece : group.pieces) {
            if (piece.pos.equals(pos)) {
               return true;
            }
         }
      }

      return false;
   }

   @Nullable
   private static PlaceAnimationRenderer.Group growing(BlockPos pos) {
      for (PlaceAnimationRenderer.Group group : groups) {
         if (!group.breaking && group.phase == PlaceAnimationRenderer.Phase.GROWING) {
            for (PlaceAnimationRenderer.Piece piece : group.pieces) {
               if (piece.pos.equals(pos)) {
                  return group;
               }
            }
         }
      }

      return null;
   }

   public static boolean follow(BlockPos pos, double[] result) {
      PlaceAnimationRenderer.Group group = growing(pos);
      if (group == null) {
         return false;
      } else {
         PlaceAnimationMotion.Pose pose = PlaceAnimationMotion.placed(group.style, Math.min(group.age(frameTime()), 1.0F), group.bounce, new PlaceAnimationMotion.Pose());
         Axis axis = group.face.getAxis();
         Direction direction = group.face.getOpposite();
         double[] piece = new double[]{group.pivot.x, group.pivot.y, group.pivot.z};
         int[] entry = new int[]{direction.getOffsetX(), direction.getOffsetY(), direction.getOffsetZ()};

         for (int state = 0; state < 3; state++) {
            float side = axis.ordinal() == state ? pose.along : pose.across;
            result[state] = piece[state] + (result[state] - piece[state]) * side + entry[state] * pose.lift;
            result[3 + state] = result[3 + state] * side;
         }

         if (pose.turn != 0.0F) {
            int number = axis == Axis.X ? 4 : 3;
            int secondColor = axis == Axis.Z ? 4 : 5;
            double neighbor = Math.abs(Math.cos(pose.turn));
            double bounds = Math.abs(Math.sin(pose.turn));
            double style = result[number];
            double shape = result[secondColor];
            result[number] = neighbor * style + bounds * shape;
            result[secondColor] = bounds * style + neighbor * shape;
         }

         return true;
      }
   }

   public static boolean follow(BlockPos pos, MatrixStack matrices, double newState, double center, double piece) {
      PlaceAnimationRenderer.Group group = growing(pos);
      if (group == null) {
         return false;
      } else {
         PlaceAnimationMotion.placed(group.style, Math.min(group.age(frameTime()), 1.0F), group.bounce, pose);
         Direction direction = group.face.getOpposite();
         double neighbor = group.pivot.x - newState;
         double bounds = group.pivot.y - center;
         double style = group.pivot.z - piece;
         matrices.translate(neighbor + direction.getOffsetX() * pose.lift, bounds + direction.getOffsetY() * pose.lift, style + direction.getOffsetZ() * pose.lift);
         Axis axis = group.face.getAxis();
         if (pose.turn != 0.0F) {
            matrices.multiply(switch (axis) {
               case X -> RotationAxis.POSITIVE_X.rotation(pose.turn);
               case Y -> RotationAxis.POSITIVE_Y.rotation(pose.turn);
               case Z -> RotationAxis.POSITIVE_Z.rotation(pose.turn);
               default -> throw new MatchException(null, null);
            });
         }

         matrices.scale(axis == Axis.X ? pose.along : pose.across, axis == Axis.Y ? pose.along : pose.across, axis == Axis.Z ? pose.along : pose.across);
         matrices.translate(-neighbor, -bounds, -style);
         return true;
      }
   }

   private static void transform(MatrixStack matrices, PlaceAnimationRenderer.Group group, PlaceAnimationRenderer.Piece piece, Vec3d position, float center) {
      matrices.translate(group.pivot.x - position.x, group.pivot.y - position.y, group.pivot.z - position.z);
      Direction direction = group.face.getOpposite();
      if (pose.lift != 0.0F) {
         matrices.translate(direction.getOffsetX() * pose.lift, direction.getOffsetY() * pose.lift, direction.getOffsetZ() * pose.lift);
      }

      Axis axis = group.face.getAxis();
      if (pose.turn != 0.0F) {
         matrices.multiply(switch (axis) {
            case X -> RotationAxis.POSITIVE_X.rotation(pose.turn);
            case Y -> RotationAxis.POSITIVE_Y.rotation(pose.turn);
            case Z -> RotationAxis.POSITIVE_Z.rotation(pose.turn);
            default -> throw new MatchException(null, null);
         });
      }

      float entry = pose.along * center;
      float state = pose.across * center;
      matrices.scale(axis == Axis.X ? entry : state, axis == Axis.Y ? entry : state, axis == Axis.Z ? entry : state);
      matrices.translate(piece.pos.getX() - group.pivot.x, piece.pos.getY() - group.pivot.y, piece.pos.getZ() - group.pivot.z);
   }

   private static void shell(Entry context, VertexConsumer vertexConsumer, List<BlockModelPart> newState, float face, int center, int placer, boolean piece) {
      float entry = Math.clamp(face, 0.0F, 1.0F);

      for (BlockModelPart blockModelPart : newState) {
         for (Direction direction : FACES) {
            for (BakedQuad bakedQuad : blockModelPart.getQuads(direction)) {
               if (solid(bakedQuad.sprite()) == piece) {
                  Direction shellDirection = bakedQuad.face();
                  int number = 0;

                  for (int i = piece ? 6 : 4; number < i; number++) {
                     int secondColor = piece ? QUAD_AS_TRIANGLES[number] : number;
                     Vector3fc vector3fc = bakedQuad.getPosition(secondColor);
                     float parts = Math.clamp(vector3fc.y(), 0.0F, 1.0F);
                     int firstColor = mix(placer >> 16, center >> 16, parts);
                     int green = mix(placer >> 8, center >> 8, parts);
                     int blue = mix(placer, center, parts);
                     VertexConsumer vertex = vertexConsumer.vertex(
                        context, 0.5F + (vector3fc.x() - 0.5F) * 1.006F, 0.5F + (vector3fc.y() - 0.5F) * 1.006F, 0.5F + (vector3fc.z() - 0.5F) * 1.006F
                     );
                     if (piece) {
                        vertex.color(firstColor, green, blue, Math.round(entry * 255.0F));
                     } else {
                        float dim = entry * 0.95F;
                        long texCoords = bakedQuad.getTexcoords(secondColor);
                        vertex.color(
                              Math.min(Math.round(firstColor * dim), 255), Math.min(Math.round(green * dim), 255), Math.min(Math.round(blue * dim), 255), 255
                           )
                           .texture(Vector2f.getX(texCoords), Vector2f.getY(texCoords))
                           .overlay(OverlayTexture.DEFAULT_UV)
                           .light(15728880)
                           .normal(context, shellDirection.getOffsetX(), shellDirection.getOffsetY(), shellDirection.getOffsetZ());
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean solid(Sprite sprite) {
      SpriteContents spriteContents = sprite.getContents();
      Boolean solidTexture = solidTextures.get(spriteContents);
      if (solidTexture == null) {
         solidTexture = true;

         try {
            label31:
            for (int face = 0; face < spriteContents.getHeight(); face++) {
               for (int center = 0; center < spriteContents.getWidth(); center++) {
                  if (spriteContents.isPixelTransparent(0, center, face)) {
                     solidTexture = false;
                     break label31;
                  }
               }
            }
         } catch (RuntimeException exception) {
            solidTexture = false;
         }

         solidTextures.put(spriteContents, solidTexture);
      }

      return solidTexture;
   }

   private static int mix(int number, int result, float newState) {
      int face = number & 0xFF;
      int center = result & 0xFF;
      int placer = center + Math.round((255 - center) * 0.15F * newState);
      return Math.round(face + (placer - face) * newState);
   }

   private static long frameTime() {
      return frameNanos != 0L ? frameNanos : System.nanoTime();
   }

   private static void report(RuntimeException exception) {
      String text = exception.toString();
      if (!text.equals(lastError)) {
         lastError = text;
         KothBase.LOGGER.error("KOTH place animation failed", exception);
      }
   }

   public static void dev(String text) {
      String[] texts = text.split(";");
      MinecraftClient client = MinecraftClient.getInstance();
      String face = texts[0];
      switch (face) {
         case "at":
            if (client.player == null || client.interactionManager == null || texts.length < 5) {
               return;
            }

            BlockPos pos = new BlockPos(Integer.parseInt(texts[1]), Integer.parseInt(texts[2]), Integer.parseInt(texts[3]));
            Direction direction = Direction.byId(texts[4]);
            if (direction == null) {
               direction = Direction.UP;
            }

            Vec3d position = Vec3d.ofCenter(pos).add(direction.getOffsetX() * 0.5, direction.getOffsetY() * 0.5, direction.getOffsetZ() * 0.5);
            ActionResult actionResult = client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND, new BlockHitResult(position, direction, pos, false));
            if (actionResult.isAccepted()) {
               client.player.swingHand(Hand.MAIN_HAND);
            }

            KothBase.LOGGER.info("Place animation: placed against {} {} -> {}", new Object[]{pos, direction, actionResult});
            break;
         case "replay":
            if (client.world == null || texts.length < 4) {
               return;
            }

            BlockPos devPos = new BlockPos(Integer.parseInt(texts[1]), Integer.parseInt(texts[2]), Integer.parseInt(texts[3]));
            Direction byId = texts.length > 4 && Direction.byId(texts[4]) != null ? Direction.byId(texts[4]) : Direction.DOWN;
            startPlaced(List.of(new PlaceAnimationRenderer.PlacedBlock(devPos, client.world.getBlockState(devPos))), byId);
            dirtyNow(client, devPos);
            break;
         case "break":
            if (client.world == null || client.interactionManager == null || texts.length < 4) {
               return;
            }

            BlockPos otherPos = new BlockPos(Integer.parseInt(texts[1]), Integer.parseInt(texts[2]), Integer.parseInt(texts[3]));
            client.interactionManager.attackBlock(otherPos, Direction.UP);
            break;
         case "freeze":
            frozen = texts.length > 1 ? Math.clamp(Float.parseFloat(texts[1]), 0.0F, 1.0F) : 0.3F;
            break;
         case "unfreeze":
            frozen = -1.0F;
            break;
         case "trace":
            trace = texts.length < 2 || Boolean.parseBoolean(texts[1]);
            break;
         case "rush":
            rush = texts.length < 2 || Boolean.parseBoolean(texts[1]);
            break;
         case "check":
            checking = texts.length < 2 || Boolean.parseBoolean(texts[1]);
            copiedHidden.clear();
            meshedHidden.clear();
            KothBase.LOGGER.info("Place animation check: {} gaps in {} frames", gaps, checkedFrames);
            gaps = 0;
            checkedFrames = 0;
            break;
         case "clear":
            clear();
            break;
         default:
            LongOpenHashSet longOpenHashSet = new LongOpenHashSet(hidden.positions);
            KothBase.LOGGER
               .info(
                  "Place animation: {} groups, {} hidden ({} distinct), {} awaiting the terrain, frozen at {}",
                  new Object[]{groups.size(), hidden.positions.length, longOpenHashSet.size(), awaiting, frozen}
               );

            for (PlaceAnimationRenderer.Group group : groups) {
               KothBase.LOGGER
                  .info(
                     "  {} {} {} age {} pieces {}",
                     new Object[]{
                        group.style,
                        group.phase,
                        group.breaking ? "breaking" : "placed",
                        String.format(Locale.ROOT, "%.2f", group.age(System.nanoTime())),
                        group.pieces
                     }
                  );
            }
      }
   }

   private static void dirtyNow(MinecraftClient client, BlockPos pos) {
      if (client.worldRenderer instanceof WorldRendererInvokerMixin worldRendererInvokerMixin) {
         worldRendererInvokerMixin.kothv$setBlockDirty(pos, true);
      }
   }

   public static final class LightSample {
      private final long[] positions;
      private final byte[] sky;
      private final byte[] block;

      private LightSample(long[] result, byte[] newState, byte[] face) {
         this.positions = result;
         this.sky = newState;
         this.block = face;
      }

      public int at(LightType lightType, BlockPos pos) {
         long face = pos.asLong();

         for (int placer = 0; placer < this.positions.length; placer++) {
            if (this.positions[placer] == face) {
               return lightType == LightType.SKY ? this.sky[placer] : this.block[placer];
            }
         }

         return -1;
      }
   }

   private static enum Phase {
      GROWING,
      HANDOFF;
   }

   private record HiddenBlocks(long[] positions, BlockState[] replacements, byte[] sky, byte[] block) {
      static final PlaceAnimationRenderer.HiddenBlocks NONE = new PlaceAnimationRenderer.HiddenBlocks(new long[0], new BlockState[0], new byte[0], new byte[0]);
   }

   private static final class Group {
      final List<PlaceAnimationRenderer.Piece> pieces;
      final Vec3d pivot;
      final Direction face;
      final PlaceAnimationMotion.Style style;
      final float bounce;
      final float seconds;
      final boolean breaking;
      final long born;
      PlaceAnimationRenderer.Phase phase = PlaceAnimationRenderer.Phase.GROWING;
      long releasedAt;

      Group(List<PlaceAnimationRenderer.Piece> pieces, Vec3d position, Direction direction, PlaceAnimationMotion.Style style, float placer, float piece, boolean entry, long state) {
         this.pieces = new ArrayList<>(pieces);
         this.pivot = position;
         this.face = direction;
         this.style = style;
         this.bounce = placer;
         this.seconds = Math.max(piece, 0.05F);
         this.breaking = entry;
         this.born = state;
      }

      float age(long result) {
         return PlaceAnimationRenderer.frozen >= 0.0F ? PlaceAnimationRenderer.frozen : (float)(result - this.born) / 1.0E9F / this.seconds;
      }
   }

   private record PlacedBlock(BlockPos pos, BlockState state) {
   }

   private static final class Piece {
      final BlockPos pos;
      BlockState state;
      BlockState replacement;
      final PlaceAnimationBlockView render;
      boolean model;
      boolean blockEntity;
      @Nullable
      private List<BlockModelPart> parts;
      @Nullable
      private Boolean seeThrough;
      boolean copied;
      boolean meshed;
      int settledFrames;

      Piece(BlockPos pos, BlockState newState, ClientWorld world) {
         this.pos = pos;
         this.render = new PlaceAnimationBlockView(pos, newState, world);
         this.restate(newState);
      }

      boolean restate(BlockState state) {
         this.state = state;
         this.render.blockState = state;
         this.model = state.getRenderType() == BlockRenderType.MODEL;
         this.blockEntity = state.hasBlockEntity();
         this.parts = null;
         this.seeThrough = null;
         BlockState newState = this.replacement;
         this.replacement = state.getFluidState().getBlockState();
         return newState != this.replacement;
      }

      boolean seeThrough(List<BlockModelPart> blockModelParts) {
         if (this.seeThrough == null) {
            boolean newState = false;

            for (BlockModelPart blockModelPart : blockModelParts) {
               for (Direction direction : PlaceAnimationRenderer.FACES) {
                  for (BakedQuad bakedQuad : blockModelPart.getQuads(direction)) {
                     newState |= !PlaceAnimationRenderer.solid(bakedQuad.sprite());
                  }
               }
            }

            this.seeThrough = newState;
         }

         return this.seeThrough;
      }

      List<BlockModelPart> parts(MinecraftClient client) {
         if (this.parts == null) {
            this.parts = client.getBlockRenderManager().getModel(this.state).getParts(Random.create(this.state.getRenderingSeed(this.pos)));
         }

         return this.parts;
      }

      boolean in(int result, int newState, int face) {
         return ChunkSectionPos.getSectionCoord(this.pos.getX()) == result
            && ChunkSectionPos.getSectionCoord(this.pos.getY()) == newState
            && ChunkSectionPos.getSectionCoord(this.pos.getZ()) == face;
      }

      @Override
      public String toString() {
         return this.pos.toShortString() + " " + this.state.getBlock().getName().getString() + (this.copied ? " copied" : "") + (this.meshed ? " meshed" : "");
      }
   }
}
