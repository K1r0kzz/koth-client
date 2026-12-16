package dev.koth.engine.categories.settings;

import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.core.LicenseRuntime;
import dev.koth.engine.core.Module;
import dev.koth.engine.gui.ButtonBase;
import dev.koth.engine.gui.KothLicense;
import dev.koth.engine.utils.IconsPngType;
import net.minecraft.client.MinecraftClient;

public class License extends Module {
   public License() {
      super("License", IconsPngType.SETTING);
      this.addSettings(new ConfigSetting[]{new ButtonBase("License status", "Open the license panel", "View License", () -> {
         MinecraftClient instance = MinecraftClient.getInstance();
         instance.setScreen(new KothLicense(instance.currentScreen));
      }).getSupplier(LicenseRuntime::getLicenseOwnerLabel).getSupplierForSupplier(() -> -12922502)});
   }

   @Override
   public boolean isHiddenModule() {
      return true;
   }
}
