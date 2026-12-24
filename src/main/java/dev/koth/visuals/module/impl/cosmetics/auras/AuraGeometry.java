package dev.koth.visuals.module.impl.cosmetics.auras;

final class AuraGeometry {
   static final int LINE = 0;
   static final int MOTE = 1;
   static final int FLOATS = 16;
   private static final float TAU = (float) (Math.PI * 2);
   private static final float DRAG = 0.55F;
   private static final float HAZE = 0.34F;
   private static final float HAZE_BEHIND = 0.45F;
   private static final int COMETS = 3;
   private static final float ORBIT_RADIUS = 0.76F;
   private static final float ORBIT_SPEED = 2.3F;
   private static final float ORBIT_TAIL = 2.5F;
   private static final int ORBIT_PIECES = 26;
   private static final float COMET_CORE = 0.064F;
   private static final float COMET_REACH = 0.52F;
   private static final float COMET_TAIL = 0.046F;
   private static final float COMET_TAIL_REACH = 0.36F;
   private static final int FIREFLIES = 28;
   private static final float FIREFLY_CORE = 0.027F;
   private static final float FIREFLY_REACH = 0.21F;
   private static final int STRANDS = 3;
   private static final float RISE = 2.6F;
   private static final float TURNS = 1.7F;
   private static final float STRAND_TAIL = 0.46F;
   private static final int SPIRAL_PIECES = 28;
   private static final float SPIRAL_RADIUS = 0.64F;
   private static final float STRAND_RADIUS = 0.04F;
   private static final float STRAND_REACH = 0.32F;
   private static final float STAR_DISTANCE = 0.86F;
   private static final float STAR_SPIN = 0.28F;
   private static final float STAR_CORE = 0.033F;
   private static final float STAR_REACH = 0.3F;
   private static final float LINE_GAP = 0.075F;
   private static final float LINE_RADIUS = 0.0105F;
   private static final float LINE_REACH = 0.13F;
   private static final float[][] STARS = new float[][]{
      {0.0F, 0.8F, 1.0F, 1.25F},
      {19.0F, 0.88F, 0.95F, 0.85F},
      {39.0F, 0.84F, 1.0F, 1.0F},
      {54.0F, 0.71F, 0.97F, 1.1F},
      {140.0F, 0.4F, 1.0F, 1.15F},
      {161.0F, 0.53F, 0.96F, 0.9F},
      {178.0F, 0.36F, 1.02F, 1.0F},
      {200.0F, 0.22F, 0.98F, 0.85F},
      {255.0F, 0.62F, 1.0F, 1.0F},
      {276.0F, 0.55F, 0.95F, 1.3F},
      {297.0F, 0.66F, 1.0F, 0.9F},
      {95.0F, 0.56F, 1.06F, 0.7F},
      {226.0F, 0.86F, 1.0F, 0.65F},
      {322.0F, 0.3F, 1.05F, 0.75F},
      {62.0F, 0.24F, 1.0F, 0.6F}
   };
   private static final int[][] LINES = new int[][]{{0, 1}, {1, 2}, {2, 3}, {4, 5}, {5, 6}, {6, 4}, {6, 7}, {8, 9}, {9, 10}};
   private final float[] v = new float[16];
   private final float[] feet = new float[3];
   private final float[] tx = new float[32];
   private final float[] ty = new float[32];
   private final float[] tz = new float[32];
   private final float[] starX = new float[STARS.length];
   private final float[] starY = new float[STARS.length];
   private final float[] starZ = new float[STARS.length];
   private final float[] starShine = new float[STARS.length];
   private final int[] starColor = new int[STARS.length];

   int draw(AuraGeometry.Space space, AuraGeometry.Look look, AuraGeometry.VertexSink vertexSink) {
      if (look.presence <= 0.002F) {
         return 0;
      } else {
         int hazeCount = look.haze > 0.0F ? this.haze(space, look, vertexSink) : 0;

         return hazeCount + switch (look.style) {
            case ORBIT -> this.orbit(space, look, vertexSink);
            case FIREFLIES -> this.fireflies(space, look, vertexSink);
            case SPIRAL -> this.spiral(space, look, vertexSink);
            case CONSTELLATION -> this.constellation(space, look, vertexSink);
         };
      }
   }

