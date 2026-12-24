package dev.koth.visuals.render.chroma;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BeforeEntities;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BeforeTranslucent;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.render.ChromaModule;
public final class ChromaEngine {
   static final int MAX_BLOOMS = 64;
   private static final float WET = 2.4F;
   private static final double BRUSH_STEP = 1.0;
   private static final double OTHERS_STEP = 1.25;
   private static final double OTHERS_RANGE = 64.0;
   private static final double FALL_LEAST = 1.2;
   static final PaintGrid PAINT = new PaintGrid();
   static final List<ChromaEngine.PaintSpot> blooms = new ArrayList<>();
   static double clock;
   private static long lastFrame;
   private static boolean framed;
   static final Matrix4f viewProj = new Matrix4f();
   static final Matrix4f inverse = new Matrix4f();
   static float focal;
   static double camX;
   static double camY;
   static double camZ;
   static boolean shaders;
   static boolean visible;
   static float flood;
   static float far = 256.0F;
   static float sky;
   @Nullable
   private static ClientWorld lastLevel;
   private static boolean brushed;
   private static double brushX;
   private static double brushY;
   private static double brushZ;
   private static double brushAt;
   private static boolean grounded = true;
   private static double peak;
   private static final Int2ObjectMap<ChromaEngine.PaintMark> walkers = new Int2ObjectOpenHashMap();
   private static boolean frozen;
   private static boolean floodHeld;
   private static boolean brushOff;
   private static boolean watchAll;
   static int debug;
   @Nullable
   static int[] devTone;
   @Nullable
   private static String lastError;

   private ChromaEngine() {
   }

   public static void onEnable() {
      if (!visible) {
         visible = true;
         flood = far + 32.0F;
      }

      brushed = false;
   }

   public static void onBlast(Vec3d center, float power) {
      MinecraftClient client = MinecraftClient.getInstance();
      ChromaModule chromaModule = ModuleManager.CHROMA;
      if (chromaModule.enabled()
         && chromaModule.splashes.enabled()
         && client.world != null
         && client.player != null
         && !(client.player.getEntityPos().squaredDistanceTo(center) > 4096.0)) {
         double groundY = ground(client.world, center.add(0.0, 0.5, 0.0), power + 4.0);
         splash(center.x, Double.isNaN(groundY) ? center.y : groundY, center.z, chromaModule.brush.floatValue(), Math.clamp(power / 2.0F, 1.2F, 2.6F));
      }
   }

   public static void onAttack(PlayerEntity playerEntity, Entity entity) {
      MinecraftClient client = MinecraftClient.getInstance();
      ChromaModule chromaModule = ModuleManager.CHROMA;
      if (playerEntity == client.player && chromaModule.enabled() && chromaModule.splashes.enabled() && entity instanceof LivingEntity && client.world != null) {
         double groundY = entity.isOnGround() ? entity.getY() : ground(client.world, entity.getEntityPos(), 6.0);
         splash(entity.getX(), Double.isNaN(groundY) ? entity.getY() : groundY, entity.getZ(), chromaModule.brush.floatValue() * 0.55F, 1.0F);
      }
   }

   static void splash(double x, double y, double z, float radius, float intensity) {
      ThreadLocalRandom current = ThreadLocalRandom.current();
      float strength = radius * intensity;
      spawn(new ChromaEngine.PaintSpot(x, y, z, strength, 0.34F + 0.035F * strength, 1.0F, clock));
      int count = 4 + Math.round(3.0F * intensity);

      for (int i = 0; i < count; i++) {
         double angle = current.nextDouble() * Math.PI * 2.0;
         float spread = strength * (0.95F + 0.6F * current.nextFloat());
         float size = Math.max(strength * (0.12F + 0.14F * current.nextFloat()), 0.8F);
         spawn(
            new ChromaEngine.PaintSpot(
               x + Math.cos(angle) * spread,
               y,
               z + Math.sin(angle) * spread,
               size,
               0.22F + 0.05F * size,
               1.0F,
               clock + 0.05 + 0.18 * current.nextDouble()
            )
         );
      }
   }

