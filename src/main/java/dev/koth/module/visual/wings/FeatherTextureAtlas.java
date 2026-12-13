// Adapted from the KOTH Wings implementation for Fabric 1.21.11.
package dev.koth.module.visual.wings;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

public final class FeatherTextureAtlas {
   private static final int ATLAS_SIZE = 1024;
   public enum FeatherKind {
      PRIMARY(0, 0, 128, 512),
      SECONDARY(128, 0, 128, 512),
      TERTIAL(256, 0, 128, 512),
      COVERT(384, 0, 128, 256),
      DOWN(384, 256, 128, 128),
      SPARK(384, 384, 128, 128),
      FORE(512, 0, 512, 512),
      HIND(512, 512, 512, 512);

      public final float uMin;
      public final float vMin;
      public final float uMax;
      public final float vMax;

      FeatherKind(int pixelX, int pixelY, int width, int height) {
         this.uMin = pixelX / (float)ATLAS_SIZE;
         this.vMin = pixelY / (float)ATLAS_SIZE;
         this.uMax = (pixelX + width) / (float)ATLAS_SIZE;
         this.vMax = (pixelY + height) / (float)ATLAS_SIZE;
      }

      public float interpolateU(float fraction) {
         return this.uMin + (this.uMax - this.uMin) * fraction;
      }

      public float interpolateV(float fraction) {
         return this.vMax + (this.vMin - this.vMax) * fraction;
      }
   }

}
