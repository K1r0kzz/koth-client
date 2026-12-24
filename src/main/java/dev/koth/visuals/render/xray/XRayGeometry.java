package dev.koth.visuals.render.xray;

import dev.koth.visuals.mixin.ModelPartAccessorMixin;
import dev.koth.visuals.mixin.RenderLayerAccessorMixin2;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import net.minecraft.client.model.ModelPart.Quad;
import net.minecraft.client.model.ModelPart.Vertex;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup.Texture;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;

final class XRayGeometry {
   static final int FLOATS = 8;
   static final int SKIN = 0;
   static final int ARMOUR = 1;
   static final int FABRIC = 2;
   private float[] data = new float[32768];
   private int[] meta = new int[4096];
   private int vertices;
   private final List<XRayGeometry.Run> runs = new ArrayList<>();
   @Nullable
   private Texture runTexture;
   private int runFirst;
   private final Vector3f position = new Vector3f();
   private final Vector3f normal = new Vector3f();

   void reset() {
      this.vertices = 0;
      this.runs.clear();
      this.runTexture = null;
   }

   boolean isEmpty() {
      return this.vertices == 0;
   }

   List<XRayGeometry.Run> runs() {
      this.endRun();
      return this.runs;
   }

   float[] data() {
      return this.data;
   }

   int[] meta() {
      return this.meta;
   }

   int vertices() {
      return this.vertices;
   }

   void part(ModelPart rootPart, MatrixStack matrices, RenderLayer renderLayer, @Nullable Sprite sprite, int slot, int flags) {
      if (this.texture(renderLayer)) {
         this.walk(rootPart, matrices, sprite, slot, flags);
      }
   }

   private void walk(ModelPart rootPart, MatrixStack matrices, @Nullable Sprite sprite, int slot, int flags) {
      if (rootPart.visible) {
         ModelPartAccessorMixin modelPartAccessorMixin = (ModelPartAccessorMixin)(Object)rootPart;
         matrices.push();
         rootPart.applyTransform(matrices);
         if (!rootPart.hidden) {
            Entry matrice = matrices.peek();
            Matrix4f positionMatrix = matrice.getPositionMatrix();
            int packed = slot & 0xFF | (flags & 0xFF) << 8;

            for (Cuboid kothv$cube : modelPartAccessorMixin.kothv$cubes()) {
               for (Quad side : kothv$cube.sides) {
                  Vertex[] vertices = side.vertices();
                  if (vertices.length == 4) {
                     matrice.transformNormal(side.direction(), this.normal);
                     this.ensure(4);

                     for (Vertex vertice : vertices) {
                        positionMatrix.transformPosition(vertice.worldX(), vertice.worldY(), vertice.worldZ(), this.position);
                        float frameU = vertice.u();
                        float frameV = vertice.v();
                        if (sprite != null) {
                           frameU = sprite.getFrameU(frameU);
                           frameV = sprite.getFrameV(frameV);
                        }

                        int walkVertices = this.vertices * 8;
                        this.data[walkVertices] = this.position.x;
                        this.data[walkVertices + 1] = this.position.y;
                        this.data[walkVertices + 2] = this.position.z;
                        this.data[walkVertices + 3] = frameU;
                        this.data[walkVertices + 4] = frameV;
                        this.data[walkVertices + 5] = this.normal.x;
                        this.data[walkVertices + 6] = this.normal.y;
                        this.data[walkVertices + 7] = this.normal.z;
                        this.meta[this.vertices] = packed;
                        this.vertices++;
                     }
                  }
               }
            }
         }

         for (ModelPart modelPart : modelPartAccessorMixin.kothv$children().values()) {
            this.walk(modelPart, matrices, sprite, slot, flags);
         }

         matrices.pop();
      }
   }

   private boolean texture(RenderLayer renderLayer) {
      Texture runTexture = ((RenderLayerAccessorMixin2)renderLayer).kothv$setup().resolveTextures().get("Sampler0");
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
         this.runs.add(new XRayGeometry.Run(this.runTexture, this.runFirst, this.vertices - this.runFirst));
      }

      this.runTexture = null;
   }

   private void ensure(int extra) {
      if (this.vertices + extra > this.meta.length) {
         int length = this.meta.length * 2;
         this.data = Arrays.copyOf(this.data, length * 8);
         this.meta = Arrays.copyOf(this.meta, length);
      }
   }

   record Run(Texture texture, int first, int count) {
   }
}
