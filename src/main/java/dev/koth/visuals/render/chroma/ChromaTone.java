package dev.koth.visuals.render.chroma;

public enum ChromaTone {
   LILAC("Lilac", -12897708, -5990462, -263937),
   CREAM("Cream", -12963028, -5529197, -132623),
   NOIR("Noir", -15461354, -8553086, -592138);

   public final String displayName;
   public final int shadow;
   public final int mid;
   public final int light;

   private ChromaTone(String displayName, int shadow, int mid, int light) {
      this.displayName = displayName;
      this.shadow = shadow;
      this.mid = mid;
      this.light = light;
   }

   public static String[] names() {
      ChromaTone[] chromaTones = values();
      String[] names = new String[chromaTones.length];

      for (int i = 0; i < chromaTones.length; i++) {
         names[i] = chromaTones[i].displayName;
      }

      return names;
   }

   public static ChromaTone of(String text) {
      for (ChromaTone of : values()) {
         if (of.displayName.equals(text)) {
            return of;
         }
      }

      return LILAC;
   }
}
