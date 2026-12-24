package dev.koth.visuals.module.impl.cosmetics.halo;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.profile.SkinHelper;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4fc;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.cosmetics.HaloModule;
public final class HaloRenderer {
   private static final HaloRig RIG = new HaloRig();
   private static final HeadPose HEAD = new HeadPose();
   private static final HaloShape SHAPE = new HaloShape();
   private static final StrokeMesh MESH = new StrokeMesh();
   private static final HaloPipeline RENDERER = new HaloPipeline();
   private static final HaloShape.Frame FRAME = new HaloShape.Frame();
   private static final HaloShape.Look LOOK = new HaloShape.Look();
   private static final Projector.View VIEW = new Projector.View();
   private static final HaloRig PICTURE_RIG = new HaloRig();
   private static final HeadPose PICTURE_HEAD = new HeadPose();
   private static final HaloShape PICTURE_SHAPE = new HaloShape();
   private static final StrokeMesh PICTURE_MESH = new StrokeMesh();
   private static final HaloShape.Frame PICTURE_FRAME = new HaloShape.Frame();
   private static final HaloShape.Look PICTURE_LOOK = new HaloShape.Look();
   private static long pictureNanos;
   private static final float NAME_CLEARANCE = 2.2F;
   private static boolean framed;
   private static boolean inLevel;
   private static boolean measured;
   private static double camX;
   private static double camY;
   private static double camZ;
   private static float projectionScale;
   @Nullable
   private static GpuBufferSlice fog;
   private static long lastNanos;
   @Nullable
   private static Identifier skin;
   private static double topY;
   private static boolean topKnown;
   @Nullable
   private static HaloDesign trying;
   private static long tryingUntil;
   @Nullable
   private static HaloDesign devDesign;
   private static boolean devLog;

   private HaloRenderer() {
   }

   public static HaloModule module() {
      return ModuleManager.HALO;
   }

   public static boolean wears(PlayerEntityRenderState state) {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      return (module().enabled() || RIG.visible())
         && player != null
         && state.id == player.getId()
         && !state.invisible
         && !state.spectator
         && !state.isInPose(EntityPose.SLEEPING);
   }

   public static HaloDesign shown() {
      if (devDesign != null) {
         return devDesign;
      } else {
         return trying != null && System.nanoTime() < tryingUntil ? trying : module().selected();
      }
   }

   public static void tryOn(@Nullable HaloDesign hovered) {
      trying = hovered;
      tryingUntil = System.nanoTime() + 400000000L;
   }

   public static boolean drawn(double[] haloAt) {
      if (!topKnown) {
         return false;
      } else {
         haloAt[0] = camX + FRAME.cx;
         haloAt[1] = camY + FRAME.cy;
         haloAt[2] = camZ + FRAME.cz;
         haloAt[3] = 5.2F * LOOK.size * FRAME.px;
         haloAt[4] = FRAME.px;
         return true;
      }
   }

   static int colour() {
      HaloModule haloModule = module();
      if (haloModule.skin.enabled()) {
         ClientPlayerEntity player = MinecraftClient.getInstance().player;
         SkinTextures skinTextures = player != null ? player.getSkin() : SkinHelper.skin();
         Identifier texturePath = skinTextures != null ? skinTextures.body().texturePath() : skin;
         int colour = texturePath == null ? 0 : SkinTone.of(texturePath);
         if (colour != 0) {
            return colour;
         }
      }

      return haloModule.colour.get();
   }

   public static void beginFrame(Camera camera, Matrix4fc matrix4fc, Matrix4fc beginFrameMatrix4fc, GpuBufferSlice gpuBufferSlice) {
      framed = module().enabled() || RIG.visible();
      inLevel = framed;
      measured = false;
      if (framed) {
         VIEW.viewProj.set(beginFrameMatrix4fc).mul(matrix4fc);
         VIEW.viewProj.invert(VIEW.inverse);
         projectionScale = beginFrameMatrix4fc.m11();
         Vec3d cameraPos = camera.getCameraPos();
         camX = cameraPos.x;
         camY = cameraPos.y;
         camZ = cameraPos.z;
         fog = gpuBufferSlice;
      }
   }

   static void measure(PlayerEntityRenderState state, MatrixStack matrices, PlayerEntityModel contextModel, OrderedRenderCommandQueue queue) {
      if (!inLevel) {
         picture(state, matrices, contextModel, queue);
      } else if (!measured && !IrisShadow.drawing()) {
         HEAD.measure(matrices, contextModel, state);
         measured = true;
         skin = state.skinTextures.body().texturePath();
         if (devLog) {
            KothBase.LOGGER.info("Halo: head {}", HEAD.describe());
         }
      }
   }

