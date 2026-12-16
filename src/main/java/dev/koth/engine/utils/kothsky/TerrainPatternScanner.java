package dev.koth.engine.utils.kothsky;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Arrays;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

public final class TerrainPatternScanner {
   private static final int[] SIDE_X = new int[]{1, -1, 0, 0};
   private static final int[] SIDE_Z = new int[]{0, 0, 1, -1};
   private static final int[] CORNER_X = new int[]{1, 1, -1, -1};
   private static final int[] CORNER_Z = new int[]{1, -1, 1, -1};
   public static final TerrainPatternScanner.Find UNDECIDED = new TerrainPatternScanner.Find(0L, 0, new long[0]);
   private final WorldChunk[] around = new WorldChunk[9];
   private final int[] groupX = new int[4];
   private final int[] groupZ = new int[4];
   private int groupSize;
   private boolean guessed;
   private Block wall;
   private Block lastBlock;
   private final int[] stackTop = new int[256];
   private final int[] stackShape = new int[256];
   private final int[] stackAreas = new int[256];
   private final boolean[] stackGuessed = new boolean[256];
   private final Block[] stackWall = new Block[256];
   private boolean sawBlob;
   private boolean probing;
   private final LongOpenHashSet probed = new LongOpenHashSet();
   private int scanX;
   private int scanZ;
   private int keepHeight;
   private int keptStackCount;
   private int tallest;
   private long[] keptStacks = new long[16];
   private long bottom;
   private boolean unsure;

   public void beginProbe() {
      this.probing = true;
      this.probed.clear();
   }

   public boolean finishProbe(int chunkX, int chunkZ) {
      if (this.probing && this.sawBlob && this.probed.add(ChunkPos.toLong(chunkX, chunkZ)) && this.probed.size() >= 48) {
         this.probing = false;
         this.probed.clear();
         return true;
      } else {
         return false;
      }
   }

   public TerrainPatternScanner.Find scan(ClientWorld level, int chunkX, int chunkZ, TerrainPatternScanner.ScanConfig config) {
      for (int dx = -1; dx <= 1; dx++) {
         for (int dz = -1; dz <= 1; dz++) {
            this.around[(dx + 1) * 3 + dz + 1] = level.getChunkManager().getWorldChunk(chunkX + dx, chunkZ + dz);
         }
      }

      this.sawBlob = false;
      this.scanX = chunkX << 4;
      this.scanZ = chunkZ << 4;
      this.keepHeight = config.stackHeight();
      this.keptStackCount = 0;
      this.tallest = 0;
      this.bottom = 0L;
      this.unsure = false;

      TerrainPatternScanner.Find var27;
      try {
         WorldChunk chunk = this.around[4];
         if (chunk == null) {
            return UNDECIDED;
         }

         ChunkSection[] sections = chunk.getSectionArray();
         int minSectionY = chunk.getBottomSectionCoord();
         Arrays.fill(this.stackTop, Integer.MIN_VALUE);
         boolean blank = true;

         for (int i = 0; i < sections.length; i++) {
            ChunkSection section = sections[i];
            if (section != null && !section.isEmpty()) {
               int baseY = minSectionY + i << 4;
               if (baseY + 15 >= config.minY() && baseY <= config.maxY()) {
                  int fromY = Math.max(config.minY() - baseY, 0);
                  int toY = Math.min(config.maxY() - baseY, 15);
                  if (blank) {
                     blank = !hasBlocks(section, fromY, toY);
                  }

                  if (section.hasAny(state -> state.isOf(Blocks.STONE)) && section.hasAny(state -> isBlob(state.getBlock()))) {
                     for (int y = fromY; y <= toY; y++) {
                        for (int z = 0; z < 16; z++) {
                           boolean afterStone = false;

                           for (int x = 0; x < 16; x++) {
                              Block block = section.getBlockState(x, y, z).getBlock();
                              boolean stone = block == Blocks.STONE;
                              if (stone) {
                                 if (!afterStone && this.isArea(x, baseY + y, z)) {
                                    this.stack(x, baseY + y, z);
                                 }
                              } else if (this.probing && isBlob(block)) {
                                 this.sawBlob = true;
                                 if (this.enclosed(x, baseY + y, z)) {
                                    this.probing = false;
                                    this.probed.clear();
                                 }
                              }

                              afterStone = stone;
                           }
                        }
                     }
                  }
               }
            }
         }

         for (int ix = 0; ix < 256; ix++) {
            this.keep(ix);
         }

         if (this.tallest < config.stackHeight()) {
            return !this.unsure && !blank ? null : UNDECIDED;
         }

         var27 = new TerrainPatternScanner.Find(this.bottom, this.tallest, Arrays.copyOf(this.keptStacks, this.keptStackCount));
      } finally {
         Arrays.fill(this.around, null);
      }

      return var27;
   }

