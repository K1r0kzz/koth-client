package dev.koth.visuals.packages.client.roles;

import com.mojang.authlib.GameProfile;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.player.Roles;
import dev.koth.visuals.client.nickhider.NickHiderManager;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import dev.koth.visuals.annotations.Nullable;

public final class RolesPrefix {
   static final int MEDIA_PINK = 16714660;
   static final int PLUS_BLUE = 41727;
   static final int STAR_GREEN = 5635925;
   static final int GAP_GRAY = 11184810;
   static final String STAR = "★";
   private static final int MAX_CACHE = 512;
   private static Text prefix = Text.empty();
   @Nullable
   private static Object builtMedia;
   @Nullable
   private static Object builtDonut;
   @Nullable
   private static Object builtStaff;
   @Nullable
   private static Object builtPrefix;
   private static final Map<RolesPrefix.PrefixedName, Text> CACHE = new HashMap<>();

   private RolesPrefix() {
   }

   private static Roles module() {
      return ModuleManager.ROLES;
   }

   public static Text prefix() {
      Roles roles = module();
      if (roles.media.get() != builtMedia || roles.donut.get() != builtDonut || roles.staff.get() != builtStaff || roles.prefix.get() != builtPrefix) {
         builtMedia = roles.media.get();
         builtDonut = roles.donut.get();
         builtStaff = roles.staff.get();
         builtPrefix = roles.prefix.get();
         prefix = build(roles);
         CACHE.clear();
      }

      return prefix;
   }

   private static Text build(Roles roles) {
      MutableText empty = Text.empty();
      if (roles.media.enabled()) {
         empty.append(Text.literal(Character.toString(128249)).withColor(16714660));
         empty.append(Text.literal("+").withColor(41727));
         empty.append(gap());
      }

      int index = roles.donut.index();
      if (index > 0) {
         empty.append(Text.literal("+".repeat(index)).withColor(41727));
         empty.append(gap());
      }

      if (roles.staff.enabled()) {
         empty.append(Text.literal("★").withColor(5635925));
         empty.append(gap());
      }

      String strip = roles.prefix.get().strip();
      if (!LegacyText.plain(strip).isBlank()) {
         empty.append(LegacyText.legacy(strip, Style.EMPTY));
         empty.append(gap());
      }

      return empty;
   }

   private static Text gap() {
      return Text.literal(" ").withColor(11184810);
   }

   public static boolean any() {
      return !prefix().getSiblings().isEmpty();
   }

   public static Text withRoles(Text label, String name) {
      Text text = prefix();
      if (text.getSiblings().isEmpty()) {
         return label;
      } else {
         RolesPrefix.PrefixedName prefixedName = new RolesPrefix.PrefixedName(label, name);
         Object append = CACHE.get(prefixedName);
         if (append == null) {
            if (CACHE.size() >= 512) {
               CACHE.clear();
            }

            MutableText fromName = LegacyText.fromName(label, name);
            append = Text.empty().append(text).append((fromName != null ? fromName : label));
            CACHE.put(prefixedName, (Text)append);
         }

         return (Text)append;
      }
   }

   public static Text own(Text label) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (!module().enabled()) {
         return label;
      } else {
         String name = client.player != null ? client.player.getGameProfile().name() : client.getSession().getUsername();
         return withRoles(label, name);
      }
   }

   public static void decorate(Entity entity, EntityRenderState entityRenderState) {
      if (entityRenderState.displayName != null) {
         entityRenderState.displayName = name(entity, entityRenderState.displayName);
      }
   }

   public static Text name(Entity entity, Text nameTag) {
      if (entity instanceof AbstractClientPlayerEntity abstractClientPlayerEntity && module().enabled()) {
         GameProfile gameProfile = abstractClientPlayerEntity.getGameProfile();
         return wears(gameProfile, abstractClientPlayerEntity == MinecraftClient.getInstance().player) ? withRoles(nameTag, gameProfile.name()) : nameTag;
      } else {
         return nameTag;
      }
   }

   public static Text tab(PlayerListEntry playerListEntry, Text label) {
      Roles roles = module();
      if (roles.enabled() && roles.tabList.enabled()) {
         GameProfile profile = playerListEntry.getProfile();
         return wears(profile, isSelf(profile.id())) ? withRoles(label, profile.name()) : label;
      } else {
         return label;
      }
   }

   private static boolean wears(GameProfile profile, boolean isSelf) {
      return isSelf || module().everyone() && NickHiderManager.isRealPlayer(profile);
   }

   private static boolean isSelf(@Nullable UUID id) {
      if (id == null) {
         return false;
      } else {
         MinecraftClient client = MinecraftClient.getInstance();
         ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
         return client.player != null && id.equals(client.player.getUuid())
            || id.equals(client.getSession().getUuidOrNull())
            || networkHandler != null && Objects.equals(id, networkHandler.getProfile().id());
      }
   }

   private record PrefixedName(Text name, String player) {
   }
}
