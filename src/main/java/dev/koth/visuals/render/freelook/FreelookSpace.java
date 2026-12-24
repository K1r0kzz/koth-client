package dev.koth.visuals.render.freelook;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Util;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryUtil;

final class FreelookSpace {
   static final int SIZE = 48;
   static final int UNIT = 7;
   private static final int CELLS = 110592;
   private static final int LAYERS_PER_FRAME = 3;
   private static final double NEAR = 2.5;
   private static final double FAR = 7.0;
   private static final double GLIDE = 0.22;
   private static final int CLOSED = 63;
   private static final byte[] BLOCKS = new byte[110592];
   private static final Map<BlockState, Byte> FACES = new IdentityHashMap<>();
   private static final Direction[] DIRECTIONS = Direction.values();
   private static final int[] shown = new int[221184];
   @Nullable
   private static byte[] wanted;
   private static boolean gliding;
   private static boolean fresh;
   private static boolean uploaded;
   @Nullable
   private static ClientWorld level;
   private static int originX;
   private static int originY;
   private static int originZ;
   private static boolean filled;
   private static boolean dirty;
   private static int sweep;
   private static int bodyX;
   private static int bodyY;
   private static int bodyZ;
   private static int bodyTop;
   @Nullable
   private static CompletableFuture<byte[]> solving;
   private static int texture;
   @Nullable
   private static ByteBuffer staging;
   private static int boundTexture;
   private static int boundSampler;
   private static final int SIDE = 50;
   private static final int LAYER = 2500;
   private static final int[] STEP = new int[26];
   private static final int[] LENGTH = new int[26];
   private static final int[] OUT = new int[26];
   private static final int[] IN = new int[26];
   private static final int[][] BETWEEN = new int[26][];
   private static final int LONGEST = 17;

   private FreelookSpace() {
   }

   static void update(ClientWorld world, double x, double eyeY, double z, double height, double frameSeconds) {
      int blockX = MathHelper.floor(x);
      int blockY = MathHelper.floor(eyeY + height * 0.5);
      int blockZ = MathHelper.floor(z);
      int minX = blockX - 24;
      int minY = blockY - 24;
      int minZ = blockZ - 24;
      int shiftX = minX - originX;
      int shiftY = minY - originY;
      int shiftZ = minZ - originZ;
      boolean reload = !filled || world != level || Math.max(Math.abs(shiftX), Math.max(Math.abs(shiftY), Math.abs(shiftZ))) >= 24;
      originX = minX;
      originY = minY;
      originZ = minZ;
      if (reload) {
         level = world;
         filled = true;
         solving = null;
         wanted = null;
         fresh = true;
         sweep = 0;
         read(world, minX, minY, minZ, minX + 48, minY + 48, minZ + 48);
         Arrays.fill(shown, 0);
         uploaded = false;
         dirty = true;
      } else {
         if (shiftX != 0) {
            read(world, shiftX > 0 ? minX + 48 - shiftX : minX, minY, minZ, shiftX > 0 ? minX + 48 : minX - shiftX, minY + 48, minZ + 48);
            dirty = true;
         }

         if (shiftY != 0) {
            read(world, minX, shiftY > 0 ? minY + 48 - shiftY : minY, minZ, minX + 48, shiftY > 0 ? minY + 48 : minY - shiftY, minZ + 48);
            dirty = true;
         }

         if (shiftZ != 0) {
            read(world, minX, minY, shiftZ > 0 ? minZ + 48 - shiftZ : minZ, minX + 48, minY + 48, shiftZ > 0 ? minZ + 48 : minZ - shiftZ);
            dirty = true;
         }

         int sweepEnd = Math.min(48, sweep + 3);
         dirty = dirty | read(world, minX, minY + sweep, minZ, minX + 48, minY + sweepEnd, minZ + 48);
         sweep = sweepEnd == 48 ? 0 : sweepEnd;
      }

      int bottomBlockY = MathHelper.floor(eyeY + 0.05);
      int topBlockY = MathHelper.floor(eyeY + Math.max(0.1, height - 0.1));
      if (blockX != bodyX || bottomBlockY != bodyY || blockZ != bodyZ || topBlockY != bodyTop) {
         bodyX = blockX;
         bodyY = bottomBlockY;
         bodyZ = blockZ;
         bodyTop = topBlockY;
         dirty = true;
      }

      CompletableFuture future = solving;
      if (future != null && future.isDone()) {
         solving = null;
         if (!future.isCompletedExceptionally()) {
            wanted = (byte[])future.join();
            gliding = true;
         }
      }

      if (dirty && solving == null) {
         dirty = false;
         byte[] snapshot = BLOCKS.clone();
         int snapOriginX = originX;
         int snapOriginY = originY;
         int snapOriginZ = originZ;
         int snapBodyX = bodyX;
         int snapBodyY = bodyY;
         int snapBodyZ = bodyZ;
         int snapBodyTop = bodyTop;
         solving = CompletableFuture.supplyAsync(() -> solve(snapshot, snapOriginX, snapOriginY, snapOriginZ, snapBodyX, snapBodyY, snapBodyZ, snapBodyTop), Util.getMainWorkerExecutor());
      }

      glide(frameSeconds);
   }

