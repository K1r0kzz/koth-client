package dev.koth.visuals.mixin;

import net.minecraft.client.gui.hud.InGameHud;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({InGameHud.class})
public interface InGameHudAccessorMixin {
   @Accessor("currentBar")
   Pair<?, ?> kothv$contextualInfoBar();
}
