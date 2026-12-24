package dev.koth.visuals.module.impl.cosmetics.halo;

final class HaloShape {
   static final float RADIUS = 5.2F;
   private static final float REACH = 2.6F;
   private static final float TAU = (float) (Math.PI * 2);
   private static final int CREAM = -2068;
   private static final int NIGHT = -15922666;
   private static final int EMBER = -19833;
   private StrokeMesh mesh;
   private HaloShape.Frame f;
   private HaloShape.Look look;
   private int core;
   private int glow;
   private int second;
   private int ember;
   private int night;
   private float glowLight;
   private float reach;
   private float flash;
   private float placeX;
   private float placeY;
   private float placeZ;
   private float pending;
   private float pWidth;
   private float pReach;
   private float pCore;
   private float pGlow;
   private float pOpacity;
   private float pWhite;
   private int pCoreColour;
   private int pGlowColour;

   void build(StrokeMesh mesh, HaloDesign haloDesign, HaloShape.Frame frame, HaloShape.Look nextLook) {
      this.mesh = mesh;
      this.f = frame;
      this.look = nextLook;
      mesh.clear();
      if (!(nextLook.reveal <= 0.002F)) {
         int colour = nextLook.colour | 0xFF000000;
         this.core = HaloShape.Colour.lerp(colour, -2068, 0.52F);
         this.glow = HaloShape.Colour.lerp(HaloShape.Colour.saturate(colour, 0.12F), -2068, 0.12F);
         this.second = HaloShape.Colour.lerp(HaloShape.Colour.hue(colour, 0.075F), -2068, 0.45F);
         this.ember = HaloShape.Colour.lerp(colour, -19833, 0.55F);
         this.night = HaloShape.Colour.lerp(-15922666, colour, 0.13F);
         this.flash = nextLook.flash * nextLook.flash;
         this.glowLight = (0.32F + 0.68F * nextLook.glow) * (1.0F + 0.45F * this.flash);
         this.reach = 2.6F * (0.42F + 0.7F * nextLook.glow) * (1.0F + 0.25F * this.flash);
         float radius = 5.2F * nextLook.size;
         switch (haloDesign) {
            case SERAPH:
               this.seraph(radius);
               break;
            case SIGIL:
               this.sigil(radius);
               break;
            case CROWN:
               this.crown(radius);
               break;
            case STARDUST:
               this.stardust(radius);
               break;
            case ECLIPSE:
               this.eclipse(radius);
               break;
            case FALLEN:
               this.fallen(radius);
         }
      }
   }

   private void seraph(float radius) {
      float time = this.look.time;
      float pulse = 0.93F + 0.07F * (float)Math.sin(time * 1.25F);
      float width = 0.3F * this.look.size;
      this.ring(
         radius,
         0.0F,
         72,
         (angle, weight) -> {
            float intensity = glint(angle, time * 1.05F) + 0.55F * glint(angle, -time * 0.66F + 2.2F) + this.sweep(angle) + weight;
            float shimmer = 0.5F + 0.5F * (float)Math.sin(angle + time * 0.35F);
            int tint = HaloShape.Colour.lerp(this.core, this.second, 0.28F * shimmer);
            this.put(
               width * (1.0F + 0.12F * intensity),
               this.reach * (1.0F + 0.3F * intensity),
               0.95F + 0.45F * intensity,
               this.glowLight * 0.62F * pulse * (0.9F + 0.6F * intensity),
               1.0F,
               0.55F + 0.35F * Math.min(intensity, 1.0F),
               tint,
               HaloShape.Colour.lerp(this.glow, this.second, 0.3F * shimmer)
            );
         }
      );
   }