   private int haze(AuraGeometry.Space space, AuraGeometry.Look look, AuraGeometry.VertexSink vertexSink) {
      float hazeAlpha = 0.34F * look.haze * smooth(look.presence) * (1.0F + 0.6F * look.pulse);
      if (hazeAlpha < 0.004F) {
         return 0;
      } else {
         space.feet(0.06F, this.feet);
         float height = space.height();
         float width = space.width() * look.size;
         float footX = this.feet[0];
         float footY = this.feet[1] + height * 0.55F;
         float footZ = this.feet[2];
         float distance = (float)Math.sqrt(footX * footX + footY * footY + footZ * footZ);
         if (distance < 0.6F) {
            return 0;
         } else {
            float spreadFactor = 0.45F * width / distance;

            for (int i = 0; i < 3; i++) {
               float pulseScale = 1.0F + 0.08F * (float)Math.sin(look.phase * 0.8 + i * 2.1);
               float moteSize = (i == 1 ? 1.05F : 0.85F) * width * pulseScale;
               this.mote(
                  footX * (1.0F + spreadFactor),
                  footY * (1.0F + spreadFactor) + height * (0.27F * i - 0.27F),
                  footZ * (1.0F + spreadFactor),
                  0.0F,
                  moteSize,
                  0.0F,
                  0.0F,
                  hazeAlpha * (i == 1 ? 1.0F : 0.8F),
                  0.0F,
                  this.color(look, 0.15F + 0.3F * i),
                  vertexSink
               );
            }

            return 3;
         }
      }
   }

   private int orbit(AuraGeometry.Space space, AuraGeometry.Look look, AuraGeometry.VertexSink vertexSink) {
      float presence = smooth(look.presence);
      float spreadAmount = spread(presence) * (1.0F + 0.18F * look.pulse);
      float tailGlow = (float)Math.pow(presence, 1.2) * (1.0F + 0.45F * look.pulse);
      float unwind = (1.0F - presence) * (1.0F - presence) * 3.2F;
      float height = space.height();
      float width = space.width() * look.size;
      float speed = Math.max(look.speed, 0.05F);
      int count = 0;

      for (int i = 0; i < 3; i++) {
         float tilt = (float)Math.toRadians(17 + 9 * i);
         float drift = i == 1 ? -0.19F : 0.23F;
         float radius = 0.76F * (0.97F + 0.05F * i) * width * spreadAmount;
         float rise = height * (0.5F + 0.065F * (i - 1));
         double ringAngle = 2.3F * look.phase + i * (float) (Math.PI * 2) / 3.0F + unwind;
         double driftAngle = i * (float) (Math.PI * 2) / 3.0F + drift * look.phase;
         float hue = i * 0.16F;
         int pieces = 26;

         for (int j = 0; j <= pieces; j++) {
            float tailPos = 2.5F * j / pieces;
            float tailTime = tailPos / (2.3F * speed);
            space.feet(tailTime * 0.55F, this.feet);
            double ringPhase = ringAngle - tailPos;
            double ringDrift = driftAngle - drift * tailTime * speed;
            this.ring(ringPhase, ringDrift, tilt, radius, j);
            this.tx[j] = this.tx[j] + this.feet[0];
            this.ty[j] = this.ty[j] + (this.feet[1] + rise);
            this.tz[j] = this.tz[j] + this.feet[2];
         }

         for (int k = 0; k < pieces; k++) {
            float orbitPieces = (float)k / pieces;
            float otherPieces = (float)(k + 1) / pieces;
            float glow = tailStrength(orbitPieces) * tailGlow;
            float orbitGlow = tailStrength(otherPieces) * tailGlow;
            if (glow < 0.004F) {
               break;
            }

            float orbitWidth = 0.046F * look.size * (float)Math.pow(1.0F - orbitPieces, 1.25);
            float otherWidth = 0.046F * look.size * (float)Math.pow(1.0F - otherPieces, 1.25);
            float span = 0.36F * look.size * (0.25F + 0.75F * (1.0F - orbitPieces));
            float orbitSpan = 0.36F * look.size * (0.25F + 0.75F * (1.0F - otherPieces));
            int color = this.color(look, hue + 0.55F * orbitPieces);
            int orbitColor = this.color(look, hue + 0.55F * otherPieces);
            this.line(
               this.tx[k],
               this.ty[k],
               this.tz[k],
               this.tx[k + 1],
               this.ty[k + 1],
               this.tz[k + 1],
               orbitWidth,
               otherWidth,
               span,
               orbitSpan,
               glow,
               orbitGlow,
               0.35F * (1.0F - orbitPieces),
               0.35F * (1.0F - otherPieces),
               color,
               orbitColor,
               vertexSink
            );
            count++;
         }

         float coreGlow = Math.min(tailGlow, 1.6F);
         this.mote(
            this.tx[0],
            this.ty[0],
            this.tz[0],
            0.064F * look.size * look.bold,
            0.52F * look.size * look.bold,
            0.5F,
            0.32F,
            coreGlow,
            0.38F + 0.3F * look.pulse,
            this.color(look, hue),
            vertexSink
         );
         count++;
      }

      return count;
   }

