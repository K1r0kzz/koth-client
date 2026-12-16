package dev.koth.render;

import java.awt.Color;
import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * KOTH paints its text and panels with Java2D. The Java runtimes inside phone launchers have no system font
 * configuration, and Java then throws an Error ("Fontconfig head is null") on the first text; on macOS a Java2D call
 * before Minecraft sets headless mode starts Cocoa on the wrong thread and the window hangs. {@link #prepare()} avoids
 * both before anything is drawn. {@link #fonts()} and {@link #images()} say what really works, so the callers can fall
 * back to Minecraft's own font and plain rectangles instead of failing.
 */
public final class KothAwt {
    private static final Logger LOG = LoggerFactory.getLogger("KOTH");
    private static Boolean images, fonts;

    private KothAwt() {}

    /** Called from preLaunch, before any Java2D class is used. */
    public static void prepare() {
        try {
            if (KothPlatform.mac() || KothPlatform.mobile()) System.setProperty("java.awt.headless", "true");
            if (!KothPlatform.mobile() || KothPlatform.mac() || System.getProperty("sun.awt.fontconfig") != null) return;
            // Some launchers already ship one inside their runtime; that one knows the phone's fonts.
            Path lib = Path.of(System.getProperty("java.home", ""), "lib");
            if (Files.exists(lib.resolve("fontconfig.properties")) || Files.exists(lib.resolve("fontconfig.bfc"))) return;
            // KOTH loads its own font files; Java only needs a configuration to exist, with at least one entry.
            Path file = Files.createTempFile("koth-fontconfig", ".properties");
            file.toFile().deleteOnExit();
            Files.writeString(file, "version=1\nsequence.allfonts=default\n");
            System.setProperty("sun.awt.fontconfig", file.toAbsolutePath().toString());
            LOG.info("Phone launcher: using KOTH's own Java font configuration");
        } catch (java.io.IOException | RuntimeException error) {
            LOG.warn("Could not prepare Java fonts; the text may use Minecraft's font", error);
        }
    }

    /** True when Java2D can paint pictures at all. */
    public static synchronized boolean images() {
        if (images == null) {
            if (off("koth.noAwtImages")) return images = false;
            try {
                var picture = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
                var pen = picture.createGraphics();
                pen.setColor(Color.WHITE);
                pen.fill(new java.awt.geom.Ellipse2D.Float(0, 0, 4, 4));
                pen.dispose();
                images = (picture.getRGB(2, 2) >>> 24) != 0;
            } catch (Throwable error) {
                images = false;
                LOG.warn("Java2D is not available here; KOTH uses plain rectangles and Minecraft's menus", error);
            }
        }
        return images;
    }

    /** True when Java2D can also load and draw a bundled font. */
    public static synchronized boolean fonts() {
        if (fonts == null) {
            if (!images() || off("koth.noAwtFonts")) return fonts = false;
            try (var input = KothAwt.class.getResourceAsStream("/assets/kothclient/font/inter-regular.ttf")) {
                Font font = Font.createFont(Font.TRUETYPE_FONT, input).deriveFont(12f);
                var context = new FontRenderContext(new AffineTransform(), true, true);
                boolean measured = font.getStringBounds("KOTH", context).getWidth() > 1;
                KothGlyphRaster.render(font, "KOTH", 48, 18, 1, font.getLineMetrics("KOTH", context).getAscent());
                // Characters Inter does not have fall back to the logical font, which is what usually breaks on phones.
                new Font(Font.DIALOG, Font.PLAIN, 12).getStringBounds("KOTH", context);
                fonts = measured;
            } catch (Throwable error) {
                fonts = false;
                LOG.warn("Java fonts are not available here; KOTH text uses Minecraft's font", error);
            }
        }
        return fonts;
    }

    /** Test switches (-Dkoth.noAwtFonts=true, -Dkoth.noAwtImages=true) to see the fallback on any computer. */
    private static boolean off(String property) { return Boolean.getBoolean(property); }
}
