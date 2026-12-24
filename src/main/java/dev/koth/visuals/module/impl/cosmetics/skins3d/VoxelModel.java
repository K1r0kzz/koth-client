package dev.koth.visuals.module.impl.cosmetics.skins3d;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;
import dev.koth.visuals.annotations.Nullable;

public final class VoxelModel {
   public static final int HEAD = 0;
   public static final int BODY = 1;
   public static final int RIGHT_ARM = 2;
   public static final int LEFT_ARM = 3;
   public static final int RIGHT_LEG = 4;
   public static final int LEFT_LEG = 5;
   public static final int PARTS = 6;
   public static final int QUAD_INTS = 5;
   public static final float[] THICKNESS = new float[]{1.0F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F};
   public static final float[] SHADE = new float[]{1.0F, 0.8F, 0.68F, 0.6F};
   static final int ALPHA_MIN = 26;
   static final int SOLID = 250;
   public static final int[][] NORMALS = new int[][]{{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
   private static final int[][] WIDE = new int[][]{
      {-4, -8, -4, 8, 8, 8, 32, 0},
      {-4, 0, -2, 8, 12, 4, 16, 32},
      {-3, -2, -2, 4, 12, 4, 40, 32},
      {-1, -2, -2, 4, 12, 4, 48, 48},
      {-2, 0, -2, 4, 12, 4, 0, 32},
      {-2, 0, -2, 4, 12, 4, 0, 48}
   };
   private static final int[][] SLIM = new int[][]{WIDE[0], WIDE[1], {-2, -2, -2, 3, 12, 4, 40, 32}, {-1, -2, -2, 3, 12, 4, 48, 48}, WIDE[4], WIDE[5]};
   public static final int[][] BASE_TEX = new int[][]{{0, 0}, {16, 16}, {40, 16}, {32, 48}, {0, 16}, {16, 48}};
   public static final float[][] PIVOT = new float[][]{
      {0.0F, 0.0F, 0.0F}, {0.0F, 0.0F, 0.0F}, {-5.0F, 2.0F, 0.0F}, {5.0F, 2.0F, 0.0F}, {-1.9F, 12.0F, 0.0F}, {1.9F, 12.0F, 0.0F}
   };
   private static final int[] CCW = new int[]{-1, -1, 1, -1, 1, 1, -1, 1};
   private static final int[] CW = new int[]{-1, -1, -1, 1, 1, 1, 1, -1};

   private VoxelModel() {
   }

   public static int[] box(int part, boolean slim) {
      return (slim ? SLIM : WIDE)[part];
   }

   public static VoxelModel.ModelLayers build(int[] pixels, boolean slim) {
      if (pixels.length < 4096) {
         throw new IllegalArgumentException("A skin has 64x64 pixels, got " + pixels.length);
      } else {
         VoxelModel.PartQuads[] layers = new VoxelModel.PartQuads[6];

         for (int i = 0; i < 6; i++) {
            layers[i] = layer(pixels, i, box(i, slim));
         }

         return new VoxelModel.ModelLayers(layers, slim);
      }
   }

   public static VoxelModel.ModelLayers readModel(InputStream inputStream, boolean slim) throws IOException {
      VoxelModel.ModelLayers model;
      try (DataInputStream dataInputStream = new DataInputStream(new GZIPInputStream(inputStream))) {
         if (dataInputStream.readInt() != 1448627506) {
            throw new IOException("Invalid voxel model signature");
         }

         float cellSize = dataInputStream.readFloat();
         if (!Float.isFinite(cellSize) || cellSize < 0.0078125F || cellSize > 1.0F) {
            throw new IOException("Invalid voxel grid size");
         }

         float[][] pivots = new float[6][3];

         for (float[] pivot : pivots) {
            for (int i = 0; i < 3; i++) {
               pivot[i] = dataInputStream.readFloat();
               if (!Float.isFinite(pivot[i]) || Math.abs(pivot[i]) > 128.0F) {
                  throw new IOException("Invalid voxel joint");
               }
            }
         }

         VoxelModel.PartQuads[] layers = new VoxelModel.PartQuads[6];
         int totalQuads = 0;

         for (int j = 0; j < 6; j++) {
            int[] box = new int[8];

            for (int k = 0; k < 3; k++) {
               box[k] = dataInputStream.readInt();
               if (Math.abs((long)box[k]) > 128L) {
                  throw new IOException("Voxel origin outside model bounds");
               }
            }

            int quadCount = dataInputStream.readInt();
            if (quadCount < 0 || quadCount > 100000 - totalQuads) {
               throw new IOException("Too many voxel faces");
            }

            totalQuads += quadCount;
            int[] data = new int[quadCount * 5];

            for (int index = 0; index < quadCount; index++) {
               int base = index * 5;
               data[base] = dataInputStream.readInt();
               if ((data[base] & 7) >= NORMALS.length) {
                  throw new IOException("Invalid voxel normal");
               }

               for (int corner = 1; corner <= 4; corner++) {
                  data[base + corner] = dataInputStream.readInt();
                  if ((data[base + corner] & 0xFF000000) != 0) {
                     throw new IOException("A sculpture cannot grow with the shell depth");
                  }
               }
            }

            layers[j] = new VoxelModel.PartQuads(j, box, data, quadCount, cellSize);
         }

         if (dataInputStream.read() != -1) {
            throw new IOException("Trailing voxel model data");
         }

         model = new VoxelModel.ModelLayers(layers, slim, true, pivots);
      }

      return model;
   }

   static int texel(int[] box, int axis, boolean positive, int texU, int texV) {
      int sizeX = box[3];
      int sizeZ = box[5];
      int texX = box[6];
      int texY = box[7];

      return switch (axis) {
         case 0 -> positive ? texX + sizeZ + sizeX + texU + 64 * (texY + sizeZ + texV) : texX + sizeZ - 1 - texU + 64 * (texY + sizeZ + texV);
         case 1 -> positive ? texX + sizeZ + sizeX + texU + 64 * (texY + sizeZ - 1 - texV) : texX + sizeZ + texU + 64 * (texY + sizeZ - 1 - texV);
         default -> positive ? texX + 2 * sizeZ + sizeX + sizeX - 1 - texU + 64 * (texY + sizeZ + texV) : texX + sizeZ + texU + 64 * (texY + sizeZ + texV);
      };
   }

   private static VoxelModel.PartQuads layer(int[] pixels, int part, int[] box) {
      int sizeX = box[3];
      int sizeY = box[4];
      int sizeZ = box[5];
      int gridX = sizeX + 2;
      int gridY = sizeY + 2;
      int gridZ = sizeZ + 2;
      int volume = gridX * gridY * gridZ;
      int[][] texels = new int[][]{new int[volume], new int[volume], new int[volume]};
      byte[] occupancy = new byte[volume];
      boolean empty = true;
      int kindVisible = 2;
      int kindSolid = 3;
      int[] direction = new int[3];
      int[] faceTexel = new int[3];

      for (int x = -1; x <= sizeX; x++) {
         for (int y = -1; y <= sizeY; y++) {
            for (int z = -1; z <= sizeZ; z++) {
               int index = x + 1 + gridX * (y + 1 + gridY * (z + 1));
               direction[0] = x < 0 ? -1 : (x >= sizeX ? 1 : 0);
               direction[1] = y < 0 ? -1 : (y >= sizeY ? 1 : 0);
               direction[2] = z < 0 ? -1 : (z >= sizeZ ? 1 : 0);
               if (direction[0] == 0 && direction[1] == 0 && direction[2] == 0) {
                  occupancy[index] = 1;
               } else {
                  int clampedX = Math.clamp((long)x, 0, sizeX - 1);
                  int clampedY = Math.clamp((long)y, 0, sizeY - 1);
                  int clampedZ = Math.clamp((long)z, 0, sizeZ - 1);
                  boolean visible = true;
                  boolean solid = true;

                  for (int i = 0; i < 3; i++) {
                     faceTexel[i] = -1;
                     if (direction[i] != 0) {
                        int texU = i == 0 ? clampedZ : clampedX;
                        int texV = i == 1 ? clampedZ : clampedY;
int texelIndex = texel(box, i, direction[i] > 0, texU, texV);
int alpha = pixels[texelIndex] >>> 24;
                        if (alpha < 26) {
                           visible = false;
                           break;
                        }

                        solid &= alpha >= 250;
faceTexel[i] = texelIndex;
                     }
                  }

                  if (!visible) {
                     texels[0][index] = texels[1][index] = texels[2][index] = -1;
                  } else {
                     for (int j = 0; j < 3; j++) {
                        int faceTexelValue = faceTexel[j];
                        if (faceTexelValue < 0) {
                           faceTexelValue = faceTexel[1] >= 0 ? faceTexel[1] : (faceTexel[2] >= 0 ? faceTexel[2] : faceTexel[0]);
                        }

                        texels[j][index] = faceTexelValue;
                     }

                     occupancy[index] = (byte)(solid ? 3 : 2);
                  }
               }
            }
         }
      }

      int[] quadData = new int[320];
      int quadCount = 0;
      int[] probe = new int[3];
      int[] cornerSign = new int[3];
      int[] occlusion = new int[4];
      int[] cornerPos = new int[4];
      int[] uvBits = new int[4];

      for (int qx = -1; qx <= sizeX; qx++) {
         for (int qy = -1; qy <= sizeY; qy++) {
            for (int qz = -1; qz <= sizeZ; qz++) {
               int index = qx + 1 + gridX * (qy + 1 + gridY * (qz + 1));
               if (occupancy[index] >= 2) {
                  for (int k = 0; k < 6; k++) {
                     int axis = k >> 1;
                     int dir = (k & 1) == 0 ? -1 : 1;
                     probe[0] = qx;
                     probe[1] = qy;
                     probe[2] = qz;
                     probe[axis] += dir;
                     byte neighborKind = kindAt(occupancy, probe, sizeX, sizeY, sizeZ);
                     if (neighborKind != 1 && neighborKind != 3) {
                        int axisB = (axis + 1) % 3;
                        int axisC = (axis + 2) % 3;
                        int[] winding = dir > 0 ? CCW : CW;

                        for (int windingIndex = 0; windingIndex < 4; windingIndex++) {
                           int signB = winding[2 * windingIndex];
                           int signC = winding[2 * windingIndex + 1];
                           cornerSign[axis] = dir > 0 ? 1 : 0;
                           cornerSign[axisB] = signB > 0 ? 1 : 0;
                           cornerSign[axisC] = signC > 0 ? 1 : 0;
                           cornerPos[windingIndex] = pack(qx, qy, qz, cornerSign, sizeX, sizeY, sizeZ);
                           boolean sideA = filled(occupancy, probe, axisB, signB, -1, 0, sizeX, sizeY, sizeZ);
                           boolean sideB = filled(occupancy, probe, axisC, signC, -1, 0, sizeX, sizeY, sizeZ);
                           boolean diagonal = filled(occupancy, probe, axisB, signB, axisC, signC, sizeX, sizeY, sizeZ);
                           occlusion[windingIndex] = sideA && sideB ? 3 : (sideA ? 1 : 0) + (sideB ? 1 : 0) + (diagonal ? 1 : 0);
                           uvBits[windingIndex] = cornerSign[axisB] | cornerSign[axisC] << 1;
                        }

                        int rotation = Math.abs(occlusion[0] - occlusion[2]) > Math.abs(occlusion[1] - occlusion[3]) ? 1 : 0;
                        int texel = texels[axis][index];
                        int packed = k | (texel & 63) << 3 | texel >>> 6 << 9;
                        if (quadCount * 5 + 5 > quadData.length) {
                           quadData = Arrays.copyOf(quadData, quadData.length * 2);
                        }

                        int base = quadCount * 5;

                        for (int cornerIndex = 0; cornerIndex < 4; cornerIndex++) {
                           int rotatedCorner = cornerIndex + rotation & 3;
                           packed |= occlusion[rotatedCorner] << 15 + 2 * cornerIndex;
                           packed |= uvBits[rotatedCorner] << 23 + 2 * cornerIndex;
                           quadData[base + 1 + cornerIndex] = cornerPos[rotatedCorner];
                        }

                        quadData[base] = packed;
                        quadCount++;
                     }
                  }
               }
            }
         }
      }

      return new VoxelModel.PartQuads(part, box, Arrays.copyOf(quadData, quadCount * 5), quadCount);
   }

   private static byte kindAt(byte[] occupancy, int[] position, int sizeX, int sizeY, int sizeZ) {
      return position[0] >= -1 && position[0] <= sizeX && position[1] >= -1 && position[1] <= sizeY && position[2] >= -1 && position[2] <= sizeZ
         ? occupancy[position[0] + 1 + (sizeX + 2) * (position[1] + 1 + (sizeY + 2) * (position[2] + 1))]
         : 0;
   }

   private static boolean filled(byte[] occupancy, int[] position, int axisA, int offsetA, int axisB, int offsetB, int sizeX, int sizeY, int sizeZ) {
      int x = position[0];
      int y = position[1];
      int z = position[2];
      int[] neighbor = new int[]{x, y, z};
      neighbor[axisA] += offsetA;
      if (axisB >= 0) {
         neighbor[axisB] += offsetB;
      }

      return kindAt(occupancy, neighbor, sizeX, sizeY, sizeZ) != 0;
   }

   private static int pack(int x, int y, int z, int[] sign, int sizeX, int sizeY, int sizeZ) {
      int packed = 0;
      int[] position = new int[]{x, y, z};
      int[] size = new int[]{sizeX, sizeY, sizeZ};

      for (int i = 0; i < 3; i++) {
         int coordinate = position[i];
         int limit = size[i];
         int direction = sign[i];
         int clamped;
         int face;
         if (coordinate < 0) {
            clamped = 0;
            face = direction == 0 ? 1 : 0;
         } else if (coordinate >= limit) {
            clamped = limit;
            face = direction == 1 ? 2 : 0;
         } else {
            clamped = coordinate + direction;
            face = 0;
         }

         packed |= clamped << 8 * i;
         packed |= face << 24 + 2 * i;
      }

      return packed;
   }

   public static final class ModelLayers {
      public final VoxelModel.PartQuads[] layers;
      public final boolean slim;
      public final boolean fullModel;
      public final float[][] pivots;
      public final boolean rigidHead;

      ModelLayers(VoxelModel.PartQuads[] layers, boolean slim) {
         this(layers, slim, false);
      }

      ModelLayers(VoxelModel.PartQuads[] layers, boolean slim, boolean fullModel) {
         this(layers, slim, fullModel, VoxelModel.PIVOT);
      }

      ModelLayers(VoxelModel.PartQuads[] layers, boolean slim, boolean fullModel, float[][] pivots) {
         this.layers = layers;
         this.slim = slim;
         this.fullModel = fullModel;
         this.pivots = pivots;
         this.rigidHead = fullModel && Arrays.equals(pivots[0], pivots[1]);
      }

      public int quads() {
         int total = 0;

         for (VoxelModel.PartQuads layer : this.layers) {
            total += layer.quads;
         }

         return total;
      }
   }

   public record Bounds(float minX, float maxX, float maxY, float minZ, float maxZ) {
   }

   public static final class PartQuads {
      public final int part;
      public final int[] box;
      public final int[] data;
      public final int quads;
      public final float cellSize;
      public final float maxY;
      public final float joint;
      @Nullable
      public final VoxelModel.Bounds hand;

      PartQuads(int part, int[] box, int[] copyOf, int quads) {
         this(part, box, copyOf, quads, 1.0F);
      }

      PartQuads(int part, int[] box, int[] quadData, int quads, float cellSize) {
         this.part = part;
         this.box = box;
         this.data = quadData;
         this.quads = quads;
         this.cellSize = cellSize;
         float maxYValue = Float.NEGATIVE_INFINITY;
         float minYValue = Float.POSITIVE_INFINITY;

         for (int quad = 0; quad < quads; quad++) {
            for (int corner = 1; corner <= 4; corner++) {
               float y = box[1] + (quadData[quad * 5 + corner] >>> 8 & 0xFF) * cellSize;
               maxYValue = Math.max(maxYValue, y);
               minYValue = Math.min(minYValue, y);
            }
         }

         this.maxY = quads == 0 ? box[1] + box[4] : maxYValue;
         boolean isLeg = part == 4 || part == 5;
         this.joint = isLeg && cellSize < 1.0F && quads > 0 ? (Math.max(0.0F, minYValue) + maxYValue) / 2.0F : Float.NaN;
         this.hand = (part == 2 || part == 3) && cellSize < 1.0F && quads > 0 ? this.handBounds() : null;
      }

      private VoxelModel.Bounds handBounds() {
         float minX = Float.POSITIVE_INFINITY;
         float maxX = Float.NEGATIVE_INFINITY;
         float minZ = Float.POSITIVE_INFINITY;
         float maxZ = Float.NEGATIVE_INFINITY;

         for (int quad = 0; quad < this.quads; quad++) {
            for (int corner = 0; corner < 4; corner++) {
               if (!(this.coordinate(quad, corner, 1, 0.0F) < this.maxY - 2.5F)) {
                  float x = this.coordinate(quad, corner, 0, 0.0F);
                  float z = this.coordinate(quad, corner, 2, 0.0F);
                  minX = Math.min(minX, x);
                  maxX = Math.max(maxX, x);
                  minZ = Math.min(minZ, z);
                  maxZ = Math.max(maxZ, z);
               }
            }
         }

         return new VoxelModel.Bounds(minX, maxX, this.maxY, minZ, maxZ);
      }

      public int normal(int quad) {
         return this.data[quad * 5] & 7;
      }

      public int texelU(int quad) {
         return this.data[quad * 5] >>> 3 & 63;
      }

      public int texelV(int quad) {
         return this.data[quad * 5] >>> 9 & 63;
      }

      public int shade(int quad, int corner) {
         return this.data[quad * 5] >>> 15 + 2 * corner & 3;
      }

      public int uvCorner(int quad, int corner) {
         return this.data[quad * 5] >>> 23 + 2 * corner & 3;
      }

      public float coordinate(int quad, int corner, int axis, float offset) {
         int packed = this.data[quad * 5 + 1 + corner];
         int coordinate = packed >>> 8 * axis & 0xFF;
         int cornerType = packed >>> 24 + 2 * axis & 3;
         return this.box[axis] + coordinate * this.cellSize + (cornerType == 1 ? -offset : (cornerType == 2 ? offset : 0.0F));
      }
   }
}
