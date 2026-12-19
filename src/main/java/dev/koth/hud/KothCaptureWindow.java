package dev.koth.hud;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.nio.IntBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.system.APIUtil;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.SharedLibrary;

/** A Windows-owned surface which shares Minecraft's GL textures but has a separate swapchain. */
public final class KothCaptureWindow implements KothCaptureSurface {
    private static final int EXCLUDE_FROM_CAPTURE = 0x11;
    private static final int OWNER_WINDOW_INDEX = -8;

    private final long owner;
    private final long window;
    private final GLCapabilities capabilities;
    private final int readFramebuffer;
    private final int[] x = new int[1];
    private final int[] y = new int[1];
    private final int[] width = new int[1];
    private final int[] height = new int[1];
    private int lastX = Integer.MIN_VALUE;
    private int lastY = Integer.MIN_VALUE;
    private int lastWidth;
    private int lastHeight;
    private boolean visible;

    public KothCaptureWindow(long owner) {
        this.owner = owner;
        window = createWindow(owner);
        long previous = GLFW.glfwGetCurrentContext();
        GLCapabilities previousCapabilities = GL.getCapabilities();
        try {
            excludeFromCapture();
            GLFW.glfwMakeContextCurrent(window);
            capabilities = GL.createCapabilities();
            GLFW.glfwSwapInterval(0);
            readFramebuffer = GL30C.glGenFramebuffers();
        } catch (RuntimeException | LinkageError failure) {
            GLFW.glfwMakeContextCurrent(previous);
            GLFW.glfwDestroyWindow(window);
            throw failure;
        } finally {
            restoreContext(previous, previousCapabilities);
        }
    }

