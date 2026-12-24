package dev.koth.visuals.player.hand;

import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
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
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.RenderSetup.Texture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue.Custom;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.Vector2f;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Direction.Axis;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import dev.koth.visuals.annotations.Nullable;

final class HandGeometry {
   static final int FLOATS = 8;
   private float[] data = new float[8192];
   private int[] colors = new int[1024];
   private boolean[] outline = new boolean[1024];
   private int vertices;
   private final List<HandGeometry.DrawRun> runs = new ArrayList<>();
   @Nullable
   private Hand hand;
   private boolean sweeps = true;
   @Nullable
   private Texture runTexture;
   @Nullable
   private Hand runHand;
   private boolean runSweeps;
   private int runFirst;
   private final Vector3f position = new Vector3f();
   private final Vector3f normal = new Vector3f();
   private final HandGeometry.CapturingVertexConsumer shapes = new HandGeometry.CapturingVertexConsumer();
   private float[] scratch = new float[2048];

   void reset() {
      this.vertices = 0;
      this.runs.clear();
      this.runTexture = null;
      this.runHand = null;
      this.hand = null;
      this.sweeps = true;
   }

   void hand(@Nullable Hand hand) {
      this.endRun();
      this.hand = hand;
      this.sweeps = true;
   }

   void sweeps(boolean sweeps) {
      if (sweeps != this.sweeps) {
         this.endRun();
         this.sweeps = sweeps;
      }
   }

   List<HandGeometry.DrawRun> runs() {
      this.endRun();
      return this.runs;
   }

   float[] data() {
      return this.data;
   }

   int[] colors() {
      return this.colors;
   }

   int vertices() {
      return this.vertices;
   }

   boolean has(Hand hand) {
      for (HandGeometry.DrawRun run : this.runs()) {
         if (run.hand == hand && run.sweeps) {
            return true;
         }
      }

      return false;
   }

   void quads(Entry matrice, List<BakedQuad> quads, int[] tintLayers, RenderLayer renderLayer) {
      if (this.hand != null && !quads.isEmpty() && this.texture(renderLayer)) {
         Matrix4f positionMatrix = matrice.getPositionMatrix();

         for (BakedQuad quad : quads) {
            int tintIndex = quad.tintIndex();
            int trailColor = trailColor(TrailColor.of(quad.sprite()), tintIndex >= 0 && tintIndex < tintLayers.length ? tintLayers[tintIndex] : -1);
            matrice.transformNormal(quad.face().getFloatVector(), this.normal);
            boolean otherAxis = quad.face().getAxis() != Axis.Z;

            for (int i = 0; i < 4; i++) {
               Vector3fc position = quad.getPosition(i);
               positionMatrix.transformPosition(position.x(), position.y(), position.z(), this.position);
               long texcoords = quad.getTexcoords(i);
               this.vertex(this.position, Vector2f.getX(texcoords), Vector2f.getY(texcoords), trailColor, this.normal, otherAxis);
            }
         }
      }
   }

   void part(ModelPart rootPart, MatrixStack matrices, RenderLayer renderLayer, @Nullable Sprite sprite, int tintedColor) {
      if (this.hand != null && this.texture(renderLayer)) {
         this.walk(rootPart, matrices, sprite, trailColor(sprite != null ? TrailColor.of(sprite) : 0, tintedColor));
      }
   }

   void shape(Entry matrice, RenderLayer renderLayer, Custom customRenderer) {
      if (this.hand != null && renderLayer.getDrawMode() == DrawMode.QUADS && this.texture(renderLayer)) {
         customRenderer.render(matrice, this.shapes);
         this.shapes.flush();
      }
   }

   private static int trailColor(int tint, int tintLayer) {
      return tint == 0 ? tintLayer & 16777215 | -2147483648 : TrailColor.multiply(0xFF000000 | tint, tintLayer) | 0xFF000000;
   }

