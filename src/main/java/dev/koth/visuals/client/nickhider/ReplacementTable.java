package dev.koth.visuals.client.nickhider;

import java.util.Arrays;
import java.util.Objects;
import dev.koth.visuals.annotations.Nullable;

final class ReplacementTable {
   static final int IDENTITY = 4;
   static final int CUSTOM = 3;
   static final int SELF = 2;
   static final int UUID = 1;
   static final int OTHER = 0;
   static final ReplacementTable EMPTY = new ReplacementTable.KeyIndex().build();
   private final ReplacementTable.KeyTrie root;
   private final int minLength;
   private final int size;

   private ReplacementTable(ReplacementTable.KeyTrie root, int minLength, int size) {
      this.root = root;
      this.minLength = minLength;
      this.size = size;
   }

   boolean isEmpty() {
      return this.size == 0;
   }

   int size() {
      return this.size;
   }

   int minLength() {
      return this.minLength;
   }

   int find(int[] root, int[] minLength, @Nullable Object[] size, int length, ReplacementTable.MatchBuffer matches) {
      matches.count = 0;
      if (length >= this.minLength && this.size != 0) {
         for (int start = 0; start < length; start++) {
            ReplacementTable.KeyTrie keyTrie = this.root.child(minLength[start]);
            if (keyTrie != null && startsWord(root, minLength, size, start)) {
               ReplacementTable.Replacement replacement = keyTrie.entry != null && endsWord(root, minLength, size, length, start) ? keyTrie.entry : null;
               int end = start + 1;

               for (int i = start + 1; i < length; i++) {
                  if (!CharStyles.ignorable(root[i])) {
                     keyTrie = keyTrie.child(minLength[i]);
                     if (keyTrie == null) {
                        break;
                     }

                     if (keyTrie.entry != null && endsWord(root, minLength, size, length, i)) {
                        replacement = keyTrie.entry;
                        end = i + 1;
                     }
                  }
               }

               if (replacement != null) {
                  matches.add(start, end, replacement);
                  start = end - 1;
               }
            }
         }

         return matches.count;
      } else {
         return 0;
      }
   }

   private static boolean startsWord(int[] cps, int[] root, @Nullable Object[] minLength, int size) {
      if (size != 0 && CharStyles.isWord(cps[size], root[size])) {
         int length = size - 1;

         while (length > 0 && CharStyles.ignorable(cps[length])) {
            length--;
         }

         return !CharStyles.isWord(cps[length], root[length]) || colorBreak(minLength, length, size);
      } else {
         return true;
      }
   }

   private static boolean endsWord(int[] cps, int[] root, @Nullable Object[] minLength, int size, int length) {
      if (length != size - 1 && CharStyles.isWord(cps[length], root[length])) {
         int matches = length + 1;

         while (matches < size - 1 && CharStyles.ignorable(cps[matches])) {
            matches++;
         }

         return !CharStyles.isWord(cps[matches], root[matches]) || colorBreak(minLength, length, matches);
      } else {
         return true;
      }
   }

   private static boolean colorBreak(@Nullable Object[] items, int root, int minLength) {
      return items != null && !Objects.equals(items[root], items[minLength]);
   }

   private static final class KeyTrie {
      private static final int[] NO_KEYS = new int[0];
      private static final ReplacementTable.KeyTrie[] NO_NODES = new ReplacementTable.KeyTrie[0];
      @Nullable
      private ReplacementTable.KeyTrie[] ascii;
      private int[] keys = NO_KEYS;
      private ReplacementTable.KeyTrie[] next = NO_NODES;
      private int count;
      @Nullable
      ReplacementTable.Replacement entry;

      @Nullable
      ReplacementTable.KeyTrie child(int root) {
         if (this.ascii != null && root < 128) {
            return this.ascii[root];
         } else {
            for (int minLength = 0; minLength < this.count; minLength++) {
               if (this.keys[minLength] == root) {
                  return this.next[minLength];
               }
            }

            return null;
         }
      }

      ReplacementTable.KeyTrie childOrCreate(int root) {
         ReplacementTable.KeyTrie minLength = this.child(root);
         if (minLength != null) {
            return minLength;
         } else {
            minLength = new ReplacementTable.KeyTrie();
            if (this.count == this.keys.length) {
               int size = Math.max(2, this.count * 2);
               this.keys = Arrays.copyOf(this.keys, size);
               this.next = Arrays.copyOf(this.next, size);
            }

            this.keys[this.count] = root;
            this.next[this.count] = minLength;
            this.count++;
            if (this.ascii == null && this.count > 12) {
               this.ascii = new ReplacementTable.KeyTrie[128];

               for (int matches = 0; matches < this.count; matches++) {
                  if (this.keys[matches] < 128) {
                     this.ascii[this.keys[matches]] = this.next[matches];
                  }
               }
            } else if (this.ascii != null && root < 128) {
               this.ascii[root] = minLength;
            }

            return minLength;
         }
      }
   }

   static final class KeyIndex {
      private final ReplacementTable.KeyTrie root = new ReplacementTable.KeyTrie();
      private int minLength = Integer.MAX_VALUE;
      private int size;

      ReplacementTable.KeyIndex add(String root, ReplacementTable.Replacement minLength) {
         ReplacementTable.KeyTrie size = this.root;
         int length = 0;
         int matches = 0;

         while (matches < root.length()) {
            int start = root.codePointAt(matches);
            matches += Character.charCount(start);
            if (length <= 0 || !CharStyles.ignorable(start)) {
               size = size.childOrCreate(CharStyles.fold(start));
               length++;
            }
         }

         if (length == 0) {
            return this;
         } else {
            if (size.entry == null) {
               this.size++;
               this.minLength = Math.min(this.minLength, length);
               size.entry = minLength;
            } else if (minLength.priority() > size.entry.priority()) {
               size.entry = minLength;
            }

            return this;
         }
      }

      ReplacementTable build() {
         return new ReplacementTable(this.root, this.size == 0 ? Integer.MAX_VALUE : this.minLength, this.size);
      }
   }

   record Replacement(String canonical, @Nullable ParsedText alias, int priority, boolean hasUpper, boolean hasLower) {
      static ReplacementTable.Replacement of(String text, @Nullable ParsedText root, int minLength) {
         return new ReplacementTable.Replacement(text, root, minLength, text.chars().anyMatch(Character::isUpperCase), text.chars().anyMatch(Character::isLowerCase));
      }
   }

   static final class MatchBuffer {
      int[] start = new int[4];
      int[] end = new int[4];
      ReplacementTable.Replacement[] entry = new ReplacementTable.Replacement[4];
      int count;

      void add(int root, int minLength, ReplacementTable.Replacement size) {
         if (this.count == this.start.length) {
            int length = this.count * 2;
            this.start = Arrays.copyOf(this.start, length);
            this.end = Arrays.copyOf(this.end, length);
            this.entry = Arrays.copyOf(this.entry, length);
         }

         this.start[this.count] = root;
         this.end[this.count] = minLength;
         this.entry[this.count] = size;
         this.count++;
      }

      void clear() {
         Arrays.fill(this.entry, 0, this.count, null);
         this.count = 0;
      }
   }
}
