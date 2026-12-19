package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.event.window.WindowFocusEvent;
import dev.koth.combatengine.client.event.window.WindowPositionEvent;
import dev.koth.combatengine.client.event.window.WindowSizeEvent;
import dev.koth.combatengine.client.platform.Platform;
import net.minecraft.client.util.Window;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Window.class})
public abstract class WindowMixin implements Platform.DisplayControl {
   @Shadow
   private boolean fullscreen;
   @Shadow
   private boolean currentFullscreen;
   @Shadow
   private int x;
   @Shadow
   private int y;
   @Shadow
   private int width;
   @Shadow
   private int height;
   @Unique
   private long kothc$borderlessMonitor;

   @Override
   public void invalidateFullscreenState() {
      if (this.fullscreen) {
         this.currentFullscreen = false;
      }
   }

   @Redirect(
      method = {"updateWindowRegion"},
      at = @At(
         value = "INVOKE",
         target = "Lorg/lwjgl/glfw/GLFW;glfwGetWindowMonitor(J)J",
         remap = false
      )
   )
   private long getEffectiveMonitor(long window) {
      return this.kothc$borderlessMonitor != 0L ? this.kothc$borderlessMonitor : GLFW.glfwGetWindowMonitor(window);
   }

   @Redirect(
      method = {"updateWindowRegion"},
      at = @At(
         value = "INVOKE",
         target = "Lorg/lwjgl/glfw/GLFW;glfwSetWindowMonitor(JJIIIII)V",
         remap = false
      )
   )
   private void applyBorderlessFullscreen(long window, long monitor, int requestedX, int requestedY, int requestedWidth, int requestedHeight, int refreshRate) {
      if (monitor != 0L && (KothCombatClient.externalRendererActive || dev.koth.hud.KothCapture.borderlessFullscreen())
         && org.lwjgl.system.Platform.get() == org.lwjgl.system.Platform.WINDOWS) {
         GLFWVidMode videoMode = GLFW.glfwGetVideoMode(monitor);
         if (videoMode == null) {
            this.kothc$restoreDecorations(window);
            GLFW.glfwSetWindowMonitor(window, monitor, requestedX, requestedY, requestedWidth, requestedHeight, refreshRate);
            return;
         }

         int[] monitorX = new int[1];
         int[] monitorY = new int[1];
         GLFW.glfwGetMonitorPos(monitor, monitorX, monitorY);
         int fullscreenWidth = videoMode.width();
         int fullscreenHeight = videoMode.height() + 1;
         if (GLFW.glfwGetWindowMonitor(window) != 0L) {
            GLFW.glfwSetWindowMonitor(window, 0L, monitorX[0], monitorY[0], fullscreenWidth, fullscreenHeight, -1);
         }

         if (GLFW.glfwGetWindowAttrib(window, 131080) == 1) {
            GLFW.glfwRestoreWindow(window);
         }

         GLFW.glfwSetWindowAttrib(window, 131077, 0);
         GLFW.glfwSetWindowMonitor(window, 0L, monitorX[0], monitorY[0], fullscreenWidth, fullscreenHeight, -1);
         this.kothc$borderlessMonitor = monitor;
         this.x = monitorX[0];
         this.y = monitorY[0];
         this.width = fullscreenWidth;
         this.height = fullscreenHeight;
      } else {
         this.kothc$restoreDecorations(window);
         GLFW.glfwSetWindowMonitor(window, monitor, requestedX, requestedY, requestedWidth, requestedHeight, refreshRate);
      }
   }

   @Unique
   private void kothc$restoreDecorations(long window) {
      if (this.kothc$borderlessMonitor != 0L) {
         this.kothc$borderlessMonitor = 0L;
         GLFW.glfwSetWindowAttrib(window, 131077, 1);
      }
   }

   @Inject(
      method = {"onWindowPosChanged"},
      at = {@At("TAIL")}
   )
   void postWindowPosition(long window, int newX, int newY, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         EventBus.post(new WindowPositionEvent(newX, newY));
      }
   }

   @Inject(
      method = {"onWindowSizeChanged"},
      at = {@At("TAIL")}
   )
   void postWindowSize(long window, int newWidth, int newHeight, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         EventBus.post(new WindowSizeEvent(newWidth, newHeight));
      }
   }

   @Inject(
      method = {"onWindowFocusChanged"},
      at = {@At("TAIL")}
   )
   void postWindowFocus(long window, boolean focused, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         EventBus.post(new WindowFocusEvent(focused));
      }
   }
}
