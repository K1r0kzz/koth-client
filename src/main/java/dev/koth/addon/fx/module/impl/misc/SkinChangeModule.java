package dev.koth.addon.fx.module.impl.misc;

import dev.koth.addon.fx.module.ClientModule;
import dev.koth.addon.fx.module.ModuleCategory;
import net.minecraft.entity.player.SkinTextures;

/** KothVisuals's Skin Change is not ported; the 3D hand asks it for a swapped skin and always gets the real one. */
public final class SkinChangeModule extends ClientModule {
   private SkinChangeModule() { super("Skin Change", "", ModuleCategory.MISC); }
   public SkinTextures skinFor(int entityId, SkinTextures skin) { return skin; }
}
