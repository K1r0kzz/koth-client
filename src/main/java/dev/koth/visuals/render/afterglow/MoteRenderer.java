package dev.koth.visuals.render.afterglow;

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
import dev.koth.visuals.render.RenderPipelines;
import dev.koth.visuals.render.VertexFormats;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.FramePass;
import net.minecraft.client.util.Handle;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

final class MoteRenderer {
   private static final int MAX = 2400;
   private static final float SOFTNESS = 0.2F;
   private static final float MIN_RADIUS_PX = 0.9F;
   private static final int UBO_SIZE = 48;
   private static final int VERTEX = VertexFormats.AMBIENCE_VERTEX_SIZE;
   private static final int QUAD = VERTEX * 4;
   private final Random random = Random.create();
   int count;
   private double[] x = new double[64];
   private double[] y = new double[64];
   private double[] z = new double[64];
   private float[] vx = new float[64];
   private float[] vy = new float[64];
   private float[] vz = new float[64];
   private float[] age = new float[64];
   private float[] life = new float[64];
   private float[] size = new float[64];
   private float[] hue = new float[64];
   private float[] seed = new float[64];
   private float[] phase = new float[64];
   private float[] rate = new float[64];
   private float[] turn = new float[64];
   private float[] spin = new float[64];
   private float[] qx = new float[64];
   private float[] qy = new float[64];
   private float[] qz = new float[64];
   private float[] qw = new float[64];
   private float[] wx = new float[64];
   private float[] wy = new float[64];
   private float[] wz = new float[64];
   private MoteStyle[] style = new MoteStyle[64];
   private long[] order = new long[256];
   private ByteBuffer vertices;
   private int quads;
   private GpuBuffer vertexBuffer;
   private GpuBuffer uniforms;
   private ByteBuffer staging;
   private String lastError;
   private boolean timing;
   private GpuQuery pendingQuery;
   private double timingGpu;
   private int timingFrames;

   void clear() {
      this.count = 0;
   }

   void emit(MoteStyle style, double posX, double posY, double posZ, float dirX, float dirY, float dirZ, float strength) {
      if (this.count < 2400) {
         this.ensure(this.count + 1);
         Random rng = this.random;
         int index = this.count++;
         float outSpeed = MathHelper.lerp(rng.nextFloat(), style.outMin, style.outMax) * strength;
         float upSpeed = MathHelper.lerp(rng.nextFloat(), style.upMin, style.upMax) * strength;
         this.x[index] = posX + dirX * 0.02;
         this.y[index] = posY + dirY * 0.02;
         this.z[index] = posZ + dirZ * 0.02;
         this.vx[index] = dirX * outSpeed + (rng.nextFloat() - 0.5F) * 0.12F;
         this.vy[index] = dirY * outSpeed * 0.5F + upSpeed;
         this.vz[index] = dirZ * outSpeed + (rng.nextFloat() - 0.5F) * 0.12F;
         this.age[index] = 0.0F;
         this.life[index] = MathHelper.lerp(rng.nextFloat(), style.lifeMin, style.lifeMax);
         this.size[index] = MathHelper.lerp(rng.nextFloat() * rng.nextFloat(), style.sizeMin, style.sizeMax);
         float hueRoll = rng.nextFloat();
         this.hue[index] = hueRoll < 0.72F ? rng.nextFloat() * 0.6F : 0.6F + rng.nextFloat() * 0.4F;
         this.seed[index] = rng.nextFloat();
         this.phase[index] = rng.nextFloat() * (float) (Math.PI * 2);
         this.rate[index] = 1.5F + rng.nextFloat() * 2.5F;
         this.turn[index] = rng.nextFloat() * (float) (Math.PI * 2);
         this.spin[index] = MathHelper.lerp(rng.nextFloat(), style.spinMin, style.spinMax) * (rng.nextBoolean() ? 1.0F : -1.0F);
         this.style[index] = style;
         if (style.shape == 2) {
            float quatYaw = rng.nextFloat() * (float) (Math.PI * 2);
            float quatPitch = (float)Math.acos(2.0F * rng.nextFloat() - 1.0F);
            float quatRoll = rng.nextFloat() * (float) (Math.PI * 2);
            float quatRollSin = MathHelper.sin(quatRoll * 0.5F);
            this.qx[index] = MathHelper.sin(quatPitch) * MathHelper.cos(quatYaw) * quatRollSin;
            this.qy[index] = MathHelper.cos(quatPitch) * quatRollSin;
            this.qz[index] = MathHelper.sin(quatPitch) * MathHelper.sin(quatYaw) * quatRollSin;
            this.qw[index] = MathHelper.cos(quatRoll * 0.5F);
            float axisYaw = rng.nextFloat() * (float) (Math.PI * 2);
            float axisPitch = (float)Math.acos(2.0F * rng.nextFloat() - 1.0F);
            float axisSpin = this.spin[index];
            this.wx[index] = MathHelper.sin(axisPitch) * MathHelper.cos(axisYaw) * axisSpin;
            this.wy[index] = MathHelper.cos(axisPitch) * axisSpin;
            this.wz[index] = MathHelper.sin(axisPitch) * MathHelper.sin(axisYaw) * axisSpin;
         } else {
            this.qx[index] = this.qy[index] = this.qz[index] = 0.0F;
            this.qw[index] = 1.0F;
         }
      }
   }

