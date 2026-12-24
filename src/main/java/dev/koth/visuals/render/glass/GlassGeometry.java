package dev.koth.visuals.render.glass;

import dev.koth.visuals.mixin.ModelPartAccessorMixin;
import dev.koth.visuals.mixin.RenderLayerAccessorMixin2;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import net.minecraft.client.model.ModelPart.Quad;
import net.minecraft.client.model.ModelPart.Vertex;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup.Texture;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.Vector2f;
import net.minecraft.client.util.math.MatrixStack.Entry;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import dev.koth.visuals.annotations.Nullable;

final class GlassGeometry {
   static final int FLOATS = 12;
   static final int EDGE = 1;
   static final int FOIL = 2;
   static final int ITEM = 4;
   private float[] data = new float[49152];
   private int[] lights = new int[4096];
   private int[] meta = new int[4096];
   private int vertices;
   private final List<GlassGeometry.DrawRange> runs = new ArrayList<>();
   @Nullable
   private Texture runTexture;
   private int runFirst;
   private final Vector3f position = new Vector3f();
   private final Vector3f normal = new Vector3f();
   private final float[] quadUv = new float[8];
   private final float[] quadPositions = new float[12];

   void reset() {
      this.vertices = 0;
      this.runs.clear();
      this.runTexture = null;
   }

   boolean isEmpty() {
      return this.vertices == 0;
   }

   List<GlassGeometry.DrawRange> runs() {
      this.endRun();
      return this.runs;
   }

   float[] data() {
      return this.data;
   }

   int[] lights() {
      return this.lights;
   }

   int[] meta() {
      return this.meta;
   }

   int vertices() {
      return this.vertices;
   }

   void quads(Entry matrice, List<BakedQuad> quads, RenderLayer entityTranslucent, int light, int slot, int flags) {
      if (!quads.isEmpty() && this.texture(entityTranslucent)) {
         Matrix4f positionMatrix = matrice.getPositionMatrix();

         for (BakedQuad quad : quads) {
            matrice.transformNormal(quad.face().getFloatVector(), this.normal);

            for (int i = 0; i < 4; i++) {
               Vector3fc position = quad.getPosition(i);
               positionMatrix.transformPosition(position.x(), position.y(), position.z(), this.position);
               this.quadPositions[i * 3] = this.position.x;
               this.quadPositions[i * 3 + 1] = this.position.y;
               this.quadPositions[i * 3 + 2] = this.position.z;
               long texcoords = quad.getTexcoords(i);
               this.quadUv[i * 2] = Vector2f.getX(texcoords);
               this.quadUv[i * 2 + 1] = Vector2f.getY(texcoords);
            }

            int quadsFlags = flags | 4;
            if (edgeStrip(this.quadUv, quad.sprite())) {
               quadsFlags |= 1;
            }

            this.quad(this.quadPositions, this.quadUv, this.normal, light, slot, quadsFlags);
         }
      }
   }

   static boolean edgeStrip(float[] quadUv, Sprite sprite) {
      int width = sprite.getContents().getWidth();
      int height = sprite.getContents().getHeight();
      float deltaMaxU = Math.abs(sprite.getMaxU() - sprite.getMinU()) / Math.max(1, width);
      float deltaMaxV = Math.abs(sprite.getMaxV() - sprite.getMinV()) / Math.max(1, height);
      return edgeStrip(quadUv, deltaMaxU, deltaMaxV);
   }

   static boolean edgeStrip(float[] quadUv, float deltaMaxU, float deltaMaxV) {
      float minDeltaMaxU = Math.min(Math.min(quadUv[0], quadUv[2]), Math.min(quadUv[4], quadUv[6]));
      float edgeStripMinDeltaMaxU = Math.max(Math.max(quadUv[0], quadUv[2]), Math.max(quadUv[4], quadUv[6]));
      float minDeltaMaxV = Math.min(Math.min(quadUv[1], quadUv[3]), Math.min(quadUv[5], quadUv[7]));
      float edgeStripMinDeltaMaxV = Math.max(Math.max(quadUv[1], quadUv[3]), Math.max(quadUv[5], quadUv[7]));
      return edgeStripMinDeltaMaxU - minDeltaMaxU < deltaMaxU * 1.5F || edgeStripMinDeltaMaxV - minDeltaMaxV < deltaMaxV * 1.5F;
   }

   void part(ModelPart rootPart, MatrixStack matrices, RenderLayer entityTranslucent, @Nullable Sprite sprite, int light, int slot, int flags, Set<ModelPart> skip) {
      if (this.texture(entityTranslucent)) {
         this.walk(rootPart, matrices, sprite, light, slot, flags, skip);
      }
   }

