package dev.koth.visuals.mixin;

import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil.Key;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({KeyBinding.class})
public interface KeyBindingAccessorMixin {
   @Accessor("boundKey")
   Key kothv$movementKey();
}
