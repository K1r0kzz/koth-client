package dev.koth.visuals.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import dev.koth.visuals.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({FireworkRocketEntity.class})
public interface FireworkRocketEntityAccessorMixin {
   @Accessor("shooter")
   @Nullable
   LivingEntity kothv$attachedTo();
}
