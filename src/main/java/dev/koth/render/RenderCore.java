package dev.koth.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.koth.data.CameraMatrices;
import java.lang.ref.Cleaner;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlBackend;
import net.minecraft.client.texture.GlTexture;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RenderCore {
    private static final Logger LOGGER = LoggerFactory.getLogger(RenderCore.class);
    public static final Cleaner CLEANER = Cleaner.create();
    public static final BufferSource BUFFER_SOURCE = new BufferSource();
    private static final List TASK_QUEUE = new ArrayList();
    public static CameraMatrices worldContext = null;
    private static Thread renderThread;
    private static long frameCount = -9223372036854775807L;
    private static volatile Boolean cachedGlAvailable = null;

    public static boolean isOpenGlAvailable() {
        Boolean cached = cachedGlAvailable;
        if (cached != null) return cached;
        // macOS / mobile GL translation layers: treat like Vulkan so raw-GL effects are skipped (see RenderCompat)
        if (RenderCompat.limited()) {
            cachedGlAvailable = false;
            return false;
        }
        try {
            var loader = net.fabricmc.loader.api.FabricLoader.getInstance();
            if (loader != null && loader.isModLoaded("vulkanmod")) {
                cachedGlAvailable = false;
                return false;
            }
        } catch (Throwable ignored) {
            // Standalone / headless test outside Fabric runtime
        }

        boolean hasGlCaps;
        try {
            hasGlCaps = org.lwjgl.opengl.GL.getCapabilities() != null;
        } catch (Throwable t) {
            return false;
        }
        if (!hasGlCaps) return false;

        try {
            if (MinecraftClient.getInstance() == null) {
                // Standalone OpenGL context (e.g. offscreen blur smoke test)
                return true;
            }
            com.mojang.blaze3d.systems.GpuDevice device = RenderSystem.getDevice();
            if (device == null) return false;
            String devName = device.getClass().getName().toLowerCase(java.util.Locale.ROOT);
            if (devName.contains("vulkan")) {
                cachedGlAvailable = false;
                return false;
            }
            // Support both direct GlBackend AND wrapped GpuDevice proxies (Iris, Lunar, Feather, Debug wrappers)
            if (device instanceof GlBackend || org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_VERSION) != null) {
                cachedGlAvailable = true;
                return true;
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isVulkanActive() {
        return !isOpenGlAvailable();
    }

    public static int getMainFramebufferId() {
        if (!isOpenGlAvailable()) return 0;
        if (dev.koth.ui.mc.StreamProofManager.shouldRedirectVisuals()) {
            int spFbo = dev.koth.ui.mc.StreamProofManager.getVisualsFramebufferId();
            if (spFbo != 0) {
                return spFbo;
            }
        }
        var fb = MinecraftClient.getInstance().getFramebuffer();
        if (fb == null || !(fb.getColorAttachment() instanceof GlTexture glTex)) return 0;
        GlBackend glBackend = unwrapGlBackend(RenderSystem.getDevice());
        if (glBackend == null) return 0;
        return glTex.getOrCreateFramebuffer(glBackend.getBufferManager(), fb.getDepthAttachment());
    }

    /** Unwraps wrapped GpuDevice proxies (Iris, Lunar, Feather, Modrinth debug wrappers) to reach GlBackend. */
    private static GlBackend unwrapGlBackend(Object device) {
        Object cur = device;
        for (int depth = 0; cur != null && depth < 4; depth++) {
            if (cur instanceof GlBackend gl) return gl;
            Object next = null;
            for (Class<?> cls = cur.getClass(); cls != null && next == null; cls = cls.getSuperclass()) {
                for (java.lang.reflect.Field f : cls.getDeclaredFields()) {
                    if (com.mojang.blaze3d.systems.GpuDevice.class.isAssignableFrom(f.getType())) {
                        try {
                            f.setAccessible(true);
                            Object val = f.get(cur);
                            if (val != null && val != cur) {
                                next = val;
                                break;
                            }
                        } catch (Throwable ignored) {}
                    }
                }
            }
            cur = next;
        }
        return null;
    }

    public static int getMainColorTextureId() {
        if (!isOpenGlAvailable()) return 0;
        var fb = MinecraftClient.getInstance().getFramebuffer();
        if (fb == null || !(fb.getColorAttachment() instanceof GlTexture glTex)) return 0;
        return glTex.getGlId();
    }

    public static int getMainDepthTextureId() {
        if (!isOpenGlAvailable()) return 0;
        var fb = MinecraftClient.getInstance().getFramebuffer();
        if (fb == null || !(fb.getDepthAttachment() instanceof GlTexture glDepth)) return 0;
        return glDepth.getGlId();
    }

    public static float getScaleFactor() {
        return MinecraftClient.getInstance().getWindow().getScaleFactor();
    }

    public static int getFramebufferHeight() {
        return MinecraftClient.getInstance().getWindow().getFramebufferHeight();
    }

    public static Vector3d toCameraRelative(CameraMatrices context, double x, double y, double z) {
        return toCameraRelative(context, x, y, z, new Vector3d());
    }

    public static Vector3d toCameraRelative(CameraMatrices context, double x, double y, double z, Vector3d dest) {
        Vec3d cameraPos = context.camera().getCameraPos();
        return dest.set(x - cameraPos.x, y - cameraPos.y, z - cameraPos.z);
    }

    public static void queueTask(Runnable task) {
        synchronized (TASK_QUEUE) {
            TASK_QUEUE.add(task);
        }
    }

    public static List drainTasks() {
        synchronized (TASK_QUEUE) {
            if (TASK_QUEUE.isEmpty()) {
                return List.of();
            }

            ArrayList drained = new ArrayList(TASK_QUEUE);
            TASK_QUEUE.clear();
            return drained;
        }
    }

    public static void runTasks(List tasks) {
        for (Runnable task : (Iterable<Runnable>)(tasks)) {
            try {
                task.run();
            } catch (Throwable throwable) {
                LOGGER.error("Render thread task failed", throwable);
            }
        }
    }

    public static void renderWorld(CameraMatrices context) {
        if (!isOpenGlAvailable()) return;
        Render2D.currentContext = context;
        Render2D.currentBuffers = BUFFER_SOURCE;
        worldContext = context;
        int prevRead = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevDraw = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            RenderEvents.WORLD_RENDER.invoker().onRender(BUFFER_SOURCE, context);
            BUFFER_SOURCE.flush(context);
        } catch (Throwable throwable) {
            LOGGER.error("World render failed", throwable);
        } finally {
            org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, prevRead);
            org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
        }
    }

    public static void renderHud(CameraMatrices context) {
        nextFrame();
        if (!isOpenGlAvailable()) return;
        if (MinecraftAccess.mc.world != null && MinecraftAccess.mc.player != null) {
            Render2D.currentContext = context;
            Render2D.currentBuffers = BUFFER_SOURCE;
            int prevRead = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER_BINDING);
            int prevDraw = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            try {
                RenderEvents.HUD_RENDER.invoker().onRender(BUFFER_SOURCE, context);
                BUFFER_SOURCE.flush(context);
                RenderEvents.AFTER_HUD_RENDER.invoker().onRender(BUFFER_SOURCE, context);
                BUFFER_SOURCE.flush(context);
            } catch (Throwable throwable) {
                LOGGER.error("HUD render failed", throwable);
            } finally {
                org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, prevRead);
                org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
            }
        }
    }

    public static void runOnRenderThread(Runnable task) {
        if (Thread.currentThread() == renderThread) {
            task.run();
        } else {
            queueTask(task);
        }
    }

    public static Object callOnRenderThread(Supplier supplier) {
        if (renderThread != null && Thread.currentThread() != renderThread) {
            CompletableFuture future = new CompletableFuture();
            queueTask((Runnable)() -> {
                try {
                    future.complete(supplier.get());
                } catch (Throwable throwable) {
                    future.completeExceptionally(throwable);
                }
            });

            try {
                return future.get(30L, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("interrupted waiting on render thread", interrupted);
            } catch (TimeoutException timeout) {
                throw new RuntimeException("timed out waiting for render thread to execute supplier", timeout);
            } catch (ExecutionException executionException) {
                Object cause = executionException.getCause() == null ? executionException : executionException.getCause();
                if (cause instanceof RuntimeException) {
                    throw (RuntimeException)cause;
                } else {
                    throw new RuntimeException((Throwable)cause);
                }
            }
        } else {
            return supplier.get();
        }
    }

    public static void setRenderThread(Thread thread) {
        renderThread = thread;
    }

    public static Thread getRenderThread() {
        return renderThread;
    }

    public static long getFrameCount() {
        return frameCount;
    }

    public static void nextFrame() {
        frameCount++;
    }
}
