package dev.koth.engine.mixins;

import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil.Key;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({KeyBinding.class})
public interface AccessorKeyBinding {
   @Accessor("boundKey")
   Key getBoundKey();

   @Accessor("pressed")
   void setPressedRaw(boolean var1);

   @Accessor("pressed")
   boolean getPressedRaw();

   @Accessor("timesPressed")
   int kothGetTimesPressed();

   @Accessor("timesPressed")
   void kothSetTimesPressed(int var1);
}