   private void stack(int x, int y, int z) {
      int i = z << 4 | x;
      int shape = this.shape(x, z);
      boolean onTop = this.stackTop[i] == y - 1 && this.stackShape[i] == shape && this.stackWall[i] == this.wall;
      if (!onTop) {
         this.keep(i);
      }

      this.stackTop[i] = y;
      this.stackShape[i] = shape;
      this.stackWall[i] = this.wall;
      this.stackAreas[i] = onTop ? this.stackAreas[i] + 1 : 1;
      this.stackGuessed[i] = this.guessed || onTop && this.stackGuessed[i];
   }

   private void keep(int i) {
      int height = this.stackAreas[i];
      int top = this.stackTop[i];
      if (top != Integer.MIN_VALUE && height >= this.keepHeight) {
         int shape = this.stackShape[i];
         if (this.goesOn(i & 15, top + 1, i >> 4, shape) && this.goesOn(i & 15, top - height, i >> 4, shape)) {
            if (this.stackGuessed[i]) {
               this.unsure = true;
            } else {
               int x = this.scanX + (i & 15);
               int z = this.scanZ + (i >> 4);
               long lowest = BlockPos.asLong(x, top - height + 1, z);
               if (height > this.tallest || height == this.tallest && before(lowest, this.bottom)) {
                  this.tallest = height;
                  this.bottom = lowest;
               }

               if (this.keptStackCount == this.keptStacks.length) {
                  this.keptStacks = Arrays.copyOf(this.keptStacks, this.keptStacks.length * 2);
               }

               this.keptStacks[this.keptStackCount++] = lowest;
            }
         }
      }
   }

   private boolean goesOn(int x0, int y, int z0, int shape) {
      for (int bit = 0; bit < 6; bit++) {
         if ((shape >> bit & 1) != 0) {
            this.kind(x0 + bit / 3, y, z0 + bit % 3 - 1);
            if (!carriesStone(this.lastBlock)) {
               return false;
            }
         }
      }

      return true;
   }

   private static boolean before(long a, long b) {
      if (BlockPos.unpackLongY(a) != BlockPos.unpackLongY(b)) {
         return BlockPos.unpackLongY(a) < BlockPos.unpackLongY(b);
      } else {
         return BlockPos.unpackLongZ(a) != BlockPos.unpackLongZ(b)
            ? BlockPos.unpackLongZ(a) < BlockPos.unpackLongZ(b)
            : BlockPos.unpackLongX(a) < BlockPos.unpackLongX(b);
      }
   }

   private int shape(int x0, int z0) {
      int shape = 0;

      for (int i = 0; i < this.groupSize; i++) {
         shape |= 1 << (this.groupX[i] - x0) * 3 + this.groupZ[i] - z0 + 1;
      }

      return shape;
   }