   private void sigil(float radius) {
      float time = this.look.time;
      float size = this.look.size;
      this.ring(
         radius * 0.74F,
         0.0F,
         64,
         (angle, weight) -> {
            float intensity = glint(angle, -time * 1.4F) + this.sweep(angle) + weight;
            this.put(
               0.17F * size * (1.0F + 0.2F * intensity),
               this.reach * 0.75F * (1.0F + 0.4F * intensity),
               0.82F + 0.5F * intensity,
               this.glowLight * 0.42F * (0.75F + 0.8F * intensity),
               1.0F,
               0.45F + 0.4F * Math.min(intensity, 1.0F),
               this.core,
               this.glow
            );
         }
      );
      float spin = time * 0.32F;

      for (int i = 0; i < 4; i++) {
         float angle = i * (float) (Math.PI * 2) / 4.0F + spin;
         float pulse = 0.5F + 0.5F * (float)Math.sin(time * 1.7F - i * (float) (Math.PI * 2) / 4.0F);
         float halfSpan = 0.56F;
         int index = i;
         this.arc(
            radius,
            0.0F,
            angle - halfSpan,
            angle + halfSpan,
            14,
            (arcAngle, frac) -> {
               float edgeFade = Math.min(frac, 1.0F - frac);
               float taper = 0.45F + 0.55F * smooth(0.0F, 0.2F, edgeFade);
               float intensity = this.sweep(arcAngle) + 0.6F * glint(arcAngle, angle + (pulse - 0.5F) * 0.6F) * pulse;
               this.put(
                  0.27F * size * taper * (1.0F + 0.15F * intensity),
                  this.reach * (1.0F + 0.35F * intensity),
                  (0.88F + 0.32F * pulse + 0.4F * intensity) * (0.75F + 0.25F * taper),
                  this.glowLight * 0.6F * (0.8F + 0.45F * pulse + 0.6F * intensity),
                  1.0F,
                  0.5F + 0.3F * pulse,
                  HaloShape.Colour.lerp(this.core, this.second, 0.18F * (index % 2)),
                  this.glow
               );
            }
         );
         float dotAngle = angle + (float) (Math.PI / 4);
         float sparkle = (float)Math.pow(0.5 + 0.5 * Math.sin(time * 2.2F - i * (float) (Math.PI * 2) / 4.0F - (float) (Math.PI / 4)), 4.0);
         float visibility = this.shown(dotAngle + this.f.spin);
         if (visibility > 0.01F) {
            this.dot(
               radius,
               0.0F,
               dotAngle,
               0.3F * size * (0.8F + 0.4F * sparkle),
               this.reach * 0.8F * (1.0F + sparkle),
               (1.0F + 0.8F * sparkle) * visibility,
               this.glowLight * 0.7F * (0.6F + sparkle) * visibility,
               0.75F + 0.25F * sparkle,
               this.core,
               this.glow,
               0.35F + 0.55F * sparkle
            );
         }
      }
   }

   private void crown(float radius) {
      float time = this.look.time;
      float size = this.look.size;
      this.ring(
         radius,
         0.0F,
         72,
         (angle, weight) -> {
            float ripple = wave(angle, time);
            float intensity = 0.6F * ripple + this.sweep(angle) + weight;
            this.put(
               0.28F * size * (1.0F + 0.12F * intensity),
               this.reach * (1.0F + 0.4F * intensity),
               0.92F + 0.5F * intensity,
               this.glowLight * 0.55F * (0.85F + 0.8F * intensity),
               1.0F,
               0.5F + 0.35F * Math.min(intensity, 1.0F),
               this.core,
               this.glow
            );
         }
      );
      int spikeCount = 10;

      for (int i = 0; i < spikeCount; i++) {
         float angle = i * (float) (Math.PI * 2) / spikeCount;
         float visibility = this.shown(angle + this.f.spin);
         if (!(visibility <= 0.01F)) {
            boolean major = i % 2 == 0;
            float spikeLength = (major ? 2.6F : 1.55F) * size * smooth(0.0F, 1.0F, visibility);
            float ripple = wave(angle, time);
            float intensity = (0.85F + 0.6F * ripple + this.sweep(angle)) * visibility;
            if (!this.mesh.begin(0, false, 0.0F)) {
               return;
            }

            for (int j = 0; j <= 4; j++) {
               float frac = j / 4.0F;
               float tipRadius = radius + 0.25F * size * frac * frac;
               float tipIntensity = intensity * (1.0F - 0.35F * frac) + 0.5F * ripple * (float)Math.exp(-(frac - 0.85F) * (frac - 0.85F) / 0.04F) * visibility;
               this.at(tipRadius, spikeLength * frac, angle + this.f.spin);
               this.emit(
                  0.3F * size * (1.0F - 0.9F * (float)Math.pow(frac, 0.9F)),
                  this.reach * 0.75F * (0.7F + 0.5F * ripple),
                  tipIntensity,
                  this.glowLight * 0.7F * tipIntensity,
                  1.0F,
                  0.55F + 0.35F * ripple,
                  HaloShape.Colour.lerp(this.core, this.second, 0.25F * frac),
                  this.glow
               );
            }

            this.mesh.end();
            if (major) {
               this.dot(
                  radius + 0.25F * size,
                  spikeLength + 0.15F * size,
                  angle,
                  0.15F * size * (0.7F + 0.6F * ripple),
                  this.reach * 0.45F,
                  (0.6F + 0.8F * ripple) * visibility,
                  this.glowLight * 0.45F * (0.4F + ripple) * visibility,
                  0.6F,
                  this.core,
                  this.glow,
                  0.15F + 0.6F * ripple
               );
            }
         }
      }
   }

