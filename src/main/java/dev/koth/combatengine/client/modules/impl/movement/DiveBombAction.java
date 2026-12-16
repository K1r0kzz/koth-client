package dev.koth.combatengine.client.modules.impl.movement;

import java.util.function.BooleanSupplier;

public record DiveBombAction(Runnable action, BooleanSupplier ready) {
}
