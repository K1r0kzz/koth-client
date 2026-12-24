package dev.koth.visuals.hud.animation;

import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.client.MotionSettings;

public enum AnimationTiming {
   MENU,
   ORBIT,
   HOVER,
   TOGGLE,
   PANEL,
   CASCADE;

   public float speed() {
      MotionSettings motionSettings = ModuleManager.MOTION;

      double motionSpeed = switch (this) {
         case MENU -> motionSettings.menu.get();
         case ORBIT -> motionSettings.orbit.get();
         case HOVER -> motionSettings.hover.get();
         case TOGGLE -> motionSettings.toggles.get();
         case PANEL -> motionSettings.panels.get();
         case CASCADE -> motionSettings.cascade.get();
      };
      float result = (float)(motionSettings.global.get() * motionSpeed);
      if (motionSettings.reduce.enabled() && this != HOVER) {
         result *= 1.35F;
      }

      return result;
   }

   public float dt(float deltaTime) {
      return deltaTime * this.speed();
   }

   public static float stagger(float delay) {
      return reduced() ? 0.0F : delay / CASCADE.speed();
   }

   public static boolean reduced() {
      return ModuleManager.MOTION.reduce.enabled();
   }
}
