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

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.awt.geom.AffineTransform;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;

/** Draws Inter at framebuffer resolution through Minecraft textures. */
public final class KothTypography implements AutoCloseable {
    private static final FontRenderContext METRICS = new FontRenderContext(new AffineTransform(), true, true);
    private static final Font REGULAR = load("inter-regular.ttf", Font.PLAIN);
    private static final Font SEMIBOLD = load("inter-semibold.ttf", Font.BOLD);
    private static final Font BRAND = new Font("Georgia", Font.BOLD, 23);
    private final Map<Integer, Font> headings = new HashMap<>();
    private final Map<Integer, Font> fonts = new HashMap<>();
    private final Map<Label, Rendered> cache = new LinkedHashMap<>(128, .75f, true);
    private final LinkedHashMap<Label, Integer> widths = new LinkedHashMap<>(128, .75f, true);
    private final TextureManager textures;
    private final int density;
    // Optional family replacing Inter for plain and bold labels (headings and the brand keep theirs).
    private Font customRegular, customBold;
    /** Interface fonts the user can pick; Inter is the default. */
    public static final java.util.List<String> FAMILIES = java.util.List.of("Inter", "DM Sans", "System");
    private String family = "Inter";
    private static Font dmRegular, dmBold, systemRegular, systemBold;
    private static int sequence;
    private long cachedPixels;
    private final LinkedHashMap<Label, int[]> dimensions = new LinkedHashMap<>(128, .75f, true);

    public KothTypography(TextureManager textures) { this(textures, 1); }

    public KothTypography(TextureManager textures, int density) {
        this(textures, density, null, null);
    }

    /** A renderer whose plain and bold labels use {@code regular} and {@code bold} instead of Inter. */
    public KothTypography(TextureManager textures, int density, Font regular, Font bold) {
        this.textures = textures;
        this.density = density;
        this.customRegular = regular;
        this.customBold = bold;
    }

    /**
     * Switches plain and bold labels to {@code name} (one of {@link #FAMILIES}); headings and the brand keep Inter.
     * Cheap when the family is unchanged; a change drops the cached text so it is drawn again in the new font.
     */
    public void family(String name) {
        String next = name != null && FAMILIES.contains(name) ? name : "Inter";
        if (next.equals(family)) return;
        family = next;
        switch (next) {
            case "DM Sans" -> {
                if (dmRegular == null) {
                    dmRegular = load("dmsans-regular.ttf", Font.PLAIN);
                    dmBold = load("dmsans-semibold.ttf", Font.BOLD);
                }
                customRegular = dmRegular;
                customBold = dmBold;
            }
            case "System" -> {
                if (systemRegular == null) {
                    Font segoe = new Font("Segoe UI", Font.PLAIN, 12);
                    boolean installed = !Font.DIALOG.equalsIgnoreCase(segoe.getFamily());
                    systemRegular = installed ? segoe : new Font(Font.SANS_SERIF, Font.PLAIN, 12);
                    Font segoeBold = new Font("Segoe UI Semibold", Font.PLAIN, 12);
                    systemBold = !Font.DIALOG.equalsIgnoreCase(segoeBold.getFamily()) ? segoeBold
                        : installed ? new Font("Segoe UI", Font.BOLD, 12) : new Font(Font.SANS_SERIF, Font.BOLD, 12);
                }
                customRegular = systemRegular;
                customBold = systemBold;
            }
            default -> {
                customRegular = null;
                customBold = null;
            }
        }
        fonts.clear();
        close();
    }

    public String family() { return family; }

    /** A font file bundled in assets/kothclient/font (Dialog if it cannot be read). */
    public static Font bundled(String file, int style) {
        return load(file, style);
    }

