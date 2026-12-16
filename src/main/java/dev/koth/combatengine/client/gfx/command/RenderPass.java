package dev.koth.combatengine.client.gfx.command;

import dev.koth.combatengine.client.gfx.buffer.BufferAccess;
import dev.koth.combatengine.client.gfx.buffer.BufferSlice;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipeline;
import dev.koth.combatengine.client.gfx.sampler.Sampler;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gfx.util.RenderChecks;

public abstract class RenderPass {
   public abstract void setAttachments(TextureView var1, TextureView var2);

   public abstract void setPipeline(GraphicsPipeline var1);

   public abstract void setScissor(int var1, int var2, int var3, int var4);

   public void setVertexBuffer(BufferSlice slice) {
      RenderChecks.require(slice.buffer().accessAt(slice.offset()) == BufferAccess.VERTEX_READ, "vertex buffer must be in VERTEX_READ state");
      RenderChecks.require((slice.buffer().usage & 1) != 0, "buffer must be a vertex buffer");
   }

   public void setIndexBuffer(BufferSlice slice) {
      RenderChecks.require(slice.buffer().accessAt(slice.offset()) == BufferAccess.INDEX_READ, "index buffer must be in INDEX_READ state");
      RenderChecks.require((slice.buffer().usage & 32) != 0, "buffer must be an index buffer");
   }

   public abstract void setBuffer(int var1, BufferSlice var2);

   public void setTexture(int binding, TextureView view) {
   }

   public void setTextures(int binding, TextureView[] views) {
   }

   public abstract void setSampler(int var1, Sampler var2);

   public abstract void setPushConstants(long var1, int var3);

   public void draw(int vertices, int instances, int firstVertex) {
      this.drawInstanced(vertices, instances, firstVertex, 0);
   }

   public abstract void drawInstanced(int var1, int var2, int var3, int var4);

   public abstract void drawIndexed(int var1, int var2, int var3);

   public void drawIndirect(BufferSlice commands, int drawCount, int stride) {
      RenderChecks.require(commands.buffer().accessAt(commands.offset()) == BufferAccess.INDIRECT_READ, "indirect buffer must be in INDIRECT_READ state");
      RenderChecks.require((commands.buffer().usage & 8) != 0, "buffer must be an indirect buffer");
   }

   public abstract void setViewport(int var1, int var2, int var3, int var4);

   public abstract boolean isYFlipped();

   public abstract void end();
}