   static void forget() {
      filled = false;
      level = null;
      solving = null;
      wanted = null;
   }

   private static void glide(double frameSeconds) {
      byte[] target = wanted;
      if (gliding && target != null) {
         int step = fresh ? 255 : Math.max(1, (int)Math.round(255.0 * frameSeconds / 0.22));
         fresh = false;
         boolean changed = false;

         for (int i = 0; i < shown.length; i++) {
            int current = shown[i];
            int targetValue = target[i] & 255;
            if (current != targetValue) {
               current = current < targetValue ? Math.min(targetValue, current + step) : Math.max(targetValue, current - step);
               shown[i] = current;
               changed |= current != targetValue;
            }
         }

         gliding = changed;
         uploaded = false;
      }
   }

   private static int index(int x, int y, int z) {
      return (Math.floorMod(y, 48) * 48 + Math.floorMod(z, 48)) * 48 + Math.floorMod(x, 48);
   }

   static float around(int x, int y, int z) {
      return inside(x, y, z) ? shown[index(x, y, z) * 2] / 255.0F : 1.0F;
   }

   static float closed(int x, int y, int z) {
      return inside(x, y, z) ? shown[index(x, y, z) * 2 + 1] / 255.0F : 1.0F;
   }

   private static boolean inside(int x, int y, int z) {
      return x >= originX && y >= originY && z >= originZ && x < originX + 48 && y < originY + 48 && z < originZ + 48;
   }

   private static boolean read(ClientWorld world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
      boolean changed = false;
      BlockState lastState = null;
      int lastFace = 0;

      for (int chunkZ = minZ >> 4; chunkZ <= maxZ - 1 >> 4; chunkZ++) {
         for (int chunkX = minX >> 4; chunkX <= maxX - 1 >> 4; chunkX++) {
            WorldChunk chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
            int endMinX = Math.max(minX, chunkX << 4);
            int endMaxX = Math.min(maxX, (chunkX << 4) + 16);
            int endMinZ = Math.max(minZ, chunkZ << 4);
            int endMaxZ = Math.min(maxZ, (chunkZ << 4) + 16);

            for (int y = minY; y < maxY; y++) {
               ChunkSection section = null;
               if (chunk != null && !world.isOutOfHeightLimit(y)) {
                  section = chunk.getSection(chunk.getSectionIndex(y));
                  if (section.isEmpty()) {
                     section = null;
                  }
               }

               for (int z = endMinZ; z < endMaxZ; z++) {
                  int rowBase = (Math.floorMod(y, 48) * 48 + Math.floorMod(z, 48)) * 48;

                  for (int x = endMinX; x < endMaxX; x++) {
                     int face = 0;
                     if (section != null) {
                        BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
                        if (state != lastState) {
                           lastState = state;
                           lastFace = faces(state);
                        }

                        face = lastFace;
                     }

                     int cellIndex = rowBase + Math.floorMod(x, 48);
                     if (BLOCKS[cellIndex] != face) {
                        BLOCKS[cellIndex] = (byte) face;
                        changed = true;
                     }
                  }
               }
            }
         }
      }

      return changed;
   }

   private static byte faces(BlockState state) {
      Byte cached = FACES.get(state);
      if (cached == null) {
         int mask = 0;
         if (state.isOpaque()) {
            for (Direction direction : DIRECTIONS) {
               if (Block.isShapeFullCube(state.getCullingFace(direction))) {
                  mask |= 1 << direction.ordinal();
               }
            }
         }

         cached = (byte)mask;
         FACES.put(state, cached);
      }

      return cached;
   }

