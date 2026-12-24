package dev.koth.visuals.pose;

public interface BendableModelPart {
   float kothv$bend();

   float kothv$bendDirection();

   void kothv$bend(float bend, float axis);
}
