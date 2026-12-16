package dev.koth.engine.categories.misc;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.FriendNameStore;
import dev.koth.engine.config.StringBase;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.ProtectTexts;
import dev.koth.engine.utils.YouUtils;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.MutableText;
import net.minecraft.text.PlainTextContent;
import net.minecraft.text.Text;
import net.minecraft.text.TextContent;
import net.minecraft.text.TranslatableTextContent;

public class NameProtect extends Module {
   private final BooleanSetting booleanBase;
   private final Map<String, Integer> hideFriendMap;
   private final BooleanSetting hideFriends;
   private int hideFriendValue;
   private final StringBase stringBase = new StringBase("Alias", "Name to show instead of yours", "You");
   private long lastNanoTime;
   public static final String FRIEND = "Friend";
   public static final String PLAYER = "Player";
   private volatile ProtectTexts profileGame;
   private int hideFriendValueFriend;

   private static TextContent getKothFallback(TextContent kothFallback, String kothFallbackText, String builderText, ProtectTexts protectTexts) {
      if (kothFallback instanceof PlainTextContent plainTextContent) {
         String nameProtectText = plainTextContent.string();
         String formatText2 = formatText(nameProtectText, kothFallbackText, builderText, protectTexts);
         return (TextContent)(formatText2.equals(nameProtectText) ? kothFallback : PlainTextContent.of(formatText2));
      } else if (kothFallback instanceof TranslatableTextContent translatableTextContent) {
         Object[] kothArgs = translatableTextContent.getArgs();
         if (kothArgs != null && kothArgs.length != 0) {
            Object[] objs = null;

            for (int i = 0; i < kothArgs.length; i++) {
               Object obj = kothArgs[i];
               Object obj2 = obj;
               if (obj instanceof Text text) {
                  obj2 = getStyleSiblings(text, kothFallbackText, builderText, protectTexts);
               } else if (obj instanceof String kothFallbackText4) {
                  obj2 = formatText(kothFallbackText4, kothFallbackText, builderText, protectTexts);
               }

               if (obj2 != obj) {
                  if (objs == null) {
                     objs = (Object[])kothArgs.clone();
                  }

                  objs[i] = obj2;
               }
            }

            return (TextContent)(objs == null
               ? kothFallback
               : new TranslatableTextContent(translatableTextContent.getKey(), translatableTextContent.getFallback(), objs));
         } else {
            return kothFallback;
         }
      } else {
         return kothFallback;
      }
   }

   public static boolean canFlag(String nameProtectText) {
      return YouUtils.canFlag(nameProtectText, getUsername());
   }

   public static String getString(String stringText) {
      NameProtect nameProtect = getNameProtect();
      if (nameProtect != null && nameProtect.isEnabled()) {
         String username = getUsername();
         if (YouUtils.canFlag(stringText, username)) {
            return nameProtect.formatYouBase();
         } else {
            String formatText = nameProtect.getHideFriend().formatText(stringText);
            return formatText != null ? formatText : stringText;
         }
      } else {
         return stringText;
      }
   }

   public static boolean isFlag() {
      NameProtect nameProtect = getNameProtect();
      return nameProtect != null && nameProtect.isEnabled() && nameProtect.getBase() != 0;
   }

   public NameProtect() {
      super("Name Protect", IconsPngType.MISC);
      this.booleanBase = new BooleanSetting("Hide Others", "Also hide other players' names. They show as Player1, Player2...", false);
      this.hideFriends = new BooleanSetting("Hide Friends", "Also hide your friends' names. They show as Friend1, Friend2...", false);
      this.profileGame = ProtectTexts.INSTANCE;
      this.hideFriendValueFriend = -1;
      this.hideFriendValue = -1;
      this.hideFriendMap = new HashMap<>();
      this.addSettings(new ConfigSetting[]{this.stringBase, this.booleanBase, this.hideFriends});
   }

   public String formatYouBase() {
      String youText = this.stringBase.getCurrentText();
      return youText != null && !youText.isEmpty() ? youText : "You";
   }

   public static Text getDisplayName(Text displayName) {
      if (displayName == null) {
         return displayName;
      } else {
         NameProtect nameProtect = getNameProtect();
         if (nameProtect != null && nameProtect.isEnabled()) {
            String username = getUsername();
            ProtectTexts hideFriend = nameProtect.getHideFriend();
            return username == null && hideFriend.isFlag() ? displayName : getStyleSiblings(displayName, username, nameProtect.formatYouBase(), hideFriend);
         } else {
            return displayName;
         }
      }
   }

   public static boolean isFlag5() {
      NameProtect nameProtect = getNameProtect();
      return nameProtect != null && nameProtect.isEnabled();
   }

