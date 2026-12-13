package dev.koth.mixin;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import java.util.function.Predicate;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "dev.koth.combatengine.client.modules.impl.utility.TotemHand", remap = false)
abstract class TotemThreatAnchorScanMixin {
    @Unique
    private static final Predicate<BlockState> koth$isRespawnAnchor =
        state -> state.isOf(Blocks.RESPAWN_ANCHOR);

    @WrapOperation(method = "hasDangerousExplosion()Z", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/class_2338;method_10097(Lnet/minecraft/class_2338;Lnet/minecraft/class_2338;)Ljava/lang/Iterable;"))
    private Iterable<BlockPos> koth$anchorCandidates(BlockPos min, BlockPos max,
                                                       Operation<Iterable<BlockPos>> original) {
        var world = MinecraftClient.getInstance().world;
        if (world == null) return original.call(min, max);
        int firstX = min.getX(), lastX = max.getX();
        int firstY = min.getY(), lastY = max.getY();
        int firstZ = min.getZ(), lastZ = max.getZ();
        int bottomSection = world.getBottomSectionCoord();
        int minSection = Math.max(firstY >> 4, bottomSection);
        int maxSection = lastY >> 4;
        var anchors = new ArrayList<BlockPos>();

        for (int chunkX = firstX >> 4; chunkX <= (lastX >> 4); chunkX++) {
            int baseX = chunkX << 4;
            for (int chunkZ = firstZ >> 4; chunkZ <= (lastZ >> 4); chunkZ++) {
                var chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
                if (chunk == null) continue;

                int baseZ = chunkZ << 4;
                var sections = chunk.getSectionArray();
                for (int sectionY = minSection;
                     sectionY <= maxSection && sectionY - bottomSection < sections.length; sectionY++) {
                    var section = sections[sectionY - bottomSection];
                    if (!section.hasAny(koth$isRespawnAnchor)) continue;

                    int baseY = sectionY << 4;
                    int minX = Math.max(0, firstX - baseX);
                    int maxX = Math.min(15, lastX - baseX);
                    int minY = Math.max(0, firstY - baseY);
                    int maxY = Math.min(15, lastY - baseY);
                    int minZ = Math.max(0, firstZ - baseZ);
                    int maxZ = Math.min(15, lastZ - baseZ);
                    for (int z = minZ; z <= maxZ; z++) {
                        for (int y = minY; y <= maxY; y++) {
                            for (int x = minX; x <= maxX; x++) {
                                if (koth$isRespawnAnchor.test(section.getBlockState(x, y, z))) {
                                    anchors.add(new BlockPos(baseX + x, baseY + y, baseZ + z));
                                }
                            }
                        }
                    }
                }
            }
        }
        return anchors;
    }
}
