// Adapted from the KOTH Wings implementation for Fabric 1.21.11.
package dev.koth.module.visual.wings;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;



public enum WingDesign {
   SERAPH("Seraph", "Celestial", "Soft white feathers, your colour blushing in their tips", -1186561, true, false, false),
   NOCTURNE("Nocturne", "Shadow", "Night-black feathers, their edges lit like starlight", -6521857, true, false, false),
   LUMEN("Lumen", "Light", "Wings of light, a slow glow running through them", -2900737, true, false, true),
   PHOENIX("Phoenix", "Flame", "Feathers of fire, from gold to rose, embers in their tips", -25506, false, false, false),
   FAIRY("Fairy", "Fae", "Thin glassy wings that shimmer in every colour", -4591361, true, true, false);

   public final String label;
   public final String category;
   public final String description;
   public final int accentColor;
   public final boolean supportsTint;
   public final boolean membranous;
   public final boolean glowsFromFeatherTexture;
   private static final int DEFAULT_FEATHER_COLOR = -776;

   WingDesign(String label, String category, String description, int accentColor, boolean supportsTint, boolean membranous, boolean glowsFromFeatherTexture) {
      this.label = label;
      this.category = category;
      this.description = description;
      this.accentColor = accentColor;
      this.supportsTint = supportsTint;
      this.membranous = membranous;
      this.glowsFromFeatherTexture = glowsFromFeatherTexture;
   }

   public static String[] labels() {
      WingDesign[] designs = values();
      String[] labels = new String[designs.length];

      for (int index = 0; index < designs.length; index++) {
         labels[index] = designs[index].label;
      }

      return labels;
   }

   public static WingDesign byLabel(String label) {
      for (WingDesign design : values()) {
         if (design.label.equals(label)) {
            return design;
         }
      }

      return SERAPH;
   }

   public int feather(int row, float spanFraction, float lengthFraction, float seed, float time, int tint) {
      boolean flightFeather = row <= 2;
      float lighting = flightFeather
         ? 0.78F + 0.22F * smoothstep(0.0F, 0.45F, lengthFraction)
         : 0.86F + 0.14F * smoothstep(0.0F, 0.6F, lengthFraction);
      switch (this) {
         case SERAPH:
            int softTint = WingColor.lerp(tint, -1, 0.42F);

            float tipTintAmount = smoothstep(0.42F, 1.0F, lengthFraction) * switch (row) {
               case 0 -> 0.72F;
               case 1 -> 0.5F;
               case 2 -> 0.38F;
               case 3 -> 0.2F;
               default -> 0.08F;
            } * (0.55F + 0.45F * spanFraction);
            int featherColor = WingColor.lerp(DEFAULT_FEATHER_COLOR, softTint, tipTintAmount);
            return scaleRgb(featherColor, lighting * (0.97F + 0.03F * seed));
         case NOCTURNE:
            int darkBase = WingColor.lerp(-15922666, WingColor.lerp(tint, -16777216, 0.78F), 0.55F);
            int lightBase = WingColor.lerp(-14016192, WingColor.lerp(tint, -16777216, 0.45F), 0.4F);
            float shimmer = 0.5F + 0.5F * (float)Math.sin(spanFraction * 6.5F + lengthFraction * 2.2F - time * 0.7F + seed * 2.0F);
            int shadowColor = WingColor.lerp(darkBase, lightBase, 0.25F + 0.45F * lengthFraction * (0.6F + 0.4F * shimmer));
            return scaleRgb(shadowColor, lighting);
         case LUMEN:
            int paleTint = WingColor.lerp(-1, tint, 0.18F);
            return WingColor.withAlpha(paleTint, 0.2F + 0.1F * smoothstep(0.0F, 0.4F, lengthFraction));
         case PHOENIX:
            float heat = Math.min(1.0F, lengthFraction * 0.75F + spanFraction * 0.35F);
            int fireColor = heat < 0.5F ? WingColor.lerp(-9846, -28088, heat / 0.5F) : WingColor.lerp(-28088, -49300, (heat - 0.5F) / 0.5F);
            if (!flightFeather) {
               fireColor = WingColor.lerp(fireColor, -6232, 0.35F * (1.0F - spanFraction));
            }

            return scaleRgb(fireColor, 0.88F + 0.12F * lighting);
         case FAIRY:
            float hue = spanFraction * 1.1F + lengthFraction * 0.7F + time * 0.08F + seed;
            int rainbow = pastelHue(hue);
            int mixedColor = WingColor.lerp(WingColor.lerp(tint, -1, 0.3F), rainbow, 0.45F);
            return WingColor.withAlpha(mixedColor, 0.42F + 0.4F * lengthFraction);
         default:
            return DEFAULT_FEATHER_COLOR;
      }
   }

