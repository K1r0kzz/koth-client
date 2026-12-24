package dev.koth.visuals.module.impl.cosmetics.knives;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.TrailShape;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;

final class ButterflyRenderer {
   static final List<ButterflyRenderer.Skin> CAMOS = List.of(
      new ButterflyRenderer.Skin("Galaxy", "galaxy", -13751750, 0.75F, new int[]{-15003080, -4952848, -727297}),
      new ButterflyRenderer.Skin("Lilac Pearl", "lilac_pearl", -4279591, 0.9F, new int[]{-4944913, -2324, -1451777}),
      new ButterflyRenderer.Skin("Fade", "fade", -13949134, 0.8F, new int[]{-8774688, -34104, -474806}),
      new ButterflyRenderer.Skin("Damascus", "damascus", -12894906, 0.9F, new int[]{-13355458, -4736058, -1775634}),
      new ButterflyRenderer.Skin("Ruby", "ruby", -14543333, 0.8F, new int[]{-12974832, -1826753, -30050}),
      new ButterflyRenderer.Skin("Arctic", "arctic", -3551012, 1.0F, new int[]{-2300690, -1, -9732198}),
      new ButterflyRenderer.Skin("Gold", "gold", -15264740, 0.85F, new int[]{-5080542, -9078, -15264740}),
      new ButterflyRenderer.Skin("Obsidian", "obsidian", -15462119, 0.85F, new int[]{-15791082, -14016192, -8765482})
   );
   private static final Identifier WHITE = KothBase.id("textures/knife/white.png");
   private static final Vector3f SHEEN = new Vector3f(-0.29F, 0.52F, 0.8F).normalize();
   private static final int[] FORWARD = new int[]{0, 1, 2, 3};
   private static final int[] MIRRORED = new int[]{2, 1, 0, 3};
   @Nullable
   private static volatile ButterflyModel model;
   private static volatile boolean failed;
   private static int[][][][] quads;
   private static int[][][][] used;
   private static float[] xyz = new float[0];
   private static float[] normals = new float[0];
   private static int[] colours = new int[0];
   static long spent;
   static long draws;
   static long since = System.nanoTime();

   private ButterflyRenderer() {
   }

   static ButterflyRenderer.Skin camo(String camo) {
      for (ButterflyRenderer.Skin skin : CAMOS) {
         if (skin.name.equals(camo)) {
            return skin;
         }
      }

      return CAMOS.getFirst();
   }

   @Nullable
   static ButterflyModel model() {
      ButterflyModel cached = model;
      if (cached == null && !failed) {
         synchronized (ButterflyRenderer.class) {
            if (model == null && !failed) {
               try (InputStream resourceAsStream = ButterflyRenderer.class.getResourceAsStream("/assets/kothgfx/knives/butterfly/model.bin")) {
                  if (resourceAsStream == null) {
                     throw new FileNotFoundException("assets/kothgfx/knives/butterfly/model.bin");
                  }

                  ButterflyModel loaded = ButterflyModel.read(resourceAsStream);
                  int[][][][] quadData = new int[loaded.parts.length][3][2][];
                  int[][][][] usedData = new int[loaded.parts.length][3][2][];
                  int maxVertex = 0;

                  for (int i = 0; i < loaded.parts.length; i++) {
                     ButterflyModel.ModelPart part = loaded.parts[i];
                     maxVertex = Math.max(maxVertex, part.vertices());

                     for (int j = 0; j < 3; j++) {
                        for (int k = 0; k < 2; k++) {
                           int mask = k == 0 ? 0 : 1;
                           int[] triangleIndices = triangles(part.triangles(j), part.mat, (byte)mask);
                           quadData[i][j][k] = pair(triangleIndices);
                           usedData[i][j][k] = used(triangleIndices, part.vertices());
                        }
                     }
                  }

                  xyz = new float[maxVertex * 3];
                  normals = new float[maxVertex * 3];
                  colours = new int[maxVertex];
                  quads = quadData;
                  used = usedData;
                  model = loaded;
               } catch (Throwable error) {
                  failed = true;
                  KothBase.LOGGER.error("KOTH could not read the butterfly knife", error);
               }
            }

            return model;
         }
      } else {
         return cached;
      }
   }

