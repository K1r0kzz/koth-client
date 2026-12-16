package dev.koth.combatengine.client.modules.internals;

import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.movement.RotationContext;
import dev.koth.combatengine.client.event.movement.RotationEvent;
import dev.koth.combatengine.client.handlers.rotation.AimState;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import net.minecraft.util.math.MathHelper;

public class SilentAim extends Module {
   private static final CharSequence MODE_NONE = CatalogText.literal("None");
   private static final CharSequence MODE_SILENT = CatalogText.literal("Silent");
   private static final CharSequence MODE_STRICT = CatalogText.literal("Strict");
   private static final int[][] DIRECTIONS = new int[][]{{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};
   private static ChoiceSetting mode;
   private static BooleanSetting renderRotationsSetting;

   public SilentAim() {
      super(new ModuleInfo(CatalogText.literal("Silent Aim"), CatalogText.literal("Silent movement correction for rotations"), ModuleCategory.INTERNALS));
   }

   @Override
   public void postInitialize() {
      EventBus.register(this);
   }

   @Override
   public void toggle() {
   }

   @Override
   public void setEnabled(boolean requested) {
   }

   @Override
   public boolean isEnabled() {
      return false;
   }

   @Override
   public boolean isKeybindable() {
      return false;
   }

   public boolean isCorrectionEnabled() {
      return !mode.isSelected(MODE_NONE);
   }

   public boolean shouldCorrectMovement() {
      if (mode.isSelected(MODE_SILENT)) {
         return true;
      } else if (!mode.isSelected(MODE_STRICT)) {
         return false;
      } else {
         Module owner = this.rotations().snapshot().owner();
         return owner != null && owner.requiresMovementCorrection();
      }
   }

   public static boolean renderRotations() {
      try {
         Class.forName(BooleanSetting.class.getName(), true, BooleanSetting.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }

      return renderRotationsSetting.getValue();
   }

   @Subscribe
   public void onRotationQuery(RotationEvent event) {
      if (event.getContext() == RotationContext.MOVEMENT && this.isCorrectionEnabled() && this.rotations().isSilentRotationActive()) {
         event.setYaw(this.rotations().effectiveRotation().yaw());
         event.setPitch(this.rotations().effectiveRotation().pitch());
      }
   }

   @Subscribe(
      priority = EventPriority.LOWEST
   )
   public void onPlayerInput(PlayerInputEvent event) {
      if (client.player != null && this.shouldCorrectMovement() && this.rotations().isSilentRotationActive()) {
         if (this.rotations().snapshot().state() != AimState.OVERRIDE) {
            int forward = (int)PlayerInputEvent.movementMultiplier(event.forward, event.backward);
            int strafe = (int)PlayerInputEvent.movementMultiplier(event.left, event.right);
            if (forward != 0 || strafe != 0) {
               int steps = Math.round(MathHelper.wrapDegrees(this.rotations().effectiveRotation().yaw() - client.player.getYaw()) / 45.0F);

               for (int index = 0; index < DIRECTIONS.length; index++) {
                  if (DIRECTIONS[index][0] == forward && DIRECTIONS[index][1] == strafe) {
                     int[] corrected = DIRECTIONS[Math.floorMod(index + steps, DIRECTIONS.length)];
                     event.forward = corrected[0] > 0;
                     event.backward = corrected[0] < 0;
                     event.left = corrected[1] > 0;
                     event.right = corrected[1] < 0;
                     return;
                  }
               }
            }
         }
      }
   }

   public static CharSequence bootstrapSilentMode() {
      return MODE_SILENT;
   }

   public static CharSequence bootstrapNoneMode() {
      return MODE_NONE;
   }

   public static CharSequence bootstrapStrictMode() {
      return MODE_STRICT;
   }

   public static void assignBootstrapSettings(SilentAim Module, BooleanSetting preparedRenderRotations, ChoiceSetting preparedMode) {
      renderRotationsSetting = preparedRenderRotations;
      mode = preparedMode;
   }

   public static void appendBootstrapSettings(SilentAim Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, renderRotationsSetting);
   }
}
