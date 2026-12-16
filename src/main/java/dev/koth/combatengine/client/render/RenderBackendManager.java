package dev.koth.combatengine.client.render;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.opengl.OpenGlDevice;
import dev.koth.combatengine.client.gfx.queue.CommandQueue;
import dev.koth.combatengine.client.gfx.queue.QueueInfo;
import dev.koth.combatengine.client.gfx.surface.Surface;
import dev.koth.combatengine.client.gfx.surface.SurfaceInfo;
import dev.koth.combatengine.client.gfx.texture.Texture;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatnative.natives.WindowBackend;
import dev.koth.combatnative.natives.WindowHandle;
import java.util.OptionalInt;
import net.minecraft.client.MinecraftClient;

public final class RenderBackendManager implements AutoCloseable {
   private static final int GRAPHICS_AND_PRESENT_QUEUE = 9;
   private static final int DEPTH_ATTACHMENT_USAGE = 8;
   private static final int DEPTH_MIP_LEVELS = 1;
   private final WindowBackend window;
   private final Surface surface;
   private final CommandQueue queue;
   private Texture depthTexture;
   private SurfaceInfo.PresentMode presentMode;
   private int framebufferWidth;
   private int framebufferHeight;
   private final boolean openGl;
   private final FramebufferBlur framebufferBlur = new FramebufferBlur();

   public RenderBackendManager() {
      this.openGl = KothCombatClient.renderDevice instanceof OpenGlDevice;
      this.window = new WindowHandle(this.openGl);
      this.surface = KothCombatClient.renderDevice.createSurface(SurfaceInfo.builder().windowHandle(this.window.windowHandle()).build());
      this.queue = KothCombatClient.renderDevice.createQueue(QueueInfo.builder().NativeCapabilities(9).surface(this.surface).build());
   }

   public long windowHandle() {
      return this.window.windowHandle();
   }

   public void endFrame() {
      this.renderFrame();
      this.framebufferBlur.resetFrame();
      KothCombatClient.uiRenderer.clearFrameQueues();
   }

   public void renderFrame() {
      boolean visible = KothCombatClient.externalRendererActive
         && MinecraftClient.getInstance().world != null
         && !MinecraftClient.getInstance().getWindow().isMinimized();
      this.window.setVisible(visible);
      if (visible) {
         this.window.synchronizeWithMainWindow();
         int width = this.window.framebufferWidth();
         int height = this.window.framebufferHeight();
         if (width > 0 && height > 0) {
            SurfaceInfo.PresentMode requestedMode = MinecraftClient.getInstance().options.getEnableVsync().getValue()
               ? SurfaceInfo.PresentMode.FIFO
               : SurfaceInfo.PresentMode.IMMEDIATE;
            if (width != this.framebufferWidth || height != this.framebufferHeight || requestedMode != this.presentMode || this.surface.needsResize()) {
               this.surface.resize(width, height, requestedMode);
               this.framebufferWidth = width;
               this.framebufferHeight = height;
               this.presentMode = requestedMode;
            }

            TextureView target = this.surface.acquireTexture();
            if (target != null) {
               this.ensureDepthTexture(target.width(0), target.height(0));
               CommandEncoder commands = this.queue.beginCommands();
               if (this.framebufferBlur.isActive()) {
                  KothCombatClient.worldRenderer.compositeToTarget(commands, target, this.framebufferBlur.colorTexture());
               } else {
                  KothCombatClient.worldRenderer.compositeToTarget(commands, target, KothCombatClient.worldRenderer.mainColorTexture());
                  KothCombatClient.uiRenderer.beginFrame(commands, target, this.depthTexture.views[0], OptionalInt.empty());
                  KothCombatClient.uiRenderer.endFrame();
               }

               this.surface.present(this.queue, commands);
            }
         }
      }
   }

   @Override
   public void close() {
      this.queue.waitIdle();
      this.framebufferBlur.close();
      this.surface.destroy();
      if (this.depthTexture != null) {
         this.depthTexture.destroy();
      }

      this.queue.destroy();
      this.window.close();
   }

   private void ensureDepthTexture(int width, int height) {
      if (this.depthTexture == null || this.depthTexture.width != width || this.depthTexture.height != height) {
         this.queue.waitIdle();
         if (this.depthTexture != null) {
            this.depthTexture.destroy();
         }

         this.depthTexture = KothCombatClient.renderDevice
            .createTexture(TextureInfo.builder().width(width).height(height).format(KothCombatClient.renderDevice.depthFormat()).usage(8).mipCount(1).build());
      }
   }

   public FramebufferBlur framebufferBlur() {
      return this.framebufferBlur;
   }
}
