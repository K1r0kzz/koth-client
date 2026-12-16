package dev.koth.combatengine.client.gfx.buffer;

import dev.koth.combatengine.client.gfx.resource.GpuResource;
import it.unimi.dsi.fastutil.longs.Long2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectSortedMap;
import java.util.Collection;

public abstract class Buffer extends GpuResource {
   public final int usage;
   public final long size;
   public final boolean dynamic;
   public final boolean mapped;
   private final Long2ObjectRBTreeMap<BufferRangeState>[] frameRangeStates;

   public Buffer(int usage, long size, boolean dynamic, boolean mapped, int frameCount) {
      this.usage = usage;
      this.size = size;
      this.dynamic = dynamic;
      this.mapped = mapped;
      this.frameRangeStates = new Long2ObjectRBTreeMap[frameCount];

      for (int frame = 0; frame < frameCount; frame++) {
         this.frameRangeStates[frame] = new Long2ObjectRBTreeMap();
         this.frameRangeStates[frame].put(0L, new BufferRangeState(0L, size, BufferAccess.UNDEFINED, 16));
      }
   }

   protected abstract int frameIndex();

   private Long2ObjectRBTreeMap<BufferRangeState> rangeStates() {
      return this.frameRangeStates[this.frameIndex()];
   }

   public abstract long mappedAddress();

   public abstract void flush(long var1, long var3);

   public BufferAccess accessAt(long offset) {
      Long2ObjectRBTreeMap<BufferRangeState> states = this.rangeStates();
      Long2ObjectSortedMap<BufferRangeState> preceding = states.headMap(offset + 1L);
      return preceding.isEmpty() ? BufferAccess.UNDEFINED : ((BufferRangeState)states.get(preceding.lastLongKey())).access;
   }

   public Collection<BufferRangeState> overlappingRanges(long offset, long length) {
      Long2ObjectRBTreeMap<BufferRangeState> states = this.rangeStates();
      long first = states.headMap(offset + 1L).lastLongKey();
      return states.subMap(first, offset + length).values();
   }

   public void setRangeState(long offset, long length, BufferAccess access, int stages) {
      if (length > 0L) {
         Long2ObjectRBTreeMap<BufferRangeState> states = this.rangeStates();
         long end = offset + length;
         this.splitRangeAt(offset);
         this.splitRangeAt(end);
         states.subMap(offset, end).clear();
         states.put(offset, new BufferRangeState(offset, length, access, stages));
         this.mergeAdjacentRanges(offset);
         this.mergeAdjacentRanges(end);
      }
   }

   private void splitRangeAt(long offset) {
      if (offset > 0L && offset < this.size) {
         Long2ObjectRBTreeMap<BufferRangeState> states = this.rangeStates();
         long first = states.headMap(offset + 1L).lastLongKey();
         if (first != offset) {
            BufferRangeState preceding = (BufferRangeState)states.get(first);
            long trailingLength = preceding.endOffset() - offset;
            preceding.length = offset - preceding.offset;
            states.put(offset, new BufferRangeState(offset, trailingLength, preceding.access, preceding.stages));
         }
      }
   }

   private void mergeAdjacentRanges(long offset) {
      Long2ObjectRBTreeMap<BufferRangeState> states = this.rangeStates();
      BufferRangeState current = (BufferRangeState)states.get(offset);
      Long2ObjectSortedMap<BufferRangeState> precedingRanges = states.headMap(offset);
      if (current != null && !precedingRanges.isEmpty()) {
         BufferRangeState preceding = (BufferRangeState)states.get(precedingRanges.lastLongKey());
         if (preceding.endOffset() == current.offset && preceding.access == current.access && preceding.stages == current.stages) {
            preceding.length = preceding.length + current.length;
            states.remove(current.offset);
         }
      }
   }

   public BufferSlice slice(long offset, long length) {
      return new BufferSlice(this, offset, length);
   }

   public BufferSlice wholeSlice() {
      return new BufferSlice(this, 0L, this.size);
   }
}
