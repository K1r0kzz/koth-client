package dev.koth.engine.gui;

import dev.koth.engine.render.CardMatrixUtils;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

final class GlassDetailPaint {
   static final int TEXT = -723721;
   static final int MUTED = -5262655;
   static final int ACCENT = -5985537;
   private static final Identifier WINDOW = material("window");
   private static final Identifier BLOOM = material("bloom");
   private static final Identifier REFLECTION = material("reflections");
   private static final Identifier CARD = material("card");
   private static final Identifier CARD_REFLECTION = material("card_reflection");
   private static final Identifier RAIL = material("rail");
   private static final Identifier SHADOW = material("shadow");
   private static final Identifier MASK = material("mask");
   private static final Identifier CHECK = material("check");
   private static final Identifier CHEVRON = material("chevron");
   private final DrawContext context;
   private final float opacity;

   GlassDetailPaint(DrawContext context, float opacity) {
      this.context = context;
      this.opacity = opacity;
   }

   int tint(int color) {
      return color & 16777215 | Math.round((color >>> 24) * this.opacity) << 24;
   }

   void window(int x, int y, int width, int height, float reflection) {
      this.shadow(x, y, width, height, 14);
      this.texture(WINDOW, x, y, width, height, 900, 600, -1);
      this.texture(BLOOM, x, y, width, height, 900, 600, Math.round(reflection * 255.0F) << 24 | 16777215);
      this.texture(REFLECTION, x, y, width, height, 900, 600, Math.round(reflection * 255.0F) << 24 | 16777215);
   }

   void shadow(int x, int y, int width, int height, int radius) {
      this.slice(SHADOW, x - 10, y - 10, width + 20, height + 20, 96, 39, radius + 10, -1);
   }

   void card(int x, int y, int width, int height, float hover, boolean primary) {
      this.slice(SHADOW, x - 6, y - 5, width + 12, height + 11, 96, 39, 16, mix(1929379839, -1593835521, hover));
      this.slice(CARD, x, y, width, height, 64, 15, 10, primary ? -1 : -1446158);
      this.slice(CARD_REFLECTION, x, y, width, height, 64, 15, 10, mix(primary ? -922746881 : -1342177281, -385875969, hover));
   }

   void rail(int x, int y, int width, int height) {
      this.slice(RAIL, x, y, width, height, 64, 22, 15, -1);
   }

   void toggle(int x, int y, float position) {
      this.round(x, y, 21, 12, 6, mix(-1522250921, -727405825, position));
      this.round(x + 1, y + 1, 19, 10, 5, mix(-1976354235, 2023136492, position));
      Matrix3x2fStack matrices = this.context.getMatrices();
      matrices.pushMatrix();

      try {
         matrices.translate(9.0F * position, 0.0F);
         this.round(x + 2, y + 2, 8, 8, 4, -985860);
      } finally {
         matrices.popMatrix();
      }
   }

   void slider(int start, int end, int y, int first, int last, boolean range, float focus) {
      this.round(start, y, end - start, 2, 1, 1750954112);
      this.round(start, y, end - start, 1, 1, 577669782);
      int fillStart = range ? first : start;
      this.round(fillStart, y, Math.max(1, last - fillStart), 2, 1, -660296961);
      this.sliderThumb(first, y, focus);
      if (range) {
         this.sliderThumb(last, y, focus);
      }
   }

   private void sliderThumb(int x, int y, float focus) {
      int halo = Math.round(36.0F * focus) << 24 | 11975154;
      if (focus > 0.01F) {
         this.round(x - 5, y - 4, 10, 10, 5, halo);
      }

      this.round(x - 3, y - 1, 6, 6, 3, 1527846949);
      this.round(x - 3, y - 2, 6, 6, 3, -985860);
   }

   void checkbox(int x, int y, float selected) {
      this.round(x, y, 8, 8, 2, mix(-1605939365, -660296961, selected));
      if (selected > 0.05F) {
         int alpha = Math.round(255.0F * selected) << 24;
         this.texture(CHECK, x + 1, y + 1, 6, 6, 32, 32, alpha | 2107717);
      }
   }

