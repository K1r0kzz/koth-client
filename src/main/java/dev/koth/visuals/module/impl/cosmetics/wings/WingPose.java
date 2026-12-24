package dev.koth.visuals.module.impl.cosmetics.wings;

final class WingPose {
   float raise;
   float stroke;
   float twist;
   float sweep;
   float fold;
   float elbowBend;
   float wristBend;
   float fan;
   float curl;
   float lagRaise;
   float lagStroke;
   float ruffle;
   float flutter;
   float billow;
   float clock;

   void set(WingPose held) {
      this.raise = held.raise;
      this.stroke = held.stroke;
      this.twist = held.twist;
      this.sweep = held.sweep;
      this.fold = held.fold;
      this.elbowBend = held.elbowBend;
      this.wristBend = held.wristBend;
      this.fan = held.fan;
      this.curl = held.curl;
      this.lagRaise = held.lagRaise;
      this.lagStroke = held.lagStroke;
      this.ruffle = held.ruffle;
      this.flutter = held.flutter;
      this.billow = held.billow;
      this.clock = held.clock;
   }
}
