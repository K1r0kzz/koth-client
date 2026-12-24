package dev.koth.visuals.module.impl.cosmetics.skins3d;

import java.util.Arrays;

public final class PoseFrame {
   public static final int HEAD = 0;
   public static final int BODY = 1;
   public static final int RIGHT_ARM = 2;
   public static final int LEFT_ARM = 3;
   public static final int RIGHT_LEG = 4;
   public static final int LEFT_LEG = 5;
   public static final int ROOT = 6;
   public static final int PIECES = 7;
   public final float[] x = new float[7];
   public final float[] y = new float[7];
   public final float[] z = new float[7];
   public final float[] xRot = new float[7];
   public final float[] yRot = new float[7];
   public final float[] zRot = new float[7];
   public final float[] xScale = new float[7];
   public final float[] yScale = new float[7];
   public final float[] zScale = new float[7];
   public final float[] bend = new float[7];

   public PoseFrame() {
      Arrays.fill(this.xScale, 1.0F);
      Arrays.fill(this.yScale, 1.0F);
      Arrays.fill(this.zScale, 1.0F);
   }

   public static PoseFrame rest(float[][] entries) {
      PoseFrame poseFrame = new PoseFrame();

      for (int i = 0; i < 6; i++) {
         poseFrame.x[i] = entries[i][0];
         poseFrame.y[i] = entries[i][1];
         poseFrame.z[i] = entries[i][2];
      }

      return poseFrame;
   }

   public PoseFrame set(PoseFrame poseFrame) {
      System.arraycopy(poseFrame.x, 0, this.x, 0, 7);
      System.arraycopy(poseFrame.y, 0, this.y, 0, 7);
      System.arraycopy(poseFrame.z, 0, this.z, 0, 7);
      System.arraycopy(poseFrame.xRot, 0, this.xRot, 0, 7);
      System.arraycopy(poseFrame.yRot, 0, this.yRot, 0, 7);
      System.arraycopy(poseFrame.zRot, 0, this.zRot, 0, 7);
      System.arraycopy(poseFrame.xScale, 0, this.xScale, 0, 7);
      System.arraycopy(poseFrame.yScale, 0, this.yScale, 0, 7);
      System.arraycopy(poseFrame.zScale, 0, this.zScale, 0, 7);
      System.arraycopy(poseFrame.bend, 0, this.bend, 0, 7);
      return this;
   }

   public boolean finite() {
      for (int i = 0; i < 7; i++) {
         float rotation = this.x[i]
            + this.y[i]
            + this.z[i]
            + this.xRot[i]
            + this.yRot[i]
            + this.zRot[i]
            + this.xScale[i]
            + this.yScale[i]
            + this.zScale[i]
            + this.bend[i];
         if (!Float.isFinite(rotation)) {
            return false;
         }
      }

      return true;
   }
}
