package dev.koth.engine.utils.visualfx;

public final class HaloDesigns {
   public static final String[] STYLES = new String[]{"Classic", "Double Ring", "Crescent", "Segmented", "Crown", "Orbital"};

   public static void draw(String style, double radius, double thickness, double time, HaloDesigns.Quad out) {
      int rings = !style.equals("Double Ring") && !style.equals("Orbital") ? 1 : 2;

      for (int ring = 0; ring < rings; ring++) {
         for (int i = 0; i < 48; i++) {
            if ((!style.equals("Segmented") || i % 6 < 5) && (!style.equals("Crescent") || i < 38)) {
               for (int j = 0; j < 6; j++) {
                  HaloDesigns.Point[] p = new HaloDesigns.Point[4];

                  for (int corner = 0; corner < 4; corner++) {
                     double u = (i + (corner != 1 && corner != 2 ? 0 : 1)) / 48.0;
                     double a = u * Math.PI * 2.0 + (style.equals("Classic") ? 0.0 : time * 0.45);
                     double b = (j + (corner >= 2 ? 1 : 0)) * Math.PI * 2.0 / 6.0;
                     double tube = thickness;
                     if (style.equals("Crescent")) {
                        tube = thickness * (0.12 + 0.88 * Math.pow(Math.sin(Math.PI * u / 0.7916666666666666), 0.65));
                     }

                     double major = radius * (style.equals("Double Ring") ? (ring == 0 ? 1.0 : 0.73) : 1.0);
                     double r = major + tube * Math.cos(b);
                     double y = tube * Math.sin(b);
                     if (style.equals("Double Ring")) {
                        y += ring == 0 ? -0.035 : 0.035;
                     }

                     if (style.equals("Crown")) {
                        y -= radius * 0.4 * Math.pow(0.5 + 0.5 * Math.cos(u * Math.PI * 16.0), 4.0);
                     }

                     double x = Math.cos(a) * r;
                     double z = Math.sin(a) * r;
                     if (style.equals("Orbital")) {
                        double tilt = ring == 0 ? 0.4 : -0.4;
                        double yy = y * Math.cos(tilt) - z * Math.sin(tilt);
                        z = y * Math.sin(tilt) + z * Math.cos(tilt);
                        y = yy;
                     }

                     p[corner] = new HaloDesigns.Point(x, y, z);
                  }

                  double shade = 0.66 + 0.34 * (0.5 + 0.5 * Math.cos((j + 0.5) * Math.PI / 3.0));
                  out.add(p[0], p[1], p[2], p[3], i / 48.0, shade);
               }
            }
         }
      }
   }

   private HaloDesigns() {
   }

   public record Point(double x, double y, double z) {
   }

   @FunctionalInterface
   public interface Quad {
      void add(HaloDesigns.Point var1, HaloDesigns.Point var2, HaloDesigns.Point var3, HaloDesigns.Point var4, double var5, double var7);
   }
}