    /**
     * Distance from the top of a drawn label to the middle of its capital letters. Drawing at
     * {@code centreY - capMiddle(...)} puts the text optically in the middle of a row, whatever the font.
     */
    public float capMiddle(int size, boolean bold) {
        Font font = font(new Label("H", size, bold, false, false));
        float ascent = font.getLineMetrics("H", METRICS).getAscent();
        double cap = font.createGlyphVector(METRICS, "H").getVisualBounds().getHeight();
        return ascent - (float)cap / 2f;
    }

    private static Font load(String file, int style) {
        try (var input = KothTypography.class.getResourceAsStream("/assets/kothclient/font/" + file)) {
            if (input != null) return Font.createFont(Font.TRUETYPE_FONT, input);
        } catch (Exception error) {
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Cannot load {}", file, error);
        }
        return new Font(Font.DIALOG, style, 12);
    }

    private Font font(Label label) {
        if (label.brand) return BRAND.deriveFont((float)label.size);
        if (label.heading) return headings.computeIfAbsent(label.size, size ->
            SEMIBOLD.deriveFont((float)size).deriveFont(Map.of(TextAttribute.TRACKING, -.035f)));
        Font base = label.bold ? (customBold != null ? customBold : SEMIBOLD) : (customRegular != null ? customRegular : REGULAR);
        Font font = fonts.computeIfAbsent(label.size * 2 + (label.bold ? 1 : 0), ignored -> base.deriveFont((float)label.size));
        return font.canDisplayUpTo(label.text) < 0 ? font : new Font(Font.DIALOG, label.bold ? Font.BOLD : Font.PLAIN, label.size);
    }

    public int width(String value, int size, boolean bold) {
        Label label = new Label(value, size, bold, false, false);
        return widths.computeIfAbsent(label, key -> (int)Math.ceil(font(key).getStringBounds(key.text, METRICS).getWidth()));
    }

    public String fit(String value, int maximum, int size, boolean bold) {
        if (width(value, size, bold) <= maximum) return value;
        if (width("…", size, bold) > maximum) return "";
        int end = value.length();
        while (end > 0 && width(value.substring(0, end) + "…", size, bold) > maximum) {
            end = value.offsetByCodePoints(end, -1);
        }
        return value.substring(0, end) + "…";
    }

    public void beginFrame() {
        while (widths.size() > 512) widths.pollFirstEntry();
        while (dimensions.size() > 512) dimensions.pollFirstEntry();
        var entries = cache.entrySet().iterator();
        while ((cache.size() > 280 || cachedPixels > 16_777_216L) && entries.hasNext()) {
            Rendered removed = entries.next().getValue();
            cachedPixels -= (long)removed.width * removed.height * removed.resolution * removed.resolution;
            textures.destroyTexture(removed.id);
            entries.remove();
        }
    }

    public void draw(DrawContext graphics, String value, int x, int y, int size, int color, boolean bold) {
        draw(graphics, new Label(value, size, bold, false, false), x, y, color);
    }

    public void brand(DrawContext graphics, String value, int x, int y, int size, int color) {
        draw(graphics, new Label(value, size, true, true, false), x, y, color);
    }

    public int heading(DrawContext graphics, String value, int x, int y, int size, int color) {
        var label = new Label(value, size, true, false, true);
        draw(graphics, label, x, y, color);
        return (int)Math.ceil(font(label).getStringBounds(value, METRICS).getWidth());
    }

    /**
     * Draws a whole word in one go but colours it column by column: the word's texture is drawn in 1-pixel wide
     * slices, each tinted with {@code colorAt.applyAsInt(column)}. Spacing and kerning stay exactly as in
     * {@link #draw}, while the colour can change smoothly along the word (gradients that flow through the letters).
     */
    public void drawShaded(DrawContext graphics, String value, int x, int y, int size, boolean bold, java.util.function.IntUnaryOperator colorAt) {
        if (value.isEmpty()) return;
        Rendered label = rendered(graphics, new Label(value, size, bold, false, false));
        int r = label.resolution, regionHeight = label.height * r, textureWidth = label.width * r;
        for (int column = 0; column < label.width; column++) {
            int color = colorAt.applyAsInt(column);
            if ((color >>> 24) == 0) continue;
            graphics.drawTexture(RenderPipelines.GUI_TEXTURED, label.id, x + column, y, (float)(column * r), 0f, 1, label.height,
                r, regionHeight, textureWidth, regionHeight, color);
        }
    }

