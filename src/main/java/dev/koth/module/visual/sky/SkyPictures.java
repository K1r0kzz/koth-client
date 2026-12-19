package dev.koth.module.visual.sky;

import dev.koth.render.Colorway;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;

/** Menu pictures of the newer skies: photographs of the real shader, in the colours picked, drifting very slowly. */
final class SkyPictures {
    private SkyPictures() {}

    private record Tinted(BufferedImage image, int colours) {}
    private static final Map<SkyAppearancePreset, BufferedImage> SOURCES = new EnumMap<>(SkyAppearancePreset.class);
    private static final Map<SkyAppearancePreset, Tinted> TINTED = new EnumMap<>(SkyAppearancePreset.class);

    static void paint(Graphics2D g, SkyAppearancePreset style, int width, int height, float time, SkyAppearanceTransition transition) {
        if (style == SkyAppearancePreset.COLORWAY) {
            colorway(g, width, height, time);
            return;
        }
        BufferedImage source = SOURCES.computeIfAbsent(style, SkyPictures::load);
        if (source.getWidth() < 2) {
            g.setColor(new Color(transition.carry(0xFF000000 | style.firstSkyColor), true));
            g.fillRect(0, 0, width, height);
            return;
        }
        var colours = KothSky.colours(style);
        BufferedImage image = source;
        if (!colours.original()) {
            Tinted tinted = TINTED.get(style);
            if (tinted == null || tinted.colours != colours.hashCode()) TINTED.put(style, tinted = new Tinted(tint(source, transition), colours.hashCode()));
            image = tinted.image;
        }
        // the loop of the menu's clock is 150 s: whole turns of the sines keep it seamless
        double zoom = 1.06 + 0.03 * Math.sin(time * Math.PI * 2 / 50), scale = Math.max((double)width / image.getWidth(), (double)height / image.getHeight()) * zoom;
        double roomX = image.getWidth() * scale - width, roomY = image.getHeight() * scale - height;
        var place = AffineTransform.getTranslateInstance(-roomX * (0.5 + 0.45 * Math.sin(time * Math.PI * 2 / 75)), -roomY * (0.5 + 0.45 * Math.cos(time * Math.PI * 2 / 50)));
        place.scale(scale, scale);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(image, place, null);
    }

    private static void colorway(Graphics2D g, int width, int height, float time) {
        Colorway way = KothSky.colorway();
        g.setColor(new Color(Colorway.mix(0xFF08070E, way.second(), .22f)));
        g.fillRect(0, 0, width, height);
        blob(g, width * (.20 + .06 * Math.sin(turn(time, 30))), height * .75, width * .46, way.second(), 210);
        blob(g, width * (.72 + .08 * Math.cos(turn(time, 50))), height * .30, width * .42, way.main(), 220);
        blob(g, width * (.46 + .10 * Math.sin(turn(time, 75))), height * (.20 + .1 * Math.cos(turn(time, 37.5))), width * .22, way.light(), 120);
        blob(g, width * .95, height * (.95 + .08 * Math.sin(turn(time, 50))), width * .30, way.second(), 170);
    }

    private static double turn(float time, double seconds) { return time * Math.PI * 2 / seconds; }

    private static void blob(Graphics2D g, double x, double y, double radius, int colour, int alpha) {
        int rgb = colour & 0xFFFFFF;
        g.setPaint(new RadialGradientPaint((float)x, (float)y, (float)radius, new float[]{0, .35f, .7f, 1}, new Color[]{
            new Color(alpha << 24 | rgb, true), new Color(alpha * 62 / 100 << 24 | rgb, true), new Color(alpha * 16 / 100 << 24 | rgb, true), new Color(rgb, true)}));
        g.fillRect((int)(x - radius), (int)(y - radius), (int)(radius * 2) + 1, (int)(radius * 2) + 1);
    }

    private static BufferedImage load(SkyAppearancePreset style) {
        String name = style.name().toLowerCase(Locale.ROOT);
        try (var input = SkyPictures.class.getResourceAsStream("/assets/kothclient/textures/preview/sky_" + name + ".png")) {
            if (input != null) return ImageIO.read(input);
        } catch (java.io.IOException | RuntimeException error) {
            KothSky.LOGGER.warn("Sky picture {} could not be read", name, error);
        }
        return new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
    }

    /** Every pixel in the style's picked colours, as the shader does it; near-equal colours are worked out once. */
    private static BufferedImage tint(BufferedImage source, SkyAppearanceTransition transition) {
        var result = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        var known = new HashMap<Integer, Integer>();
        for (int y = 0; y < source.getHeight(); y++) for (int x = 0; x < source.getWidth(); x++) {
            result.setRGB(x, y, known.computeIfAbsent(source.getRGB(x, y) & 0xFCFCFC, rgb -> transition.carry(0xFF000000 | rgb)));
        }
        return result;
    }
}
