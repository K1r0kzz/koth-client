package dev.koth.render;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Paint;
import java.awt.LinearGradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.LinkedHashMap;
import javax.imageio.ImageIO;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;
import java.util.Map;

public final class KothPaint implements AutoCloseable {
    /*
     * MASK, RING, MASK_GRADIENT, RIM_MASK and GLASS_LIGHT are white shapes drawn with a colour tint, so a cached tile
     * depends only on its size and shape: colours can change every frame (theme morphs, accent animation, hover
     * fades) without rasterizing a new texture.
     */
    private enum Finish { PLAIN, WORKSPACE, GLASS, LIT_GLASS, HEX, HUD, GLASS_CARD, GLASS_RIM, GLOW, MASK, RING, MASK_GRADIENT, RIM_MASK, GLASS_LIGHT, SOFT_RING }

    private record Tile(int width, int height, int radius, int top, int bottom, int border, int angle, Finish finish, int density) {
        public Tile(int width, int height, int radius, int top, int bottom, int border, int angle, Finish finish) {
            this(width, height, radius, top, bottom, border, angle, finish, 0);
        }
    }
    private record Backdrop(int width, int height, int background, int ambient, boolean frost, int chromeLeft, int chromeTop) {}
    private record Stage(int width, int height, int border) {}
    private record Dialog(int width, int height) {}
    private record Bitmap(KothUiAtlas.Slot slot, int width, int height) {}
    private record Shell(int x, int y, int width, int height, int radius) {
        public boolean contains(float px, float py) {
            float nearestX = Math.clamp(px, x + radius, x + width - radius);
            float nearestY = Math.clamp(py, y + radius, y + height - radius);
            float dx = px - nearestX, dy = py - nearestY;
            return dx * dx + dy * dy <= radius * radius;
        }
    }

    private final TextureManager textures;
    private final int density;
    private final Map<Tile, KothUiAtlas.Slot> tiles = new LinkedHashMap<>(64, .75f, true);
    private final Map<Backdrop, Identifier> backdrops = new LinkedHashMap<>(4, .75f, true);
    private final Map<Stage, Identifier> hudStages = new LinkedHashMap<>(4, .75f, true);
    private final Map<Dialog, Identifier> dialogShadows = new LinkedHashMap<>(8, .75f, true);
    private final Map<Object, Bitmap> bitmaps = new LinkedHashMap<>(32, .75f, true);
    private static final int DIALOG_SHADOW_MARGIN = 82;
    private BufferedImage hudScene;
    private final Map<Stage,BufferedImage> hudStageImages=new LinkedHashMap<>();
    private static int sequence;
    private long cachedTilePixels;

    private boolean atlas;

    /** Keeps small pictures in the shared HUD atlas, so they reach the GPU together. Same pixels. */
    public KothPaint atlased() { atlas = true; return this; }

    public KothPaint(TextureManager textures) { this(textures, 1); }

    public KothPaint(TextureManager textures, int density) {
        this.textures = textures;
        this.density = density;
    }

    public void beginFrame() {
        var tileEntries = tiles.entrySet().iterator();
        while ((tiles.size() > 185 || cachedTilePixels > 25_165_824L) && tileEntries.hasNext()) {
            var entry = tileEntries.next();
            Tile tile = entry.getKey();
            cachedTilePixels -= (long)tile.width * tile.height * tile.density * tile.density;
            entry.getValue().free(textures);
            tileEntries.remove();
        }
        trim(backdrops, 4);
        trim(hudStages, 3);
        hudStageImages.keySet().retainAll(hudStages.keySet());
        trim(dialogShadows, 24);
        var bitmapEntries = bitmaps.values().iterator();
        while (bitmaps.size() > 240 && bitmapEntries.hasNext()) {
            bitmapEntries.next().slot().free(textures);
            bitmapEntries.remove();
        }
    }

    /**
     * A picture the caller paints once (an antialiased stroke, an icon shrunk with area filtering), uploaded under
     * {@code key} and drawn stretched over {@code w}×{@code h} units, tinted with {@code color}. The key must hold
     * everything the picture depends on, its pixel size included; white pictures take any colour for free.
     */
    public void bitmap(DrawContext g, Object key, int x, int y, int w, int h, int color, java.util.function.Supplier<BufferedImage> painter) {
        if ((color >>> 24) == 0 || w < 1 || h < 1) return;
        Bitmap image = bitmaps.get(key);
        if (image == null) {
            BufferedImage picture = null;
            boolean broken = false;
            try {
                picture = painter.get();
            } catch (RuntimeException | LinkageError | InternalError error) {
                // Usually Java2D or its fonts missing in a phone launcher: that icon stays empty, nothing else stops.
                broken = true;
                if (!paintFailed) org.slf4j.LoggerFactory.getLogger("KOTH").warn("Could not paint {}; it is left empty", key, error);
                paintFailed = true;
            }
            if (broken) image = new Bitmap(blank(), 1, 1);
            else if (picture == null || picture.getWidth() < 1 || picture.getHeight() < 1) return;
            else image = new Bitmap(place(picture), picture.getWidth(), picture.getHeight());
            bitmaps.put(key, image);
        }
        g.drawTexture(RenderPipelines.GUI_TEXTURED, image.slot().id(), x, y, image.slot().u(), image.slot().v(), w, h, image.width(), image.height(),
            image.slot().textureWidth(), image.slot().textureHeight(), color);
    }

