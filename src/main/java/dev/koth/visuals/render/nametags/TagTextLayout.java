package dev.koth.visuals.render.nametags;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.client.nickhider.TextProcessor;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.ColorUtil;
import dev.koth.visuals.render.Font;
import dev.koth.visuals.render.TextAlign;
import dev.koth.visuals.render.TextBaseline;
import dev.koth.visuals.gui.ThemePalette;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextDrawable;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.font.TextDrawable.DrawnGlyphRect;
import net.minecraft.client.font.TextRenderer.GlyphDrawable;
import net.minecraft.client.font.TextRenderer.GlyphDrawer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import dev.koth.visuals.annotations.Nullable;

public final class TagTextLayout {
   private static final String SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";
   private static final float SMALL_CAPS_SCALE = 0.8F;
   private static final Identifier UNIFORM = Identifier.ofVanilla("uniform");
   private static final Matrix4f IDENTITY = new Matrix4f();
   private static final int FULL_BRIGHT = 15728880;
   public final float size;
   private final float capHeight;
   private final List<TagTextLayout.TextSpan> spans;
   public final float width;
   public final boolean dynamic;

   private TagTextLayout(float size, float capHeight, List<TagTextLayout.TextSpan> spans, float width, boolean dynamic) {
      this.size = size;
      this.capHeight = capHeight;
      this.spans = spans;
      this.width = width;
      this.dynamic = dynamic;
   }

   public static TagTextLayout of(Text label, float size, Font base, Font bold, int color, boolean colours, boolean minecraft) {
      return of(label.asOrderedText(), size, base, bold, color, colours, minecraft);
   }

   public static TagTextLayout of(OrderedText orderedText, float size, Font base, Font bold, int color, boolean colours, boolean minecraft) {
      TagTextLayout.CodepointCollector codepointCollector = new TagTextLayout.CodepointCollector();
      TextProcessor.sequence(orderedText).accept(codepointCollector);
      return new TagTextLayout.LayoutBuilder(codepointCollector, size, base, bold, color, colours, minecraft).build();
   }

   public TagTextLayout truncated(float maxWidth, Font font) {
      if (this.width <= maxWidth) {
         return this;
      } else {
         String ellipsis = "…";
         float availableWidth = Math.max(0.0F, maxWidth - font.measure(ellipsis, this.size, 0.0F));
         ArrayList<dev.koth.visuals.render.nametags.TagTextLayout.TextSpan> keptSpans = new ArrayList<>();
         float endX = 0.0F;
         int lastColor = -1;

         for (TagTextLayout.TextSpan span : this.spans) {
            if (!(span.end <= availableWidth)) {
               if (span.font != null) {
                  float spanSize = this.size * span.scale;
                  int charCount = span.text.length();

                  while (charCount > 0 && span.x + span.font.measure(span.text.substring(0, charCount), spanSize, 0.0F) > availableWidth) {
                     charCount = span.text.offsetByCodePoints(charCount, -1);
                  }

                  String trimmed = span.text.substring(0, charCount).stripTrailing();
                  if (!trimmed.isEmpty()) {
                     endX = span.x + span.font.measure(trimmed, spanSize, 0.0F);
                     keptSpans.add(TagTextLayout.TextSpan.inter(span.font, trimmed, span.x, endX, span.scale, span.color, span.underline, span.strike));
                  }

                  lastColor = span.color;
               } else if (span.quads != null) {
                  ArrayList<dev.koth.visuals.render.nametags.TagTextLayout.GlyphQuad> keptQuads = new ArrayList<>();

                  for (TagTextLayout.GlyphQuad quad : span.quads) {
                     if (quad.x1 <= availableWidth) {
                        keptQuads.add(quad);
                        endX = Math.max(endX, quad.x1);
                     }
                  }

                  if (!keptQuads.isEmpty()) {
                     keptSpans.add(TagTextLayout.TextSpan.glyphs(keptQuads, span.x, endX));
                  }
               }
               break;
            }

            keptSpans.add(span);
            endX = span.end;
            lastColor = span.color;
         }

         float ellipsisEnd = endX + font.measure(ellipsis, this.size, 0.0F);
         keptSpans.add(TagTextLayout.TextSpan.inter(font, ellipsis, endX, ellipsisEnd, 1.0F, lastColor, false, false));
         return new TagTextLayout(this.size, this.capHeight, keptSpans, ellipsisEnd, this.dynamic);
      }
   }

