package dev.koth.visuals.client.nickhider;

import java.util.ArrayDeque;
import java.util.Arrays;
import dev.koth.visuals.annotations.Nullable;

final class MatchBuffer {
   private static final int INITIAL = 64;
   private static final int KEEP = 4096;
   private static final int AS_IS = 0;
   private static final int UPPER = 1;
   private static final int LOWER = 2;
   private static final ThreadLocal<ArrayDeque<MatchBuffer>> POOL = ThreadLocal.withInitial(ArrayDeque::new);
   int[] cps = new int[INITIAL];
   int[] indices = new int[INITIAL];
   Object[] styles = new Object[INITIAL];
   private Object[] colors = new Object[INITIAL];
   private int[] folded = new int[INITIAL];
   private boolean colored;
   int length;
   private final ReplacementTable.MatchBuffer matches = new ReplacementTable.MatchBuffer();
   int[] outCp = new int[INITIAL];
   int[] outSrc = new int[INITIAL];
   TextPaint[] outPaint = new TextPaint[INITIAL];
   int outLength;

   static MatchBuffer acquire() {
      MatchBuffer buffer = POOL.get().poll();
      return buffer != null ? buffer : new MatchBuffer();
   }

   void release() {
      Arrays.fill(this.styles, 0, this.length, null);
      Arrays.fill(this.colors, 0, this.length, null);
      Arrays.fill(this.outPaint, 0, this.outLength, null);
      this.matches.clear();
      this.length = 0;
      this.outLength = 0;
      this.colored = false;
      if (this.cps.length <= KEEP && this.outCp.length <= KEEP) {
         ArrayDeque pool = POOL.get();
         if (pool.size() < 8) {
            pool.push(this);
         }
      }
   }

   void add(int index, int codePoint, @Nullable Object item, @Nullable Object color) {
      if (this.length == this.cps.length) {
         int length = this.length * 2;
         this.cps = Arrays.copyOf(this.cps, length);
         this.indices = Arrays.copyOf(this.indices, length);
         this.styles = Arrays.copyOf(this.styles, length);
         this.colors = Arrays.copyOf(this.colors, length);
         this.folded = Arrays.copyOf(this.folded, length);
      }

      this.cps[this.length] = codePoint;
      this.indices[this.length] = index;
      this.styles[this.length] = item;
      this.colors[this.length] = color;
      this.folded[this.length] = CharStyles.fold(codePoint);
      this.colored |= color != null;
      this.length++;
   }

   boolean run(ReplacementTable table) {
      if (this.length < table.minLength()) {
         return false;
      } else {
         table.find(this.cps, this.folded, this.colored ? this.colors : null, this.length, this.matches);
         boolean run = false;

         for (int i = 0; i < this.matches.count; i++) {
            run |= this.matches.entry[i].alias() != null;
         }

         if (run) {
            this.layout();
         }

         return run;
      }
   }

   private void layout() {
      this.outLength = 0;
      int startIndex = 0;
      int src = 0;

      while (src < this.length) {
         if (startIndex < this.matches.count && this.matches.start[startIndex] == src) {
            int end = this.matches.end[startIndex];
            ReplacementTable.Replacement replacement = this.matches.entry[startIndex++];
            if (replacement.alias() == null) {
               for (int i = src; i < end; i++) {
                  this.put(this.cps[i], i, null);
               }
            } else {
               this.alias(replacement, replacement.alias(), src, end);
            }

            src = end;
         } else {
            this.put(this.cps[src], src, null);
            src++;
         }
      }
   }

   private void alias(ReplacementTable.Replacement replacement, ParsedText alias, int src, int end) {
      int variant = this.variant(src, end);
      int letterCase = variant == 1 ? 0 : this.letterCase(replacement, src, end);
      int length = alias.length();
      int deltaEnd = end - src;

      for (int i = 0; i < length; i++) {
         int codePoint = alias.codepoints[i];
         if (letterCase == 1) {
            codePoint = Character.toUpperCase(codePoint);
         } else if (letterCase == 2) {
            codePoint = Character.toLowerCase(codePoint);
         }

         this.put(CharStyles.restyle(codePoint, variant), src + (int)((long)i * deltaEnd / length), alias.paint(i));
      }
   }

   private int variant(int src, int end) {
      int count = 0;
      int variantCount = 0;
      int otherCount = 0;

      for (int i = src; i < end; i++) {
         if (!CharStyles.ignorable(this.cps[i])) {
            otherCount++;
            switch (CharStyles.variant(this.cps[i])) {
               case 1:
                  count++;
                  break;
               case 2:
                  variantCount++;
            }
         }
      }

      return count * 2 > otherCount ? 1 : (variantCount * 2 > otherCount ? 2 : 0);
   }

   private int letterCase(ReplacementTable.Replacement replacement, int src, int end) {
      boolean hasUpper = false;
      boolean hasLower = false;

      for (int i = src; i < end; i++) {
         int plain = CharStyles.plain(this.cps[i]);
         hasUpper |= Character.isUpperCase(plain);
         hasLower |= Character.isLowerCase(plain);
      }

      if (hasUpper && !hasLower && replacement.hasLower()) {
         return 1;
      } else {
         return hasLower && !hasUpper && replacement.hasUpper() ? 2 : 0;
      }
   }

   private void put(int codePoint, int src, @Nullable TextPaint paint) {
      if (this.outLength == this.outCp.length) {
         int outLength = this.outLength * 2;
         this.outCp = Arrays.copyOf(this.outCp, outLength);
         this.outSrc = Arrays.copyOf(this.outSrc, outLength);
         this.outPaint = Arrays.copyOf(this.outPaint, outLength);
      }

      this.outCp[this.outLength] = codePoint;
      this.outSrc[this.outLength] = src;
      this.outPaint[this.outLength] = paint;
      this.outLength++;
   }

   String output() {
      return new String(this.outCp, 0, this.outLength);
   }

   String input() {
      return new String(this.cps, 0, this.length);
   }
}