   static void draw(
      ButterflyModel model,
      int camoIndex,
      float hingeAngle,
      float foldAngle,
      ButterflyRenderer.Skin skin,
      MatrixStack matrices,
      OrderedRenderCommandQueue queue,
      int light,
      int overlay,
      boolean glintEnabled,
      @Nullable Quaternionfc rotation,
      boolean display,
      boolean firstPerson
   ) {
      Vector3f sheen = rotation == null ? SHEEN : rotation.transform(new Vector3f(SHEEN));
      Matrix4f matrix = new Matrix4f();

      for (int partIndex = 0; partIndex < 3; partIndex++) {
         matrices.push();
         if (partIndex == 1) {
            matrices.multiplyPositionMatrix(model.hinge(partIndex, hingeAngle, matrix));
         } else if (partIndex == 2) {
            matrices.multiplyPositionMatrix(model.hinge(partIndex, foldAngle, matrix));
         }

         ButterflyModel.ModelPart part = model.parts[partIndex];
         int[][] quadPairs = quads[partIndex][camoIndex];
         int[][] usedIndices = used[partIndex][camoIndex];
         queue.submitCustom(
            matrices,
            RenderLayers.entityCutoutNoCull(WHITE),
            new ButterflyRenderer.PartMesh(part, quadPairs[0], usedIndices[0], skin.steel, skin.shine, light, overlay, sheen, display, firstPerson)
         );
         queue.submitCustom(
            matrices,
            RenderLayers.entityCutoutNoCull(skin.texture()),
            new ButterflyRenderer.PartMesh(part, quadPairs[1], usedIndices[1], -1, 0.35F, light, overlay, sheen, display, firstPerson)
         );
         if (glintEnabled) {
            queue.submitCustom(matrices, RenderLayers.entityGlint(), (matricesEntry, vertices) -> {
               glint(part, quadPairs[0], usedIndices[0], matricesEntry, vertices, light, firstPerson);
               glint(part, quadPairs[1], usedIndices[1], matricesEntry, vertices, light, firstPerson);
            });
         }

         matrices.pop();
      }
   }

   static String timing() {
      long now = System.nanoTime();
      double seconds = Math.max(1.0E-9, (now - since) / 1.0E9);
      String text = String.format(
         Locale.ROOT,
         "%d shape draws in %.1f s: %.3f ms of every second, %.1f us a draw",
         draws,
         seconds,
         spent / 1000000.0 / seconds,
         draws == 0L ? 0.0 : spent / 1000.0 / draws
      );
      spent = 0L;
      draws = 0L;
      since = now;
      return text;
   }

   private static void place(ButterflyModel.ModelPart part, int[] indices, Entry matricesEntry) {
      Matrix4f positionMatrix = matricesEntry.getPositionMatrix();
      Vector3f vector3f = new Vector3f();
      float[] positions = xyz;
      float[] normalValues = normals;

      for (int vertexIndex : indices) {
         int offset = vertexIndex * 3;
         positionMatrix.transformPosition(part.pos[offset], part.pos[offset + 1], part.pos[offset + 2], vector3f);
         positions[offset] = vector3f.x;
         positions[offset + 1] = vector3f.y;
         positions[offset + 2] = vector3f.z;
         matricesEntry.transformNormal(part.nor[offset], part.nor[offset + 1], part.nor[offset + 2], vector3f);
         normalValues[offset] = vector3f.x;
         normalValues[offset + 1] = vector3f.y;
         normalValues[offset + 2] = vector3f.z;
      }
   }

   private static int[] triangles(int[] indices, byte[] masks, byte mask) {
      int count = 0;

      for (int i = 0; i < indices.length; i += 3) {
         count += masks[indices[i]] == mask ? 1 : 0;
      }

      int[] result = new int[count * 3];
      int out = 0;

      for (int j = 0; j < indices.length; j += 3) {
         if (masks[indices[j]] == mask) {
            result[out++] = indices[j];
            result[out++] = indices[j + 1];
            result[out++] = indices[j + 2];
         }
      }

      return result;
   }

