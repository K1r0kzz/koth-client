package dev.koth.combatengine.client.handlers.rotation;

import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.utils.Rotation;
import net.minecraft.entity.LivingEntity;

public record RotationState(
   Rotation playerRotation, Rotation currentRotation, Rotation previousRotation, boolean active, Module owner, LivingEntity target, AimState state
) {
}
