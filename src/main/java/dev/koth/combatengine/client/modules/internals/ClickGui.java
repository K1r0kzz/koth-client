package dev.koth.combatengine.client.modules.internals;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.gui.ScreenManager;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.system.Platform;

public class ClickGui extends Module {
   public static FloatSetting scrollSpeed;
   public static BooleanSetting streamProof;
   public static final boolean SUPPORTS_STREAM_PROOF = Platform.get() == Platform.WINDOWS;
   private static final String SCROLL_SPEED_TOOLTIP = "Timing";

   public ClickGui() {
      super(new ModuleInfo(CatalogText.literal("Click GUI"), CatalogText.literal("Click-based GUI"), ModuleCategory.INTERNALS, 344));
   }

   @Override
   public void postInitialize() {
      streamProof.onChange(ClickGui::applyStreamProofSetting);
      streamProof.setVisibilityPredicate(ClickGui::isStreamProofSettingVisible);
      scrollSpeed.tooltip(SCROLL_SPEED_TOOLTIP);
   }

   @Override
   public void toggle() {
      if (this.isEnabled()) {
         if (KothCombatClient.screenManager != null) {
            KothCombatClient.screenManager.close();
         }
      } else {
         this.setEnabled(true);
      }
   }

   @Override
   public void onEnable() {
      try {
         initializeScreenManagerType();
         if (KothCombatClient.screenManager != null) {
            KothCombatClient.screenManager.open();
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      } finally {
         this.setEnabled(false);
      }
   }

   @Override
   public boolean isEnabled() {
      initializeScreenManagerType();
      return KothCombatClient.screenManager != null && KothCombatClient.screenManager.isOpen();
   }

   @Override
   public boolean recordsStateChanges() {
      return false;
   }

   @Override
   public boolean persistsEnabledState() {
      return false;
   }

   public float getScrollSpeed() {
      return scrollSpeed.getValue();
   }

   private static boolean isStreamProofSettingVisible(Object context) {
      return SUPPORTS_STREAM_PROOF;
   }

   private static void applyStreamProofSetting() {
      KothCombatClient.setExternalRendererEnabled(streamProof.getValue() && SUPPORTS_STREAM_PROOF);
      MinecraftClient currentClient = MinecraftClient.getInstance();
      if (currentClient != null && currentClient.getWindow() != null) {
         ((dev.koth.combatengine.client.platform.Platform.DisplayControl)(Object)currentClient.getWindow()).invalidateFullscreenState();
      }
   }

   private static void initializeScreenManagerType() {
      try {
         Class.forName(ScreenManager.class.getName(), true, ScreenManager.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }
}
