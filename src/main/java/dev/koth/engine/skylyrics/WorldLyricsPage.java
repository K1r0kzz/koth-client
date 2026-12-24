package dev.koth.engine.skylyrics;

import java.nio.ByteBuffer;

/**
 * A lyric line standing in the world. Its place and angle are fixed when it appears; this class only moves the words
 * of it. A line arrives as outlines that swing up one after another. The voice then runs through it as a wave: letter by
 * letter it fills in, lifts towards you, glows and cools, and stays behind as a solid letter with real sides. A finished
 * line steps back and dims, and leaves upwards out of focus.
 */
public final class WorldLyricsPage {
   static final int QUAD_BYTES = 4 * 32;
   private static final float ARRIVE = 0.7F, STAGGER = 0.06F, CASCADE = 0.55F, LEAVE = 0.9F;
   private static final float SETTLED = 0.62F, STEP_BACK = 0.7F, TILT = (float)Math.toRadians(18.0);
   /** Width of the soft edge between sung and unsung, in ems. */
   private static final float EDGE = 0.55F;
   /** Milliseconds per beat of singing; how long a sung word takes to cool, and how far back a word starts its swing. */
   static final float BEAT_MS = 270.0F;
   private static final float COOL_MS = 850.0F, SWING = (float)Math.toRadians(62.0);
   /** How far the wave lifts a letter, how thick a sung letter is, how much of that shows below it, and how wide the strips are that bend with the wave; in ems. */
   private static final float LIFT = 0.17F, THICK = 0.19F, UNDER = 0.3F, STRIP = 0.42F;
   /** Quads behind the face that make up the sides of the letters, and the most strips in a word. */
   private static final int SIDES = 7, FEW_SIDES = 3, MAX_STRIPS = 10;
   /** What a quad is, for the shader: 0 the face, up to 14 the sides from front to back, 15 the shadow and light behind. */
   private static final int BEHIND = 15;
   /** Blocks ahead of you at which a line starts to fade as you come up to it. */
   public static final float CLEAR = 3.4F;
   public final WorldLyricsText text;
   private final long start, end;
   private final double born;
   private final boolean cascade;
   private double x, y, z;
   private final float forwardX, forwardY, forwardZ, rightX, rightY, rightZ, upX, upY, upZ, normalX, normalY, normalZ;
   private final float em, near;
   private final int side;
   private double endedAt = Double.NaN, leftAt = Double.NaN;
   private boolean gone;

   /** Where a line goes: from the eye along a view direction; everything else follows from it. */
   public record Place(double eyeX, double eyeY, double eyeZ, float yaw, float pitch, float distance, float offset, float height, float em, int side) {
      /** The same picture on the screen, but closer: it slides along the lines of sight, so it clears what is in the way. */
      public Place closer(float share) {
         return new Place(eyeX, eyeY, eyeZ, yaw, pitch, distance * share, offset * share, height * share, em * share, side);
      }

      /** Lifted, if it has to be, so that the lowest row stands at least {@code floor} blocks above or below the eye; below is negative. */
      public Place standing(WorldLyricsText text, float floor) {
         double tilt = Math.toRadians(pitch);
         float least = text.height * 0.5F * em + (float)((floor + Math.sin(tilt) * distance) / Math.cos(tilt));
         return least <= height ? this : new Place(eyeX, eyeY, eyeZ, yaw, pitch, distance, offset, least, em, side);
      }

      public Place other() {
         return new Place(eyeX, eyeY, eyeZ, yaw, pitch, distance, offset, height, em, -side);
      }
   }

