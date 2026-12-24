package dev.koth.visuals.render.fullbright;

import net.minecraft.util.hit.HitResult;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.Load;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.Unload;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.render.FullbrightModule;
public final class FullbrightEngine {
   static final long GROW = 900000000L;
   static final long LEAVE = 650000000L;
   private static final float SWITCH = 0.6F;
   private static final float CATCH = 0.7F;
   private static float nightVision;
   private static long lastTick;
   @Nullable
   private static ClientWorld lastLevel;
   private static float skyFactor = 1.0F;
   private static boolean framed;
   static final Matrix4f VIEW = new Matrix4f();
   static final Matrix4f VIEW_PROJ = new Matrix4f();
   static final Matrix4f INVERSE = new Matrix4f();
   static double camX;
   static double camY;
   static double camZ;
   @Nullable
   static GpuBufferSlice fog;
   private static float forcedNight = -1.0F;
   static boolean timing;

   private FullbrightEngine() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(FullbrightEngine::tick);
      ClientChunkEvents.CHUNK_LOAD.register((world, worldChunk) -> chunk(world, worldChunk.getPos().x, worldChunk.getPos().z, true));
      ClientChunkEvents.CHUNK_UNLOAD.register((world, worldChunk) -> chunk(world, worldChunk.getPos().x, worldChunk.getPos().z, false));
   }

   public static void enabled() {
   }

   public static void disabled() {
   }

   public static float nightVision() {
      return nightVision;
   }

   public static void skyFactor(float kothv$fullbrightSky) {
      skyFactor = kothv$fullbrightSky;
   }

   private static void tick(MinecraftClient client) {
      long now = System.nanoTime();
      float deltaNow = lastTick == 0L ? 0.05F : Math.min(0.25F, (float)(now - lastTick) / 1.0E9F);
      lastTick = now;
      ClientWorld world = client.world;
      if (world != lastLevel) {
         lastLevel = world;
         LightField.clear();
      }

      FullbrightModule fullbrightModule = ModuleManager.FULLBRIGHT;
      boolean enabled = fullbrightModule.enabled();
      float floatValue = !enabled ? 0.0F : (fullbrightModule.plain() ? fullbrightModule.brightness.floatValue() : fullbrightModule.between.floatValue());
      nightVision = nightVision + (floatValue - nightVision) * (1.0F - (float)Math.exp(-deltaNow / 0.16F));
      if (Math.abs(floatValue - nightVision) < 0.002F) {
         nightVision = floatValue;
      }

      LampPlanner.tick(enabled && fullbrightModule.lamps());
      if (world != null) {
         switchStreets(world, now, deltaNow);
         Camera camera = client.gameRenderer.getCamera();
         Vec3d cameraPos = camera.isReady() ? camera.getCameraPos() : (client.player != null ? client.player.getEyePos() : Vec3d.ZERO);
         LightField.tick(world, cameraPos.x, cameraPos.y, cameraPos.z, LampPlanner.LAMPS, now);
      }
   }

   private static void chunk(ClientWorld world, int posX, int posZ, boolean shouldChunkLoaded) {
      if (!LampPlanner.LAMPS.isEmpty() || ModuleManager.FULLBRIGHT.enabled()) {
         LightField.chunkChanged(world, posX, posZ);
         if (shouldChunkLoaded) {
            LampPlanner.chunkLoaded(posX, posZ);
         } else {
            LampPlanner.chunkUnloaded(posX, posZ);
         }
      }
   }

   public static void blockChanged(BlockPos pos) {
      if (!LampPlanner.LAMPS.isEmpty() || ModuleManager.FULLBRIGHT.enabled()) {
         LightField.blockChanged(pos.getX(), pos.getY(), pos.getZ());
         LampPlanner.blockChanged(pos);
      }
   }

   public static void lightChanged(ChunkSectionPos chunkSectionPos) {
      if (!LampPlanner.LAMPS.isEmpty()) {
         LightField.lightChanged(chunkSectionPos);
      }
   }

   static float night(ClientWorld world) {
      if (forcedNight >= 0.0F) {
         return forcedNight;
      } else {
         return !world.getDimension().hasSkyLight() ? 1.0F : Math.clamp((0.86F - skyFactor) / 0.46F, 0.0F, 1.0F);
      }
   }

   private static boolean wants(Lamp lamp, float night) {
      return night > 0.1F + lamp.seed * 0.55F;
   }

   private static void switchStreets(ClientWorld world, long switchedAt, float deltaNow) {
      float night = night(world);
      float switchStreetsDeltaNow = deltaNow / 0.6F;

      for (Lamp lamp : LampPlanner.LAMPS) {
         if (lamp.street()) {
            boolean onTarget = wants(lamp, night);
            if (onTarget && !lamp.onTarget) {
               lamp.switchedAt = switchedAt;
            }

            lamp.onTarget = onTarget;
            lamp.on = onTarget ? Math.min(1.0F, lamp.on + switchStreetsDeltaNow) : Math.max(0.0F, lamp.on - switchStreetsDeltaNow);
         }
      }
   }

   static void born(Lamp lamp, long now) {
      if (lamp.street()) {
         ClientWorld world = MinecraftClient.getInstance().world;
         lamp.onTarget = world != null && wants(lamp, night(world));
         lamp.on = lamp.onTarget ? 1.0F : 0.0F;
         lamp.switchedAt = 0L;
      }
   }

   static float grown(Lamp lit, long timeNanos) {
      return Math.clamp((float)(timeNanos - lit.born) / 9.0E8F, 0.0F, 1.0F);
   }

   static float goneFor(Lamp lit, long timeNanos) {
      return lit.gone == 0L ? 0.0F : Math.clamp((float)(timeNanos - lit.gone) / 6.5E8F, 0.0F, 1.0F);
   }

   static float lightOf(Lamp lit, long timeNanos) {
      float grown = grown(lit, timeNanos);
      float goneFor = 1.0F - goneFor(lit, timeNanos);
      float lightOfGrown = grown * grown * (3.0F - 2.0F * grown);
      float lightOfGoneFor = goneFor * goneFor;
      return lightOfGrown * lightOfGoneFor * (lit.street() ? smooth(lit.on) : 1.0F);
   }

   static boolean changing(Lamp watched, long now) {
      return watched.gone == 0L && now - watched.born >= 900000000L ? watched.street() && watched.on > 0.0F && watched.on < 1.0F : true;
   }

   static float glowOf(Lamp chainLamp, long timeNanos) {
      float glowOf = lightOf(chainLamp, timeNanos);
      if (chainLamp.street() && chainLamp.switchedAt != 0L) {
         float deltaTimeNanos = (float)(timeNanos - chainLamp.switchedAt) / 1.0E9F;
         if (deltaTimeNanos >= 0.7F) {
            return glowOf;
         } else {
            float seed = chainLamp.seed;
            float flicker = deltaTimeNanos < 0.08F + seed * 0.05F
               ? 0.85F
               : (deltaTimeNanos < 0.17F + seed * 0.05F ? 0.1F : (deltaTimeNanos < 0.24F + seed * 0.06F ? 0.7F : (deltaTimeNanos < 0.32F + seed * 0.06F ? 0.2F : 1.0F)));
            return Math.max(flicker * Math.max(glowOf, 0.6F), glowOf * 0.4F);
         }
      } else {
         return glowOf;
      }
   }

   private static float smooth(float on) {
      return on * on * (3.0F - 2.0F * on);
   }

   public static void beginFrame(Camera camera, Matrix4fc matrix4fc, Matrix4fc beginFrameMatrix4fc, GpuBufferSlice gpuBufferSlice) {
      framed = !LampPlanner.LAMPS.isEmpty();
      if (framed) {
         VIEW.set(matrix4fc);
         VIEW_PROJ.set(beginFrameMatrix4fc).mul(matrix4fc);
         VIEW_PROJ.invert(INVERSE);
         Vec3d cameraPos = camera.getCameraPos();
         camX = cameraPos.x;
         camY = cameraPos.y;
         camZ = cameraPos.z;
         fog = gpuBufferSlice;
      }
   }

   public static void render() {
      boolean renderFramed = framed;
      framed = false;
      if (renderFramed && !LampPlanner.LAMPS.isEmpty()) {
         FullbrightRenderer.render(System.nanoTime());
      }
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      String verb = split[0];
      switch (verb) {
         case "night":
            forcedNight = split.length > 1 ? Float.parseFloat(split[1]) : 1.0F;
            break;
         case "timing":
            timing = split.length < 2 || Boolean.parseBoolean(split[1]);
            break;
         case "strength":
            FullbrightRenderer.strength = split.length > 1 ? Float.parseFloat(split[1]) : 1.15F;
            break;
         case "view":
            view(split.length > 1 ? split[1] : "street", split.length > 2 ? Float.parseFloat(split[2]) : 7.0F, split.length > 3 ? Float.parseFloat(split[3]) : 0.0F);
            break;
         case "probe":
            probe();
            break;
         default:
            int count = 0;
            int devCount = 0;
            int otherCount = 0;
            int nextCount = 0;

            for (Lamp lamp : LampPlanner.LAMPS) {
               switch (lamp.kind) {
                  case 0:
                     count++;
                     break;
                  case 1:
                     devCount++;
                     break;
                  default:
                     otherCount++;
               }

               if (lamp.spread != null) {
                  nextCount++;
               }
            }

            ClientWorld world = MinecraftClient.getInstance().world;
            KothBase.LOGGER
               .info(
                  "Fullbright: {} street lamps, {} wall lamps, {} lanterns ({} lit), {} cells pending; night vision {}, sky {} night {}",
                  new Object[]{
                     count,
                     devCount,
                     otherCount,
                     nextCount,
                     LampPlanner.pending(),
                     String.format(Locale.ROOT, "%.2f", nightVision),
                     String.format(Locale.ROOT, "%.2f", skyFactor),
                     world == null ? "-" : String.format(Locale.ROOT, "%.2f", night(world))
                  }
               );
      }
   }

   private static void view(String name, float radius, float rise) {
      MinecraftClient client = MinecraftClient.getInstance();
      ClientPlayerEntity player = client.player;
      ClientWorld world = client.world;
      if (player != null && world != null) {
         byte data = switch (name) {
            case "wall" -> 1;
            case "lantern" -> 2;
            default -> 0;
         };
         Lamp lamp = null;
         double squaredDistanceTo = Double.MAX_VALUE;

         for (Lamp viewLamp : LampPlanner.LAMPS) {
            double minSquaredDistanceTo = player.squaredDistanceTo(viewLamp.x, viewLamp.y, viewLamp.z);
            if (viewLamp.kind == data && viewLamp.gone == 0L && minSquaredDistanceTo < squaredDistanceTo) {
               lamp = viewLamp;
               squaredDistanceTo = minSquaredDistanceTo;
            }
         }

         if (lamp == null) {
            KothBase.LOGGER.info("Fullbright: no {} lamp to look at", name);
         } else {
            double lightX = lamp.lightX();
            double lightZ = lamp.lightZ();
            double lampY = lamp.street() ? lamp.y + (lamp.lightY() - lamp.y) * 0.45 : lamp.lightY() - 0.5;

            for (int i = 0; i < 24; i++) {
               double angle = lamp.yaw + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * (Math.PI / 12);
               double x = lightX + Math.sin(angle) * radius;
               double z = lightZ + Math.cos(angle) * radius;
               double topY;
               if (lamp.street()) {
                  int endTopY = world.getTopY(Type.MOTION_BLOCKING_NO_LEAVES, MathHelper.floor(x), MathHelper.floor(z));
                  if (Math.abs(endTopY - lamp.y) > 3.0) {
                     continue;
                  }

                  topY = endTopY + rise;
               } else {
                  topY = lamp.lightY() - 1.4;

                  for (int j = 0; j < 4; j++) {
                     BlockPos ofFloored = BlockPos.ofFloored(x, lamp.lightY() - 1.0 - j, z);
                     if (!world.getBlockState(ofFloored).getCollisionShape(world, ofFloored).isEmpty()) {
                        topY = ofFloored.getY() + 1.0;
                        break;
                     }
                  }
               }

               BlockPos pos = BlockPos.ofFloored(x, topY, z);
               if (world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()
                  && world.getBlockState(pos.up()).getCollisionShape(world, pos.up()).isEmpty()) {
                  Vec3d position = new Vec3d(x, topY + 1.62, z);
                  Vec3d end = new Vec3d(lightX, lampY, lightZ);
                  if (world.raycast(new RaycastContext(position, end, ShapeType.COLLIDER, FluidHandling.NONE, player)).getType()
                     == HitResult.Type.MISS) {
                     double deltaLightX = lightX - position.x;
                     double deltaLampY = lampY - position.y;
                     double deltaLightZ = lightZ - position.z;
                     float degrees = (float)Math.toDegrees(Math.atan2(-deltaLightX, deltaLightZ));
                     float viewDegrees = (float)(-Math.toDegrees(Math.atan2(deltaLampY, Math.sqrt(deltaLightX * deltaLightX + deltaLightZ * deltaLightZ))));
                     player.networkHandler.sendChatCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, topY, z, degrees, viewDegrees));
                     KothBase.LOGGER
                        .info(
                           "Fullbright: looking at a {} lamp ({}) at {} {} {}",
                           new Object[]{
                              name,
                              lamp.model.name,
                              String.format(Locale.ROOT, "%.1f", lamp.x),
                              String.format(Locale.ROOT, "%.1f", lamp.y),
                              String.format(Locale.ROOT, "%.1f", lamp.z)
                           }
                        );
                     return;
                  }
               }
            }

            KothBase.LOGGER
               .info("Fullbright: no place to look at the {} lamp at {} from", name, BlockPos.ofFloored(lamp.x, lamp.y, lamp.z).toShortString());
         }
      }
   }

   private static void probe() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player != null) {
         for (int i = 0; i <= 2; i++) {
            Lamp lamp = null;
            double squaredDistanceTo = Double.MAX_VALUE;

            for (Lamp probeLamp : LampPlanner.LAMPS) {
               double minSquaredDistanceTo = client.player.squaredDistanceTo(probeLamp.x, probeLamp.y, probeLamp.z);
               if (probeLamp.kind == i && minSquaredDistanceTo < squaredDistanceTo) {
                  lamp = probeLamp;
                  squaredDistanceTo = minSquaredDistanceTo;
               }
            }

            if (lamp != null) {
               KothBase.LOGGER
                  .info(
                     "Fullbright probe: {} at {} {} {} (light at {}), {} m away, light {}, glow {}: {}",
                     new Object[]{
                        lamp.model.name,
                        String.format(Locale.ROOT, "%.1f", lamp.x),
                        String.format(Locale.ROOT, "%.1f", lamp.y),
                        String.format(Locale.ROOT, "%.1f", lamp.z),
                        String.format(Locale.ROOT, "%.1f", lamp.lightY()),
                        String.format(Locale.ROOT, "%.0f", Math.sqrt(squaredDistanceTo)),
                        String.format(Locale.ROOT, "%.2f", lightOf(lamp, System.nanoTime())),
                        String.format(Locale.ROOT, "%.2f", glowOf(lamp, System.nanoTime())),
                        LightField.describe(lamp)
                     }
                  );
            }
         }

         KothBase.LOGGER.info("Fullbright probe: {}", FullbrightRenderer.describe());
      }
   }
}
