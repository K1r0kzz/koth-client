package dev.koth.util;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.BaseTSD.SIZE_T;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.win32.StdCallLibrary;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import javax.imageio.ImageIO;

/**
 * Puts a picture on the Windows clipboard with Windows' own clipboard functions, inside the game (Java's clipboard does
 * not work next to GLFW). Windows only; call it off the render thread.
 */
public final class WindowsClipboard {
    private static final int CF_DIB = 8, GMEM_MOVEABLE = 0x0002;
    private static final int HEADER = 40, OPEN_TRIES = 10;
    /** Parent of invisible windows: (HWND) -3. JNA's own constant is not sign-extended, which 64-bit Windows refuses. */
    private static final HWND MESSAGE_ONLY = new HWND(new Pointer(-3));

    /** user32 calls the JNA platform interface does not declare. */
    private interface Clipboard extends StdCallLibrary {
        Clipboard INSTANCE = Native.load("user32", Clipboard.class);

        boolean OpenClipboard(HWND owner);

        boolean EmptyClipboard();

        Pointer SetClipboardData(int format, Pointer memory);

        boolean CloseClipboard();

        int RegisterClipboardFormatW(WString name);
    }

    private interface GlobalMemory extends StdCallLibrary {
        GlobalMemory INSTANCE = Native.load("kernel32", GlobalMemory.class);

        Pointer GlobalAlloc(int flags, SIZE_T bytes);

        Pointer GlobalLock(Pointer memory);

        boolean GlobalUnlock(Pointer memory);

        Pointer GlobalFree(Pointer memory);
    }

    private WindowsClipboard() {}

    /**
     * Copies a PNG as a picture any program can paste: the PNG itself, for programs that read it (Discord, browsers),
     * and a plain bitmap for the rest. False when another program keeps the clipboard busy or Windows refuses it.
     */
    public static boolean copyPicture(File file) throws IOException {
        byte[] png = Files.readAllBytes(file.toPath());
        BufferedImage picture = ImageIO.read(new ByteArrayInputStream(png));
        if (picture == null) throw new IOException("Not a picture: " + file.getName());
        byte[] bitmap = bitmap(picture);
        // The clipboard needs an owner window: an invisible one, gone as soon as the copy is done.
        HWND owner = User32.INSTANCE.CreateWindowEx(0, "STATIC", null, 0, 0, 0, 0, 0, MESSAGE_ONLY, null, null, null);
        if (owner == null) throw new IOException("Windows gave no window for the clipboard");
        try {
            if (!open(owner)) return false;
            try {
                if (!Clipboard.INSTANCE.EmptyClipboard()) return false;
                int pngFormat = Clipboard.INSTANCE.RegisterClipboardFormatW(new WString("PNG"));
                if (pngFormat != 0) put(pngFormat, png);
                return put(CF_DIB, bitmap);
            } finally {
                Clipboard.INSTANCE.CloseClipboard();
            }
        } finally {
            User32.INSTANCE.DestroyWindow(owner);
        }
    }

    /** Another program may hold the clipboard for a moment: tries for about a second. */
    private static boolean open(HWND owner) {
        for (int attempt = 0; attempt < OPEN_TRIES; attempt++) {
            if (Clipboard.INSTANCE.OpenClipboard(owner)) return true;
            try {
                Thread.sleep(100);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }

    /** Hands a copy of the data to the clipboard, which owns that memory from then on. */
    private static boolean put(int format, byte[] data) {
        Pointer memory = GlobalMemory.INSTANCE.GlobalAlloc(GMEM_MOVEABLE, new SIZE_T(data.length));
        if (memory == null) return false;
        Pointer target = GlobalMemory.INSTANCE.GlobalLock(memory);
        if (target != null) {
            target.write(0, data, 0, data.length);
            GlobalMemory.INSTANCE.GlobalUnlock(memory);
            if (Clipboard.INSTANCE.SetClipboardData(format, memory) != null) return true;
        }
        GlobalMemory.INSTANCE.GlobalFree(memory);
        return false;
    }

    /** The picture as CF_DIB: a BITMAPINFOHEADER and 24-bit rows, bottom row first, each padded to 4 bytes. */
    static byte[] bitmap(BufferedImage picture) {
        int width = picture.getWidth(), height = picture.getHeight(), stride = (width * 3 + 3) & ~3;
        ByteBuffer out = ByteBuffer.allocate(Math.addExact(HEADER, Math.multiplyExact(stride, height))).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt(HEADER).putInt(width).putInt(height).putShort((short) 1).putShort((short) 24);
        out.putInt(0).putInt(stride * height).putInt(0).putInt(0).putInt(0).putInt(0);
        int[] row = new int[width];
        for (int y = height - 1; y >= 0; y--) {
            picture.getRGB(0, y, width, 1, row, 0, width);
            int at = out.position();
            for (int color : row) out.put((byte) color).put((byte) (color >> 8)).put((byte) (color >> 16));
            out.position(at + stride);
        }
        return out.array();
    }
}
