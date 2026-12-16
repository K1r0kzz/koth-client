package dev.koth.combatengine.client.render.batch;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.chunk.SectionData;
import dev.koth.combatengine.client.chunk.SectionUpdateListener;
import dev.koth.combatengine.client.gfx.VoxelAllocationSizes;
import dev.koth.combatengine.client.gfx.VoxelBuffer;
import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.buffer.BufferAccess;
import dev.koth.combatengine.client.gfx.buffer.BufferInfo;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.RenderPass;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipeline;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipelineInfo;
import dev.koth.combatengine.client.gfx.vertex.VertexFormat;
import dev.koth.combatengine.client.render.NativeMemoryWrites;
import dev.koth.combatengine.client.render.world.SectionMeshUpdate;
import dev.koth.combatengine.client.render.world.WorldRenderContext;
import java.util.ArrayDeque;
import java.util.Arrays;
import net.minecraft.util.math.Vec3d;
import org.joml.FrustumIntersection;
import org.lwjgl.system.MemoryUtil;

public final class VoxelBatch implements RenderBatch, SectionUpdateListener {
   private static final int FACE_BYTES = 8;
   private static final int PALETTE_ENTRIES = 4096;
   private static final long PALETTE_BYTES = 16384L;
   private static final long PUSH_CONSTANT_BYTES = 16L;
   private final RenderDevice device;
   private final Buffer cameraUniforms;
   private final GraphicsPipeline pipeline;
   private final Buffer paletteUniforms;
   private final long pushConstants = MemoryUtil.nmemAllocChecked(16L);
   private final ArrayDeque<SectionMeshUpdate> pendingUpdates = new ArrayDeque<>();
   private final int[] palette = new int[4096];
   private boolean paletteDirty;
   private final VoxelBuffer meshStorage;
   private int sectionCount;
   private long[] meshOffsets = new long[256];
   private int[] allocationClasses = new int[256];
   private int[] directionFaceCounts = new int[1536];
   private int[] sectionPositions = new int[768];
   private final FrustumIntersection frustum = new FrustumIntersection();

   public VoxelBatch(RenderDevice device, Buffer cameraUniforms) {
      this.device = device;
      this.cameraUniforms = cameraUniforms;
      GraphicsPipelineInfo info = new GraphicsPipelineInfo(device, "shaders/wgsl/3d/voxel.wgsl").vertexAttribute(0, VertexFormat.Int2);
      info.pushConstantBytes = 16;
      info.cullEnabled = true;
      info.blendEnabled = false;
      this.pipeline = device.createGraphicsPipeline(info);
      this.paletteUniforms = device.createBuffer(BufferInfo.builder().usage(2).size(16384L).mapped(true).explicitFlush(true).build());
      this.meshStorage = new VoxelBuffer(device);
   }

   @Override
   public void onSectionAdded(int index, SectionData section) {
      this.onSectionUpdated(index, section);
   }

   @Override
   public void onSectionUpdated(int index, SectionData section) {
      synchronized (this.pendingUpdates) {
         this.pendingUpdates
            .add(
               new SectionMeshUpdate(
                  0, index, section.faces().toIntArray(), (int[])section.faceCounts().clone(), section.sectionX, section.sectionY, section.sectionZ
               )
            );
      }
   }

   @Override
   public void onSectionRemoved(int lastIndex) {
      synchronized (this.pendingUpdates) {
         this.pendingUpdates.add(new SectionMeshUpdate(1, lastIndex, null, null, 0, 0, 0));
      }
   }

   @Override
   public void onCleared() {
      synchronized (this.pendingUpdates) {
         this.pendingUpdates.add(new SectionMeshUpdate(2, 0, null, null, 0, 0, 0));
      }
   }

   @Override
   public void onPaletteUpdated(int[] colors) {
      synchronized (this.pendingUpdates) {
         System.arraycopy(colors, 0, this.palette, 0, 4096);
         this.paletteDirty = true;
      }
   }

   @Override
   public void reset() {
      synchronized (this.pendingUpdates) {
         while (!this.pendingUpdates.isEmpty()) {
            this.applyUpdate(this.pendingUpdates.poll());
         }

         if (this.paletteDirty) {
            long address = this.paletteUniforms.mappedAddress();

            for (int index = 0; index < 4096; index++) {
               MemoryUtil.memPutInt(address + index * 4L, this.palette[index]);
            }

            this.paletteUniforms.flush(0L, 16384L);
            this.paletteDirty = false;
         }
      }
   }

   private void applyUpdate(SectionMeshUpdate update) {
      switch (update.operation()) {
         case 0:
            this.ensureCapacity(update.sectionIndex() + 1);
            if (update.sectionIndex() < this.sectionCount) {
               this.releaseSection(update.sectionIndex());
            }

            this.sectionCount = Math.max(this.sectionCount, update.sectionIndex() + 1);
            this.uploadSection(update);
            break;
         case 1:
            if (update.sectionIndex() < this.sectionCount) {
               this.releaseSection(update.sectionIndex());
               this.sectionCount = update.sectionIndex();
            }
            break;
         case 2:
            this.sectionCount = 0;
            this.meshStorage.reset();
      }
   }

