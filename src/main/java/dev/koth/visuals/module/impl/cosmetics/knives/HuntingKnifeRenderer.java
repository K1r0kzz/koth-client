package dev.koth.visuals.module.impl.cosmetics.knives;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.TrailShape;
import java.io.FileNotFoundException;
import java.io.InputStream;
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

final class HuntingKnifeRenderer {
   static final List<HuntingKnifeRenderer.Skin> CAMOS = List.of(
      new HuntingKnifeRenderer.Skin("Original", "original", -1, -1, -1, 1.0F, 1.0F, 1.0F, -9539984, -2499875),
      new HuntingKnifeRenderer.Skin("Fade", "fade", -9237, -1, -1, 1.0F, 1.0F, 1.0F, -5751604, -615064),
      new HuntingKnifeRenderer.Skin("Doppler", "doppler", -3029006, -7574644, -1, 1.0F, 1.0F, 1.0F, -15069906, -8831863),
      new HuntingKnifeRenderer.Skin("Emerald", "emerald", -3673381, -9731984, -1, 1.0F, 1.0F, 1.0F, -13178488, -14052250),
      new HuntingKnifeRenderer.Skin("Ruby", "ruby", -340788, -7578532, -1, 1.0F, 1.0F, 1.0F, -9038302, -839869),
      new HuntingKnifeRenderer.Skin("Marble Fade", "marble", -1, -1, -1, 1.0F, 1.0F, 1.0F, -2675131, -15042),
      new HuntingKnifeRenderer.Skin("Tiger Tooth", "tiger", -9324, -6392484, -1, 1.0F, 1.0F, 1.0F, -14018040, -407209),
      new HuntingKnifeRenderer.Skin("Crimson Web", "web", -6384492, -10080722, -1, 0.7F, 0.55F, 1.0F, -13564409, -5697516),
      new HuntingKnifeRenderer.Skin("Case Hardened", "case", -1, -1, -1, 1.0F, 1.0F, 1.0F, -10850344, -737197),
      new HuntingKnifeRenderer.Skin("Damascus", "damascus", -1, -1, -1, 1.0F, 1.0F, 1.0F, -11579566, -1907477),
      new HuntingKnifeRenderer.Skin("Night", "night", -11053218, -11780032, -3355444, 0.35F, 0.3F, 0.5F, -14869218, -7434600),
      new HuntingKnifeRenderer.Skin("Gold", "gold", -13200, -5077648, -1, 1.0F, 1.0F, 1.0F, -5211614, -341911),
      new HuntingKnifeRenderer.Skin("Lilac", "lilac", -1650177, -6388302, -1, 1.0F, 1.0F, 1.0F, -6917908, -3429385),
      new HuntingKnifeRenderer.Skin("Frost", "frost", -2363137, -6379331, -1, 1.0F, 1.0F, 1.0F, -7425324, -1378817)
   );
   private static final Vector3f LIGHT = new Vector3f(0.35F, 0.75F, 0.55F).normalize();
   private static final Vector3f SHEEN = new Vector3f(-0.29F, 0.52F, 0.8F).normalize();
   private static final int[] FORWARD = new int[]{0, 1, 2, 3};
   private static final int[] MIRRORED = new int[]{2, 1, 0, 3};
   @Nullable
   private static volatile HuntingKnifeModel model;
   private static volatile boolean failed;
   private static float[] xyz = new float[0];
   private static float[] normals = new float[0];
   private static int[] colours = new int[0];
   static long spent;
   static long draws;
   static long since = System.nanoTime();

   private HuntingKnifeRenderer() {
   }

   static HuntingKnifeRenderer.Skin camo(String camo) {
      for (HuntingKnifeRenderer.Skin skin : CAMOS) {
         if (skin.name.equals(camo)) {
            return skin;
         }
      }

      return CAMOS.getFirst();
   }

   static Identifier handle(int resolution) {
      return KothBase.id("textures/knives/hunting/handle_" + resolution + ".png");
   }

   static int size(float distance) {
      return distance > 520.0F ? 512 : (distance > 260.0F ? 256 : (distance > 130.0F ? 128 : 64));
   }

   @Nullable
   static HuntingKnifeModel model() {
      HuntingKnifeModel cached = model;
      if (cached == null && !failed) {
         synchronized (HuntingKnifeRenderer.class) {
            if (model == null && !failed) {
               try (InputStream resourceAsStream = HuntingKnifeRenderer.class.getResourceAsStream("/assets/kothgfx/knives/hunting/model.bin")) {
                  if (resourceAsStream == null) {
                     throw new FileNotFoundException("assets/kothgfx/knives/hunting/model.bin");
                  }

                  HuntingKnifeModel loaded = HuntingKnifeModel.read(resourceAsStream);
                  int maxVertices = 0;

                  for (HuntingKnifeModel.ModelChunk part : loaded.parts) {
                     maxVertices = Math.max(maxVertices, part.vertices());
                  }

                  xyz = new float[maxVertices * 3];
                  normals = new float[maxVertices * 3];
                  colours = new int[maxVertices];
                  model = loaded;
               } catch (Throwable error) {
                  failed = true;
                  KothBase.LOGGER.error("KOTH could not read the hunting knife", error);
               }
            }

            return model;
         }
      } else {
         return cached;
      }
   }

