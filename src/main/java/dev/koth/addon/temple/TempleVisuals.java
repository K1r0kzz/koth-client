package dev.koth.addon.temple;

import java.util.ArrayList;
import java.util.List;

/** The Temple render and cosmetic packs (only the visual packs are ported). */
public final class TempleVisuals {
    private TempleVisuals() {}
    public static List<Object> all() {
        List<Object> built = new ArrayList<>();
        TempleRenderModules.registerAll(built);
        TempleCosmeticModules.registerAll(built);
        return built;
    }
}