   private boolean isArea(int x0, int y, int z0) {
      this.guessed = false;
      this.wall = null;
      if (this.seen(x0 - 1, y, z0) == 2 && this.sameWall() && this.seen(x0, y, z0 - 1) == 2 && this.sameWall()) {
         this.groupX[0] = x0;
         this.groupZ[0] = z0;
         int size = 1;
         int maxX = x0;
         int minZ = z0;
         int maxZ = z0;

         for (int i = 0; i < size; i++) {
            for (int side = 0; side < 4; side++) {
               int x = this.groupX[i] + SIDE_X[side];
               int z = this.groupZ[i] + SIDE_Z[side];
               if (!this.inGroup(x, z, size)) {
                  byte kind = this.seen(x, y, z);
                  if (kind == 2) {
                     if (!this.sameWall()) {
                        return false;
                     }
                  } else {
                     if (kind != 1) {
                        return false;
                     }

                     if (x < x0 || x == x0 && z < z0) {
                        return false;
                     }

                     maxX = Math.max(maxX, x);
                     minZ = Math.min(minZ, z);
                     maxZ = Math.max(maxZ, z);
                     if (maxX - x0 > 1 || maxZ - minZ > 1) {
                        return false;
                     }

                     this.groupX[size] = x;
                     this.groupZ[size] = z;
                     size++;
                  }
               }
            }
         }

         for (int i = 0; i < size; i++) {
            for (int corner = 0; corner < 4; corner++) {
               int x = this.groupX[i] + CORNER_X[corner];
               int z = this.groupZ[i] + CORNER_Z[corner];
               if (!this.inGroup(x, z, size) && (this.seen(x, y, z) != 2 || !this.sameWall())) {
                  return false;
               }
            }
         }

         for (int i = 0; i < size; i++) {
            if (this.kind(this.groupX[i], y + 1, this.groupZ[i]) == 3 || this.kind(this.groupX[i], y - 1, this.groupZ[i]) == 3) {
               return false;
            }
         }

         this.groupSize = size;
         return true;
      } else {
         return false;
      }
   }

   private boolean inGroup(int x, int z, int size) {
      for (int i = 0; i < size; i++) {
         if (this.groupX[i] == x && this.groupZ[i] == z) {
            return true;
         }
      }

      return false;
   }

   private byte seen(int x, int y, int z) {
      byte kind = this.kind(x, y, z);
      if (kind != 4) {
         return kind;
      } else {
         this.guessed = true;
         return 2;
      }
   }

   private boolean sameWall() {
      if (this.lastBlock == null) {
         return true;
      } else {
         if (this.wall == null) {
            this.wall = this.lastBlock;
         }

         return this.lastBlock == this.wall;
      }
   }

   private byte kind(int x, int y, int z) {
      WorldChunk chunk = this.around[((x >> 4) + 1) * 3 + (z >> 4) + 1];
      this.lastBlock = null;
      if (chunk == null) {
         return 4;
      } else {
         int index = chunk.getSectionIndex(y);
         if (index >= 0 && index < chunk.countVerticalSections()) {
            BlockState state = chunk.getSection(index).getBlockState(x & 15, y & 15, z & 15);
            this.lastBlock = state.getBlock();
            return kindOf(state);
         } else {
            return 0;
         }
      }
   }

   private boolean enclosed(int x, int y, int z) {
      return this.full(x + 1, y, z)
         && this.full(x - 1, y, z)
         && this.full(x, y, z + 1)
         && this.full(x, y, z - 1)
         && this.full(x, y + 1, z)
         && this.full(x, y - 1, z);
   }

   private boolean full(int x, int y, int z) {
      WorldChunk chunk = this.around[((x >> 4) + 1) * 3 + (z >> 4) + 1];
      if (chunk == null) {
         return false;
      } else {
         int index = chunk.getSectionIndex(y);
         return index >= 0 && index < chunk.countVerticalSections() && chunk.getSection(index).getBlockState(x & 15, y & 15, z & 15).isOpaqueFullCube();
      }
   }

   private static boolean hasBlocks(ChunkSection section, int fromY, int toY) {
      if (!section.hasAny(state -> !state.isAir())) {
         return false;
      } else {
         for (int y = fromY; y <= toY; y++) {
            for (int z = 0; z < 16; z++) {
               for (int x = 0; x < 16; x++) {
                  if (!section.getBlockState(x, y, z).isAir()) {
                     return true;
                  }
               }
            }
         }

         return false;
      }
   }

   private static byte kindOf(BlockState state) {
      Block block = state.getBlock();
      if (block == Blocks.STONE) {
         return 1;
      } else {
         return isBlob(block) ? 2 : (byte)(state.isAir() ? 3 : 0);
      }
   }

   private static boolean isBlob(Block block) {
      return block == Blocks.DIORITE || block == Blocks.ANDESITE || block == Blocks.GRANITE || block == Blocks.GRAVEL;
   }

   private static boolean carriesStone(Block block) {
      return block == Blocks.STONE || block == Blocks.DEEPSLATE;
   }

   private static boolean matters(BlockState state) {
      return state != null && (kindOf(state) != 0 || carriesStone(state.getBlock()));
   }

   public record Find(long pos, int height, long[] stacks) {
   }

   public record ScanConfig(int minY, int maxY, int stackHeight) {
   }
}
