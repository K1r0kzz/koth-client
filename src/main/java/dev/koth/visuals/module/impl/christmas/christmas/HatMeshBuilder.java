package dev.koth.visuals.module.impl.christmas.christmas;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack.Entry;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class HatMeshBuilder {
   private static final int WHITE = -1;
   private static final int SANTA_RED = -2939345;
   private static final int ELF_GREEN = -13657531;
   private static final int ELF_RED = -2604225;
   private static final int GOLD = -736189;
   private static final int ICE = -1640705;
   private static final int FROST_FELT = -1806;
   private static final int ANTLER = -3695509;
   private static final int BAND = -6411467;
   private static final int NOSE = -1890771;
   private static final int NOSE_GLOW = -4709604;
   private static final int STRIPE = -724502;
   private static final float[] SANTA_LENGTHS = new float[]{1.9F, 1.85F, 1.75F, 1.65F, 1.55F, 1.45F};
   private static final float[] SANTA_WIDTHS = new float[]{4.0F, 3.45F, 2.85F, 2.25F, 1.7F, 1.2F};
   private static final float[] SANTA_SHARE = new float[]{0.02F, 0.07F, 0.13F, 0.2F, 0.26F, 0.32F};
   private static final float[] ELF_LENGTHS = new float[]{2.0F, 2.0F, 1.95F, 1.9F, 1.8F, 1.7F, 1.6F};
   private static final float[] ELF_WIDTHS = new float[]{3.9F, 3.3F, 2.7F, 2.15F, 1.6F, 1.1F, 0.7F};
   private static final float[] ELF_SHARE = new float[]{0.02F, 0.06F, 0.1F, 0.15F, 0.2F, 0.22F, 0.25F};
   private static final Matrix4f BASE = new Matrix4f();
   private static final Matrix4f T = new Matrix4f();
   private static final Matrix4f A = new Matrix4f();
   private static final Vector3f P = new Vector3f();
   private static final Vector3f N = new Vector3f();
   private static final float[][] CORNER = new float[4][3];

   private HatMeshBuilder() {
   }

   static void build(HatMeshBuilder.Mesh mesh, HatDesign design, float[] bounds, HatRig hatRig, int tint) {
      float centerX = (bounds[0] + bounds[3]) / 2.0F;
      float centerZ = (bounds[2] + bounds[5]) / 2.0F;
      float halfWidth = (bounds[3] - bounds[0]) / 2.0F;
      float halfDepth = (bounds[5] - bounds[2]) / 2.0F;
      float scale = Math.max(0.8F, Math.min(1.45F, Math.min(halfWidth, halfDepth) / 4.5F));
      float scaledWidth = halfWidth / scale;
      float scaledDepth = halfDepth / scale;
      BASE.identity().translate(centerX, bounds[1], centerZ).scale(scale);
      int colour = 0xFF000000 | tint & 16777215;
      switch (design) {
         case SANTA:
            brim(mesh, scaledWidth, scaledDepth, -1, scale);
            cone(mesh, hatRig, SANTA_LENGTHS, SANTA_WIDTHS, SANTA_SHARE, -2939345, scale);
            tip(mesh, 1.35F, -1, 0, scale);
            break;
         case FROST:
            brim(mesh, scaledWidth, scaledDepth, colour, scale);
            cone(mesh, hatRig, SANTA_LENGTHS, SANTA_WIDTHS, SANTA_SHARE, -1806, scale);
            tip(mesh, 1.3F, -1640705, glow(colour), scale);
            break;
         case ELF:
            brim(mesh, scaledWidth, scaledDepth, -2604225, scale);
            cone(mesh, hatRig, ELF_LENGTHS, ELF_WIDTHS, ELF_SHARE, -13657531, scale);
            tip(mesh, 0.85F, -736189, 0, scale);
            break;
         case REINDEER:
            reindeer(mesh, hatRig, bounds, scaledWidth, scale);
            break;
         case BEANIE:
            beanie(mesh, hatRig, scaledWidth, scaledDepth, colour, scale);
      }
   }

   private static void brim(HatMeshBuilder.Mesh mesh, float halfWidth, float halfDepth, int colour, float scale) {
      box(mesh, BASE, -halfWidth - 0.45F, -1.5F, -halfDepth - 0.45F, halfWidth + 0.45F, 1.0F, halfDepth + 0.45F, colour, 0, 0, scale);
   }

   private static void cone(HatMeshBuilder.Mesh mesh, HatRig hatRig, float[] lengths, float[] widths, float[] share, int colour, float scale) {
      T.set(BASE).translate(0.0F, -1.5F, 0.0F);

      for (int i = 0; i < lengths.length; i++) {
         T.rotateX(-hatRig.leanZ * share[i]).rotateZ(hatRig.leanX * share[i]);
         float width = widths[i];
         float length = lengths[i];
         box(mesh, T, -width, -length, -width, width, 0.35F, width, colour, 0, i + 1, scale);
         T.translate(0.0F, -length, 0.0F);
      }
   }

   private static void tip(HatMeshBuilder.Mesh mesh, float size, int colour, int glowColour, float scale) {
      box(mesh, T, -size, -size * 1.3F, -size, size, size * 0.7F, size, colour, glowColour, 11, scale);
   }

   private static void reindeer(HatMeshBuilder.Mesh mesh, HatRig hatRig, float[] bounds, float halfWidth, float scale) {
      box(mesh, BASE, -halfWidth - 0.6F, -0.6F, -0.7F, halfWidth + 0.6F, 0.0F, 0.7F, -6411467, 0, 0, scale);
      box(mesh, BASE, halfWidth, 0.0F, -0.7F, halfWidth + 0.6F, 3.2F, 0.7F, -6411467, 0, 1, scale);
      box(mesh, BASE, -halfWidth - 0.6F, 0.0F, -0.7F, -halfWidth, 3.2F, 0.7F, -6411467, 0, 2, scale);
      float sway = (float)Math.sin(hatRig.time * 1.7F) * 0.03F;

      for (int side = -1; side <= 1; side += 2) {
         A.set(BASE).translate(side * 2.3F, -0.6F, 0.0F).rotateX(-hatRig.leanZ * 0.6F - 0.12F + sway).rotateZ(side * (0.3F + hatRig.leanX * 0.5F));
         float[] antlerLengths = new float[]{2.4F, 2.15F, 1.9F};
         float[] antlerWidths = new float[]{0.7F, 0.6F, 0.52F};

         for (int i = 0; i < 3; i++) {
            box(mesh, A, -antlerWidths[i], -antlerLengths[i], -antlerWidths[i], antlerWidths[i], 0.3F, antlerWidths[i], -3695509, 0, 3 + i, scale);
            if (i == 0 || i == 1) {
               T.set(A).translate(0.0F, -antlerLengths[i] * 0.8F, 0.0F);
               if (i == 0) {
                  T.rotateX(1.0F).rotateZ(side * 0.35F);
               } else {
                  T.rotateZ(-side * 0.75F);
               }

               float tineLength = i == 0 ? 2.1F : 1.75F;
               float tineWidth = i == 0 ? 0.5F : 0.44F;
               box(mesh, T, -tineWidth, -tineLength, -tineWidth, tineWidth, 0.2F, tineWidth, -3695509, 0, 7 + i, scale);
            }

            A.translate(0.0F, -antlerLengths[i], 0.0F).rotateZ(side * 0.22F);
         }
      }

      T.identity().translate((bounds[0] + bounds[3]) / 2.0F, -2.6F, bounds[2]).scale(scale);
      box(mesh, T, -0.75F, -0.75F, -1.2F, 0.75F, 0.75F, 0.05F, -1890771, -4709604, 9, scale);
   }

   private static void beanie(HatMeshBuilder.Mesh mesh, HatRig hatRig, float halfWidth, float halfDepth, int colour, float scale) {
      int darkColour = darker(colour, 0.82F);
      box(mesh, BASE, -halfWidth - 0.3F, -2.2F, -halfDepth - 0.3F, halfWidth + 0.3F, -1.2F, halfDepth + 0.3F, colour, 0, 0, scale);
      box(mesh, BASE, -halfWidth - 0.3F, -1.2F, -halfDepth - 0.3F, halfWidth + 0.3F, -0.45F, halfDepth + 0.3F, -724502, 0, 1, scale);
      box(mesh, BASE, -halfWidth - 0.3F, -0.45F, -halfDepth - 0.3F, halfWidth + 0.3F, 0.25F, halfDepth + 0.3F, colour, 0, 2, scale);
      box(mesh, BASE, -halfWidth - 0.62F, 0.25F, -halfDepth - 0.62F, halfWidth + 0.62F, 1.9F, halfDepth + 0.62F, darkColour, 0, 3, scale);
      box(mesh, BASE, -halfWidth + 0.8F, -2.85F, -halfDepth + 0.8F, halfWidth - 0.8F, -2.2F, halfDepth - 0.8F, colour, 0, 4, scale);
      T.set(BASE).translate(0.0F, -2.85F, 0.0F).rotateX(-hatRig.leanZ * 0.9F).rotateZ(hatRig.leanX * 0.9F);
      float pomWidth = 1.55F;
      float bobOffset = hatRig.bob;
      box(mesh, T, -pomWidth, -2.0F * pomWidth + 0.2F + bobOffset, -pomWidth, pomWidth, 0.2F + bobOffset, pomWidth, -724502, 0, 5, scale);
   }

   private static int glow(int colour) {
      int red = colour >> 16 & 0xFF;
      int green = colour >> 8 & 0xFF;
      int blue = colour & 0xFF;
      red = (int)(red + (255 - red) * 0.25F);
      green = (int)(green + (255 - green) * 0.25F);
      blue = (int)(blue + (255 - blue) * 0.25F);
      return 0xFF000000 | red << 16 | green << 8 | blue;
   }

   private static int darker(int colour, float factor) {
      int red = (int)((colour >> 16 & 0xFF) * factor);
      int green = (int)((colour >> 8 & 0xFF) * factor);
      int blue = (int)((colour & 0xFF) * factor);
      return colour & 0xFF000000 | red << 16 | green << 8 | blue;
   }

   private static void box(
      HatMeshBuilder.Mesh mesh,
      Matrix4f matrix,
      float minX,
      float minY,
      float minZ,
      float maxX,
      float maxY,
      float maxZ,
      int colour,
      int glowColour,
      int faceIndex,
      float scale
   ) {
      face(mesh, matrix, colour, glowColour, faceIndex, scale, -1.0F, 0.0F, 0.0F, minX, minY, minZ, minX, maxY, minZ, minX, maxY, maxZ, minX, minY, maxZ);
      face(mesh, matrix, colour, glowColour, faceIndex + 1, scale, 1.0F, 0.0F, 0.0F, maxX, minY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, maxX, minY, minZ);
      face(mesh, matrix, colour, glowColour, faceIndex + 2, scale, 0.0F, -1.0F, 0.0F, minX, minY, maxZ, maxX, minY, maxZ, maxX, minY, minZ, minX, minY, minZ);
      face(mesh, matrix, colour, glowColour, faceIndex + 3, scale, 0.0F, 1.0F, 0.0F, minX, maxY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, minX, maxY, maxZ);
      face(mesh, matrix, colour, glowColour, faceIndex + 4, scale, 0.0F, 0.0F, -1.0F, maxX, minY, minZ, maxX, maxY, minZ, minX, maxY, minZ, minX, minY, minZ);
      face(mesh, matrix, colour, glowColour, faceIndex + 5, scale, 0.0F, 0.0F, 1.0F, minX, minY, maxZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, minY, maxZ);
   }

   private static void face(
      HatMeshBuilder.Mesh mesh, Matrix4f matrix, int colour, int glowColour, int faceIndex, float scale, float normalX, float normalY, float normalZ, float... corners
   ) {
      for (int corner = 0; corner < 4; corner++) {
         CORNER[corner][0] = corners[corner * 3];
         CORNER[corner][1] = corners[corner * 3 + 1];
         CORNER[corner][2] = corners[corner * 3 + 2];
      }

      float vSpan = distance(CORNER[0], CORNER[1]) * scale / 16.0F;
      float uSpan = distance(CORNER[1], CORNER[2]) * scale / 16.0F;
      float uOffset = faceIndex * 5 % 7 / 16.0F;
      float vOffset = faceIndex * 3 % 7 / 16.0F;
      uSpan = Math.min(uSpan, 1.0F - uOffset);
      vSpan = Math.min(vSpan, 1.0F - vOffset);
      float[][] texCoords = new float[][]{{uOffset, vOffset}, {uOffset, vOffset + vSpan}, {uOffset + uSpan, vOffset + vSpan}, {uOffset + uSpan, vOffset}};
      matrix.transformDirection(N.set(normalX, normalY, normalZ)).normalize();

      for (int cornerIndex = 0; cornerIndex < 4; cornerIndex++) {
         matrix.transformPosition(P.set(CORNER[cornerIndex][0], CORNER[cornerIndex][1], CORNER[cornerIndex][2]));
         mesh.vertex(P, N, texCoords[cornerIndex][0], texCoords[cornerIndex][1], colour, glowColour);
         if (glowColour >>> 24 > 2) {
            mesh.glows = true;
         }
      }
   }

   private static float distance(float[] from, float[] to) {
      float dx = from[0] - to[0];
      float dy = from[1] - to[1];
      float dz = from[2] - to[2];
      return (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   static final class Mesh {
      private static final int MAX = 1920;
      final float[] position = new float[5760];
      final float[] normal = new float[5760];
      final float[] uv = new float[3840];
      final int[] colour = new int[1920];
      final int[] glow = new int[1920];
      int vertices;
      boolean glows;

      void clear() {
         this.vertices = 0;
         this.glows = false;
      }

      void emit(Entry matrix, VertexConsumer vertexConsumer, int light, int overlay) {
         for (int i = 0; i < this.vertices; i++) {
            vertexConsumer.vertex(matrix, this.position[i * 3] / 16.0F, this.position[i * 3 + 1] / 16.0F, this.position[i * 3 + 2] / 16.0F)
               .color(this.colour[i])
               .texture(this.uv[i * 2], this.uv[i * 2 + 1])
               .overlay(overlay)
               .light(light)
               .normal(matrix, this.normal[i * 3], this.normal[i * 3 + 1], this.normal[i * 3 + 2]);
         }
      }

      void emitGlow(Entry entry, VertexConsumer vertexConsumer, int light) {
         for (int quadStart = 0; quadStart < this.vertices; quadStart += 4) {
            if (this.glow[quadStart] >>> 24 > 2) {
               for (int vertexIndex = quadStart; vertexIndex < quadStart + 4; vertexIndex++) {
                  vertexConsumer.vertex(entry, this.position[vertexIndex * 3] / 16.0F, this.position[vertexIndex * 3 + 1] / 16.0F, this.position[vertexIndex * 3 + 2] / 16.0F)
                     .color(this.glow[vertexIndex])
                     .texture(this.uv[vertexIndex * 2], this.uv[vertexIndex * 2 + 1])
                     .overlay(0)
                     .light(light)
                     .normal(entry, this.normal[vertexIndex * 3], this.normal[vertexIndex * 3 + 1], this.normal[vertexIndex * 3 + 2]);
               }
            }
         }
      }

      private void vertex(Vector3f position, Vector3f normal, float u, float v, int colour, int glowColour) {
         if (this.vertices < 1920) {
            int index = this.vertices++;
            this.position[index * 3] = position.x;
            this.position[index * 3 + 1] = position.y;
            this.position[index * 3 + 2] = position.z;
            this.normal[index * 3] = normal.x;
            this.normal[index * 3 + 1] = normal.y;
            this.normal[index * 3 + 2] = normal.z;
            this.uv[index * 2] = u;
            this.uv[index * 2 + 1] = v;
            this.colour[index] = colour;
            this.glow[index] = glowColour;
         }
      }
   }
}
