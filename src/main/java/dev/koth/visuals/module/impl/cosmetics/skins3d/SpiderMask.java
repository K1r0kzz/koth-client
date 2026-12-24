package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.model.BipedEntityModel.ArmPose;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Arm;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;

public final class SpiderMask {
   private static final int NONE = 0;
   private static final int REMOVE = 1;
   private static final int PICKUP = 2;
   private static final double REACH = 6.0;
   @Nullable
   private static MaskStore store;
   @Nullable
   private static MaskStore.DropEntry state;
   @Nullable
   private static ClientWorld level;
   private static String world = "";
   private static int action;
   private static int ticks;
   private static boolean frozen;
   @Nullable
   private static Vec3d hand;
   private static long handAt;
   @Nullable
   private static Vec3d webbedFrom;
   private static final Matrix4f M = new Matrix4f();
   private static final Vector3f V = new Vector3f();

   private SpiderMask() {
   }

   public static boolean unmasked() {
      if (state == null) {
         return false;
      } else {
         return action != 0 ? SpiderMaskPose.bare(move(), time(partial())) : state.drop != null;
      }
   }

   static boolean active() {
      MinecraftClient client = MinecraftClient.getInstance();
      return client.player != null
         && client.world != null
         && client.player.isAlive()
         && !client.player.isSpectator()
         && ModuleManager.SKINS_3D.enabled()
         && ModuleManager.SKINS_3D.preset() == SkinPreset.SPIDERMAN
         && SkinPreset.spiderTexture(client.player.getSkin().body().texturePath());
   }

