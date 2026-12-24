package dev.koth.visuals.module.impl.cosmetics.auras;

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
import it.unimi.dsi.fastutil.ints.Int2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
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

import dev.koth.visuals.module.impl.cosmetics.AuraModule;
public final class AuraRuntime {
   private static final double OTHERS_RANGE = 48.0;
   private static final int MAX_OTHERS = 16;
   private static final int RUNNER = Integer.MIN_VALUE;
   private static final float OWN_GONE = 0.3F;
   private static final float OWN_WHOLE = 0.75F;
   static final float PULSE = 1.4F;
   private static final Int2ObjectMap<AuraTrail> followers = new Int2ObjectOpenHashMap();
   private static final AuraGeometry GEOMETRY = new AuraGeometry();
   private static final AuraGeometry.Look LOOK = new AuraGeometry.Look();
   private static final AuraRenderer.Frame FRAME = new AuraRenderer.Frame();
   @Nullable
   private static AuraRenderer.Batch batch;
   @Nullable
   private static ClientWorld lastLevel;
   @Nullable
   private static String lastError;
   private static final List<Entity> OTHERS = new ArrayList<>();
   private static double clock;
   private static double phase;
   private static long lastNanos;
   private static float presence;
   @Nullable
   private static AuraStyle shown;
   @Nullable
   private static AuraStyle leaving;
   private static float leavingPresence;
   private static float pulseAge = -1.0F;
   @Nullable
   private static AuraStyle trying;
   private static long tryingUntil;
   private static boolean drawing;
   private static boolean framed;
   private static final Matrix4f viewProj = new Matrix4f();
   private static final Matrix4f inverse = new Matrix4f();
   private static double camX;
   private static double camY;
   private static double camZ;
   private static boolean detached;
   private static float focal;
   @Nullable
   private static GpuBufferSlice fog;
   private static boolean frozen;
   private static boolean demo;
   private static double runnerX;
   private static double runnerY;
   private static double runnerZ;
   private static double runnerAngle;
   private static boolean watchAll;
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;
   private static int timingQuads;

   private AuraRuntime() {
   }

   public static void gather() {
      if (presence >= 1.0F) {
         presence = 0.0F;
      }
   }

   public static void previewGather() {
      presence = 0.0F;
      ObjectIterator iterator = followers.values().iterator();

      while (iterator.hasNext()) {
         AuraTrail trail = (AuraTrail)iterator.next();
         trail.presence = 0.0F;
      }
   }

   public static void pulse() {
      pulseAge = 0.0F;
   }

   static void tryOn(AuraStyle style) {
      trying = style;
      tryingUntil = System.nanoTime() + 400000000L;
   }

   private static AuraStyle worn(AuraModule aura) {
      if (trying != null && System.nanoTime() < tryingUntil) {
         return trying;
      } else {
         trying = null;
         return aura.auraStyle();
      }
   }

   static float pulseAt(float age) {
      if (!(age < 0.0F) && !(age >= 1.4F)) {
         return age < 0.16F ? AuraGeometry.smooth(age / 0.16F) : (float)Math.exp(-(age - 0.16F) * 3.4F) * (1.0F - AuraGeometry.smooth((age - 1.0F) / 0.4F));
      } else {
         return 0.0F;
      }
   }

   public static void beginFrame(Camera camera, Matrix4fc matrix4fc, Matrix4fc beginFrameMatrix4fc, GpuBufferSlice fogSlice) {
      framed = ModuleManager.AURA.enabled() || presence > 0.0F || leaving != null || drawing;
      if (framed) {
         viewProj.set(beginFrameMatrix4fc).mul(matrix4fc);
         viewProj.invert(inverse);
         Vec3d cameraPos = camera.getCameraPos();
         camX = cameraPos.x;
         camY = cameraPos.y;
         camZ = cameraPos.z;
         detached = camera.isThirdPerson();
         Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
         focal = beginFrameMatrix4fc.m11() * framebuffer.textureHeight * 0.5F;
         fog = fogSlice;
      }
   }

   public static void render(float tickProgress) {
      boolean wasFramed = framed;
      framed = false;
      MinecraftClient client = MinecraftClient.getInstance();
      ClientWorld world = client.world;
      if (world != lastLevel) {
         lastLevel = world;
         followers.clear();
      }

      if (wasFramed && world != null) {
         long now = System.nanoTime();
         float deltaNow = lastNanos == 0L ? 0.0F : Math.min((float)(now - lastNanos) / 1.0E9F, 0.1F);
         lastNanos = now;
         if (client.isPaused() || frozen) {
            deltaNow = 0.0F;
         }

         AuraModule aura = ModuleManager.AURA;
         clock += deltaNow;
         phase = phase + deltaNow * aura.speed.floatValue();
         if (pulseAge >= 0.0F) {
            pulseAge += deltaNow;
            if (pulseAge >= 1.4F) {
               pulseAge = -1.0F;
            }
         }

         try {
            boolean enabled = aura.enabled();
            AuraStyle style = worn(aura);
            if (shown != style) {
               if (shown != null && presence > 0.0F && (leaving == null || presence >= leavingPresence)) {
                  leaving = shown;
                  leavingPresence = presence;
               }

               shown = style;
               presence = 0.0F;
            }

            presence = enabled ? Math.min(1.0F, presence + deltaNow / 1.1F) : Math.max(0.0F, presence - deltaNow / 0.7F);
            if (leaving != null) {
               leavingPresence -= deltaNow / 0.7F;
               if (leavingPresence <= 0.0F) {
                  leaving = null;
               }
            }

            follow(client, world, tickProgress, deltaNow, enabled || presence > 0.0F);
            drawing = draw(client, aura);
            if (!drawing && !enabled && presence <= 0.0F && leaving == null) {
               followers.clear();
               AuraRenderer.closeLayer();
            }
         } catch (Throwable error) {
            String text = error.toString();
            if (!text.equals(lastError)) {
               lastError = text;
               KothBase.LOGGER.error("KOTH aura failed", error);
            }
         }
      } else {
         if (drawing) {
            drawing = false;
            AuraRenderer.closeLayer();
         }

         lastNanos = 0L;
      }
   }

