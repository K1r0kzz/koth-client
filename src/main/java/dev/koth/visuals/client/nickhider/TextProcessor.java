package dev.koth.visuals.client.nickhider;

import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.client.font.TextHandler.WidthRetriever;
import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Style;
import net.minecraft.text.TextColor;
import net.minecraft.text.TextVisitFactory;
import net.minecraft.text.StringVisitable.StyledVisitor;
import net.minecraft.text.StringVisitable.Visitor;
import dev.koth.visuals.annotations.Nullable;

public final class TextProcessor {
   private TextProcessor() {
   }

   public static OrderedText sequence(OrderedText orderedText) {
      return (!(orderedText instanceof TextProcessor.ReplacementSource) && orderedText != OrderedText.EMPTY && NickHiderManager.active() ? new TextProcessor.ReplacedOrderedText(orderedText) : orderedText);
   }

   public static StringVisitable text(StringVisitable text) {
      if (text instanceof TextProcessor.ReplacementSource) {
         return text;
      } else {
         ReplacementTable table = NickHiderManager.table();
         if (table == null) {
            return text;
         } else {
            MatchBuffer acquire = MatchBuffer.acquire();

            StringVisitable stringVisitable;
            try {
               TextVisitFactory.visitFormatted(text, Style.EMPTY, collector(acquire));
               if (acquire.run(table)) {
                  ArrayList<StringVisitable> styleds = new ArrayList<>();
                  StringBuilder builder = new StringBuilder();
                  Style style = null;

                  for (int i = 0; i < acquire.outLength; i++) {
                     Style textStyle = style(acquire, i);
                     if (style != null && !textStyle.equals(style)) {
                        styleds.add(StringVisitable.styled(builder.toString(), style));
                        builder.setLength(0);
                     }

                     style = textStyle;
                     builder.appendCodePoint(acquire.outCp[i]);
                  }

                  if (style != null) {
                     styleds.add(StringVisitable.styled(builder.toString(), style));
                  }

                  return new TextProcessor.ReplacedVisitable(StringVisitable.concat(styleds));
               }

               stringVisitable = text;
            } finally {
               acquire.release();
            }

            return stringVisitable;
         }
      }
   }

   public static float width(String text, WidthRetriever widthRetriever) {
      ReplacementTable table = NickHiderManager.table();
      MatchBuffer acquire = MatchBuffer.acquire();

      float width;
      try {
         TextVisitFactory.visitFormatted(text, Style.EMPTY, collector(acquire));
         width = width(acquire, table, widthRetriever);
      } finally {
         acquire.release();
      }

      return width;
   }

   public static float width(StringVisitable stringVisitable, WidthRetriever widthRetriever) {
      ReplacementTable table = NickHiderManager.table();
      MatchBuffer acquire = MatchBuffer.acquire();

      float width;
      try {
         TextVisitFactory.visitFormatted(stringVisitable, Style.EMPTY, collector(acquire));
         width = width(acquire, table, widthRetriever);
      } finally {
         acquire.release();
      }

      return width;
   }

   private static float width(MatchBuffer acquire, @Nullable ReplacementTable table, WidthRetriever widthRetriever) {
      float width = 0.0F;
      if (table != null && acquire.run(table)) {
         for (int i = 0; i < acquire.outLength; i++) {
            width += widthRetriever.getWidth(acquire.outCp[i], style(acquire, i));
         }
      } else {
         for (int j = 0; j < acquire.length; j++) {
            width += widthRetriever.getWidth(acquire.cps[j], (Style)acquire.styles[j]);
         }
      }

      return width;
   }

   public static boolean iterate(String text, Style style, CharacterVisitor visitor) {
      ReplacementTable table = NickHiderManager.table();
      if (table == null) {
         return TextVisitFactory.visitFormatted(text, style, visitor);
      } else {
         MatchBuffer acquire = MatchBuffer.acquire();

         boolean iterate;
         try {
            TextVisitFactory.visitFormatted(text, style, collector(acquire));
            iterate = acquire.run(table) ? emit(acquire, visitor) : replay(acquire, visitor);
         } finally {
            acquire.release();
         }

         return iterate;
      }
   }

