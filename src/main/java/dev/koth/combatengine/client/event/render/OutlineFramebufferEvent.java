package dev.koth.combatengine.client.event.render;

import dev.koth.combatengine.client.event.Event;
import dev.koth.combatengine.client.event.EventPhase;
import net.minecraft.client.gl.Framebuffer;

public class OutlineFramebufferEvent extends Event {
   private final Framebuffer framebuffer;
   private final boolean canDrawEntityOutlines;

   private OutlineFramebufferEvent(EventPhase phase, Framebuffer framebuffer, boolean canDrawEntityOutlines) {
      super(phase);
      this.framebuffer = framebuffer;
      this.canDrawEntityOutlines = canDrawEntityOutlines;
   }

   public Framebuffer getFramebuffer() {
      return this.framebuffer;
   }

   public boolean canDrawEntityOutlines() {
      return this.canDrawEntityOutlines;
   }

   public static class Prepare extends OutlineFramebufferEvent {
      public Prepare(Framebuffer framebuffer, boolean canDrawEntityOutlines) {
         super(EventPhase.POST, framebuffer, canDrawEntityOutlines);
      }
   }

   public static class Render extends OutlineFramebufferEvent {
      public Render() {
         super(EventPhase.PRE, null, false);
      }
   }
}
