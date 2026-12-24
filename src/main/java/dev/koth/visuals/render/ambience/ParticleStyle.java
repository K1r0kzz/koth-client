package dev.koth.visuals.render.ambience;

import java.util.List;

public final class ParticleStyle {
   static final int ORB = 0;
   static final int SPARKLE = 1;
   static final int PETAL = 2;
   static final int FLAKE = 3;
   static final ParticleStyle MOTES = new ParticleStyle("Motes", 0)
      .density(1.0F)
      .size(0.03F, 0.065F)
      .life(9.0F, 18.0F)
      .fade(2.2F, 2.8F)
      .motion(0.13F, 0.08F, 0.045F, 0.05F)
      .look(0.32F, 0.95F, 1.0F);
   static final ParticleStyle STARDUST = new ParticleStyle("Stardust", 1)
      .density(1.4F)
      .size(0.02F, 0.04F)
      .life(5.0F, 11.0F)
      .fade(1.4F, 1.8F)
      .motion(0.05F, 0.025F, 0.0F, 0.02F)
      .spin(0.1F, 0.35F)
      .look(0.7F, 1.0F, 1.0F);
   static final ParticleStyle PETALS = new ParticleStyle("Petals", 2)
      .density(1.05F)
      .size(0.11F, 0.16F)
      .life(16.0F, 30.0F)
      .fade(1.2F, 1.5F)
      .motion(0.22F, 0.12F, -0.42F, 0.45F)
      .spin(1.2F, 3.2F)
      .falls(3.5F, 7.0F)
      .look(0.12F, 0.96F, 0.6F);
   static final ParticleStyle SNOW = new ParticleStyle("Snow", 3)
      .density(4.0F)
      .size(0.03F, 0.065F)
      .life(20.0F, 35.0F)
      .fade(1.0F, 1.2F)
      .motion(0.12F, 0.14F, -0.7F, 0.35F)
      .spin(0.2F, 0.9F)
      .falls(0.8F, 2.2F)
      .look(0.8F, 0.92F, 0.6F);
   static final List<ParticleStyle> ALL = List.of(MOTES, STARDUST, PETALS, SNOW);
   final String name;
   final int shape;
   float density;
   float sizeMin;
   float sizeMax;
   float lifeMin;
   float lifeMax;
   float fadeIn;
   float fadeOut;
   float wind;
   float wander;
   float rise;
   float breeze;
   float spinMin;
   float spinMax;
   public boolean falls;
   float restMin;
   float restMax;
   float whiteness;
   float opacity;
   float glow;

   private ParticleStyle(String name, int shape) {
      this.name = name;
      this.shape = shape;
   }

   public static ParticleStyle byName(String text) {
      for (ParticleStyle particleStyle : ALL) {
         if (particleStyle.name.equals(text)) {
            return particleStyle;
         }
      }

      return MOTES;
   }

   public static String[] names() {
      return ALL.stream().map(particleStyle -> particleStyle.name).toArray(String[]::new);
   }

   int index() {
      return ALL.indexOf(this);
   }

   private ParticleStyle density(float density) {
      this.density = density;
      return this;
   }

   private ParticleStyle size(float sizeMin, float sizeMax) {
      this.sizeMin = sizeMin;
      this.sizeMax = sizeMax;
      return this;
   }

   private ParticleStyle life(float lifeMin, float lifeMax) {
      this.lifeMin = lifeMin;
      this.lifeMax = lifeMax;
      return this;
   }

   private ParticleStyle fade(float fadeIn, float fadeOut) {
      this.fadeIn = fadeIn;
      this.fadeOut = fadeOut;
      return this;
   }

   private ParticleStyle motion(float wind, float wander, float rise, float breeze) {
      this.wind = wind;
      this.wander = wander;
      this.rise = rise;
      this.breeze = breeze;
      return this;
   }

   private ParticleStyle spin(float spinMin, float spinMax) {
      this.spinMin = spinMin;
      this.spinMax = spinMax;
      return this;
   }

   private ParticleStyle falls(float restMin, float restMax) {
      this.falls = true;
      this.restMin = restMin;
      this.restMax = restMax;
      return this;
   }

   private ParticleStyle look(float whiteness, float opacity, float glow) {
      this.whiteness = whiteness;
      this.opacity = opacity;
      this.glow = glow;
      return this;
   }
}
