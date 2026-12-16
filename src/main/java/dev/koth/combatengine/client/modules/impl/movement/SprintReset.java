package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.interaction.EntityAttackEvent;
import dev.koth.combatengine.client.event.lifecycle.WorldTickContextEvent;
import dev.koth.combatengine.client.handlers.SprintOverrideHandler;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.keyboard.KeyStateOverrides;
import dev.koth.combatengine.client.keyboard.KeybindingCache;
import dev.koth.combatengine.client.mixin.accessor.InputAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;

public class SprintReset extends Module {
   private static final ChoiceSetting sprintResetMode = new ChoiceSetting(
      CatalogText.literal("Mode"),
      SprintReset.Mode.W_TAP.label,
      SprintReset.Mode.W_TAP.label,
      SprintReset.Mode.S_TAP.label,
      SprintReset.Mode.NO_STOP.label,
      SprintReset.Mode.SNEAK.label
   );
   private static IntSetting reactionTime;
   private static IntSetting duration;
   private static IntSetting durationBetweenReset;
   private static BooleanSetting groundOnly;
   private int lastResetTick;
   private boolean sprintSuppressionActive;

   public SprintReset() {
      super(new ModuleInfo(CatalogText.literal("Sprint Reset"), CatalogText.literal("Assists with combo attacks"), ModuleCategory.MOVEMENT));
   }

   @Override
   public void postInitialize() {
      this.lastResetTick = -1;
      reactionTime.setAllowOutOfRange(true);
      duration.setAllowOutOfRange(true);
      durationBetweenReset.setAllowOutOfRange(true);
      reactionTime.description(CatalogText.literal("Ticks after the hit before the reset starts. NoStop and Sneak wait at least 1 tick."));
      groundOnly.setVisibilityPredicate(ignored -> this.selectedMode().stopsMovement());
      groundOnly.description(CatalogText.literal("Do not reset while airborne"));
      reactionTime.tooltip("Timing");
      duration.tooltip("Timing");
      durationBetweenReset.tooltip("Timing");
      sprintResetMode.onChange(this::resetSprintResetState);
   }

   private SprintReset.Mode selectedMode() {
      for (SprintReset.Mode mode : SprintReset.Mode.values()) {
         if (sprintResetMode.isSelected(mode.label)) {
            return mode;
         }
      }

      return SprintReset.Mode.W_TAP;
   }

   @Override
   public CharSequence getSuffix() {
      return this.selectedMode().label;
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.resetSprintResetState();
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.resetSprintResetState();
   }

   @Subscribe
   public void onWorldTickContext(WorldTickContextEvent event) {
      this.resetSprintResetState();
   }

   private void resetSprintResetState() {
      this.lastResetTick = -1;
      this.releaseSprintSuppression();
   }

   private void releaseSprintSuppression() {
      if (this.sprintSuppressionActive) {
         this.sprintSuppressionActive = false;
         SprintOverrideHandler.setSuppressSprint(false);
      }
   }

   public boolean isValidTarget(LivingEntity entity) {
      return TargetSelection.isValidTarget(entity);
   }

   @Subscribe(
      priority = EventPriority.LOWEST
   )
   public void onEntityAttack(EntityAttackEvent.Pre event) {
      if (!this.isOutsideWorld() && !event.cancelled && event.getPlayer() == client.player) {
         if (this.lastResetTick > client.player.age) {
            this.resetSprintResetState();
         }

         if (MinecraftRenderState.getScreen() == null) {
            SprintReset.Mode mode = this.selectedMode();
            boolean moving = mode == SprintReset.Mode.NO_STOP ? client.player.isSprinting() : !(client.player.forwardSpeed <= 0.0);
            if (moving) {
               if (event.getTarget() instanceof LivingEntity target) {
                  if (this.isValidTarget(target)) {
                     if (this.lastResetTick == -1 || client.player.age - this.lastResetTick >= durationBetweenReset.getValue()) {
                        this.lastResetTick = client.player.age;
                        this.applyToCurrentInput(mode);
                     }
                  }
               }
            }
         }
      }
   }

   @Subscribe
   public void onPlayerInput(PlayerInputEvent event) {
      if (!this.isOutsideWorld()) {
         if (this.lastResetTick > client.player.age) {
            this.resetSprintResetState();
         }

         if (this.lastResetTick != -1) {
            if (MinecraftRenderState.getScreen() == null && !client.player.isDead()) {
               this.applyReset(this.selectedMode(), event);
            } else {
               this.resetSprintResetState();
            }
         }
      }
   }

