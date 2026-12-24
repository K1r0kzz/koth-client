package dev.koth.visuals.render.esp;

import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

final class EspFrame {
   final Matrix4f viewProj = new Matrix4f();
   final Matrix4f inverse = new Matrix4f();
   final Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F);
   final Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F);
   final Vector3f forward = new Vector3f(0.0F, 0.0F, -1.0F);
   double camX;
   double camY;
   double camZ;
   float partialTick;
   int width = 1;
   int height = 1;
   float originX;
   float originY;
   float stub = 24.0F;
   float focal = 600.0F;
   float projectionY = 1.0F;
   float time;
   float dt;
   private final Vector4f clip = new Vector4f();
   final FrustumIntersection frustum = new FrustumIntersection();

   boolean inView(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, double distance) {
      float inViewDistance = 1.0F + (float)distance * 0.06F;
      return this.frustum
         .testAab(
            (float)(minX - this.camX) - inViewDistance,
            (float)(minY - this.camY) - inViewDistance,
            (float)(minZ - this.camZ) - inViewDistance,
            (float)(maxX - this.camX) + inViewDistance,
            (float)(maxY - this.camY) + inViewDistance,
            (float)(maxZ - this.camZ) + inViewDistance
         );
   }

   float way(float deltaTx, float deltaTy, float deltaTz, float[] hit) {
      this.viewProj.transform(this.clip.set(deltaTx, deltaTy, deltaTz, 1.0F));
      if (!(this.clip.w > 0.05F)) {
         float dot = this.forward.dot(deltaTx, deltaTy, deltaTz);
         float wayDot = this.right.dot(deltaTx, deltaTy, deltaTz);
         float otherDot = this.up.dot(deltaTx, deltaTy, deltaTz);
         float smoothstep = EspGeometry.smoothstep(0.75F, 1.0F, -dot / Math.max((float)Math.sqrt(dot * dot + wayDot * wayDot), 1.0E-4F));
         float nextDot = otherDot + (-Math.abs(dot) - otherDot) * smoothstep;
         hit[0] = -1.0F;
         return wayDot * wayDot + nextDot * nextDot > 1.0E-10F ? (float)Math.atan2(nextDot, wayDot) : (float) (-Math.PI / 2);
      } else {
         float width = (this.clip.x / this.clip.w * 0.5F + 0.5F) * this.width;
         float height = (this.clip.y / this.clip.w * 0.5F + 0.5F) * this.height;
         float deltaWidth = width - this.originX;
         float deltaHeight = height - this.originY;
         float length = (float)Math.sqrt(deltaWidth * deltaWidth + deltaHeight * deltaHeight);
         hit[0] = width >= 0.0F && width <= this.width && height >= 0.0F && height <= this.height ? length : -1.0F;
         return length > 1.0E-4F ? (float)Math.atan2(deltaHeight, deltaWidth) : (float) (Math.PI / 2);
      }
   }

   boolean project(float deltaCenterX, float deltaY, float deltaCenterZ, float[] projectedPos) {
      this.viewProj.transform(this.clip.set(deltaCenterX, deltaY, deltaCenterZ, 1.0F));
      if (this.clip.w < 0.05F) {
         return false;
      } else {
         projectedPos[0] = (this.clip.x / this.clip.w * 0.5F + 0.5F) * this.width;
         projectedPos[1] = (1.0F - (this.clip.y / this.clip.w * 0.5F + 0.5F)) * this.height;
         projectedPos[2] = this.clip.w;
         return true;
      }
   }
}
