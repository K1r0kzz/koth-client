package dev.koth.visuals.render.sky;

import java.util.List;

public final class SkyPalette {
   public static final SkyPalette KOTH = new SkyPalette("KOTH")
      .night(459800, 1575486, 3938159, 12733941)
      .day(3808392, 7029707, 13214706, 16762609)
      .nebula(2755435, 8003542, 14831090)
      .aurora(16734937, 6958079)
      .planet(2757222, 13213951, 16743136)
      .ring(9063423, 16743144)
      .light(-0.78F, 0.45F, 0.33F)
      .bodies(15261439, 16774139, 15590399)
      .clouds(14929919)
      .tint(new SkyTint.Design(11832575, 0.4F, 0.55F, 1.8F, 0.0F, 0.12F, 0.06F));
   static final SkyPalette NEBULA = new SkyPalette("Nebula")
      .night(197658, 922950, 2829948, 8097023)
      .day(2437263, 5004495, 11122165, 14213375)
      .nebula(1055324, 4864728, 10389247)
      .aurora(9214975, 7027711)
      .planet(1450078, 11122943, 10469631)
      .ring(5991423, 13148415)
      .light(-0.7F, 0.5F, 0.4F)
      .bodies(14541823, 15988223, 14936319)
      .clouds(14081279)
      .tint(new SkyTint.Design(9214975, 0.4F, 0.55F, 1.8F, 0.0F, 0.12F, 0.06F));
   static final SkyPalette ECLIPSE = new SkyPalette("Eclipse")
      .night(131334, 721944, 2755118, 16727435)
      .day(1706288, 3806288, 9058938, 16751816)
      .nebula(1704992, 6950730, 16727435)
      .aurora(16727406, 8002202)
      .planet(1181206, 4857682, 16734888)
      .ring(9055202, 16731540)
      .light(0.25F, 0.35F, -0.9F)
      .bodies(16770032, 16773366, 16113131)
      .clouds(15255772)
      .tint(new SkyTint.Design(16727435, 0.4F, 0.55F, 1.8F, 0.0F, 0.12F, 0.06F));
   static final SkyPalette DREAM = new SkyPalette("Dream")
      .night(1182771, 3023976, 8018864, 16757734)
      .day(5916856, 10127080, 15779564, 16769266)
      .nebula(3811962, 10516712, 16757734)
      .aurora(16761576, 10139903)
      .planet(7692496, 16179967, 16765424)
      .ring(12890367, 16763116)
      .light(-0.62F, 0.5F, 0.55F)
      .bodies(15919871, 16775164, 16051455)
      .clouds(15785463)
      .tint(new SkyTint.Design(12890367, 0.4F, 0.55F, 1.8F, 0.0F, 0.12F, 0.06F));
   static final List<SkyPalette> ALL = List.of(KOTH, NEBULA, ECLIPSE, DREAM);
   final String name;
   int nightZenith;
   int nightMid;
   int nightHorizon;
   int nightGlow;
   int dayZenith;
   int dayMid;
   int dayHorizon;
   int dayGlow;
   int nebulaA;
   int nebulaB;
   int nebulaC;
   int auroraA;
   int auroraB;
   int planetA;
   int planetB;
   int planetRim;
   int ringA;
   int ringB;
   float lightX;
   float lightY;
   float lightZ;
   int star;
   int sun;
   int moon;
   int clouds;
   public SkyTint.Design tint;

   private SkyPalette(String name) {
      this.name = name;
   }

   SkyPalette in(SkyTint skyTint) {
      if (skyTint.original()) {
         return this;
      } else {
         SkyPalette skyPalette = new SkyPalette(this.name)
            .night(skyTint.carry(this.nightZenith), skyTint.carry(this.nightMid), skyTint.carry(this.nightHorizon), skyTint.carry(this.nightGlow))
            .day(skyTint.carry(this.dayZenith), skyTint.carry(this.dayMid), skyTint.carry(this.dayHorizon), skyTint.carry(this.dayGlow))
            .nebula(skyTint.carry(this.nebulaA), skyTint.carry(this.nebulaB), skyTint.carry(this.nebulaC))
            .aurora(skyTint.carry(this.auroraA), skyTint.carry(this.auroraB))
            .planet(skyTint.carry(this.planetA), skyTint.carry(this.planetB), skyTint.carry(this.planetRim))
            .ring(skyTint.carry(this.ringA), skyTint.carry(this.ringB))
            .bodies(skyTint.carry(this.star), skyTint.carry(this.sun), skyTint.carry(this.moon))
            .clouds(skyTint.carry(this.clouds))
            .tint(this.tint);
         skyPalette.lightX = this.lightX;
         skyPalette.lightY = this.lightY;
         skyPalette.lightZ = this.lightZ;
         return skyPalette;
      }
   }

   static SkyPalette byName(String text) {
      for (SkyPalette skyPalette : ALL) {
         if (skyPalette.name.equals(text)) {
            return skyPalette;
         }
      }

      return KOTH;
   }

   public static String[] names() {
      return ALL.stream().map(skyPalette -> skyPalette.name).toArray(String[]::new);
   }

   private SkyPalette night(int zenith, int mid, int horizon, int glow) {
      this.nightZenith = zenith;
      this.nightMid = mid;
      this.nightHorizon = horizon;
      this.nightGlow = glow;
      return this;
   }

   private SkyPalette day(int zenith, int mid, int horizon, int glow) {
      this.dayZenith = zenith;
      this.dayMid = mid;
      this.dayHorizon = horizon;
      this.dayGlow = glow;
      return this;
   }

   private SkyPalette nebula(int nebulaA, int nebulaB, int nebulaC) {
      this.nebulaA = nebulaA;
      this.nebulaB = nebulaB;
      this.nebulaC = nebulaC;
      return this;
   }

   private SkyPalette aurora(int auroraA, int auroraB) {
      this.auroraA = auroraA;
      this.auroraB = auroraB;
      return this;
   }

   private SkyPalette planet(int planetA, int planetB, int planetRim) {
      this.planetA = planetA;
      this.planetB = planetB;
      this.planetRim = planetRim;
      return this;
   }

   private SkyPalette ring(int ringA, int ringB) {
      this.ringA = ringA;
      this.ringB = ringB;
      return this;
   }

   private SkyPalette light(float x, float y, float z) {
      float length = (float)Math.sqrt(x * x + y * y + z * z);
      this.lightX = x / length;
      this.lightY = y / length;
      this.lightZ = z / length;
      return this;
   }

   private SkyPalette bodies(int star, int sun, int moon) {
      this.star = star;
      this.sun = sun;
      this.moon = moon;
      return this;
   }

   private SkyPalette clouds(int clouds) {
      this.clouds = clouds;
      return this;
   }

   private SkyPalette tint(SkyTint.Design design) {
      this.tint = design;
      return this;
   }
}