   static int[] pair(int[] indices) {
      int triangleCount = indices.length / 3;
      HashMap<Long, Integer> map = new HashMap<>(triangleCount * 4);

      for (int i = 0; i < triangleCount; i++) {
         for (int j = 0; j < 3; j++) {
            map.putIfAbsent(edge(indices[i * 3 + j], indices[i * 3 + (j + 1) % 3]), i);
         }
      }

      boolean[] visited = new boolean[triangleCount];
      int[] result = new int[triangleCount * 4];
      int out = 0;

      for (int k = 0; k < triangleCount; k++) {
         if (!visited[k]) {
            visited[k] = true;
            int partner = -1;
            int edgeA = 0;
            int edgeB = 0;
            int thirdVertex = 0;
            int partnerVertex = 0;

            for (int index = 0; index < 3 && partner < 0; index++) {
               int vertexA = indices[k * 3 + index];
               int vertexB = indices[k * 3 + (index + 1) % 3];
               Integer visitedIndex = map.get(edge(vertexB, vertexA));
               if (visitedIndex != null && !visited[visitedIndex]) {
                  for (int step = 0; step < 3; step++) {
                     int otherVertex = indices[visitedIndex * 3 + step];
                     if (otherVertex != vertexA && otherVertex != vertexB) {
                        partner = visitedIndex;
                        edgeA = vertexA;
                        edgeB = vertexB;
                        thirdVertex = indices[k * 3 + (index + 2) % 3];
                        partnerVertex = otherVertex;
                        break;
                     }
                  }
               }
            }

            if (partner < 0) {
               result[out++] = indices[k * 3];
               result[out++] = indices[k * 3 + 1];
               result[out++] = indices[k * 3 + 2];
               result[out++] = indices[k * 3 + 2];
            } else {
               visited[partner] = true;
               result[out++] = edgeB;
               result[out++] = thirdVertex;
               result[out++] = edgeA;
               result[out++] = partnerVertex;
            }
         }
      }

      return Arrays.copyOf(result, out);
   }

   private static long edge(int a, int indice) {
      return (long)a << 32 | indice & 4294967295L;
   }

   private static int[] used(int[] indices, int vertexCount) {
      boolean[] seen = new boolean[vertexCount];
      int count = 0;

      for (int vertex : indices) {
         if (!seen[vertex]) {
            seen[vertex] = true;
            count++;
         }
      }

      int[] result = new int[count];
      int out = 0;

      for (int i = 0; i < vertexCount; i++) {
         if (seen[i]) {
            result[out++] = i;
         }
      }

      return result;
   }

   private static void glint(ButterflyModel.ModelPart part, int[] quadIndices, int[] usedIndices, Entry matricesEntry, VertexConsumer vertices, int light, boolean firstPerson) {
      place(part, usedIndices, matricesEntry);
      float[] positions = xyz;
      float[] normalValues = normals;
      int[] order = firstPerson && matricesEntry.getPositionMatrix().determinant3x3() < 0.0F ? MIRRORED : FORWARD;

      for (int i = 0; i < quadIndices.length; i += 4) {
         for (int corner : order) {
            int vertex = quadIndices[i + corner];
            float x = part.pos[vertex * 3];
            float y = part.pos[vertex * 3 + 1];
            float z = part.pos[vertex * 3 + 2];
            vertices.vertex(
               positions[vertex * 3],
               positions[vertex * 3 + 1],
               positions[vertex * 3 + 2],
               -1,
               (x + z * 0.5F) * 4.0F,
               y * 4.0F,
               OverlayTexture.DEFAULT_UV,
               light,
               normalValues[vertex * 3],
               normalValues[vertex * 3 + 1],
               normalValues[vertex * 3 + 2]
            );
         }
      }
   }

