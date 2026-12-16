package dev.koth.combatengine.client.init;

import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import java.util.function.Consumer;
import java.util.function.Supplier;

public record FeatureDefinition(String name, ModuleCategory moduleCategory, Supplier<? extends Module> constructor, Consumer<Module> initializeSettings) {
}