   private void ring(double yawA, double yawB, float tilt, float radius, int index) {
      float cosA = (float)Math.cos(yawA);
      float sinA = (float)Math.sin(yawA);
      float cosB = (float)Math.cos(yawB);
      float sinB = (float)Math.sin(yawB);
      float cosTilt = (float)Math.cos(tilt);
      float sinTilt = (float)Math.sin(tilt);
      float cosDelta = cosA * cosB + sinA * sinB;
      float sinDelta = sinB * cosA - cosB * sinA;
      this.tx[index] = (cosA * cosTilt + cosB * cosDelta * (1.0F - cosTilt)) * radius;
      this.ty[index] = sinDelta * sinTilt * radius;
      this.tz[index] = (sinA * cosTilt + sinB * cosDelta * (1.0F - cosTilt)) * radius;
   }

   private static float tailStrength(float pieces) {
      return (float)Math.pow(1.0F - pieces, 1.6F);
   }

   private int fireflies(AuraGeometry.Space space, AuraGeometry.Look look, AuraGeometry.VertexSink vertexSink) {
      float presence = smooth(look.presence);
      float spreadAmount = spread(presence) * (1.0F + 0.14F * look.pulse);
      float glowAmount = (float)Math.pow(presence, 1.2) * (1.0F + 0.5F * look.pulse);
      float height = space.height();
      float width = space.width() * look.size;
      int count = 0;

      for (int i = 0; i < 28; i++) {
         float lifeSpan = 3.4F + 2.4F * hash(i, 1);
         double life = look.phase / lifeSpan + hash(i, 2);
         int cycle = (int)Math.floor(life);
         float lifeFrac = (float)(life - cycle);
         int seed = i * 7919 + cycle * 104729;
         float baseAngle = (float) (Math.PI * 2) * hash(seed, 3);
         float orbitRadius = (0.44F + 0.5F * hash(seed, 4)) * width * spreadAmount;
         float baseY = height * (0.02F + 0.9F * hash(seed, 5));
         float sway = (hash(seed, 6) < 0.5F ? -1 : 1) * (0.2F + 0.24F * hash(seed, 7));
         float riseSpeed = 0.05F + 0.1F * hash(seed, 8);
         float age = lifeFrac * lifeSpan;
         float angle = baseAngle + sway * age + (1.0F - presence) * (1.0F - presence) * 2.4F;
         float radius = orbitRadius * (1.0F + 0.08F * (float)Math.sin(age * 0.9F + baseAngle));
         float offsetX = radius * (float)Math.cos(angle) + 0.035F * (float)Math.sin(age * 1.9F + hash(seed, 9) * (float) (Math.PI * 2));
         float offsetZ = radius * (float)Math.sin(angle) + 0.035F * (float)Math.cos(age * 1.6F + hash(seed, 10) * (float) (Math.PI * 2));
         float offsetY = baseY + riseSpeed * age + 0.03F * (float)Math.sin(age * 2.3F + hash(seed, 11) * (float) (Math.PI * 2));
         space.feet(0.04F + 0.26F * hash(i, 12), this.feet);
         float fade = smoothstep(0.0F, 0.2F, lifeFrac) * (1.0F - smoothstep(0.58F, 1.0F, lifeFrac));
         double phase = look.phase;
         float flickerBase = 0.66F + 0.34F * (0.5F + 0.5F * (float)Math.sin(phase * (1.7 + 2.6 * hash(i, 13)) + hash(i, 14) * (float) (Math.PI * 2)));
         float sparkle = (float)Math.pow(Math.max(0.0, Math.sin(phase * (0.42 + 0.3 * hash(i, 15)) + hash(i, 16) * (float) (Math.PI * 2))), 28.0);
         float intensity = fade * glowAmount * (flickerBase + 0.55F * sparkle);
         if (!(intensity < 0.004F)) {
            float size = (0.75F + 0.6F * hash(i, 17)) * look.size * look.bold;
            float shade = hash(i, 18);
            int colour = this.color(look, shade < 0.78F ? shade * 0.7F : 0.82F + 0.18F * hash(i, 19));
            this.mote(
               this.feet[0] + offsetX,
               this.feet[1] + offsetY,
               this.feet[2] + offsetZ,
               0.027F * size,
               0.21F * size * (1.0F + 0.35F * sparkle),
               0.7F * sparkle,
               0.2F,
               intensity,
               0.16F + 0.5F * sparkle,
               colour,
               vertexSink
            );
            count++;
         }
      }

      return count;
   }

