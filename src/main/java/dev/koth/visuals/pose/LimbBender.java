package dev.koth.visuals.pose;

import java.util.List;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import net.minecraft.client.model.ModelPart.Quad;
import net.minecraft.client.model.ModelPart.Vertex;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;

public final class LimbBender {
   public static final float MAX = (float)Math.toRadians(140.0);
   private static final float EPSILON = 0.001F;
   @Nullable
   private static Object owner;
   private static boolean active;
   private static float joint;
   private static float centreZ;
   private static float side;
   private static float cos;
   private static float sin;
   private static float tanHalf;
   private static final float[] A = new float[40];
   private static final float[] B = new float[40];
   private static final float[] P = new float[3];
   private static final float[] N = new float[3];
   private static final Vector3f NORMAL = new Vector3f();
   private static final Vector3f POSITION = new Vector3f();

   private LimbBender() {
   }

   public static boolean active() {
      return active;
   }

   public static void begin(Object item, List<Cuboid> cuboids, float kothv$bend, float kothv$bendDirection) {
      if (!cuboids.isEmpty() && !(kothv$bend <= 0.001F)) {
         Cuboid cuboid = cuboids.get(0);
         joint = (cuboid.minY + cuboid.maxY) / 2.0F;
         centreZ = (cuboid.minZ + cuboid.maxZ) / 2.0F;
         float beginKOTH$bend = Math.min(MAX, kothv$bend);
         side = kothv$bendDirection < 0.0F ? -1.0F : 1.0F;
         cos = (float)Math.cos(beginKOTH$bend);
         sin = (float)Math.sin(beginKOTH$bend);
         tanHalf = (float)Math.tan(beginKOTH$bend / 2.0F);
         owner = item;
         active = true;
      }
   }

   public static void retarget(float retargetJoint) {
      if (active) {
         joint = retargetJoint;
      }
   }

   public static void end(Object item) {
      if (owner == item) {
         owner = null;
         active = false;
      }
   }

   public static void reset() {
      owner = null;
      active = false;
   }

   public static void map(float cellSize, float otherCellSize, float nextCellSize, float[] out) {
      float deltaCellSize = (nextCellSize - centreZ) * side;
      float maxDeltaOffset = otherCellSize - joint;
      float deltaOffset = -deltaCellSize * tanHalf;
      float otherDeltaOffset = deltaCellSize;
      float nextDeltaOffset;
      if (Math.abs(maxDeltaOffset) < 0.001F) {
         nextDeltaOffset = deltaOffset;
      } else if (maxDeltaOffset < 0.0F) {
         nextDeltaOffset = maxDeltaOffset > deltaOffset ? deltaOffset : maxDeltaOffset;
      } else if (maxDeltaOffset < -deltaOffset) {
         nextDeltaOffset = deltaOffset;
      } else {
         otherDeltaOffset = deltaCellSize * cos + maxDeltaOffset * sin;
         nextDeltaOffset = -deltaCellSize * sin + maxDeltaOffset * cos;
      }

      out[0] = cellSize;
      out[1] = joint + nextDeltaOffset;
      out[2] = centreZ + otherDeltaOffset * side;
   }

   public static boolean lower(float cellSize) {
      return cellSize > joint + 0.001F;
   }

   public static void turnNormal(float x, float y, float z, float[] out) {
      float sideZ = z * side;
      float turnedZ = sideZ * cos + y * sin;
      float turnedY = -sideZ * sin + y * cos;
      out[0] = x;
      out[1] = turnedY;
      out[2] = turnedZ * side;
   }

