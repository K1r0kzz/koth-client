package dev.koth.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import dev.koth.visuals.module.impl.christmas.christmas.SnowfallRenderer;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.debug.FrameProfiler;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.client.util.Window;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class Renderer {
   private static final Renderer INSTANCE = new Renderer();
   private static final int FRAME_UBO_SIZE = 112;
   private static final int SHEET_UBO_SIZE = 112;
   private static final int WORLD_BLUR_ITERATIONS = 2;
   private static final float SHEET_FADE = 0.2F;
   private static final Matrix4fc IDENTITY = new Matrix4f();
   private final RenderLayer hud = new RenderLayer("KOTH HUD");
   private final RenderLayer hudFront = new RenderLayer("KOTH HUD Front");
   private final RenderLayer screen = new RenderLayer("KOTH Screen");
   private final RenderLayer ui = new RenderLayer("KOTH UI");
   private final RenderLayer world = new RenderLayer("KOTH World");
   private final RenderLayer menu = new RenderLayer("KOTH Menu");
   private final RenderLayer sheet = new RenderLayer("KOTH Sheet");
   private final BlurChain blur = new BlurChain();
   private final List<Consumer<NativeImage>> screenshotRequests = new ArrayList<>();
   private GpuTexture whiteTexture;
   private GpuTextureView whiteView;
   private boolean gpuReady;
   private GpuBuffer sheetUniforms;
   private ByteBuffer sheetStaging;
   @Nullable
   private GpuTextureView sheetDepth;
   private float sheetM22 = -1.0F;
   private float sheetM32 = -0.1F;
   private float sheetBehind = 1.0F;
   @Nullable
   private Renderer.SkyFrame sheetSky;
   @Nullable
   private Renderer.WorldFrame sheetStanding;
   private final long startNanos = System.nanoTime();
   private long lastNanos = this.startNanos;
   private long frame;
   private double time;
   private float delta;
   private int framebufferWidth = 1;
   private int framebufferHeight = 1;
   private float designHeight = 720.0F;
   private int blurIterations = 4;
   private String lastError;

   private Renderer() {
   }

   public static Renderer get() {
      return INSTANCE;
   }

   public Canvas canvas() {
      return this.ui.canvas;
   }

   public Canvas hudCanvas() {
      return this.hud.canvas;
   }

   public Canvas menuCanvas() {
      return this.menu.canvas;
   }

   public Canvas hudFrontCanvas() {
      return this.hudFront.canvas;
   }

   public Canvas screenCanvas() {
      return this.screen.canvas;
   }

   public Canvas worldCanvas() {
      return this.world.canvas;
   }

   public float time() {
      return (float)this.time;
   }

   public float delta() {
      return this.delta;
   }

   public long frame() {
      return this.frame;
   }

   public Renderer.FrameStats stats() {
      return this.ui.stats;
   }

   public Renderer.FrameStats hudStats() {
      return this.hud.stats;
   }

   public Renderer.FrameStats worldStats() {
      return this.world.stats;
   }

   public void setDesignHeight(float height) {
      this.designHeight = Math.max(240.0F, height);
   }

   public void setUserScale(float scale) {
      this.ui.userScale = clampScale(scale);
   }

   public void setHudScale(float scale) {
      this.hud.userScale = clampScale(scale);
   }

   public void setBlurIterations(int iterations) {
      this.blurIterations = Math.max(1, Math.min(5, iterations));
   }

   public float mouseX() {
      return this.mouse(true, this.ui);
   }

   public float mouseY() {
      return this.mouse(false, this.ui);
   }

   public float hudMouseX() {
      return this.mouse(true, this.hud);
   }

   public float hudMouseY() {
      return this.mouse(false, this.hud);
   }

   public float fromGui(double guiValue) {
      return (float)(guiValue * MinecraftClient.getInstance().getWindow().getScaleFactor() / this.ui.pixelScale);
   }

   public float hudFromGui(double guiValue) {
      return (float)(guiValue * MinecraftClient.getInstance().getWindow().getScaleFactor() / this.hud.pixelScale);
   }

   public float hudToGui() {
      return this.hud.pixelScale / MinecraftClient.getInstance().getWindow().getScaleFactor();
   }

   public void requestScreenshot(Consumer<NativeImage> consumer) {
      this.screenshotRequests.add(consumer);
   }

   public void beginFrame() {
      long nowNanos = System.nanoTime();
      this.delta = Math.min(0.1F, (float)(nowNanos - this.lastNanos) / 1.0E9F);
      this.lastNanos = nowNanos;
      this.time = (nowNanos - this.startNanos) / 1.0E9;
      this.frame++;
      ClientBridge.translationsFrame();
      ClientBridge.themeFrame(this.delta);
      FrameProfiler.frame();
      ClientBridge.frameProfilerFrame();
      SnowfallRenderer.beginFrame();
      Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
      this.framebufferWidth = Math.max(1, framebuffer.textureWidth);
      this.framebufferHeight = Math.max(1, framebuffer.textureHeight);
      this.begin(this.hud);
      this.hudFront.userScale = this.hud.userScale;
      this.begin(this.hudFront);
      this.begin(this.ui);
      this.beginGui(this.menu);
      this.beginGui(this.screen);
      HudBlur.reset();
      if (!this.gpuReady) {
         this.initGpu();
      }

      FontManager.ATLAS.flushUploads();
   }

   private void begin(RenderLayer renderLayer) {
      renderLayer.pixelScale = Math.max(0.5F, this.framebufferHeight / this.designHeight) * renderLayer.userScale;
      renderLayer.quads.reset();
      renderLayer.canvas.begin(this.framebufferWidth / renderLayer.pixelScale, this.framebufferHeight / renderLayer.pixelScale, renderLayer.pixelScale);
      renderLayer.open = true;
   }

   private void beginGui(RenderLayer menu) {
      menu.pixelScale = (float)Math.max(0.5, (double)MinecraftClient.getInstance().getWindow().getScaleFactor());
      menu.quads.reset();
      menu.canvas.begin(this.framebufferWidth / menu.pixelScale, this.framebufferHeight / menu.pixelScale, menu.pixelScale);
      menu.open = true;
   }

   public void flushMenu() {
      FrameProfiler.mark(1);
      this.flush(this.menu);
   }

   public void flushHud() {
      this.flush(this.hud);
   }

   public void flushHudFront() {
      this.flush(this.hudFront);
   }

   public void flushScreen() {
      this.flush(this.screen);
   }

   public void beginWorld() {
      Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
      this.framebufferWidth = Math.max(1, framebuffer.textureWidth);
      this.framebufferHeight = Math.max(1, framebuffer.textureHeight);
      if (!this.gpuReady) {
         this.initGpu();
      }

      this.begin(this.world);
      FontManager.ATLAS.flushUploads();
   }

   public void flushWorld() {
      this.flush(this.world);
   }

   public Canvas beginSheet(Matrix4fc projection, float width, float height, float pixelScale, Matrix4fc matrix, float behind) {
      return this.beginSheet(projection, width, height, pixelScale, matrix, behind, null);
   }

   public Canvas beginSheet(Matrix4fc projection, float width, float height, float pixelScale, Matrix4fc matrix, float behind, @Nullable Renderer.SkyFrame sky) {
      return this.beginSheet(projection, width, height, pixelScale, matrix, behind, sky, null);
   }

   public Canvas beginSheet(
      Matrix4fc projection, float width, float height, float pixelScale, Matrix4fc matrix, float behind, @Nullable Renderer.SkyFrame sky, @Nullable Renderer.WorldFrame standing
   ) {
      return this.beginSheet(projection, width, height, pixelScale, matrix, behind, sky, standing, null);
   }

   public Canvas beginSheet(
      Matrix4fc projection,
      float width,
      float height,
      float pixelScale,
      Matrix4fc matrix,
      float behind,
      @Nullable Renderer.SkyFrame sky,
      @Nullable Renderer.WorldFrame standing,
      @Nullable GpuTextureView depthView
   ) {
      Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
      this.framebufferWidth = Math.max(1, framebuffer.textureWidth);
      this.framebufferHeight = Math.max(1, framebuffer.textureHeight);
      if (!this.gpuReady) {
         this.initGpu();
      }

      RenderLayer layer = this.sheet;
      layer.pixelScale = Math.max(0.001F, pixelScale);
      layer.projection.set(projection);
      layer.quads.reset();
      layer.canvas.begin(width, height, layer.pixelScale);
      layer.open = true;
      this.sheetDepth = depthView != null ? depthView : framebuffer.getDepthAttachmentView();
      this.sheetM22 = matrix.m22();
      this.sheetM32 = matrix.m32();
      this.sheetBehind = Math.max(0.0F, Math.min(1.0F, behind));
      this.sheetSky = sky;
      this.sheetStanding = sky == null ? standing : null;
      FontManager.ATLAS.flushUploads();
      return layer.canvas;
   }

   public void flushSheet() {
      this.flush(this.sheet);
   }

   public void endFrame() {
      FrameProfiler.mark(2);
      this.flush(this.hudFront);
      this.flush(this.screen);
      SnowfallRenderer.endFrame(this.ui.canvas);
      this.flush(this.ui);
      FrameProfiler.mark(3);
      if (!this.screenshotRequests.isEmpty()) {
         Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();

         for (Consumer screenshotRequest : this.screenshotRequests) {
            ScreenshotRecorder.takeScreenshot(framebuffer, screenshotRequest);
         }

         this.screenshotRequests.clear();
      }
   }

   private void flush(RenderLayer renderLayer) {
      if (renderLayer.open) {
         renderLayer.open = false;
         long startNanos = System.nanoTime();
         String unbalanced = renderLayer.canvas.unbalanced();
         if (unbalanced != null) {
            this.reportError(renderLayer.label + ": unbalanced canvas state at end of frame: " + unbalanced, null);
         }

         renderLayer.stats.quads = renderLayer.quads.quadCount();
         renderLayer.stats.batches = renderLayer.quads.batchCount();
         renderLayer.stats.passes = 0;
         renderLayer.stats.captures = 0;
         if (renderLayer.quads.quadCount() > 0) {
            try {
               this.submit(renderLayer);
            } catch (Throwable error) {
               this.reportError(renderLayer.label + " submission failed", error);
            }
         }

         renderLayer.stats.cpuMillis = (float)(System.nanoTime() - startNanos) / 1000000.0F;
      }
   }

   private void submit(RenderLayer renderLayer) {
      Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
      GpuTextureView colorView = framebuffer.getColorAttachmentView();
      if (colorView != null) {
         GpuDevice device = RenderSystem.getDevice();
         CommandEncoder commandEncoder = device.createCommandEncoder();
         QuadBuffer quads = renderLayer.quads;
         ByteBuffer byteBuffer = quads.data();
         this.ensureBuffers(renderLayer, byteBuffer.remaining());
         commandEncoder.writeToBuffer(renderLayer.vertexBuffer.slice(0L, byteBuffer.remaining()), byteBuffer);
         this.writeFrameUniforms(commandEncoder, renderLayer);
         boolean isSheet = renderLayer == this.sheet;
         if (isSheet) {
            this.writeSheetUniforms(commandEncoder);
         }

         ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
         GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(quads.quadCount() * 6);
         IndexType indexType = sequentialBuffer.getIndexType();
         GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
         GpuTextureView sampleTexture = this.whiteView;
         int batchIndex = 0;

         for (int batchCount = quads.batchCount(); batchIndex < batchCount; renderLayer.stats.passes++) {
            if (quads.batchCaptures(batchIndex)) {
               float captureStrength = quads.batchCaptureStrength(batchIndex);
               int blurPasses = renderLayer != this.world && !isSheet ? this.blurIterations : Math.min(2, this.blurIterations);
               sampleTexture = this.blur.run(colorView, blurPasses, 0.6F + 2.4F * captureStrength);
               renderLayer.stats.captures++;
            }

            RenderPass renderPass = commandEncoder.createRenderPass(() -> renderLayer.label, colorView, OptionalInt.empty());

            try {
               renderPass.setPipeline(isSheet ? RenderPipelines.UI_SHEET : RenderPipelines.UI);
               renderPass.setUniform("KothFrame", renderLayer.frameUniforms);
               if (isSheet) {
                  renderPass.setUniform("KothSheet", this.sheetUniforms);
                  renderPass.bindTexture(
                     "DepthSampler", this.sheetDepth != null ? this.sheetDepth : this.whiteView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST)
                  );
               }

               renderPass.setVertexBuffer(0, renderLayer.vertexBuffer);
               renderPass.setIndexBuffer(indexBuffer, indexType);
               renderPass.bindTexture("Sampler1", sampleTexture, sampler);

               do {
                  GpuTextureView batchTexture = quads.batchView(batchIndex);
                  if (batchTexture != null) {
                     renderPass.bindTexture("Sampler0", batchTexture, quads.batchSampler(batchIndex));
                  } else {
                     renderPass.bindTexture("Sampler0", this.whiteView, sampler);
                  }

                  renderPass.drawIndexed(0, quads.batchFirst(batchIndex) * 6, quads.batchQuads(batchIndex) * 6, 1);
                  batchIndex++;
               } while (batchIndex < batchCount && !quads.batchCaptures(batchIndex));
            } catch (Throwable renderError) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable closeError) {
                     renderError.addSuppressed(closeError);
                  }
               }

               throw renderError;
            }

            if (renderPass != null) {
               renderPass.close();
            }
         }
      }
   }

   private void writeFrameUniforms(CommandEncoder commandEncoder, RenderLayer renderLayer) {
      if (renderLayer != this.sheet) {
         renderLayer.projection.setOrtho(0.0F, renderLayer.canvas.width(), renderLayer.canvas.height(), 0.0F, -1.0F, 1.0F);
      }

      ByteBuffer frameStaging = renderLayer.frameStaging;
      frameStaging.clear();
      renderLayer.projection.get(0, frameStaging);
      frameStaging.putFloat(64, this.framebufferWidth);
      frameStaging.putFloat(68, this.framebufferHeight);
      frameStaging.putFloat(72, renderLayer.pixelScale);
      frameStaging.putFloat(76, (float)(this.time % 3600.0));
      ClientBridge.themeWriteLogo(frameStaging, 80);
      frameStaging.position(0).limit(112);
      commandEncoder.writeToBuffer(renderLayer.frameUniforms.slice(), frameStaging);
   }

   private void writeSheetUniforms(CommandEncoder commandEncoder) {
      if (this.sheetUniforms == null) {
         this.sheetUniforms = RenderSystem.getDevice().createBuffer(() -> "KOTH sheet", 136, 112L);
         this.sheetStaging = MemoryUtil.memAlloc(112);
      }

      ByteBuffer sheetStaging = this.sheetStaging;
      sheetStaging.clear();
      sheetStaging.putFloat(0, this.sheetM22);
      sheetStaging.putFloat(4, this.sheetM32);
      sheetStaging.putFloat(8, this.sheetBehind);
      sheetStaging.putFloat(12, 0.2F);
      Renderer.SkyFrame sky = this.sheetSky;
      sheetStaging.putFloat(16, sky != null ? 1.0F : 0.0F);
      sheetStaging.putFloat(20, sky != null ? sky.cameraY() : 0.0F);
      sheetStaging.putFloat(24, sky != null ? sky.cloudY() : 0.0F);
      sheetStaging.putFloat(28, sky != null ? sky.fogStart() : 0.0F);
      sheetStaging.putFloat(32, sky != null ? sky.fogEnd() : 1.0F);
      Renderer.WorldFrame standing = this.sheetStanding;
      sheetStaging.putFloat(36, standing != null ? 1.0F : 0.0F);
      sheetStaging.putFloat(40, standing != null ? standing.lowTop() : 0.0F);
      sheetStaging.putFloat(44, 0.0F);
      (sky != null ? sky.world() : (standing != null ? standing.world() : IDENTITY)).get(48, sheetStaging);
      sheetStaging.position(0).limit(112);
      commandEncoder.writeToBuffer(this.sheetUniforms.slice(), sheetStaging);
   }

   private void ensureBuffers(RenderLayer renderLayer, int requiredSize) {
      GpuDevice device = RenderSystem.getDevice();
      if (renderLayer.frameUniforms == null) {
         renderLayer.frameUniforms = device.createBuffer(() -> renderLayer.label + " frame uniforms", 136, 112L);
         renderLayer.frameStaging = MemoryUtil.memAlloc(112);
      }

      if (renderLayer.vertexBuffer == null || renderLayer.vertexBuffer.size() < requiredSize) {
         long capacity = 1048576L;

         while (capacity < requiredSize) {
            capacity <<= 1;
         }

         if (renderLayer.vertexBuffer != null) {
            renderLayer.vertexBuffer.close();
         }

         renderLayer.vertexBuffer = device.createBuffer(() -> renderLayer.label + " vertices", 40, capacity);
      }
   }

   private void initGpu() {
      GpuDevice device = RenderSystem.getDevice();
      this.whiteTexture = device.createTexture(() -> "KOTH white", 5, TextureFormat.RGBA8, 1, 1, 1, 1);
      NativeImage nativeImage = new NativeImage(1, 1, false);

      try {
         nativeImage.setColorArgb(0, 0, -1);
         device.createCommandEncoder().writeToTexture(this.whiteTexture, nativeImage);
      } catch (Throwable writeError) {
         try {
            nativeImage.close();
         } catch (Throwable closeError) {
            writeError.addSuppressed(closeError);
         }

         throw writeError;
      }

      nativeImage.close();
      this.whiteView = device.createTextureView(this.whiteTexture);
      this.gpuReady = true;
      KothBase.LOGGER.info("KOTH renderer ready ({} {}, {})", new Object[]{device.getBackendName(), device.getVersion(), device.getRenderer()});
   }

   private float mouse(boolean xAxis, RenderLayer ui) {
      MinecraftClient client = MinecraftClient.getInstance();
      Window window = client.getWindow();
      return xAxis
         ? (float)(client.mouse.getX() * this.framebufferWidth / Math.max(1, window.getWidth()) / ui.pixelScale)
         : (float)(client.mouse.getY() * this.framebufferHeight / Math.max(1, window.getHeight()) / ui.pixelScale);
   }

   private static float clampScale(float scale) {
      return Math.max(0.25F, Math.min(4.0F, scale));
   }

   private void reportError(String text, Throwable error) {
      String fullMessage = text + (error == null ? "" : error.toString());
      if (!fullMessage.equals(this.lastError)) {
         this.lastError = fullMessage;
         KothBase.LOGGER.error(text, error);
      }
   }

   public static final class FrameStats {
      public int quads;
      public int batches;
      public int passes;
      public int captures;
      public float cpuMillis;
   }

   public record WorldFrame(Matrix4fc world, float lowTop) {
   }

   public record SkyFrame(Matrix4fc world, float cameraY, float cloudY, float fogStart, float fogEnd) {
   }
}