   private static void spawn(ChromaEngine.PaintSpot bloom) {
      if (blooms.size() >= 64) {
         ChromaEngine.PaintSpot oldest = blooms.removeFirst();
         if (!oldest.painted) {
            PAINT.paint(oldest.x, oldest.y, oldest.z, oldest.radiusAt(clock), tick(), memoryTicks());
         }
      }

      blooms.add(bloom);
   }

   private static void brush(MinecraftClient client, ClientWorld world) {
      ClientPlayerEntity player = client.player;
      if (player != null && !player.isSpectator() && !brushOff) {
         ChromaModule chromaModule = ModuleManager.CHROMA;
         float radius = chromaModule.brush.floatValue();
         double y = player.getY();
         boolean onGround = player.isOnGround();
         if (!onGround) {
            peak = grounded ? y : Math.max(peak, y);
         } else if (!grounded && brushed) {
            double fall = peak - y;
            if (fall >= 1.2 && chromaModule.splashes.enabled() && !player.isTouchingWater()) {
               splash(player.getX(), y, player.getZ(), radius, (float)Math.clamp(1.05 + fall / 8.0, 1.1, 1.8));
            }
         }

         grounded = onGround;
         double groundY = onGround ? y : ground(world, player.getEntityPos(), 20.0);
         if (!Double.isNaN(groundY)) {
            Vec3d velocity = player.getVelocity();
            double aheadX = player.getX() + velocity.x * 3.0;
            double aheadZ = player.getZ() + velocity.z * 3.0;
            double deltaX = aheadX - brushX;
            double deltaY = groundY - brushY;
            double deltaZ = aheadZ - brushZ;
            boolean moved = deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ >= 1.0;
            int memory = chromaModule.memorySeconds();
            double maxAge = memory == 0 ? 60.0 : Math.min(memory * 0.25, 8.0);
            if (!brushed || moved || clock - brushAt > maxAge) {
               float grow = 0.45F + 0.06F * radius;
               if (!brushed) {
                  spawn(new ChromaEngine.PaintSpot(aheadX, groundY, aheadZ, radius * 1.3F, grow * 1.3F, 1.0F, clock));
               } else {
                  spawn(new ChromaEngine.PaintSpot(aheadX, groundY, aheadZ, radius, grow, moved ? 0.35F : 0.0F, clock));
               }

               brushed = true;
               brushX = aheadX;
               brushY = groundY;
               brushZ = aheadZ;
               brushAt = clock;
            }
         }
      }
   }

   private static void others(MinecraftClient client, ClientWorld world) {
      ChromaModule chromaModule = ModuleManager.CHROMA;
      if ((chromaModule.others.enabled() || watchAll) && client.player != null) {
         int watchedCount = 0;
         if (watchAll) {
            for (Entity entity : world.getEntities()) {
               if (entity instanceof LivingEntity living && entity != client.player) {
                  watch(client.player, living, chromaModule);
                  watchedCount++;
               }
            }
         } else {
            for (AbstractClientPlayerEntity player : world.getPlayers()) {
               if (player != client.player) {
                  watch(client.player, player, chromaModule);
                  watchedCount++;
               }
            }
         }

         if (walkers.size() > watchedCount) {
            walkers.values().removeIf(walker -> !walker.seen);
         }

         ObjectIterator iterator = walkers.values().iterator();

         while (iterator.hasNext()) {
            ChromaEngine.PaintMark walker = (ChromaEngine.PaintMark)iterator.next();
            walker.seen = false;
         }
      } else {
         walkers.clear();
      }
   }

