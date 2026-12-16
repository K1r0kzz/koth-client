package dev.koth.combatengine.client.render.batch;

import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.RenderPass;

public interface RenderBatch {
   default void prepare(CommandEncoder encoder) {
   }

   default void reset() {
   }

   void draw(CommandEncoder var1, RenderPass var2);

   void destroy();
}