   public static void compile(List<Cuboid> cuboids, Entry entry, VertexConsumer vertexConsumer, int light, int overlay, int color) {
      Matrix4f positionMatrix = entry.getPositionMatrix();

      for (Cuboid cuboid : cuboids) {
         for (Quad side : cuboid.sides) {
            Vertex[] vertices = side.vertices();
            int length = vertices.length;
            float min = Float.MAX_VALUE;
            float max = -Float.MAX_VALUE;

            for (int i = 0; i < length; i++) {
               Vertex vertice = vertices[i];
               A[i * 5] = vertice.x();
               A[i * 5 + 1] = vertice.y();
               A[i * 5 + 2] = vertice.z();
               A[i * 5 + 3] = vertice.u();
               A[i * 5 + 4] = vertice.v();
               min = Math.min(min, vertice.y());
               max = Math.max(max, vertice.y());
            }

            float x = side.direction().x();
            float y = side.direction().y();
            float z = side.direction().z();
            if (min < joint - 0.001F && max > joint + 0.001F) {
               int clip = clip(A, length, B, true);
               emit(B, clip, false, x, y, z, positionMatrix, entry, vertexConsumer, light, overlay, color);
               int compileClip = clip(A, length, B, false);
               emit(B, compileClip, true, x, y, z, positionMatrix, entry, vertexConsumer, light, overlay, color);
            } else {
               emit(A, length, lower((min + max) / 2.0F), x, y, z, positionMatrix, entry, vertexConsumer, light, overlay, color);
            }
         }
      }
   }

   private static int clip(float[] source, int length, float[] clipped, boolean keepBelow) {
      int clip = 0;

      for (int i = 0; i < length; i++) {
         int clipLength = (i + 1) % length;
         float clipJoint = source[i * 5 + 1] - joint;
         float otherJoint = source[clipLength * 5 + 1] - joint;
         boolean belowDeltaValue = keepBelow ? clipJoint <= 0.001F : clipJoint >= -0.001F;
         boolean belowJoint = keepBelow ? otherJoint <= 0.001F : otherJoint >= -0.001F;
         if (belowDeltaValue) {
            System.arraycopy(source, i * 5, clipped, clip * 5, 5);
            clip++;
         }

         if (belowDeltaValue != belowJoint && Math.abs(clipJoint - otherJoint) > 0.001F) {
            float nextJoint = clipJoint / (clipJoint - otherJoint);

            for (int j = 0; j < 5; j++) {
               clipped[clip * 5 + j] = source[i * 5 + j] + (source[clipLength * 5 + j] - source[i * 5 + j]) * nextJoint;
            }

            clipped[clip * 5 + 1] = joint;
            clip++;
         }
      }

      return clip;
   }

   private static void emit(
      float[] polygon, int clip, boolean lower, float x, float y, float z, Matrix4f positionMatrix, Entry entry, VertexConsumer vertexConsumer, int light, int overlay, int color
   ) {
      if (clip >= 3) {
         if (lower) {
            turnNormal(x, y, z, N);
            entry.transformNormal(N[0], N[1], N[2], NORMAL);
         } else {
            entry.transformNormal(x, y, z, NORMAL);
         }

         float normalX = NORMAL.x();
         float normalY = NORMAL.y();
         float normalZ = NORMAL.z();

         for (int i = 0; i < 4; i++) {
            int emitClip = Math.min(i, clip - 1);
            map(polygon[emitClip * 5], polygon[emitClip * 5 + 1], polygon[emitClip * 5 + 2], P);
            positionMatrix.transformPosition(P[0] / 16.0F, P[1] / 16.0F, P[2] / 16.0F, POSITION);
            vertexConsumer.vertex(POSITION.x(), POSITION.y(), POSITION.z(), color, polygon[emitClip * 5 + 3], polygon[emitClip * 5 + 4], overlay, light, normalX, normalY, normalZ);
         }
      }
   }

   public static void hand(ModelPart armPart, List<Cuboid> kothv$cubes, MatrixStack matrices) {
      BendableModelPart bendableModelPart = (BendableModelPart)(Object)armPart;
      float kothv$bend = Math.min(MAX, bendableModelPart.kothv$bend());
      if (!(kothv$bend <= 0.001F) && !kothv$cubes.isEmpty()) {
         Cuboid kothv$cube = kothv$cubes.get(0);
         float minY = (kothv$cube.minY + kothv$cube.maxY) / 2.0F / 16.0F;
         float minZ = (kothv$cube.minZ + kothv$cube.maxZ) / 2.0F / 16.0F;
         float direction = bendableModelPart.kothv$bendDirection() < 0.0F ? -1.0F : 1.0F;
         matrices.translate(0.0F, minY, minZ);
         matrices.multiply(RotationAxis.POSITIVE_X.rotation(direction * kothv$bend));
         matrices.translate(0.0F, -minY, -minZ);
      }
   }
}