   private void stardust(float radius) {
      float time = this.look.time;
      float size = this.look.size;
      this.ring(
         radius,
         0.0F,
         64,
         (angle, weight) -> {
            float intensity = 0.5F * glint(angle, time * 0.5F) + this.sweep(angle) + weight;
            this.put(
               0.12F * size * (1.0F + 0.3F * intensity),
               this.reach * 0.8F * (1.0F + 0.4F * intensity),
               0.55F + 0.45F * intensity,
               this.glowLight * 0.34F * (0.8F + 0.8F * intensity),
               0.8F,
               0.4F + 0.3F * Math.min(intensity, 1.0F),
               this.core,
               this.glow
            );
         }
      );

      for (int i = 0; i < 26; i++) {
         float angle = hash(i, 1) * (float) (Math.PI * 2) + time * (0.16F + 0.3F * hash(i, 2)) + this.f.spin;
         float visibility = this.shown(angle);
         if (!(visibility <= 0.01F)) {
            float x = radius * (0.88F + 0.24F * hash(i, 3));
            float y = (hash(i, 4) - 0.5F) * 1.5F * size;
            float twinkle = (float)Math.pow(0.5 + 0.5 * Math.sin(time * (1.1F + 2.4F * hash(i, 5)) + hash(i, 6) * (float) (Math.PI * 2)), 3.0);
            boolean bright = i % 6 == 0;
            float width = (0.15F + 0.22F * hash(i, 7)) * size * (bright ? 1.35F : 1.0F);
            float brightness = (0.55F + 0.85F * twinkle + (bright ? 0.35F : 0.0F) + this.sweep(angle)) * visibility;
            int tint = HaloShape.Colour.lerp(this.core, hash(i, 8) > 0.5F ? this.second : -2068, 0.35F);
            this.dot(
               x,
               y,
               angle - this.f.spin,
               width * (0.75F + 0.45F * twinkle),
               this.reach * 0.55F * (0.7F + 0.6F * twinkle),
               brightness,
               this.glowLight * 0.45F * brightness,
               0.8F,
               tint,
               this.glow,
               bright ? 0.25F + 0.75F * twinkle : 0.3F * twinkle
            );
         }
      }
   }