   private int spiral(AuraGeometry.Space space, AuraGeometry.Look look, AuraGeometry.VertexSink vertexSink) {
      float presence = smooth(look.presence);
      float spreadAmount = spread(presence) * (1.0F + 0.16F * look.pulse);
      float glowAmount = (float)Math.pow(presence, 1.2) * (1.0F + 0.45F * look.pulse);
      float height = space.height();
      float width = space.width() * look.size;
      float speed = Math.max(look.speed, 0.05F);
      float unwind = (1.0F - presence) * (1.0F - presence) * 2.6F;
      int count = 0;

      for (int i = 0; i < 3; i++) {
         double strand = look.phase / 2.6F + i / 3.0;
         int turn = (int)Math.floor(strand);
         float strandFrac = (float)(strand - turn);
         float baseAngle = turn * 2.3999631F + i * (float) (Math.PI * 2) / 3.0F + unwind;
         float reach = Math.min(0.46F, strandFrac);
         int segments = Math.max(2, Math.round(28.0F * reach / 0.46F));

         for (int j = 0; j <= segments; j++) {
            float along = strandFrac - reach * j / segments;
            space.feet((strandFrac - along) * 2.6F / speed * 0.55F, this.feet);
            float angle = baseAngle + 10.681416F * along;
            float radius = 0.64F * (1.0F - 0.32F * along) * width * spreadAmount;
            this.tx[j] = this.feet[0] + radius * (float)Math.cos(angle);
            this.ty[j] = this.feet[1] + height * (-0.04F + 1.16F * along);
            this.tz[j] = this.feet[2] + radius * (float)Math.sin(angle);
         }

         float strandGlow = smoothstep(0.0F, 0.12F, strandFrac) * (1.0F - smoothstep(0.7F, 1.0F, strandFrac)) * glowAmount;
         if (!(strandGlow < 0.004F)) {
            for (int k = 0; k < segments; k++) {
               float pieces = reach * k / segments / 0.46F;
               float spiralReach = reach * (k + 1) / segments / 0.46F;
               float deltaStrandFrac = strandFrac - reach * k / segments;
               float spiralDeltaStrandFrac = strandFrac - reach * (k + 1) / segments;
               float glow = tailStrength(pieces) * strandGlow;
               float spiralGlow = tailStrength(spiralReach) * strandGlow;
               float spiralWidth = 0.04F * look.size * (float)Math.pow(1.0F - pieces, 1.2F) * (1.0F - 0.3F * deltaStrandFrac);
               float otherWidth = 0.04F * look.size * (float)Math.pow(1.0F - spiralReach, 1.2F) * (1.0F - 0.3F * spiralDeltaStrandFrac);
               float span = 0.32F * look.size * (0.3F + 0.7F * (1.0F - pieces));
               float spiralSpan = 0.32F * look.size * (0.3F + 0.7F * (1.0F - spiralReach));
               int color = this.color(look, 0.08F + 0.75F * deltaStrandFrac + 0.12F * i);
               int spiralColor = this.color(look, 0.08F + 0.75F * spiralDeltaStrandFrac + 0.12F * i);
               this.line(
                  this.tx[k],
                  this.ty[k],
                  this.tz[k],
                  this.tx[k + 1],
                  this.ty[k + 1],
                  this.tz[k + 1],
                  spiralWidth,
                  otherWidth,
                  span,
                  spiralSpan,
                  glow,
                  spiralGlow,
                  0.32F * (1.0F - pieces),
                  0.32F * (1.0F - spiralReach),
                  color,
                  spiralColor,
                  vertexSink
               );
               count++;
            }

            this.mote(
               this.tx[0],
               this.ty[0],
               this.tz[0],
               0.058F * look.size * look.bold * (1.0F - 0.25F * strandFrac),
               0.46F * look.size * look.bold,
               0.32F,
               0.32F,
               strandGlow,
               0.38F + 0.3F * look.pulse,
               this.color(look, 0.08F + 0.75F * strandFrac + 0.12F * i),
               vertexSink
            );
            count++;
         }
      }

      return count;
   }

