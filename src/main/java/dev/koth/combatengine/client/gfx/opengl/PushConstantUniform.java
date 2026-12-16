package dev.koth.combatengine.client.gfx.opengl;

import dev.koth.combatengine.client.gfx.shader.PrimitiveKind;
import dev.koth.combatengine.client.gfx.shader.ScalarKind;

public record PushConstantUniform(int location, PrimitiveKind kind, ScalarKind scalarKind, int components, int columns, int offset) {
}