   private static void watch(ClientPlayerEntity player, LivingEntity living, ChromaModule chromaModule) {
      ChromaEngine.PaintMark walker = walkers.get(living.getId());
      if (walker == null) {
         walker = new ChromaEngine.PaintMark();
         walker.x = living.getX();
         walker.y = living.getY();
         walker.z = living.getZ();
         walkers.put(living.getId(), walker);
      }

      walker.seen = true;
      if (living.age != walker.tick) {
         walker.tick = living.age;
         boolean hidden = living.isInvisibleTo(player) || living.isSpectator() || living.hasVehicle() || living.squaredDistanceTo(player) > 4096.0;
         boolean onGround = living.isOnGround();
         double x = living.getX();
         double y = living.getY();
         double z = living.getZ();
         float radius = chromaModule.brush.floatValue() * 0.7F;
         if (!onGround) {
            walker.peak = walker.grounded ? y : Math.max(walker.peak, y);
         } else if (!walker.grounded && !hidden && walker.peak - y >= 1.2 && chromaModule.splashes.enabled() && !living.isTouchingWater()) {
            splash(x, y, z, radius, 1.1F);
         }

         walker.grounded = onGround;
         double deltaX = x - walker.x;
         double deltaY = y - walker.y;
         double deltaZ = z - walker.z;
         if (onGround && !hidden && deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ >= 1.5625) {
            spawn(new ChromaEngine.PaintSpot(x, y, z, radius, 0.4F + 0.06F * radius, 0.3F, clock));
            walker.x = x;
            walker.y = y;
            walker.z = z;
         }
      }
   }

   private static double ground(ClientWorld world, Vec3d entityPos, double reach) {
      BlockHitResult raycast = world.raycast(new RaycastContext(entityPos, entityPos.add(0.0, -reach, 0.0), ShapeType.COLLIDER, FluidHandling.ANY, ShapeContext.absent()));
      return raycast.getType() == Type.BLOCK ? raycast.getPos().y : Double.NaN;
   }

   private static void settle() {
      int now = tick();
      int memory = memoryTicks();
      Iterator iterator = blooms.iterator();

      while (iterator.hasNext()) {
         ChromaEngine.PaintSpot bloom = (ChromaEngine.PaintSpot)iterator.next();
         double age = clock - bloom.born;
         if (!bloom.painted && age >= bloom.grow) {
            PAINT.paint(bloom.x, bloom.y, bloom.z, bloom.radius, now, memory);
            bloom.painted = true;
         }

         if (bloom.painted && age >= 2.4F) {
            iterator.remove();
         }
      }
   }

   static void forget() {
      blooms.clear();
      walkers.clear();
      PAINT.clear();
      brushed = false;
      grounded = true;
      sky = 0.0F;
   }

   static int tick() {
      return (int)Math.floor(clock * 8.0);
   }

   static int memoryTicks() {
      return ModuleManager.CHROMA.memorySeconds() * 8;
   }

   static int fadeTicks() {
      int memory = ModuleManager.CHROMA.memorySeconds();
      float seconds = memory == 0 ? 1.0F : Math.clamp(memory * 0.3F, 4.0F, 40.0F);
      return Math.round(seconds * 8.0F);
   }

   public static void beginFrame(Camera camera, Matrix4fc positionMatrix, Matrix4fc projectionMatrix) {
      if (!false) {
         MinecraftClient client = MinecraftClient.getInstance();
         framed = (visible || ModuleManager.CHROMA.enabled()) && !client.gameRenderer.isRenderingPanorama();
         if (framed) {
            viewProj.set(projectionMatrix).mul(positionMatrix);
            viewProj.invert(inverse);
            focal = projectionMatrix.m11();
            Vec3d cameraPos = camera.getCameraPos();
            camX = cameraPos.x;
            camY = cameraPos.y;
            camZ = cameraPos.z;
            shaders = ClientBridge.irisCompatInUse();
            if (shaders) {
               HandMaskRenderer.want();
            }
         }
      }
   }

   private static void keepDepth(boolean writeDepth) {
      if (framed && visible && ModuleManager.CHROMA.living.enabled() && !false) {
         try {
            ChromaRenderer.keepDepth(writeDepth);
         } catch (Throwable error) {
            fail(error);
         }
      }
   }

