package dev.koth.module.visual.halo;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.awt.Color;
import java.io.IOException;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.util.Identifier;

public final class KothHalo {
    public static final String NAME = "Halo";
    private static final String MODULE = KothWings.MODULE;
    private static final Identifier GLOW = Identifier.of("kothclient", "textures/halo/glow.png");

    private KothHalo() {}

    public static void register() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerEntityRenderer<?> avatar) helper.register(new Feature(avatar));
        });
    }

    private static final class Feature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
        private final HaloMeshBuilder builder = new HaloMeshBuilder();
        private final HaloVertexBuffer world = new HaloVertexBuffer();
        private final HaloVertexBuffer preview = new HaloVertexBuffer();
        private final HaloMeshBuilder.HaloCoordinateFrame frame = new HaloMeshBuilder.HaloCoordinateFrame();
        private final HaloMeshBuilder.HaloSurfaceParameters material = new HaloMeshBuilder.HaloSurfaceParameters();
        private Identifier analysedSkin;
        private int skinTint;
        private long nextSkinAttempt;

        public Feature(PlayerEntityRenderer<?> avatar) {
            super(avatar);
        }

        @Override
        public void render(MatrixStack stack, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float yaw, float pitch) {
            var request = KothWings.preview(state);
            var client = MinecraftClient.getInstance();
            var player = client.player;
            if (player == null || (request != null ? !NAME.equals(request.module())
                : state.id != player.getId() || (!KothRuntimeModules.nativeEnabled(MODULE)
                    || !KothRuntimeModules.flag(MODULE, "Halo visible", true)))) return;
            var design = HaloDesign.byLabel(KothRuntimeModules.choice(MODULE, "Halo design", "Seraph"));
            var head = getContextModel().head;
            boolean animate = request == null || request.motion();
            float time = animate ? (System.nanoTime() % 240_000_000_000L) / 1_000_000_000f : 0;
            boolean floating = KothRuntimeModules.flag(MODULE, "Halo float", true);
            float tilt = head.pitch * setting("Halo follow your head", .4, 0, 1);
            if (request != null) tilt += .55f;
            float roll = (float)Math.toRadians(design.tiltDegrees);
            if (floating) roll += (float)Math.sin(time * 1.4f) * .06f;
            float cx = (float)Math.cos(tilt), sx = (float)Math.sin(tilt);
            float cz = (float)Math.cos(roll), sz = (float)Math.sin(roll);
            frame.basis(cz, sz, 0, sz * cx, -cz * cx, -sx, -sz * sx, cz * sx, cx);
            frame.originX = head.originX;
            frame.originY = head.originY - 8 - 3.4f * setting("Halo height", 1, .6, 1.8)
                + (floating ? (float)Math.sin(time * 1.7f) * .42f : 0);
            frame.originZ = head.originZ;
            material.scale = setting("Halo size", 1, .7, 1.4);
            material.colorIntensity = setting("Halo glow", .7, 0, 1);
            material.animationTimeSeconds = time;
            material.color = tint(client, state);

            var geometry = request == null ? world : preview;
            builder.build(geometry, design, frame, material);
            stack.push();
            try {
                getContextModel().getRootPart().applyTransform(stack);
                queue.submitCustom(stack, RenderLayers.itemEntityTranslucentCull(GLOW),
                    (entry, vertices) -> emit(geometry, entry, vertices, false, 1));
                float glow = material.colorIntensity;
                if (glow > 0) {
                    queue.submitCustom(stack, RenderLayers.eyes(GLOW),
                        (entry, vertices) -> emit(geometry, entry, vertices, true, glow));
                }
            } finally {
                stack.pop();
            }
        }

        private int tint(MinecraftClient client, PlayerEntityRenderState state) {
            int accent = KothRuntimeModules.accent();
            if (!KothRuntimeModules.flag(MODULE, "Halo match your skin", false)) {
                String custom = KothRuntimeModules.choice(MODULE, "Halo colour", "");
                return custom.matches("#[0-9a-fA-F]{6}") ? 0xff000000 | Integer.parseInt(custom.substring(1), 16) : accent;
            }
            if (state.skinTextures == null) return accent;
            var id = state.skinTextures.body().texturePath();
            long time = System.nanoTime();
            if (!id.equals(analysedSkin) || (skinTint == 0 && time >= nextSkinAttempt)) {
                analysedSkin = id;
                nextSkinAttempt = time + 2_000_000_000L;
                skinTint = 0;
                if (client.getTextureManager().getTexture(id) instanceof NativeImageBackedTexture texture && texture.getImage() != null) {
                    skinTint = sampleSkin(texture.getImage());
                } else {
                    var resource = client.getResourceManager().getResource(id);
                    if (resource.isPresent()) {
                        try (var stream = resource.get().getInputStream(); var image = NativeImage.read(stream)) {
                            skinTint = sampleSkin(image);
                        } catch (IOException ignored) {
                            // A missing skin resource uses the theme accent.
                        }
                    }
                }
            }
            return skinTint == 0 ? accent : skinTint;
        }
    }

    private static float setting(String key, double fallback, double min, double max) {
        return (float)KothRuntimeModules.number(MODULE, key, fallback, min, max);
    }

    private static int sampleSkin(NativeImage image) {
        float[] hsb = new float[3];
        int best = 0;
        float bestScore = 0;
        for (int y = 1; y < 16; y += 2) {
            for (int x = 1; x < 64; x += 2) {
                int argb = image.getColorArgb(x * image.getWidth() / 64, y * image.getHeight() / 64);
                if ((argb >>> 24) < 192) continue;
                Color.RGBtoHSB((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, hsb);
                float score = hsb[1] * hsb[2] * (x >= 32 ? 1.25f : 1);
                if (score > bestScore) {
                    bestScore = score;
                    best = Color.HSBtoRGB(hsb[0], Math.min(hsb[1], .62f), Math.max(hsb[2], .68f));
                }
            }
        }
        return best;
    }

    private static void emit(HaloVertexBuffer mesh, Entry pose, VertexConsumer vertices, boolean glow, float intensity) {
        for (int piece = 0; piece < mesh.pieceCount; piece++) {
            int start = mesh.pieceStarts[piece], count = mesh.pieceVertexCounts[piece];
            if (mesh.pieceRenderModes[piece] != 0) {
                for (int i = start; i < start + count; i++) point(mesh, pose, vertices, i, glow, intensity);
                continue;
            }
            int segments = mesh.pieceIsClosed[piece] ? count : count - 1;
            for (int n = 0; n < segments; n++) {
                int a = start + n, b = start + (n + 1) % count;
                float dx = mesh.worldX[b] - mesh.worldX[a], dz = mesh.worldZ[b] - mesh.worldZ[a];
                float length = (float)Math.hypot(dx, dz);
                if (length < .001f) continue;
                float nx = -dz / length, nz = dx / length;
                if (glow) {
                    ribbon(mesh, pose, vertices, a, b, nx, 0, nz, true, intensity);
                } else {
                    tube(mesh, pose, vertices, a, b);
                }
            }
        }
    }

    private static final float[] TUBE_RADIAL = {1, .5f, -.5f, -1, -.5f, .5f};
    private static final float[] TUBE_VERTICAL = {0, .866f, .866f, 0, -.866f, -.866f};

    private static void tube(HaloVertexBuffer mesh, Entry pose, VertexConsumer vertices, int a, int b) {
        int ca = colour(mesh, a, false, 1), cb = colour(mesh, b, false, 1);
        for (int side = 0; side < TUBE_RADIAL.length; side++) {
            int next = (side + 1) % TUBE_RADIAL.length;
            tubeVertex(mesh, pose, vertices, a, side, ca);
            tubeVertex(mesh, pose, vertices, a, next, ca);
            tubeVertex(mesh, pose, vertices, b, next, cb);
            tubeVertex(mesh, pose, vertices, b, side, cb);
        }
    }

    private static void tubeVertex(HaloVertexBuffer m, Entry pose, VertexConsumer v, int i, int side, int colour) {
        float x = m.worldX[i] - m.centreX, z = m.worldZ[i] - m.centreZ;
        float width = width(m, i, false);
        float radial = width * TUBE_RADIAL[side] / Math.max(.001f, (float)Math.hypot(x, z));
        vertex(m, pose, v, i, x * radial, width * TUBE_VERTICAL[side], z * radial, .5f, .5f, colour);
    }

    private static void ribbon(HaloVertexBuffer m, Entry pose, VertexConsumer v, int a, int b,
                               float nx, float ny, float nz, boolean glow, float intensity) {
        float aw = width(m, a, glow), bw = width(m, b, glow);
        int ac = colour(m, a, glow, intensity), bc = colour(m, b, glow, intensity);
        vertex(m, pose, v, a, -nx * aw, -ny * aw, -nz * aw, 0, .5f, ac);
        vertex(m, pose, v, a, nx * aw, ny * aw, nz * aw, 1, .5f, ac);
        vertex(m, pose, v, b, nx * bw, ny * bw, nz * bw, 1, .5f, bc);
        vertex(m, pose, v, b, -nx * bw, -ny * bw, -nz * bw, 0, .5f, bc);
    }

    private static void point(HaloVertexBuffer m, Entry pose, VertexConsumer v, int i, boolean glow, float intensity) {
        float w = width(m, i, glow);
        int c = colour(m, i, glow, intensity);
        vertex(m, pose, v, i, -w, -w, 0, 0, 0, c);
        vertex(m, pose, v, i, w, -w, 0, 1, 0, c);
        vertex(m, pose, v, i, w, w, 0, 1, 1, c);
        vertex(m, pose, v, i, -w, w, 0, 0, 1, c);
        vertex(m, pose, v, i, 0, -w, -w, 0, 0, c);
        vertex(m, pose, v, i, 0, -w, w, 1, 0, c);
        vertex(m, pose, v, i, 0, w, w, 1, 1, c);
        vertex(m, pose, v, i, 0, w, -w, 0, 1, c);
    }

    private static float width(HaloVertexBuffer mesh, int i, boolean glow) {
        return glow ? Math.max(.45f, mesh.halfWidth[i] + mesh.halfHeight[i] * .72f)
                    : Math.max(.24f, mesh.halfWidth[i] * .65f + mesh.halfHeight[i] * .21f);
    }

    private static int colour(HaloVertexBuffer mesh, int i, boolean glow, float intensity) {
        float opacity = glow ? mesh.glowStrength[i] * intensity * 1.15f : mesh.opacity[i] * 1.22f;
        int color = glow ? mesh.primaryColors[i] : mesh.secondaryColors[i];
        return (Math.round(Math.clamp(opacity, 0, 1) * 255) << 24) | (color & 0xffffff);
    }

    private static void vertex(HaloVertexBuffer m, Entry pose, VertexConsumer v, int i,
                               float x, float y, float z, float u, float texV, int colour) {
        v.vertex(pose, (m.worldX[i] + x) / 16, (m.worldY[i] + y) / 16, (m.worldZ[i] + z) / 16)
            .color(colour).texture(u, texV).overlay(0x000a0000)
            .light(0x00f000f0).normal(pose, 0, -1, 0);
    }
}

