package dev.koth.visuals.module.impl.cosmetics.knives;

import dev.koth.visuals.player.hand.HandTrailRenderer;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

public final class FirstPersonKnifeContext {
   public final AbstractClientPlayerEntity player;
   public final Hand hand;
   public final int side;
   public final float attack;
   public final float equip;
   public final float dt;
   public final float partialTick;
   public final MatrixStack poses;
   public final OrderedRenderCommandQueue collector;
   public final int light;
   public final String camo;
   public final float size;
   public final boolean otherHandFree;
   public final boolean foil;
   private final EntityRenderManager dispatcher;
   private final Matrix4f root;
   private final float holdWeight;
   private final float otherHoldWeight;
   static float holdX = 0.0F;
   static float holdY = 0.18F;
   static float holdZ = -0.04F;
   static float holdPitch = 6.0F;
   static float holdYaw = -25.0F;
   static float holdRoll = -18.0F;
   static float holdSize = 0.88F;
   private static final float PIVOT_X = 0.56F;
   private static final float PIVOT_Y = -0.52F;
   private static final float PIVOT_Z = -0.72F;
   private static final float[] HOLD_WEIGHT = new float[]{1.0F, 1.0F};
   private static final long[] HOLD_SEEN = new long[2];
   private static final Matrix4f IDENTITY = new Matrix4f();

   public FirstPersonKnifeContext(
      AbstractClientPlayerEntity player,
      Hand hand,
      int side,
      float attack,
      float equip,
      float dt,
      float partialTick,
      MatrixStack poses,
      OrderedRenderCommandQueue collector,
      int light,
      String camo,
      float size,
      boolean otherHandFree,
      boolean foil,
      EntityRenderManager dispatcher
   ) {
      this.player = player;
      this.hand = hand;
      this.side = side;
      this.attack = attack;
      this.equip = equip;
      this.dt = dt;
      this.partialTick = partialTick;
      this.poses = poses;
      this.collector = collector;
      this.light = light;
      this.camo = camo;
      this.size = size;
      this.otherHandFree = otherHandFree;
      this.foil = foil;
      this.dispatcher = dispatcher;
      this.root = new Matrix4f(poses.peek().getPositionMatrix());
      this.holdWeight = holdWeight(hand, dt);
      Hand otherHand = hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND;
      this.otherHoldWeight = otherHandFree ? holdWeight(otherHand, dt) : HOLD_WEIGHT[otherHand.ordinal()];
   }

   public boolean slim() {
      return this.player.getSkin().model() == PlayerSkinType.SLIM;
   }

   public Matrix4f arm(Matrix4f matrix4f) {
      return this.armFrame(true, matrix4f);
   }

   public Matrix4f armAtRest(Matrix4f matrix4f) {
      return this.armFrame(false, matrix4f);
   }

   private Matrix4f armFrame(boolean attacking, Matrix4f matrix4f) {
      MatrixStack matrices = new MatrixStack();
      matrices.peek().getPositionMatrix().set(this.root);
      if (this.side < 0) {
         matrices.peek().getPositionMatrix().scale(-1.0F, 1.0F, 1.0F);
      }

      if (attacking && ClientBridge.handMovementSwingsOwned()) {
         ClientBridge.handMovementArmPose(matrices, this.hand, this.side, this.equip);
      } else {
         vanillaArm(matrices, this.side, attacking ? this.attack : 0.0F, this.equip);
      }

      Matrix4f armMatrix = matrices.peek().getPositionMatrix();
      if (this.side < 0) {
         armMatrix.scale(-1.0F, 1.0F, 1.0F);
      }

      Matrix4f mul = new Matrix4f(this.root).invert().mul(armMatrix);
      return hold(this.holdWeight, matrix4f).mul(mul);
   }

   public Matrix4f holdNow(float weight, Matrix4f matrix4f) {
      return hold(this.holdWeight * weight, matrix4f);
   }

   public Matrix4f otherHoldNow(float weight, Matrix4f matrix4f) {
      return hold(this.otherHoldWeight * weight, matrix4f);
   }

   public Matrix4f otherArm(Matrix4f matrix4f) {
      Hand otherHand = this.hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND;
      Matrix4f handInverse = ClientBridge.handMovementPlacement(this.hand, 1, 1.0F, new Matrix4f()).invert();
      Matrix4f otherHandMatrix = ClientBridge.handMovementPlacement(otherHand, 1, 1.0F, new Matrix4f());
      MatrixStack matrices = new MatrixStack();
      vanillaArm(matrices, 1, 0.0F, 0.0F);
      return matrix4f.set(handInverse)
         .scale(-1.0F, 1.0F, 1.0F)
         .mul(otherHandMatrix)
         .mul(hold(this.otherHoldWeight, new Matrix4f()))
         .mul(matrices.peek().getPositionMatrix())
         .scale(-1.0F, 1.0F, 1.0F);
   }