    private Rendered rendered(DrawContext graphics, Label key) {
        int[] bounds = dimensions.computeIfAbsent(key, label -> {
            Font font = font(label);
            return new int[]{Math.max(2, (int)Math.ceil(font.getStringBounds(label.text, METRICS).getWidth()) + 3),
                Math.max(2, (int)Math.ceil(font.getLineMetrics(label.text, METRICS).getHeight()) + 2)};
        });
        int resolution = KothRasterQuality.density(graphics, density, bounds[0], bounds[1]);
        return cache.computeIfAbsent(new Label(key.text, key.size, key.bold, key.brand, key.heading, resolution), this::rasterize);
    }

    private void draw(DrawContext graphics, Label key, int x, int y, int color) {
        if (key.text.isEmpty()) return;
        int[] bounds = dimensions.computeIfAbsent(key, label -> {
            Font font = font(label);
            return new int[]{Math.max(2, (int)Math.ceil(font.getStringBounds(label.text, METRICS).getWidth()) + 3),
                Math.max(2, (int)Math.ceil(font.getLineMetrics(label.text, METRICS).getHeight()) + 2)};
        });
        int resolution = KothRasterQuality.density(graphics, density, bounds[0], bounds[1]);
        Label raster = new Label(key.text, key.size, key.bold, key.brand, key.heading, resolution);
        Rendered label = cache.computeIfAbsent(raster, this::rasterize);
        graphics.drawTexture(RenderPipelines.GUI_TEXTURED, label.id, x, y, 0f, 0f, label.width, label.height,
            label.width * resolution, label.height * resolution, label.width * resolution, label.height * resolution, color);
    }

    private Rendered rasterize(Label label) {
        int density = label.resolution;
        Font font = font(label);
        var metrics = font.getLineMetrics(label.text, METRICS);
        int width = Math.max(2, (int)Math.ceil(font.getStringBounds(label.text, METRICS).getWidth()) + 3);
        int height = Math.max(2, (int)Math.ceil(metrics.getHeight()) + 2);
        int imageWidth = width * density;
        int imageHeight = height * density;
        var bitmap = KothGlyphRaster.render(font, label.text, width, height, density, metrics.getAscent());
        NativeImage image = new NativeImage(imageWidth, imageHeight, false);
        int[] pixels = bitmap.getRGB(0, 0, imageWidth, imageHeight, null, 0, imageWidth);
        for (int y = 0; y < imageHeight; y++) {
            for (int x = 0; x < imageWidth; x++) image.setColorArgb(x, y, KothGlyphRaster.coverage(pixels[y * imageWidth + x]));
        }
        KothUiProfiler.textUploaded(imageWidth * imageHeight);
        Identifier id = Identifier.of("kothclient", "ui_text/" + sequence++);
        textures.registerTexture(id, new KothUiTexture(() -> "KOTH text", image));
        cachedPixels += (long)imageWidth * imageHeight;
        return new Rendered(id, width, height, density);
    }

    @Override public void close() {
        for (Rendered label : cache.values()) textures.destroyTexture(label.id);
        cache.clear();
        widths.clear();
        cachedPixels = 0;
        dimensions.clear();
    }

    private record Label(String text, int size, boolean bold, boolean brand, boolean heading, int resolution) {
        public Label(String text, int size, boolean bold, boolean brand, boolean heading) { this(text, size, bold, brand, heading, 0); }
    }
    private record Rendered(Identifier id, int width, int height, int resolution) {}
}
