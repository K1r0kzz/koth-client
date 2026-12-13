package dev.koth.addon.fx.config;

import dev.koth.module.KothRuntimeModules;

/** KothVisuals friends, answered from KOTH's friend list. */
public final class FriendStore {
   private static final FriendStore INSTANCE = new FriendStore();
   private FriendStore() {}
   public static FriendStore getInstance() { return INSTANCE; }
   public boolean isFriend(String name) {
      return name != null && KothRuntimeModules.friends().stream().anyMatch(friend -> friend.equalsIgnoreCase(name));
   }
}