   private void eclipse(float radius) {
      float time = this.look.time;
      float size = this.look.size;
      float offset = 0.12F * size;
      this.ring(
         radius - 0.44F * size,
         offset,
         64,
         (angle, weight) -> {
            float intensity = 0.6F * (glint(angle, time * 0.4F + 1.2F) + glint(angle, time * 0.4F + 1.2F + (float) Math.PI)) + this.sweep(angle) + weight;
            this.put(
               0.07F * size,
               this.reach * 0.6F * (1.0F + 0.4F * intensity),
               0.6F + 0.6F * intensity,
               this.glowLight * 0.3F * (0.7F + intensity),
               0.9F,
               0.5F,
               this.core,
               this.glow
            );
         }
      );
      this.ring(
         radius,
         0.0F,
         64,
         (angle, weight) -> {
            float intensity = this.sweep(angle) + weight;
            this.put(
               0.5F * size,
               this.reach * 0.5F,
               1.0F,
               this.glowLight * 0.12F * intensity,
               1.0F,
               0.0F,
               HaloShape.Colour.lerp(this.night, this.core, 0.12F * intensity),
               this.glow
            );
         }
      );
      this.ring(
         radius + 0.44F * size,
         offset,
         72,
         (angle, weight) -> {
            float intensity = glint(angle, time * 0.4F + 1.2F) + glint(angle, time * 0.4F + 1.2F + (float) Math.PI) + this.sweep(angle) + weight;
            this.put(
               0.11F * size * (1.0F + 0.25F * intensity),
               this.reach * 1.25F * (1.0F + 0.6F * intensity),
               0.9F + 0.8F * intensity,
               this.glowLight * 0.8F * (0.75F + 1.1F * intensity),
               1.0F,
               0.6F + 0.3F * Math.min(intensity, 1.0F),
               HaloShape.Colour.lerp(this.core, -2068, 0.2F),
               this.glow
            );
         }
      );
   }

   private void fallen(float radius) {
      float time = this.look.time;
      float size = this.look.size;

      for (int i = 0; i < 3; i++) {
         float pulse = 0.5F + 0.5F * (float)Math.sin(time * 0.75F + i * 2.09F);
         float arcRadius = 0.4F * size * pulse;
         float height = (0.18F * (float)Math.sin(time * 0.6F + i * 1.7F) - 0.12F) * size;
         float liftAmount = 0.08F * (float)Math.sin(time * 0.5F + i * 2.6F);
         float startAngle = i * (float) (Math.PI * 2) / 3.0F + 0.1F;
         float endAngle = (i + 1) * (float) (Math.PI * 2) / 3.0F - 0.1F;
         float midAngle = (startAngle + endAngle) / 2.0F;
         this.arc(
            radius + arcRadius,
            height,
            startAngle,
            endAngle,
            22,
            (angle, frac) -> {
               float edgeFade = Math.min(frac, 1.0F - frac);
               float core = 1.0F - smooth(0.0F, 0.12F, edgeFade);
               float intensity = this.sweep(angle) + 0.35F * glint(angle, midAngle + 0.6F * (float)Math.sin(time * 0.4F));
               int tint = HaloShape.Colour.lerp(this.core, HaloShape.Colour.lerp(this.ember, -2068, 0.3F), core);
               this.put(
                  0.3F * size * (0.75F + 0.25F * smooth(0.0F, 0.06F, edgeFade)),
                  this.reach * (1.0F + 0.35F * core + 0.3F * intensity),
                  0.88F + 0.42F * core + 0.4F * intensity,
                  this.glowLight * 0.55F * (0.8F + 0.7F * core + 0.6F * intensity),
                  1.0F,
                  0.35F + 0.3F * core,
                  tint,
                  HaloShape.Colour.lerp(this.glow, this.ember, 0.6F * core)
               );
            },
            (angle, frac) -> liftAmount * (frac - 0.5F) * 2.0F * size
         );
      }

      for (int j = 0; j < 3; j++) {
         float angle = j * (float) (Math.PI * 2) / 3.0F;
         float visibility = this.shown(angle + this.f.spin);

         for (int k = 0; k < 2; k++) {
            float progress = fract(time / 1.8F + k * 0.5F + j * 0.23F);
            float brightness = smooth(0.0F, 0.12F, progress) * (float)Math.pow(1.0F - progress, 1.5) * visibility;
            if (!(brightness <= 0.01F)) {
               float sway = (float)Math.sin(progress * 5.0F + j + k * 2) * 0.35F * size;
               this.dot(
                  radius + 0.3F * size * progress,
                  (0.2F + 1.5F * progress) * size,
                  angle + sway / radius,
                  0.13F * size * (1.0F - 0.6F * progress),
                  this.reach * 0.35F,
                  0.95F * brightness,
                  this.glowLight * 0.4F * brightness,
                  0.7F,
                  HaloShape.Colour.lerp(this.ember, -2068, 0.35F),
                  this.ember,
                  0.15F * brightness
               );
            }
         }
      }
   }

