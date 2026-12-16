package dev.koth.combatengine.client.gfx.opengl;

import dev.koth.combatengine.client.gfx.buffer.Buffer;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.system.MemoryUtil;

public class OpenGlBuffer extends Buffer {
   public final int bufferId;
   public final int target;
   private final long mappedAddress;
   private final boolean explicitFlush;
   private long dirtyStart = Long.MAX_VALUE;
   private long dirtyEnd;

   public OpenGlBuffer(int usage, long size, boolean dynamic, boolean mapped, boolean explicitFlush) {
      super(usage, size, dynamic, mapped, 1);
      this.mappedAddress = mapped ? MemoryUtil.nmemAlloc(size) : 0L;
      this.explicitFlush = explicitFlush;
      if ((usage & 4) == 0) {
         this.target = glTarget(usage);
         this.bufferId = GL15C.glGenBuffers();
         GL15C.glBindBuffer(this.target, this.bufferId);
         GL15C.glBufferData(this.target, size, dynamic ? '裨' : '裤');
         GL15C.glBindBuffer(this.target, 0);
      } else {
         this.bufferId = 0;
         this.target = 0;
      }
   }

   private static int glTarget(int usage) {
      if ((usage & 1) != 0) {
         return 34962;
      } else if ((usage & 32) != 0) {
         return 34963;
      } else if ((usage & 2) != 0) {
         return 35345;
      } else if ((usage & 8) != 0) {
         return 36671;
      } else if ((usage & 16) != 0) {
         return 37074;
      } else {
         throw new IllegalStateException("Unsupported buffer usage for GL target: " + usage);
      }
   }

   @Override
   public long mappedAddress() {
      return this.mappedAddress;
   }

   @Override
   public void flush(long offset, long length) {
      if (length > 0L) {
         this.dirtyStart = Math.min(this.dirtyStart, offset);
         this.dirtyEnd = Math.max(this.dirtyEnd, offset + length);
      }
   }

   void uploadStagedData(int boundTarget, long offset, long length) {
      if (this.mapped) {
         if (!this.explicitFlush) {
            GL15C.nglBufferSubData(boundTarget, offset, length, this.mappedAddress + offset);
         } else if (this.dirtyStart < this.dirtyEnd) {
            GL15C.nglBufferSubData(boundTarget, this.dirtyStart, this.dirtyEnd - this.dirtyStart, this.mappedAddress + this.dirtyStart);
            this.dirtyStart = Long.MAX_VALUE;
            this.dirtyEnd = 0L;
         }
      }
   }

   @Override
   protected int frameIndex() {
      return 0;
   }

   @Override
   public void destroy() {
      GL15C.glDeleteBuffers(this.bufferId);
      if (this.mappedAddress != 0L) {
         MemoryUtil.nmemFree(this.mappedAddress);
      }
   }
}
