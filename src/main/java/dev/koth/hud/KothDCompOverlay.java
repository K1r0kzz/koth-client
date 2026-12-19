package dev.koth.hud;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.opengl.EXTMemoryObject;
import org.lwjgl.opengl.EXTMemoryObjectWin32;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.opengl.WGL;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.SharedLibrary;

/**
 * The private frame, shown through DirectComposition instead of a swap chain.
 *
 * <p>OBS Game Capture and Discord hook SwapBuffers and IDXGISwapChain::Present and record the first window in the
 * process that presents. This surface never presents: Minecraft's frame is copied into a D3D11 texture shared with
 * OpenGL (WGL_NV_DX_interop), then into a DirectComposition surface that Windows composes over the game window.
 * The game window keeps presenting the public frame, so that is the only one a hook can see, and the window itself
 * is excluded from window, display and Windows Graphics Capture.
 */
final class KothDCompOverlay implements KothCaptureSurface {
    // Vtable slots, counted from the Windows SDK 10.0.26100 headers (d3d11.h, dxgi.h, dcomp.h).
    private static final int QUERY_INTERFACE = 0;
    private static final int DEVICE_CREATE_TEXTURE_2D = 5;
    private static final int CONTEXT_COPY_SUBRESOURCE_REGION = 46;
    private static final int FACTORY1_ENUM_ADAPTERS1 = 12;
    private static final int ADAPTER1_GET_DESC1 = 10;
    private static final int DCOMP_COMMIT = 3;
    private static final int DCOMP_CREATE_TARGET_FOR_HWND = 6;
    private static final int DCOMP_CREATE_VISUAL = 7;
    private static final int DCOMP_CREATE_SURFACE = 8;
    private static final int TARGET_SET_ROOT = 3;
    private static final int VISUAL_SET_CONTENT = 15;
    private static final int SURFACE_BEGIN_DRAW = 3;
    private static final int SURFACE_END_DRAW = 4;

    private static final int DXGI_FORMAT_B8G8R8A8_UNORM = 87;
    private static final int DXGI_ALPHA_MODE_IGNORE = 3;
    private static final int D3D11_BIND_SHADER_RESOURCE = 0x8;
    private static final int D3D11_BIND_RENDER_TARGET = 0x20;
    private static final int D3D11_CREATE_DEVICE_BGRA_SUPPORT = 0x20;
    private static final int D3D11_SDK_VERSION = 7;
    private static final int D3D_DRIVER_TYPE_UNKNOWN = 0;
    private static final int D3D_DRIVER_TYPE_HARDWARE = 1;
    private static final int DXGI_ADAPTER_FLAG_SOFTWARE = 2;
    private static final int DXGI_ERROR_NOT_FOUND = 0x887A0002;
    private static final int WGL_ACCESS_WRITE_DISCARD_NV = 0x0002;
    private static final int EXCLUDE_FROM_CAPTURE = 0x11;
    private static final int GWLP_HWNDPARENT = -8;
    private static final int GWL_EXSTYLE = -20;
    private static final long WS_EX_TOOLWINDOW = 0x80L;
    private static final long WS_EX_NOACTIVATE = 0x08000000L;

    private static final ByteBuffer IID_DXGI_FACTORY1 = KothNative.guid("770aae78-f26f-4dba-a829-253c83d1b387");
    private static final ByteBuffer IID_DXGI_DEVICE = KothNative.guid("54ec77fa-1377-44e6-8c32-88fd5f44c84c");
    private static final ByteBuffer IID_D3D11_TEXTURE_2D = KothNative.guid("6f15aaf2-d208-4e89-9ab4-489535d34f9c");
    private static final ByteBuffer IID_DCOMP_DEVICE = KothNative.guid("c37ea93a-e7aa-450d-b16f-9746cb0407f3");

    private final long owner;
    private final long window;
    private final long hwnd;
    private final SharedLibrary d3d11;
    private final SharedLibrary dxgi;
    private final SharedLibrary dcomp;
    private final SharedLibrary user32;
    private final long wglOpenDevice;
    private final long wglCloseDevice;
    private final long wglRegister;
    private final long wglUnregister;
    private final long wglLock;
    private final long wglUnlock;
    private final String adapterName;

    private long device;
    private long context;
    private long interopDevice;
    private long compositor;
    private long target;
    private long visual;

