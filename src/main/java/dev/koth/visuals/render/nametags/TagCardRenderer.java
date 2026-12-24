package dev.koth.visuals.render.nametags;
import dev.koth.visuals.render.nametags.TagCardRenderer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.visuals.hud.animation.Easing;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.ColorUtil;
import dev.koth.visuals.render.FontManager;
import dev.koth.visuals.render.TextAlign;
import dev.koth.visuals.render.TextBaseline;
import dev.koth.visuals.gui.ThemePalette;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import dev.koth.visuals.annotations.Nullable;

public final class TagCardRenderer {
   public static final float NAME_SIZE = 9.0F;
   public static final float SCORE_SIZE = 7.0F;
   public static final float ITEM_SIZE = 8.0F;
   public static final int MAX_ROWS = 4;
   public static final float ITEM_NAME_MAX = 118.0F;
   private static final float LINE_H = 17.0F;
   private static final float LINE_R = 6.0F;
   private static final float CARD_H = 27.0F;
   private static final float CARD_R = 8.0F;
   private static final float INSET = 3.0F;
   private static final float PAD = 7.0F;
   private static final float BAR = 2.0F;
   private static final float HEART_SIZE = 7.5F;
   private static final float ITEM_H = 15.0F;
   private static final float ITEM_R = 5.5F;
   private static final float ROW_H = 12.0F;
   private static final float DOT_X = 7.5F;
   private static final float ITEM_TEXT_X = 13.5F;
   private static final int GOLD = -11654;
   private static final int LOW = -41852;
   private static final int EMBER = -30116;
   private static final int GHOST = -1711290648;

   private TagCardRenderer() {
   }

   public static float measure(TagCardRenderer.EntityCard tag) {
      boolean hasScore = tag.score != null;
      float height = hasScore ? 27.0F : 17.0F;
      float textOffset = textX(tag, height);
      float contentWidth = tag.name.width + heartsWidth(tag);
      if (hasScore) {
         contentWidth = Math.max(contentWidth, tag.score.width);
      }

      tag.height = height;
      tag.width = Math.max(height, textOffset + contentWidth + 7.0F);
      return tag.width;
   }

   public static float height(TagCardRenderer.EntityCard tag) {
      return tag.height;
   }

   public static void draw(Canvas canvas, TagCardRenderer.EntityCard tag, TagCardRenderer.Style style, float alpha) {
      boolean hasScore = tag.score != null;
      float width = tag.width;
      float height = tag.height;
      float radius = hasScore ? 8.0F : 6.0F;
      boolean minimal = style == TagCardRenderer.Style.MINIMAL;
      boolean singleHeart = tag.health == 1;
      canvas.push();
      canvas.translate(-width / 2.0F, -height);
      if (!minimal) {
         panel(canvas, width, height, radius, style, alpha);
      }

      if (tag.hurt > 0.01F) {
         float hurtSq = tag.hurt * tag.hurt;
         if (minimal) {
            canvas.glow(0.0F, 0.0F, width, height, radius, 12.0F, ColorUtil.withAlpha(ThemePalette.PINK, 0.16F * hurtSq));
         } else {
            canvas.glow(0.0F, 0.0F, width, height, radius, 12.0F, ColorUtil.withAlpha(ThemePalette.PINK, 0.2F * hurtSq));
            canvas.roundRectOutline(0.0F, 0.0F, width, height, radius, 1.0F, ColorUtil.withAlpha(-41852, 0.7F * hurtSq));
         }
      }

      float textOffset = textX(tag, height);
      float nameY = hasScore ? 9.5F : height / 2.0F - (singleHeart && !minimal ? 0.75F : 0.0F);
      if (tag.skin != null || tag.icon != null) {
         float faceSize = height - 6.0F;
         float faceRadius = (hasScore ? 8.0F : 6.0F) - 3.0F;
         if (tag.skin != null) {
            face(canvas, tag.skin, 3.0F, 3.0F, faceSize, faceRadius, minimal);
         } else {
            badge(canvas, tag.icon, 3.0F, 3.0F, faceSize, faceRadius, minimal);
         }
      }

      if (minimal) {
         tag.name.drawShadow(canvas, textOffset, nameY, 1.0F);
      }

      tag.name.draw(canvas, textOffset, nameY);
      if (hasScore) {
         float scoreY = 19.0F;
         if (minimal) {
            tag.score.drawShadow(canvas, textOffset, scoreY, 1.0F);
         }

         tag.score.draw(canvas, textOffset, scoreY);
      }

      if (tag.health == 2) {
         hearts(canvas, tag, textOffset + tag.name.width + 6.0F, nameY, minimal);
      } else if (singleHeart) {
         if (minimal) {
            healthUnder(canvas, tag, textOffset, nameY + FontManager.SEMIBOLD.capHeight * 9.0F / 2.0F + 3.0F, tag.name.width);
         } else {
            healthEdge(canvas, tag, width, height, radius);
         }
      }

      canvas.pop();
   }