   public static void render() {
      if (!false) {
         boolean wasFramed = framed;
         framed = false;
         MinecraftClient client = MinecraftClient.getInstance();
         ClientWorld world = client.world;
         ChromaModule chromaModule = ModuleManager.CHROMA;
         far = client.options.getClampedViewDistance() * 16.0F + 48.0F;
         if (world != lastLevel) {
            lastLevel = world;
            forget();
            if (chromaModule.enabled()) {
               visible = true;
               flood = far + 32.0F;
            }
         }

         long now = System.nanoTime();
         float deltaNow = lastFrame == 0L ? 0.0F : Math.min((float)(now - lastFrame) / 1.0E9F, 0.1F);
         lastFrame = now;
         if (wasFramed && world != null) {
            boolean running = !frozen && !client.isPaused();
            if (running) {
               clock += deltaNow;
               move(chromaModule.enabled(), deltaNow);
            }

            if (visible) {
               PAINT.setFade(fadeTicks());
               if (running && chromaModule.enabled()) {
                  brush(client, world);
                  others(client, world);
               }

               settle();
               PAINT.follow(camX, camZ);
               PAINT.sweep(tick(), memoryTicks(), 16, camX, camZ);
               skyColour(deltaNow);

               try {
                  ChromaRenderer.draw(client);
               } catch (Throwable error) {
                  fail(error);
               }
            }
         } else {
            if (!chromaModule.enabled() && visible) {
               visible = false;
               forget();
            }

            lastFrame = 0L;
         }
      }
   }

   private static void move(boolean enabled, float deltaNow) {
      if (!floodHeld) {
         if (enabled) {
            if (!visible) {
               visible = true;
               flood = far + 32.0F;
            }

            flood = Math.max(0.0F, flood - deltaNow * (10.0F + flood * 1.7F));
         } else if (visible) {
            flood = flood + deltaNow * (10.0F + flood * 1.9F);
            if (flood > far + 48.0F) {
               visible = false;
               forget();
            }
         }
      }
   }

   private static void skyColour(float deltaNow) {
      int now = tick();
      float sum = 0.0F;
      int samples = 0;
      double probeY = camY - 1.6;

      for (int ring = 1; ring <= 4; ring++) {
         double ringRadius = ring * ring * 2.5;

         for (int i = 0; i < 12; i++) {
            double angle = (i + ring * 0.5) * Math.PI / 6.0;
            sum += PAINT.colour((int)Math.floor(camX + Math.cos(angle) * ringRadius), (int)Math.floor(camZ + Math.sin(angle) * ringRadius), probeY, now);
            samples++;
         }
      }

      float brightness = Math.max(sum / samples * 0.8F, smoothstep(far * 0.55F, far, flood));
      sky = sky + (brightness - sky) * (1.0F - (float)Math.exp(-deltaNow / 0.8F));
   }

   private static void fail(Throwable error) {
      String errorText = error.toString();
      if (!errorText.equals(lastError)) {
         lastError = errorText;
         KothBase.LOGGER.error("KOTH chroma failed", error);
      }
   }

