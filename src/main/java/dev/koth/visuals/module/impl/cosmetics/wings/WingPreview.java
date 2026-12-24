package dev.koth.visuals.module.impl.cosmetics.wings;

import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.Canvas;

import dev.koth.visuals.module.impl.cosmetics.WingsModule;
public final class WingPreview {
   private static final WingDesign[] DESIGNS = WingDesign.values();
   private final WingStudioRenderer studio = new WingStudioRenderer();
   private final WingPreview.PreviewRigs rigs = new WingPreview.PreviewRigs();

   public static int count() {
      return DESIGNS.length;
   }

   public static String label(int index) {
      return DESIGNS[index].label;
   }

   public static String family(int index) {
      return DESIGNS[index].family;
   }

   public static int accent(int index) {
      return DESIGNS[index].accent;
   }

   public static boolean tinted(int index) {
      return true;
   }

   public void draw(Canvas canvas, int designIndex, float x, float y, float width, float height, float hoverAmount, float time) {
      WingDesign design = DESIGNS[designIndex];
      WingsModule wingsModule = ModuleManager.WINGS;
      WingRig wingRig = this.rigs.step(design, hoverAmount, time);
      this.studio.build(design, wingRig.left, wingRig.right, 1.0F, wingsModule.colour.get(), wingsModule.glow.get().floatValue() * 0.8F, 0.0F, wingRig.time());
      this.studio.card(canvas, design, x, y, width, height, hoverAmount, time);
   }

   static final class PreviewRigs {
      private final WingRig[] rigs = new WingRig[WingPreview.DESIGNS.length];
      private final float[] last = new float[WingPreview.DESIGNS.length];
      private final float[] pointed = new float[WingPreview.DESIGNS.length];
      private final WingRig.FlightInput in = new WingRig.FlightInput();

      WingRig step(WingDesign design, float hoverAmount, float time) {
         int index = design.ordinal();
         WingRig rig = this.rigs[index];
         if (rig == null) {
            rig = this.rigs[index] = new WingRig();
            this.last[index] = time;
         }

         WingRig.FlightInput flightInput = this.in;
         flightInput.dt = Math.max(0.0F, Math.min(0.1F, time - this.last[index]));
         this.last[index] = time;
         flightInput.restOpen = true;
         flightInput.kind = design.kind;
         flightInput.ground = true;
         if (hoverAmount > 0.5F && this.pointed[index] <= 0.5F) {
            rig.act(WingRig.FlightState.FLAP, 0.9F);
         }

         this.pointed[index] = hoverAmount;
         if (flightInput.dt > 0.0F) {
            rig.update(flightInput);
         }

         return rig;
      }
   }
}
