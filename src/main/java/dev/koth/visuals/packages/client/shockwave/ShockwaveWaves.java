package dev.koth.visuals.packages.client.shockwave;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.packages.client.resources.IrisCompat;
import dev.koth.visuals.module.impl.render.Shockwave;
import dev.koth.visuals.render.shockwave.WaveMath;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import dev.koth.visuals.annotations.Nullable;

public final class ShockwaveWaves {
   static final int MAX_WAVES = 48;
   static final int GRID = 64;
   private static final double FALL_LEAST = 0.6;
   private static final double FALL_MOST = 6.0;
   private static final double STEP_DISTANCE = 1.6666666666666667;
   private static final double OTHERS_RANGE = 48.0;
   static final List<WaveMath.Wave> waves = new ArrayList<>();
   private static final GroundHeightCache GROUND = new GroundHeightCache();
   private static final Int2ObjectMap<ShockwaveWaves.NestedWave> footings = new Int2ObjectOpenHashMap();
   @Nullable
   private static ClientWorld lastLevel;
   static double clock;
   private static long lastFrame;
   private static boolean framed;
   static final Matrix4f viewProj = new Matrix4f();
   static final Matrix4f inverse = new Matrix4f();
   static float focal;
   static double camX;
   static double camY;
   static double camZ;
   @Nullable
   static GpuBufferSlice fog;
   static boolean shaders;
   static int originX;
   static int originZ;
   static int baseY;
   static final float[] tops = new float[4096];
   static final float[] sinks = new float[4096];
   static final float[] shines = new float[4096];
   static final float[] hues = new float[4096];
   private static final float[] weights = new float[4096];
   static int boxX0 = 64;
   static int boxZ0 = 64;
   static int boxX1 = -1;
   static int boxZ1 = -1;
   static float deepest;
   static float highest;
   static boolean moving;
   private static double frozenAge = -1.0;
   private static boolean demo;
   private static double lastDemo;
   private static float demoFall = 3.0F;
   private static boolean watchAll;
   private static String lastError;

   private ShockwaveWaves() {
   }