   record Skin(String name, String file, int steel, float shine, int[] swatch) {
      Identifier texture() {
         return KothBase.id("textures/knives/butterfly/" + this.file + ".png");
      }
   }

   private record PartMesh(
      ButterflyModel.ModelPart part, int[] quads, int[] used, int colour, float shine, int light, int overlay, Vector3f sheen, boolean display, boolean firstPerson
   ) implements TrailShape {
      public void render(Entry matricesEntry, VertexConsumer vertexConsumer) {
         long start = System.nanoTime();
         ButterflyModel.ModelPart part = this.part;
         ButterflyRenderer.place(part, this.used, matricesEntry);
         float[] positions = ButterflyRenderer.xyz;
         float[] normalValues = ButterflyRenderer.normals;
         int[] colours = ButterflyRenderer.colours;
         int red = this.colour >> 16 & 0xFF;
         int green = this.colour >> 8 & 0xFF;
         int blue = this.colour & 0xFF;
         boolean solid = this.colour == -1;
         float sheenX = this.sheen.x;
         float sheenY = this.sheen.y;
         float sheenZ = this.sheen.z;
         boolean display = this.display;

         for (int vertex : this.used) {
            float facing = Math.abs(normalValues[vertex * 3] * sheenX + normalValues[vertex * 3 + 1] * sheenY + normalValues[vertex * 3 + 2] * sheenZ);
            if (solid) {
               int shade = display ? 255 : (int)(255.0F * (0.82F + 0.18F * facing));
               colours[vertex] = 0xFF000000 | shade << 16 | shade << 8 | shade;
            } else if (display) {
               float renderFacing = facing * facing;
               float otherFacing = renderFacing * renderFacing;
               float nextFacing = otherFacing * otherFacing;
               float highlight = nextFacing * otherFacing * this.shine;
               float tint = 1.0F + 0.35F * renderFacing;
               int litRed = Math.min(255, (int)(red * tint + 30.0F + highlight * 190.0F));
               int litGreen = Math.min(255, (int)(green * tint + 27.0F + highlight * 196.0F));
               int litBlue = Math.min(255, (int)(blue * tint + 40.0F + highlight * 215.0F));
               colours[vertex] = 0xFF000000 | litRed << 16 | litGreen << 8 | litBlue;
            } else {
               float renderFacing = facing * facing;
               float otherFacing = renderFacing * renderFacing;
               float nextFacing = otherFacing * otherFacing;
               float localFacing = nextFacing * nextFacing;
               float highlight = localFacing * nextFacing * otherFacing * this.shine;
               float tint = 0.85F + 0.3F * renderFacing;
               int litRed = Math.min(255, (int)(red * tint + highlight * 220.0F));
               int litGreen = Math.min(255, (int)(green * tint + highlight * 228.0F));
               int litBlue = Math.min(255, (int)(blue * tint + highlight * 245.0F));
               colours[vertex] = 0xFF000000 | litRed << 16 | litGreen << 8 | litBlue;
            }
         }

         int[] order = this.firstPerson && matricesEntry.getPositionMatrix().determinant3x3() < 0.0F ? ButterflyRenderer.MIRRORED : ButterflyRenderer.FORWARD;
         int[] quadIndices = this.quads;
         float[] uvs = part.uv;

         for (int i = 0; i < quadIndices.length; i += 4) {
            for (int corner : order) {
               int quadVertex = quadIndices[i + corner];
               vertexConsumer.vertex(
                  positions[quadVertex * 3],
                  positions[quadVertex * 3 + 1],
                  positions[quadVertex * 3 + 2],
                  colours[quadVertex],
                  uvs[quadVertex * 2],
                  uvs[quadVertex * 2 + 1],
                  this.overlay,
                  this.light,
                  normalValues[quadVertex * 3],
                  normalValues[quadVertex * 3 + 1],
                  normalValues[quadVertex * 3 + 2]
               );
            }
         }

         ButterflyRenderer.spent = ButterflyRenderer.spent + (System.nanoTime() - start);
         ButterflyRenderer.draws++;
      }
   }
}
