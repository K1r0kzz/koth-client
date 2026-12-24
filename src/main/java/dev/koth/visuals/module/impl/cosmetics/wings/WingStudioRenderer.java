package dev.koth.visuals.module.impl.cosmetics.wings;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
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
import dev.koth.visuals.profile.AvatarRenderer;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.ColorUtil;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class WingStudioRenderer implements AvatarRenderer.MeshDrawer {
   private static final int STRIDE = VertexFormats.POSITION_TEXTURE_COLOR_NORMAL.getVertexSize();
   private static final int UNIFORM_BYTES = 160;
   private static final int CARD_VERTICES = 40000;
   private static final int[] TRIANGLES = new int[]{0, 1, 2, 0, 2, 3};
   private static final RenderPipeline SURFACE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/wing_studio"))
      .withVertexShader(KothBase.id("core/wing_studio"))
      .withFragmentShader(KothBase.id("core/wing_studio"))
      .withUniform("ProfileAvatar", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthWrite(true)
      .withCull(false)
      .withoutBlend()
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, DrawMode.TRIANGLES)
      .build();
   private static final RenderPipeline LIGHT = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/wing_studio_glow"))
      .withVertexShader(KothBase.id("core/wing_studio"))
      .withFragmentShader(KothBase.id("core/wing_studio_glow"))
      .withUniform("ProfileAvatar", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthWrite(false)
      .withCull(false)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, DrawMode.TRIANGLES)
      .build();
   private static final SimpleFramebuffer[] CARDS = new SimpleFramebuffer[WingDesign.values().length];
   @Nullable
   private static GpuBuffer cardBuffer;
   @Nullable
   private static GpuBuffer cardUniforms;
   @Nullable
   private static ByteBuffer cardVertices;
   @Nullable
   private static ByteBuffer cardStaging;
   private static final float[][] FRAMES = new float[WingDesign.values().length][];
   @Nullable
   private static String lastError;
   final WingMesh mesh = new WingMesh();
   private final WingPalette palette = new WingPalette();
   private final Vector3f root = new Vector3f();
   private final Vector3f p = new Vector3f();
   private final Vector3f n = new Vector3f();
   private final Matrix4f projection = new Matrix4f();
   private final Matrix4f view = new Matrix4f();
   private final Matrix4f viewProj = new Matrix4f();
   private final Matrix4f model = new Matrix4f();
   private int surfaceVertices;
   private int lightVertices;

   public void build(WingDesign design, WingPose leftPose, WingPose rightPose, float scale, int colour, float glow, float zOffset, float time) {
      this.root.set(1.6F, 2.4F, 2.25F + zOffset);
      this.mesh.build(design, leftPose, rightPose, this.root, scale, this.palette.of(design, colour), glow, time);
   }

   @Override
   public int mesh(ByteBuffer byteBuffer, Matrix4f matrix4f) {
      return WingTextures.ready() && valid() ? this.write(byteBuffer, matrix4f, 40000) : 0;
   }

   @Override
   public void draw(RenderPass renderPass, int firstVertex) {
      GpuTextureView albedoView = WingTextures.albedoView();
      GpuTextureView glowView = WingTextures.glowView();
      GpuSampler sampler = WingTextures.sampler();
      if (albedoView != null && glowView != null && sampler != null && this.surfaceVertices != 0) {
         renderPass.setPipeline(SURFACE);
         renderPass.bindTexture("Sampler0", albedoView, sampler);
         renderPass.draw(firstVertex, this.surfaceVertices);
         if (this.lightVertices > 0) {
            renderPass.setPipeline(LIGHT);
            renderPass.bindTexture("Sampler0", glowView, sampler);
            renderPass.draw(firstVertex + this.surfaceVertices, this.lightVertices);
         }
      }
   }

   public void tip(boolean right, float[] tips, float[] shoulders) {
      int offset = right ? 3 : 0;
      System.arraycopy(this.mesh.tips, offset, tips, 0, 3);
      System.arraycopy(this.mesh.shoulders, offset, shoulders, 0, 3);
   }

   public boolean card(Canvas canvas, WingDesign design, float x, float y, float width, float height, float hover, float time) {
      if (!(width < 2.0F) && !(height < 2.0F) && !(canvas.alpha() <= 0.004F) && WingTextures.ready()) {
         try {
            GpuDevice device = RenderSystem.getDevice();
            if (!valid()) {
               return false;
            } else {
               float[] bounds = frame(design);
               float centerX = (bounds[0] + bounds[2]) / 2.0F;
               float centerY = (bounds[1] + bounds[3]) / 2.0F;
               float aspect = width / height;
               float fov = (float)Math.toRadians(20.0);
               float radius = Math.max((bounds[3] - bounds[1]) / 2.0F, (bounds[2] - bounds[0]) / 2.0F / aspect) * 1.1F;
               float distance = radius / (float)Math.tan(fov / 2.0F);
               float pitch = (float)Math.toRadians(8.0);
               this.model.identity().rotateY((float) Math.PI).scale(1.0F, -1.0F, -1.0F).translate(-centerX, -centerY, -2.75F);
               this.projection.setPerspective(fov, aspect, Math.max(1.0F, distance - 80.0F), distance + 80.0F);
               this.view.setLookAt(0.0F, distance * (float)Math.sin(pitch), distance * (float)Math.cos(pitch), 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F);
               this.projection.mul(this.view, this.viewProj);
               float transformScale = (float)Math.hypot(canvas.transform().m00(), canvas.transform().m01());
               float maxTextureSize = Math.min(2048, device.getMaxTextureSize());
               float resolutionScale = Math.min(Math.max(0.5F, 2.0F * canvas.pixelScale() * transformScale), Math.min(maxTextureSize / width, maxTextureSize / height));
               int pixelWidth = Math.max(1, Math.round(width * resolutionScale));
               int pixelHeight = Math.max(1, Math.round(height * resolutionScale));
               int designIndex = design.ordinal();
               SimpleFramebuffer simpleFramebuffer = CARDS[designIndex];
               if (simpleFramebuffer == null) {
                  simpleFramebuffer = new SimpleFramebuffer("KOTH wing card " + designIndex, pixelWidth, pixelHeight, true);
                  CARDS[designIndex] = simpleFramebuffer;
               } else if (simpleFramebuffer.textureWidth != pixelWidth || simpleFramebuffer.textureHeight != pixelHeight) {
                  simpleFramebuffer.resize(pixelWidth, pixelHeight);
               }

               if (cardBuffer == null) {
                  cardVertices = MemoryUtil.memAlloc(40000 * STRIDE);
                  cardBuffer = device.createBuffer(() -> "KOTH wing cards", 40, 40000 * STRIDE);
                  cardStaging = MemoryUtil.memAlloc(160);
                  cardUniforms = device.createBuffer(() -> "KOTH wing card camera", 136, 160L);
               }

               ByteBuffer byteBuffer = cardVertices;
               byteBuffer.clear();
               int vertexCount = this.write(byteBuffer, this.model, 40000);
               byteBuffer.flip();
               CommandEncoder commandEncoder = device.createCommandEncoder();
               if (vertexCount > 0) {
                  commandEncoder.writeToBuffer(cardBuffer.slice(0L, byteBuffer.remaining()), byteBuffer);
               }

               int colour = ClientBridge.themeTint(-4357889);
               Std140Builder putVec = Std140Builder.intoBuffer(cardStaging.clear())
                  .putMat4f(this.viewProj)
                  .putMat4f(this.view)
                  .putVec4(1000.0F, 3.2F, time, hover)
                  .putVec4(0.74F * ColorUtil.red(colour) / 189.0F, 0.5F * ColorUtil.green(colour) / 128.0F, 1.0F * ColorUtil.blue(colour) / 255.0F, 0.5F);
               commandEncoder.writeToBuffer(cardUniforms.slice(), putVec.get());
               RenderPass renderPass = commandEncoder.createRenderPass(
                  () -> "KOTH wing card", simpleFramebuffer.getColorAttachmentView(), OptionalInt.of(0), simpleFramebuffer.getDepthAttachmentView(), OptionalDouble.of(1.0)
               );

               try {
                  if (vertexCount > 0) {
                     renderPass.setUniform("ProfileAvatar", cardUniforms);
                     renderPass.setVertexBuffer(0, cardBuffer);
                     this.draw(renderPass, 0);
                  }
               } catch (Throwable error) {
                  if (renderPass != null) {
                     try {
                        renderPass.close();
                     } catch (Throwable suppressed) {
                        error.addSuppressed(suppressed);
                     }
                  }

                  throw error;
               }

               if (renderPass != null) {
                  renderPass.close();
               }

               canvas.image(
                  simpleFramebuffer.getColorAttachmentView(),
                  RenderSystem.getSamplerCache().get(FilterMode.LINEAR),
                  true,
                  x,
                  y,
                  width,
                  height,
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
               KothBase.LOGGER.error("KOTH wing card could not render", exception);
            }

            lastError = exception.toString();
            return false;
         }
      } else {
         return false;
      }
   }

   static float[] frame(WingDesign design) {
      float[] bounds = FRAMES[design.ordinal()];
      if (bounds != null) {
         return bounds;
      } else {
         WingRig wingRig = new WingRig();
         WingRig.FlightInput flightInput = new WingRig.FlightInput();
         flightInput.restOpen = true;
         flightInput.kind = design.kind;
         flightInput.dt = 0.016666668F;

         for (int i = 0; i < 240; i++) {
            wingRig.update(flightInput);
         }

         WingMesh wingMesh = new WingMesh();
         wingMesh.build(design, wingRig.left, wingRig.right, new Vector3f(1.6F, 2.4F, 2.25F), 1.0F, new WingPalette().of(design, -1), 0.0F, 0.0F);
         float minX = Float.MAX_VALUE;
         float minY = Float.MAX_VALUE;
         float maxX = -Float.MAX_VALUE;
         float maxY = -Float.MAX_VALUE;

         for (int j = 0; j < wingMesh.vertices; j++) {
            float x = wingMesh.pos[j * 3];
            float y = wingMesh.pos[j * 3 + 1];
            if (Float.isFinite(x) && Float.isFinite(y)) {
               minX = Math.min(minX, x);
               maxX = Math.max(maxX, x);
               minY = Math.min(minY, y);
               maxY = Math.max(maxY, y);
            }
         }

         if (minX > maxX) {
            minX = -32.0F;
            maxX = 32.0F;
            minY = -16.0F;
            maxY = 12.0F;
         }

         float spanY = maxY - minY;
         bounds = new float[]{minX, minY - spanY * 0.12F, maxX, maxY + spanY * 0.08F};
         FRAMES[design.ordinal()] = bounds;
         return bounds;
      }
   }

   private int write(ByteBuffer byteBuffer, Matrix4f matrix4f, int maxVertices) {
      WingMesh mesh = this.mesh;
      int quadCount = mesh.quads();
      int surfaceQuads = 0;
      int lightQuads = 0;

      for (int i = 0; i < quadCount; i++) {
         if ((mesh.passes[i] & 1) != 0) {
            surfaceQuads++;
         }

         if (lit(mesh, i)) {
            lightQuads++;
         }
      }

      if ((surfaceQuads + lightQuads) * 6 <= maxVertices && byteBuffer.remaining() >= (surfaceQuads + lightQuads) * 6 * STRIDE) {
         for (int j = 0; j < quadCount; j++) {
            if ((mesh.passes[j] & 1) != 0) {
               this.quad(byteBuffer, matrix4f, j, false);
            }
         }

         for (int k = 0; k < quadCount; k++) {
            if (lit(mesh, k)) {
               this.quad(byteBuffer, matrix4f, k, true);
            }
         }

         this.surfaceVertices = surfaceQuads * 6;
         this.lightVertices = lightQuads * 6;
         return this.surfaceVertices + this.lightVertices;
      } else {
         this.surfaceVertices = this.lightVertices = 0;
         return 0;
      }
   }

   private static boolean lit(WingMesh mesh, int quadIndex) {
      int vertexIndex = quadIndex * 4;
      return (mesh.passes[quadIndex] & 2) != 0 && (mesh.light[vertexIndex] | mesh.light[vertexIndex + 1] | mesh.light[vertexIndex + 2] | mesh.light[vertexIndex + 3]) >>> 24 > 2;
   }

   private void quad(ByteBuffer byteBuffer, Matrix4f matrix4f, int quadIndex, boolean glow) {
      WingMesh mesh = this.mesh;

      for (int corner : TRIANGLES) {
         int vertexIndex = quadIndex * 4 + corner;
         matrix4f.transformPosition(this.p.set(mesh.pos[vertexIndex * 3], mesh.pos[vertexIndex * 3 + 1], mesh.pos[vertexIndex * 3 + 2]));
         matrix4f.transformDirection(this.n.set(mesh.nrm[vertexIndex * 3], mesh.nrm[vertexIndex * 3 + 1], mesh.nrm[vertexIndex * 3 + 2]));
         float length = this.n.length();
         if (length > 1.0E-6F) {
            this.n.div(length);
         }

         int colour = glow ? mesh.light[vertexIndex] : mesh.colour[vertexIndex] | 0xFF000000;
         byteBuffer.putFloat(this.p.x).putFloat(this.p.y).putFloat(this.p.z);
         byteBuffer.putFloat(mesh.uv[vertexIndex * 2]).putFloat(mesh.uv[vertexIndex * 2 + 1]);
         byteBuffer.put((byte)(colour >> 16)).put((byte)(colour >> 8)).put((byte)colour).put((byte)(colour >>> 24));
         byteBuffer.put((byte)Math.round(this.n.x * 127.0F)).put((byte)Math.round(this.n.y * 127.0F)).put((byte)Math.round(this.n.z * 127.0F)).put((byte)0);
      }
   }

   private static boolean valid() {
      GpuDevice device = RenderSystem.getDevice();
      return device.precompilePipeline(SURFACE).isValid() && device.precompilePipeline(LIGHT).isValid();
   }
}
