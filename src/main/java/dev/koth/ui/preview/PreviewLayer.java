package dev.koth.ui.preview;

import dev.koth.render.KothUiTexture;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;

/**
 * One antialiased Java2D canvas uploaded as a GUI texture. The preview paints its backdrop and its
 * foreground into two of these so shapes (rings, arcs, glows) stay smooth at any GUI scale.
 */
final class PreviewLayer implements AutoCloseable {
    private final Identifier id;
    private final TextureManager textures;
    private BufferedImage image;
    private KothUiTexture texture;
    private int[] pixels;
    private float scale = 1;

    PreviewLayer(TextureManager textures, String name) {
        this.textures = textures;
        this.id = Identifier.of("kothclient", "preview/" + name);
    }

    /** A cleared canvas for a stage of the given logical size; painting is in logical units. */
    Graphics2D begin(int width, int height, float scale) {
        int w = Math.max(1, Math.round(width * scale)), h = Math.max(1, Math.round(height * scale));
        if (image == null || image.getWidth() != w || image.getHeight() != h) {
            close();
            image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
            texture = new KothUiTexture(() -> "KOTH preview layer", new NativeImage(w, h, false));
            textures.registerTexture(id, texture);
        }
        this.scale = scale;
        Arrays.fill(pixels, 0);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setComposite(AlphaComposite.SrcOver);
        g.scale(w / (double) width, h / (double) height);
        return g;
    }

    void upload() {
        if (texture == null) return;
        var target = texture.getImage();
        int w = image.getWidth(), h = image.getHeight();
        for (int y = 0, i = 0; y < h; y++) for (int x = 0; x < w; x++, i++) target.setColorArgb(x, y, pixels[i]);
        texture.upload();
    }

    void draw(DrawContext graphics, int x, int y, int width, int height) {
        if (texture == null) return;
        int w = image.getWidth(), h = image.getHeight();
        graphics.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, width, height, w, h, w, h, -1);
    }

    @Override public void close() {
        if (texture != null) textures.destroyTexture(id);
        texture = null;
        image = null;
    }
}
