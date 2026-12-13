package dev.koth.addon.fx.mixin;

import dev.koth.addon.fx.module.impl.render.character.CharacterHolder;
import dev.koth.addon.fx.module.impl.render.character.WornCharacter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Gives the player render state the two fields the Character module writes during extraction. */
@Environment(EnvType.CLIENT)
@Mixin(value = PlayerEntityRenderState.class)
public abstract class MixinCharacterRenderState implements CharacterHolder {
   @Unique private WornCharacter kothfx$character;
   @Unique private float kothfx$seat;

   @Override public WornCharacter kothfx$character() { return this.kothfx$character; }
   @Override public void kothfx$setCharacter(WornCharacter character) { this.kothfx$character = character; }
   @Override public float kothfx$seat() { return this.kothfx$seat; }
   @Override public void kothfx$setSeat(float seat) { this.kothfx$seat = seat; }
}
