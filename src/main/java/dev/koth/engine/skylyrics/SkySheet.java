package dev.koth.engine.skylyrics;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;
import java.text.Bidi;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * One line of Sky Lyrics as pictures: the letters, and a small soft one for the light behind them. Long lines take two
 * or three centred rows, so they fit on the screen. Plain Java, made off the render thread.
 */
final class SkySheet {
   /** Room around the letters, in ems; the light fades out inside it. */
   static final float PAD = 0.42F;
   private static final float ROW_EMS = 13.0F, LEADING = 1.16F, TRACKING = -0.02F;
   private static final int MAX_ROWS = 3, MAX_WIDTH = 4096, GLOW = 4;

   /** v0, v1: the row's strip of the picture. s0, s1: where its text begins and ends. t0, t1: when it is sung, 0 to 1. */
   record Row(float v0, float v1, float s0, float s1, float t0, float t1) {
   }

   final int width, height, glowWidth, glowHeight;
   final int[][] letters;
   final int[] glow;
   final List<Row> rows;
   /** Height of the whole picture in ems. */
   final float ems;
   final boolean rightToLeft;
   /** Middle and height of the gap left for an emoji, as shares of the picture. */
   final float gapX, gapY, gapSize;

   private SkySheet(int width, int height, int[][] letters, int[] glow, int glowWidth, int glowHeight, List<Row> rows, float ems, boolean rightToLeft, float gapX, float gapY, float gapSize) {
      this.width = width;
      this.height = height;
      this.letters = letters;
      this.glow = glow;
      this.glowWidth = glowWidth;
      this.glowHeight = glowHeight;
      this.rows = rows;
      this.ems = ems;
      this.rightToLeft = rightToLeft;
      this.gapX = gapX;
      this.gapY = gapY;
      this.gapSize = gapSize;
   }

   /** Draws {@code before}, and {@code after} behind a gap of {@code gapEms} when that is over 0; such a line stays on one row. */
   static SkySheet of(String before, String after, float gapEms, Font base, float pixels) {
      Font font = base.deriveFont(pixels).deriveFont(Map.of(TextAttribute.KERNING, TextAttribute.KERNING_ON, TextAttribute.TRACKING, TRACKING));
      FontRenderContext context = new FontRenderContext(null, true, true);
      boolean split = gapEms > 0.0F;
      List<String> texts = split ? List.of(before, after) : rows(before, font, context, pixels);
      float[] wide = new float[texts.size()];
      float widest = 0.0F;
      for (int i = 0; i < wide.length; i++) {
         wide[i] = advance(texts.get(i), font, context);
         widest = Math.max(widest, wide[i]);
      }
      if (split) {
         widest = wide[0] + gapEms * pixels + wide[1];
      }
      int pad = Math.round(PAD * pixels);
      if (widest + pad * 2 > MAX_WIDTH && pixels > 24.0F) {
         return of(before, after, gapEms, base, Math.max(24.0F, pixels * (MAX_WIDTH - 1.0F) / (widest + pad * 2) * 0.98F));
      }

      int count = split ? 1 : texts.size();
      float line = LEADING * pixels;
      // The glow is a quarter of the size, so both sides divide by it.
      int w = (Math.min(MAX_WIDTH, Math.round(widest) + pad * 2) + GLOW - 1) / GLOW * GLOW, h = (Math.round(count * line) + pad * 2 + GLOW - 1) / GLOW * GLOW;
      BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = image.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      g.setColor(Color.WHITE);
      List<Row> rows = new ArrayList<>();
      double total = 0.0, sung = 0.0;
      for (String text : texts) {
         total += Math.max(1.0E-3, WorldLyricsText.beatsOf(text));
      }
      float gapX = 0.0F, gapY = 0.0F, gapSize = 0.0F;
      for (int i = 0; i < count; i++) {
         float x = (w - (split ? widest : wide[i])) * 0.5F, baseline = pad + (i + 0.5F) * line + 0.36F * pixels;
         write(g, texts.get(i), font, context, x, baseline);
         double beats = Math.max(1.0E-3, WorldLyricsText.beatsOf(texts.get(i)));
         if (split) {
            write(g, after, font, context, x + wide[0] + gapEms * pixels, baseline);
            gapX = (x + wide[0] + gapEms * pixels * 0.5F) / w;
            gapY = (baseline - 0.36F * pixels) / h;
            gapSize = gapEms * pixels / h;
            beats = total;
         }
         rows.add(new Row(i == 0 ? 0.0F : (pad + i * line) / h, i + 1 == count ? 1.0F : (pad + (i + 1) * line) / h, x / w, (w - x) / w,
            (float)(sung / total), (float)((sung + beats) / total)));
         sung += beats;
      }
      g.dispose();
      int[] letters = image.getRGB(0, 0, w, h, null, 0, w);
      for (int i = 0; i < letters.length; i++) {
         // Transparent white instead of black: filtering would darken the edges.
         letters[i] |= 0xFFFFFF;
      }
      boolean rightToLeft = new Bidi(before + after, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT).getBaseLevel() == 1;
      return new SkySheet(w, h, SkyMips.chain(letters, w, h), glow(letters, w, h, pixels), w / GLOW, h / GLOW, rows, h / pixels, rightToLeft, gapX, gapY, gapSize);
   }

