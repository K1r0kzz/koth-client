package dev.koth.addon.fx.module.impl.render.character;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public interface CharacterHolder {
   WornCharacter kothfx$character();

   void kothfx$setCharacter(WornCharacter var1);

   float kothfx$seat();

   void kothfx$setSeat(float var1);
}
