package dev.koth.visuals.profile;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.ColorUtil;
import dev.koth.visuals.module.impl.cosmetics.skins3d.Skins3DRenderer;
import dev.koth.visuals.module.impl.cosmetics.skins3d.VoxelModel;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo.TextureAsset;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class AvatarRenderer {
   private static final int STRIDE = VertexFormats.POSITION_TEXTURE_COLOR_NORMAL.getVertexSize();
   private static final int UNIFORM_BYTES = 160;
   public static final int EXTRA_VERTICES = 40000;
   private static final int MAX_VERTICES = 520468;
   public static final float HEIGHT = 32.5F;
   private static final RenderPipeline PIPELINE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/profile_avatar"))
      .withVertexShader(KothBase.id("core/profile_avatar"))
      .withFragmentShader(KothBase.id("core/profile_avatar"))
      .withUniform("ProfileAvatar", UniformType.UNIFORM_BUFFER)
      .withUniform("KothTheme", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthWrite(true)
      .withCull(false)
      .withoutBlend()
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, DrawMode.TRIANGLES)
      .build();
   @Nullable
   private static SimpleFramebuffer target;
   @Nullable
   private static GpuBuffer vertexBuffer;
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static ByteBuffer vertices;
   @Nullable
   private static ByteBuffer staging;
   @Nullable
   private static String lastError;
   private static final Matrix4f PROJECTION = new Matrix4f();
   private static final Matrix4f VIEW = new Matrix4f();
   private static final Matrix4f VIEW_PROJECTION = new Matrix4f();
   private static final Matrix4f ROOT = new Matrix4f();
   private static final Matrix4f PART = new Matrix4f();
   private static final Matrix4f BODY = new Matrix4f();
   private static final Vector4f CLIP = new Vector4f();
   private static float lastX;
   private static float lastY;
   private static float lastW;
   private static float lastH;
   private static boolean drawnOnce;
   private static final Vector3f P = new Vector3f();
   private static final Vector3f N = new Vector3f();
   private static final float[] CORNERS = new float[24];

   private AvatarRenderer() {
   }

   public static boolean draw(
      Canvas canvas,
      SkinTextures skin,
      AvatarRenderer.StagePose pose,
      float x,
      float y,
      float width,
      float stageH,
      float modelScale,
      float footerHeight,
      float clamp,
      float update,
      float time
   ) {
      return draw(canvas, skin, pose, x, y, width, stageH, modelScale, footerHeight, clamp, update, time, null);
   }

   public static boolean toCanvas(float pointX, float pointY, float pointZ, float[] screen) {
      if (!drawnOnce) {
         return false;
      } else {
         BODY.transformPosition(P.set(pointX, pointY, pointZ));
         CLIP.set(P.x, P.y, P.z, 1.0F);
         VIEW_PROJECTION.transform(CLIP);
         if (CLIP.w <= 1.0E-4F) {
            return false;
         } else {
            screen[0] = lastX + (CLIP.x / CLIP.w * 0.5F + 0.5F) * lastW;
            screen[1] = lastY + (0.5F - CLIP.y / CLIP.w * 0.5F) * lastH;
            return true;
         }
      }
   }

   public static boolean draw(
      Canvas canvas,
      SkinTextures skin,
      AvatarRenderer.StagePose pose,
      float x,
      float y,
      float width,
      float stageH,
      float scale,
      float bottomInset,
      float clamp,
      float stageHover,
      float time,
      @Nullable AvatarRenderer.MeshDrawer meshDrawer
   ) {
      if (!(width <= 1.0F) && !(stageH <= 1.0F) && !(scale <= 0.0F) && !(canvas.alpha() <= 0.004F)) {
         GpuTextureView view = SkinHelper.view(skin.body().texturePath());
         if (view == null) {
            return false;
         } else {
            TextureAsset textureAsset = skin.cape();
            GpuTextureView gpuTextureView = textureAsset == null ? null : SkinHelper.view(textureAsset.texturePath());

            try {
               GpuDevice device = RenderSystem.getDevice();
               if (!device.precompilePipeline(PIPELINE).isValid()) {
                  return false;
               } else {
                  float distance = (float)Math.hypot(canvas.transform().m00(), canvas.transform().m01());
                  float drawDistance = (float)Math.hypot(canvas.transform().m10(), canvas.transform().m11());
                  float maxTextureSize = Math.min(4096, device.getMaxTextureSize());
                  float drawMaxTextureSize = Math.min(Math.max(0.5F, 2.0F * canvas.pixelScale() * Math.max(distance, drawDistance)), Math.min(maxTextureSize / width, maxTextureSize / stageH));
                  int drawWidth = Math.max(1, Math.round(width * drawMaxTextureSize));
                  int height = Math.max(1, Math.round(stageH * drawMaxTextureSize));
                  ensureResources(drawWidth, height);
                  ByteBuffer byteBuffer = vertices;
                  byteBuffer.clear();
                  int count = mesh(byteBuffer, pose, skin.model() == PlayerSkinType.SLIM, Skins3DRenderer.layers(skin));
                  int cape = gpuTextureView != null ? cape(byteBuffer, pose) : 0;
                  int mesh = meshDrawer != null ? meshDrawer.mesh(byteBuffer, BODY) : 0;
                  byteBuffer.flip();
                  CommandEncoder commandEncoder = device.createCommandEncoder();
                  commandEncoder.writeToBuffer(vertexBuffer.slice(0L, byteBuffer.remaining()), byteBuffer);
                  camera(width, stageH, scale, bottomInset);
                  float drawClamp = clamp >= 0.999F ? 1000.0F : -3.0F + clamp * 38.5F;
                  int themeTint = ClientBridge.themeTint(-4357889);
                  Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
                     .putMat4f(VIEW_PROJECTION)
                     .putMat4f(VIEW)
                     .putVec4(drawClamp, 3.2F, time, stageHover)
                     .putVec4(0.74F * ColorUtil.red(themeTint) / 189.0F, 0.5F * ColorUtil.green(themeTint) / 128.0F, 1.0F * ColorUtil.blue(themeTint) / 255.0F, 0.5F);
                  commandEncoder.writeToBuffer(uniforms.slice(), putVec.get());
                  GpuBuffer themeUniforms = ClientBridge.themeUniforms();
                  GpuSampler pixels = SkinHelper.pixels();
                  RenderPass renderPass = commandEncoder.createRenderPass(
                     () -> "KOTH profile avatar", target.getColorAttachmentView(), OptionalInt.of(0), target.getDepthAttachmentView(), OptionalDouble.of(1.0)
                  );

                  try {
                     renderPass.setPipeline(PIPELINE);
                     renderPass.setUniform("ProfileAvatar", uniforms);
                     renderPass.setUniform("KothTheme", themeUniforms);
                     renderPass.setVertexBuffer(0, vertexBuffer);
                     renderPass.bindTexture("Sampler0", view, pixels);
                     renderPass.draw(0, count);
                     if (cape > 0) {
                        renderPass.bindTexture("Sampler0", gpuTextureView, SkinHelper.capeSampler(skin));
                        renderPass.draw(count, cape);
                     }

                     if (mesh > 0) {
                        meshDrawer.draw(renderPass, count + cape);
                     }
                  } catch (Throwable error) {
                     if (renderPass != null) {
                        try {
                           renderPass.close();
                        } catch (Throwable drawError) {
                           error.addSuppressed(drawError);
                        }
                     }

                     throw error;
                  }

                  if (renderPass != null) {
                     renderPass.close();
                  }

                  lastX = x;
                  lastY = y;
                  lastW = width;
                  lastH = stageH;
                  drawnOnce = true;
                  canvas.image(
                     target.getColorAttachmentView(),
                     RenderSystem.getSamplerCache().get(FilterMode.LINEAR),
                     true,
                     x,
                     y,
                     width,
                     stageH,
                     0.0F,
                     1.0F,
                     1.0F,
                     0.0F,
                     0.0F,
                     -1
                  );
                  lastError = null;
                  return true;
               }
            } catch (RuntimeException exception) {
               if (!exception.toString().equals(lastError)) {
                  KothBase.LOGGER.error("KOTH profile avatar could not render", exception);
               }

               lastError = exception.toString();
               return false;
            }
         }
      } else {
         return false;
      }
   }

   private static void camera(float width, float stageH, float scale, float bottomInset) {
      float perspective = (float)Math.toRadians(16.0);
      float cameraStageH = stageH / scale;
      float height = cameraStageH / (2.0F * (float)Math.tan(perspective / 2.0F));
      float deltaStageH = (stageH / 2.0F - bottomInset) / scale;
      float pitch = (float)Math.toRadians(7.0);
      PROJECTION.setPerspective(perspective, width / stageH, Math.max(1.0F, height - 60.0F), height + 60.0F);
      VIEW.setLookAt(0.0F, deltaStageH + height * (float)Math.sin(pitch), height * (float)Math.cos(pitch), 0.0F, deltaStageH, 0.0F, 0.0F, 1.0F, 0.0F);
      PROJECTION.mul(VIEW, VIEW_PROJECTION);
   }

   private static int mesh(ByteBuffer byteBuffer, AvatarRenderer.StagePose pose, boolean sameModel, @Nullable VoxelModel.ModelLayers layers) {
      float yourHeight = Skins3DRenderer.yourHeight();
      ROOT.identity().translate(0.0F, 24.0F * yourHeight + pose.lift, 0.0F).rotateY(pose.yaw).scale(yourHeight, -yourHeight, -yourHeight);
      float time = pose.time * 20.0F;
      float cos = (float)Math.cos(time * 0.09F) * 0.05F + 0.05F;
      float sin = (float)Math.sin(time * 0.067F) * 0.05F;
      float progress = smooth(pose.wave);
      float meshSin = 2.55F + 0.32F * (float)Math.sin(pose.time * 9.5F);
      int totalBox = 0;
      boolean noLayers = layers == null || !layers.fullModel;
      float[][] pivots = noLayers ? VoxelModel.PIVOT : layers.pivots;
      boolean hasLayers = layers != null && layers.rigidHead;
      part(pivots[0][0], pivots[0][1], pivots[0][2], hasLayers ? 0.0F : pose.headPitch, hasLayers ? 0.0F : pose.headYaw, 0.0F);
      Skins3DRenderer.build(PART, 0);
      if (noLayers) {
         totalBox += box(byteBuffer, -4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, 0, 0, 0.0F, 64.0F, 64.0F, 0);
      }

      totalBox += outer(byteBuffer, layers, 0, -4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, 32, 0, 0.5F);
      part(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
      Skins3DRenderer.build(PART, 1);
      BODY.set(PART);
      if (noLayers) {
         totalBox += box(byteBuffer, -4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, 16, 16, 0.0F, 64.0F, 64.0F, 0);
      }

      totalBox += outer(byteBuffer, layers, 1, -4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, 16, 32, 0.25F);
      float armWidth = sameModel ? 3.0F : 4.0F;
      part(pivots[2][0] * Skins3DRenderer.armSpread(), pivots[2][1], pivots[2][2], lerp(sin, -0.25F, progress), 0.0F, lerp(cos, meshSin, progress));
      if (noLayers) {
         totalBox += box(byteBuffer, sameModel ? -2.0F : -3.0F, -2.0F, -2.0F, armWidth, 12.0F, 4.0F, 40, 16, 0.0F, 64.0F, 64.0F, 0);
      }

      totalBox += outer(byteBuffer, layers, 2, sameModel ? -2.0F : -3.0F, -2.0F, -2.0F, armWidth, 12.0F, 4.0F, 40, 32, 0.25F);
      part(pivots[3][0] * Skins3DRenderer.armSpread(), pivots[3][1], pivots[3][2], -sin, 0.0F, -cos);
      if (noLayers) {
         totalBox += box(byteBuffer, -1.0F, -2.0F, -2.0F, armWidth, 12.0F, 4.0F, 32, 48, 0.0F, 64.0F, 64.0F, 0);
      }

      totalBox += outer(byteBuffer, layers, 3, -1.0F, -2.0F, -2.0F, armWidth, 12.0F, 4.0F, 48, 48, 0.25F);
      part(pivots[4][0] * Skins3DRenderer.bodyWidth(), pivots[4][1], pivots[4][2], 0.0F, 0.0F, 0.0F);
      Skins3DRenderer.build(PART, 4);
      if (noLayers) {
         totalBox += box(byteBuffer, -2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, 0, 16, 0.0F, 64.0F, 64.0F, 0);
      }

      totalBox += outer(byteBuffer, layers, 4, -2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, 0, 32, 0.25F);
      part(pivots[5][0] * Skins3DRenderer.bodyWidth(), pivots[5][1], pivots[5][2], 0.0F, 0.0F, 0.0F);
      Skins3DRenderer.build(PART, 5);
      if (noLayers) {
         totalBox += box(byteBuffer, -2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, 16, 48, 0.0F, 64.0F, 64.0F, 0);
      }

      return totalBox + outer(byteBuffer, layers, 5, -2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, 0, 48, 0.25F);
   }

   private static int outer(
      ByteBuffer byteBuffer,
      @Nullable VoxelModel.ModelLayers layers,
      int layerIndex,
      float x,
      float y,
      float z,
      float sizeX,
      float sizeY,
      float sizeZ,
      int textureU,
      int textureV,
      float amount
   ) {
      return layers == null
         ? box(byteBuffer, x, y, z, sizeX, sizeY, sizeZ, textureU, textureV, amount, 64.0F, 64.0F, 1)
         : Skins3DRenderer.triangles(byteBuffer, layers.layers[layerIndex], PART);
   }

   private static int cape(ByteBuffer byteBuffer, AvatarRenderer.StagePose pose) {
      PART.set(ROOT);
      Skins3DRenderer.build(PART, 1);
      PART.translate(0.0F, 0.0F, 2.0F).rotateX((float)Math.toRadians(pose.capeLean)).rotateY((float) Math.PI);
      return box(byteBuffer, -5.0F, 0.0F, -1.0F, 10.0F, 16.0F, 1.0F, 0, 0, 0.0F, 64.0F, 32.0F, 0);
   }

   private static void part(float armSpread, float y, float z, float roll, float headYaw, float progress) {
      PART.set(ROOT).translate(armSpread, y, z).rotateZYX(progress, headYaw, roll);
   }

   private static int box(
      ByteBuffer byteBuffer,
      float x,
      float y,
      float z,
      float sizeX,
      float sizeY,
      float sizeZ,
      int textureU,
      int textureV,
      float inflate,
      float atlasWidth,
      float atlasHeight,
      int number
   ) {
      float minX = x - inflate;
      float minY = y - inflate;
      float minZ = z - inflate;
      float maxX = x + sizeX + inflate;
      float maxY = y + sizeY + inflate;
      float maxZ = z + sizeZ + inflate;
      float[] corners = CORNERS;
      set(corners, 0, minX, minY, minZ);
      set(corners, 1, maxX, minY, minZ);
      set(corners, 2, maxX, maxY, minZ);
      set(corners, 3, minX, maxY, minZ);
      set(corners, 4, minX, minY, maxZ);
      set(corners, 5, maxX, minY, maxZ);
      set(corners, 6, maxX, maxY, maxZ);
      set(corners, 7, minX, maxY, maxZ);
      float startU = textureU;
      float endU = textureU + sizeZ;
      float thirdU = textureU + sizeZ + sizeX;
      float fourthU = textureU + sizeZ + sizeX + sizeX;
      float fifthU = textureU + sizeZ + sizeX + sizeZ;
      float sixthU = textureU + sizeZ + sizeX + sizeZ + sizeX;
      float startV = textureV;
      float endV = textureV + sizeZ;
      float thirdV = textureV + sizeZ + sizeY;
      int totalFace = 0;
      totalFace += face(byteBuffer, 5, 4, 0, 1, endU, startV, thirdU, endV, 0.0F, -1.0F, 0.0F, atlasWidth, atlasHeight, number);
      totalFace += face(byteBuffer, 2, 3, 7, 6, thirdU, endV, fourthU, startV, 0.0F, 1.0F, 0.0F, atlasWidth, atlasHeight, number);
      totalFace += face(byteBuffer, 0, 4, 7, 3, startU, endV, endU, thirdV, -1.0F, 0.0F, 0.0F, atlasWidth, atlasHeight, number);
      totalFace += face(byteBuffer, 1, 0, 3, 2, endU, endV, thirdU, thirdV, 0.0F, 0.0F, -1.0F, atlasWidth, atlasHeight, number);
      totalFace += face(byteBuffer, 5, 1, 2, 6, thirdU, endV, fifthU, thirdV, 1.0F, 0.0F, 0.0F, atlasWidth, atlasHeight, number);
      return totalFace + face(byteBuffer, 4, 5, 6, 7, fifthU, endV, sixthU, thirdV, 0.0F, 0.0F, 1.0F, atlasWidth, atlasHeight, number);
   }

   private static int face(
      ByteBuffer byteBuffer,
      int corner,
      int faceCorner,
      int otherCorner,
      int nextCorner,
      float startU,
      float startV,
      float endU,
      float endV,
      float normalX,
      float normalY,
      float normalZ,
      float atlasWidth,
      float atlasHeight,
      int number
   ) {
      PART.transformDirection(N.set(normalX, normalY, normalZ)).normalize();
      vertex(byteBuffer, corner, endU / atlasWidth, startV / atlasHeight, number);
      vertex(byteBuffer, faceCorner, startU / atlasWidth, startV / atlasHeight, number);
      vertex(byteBuffer, otherCorner, startU / atlasWidth, endV / atlasHeight, number);
      vertex(byteBuffer, corner, endU / atlasWidth, startV / atlasHeight, number);
      vertex(byteBuffer, otherCorner, startU / atlasWidth, endV / atlasHeight, number);
      vertex(byteBuffer, nextCorner, endU / atlasWidth, endV / atlasHeight, number);
      return 6;
   }

   private static void vertex(ByteBuffer byteBuffer, int corner, float u, float v, int shade) {
      PART.transformPosition(P.set(CORNERS[corner * 3], CORNERS[corner * 3 + 1], CORNERS[corner * 3 + 2]));
      byteBuffer.putFloat(P.x).putFloat(P.y).putFloat(P.z);
      byteBuffer.putFloat(u).putFloat(v);
      byteBuffer.put((byte)-1).put((byte)-1).put((byte)-1).put((byte)(shade == 0 ? 0 : 255));
      byteBuffer.put((byte)Math.round(N.x * 127.0F)).put((byte)Math.round(N.y * 127.0F)).put((byte)Math.round(N.z * 127.0F)).put((byte)0);
   }

   private static void set(float[] corners, int corner, float x, float y, float z) {
      corners[corner * 3] = x;
      corners[corner * 3 + 1] = y;
      corners[corner * 3 + 2] = z;
   }

   private static void ensureResources(int width, int height) {
      GpuDevice device = RenderSystem.getDevice();
      if (target == null) {
         target = new SimpleFramebuffer("KOTH profile avatar", width, height, true);
      } else if (target.textureWidth != width || target.textureHeight != height) {
         target.resize(width, height);
      }

      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH profile avatar camera", 136, 160L);
         staging = MemoryUtil.memAlloc(160);
      }

      if (vertices == null) {
         vertices = MemoryUtil.memAlloc(520468 * STRIDE);
         vertexBuffer = device.createBuffer(() -> "KOTH profile avatar mesh", 40, 520468 * STRIDE);
      }
   }

   private static float smooth(float wave) {
      wave = wave < 0.0F ? 0.0F : Math.min(wave, 1.0F);
      return wave * wave * (3.0F - 2.0F * wave);
   }

   private static float lerp(float sin, float to, float progress) {
      return sin + (to - sin) * progress;
   }

   public static final class StagePose {
      public float yaw;
      public float headYaw;
      public float headPitch;
      public float time;
      public float wave;
      public float lift;
      public float capeLean = 6.0F;
   }

   public interface MeshDrawer {
      int mesh(ByteBuffer byteBuffer, Matrix4f matrix4f);

      void draw(RenderPass renderPass, int matrix4f);
   }
}