   private int constellation(AuraGeometry.Space space, AuraGeometry.Look look, AuraGeometry.VertexSink vertexSink) {
      float presence = smooth(look.presence);
      float spreadAmount = spread(presence) * (1.0F + 0.12F * look.pulse);
      float glowAmount = (float)Math.pow(presence, 1.2) * (1.0F + 0.5F * look.pulse);
      float height = space.height();
      float width = space.width() * look.size;
      double spin = 0.28F * look.phase + (1.0F - presence) * (1.0F - presence) * 2.2F;
      int count = 0;

      for (int i = 0; i < STARS.length; i++) {
         float[] star = STARS[i];
         float starScale = star[1];
         space.feet(0.05F + 0.12F * starScale, this.feet);
         double angle = Math.toRadians(star[0]) + spin;
         float radius = 0.86F * star[2] * width * spreadAmount;
         float bob = 0.035F * (float)Math.sin(look.phase * 0.9 + i * 1.7);
         this.starX[i] = this.feet[0] + radius * (float)Math.cos(angle);
         this.starY[i] = this.feet[1] + height * starScale + bob;
         this.starZ[i] = this.feet[2] + radius * (float)Math.sin(angle);
         float twinkle = 0.72F + 0.28F * (float)Math.sin(look.phase * (1.2 + 1.6 * hash(i, 31)) + i * 2.1);
         float appear = smoothstep(0.08F * (i % 5), 0.6F + 0.08F * (i % 5), presence);
         this.starShine[i] = appear * glowAmount;
         this.starColor[i] = this.color(look, 0.05F + 0.35F * hash(i, 32) + (star[3] > 1.2F ? 0.5F : 0.0F));
         float shine = this.starShine[i] * twinkle;
         if (!(shine < 0.004F)) {
            float size = star[3] * look.size * look.bold;
            this.mote(
               this.starX[i],
               this.starY[i],
               this.starZ[i],
               0.033F * size,
               0.3F * size,
               star[3] >= 0.85F ? 0.95F : 0.6F,
               (hash(i, 33) - 0.5F) * 0.5F,
               shine,
               0.5F + 0.25F * look.pulse,
               this.starColor[i],
               vertexSink
            );
            count++;
         }
      }

      for (int j = 0; j < LINES.length; j++) {
         int from = LINES[j][0];
         int to = LINES[j][1];
         float dx = this.starX[to] - this.starX[from];
         float dy = this.starY[to] - this.starY[from];
         float dz = this.starZ[to] - this.starZ[from];
         float length = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
         float gap = 0.075F * look.size;
         if (!(length < gap * 2.0F + 0.02F)) {
            float link = smoothstep(0.35F + 0.05F * j, 0.95F, presence);
            float inset = gap / length;
            float end = inset + (1.0F - 2.0F * inset) * link;
            float lineGlow = 0.75F * Math.min(this.starShine[from], this.starShine[to]) * (0.85F + 0.15F * (float)Math.sin(look.phase * 0.7 + j));
            if (!(link <= 0.0F) && !(lineGlow < 0.004F)) {
               this.line(
                  this.starX[from] + dx * inset,
                  this.starY[from] + dy * inset,
                  this.starZ[from] + dz * inset,
                  this.starX[from] + dx * end,
                  this.starY[from] + dy * end,
                  this.starZ[from] + dz * end,
                  0.0105F * look.size * look.bold,
                  0.0105F * look.size * look.bold,
                  0.13F * look.size,
                  0.13F * look.size,
                  lineGlow,
                  lineGlow,
                  0.22F,
                  0.22F,
                  this.starColor[from],
                  this.starColor[to],
                  vertexSink
               );
               count++;
            }
         }
      }

      return count;
   }