   private void walk(ModelPart rootPart, MatrixStack matrices, @Nullable Sprite sprite, int light, int slot, int flags, Set<ModelPart> skip) {
      if (rootPart.visible && !skip.contains(rootPart)) {
         ModelPartAccessorMixin modelPartAccessorMixin = (ModelPartAccessorMixin)(Object)rootPart;
         matrices.push();
         rootPart.applyTransform(matrices);
         if (!rootPart.hidden) {
            Entry matrice = matrices.peek();
            Matrix4f positionMatrix = matrice.getPositionMatrix();

            for (Cuboid kothv$cube : modelPartAccessorMixin.kothv$cubes()) {
               for (Quad side : kothv$cube.sides) {
                  Vertex[] vertices = side.vertices();
                  if (vertices.length == 4) {
                     matrice.transformNormal(side.direction(), this.normal);

                     for (int i = 0; i < 4; i++) {
                        Vertex vertice = vertices[i];
                        positionMatrix.transformPosition(vertice.worldX(), vertice.worldY(), vertice.worldZ(), this.position);
                        this.quadPositions[i * 3] = this.position.x;
                        this.quadPositions[i * 3 + 1] = this.position.y;
                        this.quadPositions[i * 3 + 2] = this.position.z;
                        float frameU = vertice.u();
                        float frameV = vertice.v();
                        if (sprite != null) {
                           frameU = sprite.getFrameU(frameU);
                           frameV = sprite.getFrameV(frameV);
                        }

                        this.quadUv[i * 2] = frameU;
                        this.quadUv[i * 2 + 1] = frameV;
                     }

                     this.quad(this.quadPositions, this.quadUv, this.normal, light, slot, flags);
                  }
               }
            }
         }

         for (ModelPart modelPart : modelPartAccessorMixin.kothv$children().values()) {
            this.walk(modelPart, matrices, sprite, light, slot, flags, skip);
         }

         matrices.pop();
      }
   }

   private boolean texture(RenderLayer entityTranslucent) {
      Texture runTexture = ((RenderLayerAccessorMixin2)entityTranslucent).kothv$setup().resolveTextures().get("Sampler0");
      if (runTexture == null) {
         return false;
      } else {
         if (this.runTexture == null || this.runTexture.textureView() != runTexture.textureView()) {
            this.endRun();
            this.runTexture = runTexture;
            this.runFirst = this.vertices;
         }

         return true;
      }
   }

   private void endRun() {
      if (this.runTexture != null && this.vertices > this.runFirst) {
         this.runs.add(new GlassGeometry.DrawRange(this.runTexture, this.runFirst, this.vertices - this.runFirst));
      }

      this.runTexture = null;
   }

   private void quad(float[] quadPositions, float[] quadUv, Vector3f normal, int light, int slot, int flags) {
      float minU = Math.min(Math.min(quadUv[0], quadUv[2]), Math.min(quadUv[4], quadUv[6]));
      float maxU = Math.max(Math.max(quadUv[0], quadUv[2]), Math.max(quadUv[4], quadUv[6]));
      float minV = Math.min(Math.min(quadUv[1], quadUv[3]), Math.min(quadUv[5], quadUv[7]));
      float maxV = Math.max(Math.max(quadUv[1], quadUv[3]), Math.max(quadUv[5], quadUv[7]));
      if (this.vertices + 4 > this.meta.length) {
         int length = this.meta.length * 2;
         this.data = Arrays.copyOf(this.data, length * 12);
         this.lights = Arrays.copyOf(this.lights, length);
         this.meta = Arrays.copyOf(this.meta, length);
      }

      int packed = slot & 0xFF | (flags & 0xFF) << 8;

      for (int i = 0; i < 4; i++) {
         int vertices = this.vertices * 12;
         this.data[vertices] = quadPositions[i * 3];
         this.data[vertices + 1] = quadPositions[i * 3 + 1];
         this.data[vertices + 2] = quadPositions[i * 3 + 2];
         this.data[vertices + 3] = quadUv[i * 2];
         this.data[vertices + 4] = quadUv[i * 2 + 1];
         this.data[vertices + 5] = normal.x;
         this.data[vertices + 6] = normal.y;
         this.data[vertices + 7] = normal.z;
         this.data[vertices + 8] = minU;
         this.data[vertices + 9] = minV;
         this.data[vertices + 10] = maxU;
         this.data[vertices + 11] = maxV;
         this.lights[this.vertices] = light;
         this.meta[this.vertices] = packed;
         this.vertices++;
      }
   }

   record DrawRange(Texture texture, int first, int count) {
   }
}