    private static boolean paintFailed;

    /** One transparent pixel, made without Java2D. */
    private KothUiAtlas.Slot blank() {
        var image = new NativeImage(1, 1, false);
        image.setColorArgb(0, 0, 0);
        Identifier id = Identifier.of("kothclient", "ui_paint/" + sequence++);
        textures.registerTexture(id, new KothUiTexture(() -> "KOTH native UI", image));
        return KothUiAtlas.Slot.alone(id, 1, 1);
    }

    /** Square-cornered stand-in for a tile where Java2D does not work at all. */
    private static void plain(DrawContext g, int x, int y, Tile tile, int color) {
        if ((color >>> 24) == 0) return;
        int right = x + tile.width, bottom = y + tile.height;
        switch (tile.finish) {
            case MASK, MASK_GRADIENT, PLAIN, HUD, GLASS, LIT_GLASS, GLASS_CARD -> g.fill(x, y, right, bottom, color);
            case RING -> {
                g.fill(x, y, right, y + 1, color);
                g.fill(x, bottom - 1, right, bottom, color);
                g.fill(x, y + 1, x + 1, bottom - 1, color);
                g.fill(right - 1, y + 1, right, bottom - 1, color);
            }
            default -> {}
        }
    }

    private void trim(Map<?, Identifier> images, int limit) {
        var iterator = images.values().iterator();
        while (images.size() > limit && iterator.hasNext()) {
            textures.destroyTexture(iterator.next());
            iterator.remove();
        }
    }

    public void panel(DrawContext g, int x, int y, int w, int h, int radius, int top, int bottom, int border) {
        if (w < 2 || h < 2) return;
        panel(g, x, y, w, h, radius, top, bottom, border, 148);
    }

    public void panel(DrawContext g, int x, int y, int w, int h, int radius, int top, int bottom, int border, int angle) {
        if (w < 2 || h < 2) return;
        int r = Math.min(radius, Math.min(w, h) / 2);
        if (top == bottom) {
            solid(g, x, y, w, h, r, top, border, 255);
            return;
        }
        Tile box = new Tile(w, h, r, top, bottom, border, angle, Finish.PLAIN);
        drawFadingTile(g, x, y, box, 255);
    }

    /** {@link #panel} with a top-to-bottom gradient that can fade out like {@link #fadingPanel}. */
    public void fadingGradient(DrawContext g, int x, int y, int w, int h, int radius, int top, int bottom, int border, int opacity) {
        if (w < 2 || h < 2) return;
        int r = Math.min(radius, Math.min(w, h) / 2);
        drawFadingTile(g, x, y, new Tile(w, h, r, top, bottom, border, 180, Finish.PLAIN), opacity);
    }

    public void fadingPanel(DrawContext g, int x, int y, int w, int h, int radius, int fill, int border, int opacity) {
        if (w < 1 || h < 1) return;
        solid(g, x, y, w, h, Math.min(radius, Math.min(w, h) / 2), fill, border, opacity);
    }

    /** A flat rounded panel with an optional 1 px border, as two tinted white masks (same pixels as a PLAIN tile). */
    private void solid(DrawContext g, int x, int y, int w, int h, int r, int fill, int border, int opacity) {
        if (opacity <= 0) return;
        int inset = border == 0 ? 0 : 1;
        if ((fill >>> 24) != 0) drawTinted(g, x, y, new Tile(w, h, r, 0, 0, 0, inset, Finish.MASK), fill, opacity);
        if ((border >>> 24) != 0) drawTinted(g, x, y, new Tile(w, h, r, 0, 0, 0, 0, Finish.RING), border, opacity);
    }

    /** Draws a white mask tile tinted with {@code color} (its alpha times {@code opacity}). */
    private void drawTinted(DrawContext g, int x, int y, Tile tile, int color, int opacity) {
        int alpha = Math.round((color >>> 24) * Math.clamp(opacity, 0, 255) / 255f);
        if (alpha <= 0 || tile.width < 1 || tile.height < 1) return;
        if (!KothAwt.images()) { plain(g, x, y, tile, alpha << 24 | color & 0xFFFFFF); return; }
        int resolution = KothRasterQuality.density(g, density, tile.width, tile.height);
        tile = new Tile(tile.width, tile.height, tile.radius, tile.top, tile.bottom, tile.border, tile.angle, tile.finish, resolution);
        KothUiAtlas.Slot texture = tiles.computeIfAbsent(tile, key -> place(picture(key)));
        int w = tile.width, h = tile.height;
        g.drawTexture(RenderPipelines.GUI_TEXTURED, texture.id(), x, y, texture.u(), texture.v(), w, h, w * resolution, h * resolution,
            texture.textureWidth(), texture.textureHeight(),
            alpha << 24 | color & 0xFFFFFF);
    }

