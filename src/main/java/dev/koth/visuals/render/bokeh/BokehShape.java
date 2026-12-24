package dev.koth.visuals.render.bokeh;

public enum BokehShape {
   ROUND("Round", "Soft round discs, the classic creamy look."),
   OVAL("Oval", "Tall ovals, as a cinema lens draws them."),
   BLADES("Blades", "Six softly curved blades, like a stopped-down aperture."),
   STAR("Star", "Every light becomes a little KOTH star."),
   HEART("Heart", "Every light becomes a soft little heart.");

   public final String displayName;
   public final String description;

   private BokehShape(String displayName, String description) {
      this.displayName = displayName;
      this.description = description;
   }

   public static String[] names() {
      BokehShape[] bokehShapes = values();
      String[] names = new String[bokehShapes.length];

      for (int i = 0; i < bokehShapes.length; i++) {
         names[i] = bokehShapes[i].displayName;
      }

      return names;
   }
}