   public WorldLyricsPage(WorldLyricsText text, Place place, long start, long end, double now, boolean cascade) {
      this.text = text;
      this.start = start;
      this.end = end;
      this.born = now;
      this.cascade = cascade;
      this.side = place.side;
      this.em = place.em;
      this.near = Math.min(CLEAR * Math.min(1.0F, place.em / 0.4F), place.distance * 0.55F);
      double yaw = Math.toRadians(place.yaw), pitch = Math.toRadians(place.pitch);
      this.forwardX = (float)(-Math.sin(yaw) * Math.cos(pitch));
      this.forwardY = (float)-Math.sin(pitch);
      this.forwardZ = (float)(Math.cos(yaw) * Math.cos(pitch));
      float acrossX = (float)-Math.cos(yaw), acrossZ = (float)-Math.sin(yaw);
      this.upX = (float)(-Math.sin(yaw) * Math.sin(pitch));
      this.upY = (float)Math.cos(pitch);
      this.upZ = (float)(Math.cos(yaw) * Math.sin(pitch));
      this.x = place.eyeX + this.forwardX * place.distance + acrossX * place.side * place.offset + this.upX * place.height;
      this.y = place.eyeY + this.forwardY * place.distance + this.upY * place.height;
      this.z = place.eyeZ + this.forwardZ * place.distance + acrossZ * place.side * place.offset + this.upZ * place.height;
      // The outer end leans towards the eye, like a page held open.
      float cos = (float)Math.cos(TILT), sin = (float)Math.sin(TILT) * place.side;
      this.rightX = acrossX * cos - this.forwardX * sin;
      this.rightY = -this.forwardY * sin;
      this.rightZ = acrossZ * cos - this.forwardZ * sin;
      this.normalX = -this.forwardX * cos - acrossX * sin;
      this.normalY = -this.forwardY * cos;
      this.normalZ = -this.forwardZ * cos - acrossZ * sin;
   }

   /** Points the line of sight must reach: both ends and the middle, top and bottom. Six of x, y, z. */
   public double[] corners() {
      double[] out = new double[18];
      float half = this.text.height * 0.5F;
      for (int i = 0; i < 6; i++) {
         float across = this.side * this.text.width * (i / 2) * 0.5F * this.em, rise = (i % 2 == 0 ? half : -half) * this.em;
         out[i * 3] = this.x + this.rightX * across + this.upX * rise;
         out[i * 3 + 1] = this.y + this.rightY * across + this.upY * rise;
         out[i * 3 + 2] = this.z + this.rightZ * across + this.upZ * rise;
      }
      return out;
   }

   /** Whether the two lines cover each other on the screen, seen from the eye. */
   public boolean overlaps(WorldLyricsPage other, double eyeX, double eyeY, double eyeZ) {
      double base = Math.atan2(other.z - eyeZ, other.x - eyeX);
      double[] a = this.extent(base, eyeX, eyeY, eyeZ), b = other.extent(base, eyeX, eyeY, eyeZ);
      double room = 0.02;
      return a[0] < b[1] + room && b[0] < a[1] + room && a[2] < b[3] + room && b[2] < a[3] + room;
   }

   /** Least and most angle across and up, in radians. */
   private double[] extent(double base, double eyeX, double eyeY, double eyeZ) {
      double[] corners = this.corners(), out = {9.0, -9.0, 9.0, -9.0};
      for (int i = 0; i < corners.length; i += 3) {
         double dx = corners[i] - eyeX, dy = corners[i + 1] - eyeY, dz = corners[i + 2] - eyeZ;
         double across = Math.IEEEremainder(Math.atan2(dz, dx) - base, Math.PI * 2.0), up = Math.atan2(dy, Math.sqrt(dx * dx + dz * dz));
         out[0] = Math.min(out[0], across);
         out[1] = Math.max(out[1], across);
         out[2] = Math.min(out[2], up);
         out[3] = Math.max(out[3], up);
      }
      return out;
   }

   /** The middle of the block: x, y, z. */
   public double[] middle() {
      float across = this.side * this.text.width * 0.5F * this.em;
      return new double[]{this.x + this.rightX * across, this.y + this.rightY * across, this.z + this.rightZ * across};
   }

   /** How much farther ahead the line has to be so that you do not run into it; 0 when it is far enough. */
   public double tooClose(double eyeX, double eyeY, double eyeZ) {
      double along = (this.x - eyeX) * this.forwardX + (this.y - eyeY) * this.forwardY + (this.z - eyeZ) * this.forwardZ;
      return Math.max(0.0, this.near * 1.25 - along);
   }

   /** Moves the line on, away from where you stood when it appeared. */
   public void push(double blocks) {
      this.x += this.forwardX * blocks;
      this.y += this.forwardY * blocks;
      this.z += this.forwardZ * blocks;
   }

   /** The direction {@link #push} moves in. */
   public double[] forward() {
      return new double[]{this.forwardX, this.forwardY, this.forwardZ};
   }

   /** Whether you are past the line or right in front of it, where it has faded. */
   public boolean passed(double eyeX, double eyeY, double eyeZ) {
      return this.ahead(eyeX, eyeY, eyeZ) < 0.15F;
   }