   private static float textX(TagCardRenderer.EntityCard tag, float height) {
      if (tag.skin == null && tag.icon == null) {
         return 7.0F;
      } else {
         boolean hasScore = tag.score != null;
         return 3.0F + (height - 6.0F) + (hasScore ? 6 : 5);
      }
   }

   private static float heartsWidth(TagCardRenderer.EntityCard tag) {
      return tag.health != 2 ? 0.0F : 6.0F + FontManager.SEMIBOLD.width(ClientBridge.tagStyleHearts(tag.hearts), 7.5F, 0.0F) + 2.0F + FontManager.SEMIBOLD.width("♥", 7.5F, 0.0F);
   }

   private static void hearts(Canvas canvas, TagCardRenderer.EntityCard tag, float x, float y, boolean shadow) {
      String tagStyleHearts = ClientBridge.tagStyleHearts(tag.hearts);
      float textWidth = FontManager.SEMIBOLD.width(tagStyleHearts, 7.5F, 0.0F);
      int heartColor = tag.absorbing ? -11654 : (tag.low ? -41852 : ThemePalette.PINK);
      if (shadow) {
         canvas.textGlow(FontManager.SEMIBOLD, tagStyleHearts + " ♥", x, y + 0.5F, 7.5F, -1090519040, TextAlign.LEFT, TextBaseline.MIDDLE, 0.0F, 0.6F, 1.6F);
      }

      canvas.text(FontManager.SEMIBOLD, tagStyleHearts, x, y, 7.5F, ThemePalette.TEXT, TextAlign.LEFT, TextBaseline.MIDDLE);
      canvas.text(FontManager.SEMIBOLD, "♥", x + textWidth + 2.0F, y, 7.5F, heartColor, TextAlign.LEFT, TextBaseline.MIDDLE);
   }

   private static void healthEdge(Canvas canvas, TagCardRenderer.EntityCard tag, float width, float height, float radius) {
      float barY = height - 2.0F;
      canvas.pushClip(0.0F, 0.0F, width, height, radius);
      canvas.rect(0.0F, barY, width, 2.0F, 452984831);
      bar(canvas, tag, 0.0F, barY, width, 2.0F, 0.0F);
      canvas.popClip();
   }

   private static void healthUnder(Canvas canvas, TagCardRenderer.EntityCard tag, float x, float y, float width) {
      float barHeight = 1.6F;
      canvas.shadow(x, y, width, barHeight, barHeight / 2.0F, 3.0F, 0.0F, 0.0F, 0.5F, 1711276032);
      canvas.roundRect(x, y, width, barHeight, barHeight / 2.0F, 1090519039);
      bar(canvas, tag, x, y, width, barHeight, barHeight / 2.0F);
   }