   static void draw(
      HuntingKnifeModel knifeModel,
      float angle,
      HuntingKnifeRenderer.Skin camo,
      int textureSize,
      MatrixStack matrices,
      OrderedRenderCommandQueue queue,
      int light,
      int overlay,
      boolean glintEnabled,
      HuntingKnifeRenderer.RenderStyle renderStyle,
      @Nullable Quaternionfc rotation,
      boolean mirrored
   ) {
      Vector3f lightDirection = renderStyle == HuntingKnifeRenderer.RenderStyle.WORLD && rotation != null ? rotation.transform(new Vector3f(LIGHT)) : LIGHT;
      Identifier handleTexture = handle(textureSize);
      int[] order = mirrored ? MIRRORED : FORWARD;

      for (int index = 0; index < knifeModel.parts.length; index++) {
         HuntingKnifeModel.ModelChunk part = knifeModel.parts[index];
         boolean isBlade = index == 2;
         matrices.push();
         if (isBlade && angle != 0.0F) {
            matrices.multiplyPositionMatrix(new Matrix4f().rotationZ((float)Math.toRadians(angle)));
         }

         HuntingKnifeRenderer.PartMesh trail = new HuntingKnifeRenderer.PartMesh(
            part, isBlade, camo, isBlade ? camo.gloss : camo.handleGloss, isBlade ? camo.mirror : camo.mirror * 0.8F, light, overlay, renderStyle, lightDirection, order
         );
         queue.submitCustom(matrices, RenderLayers.entityCutoutNoCull(isBlade ? camo.blade(textureSize) : handleTexture), trail);
         if (glintEnabled) {
            queue.submitCustom(matrices, RenderLayers.entityGlint(), (matricesEntry, vertexConsumer) -> glint(part, matricesEntry, vertexConsumer, light, order));
         }

         matrices.pop();
      }
   }