    private Identifier softRingTexture;

    /**
     * A soft ring of light (transparent centre, bright band near the edge) of the given diameter: one small white
     * texture scaled and tinted on the GPU, for expanding ripple waves of any size at no raster cost.
     */
    public void softRing(DrawContext g, int cx, int cy, int diameter, int color, int opacity) {
        if (diameter < 4 || opacity <= 0) return;
        if (!KothAwt.images()) return;
        if (softRingTexture == null) softRingTexture = tile(new Tile(GLOW_SIZE * 2, GLOW_SIZE * 2, GLOW_SIZE, 0, 0, 0, 0, Finish.SOFT_RING, 1));
        int size = GLOW_SIZE * 2;
        g.drawTexture(RenderPipelines.GUI_TEXTURED, softRingTexture, cx - diameter / 2, cy - diameter / 2, 0f, 0f, diameter, diameter,
            size, size, size, size, Math.min(255, opacity) << 24 | color & 0xFFFFFF);
    }

    public void fadingHex(DrawContext g, int x, int y, int size, int fill, int opacity) {
        drawFadingTile(g, x, y, new Tile(size, size, 0, fill, fill, 0, 0, Finish.HEX), opacity);
    }

    public void hudFill(DrawContext g,int x,int y,int w,int h,int radius,int color){
        int light=KothHudCards.mix(color,0xFFFFFFFF,.14f),dark=KothHudCards.mix(color,0xFF000000,.18f);
        drawFadingTile(g,x,y,new Tile(w,h,radius,light,dark,0x24FFFFFF,180,Finish.PLAIN),255);
    }

    public void hudPlate(DrawContext g, int x, int y, int w, int h, int radius, int fill, int border, int opacity) {
        if (w < 2 || h < 2) return;
        if (KothLiquidGlass.draw(g,x,y,w,h,radius,fill,border,opacity)) return;
        drawFadingTile(g, x, y, new Tile(w, h, Math.min(radius,h/2), fill, fill, border, 0, Finish.HUD), opacity);
    }

    private void drawFadingTile(DrawContext g, int x, int y, Tile tile, int opacity) {
        // A tile can't be rasterized at zero or negative size (e.g. mid-animation); skip it.
        if (tile.width < 1 || tile.height < 1 || opacity <= 0) return;
        if (!KothAwt.images()) { plain(g, x, y, tile, (tile.top >>> 24) * Math.min(opacity, 255) / 255 << 24 | tile.top & 0xFFFFFF); return; }
        int resolution = KothRasterQuality.density(g, density, tile.width, tile.height);
        tile = new Tile(tile.width, tile.height, tile.radius, tile.top, tile.bottom, tile.border, tile.angle, tile.finish, resolution);
        KothUiAtlas.Slot texture = tiles.computeIfAbsent(tile, key -> place(picture(key)));
        int w = tile.width, h = tile.height;
        g.drawTexture(RenderPipelines.GUI_TEXTURED, texture.id(), x, y, texture.u(), texture.v(), w, h, w * resolution, h * resolution,
            texture.textureWidth(), texture.textureHeight(),
            opacity << 24 | 0xFFFFFF);
    }

    public void glass(DrawContext g, int x, int y, int w, int h, int radius, int top, int bottom, int border, int angle, boolean hover) {
        if (w < 2 || h < 2) return;
        var finish = hover ? Finish.LIT_GLASS : Finish.GLASS;
        var box = new Tile(w, h, Math.min(radius, Math.min(w, h) / 2), top, bottom, border, angle, finish);
        drawFadingTile(g, x, y, box, 255);
    }

    /**
     * Liquid-glass card: frosted fill (top to bottom), a rim lit from the top-left that fades towards the
     * bottom-right, a second faint inner rim, and a soft highlight just under the top edge. {@code rim}'s alpha is
     * the rim strength. Animate with {@code opacity}, not the colours, so the cached tile is reused.
     */
    public void glassCard(DrawContext g, int x, int y, int w, int h, int radius, int top, int bottom, int rim, int opacity) {
        if (w < 2 || h < 2) return;
        int r = Math.min(radius, Math.min(w, h) / 2);
        if ((top & 0xFFFFFF) == (bottom & 0xFFFFFF)) {
            // Same colour top to bottom (only the alpha changes): tinted masks, so colour changes cost nothing.
            if (opacity <= 0) return;
            int strength = rim >>> 24;
            drawTinted(g, x, y, new Tile(w, h, r, top >>> 24, bottom >>> 24, 0, 0, Finish.MASK_GRADIENT), top | 0xFF000000, opacity);
            if (strength > 0) {
                drawTinted(g, x, y, new Tile(w, h, r, 0, 0, strength, 0, Finish.RIM_MASK), rim | 0xFF000000, opacity);
                drawFadingTile(g, x, y, new Tile(w, h, r, 0, 0, strength, 1, Finish.GLASS_LIGHT), opacity);
            }
            return;
        }
        drawFadingTile(g, x, y, new Tile(w, h, r, top, bottom, rim, 135, Finish.GLASS_CARD), opacity);
    }

