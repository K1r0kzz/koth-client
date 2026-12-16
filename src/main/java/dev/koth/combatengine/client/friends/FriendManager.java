package dev.koth.combatengine.client.friends;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class FriendManager {
   private final Map<String, String> friendsByName = new LinkedHashMap<>();

   public synchronized boolean add(String name) {
      String displayName = trimName(name);
      return displayName == null ? false : this.friendsByName.put(normalizeName(displayName), displayName) == null;
   }

   public synchronized boolean remove(String name) {
      String normalized = normalizeName(name);
      return normalized != null && this.friendsByName.remove(normalized) != null;
   }

   public synchronized boolean isFriend(String name) {
      return this.contains(name);
   }

   public synchronized boolean contains(String name) {
      String normalized = normalizeName(name);
      return normalized != null && this.friendsByName.containsKey(normalized);
   }

   public synchronized List<String> names() {
      return new ArrayList<>(this.friendsByName.values());
   }

   public synchronized void replaceAll(Collection<String> names) {
      this.friendsByName.clear();
      if (names != null) {
         for (String name : names) {
            this.add(name);
         }
      }
   }

   public synchronized void clear() {
      this.friendsByName.clear();
   }

   public synchronized int size() {
      return this.friendsByName.size();
   }

   private static String trimName(String name) {
      if (name == null) {
         return null;
      } else {
         String trimmed = name.trim();
         return trimmed.isEmpty() ? null : trimmed;
      }
   }

   private static String normalizeName(String name) {
      String trimmed = trimName(name);
      return trimmed == null ? null : trimmed.toLowerCase(Locale.ROOT);
   }
}
