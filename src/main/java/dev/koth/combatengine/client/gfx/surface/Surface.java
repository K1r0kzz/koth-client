package dev.koth.combatengine.client.gfx.surface;

import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.queue.CommandQueue;
import dev.koth.combatengine.client.gfx.resource.GpuResource;
import dev.koth.combatengine.client.gfx.texture.TextureView;

public abstract class Surface extends GpuResource {
   public abstract void resize(int var1, int var2, SurfaceInfo.PresentMode var3);

   public abstract boolean needsResize();

   public abstract TextureView acquireTexture();

   public abstract void present(CommandQueue var1, CommandEncoder var2);
}
