package dev.koth.combatengine.client.gui.dashboard;

import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;

public record FeatureRow(ModuleCategory moduleCategory, Module Module, float y, float height, float visibility) {
}
