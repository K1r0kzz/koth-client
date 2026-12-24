package dev.koth.visuals.packages.client.bokeh;

import dev.koth.visuals.render.bokeh.BokehShape;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.packages.client.resources.IrisCompat;
import java.util.List;
import java.util.Optional;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import dev.koth.visuals.annotations.Nullable;

public final class Bokeh {
   private static final double REACH = 96.0;
   private static final float SPREAD = 0.016F;
   static final Matrix4f inverse = new Matrix4f();
   static final Vector3f forward = new Vector3f(0.0F, 0.0F, -1.0F);
   private static final Vector3f left = new Vector3f();
   private static final Vector3f up = new Vector3f();
   static float focal = 1.428F;
   private static double camX;
   private static double camY;
   private static double camZ;
   private static boolean detached;
   private static boolean inFluid;
   @Nullable
   private static Entity viewer;
   private static float partialTick;
   private static boolean framed;
   static boolean shaders;
   private static final FocusSpring pull = new FocusSpring();
   static float presence;
   static float tilt;
   static float distanceMode;
   static float nearBlur = 1.0F;
   static float blur = 0.5F;
   static float highlights = 0.6F;
   static float fringe = 0.45F;
   static float swirl;
   static float band = 0.26F;
   static int shapeFrom;
   static int shapeTo;
   static float shapeMix;
   static float aimed = Float.POSITIVE_INFINITY;
   static float dioptre;
   static double clock;
   private static long lastFrame;
   private static boolean settled;
   private static float fixedFocus = -1.0F;
   private static boolean frozen;
   static int debugView;
   @Nullable
   private static String lastError;
   private static final float[] rays = new float[5];

   private Bokeh() {
   }

   public static void beginFrame(Camera camera, Matrix4fc positionMatrix, Matrix4fc projectionMatrix) {
      if (!false) {
         framed = presence > 0.0F || ModuleManager.BOKEH.enabled();
         if (framed) {
            Matrix4f mul = new Matrix4f(projectionMatrix).mul(positionMatrix);
            mul.invert(inverse);
            Vector3fc horizontalPlane = camera.getHorizontalPlane();
            forward.set(horizontalPlane).normalize();
            left.set(camera.getDiagonalPlane()).normalize();
            up.set(camera.getVerticalPlane()).normalize();
            focal = projectionMatrix.m11();
            Vec3d cameraPos = camera.getCameraPos();
            camX = cameraPos.x;
            camY = cameraPos.y;
            camZ = cameraPos.z;
            detached = camera.isThirdPerson();
            viewer = camera.getFocusedEntity();
            inFluid = camera.getSubmersionType() != CameraSubmersionType.NONE;
            partialTick = camera.getLastTickProgress();
            shaders = IrisCompat.inUse();
            if (shaders) {
               HandMaskRenderer.want();
            }
         }
      }
   }

   public static void render() {
      boolean wasFramed = framed;
      framed = false;
      MinecraftClient client = MinecraftClient.getInstance();
      long now = System.nanoTime();
      float deltaSeconds = lastFrame == 0L ? 0.0F : Math.min((float)(now - lastFrame) / 1.0E9F, 0.1F);
      lastFrame = now;
      ClientWorld world = client.world;
      if (wasFramed && world != null) {
         if (!frozen) {
            clock += deltaSeconds;
            aim(client, world, deltaSeconds);
            ease(deltaSeconds);
         }

         if (!(presence <= 0.001F)) {
            try {
               BokehRenderer.draw(client);
            } catch (Throwable error) {
               String errorText = error.toString();
               if (!errorText.equals(lastError)) {
                  lastError = errorText;
                  KothBase.LOGGER.error("KOTH bokeh failed", error);
               }
            }
         }
      } else {
         lastFrame = 0L;
         if (!ModuleManager.BOKEH.enabled()) {
            presence = 0.0F;
         }
      }
   }

