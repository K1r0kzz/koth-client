package dev.koth.visuals.render.ambience;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.RenderPipelines;
import dev.koth.visuals.render.VertexFormats;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.FramePass;
import net.minecraft.client.util.Handle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import dev.koth.visuals.module.impl.render.AmbienceModule;
public final class AmbienceRenderer {
   private static final float FADE_SECONDS = 1.6F;
   private static final float DENSITY = 15.0F;
   private static final float SOFTNESS = 0.3F;
   private static final float MIN_RADIUS_PX = 0.9F;
   private static final int UBO_SIZE = 48;
   private static final int VERTEX = VertexFormats.AMBIENCE_VERTEX_SIZE;
   private static final int QUAD = VERTEX * 4;
   private static final ParticleField FIELD = new ParticleField();
   private static final ParticleField.Environment ENV = new ParticleField.Environment();
   private static long lastNanos;
   private static float time;
   private static float fadeLinear;
   private static float fade;
   private static float air = 1.0F;
   private static ClientWorld lastLevel;
   private static double lastCamX;
   private static double lastCamY;
   private static double lastCamZ;
   private static float stillFor;
   private static boolean settled;
   private static float size;
   private static float glow;
   private static float speed;
   private static float twinkle;
   private static float range;
   private static float daylight;
   private static float depthOfField;
   private static final float[] palette = new float[9];
   private static final float[] paletteTarget = new float[9];
   private static long[] order = new long[256];
   private static ByteBuffer vertices;
   private static int quads;
   private static GpuBuffer vertexBuffer;
   private static GpuBuffer uniforms;
   private static ByteBuffer staging;
   private static String lastError;
   private static boolean timing;
   private static GpuQuery pendingQuery;
   private static double timingGpu;
   private static double timingCpu;
   private static int timingFrames;

   private AmbienceRenderer() {
   }