   private static void bar(Canvas canvas, TagCardRenderer.EntityCard tag, float x, float y, float width, float height, float radius) {
      float barValue = ClientBridge.tagStyleClamp01(tag.bar);
      float ghostValue = ClientBridge.tagStyleClamp01(tag.ghost);
      if (ghostValue > barValue + 0.003F) {
         canvas.roundRect(x, y, width * ghostValue, height, radius, ClientBridge.themeTint(-1711290648));
      }

      if (barValue > 0.002F) {
         float filledWidth = Math.max(height, width * barValue);
         canvas.roundRectGradient(
            x, y, filledWidth, height, radius, 0.0F, tag.low ? ThemePalette.PINK : ThemePalette.INDIGO, tag.low ? -30116 : ThemePalette.MAGENTA
         );
         canvas.roundRectCorners(x, y, filledWidth, height, radius, 956301311, 956301311, 16777215, 16777215);
      }

      float goldValue = ClientBridge.tagStyleClamp01(tag.gold);
      if (goldValue > 0.003F) {
         float goldX = x + width * Math.min(barValue, 1.0F - goldValue);
         canvas.roundRect(goldX, y, width * goldValue, height, radius, -11654);
      }
   }

   private static void face(Canvas canvas, Identifier id, float x, float y, float size, float radius, boolean shadow) {
      canvas.shadow(x, y, size, size, radius, shadow ? 6.0F : 4.0F, 0.0F, 0.0F, 1.0F, shadow ? 1711276032 : 1073741824);
      if (!skin(canvas, id, x, y, size, radius)) {
         canvas.roundRectGradient(
            x, y, size, size, radius, 135.0F, ColorUtil.withAlpha(ThemePalette.INDIGO, 0.6F), ColorUtil.withAlpha(ThemePalette.MAGENTA, 0.5F)
         );
      }

      canvas.roundRectOutline(x, y, size, size, radius, 1.0F, 788529151);
   }

   private static void badge(Canvas canvas, String icon, float x, float y, float size, float radius, boolean shadow) {
      if (shadow) {
         canvas.shadow(x, y, size, size, radius, 6.0F, 0.0F, 0.0F, 1.0F, 1426063360);
      }

      canvas.roundRectGradient(
         x, y, size, size, radius, 135.0F, ColorUtil.withAlpha(ThemePalette.INDIGO, 0.62F), ColorUtil.withAlpha(ThemePalette.MAGENTA, 0.5F)
      );
      canvas.roundRectOutline(x, y, size, size, radius, 1.0F, 788529151);
      canvas.icon(icon, x + size / 2.0F, y + size / 2.0F, size * 0.62F, ThemePalette.TEXT);
   }

   private static boolean skin(Canvas canvas, Identifier id, float x, float y, float size, float radius) {
      try {
         AbstractTexture texture = MinecraftClient.getInstance().getTextureManager().getTexture(id);
         GpuTextureView glTextureView = texture.getGlTextureView();
         GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
         canvas.image(glTextureView, sampler, false, x, y, size, size, 0.125F, 0.125F, 0.25F, 0.25F, radius, -1);
         canvas.image(glTextureView, sampler, false, x, y, size, size, 0.625F, 0.125F, 0.75F, 0.25F, radius, -1);
         return true;
      } catch (IllegalStateException illegalStateException) {
         return false;
      }
   }

   public static float measure(TagCardRenderer.ItemCard itemCard) {
      if (single(itemCard)) {
         TagCardRenderer.ItemCard.Row row = itemCard.rows.getFirst();
         float amountWidth = row.amount.isEmpty() ? 0.0F : 4.5F + row.amountWidth();
         itemCard.height = 15.0F;
         itemCard.width = 13.5F + row.name.width + amountWidth + 7.0F;
         return itemCard.width;
      } else {
         float contentWidth = 0.0F;

         for (TagCardRenderer.ItemCard.Row row : itemCard.rows) {
            float amountWidth = row.amount.isEmpty() ? 0.0F : 10.0F + row.amountWidth();
            contentWidth = Math.max(contentWidth, row.name.width + amountWidth);
         }

         if (itemCard.more > 0) {
            contentWidth = Math.max(contentWidth, FontManager.MEDIUM.width(itemCard.moreText(), 7.0F, 0.0F));
         }

         itemCard.height = 9.0F + itemCard.rows.size() * 12.0F + (itemCard.more > 0 ? 11.0F : 0.0F);
         itemCard.width = Math.max(64.0F, 13.5F + contentWidth + 7.0F);
         return itemCard.width;
      }
   }

