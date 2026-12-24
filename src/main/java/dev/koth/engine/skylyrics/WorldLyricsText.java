package dev.koth.engine.skylyrics;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.InputStream;
import java.text.Bidi;
import java.text.BreakIterator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One lyric line set like a poster: every row is scaled to fill the same block, and every word is drawn into its own
 * tile of a distance field, so it stays sharp from any distance and can go out of focus. Plain Java, made off the render thread.
 * Lengths are in ems; x runs right from the row's left edge, y up from the middle of the block.
 */
public final class WorldLyricsText {
   private static final String FONT = "/assets/kothsky/fonts/manrope-bold.ttf";
   /** Pixels per em in the tiles, how much finer the shapes are measured, and how far the field reaches. */
   private static final int EM = 72, FINE = 3, REACH = 22;
   private static final int ATLAS = 1024, MAX_ROWS = 4, MAX_WORDS = 64;
   private static final float ROW_EMS = 6.6F, TRACKING = -0.028F;
   /** Width every row is scaled to, how far a row may shrink or grow for it, and the height of the capitals. */
   private static final float BLOCK = 6.4F, SMALLEST = 0.68F, LARGEST = 1.55F, CAPITAL = 0.72F;
   /** Room below a row for its descenders, and the gap to the next one. */
   private static final float DESCENT = 0.2F, GAP = 0.13F;
   /** Room around the letters inside a word's quad. */
   static final float PAD = REACH / (float)EM;
   private static final String[] FALLBACKS = {"Yu Gothic UI", "Yu Gothic", "Malgun Gothic", "Microsoft YaHei UI", "Microsoft YaHei", "Segoe UI"};
   private static Font font;

   /** x, bottom, wide, tall: the quad with its room, at its row's scale. from, to: the word's share of the line's singing time, 0 to 1. */
   record Word(int row, float scale, float x, float bottom, float wide, float tall, float u0, float v0, float u1, float v1, float from, float to) {
   }

   final List<Word> words;
   final float[] rowWidths;
   final float width;
   final float height;
   final boolean rightToLeft;
   /** Beats of singing in the line, from its syllables and pauses. */
   final float beats;
   final int atlasWidth;
   final int atlasHeight;
   final int[][] levels;

   private WorldLyricsText(List<Word> words, float[] rowWidths, float height, boolean rightToLeft, float beats, int atlasWidth, int atlasHeight, int[][] levels) {
      this.words = words;
      this.rowWidths = rowWidths;
      float widest = 0.0F;
      for (float row : rowWidths) {
         widest = Math.max(widest, row);
      }
      this.width = widest;
      this.height = height;
      this.rightToLeft = rightToLeft;
      this.beats = beats;
      this.atlasWidth = atlasWidth;
      this.atlasHeight = atlasHeight;
      this.levels = levels;
   }

   private static final class Piece {
      String text;
      TextLayout shape;
      /** Advance with and without the space after it. */
      float advance, ink;
      int tileX, tileY, tileW, tileH, originX, originY;
   }

