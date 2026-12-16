package dev.koth.combatengine.client.particle;

import dev.koth.combatengine.client.event.Event;
import dev.koth.combatengine.client.modules.impl.render.Particles;
import dev.koth.combatengine.client.utils.MathRng;

public class AnimatedParticle extends Particle {
   private static final float TWO_PI = (float) (Math.PI * 2);
   private final float lifetimeSeconds;
   private final float baseSize;
   private final float riseSpeed;
   private final double driftX;
   private final double driftZ;
   private final float xWobbleFrequency;
   private final float xWobblePhase;
   private final float zWobbleFrequency;
   private final float zWobblePhase;
   private final float pulseFrequency;
   private final float pulsePhase;
   private final float colorVariation;
   private long lastUpdateNanos;
   private float elapsedSeconds;
   private static String[] animationMarker;

   public AnimatedParticle(double x, double y, double z) {
      super(0);
      this.x = x;
      getAnimationMarker();
      this.y = y;
      this.z = z;
      this.lifetimeSeconds = (float)MathRng.randomFloat(4.0F, 10.0F);
      this.baseSize = (float)MathRng.randomFloat(0.045F, 0.12F);
      this.riseSpeed = (float)MathRng.randomFloat(0.1F, 0.35F);
      double angle = MathRng.randomDouble(0.0, Math.PI * 2);
      double horizontalSpeed = MathRng.randomDouble(0.02, 0.12);
      this.driftX = Math.cos(angle) * horizontalSpeed;
      this.driftZ = Math.sin(angle) * horizontalSpeed;
      this.xWobbleFrequency = (float)MathRng.randomFloat(0.6F, 2.0F);
      this.xWobblePhase = (float)MathRng.randomFloat(0.0F, (float) (Math.PI * 2));
      this.zWobbleFrequency = (float)MathRng.randomFloat(0.6F, 2.0F);
      this.zWobblePhase = (float)MathRng.randomFloat(0.0F, (float) (Math.PI * 2));
      this.pulseFrequency = (float)MathRng.randomFloat(3.0F, 8.0F);
      this.pulsePhase = (float)MathRng.randomFloat(0.0F, (float) (Math.PI * 2));
      this.colorVariation = (float)MathRng.randomFloat(0.0F, 1.0F);
      if (Event.getEventCounterFallbackValue() == 0) {
         setAnimationMarker(new String[4]);
      }
   }

   @Override
   public boolean isDead() {
      String[] marker = getAnimationMarker();
      boolean active = Particles.isActive();
      if (marker != null) {
         return active;
      } else {
         return !active ? true : this.elapsedSeconds >= this.lifetimeSeconds;
      }
   }

   @Override
   public float getSize() {
      return this.baseSize * Particles.getSizeMultiplier();
   }

   @Override
   public void tick(float tickProgress) {
      String[] marker = getAnimationMarker();
      float deltaSeconds = MathRng.frameSeconds(this.lastUpdateNanos);
      this.lastUpdateNanos = MathRng.nanoTime();
      this.elapsedSeconds += deltaSeconds;
      float speedMultiplier = Particles.getSpeedMultiplier();
      this.x = this.x + (this.driftX + Math.cos(this.elapsedSeconds * this.xWobbleFrequency + this.xWobblePhase) * 0.1) * speedMultiplier * deltaSeconds;
      this.z = this.z + (this.driftZ + Math.sin(this.elapsedSeconds * this.zWobbleFrequency + this.zWobblePhase) * 0.1) * speedMultiplier * deltaSeconds;
      this.y = this.y
         + (this.riseSpeed + Math.sin(this.elapsedSeconds * this.zWobbleFrequency * 0.7F + this.xWobblePhase) * 0.04) * speedMultiplier * deltaSeconds;
      float fadeIn = Math.min(1.0F, this.elapsedSeconds / 0.75F);
      float fadeOut = MathRng.clamp((this.lifetimeSeconds - this.elapsedSeconds) / 1.5F, 0.0F, 1.0F);
      float pulse = Particles.isPulsing() ? 0.62F + 0.38F * (float)Math.sin(this.elapsedSeconds * this.pulseFrequency + this.pulsePhase) : 1.0F;
      int alpha = Math.round(Particles.getAlpha() * fadeIn * fadeOut * pulse);
      int red = clampChannel(Particles.getRed() + Math.round(this.colorVariation * 60.0F));
      int green = clampChannel(Particles.getGreen() + Math.round(this.colorVariation * 45.0F));
      int blue = clampChannel(Particles.getBlue() + Math.round(this.colorVariation * 20.0F));
      this.color = clampChannel(alpha) << 24 | red << 16 | green << 8 | blue;
      if (marker != null) {
         Event.setEventCounter(Event.getEventCounter() + 1);
      }
   }

   private static int clampChannel(int channel) {
      return MathRng.clamp(channel, 0, 255);
   }

   public static void setAnimationMarker(String[] marker) {
      animationMarker = marker;
   }

   public static String[] getAnimationMarker() {
      return animationMarker;
   }

   static {
      if (getAnimationMarker() != null) {
         setAnimationMarker(new String[3]);
      }
   }
}
