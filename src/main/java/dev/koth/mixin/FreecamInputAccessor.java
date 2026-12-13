package dev.koth.mixin;

import net.minecraft.client.input.Input;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Freecam sets the body's movement vector when it hands the body its own keys back. */
@Mixin(Input.class)
public interface FreecamInputAccessor {
    @Accessor("movementVector") void koth$setMovementVector(Vec2f vector);
}