   /** Sets one line, or returns null when there is nothing to draw. */
   public static WorldLyricsText of(String line) {
      FontRenderContext context = new FontRenderContext(null, true, true);
      List<Piece> pieces = new ArrayList<>();
      BreakIterator breaks = BreakIterator.getLineInstance();
      breaks.setText(line);
      for (int start = breaks.first(), end = breaks.next(); end != BreakIterator.DONE; start = end, end = breaks.next()) {
         String text = line.substring(start, end).strip();
         if (text.isEmpty()) {
            continue;
         }
         if (pieces.size() == MAX_WORDS) {
            break;
         }
         Piece piece = new Piece();
         piece.text = text;
         Font used = fontFor(text);
         piece.shape = new TextLayout(text, used, context);
         piece.ink = piece.shape.getAdvance();
         piece.advance = piece.ink + (Character.isWhitespace(line.charAt(end - 1)) ? EM * 0.25F : 0.0F);
         pieces.add(piece);
      }
      if (pieces.isEmpty()) {
         return null;
      }
      int[] ends = rows(pieces);
      int atlasHeight = pack(pieces);
      int[] atlas = new int[ATLAS * atlasHeight];
      Arrays.fill(atlas, 0x00FFFFFF);
      for (Piece piece : pieces) {
         field(piece, atlas);
      }

      boolean rightToLeft = new Bidi(line, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT).getBaseLevel() == 1;
      float[] rowWidths = new float[ends.length];
      List<Word> words = new ArrayList<>(pieces.size());
      float weights = 0.0F, sung = 0.0F;
      for (int i = 0; i < pieces.size(); i++) {
         weights += beats(pieces.get(i).text) * (i + 1 == pieces.size() ? 1.3F : 1.0F) + (i + 1 == pieces.size() ? 0.0F : pause(pieces.get(i).text));
      }
      float[] scales = new float[ends.length], baselines = new float[ends.length];
      float below = 0.0F;
      for (int row = 0; row < ends.length; row++) {
         float total = 0.0F;
         for (int i = row == 0 ? 0 : ends[row - 1]; i < ends[row]; i++) {
            total += i + 1 == ends[row] ? pieces.get(i).ink : pieces.get(i).advance;
         }
         rowWidths[row] = total / EM;
         scales[row] = Math.max(SMALLEST, Math.min(LARGEST, BLOCK / rowWidths[row]));
         below += CAPITAL * scales[row];
         baselines[row] = -below;
         below += DESCENT * scales[row] + GAP;
      }
      // The block is centred on its capitals, from the top of the first row to the last baseline.
      float height = -baselines[ends.length - 1];
      int index = 0;
      for (int row = 0; row < ends.length; row++) {
         float total = rowWidths[row] * EM, scale = scales[row], unit = scale / EM;
         float pen = 0.0F, baseline = baselines[row] + height * 0.5F;
         rowWidths[row] *= scale;
         for (; index < ends[row]; index++) {
            Piece p = pieces.get(index);
            float at = rightToLeft ? total - pen - p.ink : pen;
            float share = beats(p.text) * (index + 1 == pieces.size() ? 1.3F : 1.0F) / weights;
            words.add(new Word(row, scale, (at - p.originX) * unit, baseline - (p.tileH - p.originY) * unit, p.tileW * unit, p.tileH * unit,
               p.tileX / (float)ATLAS, p.tileY / (float)atlasHeight, (p.tileX + p.tileW) / (float)ATLAS, (p.tileY + p.tileH) / (float)atlasHeight,
               sung, sung + share));
            sung += share + (index + 1 == pieces.size() ? 0.0F : pause(p.text) / weights);
            pen += p.advance;
         }
      }
      return new WorldLyricsText(words, rowWidths, height, rightToLeft, weights, ATLAS, atlasHeight, SkyMips.chain(atlas, ATLAS, atlasHeight));
   }

   /** How long a word is sung: by its syllables, with a little for its letters. */
   private static float beats(String word) {
      String plain = Normalizer.normalize(word, Normalizer.Form.NFD).toLowerCase(Locale.ROOT);
      float syllables = 0.0F;
      int letters = 0;
      boolean vowel = false;
      for (int i = 0; i < plain.length(); ) {
         int c = plain.codePointAt(i);
         i += Character.charCount(c);
         if (Character.isIdeographic(c) || Character.UnicodeScript.of(c) == Character.UnicodeScript.HIRAGANA
            || Character.UnicodeScript.of(c) == Character.UnicodeScript.KATAKANA) {
            // Every character is sung on its own.
            syllables += 0.8F;
            vowel = false;
         } else if (Character.isLetter(c)) {
            boolean now = "aeiouy\u0430\u0435\u0438\u043e\u0443\u044b\u044d\u044e\u044f".indexOf(c) >= 0;
            if (now && !vowel) {
               syllables++;
            }
            vowel = now;
            letters++;
         }
      }
      return 0.35F + Math.max(letters == 0 ? 0.0F : 0.6F, syllables) * 0.8F + letters * 0.05F;
   }

