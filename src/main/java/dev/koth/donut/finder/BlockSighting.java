package dev.koth.donut.finder;

import net.minecraft.block.Block;

/** An Anti ESP Bypass find: where to draw it and which block it is. */
public record BlockSighting(int x, int y, int z, Block block) {}
