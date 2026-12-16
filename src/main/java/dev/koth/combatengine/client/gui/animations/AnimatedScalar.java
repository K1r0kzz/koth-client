package dev.koth.combatengine.client.gui.animations;

final class AnimatedScalar {
   float current;
   float start;
   float target;
   float velocity;
   double startedAtSeconds;
   TransitionSpec transition;
   long lastUsedFrame;

   AnimatedScalar(float initialValue) {
      this.target = initialValue;
      this.start = initialValue;
      this.current = initialValue;
   }
}
