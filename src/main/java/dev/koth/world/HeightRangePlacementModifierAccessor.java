package dev.koth.world;

import net.minecraft.world.gen.heightprovider.HeightProvider;
import net.minecraft.world.gen.placementmodifier.HeightRangePlacementModifier;

public class HeightRangePlacementModifierAccessor {
    private final HeightRangePlacementModifier modifier;
    public HeightRangePlacementModifierAccessor(HeightRangePlacementModifier modifier) { this.modifier = modifier; }
    public HeightProvider getHeight() { return ((dev.koth.mixin.FxHeightRangePlacementAccessor)this.modifier).kothFx$height(); }
}
