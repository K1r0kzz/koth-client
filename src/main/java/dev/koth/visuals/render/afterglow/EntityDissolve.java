package dev.koth.visuals.render.afterglow;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.koth.visuals.mixin.ModelPartAccessorMixin;
import dev.koth.visuals.mixin.RenderLayerAccessorMixin2;
import dev.koth.visuals.mixin.RenderPipelineLocationMixin;
import dev.koth.visuals.mixin.RenderSetupAccessorMixin;
import dev.koth.visuals.render.RenderPipelines;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import net.minecraft.client.model.ModelPart.Quad;
import net.minecraft.client.model.ModelPart.Vertex;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.TextureTransform;
import net.minecraft.client.render.RenderSetup.Builder;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState.ShadowPiece;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;

final class EntityDissolve {
   private static final RenderLayer HIDDEN = of("kothgfx_afterglow_hidden", RenderSetup.builder(RenderPipelines.AFTERGLOW).build());
   static final int MAX_QUADS = 384;
   private static final int QUAD_FLOATS = 16;
   final LivingEntity entity;
   final int seed;
   final MoteStyle style;
   float age;
   float duration;
   float progress;
   float front;
   float charge;
   float flash;
   @Nullable
   EntityRenderState state;
   boolean ghost;
   boolean preview;
   float bottom;
   float height = 1.8F;
   float yaw;
   float flip;
   double feetX;
   double feetY;
   double feetZ;
   float originX;
   float originY;
   float originZ;
   final float[] quads = new float[6144];
   int quadCount;
   float area;
   private long capturedFrame = -1L;
   private float lowest;
   private float highest;
   private final float[] body = new float[3];
   private final float[] corners = new float[12];
   private final Vector3f vertex = new Vector3f();
   @Nullable
   float[] sparks;
   int sparkCount;
   int released;
   private final Map<RenderLayer, RenderLayer> types = new IdentityHashMap<>();
   private final TextureTransform transform = new TextureTransform("kothgfx_afterglow", this::matrix);

   EntityDissolve(LivingEntity entity, int seed, MoteStyle style) {
      this.entity = entity;
      this.seed = seed;
      this.style = style;
   }

   boolean finished() {
      return this.progress >= 1.0F;
   }

   private Matrix4f matrix() {
      return new Matrix4f(
         this.originX,
         this.originY,
         this.originZ,
         this.front,
         this.height,
         this.yaw,
         this.flip,
         this.seed,
         AfterglowManager.packedFirst(),
         AfterglowManager.packedSecond(),
         AfterglowManager.packedAccent(),
         AfterglowManager.glow(),
         this.charge,
         this.flash,
         this.bottom,
         0.0F
      );
   }

   private static RenderLayer of(String name, RenderSetup setup) {
      try {
         java.lang.reflect.Method declaredMethod = RenderLayer.class.getDeclaredMethod(net.fabricmc.loader.api.FabricLoader.getInstance().getMappingResolver().mapMethodName("intermediary", "net.minecraft.class_1921", "method_75940", "(Ljava/lang/String;Lnet/minecraft/class_12247;)Lnet/minecraft/class_1921;"), String.class, RenderSetup.class);
         declaredMethod.setAccessible(true);
         return (RenderLayer) declaredMethod.invoke(null, name, setup);
      } catch (ReflectiveOperationException e) {
         throw new RuntimeException(e);
      }
   }

   @Nullable
   RenderLayer swap(RenderLayer layer) {
      RenderLayer cached = this.types.get(layer);
      if (cached == null) {
         cached = this.rebuild(layer);
         this.types.put(layer, cached == null ? HIDDEN : cached);
      }

      return cached == HIDDEN ? null : cached;
   }