   void update(float deltaTime, float time) {
      if (!(deltaTime <= 0.0F)) {
         for (int i = 0; i < this.count; i++) {
            this.age[i] = this.age[i] + deltaTime;
            if (this.age[i] >= this.life[i]) {
               this.remove(i--);
            } else {
               MoteStyle moteStyle = this.style[i];
               float damping = (float)Math.exp(-moteStyle.drag * deltaTime);
               float swayPhase = this.phase[i] + time * this.rate[i] * 0.6F;
               this.vx[i] = this.vx[i] * damping + MathHelper.cos(swayPhase) * moteStyle.sway * deltaTime;
               this.vy[i] = this.vy[i] * damping + moteStyle.rise * deltaTime;
               this.vz[i] = this.vz[i] * damping + MathHelper.sin(swayPhase * 1.3F + 0.7F) * moteStyle.sway * deltaTime;
               this.x[i] = this.x[i] + this.vx[i] * deltaTime;
               this.y[i] = this.y[i] + this.vy[i] * deltaTime;
               this.z[i] = this.z[i] + this.vz[i] * deltaTime;
               this.turn[i] = this.turn[i] + this.spin[i] * deltaTime;
               if (moteStyle.shape == 2) {
                  this.tumble(i, deltaTime);
               }
            }
         }
      }
   }

   private void tumble(int index, float deltaTime) {
      float halfSpinX = this.wx[index] * deltaTime * 0.5F;
      float halfSpinY = this.wy[index] * deltaTime * 0.5F;
      float halfSpinZ = this.wz[index] * deltaTime * 0.5F;
      float oldQx = this.qx[index];
      float oldQy = this.qy[index];
      float oldQz = this.qz[index];
      float oldQw = this.qw[index];
      float newQx = oldQx + halfSpinX * oldQw + halfSpinY * oldQz - halfSpinZ * oldQy;
      float newQy = oldQy + halfSpinY * oldQw + halfSpinZ * oldQx - halfSpinX * oldQz;
      float newQz = oldQz + halfSpinZ * oldQw + halfSpinX * oldQy - halfSpinY * oldQx;
      float newQw = oldQw - halfSpinX * oldQx - halfSpinY * oldQy - halfSpinZ * oldQz;
      float inverseLength = MathHelper.inverseSqrt(newQx * newQx + newQy * newQy + newQz * newQz + newQw * newQw);
      this.qx[index] = newQx * inverseLength;
      this.qy[index] = newQy * inverseLength;
      this.qz[index] = newQz * inverseLength;
      this.qw[index] = newQw * inverseLength;
   }

   private void remove(int index) {
      int last = --this.count;
      if (index != last) {
         this.x[index] = this.x[last];
         this.y[index] = this.y[last];
         this.z[index] = this.z[last];
         this.vx[index] = this.vx[last];
         this.vy[index] = this.vy[last];
         this.vz[index] = this.vz[last];
         this.age[index] = this.age[last];
         this.life[index] = this.life[last];
         this.size[index] = this.size[last];
         this.hue[index] = this.hue[last];
         this.seed[index] = this.seed[last];
         this.phase[index] = this.phase[last];
         this.rate[index] = this.rate[last];
         this.turn[index] = this.turn[last];
         this.spin[index] = this.spin[last];
         this.qx[index] = this.qx[last];
         this.qy[index] = this.qy[last];
         this.qz[index] = this.qz[last];
         this.qw[index] = this.qw[last];
         this.wx[index] = this.wx[last];
         this.wy[index] = this.wy[last];
         this.wz[index] = this.wz[last];
         this.style[index] = this.style[last];
      }
   }

