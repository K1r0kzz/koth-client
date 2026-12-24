package dev.koth.visuals.client.nickhider;

import com.mojang.authlib.GameProfile;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.setting.PairListSetting;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.component.type.ProfileComponent;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.player.NickHider;
public final class NickHiderManager {
   static final String DEFAULT_NICKNAME = "KOTH";
   static final String DEFAULT_OTHERS = "Player";
   private static final String FAKE_UUID = "00000000-0000-0000-0000-000000000000";
   private static final Pattern PLAYER_NAME = Pattern.compile("[.*!~+\\-]?[A-Za-z0-9_]{2,16}|[.*!~+\\-][A-Za-z0-9_][A-Za-z0-9_ ]{0,14}[A-Za-z0-9_]");
   private static final int MAX_SEEN = 4096;
   private static volatile boolean enabled;
   private static volatile NickHiderManager.State state = NickHiderManager.State.OFF;
   private static volatile boolean dirty = true;
   private static volatile int generation;
   private static final Map<UUID, NickHiderManager.SeenPlayer> SEEN = new LinkedHashMap<>();
   private static final Set<UUID> OTHER_IDS = ConcurrentHashMap.newKeySet();
   private static final Map<String, Integer> OTHER_NAMES = new ConcurrentHashMap<>();
   private static int nextNumber = 1;
   private static int chatKey;