   public static float height(TagCardRenderer.ItemCard itemCard) {
      return itemCard.height;
   }

   public static void draw(Canvas canvas, TagCardRenderer.ItemCard itemCard, TagCardRenderer.Style style, float alpha, float time) {
      boolean minimal = style == TagCardRenderer.Style.MINIMAL;
      boolean singleRow = single(itemCard);
      float width = itemCard.width;
      float height = itemCard.height;
      float radius = singleRow ? 5.5F : 7.0F;
      boolean foil = false;

      for (TagCardRenderer.ItemCard.Row row : itemCard.rows) {
         foil |= row.foil;
      }

      canvas.push();
      canvas.translate(-width / 2.0F, -height);
      if (!minimal) {
         panel(canvas, width, height, radius, style, alpha);
         if (foil) {
            sheen(canvas, width, height, radius, time);
         }
      }

      float rowY = singleRow ? height / 2.0F : 10.5F;

      for (TagCardRenderer.ItemCard.Row row : itemCard.rows) {
         dot(canvas, 7.5F, rowY, row, minimal, time);
         if (minimal) {
            row.name.drawShadow(canvas, 13.5F, rowY, 1.0F);
         }

         row.name.draw(canvas, 13.5F, rowY);
         if (!row.amount.isEmpty()) {
            float amountSize = 7.5F;
            float amountX = singleRow ? 13.5F + row.name.width + 4.5F : width - 7.0F;
            TextAlign align = singleRow ? TextAlign.LEFT : TextAlign.RIGHT;
            if (minimal) {
               canvas.textGlow(FontManager.SEMIBOLD, row.amount, amountX, rowY + 0.5F, amountSize, -1090519040, align, TextBaseline.MIDDLE, 0.0F, 0.6F, 1.6F);
            }

            canvas.text(FontManager.SEMIBOLD, row.amount, amountX, rowY, amountSize, ThemePalette.TEXT_2, align, TextBaseline.MIDDLE);
         }

         rowY += 12.0F;
      }

      if (itemCard.more > 0) {
         float moreSize = 7.0F;
         rowY -= 0.5F;
         if (minimal) {
            canvas.textGlow(FontManager.MEDIUM, itemCard.moreText(), 13.5F, rowY + 0.5F, moreSize, -1090519040, TextAlign.LEFT, TextBaseline.MIDDLE, 0.0F, 0.6F, 1.6F);
         }

         canvas.text(FontManager.MEDIUM, itemCard.moreText(), 13.5F, rowY, moreSize, ThemePalette.TEXT_3, TextAlign.LEFT, TextBaseline.MIDDLE);
      }

      canvas.pop();
   }

   private static boolean single(TagCardRenderer.ItemCard itemCard) {
      return itemCard.rows.size() == 1 && itemCard.more == 0;
   }

   private static void dot(Canvas canvas, float x, float y, TagCardRenderer.ItemCard.Row row, boolean minimal, float time) {
      if (minimal) {
         canvas.softCircle(x, y, 2.5F, 4.0F, Integer.MIN_VALUE);
      }

      if (row.foil) {
         float pulse = 0.5F + 0.5F * (float)Math.sin(time * 2.2F);
         canvas.glowCircle(x, y, 2.2F, 5.0F, ColorUtil.withAlpha(ThemePalette.PURPLE, 0.35F + 0.25F * pulse));
      }

      canvas.circle(x, y, 2.1F, row.rarity);
      canvas.circle(x - 0.6F, y - 0.6F, 0.8F, 1509949439);
   }