   static String timing() {
      long now = System.nanoTime();
      double seconds = Math.max(1.0E-9, (now - since) / 1.0E9);
      String text = String.format(
         Locale.ROOT,
         "%d part draws in %.1f s: %.3f ms of every second, %.1f us a draw",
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

   private static void place(HuntingKnifeModel.ModelChunk part, Entry matricesEntry) {
      Matrix4f positionMatrix = matricesEntry.getPositionMatrix();
      Vector3f vector3f = new Vector3f();
      float[] positions = xyz;
      float[] normalBuffer = normals;
      int vertexCount = part.vertices();

      for (int i = 0; i < vertexCount; i++) {
         int offset = i * 3;
         positionMatrix.transformPosition(part.pos[offset], part.pos[offset + 1], part.pos[offset + 2], vector3f);
         positions[offset] = vector3f.x;
         positions[offset + 1] = vector3f.y;
         positions[offset + 2] = vector3f.z;
         matricesEntry.transformNormal(part.nor[offset], part.nor[offset + 1], part.nor[offset + 2], vector3f);
         normalBuffer[offset] = vector3f.x;
         normalBuffer[offset + 1] = vector3f.y;
         normalBuffer[offset + 2] = vector3f.z;
      }
   }

   private static void glint(HuntingKnifeModel.ModelChunk part, Entry matricesEntry, VertexConsumer vertexConsumer, int light, int[] order) {
      place(part, matricesEntry);
      float[] positions = xyz;
      float[] normalBuffer = normals;
      int[] quads = part.quads;

      for (int quadOffset = 0; quadOffset < quads.length; quadOffset += 4) {
         for (int corner : order) {
            int vertexIndex = quads[quadOffset + corner];
            float posX = part.pos[vertexIndex * 3];
            float posY = part.pos[vertexIndex * 3 + 1];
            float posZ = part.pos[vertexIndex * 3 + 2];
            vertexConsumer.vertex(
               positions[vertexIndex * 3],
               positions[vertexIndex * 3 + 1],
               positions[vertexIndex * 3 + 2],
               -1,
               (posX + posZ * 0.5F) * 3.0F,
               (posY - posX * 0.4F) * 3.0F,
               OverlayTexture.DEFAULT_UV,
               light,
               normalBuffer[vertexIndex * 3],
               normalBuffer[vertexIndex * 3 + 1],
               normalBuffer[vertexIndex * 3 + 2]
            );
         }
      }
   }

   record Skin(String name, String file, int steel, int wood, int dark, float gloss, float mirror, float handleGloss, int swatchA, int swatchB) {
      Identifier blade(int resolution) {
         return KothBase.id("textures/knives/hunting/blade/" + this.file + "_" + resolution + ".png");
      }

      int tint(int zone) {
         return zone == 1 ? this.wood : (zone == 2 ? this.dark : this.steel);
      }
   }

   static enum RenderStyle {
      VIEW,
      WORLD,
      FLAT;
   }

   private record PartMesh(
      HuntingKnifeModel.ModelChunk part,
      boolean blade,
      HuntingKnifeRenderer.Skin camo,
      float gloss,
      float mirror,
      int light,
      int overlay,
      HuntingKnifeRenderer.RenderStyle look,
      Vector3f lit,
      int[] order
   ) implements TrailShape {
      public void render(Entry matricesEntry, VertexConsumer vertexConsumer) {
         long startTime = System.nanoTime();
         HuntingKnifeModel.ModelChunk part = this.part;
         HuntingKnifeRenderer.place(part, matricesEntry);
         float[] positions = HuntingKnifeRenderer.xyz;
         float[] normalBuffer = HuntingKnifeRenderer.normals;
         int[] colourBuffer = HuntingKnifeRenderer.colours;
         float lightX = this.lit.x;
         float lightY = this.lit.y;
         float lightZ = this.lit.z;
         int vertexCount = part.vertices();

         for (int index = 0; index < vertexCount; index++) {
            int offset = index * 3;
            float metal = part.metal[index];
            float shade = 1.0F;
            if (metal > 0.001F) {
               float normalX = normalBuffer[offset];
               float normalY = normalBuffer[offset + 1];
               float normalZ = normalBuffer[offset + 2];
               float brightness;
               if (this.look == HuntingKnifeRenderer.RenderStyle.FLAT) {
                  float sheenDot = Math.abs(normalX * HuntingKnifeRenderer.SHEEN.x + normalY * HuntingKnifeRenderer.SHEEN.y + normalZ * HuntingKnifeRenderer.SHEEN.z);
                  float sheenSq = sheenDot * sheenDot;
                  float sheen = sheenSq * sheenSq;
                  float renderSheen = sheen * sheen;
                  float otherSheen = renderSheen * renderSheen;
                  brightness = 0.66F + 0.26F * sheenSq + 0.4F * otherSheen * renderSheen * this.gloss;
               } else {
                  float viewX = positions[offset];
                  float viewY = positions[offset + 1];
                  float viewZ = positions[offset + 2];
                  float viewLength = (float)Math.sqrt(viewX * viewX + viewY * viewY + viewZ * viewZ);
                  if (viewLength > 1.0E-6F) {
                     viewX /= viewLength;
                     viewY /= viewLength;
                     viewZ /= viewLength;
                  }

                  float reflectDot = 2.0F * (viewX * normalX + viewY * normalY + viewZ * normalZ);
                  float reflectX = viewX - reflectDot * normalX;
                  float reflectY = viewY - reflectDot * normalY;
                  float reflectZ = viewZ - reflectDot * normalZ;
                  float rim = Math.clamp((reflectY * 0.5F + 0.5F - 0.3F) / 0.55F, 0.0F, 1.0F);
                  rim = rim * rim * (3.0F - 2.0F * rim);
                  float rimLevel = 0.5F + 0.5F * rim;
                  float specular = Math.max(0.0F, reflectX * lightX + reflectY * lightY + reflectZ * lightZ);
                  float renderSpecular = specular * specular;
                  float otherSpecular = renderSpecular * renderSpecular;
                  float nextSpecular = otherSpecular * otherSpecular;
                  float localSpecular = nextSpecular * nextSpecular;
                  float secondSpecular = localSpecular * localSpecular;
                  brightness = 0.82F + (rimLevel - 0.82F) * this.mirror + 0.5F * secondSpecular * nextSpecular * this.gloss;
               }

               shade = 1.0F + (Math.min(1.0F, brightness) - 1.0F) * metal;
            }

            int packedColour = this.blade ? -1 : this.camo.tint(part.zone[index]);
            int red = (int)((packedColour >> 16 & 0xFF) * shade);
            int green = (int)((packedColour >> 8 & 0xFF) * shade);
            int blue = (int)((packedColour & 0xFF) * shade);
            colourBuffer[index] = 0xFF000000 | red << 16 | green << 8 | blue;
         }

         int[] order = this.order;
         int[] quads = part.quads;
         float[] uv = part.uv;

         for (int quadOffset = 0; quadOffset < quads.length; quadOffset += 4) {
            for (int corner : order) {
               int vertexIndex = quads[quadOffset + corner];
               vertexConsumer.vertex(
                  positions[vertexIndex * 3],
                  positions[vertexIndex * 3 + 1],
                  positions[vertexIndex * 3 + 2],
                  colourBuffer[vertexIndex],
                  uv[vertexIndex * 2],
                  uv[vertexIndex * 2 + 1],
                  this.overlay,
                  this.light,
                  normalBuffer[vertexIndex * 3],
                  normalBuffer[vertexIndex * 3 + 1],
                  normalBuffer[vertexIndex * 3 + 2]
               );
            }
         }

         HuntingKnifeRenderer.spent = HuntingKnifeRenderer.spent + (System.nanoTime() - startTime);
         HuntingKnifeRenderer.draws++;
      }
   }
}
