package dev.koth.visuals.module.impl.cosmetics.trail;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.cosmetics.skins3d.Skins3DRenderer;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.cosmetics.TrailModule;
public final class TrailRenderer {
   private static final double OTHERS_RANGE = 48.0;
   private static final int MAX_OTHERS = 16;
   private static final int RUNNER = Integer.MIN_VALUE;
   private static final float OWN_HEAD_FADE = 1.1F;
   private static final Int2ObjectMap<TrailFollower> followers = new Int2ObjectOpenHashMap();
   private static final TrailGeometry GEOMETRY = new TrailGeometry();
   private static final TrailGeometry.Particle LOOK = new TrailGeometry.Particle();
   private static final TrailRenderPipeline.TrailUniforms FRAME = new TrailRenderPipeline.TrailUniforms();
   private static final double[] ANCHOR = new double[3];
   @Nullable
   private static TrailRenderPipeline.TrailPipeline batch;
   @Nullable
   private static ClientWorld lastLevel;
   @Nullable
   private static TrailStyle lastStyle;
   @Nullable
   private static String lastError;
   private static final List<Entity> OTHERS = new ArrayList<>();
   private static final int[] PALETTE = new int[3];
   private static double clock;
   private static float animation;
   private static long lastNanos;
   private static boolean framed;
   private static final Matrix4f viewProj = new Matrix4f();
   private static final Matrix4f inverse = new Matrix4f();
   private static double camX;
   private static double camY;
   private static double camZ;
   private static float focal;
   @Nullable
   private static GpuBufferSlice fog;
   private static boolean frozen;
   private static boolean demo;
   private static double runnerX;
   private static double runnerY;
   private static double runnerZ;
   private static double runnerAngle;
   private static double runnerRadius = 2.6;
   private static double runnerHop = 0.9;
   private static boolean watchAll;
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;
   private static int timingQuads;

   private TrailRenderer() {
   }

   public static void beginFrame(Camera camera, Matrix4fc matrix4fc, Matrix4fc beginFrameMatrix4fc, GpuBufferSlice gpuBufferSlice) {
      framed = ModuleManager.TRAIL.enabled();
      if (framed) {
         viewProj.set(beginFrameMatrix4fc).mul(matrix4fc);
         viewProj.invert(inverse);
         matrix4fc.positiveX(FRAME.right);
         matrix4fc.positiveY(FRAME.up);
         Vec3d cameraPos = camera.getCameraPos();
         camX = cameraPos.x;
         camY = cameraPos.y;
         camZ = cameraPos.z;
         Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
         focal = beginFrameMatrix4fc.m11() * framebuffer.textureHeight * 0.5F;
         fog = gpuBufferSlice;
      }
   }

   public static void render(float tickProgress) {
      boolean renderFramed = framed;
      framed = false;
      MinecraftClient client = MinecraftClient.getInstance();
      ClientWorld world = client.world;
      if (world != lastLevel) {
         lastLevel = world;
         clear();
      }

      TrailModule trailModule = ModuleManager.TRAIL;
      if (renderFramed && world != null) {
         TrailStyle trailStyle = trailModule.trailStyle();
         if (trailStyle != lastStyle) {
            lastStyle = trailStyle;
            clear();
         }

         long now = System.nanoTime();
         float deltaNow = lastNanos == 0L ? 0.0F : Math.min((float)(now - lastNanos) / 1.0E9F, 0.1F);
         lastNanos = now;
         if (client.isPaused() || frozen) {
            deltaNow = 0.0F;
         }

         clock += deltaNow;
         animation += deltaNow;

         try {
            follow(client, world, tickProgress, trailStyle, deltaNow);
            draw(client, trailStyle);
         } catch (Throwable error) {
            String errorText = error.toString();
            if (!errorText.equals(lastError)) {
               lastError = errorText;
               KothBase.LOGGER.error("KOTH trail failed", error);
            }
         }
      } else {
         if (!followers.isEmpty()) {
            clear();
         }

         lastNanos = 0L;
      }
   }

   public static void clear() {
      followers.clear();
   }

