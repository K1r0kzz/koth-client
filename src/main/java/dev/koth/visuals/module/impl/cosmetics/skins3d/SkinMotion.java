package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.pose.BendableModelPart;
import dev.koth.visuals.pose.Pose;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Arm;
import org.joml.Vector3f;

public final class SkinMotion {
   private static final Int2ObjectMap<GaitState> STATES = new Int2ObjectOpenHashMap<>();
   private static final Int2ObjectMap<Track> TRACKS = new Int2ObjectOpenHashMap<>();
   private static final Map<SkinPreset, Gait> GAITS = new EnumMap<>(SkinPreset.class);
   private static final Map<VoxelModel.ModelLayers, PoseBridge.LegPose> BUILDS = new IdentityHashMap<>();
   private static final PoseFrame FIGURE = new PoseFrame();
   private static final Pose BASE = new Pose();
   private static final Pose POSE = new Pose();
   private static final SpiderMaskPose.MaskPoseState SHELL = new SpiderMaskPose.MaskPoseState();
   private static final Vector3f PALM = new Vector3f();
   private static final float CROUCH_DROP = 2.1333334F;
   private static long cleanup;
   private static int devHabit;
   private static final ModelPart[] PARTS = new ModelPart[7];

   private SkinMotion() {
   }

   public static void extract(PlayerLikeEntity playerLikeEntity, PlayerEntityRenderState playerEntityRenderState) {
      SkinPreset preset = playerEntityRenderState.skinTextures == null ? null : SkinPreset.sculpted(playerEntityRenderState.skinTextures.body().texturePath());
      Gait gait = preset == null ? null : GAITS.get(preset);
      if (gait != null) {
         Track track = TRACKS.get(playerLikeEntity.getId());
         long now = System.nanoTime();
         if (track == null) {
            track = new Track();
            track.seen = now;
            TRACKS.put(playerLikeEntity.getId(), track);
         }

         float deltaNow = Math.min(0.1F, Math.max(0.0F, (float)(now - track.seen) / 1.0E9F));
         track.seen = now;
         boolean shouldGetY = playerLikeEntity.hasVehicle() || playerLikeEntity.isSwimming() || playerEntityRenderState.isSwimming || playerLikeEntity.isSleeping() || playerEntityRenderState.isGliding || playerEntityRenderState.usingRiptide || playerEntityRenderState.spectator;
         if (!shouldGetY) {
            double y = playerLikeEntity.getY();
            float lastY = track.hadY ? (float)(y - track.lastY) / Math.max(deltaNow, 0.001F) / 20.0F : 0.0F;
            track.lastY = y;
            track.hadY = true;
            boolean flying = playerLikeEntity instanceof PlayerEntity player && player.getAbilities().flying;
            boolean isOnGround = !playerLikeEntity.isOnGround() && !flying && !playerLikeEntity.isClimbing();
            if (isOnGround) {
               if (track.airTime == 0.0F) {
                  track.jumpSide = Math.cos(track.phase) >= 0.0 ? -1.0F : 1.0F;
               }

               track.airTime += deltaNow;
            } else {
               if (track.airTime > 0.32F) {
                  track.landing = 1.0F;
                  track.landingStrength = Math.min(1.0F, 0.35F + (track.airTime - 0.32F) / 0.9F);
               }

               track.airTime = 0.0F;
            }

            track.air = approach(track.air, isOnGround && track.airTime > 0.09F ? 1.0F : 0.0F, deltaNow, 9.0F);
            track.rising = approach(track.rising, lastY > 0.02F ? 1.0F : 0.0F, deltaNow, 7.0F);
            track.sprint = approach(track.sprint, playerLikeEntity.isSprinting() ? 1.0F : 0.0F, deltaNow, 6.0F);
            track.crouch = approach(track.crouch, playerEntityRenderState.isInSneakingPose ? 1.0F : 0.0F, deltaNow, 10.0F);
            track.landing = Math.max(0.0F, track.landing - deltaNow / 0.38F);
            float lastWalk = playerEntityRenderState.limbSwingAnimationProgress;
            float deltaLastWalk = track.hadWalk ? lastWalk - track.lastWalk : 0.0F;
            if (Math.abs(deltaLastWalk) > 4.0F) {
               deltaLastWalk = 0.0F;
            }

            track.lastWalk = lastWalk;
            track.hadWalk = true;
            track.phase = (track.phase + deltaLastWalk * 0.6662F * gait.cadence(track.sprint)) % 6283.1855F;
            GaitState state = new GaitState();
            state.gait = gait;
            state.move = Math.min(1.0F, playerEntityRenderState.limbSwingAmplitude * 1.25F);
            state.sprint = track.sprint;
            state.phase = track.phase;
            state.air = track.air;
            state.rising = track.rising;
            state.jumpSide = track.jumpSide;
            state.landing = envelope(1.0F - track.landing) * track.landingStrength * (track.landing > 0.0F ? 1 : 0);
            state.crouch = track.crouch;
            state.time = playerEntityRenderState.age / 20.0F;
            habits(track, state, gait, preset, deltaNow, playerLikeEntity == MinecraftClient.getInstance().player);
            state.still = track.still;
            state.habit = track.habit;
            state.habitTime = track.habitTime;
            state.rightFree = free(playerEntityRenderState, Arm.RIGHT);
            state.leftFree = free(playerEntityRenderState, Arm.LEFT);
            state.attacking = playerEntityRenderState.handSwingProgress > 0.0F;
            if (preset == SkinPreset.SPIDERMAN && playerLikeEntity == MinecraftClient.getInstance().player) {
               SpiderMask.extract(playerEntityRenderState, state);
            }

            STATES.put(playerEntityRenderState.id, state);
            if (now - cleanup > 5000000000L) {
               cleanup = now;
               TRACKS.values().removeIf(removeIfTrack -> now - removeIfTrack.seen > 10000000000L);
               STATES.keySet().removeIf(number -> !TRACKS.containsKey(number));
            }
         }
      }
   }

