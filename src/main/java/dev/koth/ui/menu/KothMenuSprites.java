package dev.koth.ui.menu;

import dev.koth.render.KothUiTexture;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

/**
 * Small antialiased shapes for the menu (soft dots, round dots, sparkles, play / pause, the owner crown, the co-owner gem), rasterized once with
 * Java2D antialiasing and drawn with linear filtering at float positions, so they stay smooth at any GUI scale
 * instead of showing the stair steps that 1-pixel fills produce. All sprites are white and tinted by the vertex color.
 */
public final class KothMenuSprites {
    public enum Sprite { GLOW, DOT, SPARKLE, PLAY, PAUSE, CROWN, GEM }

    private static final int SIZE = 64;
    private static final Map<Sprite, Identifier> ids = new EnumMap<>(Sprite.class);
    private static final Map<Sprite, KothUiTexture> textures = new EnumMap<>(Sprite.class);
    private static int sequence;

    private KothMenuSprites() {}

    /** Draws {@code sprite} centred on (cx, cy), {@code size} GUI pixels wide, tinted with {@code color} (ARGB). */
    public static void draw(DrawContext g, Sprite sprite, float cx, float cy, float size, int color) {
        if (size <= 0 || (color >>> 24) == 0) return;
        Identifier id = texture(sprite);
        var m = g.getMatrices();
        m.pushMatrix();
        m.translate(cx - size / 2f, cy - size / 2f);
        m.scale(size / SIZE, size / SIZE);
        g.drawTexture(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0, 0, SIZE, SIZE, SIZE, SIZE, SIZE, SIZE, color);
        m.popMatrix();
    }

