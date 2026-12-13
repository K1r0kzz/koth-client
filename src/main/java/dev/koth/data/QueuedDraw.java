package dev.koth.data;

import dev.koth.render.DrawCommand;

public record QueuedDraw(DrawCommand drawable, float depth) {
}