   @Nullable
   private RenderLayer rebuild(RenderLayer layer) {
      if (layer.getVertexFormat() != RenderPipelines.AFTERGLOW.getVertexFormat()) {
         return null;
      } else {
         RenderSetupAccessorMixin kothv$setup = (RenderSetupAccessorMixin)(Object)((RenderLayerAccessorMixin2)layer).kothv$setup();
         Object kothv$texture = kothv$setup.kothv$textures().get("Sampler0");
         if (kothv$texture == null) {
            return null;
         } else {
            Identifier kothv$location = ((RenderPipelineLocationMixin)kothv$texture).kothv$location();
            RenderPipeline sourcePipeline = layer.getRenderPipeline();
            RenderPipeline pipeline;
            if (sourcePipeline.getBlendFunction().isEmpty()) {
               pipeline = RenderPipelines.AFTERGLOW;
            } else {
               if (!(sourcePipeline.getBlendFunction().get()).equals(BlendFunction.TRANSLUCENT)) {
                  return null;
               }

               pipeline = sourcePipeline.getShaderDefines().flags().contains("EMISSIVE") ? RenderPipelines.AFTERGLOW_EMISSIVE : RenderPipelines.AFTERGLOW_TRANSLUCENT;
            }

            Builder builder = RenderSetup.builder(pipeline)
               .texture("Sampler0", kothv$location)
               .textureTransform(this.transform)
               .layeringTransform(kothv$setup.kothv$layeringTransform());
            if (pipeline != RenderPipelines.AFTERGLOW_EMISSIVE) {
               builder.useLightmap();
            }

            if (kothv$setup.kothv$sortOnUpload()) {
               builder.translucent();
            }

            return of("kothgfx_afterglow", builder.build());
         }
      }
   }

   List<ShadowPiece> shadow(List<ShadowPiece> shadowPieces) {
      float fade = 1.0F - AfterglowManager.smoothstep(0.1F, 0.75F, this.progress);
      return fade >= 1.0F
         ? shadowPieces
         : shadowPieces.stream()
            .map(piece -> new ShadowPiece(piece.relativeX(), piece.relativeY(), piece.relativeZ(), piece.shapeBelow(), piece.alpha() * fade))
            .toList();
   }

   <S> void capture(Model<? super S> model, S value, MatrixStack matrices, long frame) {
      if (this.capturedFrame != frame) {
         this.capturedFrame = frame;
         this.quadCount = 0;
         this.area = 0.0F;
         this.lowest = Float.POSITIVE_INFINITY;
         this.highest = Float.NEGATIVE_INFINITY;
      }

      if (this.quadCount < 384) {
         model.setAngles(value);
         this.walk(model.getRootPart(), matrices);
      }
   }

   private void walk(ModelPart rootPart, MatrixStack matrices) {
      ModelPartAccessorMixin modelPartAccessorMixin = (ModelPartAccessorMixin)(Object)rootPart;
      List<Cuboid> kothv$cubes = modelPartAccessorMixin.kothv$cubes();
      Map<String, ModelPart> kothv$children = modelPartAccessorMixin.kothv$children();
      if (rootPart.visible && (!kothv$cubes.isEmpty() || !kothv$children.isEmpty())) {
         matrices.push();
         rootPart.applyTransform(matrices);
         if (!rootPart.hidden) {
            Matrix4f positionMatrix = matrices.peek().getPositionMatrix();

            for (Cuboid kothv$cube : kothv$cubes) {
               for (Quad side : kothv$cube.sides) {
                  Vertex[] vertices = side.vertices();

                  for (int i = 0; i < 4; i++) {
                     positionMatrix.transformPosition(vertices[i].worldX(), vertices[i].worldY(), vertices[i].worldZ(), this.vertex);
                     this.corners[i * 3] = this.vertex.x - this.originX;
                     this.corners[i * 3 + 1] = this.vertex.y - this.originY;
                     this.corners[i * 3 + 2] = this.vertex.z - this.originZ;
                  }

                  this.quad();
               }
            }
         }

         for (ModelPart child : kothv$children.values()) {
            this.walk(child, matrices);
         }

         matrices.pop();
      }
   }