   private static void picture(PlayerEntityRenderState state, MatrixStack matrices, PlayerEntityModel contextModel, OrderedRenderCommandQueue queue) {
      HaloModule haloModule = module();
      long now = System.nanoTime();
      float deltaNow = pictureNanos != 0L && now - pictureNanos <= 250000000L ? (float)(now - pictureNanos) / 1.0E9F : 0.0F;
      pictureNanos = now;
      PICTURE_HEAD.measure(matrices, contextModel, state);
      PICTURE_HEAD.pictured = true;
      PICTURE_RIG.leanBack(-10.0F);
      PICTURE_RIG.update(deltaNow, haloModule.enabled(), PICTURE_HEAD, 0.0, 0.0, 0.0, haloModule.follow.floatValue(), haloModule.floats.enabled());
      if (PICTURE_RIG.visible()) {
         HaloDesign design = shown();
         PICTURE_LOOK.colour = colour();
         PICTURE_LOOK.glow = haloModule.glow.floatValue();
         float place = PICTURE_RIG.place(PICTURE_HEAD, design, haloModule.size.floatValue() * 0.85F, haloModule.height.floatValue() * 0.4F, false, PICTURE_FRAME, PICTURE_LOOK);
         PICTURE_SHAPE.build(PICTURE_MESH, design, PICTURE_FRAME, PICTURE_LOOK);
         Mesh2D.submit(PICTURE_MESH, queue, place);
      }
   }

   public static void render() {
      boolean renderFramed = framed;
      framed = false;
      inLevel = false;
      long now = System.nanoTime();
      float deltaNow = lastNanos == 0L ? 0.0F : (float)(now - lastNanos) / 1.0E9F;
      lastNanos = now;
      HaloModule haloModule = module();
      if (!renderFramed) {
         topKnown = false;
      } else {
         HeadPose head = measured ? HEAD : null;
         RIG.update(deltaNow, haloModule.enabled(), head, camX + HEAD.cx, camY + HEAD.cy, camZ + HEAD.cz, haloModule.follow.floatValue(), haloModule.floats.enabled());
         if (head != null && RIG.visible() && fog != null) {
            HaloDesign design = shown();
            LOOK.colour = colour();
            LOOK.glow = haloModule.glow.floatValue();
            float fade = RIG.place(head, design, haloModule.size.floatValue(), haloModule.height.floatValue(), haloModule.floats.enabled(), FRAME, LOOK);
            float length = (float)Math.sqrt(FRAME.cx * FRAME.cx + FRAME.cy * FRAME.cy + FRAME.cz * FRAME.cz);
            fade *= HaloShape.smooth(0.5F, 1.0F, length);
            topY = camY
               + FRAME.cy
               + Math.abs(FRAME.uy) * (design.above + 2.2F) * LOOK.size * FRAME.px
               + Math.sqrt(1.0F - Math.min(1.0F, FRAME.uy * FRAME.uy)) * 5.2F * LOOK.size * FRAME.px;
            topKnown = true;
            SHAPE.build(MESH, design, FRAME, LOOK);
            VIEW.camX = VIEW.camY = VIEW.camZ = 0.0F;
            VIEW.centreX = FRAME.cx;
            VIEW.centreY = FRAME.cy;
            VIEW.centreZ = FRAME.cz;
            VIEW.fade = fade;
            VIEW.focal = projectionScale * MinecraftClient.getInstance().getFramebuffer().textureHeight * 0.5F;
            RENDERER.drawWorld(MESH, VIEW, fog);
            if (devLog) {
               devLog = false;
               KothBase.LOGGER
                  .info(
                     "Halo: {} at {} {} {}, axis {} {} {}, px {} half width {}, {}",
                     new Object[]{design.label, FRAME.cx, FRAME.cy, FRAME.cz, FRAME.ux, FRAME.uy, FRAME.uz, FRAME.px, HEAD.halfWidth, RENDERER.stats()}
                  );
            }
         } else {
            topKnown = false;
         }
      }
   }

   public static void liftName(Object item, PlayerEntityRenderState state) {
      if (item == MinecraftClient.getInstance().player && topKnown && state.nameLabelPos != null && wears(state)) {
         double stateY = state.y + state.nameLabelPos.y + 0.3;
         double deltaTopY = topY - stateY;
         if (deltaTopY > 0.0) {
            state.nameLabelPos = state.nameLabelPos.add(0.0, deltaTopY * RIG.presence(), 0.0);
         }
      }
   }

   public static void previewAppear() {
      RIG.appear();
   }

   public static void previewShine() {
      RIG.flourish();
   }

   public static void previewShiver() {
      RIG.shiver();
   }

   static void chosen() {
      RIG.flourish();
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      String verb = split[0];
      switch (verb) {
         case "inventory":
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
               client.setScreen(new InventoryScreen(client.player));
            }
            break;
         case "design":
            devDesign = split.length >= 2 && !split[1].equals("off") ? HaloDesign.byLabel(split[1]) : null;
            break;
         case "appear":
            RIG.appear();
            break;
         case "shine":
            RIG.flourish();
            break;
         case "shiver":
            RIG.shiver();
            break;
         case "freeze":
            RIG.freeze(split.length > 1 ? Float.parseFloat(split[1]) : RIG.time());
            break;
         case "unfreeze":
            RIG.freeze(-1.0F);
            break;
         case "timing":
            HaloPipeline.timing(split.length < 2 || Boolean.parseBoolean(split[1]));
            break;
         case "log":
            devLog = true;
            break;
         default:
            KothBase.LOGGER.info("Halo: unknown dev step {}", command.toLowerCase(Locale.ROOT));
      }
   }
}