    /** Only the lit rim and inner bevel of {@link #glassCard}, for drawing over the window's own glass. */
    public void glassRim(DrawContext g, int x, int y, int w, int h, int radius, int rim, int opacity) {
        if (w < 2 || h < 2 || opacity <= 0) return;
        int r = Math.min(radius, Math.min(w, h) / 2);
        int strength = rim >>> 24;
        if (strength == 0) return;
        drawTinted(g, x, y, new Tile(w, h, r, 0, 0, strength, 0, Finish.RIM_MASK), rim | 0xFF000000, opacity);
        drawFadingTile(g, x, y, new Tile(w, h, r, 0, 0, strength, 0, Finish.GLASS_LIGHT), opacity);
    }

    private static final int GLOW_SIZE = 128;
    private Identifier glowTexture;

    /**
     * A soft radial glow (colour in the middle fading to nothing at the edge) of the given diameter. One small
     * white texture, scaled and tinted on the GPU, so growing or moving glows cost nothing to rasterise.
     */
    public void softGlow(DrawContext g, int cx, int cy, int diameter, int color, int opacity) {
        if (diameter < 4 || opacity <= 0 || !KothAwt.images()) return;
        if (glowTexture == null) {
            glowTexture = tile(new Tile(GLOW_SIZE, GLOW_SIZE, GLOW_SIZE / 2, 0xFFFFFFFF, 0, 0, 0, Finish.GLOW, 1));
        }
        g.drawTexture(RenderPipelines.GUI_TEXTURED, glowTexture, cx - diameter / 2, cy - diameter / 2, 0f, 0f, diameter, diameter,
            GLOW_SIZE, GLOW_SIZE, GLOW_SIZE, GLOW_SIZE, Math.min(255, opacity) << 24 | color & 0xFFFFFF);
    }

    public void workspace(DrawContext g, int x, int y, int w, int h) {
        if (w < 2 || h < 2) return;
        Tile box = new Tile(w, h, 0, 0x33201323, 0x72140D1A, 0, 155, Finish.WORKSPACE);
        drawFadingTile(g, x, y, box, 255);
    }

    public void backdrop(DrawContext g, int x, int y, int width, int height, int base, int ambient, boolean frost, int chromeLeft, int chromeTop) {
        if (!KothAwt.images()) { g.fill(x, y, x + width, y + height, 0xFF000000 | base); return; }
        int w = Math.min(920, width);
        int h = Math.min(610, height);
        var key = new Backdrop(width, height, base, ambient, frost, chromeLeft, chromeTop);
        draw(g, backdrops.computeIfAbsent(key, backdrop -> gradient(backdrop, w, h)), x, y, width, height, w, h);
    }

    public void dialogShadow(DrawContext graphics, int x, int y, int width, int height) {
        if (!KothAwt.images()) return;
        var key = new Dialog(width, height);
        int margin = DIALOG_SHADOW_MARGIN;
        int w = width + 2 * margin, h = height + 2 * margin;
        draw(graphics, dialogShadows.computeIfAbsent(key, this::dialogShadowTexture), x - margin, y - margin, w, h, w, h);
    }

    private Identifier dialogShadowTexture(Dialog dialog) {
        int margin = DIALOG_SHADOW_MARGIN;
        int width = dialog.width + 2 * margin, height = dialog.height + 2 * margin;
        var bitmap = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var shape = new Shell(margin, margin, dialog.width, dialog.height, 12);
        float[] columns = new float[width];
        for (int x = 0; x < width; x++) {
            float px = x + .5f;
            columns[x] = normalCdf((margin + dialog.width - px) / 32.5f) - normalCdf((margin - px) / 32.5f);
        }
        int[] row = new int[width];
        for (int y = 0; y < height; y++) {
            float py = y + .5f;
            float strength = normalCdf((margin + 20 + dialog.height - py) / 32.5f) - normalCdf((margin + 20 - py) / 32.5f);
            for (int x = 0; x < width; x++) {
                int alpha = shape.contains(x + .5f, py) ? 0 : Math.round(89 * columns[x] * strength);
                row[x] = 0x00190D1F | alpha << 24;
            }
            bitmap.setRGB(0, y, width, 1, row, 0, width);
        }
        return upload(bitmap);
    }

    public void hudStage(DrawContext graphics, int x, int y, int width, int height, int border) {
        if (width < 2 || height < 2 || !KothAwt.images()) return;
        var stage = new Stage(width, height, border);
        draw(graphics, hudStages.computeIfAbsent(stage, this::hudStageTile), x, y, width, height, width, height);
        KothLiquidGlass.preparePreview(graphics,hudStageImages.get(stage),x,y,width,height);
    }