   private void applyReset(SprintReset.Mode mode, PlayerInputEvent input) {
      int elapsed = client.player.age - this.lastResetTick;
      int delay = mode.requiresOneTickDelay() ? Math.max(1, reactionTime.getValue()) : reactionTime.getValue();
      int end = delay + duration.getValue();
      if (elapsed >= end) {
         this.restoreInput(mode, input);
         this.lastResetTick = -1;
         this.releaseSprintSuppression();
      } else if (elapsed >= delay) {
         boolean skipAirborne = mode.stopsMovement() && groundOnly.getValue() && !client.player.isOnGround();
         switch (mode) {
            case W_TAP:
               input.forward = skipAirborne && this.isForwardPressed();
               if (!skipAirborne) {
                  KeyStateOverrides.setPressed(client.options.forwardKey, false);
               }
               break;
            case S_TAP:
               if (skipAirborne) {
                  input.forward = this.isForwardPressed();
               } else {
                  input.forward = false;
                  input.backward = true;
                  KeyStateOverrides.setPressed(client.options.forwardKey, false);
                  KeyStateOverrides.setPressed(client.options.backKey, true);
               }
               break;
            case NO_STOP:
               this.sprintSuppressionActive = true;
               SprintOverrideHandler.setSuppressSprint(true);
               break;
            case SNEAK:
               input.sneak = true;
               KeyStateOverrides.setPressed(client.options.sneakKey, true);
         }
      }
   }

   private void restoreInput(SprintReset.Mode mode, PlayerInputEvent input) {
      switch (mode) {
         case W_TAP:
            input.forward = this.isForwardPressed();
            break;
         case S_TAP:
            input.forward = this.isForwardPressed();
            input.backward = this.isBackwardPressed();
         case NO_STOP:
         default:
            break;
         case SNEAK:
            input.sneak = this.isSneakPressed();
      }
   }

   private void applyToCurrentInput(SprintReset.Mode mode) {
      if (client.player.input != null) {
         InputAccessor accessor = (InputAccessor)client.player.input;
         PlayerInput keys = accessor.getPlayerInput();
         PlayerInputEvent input = new PlayerInputEvent(keys.forward(), keys.backward(), keys.left(), keys.right(), keys.jump(), keys.sneak(), keys.sprint());
         this.applyReset(mode, input);
         accessor.setPlayerInput(new PlayerInput(input.forward, input.backward, input.left, input.right, input.jump, input.sneak, input.sprint));
         accessor.setMovementVector(
            new Vec2f(PlayerInputEvent.movementMultiplier(input.left, input.right), PlayerInputEvent.movementMultiplier(input.forward, input.backward))
         );
      }
   }

   private boolean isForwardPressed() {
      return KeybindingCache.isPressed(client.options.forwardKey);
   }

   private boolean isBackwardPressed() {
      return KeybindingCache.isPressed(client.options.backKey);
   }

   private boolean isSneakPressed() {
      return KeybindingCache.isPressed(client.options.sneakKey);
   }

   public static void appendBootstrapSettings(SprintReset Module) {
      CatalogSettings.append(Module, sprintResetMode);
      CatalogSettings.append(Module, reactionTime);
      CatalogSettings.append(Module, duration);
      CatalogSettings.append(Module, durationBetweenReset);
      CatalogSettings.append(Module, groundOnly);
   }

   public static void assignBootstrapSettings(
      SprintReset Module,
      IntSetting preparedDurationBetweenReset,
      IntSetting preparedDuration,
      BooleanSetting preparedGroundOnly,
      IntSetting preparedReactionTime
   ) {
      durationBetweenReset = preparedDurationBetweenReset;
      duration = preparedDuration;
      groundOnly = preparedGroundOnly;
      reactionTime = preparedReactionTime;
   }

   static enum Mode {
      W_TAP(CatalogText.literal("W-Tap")),
      S_TAP(CatalogText.literal("S-Tap")),
      NO_STOP(CatalogText.literal("NoStop")),
      SNEAK(CatalogText.literal("Sneak"));

      final CharSequence label;

      private Mode(CharSequence label) {
         this.label = label;
      }

      boolean requiresOneTickDelay() {
         return this == NO_STOP || this == SNEAK;
      }

      boolean stopsMovement() {
         return this == W_TAP || this == S_TAP;
      }
   }
}
