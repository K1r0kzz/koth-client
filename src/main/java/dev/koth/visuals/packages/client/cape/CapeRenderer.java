package dev.koth.visuals.packages.client.cape;

import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.cosmetics.cape.CapeRuntime;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.util.math.RotationAxis;

public final class CapeRenderer {
   private static final int BANDS = 8;
   private static final float BAND = 2.0F;
   private static final float STEP = 0.004166667F;
   private static final float[] ANGLE = new float[8];
   private static final float[] SPEED = new float[8];
   private static long lastNanos;
   private static float breeze;
   private static boolean settled;
   private static final float[] CY = new float[9];
   private static final float[] CZ = new float[9];
   private static final float[] NY = new float[9];
   private static final float[] NZ = new float[9];

   private CapeRenderer() {
   }

   public static boolean active() {
      return ModuleManager.CAPE.flowing();
   }

   public static void submit(
      BipedEntityModel<PlayerEntityRenderState> playerEntityRenderStateBipedEntityModel, PlayerEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, int overlay
   ) {
      simulate(state);
      shape();
      playerEntityRenderStateBipedEntityModel.setAngles(state);
      matrices.push();
      playerEntityRenderStateBipedEntityModel.getRootPart().applyTransform(matrices);
      playerEntityRenderStateBipedEntityModel.body.applyTransform(matrices);
      matrices.translate(0.0F, 0.0F, 0.125F);
      float rad = (float)Math.toRadians(state.field_53538 / 2.0F);
      matrices.multiply(RotationAxis.POSITIVE_Z.rotation(rad));
      matrices.multiply(RotationAxis.POSITIVE_Y.rotation(-rad));
      orderedRenderCommandQueue.submitCustom(matrices, RenderLayers.entitySolid(CapeRuntime.CAPE), (entry, vertexConsumer) -> mesh(entry, vertexConsumer, light));
      orderedRenderCommandQueue.submitCustom(matrices, RenderLayers.eyes(CapeRuntime.GLOW), (entry, vertexConsumer) -> mesh(entry, vertexConsumer, light));
      matrices.pop();
   }

   private static void simulate(PlayerEntityRenderState state) {
      long now = System.nanoTime();
      float min = lastNanos == 0L ? 0.0F : (float)(now - lastNanos) / 1.0E9F;
      if (lastNanos == 0L || !(min < 5.0E-4F)) {
         lastNanos = now;
         float field = (float)Math.toRadians(6.0F + state.field_53537 / 2.0F + state.field_53536);
         if (settled && !(min > 0.5F)) {
            float field_ = Math.clamp((field - 0.15F) / 0.9F, 0.0F, 1.0F);
            min = Math.min(min, 0.1F);

            for (float simulateMin = min; simulateMin > 1.0E-5F; simulateMin -= 0.004166667F) {
               float otherMin = Math.min(0.004166667F, simulateMin);
               breeze += otherMin;

               for (int i = 0; i < 8; i++) {
                  float depth = i / 7.0F;
                  float simulateField = i == 0 ? field : ANGLE[i - 1];
                  float totalSin = field * (0.96F + 0.28F * depth * field_) * 0.45F + simulateField * 0.55F;
                  float otherField = (0.012F + 0.07F * field_) * (float)Math.sin(breeze * (4.2F + 5.0F * field_) - i * 0.85F) * depth;
                  float sin = 0.018F * (float)Math.sin(breeze * 1.3F + i * 0.4F) * (1.0F - field_) * depth;
                  totalSin += otherField + sin;
                  float stiffness = 22.0F - 12.0F * depth;
                  float force = stiffness * stiffness * (totalSin - ANGLE[i]) - 1.44F * stiffness * SPEED[i];
                  SPEED[i] = SPEED[i] + force * otherMin;
                  ANGLE[i] = ANGLE[i] + SPEED[i] * otherMin;
                  if (i > 0) {
                     ANGLE[i] = Math.max(ANGLE[i], ANGLE[i - 1] - 0.3F);
                  }

                  ANGLE[i] = Math.clamp(ANGLE[i], -0.15F, 1.5F);
               }
            }
         } else {
            for (int j = 0; j < 8; j++) {
               ANGLE[j] = field;
               SPEED[j] = 0.0F;
            }

            settled = true;
         }
      }
   }

   private static void shape() {
      CY[0] = 0.0F;
      CZ[0] = 0.0F;

      for (int i = 0; i < 8; i++) {
         CY[i + 1] = CY[i] + 2.0F * (float)Math.cos(ANGLE[i]);
         CZ[i + 1] = CZ[i] + 2.0F * (float)Math.sin(ANGLE[i]);
      }

      for (int j = 0; j <= 8; j++) {
         float angle = j == 0 ? ANGLE[0] : (j == 8 ? ANGLE[7] : (ANGLE[j - 1] + ANGLE[j]) / 2.0F);
         NY[j] = -((float)Math.sin(angle));
         NZ[j] = (float)Math.cos(angle);
      }
   }

