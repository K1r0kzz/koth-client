package dev.koth.visuals.module.impl.cosmetics.halo;

import dev.koth.visuals.module.impl.christmas.christmas.HatRenderer;
import java.util.Locale;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class HeadPose {
   float cx;
   float cy;
   float cz;
   final float[] corners = new float[24];
   float upX;
   float upY = 1.0F;
   float upZ;
   float forwardX;
   float forwardY;
   float forwardZ = 1.0F;
   float bodyUpX;
   float bodyUpY = 1.0F;
   float bodyUpZ;
   float px = 0.0625F;
   float halfWidth = 4.5F;
   boolean upsideDown;
   boolean gliding;
   boolean swimming;
   boolean hurt;
   boolean dying;
   boolean pictured;
   private final float[] bounds = new float[7];
   private final Matrix4f head = new Matrix4f();
   private final Vector3f v = new Vector3f();

   void measure(MatrixStack matrices, PlayerEntityModel contextModel, PlayerEntityRenderState state) {
      Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
      positionMatrix.transformDirection(this.v.set(0.0F, -1.0F, 0.0F)).normalize();
      this.bodyUpX = this.v.x;
      this.bodyUpY = this.v.y;
      this.bodyUpZ = this.v.z;
      matrices.push();
      contextModel.getRootPart().applyTransform(matrices);
      contextModel.head.applyTransform(matrices);
      this.head.set(matrices.peek().getPositionMatrix());
      matrices.pop();
      HeadBounds.bounds(contextModel, state, this.bounds);
      HatRenderer.raise(state, this.bounds);
      this.from(this.head, this.bounds, 0.0625F);
      this.upsideDown = state.flipUpsideDown;
      this.gliding = state.isGliding;
      this.swimming = state.leaningPitch > 0.5F;
      this.hurt = state.hurt;
      this.dying = state.deathTime > 0.0F;
      this.pictured = false;
   }

   void picture(Matrix4f headMatrix, float[] bounds) {
      this.bodyUpX = 0.0F;
      this.bodyUpY = 1.0F;
      this.bodyUpZ = 0.0F;
      this.from(headMatrix, bounds, 1.0F);
      this.upsideDown = this.gliding = this.swimming = this.hurt = this.dying = this.pictured = false;
   }

   private void from(Matrix4f head, float[] bounds, float scale) {
      head.transformPosition(this.v.set(0.0F, -4.0F * scale, 0.0F));
      this.cx = this.v.x;
      this.cy = this.v.y;
      this.cz = this.v.z;

      for (int i = 0; i < 8; i++) {
         head.transformPosition(this.v.set(bounds[(i & 1) == 0 ? 0 : 3] * scale, bounds[(i & 2) == 0 ? 1 : 4] * scale, bounds[(i & 4) == 0 ? 2 : 5] * scale));
         this.corners[i * 3] = this.v.x;
         this.corners[i * 3 + 1] = this.v.y;
         this.corners[i * 3 + 2] = this.v.z;
      }

      head.transformDirection(this.v.set(0.0F, -1.0F, 0.0F)).normalize();
      this.upX = this.v.x;
      this.upY = this.v.y;
      this.upZ = this.v.z;
      head.transformDirection(this.v.set(0.0F, 0.0F, -1.0F)).normalize();
      this.forwardX = this.v.x;
      this.forwardY = this.v.y;
      this.forwardZ = this.v.z;
      float transformDirectionLength = head.transformDirection(this.v.set(scale, 0.0F, 0.0F)).length();
      float fromTransformDirectionLength = head.transformDirection(this.v.set(0.0F, 0.0F, scale)).length();
      this.px = (transformDirectionLength + fromTransformDirectionLength) * 0.5F;
      this.halfWidth = bounds[6];
   }

   String describe() {
      float[] bounds = this.bounds;
      return String.format(
         Locale.ROOT,
         "sources %s, box x %.1f..%.1f y %.1f..%.1f z %.1f..%.1f, half width %.1f",
         Integer.toBinaryString(HeadBounds.sources),
         bounds[0],
         bounds[3],
         bounds[1],
         bounds[4],
         bounds[2],
         bounds[5],
         bounds[6]
      );
   }

   float reach(float axisX, float axisY, float axisZ) {
      float max = 0.0F;

      for (int i = 0; i < 8; i++) {
         float cx = (this.corners[i * 3] - this.cx) * axisX + (this.corners[i * 3 + 1] - this.cy) * axisY + (this.corners[i * 3 + 2] - this.cz) * axisZ;
         max = Math.max(max, cx);
      }

      return max;
   }
}