   /** Beats of singing in a whole text. */
   static float beatsOf(String text) {
      float sum = 0.0F;
      for (String word : text.strip().split("\\s+")) {
         if (!word.isEmpty()) {
            sum += beats(word) + pause(word);
         }
      }
      return sum;
   }

   /** Milliseconds a line takes to sing, when nothing says so. */
   public static double singingMs(String line) {
      return beatsOf(line) * WorldLyricsPage.BEAT_MS + 200.0;
   }

   /** The breath after a word that ends in punctuation. */
   private static float pause(String word) {
      char last = word.charAt(word.length() - 1);
      return ".!?\u2026\u3002\uff01\uff1f".indexOf(last) >= 0 ? 0.9F : ",;:\u2014\u3001\uff0c".indexOf(last) >= 0 ? 0.55F : 0.0F;
   }

   /** Where each row ends: as few rows as fit, broken where the line breathes and otherwise about equally long. */
   private static int[] rows(List<Piece> pieces) {
      int n = pieces.size();
      float total = 0.0F;
      for (Piece piece : pieces) {
         total += piece.advance;
      }
      int count = Math.max(1, Math.min(Math.min(MAX_ROWS, n), (int)Math.ceil(total / (ROW_EMS * EM) - 0.15F)));
      float ideal = total / count;
      float[][] cost = new float[count + 1][n + 1];
      int[][] from = new int[count + 1][n + 1];
      for (float[] line : cost) {
         Arrays.fill(line, Float.POSITIVE_INFINITY);
      }
      cost[0][0] = 0.0F;
      for (int row = 1; row <= count; row++) {
         for (int end = row; end <= n; end++) {
            float width = 0.0F;
            for (int start = end - 1; start >= row - 1; start--) {
               width += pieces.get(start).advance;
               float off = width - ideal, sum = cost[row - 1][start] + off * off + (end == n ? 0.0F : ideal * ideal * tear(pieces.get(end - 1).text));
               if (sum < cost[row][end]) {
                  cost[row][end] = sum;
                  from[row][end] = start;
               }
            }
         }
      }
      int[] ends = new int[count];
      for (int row = count, end = n; row > 0; row--) {
         ends[row - 1] = end;
         end = from[row][end];
      }
      return ends;
   }

   /** How bad it is to end a row after this word: good after punctuation, bad after a small word that leans on the next. */
   private static float tear(String word) {
      return pause(word) > 0.0F ? -0.2F : word.length() <= 3 && Character.UnicodeScript.of(word.codePointAt(0)) == Character.UnicodeScript.LATIN ? 0.07F : 0.0F;
   }

   /** Gives every word a tile; returns the atlas height. */
   private static int pack(List<Piece> pieces) {
      int x = 0, y = 0, shelf = 0;
      for (Piece piece : pieces) {
         var box = piece.shape.getOutline(null).getBounds2D();
         piece.originX = (int)Math.ceil(-box.getMinX()) + REACH;
         piece.originY = (int)Math.ceil(-box.getMinY()) + REACH;
         piece.tileW = Math.min(ATLAS, Math.max(1, piece.originX + (int)Math.ceil(box.getMaxX()) + REACH));
         piece.tileH = Math.max(1, piece.originY + (int)Math.ceil(box.getMaxY()) + REACH);
         if (x + piece.tileW > ATLAS) {
            x = 0;
            y += shelf + 2;
            shelf = 0;
         }
         piece.tileX = x;
         piece.tileY = y;
         x += piece.tileW + 2;
         shelf = Math.max(shelf, piece.tileH);
      }
      return Math.max(32, (y + shelf + 31) / 32 * 32);
   }

