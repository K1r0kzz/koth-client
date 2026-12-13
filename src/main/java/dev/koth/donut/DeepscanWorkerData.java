package dev.koth.donut;

import java.util.List;
import java.util.Map;
import net.minecraft.world.chunk.WorldChunk;

public record DeepscanWorkerData(WorldChunk worldChunk, Map map, Map map2, List list, int count) {}