   private ProtectTexts getProfileGame(MinecraftClient client, int profileGameValue) {
      String username = getUsername();
      List<String> linkedHash = FriendNameStore.getFriendNames();
      HashSet hashSet = new HashSet();

      for (String profileGameText : linkedHash) {
         hashSet.add(profileGameText.toLowerCase(Locale.ROOT));
      }

      ProtectTexts.Builder builder = new ProtectTexts.Builder();
      if ((profileGameValue & 2) != 0) {
         for (int i = 0; i < linkedHash.size(); i++) {
            String youText = linkedHash.get(i);
            if (!YouUtils.canFlag(youText, username)) {
               builder.put(youText, "Friend" + (i + 1));
            }
         }
      }

      if ((profileGameValue & 1) != 0) {
         ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
         if (networkHandler != null) {
            for (PlayerListEntry playerListEntry : networkHandler.getPlayerList()) {
               if (playerListEntry != null && playerListEntry.getProfile() != null) {
                  this.handleHideFriend(builder, playerListEntry.getProfile().name(), username, hashSet);
               }
            }
         }

         if (client.world != null) {
            for (AbstractClientPlayerEntity abstractClientPlayerEntity : client.world.getPlayers()) {
               if (abstractClientPlayerEntity != null && abstractClientPlayerEntity.getGameProfile() != null) {
                  this.handleHideFriend(builder, abstractClientPlayerEntity.getGameProfile().name(), username, hashSet);
               }
            }
         }
      }

      return builder.build();
   }

   public static String getUsername() {
      try {
         MinecraftClient instance = MinecraftClient.getInstance();
         if (instance != null && instance.getSession() != null) {
            String username = instance.getSession().getUsername();
            return username != null && !username.isEmpty() ? username : null;
         } else {
            return null;
         }
      } catch (Exception var2) {
         return null;
      }
   }

   private static NameProtect getNameProtect() {
      return (NameProtect)ModuleRegistry.getModule(NameProtect.class);
   }

   ProtectTexts getHideFriend() {
      int hideFriendValue = this.getBase();
      if (hideFriendValue == 0) {
         return ProtectTexts.INSTANCE;
      } else {
         MinecraftClient instance = MinecraftClient.getInstance();
         if (instance != null && instance.isOnThread()) {
            long nanoTime = System.nanoTime();
            int playersNetwork = getPlayersNetwork(instance);
            if (hideFriendValue != this.hideFriendValueFriend || playersNetwork != this.hideFriendValue || nanoTime - this.lastNanoTime >= 500000000L) {
               this.hideFriendValueFriend = hideFriendValue;
               this.hideFriendValue = playersNetwork;
               this.lastNanoTime = nanoTime;
               this.profileGame = this.getProfileGame(instance, hideFriendValue);
            }
         }

         return this.profileGame;
      }
   }

   public static String formatYou() {
      NameProtect nameProtect = getNameProtect();
      return nameProtect == null ? "You" : nameProtect.formatYouBase();
   }

   static Text getStyleSiblings(Text styleSiblings, String styleSiblingsText, String builderText, ProtectTexts protectTexts) {
      TextContent content = styleSiblings.getContent();
      TextContent kothFallback = getKothFallback(content, styleSiblingsText, builderText, protectTexts);
      List<Text> siblings = styleSiblings.getSiblings();
      Text[] texts = null;

      for (int i = 0; i < siblings.size(); i++) {
         Text text2 = siblings.get(i);
         Text styleSiblings2 = getStyleSiblings(text2, styleSiblingsText, builderText, protectTexts);
         if (styleSiblings2 != text2 && texts == null) {
            texts = siblings.toArray(new Text[0]);
         }

         if (texts != null) {
            texts[i] = styleSiblings2;
         }
      }

      if (kothFallback == content && texts == null) {
         return styleSiblings;
      } else {
         MutableText setStyle = MutableText.of(kothFallback).setStyle(styleSiblings.getStyle());

         for (Text text3 : texts != null ? List.of(texts) : siblings) {
            setStyle.append(text3);
         }

         return setStyle;
      }
   }

   private static String formatText(String nameProtectText, String asciiLowerText, String builderText, ProtectTexts protectTexts) {
      return YouUtils.formatAsciiLower(protectTexts.getString(nameProtectText), asciiLowerText, builderText);
   }

   private int getBase() {
      return (this.booleanBase.isEnabled() ? 1 : 0) | (this.hideFriends.isEnabled() ? 2 : 0);
   }

   private static int getPlayersNetwork(MinecraftClient client) {
      ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
      int playersNetworkValue = networkHandler == null ? 0 : networkHandler.getPlayerList().size();
      int playersNetworkValue2 = client.world == null ? 0 : client.world.getPlayers().size();
      return playersNetworkValue * 65537 + playersNetworkValue2;
   }

   private void handleHideFriend(ProtectTexts.Builder builder, String friendText, String username, Set<String> set) {
      if (ProtectTexts.canFlag(friendText) && !YouUtils.canFlag(friendText, username) && !builder.has(friendText)) {
         String lowerCase = friendText.toLowerCase(Locale.ROOT);
         if (!set.contains(lowerCase)) {
            Integer hidefriendmap = this.hideFriendMap.get(lowerCase);
            if (hidefriendmap == null) {
               if (this.hideFriendMap.size() >= 4096) {
                  this.hideFriendMap.clear();
               }

               hidefriendmap = this.hideFriendMap.size() + 1;
               this.hideFriendMap.put(lowerCase, hidefriendmap);
            }

            builder.put(friendText, "Player" + hidefriendmap);
         }
      }
   }

   public static String getSubstring(String substringText) {
      NameProtect nameProtect = getNameProtect();
      return nameProtect != null && nameProtect.isEnabled()
         ? YouUtils.formatAsciiLower(nameProtect.getHideFriend().getString(substringText), getUsername(), nameProtect.formatYouBase())
         : substringText;
   }
}