   private static void aim(MinecraftClient client, ClientWorld world, float deltaSeconds) {
      dev.koth.visuals.module.impl.render.Bokeh bokeh = ModuleManager.BOKEH;
      float targetDioptre;
      if (fixedFocus > 0.0F) {
         targetDioptre = FocusSpring.dioptre(fixedFocus);
         aimed = fixedFocus;
      } else if (bokeh.focus.is("Distance")) {
         targetDioptre = FocusSpring.dioptre(bokeh.distance.floatValue());
         aimed = bokeh.distance.floatValue();
      } else {
         aimed = measure(world);
         targetDioptre = FocusSpring.dioptre(aimed);
      }

      if (presence <= 0.0F) {
         dioptre = pull.snap(targetDioptre);
      } else {
         float speed = bokeh.speed.floatValue();
         dioptre = pull.update(targetDioptre, bokeh.focus.is("Auto") ? speed : 1.0F, deltaSeconds);
      }
   }

   private static float measure(ClientWorld world) {
      Entity entity = viewer;
      if (detached && entity != null) {
         Vec3d eyePos = entity.getLerpedPos(partialTick).add(0.0, entity.getHeight() * 0.6, 0.0);
         return (float)Math.max(depth(eyePos), 0.3F);
      } else {
         Vec3d cameraPos = new Vec3d(camX, camY, camZ);
         float creatureDepth = creature(world, cameraPos, entity);
         if (creatureDepth < Float.POSITIVE_INFINITY) {
            return creatureDepth;
         } else {
            for (int i = 0; i < 5; i++) {
               float sideOffset = i == 1 ? 0.016F : (i == 2 ? -0.016F : 0.0F);
               float upOffset = i == 3 ? 0.016F : (i == 4 ? -0.016F : 0.0F);
               Vec3d rayDir = new Vec3d(forward.x + left.x * sideOffset + up.x * upOffset, forward.y + left.y * sideOffset + up.y * upOffset, forward.z + left.z * sideOffset + up.z * upOffset)
                  .normalize();
               rays[i] = FocusSpring.dioptre(block(world, cameraPos, rayDir, entity));
            }

            float medianDioptre = FocusSpring.median(rays);
            return medianDioptre <= 0.0F ? Float.POSITIVE_INFINITY : 1.0F / medianDioptre;
         }
      }
   }

   private static float block(ClientWorld world, Vec3d start, Vec3d position, @Nullable Entity entity) {
      Vec3d end = start.add(position.multiply(96.0));
      FluidHandling fluidHandling = inFluid ? FluidHandling.NONE : FluidHandling.ANY;
      BlockHitResult raycast = entity != null
         ? world.raycast(new RaycastContext(start, end, ShapeType.OUTLINE, fluidHandling, entity))
         : world.raycast(new RaycastContext(start, end, ShapeType.OUTLINE, fluidHandling, ShapeContext.absent()));
      return raycast.getType() != Type.BLOCK ? Float.POSITIVE_INFINITY : (float)Math.max(depth(raycast.getPos()), 0.3F);
   }

   private static float creature(ClientWorld world, Vec3d origin, @Nullable Entity entity) {
      double reach = 64.0;
      Vec3d forwardDir = new Vec3d(forward.x, forward.y, forward.z);
      Vec3d end = origin.add(forwardDir.multiply(reach));
      Box searchBox = new Box(origin, end).expand(1.0);
      Entity rootVehicle = entity == null ? null : entity.getRootVehicle();
      List otherEntities = world.getOtherEntities(
         entity,
         searchBox,
         otherEntitiesEntity -> !otherEntitiesEntity.isSpectator() && otherEntitiesEntity.canHit() && (!otherEntitiesEntity.isInvisible() || otherEntitiesEntity.isGlowing()) && (rootVehicle == null || otherEntitiesEntity.getRootVehicle() != rootVehicle)
      );
      double nearestDepth = Double.POSITIVE_INFINITY;

      for (Entity other : (Iterable<Entity>)(Iterable<?>)(otherEntities)) {
         Box boundingBox = other.getBoundingBox().expand(Math.max((double)other.getTargetingMargin(), 0.05));
         if (!boundingBox.contains(origin)) {
            Optional raycast = boundingBox.raycast(origin, end);
            if (raycast.isPresent()) {
               nearestDepth = Math.min(nearestDepth, depth((Vec3d)raycast.get()));
            }
         }
      }

      if (nearestDepth == Double.POSITIVE_INFINITY) {
         return Float.POSITIVE_INFINITY;
      } else {
         float blockDepth = block(world, origin, forwardDir, entity);
         return nearestDepth < blockDepth ? (float)Math.max(nearestDepth, 0.3F) : Float.POSITIVE_INFINITY;
      }
   }