   private NickHiderManager() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(NickHiderManager::tick);
   }

   public static void setEnabled(boolean otherEnabled) {
      enabled = otherEnabled;
      dirty = true;
      generation++;
   }

   public static boolean active() {
      return enabled && current().table != null;
   }

   @Nullable
   static ReplacementTable table() {
      return enabled ? current().table : null;
   }

   public static int generation() {
      if (enabled) {
         current();
      }

      return generation;
   }

   public static void meet(@Nullable GameProfile profile) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (profile != null && client != null && isRealPlayer(profile) && !isSelf(client, profile)) {
         remember(profile);
         if (hidesOthers()) {
            dirty = true;
         }
      }
   }

   public static void playersChanged() {
      if (hidesOthers()) {
         dirty = true;
      }
   }

   private static boolean hidesOthers() {
      return enabled && ModuleManager.NICK_HIDER.hideOthers.enabled();
   }

   public static List<String> knownNames() {
      TreeSet names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
      MinecraftClient client = MinecraftClient.getInstance();
      ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
      if (networkHandler != null) {
         for (PlayerListEntry playerListEntry : networkHandler.getPlayerList()) {
            if (isRealPlayer(playerListEntry.getProfile())) {
               names.add(playerListEntry.getProfile().name());
            }
         }
      }

      for (NickHiderManager.SeenPlayer seenPlayer : SEEN.values()) {
         names.add(seenPlayer.name());
      }

      return new ArrayList<>(names);
   }

   public static boolean hideSkin(@Nullable GameProfile profile) {
      return profile != null && hideSkin(profile.id(), profile.name());
   }

   public static boolean hideSkin(ProfileComponent profileComponent) {
      GameProfile gameProfile = profileComponent.getGameProfile();
      return hideSkin(gameProfile.id(), profileComponent.getName().orElse(gameProfile.name()));
   }

   private static boolean hideSkin(@Nullable UUID id, @Nullable String name) {
      if (!enabled) {
         return false;
      } else {
         NickHiderManager.State state = current();
         return state.isSelf(id, name) ? state.hideOwnSkin : state.hideOthersSkins && state.isOther(id, name);
      }
   }

   private static NickHiderManager.State current() {
      NickHiderManager.State currentState = state;
      if (dirty || currentState.stale()) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client != null && client.isOnThread()) {
            currentState = rebuild(client);
         }
      }

      return currentState;
   }

   private static void tick(MinecraftClient client) {
      int key = enabled ? current().chatKey : 0;
      if (key != chatKey) {
         chatKey = key;
         client.inGameHud.getChatHud().reset();
      }
   }

   private static NickHiderManager.State rebuild(MinecraftClient client) {
      dirty = false;
      if (!enabled) {
         state = NickHiderManager.State.OFF;
         return state;
      } else {
         NickHider nickHider = ModuleManager.NICK_HIDER;
         ClientPlayerEntity player = client.player;
         ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
         HashSet<UUID> selfIds = new HashSet<>();
         HashSet<String> selfNames = new HashSet<>();
         selfIds.add(client.getSession().getUuidOrNull());
         selfNames.add(client.getSession().getUsername());
         if (networkHandler != null) {
            GameProfile profile = networkHandler.getProfile();
            selfIds.add(profile.id());
            selfNames.add(profile.name());
         }

         if (player != null) {
            selfIds.add(player.getGameProfile().id());
            selfNames.add(player.getGameProfile().name());
         }

         if (networkHandler != null) {
            for (PlayerListEntry playerListEntry : networkHandler.getPlayerList()) {
               if (!selfIds.contains(playerListEntry.getProfile().id()) && isRealPlayer(playerListEntry.getProfile())) {
                  remember(playerListEntry.getProfile());
               }
            }
         }

         if (client.world != null) {
            for (AbstractClientPlayerEntity abstractClientPlayerEntity : client.world.getPlayers()) {
               if (!selfIds.contains(abstractClientPlayerEntity.getUuid()) && isRealPlayer(abstractClientPlayerEntity.getGameProfile())) {
                  remember(abstractClientPlayerEntity.getGameProfile());
               }
            }
         }

         ReplacementTable.KeyIndex keyIndex = new ReplacementTable.KeyIndex();
         int count = 0;

         for (PairListSetting.NamePair pair : nickHider.customNames.get()) {
            String from = pair.from().strip();
            ParsedText to = ParsedText.parse(pair.to());
            if (from.length() >= 2 && !to.isEmpty() && !to.visible.isBlank()) {
               keyIndex.add(from, ReplacementTable.Replacement.of(from, to, 3));
               keyIndex.add(to.visible, ReplacementTable.Replacement.of(to.visible, null, 4));
               count++;
            }
         }

         if (nickHider.hideOwn.enabled()) {
            ParsedText ownNickname = nickname(nickHider.nickname.get(), "KOTH");

            for (String selfName : selfNames) {
               if (selfName != null && selfName.length() >= 2) {
                  keyIndex.add(selfName, ReplacementTable.Replacement.of(selfName, ownNickname, 2));
                  count++;
               }
            }

            for (String extra : nickHider.alsoHide.get().split("[,;\\n]")) {
               String extraName = extra.strip();
               if (extraName.length() >= 2) {
                  keyIndex.add(extraName, ReplacementTable.Replacement.of(extraName, ownNickname, 2));
                  count++;
               }
            }

            for (UUID selfId : selfIds) {
               count += uuid(keyIndex, selfId);
            }

            keyIndex.add(ownNickname.visible, ReplacementTable.Replacement.of(ownNickname.visible, null, 4));
         }

         if (nickHider.hideOthers.enabled()) {
            String othersName = nickname(nickHider.othersName.get(), "Player").raw.strip();

            for (var entry : SEEN.entrySet()) {
               NickHiderManager.SeenPlayer seenPlayer = entry.getValue();
               String seenName = seenPlayer.name();
               if (!selfIds.contains(entry.getKey()) && !selfNames.contains(seenName)) {
                  ParsedText standInText = seenPlayer.standIn(othersName);
                  keyIndex.add(seenName, ReplacementTable.Replacement.of(seenName, standInText, 0));
                  keyIndex.add(standInText.visible, ReplacementTable.Replacement.of(standInText.visible, null, 4));
                  count += 1 + uuid(keyIndex, entry.getKey(), seenPlayer);
               }
            }
         }

         HashSet<String> lowerNames = new HashSet<>();

         for (String name : selfNames) {
            if (name != null) {
               lowerNames.add(name.toLowerCase(Locale.ROOT));
            }
         }

         generation++;
         state = new NickHiderManager.State(count > 0 ? keyIndex.build() : null, nickHider, player, networkHandler, selfIds, lowerNames);
         return state;
      }
   }

   private static void remember(GameProfile profile) {
      NickHiderManager.SeenPlayer seenPlayer = SEEN.get(profile.id());
      if (seenPlayer == null) {
         if (SEEN.size() >= 4096) {
            Iterator iterator = SEEN.entrySet().iterator();
            Entry entry = (Entry)iterator.next();
            iterator.remove();
            OTHER_IDS.remove(entry.getKey());
            forgetName(((NickHiderManager.SeenPlayer)entry.getValue()).name());
         }

         SEEN.put(profile.id(), new NickHiderManager.SeenPlayer(profile.name(), nextNumber++));
         OTHER_IDS.add(profile.id());
         OTHER_NAMES.merge(profile.name().toLowerCase(Locale.ROOT), 1, Integer::sum);
      } else if (!seenPlayer.name().equals(profile.name())) {
         SEEN.put(profile.id(), new NickHiderManager.SeenPlayer(profile.name(), seenPlayer.number()));
         forgetName(seenPlayer.name());
         OTHER_NAMES.merge(profile.name().toLowerCase(Locale.ROOT), 1, Integer::sum);
      }
   }

   private static void forgetName(String name) {
      OTHER_NAMES.computeIfPresent(name.toLowerCase(Locale.ROOT), (text, count) -> count > 1 ? count - 1 : null);
   }

   private static boolean isSelf(MinecraftClient client, GameProfile profile) {
      UUID id = profile.id();
      ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
      return id.equals(client.getSession().getUuidOrNull())
         || networkHandler != null && id.equals(networkHandler.getProfile().id())
         || client.player != null && id.equals(client.player.getUuid());
   }

   private static ParsedText nickname(String text, String fallback) {
      ParsedText parsedText = ParsedText.parse(text);
      return !parsedText.isEmpty() && !parsedText.visible.isBlank() ? parsedText : ParsedText.parse(fallback);
   }

   private static int uuid(ReplacementTable.KeyIndex keyIndex, @Nullable UUID selfId) {
      return uuid(keyIndex, selfId, null);
   }

   private static int uuid(ReplacementTable.KeyIndex keyIndex, @Nullable UUID uuid, @Nullable NickHiderManager.SeenPlayer seenPlayer) {
      if (uuid != null && (uuid.getMostSignificantBits() != 0L || uuid.getLeastSignificantBits() != 0L)) {
         String dashed = seenPlayer != null && seenPlayer.dashed != null ? seenPlayer.dashed : uuid.toString();
         String compact = seenPlayer != null && seenPlayer.compact != null ? seenPlayer.compact : dashed.replace("-", "");
         if (seenPlayer != null) {
            seenPlayer.dashed = dashed;
            seenPlayer.compact = compact;
         }

         keyIndex.add(dashed, ReplacementTable.Replacement.of(dashed, ParsedText.plain("00000000-0000-0000-0000-000000000000"), 1));
         keyIndex.add(compact, ReplacementTable.Replacement.of(compact, ParsedText.plain("00000000-0000-0000-0000-000000000000".replace("-", "")), 1));
         return 2;
      } else {
         return 0;
      }
   }

   public static boolean isRealPlayer(@Nullable GameProfile profile) {
      return profile != null && profile.id() != null && profile.id().version() != 2 && profile.name() != null && PLAYER_NAME.matcher(profile.name()).matches();
   }

   public static void devMeet(UUID uuid, String name) {
      if (!SEEN.containsKey(uuid)) {
         SEEN.put(uuid, new NickHiderManager.SeenPlayer(name, nextNumber++));
         OTHER_IDS.add(uuid);
         OTHER_NAMES.merge(name.toLowerCase(Locale.ROOT), 1, Integer::sum);
      }

      dirty = true;
   }

   private static final class State {
      static final NickHiderManager.State OFF = new NickHiderManager.State();
      @Nullable
      final ReplacementTable table;
      final boolean hideOwnSkin;
      final boolean hideOthersSkins;
      final int chatKey;
      @Nullable
      private final Object[] values;
      @Nullable
      private final Object player;
      @Nullable
      private final Object connection;
      private final Set<UUID> selfIds;
      private final Set<String> selfNames;

      private State() {
         this.table = null;
         this.hideOwnSkin = false;
         this.hideOthersSkins = false;
         this.chatKey = 0;
         this.values = null;
         this.player = null;
         this.connection = null;
         this.selfIds = Set.of();
         this.selfNames = Set.of();
      }

      State(@Nullable ReplacementTable table, NickHider nickHider, @Nullable Object item, @Nullable Object connection, Set<UUID> selfIds, Set<String> selfNames) {
         this.table = table;
         this.values = values(nickHider);
         this.hideOwnSkin = nickHider.hideOwnSkin.enabled();
         this.hideOthersSkins = nickHider.hideOthersSkins.enabled();
         this.chatKey = Objects.hash(
            true, nickHider.hideOwn.get(), nickHider.nickname.get(), nickHider.alsoHide.get(), nickHider.hideOthers.get(), nickHider.othersName.get(), nickHider.customNames.get()
         );
         this.player = item;
         this.connection = connection;
         this.selfIds = selfIds;
         this.selfNames = selfNames;
      }

      private static Object[] values(NickHider nickHider) {
         return new Object[]{
            nickHider.hideOwn.get(),
            nickHider.nickname.get(),
            nickHider.alsoHide.get(),
            nickHider.hideOwnSkin.get(),
            nickHider.hideOthers.get(),
            nickHider.othersName.get(),
            nickHider.hideOthersSkins.get(),
            nickHider.customNames.get()
         };
      }

      boolean stale() {
         if (this.values == null) {
            return NickHiderManager.enabled;
         } else {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.player == this.player && client.getNetworkHandler() == this.connection) {
               NickHider nickHider = ModuleManager.NICK_HIDER;
               Object[] cachedValues = this.values;
               return nickHider.hideOwn.get() != cachedValues[0]
                  || nickHider.nickname.get() != cachedValues[1]
                  || nickHider.alsoHide.get() != cachedValues[2]
                  || nickHider.hideOwnSkin.get() != cachedValues[3]
                  || nickHider.hideOthers.get() != cachedValues[4]
                  || nickHider.othersName.get() != cachedValues[5]
                  || nickHider.hideOthersSkins.get() != cachedValues[6]
                  || nickHider.customNames.get() != cachedValues[7];
            } else {
               return true;
            }
         }
      }

      boolean isSelf(@Nullable UUID id, @Nullable String name) {
         return id != null && this.selfIds.contains(id) || name != null && this.selfNames.contains(name.toLowerCase(Locale.ROOT));
      }

      boolean isOther(@Nullable UUID id, @Nullable String name) {
         return id != null && NickHiderManager.OTHER_IDS.contains(id)
            || name != null && NickHiderManager.OTHER_NAMES.containsKey(name.toLowerCase(Locale.ROOT));
      }
   }

   private static final class SeenPlayer {
      final String name;
      final int number;
      @Nullable
      private String standInFor;
      @Nullable
      private ParsedText standIn;
      @Nullable
      private String dashed;
      @Nullable
      private String compact;

      SeenPlayer(String name, int seen) {
         this.name = name;
         this.number = seen;
      }

      String name() {
         return this.name;
      }

      int number() {
         return this.number;
      }

      ParsedText standIn(String name) {
         if (this.standIn == null || !name.equals(this.standInFor)) {
            this.standIn = ParsedText.parse(name + " " + this.number);
            this.standInFor = name;
         }

         return this.standIn;
      }
   }
}
