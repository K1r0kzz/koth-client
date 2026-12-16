package dev.koth.combatengine.client.gfx.command;

import dev.koth.combatengine.client.gfx.buffer.BufferSlice;
import dev.koth.combatengine.client.gfx.texture.TextureView;

public abstract class TransferPass {
   public abstract void uploadTexture(TextureView var1, BufferSlice var2);

   public abstract void end();
}