   private void walk(ModelPart rootPart, MatrixStack matrices, @Nullable Sprite sprite, int trailColor) {
      if (rootPart.visible) {
         ModelPartAccessorMixin modelPartAccessorMixin = (ModelPartAccessorMixin)(Object)rootPart;
         matrices.push();
         rootPart.applyTransform(matrices);
         if (!rootPart.hidden) {
            Entry matrice = matrices.peek();
            Matrix4f positionMatrix = matrice.getPositionMatrix();

            for (Cuboid kothv$cube : modelPartAccessorMixin.kothv$cubes()) {
               for (Quad side : kothv$cube.sides) {
                  matrice.transformNormal(side.direction(), this.normal);

                  for (Vertex vertice : side.vertices()) {
                     positionMatrix.transformPosition(vertice.worldX(), vertice.worldY(), vertice.worldZ(), this.position);
                     float frameU = vertice.u();
                     float frameV = vertice.v();
                     if (sprite != null) {
                        frameU = sprite.getFrameU(frameU);
                        frameV = sprite.getFrameV(frameV);
                     }

                     this.vertex(this.position, frameU, frameV, trailColor, this.normal, true);
                  }
               }
            }
         }

         for (ModelPart modelPart : modelPartAccessorMixin.kothv$children().values()) {
            this.walk(modelPart, matrices, sprite, trailColor);
         }

         matrices.pop();
      }
   }

   private boolean texture(RenderLayer renderLayer) {
      Texture runTexture = ((RenderLayerAccessorMixin2)renderLayer).kothv$setup().resolveTextures().get("Sampler0");
      if (runTexture == null) {
         return false;
      } else {
         if (this.runTexture == null || this.runHand != this.hand || this.runSweeps != this.sweeps || this.runTexture.textureView() != runTexture.textureView()) {
            this.endRun();
            this.runTexture = runTexture;
            this.runHand = this.hand;
            this.runSweeps = this.sweeps;
            this.runFirst = this.vertices;
         }

         return true;
      }
   }

   private void endRun() {
      if (this.runTexture != null && this.runHand != null && this.vertices > this.runFirst) {
         this.runs.add(new HandGeometry.DrawRun(this.runHand, this.runTexture, this.runFirst, this.vertices - this.runFirst, this.runSweeps));
      }

      this.runTexture = null;
      this.runHand = null;
   }

   private void vertex(Vector3f position, float x, float y, int trailColor, Vector3f normal, boolean otherAxis) {
      if (this.vertices == this.colors.length) {
         this.colors = Arrays.copyOf(this.colors, this.colors.length * 2);
         this.data = Arrays.copyOf(this.data, this.data.length * 2);
         this.outline = Arrays.copyOf(this.outline, this.outline.length * 2);
      }

      this.outline[this.vertices] = otherAxis;
      int vertices = this.vertices * 8;
      this.data[vertices] = position.x;
      this.data[vertices + 1] = position.y;
      this.data[vertices + 2] = position.z;
      this.data[vertices + 3] = x;
      this.data[vertices + 4] = y;
      this.data[vertices + 5] = normal.x;
      this.data[vertices + 6] = normal.y;
      this.data[vertices + 7] = normal.z;
      this.colors[this.vertices] = trailColor;
      this.vertices++;
   }

   int hull(Hand hand, Matrix4f mul, float textureWidth, float textureHeight, float[] scratch) {
      int count = 0;
      float[] hullScratch = this.scratch(this.vertices * 2);
      Vector4f vector4f = new Vector4f();

      for (HandGeometry.DrawRun run : this.runs()) {
         if (run.hand == hand) {
            for (int i = run.first; i < run.first + run.count; i++) {
               if (this.outline[i]) {
                  int offset = i * 8;
                  mul.transform(vector4f.set(this.data[offset], this.data[offset + 1], this.data[offset + 2], 1.0F));
                  if (!(vector4f.w <= 1.0E-4F)) {
                     hullScratch[count * 2] = (vector4f.x / vector4f.w * 0.5F + 0.5F) * textureWidth;
                     hullScratch[count * 2 + 1] = (0.5F - vector4f.y / vector4f.w * 0.5F) * textureHeight;
                     count++;
                  }
               }
            }
         }
      }

      return count < 3 ? 0 : convexHull(hullScratch, count, scratch);
   }

   private float[] scratch(int vertices) {
      if (this.scratch.length < vertices) {
         this.scratch = new float[Math.max(vertices, this.scratch.length * 2)];
      }

      return this.scratch;
   }