   private static void habits(Track track, GaitState state, Gait gait, SkinPreset preset, float deltaNow, boolean sameItem) {
      boolean belowMove = state.move < 0.08F && track.air < 0.1F && track.crouch < 0.5F;
      track.still = belowMove ? track.still + deltaNow : 0.0F;
      if (!belowMove) {
         track.habit = 0;
         track.nextHabit = Math.max(track.nextHabit, 2.5F);
      }

      if (track.habit != 0) {
         track.habitTime = track.habitTime + deltaNow / gait.habitSeconds(track.habit);
         if (track.habitTime >= 1.0F) {
            track.lastHabit = track.habit;
            track.habit = 0;
            track.nextHabit = 5.0F + ThreadLocalRandom.current().nextFloat() * 6.0F;
         }
      } else if (belowMove && gait.habits() > 0) {
         track.nextHabit -= deltaNow;
         if (track.nextHabit <= 0.0F && track.still > 2.5F) {
            int habits = gait.habits();
            int habit = 1 + ThreadLocalRandom.current().nextInt(habits);
            if (habit == track.lastHabit && habits > 1) {
               habit = habit % habits + 1;
            }

            track.habit = habit;
            track.habitTime = 0.0F;
         }
      }

      if (sameItem && devHabit > 0 && devHabit <= gait.habits()) {
         track.habit = devHabit;
         track.habitTime = 0.0F;
         devHabit = 0;
      }

      if (preset == SkinPreset.UWU_GIRL && sameItem) {
         float uwuVoiceSincePlayed = ClientBridge.uwuVoiceSincePlayed();
         float habitSeconds = gait.habitSeconds(1);
         if (uwuVoiceSincePlayed >= 0.0F && uwuVoiceSincePlayed < habitSeconds) {
            track.habit = 1;
            track.habitTime = uwuVoiceSincePlayed / habitSeconds;
         }
      }
   }

   private static boolean free(PlayerEntityRenderState state, Arm arm) {
      ArmPose rightArmPose = arm == Arm.RIGHT ? state.rightArmPose : state.leftArmPose;
      boolean positiveHandSwingProgress = state.handSwingProgress > 0.0F && state.preferredArm == arm;
      return !positiveHandSwingProgress && !state.isUsingItem && (rightArmPose == ArmPose.EMPTY || rightArmPose == ArmPose.ITEM);
   }

   static boolean moves(PlayerEntityRenderState state) {
      return STATES.get(state.id) != null;
   }

   static void pose(PlayerEntityModel model, PlayerEntityRenderState renderState, VoxelModel.ModelLayers modelLayers) {
      GaitState state = STATES.get(renderState.id);
      if (state != null && state.gait != null) {
         PoseFrame frame = read(model, FIGURE);
         Pose base = PoseBridge.read(frame, BASE);
         Pose pose = POSE.set(base);
         state.gait.move(pose, base, state);
         boolean blend = false;
         PoseBridge.write(frame, pose, build(modelLayers), blend ? 1.0F : 1.0F - state.air);
         state.gait.finish(frame, state);
         boolean hasMask = state.mask != 0;
         if (hasMask) {
            SpiderMaskPose.figure(frame, state, SHELL, PALM);
         }

         if (renderState.isInSneakingPose) {
            frame.y[6] = frame.y[6] - 2.1333334F;
         }

         if (!frame.finite()) {
            if (KothBase.DEV) {
               KothBase.LOGGER.warn("3D Skins: a pose broke, the game's is kept");
            }
         } else {
            write(model, frame);
            if (hasMask) {
               SpiderMask.attach(model, renderState, SHELL, frame, PALM);
            }
         }
      }
   }

