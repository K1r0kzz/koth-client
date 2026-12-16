package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.render.WorldRenderEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.player.TargetMotionTrail;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.ColorSetting;

public class TargetESP extends Module {
   public static TargetESP instance;
   private static final CharSequence modeOption = CatalogText.literal("Circle");
   private static final CharSequence chainsModeOption = CatalogText.literal("Chains");
   public static ChoiceSetting mode;
   private static ColorSetting color;
   private TargetMotionTrail trail;

   public TargetESP() {
      super(new ModuleInfo(CatalogText.literal("Target ESP"), CatalogText.literal("Highlights current target"), ModuleCategory.RENDER));
   }

   @Override
   public void postInitialize() {
      this.trail = new TargetMotionTrail(color, 48, 0.0F);
      instance = this;
      mode.onChange(this.trail::clearHistory);
      color.tooltip("Appearance");
   }

   @Override
   public void onDisable() {
      super.onDisable();

      try {
         Class.forName(TargetMotionTrail.class.getName(), true, TargetMotionTrail.class.getClassLoader());
      } catch (ClassNotFoundException var4) {
         throw new IllegalStateException("Resolved class initialization failed", var4);
      }

      TargetMotionTrail currentTrail = this.trail;

      try {
         Class.forName(TargetMotionTrail.class.getName(), true, TargetMotionTrail.class.getClassLoader());
      } catch (ClassNotFoundException var3) {
         throw new IllegalStateException("Resolved class initialization failed", var3);
      }

      currentTrail.clearHistory();
   }

   @Subscribe
   private void onWorldRender(WorldRenderEvent event) {
      boolean checkMode = Freecam.isPerspectiveRefreshEnabled();
      boolean render = this.isOutsideWorld();
      if (checkMode) {
         if (render) {
            return;
         }

         render = mode.isSelected(modeOption);
      }

      if (render) {
         this.trail.render(event);
      }
   }

   public static void appendBootstrapSettings(TargetESP Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, color);
   }

   public static CharSequence bootstrapModeOption() {
      return modeOption;
   }

   public static void assignBootstrapSettings(TargetESP Module, ColorSetting preparedColor, ChoiceSetting preparedMode) {
      color = preparedColor;
      mode = preparedMode;
   }
}
