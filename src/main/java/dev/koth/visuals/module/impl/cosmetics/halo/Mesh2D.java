package dev.koth.visuals.module.impl.cosmetics.halo;

import dev.koth.visuals.KothBase;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;

final class Mesh2D {
   private static final RenderLayer LIGHT = RenderLayers.eyes(KothBase.id("textures/halo/glow.png"));
   private static final MatrixStack HERE = new MatrixStack();
   private static final float[] NX = new float[256];
   private static final float[] NY = new float[256];

   private Mesh2D() {
   }

   static void submit(StrokeMesh strokeMesh, OrderedRenderCommandQueue queue, float place) {
      if (strokeMesh.strokes != 0 && !(place <= 0.003F)) {
         queue.submitCustom(HERE, LIGHT, (entry, vertexConsumer) -> {
            for (int i = 0; i < 2; i++) {
               for (int j = 0; j < strokeMesh.strokes; j++) {
                  if (strokeMesh.kind[j] == 1) {
                     dot(strokeMesh, strokeMesh.first[j], i == 1, place, vertexConsumer);
                  } else {
                     line(strokeMesh, j, i == 1, place, vertexConsumer);
                  }
               }
            }
         });
      }
   }

   private static void line(StrokeMesh strokeMesh, int firstIndex, boolean sameI, float place, VertexConsumer vertexConsumer) {
      int strokeMeshXIndex = strokeMesh.first[firstIndex];
      int pointCount = strokeMesh.count[firstIndex];
      boolean closed = strokeMesh.closed[firstIndex];

      for (int i = 0; i < pointCount; i++) {
         int strokeMeshYIndex = i > 0 ? i - 1 : (closed ? pointCount - 1 : 0);
         int lineStrokeMeshXIndex = i < pointCount - 1 ? i + 1 : (closed ? 0 : pointCount - 1);
         float tangentX = strokeMesh.x[strokeMeshXIndex + lineStrokeMeshXIndex] - strokeMesh.x[strokeMeshXIndex + strokeMeshYIndex];
         float tangentY = strokeMesh.y[strokeMeshXIndex + lineStrokeMeshXIndex] - strokeMesh.y[strokeMeshXIndex + strokeMeshYIndex];
         float length = (float)Math.sqrt(tangentX * tangentX + tangentY * tangentY);
         NX[i] = length > 1.0E-6F ? -tangentY / length : 0.0F;
         NY[i] = length > 1.0E-6F ? tangentX / length : 1.0F;
      }

      int segments = closed ? pointCount : pointCount - 1;

      for (int j = 0; j < segments; j++) {
         int next = (j + 1) % pointCount;
         quad(strokeMesh, strokeMeshXIndex + j, strokeMeshXIndex + next, NX[j], NY[j], NX[next], NY[next], sameI, place, vertexConsumer);
      }
   }