   public static void onLand(Entity entity, double fallDistance) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (entity == client.player && ModuleManager.SHOCKWAVE.enabled() && !entity.isSpectator()) {
         land(entity.getX(), entity.getY(), entity.getZ(), fallDistance);
      }
   }

   public static void onStep(Entity entity) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (entity == client.player && entity.isOnGround() && ModuleManager.SHOCKWAVE.enabled() && ModuleManager.SHOCKWAVE.steps.enabled() && !entity.isSpectator()) {
         step(entity.getX(), entity.getY(), entity.getZ());
      }
   }

   public static void onBlast(Vec3d vec, float strength) {
      MinecraftClient client = MinecraftClient.getInstance();
      Shockwave shockwave = ModuleManager.SHOCKWAVE;
      if (shockwave.enabled()
         && shockwave.blasts.enabled()
         && client.world != null
         && client.player != null
         && !(client.player.getEntityPos().squaredDistanceTo(vec) > 2304.0)) {
         double floor = ground(client.world, vec, strength + 2.0);
         if (!Double.isNaN(floor)) {
            float blastStrength = Math.clamp(strength / 4.0F, 0.5F, 1.6F);
            spawn(
               new WaveMath.Wave(
                  vec.x, vec.z, floor, clock, shockwave.size.floatValue() * (5.0F + 5.0F * blastStrength), shockwave.strength.floatValue() * (0.2F + 0.09F * blastStrength), hue(), 2
               )
            );
         }
      }
   }

   static void land(double x, double y, double z, double fallSpeed) {
      if (!(fallSpeed < 0.6)) {
         Shockwave shockwave = ModuleManager.SHOCKWAVE;
         float force = (float)Math.clamp((fallSpeed - 0.6) / 5.4, 0.0, 1.0);
         float floatValue = shockwave.size.floatValue() * (3.4F + 7.0F * force);
         float depth = shockwave.strength.floatValue() * (0.16F + 0.14F * force);
         spawn(new WaveMath.Wave(x, z, y, clock, floatValue, depth, hue(), 0));
      }
   }

   static void step(double x, double y, double z) {
      spawn(new WaveMath.Wave(x, z, y, clock, 1.25F, ModuleManager.SHOCKWAVE.strength.floatValue() * 0.07F, hue(), 1));
   }

   public static void previewLand(LivingEntity living, double strength) {
      land(living.getX(), living.getY(), living.getZ(), strength);
   }

   public static void previewStep(LivingEntity living, double x, double z) {
      step(living.getX() + x, living.getY(), living.getZ() + z);
   }

   public static void previewBlast(LivingEntity living, double x, double z) {
      Shockwave shockwave = ModuleManager.SHOCKWAVE;
      spawn(
         new WaveMath.Wave(
            living.getX() + x, living.getZ() + z, living.getY(), clock, shockwave.size.floatValue() * 10.0F, shockwave.strength.floatValue() * 0.29F, hue(), 2
         )
      );
   }

   private static void spawn(WaveMath.Wave wave) {
      if (waves.size() >= 48) {
         waves.removeFirst();
      }

      waves.add(wave);
   }

   private static float hue() {
      return ThreadLocalRandom.current().nextFloat();
   }

   private static double ground(ClientWorld world, Vec3d vec, double strength) {
      BlockHitResult raycast = world.raycast(new RaycastContext(vec, vec.add(0.0, -strength, 0.0), ShapeType.COLLIDER, FluidHandling.ANY, ShapeContext.absent()));
      return raycast.getType() == Type.BLOCK && raycast.getSide() == Direction.UP ? raycast.getPos().y : Double.NaN;
   }

   private static void watchOthers(MinecraftClient client, ClientWorld world) {
      Shockwave shockwave = ModuleManager.SHOCKWAVE;
      if ((shockwave.others.enabled() || watchAll) && client.player != null) {
         int count = 0;
         if (watchAll) {
            for (Entity entity : world.getEntities()) {
               if (entity instanceof LivingEntity living && entity != client.player) {
                  watch(client.player, living, shockwave.steps.enabled());
                  count++;
               }
            }
         } else {
            for (AbstractClientPlayerEntity player : world.getPlayers()) {
               if (player != client.player) {
                  watch(client.player, player, shockwave.steps.enabled());
                  count++;
               }
            }
         }

         if (footings.size() > count) {
            footings.values().removeIf(nestedWave -> !nestedWave.seen);
         }

         ObjectIterator iterator = footings.values().iterator();

         while (iterator.hasNext()) {
            ShockwaveWaves.NestedWave nestedWave = (ShockwaveWaves.NestedWave)iterator.next();
            nestedWave.seen = false;
         }
      } else {
         footings.clear();
      }
   }

   private static void watch(ClientPlayerEntity player, LivingEntity living, boolean enabled) {
      ShockwaveWaves.NestedWave footing = footings.get(living.getId());
      if (footing == null) {
         footings.put(living.getId(), new ShockwaveWaves.NestedWave(living));
      } else {
         footing.seen = true;
         if (living.age != footing.tick) {
            footing.tick = living.age;
            double x = living.getX();
            double peak = living.getY();
            double z = living.getZ();
            boolean grounded = living.isOnGround();
            boolean shouldLand = living.isInvisibleTo(player)
               || living.isSpectator()
               || living.hasVehicle()
               || living.isTouchingWater()
               || living.isGliding()
               || living.squaredDistanceTo(player) > 2304.0;
            if (!grounded) {
               footing.peak = footing.grounded ? peak : Math.max(footing.peak, peak);
               footing.walked = 0.0;
            } else if (!footing.grounded) {
               if (!shouldLand) {
                  land(x, peak, z, footing.peak - peak);
               }

               footing.walked = 0.0;
            } else {
               double footingX = x - footing.x;
               double footingZ = z - footing.z;
               footing.walked = footing.walked + Math.sqrt(footingX * footingX + footingZ * footingZ);
               if (footing.walked > 1.6666666666666667) {
                  footing.walked--;
                  if (enabled && !shouldLand) {
                     step(x, peak, z);
                  }
               }
            }

            footing.grounded = grounded;
            footing.x = x;
            footing.z = z;
         }
      }
   }

   public static void clear() {
      waves.clear();
      footings.clear();
      GROUND.clear();
      moving = false;
   }

   public static void beginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix, GpuBufferSlice gpuBufferSlice) {
      framed = ModuleManager.SHOCKWAVE.enabled();
      if (framed) {
         viewProj.set(projectionMatrix).mul(viewMatrix);
         viewProj.invert(inverse);
         focal = projectionMatrix.m11();
         Vec3d cameraPos = camera.getCameraPos();
         camX = cameraPos.x;
         camY = cameraPos.y;
         camZ = cameraPos.z;
         fog = gpuBufferSlice;
         shaders = IrisCompat.inUse();
         if (shaders && !waves.isEmpty()) {
            HandMaskRenderer.want();
         }
      }
   }

   public static void render(boolean enabled) {
      if (enabled == cyberspace() && !false) {
         boolean renderFramed = framed;
         framed = false;
         MinecraftClient client = MinecraftClient.getInstance();
         ClientWorld world = client.world;
         if (world != lastLevel) {
            lastLevel = world;
            clear();
         }

         if (renderFramed && world != null) {
            long now = System.nanoTime();
            float deltaNow = lastFrame == 0L ? 0.0F : Math.min((float)(now - lastFrame) / 1.0E9F, 0.1F);
            lastFrame = now;
            if (frozenAge < 0.0 && !client.isPaused()) {
               clock += deltaNow;
            }

            watchOthers(client, world);
            if (demo && client.player != null && frozenAge < 0.0 && clock - lastDemo > 2.4) {
               lastDemo = clock;
               land(client.player.getX(), client.player.getY(), client.player.getZ(), demoFall);
            }

            double renderClock = clock;
            waves.removeIf(wave -> !wave.alive(renderClock));
            if (waves.isEmpty()) {
               moving = false;
            } else {
               GROUND.tick(now);

               try {
                  build(world, renderClock);
                  if (moving) {
                     ShockwaveRenderer.draw(client);
                  }
               } catch (Throwable error) {
                  String errorText = error.toString();
                  if (!errorText.equals(lastError)) {
                     lastError = errorText;
                     KothBase.LOGGER.error("KOTH shockwave failed", error);
                  }
               }
            }
         } else {
            if (!waves.isEmpty() || !footings.isEmpty()) {
               clear();
            }

            lastFrame = 0L;
         }
      }
   }

   private static boolean cyberspace() {
      Module byId = ModuleManager.byId("cyberspace");
      return byId != null && byId.enabled();
   }

   static void build(ClientWorld world, double clock) {
      int endCamX = (int)Math.floor(camX);
      int endCamZ = (int)Math.floor(camZ);
      originX = endCamX - 32;
      originZ = endCamZ - 32;
      baseY = (int)Math.floor(camY);

      for (int i = boxZ0; i <= boxZ1; i++) {
         int rowStart = i * 64;
         Arrays.fill(tops, rowStart + boxX0, rowStart + boxX1 + 1, Float.NaN);
         Arrays.fill(sinks, rowStart + boxX0, rowStart + boxX1 + 1, 0.0F);
         Arrays.fill(shines, rowStart + boxX0, rowStart + boxX1 + 1, 0.0F);
         Arrays.fill(hues, rowStart + boxX0, rowStart + boxX1 + 1, 0.0F);
         Arrays.fill(weights, rowStart + boxX0, rowStart + boxX1 + 1, 0.0F);
      }

      boxZ0 = 64;
      boxX0 = 64;
      boxZ1 = -1;
      boxX1 = -1;

      for (WaveMath.Wave wave : waves) {
         float extent = wave.extent() + 1.0F;
         int deltaExtent = Math.max((int)Math.floor(wave.x - extent) - originX, 0);
         int buildDeltaExtent = Math.min((int)Math.floor(wave.x + extent) - originX, 63);
         int otherDeltaExtent = Math.max((int)Math.floor(wave.z - extent) - originZ, 0);
         int nextDeltaExtent = Math.min((int)Math.floor(wave.z + extent) - originZ, 63);
         if (deltaExtent <= buildDeltaExtent && otherDeltaExtent <= nextDeltaExtent) {
            boxX0 = Math.min(boxX0, deltaExtent);
            boxZ0 = Math.min(boxZ0, otherDeltaExtent);
            boxX1 = Math.max(boxX1, buildDeltaExtent);
            boxZ1 = Math.max(boxZ1, nextDeltaExtent);

            for (int j = otherDeltaExtent; j <= nextDeltaExtent; j++) {
               int endOriginZ = originZ + j;

               for (int k = deltaExtent; k <= buildDeltaExtent; k++) {
                  int endOriginX = originX + k;
                  int topIndex = j * 64 + k;
                  float top = tops[topIndex];
                  if (Float.isNaN(top)) {
                     top = GROUND.top(world, endOriginX, endOriginZ, wave.floor);
                     if (Float.isNaN(top)) {
                        continue;
                     }

                     tops[topIndex] = top;
                  }

                  double x = endOriginX + 0.5;
                  double z = endOriginZ + 0.5;
                  float sink = WaveMath.sink(wave, x, z, top, clock);
                  float shine = WaveMath.shine(wave, x, z, top, clock);
                  sinks[topIndex] = sinks[topIndex] + sink;
                  shines[topIndex] = shines[topIndex] + shine;
                  float maxWeight = Math.abs(sink) + shine * 0.05F;
                  if (maxWeight > weights[topIndex]) {
                     weights[topIndex] = maxWeight;
                     hues[topIndex] = WaveMath.turn(wave, x, z);
                  }
               }
            }
         }
      }

      deepest = 0.0F;
      highest = 0.0F;
      moving = false;
      if (boxX1 >= boxX0) {
         for (int index = boxZ0; index <= boxZ1; index++) {
            for (int value = boxX0; value <= boxX1; value++) {
               int buildIndex = index * 64 + value;
               float sink = Math.clamp(sinks[buildIndex], -0.25F, 0.45F);
               sinks[buildIndex] = sink;
               shines[buildIndex] = Math.min(shines[buildIndex], 1.0F);
               deepest = Math.max(deepest, sink);
               highest = Math.max(highest, -sink);
               if (Math.abs(sink) > 0.0015F || shines[buildIndex] > 0.01F) {
                  moving = true;
               }
            }
         }
      }
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      MinecraftClient client = MinecraftClient.getInstance();
      ClientPlayerEntity player = client.player;
      String verb = split[0];
      switch (verb) {
         case "land":
            if (player != null) {
               land(player.getX(), player.getY(), player.getZ(), split.length > 1 ? Double.parseDouble(split[1]) : 3.0);
            }
            break;
         case "step":
            if (player != null) {
               step(player.getX(), player.getY(), player.getZ());
            }
            break;
         case "blast":
            if (player != null) {
               onBlast(
                  player.getEntityPos().add(player.getRotationVec(1.0F).multiply(4.0, 0.0, 4.0)).add(0.0, 0.5, 0.0),
                  split.length > 1 ? Float.parseFloat(split[1]) : 4.0F
               );
            }
            break;
         case "demo":
            demo = split.length < 2 || Boolean.parseBoolean(split[1]);
            if (split.length > 2) {
               demoFall = Float.parseFloat(split[2]);
            }
            break;
         case "freeze":
            frozenAge = split.length > 1 ? Double.parseDouble(split[1]) : 0.25;
            if (!waves.isEmpty()) {
               clock = waves.getLast().born + frozenAge;
            }
            break;
         case "unfreeze":
            frozenAge = -1.0;
            break;
         case "watchall":
            watchAll = split.length < 2 || Boolean.parseBoolean(split[1]);
            break;
         case "timing":
            ShockwaveRenderer.setTiming(split.length < 2 || Boolean.parseBoolean(split[1]));
            break;
         case "clear":
            clear();
            break;
         default:
            KothBase.LOGGER
               .info(
                  "Shockwave: {} waves, {} others watched, clock {}, frozen at {}, sink {} / rise {}, shaders {}",
                  new Object[]{
                     waves.size(),
                     footings.size(),
                     String.format(Locale.ROOT, "%.2f", clock),
                     frozenAge,
                     String.format(Locale.ROOT, "%.3f", deepest),
                     String.format(Locale.ROOT, "%.3f", highest),
                     shaders
                  }
               );
      }
   }

   static {
      Arrays.fill(tops, Float.NaN);
   }

   private static final class NestedWave {
      double x;
      double z;
      double peak;
      double walked;
      boolean grounded;
      int tick;
      boolean seen = true;

      NestedWave(LivingEntity living) {
         this.x = living.getX();
         this.z = living.getZ();
         this.peak = living.getY();
         this.grounded = living.isOnGround();
         this.tick = living.age;
      }
   }
}
