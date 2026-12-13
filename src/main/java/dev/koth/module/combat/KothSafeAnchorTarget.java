package dev.koth.module.combat;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import dev.koth.client.KothClient;

/** Explicit target selection for Legit cover when foreign anchors are allowed. */
public final class KothSafeAnchorTarget {
    private KothSafeAnchorTarget() {}

    public static BlockPos lookedAnchor(boolean requested, boolean onlyOwn) {
        if (!requested || onlyOwn) return null;
        var client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null
            || client.currentScreen != null || !client.isWindowFocused() || client.player.isUsingItem()) return null;
        if (client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            var pos = hit.getBlockPos();
            if (client.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR)) return pos.toImmutable();
        }
        return null;
    }
}
