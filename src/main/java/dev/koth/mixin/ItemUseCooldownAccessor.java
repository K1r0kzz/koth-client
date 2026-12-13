package dev.koth.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The wait between clicks of a held use key. */
@Mixin(MinecraftClient.class)
public interface ItemUseCooldownAccessor {
    @Accessor("itemUseCooldown") void koth$setItemUseCooldown(int ticks);
}
