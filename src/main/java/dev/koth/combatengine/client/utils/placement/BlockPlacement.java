package dev.koth.combatengine.client.utils.placement;

import dev.koth.combatengine.client.MinecraftAccess;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult.Success;
import net.minecraft.util.ActionResult.SwingSource;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public class BlockPlacement {
   private static final double HIT_INSET = 1.0E-4;
   private static final double FACE_SAMPLE_INSET = 0.49;
   private static final double[][] FACE_SAMPLES = new double[][]{{0.0, 0.0}, {0.49, 0.49}, {0.49, -0.49}, {-0.49, 0.49}, {-0.49, -0.49}};
   private static int[] placementMarker;

   public static boolean isBlock(BlockPos position, Block block) {
      return MinecraftAccess.CLIENT.world.getBlockState(position).getBlock() == block;
   }

   public static boolean matchesBlock(BlockPos position, Block block) {
      return MinecraftAccess.CLIENT.world.getBlockState(position).getBlock() == block;
   }

   public static boolean isChargedRespawnAnchor(BlockPos position) {
      return matchesBlock(position, Blocks.RESPAWN_ANCHOR)
         && (Integer)MinecraftAccess.CLIENT.world.getBlockState(position).get(RespawnAnchorBlock.CHARGES) != 0;
   }

   public static boolean isUnchargedRespawnAnchor(BlockPos position) {
      return matchesBlock(position, Blocks.RESPAWN_ANCHOR)
         && (Integer)MinecraftAccess.CLIENT.world.getBlockState(position).get(RespawnAnchorBlock.CHARGES) == 0;
   }

   public static boolean isDefaultStateFullCube(Block block) {
      return block.getDefaultState().isFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
   }

   public static boolean isEndCrystalBase(BlockState state) {
      return state != null && (state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK));
   }

   public static BlockPos placementPosition(BlockHitResult hit) {
      return new ItemPlacementContext(MinecraftAccess.CLIENT.player, Hand.MAIN_HAND, MinecraftAccess.CLIENT.player.getMainHandStack(), hit).getBlockPos();
   }

   public static ActionResult interactMainHand(BlockHitResult hit, boolean swing) {
      if (MinecraftAccess.CLIENT.player != null && MinecraftAccess.CLIENT.interactionManager != null) {
         ActionResult result = MinecraftAccess.CLIENT.interactionManager.interactBlock(MinecraftAccess.CLIENT.player, Hand.MAIN_HAND, hit);
         if (result.isAccepted() && swing && result instanceof Success success) {
            SwingSource source = success.swingSource();
            if (source == SwingSource.CLIENT || source == SwingSource.SERVER) {
               MinecraftAccess.CLIENT.player.swingHand(Hand.MAIN_HAND);
            }
         }

         return result;
      } else {
         return ActionResult.PASS;
      }
   }

   public static boolean hasOtherLivingEntity(BlockPos position, BlockState state) {
      return MinecraftAccess.CLIENT.world != null && position != null && state != null
         ? !MinecraftAccess.CLIENT.world.getEntitiesByClass(LivingEntity.class, new Box(position), BlockPlacement::isOtherLivingEntity).isEmpty()
         : false;
   }

   private static boolean isOtherLivingEntity(LivingEntity entity) {
      return entity != MinecraftAccess.CLIENT.player;
   }

   public static boolean hasOtherLivingEntity(BlockPos position, Block block) {
      return hasOtherLivingEntity(position, block.getDefaultState());
   }

   public static boolean intersectsPlayer(BlockPos position) {
      return MinecraftAccess.CLIENT.player != null && position != null && MinecraftAccess.CLIENT.player.getBoundingBox().intersects(new Box(position));
   }

   public static boolean hasBlockingEntity(BlockPos position) {
      return position != null && MinecraftAccess.CLIENT.world != null ? hasBlockingEntity(new Box(position)) : false;
   }

   public static boolean hasBlockingEntity(Box bounds) {
      if (bounds != null && MinecraftAccess.CLIENT.world != null) {
         for (Entity entity : MinecraftAccess.CLIENT.world.getOtherEntities(null, bounds)) {
            if (blocksPlacement(entity)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static boolean blocksPlacement(Entity entity) {
      return entity != null && entity != MinecraftAccess.CLIENT.player && !entity.isRemoved() && entity.intersectionChecked;
   }

   public static BlockPos crosshairAdjacentPosition() {
      HitResult target = MinecraftAccess.CLIENT.crosshairTarget;
      if (target != null && target.getType() == Type.BLOCK) {
         BlockHitResult blockHit = (BlockHitResult)target;
         return blockHit.getBlockPos().offset(blockHit.getSide());
      } else {
         return null;
      }
   }

   public static boolean isReplaceable(BlockPos position) {
      return position != null && MinecraftAccess.CLIENT.world != null && MinecraftAccess.CLIENT.world.getBlockState(position).isReplaceable();
   }

   public static boolean hasEntityInAirAbove(BlockPos position) {
      if (MinecraftAccess.CLIENT.world == null) {
         return false;
      } else {
         BlockPos above = position.up();
         if (!MinecraftAccess.CLIENT.world.isAir(above)) {
            return false;
         } else {
            double x = above.getX();
            double y = above.getY();
            double z = above.getZ();
            return !MinecraftAccess.CLIENT.world.getOtherEntities(null, new Box(x, y, z, x + 1.0, y + 2.0, z + 1.0)).isEmpty();
         }
      }
   }

   public static boolean canPlaceStack(ItemStack stack, BlockHitResult hit) {
      if (!(stack.getItem() instanceof BlockItem blockItem)) {
         return true;
      } else {
         ItemPlacementContext var5 = new ItemPlacementContext(MinecraftAccess.CLIENT.player, Hand.MAIN_HAND, stack, hit);
         BlockState state = blockItem.getBlock().getPlacementState(var5);
         return state != null && MinecraftAccess.CLIENT.world.canPlace(state, var5.getBlockPos(), ShapeContext.ofPlacement(MinecraftAccess.CLIENT.player));
      }
   }

   public static PlacementTarget find(BlockPos position, boolean requireVisible) {
      return find(position, requireVisible, false);
   }

   public static PlacementTarget find(BlockPos position, boolean requireVisible, boolean allowPartialSupport) {
      return find(position, requireVisible, allowPartialSupport, false);
   }

   public static PlacementTarget find(BlockPos position, boolean requireVisible, boolean allowPartialSupport, boolean ignoreEntities) {
      if (position != null && MinecraftAccess.CLIENT.world != null && MinecraftAccess.CLIENT.player != null) {
         Vec3d eye = MinecraftAccess.CLIENT.player.getEyePos();
         PlacementTarget nearest = null;
         double nearestDistance = Double.MAX_VALUE;
         if (requireVisible) {
            PlacementTarget directlyHit = findReplaceableOutline(eye, position);
            if (directlyHit != null) {
               nearest = directlyHit;
               nearestDistance = eye.squaredDistanceTo(directlyHit.hitResult().getPos());
            }
         }

         for (Direction neighborDirection : Direction.values()) {
            BlockPos neighbor = position.offset(neighborDirection);
            Direction face = neighborDirection.getOpposite();
            if (supportsFace(neighbor, face, allowPartialSupport)) {
               PlacementTarget candidate = findAgainstNeighbor(eye, position, neighbor, neighborDirection, face, requireVisible, ignoreEntities);
               if (candidate != null) {
                  double distance = eye.squaredDistanceTo(candidate.hitResult().getPos());
                  if (distance < nearestDistance) {
                     nearestDistance = distance;
                     nearest = candidate;
                  }
               }
            }
         }

         return nearest;
      } else {
         return null;
      }
   }

   private static PlacementTarget findReplaceableOutline(Vec3d eye, BlockPos position) {
      BlockState state = MinecraftAccess.CLIENT.world.getBlockState(position);
      if (!state.isReplaceable()) {
         return null;
      } else {
         VoxelShape shape = state.getOutlineShape(MinecraftAccess.CLIENT.world, position);
         if (shape.isEmpty()) {
            return null;
         } else {
            for (Box bounds : shape.getBoundingBoxes()) {
               Vec3d center = new Vec3d(
                  position.getX() + (bounds.minX + bounds.maxX) * 0.5,
                  position.getY() + (bounds.minY + bounds.maxY) * 0.5,
                  position.getZ() + (bounds.minZ + bounds.maxZ) * 0.5
               );
               BlockHitResult hit = MinecraftAccess.CLIENT
                  .world
                  .raycast(new RaycastContext(eye, center, ShapeType.OUTLINE, FluidHandling.NONE, MinecraftAccess.CLIENT.player));
               if (hit.getType() == Type.BLOCK && hit.getBlockPos().equals(position)) {
                  return new PlacementTarget(position, hit);
               }
            }

            return null;
         }
      }
   }

   private static boolean hitsEntity(Vec3d start, Vec3d end) {
      return ProjectileUtil.raycast(MinecraftAccess.CLIENT.player, start, end, new Box(start, end).expand(1.0), Entity::canHit, start.squaredDistanceTo(end))
         != null;
   }

   public static boolean hasSupport(BlockPos position) {
      return hasSupport(position, false);
   }

   public static boolean hasSupport(BlockPos position, boolean allowPartialSupport) {
      if (position != null && MinecraftAccess.CLIENT.world != null) {
         for (Direction direction : Direction.values()) {
            if (supportsFace(position.offset(direction), direction.getOpposite(), allowPartialSupport)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean supportsFace(BlockPos position, Direction face, boolean allowPartialSupport) {
      BlockState state = MinecraftAccess.CLIENT.world.getBlockState(position);
      return state.isSideSolidFullSquare(MinecraftAccess.CLIENT.world, position, face)
         ? true
         : allowPartialSupport
            && !state.isReplaceable()
            && !state.getOutlineShape(MinecraftAccess.CLIENT.world, position).isEmpty()
            && !state.getCollisionShape(MinecraftAccess.CLIENT.world, position).isEmpty();
   }

   private static PlacementTarget findAgainstNeighbor(
      Vec3d eye, BlockPos position, BlockPos neighbor, Direction neighborDirection, Direction face, boolean requireVisible, boolean ignoreEntities
   ) {
      VoxelShape outline = MinecraftAccess.CLIENT.world.getBlockState(neighbor).getOutlineShape(MinecraftAccess.CLIENT.world, neighbor);
      if (outline.isEmpty()) {
         return null;
      } else {
         Box bounds = outline.getBoundingBox().offset(neighbor);
         double reachSquared = MathHelper.square(MinecraftAccess.CLIENT.player.getBlockInteractionRange());

         for (double[] offset : FACE_SAMPLES) {
            Vec3d point = pointOnFace(bounds, face, offset[0], offset[1]);
            BlockHitResult hit = new BlockHitResult(point, face, neighbor, false);
            if (!(eye.squaredDistanceTo(point) > reachSquared)
               && facesEye(hit, eye)
               && (!requireVisible || canSeeHit(eye, hit) && (ignoreEntities || !hitsEntity(eye, point)))) {
               return new PlacementTarget(position, hit);
            }
         }

         return null;
      }
   }

   public static boolean facesEye(BlockHitResult hit, Vec3d eye) {
      if (hit != null && eye != null && MinecraftAccess.CLIENT.world != null) {
         if (hit.getType() != Type.BLOCK) {
            return false;
         } else {
            Box bounds = collisionBounds(hit.getBlockPos());
            if (bounds == null) {
               return false;
            } else if (bounds.contains(eye)) {
               return true;
            } else {
               return switch (hit.getSide()) {
                  case NORTH -> eye.z <= bounds.minZ;
                  case SOUTH -> eye.z >= bounds.maxZ;
                  case EAST -> eye.x >= bounds.maxX;
                  case WEST -> eye.x <= bounds.minX;
                  case UP -> eye.y >= bounds.maxY;
                  case DOWN -> eye.y <= bounds.minY;
                  default -> throw new MatchException(null, null);
               };
            }
         }
      } else {
         return false;
      }
   }

   private static Box collisionBounds(BlockPos position) {
      BlockState state = MinecraftAccess.CLIENT.world.getBlockState(position);
      VoxelShape shape = state.getCollisionShape(MinecraftAccess.CLIENT.world, position);
      return shape.isEmpty() ? new Box(position) : shape.getBoundingBox().offset(position);
   }

   public static boolean canSeeHit(Vec3d eye, BlockHitResult expected) {
      Vec3d inside = expected.getPos().offset(expected.getSide().getOpposite(), 1.0E-4);
      BlockHitResult actual = MinecraftAccess.CLIENT
         .world
         .raycast(new RaycastContext(eye, inside, ShapeType.OUTLINE, FluidHandling.NONE, MinecraftAccess.CLIENT.player));
      return actual.getType() == Type.BLOCK && actual.getBlockPos().equals(expected.getBlockPos()) && actual.getSide() == expected.getSide();
   }

   private static Vec3d pointOnFace(Box bounds, Direction face, double u, double v) {
      Vec3d center = new Vec3d(
         face == Direction.WEST ? bounds.minX : (face == Direction.EAST ? bounds.maxX : (bounds.minX + bounds.maxX) * 0.5),
         face == Direction.DOWN ? bounds.minY : (face == Direction.UP ? bounds.maxY : (bounds.minY + bounds.maxY) * 0.5),
         face == Direction.NORTH ? bounds.minZ : (face == Direction.SOUTH ? bounds.maxZ : (bounds.minZ + bounds.maxZ) * 0.5)
      );

      return switch (face.getAxis()) {
         case X -> center.add(0.0, u * bounds.getLengthY(), v * bounds.getLengthZ());
         case Y -> center.add(u * bounds.getLengthX(), 0.0, v * bounds.getLengthZ());
         case Z -> center.add(u * bounds.getLengthX(), v * bounds.getLengthY(), 0.0);
         default -> throw new MatchException(null, null);
      };
   }

   public static void setPlacementMarker(int[] marker) {
      placementMarker = marker;
   }

   public static int[] getPlacementMarker() {
      return placementMarker;
   }

   static {
      setPlacementMarker(new int[4]);
   }
}
