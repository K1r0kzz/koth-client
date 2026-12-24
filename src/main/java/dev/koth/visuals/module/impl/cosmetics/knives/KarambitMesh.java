package dev.koth.visuals.module.impl.cosmetics.knives;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.zip.InflaterInputStream;
import org.joml.Vector3f;

public final class KarambitMesh {
   public static final int STEEL = 0;
   public static final int SCALES = 1;
   public static final int SCREWS = 2;
   public static final float RING_RADIUS = 0.017F;
   public final int vertices;
   public final int quads;
   public final float[] x;
   public final float[] y;
   public final float[] z;
   public final float[] nx;
   public final float[] ny;
   public final float[] nz;
   public final float[] u;
   public final float[] v;
   public final byte[] metal;
   public final byte[] rough;
   public final byte[] part;
   public final int[] corners;
   private static KarambitMesh[] lods;
   private Vector3f centre;
   private float tipDistance = -1.0F;

   private KarambitMesh(int vertices, int quads) {
      this.vertices = vertices;
      this.quads = quads;
      this.x = new float[vertices];
      this.y = new float[vertices];
      this.z = new float[vertices];
      this.nx = new float[vertices];
      this.ny = new float[vertices];
      this.nz = new float[vertices];
      this.u = new float[vertices];
      this.v = new float[vertices];
      this.metal = new byte[vertices];
      this.rough = new byte[vertices];
      this.part = new byte[vertices];
      this.corners = new int[quads * 4];
   }

   public float metal(int metalIndex) {
      return (this.metal[metalIndex] & 255) / 255.0F;
   }

   public float rough(int roughIndex) {
      return (this.rough[roughIndex] & 255) / 255.0F;
   }

   public static synchronized KarambitMesh lod(int lodIndex) {
      if (lods == null) {
         try (InputStream resourceAsStream = KarambitMesh.class.getResourceAsStream("/assets/kothgfx/knives/karambit/karambit.pkm")) {
            if (resourceAsStream == null) {
               throw new IllegalStateException("The karambit's mesh is missing: assets/kothgfx/knives/karambit/karambit.pkm");
            }

            lods = read(resourceAsStream);
         } catch (IOException exception) {
            throw new IllegalStateException("The karambit's mesh could not be read", exception);
         }
      }

      return lods[Math.clamp((long)lodIndex, 0, lods.length - 1)];
   }

   public static KarambitMesh[] read(InputStream resourceAsStream) throws IOException {
      byte[] allBytes = new InflaterInputStream(resourceAsStream).readAllBytes();
      ByteBuffer order = ByteBuffer.wrap(allBytes).order(ByteOrder.LITTLE_ENDIAN);
      if (order.get() == 80 && order.get() == 75 && order.get() == 77 && order.get() == 49) {
         int meshCount = order.getInt();
         KarambitMesh[] karambitMeshs = new KarambitMesh[meshCount];

         for (int i = 0; i < meshCount; i++) {
            int vertices = order.getInt();
            int quads = order.getInt();
            KarambitMesh karambitMesh = new KarambitMesh(vertices, quads);

            for (int j = 0; j < vertices; j++) {
               karambitMesh.x[j] = order.getFloat();
               karambitMesh.y[j] = order.getFloat();
               karambitMesh.z[j] = order.getFloat();
               karambitMesh.nx[j] = order.getFloat();
               karambitMesh.ny[j] = order.getFloat();
               karambitMesh.nz[j] = order.getFloat();
               karambitMesh.u[j] = order.getFloat();
               karambitMesh.v[j] = order.getFloat();
               karambitMesh.metal[j] = order.get();
               karambitMesh.rough[j] = order.get();
               karambitMesh.part[j] = order.get();
               order.get();
            }

            for (int k = 0; k < quads * 4; k++) {
               karambitMesh.corners[k] = order.getShort() & '\uffff';
            }

            karambitMeshs[i] = karambitMesh;
         }

         return karambitMeshs;
      } else {
         throw new IOException("Not a baked knife mesh");
      }
   }

   public synchronized Vector3f centre() {
      if (this.centre == null) {
         Vector3f centre = new Vector3f();
         Vector3f vector3f = new Vector3f();
         Vector3f vector = new Vector3f();
         Vector3f centreVector = new Vector3f();
         float totalCrossLength = 0.0F;

         for (int i = 0; i < this.quads; i++) {
            int corner = this.corners[i * 4];
            int centreCorner = this.corners[i * 4 + 1];
            int otherCorner = this.corners[i * 4 + 2];
            int nextCorner = this.corners[i * 4 + 3];

            for (int[] triangle : new int[][]{{corner, centreCorner, otherCorner}, {otherCorner, nextCorner, corner}}) {
               vector3f.set(this.x[triangle[0]], this.y[triangle[0]], this.z[triangle[0]]);
               vector.set(this.x[triangle[1]], this.y[triangle[1]], this.z[triangle[1]]);
               centreVector.set(this.x[triangle[2]], this.y[triangle[2]], this.z[triangle[2]]);
               float crossLength = new Vector3f(vector).sub(vector3f).cross(new Vector3f(centreVector).sub(vector3f)).length() * 0.5F;
               centre.add(new Vector3f(vector3f).add(vector).add(centreVector).mul(crossLength / 3.0F));
               totalCrossLength += crossLength;
            }
         }

         this.centre = totalCrossLength > 0.0F ? centre.div(totalCrossLength) : centre;
      }

      return new Vector3f(this.centre);
   }

   public Vector3f tip() {
      int total = 0;
      float furthest = -1.0F;

      for (int i = 0; i < this.vertices; i++) {
         float squared = this.x[i] * this.x[i] + this.y[i] * this.y[i] + this.z[i] * this.z[i];
         if (squared > furthest) {
            furthest = squared;
            total = i;
         }
      }

      this.tipDistance = (float)Math.sqrt(furthest);
      return new Vector3f(this.x[total], this.y[total], this.z[total]);
   }

   public float reach() {
      if (this.tipDistance < 0.0F) {
         this.tip();
      }

      return this.tipDistance;
   }
}