    private long surface;
    private long sharedTexture;
    private long sharedHandle;
    private int glTexture;
    private int drawFramebuffer;
    private int readFramebuffer;
    private int surfaceWidth;
    private int surfaceHeight;

    private final int[] x = new int[1];
    private final int[] y = new int[1];
    private final int[] width = new int[1];
    private final int[] height = new int[1];
    private int lastX = Integer.MIN_VALUE;
    private int lastY = Integer.MIN_VALUE;
    private int lastWidth;
    private int lastHeight;
    private boolean visible;
    private boolean closed;
    /** Off only in the standalone surface test, which cannot always take the foreground. */
    boolean followOwnerFocus = true;

    /** Must run on the render thread with Minecraft's OpenGL context current. */
    KothDCompOverlay(long owner) {
        this.owner = owner;
        wglOpenDevice = WGL.wglGetProcAddress("wglDXOpenDeviceNV");
        wglCloseDevice = WGL.wglGetProcAddress("wglDXCloseDeviceNV");
        wglRegister = WGL.wglGetProcAddress("wglDXRegisterObjectNV");
        wglUnregister = WGL.wglGetProcAddress("wglDXUnregisterObjectNV");
        wglLock = WGL.wglGetProcAddress("wglDXLockObjectsNV");
        wglUnlock = WGL.wglGetProcAddress("wglDXUnlockObjectsNV");
        if (wglOpenDevice == 0 || wglCloseDevice == 0 || wglRegister == 0 || wglUnregister == 0
            || wglLock == 0 || wglUnlock == 0) {
            throw new UnsupportedOperationException("The graphics driver has no WGL_NV_DX_interop");
        }
        d3d11 = KothNative.library("d3d11");
        dxgi = KothNative.library("dxgi");
        dcomp = KothNative.library("dcomp");
        user32 = KothNative.library("user32");
        long createdWindow = 0;
        try {
            long adapter = findAdapter();
            adapterName = adapterName(adapter);
            createDevice(adapter);
            KothNative.release(adapter);
            interopDevice = KothNative.call(wglOpenDevice, device);
            if (interopDevice == 0) throw new UnsupportedOperationException("OpenGL could not open the D3D11 device");
            createCompositor();
            createdWindow = createWindow();
            window = createdWindow;
            hwnd = GLFWNativeWin32.glfwGetWin32Window(window);
            excludeFromCapture();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer out = stack.callocPointer(1);
                KothNative.check(KothNative.hr(compositor, DCOMP_CREATE_TARGET_FOR_HWND, hwnd, 1, out.address()),
                    "CreateTargetForHwnd");
                target = out.get(0);
                KothNative.check(KothNative.hr(compositor, DCOMP_CREATE_VISUAL, out.address()), "CreateVisual");
                visual = out.get(0);
                KothNative.check(KothNative.hr(target, TARGET_SET_ROOT, visual), "SetRoot");
            }
            readFramebuffer = GL30C.glGenFramebuffers();
            drawFramebuffer = GL30C.glGenFramebuffers();
        } catch (RuntimeException | LinkageError failure) {
            releaseAll();
            if (createdWindow != 0) GLFW.glfwDestroyWindow(createdWindow);
            closeLibraries();
            throw failure;
        }
    }

    String adapter() {
        return adapterName;
    }

    @Override
    public boolean safeFromGameCapture() {
        return true;
    }

    // ---- setup ------------------------------------------------------------------------------------------------

    /** The DXGI adapter OpenGL renders on, so the interop texture lives on the same GPU (hybrid laptops). */
    private long findAdapter() {
        GLCapabilities caps = GL.getCapabilities();
        long luid = 0;
        boolean haveLuid = false;
        if (caps.GL_EXT_memory_object && caps.GL_EXT_memory_object_win32) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer bytes = stack.calloc(EXTMemoryObjectWin32.GL_LUID_SIZE_EXT);
                EXTMemoryObject.glGetUnsignedBytevEXT(EXTMemoryObjectWin32.GL_DEVICE_LUID_EXT, bytes);
                if (GL11C.glGetError() == GL11C.GL_NO_ERROR) {
                    luid = bytes.order(java.nio.ByteOrder.LITTLE_ENDIAN).getLong(0);
                    haveLuid = luid != 0;
                }
            }
        }
        String vendor = String.valueOf(GL11C.glGetString(GL11C.GL_VENDOR)).toLowerCase(java.util.Locale.ROOT);
        int vendorId = vendor.contains("nvidia") ? 0x10DE
            : vendor.contains("amd") || vendor.contains("ati ") || vendor.contains("advanced micro") ? 0x1002
            : vendor.contains("intel") ? 0x8086 : 0;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer out = stack.callocPointer(1);
            KothNative.check((int) KothNative.call(dxgi.getFunctionAddress("CreateDXGIFactory1"),
                MemoryUtil.memAddress(IID_DXGI_FACTORY1), out.address()), "CreateDXGIFactory1");
            long factory = out.get(0);
            try {
                long byVendor = 0;
                ByteBuffer desc = stack.calloc(320);
                for (int index = 0; index < 16; index++) {
                    int hr = KothNative.hr(factory, FACTORY1_ENUM_ADAPTERS1, index, out.address());
                    if (hr == DXGI_ERROR_NOT_FOUND) break;
                    KothNative.check(hr, "EnumAdapters1");
                    long adapter = out.get(0);
                    KothNative.check(KothNative.hr(adapter, ADAPTER1_GET_DESC1, MemoryUtil.memAddress(desc)), "GetDesc1");
                    int adapterVendor = desc.getInt(256);
                    long adapterLuid = (desc.getInt(296) & 0xFFFFFFFFL) | ((long) desc.getInt(300) << 32);
                    boolean software = (desc.getInt(304) & DXGI_ADAPTER_FLAG_SOFTWARE) != 0;
                    if (!software && haveLuid && adapterLuid == luid) {
                        KothNative.release(byVendor);
                        return adapter;
                    }
                    if (!software && byVendor == 0 && vendorId != 0 && adapterVendor == vendorId) {
                        byVendor = adapter;
                    } else {
                        KothNative.release(adapter);
                    }
                }
                return byVendor;
            } finally {
                KothNative.release(factory);
            }
        }
    }

    private static String adapterName(long adapter) {
        if (adapter == 0) return "default adapter";
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer desc = stack.calloc(320);
            if (KothNative.hr(adapter, ADAPTER1_GET_DESC1, MemoryUtil.memAddress(desc)) < 0) return "unknown adapter";
            return MemoryUtil.memUTF16(MemoryUtil.memAddress(desc)).trim();
        }
    }

    private void createDevice(long adapter) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer outDevice = stack.callocPointer(1);
            PointerBuffer outContext = stack.callocPointer(1);
            IntBuffer level = stack.callocInt(1);
            int hr = (int) KothNative.call(d3d11.getFunctionAddress("D3D11CreateDevice"),
                adapter, adapter != 0 ? D3D_DRIVER_TYPE_UNKNOWN : D3D_DRIVER_TYPE_HARDWARE, 0,
                D3D11_CREATE_DEVICE_BGRA_SUPPORT, 0, 0, D3D11_SDK_VERSION,
                outDevice.address(), MemoryUtil.memAddress(level), outContext.address());
            KothNative.check(hr, "D3D11CreateDevice");
            device = outDevice.get(0);
            context = outContext.get(0);
        }
    }

    private void createCompositor() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer out = stack.callocPointer(1);
            KothNative.check(KothNative.hr(device, QUERY_INTERFACE, MemoryUtil.memAddress(IID_DXGI_DEVICE), out.address()),
                "QueryInterface(IDXGIDevice)");
            long dxgiDevice = out.get(0);
            try {
                KothNative.check((int) KothNative.call(dcomp.getFunctionAddress("DCompositionCreateDevice"),
                    dxgiDevice, MemoryUtil.memAddress(IID_DCOMP_DEVICE), out.address()), "DCompositionCreateDevice");
                compositor = out.get(0);
            } finally {
                KothNative.release(dxgiDevice);
            }
        }
    }

    private long createWindow() {
        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_NO_API);
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_MOUSE_PASSTHROUGH, GLFW.GLFW_TRUE);
        try {
            long created = GLFW.glfwCreateWindow(64, 64, "KOTH", 0, 0);
            if (created == 0) throw new IllegalStateException("Could not create the KOTH display surface");
            return created;
        } finally {
            GLFW.glfwDefaultWindowHints();
        }
    }

    private void excludeFromCapture() {
        long ownerHwnd = GLFWNativeWin32.glfwGetWin32Window(owner);
        long setLong = user32.getFunctionAddress("SetWindowLongPtrW");
        long getLong = user32.getFunctionAddress("GetWindowLongPtrW");
        long setAffinity = user32.getFunctionAddress("SetWindowDisplayAffinity");
        long getAffinity = user32.getFunctionAddress("GetWindowDisplayAffinity");
        if (setLong == 0 || getLong == 0 || setAffinity == 0 || getAffinity == 0) {
            throw new IllegalStateException("Windows capture exclusion API unavailable");
        }
        KothNative.call(setLong, hwnd, GWLP_HWNDPARENT, ownerHwnd);
        long style = KothNative.call(getLong, hwnd, GWL_EXSTYLE);
        KothNative.call(setLong, hwnd, GWL_EXSTYLE, style | WS_EX_TOOLWINDOW | WS_EX_NOACTIVATE);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer affinity = stack.callocInt(1);
            if ((int) KothNative.call(setAffinity, hwnd, EXCLUDE_FROM_CAPTURE) == 0
                || (int) KothNative.call(getAffinity, hwnd, MemoryUtil.memAddress(affinity)) == 0
                || affinity.get(0) != EXCLUDE_FROM_CAPTURE) {
                throw new IllegalStateException("Windows did not confirm capture exclusion");
            }
        }
    }

    /** The shared texture and the composition surface, at the size of Minecraft's frame. */
    private void ensureSurface(int width, int height) {
        if (surface != 0 && surfaceWidth == width && surfaceHeight == height) return;
        releaseSurface();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer desc = stack.calloc(44);
            desc.putInt(0, width).putInt(4, height).putInt(8, 1).putInt(12, 1)
                .putInt(16, DXGI_FORMAT_B8G8R8A8_UNORM).putInt(20, 1).putInt(24, 0)
                .putInt(28, 0).putInt(32, D3D11_BIND_SHADER_RESOURCE | D3D11_BIND_RENDER_TARGET)
                .putInt(36, 0).putInt(40, 0);
            PointerBuffer out = stack.callocPointer(1);
            KothNative.check(KothNative.hr(device, DEVICE_CREATE_TEXTURE_2D, MemoryUtil.memAddress(desc), 0,
                out.address()), "CreateTexture2D");
            sharedTexture = out.get(0);

            glTexture = GL11C.glGenTextures();
            sharedHandle = KothNative.call(wglRegister, interopDevice, sharedTexture, glTexture,
                GL11C.GL_TEXTURE_2D, WGL_ACCESS_WRITE_DISCARD_NV);
            if (sharedHandle == 0) throw new IllegalStateException("OpenGL could not share the D3D11 texture");

            KothNative.check(KothNative.hr(compositor, DCOMP_CREATE_SURFACE, width, height,
                DXGI_FORMAT_B8G8R8A8_UNORM, DXGI_ALPHA_MODE_IGNORE, out.address()), "CreateSurface");
            surface = out.get(0);
            KothNative.check(KothNative.hr(visual, VISUAL_SET_CONTENT, surface), "SetContent");
        }
        int previousDraw = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
        GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
        GL30C.glFramebufferTexture2D(GL30C.GL_DRAW_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0,
            GL11C.GL_TEXTURE_2D, glTexture, 0);
        GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, previousDraw);
        surfaceWidth = width;
        surfaceHeight = height;
    }

    // ---- per frame --------------------------------------------------------------------------------------------

    @Override
    public void present(int texture, int sourceWidth, int sourceHeight) {
        if (closed) return;
        if (followOwnerFocus && GLFW.glfwGetWindowAttrib(owner, GLFW.GLFW_FOCUSED) == GLFW.GLFW_FALSE
            || GLFW.glfwGetWindowAttrib(owner, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE
            || sourceWidth <= 0 || sourceHeight <= 0) {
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
        ensureSurface(sourceWidth, sourceHeight);
        copyIntoSharedTexture(texture, sourceWidth, sourceHeight);
        if (!copyIntoSurface()) return;
        if (!visible) {
            GLFW.glfwShowWindow(window);
            visible = true;
        }
    }

    /** OpenGL side: Minecraft's texture, flipped to top-down rows, into the texture D3D11 shares. */
    private void copyIntoSharedTexture(int texture, int sourceWidth, int sourceHeight) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer handles = stack.mallocPointer(1).put(0, sharedHandle);
            if ((int) KothNative.call(wglLock, interopDevice, 1, handles.address()) == 0) {
                throw new IllegalStateException("OpenGL could not lock the shared texture");
            }
            int previousRead = GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
            int previousDraw = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
            boolean scissor = GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST);
            ByteBuffer mask = stack.malloc(4);
            GL11C.glGetBooleanv(GL11C.GL_COLOR_WRITEMASK, mask);
            try {
                if (scissor) GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
                GL11C.glColorMask(true, true, true, true);
                GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, readFramebuffer);
                GL30C.glFramebufferTexture2D(GL30C.GL_READ_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0,
                    GL11C.GL_TEXTURE_2D, texture, 0);
                GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
                GL30C.glBlitFramebuffer(0, 0, sourceWidth, sourceHeight, 0, sourceHeight, sourceWidth, 0,
                    GL11C.GL_COLOR_BUFFER_BIT, GL11C.GL_NEAREST);
                GL30C.glFramebufferTexture2D(GL30C.GL_READ_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0,
                    GL11C.GL_TEXTURE_2D, 0, 0);
            } finally {
                GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, previousRead);
                GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, previousDraw);
                GL11C.glColorMask(mask.get(0) != 0, mask.get(1) != 0, mask.get(2) != 0, mask.get(3) != 0);
                if (scissor) GL11C.glEnable(GL11C.GL_SCISSOR_TEST);
                KothNative.call(wglUnlock, interopDevice, 1, handles.address());
            }
        }
    }

    /** D3D11 side: the shared texture into the composition surface, then one commit. No Present anywhere. */
    private boolean copyIntoSurface() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer out = stack.callocPointer(1);
            IntBuffer offset = stack.callocInt(2);
            int hr = KothNative.hr(surface, SURFACE_BEGIN_DRAW, 0, MemoryUtil.memAddress(IID_D3D11_TEXTURE_2D),
                out.address(), MemoryUtil.memAddress(offset));
            if (hr < 0) return false;
            long drawTexture = out.get(0);
            try {
                KothNative.com(context, CONTEXT_COPY_SUBRESOURCE_REGION, drawTexture, 0,
                    offset.get(0), offset.get(1), 0, sharedTexture, 0, 0);
            } finally {
                KothNative.release(drawTexture);
                KothNative.hr(surface, SURFACE_END_DRAW);
            }
            KothNative.check(KothNative.hr(compositor, DCOMP_COMMIT), "Commit");
            return true;
        }
    }

    @Override
    public void hide() {
        if (visible && !closed) {
            GLFW.glfwHideWindow(window);
            visible = false;
        }
    }

    @Override
    public void close() {
        if (closed) return;
        hide();
        closed = true;
        releaseAll();
        GLFW.glfwDestroyWindow(window);
        closeLibraries();
    }

    // ---- teardown ---------------------------------------------------------------------------------------------

    private void releaseSurface() {
        if (sharedHandle != 0) {
            KothNative.call(wglUnregister, interopDevice, sharedHandle);
            sharedHandle = 0;
        }
        if (glTexture != 0) {
            GL11C.glDeleteTextures(glTexture);
            glTexture = 0;
        }
        KothNative.release(sharedTexture);
        sharedTexture = 0;
        if (surface != 0 && visual != 0) KothNative.hr(visual, VISUAL_SET_CONTENT, 0);
        KothNative.release(surface);
        surface = 0;
        surfaceWidth = surfaceHeight = 0;
    }

    private void releaseAll() {
        releaseSurface();
        if (drawFramebuffer != 0) GL30C.glDeleteFramebuffers(drawFramebuffer);
        if (readFramebuffer != 0) GL30C.glDeleteFramebuffers(readFramebuffer);
        drawFramebuffer = readFramebuffer = 0;
        if (target != 0) KothNative.hr(target, TARGET_SET_ROOT, 0);
        KothNative.release(visual);
        KothNative.release(target);
        if (compositor != 0) KothNative.hr(compositor, DCOMP_COMMIT);
        KothNative.release(compositor);
        visual = target = compositor = 0;
        if (interopDevice != 0) KothNative.call(wglCloseDevice, interopDevice);
        interopDevice = 0;
        KothNative.release(context);
        KothNative.release(device);
        context = device = 0;
    }

    private void closeLibraries() {
        for (SharedLibrary library : new SharedLibrary[] {d3d11, dxgi, dcomp, user32}) {
            if (library != null) library.close();
        }
    }
}
