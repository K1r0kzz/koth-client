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

public final class WingPose {
   public float spread;
   public float roll;
   public float yaw;
   public float pitch;
   public float camber;
   public float featherTwist;
   public float featherFlex;
   public float impactFlutter;
   public float airflowFlutter;
   public float scale = 1.0F;

   public WingPose set(WingPose source) {
      this.spread = source.spread;
      this.roll = source.roll;
      this.yaw = source.yaw;
      this.pitch = source.pitch;
      this.camber = source.camber;
      this.featherTwist = source.featherTwist;
      this.featherFlex = source.featherFlex;
      this.impactFlutter = source.impactFlutter;
      this.airflowFlutter = source.airflowFlutter;
      this.scale = source.scale;
      return this;
   }
}
