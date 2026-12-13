package dev.koth.ui.mc;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.zip.Inflater;
import javax.imageio.ImageIO;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;

/**
 * Loads PNG assets into GL textures using a 100% pure-Java PNG decoder (java.util.zip.Inflater).
 * Zero native STBImage calls (eliminates lwjgl_stb.dll EXCEPTION_ACCESS_VIOLATION crashes on
 * 2-channel Grayscale+Alpha PNGs in Minecraft 1.21.11) and zero AWT dependency on standard PNGs
 * (safe on Windows, macOS, Linux, and headless/minimal JREs).
 */
public final class Icons {
    private Icons() {}

    static final String[] FILES = {
        "logo.png", "categories/combat.png", "categories/mace.png", "categories/misc.png", "categories/movement.png",
        "categories/spear.png", "categories/visual.png", "other/menu.png", "other/menu.png", "other/themes.png", "other/configs.png",
        "other/social.png", "other/keyboard.png", "porsche-background.png"};

    public record Decoded(int w, int h, ByteBuffer pixels) {}
    private static final Decoded[] PREDECODED = new Decoded[FILES.length];
    private static volatile boolean warmupStarted;
    private static volatile Thread warmupThread;

    static void warmupSync() {
        for (int i = 0; i < FILES.length; i++) {
            if (PREDECODED[i] != null) continue;
            try {
                PREDECODED[i] = decode(FILES[i]);
            } catch (Throwable ignored) {}
        }
    }

    static synchronized void warmupAsync() {
        if (warmupStarted) return;
        warmupStarted = true;
        Thread t = new Thread(Icons::warmupSync, "kothfx-icon-warmup");
        t.setDaemon(true);
        warmupThread = t;
        t.start();
    }