   static float smoothstep(float lowerEdge, float upperEdge, float input) {
      float ratio = Math.clamp((input - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return ratio * ratio * (3.0F - 2.0F * ratio);
   }

   private static void path(ClientWorld world, ClientPlayerEntity player, float length, float radius) {
      double yawRadians = Math.toRadians(player.getYaw());
      double sinYaw = -Math.sin(yawRadians);
      double cosYaw = Math.cos(yawRadians);

      for (float distance = 0.0F; distance <= length; distance++) {
         double wobble = Math.sin(distance / 7.0) * 3.5;
         double x = player.getX() + sinYaw * distance - cosYaw * wobble;
         double z = player.getZ() + cosYaw * distance + sinYaw * wobble;
         double groundY = ground(world, new Vec3d(x, player.getY() + 24.0, z), 60.0);
         if (!Double.isNaN(groundY)) {
            PAINT.paint(x, groundY, z, radius, tick(), memoryTicks());
         }
      }
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      MinecraftClient client = MinecraftClient.getInstance();
      ClientPlayerEntity player = client.player;
      float radius = ModuleManager.CHROMA.brush.floatValue();
      String selector = split[0];
      switch (selector) {
         case "bloom":
            if (player != null) {
               float bloomRadius = split.length > 1 ? Float.parseFloat(split[1]) : radius;
               spawn(new ChromaEngine.PaintSpot(player.getX(), player.getY(), player.getZ(), bloomRadius, 0.45F + 0.06F * bloomRadius, 1.0F, clock));
            }
            break;
         case "splash":
            if (player != null) {
               splash(player.getX(), player.getY(), player.getZ(), radius, split.length > 1 ? Float.parseFloat(split[1]) : 1.4F);
            }
            break;
         case "path":
            if (player != null && client.world != null) {
               path(client.world, player, split.length > 1 ? Float.parseFloat(split[1]) : 40.0F, split.length > 2 ? Float.parseFloat(split[2]) : radius);
            }
            break;
         case "paint":
            if (player != null) {
               PAINT.paint(player.getX(), player.getY(), player.getZ(), split.length > 1 ? Float.parseFloat(split[1]) : 12.0F, tick(), memoryTicks());
            }
            break;
         case "freeze":
            frozen = true;
            break;
         case "unfreeze":
            frozen = false;
            break;
         case "flood":
            floodHeld = split.length > 1;
            if (floodHeld) {
               visible = true;
               flood = Float.parseFloat(split[1]);
            }
            break;
         case "brush":
            brushOff = split.length > 1 && !Boolean.parseBoolean(split[1]);
            break;
         case "watchall":
            watchAll = split.length < 2 || Boolean.parseBoolean(split[1]);
            break;
         case "tone":
            devTone = split.length < 4 ? null : new int[]{Integer.parseInt(split[1], 16), Integer.parseInt(split[2], 16), Integer.parseInt(split[3], 16)};
            break;
         case "debug":
            debug = split.length > 1 ? Integer.parseInt(split[1]) : 0;
            break;
         case "view":
            client.options
               .setPerspective(
                  split.length > 1 && split[1].equals("back")
                     ? Perspective.THIRD_PERSON_BACK
                     : (split.length > 1 && split[1].equals("front") ? Perspective.THIRD_PERSON_FRONT : Perspective.FIRST_PERSON)
               );
            break;
         case "clear":
            forget();
            break;
         case "timing":
            ChromaRenderer.setTiming(split.length < 2 || Boolean.parseBoolean(split[1]));
            break;
         default:
            KothBase.LOGGER
               .info(
                  "Chroma: visible {}, flood {} (far {}), sky {}, {} blooms, {} regions, clock {}, {} walkers",
                  new Object[]{
                     visible,
                     String.format(Locale.ROOT, "%.1f", flood),
                     far,
                     String.format(Locale.ROOT, "%.2f", sky),
                     blooms.size(),
                     PAINT.regionCount(),
                     String.format(Locale.ROOT, "%.2f", clock),
                     walkers.size()
                  }
               );
      }
   }

   static {
      WorldRenderEvents.BEFORE_ENTITIES.register((BeforeEntities)context -> keepDepth(false));
      WorldRenderEvents.BEFORE_TRANSLUCENT.register((BeforeTranslucent)context -> keepDepth(true));
   }

   static final class PaintSpot {
      final double x;
      final double y;
      final double z;
      final float radius;
      final float grow;
      final float wet;
      final double born;
      boolean painted;

      PaintSpot(double x, double y, double z, float radius, float grow, float wet, double born) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.radius = radius;
         this.grow = grow;
         this.wet = wet;
         this.born = born;
      }

      float radiusAt(double age) {
         double elapsed = age - this.born;
         if (elapsed <= 0.0) {
            return 0.0F;
         } else {
            float progress = (float)Math.min(elapsed / this.grow, 1.0);
            float inverse = 1.0F - progress;
            return this.radius * (1.0F - inverse * inverse * inverse);
         }
      }

      float wetAt(double age) {
         double elapsed = age - this.born;
         return elapsed < 0.0 ? 0.0F : this.wet * (1.0F - ChromaEngine.smoothstep(0.84000003F, 2.4F, (float)elapsed));
      }
   }

   private static final class PaintMark {
      double x;
      double y;
      double z;
      boolean grounded = true;
      boolean seen;
      double peak;
      int tick = -1;
   }
}
