package dev.koth.visuals.module.impl.cosmetics.knives;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;
import org.joml.Matrix4f;

public final class ButterflyModel {
   public static final int BLADE = 0;
   public static final int P = 1;
   public static final int C = 2;
   public static final byte STEEL = 0;
   public static final byte PAINTED = 1;
   public final ButterflyModel.ModelPart[] parts;
   public static final int STAGE = 0;
   public static final int FINE = 1;
   public static final int SMALL = 2;
   public static final int LEVELS = 3;

   private ButterflyModel(ButterflyModel.ModelPart[] uArray) {
      this.parts = uArray;
   }

   public static ButterflyModel read(InputStream resourceAsStream) throws IOException {
      GZIPInputStream gzipInputStream = new GZIPInputStream(resourceAsStream);

      ByteBuffer order;
      try {
         order = ByteBuffer.wrap(gzipInputStream.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
      } catch (Throwable error) {
         try {
            gzipInputStream.close();
         } catch (Throwable readError) {
            error.addSuppressed(readError);
         }

         throw error;
      }

      gzipInputStream.close();
      int version;
      if (order.getInt() == 1112234064 && (version = order.getInt()) >= 1 && version <= 2) {
         ButterflyModel.ModelPart[] uArray = new ButterflyModel.ModelPart[order.getInt()];

         for (int i = 0; i < uArray.length; i++) {
            byte[] bytes = new byte[order.get() & 255];
            order.get(bytes);
            float pivotX = order.getFloat();
            float pivotY = order.getFloat();
            int vertexCount = order.getInt();
            int indexCount = version == 1 ? order.getInt() : 0;
            float[] pos = floats(order, vertexCount * 3);
            float[] nor = floats(order, vertexCount * 3);
            float[] uv = floats(order, vertexCount * 2);
            byte[] mat = new byte[vertexCount];
            order.get(mat);
            int[][] levels = new int[version == 1 ? 1 : order.getInt()][];

            for (int j = 0; j < levels.length; j++) {
               levels[j] = ints(order, (version == 1 ? indexCount : order.getInt()) * 3);
            }

            uArray[i] = new ButterflyModel.ModelPart(new String(bytes, StandardCharsets.UTF_8), pivotX, pivotY, pos, nor, uv, mat, levels);
         }

         return new ButterflyModel(uArray);
      } else {
         throw new IOException("not a KOTH knife model");
      }
   }

   private static int[] ints(ByteBuffer order, int count) {
      int[] ints = new int[count];
      order.asIntBuffer().get(ints);
      order.position(order.position() + count * 4);
      return ints;
   }

   private static float[] floats(ByteBuffer order, int count) {
      float[] floats = new float[count];
      order.asFloatBuffer().get(floats);
      order.position(order.position() + count * 4);
      return floats;
   }

   public Matrix4f hinge(int partIndex, float hingeAngle, Matrix4f matrix) {
      ButterflyModel.ModelPart part = this.parts[partIndex];
      return matrix.translation(part.pivotX, part.pivotY, 0.0F).rotateZ(hingeAngle).translate(-part.pivotX, -part.pivotY, 0.0F);
   }

   public static final class ModelPart {
      public final String name;
      public final float pivotX;
      public final float pivotY;
      public final float[] pos;
      public final float[] nor;
      public final float[] uv;
      public final byte[] mat;
      public final int[][] levels;

      ModelPart(String name, float pivotX, float pivotY, float[] pos, float[] nor, float[] uv, byte[] mat, int[][] levels) {
         this.name = name;
         this.pivotX = pivotX;
         this.pivotY = pivotY;
         this.pos = pos;
         this.nor = nor;
         this.uv = uv;
         this.mat = mat;
         this.levels = levels;
      }

      public int vertices() {
         return this.mat.length;
      }

      public int[] triangles(int levelIndex) {
         return this.levels[Math.min(levelIndex, this.levels.length - 1)];
      }
   }
}