   static void uncrouch(PlayerEntityModel model) {
      model.body.pitch -= 0.5F;
      model.rightArm.pitch -= 0.4F;
      model.leftArm.pitch -= 0.4F;
      model.rightLeg.originZ -= 4.0F;
      model.leftLeg.originZ -= 4.0F;
      model.head.originY -= 4.2F;
      model.body.originY -= 3.2F;
      model.rightArm.originY -= 3.2F;
      model.leftArm.originY -= 3.2F;
   }

   private static PoseBridge.LegPose build(VoxelModel.ModelLayers modelLayers) {
      PoseBridge.LegPose legPose = BUILDS.get(modelLayers);
      if (legPose == null) {
         if (BUILDS.size() > 32) {
            BUILDS.clear();
         }

         legPose = PoseBridge.LegPose.of(modelLayers.pivots, modelLayers.layers[4], modelLayers.rigidHead);
         BUILDS.put(modelLayers, legPose);
      }

      return legPose;
   }

   private static ModelPart[] parts(PlayerEntityModel model) {
      PARTS[0] = model.head;
      PARTS[1] = model.body;
      PARTS[2] = model.rightArm;
      PARTS[3] = model.leftArm;
      PARTS[4] = model.rightLeg;
      PARTS[5] = model.leftLeg;
      PARTS[6] = model.getRootPart();
      return PARTS;
   }

   private static PoseFrame read(PlayerEntityModel model, PoseFrame frame) {
      ModelPart[] modelParts = parts(model);

      for (int i = 0; i < 7; i++) {
         ModelPart part = modelParts[i];
         frame.x[i] = part.originX;
         frame.y[i] = part.originY;
         frame.z[i] = part.originZ;
         frame.xRot[i] = part.pitch;
         frame.yRot[i] = part.yaw;
         frame.zRot[i] = part.roll;
         frame.xScale[i] = part.xScale;
         frame.yScale[i] = part.yScale;
         frame.zScale[i] = part.zScale;
         frame.bend[i] = ((BendableModelPart)(Object)part).kothv$bend();
      }

      return frame;
   }

   private static void write(PlayerEntityModel model, PoseFrame frame) {
      ModelPart[] modelParts = parts(model);

      for (int i = 0; i < 7; i++) {
         ModelPart part = modelParts[i];
         part.originX = frame.x[i];
         part.originY = frame.y[i];
         part.originZ = frame.z[i];
         part.pitch = frame.xRot[i];
         part.yaw = frame.yRot[i];
         part.roll = frame.zRot[i];
         part.xScale = frame.xScale[i];
         part.yScale = frame.yScale[i];
         part.zScale = frame.zScale[i];
      }

      ((BendableModelPart)(Object)model.rightArm).kothv$bend(frame.bend[2], -1.0F);
      ((BendableModelPart)(Object)model.leftArm).kothv$bend(frame.bend[3], -1.0F);
      ((BendableModelPart)(Object)model.rightLeg).kothv$bend(frame.bend[4], 1.0F);
      ((BendableModelPart)(Object)model.leftLeg).kothv$bend(frame.bend[5], 1.0F);
   }

   static void devHabit(int habit) {
      devHabit = habit;
   }

   public static void clear() {
      TRACKS.clear();
   }

   private static float approach(float approach, float goal, float deltaNow, float rate) {
      return approach + (goal - approach) * (1.0F - (float)Math.exp(-deltaNow * rate));
   }

   private static float envelope(float landing) {
      landing = Math.max(0.0F, Math.min(1.0F, landing));
      if (landing < 0.22F) {
         float envelopeLanding = landing / 0.22F;
         return 1.0F - (1.0F - envelopeLanding) * (1.0F - envelopeLanding) * (1.0F - envelopeLanding);
      } else {
         float envelopeLanding = (landing - 0.22F) / 0.78F;
         return 1.0F - (envelopeLanding < 0.5F ? 4.0F * envelopeLanding * envelopeLanding * envelopeLanding : 1.0F - (float)Math.pow(-2.0F * envelopeLanding + 2.0F, 3.0) / 2.0F);
      }
   }

   static {
      GAITS.put(SkinPreset.PETER_GRIFFIN, new PeterGriffinGait());
      GAITS.put(SkinPreset.SPIDERMAN, new SpiderManGait());
      GAITS.put(SkinPreset.MARIO, new MarioGait());
      GAITS.put(SkinPreset.PIKACHU, new PikachuGait());
      GAITS.put(SkinPreset.SPONGEBOB, new SpongeBobGait());
      GAITS.put(SkinPreset.UWU_GIRL, new UwuGirlGait());
   }

   private static final class Track {
      long seen;
      double lastY;
      boolean hadY;
      float airTime;
      float air;
      float rising;
      float sprint;
      float crouch;
      float landing;
      float landingStrength;
      float jumpSide = 1.0F;
      float lastWalk;
      float phase;
      boolean hadWalk;
      float still;
      float nextHabit = 4.0F;
      int habit;
      int lastHabit;
      float habitTime;
   }
}
