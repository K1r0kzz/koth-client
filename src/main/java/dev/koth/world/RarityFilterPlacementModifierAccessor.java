package dev.koth.world;

import net.minecraft.world.gen.placementmodifier.RarityFilterPlacementModifier;

public class RarityFilterPlacementModifierAccessor {
    private final RarityFilterPlacementModifier modifier;
    public RarityFilterPlacementModifierAccessor(RarityFilterPlacementModifier modifier) { this.modifier = modifier; }
    public int getChance() { return ((dev.koth.mixin.FxRarityPlacementAccessor)this.modifier).kothFx$chance(); }
}
