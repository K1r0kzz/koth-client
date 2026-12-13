package dev.koth.donut.finder;

import java.util.List;

/**
 * A Player Bypass search area: the chunks that ticked in it (newest last), the area the base must be in (where the
 * 12-chunk squares around every hit overlap), when it last got a hit, and the box around the hits themselves.
 */
public record ZoneState(List<Long> sightings, ChunkBounds zone, long lastFed, ChunkBounds flags) {}