   private static float spread(float presence) {
      float inverse = 1.0F - presence;
      return 1.0F + 1.5F * inverse * inverse;
   }

   private int color(AuraGeometry.Look look, float offset) {
      offset %= 2.0F;
      if (offset < 0.0F) {
         offset += 2.0F;
      }

      if (offset > 1.0F) {
         offset = 2.0F - offset;
      }

      int[] palette = look.palette;
      int firstBlend = mix(palette[0], palette[1], smoothstep(0.0F, 0.55F, offset));
      return mix(firstBlend, palette[2], smoothstep(0.5F, 1.0F, offset));
   }

   private void line(
      float dx,
      float dy,
      float dz,
      float lineDx,
      float lineDy,
      float lineDz,
      float width,
      float lineWidth,
      float reach,
      float lineReach,
      float glow,
      float lineGlow,
      float fade,
      float lineFade,
      int color,
      int lineColor,
      AuraGeometry.VertexSink sink
   ) {
      float[] vertices = this.v;
      vertices[0] = dx;
      vertices[1] = dy;
      vertices[2] = dz;
      vertices[3] = 0.0F;
      vertices[4] = lineDx;
      vertices[5] = lineDy;
      vertices[6] = lineDz;
      vertices[7] = 0.0F;
      vertices[8] = width;
      vertices[9] = lineWidth;
      vertices[10] = Math.max(reach, width);
      vertices[11] = Math.max(lineReach, lineWidth);
      vertices[12] = glow;
      vertices[13] = lineGlow;
      vertices[14] = fade;
      vertices[15] = lineFade;

      for (int repeat = 0; repeat < 4; repeat++) {
         sink.vertex(vertices, color, lineColor);
      }
   }

   private void mote(
      float x, float y, float z, float sizeX, float sizeY, float angle, float tilt, float glow, float fade, int color, AuraGeometry.VertexSink sink
   ) {
      float[] vertices = this.v;
      vertices[0] = x;
      vertices[1] = y;
      vertices[2] = z;
      vertices[3] = 1.0F;
      vertices[4] = sizeX;
      vertices[5] = Math.max(sizeY, sizeX);
      vertices[6] = angle;
      vertices[7] = tilt;
      vertices[8] = 0.0F;
      vertices[9] = 0.0F;
      vertices[10] = 0.0F;
      vertices[11] = 0.0F;
      vertices[12] = glow;
      vertices[13] = fade;
      vertices[14] = 0.0F;
      vertices[15] = 0.0F;

      for (int repeat = 0; repeat < 4; repeat++) {
         sink.vertex(vertices, color, color);
      }
   }

   private static int mix(int from, int to, float smoothstep) {
      int red = Math.round((from >> 16 & 0xFF) + ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)) * smoothstep);
      int green = Math.round((from >> 8 & 0xFF) + ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)) * smoothstep);
      int blue = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * smoothstep);
      return red << 16 | green << 8 | blue;
   }

   static float smooth(float presence) {
      presence = Math.clamp(presence, 0.0F, 1.0F);
      return presence * presence * (3.0F - 2.0F * presence);
   }

   private static float smoothstep(float lowerEdge, float upperEdge, float input) {
      return smooth((input - lowerEdge) / (upperEdge - lowerEdge));
   }

   private static float hash(int seed, int salt) {
      int h = seed * -1640531535 + salt * -2048144777 + 374761393;
      h ^= h >>> 15;
      h *= 739982445;
      h ^= h >>> 12;
      h *= 695872825;
      h ^= h >>> 15;
      return (h >>> 8) / 1.6777216E7F;
   }

   static final class Look {
      AuraStyle style = AuraStyle.ORBIT;
      float size = 1.0F;
      float speed = 1.0F;
      double phase;
      float presence = 1.0F;
      float pulse;
      final int[] palette = new int[3];
      float bold = 1.0F;
      float haze = 1.0F;
   }

   interface Space {
      void feet(float time, float[] out);

      float height();

      float width();
   }

   interface VertexSink {
      void vertex(float[] vertices, int colorA, int colorB);
   }
}