   static int convexHull(float[] convexHullScratch, int count, float[] scratch) {
      Integer[] numbers = new Integer[count];

      for (int i = 0; i < count; i++) {
         numbers[i] = i;
      }

      Arrays.sort(
         numbers,
         (a, b) -> convexHullScratch[a * 2] != convexHullScratch[b * 2]
            ? Float.compare(convexHullScratch[a * 2], convexHullScratch[b * 2])
            : Float.compare(convexHullScratch[a * 2 + 1], convexHullScratch[b * 2 + 1])
      );
      int[] hull = new int[count * 2];
      int maxIndex = 0;

      for (int j = 0; j < count; j++) {
         int point = numbers[j];

         while (maxIndex >= 2 && cross(convexHullScratch, hull[maxIndex - 2], hull[maxIndex - 1], point) <= 0.0F) {
            maxIndex--;
         }

         hull[maxIndex++] = point;
      }

      int length = count - 2;

      for (int index = maxIndex + 1; length >= 0; length--) {
         int other = numbers[length];

         while (maxIndex >= index && cross(convexHullScratch, hull[maxIndex - 2], hull[maxIndex - 1], other) <= 0.0F) {
            maxIndex--;
         }

         hull[maxIndex++] = other;
      }

      length = Math.min(maxIndex - 1, scratch.length / 2);

      for (int k = 0; k < length; k++) {
         scratch[k * 2] = convexHullScratch[hull[k] * 2];
         scratch[k * 2 + 1] = convexHullScratch[hull[k] * 2 + 1];
      }

      return length;
   }

   private static float cross(float[] scratch, int a, int b, int point) {
      return (scratch[b * 2] - scratch[a * 2]) * (scratch[point * 2 + 1] - scratch[a * 2 + 1])
         - (scratch[b * 2 + 1] - scratch[a * 2 + 1]) * (scratch[point * 2] - scratch[a * 2]);
   }

   boolean bounds(Hand hand, float[] box) {
      boolean bounds = false;
      box[0] = box[1] = box[2] = Float.POSITIVE_INFINITY;
      box[3] = box[4] = box[5] = Float.NEGATIVE_INFINITY;

      for (HandGeometry.DrawRun run : this.runs()) {
         if (run.hand == hand && run.sweeps) {
            for (int j = run.first; j < run.first + run.count; j++) {
               int a = j * 8;

               for (int i = 0; i < 3; i++) {
                  box[i] = Math.min(box[i], this.data[a + i]);
                  box[i + 3] = Math.max(box[i + 3], this.data[a + i]);
               }

               bounds = true;
            }
         }
      }

      return bounds;
   }

   private final class CapturingVertexConsumer implements VertexConsumer {
      private boolean open;
      private float x;
      private float y;
      private float z;
      private float u;
      private float v;
      private float nx;
      private float ny = 1.0F;
      private float nz;
      private int color = -1;
      private final Vector3f at = new Vector3f();
      private final Vector3f facing = new Vector3f();

      public VertexConsumer vertex(float x, float y, float z) {
         this.flush();
         this.open = true;
         this.x = x;
         this.y = y;
         this.z = z;
         this.u = this.v = this.nx = this.nz = 0.0F;
         this.ny = 1.0F;
         this.color = -1;
         return this;
      }

      public VertexConsumer color(int red, int green, int blue, int alpha) {
         this.color = alpha << 24 | red << 16 | green << 8 | blue;
         return this;
      }

      public VertexConsumer color(int argb) {
         this.color = argb;
         return this;
      }

      public VertexConsumer texture(float u, float v) {
         this.u = u;
         this.v = v;
         return this;
      }

      public VertexConsumer overlay(int u, int v) {
         return this;
      }

      public VertexConsumer light(int u, int v) {
         return this;
      }

      public VertexConsumer normal(float x, float y, float z) {
         this.nx = x;
         this.ny = y;
         this.nz = z;
         return this;
      }

      public VertexConsumer lineWidth(float width) {
         return this;
      }

      void flush() {
         if (this.open) {
            this.open = false;
            HandGeometry.this.vertex(
               this.at.set(this.x, this.y, this.z), this.u, this.v, this.color & 16777215 | -2147483648, this.facing.set(this.nx, this.ny, this.nz), true
            );
         }
      }
   }

   record DrawRun(Hand hand, Texture texture, int first, int count, boolean sweeps) {
   }
}
