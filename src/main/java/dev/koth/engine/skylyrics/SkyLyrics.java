package dev.koth.engine.skylyrics;

import java.awt.Font;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public final class SkyLyrics {
   private static final Logger LOGGER = LoggerFactory.getLogger("KOTH");
   private static final SkyLyrics INSTANCE = new SkyLyrics();
   private static final String FONT = "/assets/kothsky/fonts/manrope-bold.ttf";
   private static final long LEAD_MS = 200L;
   /** Size of the letters, in degrees per em. */
   private static final float LINE_DEGREES = 3.6F;
   private static final float TITLE_DEGREES = 1.7F;
   private static final float TITLE_GAP_DEGREES = 1.3F;
   private static final float MAX_WIDTH_DEGREES = 100.0F;
   private static final float RISE_DEGREES = 1.6F;
   private static final float FADE_RATE = 2.0F;
   private static final float FOLLOW_RATE = 2.2F;
   private static final float LINE_PX = 120.0F;
   private static final float TITLE_PX = 64.0F;
   private static final int SEGMENTS = 64;
   /** Strength of the part of the line that is not sung yet, and of the dark behind the letters. */
   private static final float UNSUNG = 0.5F, SHADE = 0.3F;
   private static final int FALLBACK_GLOW = 0xFFF4E6;
   private static final float EMOJI_SCALE = 1.0F;
   private static final float EMOJI_GAP_DEGREES = 0.8F;
   private static final long EMOJI_COOLDOWN_NS = 5000000000L;
   private static final float WORD_EMOJI_EM = 1.6F;
   private static final float BEHIND_SCALE = 2.8F;
   private static final float BEHIND_ALPHA = 0.32F;
   private static final float PEEP_IN_SECONDS = 5.0F;
   private static final float PEEP_OUT_SECONDS = 1.8F;
   private static final float PEEP_KEEP_SECONDS = 30.0F;
   private static final double PEEP_CLOCK_WRAP = 21600.0;
   private static final int PEEP_LINE = -24876;
   private static final int PEEP_TITLE = -34104;
   private static final int PEEP_GLOW = 16723349;
   private final ExecutorService raster = Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(task, "KOTH Sky Lyrics");
      thread.setDaemon(true);
      return thread;
   });
   private final SkyLyrics.Slot line = new SkyLyrics.Slot(LINE_DEGREES, LINE_PX);
   private final SkyLyrics.Slot title = new SkyLyrics.Slot(TITLE_DEGREES, TITLE_PX);
   private SkyCanvas canvas;
   private Font font;
   private boolean fontMissing;
   private boolean failed;
   private final Map<SkyEmoji, SkyTexture> emojiTextures = new EnumMap<>(SkyEmoji.class);
   private final Set<SkyEmoji> uploadedEmojis = ConcurrentHashMap.newKeySet();
   private float viewU = Float.NaN;
   private long lastFrame;
   private long lastEmojiAt;
   private boolean emojiRight = true;
   private float emojiScale = 1.0F;
   private float glowAlpha = 0.6F;
   /** Height of the line on show without its room, in ems: the title sits on top of it. */
   private float lineEms = 1.16F;
   private int serial;

   private SkyLyrics() {
   }

   public static void render() {
      INSTANCE.draw();
   }

   public static void reset() {
      INSTANCE.line.close();
      INSTANCE.title.close();
      INSTANCE.viewU = Float.NaN;
      INSTANCE.lastFrame = 0L;
      INSTANCE.failed = false;
   }

   private void draw() {
      if (!this.failed) {
         long now = System.nanoTime();
         float dt = this.lastFrame == 0L ? 0.0F : Math.min((float)(now - this.lastFrame) / 1.0E9F, 0.1F);
         this.lastFrame = now;
         SkyLyricsSource module = SkyLyricsSource.active();
         boolean on = module != null && module.skyLyrics();
         if (on || !this.line.idle() || !this.title.idle()) {
            try {
               if (this.canvas == null) {
                  this.canvas = new SkyCanvas();
               }

               Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();
               float target = MathHelper.floorMod(camera.getYaw() / 360.0F + 0.25F, 1.0F);
               this.viewU = Float.isNaN(this.viewU) ? target : wrap(this.viewU + wrapDelta(target - this.viewU) * Math.min(1.0F, dt * 2.2F));
               this.line
                  .want(
                     on && module.playing() ? module.currentLine() : "",
                     on && module.skyEmojis() ? module.skyEmojiStyle() : null,
                     on ? module.skyEmojiSize() : 1.0F
                  );
               this.title.want(on && module.playing() && module.skyTitle() ? module.title().strip() : "", null, 1.0F);
               this.line.step(dt, this.viewU);
               this.line.sing(on && module.playing() ? module.sung() : 1.0F, dt);
               this.title.step(dt, this.viewU);
               if (this.line.idle() && this.title.idle()) {
                  return;
               }

               boolean follow = !on || module.skyFollow();
               float size = on ? module.skySize() : 1.0F;
               float titleSize = on ? module.skyTitleSize() : 1.0F;
               this.emojiScale = on ? module.skyEmojiSize() : 1.0F;
               this.glowAlpha = on ? module.skyGlow() : 0.6F;
               float height = on ? module.skyHeight() : 28.0F;
               float opacity = on ? module.skyOpacity() : 0.9F;
               int lineColor = on ? module.skyTextColor() : -1;
               int titleColor = on ? module.skyTitleColor() : -1;
               int glow = on ? module.skyGlowColor() : FALLBACK_GLOW;
               this.drawSlot(this.line, follow, height, size, lineColor, glow);
               float ems = this.line.current != null ? this.line.current.ems - SkySheet.PAD * 2.0F : this.lineEms;
               this.lineEms += (ems - this.lineEms) * (1.0F - (float)Math.exp(-dt * 7.0F));
               this.drawSlot(this.title, follow, titleElevation(height, size, titleSize, this.lineEms), titleSize, titleColor, glow);
               this.canvas.flush(opacity);
            } catch (RuntimeException | LinkageError | InternalError var16) {
               this.failed = true;
               if (this.canvas != null) {
                  this.canvas.clear();
               }

               this.line.close();
               this.title.close();
               LOGGER.error("[Koth] Sky lyrics stopped drawing", var16);
            }
         }
      }
   }

   private static float titleElevation(float height, float size, float titleSize, float lineEms) {
      return height + (lineEms * LINE_DEGREES * size + 1.16F * TITLE_DEGREES * titleSize) * 0.5F + TITLE_GAP_DEGREES * Math.max(size, titleSize);
   }

   private void drawSlot(SkyLyrics.Slot slot, boolean follow, float elevation, float size, int color, int glow) {
      SkyLyrics.Shown leaving = slot.leaving;
      SkyLyrics.Shown current = slot.current;
      if (leaving != null) {
         float gone = 1.0F - leaving.alpha;
         this.drawShown(leaving, follow, elevation + gone * gone * RISE_DEGREES * size, slot.degrees * size, color, glow);
      }

      if (current != null) {
         float settle = 1.0F - current.alpha;
         this.drawShown(current, follow, elevation - settle * settle * settle * RISE_DEGREES * size, slot.degrees * size, color, glow);
      }
   }

   private void drawShown(SkyLyrics.Shown shown, boolean follow, float elevation, float degrees, int color, int glow) {
      float shownFor = MathHelper.clamp(shown.alpha, 0.0F, 1.0F);
      float alpha = shownFor * shownFor * (3.0F - 2.0F * shownFor);
      if (!(alpha <= 0.003F)) {
         float sheet = degrees * shown.ems;
         float wide = sheet * shown.aspect;
         if (wide > MAX_WIDTH_DEGREES) {
            float fit = MAX_WIDTH_DEGREES / wide;
            sheet *= fit;
            degrees *= fit;
            wide = MAX_WIDTH_DEGREES;
         }

         // Emojis go by the size of one row, however many the line has.
         float tall = degrees * 1.95F;

         float e = elevation * (float) (Math.PI / 180.0);
         float centre = 0.72F - e / (float) (Math.PI / 3);
         float halfY = sheet * (float) (Math.PI / 180.0) / (float) (Math.PI / 3) * 0.5F;
         float halfU = wide / (360.0F * Math.max(0.2F, MathHelper.cos(e))) * 0.5F;
         float u = follow ? this.viewU : shown.u;
         float top = centre - halfY;
         float bottom = centre + halfY;
         float pop = !(shown.alpha >= 1.0F) && shown == this.line.current ? backOut(alpha) : alpha;
         float time = (float)(System.nanoTime() % 3600000000000L) / 1.0E9F;
         if (shown.emoji != null && shown.style == SkyLyricsSource.SkyEmojiStyle.BEHIND) {
            float sizeH = tall * 2.8F * this.emojiScale * pop * (float) (Math.PI / 180.0) / (float) (Math.PI / 3);
            this.canvas
               .sprite(shown.emoji, u, centre, sizeH, sizeH, MathHelper.sin(time * 0.9F + shown.phase) * 0.05F, withAlpha(16777215, alpha * 0.32F), false);
         }

         float strength = alpha * (color >>> 24) / 255.0F;
         // A new line writes itself in from its first letter; one that leaves fades as a whole.
         float reveal = shown.leaving ? 2.0F : (1.0F - (1.0F - shownFor) * (1.0F - shownFor)) * 1.3F;
         // A dark breath behind the letters keeps white text readable on a bright sky.
         this.rows(shown, shown.glow, u - halfU, u + halfU, top, bottom, 0, strength * SHADE, reveal, false);
         if (this.glowAlpha > 0.0F) {
            this.rows(shown, shown.glow, u - halfU, u + halfU, top, bottom, glow, strength * this.glowAlpha * 0.55F, reveal, true);
         }

         this.rows(shown, shown.fill, u - halfU, u + halfU, top, bottom, color, strength, reveal, false);
         if (shown.emoji != null && shown.style != SkyLyricsSource.SkyEmojiStyle.BEHIND) {
            if (shown.style == SkyLyricsSource.SkyEmojiStyle.REPLACE_WORD) {
               float bob = MathHelper.sin(time * 2.2F + shown.phase) * tall * 0.03F * (float) (Math.PI / 180.0) / (float) (Math.PI / 3);
               float sizeH = shown.emojiSize * (bottom - top) * pop;
               this.canvas
                  .sprite(
                     shown.emoji,
                     u - halfU + shown.emojiX * halfU * 2.0F,
                     top + shown.emojiY * (bottom - top) - bob,
                     sizeH,
                     sizeH,
                     MathHelper.sin(time * 1.7F + shown.phase) * 0.06F,
                     withAlpha(16777215, alpha),
                     false
                  );
            } else {
               float emojiTall = tall * 1.0F * this.emojiScale;
               float emojiDegrees = emojiTall * pop;
               float offsetU = (emojiTall * 0.5F + 0.8F) / (360.0F * Math.max(0.2F, MathHelper.cos(e)));
               float bob = MathHelper.sin(time * 2.2F + shown.phase) * tall * 0.06F;
               float y = 0.72F - (elevation + bob) * (float) (Math.PI / 180.0) / (float) (Math.PI / 3);
               float sizeH = emojiDegrees * (float) (Math.PI / 180.0) / (float) (Math.PI / 3);
               float spin = MathHelper.sin(time * 1.7F + shown.phase) * 0.12F;
               this.canvas.sprite(shown.emoji, u + (shown.right ? 1.0F : -1.0F) * (halfU + offsetU), y, sizeH, sizeH, spin, withAlpha(16777215, alpha), false);
            }
         }
      }
   }

   private void rows(SkyLyrics.Shown shown, SkyTexture texture, float left, float right, float top, float bottom, int rgb, float alpha, float reveal, boolean additive) {
      for (SkySheet.Row row : shown.rows) {
         float share = MathHelper.clamp((shown.sung - row.t0()) / Math.max(1.0E-4F, row.t1() - row.t0()), 0.0F, 1.0F);
         // A little past both ends, so the soft edge starts and ends outside the letters.
         float sweep = MathHelper.lerp(share, row.s0() - 0.04F, row.s1() + 0.04F);
         float dim = additive ? 0.12F : UNSUNG;
         this.canvas.row(texture, left, right, MathHelper.lerp(row.v0(), top, bottom), MathHelper.lerp(row.v1(), top, bottom), row.v0(), row.v1(),
            rgb & 0xFFFFFF, alpha, dim, share >= 1.0F ? 2.0F : sweep, reveal, shown.rightToLeft, additive, SEGMENTS);
      }
   }

   private SkyLyrics.Shown show(SkyLyrics.Raster made, float u) {
      int id = this.serial++;
      SkySheet sheet = made.sheet();
      SkyTexture fill = SkyTexture.upload("sky_lyrics_" + id, sheet.width, sheet.height, sheet.letters);
      SkyTexture glow = SkyTexture.upload("sky_lyrics_glow_" + id, sheet.glowWidth, sheet.glowHeight, sheet.glow);
      SkyLyrics.Shown shown = new SkyLyrics.Shown(fill, glow, sheet, u);
      SkyEmoji emoji = made.emoji();
      if (emoji == null) {
         return shown;
      } else {
         SkyTexture texture = this.emojiTextures.get(emoji);
         if (texture == null && made.emojiPixels() != null) {
            texture = SkyTexture.upload("sky_emoji_" + emoji.name().toLowerCase(Locale.ROOT), 256, 256, made.emojiPixels());
            this.emojiTextures.put(emoji, texture);
            this.uploadedEmojis.add(emoji);
         }

         if (texture == null) {
            return shown;
         } else {
            shown.emoji = texture;
            shown.style = made.style();
            shown.emojiX = sheet.gapX;
            shown.emojiY = sheet.gapY;
            shown.emojiSize = sheet.gapSize;
            if (made.style() == SkyLyricsSource.SkyEmojiStyle.BESIDE) {
               shown.right = this.emojiRight;
               this.emojiRight = !this.emojiRight;
            }

            this.lastEmojiAt = System.nanoTime();
            return shown;
         }
      }
   }

   private static float backOut(float t) {
      float c = 1.70158F;
      float u = t - 1.0F;
      return 1.0F + (c + 1.0F) * u * u * u + c * u * u;
   }

   private SkyLyrics.Raster rasterize(int id, String text, float pixels, SkyLyricsSource.SkyEmojiStyle style, float emojiScale) {
      SkyEmoji.Match match = style != null ? SkyEmoji.match(text) : null;
      SkyEmoji emoji = match != null ? match.emoji() : null;
      int[] emojiPixels = emoji != null && !this.uploadedEmojis.contains(emoji) ? emoji.draw() : null;
      if (emojiPixels == null && emoji != null && !this.uploadedEmojis.contains(emoji)) {
         emoji = null;
      }

      boolean replace = emoji != null && style == SkyLyricsSource.SkyEmojiStyle.REPLACE_WORD;
      String before = replace ? text.substring(0, match.start()) : text;
      String after = replace ? text.substring(match.end()) : "";
      SkySheet sheet = SkySheet.of(before, after, replace ? WORD_EMOJI_EM * emojiScale : 0.0F, this.fontFor(text), pixels);
      return new SkyLyrics.Raster(id, sheet, emoji, emojiPixels, emoji != null ? style : null);
   }

   private Font fontFor(String text) {
      if (this.font == null && !this.fontMissing) {
         try (InputStream in = SkyLyrics.class.getResourceAsStream("/assets/kothsky/fonts/manrope-bold.ttf")) {
            if (in != null) {
               this.font = Font.createFont(0, in);
            } else {
               this.fontMissing = true;
            }
         } catch (Exception var7) {
            this.fontMissing = true;
            LOGGER.warn("[KOTH] Sky lyrics font couldn't load; using the system font", var7);
         }
      }

      return this.font != null && this.font.canDisplayUpTo(text) == -1 ? this.font : new Font("SansSerif", 1, 1);
   }

   private static int withAlpha(int rgb, float alpha) {
      return Math.round(MathHelper.clamp(alpha, 0.0F, 1.0F) * 255.0F) << 24 | rgb & 16777215;
   }

   private static float wrap(float u) {
      return u - (float)Math.floor(u);
   }

   private static float wrapDelta(float delta) {
      return delta - Math.round(delta);
   }

   @Environment(EnvType.CLIENT)
   private record Raster(
      int id,
      SkySheet sheet,
      SkyEmoji emoji,
      int[] emojiPixels,
      SkyLyricsSource.SkyEmojiStyle style
   ) {
   }

   @Environment(EnvType.CLIENT)
   private static final class Shown {
      final SkyTexture fill;
      final SkyTexture glow;
      final float aspect;
      final float ems;
      final java.util.List<SkySheet.Row> rows;
      final boolean rightToLeft;
      boolean leaving;
      boolean singing;
      int id;
      float sung = 1.0F;
      final float u;
      final float phase = (float)(Math.random() * Math.PI * 2.0);
      float alpha;
      SkyTexture emoji;
      SkyLyricsSource.SkyEmojiStyle style;
      boolean right;
      float emojiX;
      float emojiY;
      float emojiSize;

      Shown(SkyTexture fill, SkyTexture glow, SkySheet sheet, float u) {
         this.fill = fill;
         this.glow = glow;
         this.aspect = (float)sheet.width / sheet.height;
         this.ems = sheet.ems;
         this.rows = sheet.rows;
         this.rightToLeft = sheet.rightToLeft;
         this.u = u;
      }

      void close() {
         this.fill.close();
         this.glow.close();
      }
   }

   @Environment(EnvType.CLIENT)
   private final class Slot {
      private final float degrees;
      private final float pixels;
      private String wanted = "";
      private SkyLyricsSource.SkyEmojiStyle wantedStyle;
      private volatile int request;
      private volatile SkyLyrics.Raster ready;
      private SkyLyrics.Shown current;
      private SkyLyrics.Shown leaving;

      Slot(float degrees, float pixels) {
         this.degrees = degrees;
         this.pixels = pixels;
      }

      void want(String text, SkyLyricsSource.SkyEmojiStyle style, float emojiScale) {
         if (!text.equals(this.wanted) || style != this.wantedStyle) {
            this.wanted = text;
            this.wantedStyle = style;
            int id = ++this.request;
            this.ready = null;
            if (!text.isEmpty()) {
               SkyLyricsSource.SkyEmojiStyle emojis = System.nanoTime() - SkyLyrics.this.lastEmojiAt >= 5000000000L ? style : null;
               SkyLyrics.this.raster.submit(() -> {
                  try {
                     SkyLyrics.Raster made = SkyLyrics.this.rasterize(id, text, this.pixels, emojis, emojiScale);
                     if (id == this.request) {
                        this.ready = made;
                     }
                  } catch (Error | RuntimeException var6) {
                     SkyLyrics.LOGGER.warn("[KOTH] Sky lyrics couldn't draw a line", var6);
                  }
               });
            }
         }
      }

      void step(float dt, float u) {
         SkyLyrics.Raster made = this.ready;
         if (made != null && made.id() == this.request) {
            this.ready = null;
            this.retire();
            this.current = SkyLyrics.this.show(made, u);
            this.current.id = made.id();
         } else if (this.wanted.isEmpty()) {
            this.retire();
         }

         if (this.current != null) {
            this.current.alpha = Math.min(1.0F, this.current.alpha + dt * FADE_RATE);
         }

         if (this.leaving != null) {
            this.leaving.alpha -= dt * FADE_RATE;
            if (this.leaving.alpha <= 0.0F) {
               this.leaving.close();
               this.leaving = null;
            }
         }
      }

      /** Moves the sung part on; small steps back in the reported time are not shown. */
      void sing(float sung, float dt) {
         SkyLyrics.Shown shown = this.current;
         // While the next line is being drawn, the time already belongs to it.
         if (shown != null && shown.id == this.request) {
            if (!shown.singing) {
               shown.singing = true;
               shown.sung = sung;
            } else if (sung > shown.sung || shown.sung - sung > 0.15F) {
               shown.sung += (sung - shown.sung) * (1.0F - (float)Math.exp(-dt * 14.0F));
            }
         }
      }

      boolean idle() {
         return this.current == null && this.leaving == null && this.wanted.isEmpty();
      }

      private void retire() {
         if (this.current != null) {
            if (this.leaving != null) {
               this.leaving.close();
            }

            this.leaving = this.current;
            this.leaving.leaving = true;
            this.current = null;
         }
      }

      void close() {
         this.wanted = "";
         this.request++;
         this.ready = null;
         if (this.current != null) {
            this.current.close();
         }

         if (this.leaving != null) {
            this.leaving.close();
         }

         this.current = null;
         this.leaving = null;
      }
   }
}
