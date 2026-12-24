package dev.koth.visuals.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import java.nio.ByteBuffer;
import java.util.Arrays;
import net.minecraft.client.gl.GpuSampler;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class QuadBuffer implements AutoCloseable {
   private static final int INITIAL_QUADS = 4096;
   private long address;
   private int capacity;
   private int quads;
   private GpuTextureView[] views = new GpuTextureView[64];
   private GpuSampler[] samplers = new GpuSampler[64];
   private int[] firsts = new int[64];
   private int[] counts = new int[64];
   private boolean[] captures = new boolean[64];
   private float[] strengths = new float[64];
   private int batches;
   private boolean pendingCapture;
   private float pendingStrength;
   private boolean hasCapture;

   public QuadBuffer() {
      this.capacity = 4096;
      this.address = MemoryUtil.nmemAlloc((long)this.capacity * VertexFormats.QUAD_SIZE);
      if (this.address == 0L) {
         throw new OutOfMemoryError("KOTH: could not allocate the quad buffer");
      }
   }

   public void reset() {
      this.quads = 0;
      this.batches = 0;
      this.pendingCapture = false;
      this.hasCapture = false;

      for (int i = 0; i < this.views.length; i++) {
         this.views[i] = null;
         this.samplers[i] = null;
      }
   }

   public void requestCapture(float strength) {
      this.pendingCapture = true;
      this.pendingStrength = strength;
      this.hasCapture = true;
   }

   public void ensureBackdrop(float strength) {
      if (!this.hasCapture) {
         if (this.batches == 0) {
            this.requestCapture(strength);
         } else {
            this.captures[0] = true;
            this.strengths[0] = strength;
            this.hasCapture = true;
         }
      }
   }

   public long reserve(@Nullable GpuTextureView texture, @Nullable GpuSampler sampler) {
      int batchIndex = this.batches - 1;
      boolean needsNewBatch = batchIndex < 0 || this.pendingCapture;
      if (!needsNewBatch && texture != null) {
         if (this.views[batchIndex] == null) {
            this.views[batchIndex] = texture;
            this.samplers[batchIndex] = sampler;
         } else if (this.views[batchIndex] != texture || this.samplers[batchIndex] != sampler) {
            needsNewBatch = true;
         }
      }

      if (needsNewBatch) {
         batchIndex = this.pushBatch(texture, sampler);
      }

      this.counts[batchIndex]++;
      if (this.quads == this.capacity) {
         this.grow();
      }

      return this.address + (long)(this.quads++) * VertexFormats.QUAD_SIZE;
   }

   private int pushBatch(@Nullable GpuTextureView texture, @Nullable GpuSampler sampler) {
      if (this.batches == this.views.length) {
         int newLength = this.batches * 2;
         this.views = Arrays.copyOf(this.views, newLength);
         this.samplers = Arrays.copyOf(this.samplers, newLength);
         this.firsts = Arrays.copyOf(this.firsts, newLength);
         this.counts = Arrays.copyOf(this.counts, newLength);
         this.captures = Arrays.copyOf(this.captures, newLength);
         this.strengths = Arrays.copyOf(this.strengths, newLength);
      }

      int batchIndex = this.batches++;
      this.views[batchIndex] = texture;
      this.samplers[batchIndex] = sampler;
      this.firsts[batchIndex] = this.quads;
      this.counts[batchIndex] = 0;
      this.captures[batchIndex] = this.pendingCapture;
      this.strengths[batchIndex] = this.pendingStrength;
      this.pendingCapture = false;
      return batchIndex;
   }

   private void grow() {
      int newCapacity = this.capacity * 2;
      long newAddress = MemoryUtil.nmemRealloc(this.address, (long)newCapacity * VertexFormats.QUAD_SIZE);
      if (newAddress == 0L) {
         throw new OutOfMemoryError("KOTH: could not grow the quad buffer to " + newCapacity + " quads");
      } else {
         this.address = newAddress;
         this.capacity = newCapacity;
      }
   }

   public static void shared(
      long address,
      float halfWidth,
      float halfHeight,
      float topLeftRadius,
      float topRightRadius,
      float bottomRightRadius,
      float bottomLeftRadius,
      int mode,
      float weight,
      float softness,
      int flags,
      float startClipX,
      float startClipY,
      float endClipX,
      float endClipY,
      float clipRadius,
      float pixelSize,
      float extraZ,
      float extraW,
      int color
   ) {
      MemoryUtil.memPutFloat(address + 16L + 8L, halfWidth);
      MemoryUtil.memPutFloat(address + 16L + 12L, halfHeight);
      MemoryUtil.memPutFloat(address + 32L, topLeftRadius);
      MemoryUtil.memPutFloat(address + 32L + 4L, topRightRadius);
      MemoryUtil.memPutFloat(address + 32L + 8L, bottomRightRadius);
      MemoryUtil.memPutFloat(address + 32L + 12L, bottomLeftRadius);
      MemoryUtil.memPutFloat(address + 48L, mode);
      MemoryUtil.memPutFloat(address + 48L + 4L, weight);
      MemoryUtil.memPutFloat(address + 48L + 8L, softness);
      MemoryUtil.memPutFloat(address + 48L + 12L, flags);
      MemoryUtil.memPutFloat(address + 64L, startClipX);
      MemoryUtil.memPutFloat(address + 64L + 4L, startClipY);
      MemoryUtil.memPutFloat(address + 64L + 8L, endClipX);
      MemoryUtil.memPutFloat(address + 64L + 12L, endClipY);
      MemoryUtil.memPutFloat(address + 80L, clipRadius);
      MemoryUtil.memPutFloat(address + 80L + 4L, pixelSize);
      MemoryUtil.memPutFloat(address + 80L + 8L, extraZ);
      MemoryUtil.memPutFloat(address + 80L + 12L, extraW);
      MemoryUtil.memPutInt(address + 100L, color);
      MemoryUtil.memCopy(address, address + VertexFormats.VERTEX_SIZE, VertexFormats.VERTEX_SIZE);
      MemoryUtil.memCopy(address, address + VertexFormats.VERTEX_SIZE * 2L, VertexFormats.VERTEX_SIZE);
      MemoryUtil.memCopy(address, address + VertexFormats.VERTEX_SIZE * 3L, VertexFormats.VERTEX_SIZE);
   }

   public static void corner(long address, int index, float x, float y, float offsetX, float offsetY, float du, float dv, int color) {
      long vertexAddress = address + (long)index * VertexFormats.VERTEX_SIZE;
      MemoryUtil.memPutFloat(vertexAddress + 0L, x);
      MemoryUtil.memPutFloat(vertexAddress + 0L + 4L, y);
      MemoryUtil.memPutFloat(vertexAddress + 0L + 8L, offsetX);
      MemoryUtil.memPutFloat(vertexAddress + 0L + 12L, offsetY);
      MemoryUtil.memPutFloat(vertexAddress + 16L, du);
      MemoryUtil.memPutFloat(vertexAddress + 16L + 4L, dv);
      MemoryUtil.memPutInt(vertexAddress + 96L, color);
   }

   public int quadCount() {
      return this.quads;
   }

   public int batchCount() {
      return this.batches;
   }

   @Nullable
   public GpuTextureView batchView(int index) {
      return this.views[index];
   }

   @Nullable
   public GpuSampler batchSampler(int index) {
      return this.samplers[index];
   }

   public int batchFirst(int index) {
      return this.firsts[index];
   }

   public int batchQuads(int index) {
      return this.counts[index];
   }

   public boolean batchCaptures(int index) {
      return this.captures[index];
   }

   public float batchCaptureStrength(int index) {
      return this.strengths[index];
   }

   public ByteBuffer data() {
      return MemoryUtil.memByteBuffer(this.address, this.quads * VertexFormats.QUAD_SIZE);
   }

   @Override
   public void close() {
      if (this.address != 0L) {
         MemoryUtil.nmemFree(this.address);
         this.address = 0L;
      }
   }
}