   private static void sheen(Canvas canvas, float width, float height, float radius, float time) {
      canvas.roundRectOutlineGradient(
         0.0F, 0.0F, width, height, radius, 1.0F, 0.0F, ColorUtil.withAlpha(ThemePalette.PURPLE, 0.55F), ColorUtil.withAlpha(ThemePalette.PINK, 0.3F)
      );
      float progress = time % 3.2F / 1.2F;
      if (progress < 1.0F) {
         float sweepX = -16.0F + (width + 32.0F) * Easing.SINE_IN_OUT.apply(progress);
         canvas.pushClip(0.0F, 0.0F, width, height, radius);
         canvas.push();
         canvas.translate(sweepX, height / 2.0F);
         canvas.rotate(0.35F);
         canvas.glow(-5.0F, -height, 10.0F, height * 2.0F, 5.0F, 12.0F, ColorUtil.withAlpha(ClientBridge.themeTint(-1451777), 0.16F * (float)Math.sin(Math.PI * progress)));
         canvas.pop();
         canvas.popClip();
      }
   }

   private static void panel(Canvas canvas, float width, float height, float radius, TagCardRenderer.Style style, float alpha) {
      if (!(alpha <= 0.01F)) {
         canvas.shadow(0.0F, 0.0F, width, height, radius, 9.0F, 0.0F, 0.0F, 1.5F, ColorUtil.withAlpha(-16777216, 0.24F * alpha));
         if (style == TagCardRenderer.Style.GLASS) {
            canvas.glass(0.0F, 0.0F, width, height, radius, ColorUtil.withAlpha(ClientBridge.themeTint(-16119788), 0.62F), alpha, 1.15F, 0.012F);
         } else {
            canvas.roundRect(0.0F, 0.0F, width, height, radius, ColorUtil.withAlpha(ClientBridge.themeTint(-16053995), 0.86F * alpha));
         }

         canvas.roundRectCorners(0.0F, 0.0F, width, height, radius, ColorUtil.fade(352321535, alpha), ColorUtil.fade(184549375, alpha), 16777215, 16777215);
         canvas.roundRectOutlineGradient(0.0F, 0.0F, width, height, radius, 1.0F, 90.0F, ColorUtil.fade(654311423, alpha), ColorUtil.fade(150994943, alpha));
      }
   }

   public static enum Style {
      GLASS,
      SOLID,
      MINIMAL;
   }

   public static final class ItemCard {
      public final List<TagCardRenderer.ItemCard.Row> rows = new ArrayList<>(4);
      public int more;
      float width;
      float height;
      private int moreCount = -1;
      private String moreText = "";

      String moreText() {
         if (this.moreCount != this.more) {
            this.moreCount = this.more;
            this.moreText = "+" + this.more + " more";
         }

         return this.moreText;
      }

      public static final class Row {
         public TagTextLayout name;
         public String amount = "";
         public int rarity = -4936494;
         public boolean foil;
         private float amountWidth = -1.0F;

         float amountWidth() {
            if (this.amountWidth < 0.0F) {
               this.amountWidth = this.amount.isEmpty() ? 0.0F : FontManager.SEMIBOLD.width(this.amount, 7.5F, 0.0F);
            }

            return this.amountWidth;
         }
      }
   }

   public static final class EntityCard {
      public TagTextLayout name;
      @Nullable
      public TagTextLayout score;
      @Nullable
      public Identifier skin;
      @Nullable
      public String icon;
      public int health;
      public float bar;
      public float ghost;
      public float gold;
      public float hearts;
      public boolean absorbing;
      public float hurt;
      public boolean low;
      float width;
      float height;

      public float width() {
         return this.width;
      }
   }
}
