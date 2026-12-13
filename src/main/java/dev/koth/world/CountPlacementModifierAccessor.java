package dev.koth.world;

import net.minecraft.util.math.intprovider.IntProvider;
import net.minecraft.world.gen.placementmodifier.CountPlacementModifier;

public class CountPlacementModifierAccessor {
    private final CountPlacementModifier modifier;
    public CountPlacementModifierAccessor(CountPlacementModifier modifier) { this.modifier = modifier; }
    public IntProvider getCount() { return ((dev.koth.mixin.FxCountPlacementAccessor)this.modifier).kothFx$count(); }
}
