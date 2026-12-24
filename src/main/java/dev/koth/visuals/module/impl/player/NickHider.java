package dev.koth.visuals.module.impl.player;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.PairListSetting;
import dev.koth.visuals.module.setting.StringSetting;
import dev.koth.visuals.client.nickhider.NickHiderManager;

public final class NickHider extends Module {
   public final BooleanSetting hideOwn;
   public final StringSetting nickname;
   public final StringSetting alsoHide;
   public final BooleanSetting hideOwnSkin;
   public final PairListSetting customNames;
   public final BooleanSetting hideOthers;
   public final StringSetting othersName;
   public final BooleanSetting hideOthersSkins;

   public NickHider() {
      super("nick_hider", "Nick Hider", "Hide your name in screenshots and streams", "venetian-mask", ModuleCategory.PLAYER);
      this.section("You");
      this.hideOwn = this.bool("hide_own", "Hide your name", "Chat, tab, name tags, books, signs and more", true);
      this.nickname = this.add(
         new StringSetting("nickname", "Nickname", "Shown instead of your name · &d colours work", "KOTH", 64).placeholder("KOTH").colorCodes()
      );
      this.nickname.visibleWhen(this.hideOwn::enabled);
      this.alsoHide = this.add(
         new StringSetting("also_hide", "Also hide", "Server nicks, alts… separated by commas", "", 256).placeholder("Nick, alt, …").masked()
      );
      this.alsoHide.visibleWhen(this.hideOwn::enabled);
      this.hideOwnSkin = this.bool("hide_own_skin", "Hide your skin", "Wear a default skin, on your head items too", false);
      this.section("Other players");
      this.customNames = this.add(new PairListSetting("custom_names", "Custom names", "Give chosen players a name, like Henk → Pieter"));
      this.hideOthers = this.bool("hide_others", "Hide other names", "Everyone else gets a numbered stand-in", false);
      this.othersName = this.add(
         new StringSetting("others_name", "Their name", "Numbered per player, like Player 3", "Player", 24).placeholder("Player").colorCodes()
      );
      this.othersName.visibleWhen(this.hideOthers::enabled);
      this.hideOthersSkins = this.bool("hide_others_skins", "Hide their skins", "Default skins for everyone else", false);
   }

   @Override
   protected void onEnable() {
      NickHiderManager.setEnabled(true);
   }

   @Override
   protected void onDisable() {
      NickHiderManager.setEnabled(false);
   }
}
