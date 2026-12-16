package dev.koth.combatengine.client.gfx.opengl;

import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.queue.CommandQueue;
import dev.koth.combatengine.client.gfx.surface.Surface;
import dev.koth.combatengine.client.gfx.surface.SurfaceInfo;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gfx.window.WindowSystem;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL32C;

public class OpenGlSurface extends Surface {
   private final long windowHandle;
   private final WindowSystem windowSystem;
   private final TextureInfo.TextureFormat format;
   private OpenGlTexture texture;
   private int readFramebuffer;
   private int width;
   private int height;

   public OpenGlSurface(SurfaceInfo info) {
      this.windowHandle = info.windowHandle;
      this.windowSystem = info.windowSystem;
      this.format = info.format;
   }

   @Override
   public void resize(int width, int height, SurfaceInfo.PresentMode presentMode) {
      this.destroyAttachments();
      this.width = width;
      this.height = height;
      this.texture = new OpenGlTexture(width, height, 1, this.format, 9, 1);
      long fence = GL32C.glFenceSync(37143, 0);
      GL11C.glFlush();
      long previousContext = this.windowSystem.currentContextWindow();
      this.windowSystem.makeContextCurrent(this.windowHandle);
      GL32C.glWaitSync(fence, 0, -1L);
      this.readFramebuffer = GL32C.glGenFramebuffers();
      GL32C.glBindFramebuffer(36008, this.readFramebuffer);
      GL32C.glFramebufferTexture2D(36008, 36064, 3553, this.texture.textureId, 0);
      GL32C.glBindFramebuffer(36008, 0);
      this.windowSystem.setSwapInterval(presentMode == SurfaceInfo.PresentMode.IMMEDIATE ? 0 : 1);
      this.windowSystem.makeContextCurrent(previousContext);
      GL32C.glDeleteSync(fence);
   }

   @Override
   public boolean needsResize() {
      return false;
   }

   @Override
   public TextureView acquireTexture() {
      return this.texture.views[0];
   }

   @Override
   public void present(CommandQueue queue, CommandEncoder commands) {
      queue.submit(commands);
      long fence = GL32C.glFenceSync(37143, 0);
      GL11C.glFlush();
      long previousContext = this.windowSystem.currentContextWindow();
      this.windowSystem.makeContextCurrent(this.windowHandle);
      GL32C.glWaitSync(fence, 0, -1L);
      GL32C.glBindFramebuffer(36008, this.readFramebuffer);
      GL32C.glBindFramebuffer(36009, 0);
      GL32C.glBlitFramebuffer(0, 0, this.width, this.height, 0, this.height, this.width, 0, 16384, 9728);
      GL32C.glBindFramebuffer(36008, 0);
      this.windowSystem.swapBuffers(this.windowHandle);
      this.windowSystem.makeContextCurrent(previousContext);
      GL32C.glDeleteSync(fence);
   }

   @Override
   public void destroy() {
      this.destroyAttachments();
   }

   private void destroyAttachments() {
      if (this.readFramebuffer != 0) {
         long previousContext = this.windowSystem.currentContextWindow();
         this.windowSystem.makeContextCurrent(this.windowHandle);
         GL32C.glDeleteFramebuffers(this.readFramebuffer);
         this.windowSystem.makeContextCurrent(previousContext);
         this.readFramebuffer = 0;
      }

      if (this.texture != null) {
         this.texture.destroy();
         this.texture = null;
      }
   }
}
