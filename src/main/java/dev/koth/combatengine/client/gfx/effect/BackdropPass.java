package dev.koth.combatengine.client.gfx.effect;

import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.render.BackdropMode;

public interface BackdropPass extends AutoCloseable {
   default BackdropPass.BackdropTextures render(CommandEncoder commands, TextureView input, boolean sourceYUp, float radius) {
      return this.render(commands, input, sourceYUp, radius, BackdropMode.FULL);
   }

   BackdropPass.BackdropTextures render(CommandEncoder var1, TextureView var2, boolean var3, float var4, BackdropMode var5);

   @Override
   void close();

   public record BackdropTextures(TextureView halfResolution, TextureView fullResolution) {
   }
}