   private void ensure(int minCapacity) {
      if (minCapacity > this.x.length) {
         int newCapacity = Math.min(2400, Math.max(minCapacity, this.x.length * 2));
         this.x = Arrays.copyOf(this.x, newCapacity);
         this.y = Arrays.copyOf(this.y, newCapacity);
         this.z = Arrays.copyOf(this.z, newCapacity);
         this.vx = Arrays.copyOf(this.vx, newCapacity);
         this.vy = Arrays.copyOf(this.vy, newCapacity);
         this.vz = Arrays.copyOf(this.vz, newCapacity);
         this.age = Arrays.copyOf(this.age, newCapacity);
         this.life = Arrays.copyOf(this.life, newCapacity);
         this.size = Arrays.copyOf(this.size, newCapacity);
         this.hue = Arrays.copyOf(this.hue, newCapacity);
         this.seed = Arrays.copyOf(this.seed, newCapacity);
         this.phase = Arrays.copyOf(this.phase, newCapacity);
         this.rate = Arrays.copyOf(this.rate, newCapacity);
         this.turn = Arrays.copyOf(this.turn, newCapacity);
         this.spin = Arrays.copyOf(this.spin, newCapacity);
         this.qx = Arrays.copyOf(this.qx, newCapacity);
         this.qy = Arrays.copyOf(this.qy, newCapacity);
         this.qz = Arrays.copyOf(this.qz, newCapacity);
         this.qw = Arrays.copyOf(this.qw, newCapacity);
         this.wx = Arrays.copyOf(this.wx, newCapacity);
         this.wy = Arrays.copyOf(this.wy, newCapacity);
         this.wz = Arrays.copyOf(this.wz, newCapacity);
         this.style = Arrays.copyOf(this.style, newCapacity);
      }
   }