    private Identifier hudStageTile(Stage stage) {
        if (hudScene == null) {
            try (var resource = KothPaint.class.getResourceAsStream("/assets/kothclient/textures/hud/world.png")) {
                if (resource == null || (hudScene = ImageIO.read(resource)) == null) throw new IOException("Missing HUD scene");
            } catch (IOException error) {
                org.slf4j.LoggerFactory.getLogger("KOTH").warn("Could not load the HUD preview", error);
                hudScene = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
                hudScene.setRGB(0, 0, 0xFF19141D);
            }
        }
        var bitmap = new BufferedImage(stage.width, stage.height, BufferedImage.TYPE_INT_ARGB);
        var pen = bitmap.createGraphics();
        try {
            var shape = new RoundRectangle2D.Float(0, 0, stage.width, stage.height, 24, 24);
            pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            pen.setColor(Color.WHITE);
            pen.fill(shape);
            pen.setComposite(AlphaComposite.SrcIn);
            pen.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            double scale = Math.max((double)stage.width / hudScene.getWidth(), (double)stage.height / hudScene.getHeight());
            int w = (int)Math.ceil(scale * hudScene.getWidth());
            int h = (int)Math.ceil(scale * hudScene.getHeight());
            pen.drawImage(hudScene, (stage.width - w) / 2, (stage.height - h) / 2, w, h, null);
            pen.setComposite(AlphaComposite.SrcAtop);
            pen.setPaint(new GradientPaint(0, 0, new Color(0x4D16101C, true),
                0, stage.height, new Color(0x7615101B, true)));
            pen.fillRect(0, 0, stage.width, stage.height);
            pen.setColor(new Color(stage.border, true));
            pen.draw(new RoundRectangle2D.Float(.5f, .5f, stage.width - 1, stage.height - 1, 23, 23));
        } finally {
            pen.dispose();
        }
        hudStageImages.put(stage,bitmap);
        return upload(bitmap);
    }

    private Identifier tile(Tile tile) { return upload(picture(tile)); }