   private static void mesh(Entry entry, VertexConsumer vertexConsumer, int light) {
      for (int i = 0; i < 8; i++) {
         int next = i + 1;
         float uTop = 1.0F + i * 2.0F;
         float uBottom = 1.0F + next * 2.0F;
         band(entry, vertexConsumer, light, i, next, 1.0F, -5.0F, 11.0F, 5.0F, 1.0F, uTop, 1.0F);
         band(entry, vertexConsumer, light, i, next, 0.0F, 5.0F, 22.0F, -5.0F, 12.0F, uTop, -1.0F);
         edge(entry, vertexConsumer, light, i, next, 5.0F, 1.0F, 1.0F, 0.0F, 0.0F, uTop, uBottom, 1.0F);
         edge(entry, vertexConsumer, light, i, next, -5.0F, 0.0F, 12.0F, 1.0F, 11.0F, uTop, uBottom, -1.0F);
      }

      cap(entry, vertexConsumer, light, 0, 11.0F, 1.0F, 1.0F, 0.0F, -1.0F);
      cap(entry, vertexConsumer, light, 8, 21.0F, 11.0F, 1.0F, 0.0F, 1.0F);
   }

   private static void band(
      Entry matrix, VertexConsumer vertexConsumer, int light, int i, int nextRow, float x, float startU, float endU, float thickness, float normalX, float vTop, float side
   ) {
      float vBottom = vTop + 2.0F;
      vertex(matrix, vertexConsumer, light, startU, i, x, endU, vTop, 0.0F, NY[i] * side, NZ[i] * side);
      vertex(matrix, vertexConsumer, light, thickness, i, x, normalX, vTop, 0.0F, NY[i] * side, NZ[i] * side);
      vertex(matrix, vertexConsumer, light, thickness, nextRow, x, normalX, vBottom, 0.0F, NY[nextRow] * side, NZ[nextRow] * side);
      vertex(matrix, vertexConsumer, light, startU, nextRow, x, endU, vBottom, 0.0F, NY[nextRow] * side, NZ[nextRow] * side);
   }

   private static void edge(
      Entry matrix,
      VertexConsumer vertexConsumer,
      int light,
      int i,
      int row,
      float startU,
      float endU,
      float vTop,
      float side,
      float normalZ,
      float depth,
      float offset,
      float x
   ) {
      vertex(matrix, vertexConsumer, light, startU, i, endU, vTop, depth, x, 0.0F, 0.0F);
      vertex(matrix, vertexConsumer, light, startU, i, side, normalZ, depth, x, 0.0F, 0.0F);
      vertex(matrix, vertexConsumer, light, startU, row, side, normalZ, offset, x, 0.0F, 0.0F);
      vertex(matrix, vertexConsumer, light, startU, row, endU, vTop, offset, x, 0.0F, 0.0F);
   }

   private static void cap(Entry matrix, VertexConsumer vertexConsumer, int light, int row, float startU, float endU, float vTop, float side, float normalZ) {
      int clampedRow = Math.min(row, 7);
      float cos = (float)Math.cos(ANGLE[clampedRow]) * normalZ;
      float sin = (float)Math.sin(ANGLE[clampedRow]) * normalZ;
      if (normalZ < 0.0F) {
         vertex(matrix, vertexConsumer, light, -5.0F, row, 0.0F, startU, side, 0.0F, cos, sin);
         vertex(matrix, vertexConsumer, light, 5.0F, row, 0.0F, endU, side, 0.0F, cos, sin);
         vertex(matrix, vertexConsumer, light, 5.0F, row, 1.0F, endU, vTop, 0.0F, cos, sin);
         vertex(matrix, vertexConsumer, light, -5.0F, row, 1.0F, startU, vTop, 0.0F, cos, sin);
      } else {
         vertex(matrix, vertexConsumer, light, -5.0F, row, 1.0F, startU, vTop, 0.0F, cos, sin);
         vertex(matrix, vertexConsumer, light, 5.0F, row, 1.0F, endU, vTop, 0.0F, cos, sin);
         vertex(matrix, vertexConsumer, light, 5.0F, row, 0.0F, endU, side, 0.0F, cos, sin);
         vertex(matrix, vertexConsumer, light, -5.0F, row, 0.0F, startU, side, 0.0F, cos, sin);
      }
   }

   private static void vertex(
      Entry matrix, VertexConsumer vertexConsumer, int light, float xValue, int i, float depth, float u, float v, float x, float cos, float sin
   ) {
      float pointY = CY[i] + depth * NY[i];
      float pointZ = CZ[i] + depth * NZ[i];
      vertexConsumer.vertex(matrix, xValue / 16.0F, pointY / 16.0F, pointZ / 16.0F)
         .color(-1)
         .texture(u / 64.0F, v / 32.0F)
         .overlay(OverlayTexture.DEFAULT_UV)
         .light(light)
         .normal(matrix, x, cos, sin);
   }
}