    static Decoded decode(String file) {
        String resource = file.startsWith("/") ? file : "/assets/kothfx/icons/" + file;
        byte[] raw;
        try (InputStream in = Icons.class.getResourceAsStream(resource)) {
            if (in == null) return null;
            raw = in.readAllBytes();
        } catch (Throwable ignored) {
            return null;
        }
        if (raw.length == 0) return null;

        // Primary: 100% pure-Java PNG decoder (crash-proof, thread-safe, zero native/AWT dependency)
        try {
            Decoded pure = decodePngPureJava(raw);
            if (pure != null) return pure;
        } catch (Throwable ignored) {}

        // Fallback for non-PNG / interlaced / exotic bit-depth images (skipped on macOS to avoid AWT/GLFW deadlock)
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (!os.contains("mac")) {
            try {
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(raw));
                if (img == null) return null;
                int w = img.getWidth(), h = img.getHeight();
                if (w <= 0 || h <= 0) return null;
                int[] px = img.getRGB(0, 0, w, h, null, 0, w);
                ByteBuffer buf = BufferUtils.createByteBuffer(w * h * 4);
                for (int p : px) {
                    buf.put((byte) ((p >> 16) & 255))
                       .put((byte) ((p >> 8) & 255))
                       .put((byte) (p & 255))
                       .put((byte) ((p >>> 24) & 255));
                }
                buf.flip();
                return new Decoded(w, h, buf);
            } catch (Throwable ignored) {}
        }
        return null;
    }

    /** Pure-Java RFC 2083 PNG decoder supporting 8/16-bit Grayscale, RGB, Indexed, Grayscale+Alpha, and RGBA. */
    public static Decoded decodePngPureJava(byte[] raw) throws Exception {
        if (raw == null || raw.length < 33) return null;
        // PNG magic signature: 89 50 4E 47 0D 0A 1A 0A
        if ((raw[0] & 0xFF) != 0x89 || raw[1] != 'P' || raw[2] != 'N' || raw[3] != 'G'
                || raw[4] != 0x0D || raw[5] != 0x0A || raw[6] != 0x1A || raw[7] != 0x0A) {
            return null;
        }

        int w = -1, h = -1, bitDepth = 0, colorType = -1, interlace = 0;
        byte[] plte = null;
        byte[] trns = null;
        ByteArrayOutputStream idat = new ByteArrayOutputStream(Math.max(256, raw.length));

        int pos = 8;
        while (pos + 12 <= raw.length) {
            int len = readIntBE(raw, pos);
            int type = readIntBE(raw, pos + 4);
            int dataOff = pos + 8;
            if (len < 0 || dataOff + (long) len + 4L > raw.length) return null;

            if (type == 0x49484452) { // IHDR
                if (len < 13) return null;
                w = readIntBE(raw, dataOff);
                h = readIntBE(raw, dataOff + 4);
                bitDepth = raw[dataOff + 8] & 0xFF;
                colorType = raw[dataOff + 9] & 0xFF;
                int comp = raw[dataOff + 10] & 0xFF;
                int filt = raw[dataOff + 11] & 0xFF;
                interlace = raw[dataOff + 12] & 0xFF;
                if (comp != 0 || filt != 0) return null;
            } else if (type == 0x504C5445) { // PLTE
                plte = new byte[len];
                System.arraycopy(raw, dataOff, plte, 0, len);
            } else if (type == 0x74524E53) { // tRNS
                trns = new byte[len];
                System.arraycopy(raw, dataOff, trns, 0, len);
            } else if (type == 0x49444154) { // IDAT
                idat.write(raw, dataOff, len);
            } else if (type == 0x49454E44) { // IEND
                break;
            }
            pos = dataOff + len + 4;
        }

        if (w <= 0 || h <= 0 || w > 16384 || h > 16384 || interlace != 0) return null;
        if (bitDepth != 8 && bitDepth != 16) return null;
        if (colorType == 3 && (bitDepth != 8 || plte == null)) return null;

        int samplesPerPixel = switch (colorType) {
            case 0 -> 1; // Grayscale
            case 2 -> 3; // RGB
            case 3 -> 1; // Indexed
            case 4 -> 2; // Grayscale + Alpha
            case 6 -> 4; // RGBA
            default -> -1;
        };
        if (samplesPerPixel < 0) return null;

        int bytesPerSample = bitDepth / 8;
        int bpp = samplesPerPixel * bytesPerSample;
        int stride = w * bpp;
        long totalExpected = (long) h * (1L + stride);
        if (totalExpected <= 0 || totalExpected > Integer.MAX_VALUE) return null;

        byte[] compressed = idat.toByteArray();
        if (compressed.length == 0) return null;

        byte[] inflated = new byte[(int) totalExpected];
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(compressed);
            int filled = 0;
            while (filled < inflated.length && !inflater.finished()) {
                int n = inflater.inflate(inflated, filled, inflated.length - filled);
                if (n == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break;
                }
                filled += n;
            }
            if (filled < inflated.length) return null;
        } finally {
            inflater.end();
        }

        ByteBuffer out = BufferUtils.createByteBuffer(w * h * 4);
        byte[] prev = new byte[stride];
        byte[] curr = new byte[stride];

        int trnsGray = (colorType == 0 && trns != null && trns.length >= 2)
                ? (((trns[0] & 0xFF) << 8) | (trns[1] & 0xFF)) : -1;
        int trnsR = (colorType == 2 && trns != null && trns.length >= 6)
                ? (((trns[0] & 0xFF) << 8) | (trns[1] & 0xFF)) : -1;
        int trnsG = (colorType == 2 && trns != null && trns.length >= 6)
                ? (((trns[2] & 0xFF) << 8) | (trns[3] & 0xFF)) : -1;
        int trnsB = (colorType == 2 && trns != null && trns.length >= 6)
                ? (((trns[4] & 0xFF) << 8) | (trns[5] & 0xFF)) : -1;

        for (int y = 0; y < h; y++) {
            int rowOff = y * (1 + stride);
            int filter = inflated[rowOff] & 0xFF;
            int srcOff = rowOff + 1;
            switch (filter) {
                case 0 -> System.arraycopy(inflated, srcOff, curr, 0, stride);
                case 1 -> {
                    for (int x = 0; x < stride; x++) {
                        int a = x >= bpp ? (curr[x - bpp] & 0xFF) : 0;
                        curr[x] = (byte) ((inflated[srcOff + x] & 0xFF) + a);
                    }
                }
                case 2 -> {
                    for (int x = 0; x < stride; x++) {
                        curr[x] = (byte) ((inflated[srcOff + x] & 0xFF) + (prev[x] & 0xFF));
                    }
                }
                case 3 -> {
                    for (int x = 0; x < stride; x++) {
                        int a = x >= bpp ? (curr[x - bpp] & 0xFF) : 0;
                        int b = prev[x] & 0xFF;
                        curr[x] = (byte) ((inflated[srcOff + x] & 0xFF) + ((a + b) >>> 1));
                    }
                }
                case 4 -> {
                    for (int x = 0; x < stride; x++) {
                        int a = x >= bpp ? (curr[x - bpp] & 0xFF) : 0;
                        int b = prev[x] & 0xFF;
                        int c = x >= bpp ? (prev[x - bpp] & 0xFF) : 0;
                        curr[x] = (byte) ((inflated[srcOff + x] & 0xFF) + paeth(a, b, c));
                    }
                }
                default -> { return null; }
            }

            if (colorType == 6) { // RGBA
                if (bytesPerSample == 1) {
                    out.put(curr, 0, stride);
                } else {
                    for (int x = 0; x < w; x++) {
                        int o = x * 8;
                        out.put(curr[o]).put(curr[o + 2]).put(curr[o + 4]).put(curr[o + 6]);
                    }
                }
            } else if (colorType == 4) { // Grayscale + Alpha
                for (int x = 0; x < w; x++) {
                    int o = x * bpp;
                    byte g = curr[o];
                    byte a = curr[o + bytesPerSample];
                    out.put(g).put(g).put(g).put(a);
                }
            } else if (colorType == 2) { // RGB
                for (int x = 0; x < w; x++) {
                    int o = x * bpp;
                    byte r = curr[o];
                    byte g = curr[o + bytesPerSample];
                    byte b = curr[o + bytesPerSample * 2];
                    byte a = (byte) 0xFF;
                    if (trnsR >= 0) {
                        int rv = bytesPerSample == 1 ? (r & 0xFF) : (((curr[o] & 0xFF) << 8) | (curr[o + 1] & 0xFF));
                        int gv = bytesPerSample == 1 ? (g & 0xFF) : (((curr[o + 2] & 0xFF) << 8) | (curr[o + 3] & 0xFF));
                        int bv = bytesPerSample == 1 ? (b & 0xFF) : (((curr[o + 4] & 0xFF) << 8) | (curr[o + 5] & 0xFF));
                        if (rv == trnsR && gv == trnsG && bv == trnsB) a = 0;
                    }
                    out.put(r).put(g).put(b).put(a);
                }
            } else if (colorType == 0) { // Grayscale
                for (int x = 0; x < w; x++) {
                    int o = x * bytesPerSample;
                    byte g = curr[o];
                    byte a = (byte) 0xFF;
                    if (trnsGray >= 0) {
                        int gv = bytesPerSample == 1 ? (g & 0xFF) : (((curr[o] & 0xFF) << 8) | (curr[o + 1] & 0xFF));
                        if (gv == trnsGray) a = 0;
                    }
                    out.put(g).put(g).put(g).put(a);
                }
            } else { // Indexed (colorType == 3)
                for (int x = 0; x < w; x++) {
                    int idx = curr[x] & 0xFF;
                    int po = idx * 3;
                    byte r = (po + 2 < plte.length) ? plte[po] : 0;
                    byte g = (po + 2 < plte.length) ? plte[po + 1] : 0;
                    byte b = (po + 2 < plte.length) ? plte[po + 2] : 0;
                    byte a = (trns != null && idx < trns.length) ? trns[idx] : (byte) 0xFF;
                    out.put(r).put(g).put(b).put(a);
                }
            }

            byte[] tmp = prev;
            prev = curr;
            curr = tmp;
        }

        out.flip();
        return new Decoded(w, h, out);
    }

    private static int readIntBE(byte[] b, int off) {
        return ((b[off] & 0xFF) << 24)
             | ((b[off + 1] & 0xFF) << 16)
             | ((b[off + 2] & 0xFF) << 8)
             | (b[off + 3] & 0xFF);
    }

    private static int paeth(int a, int b, int c) {
        int p = a + b - c;
        int pa = Math.abs(p - a);
        int pb = Math.abs(p - b);
        int pc = Math.abs(p - c);
        if (pa <= pb && pa <= pc) return a;
        return pb <= pc ? b : c;
    }

    static long[] load() {
        Thread wt = warmupThread;
        if (wt != null && wt.isAlive()) {
            try { wt.join(2500L); } catch (InterruptedException ignored) {}
        }
        long[] ids = new long[FILES.length];
        int prevUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        int prev = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int prevPbo = GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING);
        int prevRow = GL11.glGetInteger(GL12.GL_UNPACK_ROW_LENGTH), prevSkipP = GL11.glGetInteger(GL12.GL_UNPACK_SKIP_PIXELS),
            prevSkipR = GL11.glGetInteger(GL12.GL_UNPACK_SKIP_ROWS), prevAlign = GL11.glGetInteger(GL12.GL_UNPACK_ALIGNMENT);
        try {
            GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
            GL11.glPixelStorei(GL12.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL12.GL_UNPACK_ALIGNMENT, 1);
            for (int i = 0; i < FILES.length; i++) {
                try {
                    Decoded dec = PREDECODED[i];
                    PREDECODED[i] = null;
                    if (dec == null) dec = decode(FILES[i]);
                    if (dec == null || dec.pixels == null) continue;
                    int tex = GL11.glGenTextures();
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                    GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, dec.w, dec.h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, dec.pixels);
                    ids[i] = tex;
                } catch (Throwable ignored) {
                    ids[i] = 0L;
                }
            }
        } finally {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prev);
            GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, prevPbo);
            GL11.glPixelStorei(GL12.GL_UNPACK_ROW_LENGTH, prevRow);
            GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_PIXELS, prevSkipP);
            GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_ROWS, prevSkipR);
            GL11.glPixelStorei(GL12.GL_UNPACK_ALIGNMENT, prevAlign);
            GL13.glActiveTexture(prevUnit);
        }
        return ids;
    }
}
