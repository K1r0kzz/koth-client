package dev.koth.visuals.packages.client.cyberspace;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import dev.koth.visuals.mixin.ClientPlayerInteractionManagerAccessorMixin;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.packages.client.resources.IrisCompat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.dimension.DimensionType.Skybox;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import dev.koth.visuals.annotations.Nullable;

public final class Cyberspace {
   static final int MAX_SCANS = 4;
   private static final float FRONT_SPEED = 18.0F;
   private static final float FRONT_GAIN = 1.5F;
   private static final float SCAN_SPEED = 26.0F;
   static final float SCAN_REACH = 72.0F;
   private static final float GLITCH_TIME = 0.42F;
   static final Matrix4f viewProj = new Matrix4f();
   static final Matrix4f inverse = new Matrix4f();
   static final Vector3f right = new Vector3f();
   static final Vector3f up = new Vector3f();
   static float yaw;
   private static final Vector4f row = new Vector4f();
   static float focal;
   static double camX;
   static double camY;
   static double camZ;
   @Nullable
   static GpuBufferSlice fog;
   private static boolean framed;
   static boolean shaders;
   static float sunAngle;
   static float moonAngle;
   static boolean overworld = true;
   static double clock;
   private static long lastFrame;
   private static boolean frozen;
   static boolean visible;
   static double originX;
   static double originY;
   static double originZ;
   static float outer;
   static float inner;
   static float far = 256.0F;
   static final double[] scans = new double[16];
   private static double sinceScan;
   static float glitch;
   private static int lastHurtTime;
   static boolean targeting;
   static int targetX;
   static int targetY;
   static int targetZ;
   static float mining;
   static float targetAge;
   static float reality = 0.15F;
   static float glow = 0.7F;
   static float circuits = 1.0F;
   static float sky = 1.0F;
   static float porcelain = 0.0F;
   static float flight = 1.0F;
   private static boolean settled;
   @Nullable
   private static ClientWorld lastLevel;
   @Nullable
   private static String lastError;

   private Cyberspace() {
   }