   private void ring(float radius, float height, int segments, HaloShape.RingPoint ringPoint) {
      float reveal = drawn(this.look.reveal);
      if (reveal >= 0.999F) {
         if (this.mesh.begin(0, true, 0.0F)) {
            for (int i = 0; i < segments; i++) {
               float angle = i * (float) (Math.PI * 2) / segments;
               this.at(radius, height, angle);
               ringPoint.at(angle - this.f.spin, 0.0F);
               this.flush();
            }

            this.mesh.end();
         }
      } else {
         float arcSpan = (float) Math.PI * reveal;
         int steps = Math.max(2, Math.round(segments * reveal) + 1);
         if (this.mesh.begin(0, false, 0.0F)) {
            for (int j = 0; j <= steps; j++) {
               float frac = (float)j / steps;
               float angle = (float) Math.PI - arcSpan + 2.0F * arcSpan * frac;
               float edgeDist = Math.min(frac, 1.0F - frac) * 2.0F * arcSpan;
               float weight = 1.4F * (float)Math.exp(-edgeDist * edgeDist / 0.05F);
               this.at(radius, height, angle);
               ringPoint.at(angle - this.f.spin, weight);
               this.flush();
            }

            this.mesh.end();
         }
      }
   }

   private void arc(float radius, float height, float startAngle, float endAngle, int segments, HaloShape.ArcPoint arcPoint) {
      this.arc(radius, height, startAngle, endAngle, segments, arcPoint, null);
   }

   private void arc(float radius, float height, float startAngle, float endAngle, int segments, HaloShape.ArcPoint arcPoint, HaloShape.Lift lift) {
      float spin = this.f.spin;
      if (this.mesh.begin(0, false, 0.0F)) {
         boolean drawing = false;

         for (int i = 0; i <= segments; i++) {
            float frac = (float)i / segments;
            float angle = startAngle + (endAngle - startAngle) * frac;
            float visibility = this.shown(angle + spin);
            if (visibility <= 0.02F) {
               if (drawing) {
                  this.mesh.end();
                  if (!this.mesh.begin(0, false, 0.0F)) {
                     return;
                  }

                  drawing = false;
               }
            } else {
               float elevation = height + (lift == null ? 0.0F : lift.at(angle, frac));
               this.at(radius, elevation, angle + spin);
               arcPoint.at(angle, frac);
               this.scaleLight(visibility);
               this.flush();
               drawing = true;
            }
         }

         this.mesh.end();
      }
   }

   private void dot(float x, float y, float angle, float width, float reach, float light, float glow, float white, int coreColour, int glowColour, float alpha) {
      if (this.mesh.begin(1, false, Math.clamp(alpha, 0.0F, 1.0F))) {
         this.at(x, y, angle + this.f.spin);
         this.emit(width, reach, light, glow, white, 0.75F, coreColour, glowColour);
         this.mesh.end();
      }
   }

   private void at(float radius, float height, float angle) {
      float cosAngle = (float)Math.cos(angle);
      float sinAngle = (float)Math.sin(angle);
      float localX = radius * cosAngle;
      float localZ = radius * sinAngle;
      HaloShape.Frame frame = this.f;
      float scale = frame.px;
      this.placeX = frame.cx + (localX * frame.ax + height * frame.ux + localZ * frame.bx) * scale;
      this.placeY = frame.cy + (localX * frame.ay + height * frame.uy + localZ * frame.by) * scale;
      this.placeZ = frame.cz + (localX * frame.az + height * frame.uz + localZ * frame.bz) * scale;
   }