   private static double depth(Vec3d eyePos) {
      return (eyePos.x - camX) * forward.x + (eyePos.y - camY) * forward.y + (eyePos.z - camZ) * forward.z;
   }

   private static void ease(float deltaSeconds) {
      dev.koth.visuals.module.impl.render.Bokeh bokeh = ModuleManager.BOKEH;
      float smoothing = settled ? 1.0F - (float)Math.exp(-deltaSeconds * 6.0) : 1.0F;
      settled = true;
      float targetPresence = bokeh.enabled() ? 1.0F : 0.0F;
      float presenceStep = deltaSeconds / 0.75F;
      presence = targetPresence > presence ? Math.min(targetPresence, presence + presenceStep) : Math.max(targetPresence, presence - presenceStep);
      tilt = tilt + ((bokeh.focus.is("Tilt-shift") ? 1.0F : 0.0F) - tilt) * smoothing;
      distanceMode = distanceMode + ((bokeh.focus.is("Distance") ? 1.0F : 0.0F) - distanceMode) * smoothing;
      nearBlur = nearBlur + ((bokeh.focus.is("Auto") && bokeh.near.get() ? 1.0F : 0.0F) - nearBlur) * smoothing;
      blur = blur + (bokeh.blur.floatValue() - blur) * smoothing;
      highlights = highlights + (bokeh.highlights.floatValue() - highlights) * smoothing;
      fringe = fringe + (bokeh.fringe.floatValue() - fringe) * smoothing;
      swirl = swirl + ((bokeh.swirl.get() ? 1.0F : 0.0F) - swirl) * smoothing;
      band = band + (bokeh.band.floatValue() - band) * smoothing;
      int shapeIndex = Math.clamp((long)bokeh.shape.index(), 0, BokehShape.values().length - 1);
      if (shapeIndex != shapeTo) {
         shapeFrom = shapeMix < 0.5F ? shapeFrom : shapeTo;
         shapeTo = shapeIndex;
         shapeMix = shapeFrom == shapeTo ? 1.0F : 0.0F;
      }

      shapeMix = Math.min(1.0F, shapeMix + deltaSeconds / 0.35F);
      if (shapeMix >= 1.0F) {
         shapeFrom = shapeTo;
      }
   }

   static float presenceCurve() {
      float clamped = Math.clamp(presence, 0.0F, 1.0F);
      return clamped * clamped * (3.0F - 2.0F * clamped);
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      String commandName = split[0];
      switch (commandName) {
         case "focus":
            fixedFocus = split.length > 1 ? Float.parseFloat(split[1]) : 4.0F;
            break;
         case "auto":
            fixedFocus = -1.0F;
            break;
         case "freeze":
            frozen = true;
            break;
         case "unfreeze":
            frozen = false;
            break;
         case "debug":
            debugView = split.length > 1 ? Integer.parseInt(split[1]) : 0;
            break;
         case "timing":
            BokehRenderer.setTiming(split.length < 2 || Boolean.parseBoolean(split[1]));
            break;
         default:
            KothBase.LOGGER
               .info(
                  "Bokeh: presence {}, aimed at {} blocks, focus {} blocks, tilt {}, distance {}, near {}, shape {}->{} ({}), shaders {}",
                  new Object[]{
                     String.format("%.2f", presence),
                     aimed,
                     dioptre <= 0.0F ? "inf" : String.format("%.2f", 1.0F / dioptre),
                     String.format("%.2f", tilt),
                     String.format("%.2f", distanceMode),
                     String.format("%.2f", nearBlur),
                     shapeFrom,
                     shapeTo,
                     String.format("%.2f", shapeMix),
                     shaders
                  }
               );
      }
   }
}
