package dev.koth.visuals.module.impl.cosmetics.skins3d;

public final class GaitState {
   public Gait gait;
   public float move;
   public float sprint;
   public float phase;
   public float air;
   public float rising;
   public float landing;
   public float jumpSide = 1.0F;
   public float crouch;
   public float time;
   public float still;
   public int habit;
   public float habitTime;
   public boolean rightFree = true;
   public boolean leftFree = true;
   public boolean attacking;
   public int mask;
   public float maskTime;
   public final float[] maskDir = new float[]{0.0F, 0.5F, -0.87F};
   public float maskYaw;
   public float maskPitch;

   public float idle() {
      return (1.0F - this.move) * (1.0F - this.air);
   }

   public float ground() {
      return this.move * (1.0F - this.air);
   }
}