   public double squaredDistance(double eyeX, double eyeY, double eyeZ) {
      double dx = this.x - eyeX, dy = this.y - eyeY, dz = this.z - eyeZ;
      return dx * dx + dy * dy + dz * dz;
   }

   /** Sends the line away; a second call changes nothing. */
   public void leave(double now) {
      if (Double.isNaN(this.leftAt)) {
         this.leftAt = now;
      }
   }

   /** Milliseconds from the start of a line to the end of its last word: often sooner than the next line. */
   public static double singingMs(WorldLyricsText text, long start, long end) {
      return Math.max(1.0, Math.min((end - start) * 0.96, text.beats * BEAT_MS + 200.0));
   }

   /** When its singing starts and ends, in song time. */
   public long start() {
      return this.start;
   }

   public long end() {
      return this.end;
   }

   public boolean leaving() {
      return !Double.isNaN(this.leftAt);
   }

   public boolean gone() {
      return this.gone;
   }

   /** 1 in front of the page, 0 beside it: it is never seen from behind. */
   private float ahead(double eyeX, double eyeY, double eyeZ) {
      double dx = this.x - eyeX, dy = this.y - eyeY, dz = this.z - eyeZ;
      float along = (float)(dx * this.forwardX + dy * this.forwardY + dz * this.forwardZ);
      float front = -(float)(dx * this.normalX + dy * this.normalY + dz * this.normalZ);
      return Math.min(smooth((along - this.near * 0.16F) / (this.near * 0.84F)), smooth(front / (this.near * 0.35F)));
   }