   public static void beginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix, GpuBufferSlice gpuBufferSlice) {
      if (!false) {
         framed = visible || ModuleManager.CYBERSPACE.enabled();
         if (framed) {
            viewProj.set(projectionMatrix).mul(viewMatrix);
            viewProj.invert(inverse);
            viewMatrix.getRow(0, row);
            right.set(row.x, row.y, row.z).normalize();
            viewMatrix.getRow(1, row);
            up.set(row.x, row.y, row.z).normalize();
            viewMatrix.getRow(2, row);
            yaw = (float)Math.atan2(-row.z, -row.x);
            focal = projectionMatrix.m11();
            Vec3d cameraPos = camera.getCameraPos();
            camX = cameraPos.x;
            camY = cameraPos.y;
            camZ = cameraPos.z;
            fog = gpuBufferSlice;
            shaders = IrisCompat.inUse();
            if (shaders) {
               HandMaskRenderer.want();
            }
         }
      }
   }

   public static boolean hidesClouds() {
      return visible && !false && Math.min(outer, far) > 0.6F * far && inner < 0.6F * far;
   }

   public static void sky(SkyRenderState skyRenderState) {
      if (!false) {
         sunAngle = skyRenderState.sunAngle;
         moonAngle = skyRenderState.moonAngle;
         overworld = skyRenderState.skybox == Skybox.OVERWORLD;
      }
   }

   public static void render() {
      boolean renderFramed = framed;
      framed = false;
      MinecraftClient client = MinecraftClient.getInstance();
      ClientWorld world = client.world;
      if (world != lastLevel) {
         lastLevel = world;
         CyberspacePackets.clear();
         if (visible && ModuleManager.CYBERSPACE.enabled()) {
            outer = Float.MAX_VALUE;
            inner = 0.0F;
         }

         clearScans();
      }

      long now = System.nanoTime();
      float deltaNow = lastFrame == 0L ? 0.0F : Math.min((float)(now - lastFrame) / 1.0E9F, 0.1F);
      lastFrame = now;
      if (renderFramed && world != null) {
         far = client.options.getClampedViewDistance() * 16.0F + 48.0F;
         if (!frozen && !client.isPaused()) {
            clock += deltaNow;
            move(deltaNow);
            waves(deltaNow);
            dev.koth.visuals.module.impl.render.Cyberspace cyberspace = ModuleManager.CYBERSPACE;
            boolean spawning = visible && cyberspace.enabled() && cyberspace.flight.get();
            CyberspacePackets.update(world, camX, camY, camZ, yaw, deltaNow, spawning);
         }

         hurt(client.player, deltaNow);
         target(client);
         ease(deltaNow);
         if (!visible) {
            CyberspacePackets.clear();
         } else {
            try {
               CyberspaceRenderer.draw(client);
            } catch (Throwable error) {
               String errorText = error.toString();
               if (!errorText.equals(lastError)) {
                  lastError = errorText;
                  KothBase.LOGGER.error("KOTH cyberspace failed", error);
               }
            }
         }
      } else {
         if (!ModuleManager.CYBERSPACE.enabled()) {
            visible = false;
         }

         lastFrame = 0L;
      }
   }

   private static void move(float deltaNow) {
      boolean enabled = ModuleManager.CYBERSPACE.enabled();
      if (enabled) {
         if (!visible) {
            visible = true;
            origin();
            outer = 0.0F;
            inner = 0.0F;
            glitch = Math.max(glitch, 0.22F);
         } else if (inner > 0.0F) {
            inner = shrink(inner, deltaNow);
         } else if (outer < Float.MAX_VALUE) {
            outer = grow(outer, deltaNow);
            if (outer >= far) {
               outer = Float.MAX_VALUE;
            }
         }
      } else if (visible) {
         if (outer < far) {
            outer = shrink(outer, deltaNow);
            if (outer <= 0.0F) {
               visible = false;
            }
         } else {
            if (inner <= 0.0F) {
               origin();
            }

            inner = grow(inner, deltaNow);
            if (inner >= far) {
               visible = false;
               inner = 0.0F;
            }
         }
      }
   }

   private static float grow(float outer, float deltaNow) {
      return outer + (18.0F + 1.5F * outer) * deltaNow;
   }

   private static float shrink(float inner, float deltaNow) {
      float shrinkFar = Math.min(inner, far);
      return Math.max(0.0F, shrinkFar - (18.0F + 1.5F * shrinkFar) * deltaNow);
   }

   private static void origin() {
      originX = camX;
      originY = camY;
      originZ = camZ;
   }

   private static void waves(float deltaNow) {
      dev.koth.visuals.module.impl.render.Cyberspace cyberspace = ModuleManager.CYBERSPACE;

      for (int i = 0; i < 4; i++) {
         if (scans[i * 4 + 3] >= 0.0) {
            scans[i * 4 + 3] = scans[i * 4 + 3] + 26.0F * deltaNow;
            if (scans[i * 4 + 3] > 72.0) {
               scans[i * 4 + 3] = -1.0;
            }
         }
      }

      boolean enabled = cyberspace.enabled() && inner <= 0.0F && outer >= far;
      if (enabled && cyberspace.scan.get()) {
         sinceScan += deltaNow;
         if (sinceScan >= cyberspace.interval.get()) {
            sinceScan = 0.0;
            scan(camX, camY - 1.2, camZ);
         }
      } else {
         sinceScan = 0.0;
      }
   }

   static void scan(double camX, double camY, double camZ) {
      int scanIndex = 0;
      double scan = -2.0;

      for (int i = 0; i < 4; i++) {
         double maxScan = scans[i * 4 + 3];
         if (maxScan < 0.0) {
            scanIndex = i;
            break;
         }

         if (maxScan > scan) {
            scan = maxScan;
            scanIndex = i;
         }
      }

      scans[scanIndex * 4] = camX;
      scans[scanIndex * 4 + 1] = camY;
      scans[scanIndex * 4 + 2] = camZ;
      scans[scanIndex * 4 + 3] = 0.0;
      ClientWorld world = MinecraftClient.getInstance().world;
      if (world != null && ModuleManager.CYBERSPACE.flight.get()) {
         CyberspacePackets.burst(world, camX, camY + 0.6, camZ);
      }
   }

   private static void clearScans() {
      for (int i = 0; i < 4; i++) {
         scans[i * 4 + 3] = -1.0;
      }

      sinceScan = 0.0;
   }

   private static void hurt(@Nullable ClientPlayerEntity player, float deltaNow) {
      glitch = Math.max(0.0F, glitch - deltaNow / 0.42F);
      int hurtTime = player == null ? 0 : player.hurtTime;
      if (hurtTime > lastHurtTime && ModuleManager.CYBERSPACE.enabled() && ModuleManager.CYBERSPACE.glitch.get()) {
         glitch = 1.0F;
      }

      lastHurtTime = hurtTime;
   }

   private static void target(MinecraftClient client) {
      HitResult crosshairTarget = client.crosshairTarget;
      boolean otherTargeting = targeting;
      targeting = crosshairTarget instanceof BlockHitResult blockHitResult && crosshairTarget.getType() == Type.BLOCK && !client.options.hudHidden;
      if (!targeting) {
         mining = 0.0F;
      } else {
         BlockPos blockPos = ((BlockHitResult)crosshairTarget).getBlockPos();
         if (!otherTargeting || blockPos.getX() != targetX || blockPos.getY() != targetY || blockPos.getZ() != targetZ) {
            targetAge = 0.0F;
         }

         targetX = blockPos.getX();
         targetY = blockPos.getY();
         targetZ = blockPos.getZ();
         mining = 0.0F;
         if (client.interactionManager != null) {
            ClientPlayerInteractionManagerAccessorMixin interactionManager = (ClientPlayerInteractionManagerAccessorMixin)client.interactionManager;
            if (blockPos.equals(interactionManager.kothv$destroyBlockPos())) {
               mining = Math.max(0.0F, Math.min(interactionManager.kothv$destroyProgress(), 1.0F));
            }
         }
      }
   }

   private static void ease(float deltaNow) {
      dev.koth.visuals.module.impl.render.Cyberspace cyberspace = ModuleManager.CYBERSPACE;
      float blend = settled ? 1.0F - (float)Math.exp(-deltaNow * 6.0) : 1.0F;
      settled = true;
      reality = reality + (cyberspace.reality.floatValue() - reality) * blend;
      glow = glow + (cyberspace.glow.floatValue() - glow) * blend;
      circuits = circuits + ((cyberspace.circuits.get() ? 1.0F : 0.0F) - circuits) * blend;
      sky = sky + ((cyberspace.sky.get() ? 1.0F : 0.0F) - sky) * blend;
      porcelain = porcelain + ((cyberspace.theme.is("Porcelain") ? 1.0F : 0.0F) - porcelain) * blend;
      flight = flight + ((cyberspace.flight.get() ? 1.0F : 0.0F) - flight) * blend;
      targetAge += deltaNow;
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      String verb = split[0];
      switch (verb) {
         case "scan":
            scan(camX, camY - 1.2, camZ);
            break;
         case "glitch":
            glitch = split.length > 1 ? Float.parseFloat(split[1]) : 1.0F;
            break;
         case "freeze":
            frozen = true;
            break;
         case "unfreeze":
            frozen = false;
            break;
         case "time":
            clock = split.length > 1 ? Double.parseDouble(split[1]) : 0.0;
            break;
         case "front":
            origin();
            visible = true;
            inner = 0.0F;
            outer = split.length > 1 ? Float.parseFloat(split[1]) : 12.0F;
            frozen = true;
            break;
         case "timing":
            CyberspaceRenderer.setTiming(split.length < 2 || Boolean.parseBoolean(split[1]));
            break;
         default:
            KothBase.LOGGER
               .info(
                  "Cyberspace: visible {}, fronts {} / {} (far {}), glitch {}, clock {}, {} packets, {} bits",
                  new Object[]{
                     visible, inner, outer, far, glitch, String.format("%.2f", clock), CyberspacePackets.packets.size(), CyberspacePackets.bits.size()
                  }
               );
      }
   }

   static {
      clearScans();
   }
}
