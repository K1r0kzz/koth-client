package dev.koth.donut.finder;

/** One change for the fingerprint file: kind 1 puts {@code shot} for the chunk {@code key}, kind 2 deletes it. */
public record JournalEntry(byte kind, long key, int[][] shot) {
  public static final byte PUT = 1, DELETE = 2;
}
