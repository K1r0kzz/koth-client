package dev.koth.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;

/**
 * One shared texture for the HUD's small pictures (words, pill masks, icons). Minecraft sends neighbouring GUI elements
 * to the GPU in one go when they use the same texture; with a texture per word every one was a draw call of its own.
 * Pictures keep their own pixels: each is stored unscaled with its edge repeated around it, so filtering at the border
 * reads the same colours as a texture that stops there.
 *
 * Shelves of equal height, with freed stretches reused. A picture that does not fit gets its own texture instead.
 * Render thread only. Slots are freed at the start of a frame, when nothing that uses them is still waiting to be drawn.
 */
final class KothUiAtlas {
    private KothUiAtlas() {}

    static final int SIZE = 2048;
    private static final int EDGE = 2, STEP = 8, MAX_WIDTH = 1024, MAX_HEIGHT = 420;
    private static final Identifier ID = Identifier.of("kothclient", "hud_atlas");

    /** Where a picture lives: the whole of its own texture (u = v = 0), or a part of the atlas. */
    record Slot(Identifier id, int u, int v, int textureWidth, int textureHeight, Shelf shelf, int start, int length) {
        static Slot alone(Identifier id, int width, int height) { return new Slot(id, 0, 0, width, height, null, 0, 0); }

        void free(TextureManager textures) {
            if (shelf == null) textures.destroyTexture(id);
            else shelf.release(start, length);
        }
    }

    static final class Shelf {
        final int y, height;
        /** Free stretches {start, length}, left to right, never touching each other. */
        final List<int[]> free = new ArrayList<>();

        Shelf(int y, int height) {
            this.y = y;
            this.height = height;
            free.add(new int[]{0, SIZE});
        }

        int take(int length) {
            int[] best = null;
            for (int[] gap : free) if (gap[1] >= length && (best == null || gap[1] < best[1])) best = gap;
            if (best == null) return -1;
            int start = best[0];
            best[0] += length;
            best[1] -= length;
            if (best[1] == 0) free.remove(best);
            return start;
        }

        void release(int start, int length) {
            int at = 0;
            while (at < free.size() && free.get(at)[0] < start) at++;
            free.add(at, new int[]{start, length});
            if (at + 1 < free.size() && start + length == free.get(at + 1)[0]) free.get(at)[1] += free.remove(at + 1)[1];
            if (at > 0 && free.get(at - 1)[0] + free.get(at - 1)[1] == start) free.get(at - 1)[1] += free.remove(at)[1];
        }
    }

    private static final List<Shelf> SHELVES = new ArrayList<>();
    private static int used;
    private static AtlasTexture texture;
    private static boolean failed;

    /** The ARGB pixels of a picture, row by row. Pictures the interface paints itself are read without converting them. */
    static int[] pixels(BufferedImage picture) {
        int width = picture.getWidth(), height = picture.getHeight();
        if (picture.getType() == BufferedImage.TYPE_INT_ARGB && picture.getRaster().getParent() == null
            && picture.getRaster().getDataBuffer() instanceof java.awt.image.DataBufferInt data && data.getData().length == width * height) {
            return data.getData();
        }
        return picture.getRGB(0, 0, width, height, null, 0, width);
    }

    /** Fills a new image at once with ARGB pixels; setting them one by one made the first frame of the menu stutter. */
    static void fill(NativeImage image, int[] argb) {
        int[] abgr = new int[argb.length];
        for (int i = 0; i < argb.length; i++) {
            int color = argb[i];
            abgr[i] = color & 0xFF00FF00 | color >>> 16 & 0xFF | (color & 0xFF) << 16;
        }
        org.lwjgl.system.MemoryUtil.memIntBuffer(image.imageId(), abgr.length).put(abgr);
    }

    /** Copies an ARGB picture into the atlas, or returns null when it must get a texture of its own. */
    static Slot place(TextureManager textures, int[] pixels, int width, int height) {
        if (failed || width > MAX_WIDTH || height > MAX_HEIGHT) return null;
        int length = width + EDGE * 2, rows = (height + EDGE * 2 + STEP - 1) / STEP * STEP;
        Shelf shelf = null;
        int start = -1;
        for (Shelf candidate : SHELVES) {
            if (candidate.height != rows || (start = candidate.take(length)) < 0) continue;
            shelf = candidate;
            break;
        }
        if (shelf == null) {
            if (used + rows > SIZE) return null;
            shelf = new Shelf(used, rows);
            used += rows;
            SHELVES.add(shelf);
            start = shelf.take(length);
        }
        int padded = height + EDGE * 2;
        try (var image = new NativeImage(length, padded, false)) {
            int[] framed = new int[length * padded];
            for (int y = 0; y < padded; y++) {
                int row = Math.clamp(y - EDGE, 0, height - 1) * width, to = y * length;
                java.util.Arrays.fill(framed, to, to + EDGE, pixels[row]);
                System.arraycopy(pixels, row, framed, to + EDGE, width);
                java.util.Arrays.fill(framed, to + EDGE + width, to + length, pixels[row + width - 1]);
            }
            fill(image, framed);
            if (texture == null) textures.registerTexture(ID, texture = new AtlasTexture());
            RenderSystem.getDevice().createCommandEncoder()
                .writeToTexture(texture.getGlTexture(), image, 0, 0, start, shelf.y, length, padded, 0, 0);
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            shelf.release(start, length);
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("HUD atlas unavailable; using one texture per picture", error);
            return null;
        }
        return new Slot(ID, start + EDGE, shelf.y + EDGE, SIZE, SIZE, shelf, start, length);
    }

    private static final class AtlasTexture extends AbstractTexture {
        AtlasTexture() {
            var device = RenderSystem.getDevice();
            glTexture = device.createTexture(() -> "KOTH HUD atlas", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8, SIZE, SIZE, 1, 1);
            glTextureView = device.createTextureView(glTexture);
            sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        }
    }
}