   private float pixel() {
      return this.size * this.capHeight / 7.0F;
   }

   public boolean stale() {
      for (TagTextLayout.TextSpan span : this.spans) {
         if (span.quads != null) {
            for (TagTextLayout.GlyphQuad quad : span.quads) {
               if (quad.view.isClosed()) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public void draw(Canvas canvas, float x, float y) {
      ClientBridge.translationsPause();

      try {
         this.drawSpans(canvas, x, y);
      } finally {
         ClientBridge.translationsResume();
      }
   }

   private void drawSpans(Canvas canvas, float x, float y) {
      float baselineY = y + this.capHeight * this.size * 0.5F;
      GpuSampler sampler = null;

      for (TagTextLayout.TextSpan span : this.spans) {
         if (span.symbol != 0) {
            ClientBridge.rolesFontCamera(canvas, x + span.x, baselineY, this.pixel(), span.color);
         } else if (span.font != null) {
            float scale = this.size * span.scale;
            canvas.text(span.font, span.text, x + span.x, baselineY, scale, span.color, TextAlign.LEFT, TextBaseline.BASELINE);
            float runWidth = span.end - span.x;
            float lineThickness = Math.max(0.6F, this.size * 0.075F);
            if (span.underline) {
               canvas.rect(x + span.x, baselineY + this.size * 0.13F, runWidth, lineThickness, span.color);
            }

            if (span.strike) {
               canvas.rect(x + span.x, baselineY - this.capHeight * this.size * 0.45F - lineThickness / 2.0F, runWidth, lineThickness, span.color);
            }
         } else {
            if (sampler == null) {
               sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
            }

            for (TagTextLayout.GlyphQuad quad : span.quads) {
               if (!quad.view.isClosed()) {
                  canvas.image(
                     quad.view,
                     sampler,
                     false,
                     x + quad.x0,
                     baselineY + quad.y0,
                     quad.x1 - quad.x0,
                     quad.y1 - quad.y0,
                     quad.u0,
                     quad.v0,
                     quad.u1,
                     quad.v1,
                     0.0F,
                     quad.color
                  );
               }
            }
         }
      }
   }

   public void drawShadow(Canvas canvas, float x, float y, float alpha) {
      ClientBridge.translationsPause();

      try {
         this.drawSpanShadows(canvas, x, y, alpha);
      } finally {
         ClientBridge.translationsResume();
      }
   }

   private void drawSpanShadows(Canvas canvas, float x, float y, float alpha) {
      float baselineY = y + this.capHeight * this.size * 0.5F;
      int shadowColor = ColorUtil.withAlpha(-16777216, 0.75F * alpha);
      GpuSampler sampler = null;

      for (TagTextLayout.TextSpan span : this.spans) {
         if (span.symbol != 0) {
            float symbolOffset = this.size * 0.08F;
            ClientBridge.rolesFontCameraShadow(canvas, x + span.x + symbolOffset, baselineY + symbolOffset, this.pixel(), ColorUtil.withAlpha(-16777216, 0.6F * alpha));
         } else if (span.font != null) {
            canvas.textGlow(
               span.font,
               span.text,
               x + span.x,
               baselineY + this.size * 0.07F,
               this.size * span.scale,
               shadowColor,
               TextAlign.LEFT,
               TextBaseline.BASELINE,
               0.0F,
               0.6F,
               1.6F
            );
         } else {
            if (sampler == null) {
               sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
            }

            float glyphOffset = this.size * 0.08F;

            for (TagTextLayout.GlyphQuad quad : span.quads) {
               if (!quad.view.isClosed()) {
                  canvas.image(
                     quad.view,
                     sampler,
                     false,
                     x + quad.x0 + glyphOffset,
                     baselineY + quad.y0 + glyphOffset,
                     quad.x1 - quad.x0,
                     quad.y1 - quad.y0,
                     quad.u0,
                     quad.v0,
                     quad.u1,
                     quad.v1,
                     0.0F,
                     ColorUtil.withAlpha(-16777216, 0.6F * alpha * ColorUtil.alpha(quad.color) / 255.0F)
                  );
               }
            }
         }
      }
   }

   private static boolean plainFont(StyleSpriteSource styleSpriteSource) {
      return styleSpriteSource.equals(StyleSpriteSource.DEFAULT) || styleSpriteSource instanceof StyleSpriteSource.Font plainFontFont && plainFontFont.id().equals(UNIFORM);
   }

   private static boolean smallCaps(int codepoint) {
      return codepoint >= 128 && "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ".indexOf(codepoint) >= 0;
   }

   private static boolean sameLook(Style first, Style second) {
      return first.isBold() == second.isBold()
         && first.isUnderlined() == second.isUnderlined()
         && first.isStrikethrough() == second.isStrikethrough()
         && Objects.equals(first.getColor(), second.getColor());
   }

   private static final class LayoutBuilder {
      private final TagTextLayout.CodepointCollector letters;
      private final float size;
      private final Font base;
      private final Font bold;
      private final int color;
      private final boolean colours;
      private final boolean minecraft;
      private final float pixelScale;
      private final List<TagTextLayout.TextSpan> spans = new ArrayList<>();
      private boolean dynamic;

      LayoutBuilder(TagTextLayout.CodepointCollector letters, float size, Font base, Font bold, int color, boolean colours, boolean minecraft) {
         this.letters = letters;
         this.size = size;
         this.base = base;
         this.bold = bold;
         this.color = color;
         this.colours = colours;
         this.minecraft = minecraft;
         this.pixelScale = size * base.capHeight / 7.0F;
      }

      TagTextLayout build() {
         TagTextLayout.CodepointCollector letters = this.letters;
         float x = 0.0F;
         int index = 0;

         while (index < letters.count) {
            if (this.symbol(index)) {
               float symbolWidth = 8.0F * this.pixelScale;
               this.spans.add(TagTextLayout.TextSpan.symbol(letters.cps[index], x, x + symbolWidth, this.colour(letters.styles[index])));
               x += symbolWidth;
               index++;
            } else if (this.vanilla(index)) {
               int runEnd = index + 1;

               while (runEnd < letters.count && this.vanilla(runEnd) && !this.symbol(runEnd)) {
                  runEnd++;
               }

               x = this.glyphRun(index, runEnd, x);
               index = runEnd;
            } else {
               Style style = letters.styles[index];
               boolean smallCapsFlag = TagTextLayout.smallCaps(letters.cps[index]);
               Font bold = style.isBold() ? this.bold : this.base;
               int color = this.colour(style);
               StringBuilder builder = new StringBuilder();

               int end;
               for (end = index;
                  end < letters.count && !this.vanilla(end) && TagTextLayout.smallCaps(letters.cps[end]) == smallCapsFlag && TagTextLayout.sameLook(style, letters.styles[end]);
                  end++
               ) {
                  int codepoint = letters.cps[end];
                  builder.appendCodePoint(smallCapsFlag ? 65 + "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ".indexOf(codepoint) : codepoint);
               }

               float scaleFactor = smallCapsFlag ? 0.8F : 1.0F;
               String runText = builder.toString();
               float runWidth = bold.measure(runText, this.size * scaleFactor, 0.0F);
               this.spans.add(TagTextLayout.TextSpan.inter(bold, runText, x, x + runWidth, scaleFactor, color, style.isUnderlined(), style.isStrikethrough()));
               x += runWidth;
               index = end;
            }
         }

         return new TagTextLayout(this.size, this.base.capHeight, this.spans, x, this.dynamic);
      }

      private boolean symbol(int index) {
         return !this.minecraft && ClientBridge.rolesFontDrawn(this.letters.styles[index], this.letters.cps[index]);
      }

      private boolean vanilla(int index) {
         Style style = this.letters.styles[index];
         int codepoint = this.letters.cps[index];
         if (this.minecraft || style.isObfuscated() || !TagTextLayout.plainFont(style.getFont())) {
            return true;
         } else if (!Character.isWhitespace(codepoint) && !TagTextLayout.smallCaps(codepoint)) {
            Font bold = style.isBold() ? this.bold : this.base;
            return !bold.hasGlyph(codepoint);
         } else {
            return false;
         }
      }

      private int colour(Style style) {
         TextColor color = style.getColor();
         return this.colours && color != null ? ClientBridge.tagStyleReadable(0xFF000000 | color.getRgb(), this.color) : this.color;
      }

      private float glyphRun(int from, int to, float x) {
         TagTextLayout.CodepointCollector letters = this.letters;
         this.dynamic = this.dynamic | anyObfuscated(letters, from, to);
         TagTextLayout.OrderedSlice slice = new TagTextLayout.OrderedSlice(letters, from, to);
         TextRenderer textRenderer = MinecraftClient.getInstance().textRenderer;
         GlyphDrawable prepare = textRenderer.prepare(slice, 0.0F, 0.0F, -1, false, false, 0);
         final TagTextLayout.GlyphQuadSink sink = new TagTextLayout.GlyphQuadSink(this.pixelScale, this.colours ? -1 : this.color);
         prepare.draw(new GlyphDrawer() {
            public void drawGlyph(DrawnGlyphRect glyph) {
               sink.take(glyph);
            }

            public void drawRectangle(TextDrawable drawable) {
               sink.take(drawable);
            }
         });
         float runWidth = textRenderer.getTextHandler().getWidth(slice) * this.pixelScale;
         if (!sink.quads.isEmpty()) {
            this.spans.add(TagTextLayout.TextSpan.glyphs(sink.quads, x, x + runWidth));

            for (TagTextLayout.GlyphQuad quad : sink.quads) {
               quad.x0 += x;
               quad.x1 += x;
            }
         }

         return x + runWidth;
      }

      private static boolean anyObfuscated(TagTextLayout.CodepointCollector letters, int from, int to) {
         for (int index = from; index < to; index++) {
            if (letters.styles[index].isObfuscated()) {
               return true;
            }
         }

         return false;
      }
   }

   private static final class GlyphQuadSink implements VertexConsumer {
      final List<TagTextLayout.GlyphQuad> quads = new ArrayList<>();
      private final float pixelScale;
      private final int color;
      private final float[] x = new float[4];
      private final float[] y = new float[4];
      private final float[] u = new float[4];
      private final float[] v = new float[4];
      private final int[] colors = new int[4];
      private int count;
      @Nullable
      private GpuTextureView view;

      GlyphQuadSink(float pixelScale, int color) {
         this.pixelScale = pixelScale;
         this.color = color;
      }

      void take(TextDrawable drawable) {
         this.view = drawable.textureView();
         this.count = 0;
         drawable.render(TagTextLayout.IDENTITY, this, 15728880, false);
         this.flush();
         this.view = null;
      }

      private void flush() {
         if (this.count == 4 && this.view != null) {
            int minIndex = 0;
            int maxIndex = 0;

            for (int i = 1; i < 4; i++) {
               if (this.x[i] + this.y[i] < this.x[minIndex] + this.y[minIndex]) {
                  minIndex = i;
               }

               if (this.x[i] + this.y[i] > this.x[maxIndex] + this.y[maxIndex]) {
                  maxIndex = i;
               }
            }

            float minX = Math.min(Math.min(this.x[0], this.x[1]), Math.min(this.x[2], this.x[3]));
            float maxX = Math.max(Math.max(this.x[0], this.x[1]), Math.max(this.x[2], this.x[3]));
            float minY = Math.min(Math.min(this.y[0], this.y[1]), Math.min(this.y[2], this.y[3]));
            float maxY = Math.max(Math.max(this.y[0], this.y[1]), Math.max(this.y[2], this.y[3]));
            int minColor = this.colors[minIndex];
            int quadColor = this.color == -1 ? ClientBridge.tagStyleReadable(minColor, ThemePalette.TEXT) : ColorUtil.withAlpha(this.color, ColorUtil.alpha(minColor) / 255.0F);
            this.quads
               .add(
                  new TagTextLayout.GlyphQuad(
                     this.view,
                     minX * this.pixelScale,
                     (minY - 7.0F) * this.pixelScale,
                     maxX * this.pixelScale,
                     (maxY - 7.0F) * this.pixelScale,
                     this.u[minIndex],
                     this.v[minIndex],
                     this.u[maxIndex],
                     this.v[maxIndex],
                     quadColor
                  )
               );
         }

         this.count = 0;
      }

      public VertexConsumer vertex(float x, float y, float z) {
         if (this.count == 4) {
            this.flush();
         }

         this.x[this.count] = x;
         this.y[this.count] = y;
         this.colors[this.count] = -1;
         this.count++;
         return this;
      }

      public VertexConsumer color(int red, int green, int blue, int alpha) {
         return this.color(ColorUtil.argb(alpha, red, green, blue));
      }

      public VertexConsumer color(int argb) {
         if (this.count > 0) {
            this.colors[this.count - 1] = argb;
         }

         return this;
      }

      public VertexConsumer texture(float u, float v) {
         if (this.count > 0) {
            this.u[this.count - 1] = u;
            this.v[this.count - 1] = v;
         }

         return this;
      }

      public VertexConsumer overlay(int u, int v) {
         return this;
      }

      public VertexConsumer light(int u, int v) {
         return this;
      }

      public VertexConsumer normal(float x, float y, float z) {
         return this;
      }

      public VertexConsumer lineWidth(float width) {
         return this;
      }
   }

   private static final class GlyphQuad {
      final GpuTextureView view;
      float x0;
      final float y0;
      float x1;
      final float y1;
      final float u0;
      final float v0;
      final float u1;
      final float v1;
      final int color;

      GlyphQuad(GpuTextureView view, float minX, float minY, float maxX, float maxY, float startU, float startV, float endU, float endV, int color) {
         this.view = view;
         this.x0 = minX;
         this.y0 = minY;
         this.x1 = maxX;
         this.y1 = maxY;
         this.u0 = startU;
         this.v0 = startV;
         this.u1 = endU;
         this.v1 = endV;
         this.color = color;
      }
   }

   private static final class TextSpan {
      @Nullable
      final Font font;
      final String text;
      final float x;
      final float scale;
      final int color;
      final boolean underline;
      final boolean strike;
      @Nullable
      final List<TagTextLayout.GlyphQuad> quads;
      final int symbol;
      final float end;

      private TextSpan(
         @Nullable Font font,
         String text,
         float x,
         float end,
         float scale,
         int color,
         boolean underline,
         boolean strike,
         @Nullable List<TagTextLayout.GlyphQuad> quads,
         int symbol
      ) {
         this.font = font;
         this.text = text;
         this.x = x;
         this.end = end;
         this.scale = scale;
         this.color = color;
         this.underline = underline;
         this.strike = strike;
         this.quads = quads;
         this.symbol = symbol;
      }

      static TagTextLayout.TextSpan inter(Font font, String text, float x, float end, float scale, int color, boolean underline, boolean strike) {
         return new TagTextLayout.TextSpan(font, text, x, end, scale, color, underline, strike, null, 0);
      }

      static TagTextLayout.TextSpan glyphs(List<TagTextLayout.GlyphQuad> quads, float x, float end) {
         return new TagTextLayout.TextSpan(null, "", x, end, 1.0F, quads.isEmpty() ? -1 : (quads.getFirst()).color, false, false, quads, 0);
      }

      static TagTextLayout.TextSpan symbol(int symbol, float x, float end, int color) {
         return new TagTextLayout.TextSpan(null, "", x, end, 1.0F, color, false, false, null, symbol);
      }
   }

   private record OrderedSlice(TagTextLayout.CodepointCollector letters, int from, int to) implements OrderedText, TextProcessor.ReplacementSource {
      public boolean accept(CharacterVisitor visitor) {
         for (int index = this.from; index < this.to; index++) {
            if (!visitor.accept(index - this.from, this.letters.styles[index], this.letters.cps[index])) {
               return false;
            }
         }

         return true;
      }
   }

   private static final class CodepointCollector implements CharacterVisitor {
      int[] cps = new int[32];
      Style[] styles = new Style[32];
      int count;

      public boolean accept(int index, Style style, int codepoint) {
         if (!Character.isISOControl(codepoint) && Character.getType(codepoint) != 16) {
            if (this.count == this.cps.length) {
               this.cps = Arrays.copyOf(this.cps, this.count * 2);
               this.styles = Arrays.copyOf(this.styles, this.count * 2);
            }

            this.cps[this.count] = codepoint;
            this.styles[this.count++] = style;
            return true;
         } else {
            return true;
         }
      }
   }
}