   public int light(int row, float spanFraction, float lengthFraction, float seed, float time, int tint, float glow) {
      float pulseCenter = time / 3.4F % 1.0F * 1.6F - 0.3F;
      float pulsePosition = spanFraction * 0.82F + lengthFraction * 0.18F;
      float pulse = (float)Math.exp(-(pulsePosition - pulseCenter) * (pulsePosition - pulseCenter) / 0.018F);
      switch (this) {
         case SERAPH:
            int softTint = WingColor.lerp(tint, -1, 0.55F);
            return WingColor.withAlpha(softTint, glow * (0.16F + 0.5F * pulse) * (0.6F + 0.4F * lengthFraction));
         case NOCTURNE:
            float sparkle = (float)Math.pow(Math.max(0.0, Math.sin(time * (0.9F + seed * 1.3F) + seed * 40.0F)), 24.0)
               * smoothstep(0.6F, 1.0F, lengthFraction);
            int sparkleColor = WingColor.lerp(tint, -1, 0.2F + 0.55F * sparkle + 0.2F * pulse);
            return WingColor.withAlpha(sparkleColor, Math.min(1.0F, glow * (0.75F + 0.5F * pulse + 0.8F * sparkle)));
         case LUMEN:
            int lumenColor = WingColor.lerp(WingColor.lerp(-1, tint, 0.1F + 0.38F * lengthFraction * lengthFraction), -1, 0.35F * pulse);
            float breathing = 0.88F + 0.12F * (float)Math.sin(time * 1.6F - spanFraction * 3.0F);
            float rowBrightness = row <= 2 ? 1.0F : 0.85F;
            return WingColor.withAlpha(lumenColor, Math.min(1.0F, (0.3F + 0.75F * glow) * rowBrightness * (0.82F * breathing + 0.3F * pulse)));
         case PHOENIX:
            float flicker = 0.75F + 0.25F * (float)Math.sin(time * 9.0F + seed * 31.0F + lengthFraction * 4.0F) * (float)Math.sin(time * 5.3F + seed * 17.0F);
            int emberColor = WingColor.lerp(-19641, -42436, lengthFraction);
            return WingColor.withAlpha(
               emberColor,
               glow * (0.3F + 0.5F * smoothstep(0.45F, 1.0F, lengthFraction)) * flicker + glow * 0.3F * pulse
            );
         case FAIRY:
            int pastelColor = WingColor.lerp(pastelHue(spanFraction * 1.1F + time * 0.08F + seed + 0.3F), -1, 0.5F);
            return WingColor.withAlpha(pastelColor, Math.min(1.0F, glow * (0.75F + 0.5F * pulse)));
         default:
            return 0;
      }
   }

   private static int pastelHue(float hue) {
      float sector = (hue % 1.0F + 1.0F) % 1.0F * 6.0F;
      float red = clamp01(Math.abs(sector - 3.0F) - 1.0F);
      float green = clamp01(2.0F - Math.abs(sector - 2.0F));
      float blue = clamp01(2.0F - Math.abs(sector - 4.0F));
      return WingColor.argb(1.0F, 0.55F + 0.45F * red, 0.55F + 0.45F * green, 0.55F + 0.45F * blue);
   }

   private static int scaleRgb(int color, float brightness) {
      return color & 0xFF000000 | Math.round((color >> 16 & 0xFF) * brightness) << 16
         | Math.round((color >> 8 & 0xFF) * brightness) << 8 | Math.round((color & 0xFF) * brightness);
   }

   private static float smoothstep(float start, float end, float value) {
      float t = clamp01((value - start) / (end - start));
      return t * t * (3.0F - 2.0F * t);
   }

   private static float clamp01(float value) {
      return value < 0.0F ? 0.0F : Math.min(value, 1.0F);
   }
}
