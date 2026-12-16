package dev.koth.ui.world;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.GDI32;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HBITMAP;
import com.sun.jna.platform.win32.WinDef.HDC;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinDef.POINT;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.platform.win32.WinDef.WPARAM;
import com.sun.jna.platform.win32.WinGDI;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Copies another program's window (Spotify, a browser, Discord...) about 30 times a second on its own thread, and
 * passes mouse input back to it. Windows only. The program has to be open; a minimized window cannot be copied, so the
 * panel keeps its last picture until the window is restored.
 */
final class WindowCapture implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger("KOTH");
    /** PrintWindow: client area only, and ask DWM for the composed picture (GPU-drawn apps such as Chromium/Electron). */
    private static final int PW_CLIENTONLY = 1, PW_RENDERFULLCONTENT = 2;
    private static final int GWL_EXSTYLE = -20, WS_EX_TOOLWINDOW = 0x80, DWMWA_CLOAKED = 14;
    private static final int PROCESS_QUERY_LIMITED_INFORMATION = 0x1000;
    private static final int CWP_SKIPINVISIBLE = 1, CWP_SKIPDISABLED = 2, CWP_SKIPTRANSPARENT = 4;
    static final int WM_MOUSEMOVE = 0x0200, WM_LBUTTONDOWN = 0x0201, WM_LBUTTONUP = 0x0202, WM_RBUTTONDOWN = 0x0204,
        WM_RBUTTONUP = 0x0205, WM_MBUTTONDOWN = 0x0207, WM_MBUTTONUP = 0x0208, WM_MOUSEWHEEL = 0x020A;
    static final int MK_LBUTTON = 1, MK_RBUTTON = 2, MK_MBUTTON = 0x10;
    private static final long FRAME_NANOS = 33_000_000L;

    /** user32 calls the JNA platform interface does not declare. */
    private interface User32Extra extends StdCallLibrary {
        User32Extra INSTANCE = Native.load("user32", User32Extra.class, W32APIOptions.DEFAULT_OPTIONS);

        boolean IsIconic(HWND hwnd);

        boolean ClientToScreen(HWND hwnd, POINT point);

        boolean ScreenToClient(HWND hwnd, POINT point);

        HWND ChildWindowFromPointEx(HWND parent, POINT.ByValue point, int flags);
    }

    private interface DwmApi extends StdCallLibrary {
        DwmApi INSTANCE = Native.load("dwmapi", DwmApi.class);

        int DwmGetWindowAttribute(HWND hwnd, int attribute, IntByReference value, int size);
    }

    /** A top-level window you can show: its program (e.g. "Spotify") and its title. */
    record AppWindow(HWND hwnd, String program, String title, String path) {
        String label() {
            String shortTitle = title.length() > 42 ? title.substring(0, 41) + "…" : title;
            return shortTitle.equalsIgnoreCase(program) ? program : program + " - " + shortTitle;
        }
    }

    enum Status { STARTING, LIVE, MINIMIZED, GONE }

    static boolean supported() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    }

    /** Programs with a visible window, Spotify first, then by name. */
    static List<AppWindow> windows() {
        List<AppWindow> found = new ArrayList<>();
        if (!supported()) return found;
        long self = ProcessHandle.current().pid();
        try {
            User32.INSTANCE.EnumWindows((hwnd, data) -> {
                try {
                    AppWindow window = describe(hwnd, self);
                    if (window != null) found.add(window);
                } catch (RuntimeException ignored) {
                    // A window that closes while it is listed.
                }
                return true;
            }, null);
        } catch (RuntimeException | LinkageError error) {
            LOG.warn("Could not list windows", error);
        }
        found.sort(Comparator.comparing((AppWindow window) -> !window.program().equalsIgnoreCase("Spotify"))
            .thenComparing(window -> window.program().toLowerCase(Locale.ROOT)));
        return found;
    }

    /** The window of a program by name (e.g. "Spotify"), or null when it is not open. */
    static AppWindow find(String program) {
        for (AppWindow window : windows()) if (window.program().equalsIgnoreCase(program)) return window;
        return null;
    }

    private static AppWindow describe(HWND hwnd, long self) {
        User32 user32 = User32.INSTANCE;
        if (!user32.IsWindowVisible(hwnd)) return null;
        if ((user32.GetWindowLongPtr(hwnd, GWL_EXSTYLE).longValue() & WS_EX_TOOLWINDOW) != 0) return null;
        IntByReference cloaked = new IntByReference();
        if (DwmApi.INSTANCE.DwmGetWindowAttribute(hwnd, DWMWA_CLOAKED, cloaked, 4) == 0 && cloaked.getValue() != 0) return null;
        char[] text = new char[512];
        int length = user32.GetWindowText(hwnd, text, text.length);
        if (length <= 0) return null;
        IntByReference pid = new IntByReference();
        user32.GetWindowThreadProcessId(hwnd, pid);
        if (pid.getValue() == self || pid.getValue() == 0) return null;
        String path = programPath(pid.getValue());
        String program = path == null ? null : programName(path);
        if (program == null || program.equalsIgnoreCase("explorer") || program.equalsIgnoreCase("TextInputHost")
            || program.equalsIgnoreCase("ApplicationFrameHost")) return null;
        return new AppWindow(hwnd, program, new String(text, 0, length), path);
    }

    private static String programName(String full) {
        String file = full.substring(Math.max(full.lastIndexOf('\\'), full.lastIndexOf('/')) + 1);
        return file.toLowerCase(Locale.ROOT).endsWith(".exe") ? file.substring(0, file.length() - 4) : file;
    }

    /** How a window draws: Chromium-family windows (Electron apps, Chrome, Edge) and WebView2 apps ignore posted clicks. */
    static ChromiumControl.Engine engine(HWND hwnd) {
        try {
            String top = className(hwnd);
            if (top.equals("Chrome_WidgetWin_1")) return ChromiumControl.Engine.CHROMIUM;
            boolean[] webview = new boolean[1];
            User32.INSTANCE.EnumChildWindows(hwnd, (child, data) -> {
                String name = className(child);
                if (name.startsWith("Chrome_WidgetWin") || name.equals("Chrome_RenderWidgetHostHWND")) {
                    webview[0] = true;
                    return false;
                }
                return true;
            }, null);
            return webview[0] ? ChromiumControl.Engine.WEBVIEW : ChromiumControl.Engine.NATIVE;
        } catch (RuntimeException | LinkageError error) {
            return ChromiumControl.Engine.NATIVE;
        }
    }

    private static String className(HWND hwnd) {
        char[] name = new char[256];
        int length = User32.INSTANCE.GetClassName(hwnd, name, name.length);
        return length <= 0 ? "" : new String(name, 0, length);
    }

    private static String programPath(int pid) {
        WinNT.HANDLE process = Kernel32.INSTANCE.OpenProcess(PROCESS_QUERY_LIMITED_INFORMATION, false, pid);
        if (process == null) return null;
        try {
            char[] path = new char[1024];
            IntByReference size = new IntByReference(path.length);
            if (!Kernel32.INSTANCE.QueryFullProcessImageName(process, 0, path, size)) return null;
            return new String(path, 0, size.getValue());
        } finally {
            Kernel32.INSTANCE.CloseHandle(process);
        }
    }

    final AppWindow window;
    private final Thread thread;
    private volatile boolean running = true;
    private volatile Status status = Status.STARTING;
    private final Object lock = new Object();
    /** The newest picture (RGBA, top row first) and a spare the capture thread fills next. */
    private ByteBuffer ready, spare;
    private int readyWidth, readyHeight;
    private long readySerial, takenSerial;
    private int[] pixels = new int[0];

    WindowCapture(AppWindow window) {
        this.window = window;
        thread = new Thread(this::run, "KOTH window capture (" + window.program() + ")");
        thread.setDaemon(true);
        thread.start();
    }

    Status status() {
        return status;
    }

    /** Hands the newest picture to {@code upload} if there is one it has not seen yet. Render thread. */
    boolean take(FrameSink upload) {
        synchronized (lock) {
            if (ready == null || readySerial == takenSerial) return false;
            takenSerial = readySerial;
            ready.position(0);
            upload.accept(ready, readyWidth, readyHeight);
            return true;
        }
    }

    interface FrameSink {
        void accept(ByteBuffer rgba, int width, int height);
    }

    private void run() {
        User32 user32 = User32.INSTANCE;
        GDI32 gdi32 = GDI32.INSTANCE;
        HDC screen = user32.GetDC(null);
        HDC memory = gdi32.CreateCompatibleDC(screen);
        HBITMAP bitmap = null;
        WinNT.HANDLE previous = null;
        Pointer bits = null;
        int width = 0, height = 0;
        try {
            while (running) {
                long started = System.nanoTime();
                if (!user32.IsWindow(window.hwnd())) {
                    status = Status.GONE;
                    break;
                }
                if (User32Extra.INSTANCE.IsIconic(window.hwnd())) {
                    status = Status.MINIMIZED;
                    sleep(250_000_000L);
                    continue;
                }
                RECT client = new RECT();
                if (!user32.GetClientRect(window.hwnd(), client)) {
                    sleep(FRAME_NANOS);
                    continue;
                }
                int w = client.right - client.left, h = client.bottom - client.top;
                if (w < 2 || h < 2) {
                    sleep(FRAME_NANOS);
                    continue;
                }
                if (w != width || h != height || bitmap == null) {
                    if (previous != null) gdi32.SelectObject(memory, previous);
                    if (bitmap != null) gdi32.DeleteObject(bitmap);
                    WinGDI.BITMAPINFO info = new WinGDI.BITMAPINFO();
                    info.bmiHeader.biWidth = w;
                    info.bmiHeader.biHeight = -h; // top-down rows
                    info.bmiHeader.biPlanes = 1;
                    info.bmiHeader.biBitCount = 32;
                    info.bmiHeader.biCompression = WinGDI.BI_RGB;
                    PointerByReference out = new PointerByReference();
                    bitmap = gdi32.CreateDIBSection(memory, info, WinGDI.DIB_RGB_COLORS, out, null, 0);
                    if (bitmap == null) {
                        sleep(250_000_000L);
                        continue;
                    }
                    bits = out.getValue();
                    previous = gdi32.SelectObject(memory, bitmap);
                    width = w;
                    height = h;
                    pixels = new int[w * h];
                }
                if (!user32.PrintWindow(window.hwnd(), memory, PW_CLIENTONLY | PW_RENDERFULLCONTENT)) {
                    sleep(FRAME_NANOS);
                    continue;
                }
                bits.read(0, pixels, 0, width * height);
                publish(width, height);
                status = Status.LIVE;
                sleep(FRAME_NANOS - (System.nanoTime() - started));
            }
        } catch (RuntimeException | LinkageError error) {
            LOG.warn("Window capture of {} stopped", window.program(), error);
            status = Status.GONE;
        } finally {
            if (previous != null) gdi32.SelectObject(memory, previous);
            if (bitmap != null) gdi32.DeleteObject(bitmap);
            if (memory != null) gdi32.DeleteDC(memory);
            if (screen != null) user32.ReleaseDC(null, screen);
        }
    }

    /** BGRA from GDI (alpha undefined) to opaque RGBA, into the spare buffer, then swaps it in. */
    private void publish(int width, int height) {
        int count = width * height;
        ByteBuffer target = spare;
        if (target == null || target.capacity() != count * 4) {
            target = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.LITTLE_ENDIAN);
        }
        for (int i = 0; i < count; i++) {
            int p = pixels[i];
            pixels[i] = 0xFF000000 | (p & 0xFF) << 16 | (p & 0xFF00) | (p >>> 16 & 0xFF);
        }
        target.clear();
        target.asIntBuffer().put(pixels, 0, count);
        target.limit(count * 4);
        synchronized (lock) {
            spare = ready;
            ready = target;
            readyWidth = width;
            readyHeight = height;
            readySerial++;
        }
    }

    private static void sleep(long nanos) {
        if (nanos <= 0) return;
        try {
            Thread.sleep(nanos / 1_000_000L, (int)(nanos % 1_000_000L));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    // ---- input: mouse messages posted to the window (or the child under the point) ----

    /** Sends a mouse message at a point of the window's client area. */
    void mouse(int message, int keys, int x, int y, int wheel) {
        if (!running || !User32.INSTANCE.IsWindow(window.hwnd())) return;
        try {
            POINT screen = new POINT(x, y);
            User32Extra.INSTANCE.ClientToScreen(window.hwnd(), screen);
            HWND target = window.hwnd();
            for (int depth = 0; depth < 8; depth++) {
                POINT local = new POINT(screen.x, screen.y);
                User32Extra.INSTANCE.ScreenToClient(target, local);
                HWND child = User32Extra.INSTANCE.ChildWindowFromPointEx(target, new POINT.ByValue(local.x, local.y),
                    CWP_SKIPINVISIBLE | CWP_SKIPDISABLED | CWP_SKIPTRANSPARENT);
                if (child == null || child.equals(target)) break;
                target = child;
            }
            long lParam;
            long wParam = keys;
            if (message == WM_MOUSEWHEEL) {
                lParam = pack(screen.x, screen.y);
                wParam |= (long)(wheel & 0xFFFF) << 16;
            } else {
                POINT local = new POINT(screen.x, screen.y);
                User32Extra.INSTANCE.ScreenToClient(target, local);
                lParam = pack(local.x, local.y);
            }
            User32.INSTANCE.PostMessage(target, message, new WPARAM(wParam), new LPARAM(lParam));
        } catch (RuntimeException | LinkageError error) {
            LOG.warn("Could not send input to {}", window.program(), error);
        }
    }

    private static long pack(int low, int high) {
        return (low & 0xFFFFL) | (high & 0xFFFFL) << 16;
    }

    @Override
    public void close() {
        running = false;
        thread.interrupt();
    }
}
