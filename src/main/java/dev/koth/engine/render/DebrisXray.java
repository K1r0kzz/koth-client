/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.koth.engine.render.VertexBuilderUtils;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.Vector2f;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;

public final class DebrisXray {
    private static final float[] xrayNetheriteTable = new float[]{0.55f, 1.0f, 0.82f, 0.82f, 0.68f, 0.68f};
    private static BlockStateModel model;
    private static final Direction[] xrayNetheriteDirections;
    private static final BlockState defaultState;
    private static final RenderPipeline register;
    private static final RenderLayer renderLayer;
    private static float[] xrayNetheriteAmounts;
    private static VertexConsumerProvider.Immediate immediate;

    public static int getLayerRender(List<BlockPos> list, int layerRenderBound) {
        if (list.isEmpty()) {
            return 0;
        }
        float[] xrayNetherite = DebrisXray.getXrayNetherite();
        if (xrayNetherite.length == 0) {
            return 0;
        }
        Matrix4f matrix = VertexBuilderUtils.getMatrix();
        VertexConsumerProvider.Immediate immediate = DebrisXray.getImmediate();
        VertexConsumer buffer = immediate.getBuffer(renderLayer);
        int layerRenderValue = Math.max(0, Math.min(255, layerRenderBound)) << 24;
        int layerRender = 0;
        for (int i = list.size() - 1; i >= 0; --i) {
            BlockPos blockPos = list.get(i);
            if (VertexBuilderUtils.canVector((double)blockPos.getX() + 0.5, (double)blockPos.getY() + 0.5, (double)blockPos.getZ() + 0.5, 1.0f)) continue;
            float amountX = VertexBuilderUtils.getAmountX(blockPos.getX());
            float layerRenderValue3 = VertexBuilderUtils.getAmount(blockPos.getY());
            float amountForDouble = VertexBuilderUtils.getAmountForDouble(blockPos.getZ());
            for (int j = 0; j < xrayNetherite.length; j += 6) {
                int round = Math.round(255.0f * xrayNetherite[j + 5]);
                buffer.vertex((Matrix4fc)matrix, amountX + xrayNetherite[j], layerRenderValue3 + xrayNetherite[j + 1], amountForDouble + xrayNetherite[j + 2]).texture(xrayNetherite[j + 3], xrayNetherite[j + 4]).color(layerRenderValue | round << 16 | round << 8 | round);
            }
            ++layerRender;
        }
        immediate.draw(renderLayer);
        return layerRender;
    }

    private static VertexConsumerProvider.Immediate getImmediate() {
        if (immediate == null) {
            immediate = VertexConsumerProvider.immediate((BufferAllocator)new BufferAllocator(262144));
        }
        return immediate;
    }

    private DebrisXray() {
    }

    private static float[] getXrayNetherite() {
        BlockStateModel model2 = MinecraftClient.getInstance().getBlockRenderManager().getModel(defaultState);
        if (model2 == null) {
            return new float[0];
        }
        if (model2 == model) {
            return xrayNetheriteAmounts;
        }
        List parts = model2.getParts(Random.create((long)42L));
        int xrayNetheriteTotal = 0;
        for (BlockModelPart blockModelPart : (Iterable<BlockModelPart>)(Object)(parts)) {
            for (Direction direction : xrayNetheriteDirections) {
                xrayNetheriteTotal += blockModelPart.getQuads(direction).size();
            }
        }
        float[] xrayNetheriteAmounts2 = new float[xrayNetheriteTotal * 4 * 6];
        int xrayNetheriteCounter = 0;
        for (BlockModelPart blockModelPart2 : (Iterable<BlockModelPart>)(Object)(parts)) {
            for (Direction xrayNetheriteDirectionsItem : xrayNetheriteDirections) {
                for (BakedQuad bakedQuad : blockModelPart2.getQuads(xrayNetheriteDirectionsItem)) {
                    float xrayNetheriteValue = bakedQuad.shade() && bakedQuad.face() != null ? xrayNetheriteTable[bakedQuad.face().ordinal()] : 1.0f;
                    for (int i = 0; i < 4; ++i) {
                        Vector3fc position = bakedQuad.getPosition(i);
                        long texcoords = bakedQuad.getTexcoords(i);
                        xrayNetheriteAmounts2[xrayNetheriteCounter++] = position.x();
                        xrayNetheriteAmounts2[xrayNetheriteCounter++] = position.y();
                        xrayNetheriteAmounts2[xrayNetheriteCounter++] = position.z();
                        xrayNetheriteAmounts2[xrayNetheriteCounter++] = Vector2f.getX((long)texcoords);
                        xrayNetheriteAmounts2[xrayNetheriteCounter++] = Vector2f.getY((long)texcoords);
                        xrayNetheriteAmounts2[xrayNetheriteCounter++] = xrayNetheriteValue;
                    }
                }
            }
        }
        model = model2;
        xrayNetheriteAmounts = xrayNetheriteAmounts2;
        return xrayNetheriteAmounts2;
    }

    static {
        xrayNetheriteDirections = new Direction[]{Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null};
        defaultState = Blocks.ANCIENT_DEBRIS.getDefaultState();
        register = RenderPipelines.register((RenderPipeline)RenderPipeline.builder((RenderPipeline.Snippet[])new RenderPipeline.Snippet[]{RenderPipelines.POSITION_TEX_COLOR_SNIPPET}).withLocation(Identifier.of((String)"kothengine", (String)"pipeline/netherite_xray")).withCull(true).withDepthWrite(false).build());
        renderLayer = RenderLayer.of((String)"koth_netherite_xray", (RenderSetup)RenderSetup.builder((RenderPipeline)register).texture("Sampler0", SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE).build());
        xrayNetheriteAmounts = new float[0];
    }
}

