package dev.koth.combatengine.client.gfx.queue;

import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.resource.GpuResource;

public abstract class CommandQueue extends GpuResource {
   public abstract int NativeCapabilities();

   public abstract CommandEncoder beginCommands();

   public abstract void submit(CommandEncoder var1);

   public abstract void waitIdle();
}