   private void put(float width, float reach, float core, float glow, float opacity, float white, int coreColour, int glowColour) {
      this.pWidth = width;
      this.pReach = reach;
      this.pCore = core;
      this.pGlow = glow;
      this.pOpacity = opacity;
      this.pWhite = white;
      this.pCoreColour = coreColour;
      this.pGlowColour = glowColour;
      this.pending = 1.0F;
   }

   private void scaleLight(float factor) {
      this.pCore *= factor;
      this.pGlow *= factor;
      this.pWidth *= 0.4F + 0.6F * factor;
   }

   private void flush() {
      if (!(this.pending <= 0.0F)) {
         this.pending = 0.0F;
         this.emit(this.pWidth, this.pReach, this.pCore, this.pGlow, this.pOpacity, this.pWhite, this.pCoreColour, this.pGlowColour);
      }
   }

   private void emit(float width, float reach, float core, float glow, float opacity, float white, int coreColour, int glowColour) {
      float scale = this.f.px;
      float flashAmount = this.flash;
      this.mesh
         .point(
            this.placeX,
            this.placeY,
            this.placeZ,
            width * scale,
            reach * scale,
            core * (1.0F + 0.2F * flashAmount),
            glow,
            opacity,
            Math.min(1.0F, white + 0.25F * flashAmount),
            coreColour,
            glowColour
         );
   }

   private float shown(float angle) {
      float reveal = drawn(this.look.reveal);
      if (reveal >= 0.999F) {
         return 1.0F;
      } else {
         float amount = Math.abs(wrap(angle - (float) Math.PI));
         float edge = (float) Math.PI * reveal;
         return 1.0F - smooth(edge - 0.05F, edge + 0.2F, amount);
      }
   }

   private float sweep(float angle) {
      float flourish = this.look.flourish;
      if (flourish <= 0.001F) {
         return 0.0F;
      } else {
         float center = (1.0F - flourish) * (float) Math.PI * 1.15F;
         float amount = Math.abs(wrap(angle + this.f.spin - (float) Math.PI));
         float offset = amount - center;
         return 1.6F * flourish * (float)Math.exp(-offset * offset / 0.06F);
      }
   }

   private static float glint(float angle, float glintAngle) {
      float amount = wrap(angle - glintAngle);
      return (float)Math.exp(-amount * amount / 0.09F);
   }

   private static float wave(float angle, float shift) {
      return (float)Math.pow(0.5 + 0.5 * Math.cos(angle - shift * 1.6F), 5.0);
   }

   private static float drawn(float progress) {
      float clamped = Math.clamp(progress, 0.0F, 1.0F);
      return 1.0F - (1.0F - clamped) * (1.0F - clamped) * (1.0F - clamped);
   }

   static float wrap(float angle) {
      angle = (angle + (float) Math.PI) % (float) (Math.PI * 2);
      if (angle < 0.0F) {
         angle += (float) (Math.PI * 2);
      }

      return angle - (float) Math.PI;
   }