   public static String plain(String name) {
      ReplacementTable table = NickHiderManager.table();
      if (table != null && !name.isEmpty()) {
         MatchBuffer acquire = MatchBuffer.acquire();

         String output;
         try {
            TextVisitFactory.visitFormatted(name, Style.EMPTY, collector(acquire));
            output = acquire.run(table) ? acquire.output() : name;
         } finally {
            acquire.release();
         }

         return output;
      } else {
         return name;
      }
   }

   static CharacterVisitor collector(MatchBuffer acquire) {
      return (index, style, codePoint) -> {
         acquire.add(index, codePoint, style, style.getColor());
         return true;
      };
   }

   private static Style style(MatchBuffer acquire, int outSrcIndex) {
      return paint((Style)acquire.styles[acquire.outSrc[outSrcIndex]], acquire.outPaint[outSrcIndex]);
   }

   static Style paint(Style style, @Nullable TextPaint paint) {
      if (paint == null) {
         return style;
      } else {
         Style withColor = paint.rgb() >= 0 ? style.withColor(TextColor.fromRgb(paint.rgb())) : style;
         if (paint.has(1) || paint.clears(1)) {
            withColor = withColor.withBold(paint.has(1));
         }

         if (paint.has(2) || paint.clears(2)) {
            withColor = withColor.withItalic(paint.has(2));
         }

         if (paint.has(4) || paint.clears(4)) {
            withColor = withColor.withUnderline(paint.has(4));
         }

         if (paint.has(8) || paint.clears(8)) {
            withColor = withColor.withStrikethrough(paint.has(8));
         }

         if (paint.has(16) || paint.clears(16)) {
            withColor = withColor.withObfuscated(paint.has(16));
         }

         return withColor;
      }
   }

   private static boolean replay(MatchBuffer acquire, CharacterVisitor visitor) {
      for (int i = 0; i < acquire.length; i++) {
         if (!visitor.accept(acquire.indices[i], (Style)acquire.styles[i], acquire.cps[i])) {
            return false;
         }
      }

      return true;
   }

   private static boolean emit(MatchBuffer acquire, CharacterVisitor visitor) {
      int run = 0;

      for (int i = 0; i < acquire.outLength; i++) {
         int indiceIndex = acquire.outSrc[i];
         run = i > 0 && acquire.outSrc[i - 1] == indiceIndex ? run + 1 : 0;
         if (!visitor.accept(acquire.indices[indiceIndex] + run, style(acquire, i), acquire.outCp[i])) {
            return false;
         }
      }

      return true;
   }

   private record ReplacedOrderedText(OrderedText inner) implements OrderedText, TextProcessor.ReplacementSource {
      public boolean accept(CharacterVisitor visitor) {
         ReplacementTable table = NickHiderManager.table();
         if (table == null) {
            return this.inner.accept(visitor);
         } else {
            MatchBuffer acquire = MatchBuffer.acquire();

            boolean emit;
            try {
               this.inner.accept(TextProcessor.collector(acquire));
               emit = acquire.run(table) ? TextProcessor.emit(acquire, visitor) : TextProcessor.replay(acquire, visitor);
            } finally {
               acquire.release();
            }

            return emit;
         }
      }
   }

   public interface ReplacementSource {
   }

   private record ReplacedVisitable(StringVisitable inner) implements StringVisitable, TextProcessor.ReplacementSource {
      public <T> Optional<T> visit(Visitor<T> visitor) {
         return this.inner.visit(visitor);
      }

      public <T> Optional<T> visit(StyledVisitor<T> visitor, Style style) {
         return this.inner.visit(visitor, style);
      }
   }
}
