package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.pose.Pose;

public interface Gait {
   float cadence(float sprint);

   default int habits() {
      return 0;
   }

   default float habitSeconds(int habit) {
      return 3.0F;
   }

   void move(Pose pose, Pose base, GaitState state);

   default void finish(PoseFrame frame, GaitState state) {
   }
}
