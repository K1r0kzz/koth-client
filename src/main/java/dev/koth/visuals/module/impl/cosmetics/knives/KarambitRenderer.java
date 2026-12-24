package dev.koth.visuals.module.impl.cosmetics.knives;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.TrailShape;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class KarambitRenderer {
   private static final Identifier WHITE = KothBase.id("textures/knife/white.png");
   static final Vector3f SHEEN = new Vector3f(-0.36F, 0.62F, 0.7F).normalize();
   private static final float TIGHT = 28.0F;
   private static final float BRIGHT = 0.62F;
   private static final int[] FORWARD = new int[]{0, 1, 2, 3};
   private static final int[] MIRRORED = new int[]{0, 3, 2, 1};

   private KarambitRenderer() {
   }

   static void submit(
      KarambitMesh lod,
      KarambitCamos.Skin skin,
      MatrixStack poses,
      OrderedRenderCommandQueue collector,
      int light,
      int overlay,
      boolean foil,
      Vector3f vector3f,
      boolean flat,
      boolean firstPerson
   ) {
      int accentTint = skin.accent() ? accentTint() : -1;
      collector.submitCustom(poses, RenderLayers.entitySolid(skin.texture()), new KarambitRenderer.KnifeSubmit(lod, accentTint, light, overlay, firstPerson));
      if (!ClientBridge.irisCompatInUse() && skin.shine() > 0.0F) {
         collector.submitCustom(poses, RenderLayers.energySwirl(WHITE, 0.0F, 0.0F), new KarambitRenderer.KarambitSubmit(lod, skin, vector3f, flat, light, firstPerson));
      }

      if (foil) {
         collector.submitCustom(poses, RenderLayers.entityGlint(), (matrix, vertexConsumer) -> glint(lod, matrix, vertexConsumer, light, firstPerson));
      }
   }

   private static int accentTint() {
      int themeAccent = ClientBridge.themeAccent();
      int red = themeAccent >> 16 & 0xFF;
      int green = themeAccent >> 8 & 0xFF;
      int blue = themeAccent & 0xFF;
      return 0xFF000000 | red + (255 - red) / 5 << 16 | green + (255 - green) / 5 << 8 | blue + (255 - blue) / 5;
   }

   private static int[] order(Entry matricesEntry, boolean firstPerson) {
      return firstPerson && matricesEntry.getPositionMatrix().determinant3x3() < 0.0F ? MIRRORED : FORWARD;
   }

   private static void glint(KarambitMesh lod, Entry matrix, VertexConsumer vertexConsumer, int light, boolean firstPerson) {
      int[] order = order(matrix, firstPerson);

      for (int i = 0; i < lod.quads; i++) {
         for (int cornerIndex : order) {
            int corner = lod.corners[i * 4 + cornerIndex];
            vertexConsumer.vertex(matrix, lod.x[corner], lod.y[corner], lod.z[corner])
               .color(-1)
               .texture((lod.x[corner] + lod.z[corner] * 0.5F) * 9.0F, lod.y[corner] * 9.0F)
               .overlay(OverlayTexture.DEFAULT_UV)
               .light(light)
               .normal(matrix, lod.nx[corner], lod.ny[corner], lod.nz[corner]);
         }
      }
   }

   private record KarambitSubmit(KarambitMesh mesh, KarambitCamos.Skin camo, Vector3f light, boolean flat, int packedLight, boolean firstPerson) implements TrailShape {
      public void render(Entry matricesEntry, VertexConsumer vertexConsumer) {
         KarambitMesh mesh = this.mesh;
         Matrix4f positionMatrix = matricesEntry.getPositionMatrix();
         float[] shines = new float[mesh.vertices];
         Vector3f vector3f = new Vector3f();
         Vector3f dest = new Vector3f();
         Vector3f vector = new Vector3f();
         int blockLight = this.packedLight >> 4 & 15;
         int skyLight = this.packedLight >> 20 & 15;
         float shine = 0.62F * this.camo.shine() * (0.12F + 0.88F * Math.max(blockLight, skyLight) / 15.0F);

         for (int i = 0; i < mesh.vertices; i++) {
            if (mesh.part[i] != 1) {
               matricesEntry.transformNormal(mesh.nx[i], mesh.ny[i], mesh.nz[i], dest);
               if (this.flat) {
                  vector.set(0.0F, 0.0F, 1.0F);
               } else {
                  positionMatrix.transformPosition(vector3f.set(mesh.x[i], mesh.y[i], mesh.z[i]));
                  vector.set(vector3f).negate().normalize();
               }

               vector.add(this.light).normalize();
               float dot = Math.max(0.0F, dest.dot(vector));
               if (!(dot < 0.8F)) {
                  float rough = 1.0F - 0.75F * mesh.rough(i);
                  shines[i] = (float)Math.pow(dot, 28.0F * (0.4F + rough)) * shine * (0.25F + 0.75F * mesh.metal(i)) * rough;
               }
            }
         }

         int glow = this.camo.glow();
         float glowRed = (glow >> 16 & 0xFF) / 255.0F;
         float glowGreen = (glow >> 8 & 0xFF) / 255.0F;
         float glowBlue = (glow & 0xFF) / 255.0F;
         int[] order = KarambitRenderer.order(matricesEntry, this.firstPerson);

         for (int j = 0; j < mesh.quads; j++) {
            int corner = mesh.corners[j * 4];
            int renderCorner = mesh.corners[j * 4 + 1];
            int otherCorner = mesh.corners[j * 4 + 2];
            int nextCorner = mesh.corners[j * 4 + 3];
            if (!(shines[corner] + shines[renderCorner] + shines[otherCorner] + shines[nextCorner] < 0.004F)) {
               for (int cornerIndex : order) {
                  int localCorner = mesh.corners[j * 4 + cornerIndex];
                  float strength = Math.min(1.0F, shines[localCorner]);
                  vertexConsumer.vertex(matricesEntry, mesh.x[localCorner], mesh.y[localCorner], mesh.z[localCorner])
                     .color(strength * glowRed, strength * glowGreen, strength * glowBlue, 1.0F)
                     .texture(0.5F, 0.5F)
                     .overlay(OverlayTexture.DEFAULT_UV)
                     .light(this.packedLight)
                     .normal(matricesEntry, mesh.nx[localCorner], mesh.ny[localCorner], mesh.nz[localCorner]);
               }
            }
         }
      }
   }

   private record KnifeSubmit(KarambitMesh mesh, int tint, int light, int overlay, boolean firstPerson) implements TrailShape {
      public void render(Entry matricesEntry, VertexConsumer vertexConsumer) {
         KarambitMesh mesh = this.mesh;
         int[] order = KarambitRenderer.order(matricesEntry, this.firstPerson);

         for (int i = 0; i < mesh.quads; i++) {
            for (int cornerIndex : order) {
               int corner = mesh.corners[i * 4 + cornerIndex];
               int tint = this.tint != -1 && mesh.part[corner] == 0 ? this.tint : -1;
               vertexConsumer.vertex(matricesEntry, mesh.x[corner], mesh.y[corner], mesh.z[corner])
                  .color(tint)
                  .texture(mesh.u[corner], mesh.v[corner])
                  .overlay(this.overlay)
                  .light(this.light)
                  .normal(matricesEntry, mesh.nx[corner], mesh.ny[corner], mesh.nz[corner]);
            }
         }
      }
   }
}
