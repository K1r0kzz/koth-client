package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.KeyPressedQueryEvent;
import dev.koth.combatengine.client.handlers.SprintOverrideHandler;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.utils.interaction.EntityInteractions;
import dev.koth.combatengine.client.utils.strings.Concat;
import net.minecraft.client.MinecraftClient;

public class Sprint extends Module {
   private static final CharSequence EMPTY_SUFFIX = Concat.strings();
   private static final CharSequence OMNI_SUFFIX = Concat.strings("Omni");
   private static BooleanSetting omni;

   public Sprint() {
      super(new ModuleInfo(CatalogText.literal("Sprint"), CatalogText.literal("Auto sprint"), ModuleCategory.MOVEMENT));
   }

   public boolean isOmniEnabled() {
      return this.isEnabled() && omni.getValue();
   }

   @Override
   public CharSequence getSuffix() {
      return this.isOmniEnabled() ? OMNI_SUFFIX : EMPTY_SUFFIX;
   }

   @Override
   public void onDisable() {
      int controlState = DiveBomb.readSharedControlState();

      try {
         Class.forName(MinecraftClient.class.getName(), true, MinecraftClient.class.getClassLoader());
      } catch (ClassNotFoundException var3) {
         throw new IllegalStateException("Resolved class initialization failed", var3);
      }

      MinecraftClient observedClient = client;
      if (controlState == 0 && observedClient.player != null) {
         SprintOverrideHandler.resetOverrides();
         observedClient.player.setSprinting(false);
      } else if (controlState != 0) {
         observedClient.player.setSprinting(false);
      }

      super.onDisable();
   }

   @Subscribe
   public void onSprintKeyQuery(KeyPressedQueryEvent event) {
      if (this.isEnabled()) {
         if (SprintOverrideHandler.isSuppressSprint()) {
            event.setPressed(false);
         } else {
            if (EntityInteractions.hasMovementInput()) {
               event.setPressed(true);
            }
         }
      }
   }

   public static void appendBootstrapSettings(Sprint Module) {
      CatalogSettings.append(Module, omni);
   }

   public static void assignBootstrapSettings(Sprint Module, BooleanSetting preparedOmni) {
      omni = preparedOmni;
   }
}
