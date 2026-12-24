package dev.koth.visuals.render.xray;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

final class XRayFrame {
   static final int MAX_BODIES = 32;
   final Matrix4f viewProj = new Matrix4f();
   final Matrix4f inverse = new Matrix4f();
   int style;
   float glow;
   float skin;
   float time;
   float focal = 1.0F;
   boolean scan;
   boolean walls;
   final float[] palette = new float[9];
   boolean terrain = true;
   float fade = 1.0F;
   int bodies;
   final Matrix4f[] parts = new Matrix4f[192];
   final Vector4f[] eyes = new Vector4f[192];
   final float[] info = new float[256];
   private final boolean[] posed = new boolean[32];
   private final Matrix4f scratch = new Matrix4f();
   private final Vector3f point = new Vector3f();

   XRayFrame() {
      for (int i = 0; i < this.parts.length; i++) {
         this.parts[i] = new Matrix4f();
         this.eyes[i] = new Vector4f();
      }
   }

   void clear() {
      this.bodies = 0;
   }

   int addBody() {
      if (this.bodies >= 32) {
         return -1;
      } else {
         int posedIndex = this.bodies++;
         this.posed[posedIndex] = false;

         for (int i = 0; i < 6; i++) {
            this.eyes[posedIndex * 6 + i].set(0.0F, 0.0F, 0.0F, 0.0F);
         }

         for (int j = 0; j < 8; j++) {
            this.info[posedIndex * 8 + j] = 0.0F;
         }

         this.info[posedIndex * 8 + 5] = 1.0F;
         this.info[posedIndex * 8 + 7] = 1.0F;
         return posedIndex;
      }
   }

   boolean posed(int slot) {
      return this.posed[slot];
   }

   void markPosed(int slot) {
      this.posed[slot] = true;
   }

   void part(int slot, int i, Matrix4f positionMatrix, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
      float[] canonical = XRayBones.CANONICAL[i];
      float deltaMaxX = (maxX - minX) / (canonical[3] - canonical[0]);
      float deltaMaxY = (maxY - minY) / (canonical[4] - canonical[1]);
      float deltaMaxZ = (maxZ - minZ) / (canonical[5] - canonical[2]);
      if (deltaMaxX > 0.01F && deltaMaxY > 0.01F && deltaMaxZ > 0.01F) {
         int partSlot = slot * 6 + i;
         Matrix4f translate = this.parts[partSlot]
            .set(positionMatrix)
            .scale(0.0625F)
            .translate(minX, minY, minZ)
            .scale(deltaMaxX, deltaMaxY, deltaMaxZ)
            .translate(-canonical[0], -canonical[1], -canonical[2]);
         translate.invert(this.scratch).transformPosition(this.point.set(0.0F, 0.0F, 0.0F));
         if (Float.isFinite(this.point.x) && Float.isFinite(this.point.y) && Float.isFinite(this.point.z)) {
            this.eyes[partSlot].set(this.point.x, this.point.y, this.point.z, 1.0F);
         }
      }
   }

   void body(int slot, float relX, float relY, float relZ, float stateHeight, float hurt, float appear, float hash, float amount) {
      int infoIndex = slot * 8;
      this.info[infoIndex] = relX;
      this.info[infoIndex + 1] = relY;
      this.info[infoIndex + 2] = relZ;
      this.info[infoIndex + 3] = Math.max(0.1F, stateHeight);
      this.info[infoIndex + 4] = hurt;
      this.info[infoIndex + 5] = appear;
      this.info[infoIndex + 6] = hash;
      this.info[infoIndex + 7] = amount;
   }
}
