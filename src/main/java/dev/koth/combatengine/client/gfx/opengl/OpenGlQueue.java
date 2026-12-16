package dev.koth.combatengine.client.gfx.opengl;

import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.queue.CommandQueue;
import org.lwjgl.opengl.GL11C;

public class OpenGlQueue extends CommandQueue {
   private final OpenGlDevice device;
   private final int NativeCapabilities;

   OpenGlQueue(OpenGlDevice device, int NativeCapabilities) {
      this.device = device;
      this.NativeCapabilities = NativeCapabilities;
   }

   @Override
   public int NativeCapabilities() {
      return this.NativeCapabilities;
   }

   @Override
   public CommandEncoder beginCommands() {
      return this.device.commandEncoder();
   }

   @Override
   public void submit(CommandEncoder commands) {
   }

   @Override
   public void waitIdle() {
      GL11C.glFinish();
   }

   @Override
   public void destroy() {
   }

   static int supportedCapabilities(OpenGlDevice device) {
      return 13 | (device.NativeCapabilities().computeShaders() ? 2 : 0);
   }
}