   private static float holdWeight(Hand otherHand, float dt) {
      int index = otherHand.ordinal();
      float target = ClientBridge.handMovementPlacement(otherHand, 1, 1.0F, new Matrix4f()).equals(IDENTITY, 1.0E-4F) ? 1.0F : 0.0F;
      long now = System.nanoTime();
      boolean stale = now - HOLD_SEEN[index] > 250000000L;
      HOLD_SEEN[index] = now;
      HOLD_WEIGHT[index] = stale ? target : HOLD_WEIGHT[index] + (target - HOLD_WEIGHT[index]) * Math.min(1.0F, dt / 0.12F);
      return HOLD_WEIGHT[index];
   }

   static Matrix4f hold(float weight, Matrix4f matrix4f) {
      float scale = 1.0F + (holdSize - 1.0F) * weight;
      return matrix4f.translation(holdX * weight, holdY * weight, -holdZ * weight)
         .translate(0.56F, -0.52F, -0.72F)
         .rotateY(-holdYaw * weight * (float) (Math.PI / 180.0))
         .rotateX(-holdPitch * weight * (float) (Math.PI / 180.0))
         .rotateZ(-holdRoll * weight * (float) (Math.PI / 180.0))
         .scale(scale)
         .translate(-0.56F, 0.52F, 0.72F);
   }

   static void tuneHold(String text) {
      for (String assignment : text.split(",")) {
         String[] split = assignment.split("=");
         float endHoldX = Float.parseFloat(split[1]);
         String tuneHoldText = split[0];
         switch (tuneHoldText) {
            case "x":
               holdX = endHoldX;
               break;
            case "y":
               holdY = endHoldX;
               break;
            case "z":
               holdZ = endHoldX;
               break;
            case "pitch":
               holdPitch = endHoldX;
               break;
            case "yaw":
               holdYaw = endHoldX;
               break;
            case "roll":
               holdRoll = endHoldX;
               break;
            case "size":
               holdSize = endHoldX;
               break;
            default:
               throw new IllegalArgumentException(split[0]);
         }
      }
   }

   public static Matrix4f fistSide(boolean slim, Matrix4f matrix4f) {
      float yOffset = slim ? 2.5F : 2.0F;
      float xOffset = slim ? -0.5F : -1.0F;
      return matrix4f.translation(-0.3125F, yOffset / 16.0F, 0.0F).rotateZ(0.1F).translate(xOffset / 16.0F, 0.53125F, -0.140625F).rotateY((float) Math.PI);
   }

   public Matrix4f fistSide(Matrix4f matrix4f) {
      return fistSide(this.slim(), matrix4f);
   }

   public void drawArm(boolean offHand) {
      if (!this.player.isInvisible()) {
         PlayerEntityRenderer playerRenderer = this.dispatcher.getPlayerRenderer(this.player);
         Identifier texturePath = this.player.getSkin().body().texturePath();
         this.poses.push();
         if (this.side < 0) {
            this.poses.scale(-1.0F, 1.0F, 1.0F);
         }

         if (this.side > 0 != offHand) {
            playerRenderer.renderRightArm(this.poses, this.collector, this.light, texturePath, this.player.isModelPartVisible(PlayerModelPart.RIGHT_SLEEVE));
         } else {
            playerRenderer.renderLeftArm(this.poses, this.collector, this.light, texturePath, this.player.isModelPartVisible(PlayerModelPart.LEFT_SLEEVE));
         }

         this.poses.pop();
      }
   }

   public void trailsWithSwing(boolean enabled) {
      HandTrailRenderer.sweeps(enabled);
   }

   public void trail(HandTrailRenderer.SweepPose sweepState) {
      HandTrailRenderer.sweep(this.hand, sweepState);
   }

   static void vanillaArm(MatrixStack matrices, int side, float swing, float equip) {
      float swingRoot = MathHelper.sqrt(swing);
      float xOffset = -0.3F * MathHelper.sin(swingRoot * (float) Math.PI);
      float yOffset = 0.4F * MathHelper.sin(swingRoot * (float) (Math.PI * 2));
      float zOffset = -0.4F * MathHelper.sin(swing * (float) Math.PI);
      matrices.translate(side * (xOffset + 0.64000005F), yOffset - 0.6F + equip * -0.6F, zOffset - 0.71999997F);
      matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * 45.0F));
      float zRotation = MathHelper.sin(swing * swing * (float) Math.PI);
      float yRotation = MathHelper.sin(swingRoot * (float) Math.PI);
      matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * yRotation * 70.0F));
      matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * zRotation * -20.0F));
      matrices.translate(side * -1.0F, 3.6F, 3.5F);
      matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 120.0F));
      matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(200.0F));
      matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -135.0F));
      matrices.translate(side * 5.6F, 0.0F, 0.0F);
   }
}
