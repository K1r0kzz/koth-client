package dev.koth.engine.categories.settings;

import dev.koth.engine.categories.bots.AutoBuilder;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.ModuleConfigAutosave;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.gui.ButtonBase;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.PanicDestructUtils;
import java.util.List;

public class Panic extends Module {
   private static boolean panicActivatedFlag;

   @Override
   public boolean isHiddenModule() {
      return true;
   }

   public Panic() {
      super("Panic", IconsPngType.SETTING);
      this.addSettings(
         new ConfigSetting[]{
            new ButtonBase(
                  "Disable all active modules immediately",
                  "Switch every active module off at once. Also available on a keybind.",
                  "Activate",
                  this::updatePanicActivated
               )
               .getFlagButtonActive()
         }
      );
   }

   public static boolean isActivatedPanic() {
      return panicActivatedFlag;
   }

   public void updatePanicActivated() {
      if (ModuleRegistry.getModule(AutoBuilder.class) instanceof AutoBuilder autoBuilder) {
         autoBuilder.leaveMultiplayerSession();
      }

      List<Module> list = PanicDestructUtils.getItems(ModuleRegistry.getModules());
      if (list.isEmpty()) {
         DisabledEnabled.getInstance().handleDisabledEnabled("Panic", "No active modules to disable", false);
      } else {
         panicActivatedFlag = true;

         try (AutoCloseable disabledEnabled = DisabledEnabled.getInstance().getDisabledEnabled()) {
            for (Module ilIllIiIll2 : list) {
               ilIllIiIll2.setEnabled(false);
            }
         } catch (Exception var12) {
         } finally {
            panicActivatedFlag = false;
         }

         ModuleConfigAutosave.updateFlag();
         DisabledEnabled.getInstance()
            .handleDisabledEnabled(
               "Panic Activated", list.size() == 1 ? "1 active module was disabled" : "All " + list.size() + " active modules were disabled", false
            );
      }
   }

   @Override
   public void toggle() {
      this.updatePanicActivated();
   }
}