    private static Identifier texture(Sprite sprite) {
        var manager = MinecraftClient.getInstance().getTextureManager();
        Identifier id = ids.get(sprite);
        KothUiTexture texture = textures.get(sprite);
        // Re-upload if the texture was dropped (resource reload, window focus change).
        if (id != null && texture != null && manager.getTexture(id) == texture
                && texture.getGlTexture() != null && !texture.getGlTexture().isClosed()) return id;
        var image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D pen = image.createGraphics();
        pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        pen.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        pen.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        paint(sprite).accept(pen);
        pen.dispose();
        var nativeImage = new NativeImage(SIZE, SIZE, false);
        for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) nativeImage.setColorArgb(x, y, image.getRGB(x, y));
        Identifier fresh = Identifier.of("kothclient", "menu/sprite_" + sprite.name().toLowerCase(java.util.Locale.ROOT) + "_" + sequence++);
        texture = new KothUiTexture(() -> "KOTH menu sprite", nativeImage);
        manager.registerTexture(fresh, texture);
        if (id != null) manager.destroyTexture(id);
        ids.put(sprite, fresh);
        textures.put(sprite, texture);
        return fresh;
    }

    private static Consumer<Graphics2D> paint(Sprite sprite) {
        float c = SIZE / 2f;
        return switch (sprite) {
            // Soft light: bright core fading to nothing at the edge.
            case GLOW -> pen -> {
                pen.setPaint(new RadialGradientPaint(c, c, c, new float[]{0f, .35f, 1f},
                    new Color[]{new Color(255, 255, 255, 255), new Color(255, 255, 255, 150), new Color(255, 255, 255, 0)}));
                pen.fill(new Ellipse2D.Float(0, 0, SIZE, SIZE));
            };
            // Crisp round dot with an antialiased rim.
            case DOT -> pen -> {
                pen.setColor(Color.WHITE);
                pen.fill(new Ellipse2D.Float(1.5f, 1.5f, SIZE - 3, SIZE - 3));
            };
            // Four-point sparkle with a soft centre.
            case SPARKLE -> pen -> {
                var star = new Path2D.Float();
                float r = c - 1, w = SIZE * .11f;
                star.moveTo(c, c - r);
                star.quadTo(c + w * .35f, c - w * .35f, c + r, c);
                star.quadTo(c + w * .35f, c + w * .35f, c, c + r);
                star.quadTo(c - w * .35f, c + w * .35f, c - r, c);
                star.quadTo(c - w * .35f, c - w * .35f, c, c - r);
                star.closePath();
                pen.setColor(Color.WHITE);
                pen.fill(star);
            };
            // Play: a rounded triangle pointing right, optically centred.
            case PLAY -> pen -> {
                var tri = new Path2D.Float();
                tri.moveTo(SIZE * .30f, SIZE * .18f);
                tri.lineTo(SIZE * .82f, SIZE * .50f);
                tri.lineTo(SIZE * .30f, SIZE * .82f);
                tri.closePath();
                pen.setColor(Color.WHITE);
                pen.setStroke(new BasicStroke(SIZE * .08f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                pen.fill(tri);
                pen.draw(tri);
            };
            // Pause: two rounded bars.
            case PAUSE -> pen -> {
                pen.setColor(Color.WHITE);
                float bar = SIZE * .22f, h = SIZE * .66f, top = (SIZE - h) / 2f;
                pen.fill(new RoundRectangle2D.Float(SIZE * .22f, top, bar, h, bar * .6f, bar * .6f));
                pen.fill(new RoundRectangle2D.Float(SIZE * .56f, top, bar, h, bar * .6f, bar * .6f));
            };
            // Crown: three points topped with round jewels, a separate band below and a small diamond cut in the
            // middle, so it still reads as a crown at 10 px.
            case CROWN -> pen -> {
                float u = SIZE;
                pen.setColor(Color.WHITE);
                var body = new Path2D.Float();
                body.moveTo(u * .17f, u * .72f);
                body.lineTo(u * .10f, u * .34f);
                body.lineTo(u * .33f, u * .52f);
                body.lineTo(u * .50f, u * .24f);
                body.lineTo(u * .67f, u * .52f);
                body.lineTo(u * .90f, u * .34f);
                body.lineTo(u * .83f, u * .72f);
                body.closePath();
                pen.setStroke(new BasicStroke(u * .045f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                pen.fill(body);
                pen.draw(body);
                float jewel = u * .13f;
                for (float[] tip : new float[][]{{.10f, .31f}, {.50f, .20f}, {.90f, .31f}})
                    pen.fill(new Ellipse2D.Float(u * tip[0] - jewel / 2, u * tip[1] - jewel / 2, jewel, jewel));
                pen.fill(new RoundRectangle2D.Float(u * .15f, u * .77f, u * .70f, u * .11f, u * .08f, u * .08f));
                // Diamond cut-out in the middle of the body.
                pen.setComposite(java.awt.AlphaComposite.Clear);
                var gem = new Path2D.Float();
                float gx = u * .50f, gy = u * .585f, gr = u * .07f;
                gem.moveTo(gx, gy - gr);
                gem.lineTo(gx + gr, gy);
                gem.lineTo(gx, gy + gr);
                gem.lineTo(gx - gr, gy);
                gem.closePath();
                pen.fill(gem);
                pen.setComposite(java.awt.AlphaComposite.SrcOver);
            };
            // Gem: a cut diamond, its facets drawn as thin gaps so it reads at badge size.
            case GEM -> pen -> {
                float u = SIZE;
                pen.setColor(Color.WHITE);
                var body = new Path2D.Float();
                body.moveTo(u * .28f, u * .20f);
                body.lineTo(u * .72f, u * .20f);
                body.lineTo(u * .92f, u * .40f);
                body.lineTo(u * .50f, u * .88f);
                body.lineTo(u * .08f, u * .40f);
                body.closePath();
                pen.setStroke(new BasicStroke(u * .05f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                pen.fill(body);
                pen.draw(body);
                pen.setComposite(java.awt.AlphaComposite.Clear);
                pen.setStroke(new BasicStroke(u * .045f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                pen.draw(new java.awt.geom.Line2D.Float(u * .13f, u * .40f, u * .87f, u * .40f));
                pen.draw(new java.awt.geom.Line2D.Float(u * .40f, u * .22f, u * .33f, u * .40f));
                pen.draw(new java.awt.geom.Line2D.Float(u * .60f, u * .22f, u * .67f, u * .40f));
                pen.draw(new java.awt.geom.Line2D.Float(u * .33f, u * .42f, u * .50f, u * .80f));
                pen.draw(new java.awt.geom.Line2D.Float(u * .67f, u * .42f, u * .50f, u * .80f));
                pen.setComposite(java.awt.AlphaComposite.SrcOver);
            };
        };
    }
}