   private void quad() {
      if (this.quadCount < 384) {
         float[] cornerData = this.corners;
         float edge1X = cornerData[3] - cornerData[0];
         float edge1Y = cornerData[4] - cornerData[1];
         float edge1Z = cornerData[5] - cornerData[2];
         float edge2X = cornerData[9] - cornerData[0];
         float edge2Y = cornerData[10] - cornerData[1];
         float edge2Z = cornerData[11] - cornerData[2];
         float normalX = edge1Y * edge2Z - edge1Z * edge2Y;
         float normalY = edge1Z * edge2X - edge1X * edge2Z;
         float normalZ = edge1X * edge2Y - edge1Y * edge2X;
         float length = (float)Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
         if (!(length < 1.0E-5F)) {
            int base = this.quadCount++ * 16;
            System.arraycopy(cornerData, 0, this.quads, base, 12);
            this.quads[base + 12] = normalX / length;
            this.quads[base + 13] = normalY / length;
            this.quads[base + 14] = normalZ / length;
            this.quads[base + 15] = length;
            this.area += length;

            for (int offset = 0; offset < 12; offset += 3) {
               DissolveMath.toBody(cornerData[offset], cornerData[offset + 1], cornerData[offset + 2], this.yaw, this.flip, this.body);
               this.lowest = Math.min(this.lowest, this.body[1]);
               this.highest = Math.max(this.highest, this.body[1]);
            }

            this.bottom = this.lowest;
            this.height = Math.max(this.highest - this.lowest, 0.2F);
         }
      }
   }

   void plan(int count, Random random) {
      float[] sparkData = new float[count * 4];
      long[] sortKeys = new long[count];
      float jitter = 0.12F;

      for (int i = 0; i < count; i++) {
         int quadIndex = this.pick(random.nextFloat() * this.area);
         float nextFloat = random.nextFloat();
         float spark = random.nextFloat();
         this.point(quadIndex, nextFloat, spark, this.vertex);
         DissolveMath.toBody(this.vertex.x, this.vertex.y, this.vertex.z, this.yaw, this.flip, this.body);
         float fieldValue = DissolveMath.field(this.body[0], this.body[1], this.body[2], this.bottom, this.height, this.seed) * (1.0F - jitter)
            + random.nextFloat() * jitter;
         sparkData[i * 4] = quadIndex;
         sparkData[i * 4 + 1] = nextFloat;
         sparkData[i * 4 + 2] = spark;
         sparkData[i * 4 + 3] = fieldValue;
         sortKeys[i] = (long)Float.floatToRawIntBits(fieldValue) << 32 | i;
      }

      Arrays.sort(sortKeys);
      this.sparks = new float[count * 4];

      for (int j = 0; j < count; j++) {
         System.arraycopy(sparkData, (int)sortKeys[j] * 4, this.sparks, j * 4, 4);
      }

      this.sparkCount = count;
   }

   private int pick(float target) {
      for (int i = 0; i < this.quadCount; i++) {
         target -= this.quadArea(i);
         if (target <= 0.0F) {
            return i;
         }
      }

      return this.quadCount - 1;
   }

   void point(int quadIndex, float spark, float pointSpark, Vector3f vector3f) {
      float otherSpark = (1.0F - spark) * (1.0F - pointSpark);
      float nextSpark = spark * (1.0F - pointSpark);
      float localSpark = spark * pointSpark;
      float secondSpark = (1.0F - spark) * pointSpark;
      int base = quadIndex * 16;
      float[] quadData = this.quads;
      vector3f.set(
         quadData[base] * otherSpark + quadData[base + 3] * nextSpark + quadData[base + 6] * localSpark + quadData[base + 9] * secondSpark,
         quadData[base + 1] * otherSpark + quadData[base + 4] * nextSpark + quadData[base + 7] * localSpark + quadData[base + 10] * secondSpark,
         quadData[base + 2] * otherSpark + quadData[base + 5] * nextSpark + quadData[base + 8] * localSpark + quadData[base + 11] * secondSpark
      );
   }

   float normal(int quadIndex, int component) {
      return this.quads[quadIndex * 16 + 12 + component];
   }

   float quadArea(int quadIndex) {
      return this.quads[quadIndex * 16 + 15];
   }
}
