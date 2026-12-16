package dev.koth.engine.core;

import com.google.gson.JsonElement;
import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.config.KeybindSetting;
import dev.koth.engine.config.ModuleConfigAutosave;
import dev.koth.engine.config.ModuleIdentities;
import dev.koth.engine.config.RangeSetting;
import dev.koth.engine.config.StringBase;
import dev.koth.engine.gui.Button;
import dev.koth.engine.gui.TickProgress;
import dev.koth.engine.gui.ZoomHud;
import dev.koth.engine.render.QueueCommand;
import dev.koth.engine.utils.AutoVanish;
import dev.koth.engine.utils.AutoYourUtils;
import dev.koth.engine.utils.Cooldown;
import dev.koth.engine.utils.DeltaAngle;
import dev.koth.engine.utils.HudShowUtils;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.InventoryPlayer;
import dev.koth.engine.utils.PanicDestructUtils;
import dev.koth.engine.utils.PlayerScaffold;
import dev.koth.engine.utils.ScaffoldTrade;
import dev.koth.engine.utils.SwordBot;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

public class Module implements PanicDestructUtils.Target, HudShowUtils.View {
   public static final MinecraftClient mc = MinecraftClient.getInstance();
   private final String category;
   private final IconsPngType pageType;
   private boolean enabled = false;
   private final List<ConfigSetting> settings = new ArrayList<>();
   private int bindKey = -1;

   public Module(String category, IconsPngType name) {
      this.category = category != null ? category : "Unknown";
      this.pageType = name != null ? name : IconsPngType.MISC;
   }

   public void toggle() {
      this.setEnabled(!this.enabled);
   }

   @Override
   public boolean isEnabled() {
      return this.enabled;
   }

   public void setEnabled(boolean enabled) {
      if (this.enabled != enabled) {
         this.enabled = enabled;
         if (enabled) {
            this.onEnable();
         } else {
            this.onDisable();
         }
      }
   }

   public void loadExtraData(JsonElement element) {
   }

   public final String getName() {
      return ModuleIdentities.getProperty(this.getClass());
   }

   protected void onZoomHud(ZoomHud event) {
   }

   protected void onRender3D(QueueCommand render3DEvent) {
   }

   protected void onPlayerScaffold(PlayerScaffold event) {
   }

   protected void onEnable() {
   }

   protected void onDisable() {
   }

   public void onConfigLoaded() {
   }

   @Override
   public boolean isHidden() {
      return this.isHiddenModule();
   }

   public boolean isHiddenModule() {
      return false;
   }

   public Identifier getIconId() {
      return this.getPageType().getIdentifier();
   }

   protected void onPacketReceive(AutoVanish packetReceiveEvent) {
   }

   public IconsPngType getPageType() {
      return AutoYourUtils.canUpdatePvp(this) ? IconsPngType.BOTS : this.pageType;
   }

   public void syncSettingHandlers() {
      for (ConfigSetting configSetting : this.settings) {
         if (configSetting instanceof BooleanSetting booleanSetting) {
            booleanSetting.handle(booleanSetting.isFlag3());
         } else if (configSetting instanceof IntegerSetting integerSetting) {
            integerSetting.handleMax(integerSetting.getValue3());
         } else if (configSetting instanceof DoubleSetting doubleSetting) {
            doubleSetting.handleMaxAmount(doubleSetting.getAmount3());
         } else if (configSetting instanceof EnumSetting enumSetting) {
            enumSetting.handle(enumSetting.getValue());
         } else if (configSetting instanceof StringBase stringBase) {
            stringBase.handleText(stringBase.getText());
         } else if (configSetting instanceof ColorSetting colorSetting) {
            colorSetting.update();
         } else if (configSetting instanceof RangeSetting rangeSetting) {
            rangeSetting.handleMaxAmount2(rangeSetting.getAmount2());
            rangeSetting.handleMaxAmount(rangeSetting.getAmount3());
         } else if (configSetting instanceof KeybindSetting keybindSetting) {
            keybindSetting.setValue2(keybindSetting.getValue());
         }
      }

      ModuleConfigAutosave.updateFlag();
   }

   protected void onPostItemUse(Cooldown postItemUseEvent) {
   }

   public Module.BindMode getBindMode() {
      return Module.BindMode.TOGGLE;
   }

   @Override
   public boolean isVisible() {
      return !this.isHiddenModule();
   }

   public boolean requiresContainerBindPolling() {
      return false;
   }

   public JsonElement saveExtraData() {
      return null;
   }

   protected void onCameraAngle(DeltaAngle cameraEvent) {
   }

   public boolean isVisibleInModuleList() {
      return this.pageType != IconsPngType.SETTING;
   }

   protected void onReset() {
   }

   protected void onRender2D(TickProgress render2DEvent) {
   }

   public boolean hasExtraData() {
      return false;
   }

   protected void onPreItemUse(ScaffoldTrade preItemUseEvent) {
   }

   protected void onSwordBot(SwordBot event) {
   }

   protected void onButtonClick(Button event) {
   }

   public List<ConfigSetting> getSettings() {
      return this.settings;
   }

   public void addSetting(ConfigSetting setting) {
      this.settings.add(setting);
   }

   public String getCategory() {
      return this.category;
   }

   public void addSettings(ConfigSetting... settings) {
      for (ConfigSetting configSetting : settings) {
         this.addSetting(configSetting);
      }
   }

   protected void onPacketSend(InventoryPlayer packetSendEvent) {
   }

   public int getBindKey() {
      return this.bindKey;
   }

   public void setBindKey(int bindKey) {
      this.bindKey = bindKey;
      ModuleConfigAutosave.updateFlag2();
   }

   public static enum BindMode {
      TOGGLE,
      HOLD;
   }
}