   private static float advance(String text, Font font, FontRenderContext context) {
      return text.isEmpty() ? 0.0F : new TextLayout(text, font, context).getAdvance();
   }

   private static void write(Graphics2D g, String text, Font font, FontRenderContext context, float x, float baseline) {
      if (!text.isEmpty()) {
         new TextLayout(text, font, context).draw(g, x, baseline);
      }
   }

   /** As few rows as fit, about equally long, broken after punctuation when that is near. */
   private static List<String> rows(String text, Font font, FontRenderContext context, float pixels) {
      float total = advance(text, font, context);
      int count = Math.min(MAX_ROWS, (int)Math.ceil(total / (ROW_EMS * pixels) - 0.1F));
      List<String> out = new ArrayList<>();
      BreakIterator breaks = BreakIterator.getLineInstance();
      breaks.setText(text);
      int start = 0;
      for (int left = count; left > 1; left--) {
         float rest = advance(text.substring(start).strip(), font, context), ideal = rest / left, best = Float.POSITIVE_INFINITY;
         int at = -1;
         for (int end = breaks.following(start); end != BreakIterator.DONE && end < text.length(); end = breaks.next()) {
            String row = text.substring(start, end).strip();
            if (row.isEmpty()) {
               continue;
            }
            float off = Math.abs(advance(row, font, context) - ideal) / ideal - (",.;:!?\u2026\u3001\u3002".indexOf(row.charAt(row.length() - 1)) >= 0 ? 0.25F : 0.0F);
            if (off < best) {
               best = off;
               at = end;
            }
         }
         if (at < 0) {
            break;
         }
         out.add(text.substring(start, at).strip());
         start = at;
      }
      out.add(text.substring(start).strip());
      return out;
   }

   /** The letters at a quarter of the size, blurred three times: close to a true Gaussian, without box corners. */
   private static int[] glow(int[] letters, int w, int h, float pixels) {
      int gw = w / GLOW, gh = h / GLOW, radius = Math.max(1, Math.round(pixels * PAD / GLOW / 3.0F) - 1);
      float[] light = new float[gw * gh], other = new float[gw * gh];
      for (int y = 0; y < gh; y++) {
         for (int x = 0; x < gw; x++) {
            int sum = 0;
            for (int j = 0; j < GLOW; j++) {
               for (int i = 0; i < GLOW; i++) {
                  sum += letters[(y * GLOW + j) * w + x * GLOW + i] >>> 24;
               }
            }
            light[y * gw + x] = sum / (255.0F * GLOW * GLOW);
         }
      }
      for (int pass = 0; pass < 3; pass++) {
         for (int y = 0; y < gh; y++) {
            blur(light, other, y * gw, 1, gw, radius);
         }
         for (int x = 0; x < gw; x++) {
            blur(other, light, x, gw, gh, radius);
         }
      }
      int[] out = new int[light.length];
      for (int i = 0; i < out.length; i++) {
         out[i] = Math.min(255, Math.round(light[i] * 330.0F)) << 24 | 0xFFFFFF;
      }
      return out;
   }

   private static void blur(float[] from, float[] to, int offset, int stride, int n, int radius) {
      float scale = 1.0F / (radius * 2 + 1), sum = 0.0F;
      for (int i = 0; i <= Math.min(radius, n - 1); i++) {
         sum += from[offset + i * stride];
      }
      for (int i = 0; i < n; i++) {
         to[offset + i * stride] = sum * scale;
         if (i + radius + 1 < n) {
            sum += from[offset + (i + radius + 1) * stride];
         }
         if (i - radius >= 0) {
            sum -= from[offset + (i - radius) * stride];
         }
      }
   }
}