   void chevron(int x, int y, boolean active) {
      this.texture(CHEVRON, x, y, 7, 7, 32, 32, active ? -723721 : -5262655);
   }

   void field(int x, int y, int w, int h, boolean active) {
      this.round(x, y, w, h, h / 2, active ? -1332701475 : 1884576872);
      this.round(x + 1, y + 1, w - 2, h - 2, Math.max(1, h / 2 - 1), active ? -1204009365 : -1591070662);
      this.round(x + 4, y + 1, w - 8, 1, 1, active ? 902485247 : 577537173);
   }

   void segment(int x, int y, int w, int h, boolean active) {
      this.round(x, y, w, h, h / 2, active ? -1431917089 : 1901091174);
      this.round(x + 1, y + 1, w - 2, h - 2, Math.max(1, h / 2 - 1), active ? -1233024567 : -1591662541);
      if (active) {
         this.round(x + 5, y + 1, w - 10, 1, 1, 1122891263);
      }
   }

   void glass(int x, int y, int width, int height, int radius, int top, int bottom, int border) {
      this.round(x, y, width, height, radius, border);
      this.gradient(x + 1, y + 1, width - 2, height - 2, radius - 1, top, bottom);
   }

   void round(int x, int y, int w, int h, int radius, int color) {
      if (w > 0 && h > 0) {
         if (radius > 1) {
            this.slice(MASK, x, y, w, h, 32, 15, radius, color);
         } else {
            this.context.fill(x, y, x + w, y + h, this.tint(color));
         }
      }
   }

   void texture(Identifier id, int x, int y, int w, int h, int tw, int th, int color) {
      this.context.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0.0F, 0.0F, w, h, tw, th, tw, th, this.tint(color));
   }

   private void slice(Identifier id, int x, int y, int w, int h, int source, int inset, int corner, int color) {
      int d = Math.min(corner, Math.min(w, h) / 2);
      int argb = this.tint(color);

      for (int row = 0; row < 3; row++) {
         int dy = offset(row, h, d);
         int dh = offset(row + 1, h, d) - dy;
         int sy = offset(row, source, inset);
         int sh = offset(row + 1, source, inset) - sy;
         if (dh != 0) {
            for (int column = 0; column < 3; column++) {
               int dx = offset(column, w, d);
               int dw = offset(column + 1, w, d) - dx;
               if (dw != 0) {
                  int sx = offset(column, source, inset);
                  int sw = offset(column + 1, source, inset) - sx;
                  this.context.drawTexture(RenderPipelines.GUI_TEXTURED, id, x + dx, y + dy, sx, sy, dw, dh, sw, sh, source, source, argb);
               }
            }
         }
      }
   }

   private static int offset(int edge, int size, int inset) {
      return switch (edge) {
         case 0 -> 0;
         case 1 -> inset;
         case 2 -> size - inset;
         default -> size;
      };
   }

   private static Identifier material(String name) {
      return Identifier.of("kothengine", "textures/gui/glass/" + name + ".png");
   }

   private void gradient(int x, int y, int w, int h, int radius, int top, int bottom) {
      if (w > 0 && h > 0) {
         int r = Math.clamp((long)radius, 0, Math.min(w, h) / 2);
         if (h > 2 * r) {
            this.context.fillGradient(x, y + r, x + w, y + h - r, this.tint(mix(top, bottom, (double)r / h)), this.tint(mix(top, bottom, 1.0 - (double)r / h)));
         }

         for (int row = 0; row < r; row++) {
            double distance = r - row - 0.5;
            int inset = (int)Math.round(r - Math.sqrt(r * r - distance * distance));
            this.context.fill(x + inset, y + row, x + w - inset, y + row + 1, this.tint(mix(top, bottom, (double)row / h)));
            int lower = h - row - 1;
            this.context.fill(x + inset, y + lower, x + w - inset, y + lower + 1, this.tint(mix(top, bottom, (double)lower / h)));
         }
      }
   }

   static int mix(int a, int b, double amount) {
      return CardMatrixUtils.getValue(a, b, amount);
   }
}