   public static void addPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet framebufferSet, GpuBufferSlice shaderFog) {
      if (!false) {
         long nowNanos = System.nanoTime();
         boolean hasLastFrame = lastNanos != 0L && nowNanos - lastNanos < 500000000L;
         float deltaSeconds = hasLastFrame ? Math.min((float)(nowNanos - lastNanos) / 1.0E9F, 0.1F) : 0.0F;
         lastNanos = nowNanos;
         time += deltaSeconds;
         MinecraftClient client = MinecraftClient.getInstance();
         ClientWorld world = client.world;
         if (world != lastLevel) {
            FIELD.clear();
            lastLevel = world;
            settled = false;
         }

         AmbienceModule ambienceModule = ModuleManager.AMBIENCE;
         float targetWeight = ambienceModule.enabled() ? 1.0F : 0.0F;
         fadeLinear = hasLastFrame ? approach(fadeLinear, targetWeight, deltaSeconds / 1.6F) : targetWeight;
         fade = fadeLinear * fadeLinear * (3.0F - 2.0F * fadeLinear);
         if (world != null && !(fade <= 0.0F)) {
            Camera camera = client.gameRenderer.getCamera();
            float tickProgress = client.getRenderTickCounter().getTickProgress(false);
            air = approach(air, camera.getSubmersionType() == CameraSubmersionType.NONE ? 1.0F : 0.0F, settled ? deltaSeconds / 0.4F : 1.0F);
            ParticleStyle byName = ParticleStyle.byName(ambienceModule.style.get());
            ease(ambienceModule, deltaSeconds);
            prepare(world, camera, ambienceModule, tickProgress, deltaSeconds);
            FIELD.populate(byName, target(byName, ambienceModule.amount.floatValue()));
            FIELD.update(ENV, deltaSeconds);
            settled = true;
            quads = air > 0.0F ? build(camera) : 0;
            if (timing) {
               timingCpu = timingCpu + (System.nanoTime() - nowNanos) / 1000000.0;
            }

            if (quads != 0 && ready()) {
               FramePass pass = frameGraphBuilder.createPass("kothgfx_ambience");
               Handle colorHandle;
               if (framebufferSet.particlesFramebuffer != null) {
                  framebufferSet.particlesFramebuffer = pass.transfer(framebufferSet.particlesFramebuffer);
                  pass.dependsOn(framebufferSet.mainFramebuffer);
                  colorHandle = framebufferSet.particlesFramebuffer;
               } else {
                  framebufferSet.mainFramebuffer = pass.transfer(framebufferSet.mainFramebuffer);
                  colorHandle = framebufferSet.mainFramebuffer;
               }

               Handle depthHandle = framebufferSet.mainFramebuffer;
               int quadCount = quads;
               pass.setRenderer(() -> {
                  RenderSystem.setShaderFog(shaderFog);
                  draw((Framebuffer)colorHandle.get(), (Framebuffer)depthHandle.get(), quadCount);
               });
            }
         } else {
            FIELD.clear();
            settled = false;
         }
      }
   }

   private static void ease(AmbienceModule ambienceModule, float deltaSeconds) {
      Palette resolvedPalette = Palette.resolve(ambienceModule.palette.get(), ambienceModule.color.argb());
      set(paletteTarget, 0, resolvedPalette.first);
      set(paletteTarget, 3, resolvedPalette.second);
      set(paletteTarget, 6, resolvedPalette.accent);
      float blend = settled ? 1.0F - (float)Math.exp(-deltaSeconds * 3.5) : 1.0F;

      for (int i = 0; i < palette.length; i++) {
         palette[i] = palette[i] + (paletteTarget[i] - palette[i]) * blend;
      }

      size = size + (ambienceModule.size.floatValue() - size) * blend;
      glow = glow + (ambienceModule.glow.floatValue() - glow) * blend;
      speed = speed + (ambienceModule.speed.floatValue() - speed) * blend;
      twinkle = twinkle + (ambienceModule.twinkle.floatValue() - twinkle) * blend;
      range = range + (ambienceModule.range.floatValue() - range) * blend;
      daylight = daylight + (ambienceModule.daylight.floatValue() - daylight) * blend;
      depthOfField = depthOfField + ((ambienceModule.depthOfField.enabled() ? 1.0F : 0.0F) - depthOfField) * blend;
   }

   private static void prepare(ClientWorld world, Camera camera, AmbienceModule ambienceModule, float tickDelta, float deltaSeconds) {
      ParticleField.Environment environment = ENV;
      Vec3d cameraPos = camera.getCameraPos();
      environment.level = world;
      environment.camX = cameraPos.x;
      environment.camY = cameraPos.y;
      environment.camZ = cameraPos.z;
      environment.radius = range;
      environment.height = Math.max(4.0F, range * 0.38F);
      environment.time = time;
      environment.speed = speed;
      environment.rain = world.getRainGradient(tickDelta);
      environment.daylight = daylight;
      environment.react = ambienceModule.react.enabled();
      environment.day = 0.0F;
      if (world.getDimension().hasSkyLight()) {
         float sunAngle = camera.getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SUN_ANGLE_VISUAL, tickDelta) * (float) (Math.PI / 180.0);
         environment.day = ParticleField.smoothstep(-0.12F, 0.32F, MathHelper.cos(sunAngle));
      }

      float windPhase = time * 0.013F + 0.9F * MathHelper.sin(time * 0.031F);
      float windStrength = (0.65F + 0.35F * MathHelper.sin(time * 0.047F + 1.3F)) * (1.0F + 0.8F * environment.rain);
      environment.breezeX = MathHelper.cos(windPhase) * windStrength;
      environment.breezeZ = MathHelper.sin(windPhase) * windStrength;
      environment.players = 0;
      double playerRange = range + 4.0;

      for (PlayerEntity player : world.getPlayers()) {
         if (environment.players == 8) {
            break;
         }

         Vec3d playerPos = player.getLerpedPos(tickDelta);
         if (!player.isSpectator() && !(playerPos.squaredDistanceTo(cameraPos) > playerRange * playerRange)) {
            int playerIndex = environment.players++;
            environment.playerX[playerIndex] = playerPos.x;
            environment.playerY[playerIndex] = playerPos.y;
            environment.playerZ[playerIndex] = playerPos.z;
            environment.playerHeight[playerIndex] = player.getHeight();
            environment.playerVX[playerIndex] = (float)(player.getX() - player.lastX) * 20.0F;
            environment.playerVY[playerIndex] = (float)(player.getY() - player.lastY) * 20.0F;
            environment.playerVZ[playerIndex] = (float)(player.getZ() - player.lastZ) * 20.0F;
         }
      }

      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      boolean still = player != null
         && Math.abs(player.getX() - player.lastX) + Math.abs(player.getY() - player.lastY) + Math.abs(player.getZ() - player.lastZ) < 0.01;
      stillFor = still ? stillFor + deltaSeconds : 0.0F;
      environment.gather = ambienceModule.curious.enabled() ? ParticleField.smoothstep(2.0F, 6.0F, stillFor) : 0.0F;
      if (player != null) {
         Vec3d clientPlayerPos = player.getLerpedPos(tickDelta);
         environment.homeX = clientPlayerPos.x;
         environment.homeY = clientPlayerPos.y;
         environment.homeZ = clientPlayerPos.z;
      }

      double camMovement = Math.max(Math.abs(cameraPos.x - lastCamX), Math.max(Math.abs(cameraPos.y - lastCamY), Math.abs(cameraPos.z - lastCamZ)));
      if (settled && camMovement > Math.max(8.0, range * 0.5)) {
         FIELD.scatter();
      }

      lastCamX = cameraPos.x;
      lastCamY = cameraPos.y;
      lastCamZ = cameraPos.z;
   }

   private static int target(ParticleStyle byName, float floatValue) {
      return Math.round(ENV.radius * 15.0F * byName.density * floatValue);
   }

   private static int build(Camera camera) {
      ParticleField particleField = FIELD;
      Vector3fc horizontalPlane = camera.getHorizontalPlane();
      float dirX = horizontalPlane.x();
      float dirY = horizontalPlane.y();
      float dirZ = horizontalPlane.z();
      if (order.length < particleField.count) {
         order = new long[Math.max(particleField.count, order.length * 2)];
      }

      int visibleCount = 0;

      for (int i = 0; i < particleField.count; i++) {
         if (!(particleField.visibility[i] <= 0.003F)) {
            float dx = (float)(particleField.x[i] - ENV.camX);
            float dy = (float)(particleField.y[i] - ENV.camY);
            float dz = (float)(particleField.z[i] - ENV.camZ);
            float depth = dx * dirX + dy * dirY + dz * dirZ;
            if (!(depth < (float)Math.sqrt(dx * dx + dy * dy + dz * dz) * 0.17F - 0.6F)) {
               order[visibleCount++] = (long)Float.floatToRawIntBits(Math.max(depth, 0.0F)) << 32 | i;
            }
         }
      }

      if (visibleCount == 0) {
         return 0;
      } else {
         Arrays.sort(order, 0, visibleCount);
         ensureVertices(visibleCount);
         long vertexAddress = MemoryUtil.memAddress(vertices);
         float alphaScale = fade * air;

         for (int j = 0; j < visibleCount; j++) {
            write(vertexAddress + (long)j * QUAD, (int)order[visibleCount - 1 - j], alphaScale);
         }

         vertices.clear().limit(visibleCount * QUAD);
         return visibleCount;
      }
   }

   private static void write(long address, int index, float alpha) {
      ParticleField particleField = FIELD;
      ParticleStyle particleStyle = ParticleStyle.ALL.get(particleField.style[index]);
      float visibility = particleField.visibility[index] * alpha;
      if (particleStyle.shape == 0 || particleStyle.shape == 1) {
         visibility *= 1.0F - 0.35F * ENV.rain;
      }

      float hue = particleField.hue[index];
      int paletteBase = hue < 0.6F ? 0 : 3;
      float hueBlend = hue < 0.6F ? hue / 0.6F : (hue - 0.6F) / 0.4F;
      float red = palette[paletteBase] + (palette[paletteBase + 3] - palette[paletteBase]) * hueBlend;
      float green = palette[paletteBase + 1] + (palette[paletteBase + 4] - palette[paletteBase + 1]) * hueBlend;
      float blue = palette[paletteBase + 2] + (palette[paletteBase + 5] - palette[paletteBase + 2]) * hueBlend;
      float whiteness = particleStyle.whiteness;
      float finalRed = red + (1.0F - red) * whiteness;
      float finalGreen = green + (1.0F - green) * whiteness;
      float finalBlue = blue + (1.0F - blue) * whiteness;
      if (particleStyle.shape == 2 || particleStyle.shape == 3) {
         float light = Math.max(particleField.blockLight[index] * 0.9F, particleField.skyLight[index] * (0.25F + 0.75F * ENV.day));
         float lightBase = particleStyle.shape == 2 ? 0.85F : 0.7F;
         float lightFactor = lightBase + (1.0F - lightBase) * light;
         finalRed *= lightFactor;
         finalGreen *= lightFactor;
         finalBlue *= lightFactor;
      }

      float phase = particleField.phase[index] + time * particleField.rate[index];
      float brightness = 1.0F;
      float glowAmount = 0.0F;
      switch (particleStyle.shape) {
         case 0:
            brightness = 1.0F - twinkle * 0.55F * (0.5F + 0.5F * MathHelper.sin(phase));
            break;
         case 1:
            brightness = 1.0F - twinkle * 0.45F;
            glowAmount = twinkle * 1.4F * (float)Math.pow(0.5F + 0.5F * MathHelper.sin(phase * 1.6F), 12.0);
            break;
         case 2:
            glowAmount = 0.58F + 0.16F * particleField.seed[index];
            break;
         case 3:
            glowAmount = twinkle * 0.9F * (float)Math.pow(0.5F + 0.5F * MathHelper.sin(phase * 1.3F), 28.0);
      }

      float particleSize = particleField.size[index] * size;
      double particleY = particleField.y[index];
      if (particleStyle.shape == 3 && particleField.state[index] == 2) {
         particleSize *= (float)Math.sqrt(Math.max(0.0F, particleField.rest[index] / particleField.restTotal[index]));
      } else if (particleField.state[index] == 3) {
         particleY += 0.008 * MathHelper.sin(time * 2.2F + particleField.phase[index]);
      }

      boolean hasRotation = particleStyle.shape == 2;
      MemoryUtil.memPutFloat(address, (float)(particleField.x[index] - ENV.camX));
      MemoryUtil.memPutFloat(address + 4L, (float)(particleY - ENV.camY));
      MemoryUtil.memPutFloat(address + 8L, (float)(particleField.z[index] - ENV.camZ));
      MemoryUtil.memPutFloat(address + 12L, particleSize);
      MemoryUtil.memPutFloat(address + 16L, particleStyle.shape);
      MemoryUtil.memPutFloat(address + 20L, particleField.turn[index]);
      MemoryUtil.memPutFloat(address + 24L, particleField.seed[index]);
      MemoryUtil.memPutFloat(address + 28L, glowAmount);
      MemoryUtil.memPutFloat(address + 32L, hasRotation ? particleField.qx[index] : 0.0F);
      MemoryUtil.memPutFloat(address + 36L, hasRotation ? particleField.qy[index] : 0.0F);
      MemoryUtil.memPutFloat(address + 40L, hasRotation ? particleField.qz[index] : 0.0F);
      MemoryUtil.memPutFloat(address + 44L, hasRotation ? particleField.qw[index] : 1.0F);
      putColor(address + 48L, finalRed, finalGreen, finalBlue, visibility * particleStyle.opacity * Math.min(brightness, 1.0F));
      putColor(address + 52L, red, green, blue, visibility * particleStyle.glow * brightness);
      MemoryUtil.memCopy(address, address + VERTEX, VERTEX);
      MemoryUtil.memCopy(address, address + VERTEX * 2L, VERTEX);
      MemoryUtil.memCopy(address, address + VERTEX * 3L, VERTEX);
   }

   private static void putColor(long address, float red, float green, float blue, float alpha) {
      MemoryUtil.memPutByte(address, (byte)channel(red));
      MemoryUtil.memPutByte(address + 1L, (byte)channel(green));
      MemoryUtil.memPutByte(address + 2L, (byte)channel(blue));
      MemoryUtil.memPutByte(address + 3L, (byte)channel(alpha));
   }

   private static int channel(float unit) {
      return Math.round(Math.clamp(unit, 0.0F, 1.0F) * 255.0F);
   }

   private static void ensureVertices(int quadCount) {
      int required = quadCount * QUAD;
      if (vertices == null || vertices.capacity() < required) {
         int capacity = Math.max(required, vertices == null ? 64 * QUAD : vertices.capacity() * 2);
         vertices = vertices == null ? MemoryUtil.memAlloc(capacity) : MemoryUtil.memRealloc(vertices, capacity);
      }
   }

   private static boolean ready() {
      return RenderSystem.getDevice().precompilePipeline(RenderPipelines.AMBIENCE).isValid();
   }

   private static void draw(Framebuffer colorFramebuffer, Framebuffer depthFramebuffer, int quadCount) {
      try {
         GpuTextureView colorView = colorFramebuffer.getColorAttachmentView();
         GpuTextureView depthView = depthFramebuffer.getDepthAttachmentView();
         if (colorView == null || depthView == null) {
            return;
         }

         GpuDevice device = RenderSystem.getDevice();
         CommandEncoder commandEncoder = device.createCommandEncoder();
         ensureBuffers(device, quadCount * QUAD);
         commandEncoder.writeToBuffer(vertexBuffer.slice(0L, (long)quadCount * QUAD), vertices);
         Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
            .putVec4(0.05F, MinecraftClient.getInstance().gameRenderer.getFarPlaneDistance(), 0.3F, 0.0F)
            .putVec4(colorView.getWidth(0), colorView.getHeight(0), 0.9F, 0.0F)
            .putVec4(glow, depthOfField, twinkle, 0.0F);
         commandEncoder.writeToBuffer(uniforms.slice(), putVec.get());
         GpuBufferSlice write = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), new Vector4f(1.0F), new Vector3f(), new Matrix4f());
         ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
         GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(quadCount * 6);
         GpuQuery gpuQuery = timing ? beginTiming(commandEncoder) : null;

         try {
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH ambience", colorView, OptionalInt.empty());

            try {
               renderPass.setPipeline(RenderPipelines.AMBIENCE);
               RenderSystem.bindDefaultUniforms(renderPass);
               renderPass.setUniform("DynamicTransforms", write);
               renderPass.setUniform("KothAmbience", uniforms);
               renderPass.bindTexture("DepthSampler", depthView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
               renderPass.setVertexBuffer(0, vertexBuffer);
               renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
               renderPass.drawIndexed(0, 0, quadCount * 6, 1);
            } catch (Throwable renderError) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable closeError) {
                     renderError.addSuppressed(closeError);
                  }
               }

               throw renderError;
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
      } catch (Throwable drawError) {
         String drawErrorText = drawError.toString();
         if (!drawErrorText.equals(lastError)) {
            lastError = drawErrorText;
            KothBase.LOGGER.error("KOTH ambience failed to draw", drawError);
         }
      }
   }

   private static void ensureBuffers(GpuDevice device, int requiredSize) {
      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH ambience uniforms", 136, 48L);
         staging = MemoryUtil.memAlloc(48);
      }

      if (vertexBuffer == null || vertexBuffer.size() < requiredSize) {
         long capacity = 65536L;

         while (capacity < requiredSize) {
            capacity <<= 1;
         }

         if (vertexBuffer != null) {
            vertexBuffer.close();
         }

         vertexBuffer = device.createBuffer(() -> "KOTH ambience vertices", 40, capacity);
      }
   }

   public static void setTiming(boolean enabled) {
      timing = enabled;
      timingGpu = 0.0;
      timingCpu = 0.0;
      timingFrames = 0;
   }

   private static GpuQuery beginTiming(CommandEncoder commandEncoder) {
      if (pendingQuery != null) {
         OptionalLong optionalLong = pendingQuery.getValue();
         if (optionalLong.isEmpty()) {
            return null;
         }

         pendingQuery.close();
         pendingQuery = null;
         timingGpu = timingGpu + optionalLong.getAsLong() / 1000000.0;
         if (++timingFrames == 240) {
            KothBase.LOGGER
               .info(
                  "KOTH ambience: {} ms CPU, {} ms GPU per frame ({} particles, {} drawn, {})",
                  new Object[]{
                     String.format(Locale.ROOT, "%.3f", timingCpu / timingFrames),
                     String.format(Locale.ROOT, "%.3f", timingGpu / timingFrames),
                     FIELD.count,
                     quads,
                     ModuleManager.AMBIENCE.style.get()
                  }
               );
            timingGpu = 0.0;
            timingCpu = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }

   private static void set(float[] paletteTarget, int index, int color) {
      paletteTarget[index] = (color >> 16 & 0xFF) / 255.0F;
      paletteTarget[index + 1] = (color >> 8 & 0xFF) / 255.0F;
      paletteTarget[index + 2] = (color & 0xFF) / 255.0F;
   }

   private static float approach(float fadeLinear, float targetValue, float step) {
      return fadeLinear < targetValue ? Math.min(targetValue, fadeLinear + step) : Math.max(targetValue, fadeLinear - step);
   }
}
