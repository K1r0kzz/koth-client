package dev.koth.engine.mixins;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({HandledScreen.class})
public interface AccessorHandledScreen {
   @Accessor("x")
   int kothX();

   @Accessor("y")
   int kothY();

   @Accessor("backgroundWidth")
   int kothBackgroundWidth();
}