    private BufferedImage picture(Tile tile) {
        int density = tile.density;
        var bitmap = new BufferedImage(tile.width * density, tile.height * density, BufferedImage.TYPE_INT_ARGB);
        cachedTilePixels += (long)bitmap.getWidth() * bitmap.getHeight();
        Graphics2D pen = bitmap.createGraphics();
        try {
            pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            pen.scale(density, density);
            if (tile.finish == Finish.HEX) {
                var hex = new Path2D.Float();
                float w = tile.width, h = tile.height;
                hex.moveTo(w * .5f, 0);
                hex.lineTo(w * .94f, h * .25f);
                hex.lineTo(w * .94f, h * .75f);
                hex.lineTo(w * .5f, h);
                hex.lineTo(w * .06f, h * .75f);
                hex.lineTo(w * .06f, h * .25f);
                hex.closePath();
                pen.setColor(new Color(tile.top, true));
                pen.fill(hex);
                return bitmap;
            }
            if (tile.finish == Finish.GLOW) {
                float r = tile.width / 2f;
                var color = new Color(tile.top & 0xFFFFFF);
                pen.setPaint(new java.awt.RadialGradientPaint(r, r, r, new float[] {0f, .35f, .7f, 1f}, new Color[] {
                    new Color(color.getRed(), color.getGreen(), color.getBlue(), 255),
                    new Color(color.getRed(), color.getGreen(), color.getBlue(), 150),
                    new Color(color.getRed(), color.getGreen(), color.getBlue(), 45),
                    new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)}));
                pen.fillRect(0, 0, tile.width, tile.height);
                return bitmap;
            }
            if (tile.finish == Finish.SOFT_RING) {
                float r = tile.width / 2f;
                pen.setPaint(new java.awt.RadialGradientPaint(r, r, r, new float[] {0f, .55f, .8f, .9f, .97f, 1f}, new Color[] {
                    new Color(255, 255, 255, 0), new Color(255, 255, 255, 0), new Color(255, 255, 255, 60),
                    new Color(255, 255, 255, 255), new Color(255, 255, 255, 90), new Color(255, 255, 255, 0)}));
                pen.fillRect(0, 0, tile.width, tile.height);
                return bitmap;
            }
            if (tile.finish == Finish.MASK || tile.finish == Finish.RING) {
                int inset = tile.finish == Finish.RING ? 1 : tile.angle;
                int rr = Math.max(0, tile.radius - inset) * 2;
                var interior = new RoundRectangle2D.Float(inset, inset, tile.width - inset * 2, tile.height - inset * 2, rr, rr);
                pen.setColor(Color.WHITE);
                if (tile.finish == Finish.RING) {
                    var outline = new Area(new RoundRectangle2D.Float(0, 0, tile.width, tile.height, tile.radius * 2, tile.radius * 2));
                    outline.subtract(new Area(interior));
                    pen.fill(outline);
                } else {
                    pen.fill(interior);
                }
                return bitmap;
            }
            if (tile.finish == Finish.MASK_GRADIENT || tile.finish == Finish.RIM_MASK || tile.finish == Finish.GLASS_LIGHT) {
                float d = 2f * tile.radius;
                var body = new RoundRectangle2D.Float(0, 0, tile.width, tile.height, d, d);
                int strength = tile.border;
                if (tile.finish == Finish.MASK_GRADIENT) {
                    pen.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, tile.top), 0, tile.height, new Color(255, 255, 255, tile.bottom)));
                    pen.fill(body);
                } else if (tile.finish == Finish.RIM_MASK) {
                    // Outer rim: bright on the lit top-left, fading to the far corner (white; tinted when drawn).
                    pen.setStroke(new java.awt.BasicStroke(1f));
                    pen.setPaint(gradientPaint(tile, 135, 0xFFFFFF | strength << 24, 0xFFFFFF | Math.round(strength * .42f) << 24,
                        0xFFFFFF | Math.round(strength * .16f) << 24, .45f));
                    pen.draw(new RoundRectangle2D.Float(.5f, .5f, tile.width - 1f, tile.height - 1f, Math.max(0, d - 1), Math.max(0, d - 1)));
                } else {
                    if (tile.angle == 1) {
                        // Soft light caught just under the top edge.
                        var clip = pen.getClip();
                        pen.clip(body);
                        float band = Math.min(tile.height * .55f, 16f);
                        pen.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, Math.min(255, strength * 2 / 5)), 0, band, new Color(255, 255, 255, 0)));
                        pen.fill(new java.awt.geom.Rectangle2D.Float(0, 0, tile.width, band));
                        pen.setClip(clip);
                    }
                    if (tile.width > 6 && tile.height > 6) {
                        pen.setStroke(new java.awt.BasicStroke(.75f));
                        pen.setPaint(gradientPaint(tile, 315, 0x00FFFFFF | Math.round(strength * .30f) << 24, 0x00FFFFFF,
                            0x00FFFFFF | Math.round(strength * .10f) << 24, .5f));
                        pen.draw(new RoundRectangle2D.Float(1.75f, 1.75f, tile.width - 3.5f, tile.height - 3.5f, Math.max(0, d - 3.5f), Math.max(0, d - 3.5f)));
                    }
                }
                return bitmap;
            }
            if (tile.finish == Finish.GLASS_CARD || tile.finish == Finish.GLASS_RIM) {
                float d = 2f * tile.radius;
                var body = new RoundRectangle2D.Float(0, 0, tile.width, tile.height, d, d);
                int strength = tile.border >>> 24, rgb = tile.border & 0xFFFFFF;
                if (tile.finish == Finish.GLASS_CARD) {
                    pen.setPaint(new GradientPaint(0, 0, new Color(tile.top, true), 0, tile.height, new Color(tile.bottom, true)));
                    pen.fill(body);
                    // Soft light caught just under the top edge.
                    var clip = pen.getClip();
                    pen.clip(body);
                    float band = Math.min(tile.height * .55f, 16f);
                    pen.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, Math.min(255, strength * 2 / 5)), 0, band, new Color(255, 255, 255, 0)));
                    pen.fill(new java.awt.geom.Rectangle2D.Float(0, 0, tile.width, band));
                    pen.setClip(clip);
                }
                // Outer rim: bright on the lit top-left, fading to the far corner.
                pen.setStroke(new java.awt.BasicStroke(1f));
                pen.setPaint(gradientPaint(tile, 135, rgb | strength << 24, rgb | Math.round(strength * .42f) << 24,
                    rgb | Math.round(strength * .16f) << 24, .45f));
                pen.draw(new RoundRectangle2D.Float(.5f, .5f, tile.width - 1f, tile.height - 1f, Math.max(0, d - 1), Math.max(0, d - 1)));
                // Inner bevel: a fainter second line, lit from the opposite corner, gives the edge thickness.
                if (tile.width > 6 && tile.height > 6) {
                    pen.setStroke(new java.awt.BasicStroke(.75f));
                    pen.setPaint(gradientPaint(tile, 315, 0x00FFFFFF | Math.round(strength * .30f) << 24, 0x00FFFFFF,
                        0x00FFFFFF | Math.round(strength * .10f) << 24, .5f));
                    pen.draw(new RoundRectangle2D.Float(1.75f, 1.75f, tile.width - 3.5f, tile.height - 3.5f, Math.max(0, d - 3.5f), Math.max(0, d - 3.5f)));
                }
                return bitmap;
            }
            if (tile.finish == Finish.HUD) {
                float diameter = 2f * tile.radius;
                var outline = new RoundRectangle2D.Float(.25f, .25f, tile.width - .5f, tile.height - .5f, diameter, diameter);
                int a=tile.top>>>24;
                pen.setPaint(new GradientPaint(0,0,new Color((Math.min(235,a)<<24)|0x30343B,true),0,tile.height,new Color((Math.min(205,a)<<24)|(tile.top&0xFFFFFF),true)));
                pen.fill(outline);
                pen.setStroke(new java.awt.BasicStroke(.65f));
                pen.setPaint(new GradientPaint(0,0,new Color(0x70FFFFFF,true),tile.width,tile.height,new Color(0x12FFFFFF,true)));
                pen.draw(outline);
                if (tile.border != 0) {
                    pen.setStroke(new java.awt.BasicStroke(.5f));
                    pen.setColor(new Color(tile.border, true));
                    pen.draw(outline);
                }
                return bitmap;
            }
            int inset = tile.border == 0 ? 0 : 1;
            int radius = Math.max(0, tile.radius - inset) * 2;
            var interior = new RoundRectangle2D.Float(inset, inset, tile.width - inset * 2, tile.height - inset * 2, radius, radius);
            if (tile.border != 0) {
                var outline = new Area(new RoundRectangle2D.Float(0, 0, tile.width, tile.height, tile.radius * 2, tile.radius * 2));
                outline.subtract(new Area(interior));
                pen.setColor(new Color(tile.border, true));
                pen.fill(outline);
            }
            pen.setPaint(tile.finish == Finish.WORKSPACE
                ? gradientPaint(tile, 155, tile.top, 0x00221328, tile.bottom, .48f)
                : gradientPaint(tile, tile.angle, tile.top, 0, tile.bottom, 0));
            pen.fill(interior);
            if (tile.finish == Finish.WORKSPACE) drawWorkspaceDots(pen, tile.width, tile.height);
            if (tile.finish == Finish.GLASS || tile.finish == Finish.LIT_GLASS) {
                pen.clip(interior);
                if (tile.finish == Finish.LIT_GLASS) {
                    pen.setPaint(gradientPaint(tile, 130, 0x19FFE1EF, 0x00FFE1EF, 0x00FFE1EF, .65f));
                    pen.fill(interior);
                }
                pen.setColor(new Color(0x46FFE6F4, true));
                pen.fillRect(inset, inset, tile.width - inset * 2, 1);
                pen.setColor(new Color(0x16E391C9, true));
                pen.fillRect(inset, tile.height - inset - 1, tile.width - inset * 2, 1);
            }
        } finally { pen.dispose(); }
        return bitmap;
    }

    private static Paint gradientPaint(Tile tile, int degrees, int top, int middle, int bottom, float stop) {
        double angle = Math.toRadians(degrees);
        float dx = (float)Math.sin(angle), dy = (float)-Math.cos(angle);
        float length = Math.abs(dx) * tile.width + Math.abs(dy) * tile.height;
        float cx = tile.width / 2f, cy = tile.height / 2f;
        float x0 = cx - dx * length / 2, y0 = cy - dy * length / 2;
        float x1 = cx + dx * length / 2, y1 = cy + dy * length / 2;
        var start = new Color(top, true);
        var end = new Color(bottom, true);
        if (stop == 0) return new GradientPaint(x0, y0, start, x1, y1, end);
        return new LinearGradientPaint(x0, y0, x1, y1, new float[] {0, stop, 1},
            new Color[] {start, new Color(middle, true), end});
    }

    private static BufferedImage dot;

    private static BufferedImage workspaceDot() {
        var dot = new BufferedImage(3, 3, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                double coverage = 0;
                for (int sy = 0; sy < 4; sy++) {
                    for (int sx = 0; sx < 4; sx++) {
                        double distance = Math.hypot(x + (sx + .5) / 4 - 1, y + (sy + .5) / 4 - 1);
                        coverage += Math.clamp((1.6 - distance) / .6, 0, 1);
                    }
                }
                dot.setRGB(x, y, 0x00FFD7ED | (int)Math.round(41 * coverage / 16) << 24);
            }
        }
        return dot;
    }

    private static void drawWorkspaceDots(Graphics2D pen, int width, int height) {
        if (dot == null) dot = workspaceDot();
        for (int y = 0; y < height; y += 68) {
            for (int x = 0; x < width; x += 68) pen.drawImage(dot, x, y, null);
        }
    }

    private Identifier gradient(Backdrop bg, int width, int height) {
        var bitmap = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var shell = new Shell(0, 0, bg.width, bg.height, 13);
        var pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            float yy = (y + .5f) / height;
            for (int x = 0; x < width; x++) pixels[y * width + x] = backdropColor(bg, (x + .5f) / width, yy);
        }
        boolean frosted = bg.frost && bg.background != bg.ambient;
        int stepX = Math.max(1, (int)Math.round(18 * Math.sqrt(2) * width / bg.width));
        int stepY = Math.max(1, (int)Math.round(18 * Math.sqrt(2) * height / bg.height));
        int[] row = new int[width];
        for (int y = 0; y < height; y++) {
            float py = (y + .5f) * bg.height / height;
            for (int x = 0; x < width; x++) {
                float px = (x + .5f) * bg.width / width;
                int color = pixels[y * width + x];
                if (!shell.contains(px, py)) {
                    color = 0;
                } else if (frosted && (px < bg.chromeLeft || py < bg.chromeTop || py >= bg.height - 29)) {
                    color = frost(pixels, width, height, x, y, stepX, stepY);
                }
                row[x] = color;
            }
            bitmap.setRGB(0, y, width, 1, row, 0, width);
        }
        return upload(bitmap);
    }

    private static int frost(int[] pixels, int width, int height, int x, int y, int stepX, int stepY) {
        // Separable [1, 2, 1] sampling of the underlying static backdrop at 18px effective sigma.
        int r = 0, g = 0, b = 0;
        for (int dy = -1; dy <= 1; dy++) {
            int row = Math.clamp(y + dy * stepY, 0, height - 1) * width;
            for (int dx = -1; dx <= 1; dx++) {
                int index = row + Math.clamp(x + dx * stepX, 0, width - 1);
                int color = pixels[index];
                int weight = (2 - Math.abs(dx)) * (2 - Math.abs(dy));
                r += (color >>> 16 & 255) * weight;
                g += (color >>> 8 & 255) * weight;
                b += (color & 255) * weight;
            }
        }
        float luma = (.213f * r + .715f * g + .072f * b) / 16;
        int red = Math.clamp(Math.round(luma + (r / 16f - luma) * 1.16f), 0, 255);
        int green = Math.clamp(Math.round(luma + (g / 16f - luma) * 1.16f), 0, 255);
        int blue = Math.clamp(Math.round(luma + (b / 16f - luma) * 1.16f), 0, 255);
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    private static float normalCdf(float x) {
        // Normal CDF approximation for the separable CSS box-shadow profile.
        double magnitude = Math.abs(x);
        double t = 1 / (1 + .2316419 * magnitude);
        double tail = .39894228 * Math.exp(-magnitude * magnitude / 2) * t *
            (.31938153 + t * (-.35656378 + t * (1.78147794 + t * (-1.82125598 + t * 1.33027443))));
        return (float)(x < 0 ? tail : 1 - tail);
    }

    private static int backdropColor(Backdrop bg, float x, float y) {
        float high = bloom(x, y, .76f, -.14f, .76f, 1.14f, .57f);
        float low = bloom(x, y, 1f, .85f, 1f, .85f, .55f);
        int base = mix(bg.background, bg.ambient, low * .53f);
        return mix(base, bg.ambient, high);
    }

    private static float bloom(float x, float y, float cx, float cy, float rx, float ry, float stop) {
        float dx = (x - cx) / rx, dy = (y - cy) / ry;
        return Math.max(0, 1 - (float)Math.sqrt((dx * dx + dy * dy) / 2) / stop);
    }

    public static int mix(int a, int b, float ratio) {
        int r = Math.round(((a >> 16) & 255) * (1 - ratio) + ((b >> 16) & 255) * ratio);
        int g = Math.round(((a >> 8) & 255) * (1 - ratio) + ((b >> 8) & 255) * ratio);
        int blue = Math.round((a & 255) * (1 - ratio) + (b & 255) * ratio);
        return 0xFF000000 | r << 16 | g << 8 | blue;
    }

    private KothUiAtlas.Slot place(BufferedImage bitmap) {
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        var slot = atlas ? KothUiAtlas.place(textures, bitmap.getRGB(0, 0, w, h, null, 0, w), w, h) : null;
        return slot != null ? slot : KothUiAtlas.Slot.alone(upload(bitmap), w, h);
    }

    private Identifier upload(BufferedImage bitmap) {
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        var image = new NativeImage(w, h, false);
        int[] pixels = bitmap.getRGB(0, 0, w, h, null, 0, w);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) image.setColorArgb(x, y, pixels[y * w + x]);
        }
        KothUiProfiler.panelUploaded(w * h);
        Identifier id = Identifier.of("kothclient", "ui_paint/" + sequence++);
        textures.registerTexture(id, new KothUiTexture(() -> "KOTH native UI", image));
        return id;
    }

    private static void draw(DrawContext graphics, Identifier texture, int x, int y, int width, int height, int imageWidth, int imageHeight) {
        graphics.drawTexture(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0,
            width, height, imageWidth, imageHeight, imageWidth, imageHeight);
    }

    @Override public void close() {
        if (glowTexture != null) textures.destroyTexture(glowTexture);
        glowTexture = null;
        if (softRingTexture != null) textures.destroyTexture(softRingTexture);
        softRingTexture = null;
        tiles.values().forEach(slot -> slot.free(textures));
        backdrops.values().forEach(textures::destroyTexture);
        hudStages.values().forEach(textures::destroyTexture);
        dialogShadows.values().forEach(textures::destroyTexture);
        bitmaps.values().forEach(bitmap -> bitmap.slot().free(textures));
        bitmaps.clear();
        tiles.clear();
        cachedTilePixels = 0;
        backdrops.clear();
        hudStages.clear();
        hudStageImages.clear();
        dialogShadows.clear();
        hudScene = null;
    }
}