   private void uploadSection(SectionMeshUpdate update) {
      int index = update.sectionIndex();
      int faceCount = update.packedFaces().length / 2;
      System.arraycopy(update.faceCounts(), 0, this.directionFaceCounts, index * 6, 6);
      this.sectionPositions[index * 3] = update.sectionX();
      this.sectionPositions[index * 3 + 1] = update.sectionY();
      this.sectionPositions[index * 3 + 2] = update.sectionZ();
      if (faceCount == 0) {
         this.allocationClasses[index] = 0;
         this.meshOffsets[index] = 0L;
      } else {
         int sizeClass = VoxelAllocationSizes.sizeClassFor(faceCount);
         long offset = this.meshStorage.allocate(sizeClass);
         int[] packed = update.packedFaces();
         long address = this.meshStorage.getBuffer().mappedAddress() + offset;

         for (int element = 0; element < faceCount * 2; element++) {
            MemoryUtil.memPutInt(address + element * 4L, packed[element]);
         }

         this.meshStorage.getBuffer().flush(offset, faceCount * 8L);
         this.allocationClasses[index] = sizeClass;
         this.meshOffsets[index] = offset;
      }
   }

   private void releaseSection(int index) {
      if (this.allocationClasses[index] != 0) {
         this.meshStorage.release(this.meshOffsets[index], this.allocationClasses[index]);
         this.allocationClasses[index] = 0;
      }
   }

   private void ensureCapacity(int required) {
      if (required > this.meshOffsets.length) {
         int capacity = Integer.highestOneBit(required - 1) << 1;
         this.meshOffsets = Arrays.copyOf(this.meshOffsets, capacity);
         this.allocationClasses = Arrays.copyOf(this.allocationClasses, capacity);
         this.directionFaceCounts = Arrays.copyOf(this.directionFaceCounts, capacity * 6);
         this.sectionPositions = Arrays.copyOf(this.sectionPositions, capacity * 3);
      }
   }

   @Override
   public void prepare(CommandEncoder commands) {
      commands.transitionBuffer(this.meshStorage.getBuffer().wholeSlice(), 1, BufferAccess.VERTEX_READ);
      commands.transitionBuffer(this.paletteUniforms.wholeSlice(), 1, BufferAccess.UNIFORM_READ);
   }

   @Override
   public void draw(CommandEncoder commands, RenderPass pass) {
      WorldRenderContext context = KothCombatClient.worldRenderer;
      if (this.sectionCount != 0 && context.viewProjectionMatrix != null) {
         this.frustum.set(context.viewProjectionMatrix);
         Vec3d camera = context.cameraPosition;
         pass.setPipeline(this.pipeline);
         pass.setBuffer(0, this.cameraUniforms.wholeSlice());
         pass.setBuffer(1, this.paletteUniforms.wholeSlice());
         pass.setVertexBuffer(this.meshStorage.getBuffer().wholeSlice());

         for (int section = 0; section < this.sectionCount; section++) {
            float relativeX = (float)((this.sectionPositions[section * 3] << 4) - camera.x);
            float relativeY = (float)((this.sectionPositions[section * 3 + 1] << 4) - camera.y);
            float relativeZ = (float)((this.sectionPositions[section * 3 + 2] << 4) - camera.z);
            if (this.allocationClasses[section] != 0
               && this.frustum.testAab(relativeX, relativeY, relativeZ, relativeX + 16.0F, relativeY + 16.0F, relativeZ + 16.0F)) {
               NativeMemoryWrites.putFloat4(this.pushConstants, relativeX, relativeY, relativeZ, 0.0F);
               pass.setPushConstants(this.pushConstants, 16);
               int firstInstance = (int)(this.meshOffsets[section] / 8L);
               int runStart = firstInstance;
               int runCount = 0;

               for (int direction = 0; direction < 6; direction++) {
                  int count = this.directionFaceCounts[section * 6 + direction];
                  if (count != 0) {
                     float relativeAxis = direction < 2 ? relativeY : (direction < 4 ? relativeX : relativeZ);
                     boolean visible = (direction & 1) == 0 ? relativeAxis > -16.0F : relativeAxis < 0.0F;
                     if (visible) {
                        if (runCount == 0) {
                           runStart = firstInstance;
                        }

                        runCount += count;
                     } else if (runCount != 0) {
                        pass.drawInstanced(4, runCount, 0, runStart);
                        runCount = 0;
                     }

                     firstInstance += count;
                  }
               }

               if (runCount != 0) {
                  pass.drawInstanced(4, runCount, 0, runStart);
               }
            }
         }
      }
   }

   @Override
   public void destroy() {
      this.meshStorage.destroy();
      this.device.release(this.paletteUniforms);
      MemoryUtil.nmemFree(this.pushConstants);
   }
}
