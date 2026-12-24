package dev.koth.visuals.render.afterglow;

import java.util.List;

public final class MoteStyle {
   static final int ORB = 0;
   static final int SPARKLE = 1;
   static final int PETAL = 2;
   static final MoteStyle MOTES = new MoteStyle("Motes", 0)
      .size(0.018F, 0.036F)
      .life(1.1F, 2.3F)
      .launch(0.12F, 0.32F, 0.3F, 0.7F)
      .motion(0.75F, 1.5F, 0.22F)
      .look(0.25F, 0.95F, 1.0F);
   static final MoteStyle STARDUST = new MoteStyle("Stardust", 1)
      .size(0.016F, 0.028F)
      .life(0.8F, 1.8F)
      .launch(0.3F, 0.75F, 0.15F, 0.45F)
      .motion(0.25F, 2.4F, 0.12F)
      .spin(0.4F, 1.6F)
      .look(0.55F, 1.0F, 1.0F);
   static final MoteStyle PETALS = new MoteStyle("Petals", 2)
      .size(0.055F, 0.085F)
      .life(1.6F, 2.8F)
      .launch(0.25F, 0.55F, 0.45F, 0.9F)
      .motion(-0.35F, 1.1F, 0.55F)
      .spin(2.0F, 5.5F)
      .look(0.12F, 0.96F, 0.6F);
   static final List<MoteStyle> ALL = List.of(MOTES, STARDUST, PETALS);
   static final MoteStyle BLOOM = new MoteStyle("Bloom", 0)
      .size(0.05F, 0.085F)
      .life(0.3F, 0.55F)
      .launch(0.0F, 0.05F, 0.05F, 0.2F)
      .motion(0.3F, 3.0F, 0.05F)
      .look(0.0F, 0.0F, 0.55F);
   final String name;
   final int shape;
   float sizeMin;
   float sizeMax;
   float lifeMin;
   float lifeMax;
   float outMin;
   float outMax;
   float upMin;
   float upMax;
   float rise;
   float drag;
   float sway;
   float spinMin;
   float spinMax;
   float whiteness;
   float opacity;
   float glow;

   private MoteStyle(String name, int shape) {
      this.name = name;
      this.shape = shape;
   }

   static MoteStyle byName(String text) {
      for (MoteStyle moteStyle : ALL) {
         if (moteStyle.name.equals(text)) {
            return moteStyle;
         }
      }

      return MOTES;
   }

   public static String[] names() {
      return ALL.stream().map(moteStyle -> moteStyle.name).toArray(String[]::new);
   }

   private MoteStyle size(float sizeMin, float sizeMax) {
      this.sizeMin = sizeMin;
      this.sizeMax = sizeMax;
      return this;
   }

   private MoteStyle life(float lifeMin, float lifeMax) {
      this.lifeMin = lifeMin;
      this.lifeMax = lifeMax;
      return this;
   }

   private MoteStyle launch(float outMin, float outMax, float upMin, float upMax) {
      this.outMin = outMin;
      this.outMax = outMax;
      this.upMin = upMin;
      this.upMax = upMax;
      return this;
   }

   private MoteStyle motion(float rise, float drag, float sway) {
      this.rise = rise;
      this.drag = drag;
      this.sway = sway;
      return this;
   }

   private MoteStyle spin(float spinMin, float spinMax) {
      this.spinMin = spinMin;
      this.spinMax = spinMax;
      return this;
   }

   private MoteStyle look(float whiteness, float opacity, float glow) {
      this.whiteness = whiteness;
      this.opacity = opacity;
      this.glow = glow;
      return this;
   }
}