    private static long createWindow(long owner) {
        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_MOUSE_PASSTHROUGH, GLFW.GLFW_TRUE);
        GLFW.glfwWindowHint(GLFW.GLFW_TRANSPARENT_FRAMEBUFFER, GLFW.GLFW_TRUE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR,
            GLFW.glfwGetWindowAttrib(owner, GLFW.GLFW_CONTEXT_VERSION_MAJOR));
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR,
            GLFW.glfwGetWindowAttrib(owner, GLFW.GLFW_CONTEXT_VERSION_MINOR));
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE,
            GLFW.glfwGetWindowAttrib(owner, GLFW.GLFW_OPENGL_PROFILE));
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT,
            GLFW.glfwGetWindowAttrib(owner, GLFW.GLFW_OPENGL_FORWARD_COMPAT));
        long previous = GLFW.glfwGetCurrentContext();
        try {
            // WGL context sharing requires the creating thread to release the current context.
            GLFW.glfwMakeContextCurrent(0);
            long window = GLFW.glfwCreateWindow(64, 64, "KOTH", 0, owner);
            if (window == 0) throw new IllegalStateException("Could not create the KOTH display surface");
            return window;
        } finally {
            GLFW.glfwMakeContextCurrent(previous);
            GLFW.glfwDefaultWindowHints();
        }
    }

    private void excludeFromCapture() {
        long hwnd = GLFWNativeWin32.glfwGetWin32Window(window);
        long ownerHwnd = GLFWNativeWin32.glfwGetWin32Window(owner);
        try (SharedLibrary user32 = APIUtil.apiCreateLibrary("user32");
             MemoryStack stack = MemoryStack.stackPush()) {
            long setOwner = user32.getFunctionAddress("SetWindowLongPtrW");
            long setAffinity = user32.getFunctionAddress("SetWindowDisplayAffinity");
            long getAffinity = user32.getFunctionAddress("GetWindowDisplayAffinity");
            if (setOwner == 0 || setAffinity == 0 || getAffinity == 0) {
                throw new IllegalStateException("Windows capture exclusion API unavailable");
            }
            JNI.invokePPPP(hwnd, OWNER_WINDOW_INDEX, ownerHwnd, setOwner);
            IntBuffer affinity = stack.callocInt(1);
            if (JNI.invokePPI(hwnd, (long) EXCLUDE_FROM_CAPTURE, setAffinity) == 0
                || JNI.invokePPI(hwnd, MemoryUtil.memAddress(affinity), getAffinity) == 0
                || affinity.get(0) != EXCLUDE_FROM_CAPTURE) {
                throw new IllegalStateException("Windows did not confirm capture exclusion");
            }
        }
    }

    @Override
    public void present(int sourceTexture, int sourceWidth, int sourceHeight) {
        if (GLFW.glfwGetWindowAttrib(owner, GLFW.GLFW_FOCUSED) == GLFW.GLFW_FALSE
            || GLFW.glfwGetWindowAttrib(owner, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE) {
            hide();
            return;
        }

        GLFW.glfwGetWindowPos(owner, x, y);
        GLFW.glfwGetWindowSize(owner, width, height);
        if (width[0] <= 0 || height[0] <= 0) {
            hide();
            return;
        }
        if (lastX != x[0] || lastY != y[0]) {
            GLFW.glfwSetWindowPos(window, x[0], y[0]);
            lastX = x[0];
            lastY = y[0];
        }
        if (lastWidth != width[0] || lastHeight != height[0]) {
            GLFW.glfwSetWindowSize(window, width[0], height[0]);
            lastWidth = width[0];
            lastHeight = height[0];
        }
        GLFW.glfwGetFramebufferSize(window, width, height);
        if (width[0] <= 0 || height[0] <= 0) {
            hide();
            return;
        }

        long previous = GLFW.glfwGetCurrentContext();
        GLCapabilities previousCapabilities = GL.getCapabilities();
        long ready = GL32C.glFenceSync(GL32C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
        GL11C.glFlush();
        long complete = 0;
        try {
            GLFW.glfwMakeContextCurrent(window);
            GL.setCapabilities(capabilities);
            GL32C.glWaitSync(ready, 0, GL32C.GL_TIMEOUT_IGNORED);
            GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, readFramebuffer);
            GL30C.glFramebufferTexture2D(GL30C.GL_READ_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0,
                GL11C.GL_TEXTURE_2D, sourceTexture, 0);
            if (GL30C.glCheckFramebufferStatus(GL30C.GL_READ_FRAMEBUFFER) != GL30C.GL_FRAMEBUFFER_COMPLETE) {
                throw new IllegalStateException("Minecraft's color texture could not be shared");
            }
            // Keep the surface opaque even when Minecraft's world writes zero alpha.
            GL11C.glColorMask(true, true, true, true);
            GL11C.glClearColor(0, 0, 0, 1);
            GL11C.glClear(GL11C.GL_COLOR_BUFFER_BIT);
            GL30C.glBlitFramebuffer(0, 0, sourceWidth, sourceHeight, 0, 0, width[0], height[0],
                GL11C.GL_COLOR_BUFFER_BIT, GL11C.GL_NEAREST);
            GL11C.glColorMask(false, false, false, true);
            GL11C.glClear(GL11C.GL_COLOR_BUFFER_BIT);
            GL11C.glColorMask(true, true, true, true);
            complete = GL32C.glFenceSync(GL32C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
            GL11C.glFlush();
            GLFW.glfwSwapBuffers(window);
            if (!visible) {
                GLFW.glfwShowWindow(window);
                visible = true;
            }
        } finally {
            restoreContext(previous, previousCapabilities);
            GL32C.glDeleteSync(ready);
            if (complete != 0) {
                GL32C.glWaitSync(complete, 0, GL32C.GL_TIMEOUT_IGNORED);
                GL32C.glDeleteSync(complete);
            }
        }
    }

    /** This window presents with SwapBuffers, which OBS Game Capture and Discord can hook. */
    @Override
    public boolean safeFromGameCapture() {
        return false;
    }

    @Override
    public void hide() {
        if (visible) {
            GLFW.glfwHideWindow(window);
            visible = false;
        }
    }

    @Override
    public void close() {
        hide();
        // Destroying the context also destroys its non-shared framebuffer.
        GLFW.glfwDestroyWindow(window);
    }

    private static void restoreContext(long previous, GLCapabilities previousCapabilities) {
        GLFW.glfwMakeContextCurrent(previous);
        GL.setCapabilities(previousCapabilities);
    }
}
