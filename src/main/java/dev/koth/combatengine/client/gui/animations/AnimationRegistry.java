package dev.koth.combatengine.client.gui.animations;

import dev.koth.combatengine.client.ui.UiId;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class AnimationRegistry {
   private final Map<AnimationKey, AnimatedScalar> animations = new HashMap<>();
   private double timeSeconds;
   private float deltaSeconds;
   private float durationScale = 1.0F;
   private long frame;

   public void beginFrame(double timeSeconds, float deltaSeconds) {
      this.timeSeconds = timeSeconds;
      this.deltaSeconds = Math.clamp(deltaSeconds, 0.0F, 0.05F);
      this.frame++;
   }

   public float tween(UiId component, String property, float initialValue, float target, TransitionSpec transition) {
      AnimatedScalar animation = this.animations.computeIfAbsent(new AnimationKey(component.value(), property), key -> new AnimatedScalar(initialValue));
      animation.lastUsedFrame = this.frame;
      if (Float.compare(animation.target, target) != 0) {
         animation.current = this.evaluateTween(animation);
         animation.start = animation.current;
         animation.target = target;
         animation.startedAtSeconds = this.timeSeconds;
         animation.transition = transition;
      }

      animation.current = this.evaluateTween(animation);
      return animation.current;
   }

   public float spring(UiId component, String property, float initialValue, float target, SpringSpec spring) {
      AnimatedScalar animation = this.animations.computeIfAbsent(new AnimationKey(component.value(), property), key -> new AnimatedScalar(initialValue));
      animation.lastUsedFrame = this.frame;
      animation.target = target;
      if (this.durationScale == 0.0F) {
         animation.current = target;
         animation.velocity = 0.0F;
         return target;
      } else {
         float elapsed = this.deltaSeconds / Math.max(this.durationScale, 1.0E-4F);
         int steps = Math.max(1, (int)Math.ceil(elapsed / 0.004166667F));
         float stepSeconds = elapsed / steps;
         float angularFrequency = (float)((Math.PI * 2) * spring.frequencyHz());
         float stiffness = angularFrequency * angularFrequency;
         float damping = 2.0F * spring.dampingRatio() * angularFrequency;

         for (int step = 0; step < steps; step++) {
            float acceleration = stiffness * (target - animation.current) - damping * animation.velocity;
            animation.velocity += acceleration * stepSeconds;
            animation.current = animation.current + animation.velocity * stepSeconds;
         }

         if (Math.abs(animation.current - target) < 1.0E-4F && Math.abs(animation.velocity) < 1.0E-4F) {
            animation.current = target;
            animation.velocity = 0.0F;
         }

         return animation.current;
      }
   }

   public float snap(UiId component, String property, float value) {
      AnimatedScalar animation = this.animations.computeIfAbsent(new AnimationKey(component.value(), property), key -> new AnimatedScalar(value));
      animation.lastUsedFrame = this.frame;
      animation.current = value;
      animation.start = value;
      animation.target = value;
      animation.velocity = 0.0F;
      animation.startedAtSeconds = this.timeSeconds;
      animation.transition = null;
      return value;
   }

   public float velocity(UiId component, String property) {
      AnimatedScalar animation = this.animations.get(new AnimationKey(component.value(), property));
      return animation == null ? 0.0F : animation.velocity;
   }

   public void setDurationScale(float durationScale) {
      this.durationScale = Math.max(0.0F, durationScale);
   }

   public float durationScale() {
      return this.durationScale;
   }

   public void prune(long maximumUnusedFrames) {
      Iterator<AnimatedScalar> iterator = this.animations.values().iterator();

      while (iterator.hasNext()) {
         AnimatedScalar animation = iterator.next();
         if (this.frame - animation.lastUsedFrame > maximumUnusedFrames) {
            iterator.remove();
         }
      }
   }

   private float evaluateTween(AnimatedScalar animation) {
      if (animation.transition == null) {
         return animation.current;
      } else {
         float duration = animation.transition.durationSeconds() * this.durationScale;
         if (duration <= 0.0F) {
            return animation.target;
         } else {
            float progress = Math.clamp((float)((this.timeSeconds - animation.startedAtSeconds) / duration), 0.0F, 1.0F);
            return progress >= 1.0F ? animation.target : animation.start + (animation.target - animation.start) * ease(progress, animation.transition);
         }
      }
   }

   public static float ease(float progress, TransitionSpec transition) {
      float parameter = progress;

      for (int iteration = 0; iteration < 5; iteration++) {
         float error = CubicBezier.coordinate(parameter, transition.controlX1(), transition.controlX2()) - progress;
         float slope = CubicBezier.derivative(parameter, transition.controlX1(), transition.controlX2());
         if (Math.abs(slope) < 1.0E-5F) {
            break;
         }

         parameter = Math.clamp(parameter - error / slope, 0.0F, 1.0F);
      }

      return CubicBezier.coordinate(parameter, transition.controlY1(), transition.controlY2());
   }
}