   void addPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet framebufferSet, GpuBufferSlice shaderFog, float[] palette, float glow, float time) {
      Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();
      this.quads = this.count > 0 ? this.build(camera, palette, time) : 0;
      if (this.quads != 0 && RenderSystem.getDevice().precompilePipeline(RenderPipelines.AMBIENCE).isValid()) {
         FramePass pass = frameGraphBuilder.createPass("kothgfx_afterglow");
         Handle colorTarget;
         if (framebufferSet.particlesFramebuffer != null) {
            framebufferSet.particlesFramebuffer = pass.transfer(framebufferSet.particlesFramebuffer);
            pass.dependsOn(framebufferSet.mainFramebuffer);
            colorTarget = framebufferSet.particlesFramebuffer;
         } else {
            framebufferSet.mainFramebuffer = pass.transfer(framebufferSet.mainFramebuffer);
            colorTarget = framebufferSet.mainFramebuffer;
         }

         Handle depthTarget = framebufferSet.mainFramebuffer;
         int quadCount = this.quads;
         pass.setRenderer(() -> {
            RenderSystem.setShaderFog(shaderFog);
            this.draw((Framebuffer)colorTarget.get(), (Framebuffer)depthTarget.get(), quadCount, glow);
         });
      }
   }

   private int build(Camera camera, float[] palette, float time) {
      Vec3d cameraPos = camera.getCameraPos();
      Vector3fc horizontalPlane = camera.getHorizontalPlane();
      float planeX = horizontalPlane.x();
      float planeY = horizontalPlane.y();
      float planeZ = horizontalPlane.z();
      if (this.order.length < this.count) {
         this.order = new long[Math.max(this.count, this.order.length * 2)];
      }

      int visibleCount = 0;

      for (int i = 0; i < this.count; i++) {
         float dx = (float)(this.x[i] - cameraPos.x);
         float dy = (float)(this.y[i] - cameraPos.y);
         float dz = (float)(this.z[i] - cameraPos.z);
         float forward = dx * planeX + dy * planeY + dz * planeZ;
         if (!(forward < (float)Math.sqrt(dx * dx + dy * dy + dz * dz) * 0.17F - 0.6F)) {
            this.order[visibleCount++] = (long)Float.floatToRawIntBits(Math.max(forward, 0.0F)) << 32 | i;
         }
      }

      if (visibleCount == 0) {
         return 0;
      } else {
         Arrays.sort(this.order, 0, visibleCount);
         this.ensureVertices(visibleCount);
         long baseAddress = MemoryUtil.memAddress(this.vertices);

         for (int j = 0; j < visibleCount; j++) {
            this.write(baseAddress + (long)j * QUAD, (int)this.order[visibleCount - 1 - j], cameraPos, palette, time);
         }

         this.vertices.clear().limit(visibleCount * QUAD);
         return visibleCount;
      }
   }

   private void write(long address, int index, Vec3d cameraPos, float[] palette, float time) {
      MoteStyle moteStyle = this.style[index];
      float lifeRatio = this.age[index] / this.life[index];
      float fade = AfterglowManager.smoothstep(0.0F, 0.07F, this.age[index]) * (1.0F - AfterglowManager.smoothstep(0.35F, 1.0F, lifeRatio));
      float hue = this.hue[index];
      int paletteOffset = hue < 0.6F ? 0 : 3;
      float hueBlend = hue < 0.6F ? hue / 0.6F : (hue - 0.6F) / 0.4F;
      float baseRed = palette[paletteOffset] + (palette[paletteOffset + 3] - palette[paletteOffset]) * hueBlend;
      float baseGreen = palette[paletteOffset + 1] + (palette[paletteOffset + 4] - palette[paletteOffset + 1]) * hueBlend;
      float baseBlue = palette[paletteOffset + 2] + (palette[paletteOffset + 5] - palette[paletteOffset + 2]) * hueBlend;
      float whiteness = moteStyle.whiteness + (1.0F - moteStyle.whiteness) * 0.3F * (1.0F - AfterglowManager.smoothstep(0.0F, 0.3F, this.age[index]));
      float red = baseRed + (1.0F - baseRed) * whiteness;
      float green = baseGreen + (1.0F - baseGreen) * whiteness;
      float blue = baseBlue + (1.0F - baseBlue) * whiteness;
      float wavePhase = this.phase[index] + time * this.rate[index];
      float flicker = 1.0F;
      float glow = 0.0F;
      switch (moteStyle.shape) {
         case 0:
            flicker = 1.0F - 0.3F * (0.5F + 0.5F * MathHelper.sin(wavePhase));
            break;
         case 1:
            flicker = 0.75F;
            glow = 1.3F * (float)Math.pow(0.5F + 0.5F * MathHelper.sin(wavePhase * 1.6F), 10.0);
            break;
         case 2:
            glow = 0.58F + 0.16F * this.seed[index];
      }

      float size = this.size[index] * (1.0F - 0.35F * lifeRatio);
      boolean is3d = moteStyle.shape == 2;
      MemoryUtil.memPutFloat(address, (float)(this.x[index] - cameraPos.x));
      MemoryUtil.memPutFloat(address + 4L, (float)(this.y[index] - cameraPos.y));
      MemoryUtil.memPutFloat(address + 8L, (float)(this.z[index] - cameraPos.z));
      MemoryUtil.memPutFloat(address + 12L, size);
      MemoryUtil.memPutFloat(address + 16L, moteStyle.shape);
      MemoryUtil.memPutFloat(address + 20L, this.turn[index]);
      MemoryUtil.memPutFloat(address + 24L, this.seed[index]);
      MemoryUtil.memPutFloat(address + 28L, glow);
      MemoryUtil.memPutFloat(address + 32L, is3d ? this.qx[index] : 0.0F);
      MemoryUtil.memPutFloat(address + 36L, is3d ? this.qy[index] : 0.0F);
      MemoryUtil.memPutFloat(address + 40L, is3d ? this.qz[index] : 0.0F);
      MemoryUtil.memPutFloat(address + 44L, is3d ? this.qw[index] : 1.0F);
      putColor(address + 48L, red, green, blue, fade * moteStyle.opacity * Math.min(flicker, 1.0F));
      putColor(address + 52L, baseRed, baseGreen, baseBlue, fade * moteStyle.glow * flicker);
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

   private void ensureVertices(int quadCount) {
      int requiredBytes = quadCount * QUAD;
      if (this.vertices == null || this.vertices.capacity() < requiredBytes) {
         int capacity = Math.max(requiredBytes, this.vertices == null ? 64 * QUAD : this.vertices.capacity() * 2);
         this.vertices = this.vertices == null ? MemoryUtil.memAlloc(capacity) : MemoryUtil.memRealloc(this.vertices, capacity);
      }
   }

   private void draw(Framebuffer colorFramebuffer, Framebuffer depthFramebuffer, int quadCount, float glow) {
      try {
         GpuTextureView colorAttachment = colorFramebuffer.getColorAttachmentView();
         GpuTextureView depthAttachment = depthFramebuffer.getDepthAttachmentView();
         if (colorAttachment == null || depthAttachment == null) {
            return;
         }

         GpuDevice device = RenderSystem.getDevice();
         CommandEncoder commandEncoder = device.createCommandEncoder();
         this.ensureBuffers(device, quadCount * QUAD);
         commandEncoder.writeToBuffer(this.vertexBuffer.slice(0L, (long)quadCount * QUAD), this.vertices);
         Std140Builder putVec = Std140Builder.intoBuffer(this.staging.clear())
            .putVec4(0.05F, MinecraftClient.getInstance().gameRenderer.getFarPlaneDistance(), 0.2F, 0.0F)
            .putVec4(colorAttachment.getWidth(0), colorAttachment.getHeight(0), 0.9F, 0.0F)
            .putVec4(0.85F * glow, 0.4F, 0.6F, 0.0F);
         commandEncoder.writeToBuffer(this.uniforms.slice(), putVec.get());
         GpuBufferSlice write = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), new Vector4f(1.0F), new Vector3f(), new Matrix4f());
         ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
         GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(quadCount * 6);
         GpuQuery pendingQuery = this.timing ? this.beginTiming(commandEncoder) : null;

         try {
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH afterglow", colorAttachment, OptionalInt.empty());

            try {
               renderPass.setPipeline(RenderPipelines.AMBIENCE);
               RenderSystem.bindDefaultUniforms(renderPass);
               renderPass.setUniform("DynamicTransforms", write);
               renderPass.setUniform("KothAmbience", this.uniforms);
               renderPass.bindTexture("DepthSampler", depthAttachment, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
               renderPass.setVertexBuffer(0, this.vertexBuffer);
               renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
               renderPass.drawIndexed(0, 0, quadCount * 6, 1);
            } catch (Throwable error) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable suppressed) {
                     error.addSuppressed(suppressed);
                  }
               }

               throw error;
            }

            if (renderPass != null) {
               renderPass.close();
            }
         } finally {
            if (pendingQuery != null) {
               commandEncoder.timerQueryEnd(pendingQuery);
               this.pendingQuery = pendingQuery;
            }
         }
      } catch (Throwable error) {
         String lastError = error.toString();
         if (!lastError.equals(this.lastError)) {
            this.lastError = lastError;
            KothBase.LOGGER.error("KOTH afterglow failed to draw its light", error);
         }
      }
   }

   private void ensureBuffers(GpuDevice device, int requiredBytes) {
      if (this.uniforms == null) {
         this.uniforms = device.createBuffer(() -> "KOTH afterglow uniforms", 136, 48L);
         this.staging = MemoryUtil.memAlloc(48);
      }

      if (this.vertexBuffer == null || this.vertexBuffer.size() < requiredBytes) {
         long capacity = 32768L;

         while (capacity < requiredBytes) {
            capacity <<= 1;
         }

         if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
         }

         this.vertexBuffer = device.createBuffer(() -> "KOTH afterglow vertices", 40, capacity);
      }
   }

   void setTiming(boolean enabled) {
      this.timing = enabled;
      this.timingGpu = 0.0;
      this.timingFrames = 0;
   }

   private GpuQuery beginTiming(CommandEncoder commandEncoder) {
      if (this.pendingQuery != null) {
         OptionalLong optionalLong = this.pendingQuery.getValue();
         if (optionalLong.isEmpty()) {
            return null;
         }

         this.pendingQuery.close();
         this.pendingQuery = null;
         this.timingGpu = this.timingGpu + optionalLong.getAsLong() / 1000000.0;
         if (++this.timingFrames == 120) {
            KothBase.LOGGER
               .info(
                  "KOTH afterglow: {} ms GPU per frame for its light ({} motes, {} drawn)",
                  new Object[]{String.format(Locale.ROOT, "%.3f", this.timingGpu / this.timingFrames), this.count, this.quads}
               );
            this.timingGpu = 0.0;
            this.timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }
}
