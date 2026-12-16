package dev.koth.combatengine.client.gfx.command;

import dev.koth.combatengine.client.gfx.buffer.BufferAccess;
import dev.koth.combatengine.client.gfx.buffer.BufferSlice;
import dev.koth.combatengine.client.gfx.surface.RenderTargetLease;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Supplier;

public abstract class CommandEncoder {
   public abstract TransferPass beginTransfer();

   public abstract ComputePass beginComputePass();

   public abstract RenderPass beginExternalRenderPass(Supplier<RenderTargetLease> var1);

   public abstract RenderPass beginRenderPass(TextureView var1, OptionalInt var2, TextureView var3, OptionalDouble var4);

   public abstract void transitionBuffer(BufferSlice var1, int var2, BufferAccess var3);

   public abstract void transitionTexture(TextureView var1, int var2, TextureInfo.TextureAccess var3, TextureInfo.TextureLayout var4);
}
