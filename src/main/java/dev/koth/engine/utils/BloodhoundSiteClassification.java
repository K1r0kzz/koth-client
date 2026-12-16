package dev.koth.engine.utils;

public final class BloodhoundSiteClassification {
   private static final int ACTIVITY = 4;
   private static final int PLAYERS = 5;

   private BloodhoundSiteClassification() {
   }

   public static BloodhoundSiteClassification.Result classify(
      int sensitivity, int directStrength, int directSense, int rememberedStrength, int rememberedSense, int[] strengths
   ) {
      if (strengths != null && strengths.length == 6) {
         int minimum = BloodhoundScoring.minimumSenseStrength(sensitivity);
         int minimumCombined = BloodhoundScoring.minimumCombinedStrength(sensitivity);
         int count = 0;
         int sum = 0;
         int mask = 0;
         int strongest = -1;

         for (int i = 0; i < 4; i++) {
            if (strengths[i] > 0) {
               if (strongest < 0 || strengths[i] > strengths[strongest]) {
                  strongest = i;
               }

               if (strengths[i] >= minimum) {
                  count++;
                  sum += strengths[i];
                  mask |= 1 << i;
               }
            }
         }

         BloodhoundSiteClassification.Tier tier = BloodhoundSiteClassification.Tier.NONE;
         int base = 0;
         int coreMask = 0;
         if (directStrength >= 55) {
            tier = BloodhoundSiteClassification.Tier.DIRECT_BASE;
            base = Math.min(100, directStrength);
            coreMask = 1 << directSense;
         } else {
            int combined = 0;
            int combinedMask = 0;
            if (count >= 2 && sum >= minimumCombined) {
               combined = BloodhoundScoring.combinedConfidence(sum, count);
               combinedMask = mask;
            }

            int activity = strengths[4];
            if (strongest >= 0 && strengths[strongest] >= 7 && activity >= 4 && strengths[strongest] + activity >= minimumCombined + 2) {
               int candidate = BloodhoundScoring.combinedConfidence(strengths[strongest] + activity, 2);
               if (candidate > combined) {
                  combined = candidate;
                  combinedMask = 1 << strongest | 16;
               }
            }

            if (rememberedStrength >= 55 && rememberedStrength >= combined) {
               tier = BloodhoundSiteClassification.Tier.CORROBORATED_BASE;
               base = rememberedStrength;
               coreMask = 1 << rememberedSense;
            } else if (combined > 0) {
               tier = BloodhoundSiteClassification.Tier.CORROBORATED_BASE;
               base = combined;
               coreMask = combinedMask;
            } else if (directStrength >= 40) {
               tier = BloodhoundSiteClassification.Tier.LEAD;
               base = Math.min(54, directStrength);
               coreMask = 1 << directSense;
            } else if (strongest >= 0 && (strengths[strongest] >= 5 || count >= 2)) {
               tier = BloodhoundSiteClassification.Tier.LEAD;
               base = Math.min(54, 40 + 2 * strengths[strongest]);
               coreMask = 1 << strongest;
            }
         }

         int extra = 0;

         for (int ix = 0; ix < strengths.length; ix++) {
            if (strengths[ix] > 0 && (coreMask & 1 << ix) == 0) {
               extra += ix == 5 ? Math.min(4, strengths[ix]) : strengths[ix];
            }
         }

         int cap = tier == BloodhoundSiteClassification.Tier.LEAD ? 54 : (tier == BloodhoundSiteClassification.Tier.NONE ? 0 : 100);
         return new BloodhoundSiteClassification.Result(tier, Math.min(cap, base + Math.min(10, extra)), coreMask);
      } else {
         throw new IllegalArgumentException("six senses required");
      }
   }

   public record Result(BloodhoundSiteClassification.Tier tier, int confidence, int coreMask) {
   }

   public static enum Tier {
      DIRECT_BASE,
      CORROBORATED_BASE,
      LEAD,
      NONE;
   }
}
