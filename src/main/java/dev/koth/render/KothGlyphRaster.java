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

import java.awt.Color;
import java.awt.Font;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Transparent grayscale coverage, prefiltered once when a cached label is created. */
public final class KothGlyphRaster {
    private KothGlyphRaster() {}

    public static BufferedImage render(Font font, String text, int width, int height, int density, float ascent) {
        int w = Math.multiplyExact(width, density), h = Math.multiplyExact(height, density);
        int sample = (long)w * h <= 1_048_576 ? 2 : 1;
        var source = new BufferedImage(w * sample, h * sample, BufferedImage.TYPE_INT_ARGB);
        var pen = source.createGraphics();
        try {
            pen.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            pen.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            pen.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            pen.scale(density * sample, density * sample);
            pen.setFont(font);
            pen.setColor(Color.WHITE);
            pen.drawString(text, 0, ascent);
        } finally { pen.dispose(); }
        BufferedImage result = source;
        if (sample != 1) {
            result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            var filter = result.createGraphics();
            try {
                filter.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                filter.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                filter.drawImage(source, 0, 0, w, h, null);
            } finally { filter.dispose(); }
        }
        return result;
    }

    public static int coverage(int pixel) { return (pixel & 0xFF000000) | 0xFFFFFF; }
}
