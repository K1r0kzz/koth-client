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
    /** Loaded on first use, and never where Java fonts do not work (see {@link KothAwt#fonts()}). */
    private static final class Faces {
        private static final Font REGULAR = load("inter-regular.ttf", Font.PLAIN);
        private static final Font SEMIBOLD = load("inter-semibold.ttf", Font.BOLD);
        private static final Font BRAND = new Font("Georgia", Font.BOLD, 23);
    }
    /** Without Java fonts (some phone launchers) the same labels are drawn with Minecraft's font. */
    private final boolean vanilla = !KothAwt.fonts();
    private final Map<Integer, Font> headings = new HashMap<>();
    private final Map<Integer, Font> fonts = new HashMap<>();
    private final Map<Label, Rendered> cache = new LinkedHashMap<>(128, .75f, true);
    private final LinkedHashMap<Label, Integer> widths = new LinkedHashMap<>(128, .75f, true);
    private final TextureManager textures;
    private final int density;
    // Optional family replacing Inter for plain and bold labels (headings and the brand keep theirs).
    private Font customRegular, customBold;
    /** Interface fonts the user can pick; Inter is the default. */
    public static final java.util.List<String> FAMILIES = java.util.List.of("Inter", "DM Sans", "Manrope", "System");
    private String family = "Inter";
    private static Font dmRegular, dmBold, manropeRegular, manropeBold, systemRegular, systemBold;
    private static int sequence;
    private long cachedPixels;
    private final LinkedHashMap<Label, int[]> dimensions = new LinkedHashMap<>(128, .75f, true);

    private boolean atlas;

    /** Keeps the words in the shared HUD atlas, so they reach the GPU together. Same pixels. */
    public KothTypography atlased() { atlas = true; return this; }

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
        if (vanilla) return;
        switch (next) {
            case "DM Sans" -> {
                if (dmRegular == null) {
                    dmRegular = load("dmsans-regular.ttf", Font.PLAIN);
                    dmBold = load("dmsans-semibold.ttf", Font.BOLD);
                }
                customRegular = dmRegular;
                customBold = dmBold;
            }
            case "Manrope" -> {
                if (manropeRegular == null) {
                    manropeRegular = load("manrope-medium.ttf", Font.PLAIN);
                    manropeBold = load("manrope-bold.ttf", Font.BOLD);
                }
                customRegular = manropeRegular;
                customBold = manropeBold;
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

    /** A font file bundled in assets/kothclient/font (Dialog if it cannot be read; null where Java fonts do not work). */
    public static Font bundled(String file, int style) {
        return KothAwt.fonts() ? load(file, style) : null;
    }

    /**
     * Distance from the top of a drawn label to the middle of its capital letters. Drawing at
     * {@code centreY - capMiddle(...)} puts the text optically in the middle of a row, whatever the font.
     */
    public float capMiddle(int size, boolean bold) {
        if (vanilla) return size * (VANILLA_TOP + 3.5f * VANILLA_SCALE);
        int key = size * 2 + (bold ? 1 : 0);
        if (!family.equals(capFamily)) { capMiddles.clear(); capFamily = family; }
        return capMiddles.computeIfAbsent(key, ignored -> measureCapMiddle(size, bold));
    }

    private final Map<Integer, Float> capMiddles = new HashMap<>();
    private String capFamily = "";

    private float measureCapMiddle(int size, boolean bold) {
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
        if (label.brand) return Faces.BRAND.deriveFont((float)label.size);
        if (label.heading) return headings.computeIfAbsent(label.size, size ->
            Faces.SEMIBOLD.deriveFont((float)size).deriveFont(Map.of(TextAttribute.TRACKING, -.035f)));
        Font base = label.bold ? (customBold != null ? customBold : Faces.SEMIBOLD) : (customRegular != null ? customRegular : Faces.REGULAR);
        Font font = fonts.computeIfAbsent(label.size * 2 + (label.bold ? 1 : 0), ignored -> base.deriveFont((float)label.size));
        return font.canDisplayUpTo(label.text) < 0 ? font : new Font(Font.DIALOG, label.bold ? Font.BOLD : Font.PLAIN, label.size);
    }

    // Minecraft's capitals are 7 units high; Inter's are about .7 of the size and start about .24 of it from the top.
    private static final float VANILLA_SCALE = .1f, VANILLA_TOP = .24f;

    private static net.minecraft.text.Text vanillaText(String value, boolean bold) {
        return net.minecraft.text.Text.literal(value).styled(style -> style.withBold(bold));
    }

    private static int vanillaWidth(String value, int size, boolean bold) {
        return (int)Math.ceil(net.minecraft.client.MinecraftClient.getInstance().textRenderer.getWidth(vanillaText(value, bold)) * size * VANILLA_SCALE);
    }

    private static void vanillaDraw(DrawContext graphics, String value, int x, int y, int size, int color, boolean bold) {
        if (value.isEmpty() || (color >>> 24) == 0) return;
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        pose.translate(x, y + size * VANILLA_TOP);
        pose.scale(size * VANILLA_SCALE, size * VANILLA_SCALE);
        graphics.drawText(net.minecraft.client.MinecraftClient.getInstance().textRenderer, vanillaText(value, bold), 0, 0, color, false);
        pose.popMatrix();
    }

    public int width(String value, int size, boolean bold) {
        if (vanilla) return vanillaWidth(value, size, bold);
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
            removed.slot.free(textures);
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
        if (vanilla) return vanillaWidth(value, size, true);
        return (int)Math.ceil(font(label).getStringBounds(value, METRICS).getWidth());
    }

    /**
     * Draws a whole word in one go but colours it column by column: the word's texture is drawn in 1-pixel wide
     * slices, each tinted with {@code colorAt.applyAsInt(column)}. Spacing and kerning stay exactly as in
     * {@link #draw}, while the colour can change smoothly along the word (gradients that flow through the letters).
     */
    public void drawShaded(DrawContext graphics, String value, int x, int y, int size, boolean bold, java.util.function.IntUnaryOperator colorAt) {
        if (value.isEmpty()) return;
        if (vanilla) {
            vanillaDraw(graphics, value, x, y, size, colorAt.applyAsInt(vanillaWidth(value, size, bold) / 2), bold);
            return;
        }
        shaded(graphics, new Label(value, size, bold, false, false), x, y, colorAt);
    }

    /** {@link #heading} coloured column by column, like {@link #drawShaded}; returns the width like heading. */
    public int headingShaded(DrawContext graphics, String value, int x, int y, int size, java.util.function.IntUnaryOperator colorAt) {
        if (value.isEmpty()) return 0;
        if (vanilla) return heading(graphics, value, x, y, size, colorAt.applyAsInt(0));
        var label = new Label(value, size, true, false, true);
        shaded(graphics, label, x, y, colorAt);
        return (int)Math.ceil(font(label).getStringBounds(value, METRICS).getWidth());
    }

    private void shaded(DrawContext graphics, Label key, int x, int y, java.util.function.IntUnaryOperator colorAt) {
        Rendered label = rendered(graphics, key);
        int r = label.resolution, regionHeight = label.height * r;
        // Neighbouring columns of one colour go out as a single slice: same pixels, far fewer elements.
        for (int column = 0, end; column < label.width; column = end) {
            int color = colorAt.applyAsInt(column);
            end = column + 1;
            while (end < label.width && colorAt.applyAsInt(end) == color) end++;
            if ((color >>> 24) == 0) continue;
            graphics.drawTexture(RenderPipelines.GUI_TEXTURED, label.slot.id(), x + column, y, label.slot.u() + column * r, label.slot.v(),
                end - column, label.height, (end - column) * r, regionHeight, label.slot.textureWidth(), label.slot.textureHeight(), color);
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
        if (vanilla) {
            vanillaDraw(graphics, key.text, x, y, key.size, color, key.bold);
            return;
        }
        int[] bounds = dimensions.computeIfAbsent(key, label -> {
            Font font = font(label);
            return new int[]{Math.max(2, (int)Math.ceil(font.getStringBounds(label.text, METRICS).getWidth()) + 3),
                Math.max(2, (int)Math.ceil(font.getLineMetrics(label.text, METRICS).getHeight()) + 2)};
        });
        int resolution = KothRasterQuality.density(graphics, density, bounds[0], bounds[1]);
        Label raster = new Label(key.text, key.size, key.bold, key.brand, key.heading, resolution);
        Rendered label = cache.computeIfAbsent(raster, this::rasterize);
        graphics.drawTexture(RenderPipelines.GUI_TEXTURED, label.slot.id(), x, y, label.slot.u(), label.slot.v(), label.width, label.height,
            label.width * resolution, label.height * resolution, label.slot.textureWidth(), label.slot.textureHeight(), color);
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
        int[] pixels = bitmap.getRGB(0, 0, imageWidth, imageHeight, null, 0, imageWidth);
        if (atlas) {
            int[] covered = new int[pixels.length];
            for (int i = 0; i < pixels.length; i++) covered[i] = KothGlyphRaster.coverage(pixels[i]);
            var slot = KothUiAtlas.place(textures, covered, imageWidth, imageHeight);
            if (slot != null) {
                KothUiProfiler.textUploaded(imageWidth * imageHeight);
                cachedPixels += (long)imageWidth * imageHeight;
                return new Rendered(slot, width, height, density);
            }
        }
        NativeImage image = new NativeImage(imageWidth, imageHeight, false);
        for (int y = 0; y < imageHeight; y++) {
            for (int x = 0; x < imageWidth; x++) image.setColorArgb(x, y, KothGlyphRaster.coverage(pixels[y * imageWidth + x]));
        }
        KothUiProfiler.textUploaded(imageWidth * imageHeight);
        Identifier id = Identifier.of("kothclient", "ui_text/" + sequence++);
        textures.registerTexture(id, new KothUiTexture(() -> "KOTH text", image));
        cachedPixels += (long)imageWidth * imageHeight;
        return new Rendered(KothUiAtlas.Slot.alone(id, imageWidth, imageHeight), width, height, density);
    }

    @Override public void close() {
        for (Rendered label : cache.values()) label.slot.free(textures);
        cache.clear();
        widths.clear();
        cachedPixels = 0;
        dimensions.clear();
    }

    private record Label(String text, int size, boolean bold, boolean brand, boolean heading, int resolution) {
        public Label(String text, int size, boolean bold, boolean brand, boolean heading) { this(text, size, bold, brand, heading, 0); }
    }
    private record Rendered(KothUiAtlas.Slot slot, int width, int height, int resolution) {}
}