   public static boolean onKey(int key) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (ModuleManager.SKINS_3D.maskKey.matches(key) && client.currentScreen == null && client.getOverlay() == null && active()) {
         use();
         return true;
      } else {
         return false;
      }
   }

   private static void use() {
      if (state != null && action == 0) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (state.drop == null) {
            action = 1;
         } else {
            MaskDrop drop = state.drop;
            boolean shouldGetEntityPos = state.dimension.equals(dimension());
            Vec3d position = new Vec3d(drop.x, drop.y + 0.05, drop.z);
            double distanceTo = shouldGetEntityPos ? client.player.getEntityPos().distanceTo(position) : Double.POSITIVE_INFINITY;
            if (!shouldGetEntityPos || distanceTo > 6.0 || !inSight(position)) {
               client.player
                  .sendMessage(
                     shouldGetEntityPos
                        ? Text.translatable("kothgfx.spiderman.mask_distance", new Object[]{Math.round(distanceTo)})
                        : Text.translatable("kothgfx.spiderman.mask_other_dimension"),
                     true
                  );
               return;
            }

            if (!drop.resting) {
               return;
            }

            action = 2;
            webbedFrom = position;
         }

         ticks = 0;
      }
   }

   private static boolean inSight(Vec3d position) {
      MinecraftClient client = MinecraftClient.getInstance();
      Vec3d eyePos = client.player.getEyePos();
      BlockHitResult raycast = client.world.raycast(new RaycastContext(eyePos, position, ShapeType.COLLIDER, FluidHandling.NONE, client.player));
      return raycast.getType() == Type.MISS || raycast.getPos().squaredDistanceTo(position) < 0.12249999999999998;
   }

   public static void tick(MinecraftClient client) {
      if (client.world != null && client.player != null) {
         if (client.world != level) {
            enter(client);
         }

         if (state != null && !client.isPaused() && !frozen) {
            if (ModuleManager.SKINS_3D.enabled() && ModuleManager.SKINS_3D.preset() == SkinPreset.SPIDERMAN) {
               SkinModelCache.get(SkinPreset.SPIDER_FACE_TEXTURE, false);
               SkinModelCache.model(SkinPreset.SPIDER_SHELL_MODEL);
               SkinModelCache.model(SkinPreset.SPIDER_DROP_MODEL);
            }

            if (action != 0 && !active()) {
               cancelAction();
            }

            if (action == 1) {
               int minAt = ticks++;
               if (passed(minAt, 0.3F)) {
                  cloth(0.35F, 0.85F);
               }

               if (passed(minAt, 0.95F)) {
                  cloth(0.5F, 1.35F);
               }

               if (ticks >= at(1.85F) && state.drop == null) {
                  release(client);
               }

               if (ticks >= at(2.3F)) {
                  action = 0;
               }
            } else if (action == 2) {
               int minAt = ticks++;
               if (passed(minAt, 0.3F)) {
                  sound(SoundEvents.ENTITY_FISHING_BOBBER_THROW, 0.6F, 1.75F);
               }

               if (ticks >= at(0.6F) && state.drop != null) {
                  state.drop = null;
                  save();
                  cloth(0.45F, 1.6F);
                  if (KothBase.DEV) {
                     KothBase.LOGGER.info("Spider mask: webbed back into his hand");
                  }
               }

               if (passed(minAt, 1.35F)) {
                  cloth(0.55F, 1.0F);
                  if (KothBase.DEV) {
                     KothBase.LOGGER.info("Spider mask: picked up and worn");
                  }
               }

               if (ticks >= at(1.95F)) {
                  action = 0;
                  webbedFrom = null;
               }
            }

            MaskDrop drop = state.drop;
            if (drop != null && action != 2 && state.dimension.equals(dimension()) && client.world.isChunkLoaded(BlockPos.ofFloored(drop.x, drop.y, drop.z))) {
               boolean resting = drop.resting;
               drop.tick((value, startY, tickValue, x, y, z) -> {
                  Box box = new Box(value - 0.205, startY, tickValue - 0.27, value + 0.205, startY + 0.075, tickValue + 0.27);
                  Vec3d adjustMovementForCollisions = Entity.adjustMovementForCollisions(null, new Vec3d(x, y, z), box, client.world, List.of());
                  return new MaskDrop.DropPoint(adjustMovementForCollisions.x, adjustMovementForCollisions.y, adjustMovementForCollisions.z);
               });
               if (drop.y < client.world.getBottomY() - 32) {
                  state.drop = null;
                  action = 0;
                  save();
               } else if (resting != drop.resting) {
                  save();
                  if (KothBase.DEV && drop.resting) {
                     KothBase.LOGGER.info("Spider mask: resting at {},{},{}", new Object[]{drop.x, drop.y, drop.z});
                  }
               }
            }
         }
      } else {
         if (level != null) {
            leave();
         }
      }
   }

   private static void release(MinecraftClient client) {
      Vec3d position = palm(1.0F);
      double bodyYaw = Math.toRadians(client.player.bodyYaw);
      Vec3d releasePosition = new Vec3d(-Math.sin(bodyYaw) * 0.2, 0.13, Math.cos(bodyYaw) * 0.2);
      state.dimension = dimension();
      state.drop = new MaskDrop(position.x, position.y - 0.1, position.z, releasePosition.x, releasePosition.y, releasePosition.z, (float)Math.toRadians(-client.player.bodyYaw));
      save();
      sound(SoundEvents.ENTITY_SNOWBALL_THROW, 0.35F, 1.25F);
      if (KothBase.DEV) {
         KothBase.LOGGER.info("Spider mask: thrown in {} at {},{},{}", new Object[]{state.dimension, position.x, position.y, position.z});
      }
   }

   private static int at(float seconds) {
      return Math.round(seconds * 20.0F);
   }

   private static boolean passed(int minAt, float seconds) {
      return minAt < at(seconds) && minAt + 1 >= at(seconds);
   }

   private static void cloth(float volume, float pitch) {
      sound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER.value(), volume, pitch);
   }

   private static void sound(SoundEvent sound, float volume, float pitch) {
      // The ported sounds were taken out; Minecraft's own stay.
   }

   private static void enter(MinecraftClient client) {
      cancelAction();
      String formatHex;
      if (client.getServer() != null) {
         formatHex = "singleplayer:" + client.getServer().getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize();
      } else if (client.getCurrentServerEntry() != null) {
         formatHex = "server:" + client.getCurrentServerEntry().address.trim().toLowerCase(Locale.ROOT);
      } else {
         formatHex = "connection:" + client.player.networkHandler.getConnection().getAddress();
      }

      try {
         formatHex = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(formatHex.getBytes(StandardCharsets.UTF_8)));
         if (store == null) {
            store = new MaskStore(FabricLoader.getInstance().getConfigDir().resolve("kothgfx/spiderman-masks.json"));

            try {
               store.load();
            } catch (IOException exception) {
               KothBase.LOGGER.warn("Could not read costume masks", exception);
            }
         }

         if (!formatHex.equals(world)) {
            save();
            world = formatHex;
            state = store.world(world);
         }

         level = client.world;
      } catch (NoSuchAlgorithmException noSuchAlgorithmException) {
         throw new IllegalStateException(noSuchAlgorithmException);
      }
   }

   private static String dimension() {
      return level == null ? "" : level.getRegistryKey().getValue().toString();
   }

   public static void cancelAction() {
      action = 0;
      ticks = 0;
      frozen = false;
      webbedFrom = null;
   }

   public static void leave() {
      cancelAction();
      save();
      level = null;
      state = null;
      world = "";
      hand = null;
   }

   private static void save() {
      if (store != null) {
         try {
            store.save();
         } catch (IOException exception) {
            KothBase.LOGGER.warn("Could not save costume masks", exception);
         }
      }
   }

   private static int move() {
      return action == 1 ? 1 : (action == 2 ? 2 : 0);
   }

   private static float time(float partial) {
      return (ticks + (frozen ? 0.0F : partial)) / 20.0F;
   }

   private static float partial() {
      return MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false);
   }

   static void extract(PlayerEntityRenderState playerEntityRenderState, GaitState gaitState) {
      if (action != 0 && state != null) {
         gaitState.mask = move();
         gaitState.maskTime = time(partial());
         float maskTime = gaitState.maskTime;
         boolean belowMaskTime = action == 1 ? maskTime < 2.0F : maskTime < 1.7F;
         boolean sameAction = action == 2 && maskTime > 0.6F && maskTime < 1.7F;
         if (belowMaskTime) {
            playerEntityRenderState.rightHandItemState.clear();
            playerEntityRenderState.rightHandItem = ItemStack.EMPTY;
            playerEntityRenderState.rightArmPose = ArmPose.EMPTY;
            gaitState.rightFree = playerEntityRenderState.handSwingProgress <= 0.0F || playerEntityRenderState.preferredArm != Arm.RIGHT;
         }

         if (sameAction) {
            playerEntityRenderState.leftHandItemState.clear();
            playerEntityRenderState.leftHandItem = ItemStack.EMPTY;
            playerEntityRenderState.leftArmPose = ArmPose.EMPTY;
            gaitState.leftFree = playerEntityRenderState.handSwingProgress <= 0.0F || playerEntityRenderState.preferredArm != Arm.LEFT;
         }

         MaskDrop drop = state.drop;
         if (action == 2 && drop != null) {
            Vec3d position = new Vec3d(playerEntityRenderState.x, playerEntityRenderState.y + 1.3 * playerEntityRenderState.baseScale, playerEntityRenderState.z);
            Vector3f normalize = toModel(new Vec3d(drop.x, drop.y + 0.05, drop.z).subtract(position), playerEntityRenderState.bodyYaw).normalize();
            gaitState.maskDir[0] = normalize.x;
            gaitState.maskDir[1] = normalize.y;
            gaitState.maskDir[2] = normalize.z;
            gaitState.maskYaw = Math.clamp((float)Math.atan2(-normalize.x, -normalize.z), -1.1F, 1.1F);
            gaitState.maskPitch = Math.clamp((float)Math.atan2(normalize.y, Math.hypot(normalize.x, normalize.z)), -0.6F, 1.0F);
         }
      }
   }

   static void attach(PlayerEntityModel model, PlayerEntityRenderState renderState, SpiderMaskPose.MaskPoseState maskPoseState, PoseFrame frame, Vector3f vector3f) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player != null && renderState.id == client.player.getId()) {
         if (maskPoseState.shown) {
            VoxelModel.ModelLayers modelLayers = SkinModelCache.model(maskPoseState.folded ? SkinPreset.SPIDER_DROP_MODEL : SkinPreset.SPIDER_SHELL_MODEL);
            if (modelLayers != null) {
               ModelPart hat = model.hat;
               ((ModelPartAccess)(Object)hat).kothv$voxels(modelLayers.layers[0]);
               hat.visible = true;
               hat.originX = maskPoseState.x;
               hat.originY = maskPoseState.y;
               hat.originZ = maskPoseState.z;
               hat.pitch = maskPoseState.xRot;
               hat.yaw = maskPoseState.yRot;
               hat.roll = maskPoseState.zRot;
               hat.xScale = maskPoseState.xScale;
               hat.yScale = maskPoseState.yScale;
               hat.zScale = maskPoseState.zScale;
            }
         }

         int frameXIndex = 6;
         M.translation(frame.x[frameXIndex], frame.y[frameXIndex], frame.z[frameXIndex])
            .rotateZYX(frame.zRot[frameXIndex], frame.yRot[frameXIndex], frame.xRot[frameXIndex])
            .transformPosition(V.set(vector3f));
         double localX = -V.x / 16.0F * 0.9375;
         double localY = -(V.y / 16.0F - 1.501) * 0.9375;
         double localZ = V.z / 16.0F * 0.9375;
         double bodyYaw = Math.toRadians(180.0F - renderState.bodyYaw);
         double cos = Math.cos(bodyYaw);
         double sin = Math.sin(bodyYaw);
         double attachCos = localX * cos + localZ * sin;
         double attachSin = -localX * sin + localZ * cos;
         double baseScale = renderState.baseScale;
         double attachBaseScale = renderState.isInSneakingPose ? -0.125 * baseScale : 0.0;
         hand = new Vec3d(renderState.x + attachCos * baseScale, renderState.y + attachBaseScale + localY * baseScale, renderState.z + attachSin * baseScale);
         handAt = System.nanoTime();
      }
   }

   private static Vector3f toModel(Vec3d subtract, float bodyYaw) {
      double toModelBodyYaw = -Math.toRadians(180.0F - bodyYaw);
      double cos = Math.cos(toModelBodyYaw);
      double sin = Math.sin(toModelBodyYaw);
      double subtractX = subtract.x * cos + subtract.z * sin;
      double endSubtractX = -subtract.x * sin + subtract.z * cos;
      return new Vector3f((float)(-subtractX), (float)(-subtract.y), (float)endSubtractX);
   }

   private static Vec3d palm(float tickProgress) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (hand != null && System.nanoTime() - handAt < 150000000L) {
         return hand;
      } else {
         Vec3d position = forward();
         Vec3d palmPosition = new Vec3d(-position.z, 0.0, position.x);
         Vec3d end = client.player
            .getLerpedPos(tickProgress)
            .add(0.0, (client.player.isInSneakingPose() ? 1.05 : 1.3) * size(), 0.0)
            .add(position.multiply(0.45))
            .add(palmPosition.multiply(-0.25));
         Vec3d cameraPosVec = client.player.getCameraPosVec(tickProgress);
         BlockHitResult raycast = client.world.raycast(new RaycastContext(cameraPosVec, end, ShapeType.COLLIDER, FluidHandling.NONE, client.player));
         return raycast.getType() != Type.MISS ? cameraPosVec.lerp(raycast.getPos(), 0.45) : end;
      }
   }

   public static void handPose(ModelPart modelPart) {
      if (action != 0 && active()) {
         float time = time(partial());
         if (action == 1) {
            float hold = hold(time / 0.95F, 0.3F, 0.25F);
            modelPart.pitch -= 1.1F * hold;
            modelPart.roll -= 0.25F * hold;
            float handPoseHold = hold((time - 1.6F) / 0.5F, 0.4F, 0.6F);
            modelPart.pitch -= 0.5F * handPoseHold;
         } else {
            float hold = hold(time / 0.6F, 0.3F, 0.3F);
            modelPart.pitch -= 0.35F * hold;
            float handPoseHold = hold((time - 0.6F) / 1.35F, 0.3F, 0.35F);
            modelPart.pitch -= 1.0F * handPoseHold;
            modelPart.roll -= 0.2F * handPoseHold;
         }
      }
   }

   private static float hold(float time, float rise, float fall) {
      if (time <= 0.0F || time >= 1.0F) {
         return 0.0F;
      } else if (time < rise) {
         return smooth(time / rise);
      } else {
         return time > 1.0F - fall ? smooth((1.0F - time) / fall) : 1.0F;
      }
   }

   private static float smooth(float progress) {
      progress = Math.clamp(progress, 0.0F, 1.0F);
      return progress * progress * (3.0F - 2.0F * progress);
   }

   static boolean resting() {
      return action == 0 && state != null && state.drop != null && state.drop.resting;
   }

   @Nullable
   static SpiderMask.MaskState visual(float tickProgress) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (state != null && client.player != null) {
         MaskDrop drop = state.drop;
         if (drop != null && state.dimension.equals(dimension())) {
            if (action == 2) {
               float time = time(tickProgress);
               float landAt = 0.34F;
               if (time >= 0.6F) {
                  return null;
               }

               if (time >= landAt) {
                  float deltaTime = Math.clamp((time - landAt) / (0.6F - landAt), 0.0F, 1.0F);
                  return new SpiderMask.MaskState(false, flight(deltaTime, tickProgress), drop.yaw + 5.5F * deltaTime, -1.3F * deltaTime, 0.6F * (float)Math.sin(Math.PI * deltaTime), 1.0F);
               }
            }

            return new SpiderMask.MaskState(
               false,
               new Vec3d(lerp(drop.oldX, drop.x, tickProgress), lerp(drop.oldY, drop.y, tickProgress), lerp(drop.oldZ, drop.z, tickProgress)),
               (float)lerp(drop.oldYaw, drop.yaw, tickProgress),
               (float)lerp(drop.oldPitch, drop.pitch, tickProgress),
               (float)lerp(drop.oldRoll, drop.roll, tickProgress),
               1.0F
            );
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private static Vec3d flight(float flightDeltaTime, float tickProgress) {
      Vec3d position = webbedFrom != null ? webbedFrom : new Vec3d(state.drop.x, state.drop.y, state.drop.z);
      Vec3d to = palm(tickProgress).add(0.0, -0.12, 0.0);
      float deltaTime = 1.0F - (1.0F - flightDeltaTime) * (1.0F - flightDeltaTime);
      Vec3d flightTo = position.lerp(to, 0.5).add(0.0, 0.35 + 0.08 * position.distanceTo(to), 0.0);
      Vec3d otherDeltaTime = position.lerp(flightTo, deltaTime);
      Vec3d flightPosition = flightTo.lerp(to, deltaTime);
      return otherDeltaTime.lerp(flightPosition, deltaTime);
   }

   @Nullable
   static SpiderMask.WebStrand web(float tickProgress) {
      if (action == 2 && state != null && state.drop != null) {
         float time = time(tickProgress);
         if (!(time < 0.3F) && !(time > 0.65000004F)) {
            float landAt = 0.34F;
            float amount = Math.clamp((time - 0.3F) / 0.04F, 0.0F, 1.0F);
            Vec3d position = palm(tickProgress);
            Vec3d webDelta = time < landAt
               ? position.lerp(webbedFrom != null ? webbedFrom : position, amount)
               : flight(Math.clamp((time - landAt) / (0.6F - landAt), 0.0F, 1.0F), tickProgress);
            float fade = 1.0F - Math.clamp((time - 0.6F) / 0.05F, 0.0F, 1.0F);
            return new SpiderMask.WebStrand(position, webDelta, fade);
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private static double lerp(double x, double y, double tickProgress) {
      return x + (y - x) * tickProgress;
   }

   private static Vec3d forward() {
      double bodyYaw = Math.toRadians(MinecraftClient.getInstance().player.bodyYaw);
      return new Vec3d(-Math.sin(bodyYaw), 0.0, Math.cos(bodyYaw));
   }

   private static double size() {
      return ModuleManager.SKINS_3D.size.enabled() ? SkinPreset.SPIDERMAN.height : 1.0;
   }

   public static void dev(String command) {
      if (KothBase.DEV) {
         String[] split = command.split(";");
         MinecraftClient client = MinecraftClient.getInstance();
         String verb = split[0];
         switch (verb) {
            case "key":
               onKey(Integer.parseInt(split[1]));
               break;
            case "log":
               KothBase.LOGGER
                  .info(
                     "Spider mask: world={} dimension={} bare={} action={} tick={} drop={}",
                     new Object[]{
                        world,
                        dimension(),
                        unmasked(),
                        action,
                        ticks,
                        state != null && state.drop != null
                           ? String.format(Locale.ROOT, "%.6f,%.6f,%.6f resting=%s", state.drop.x, state.drop.y, state.drop.z, state.drop.resting)
                           : "none"
                     }
                  );
               break;
            case "freeze":
               frozen = true;
               break;
            case "unfreeze":
               frozen = false;
               break;
            case "hold":
               if (state == null || client.player == null) {
                  return;
               }

               boolean aboveLength = split.length > 1 && split[1].equals("on");
               if (aboveLength && state.drop == null) {
                  Vec3d position = client.player.getEntityPos().add(forward().multiply(3.0));
                  state.drop = new MaskDrop(position.x, Math.floor(client.player.getY()), position.z, 0.0, 0.0, 0.0, 0.0F);
                  state.drop.resting = true;
                  state.dimension = dimension();
               }

               if (aboveLength) {
                  webbedFrom = new Vec3d(state.drop.x, state.drop.y + 0.05, state.drop.z);
               }

               action = aboveLength ? 2 : 1;
               ticks = Math.round(Float.parseFloat(split.length > 2 ? split[2] : "0") * 20.0F);
               frozen = true;
               break;
            case "reload":
               save();
               leave();
               store = null;
               if (client.world != null && client.player != null) {
                  enter(client);
               }
               break;
            case "clear":
               cancelAction();
               if (state != null) {
                  state.drop = null;
                  save();
               }
               break;
            case "view":
               if (state == null || state.drop == null || client.player == null || client.getServer() == null) {
                  return;
               }

               MaskDrop drop = state.drop;
               client.player.networkHandler.sendChatCommand(String.format(Locale.ROOT, "tp @s %.5f %.5f %.5f 0 45", drop.x, drop.y, drop.z - 1.25));
               break;
            default:
               KothBase.LOGGER.warn("Unknown spider mask verification action {}", command);
         }
      }
   }

   record WebStrand(Vec3d from, Vec3d to, float strength) {
   }

   record MaskState(boolean shell, Vec3d position, float yaw, float pitch, float roll, float squash) {
   }
}
