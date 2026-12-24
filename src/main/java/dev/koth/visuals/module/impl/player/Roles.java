package dev.koth.visuals.module.impl.player;

import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.BooleanSetting;

import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.setting.StringSetting;
public final class Roles extends Module {
   public static final String NONE = "None";
   public static final String YOU = "Only you";
   public static final String EVERYONE = "Everyone";
   public final BooleanSetting staff;
   public final BooleanSetting media;
   public final ModeSetting donut;
   public final StringSetting prefix;
   public final ModeSetting applyTo;
   public final BooleanSetting tabList;

   public Roles() {
      super("roles", "Roles", "DonutSMP staff roles before your name. Only you see them", "badge-check", ModuleCategory.PLAYER);
      this.section("Roles");
      this.staff = this.bool("staff_star", "Staff star", "A green ★, as DonutSMP's staff wear it", true);
      this.media = this.bool("media", "Media", "The pink camera with its plus", false);
      this.donut = this.mode("donut_level", "Donut level", "One, two or three light blue plusses", "None", new String[]{"None", "+", "++", "+++"});
      this.prefix = this.add(
         new StringSetting("custom_prefix", "Custom prefix", "Any text before your name · &c colours work", "", 48).placeholder("&6[VIP]").colorCodes()
      );
      this.section("Shown");
      this.applyTo = this.mode("apply_to", "Worn by", "Only your name, or every player's", "Only you", new String[]{"Only you", "Everyone"});
      this.tabList = this.bool("tab_list", "Tab list", "The roles in the player list too", true);
   }

   public boolean everyone() {
      return this.applyTo.is("Everyone");
   }
}
