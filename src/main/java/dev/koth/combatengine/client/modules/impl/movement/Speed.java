package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.utils.interaction.EntityInteractions;
import dev.koth.combatengine.client.utils.movement.MovementVectors;
import dev.koth.combatengine.client.utils.strings.Concat;

public class Speed extends Module {
   private static final CharSequence GRIM_ENTITY = Concat.strings("Grim Entity");
   private static final CharSequence MOTION = Concat.strings("Motion");
   private static final CharSequence STRAFE = Concat.strings("Strafe");
   private static final CharSequence MINEMEN_CLUB = Concat.strings("MinemenClub");
   private static final CharSequence LEGIT = Concat.strings("Legit");
   private static ChoiceSetting mode;
   private static FloatSetting boost;
   private static FloatSetting boatBoost;
   private static FloatSetting motion;
   private static FloatSetting strafe;

   public Speed() {
      super(new ModuleInfo(CatalogText.literal("Speed"), CatalogText.literal("Increases movement speed"), ModuleCategory.MOVEMENT, false));
   }

   @Override
   public void postInitialize() {
      boost.setVisibilityPredicate(ignored -> mode.isSelected(GRIM_ENTITY));
      boatBoost.setVisibilityPredicate(ignored -> mode.isSelected(GRIM_ENTITY));
      motion.setVisibilityPredicate(ignored -> mode.isSelected(MOTION));
      strafe.setVisibilityPredicate(ignored -> mode.isSelected(STRAFE));
   }

   @Subscribe
   public void onPlayerInput(PlayerInputEvent event) {
      if (!this.isOutsideWorld() && this.isEnabled() && EntityInteractions.hasMovementInput()) {
         if (mode.isSelected(MINEMEN_CLUB)) {
            if (client.player.isOnGround()) {
               MovementVectors.setHorizontalSpeed(0.26F);
               event.jump = true;
            }
         } else if (mode.isSelected(LEGIT)) {
            if (client.player.isOnGround()) {
               event.jump = true;
            }
         } else if (mode.isSelected(GRIM_ENTITY)) {
            if (EntityInteractions.hasNearbyBoat(client.player)) {
               MovementVectors.addHorizontalSpeed(boatBoost.getValue());
            } else if (EntityInteractions.hasNearbyEntity(client.player)) {
               MovementVectors.addHorizontalSpeed(boost.getValue());
            }
         } else if (mode.isSelected(MOTION)) {
            MovementVectors.addHorizontalSpeed(motion.getValue());
         } else if (mode.isSelected(STRAFE)) {
            MovementVectors.setHorizontalSpeed(strafe.getValue());
         }
      }
   }

   public static void appendBootstrapSettings(Speed Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, boost);
      CatalogSettings.append(Module, boatBoost);
      CatalogSettings.append(Module, motion);
      CatalogSettings.append(Module, strafe);
   }

   public static void assignBootstrapSettings(
      Speed Module,
      FloatSetting preparedStrafe,
      FloatSetting preparedBoatBoost,
      FloatSetting preparedMotion,
      FloatSetting preparedBoost,
      ChoiceSetting preparedMode
   ) {
      strafe = preparedStrafe;
      boatBoost = preparedBoatBoost;
      motion = preparedMotion;
      boost = preparedBoost;
      mode = preparedMode;
   }
}