   private static void follow(MinecraftClient client, ClientWorld world, float tickProgress, TrailStyle trailStyle, float deltaNow) {
      TrailModule module = ModuleManager.TRAIL;
      float floatValue = module.length.floatValue();
      float followFloatValue = module.size.floatValue();
      int[] palette = palette(module, PALETTE);
      ObjectIterator iterator = followers.values().iterator();

      while (iterator.hasNext()) {
         TrailFollower trailFollower = (TrailFollower)iterator.next();
         trailFollower.seen = false;
      }

      ClientPlayerEntity player = client.player;
      if (player != null && leavesTrail(player, player)) {
         track(player.getId(), player, tickProgress, trailStyle, deltaNow, palette, followFloatValue, floatValue);
      }

      if (player != null && (module.others.enabled() || watchAll)) {
         List<Entity> entities = OTHERS;
         entities.clear();
         if (watchAll) {
            for (Entity entity : world.getEntities()) {
               if (entity instanceof LivingEntity && entity != player && leavesTrail(player, entity)) {
                  entities.add(entity);
               }
            }
         } else {
            for (AbstractClientPlayerEntity abstractClientPlayerEntity : world.getPlayers()) {
               if (abstractClientPlayerEntity != player && leavesTrail(player, abstractClientPlayerEntity)) {
                  entities.add(abstractClientPlayerEntity);
               }
            }
         }

         if (entities.size() > 16) {
            entities.sort((entity, innerEntity) -> Double.compare(entity.squaredDistanceTo(player), innerEntity.squaredDistanceTo(player)));
         }

         for (int i = 0; i < Math.min(entities.size(), 16); i++) {
            Entity entity = entities.get(i);
            track(entity.getId(), entity, tickProgress, trailStyle, deltaNow, palette, followFloatValue, floatValue);
         }

         entities.clear();
      }

      if (demo && player != null) {
         runner(trailStyle, deltaNow, palette, followFloatValue, floatValue);
      }

      followers.values().removeIf(trailFollower -> {
         if (!trailFollower.seen) {
            trailFollower.idle(clock, deltaNow, floatValue);
         }

         return !trailFollower.seen && trailFollower.finished(clock, floatValue);
      });
   }

   private static boolean leavesTrail(ClientPlayerEntity player, Entity entity) {
      if (!entity.isSpectator() && !entity.isInvisibleTo(player) && !entity.hasVehicle() && entity.isAlive()) {
         return entity instanceof LivingEntity living && living.isSleeping() ? false : entity == player || entity.squaredDistanceTo(player) < 2304.0;
      } else {
         return false;
      }
   }

   private static void track(int id, Entity entity, float tickProgress, TrailStyle style, float deltaNow, int[] palette, float trackFloatValue, float floatValue) {
      TrailFollower follower = followers.get(id);
      if (follower == null) {
         follower = new TrailFollower(id);
         followers.put(id, follower);
      }

      follower.seen = true;
      anchor(entity, tickProgress, style, ANCHOR);
      if (style == TrailStyle.PATH) {
         ANCHOR[1] = follower.ground(entity.isOnGround(), entity.getY(), ANCHOR[1]);
      }

      follower.follow(ANCHOR[0], ANCHOR[1], ANCHOR[2], clock, deltaNow, style, palette, trackFloatValue, floatValue);
   }

   static void anchor(Entity entity, float tickProgress, TrailStyle style, double[] anchor) {
      Vec3d lerpedPos = entity.getLerpedPos(tickProgress);
      double height = entity.getHeight() * Skins3DRenderer.drawnHeight(entity);
      double lerpedPosY = lerpedPos.y;
      if (style.atHips()) {
         lerpedPosY += height * (height < 1.0 ? 0.5 : 0.47);
      }

      anchor[0] = lerpedPos.x;
      anchor[1] = lerpedPosY;
      anchor[2] = lerpedPos.z;
   }

   private static void runner(TrailStyle style, float deltaNow, int[] palette, float runnerFloatValue, float floatValue) {
      TrailFollower follower = followers.get(Integer.MIN_VALUE);
      if (follower == null) {
         follower = new TrailFollower(7);
         followers.put(Integer.MIN_VALUE, follower);
      }

      follower.seen = true;
      runnerAngle = runnerAngle + deltaNow * 5.6 / runnerRadius;
      double sin = Math.max(0.0, Math.sin(runnerAngle * 2.2)) * runnerHop;
      double lastX = runnerX + Math.cos(runnerAngle) * runnerRadius;
      double lastZ = runnerZ + Math.sin(runnerAngle) * runnerRadius;
      double lastY = runnerY + (style == TrailStyle.PATH ? 0.0 : sin) + (style.atHips() ? 0.85 : 0.0);
      follower.follow(lastX, lastY, lastZ, clock, deltaNow, style, palette, runnerFloatValue, floatValue);
   }

   public static void orbit(double feetX, double feetY, double feetZ, double tall) {
      if (tall <= 0.0) {
         if (demo && runnerHop < 0.9) {
            demo = false;
            runnerRadius = 2.6;
            runnerHop = 0.9;
         }
      } else {
         if (!demo || runnerHop >= 0.9) {
            runnerAngle = 0.0;
         }

         demo = true;
         runnerX = feetX;
         runnerY = feetY;
         runnerZ = feetZ;
         runnerRadius = tall;
         runnerHop = 0.25;
      }
   }

   static int[] palette(TrailModule module, int[] palette) {
      Palette resolve = Palette.resolve(module.palette.get(), module.color.argb());
      palette[0] = resolve.first;
      palette[1] = resolve.second;
      palette[2] = resolve.accent;
      return palette;
   }