   /**
    * Appends the words to {@code out}, relative to the eye; returns how many quads. Song time in ms, now in seconds.
    * {@code light} is the colour a word glows in while it is sung, {@code glow} how much, 0 to 1.
    */
   int write(ByteBuffer out, double eyeX, double eyeY, double eyeZ, double song, double now, float linger, int argb, float opacity, int light, float glow) {
      float ahead = this.ahead(eyeX, eyeY, eyeZ);
      if (ahead <= 0.0F && now - this.born > 0.25) {
         // Walked past. Once it is sung it does not come back.
         this.gone |= song >= this.end || this.leaving();
         return 0;
      }
      if (song >= this.end && Double.isNaN(this.endedAt)) {
         this.endedAt = now;
      } else if (song < this.end - 1000) {
         this.endedAt = Double.NaN;
      }
      float settled = Double.isNaN(this.endedAt) ? 0.0F : smooth((float)(now - this.endedAt) / 0.8F);
      if (!Double.isNaN(this.endedAt) && now - this.endedAt > linger || this.squaredDistance(eyeX, eyeY, eyeZ) > 64 * 64) {
         this.leave(now);
      }
      int count = this.text.words.size(), quads = 0, sides = count > 24 ? FEW_SIDES : SIDES;
      float step = this.cascade ? Math.min(STAGGER, CASCADE / count) : 0.0F;
      if (this.leaving() && now - this.leftAt > LEAVE + step * count) {
         this.gone = true;
         return 0;
      }
      double span = singingMs(this.text, this.start, this.end), voice = song - this.start;
      short lightColor = (short)((light >> 19 & 31) << 11 | (light >> 10 & 63) << 5 | light >> 3 & 31);
      float baseX = (float)(this.x - eyeX), baseY = (float)(this.y - eyeY), baseZ = (float)(this.z - eyeZ);
      // It never stands quite still, like something hung in the air.
      float sway = (float)Math.sin((now - this.born) * 0.9 + this.side) * 0.02F;
      // Back to front: the shadow, the sides, the faces.
      for (int layer = sides + 1; layer >= 0; layer--) {
         float deepness = Math.min(1.0F, layer / (float)sides);
         int kind = layer == 0 ? 0 : layer > sides ? BEHIND : Math.max(1, Math.round(deepness * 14.0F));
         for (int i = 0; i < count; i++) {
            WorldLyricsText.Word word = this.text.words.get(i);
            float in = clamp((float)(now - this.born - i * step) / ARRIVE);
            float away = this.leaving() ? clamp((float)(now - this.leftAt - i * step) / LEAVE) : 0.0F;
            float shown = smooth(in * 1.5F) * (1.0F - smooth(away));
            float alpha = shown * ahead * opacity * (1.0F - (1.0F - SETTLED) * settled) * (argb >>> 24) / 255.0F;
            double from = word.from() * span, held = (word.to() - word.from()) * span;
            if (alpha < 0.004F || kind > 0 && kind < BEHIND && voice < from - 60.0) {
               continue;
            }
            if (kind > 0 && kind < BEHIND) {
               // The sides lie over each other, so a faint letter needs fainter ones.
               alpha *= shown * shown * ahead * ahead;
            }
            float arrived = 1.0F - (float)Math.pow(1.0F - in, 4.0);
            float rise = (arrived - 1.0F) * 0.3F + away * away * 0.6F + sway;
            float depth = (1.0F - arrived) * -0.35F - settled * STEP_BACK;
            float swing = (1.0F - arrived) * SWING - away * away * 0.35F, upright = (float)Math.cos(swing), back = (float)Math.sin(swing);
            float pad = WorldLyricsText.PAD * word.scale(), inkWide = word.wide() - 2.0F * pad;
            float soft = clamp(Math.max(Math.max((1.0F - in) * (1.0F - in), away), Math.max((1.0F - ahead) * 0.85F, settled * 0.06F)));
            float left = (this.side > 0 ? 0.0F : -this.text.rowWidths[word.row()]) + word.x();
            float foot = word.bottom() + rise + pad;
            float reach = (float)((voice - from) / held) * (inkWide + EDGE) - EDGE * 0.5F;
            // A quick word is only brushed by the wave.
            float strength = Math.max(0.35F, clamp((float)held / 420.0F)) * word.scale();
            int color = Math.round(clamp(alpha) * 255.0F) << 24 | argb & 0xFFFFFF;
            int strips = Math.max(1, Math.min(MAX_STRIPS, (int)Math.ceil(word.wide() / STRIP)));
            for (int strip = 0; strip < strips; strip++) {
               for (int corner = 0; corner < 4; corner++) {
                  boolean top = corner < 2;
                  float share = (strip + (corner == 1 || corner == 2 ? 1 : 0)) / (float)strips;
                  float along = share * word.wide() - pad;
                  if (this.text.rightToLeft) {
                     along = inkWide - along;
                  }
                  // Since the voice passed this part of the word, in ms.
                  float since = (float)(voice - from - held * along / inkWide);
                  float wave = smooth((since + 150.0F) / 210.0F) * (float)Math.exp(-Math.max(0.0F, since - 60.0F) / 380.0F) * strength;
                  float heat = smooth((since + 90.0F) / 150.0F) * (float)Math.exp(-Math.max(0.0F, since) / COOL_MS) * glow;
                  float solid = smooth((since + 60.0F) / 320.0F) * THICK * word.scale() * shown * ahead * deepness;
                  float stand = (top ? word.tall() : 0.0F) - pad;
                  float across = (left + share * word.wide()) * this.em, over = (foot + wave * 0.035F - solid * UNDER + stand * upright) * this.em;
                  float deep = (depth + wave * LIFT - solid - stand * back) * this.em;
                  float lit = Math.max(-80.0F, Math.min(80.0F, (reach - along) / EDGE + 0.5F));
                  out.putFloat(baseX + this.rightX * across + this.upX * over + this.normalX * deep)
                     .putFloat(baseY + this.rightY * across + this.upY * over + this.normalY * deep)
                     .putFloat(baseZ + this.rightZ * across + this.upZ * over + this.normalZ * deep)
                     .putFloat(word.u0() + (word.u1() - word.u0()) * share).putFloat(top ? word.v0() : word.v1())
                     .put((byte)(color >> 16)).put((byte)(color >> 8)).put((byte)color).put((byte)(color >>> 24))
                     .putShort((short)(Math.round(soft * 1000.0F) + kind * 2000)).putShort((short)Math.round(lit * 400.0F))
                     .putShort((short)Math.round(heat * 1000.0F)).putShort(lightColor);
               }
               quads++;
            }
         }
      }
      return quads;
   }

   /** The most quads {@link #write} can append. */
   int mostQuads() {
      int strips = 0;
      for (WorldLyricsText.Word word : this.text.words) {
         strips += Math.max(1, Math.min(MAX_STRIPS, (int)Math.ceil(word.wide() / STRIP)));
      }
      return strips * ((this.text.words.size() > 24 ? FEW_SIDES : SIDES) + 2);
   }

   private static float clamp(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }

   private static float smooth(float value) {
      float t = clamp(value);
      return t * t * (3.0F - 2.0F * t);
   }
}
