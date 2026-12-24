package dev.koth.visuals.packages.client.jump;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.impl.cosmetics.JumpCirclesModule;
import dev.koth.visuals.module.ModuleManager;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class JumpCircles {
   private static final int MAX_RINGS = 32;
   private static final int UBO_SIZE = 1216;
   private static final double LIFT = 0.015;
   private static final float START = 0.14F;
   private static final float LINE = 0.034F;
   private static final float REACH = 0.26F;
   private static final float SPIN = 0.18F;
   private static final double OTHERS_RANGE = 64.0;
   private static final RenderPipeline PIPELINE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/jump_circles"))
      .withVertexShader(KothBase.id("core/jump_circles"))
      .withFragmentShader(KothBase.id("core/jump_circles"))
      .withUniform("Fog", UniformType.UNIFORM_BUFFER)
      .withUniform("KothJumpCircles", UniformType.UNIFORM_BUFFER)
      .withSampler("DepthSampler")
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final List<JumpCircles.JumpRing> rings = new ArrayList<>();
   private static final Int2ObjectMap<JumpCircles.GroundAnchor> footings = new Int2ObjectOpenHashMap();
   @Nullable
   private static ClientWorld lastLevel;
   private static boolean framed;
   private static final Matrix4f viewProj = new Matrix4f();
   private static final Matrix4f inverse = new Matrix4f();
   private static double camX;
   private static double camY;
   private static double camZ;
   @Nullable
   private static GpuBufferSlice fog;
   private static GpuBuffer uniforms;
   private static ByteBuffer staging;
   private static String lastError;
   private static float frozen = -1.0F;
   private static boolean demo;
   private static long lastDemo;
   private static boolean watchAll;
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;

   private JumpCircles() {
   }

   public static void onJump(LivingEntity living) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (living == client.player && ModuleManager.JUMP_CIRCLES.enabled() && !living.isSpectator()) {
         spawn(living.getX(), living.getY(), living.getZ());
      }
   }

   public static void preview(LivingEntity living, double offsetX, double offsetZ) {
      spawn(living.getX() + offsetX, living.getY(), living.getZ() + offsetZ);
   }

   private static void spawn(double x, double y, double z) {
      if (rings.size() >= 32) {
         rings.removeFirst();
      }

      rings.add(new JumpCircles.JumpRing(x, y, z, System.nanoTime(), ThreadLocalRandom.current().nextFloat()));
   }

   private static void watchOthers(MinecraftClient client, ClientWorld world) {
      if (ModuleManager.JUMP_CIRCLES.others.enabled() && client.player != null) {
         int count = 0;
         if (watchAll) {
            for (Entity entity : world.getEntities()) {
               if (entity instanceof LivingEntity living && entity != client.player) {
                  watch(client.player, living);
                  count++;
               }
            }
         } else {
            for (AbstractClientPlayerEntity player : world.getPlayers()) {
               if (player != client.player) {
                  watch(client.player, player);
                  count++;
               }
            }
         }

         if (footings.size() > count) {
            footings.values().removeIf(groundAnchor -> !groundAnchor.seen);
         }

         ObjectIterator iterator = footings.values().iterator();

         while (iterator.hasNext()) {
            JumpCircles.GroundAnchor groundAnchor = (JumpCircles.GroundAnchor)iterator.next();
            groundAnchor.seen = false;
         }
      } else {
         footings.clear();
      }
   }

   private static void watch(ClientPlayerEntity player, LivingEntity living) {
      JumpCircles.GroundAnchor footing = footings.get(living.getId());
      if (footing == null) {
         footings.put(living.getId(), new JumpCircles.GroundAnchor(living));
      } else {
         footing.seen = true;
         if (living.age != footing.tick) {
            footing.tick = living.age;
            boolean grounded = living.isOnGround();
            if (grounded) {
               footing.stand(living);
            } else if (footing.grounded) {
               footing.leftAt = living.age;
               footing.leaving = true;
            }

            footing.grounded = grounded;
            if (footing.leaving && !grounded) {
               double footingY = living.getY() - footing.y;
               if (footingY > 0.08) {
                  footing.leaving = false;
                  boolean shouldSpawn = living.isInvisibleTo(player)
                     || living.isSpectator()
                     || living.hasVehicle()
                     || living.isTouchingWater()
                     || living.isGliding()
                     || living.hurtTime > 0
                     || living.squaredDistanceTo(player) > 4096.0;
                  if (!shouldSpawn) {
                     spawn(footing.x, footing.y, footing.z);
                  }
               } else if (footingY < -0.08 || living.age - footing.leftAt > 4) {
                  footing.leaving = false;
               }
            }
         }
      }
   }

   public static void clear() {
      rings.clear();
      footings.clear();
   }

   public static void beginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix, GpuBufferSlice gpuBufferSlice) {
      framed = ModuleManager.JUMP_CIRCLES.enabled();
      if (framed) {
         viewProj.set(projectionMatrix).mul(viewMatrix);
         viewProj.invert(inverse);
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
      MinecraftClient client = MinecraftClient.getInstance();
      ClientWorld world = client.world;
      if (world != lastLevel) {
         lastLevel = world;
         clear();
      }

      if (renderFramed && world != null) {
         watchOthers(client, world);
         long now = System.nanoTime();
         float floatValue = ModuleManager.JUMP_CIRCLES.duration.floatValue();
         if (demo && client.player != null && now - lastDemo > (long)((floatValue + 0.4F) * 1.0E9F)) {
            lastDemo = now;
            spawn(client.player.getX(), client.player.getY(), client.player.getZ());
         }

         rings.removeIf(jumpRing -> age(jumpRing, now, floatValue) >= 1.0F);
         if (!rings.isEmpty() && RenderSystem.getDevice().precompilePipeline(PIPELINE).isValid()) {
            try {
               draw(client, now, floatValue);
            } catch (Throwable error) {
               String errorText = error.toString();
               if (!errorText.equals(lastError)) {
                  lastError = errorText;
                  KothBase.LOGGER.error("KOTH jump circles failed", error);
               }
            }
         }
      } else {
         if (!rings.isEmpty() || !footings.isEmpty()) {
            clear();
         }
      }
   }

   private static void draw(MinecraftClient client, long now, float floatValue) {
      Framebuffer framebuffer = client.getFramebuffer();
      GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();
      GpuTextureView depthAttachmentView = framebuffer.getDepthAttachmentView();
      if (colorAttachmentView != null && depthAttachmentView != null && fog != null) {
         JumpCirclesModule jumpCirclesModule = ModuleManager.JUMP_CIRCLES;
         Palette resolve = Palette.resolve(jumpCirclesModule.palette.get(), jumpCirclesModule.color.argb());
         float drawFloatValue = jumpCirclesModule.size.floatValue();
         float otherFloatValue = jumpCirclesModule.glow.floatValue();
         float length = 0.034F * (float)Math.sqrt(drawFloatValue / 1.2F);
         float nextFloatValue = 0.26F * (0.35F + 0.65F * otherFloatValue) * (float)Math.sqrt(drawFloatValue / 1.2F);
         if (uniforms == null) {
            uniforms = RenderSystem.getDevice().createBuffer(() -> "KOTH jump circles", 136, 1216L);
            staging = MemoryUtil.memAlloc(1216);
         }

         Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
            .putMat4f(viewProj)
            .putMat4f(inverse)
            .putVec4(framebuffer.textureWidth, framebuffer.textureHeight, rings.size(), nextFloatValue)
            .putVec4(channel(resolve.first, 16), channel(resolve.first, 8), channel(resolve.first, 0), otherFloatValue)
            .putVec4(channel(resolve.second, 16), channel(resolve.second, 8), channel(resolve.second, 0), 0.0F)
            .putVec4(channel(resolve.accent, 16), channel(resolve.accent, 8), channel(resolve.accent, 0), 0.0F);

         for (int j = 0; j < 32; j++) {
            if (j >= rings.size()) {
               putVec.putVec4(0.0F, 0.0F, 0.0F, 0.0F).putVec4(0.0F, 0.0F, 0.0F, 0.0F);
            } else {
               JumpCircles.JumpRing ring = rings.get(j);
               float z = age(ring, now, floatValue);
               float eased = 1.0F - (1.0F - z) * (1.0F - z) * (1.0F - z);
               float w = drawFloatValue * (0.14F + 0.86F * eased);
               float smoothstep = smoothstep(0.0F, 0.07F, z);
               float drawSmoothstep = 1.0F - smoothstep(0.38F, 1.0F, z);
               putVec.putVec4((float)(ring.x - camX), (float)(ring.y + 0.015 - camY), (float)(ring.z - camZ), w)
                  .putVec4(length * 0.5F * (1.0F - 0.5F * z), smoothstep * drawSmoothstep, z, ring.spin + 0.18F * eased);
            }
         }

         CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
         commandEncoder.writeToBuffer(uniforms.slice(), putVec.get());
         GpuQuery gpuQuery = timing ? beginTiming(commandEncoder) : null;

         try {
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH jump circles", colorAttachmentView, OptionalInt.empty());

            try {
               renderPass.setPipeline(PIPELINE);
               RenderSystem.bindDefaultUniforms(renderPass);
               renderPass.setUniform("Fog", fog);
               renderPass.setUniform("KothJumpCircles", uniforms);
               renderPass.bindTexture("DepthSampler", depthAttachmentView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
               renderPass.draw(0, rings.size() * 6);
            } catch (Throwable error) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable drawError) {
                     error.addSuppressed(drawError);
                  }
               }

               throw error;
            }

            if (renderPass != null) {
               renderPass.close();
            }
         } finally {
            if (gpuQuery != null) {
               commandEncoder.timerQueryEnd(gpuQuery);
               pendingQuery = gpuQuery;
            }
         }
      }
   }

   @Nullable
   private static GpuQuery beginTiming(CommandEncoder commandEncoder) {
      if (pendingQuery != null) {
         OptionalLong optionalLong = pendingQuery.getValue();
         if (optionalLong.isEmpty()) {
            return null;
         }

         pendingQuery.close();
         pendingQuery = null;
         timingMillis = timingMillis + optionalLong.getAsLong() / 1000000.0;
         if (++timingFrames == 240) {
            KothBase.LOGGER
               .info("KOTH jump circles: {} ms GPU per frame ({} rings)", String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames), rings.size());
            timingMillis = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }

   private static float age(JumpCircles.JumpRing jumpRing, long now, float floatValue) {
      return frozen >= 0.0F ? frozen : (float)(now - jumpRing.born) / 1.0E9F / floatValue;
   }

   private static float smoothstep(float lowerEdge, float upperEdge, float z) {
      float ratio = Math.clamp((z - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return ratio * ratio * (3.0F - 2.0F * ratio);
   }

   private static float channel(int color, int shift) {
      return (color >>> shift & 0xFF) / 255.0F;
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      MinecraftClient client = MinecraftClient.getInstance();
      String verb = split[0];
      switch (verb) {
         case "spawn":
            if (client.player != null) {
               spawn(client.player.getX(), client.player.getY(), client.player.getZ());
            }
            break;
         case "freeze":
            frozen = split.length > 1 ? Math.clamp(Float.parseFloat(split[1]), 0.0F, 0.999F) : 0.3F;
            break;
         case "unfreeze":
            frozen = -1.0F;
            break;
         case "clear":
            clear();
            break;
         case "demo":
            demo = split.length < 2 || Boolean.parseBoolean(split[1]);
            break;
         case "watchall":
            watchAll = split.length < 2 || Boolean.parseBoolean(split[1]);
            break;
         case "timing":
            timing = split.length < 2 || Boolean.parseBoolean(split[1]);
            timingMillis = 0.0;
            timingFrames = 0;
            break;
         default:
            KothBase.LOGGER.info("Jump circles: {} rings, {} players watched, frozen at {}", new Object[]{rings.size(), footings.size(), frozen});
      }
   }

   private record JumpRing(double x, double y, double z, long born, float spin) {
   }

   private static final class GroundAnchor {
      double x;
      double y;
      double z;
      boolean grounded;
      boolean leaving;
      int leftAt;
      int tick;
      boolean seen = true;

      GroundAnchor(LivingEntity living) {
         this.stand(living);
         this.grounded = living.isOnGround();
         this.tick = living.age;
      }

      void stand(LivingEntity living) {
         this.x = living.getX();
         this.y = living.getY();
         this.z = living.getZ();
         this.leaving = false;
      }
   }
}