   private static byte[] solve(byte[] blocks, int baseX, int baseY, int baseZ, int bodyMinX, int bodyMinY, int bodyMinZ, int bodyMaxY) {
      byte[] volume = new byte[125000];
      Arrays.fill(volume, (byte)63);

      for (int i = 0; i < 48; i++) {
         for (int j = 0; j < 48; j++) {
            int dstBase = ((i + 1) * 50 + j + 1) * 50 + 1;
            int srcBase = (Math.floorMod(baseY + i, 48) * 48 + Math.floorMod(baseZ + j, 48)) * 48;

            for (int k = 0; k < 48; k++) {
               volume[dstBase + k] = blocks[srcBase + Math.floorMod(baseX + k, 48)];
            }
         }
      }

      int[] distances = new int[volume.length];
      Arrays.fill(distances, Integer.MAX_VALUE);
      IntArrayList[] entries = new IntArrayList[18];

      for (int index = 0; index < entries.length; index++) {
         entries[index] = new IntArrayList();
      }

      int queued = 0;

      for (int seedY = bodyMinY; seedY <= bodyMaxY; seedY++) {
         int seedIndex = ((seedY - baseY + 1) * 50 + bodyMinZ - baseZ + 1) * 50 + bodyMinX - baseX + 1;
         if (seedIndex >= 0 && seedIndex < volume.length) {
            distances[seedIndex] = 0;
            entries[0].add(seedIndex);
            queued++;
         }
      }

      for (int distance = 0; queued > 0; distance++) {
         IntArrayList intArrayList = entries[distance % entries.length];

         for (int queuePos = 0; queuePos < intArrayList.size(); queuePos++) {
            int node = intArrayList.getInt(queuePos);
            queued--;
            if (distances[node] == distance) {
               byte edgeMask = distance == 0 ? 0 : volume[node];

               for (int direction = 0; direction < 26; direction++) {
                  int neighbor = node + STEP[direction];
                  int nextDistance = distance + LENGTH[direction];
                  if (volume[neighbor] != 63
                     && distances[neighbor] > nextDistance
                     && (
                        LENGTH[direction] == 10
                           ? (edgeMask & OUT[direction]) == 0 && (volume[neighbor] & IN[direction]) == 0
                           : edgeMask == 0 && volume[neighbor] == 0 && fits(volume, node, BETWEEN[direction])
                     )) {
                     distances[neighbor] = nextDistance;
                     entries[nextDistance % entries.length].add(neighbor);
                     queued++;
                  }
               }
            }
         }

         intArrayList.clear();
      }

      byte[] result = new byte[221184];

      for (int y = 0; y < 48; y++) {
         double outsideY = Math.max(0, Math.max(bodyMinY - (baseY + y), baseY + y - bodyMaxY));

         for (int z = 0; z < 48; z++) {
            int rowBase = ((y + 1) * 50 + z + 1) * 50 + 1;
            int columnBase = (Math.floorMod(baseY + y, 48) * 48 + Math.floorMod(baseZ + z, 48)) * 48;
            double outsideZ = baseZ + z - bodyMinZ;

            for (int x = 0; x < 48; x++) {
               int cell = rowBase + x;
               double outsideX = baseX + x - bodyMinX;
               int nearest = distances[cell];
               if (nearest == Integer.MAX_VALUE && volume[cell] == 63) {
                  for (int axis = 0; axis < 26; axis++) {
                     if (LENGTH[axis] == 10) {
                        int probe = cell + STEP[axis];
                        nearest = probe >= 0 && probe < distances.length ? Math.min(nearest, distances[probe]) : nearest;
                     }
                  }
               }

               int light = 255;
               int occlusion = 255;
               if (nearest != Integer.MAX_VALUE) {
                  double falloff = nearest * 0.1 - 1.1 * Math.sqrt(outsideX * outsideX + outsideY * outsideY + outsideZ * outsideZ);
                  double brightness = MathHelper.clamp((falloff - 2.5) / 4.5, 0.0, 1.0);
                  light = (int)Math.round(255.0 * brightness * brightness * (3.0 - 2.0 * brightness));
                  occlusion = 0;
               }

               int outIndex = (columnBase + Math.floorMod(baseX + x, 48)) * 2;
               result[outIndex] = (byte)light;
               result[outIndex + 1] = (byte)occlusion;
            }
         }
      }

      return result;
   }