   private static void quad(StrokeMesh strokeMesh, int strokeMeshXIndex, int strokeMeshYIndex, float startNormalX, float startNormalY, float endNormalX, float endNormalY, boolean sameI, float place, VertexConsumer vertexConsumer) {
      float half = half(strokeMesh, strokeMeshXIndex, sameI);
      float quadHalf = half(strokeMesh, strokeMeshYIndex, sameI);
      int color = colour(strokeMesh, strokeMeshXIndex, sameI, place);
      int colour = colour(strokeMesh, strokeMeshYIndex, sameI, place);
      float x = strokeMesh.x[strokeMeshXIndex] - startNormalX * half;
      float y = strokeMesh.y[strokeMeshXIndex] - startNormalY * half;
      float otherHalf = strokeMesh.x[strokeMeshXIndex] + startNormalX * half;
      float nextHalf = strokeMesh.y[strokeMeshXIndex] + startNormalY * half;
      float localHalf = strokeMesh.x[strokeMeshYIndex] - endNormalX * quadHalf;
      float secondHalf = strokeMesh.y[strokeMeshYIndex] - endNormalY * quadHalf;
      float thirdHalf = strokeMesh.x[strokeMeshYIndex] + endNormalX * quadHalf;
      float fourthHalf = strokeMesh.y[strokeMeshYIndex] + endNormalY * quadHalf;
      vertex(vertexConsumer, x, y, strokeMesh.z[strokeMeshXIndex], color, 0.0F, 0.5F);
      vertex(vertexConsumer, otherHalf, nextHalf, strokeMesh.z[strokeMeshXIndex], color, 1.0F, 0.5F);
      vertex(vertexConsumer, thirdHalf, fourthHalf, strokeMesh.z[strokeMeshYIndex], colour, 1.0F, 0.5F);
      vertex(vertexConsumer, localHalf, secondHalf, strokeMesh.z[strokeMeshYIndex], colour, 0.0F, 0.5F);
      vertex(vertexConsumer, localHalf, secondHalf, strokeMesh.z[strokeMeshYIndex], colour, 0.0F, 0.5F);
      vertex(vertexConsumer, thirdHalf, fourthHalf, strokeMesh.z[strokeMeshYIndex], colour, 1.0F, 0.5F);
      vertex(vertexConsumer, otherHalf, nextHalf, strokeMesh.z[strokeMeshXIndex], color, 1.0F, 0.5F);
      vertex(vertexConsumer, x, y, strokeMesh.z[strokeMeshXIndex], color, 0.0F, 0.5F);
   }

   private static void dot(StrokeMesh strokeMesh, int strokeMeshXIndex, boolean sameI, float place, VertexConsumer vertexConsumer) {
      float half = half(strokeMesh, strokeMeshXIndex, sameI) * (sameI ? 1.0F : 0.8F);
      int color = colour(strokeMesh, strokeMeshXIndex, sameI, place);
      float centerX = strokeMesh.x[strokeMeshXIndex];
      float centerY = strokeMesh.y[strokeMeshXIndex];
      float z = strokeMesh.z[strokeMeshXIndex];
      vertex(vertexConsumer, centerX - half, centerY - half, z, color, 0.0F, 0.0F);
      vertex(vertexConsumer, centerX + half, centerY - half, z, color, 1.0F, 0.0F);
      vertex(vertexConsumer, centerX + half, centerY + half, z, color, 1.0F, 1.0F);
      vertex(vertexConsumer, centerX - half, centerY + half, z, color, 0.0F, 1.0F);
      vertex(vertexConsumer, centerX - half, centerY + half, z, color, 0.0F, 1.0F);
      vertex(vertexConsumer, centerX + half, centerY + half, z, color, 1.0F, 1.0F);
      vertex(vertexConsumer, centerX + half, centerY - half, z, color, 1.0F, 0.0F);
      vertex(vertexConsumer, centerX - half, centerY - half, z, color, 0.0F, 0.0F);
   }

   private static float half(StrokeMesh strokeMesh, int strokeMeshWidthIndex, boolean sameI) {
      return sameI ? strokeMesh.width[strokeMeshWidthIndex] * 2.6F : strokeMesh.width[strokeMeshWidthIndex] + strokeMesh.reach[strokeMeshWidthIndex] * 0.9F;
   }

   private static int colour(StrokeMesh strokeMesh, int coreColourIndex, boolean sameI, float place) {
      if (sameI) {
         int color = HaloShape.Colour.lerp(strokeMesh.coreColour[coreColourIndex], -1, 0.55F * strokeMesh.white[coreColourIndex]);
         return alpha(color, Math.min(1.0F, strokeMesh.core[coreColourIndex]) * place);
      } else {
         return alpha(strokeMesh.glowColour[coreColourIndex], Math.min(1.0F, strokeMesh.glow[coreColourIndex] * 1.1F) * place);
      }
   }

   private static int alpha(int color, float alpha) {
      return Math.round(Math.clamp(alpha, 0.0F, 1.0F) * 255.0F) << 24 | color & 16777215;
   }

   private static void vertex(VertexConsumer vertexConsumer, float x, float y, float z, int color, float u, float v) {
      vertexConsumer.vertex(x, y, z, color, u, v, OverlayTexture.DEFAULT_UV, 15728880, 0.0F, 0.0F, 1.0F);
   }
}