   private static void follow(MinecraftClient client, ClientWorld world, float tickDelta, float deltaNow, boolean active) {
      AuraModule aura = ModuleManager.AURA;
      ObjectIterator iterator = followers.values().iterator();

      while (iterator.hasNext()) {
         AuraTrail trail = (AuraTrail)iterator.next();
         trail.seen = false;
      }

      ClientPlayerEntity player = client.player;
      if (player != null && wears(player, player)) {
         AuraTrail ownTrail = track(player.getId(), player, tickDelta, deltaNow);
         ownTrail.presence = 1.0F;
      }

      if (player != null && active && (aura.others.enabled() || watchAll)) {
         List<Entity> others = OTHERS;
         others.clear();
         if (watchAll) {
            for (Entity entity : world.getEntities()) {
               if (entity instanceof LivingEntity && entity != player && wears(player, entity)) {
                  others.add(entity);
               }
            }
         } else {
            for (AbstractClientPlayerEntity otherPlayer : world.getPlayers()) {
               if (otherPlayer != player && wears(player, otherPlayer)) {
                  others.add(otherPlayer);
               }
            }
         }

         if (others.size() > 16) {
            others.sort((first, second) -> Double.compare(first.squaredDistanceTo(player), second.squaredDistanceTo(player)));
         }

         for (int i = 0; i < Math.min(others.size(), 16); i++) {
            Entity other = others.get(i);
            track(other.getId(), other, tickDelta, deltaNow).come(true, deltaNow);
         }

         others.clear();
      }

      if (demo && player != null) {
         runner(deltaNow);
      }

      followers.values().removeIf(trail -> {
         if (trail.seen) {
            return false;
         } else {
            trail.come(false, deltaNow);
            return trail.presence <= 0.0F;
         }
      });
   }

   private static boolean wears(ClientPlayerEntity player, Entity entity) {
      if (!entity.isSpectator() && !entity.isInvisibleTo(player) && entity.isAlive()) {
         return entity instanceof LivingEntity living && living.isSleeping() ? false : entity == player || entity.squaredDistanceTo(player) < 2304.0;
      } else {
         return false;
      }
   }

   private static AuraTrail track(int id, Entity entity, float tickDelta, float deltaNow) {
      AuraTrail trail = followers.get(id);
      if (trail == null) {
         trail = new AuraTrail();
         followers.put(id, trail);
      }

      trail.seen = true;
      Vec3d pos = entity.getLerpedPos(tickDelta);
      float height = entity.getHeight() * Skins3DRenderer.drawnHeight(entity);
      float width = entity.getWidth() / 0.6F;
      trail.follow(clock, pos.x, pos.y, pos.z, height, width, deltaNow);
      return trail;
   }

   private static void runner(float deltaNow) {
      AuraTrail trail = followers.get(Integer.MIN_VALUE);
      if (trail == null) {
         trail = new AuraTrail();
         followers.put(Integer.MIN_VALUE, trail);
      }

      trail.seen = true;
      runnerAngle += deltaNow * 4.3 / 2.6;
      double bob = Math.max(0.0, Math.sin(runnerAngle * 2.2)) * 0.9;
      trail.follow(clock, runnerX + Math.cos(runnerAngle) * 2.6, runnerY + bob, runnerZ + Math.sin(runnerAngle) * 2.6, 1.8F, 1.0F, deltaNow);
      trail.come(true, deltaNow);
   }

   static int[] palette(AuraModule aura, int[] colors) {
      Palette resolve = Palette.resolve(aura.palette.get(), aura.color.argb());
      colors[0] = resolve.first;
      colors[1] = resolve.second;
      colors[2] = resolve.accent;
      return colors;
   }