   private static void draw(MinecraftClient client, TrailStyle style) {
      if (!followers.isEmpty() && fog != null && TrailRenderPipeline.ready(TrailRenderPipeline.WORLD)) {
         Framebuffer framebuffer = client.getFramebuffer();
         GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();
         GpuTextureView depthAttachmentView = framebuffer.getDepthAttachmentView();
         if (colorAttachmentView != null && depthAttachmentView != null) {
            TrailModule module = ModuleManager.TRAIL;
            LOOK.style = style;
            LOOK.life = module.length.floatValue();
            LOOK.size = module.size.floatValue();
            LOOK.glow = module.glow.floatValue();
            LOOK.time = animation;
            LOOK.camX = camX;
            LOOK.camY = camY;
            LOOK.camZ = camZ;
            if (batch == null) {
               batch = new TrailRenderPipeline.TrailPipeline("world");
            }

            batch.reset();
            TrailFollower follower = client.player != null && client.options.getPerspective().isFirstPerson()
               ? followers.get(client.player.getId())
               : null;
            ObjectIterator iterator = followers.values().iterator();

            while (iterator.hasNext()) {
               TrailFollower trailFollower = (TrailFollower)iterator.next();
               LOOK.headFade = trailFollower == follower ? 1.1F : 0.3F;
               GEOMETRY.path(trailFollower.path, clock, LOOK, batch);
               GEOMETRY.motes(trailFollower.motes, LOOK, batch);
            }

            if (batch.quads() != 0) {
               TrailRenderPipeline.TrailUniforms uniformData = FRAME;
               uniformData.viewProj.set(viewProj);
               uniformData.inverse.set(inverse);
               uniformData.time = animation;
               uniformData.glow = LOOK.glow;
               uniformData.size = LOOK.size;
               uniformData.style = style;
               uniformData.focal = focal;
               uniformData.widest = Math.max(6.0F, framebuffer.textureHeight * 0.011F);
               uniformData.furthest = Math.max(30.0F, framebuffer.textureHeight * 0.065F);
               uniformData.thinnest = 0.7F;
               uniformData.nearFade = 1.2F;
               palette(module, uniformData.palette);
               GpuQuery gpuQuery = timing ? beginTiming(RenderSystem.getDevice().createCommandEncoder(), batch.quads()) : null;
               TrailRenderPipeline.drawWorld(batch, uniformData, colorAttachmentView, depthAttachmentView, fog, gpuQuery);
               if (gpuQuery != null) {
                  pendingQuery = gpuQuery;
               }
            }
         }
      }
   }

   @Nullable
   private static GpuQuery beginTiming(CommandEncoder commandEncoder, int quads) {
      if (pendingQuery != null) {
         OptionalLong optionalLong = pendingQuery.getValue();
         if (optionalLong.isEmpty()) {
            return null;
         }

         pendingQuery.close();
         pendingQuery = null;
         timingMillis = timingMillis + optionalLong.getAsLong() / 1000000.0;
         timingQuads += quads;
         if (++timingFrames == 240) {
            KothBase.LOGGER
               .info(
                  "KOTH trail: {} ms GPU per frame ({} quads, {} trails)",
                  new Object[]{String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames), timingQuads / timingFrames, followers.size()}
               );
            timingMillis = 0.0;
            timingFrames = 0;
            timingQuads = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }

   private static void dump() {
      if (batch != null) {
         StringBuilder builder = new StringBuilder();
         float[] matrix = new float[16];
         viewProj.get(matrix);

         for (float element : matrix) {
            builder.append(element).append(' ');
         }

         builder.append('\n').append(batch.dump());

         try {
            Files.writeString(Path.of("trail-dump.txt"), builder);
            KothBase.LOGGER.info("Trail: dumped {} quads", batch.quads());
         } catch (IOException exception) {
            KothBase.LOGGER.error("Trail: dump failed", exception);
         }
      }
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      boolean belowLength = split.length < 2 || Boolean.parseBoolean(split[1]);
      MinecraftClient client = MinecraftClient.getInstance();
      String verb = split[0];
      switch (verb) {
         case "demo":
            demo = belowLength;
            runnerRadius = 2.6;
            runnerHop = 0.9;
            if (demo && split.length >= 5) {
               runnerX = Double.parseDouble(split[2]);
               runnerY = Double.parseDouble(split[3]);
               runnerZ = Double.parseDouble(split[4]);
               runnerAngle = 0.0;
            } else if (demo && client.player != null) {
               runnerX = client.player.getX();
               runnerY = client.player.getY();
               runnerZ = client.player.getZ();
               runnerAngle = 0.0;
            } else {
               followers.remove(Integer.MIN_VALUE);
            }
            break;
         case "freeze":
            frozen = belowLength;
            break;
         case "dump":
            dump();
            break;
         case "clear":
            clear();
            break;
         case "watchall":
            watchAll = belowLength;
            break;
         case "timing":
            timing = belowLength;
            timingMillis = 0.0;
            timingFrames = 0;
            timingQuads = 0;
            break;
         default:
            int totalMotesCount = 0;
            int totalPathCount = 0;
            ObjectIterator iterator = followers.values().iterator();

            while (iterator.hasNext()) {
               TrailFollower trailFollower = (TrailFollower)iterator.next();
               totalMotesCount += trailFollower.motes.count();
               totalPathCount += trailFollower.path.count();
            }

            KothBase.LOGGER
               .info(
                  "Trail: {} followed, {} points, {} motes, clock {} s, frozen {}",
                  new Object[]{followers.size(), totalPathCount, totalMotesCount, String.format(Locale.ROOT, "%.2f", clock), frozen}
               );
      }
   }
}
