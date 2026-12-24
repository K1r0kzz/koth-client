package dev.koth.visuals.packages.client.outline;

import java.util.Arrays;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;

final class BlockShape {
   final float[] edges;
   final float[] boxes;
   final float minX;
   final float minY;
   final float minZ;
   final float maxX;
   final float maxY;
   final float maxZ;
   private static VoxelShape lastSource;
   private static BlockShape lastShape;

   private BlockShape(float[] edges, float[] boxes, Box boundingBox) {
      this.edges = edges;
      this.boxes = boxes;
      this.minX = (float)boundingBox.minX;
      this.minY = (float)boundingBox.minY;
      this.minZ = (float)boundingBox.minZ;
      this.maxX = (float)boundingBox.maxX;
      this.maxY = (float)boundingBox.maxY;
      this.maxZ = (float)boundingBox.maxZ;
   }

   static BlockShape of(VoxelShape shape) {
      if (shape == lastSource) {
         return lastShape;
      } else if (shape.isEmpty()) {
         return null;
      } else {
         float[][] entries = new float[][]{new float[72]};
         int[] faceCount = new int[]{0};
         shape.forEachEdge((value, eachEdgeValue, innerValue, otherValue, nextValue, localValue) -> {
            if (faceCount[0] + 6 > entries[0].length) {
               entries[0] = Arrays.copyOf(entries[0], entries[0].length * 2);
            }

            float[] faces = entries[0];
            int offset = faceCount[0];
            faces[offset] = (float)value;
            faces[offset + 1] = (float)eachEdgeValue;
            faces[offset + 2] = (float)innerValue;
            faces[offset + 3] = (float)otherValue;
            faces[offset + 4] = (float)nextValue;
            faces[offset + 5] = (float)localValue;
            faceCount[0] += 6;
         });
         float[][] otherEntries = new float[][]{new float[12]};
         int[] edgeCount = new int[]{0};
         shape.forEachBox((value, eachBoxValue, innerValue, otherValue, nextValue, localValue) -> {
            if (edgeCount[0] + 6 > otherEntries[0].length) {
               otherEntries[0] = Arrays.copyOf(otherEntries[0], otherEntries[0].length * 2);
            }

            float[] edges = otherEntries[0];
            int edgeOffset = edgeCount[0];
            edges[edgeOffset] = (float)value;
            edges[edgeOffset + 1] = (float)eachBoxValue;
            edges[edgeOffset + 2] = (float)innerValue;
            edges[edgeOffset + 3] = (float)otherValue;
            edges[edgeOffset + 4] = (float)nextValue;
            edges[edgeOffset + 5] = (float)localValue;
            edgeCount[0] += 6;
         });
         BlockShape blockShape = new BlockShape(Arrays.copyOf(entries[0], faceCount[0]), Arrays.copyOf(otherEntries[0], edgeCount[0]), shape.getBoundingBox());
         if (lastShape != null && lastShape.sameAs(blockShape)) {
            blockShape = lastShape;
         }

         lastSource = shape;
         lastShape = blockShape;
         return blockShape;
      }
   }

   int edgeCount() {
      return this.edges.length / 6;
   }

   int boxCount() {
      return this.boxes.length / 6;
   }

   float sizeX() {
      return this.maxX - this.minX;
   }

   float sizeY() {
      return this.maxY - this.minY;
   }

   float sizeZ() {
      return this.maxZ - this.minZ;
   }

   boolean sameAs(BlockShape shape) {
      return shape == this || shape != null && Arrays.equals(this.edges, shape.edges) && Arrays.equals(this.boxes, shape.boxes);
   }
}