   private static boolean fits(byte[] volume, int index, int[] offsets) {
      int solid = 0;

      for (int offset : offsets) {
         if (volume[index + offset] == 0) {
            solid++;
         }
      }

      return solid >= offsets.length - 1;
   }

   static void bind() {
      int activeTexture = GL11.glGetInteger(34016);
      GL13.glActiveTexture(33991);
      boundTexture = GL11.glGetInteger(32873);
      boundSampler = GL11.glGetInteger(35097);
      GL33.glBindSampler(7, 0);
      if (texture == 0) {
         texture = GL11.glGenTextures();
         GL11.glBindTexture(3553, texture);
         GL11.glTexImage2D(3553, 0, 33323, 2304, 48, 0, 33319, 5121, (ByteBuffer)null);
         GL11.glTexParameteri(3553, 10241, 9728);
         GL11.glTexParameteri(3553, 10240, 9728);
         GL11.glTexParameteri(3553, 33085, 0);
         uploaded = false;
      } else {
         GL11.glBindTexture(3553, texture);
      }

      if (!uploaded) {
         uploaded = true;
         upload();
      }

      GL13.glActiveTexture(activeTexture);
   }

   static void unbind() {
      int activeTexture = GL11.glGetInteger(34016);
      GL13.glActiveTexture(33991);
      GL11.glBindTexture(3553, boundTexture);
      GL33.glBindSampler(7, boundSampler);
      GL13.glActiveTexture(activeTexture);
   }

   private static void upload() {
      ByteBuffer byteBuffer = staging;
      if (byteBuffer == null) {
         byteBuffer = staging = MemoryUtil.memAlloc(221184);
      }

      for (int i = 0; i < shown.length; i++) {
         byteBuffer.put(i, (byte)shown[i]);
      }

      int unpackBuffer = GL11.glGetInteger(35055);
      int rowLength = GL11.glGetInteger(3314);
      int skipPixels = GL11.glGetInteger(3316);
      int skipRows = GL11.glGetInteger(3315);
      int alignment = GL11.glGetInteger(3317);
      GL15.glBindBuffer(35052, 0);
      GL11.glPixelStorei(3314, 0);
      GL11.glPixelStorei(3316, 0);
      GL11.glPixelStorei(3315, 0);
      GL11.glPixelStorei(3317, 1);
      GL11.glTexSubImage2D(3553, 0, 0, 0, 2304, 48, 33319, 5121, byteBuffer);
      GL15.glBindBuffer(35052, unpackBuffer);
      GL11.glPixelStorei(3314, rowLength);
      GL11.glPixelStorei(3316, skipPixels);
      GL11.glPixelStorei(3315, skipRows);
      GL11.glPixelStorei(3317, alignment);
   }

   static {
      int index = 0;

      for (int offsetY = -1; offsetY <= 1; offsetY++) {
         for (int offsetZ = -1; offsetZ <= 1; offsetZ++) {
            for (int offsetX = -1; offsetX <= 1; offsetX++) {
               int distance = Math.abs(offsetX) + Math.abs(offsetY) + Math.abs(offsetZ);
               if (distance != 0) {
                  STEP[index] = offsetY * 2500 + offsetZ * 50 + offsetX;
                  LENGTH[index] = distance == 1 ? 10 : (distance == 2 ? 14 : 17);
                  if (distance == 1) {
                     Direction facing = Direction.getFacing(offsetX, offsetY, offsetZ);
                     OUT[index] = 1 << facing.ordinal();
                     IN[index] = 1 << facing.getOpposite().ordinal();
                     BETWEEN[index] = new int[0];
                  } else {
                     IntArrayList offsets = new IntArrayList();
                     if (offsetX != 0) {
                        offsets.add(offsetX);
                     }

                     if (offsetY != 0) {
                        offsets.add(offsetY * 2500);
                     }

                     if (offsetZ != 0) {
                        offsets.add(offsetZ * 50);
                     }

                     BETWEEN[index] = offsets.toIntArray();
                  }

                  index++;
               }
            }
         }
      }
   }
}
