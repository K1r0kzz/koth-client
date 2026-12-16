package dev.koth.combatnative.natives;

import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.window.WindowFocusEvent;
import dev.koth.combatengine.client.event.window.WindowPositionEvent;
import dev.koth.combatengine.client.event.window.WindowSizeEvent;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeCocoa;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.system.APIUtil;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Platform;
import org.lwjgl.system.SharedLibrary;
import org.lwjgl.system.macosx.ObjCRuntime;

public final class WindowHandle implements WindowBackend {
   private static final long OWNER_WINDOW_INDEX = -8L;
   private static final long EXCLUDE_FROM_CAPTURE = 17L;
   private static final long WINDOW_ABOVE = 1L;
   private static final long SHARING_NONE = 0L;
   private final long window;
   private final long mainWindow;
   private final int[] horizontal = new int[1];
   private final int[] vertical = new int[1];
   private int x;
   private int y;
   private int width;
   private int height;
   private int framebufferWidth;
   private int framebufferHeight;
   private boolean visible;

   public WindowHandle(boolean openGl) {
      this.mainWindow = MinecraftClient.getInstance().getWindow().getHandle();
      GLFW.glfwDefaultWindowHints();
      GLFW.glfwWindowHint(139265, openGl ? 196609 : 0);
      if (openGl) {
         GLFW.glfwWindowHint(139275, 221185);
         GLFW.glfwWindowHint(139266, 3);
         GLFW.glfwWindowHint(139267, 3);
         GLFW.glfwWindowHint(139272, 204801);
         GLFW.glfwWindowHint(139270, 1);
      }

      GLFW.glfwWindowHint(131076, 0);
      GLFW.glfwWindowHint(131082, 1);
      GLFW.glfwWindowHint(131085, 1);
      GLFW.glfwWindowHint(131084, 0);
      GLFW.glfwWindowHint(131075, 0);
      GLFW.glfwWindowHint(131077, 0);
      GLFW.glfwGetWindowSize(this.mainWindow, this.horizontal, this.vertical);
      long previousContext = openGl ? GLFW.glfwGetCurrentContext() : 0L;
      if (previousContext != 0L) {
         GLFW.glfwMakeContextCurrent(0L);
      }

      try {
         this.window = GLFW.glfwCreateWindow(this.horizontal[0], this.vertical[0], "", 0L, openGl ? this.mainWindow : 0L);
      } finally {
         if (previousContext != 0L) {
            GLFW.glfwMakeContextCurrent(previousContext);
         }
      }

      if (this.window == 0L) {
         throw new IllegalStateException("Failed to create overlay window: " + this.lastGlfwError());
      } else {
         this.configureCaptureSharing();
         this.attachToMainWindow();
         EventBus.register(this);
      }
   }

   @Override
   public void synchronizeWithMainWindow() {
      GLFW.glfwGetWindowPos(this.mainWindow, this.horizontal, this.vertical);
      boolean moved = this.horizontal[0] != this.x || this.vertical[0] != this.y;
      this.x = this.horizontal[0];
      this.y = this.vertical[0];
      GLFW.glfwGetWindowSize(this.mainWindow, this.horizontal, this.vertical);
      if (this.horizontal[0] != this.width || this.vertical[0] != this.height) {
         this.width = this.horizontal[0];
         this.height = this.vertical[0];
         if (this.width > 0 && this.height > 0) {
            GLFW.glfwSetWindowSize(this.window, this.width, this.height);
         }

         moved = true;
      }

      if (moved) {
         GLFW.glfwSetWindowPos(this.window, this.x, this.y);
      }

      GLFW.glfwGetFramebufferSize(this.window, this.horizontal, this.vertical);
      this.framebufferWidth = this.horizontal[0];
      this.framebufferHeight = this.vertical[0];
   }

   @Override
   public void setVisible(boolean requested) {
      if (this.visible != requested) {
         this.visible = requested;
         if (requested) {
            this.show();
         } else {
            GLFW.glfwHideWindow(this.window);
         }
      }
   }

   @Override
   public void close() {
      EventBus.unregister(this);
      GLFW.glfwDestroyWindow(this.window);
   }

   @Subscribe
   public void onWindowPosition(WindowPositionEvent event) {
      this.synchronizeWithMainWindow();
   }

   @Subscribe
   public void onWindowSize(WindowSizeEvent event) {
      this.synchronizeWithMainWindow();
   }

   @Subscribe
   public void onWindowFocus(WindowFocusEvent event) {
      if (event.focused && this.visible) {
         this.show();
      }
   }

   private void show() {
      this.synchronizeWithMainWindow();
      GLFW.glfwShowWindow(this.window);
      this.attachToMainWindow();
   }

   private String lastGlfwError() {
      MemoryStack stack = MemoryStack.stackPush();

      String var5;
      try {
         PointerBuffer description = stack.mallocPointer(1);
         int code = GLFW.glfwGetError(description);
         String text = description.get(0) == 0L ? "" : MemoryUtil.memUTF8(description.get(0));
         var5 = code + " " + text;
      } catch (Throwable var7) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var6) {
               var7.addSuppressed(var6);
            }
         }

         throw var7;
      }

      if (stack != null) {
         stack.close();
      }

      return var5;
   }

   private void attachToMainWindow() {
      switch (Platform.get()) {
         case WINDOWS: {
            long overlay = GLFWNativeWin32.glfwGetWin32Window(this.window);
            long owner = GLFWNativeWin32.glfwGetWin32Window(this.mainWindow);
            SharedLibrary user32 = APIUtil.apiCreateLibrary("user32");
            long setOwner = user32.getFunctionAddress("SetWindowLongPtrW");
            JNI.invokePPPP(overlay, -8L, owner, setOwner);
            break;
         }
         case MACOSX: {
            long overlay = GLFWNativeCocoa.glfwGetCocoaWindow(this.window);
            long owner = GLFWNativeCocoa.glfwGetCocoaWindow(this.mainWindow);
            long sendMessage = ObjCRuntime.getLibrary().getFunctionAddress("objc_msgSend");
            long addChild = ObjCRuntime.sel_getUid("addChildWindow:ordered:");
            JNI.invokePPPPV(owner, addChild, overlay, 1L, sendMessage);
            break;
         }
         default:
            return;
      }
   }

   private void configureCaptureSharing() {
      switch (Platform.get()) {
         case WINDOWS: {
            long overlay = GLFWNativeWin32.glfwGetWin32Window(this.window);
            SharedLibrary user32 = APIUtil.apiCreateLibrary("user32");
            long setAffinity = user32.getFunctionAddress("SetWindowDisplayAffinity");
            JNI.invokePPI(overlay, 17L, setAffinity);
            break;
         }
         case MACOSX: {
            long overlay = GLFWNativeCocoa.glfwGetCocoaWindow(this.window);
            long sendMessage = ObjCRuntime.getLibrary().getFunctionAddress("objc_msgSend");
            long setSharing = ObjCRuntime.sel_getUid("setSharingType:");
            JNI.invokePPPV(overlay, setSharing, 0L, sendMessage);
            break;
         }
         default:
            return;
      }
   }

   @Override
   public long windowHandle() {
      return this.window;
   }

   @Override
   public int framebufferWidth() {
      return this.framebufferWidth;
   }

   @Override
   public int framebufferHeight() {
      return this.framebufferHeight;
   }
}