   static float smooth(float lowerEdge, float upperEdge, float input) {
      float ratio = Math.clamp((input - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return ratio * ratio * (3.0F - 2.0F * ratio);
   }

   private static float fract(float fract) {
      return fract - (float)Math.floor(fract);
   }

   private static float hash(int x, int y) {
      int h = x * 668265261 + y * 374761393;
      h ^= h >>> 15;
      h *= 739982445;
      h ^= h >>> 12;
      h *= 695872825;
      h ^= h >>> 15;
      return (h & 65535) / 65535.0F;
   }

   private interface ArcPoint {
      void at(float angle, float frac);
   }

   static final class Colour {
      private Colour() {
      }

      static int lerp(int from, int to, float progress) {
         progress = Math.clamp(progress, 0.0F, 1.0F);
         int a = Math.round((from >>> 24 & 0xFF) + ((to >>> 24 & 0xFF) - (from >>> 24 & 0xFF)) * progress);
         int r = Math.round((from >>> 16 & 0xFF) + ((to >>> 16 & 0xFF) - (from >>> 16 & 0xFF)) * progress);
         int g = Math.round((from >>> 8 & 0xFF) + ((to >>> 8 & 0xFF) - (from >>> 8 & 0xFF)) * progress);
         int lerp = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * progress);
         return a << 24 | r << 16 | g << 8 | lerp;
      }

      static int hue(int rgb, float shift) {
         float[] channels = hsv(rgb);
         return rgb(rgb >>> 24, (channels[0] + shift % 1.0F + 1.0F) % 1.0F, channels[1], channels[2]);
      }

      static int saturate(int rgb, float boost) {
         float[] channels = hsv(rgb);
         return rgb(rgb >>> 24, channels[0], Math.clamp(channels[1] + boost, 0.0F, 1.0F), channels[2]);
      }

      static float[] hsv(int rgb) {
         float r = (rgb >>> 16 & 0xFF) / 255.0F;
         float g = (rgb >>> 8 & 0xFF) / 255.0F;
         float blue = (rgb & 0xFF) / 255.0F;
         float max = Math.max(r, Math.max(g, blue));
         float min = Math.min(r, Math.min(g, blue));
         float deltaMax = max - min;
         float hue = 0.0F;
         if (deltaMax > 1.0E-5F) {
            if (max == r) {
               hue = (g - blue) / deltaMax % 6.0F;
            } else if (max == g) {
               hue = (blue - r) / deltaMax + 2.0F;
            } else {
               hue = (r - g) / deltaMax + 4.0F;
            }

            hue /= 6.0F;
            if (hue < 0.0F) {
               hue++;
            }
         }

         return new float[]{hue, max <= 0.0F ? 0.0F : deltaMax / max, max};
      }

      static int rgb(int alpha, float hue, float sat, float channel) {
         float chroma = channel * sat;
         float sector = hue * 6.0F;
         float second = chroma * (1.0F - Math.abs(sector % 2.0F - 1.0F));
         float r;
         float g;
         float rgbSecond;
         if (sector < 1.0F) {
            r = chroma;
            g = second;
            rgbSecond = 0.0F;
         } else if (sector < 2.0F) {
            r = second;
            g = chroma;
            rgbSecond = 0.0F;
         } else if (sector < 3.0F) {
            r = 0.0F;
            g = chroma;
            rgbSecond = second;
         } else if (sector < 4.0F) {
            r = 0.0F;
            g = second;
            rgbSecond = chroma;
         } else if (sector < 5.0F) {
            r = second;
            g = 0.0F;
            rgbSecond = chroma;
         } else {
            r = chroma;
            g = 0.0F;
            rgbSecond = second;
         }

         float deltaChannel = channel - chroma;
         return (alpha & 0xFF) << 24
            | Math.round((r + deltaChannel) * 255.0F) << 16
            | Math.round((g + deltaChannel) * 255.0F) << 8
            | Math.round((rgbSecond + deltaChannel) * 255.0F);
      }
   }

   static final class Frame {
      float cx;
      float cy;
      float cz;
      float ax = 1.0F;
      float ay;
      float az;
      float bx;
      float by;
      float bz = 1.0F;
      float ux;
      float uy = 1.0F;
      float uz;
      float px = 1.0F;
      float spin;

      void basis(float ax, float ay, float az, float ux, float uy, float uz, float bx, float by, float bz) {
         this.ax = ax;
         this.ay = ay;
         this.az = az;
         this.ux = ux;
         this.uy = uy;
         this.uz = uz;
         this.bx = bx;
         this.by = by;
         this.bz = bz;
      }
   }

   private interface Lift {
      float at(float angle, float frac);
   }

   static final class Look {
      int colour = -4222985;
      float glow = 0.7F;
      float size = 1.0F;
      float time;
      float reveal = 1.0F;
      float flash;
      float flourish;
   }

   private interface RingPoint {
      void at(float angle, float weight);
   }
}