   /** Writes the word's distance field into the atlas alpha: 0.5 on the outline, more inside. */
   private static void field(Piece piece, int[] atlas) {
      int w = piece.tileW * FINE, h = piece.tileH * FINE;
      BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
      Graphics2D g = image.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      g.setColor(Color.WHITE);
      AffineTransform place = AffineTransform.getScaleInstance(FINE, FINE);
      place.translate(piece.originX, piece.originY);
      g.fill(piece.shape.getOutline(place));
      g.dispose();
      byte[] ink = ((DataBufferByte)image.getRaster().getDataBuffer()).getData();
      float[] outside = new float[w * h], inside = new float[w * h];
      for (int i = 0; i < ink.length; i++) {
         boolean in = (ink[i] & 0xFF) > 127;
         outside[i] = in ? 0.0F : FAR;
         inside[i] = in ? FAR : 0.0F;
      }
      distances(outside, w, h);
      distances(inside, w, h);
      for (int y = 0; y < piece.tileH; y++) {
         for (int x = 0; x < piece.tileW; x++) {
            float sum = 0.0F;
            for (int j = 0; j < FINE; j++) {
               for (int i = 0; i < FINE; i++) {
                  int at = (y * FINE + j) * w + x * FINE + i;
                  sum += (float)(Math.sqrt(inside[at]) - Math.sqrt(outside[at]));
               }
            }
            float distance = sum / (FINE * FINE * FINE);
            int value = Math.round(Math.max(0.0F, Math.min(1.0F, 0.5F + distance / (2.0F * REACH))) * 255.0F);
            atlas[(piece.tileY + y) * ATLAS + piece.tileX + x] = value << 24 | 0xFFFFFF;
         }
      }
   }

   private static final float FAR = 1.0E10F;

   /** Squared distance to the nearest zero, in place (Felzenszwalb and Huttenlocher). */
   private static void distances(float[] grid, int w, int h) {
      int n = Math.max(w, h);
      float[] f = new float[n], z = new float[n + 1];
      int[] v = new int[n];
      for (int x = 0; x < w; x++) {
         pass(grid, x, w, h, f, v, z);
      }
      for (int y = 0; y < h; y++) {
         pass(grid, y * w, 1, w, f, v, z);
      }
   }

   private static void pass(float[] grid, int offset, int stride, int n, float[] f, int[] v, float[] z) {
      for (int q = 0; q < n; q++) {
         f[q] = grid[offset + q * stride];
      }
      int k = 0;
      v[0] = 0;
      z[0] = Float.NEGATIVE_INFINITY;
      z[1] = Float.POSITIVE_INFINITY;
      for (int q = 1; q < n; q++) {
         float s;
         do {
            int r = v[k];
            s = (float)(((double)f[q] - f[r] + (double)q * q - (double)r * r) / (2.0 * (q - r)));
         } while (s <= z[k] && --k >= 0);
         k++;
         v[k] = q;
         z[k] = s;
         z[k + 1] = Float.POSITIVE_INFINITY;
      }
      k = 0;
      for (int q = 0; q < n; q++) {
         while (z[k + 1] < q) {
            k++;
         }
         float d = q - v[k];
         grid[offset + q * stride] = d * d + f[v[k]];
      }
   }

   private static synchronized Font fontFor(String text) {
      if (font == null) {
         Font base;
         try (InputStream in = WorldLyricsText.class.getResourceAsStream(FONT)) {
            base = in == null ? new Font(Font.SANS_SERIF, Font.BOLD, 1) : Font.createFont(Font.TRUETYPE_FONT, in);
         } catch (Exception unreadable) {
            base = new Font(Font.SANS_SERIF, Font.BOLD, 1);
         }
         font = base.deriveFont((float)EM).deriveFont(Map.of(TextAttribute.KERNING, TextAttribute.KERNING_ON, TextAttribute.TRACKING, TRACKING));
      }
      if (font.canDisplayUpTo(text) == -1) {
         return font;
      }
      // Windows' own sans faces for scripts Manrope lacks; Java's fallback for Japanese has serifs.
      for (String name : FALLBACKS) {
         Font other = new Font(name, Font.BOLD, EM);
         if (other.getFamily(java.util.Locale.ROOT).equals(name) && other.canDisplayUpTo(text) == -1) {
            return other;
         }
      }
      return new Font(Font.SANS_SERIF, Font.BOLD, EM);
   }
}
