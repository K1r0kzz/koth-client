package dev.koth.visuals.packages.client.theme;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.koth.visuals.hud.animation.Spring;
import dev.koth.visuals.module.impl.client.InterfaceSettings;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.packages.client.colorpicker.MusicAccent;
import dev.koth.visuals.gui.ThemePalette;
import java.nio.ByteBuffer;
import java.util.Arrays;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class Theme {
   public static final int DESIGN = -4944641;
   private static final float GREY = 0.02F;
   private static final double DESIGN_L;
   private static final double DESIGN_C;
   private static final double DESIGN_H;
   private static final Theme.ThemeColor ACCENT = new Theme.ThemeColor();
   private static final Theme.ThemeColor LOGO = new Theme.ThemeColor();
   private static boolean started;
   private static final int[] CACHE_KEYS = new int[2048];
   private static final int[] CACHE_VALUES = new int[2048];
   private static int generation;
   private static int logoGeneration;
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static ByteBuffer uniformsStaging;
   private static int uniformsFor = Integer.MIN_VALUE;

   private Theme() {
   }

   public static int accent() {
      return ACCENT.shown;
   }

   public static int generation() {
      return generation;
   }

   public static int tint(int argb) {
      if (ACCENT.turn.identity) {
         return argb;
      } else {
         int rgb = argb & 16777215;
         int key = rgb | 16777216;
         int mask = CACHE_KEYS.length - 1;
         int slot = rgb * -1640531535 >>> 21 & mask;

         for (int probe = 0; probe < 8; slot = slot + 1 & mask) {
            if (CACHE_KEYS[slot] == key) {
               return argb & 0xFF000000 | CACHE_VALUES[slot];
            }

            if (CACHE_KEYS[slot] == 0) {
               int carried = ACCENT.turn.carry(rgb);
               CACHE_VALUES[slot] = carried;
               CACHE_KEYS[slot] = key;
               return argb & 0xFF000000 | carried;
            }

            probe++;
         }

         return argb & 0xFF000000 | ACCENT.turn.carry(rgb);
      }
   }

   public static int logoTint(int argb) {
      return LOGO.turn.identity ? argb : argb & 0xFF000000 | LOGO.turn.carry(argb & 16777215);
   }

   static int logoGeneration() {
      return logoGeneration;
   }

   static boolean logoMoving() {
      return LOGO.moving;
   }

   static Theme.ThemeShift logoTurn() {
      return LOGO.turn.copy();
   }

   public static void writeLogo(ByteBuffer buffer, int argb) {
      LOGO.turn.write(buffer, argb);
   }

   public static GpuBuffer uniforms() {
      if (uniforms == null) {
         uniforms = RenderSystem.getDevice().createBuffer(() -> "KOTH theme", 136, 32L);
         uniformsStaging = MemoryUtil.memAlloc(32);
      }

      if (uniformsFor != generation) {
         uniformsFor = generation;
         ACCENT.turn.write(uniformsStaging.clear(), 0);
         RenderSystem.getDevice().createCommandEncoder().writeToBuffer(uniforms.slice(), uniformsStaging.position(0).limit(32));
      }

      return uniforms;
   }

   public static int follow(int argb) {
      return (argb & 16777215) == 11832575 ? argb & 0xFF000000 | ACCENT.shown & 16777215 : tint(argb);
   }

   public static void frame(float deltaSeconds) {
      if (!started) {
         snap();
      } else {
         if (ACCENT.frame(MusicAccent.target(ModuleManager.INTERFACE.accent.get() | 0xFF000000), deltaSeconds)) {
            Arrays.fill(CACHE_KEYS, 0);
            generation++;
            ThemePalette.follow();
         }

         if (LOGO.frame(logoTarget(), deltaSeconds)) {
            logoGeneration++;
         }

         WindowIcon.frame();
      }
   }

   public static void snap() {
      started = true;
      ACCENT.snap(ModuleManager.INTERFACE.accent.get() | 0xFF000000);
      LOGO.snap(logoTarget());
      Arrays.fill(CACHE_KEYS, 0);
      generation++;
      logoGeneration++;
      ThemePalette.follow();
   }

   private static int logoTarget() {
      InterfaceSettings interfaceSettings = ModuleManager.INTERFACE;
      if (interfaceSettings.logo.is("Accent")) {
         return ACCENT.shown;
      } else {
         return interfaceSettings.logo.is("Custom") ? interfaceSettings.logoColor.get() | 0xFF000000 : -4944641;
      }
   }

   private static double yellow(double hue) {
      hue = (hue % 360.0 + 360.0) % 360.0;
      return smoothstep(50.0, 80.0, hue) * (1.0 - smoothstep(105.0, 125.0, hue));
   }

   static double[] lch(int argb) {
      double red = linear(argb >> 16 & 0xFF);
      double green = linear(argb >> 8 & 0xFF);
      double blue = linear(argb & 0xFF);
      double lCone = Math.cbrt(0.4122214708 * red + 0.5363325363 * green + 0.0514459929 * blue);
      double mCone = Math.cbrt(0.2119034982 * red + 0.6806995451 * green + 0.1073969566 * blue);
      double sCone = Math.cbrt(0.0883024619 * red + 0.2817188376 * green + 0.6299787005 * blue);
      double lStar = 0.2104542553 * lCone + 0.793617785 * mCone - 0.0040720468 * sCone;
      double aStar = 1.9779984951 * lCone - 2.428592205 * mCone + 0.4505937099 * sCone;
      double bStar = 0.0259040371 * lCone + 0.7827717662 * mCone - 0.808675766 * sCone;
      double hue = Math.toDegrees(Math.atan2(bStar, aStar));
      return new double[]{lStar, Math.hypot(aStar, bStar), hue < 0.0 ? hue + 360.0 : hue};
   }

   static int fromLch(double lightness, double chroma, double hue) {
      lightness = clamp(lightness, 0.0, 1.0);
      double cosHue = Math.cos(Math.toRadians(hue));
      double sinHue = Math.sin(Math.toRadians(hue));
      double[] rgb = new double[3];
      if (!linear(lightness, chroma * cosHue, chroma * sinHue, rgb)) {
         double low = 0.0;
         double high = chroma;

         for (int i = 0; i < 16; i++) {
            double mid = (low + high) / 2.0;
            if (linear(lightness, mid * cosHue, mid * sinHue, rgb)) {
               low = mid;
            } else {
               high = mid;
            }
         }

         linear(lightness, low * cosHue, low * sinHue, rgb);
      }

      return 0xFF000000 | encode(rgb[0]) << 16 | encode(rgb[1]) << 8 | encode(rgb[2]);
   }

   private static boolean linear(double lightness, double a, double z, double[] rgb) {
      double lCone = lightness + 0.3963377774 * a + 0.2158037573 * z;
      double mCone = lightness - 0.1055613458 * a - 0.0638541728 * z;
      double sCone = lightness - 0.0894841775 * a - 1.291485548 * z;
      lCone = lCone * lCone * lCone;
      mCone = mCone * mCone * mCone;
      sCone = sCone * sCone * sCone;
      rgb[0] = 4.0767416621 * lCone - 3.3077115913 * mCone + 0.2309699292 * sCone;
      rgb[1] = -1.2684380046 * lCone + 2.6097574011 * mCone - 0.3413193965 * sCone;
      rgb[2] = -0.0041960863 * lCone - 0.7034186147 * mCone + 1.707614701 * sCone;
      double epsilon = 1.0E-4;
      return rgb[0] >= -epsilon && rgb[0] <= 1.0 + epsilon && rgb[1] >= -epsilon && rgb[1] <= 1.0 + epsilon && rgb[2] >= -epsilon && rgb[2] <= 1.0 + epsilon;
   }

   private static double linear(int channel) {
      double linearChannel = channel / 255.0;
      return linearChannel <= 0.04045 ? linearChannel / 12.92 : Math.pow((linearChannel + 0.055) / 1.055, 2.4);
   }

   private static int encode(double input) {
      double clamped = clamp(input, 0.0, 1.0);
      clamped = clamped <= 0.0031308 ? 12.92 * clamped : 1.055 * Math.pow(clamped, 0.4166666666666667) - 0.055;
      return (int)Math.round(clamp(clamped, 0.0, 1.0) * 255.0);
   }

   private static double wrap(double angle) {
      return (angle % 360.0 + 540.0) % 360.0 - 180.0;
   }

   private static double smoothstep(double lowerEdge, double upperEdge, double x) {
      double edge = clamp((x - lowerEdge) / (upperEdge - lowerEdge), 0.0, 1.0);
      return edge * edge * (3.0 - 2.0 * edge);
   }

   private static double clamp(double input, double min, double max) {
      return input < min ? min : Math.min(input, max);
   }

   static {
      double[] designLch = lch(-4944641);
      DESIGN_L = designLch[0];
      DESIGN_C = designLch[1];
      DESIGN_H = designLch[2];
   }

   static final class ThemeShift {
      boolean identity = true;
      double chromaScale = 1.0;
      double hueTurn;
      double lightShift;
      double spread = 1.0;
      double yellowAccent;

      void toward(double lightness, double chroma, double hue, int argb) {
         this.chromaScale = Math.min(chroma / Theme.DESIGN_C, 1.8);
         this.hueTurn = chroma < 1.0E-4 ? 0.0 : Theme.wrap(hue - Theme.DESIGN_H);
         this.lightShift = Theme.clamp(lightness - Theme.DESIGN_L, -0.12, 0.06);
         this.spread = 1.0 - 0.6 * Theme.smoothstep(15.0, 75.0, Math.abs(this.hueTurn));
         this.yellowAccent = Theme.yellow(hue);
         this.identity = (argb & 16777215) == 11832575;
      }

      Theme.ThemeShift copy() {
         Theme.ThemeShift themeShift = new Theme.ThemeShift();
         themeShift.identity = this.identity;
         themeShift.chromaScale = this.chromaScale;
         themeShift.hueTurn = this.hueTurn;
         themeShift.lightShift = this.lightShift;
         themeShift.spread = this.spread;
         themeShift.yellowAccent = this.yellowAccent;
         return themeShift;
      }

      void write(ByteBuffer buffer, int offset) {
         Std140Builder.intoBuffer(buffer.position(offset))
            .putVec4((float)Math.toRadians(this.hueTurn), (float)this.chromaScale, (float)this.lightShift, (float)this.spread)
            .putVec4((float)this.yellowAccent, this.identity ? 1.0F : 0.0F, (float)Math.toRadians(Theme.DESIGN_H), 0.0F);
      }

      int carry(int argb) {
         double[] lch = Theme.lch(argb);
         double lightness = lch[0];
         double chroma = lch[1];
         double hue = lch[2];
         if (chroma < 0.002) {
            return argb;
         } else {
            double chromaWeight = Theme.smoothstep(0.06, 0.12, chroma);
            double adjustedChroma = Math.min(this.chromaScale, 1.15) + (this.chromaScale - Math.min(this.chromaScale, 1.15)) * chromaWeight;
            double hueDelta = Theme.wrap(hue - Theme.DESIGN_H) * this.spread;
            if (hueDelta > 0.0) {
               hueDelta *= 1.0 - 0.75 * this.yellowAccent;
            }

            double targetHue = Theme.DESIGN_H + this.hueTurn + hueDelta;
            double lightnessWeight = Theme.smoothstep(0.3, 0.45, lightness) * (1.0 - Theme.smoothstep(0.8, 0.93, lightness)) * chromaWeight;
            double adjustedLightness = lightness + this.lightShift * lightnessWeight;
            targetHue = (targetHue % 360.0 + 360.0) % 360.0;
            targetHue -= 30.0 * Theme.yellow(targetHue) * (1.0 - Theme.smoothstep(0.55, 0.85, adjustedLightness));
            return Theme.fromLch(adjustedLightness, chroma * adjustedChroma, targetHue) & 16777215;
         }
      }
   }

   private static final class ThemeColor {
      private final Spring l = new Spring((float)Theme.DESIGN_L, 120.0F, 22.0F);
      private final Spring c = new Spring((float)Theme.DESIGN_C, 120.0F, 22.0F);
      private final Spring h = new Spring((float)Theme.DESIGN_H, 120.0F, 22.0F);
      final Theme.ThemeShift turn = new Theme.ThemeShift();
      int picked = -4944641;
      int shown = -4944641;
      boolean moving;

      boolean frame(int argb, float deltaSeconds) {
         if (argb != this.picked) {
            this.picked = argb;
            double[] lch = Theme.lch(argb);
            float hue = this.h.value();
            float targetHue;
            if (lch[1] < 0.02F) {
               targetHue = hue;
            } else if (this.c.value() < 0.02F) {
               targetHue = (float)lch[2];
               this.h.snap(targetHue);
            } else {
               targetHue = hue + (float)Theme.wrap(lch[2] - hue);
            }

            this.l.target((float)lch[0]);
            this.c.target((float)lch[1]);
            this.h.target(targetHue);
            this.moving = true;
         }

         if (!this.moving) {
            return false;
         } else {
            this.l.update(deltaSeconds);
            this.c.update(deltaSeconds);
            this.h.update(deltaSeconds);
            boolean settled = Math.abs(this.l.value() - this.l.target()) < 5.0E-4F
               && Math.abs(this.c.value() - this.c.target()) < 5.0E-4F
               && Math.abs(this.h.value() - this.h.target()) < 0.05F;
            if (settled) {
               this.snap(this.picked);
            } else {
               this.shown = Theme.fromLch(this.l.value(), this.c.value(), this.h.value());
               this.turn.toward(this.l.value(), this.c.value(), this.h.value(), this.shown);
            }

            return true;
         }
      }

      void snap(int argb) {
         this.picked = argb;
         double[] lch = Theme.lch(argb);
         this.l.snap((float)lch[0]);
         this.c.snap((float)lch[1]);
         this.h.snap((float)lch[2]);
         this.moving = false;
         this.shown = argb;
         this.turn.toward(lch[0], lch[1], lch[2], argb);
      }
   }
}
