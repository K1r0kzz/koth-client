package dev.koth.combatengine.client.utils.strings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Objects;

public final class SegmentedText implements CharSequence {
   private final String[] segments;
   private final int[] offsets;
   private final int length;

   private SegmentedText(String[] segments) {
      this.segments = (String[])segments.clone();
      this.offsets = new int[segments.length];
      int total = 0;

      for (int i = 0; i < segments.length; i++) {
         this.offsets[i] = total;
         total = Math.addExact(total, Objects.requireNonNull(segments[i], "segment").length());
      }

      this.length = total;
   }

   public static SegmentedText literal(String text) {
      Objects.requireNonNull(text, "text");
      return new SegmentedText(text.codePoints().mapToObj(c -> new String(Character.toChars(c))).toArray(String[]::new));
   }

   public static SegmentedText ofParts(String... segments) {
      return new SegmentedText(Objects.requireNonNull(segments, "segments"));
   }

   @Override
   public int length() {
      return this.length;
   }

   @Override
   public char charAt(int index) {
      Objects.checkIndex(index, this.length);

      for (int i = 0; i < this.segments.length; i++) {
         int end = this.offsets[i] + this.segments[i].length();
         if (index < end) {
            return this.segments[i].charAt(index - this.offsets[i]);
         }
      }

      throw new AssertionError("Validated index not covered by immutable segments");
   }

   public SegmentedText subSequence(int start, int end) {
      Objects.checkFromToIndex(start, end, this.length);
      ArrayList<String> parts = new ArrayList<>();

      for (int i = 0; i < this.segments.length; i++) {
         int segmentStart = this.offsets[i];
         int segmentEnd = segmentStart + this.segments[i].length();
         if (segmentEnd > start && segmentStart < end) {
            parts.add(this.segments[i].substring(Math.max(0, start - segmentStart), Math.min(this.segments[i].length(), end - segmentStart)));
         }
      }

      return new SegmentedText(parts.toArray(String[]::new));
   }

   @Override
   public String toString() {
      return String.join("", this.segments);
   }

   public boolean hasSameSegments(SegmentedText other) {
      return other != null && Arrays.equals((Object[])this.segments, (Object[])other.segments);
   }
}