   private static boolean draw(MinecraftClient client, AuraModule aura) {
      if (!followers.isEmpty() && fog != null && AuraRenderer.ready(AuraRenderer.WORLD)) {
         Framebuffer framebuffer = client.getFramebuffer();
         GpuTextureView colorView = framebuffer.getColorAttachmentView();
         GpuTextureView depthView = framebuffer.getDepthAttachmentView();
         if (colorView != null && depthView != null) {
            AuraGeometry.Look look = LOOK;
            look.size = aura.size.floatValue();
            look.speed = aura.speed.floatValue();
            look.phase = phase;
            look.pulse = pulseAt(pulseAge);
            look.bold = 1.0F;
            palette(aura, look.palette);
            if (batch == null) {
               batch = new AuraRenderer.Batch("world");
            }

            batch.reset();
            boolean drawDetached = !detached;
            AuraTrail ownTrail = client.player != null ? followers.get(client.player.getId()) : null;
            boolean drawOwn = ownTrail != null && (!drawDetached || aura.firstPerson.enabled());
            ObjectIterator iterator = followers.int2ObjectEntrySet().iterator();

            while (iterator.hasNext()) {
               Entry entry = (Entry)iterator.next();
               AuraTrail trail = (AuraTrail)entry.getValue();
               if (trail != ownTrail || drawOwn) {
                  trail.from(camX, camY, camZ);
                  look.haze = trail == ownTrail && drawDetached ? 0.0F : 1.0F;
                  if (leaving != null) {
                     look.style = leaving;
                     look.presence = leavingPresence * trail.presence;
                     GEOMETRY.draw(trail, look, batch);
                  }

                  if (shown != null) {
                     look.style = shown;
                     look.presence = presence * trail.presence;
                     GEOMETRY.draw(trail, look, batch);
                  }
               }
            }

            if (batch.quads() == 0) {
               return false;
            } else {
               AuraRenderer.Frame frame = FRAME;
               frame.viewProj.set(viewProj);
               frame.inverse.set(inverse);
               frame.time = (float)(phase % 3600.0);
               frame.glow = aura.glow.floatValue();
               frame.focal = focal;
               frame.widest = Math.max(6.0F, framebuffer.textureHeight * 0.011F);
               frame.furthest = Math.max(30.0F, framebuffer.textureHeight * 0.065F);
               frame.thinnest = 0.7F;
               boolean detached = drawDetached && drawOwn;
               frame.nearGone = detached ? 0.3F : 0.05F;
               frame.nearWhole = detached ? 0.75F : 0.25F;
               frame.side = 0.0F;
               GpuQuery query = timing ? beginTiming(RenderSystem.getDevice().createCommandEncoder(), batch.quads()) : null;
               AuraRenderer.drawWorld(batch, frame, colorView, depthView, fog, query);
               if (query != null) {
                  pendingQuery = query;
               }

               return true;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   @Nullable
   private static GpuQuery beginTiming(CommandEncoder encoder, int quads) {
      if (pendingQuery != null) {
         OptionalLong elapsedNanos = pendingQuery.getValue();
         if (elapsedNanos.isEmpty()) {
            return null;
         }

         pendingQuery.close();
         pendingQuery = null;
         timingMillis = timingMillis + elapsedNanos.getAsLong() / 1000000.0;
         timingQuads += quads;
         if (++timingFrames == 240) {
            KothBase.LOGGER
               .info(
                  "KOTH aura: {} ms GPU per frame ({} quads, {} auras)",
                  new Object[]{String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames), timingQuads / timingFrames, followers.size()}
               );
            timingMillis = 0.0;
            timingFrames = 0;
            timingQuads = 0;
         }
      }

      return encoder.timerQueryBegin();
   }

   public static void dev(String command) {
      String[] parts = command.split(";");
      boolean on = parts.length < 2 || Boolean.parseBoolean(parts[1]);
      MinecraftClient client = MinecraftClient.getInstance();
      String text = parts[0];
      switch (text) {
         case "style":
            ModuleManager.AURA.style.set(AuraStyle.of(parts[1]).displayName);
            break;
         case "gather":
            previewGather();
            break;
         case "pulse":
            pulse();
            break;
         case "freeze":
            frozen = on;
            break;
         case "phase":
            phase = Double.parseDouble(parts[1]);
            break;
         case "demo":
            demo = on;
            if (demo && parts.length >= 5) {
               runnerX = Double.parseDouble(parts[2]);
               runnerY = Double.parseDouble(parts[3]);
               runnerZ = Double.parseDouble(parts[4]);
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
         case "watchall":
            watchAll = on;
            break;
         case "timing":
            timing = on;
            timingMillis = 0.0;
            timingFrames = 0;
            timingQuads = 0;
            break;
         default:
            double maxSpan = 0.0;
            ObjectIterator iterator = followers.values().iterator();

            while (iterator.hasNext()) {
               AuraTrail trail = (AuraTrail)iterator.next();
               maxSpan = Math.max(maxSpan, trail.span());
            }

            KothBase.LOGGER
               .info(
                  "Aura: {} followed, style {} (leaving {}), presence {}, phase {} s, history {} s, frozen {}, drawing {}",
                  new Object[]{
                     followers.size(),
                     shown,
                     leaving,
                     String.format(Locale.ROOT, "%.2f", presence),
                     String.format(Locale.ROOT, "%.2f", phase),
                     String.format(Locale.ROOT, "%.2f", maxSpan),
                     frozen,
                     drawing
                  }
               );
      }
   }
}
