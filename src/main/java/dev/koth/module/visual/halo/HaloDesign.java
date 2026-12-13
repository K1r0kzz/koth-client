package dev.koth.module.visual.halo;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

// Geometry ported from KOTH.

public enum HaloDesign {
   SERAPH("Seraph", "Celestial", "A ring of soft light, your colour glowing round it", -924417, 0.0F, 0.0F, 0.0F),
   SIGIL("Sigil", "Arcane", "Two rings of light, the outer one broken into arcs that turn slowly", -3561473, 0.0F, 0.0F, 0.0F),
   CROWN("Crown", "Royal", "Spires of light rise from the ring, a wave of light running round", -7512, 0.0F, 0.0F, 2.6F),
   STARDUST("Stardust", "Cosmic", "A band of tiny stars drifting round your head, twinkling", -4597761, 0.0F, 0.8F, 0.8F),
   ECLIPSE("Eclipse", "Shadow", "A dark ring, light spilling round its edge", -6521857, 0.0F, 0.15F, 0.3F),
   FALLEN("Fallen", "Broken", "A cracked halo, its pieces drifting apart, the breaks still glowing", -23618, 7.0F, 0.45F, 1.6F);

   public final String label;
   public final String category;
   public final String description;
   public final int accentColor;
   public final float tiltDegrees;
   public final float ringWidthAdjustment;
   public final float axisOffset;

   HaloDesign(
      String label,
      String category,
      String description,
      int accentColor,
      float tiltDegrees,
      float ringWidthAdjustment,
      float axisOffset
   ) {
      this.label = label;
      this.category = category;
      this.description = description;
      this.accentColor = accentColor;
      this.tiltDegrees = tiltDegrees;
      this.ringWidthAdjustment = ringWidthAdjustment;
      this.axisOffset = axisOffset;
   }

   public static String[] labels() {
      HaloDesign[] designs = values();
      String[] labels = new String[designs.length];

      for (int index = 0; index < designs.length; index++) {
         labels[index] = designs[index].label;
      }

      return labels;
   }

   public static HaloDesign byLabel(String label) {
      for (HaloDesign design : values()) {
         if (design.label.equals(label)) {
            return design;
         }
      }

      return SERAPH;
   }
}
