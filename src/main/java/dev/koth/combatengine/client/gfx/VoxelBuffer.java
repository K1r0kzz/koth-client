package dev.koth.combatengine.client.gfx;

import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.buffer.BufferInfo;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import org.lwjgl.system.MemoryUtil;

public class VoxelBuffer {
   private static final int BYTES_PER_ELEMENT = 8;
   private static final int SIZE_CLASS_COUNT = 24;
   private static final long INITIAL_CAPACITY_BYTES = 65536L;
   private final RenderDevice device;
   private final LongArrayList[] freeOffsetsBySizeClass = new LongArrayList[24];
   private Buffer buffer;
   private long allocatedBytes;

   public VoxelBuffer(RenderDevice device) {
      this.device = device;
      this.buffer = this.createBuffer(65536L);

      for (int sizeClass = 0; sizeClass < this.freeOffsetsBySizeClass.length; sizeClass++) {
         this.freeOffsetsBySizeClass[sizeClass] = new LongArrayList();
      }
   }

   public long allocate(int sizeClass) {
      LongArrayList freeOffsets = this.freeOffsetsBySizeClass[sizeClass];
      if (!freeOffsets.isEmpty()) {
         return freeOffsets.removeLong(freeOffsets.size() - 1);
      } else {
         long spanBytes = 8L << sizeClass;
         if (this.allocatedBytes + spanBytes > this.buffer.size) {
            this.growBuffer(this.allocatedBytes + spanBytes);
         }

         long offset = this.allocatedBytes;
         this.allocatedBytes += spanBytes;
         return offset;
      }
   }

   public void release(long offset, int sizeClass) {
      this.freeOffsetsBySizeClass[sizeClass].add(offset);
   }

   public void reset() {
      this.allocatedBytes = 0L;

      for (LongArrayList freeOffsets : this.freeOffsetsBySizeClass) {
         freeOffsets.clear();
      }
   }

   public void destroy() {
      this.device.release(this.buffer);
   }

   private void growBuffer(long requiredBytes) {
      long capacity = this.buffer.size;

      while (capacity < requiredBytes) {
         capacity <<= 1;
      }

      Buffer replacement = this.createBuffer(capacity);
      MemoryUtil.memCopy(this.buffer.mappedAddress(), replacement.mappedAddress(), this.allocatedBytes);
      replacement.flush(0L, this.allocatedBytes);
      this.device.release(this.buffer);
      this.buffer = replacement;
   }

   private Buffer createBuffer(long size) {
      return this.device.createBuffer(BufferInfo.builder().usage(1).size(size).mapped(true).explicitFlush(true).build());
   }

   public Buffer getBuffer() {
      return this.buffer;
   }
}
