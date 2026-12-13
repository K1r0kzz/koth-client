package dev.koth.module.visual.wings;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Vector3f;

public final class KothWings {
    public static final String NAME = "Wings";
    public static final String MODULE = "Wings & Halos";
    private static final Identifier FEATHERS_ID = Identifier.of("kothclient", "textures/wings/feathers.png");
    private static final Identifier GLOW_ID = Identifier.of("kothclient", "textures/wings/glow.png");
    private static final WeakHashMap<PlayerEntityRenderState, AvatarPreview> previewStates = new WeakHashMap<>();
    private static AvatarPreview extractingPreview;

    public record AvatarPreview(String module, boolean motion) {}
    private static long flapRequest;

    public record Options(boolean restsOpen, boolean flapOnJump, float size) {}

    private KothWings() {}

    public static void register() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerEntityRenderer<?> avatar) helper.register(new Feature(avatar));
        });
    }

    private static boolean wears(PlayerEntityRenderState state) {
        var player = MinecraftClient.getInstance().player;
        return player != null && state.id == player.getId() && KothRuntimeModules.nativeEnabled(MODULE)
            && KothRuntimeModules.flag(MODULE, "Show wings", true);
    }

    public static boolean replacesElytra(PlayerEntityRenderState state) {
        return wears(state) && state.isGliding && KothRuntimeModules.flag(MODULE, "In place of your elytra", true);
    }

    public static void flapPreview() { flapRequest++; }

    public static boolean drawPreview(DrawContext graphics, int x, int y, int width, int height,
                               int mouseX, int mouseY, float scaleX, float scaleY, String module, boolean motion) {
        var player = MinecraftClient.getInstance().player;
        if (player == null) return false;

        // Vanilla's deferred entity preview reads its bounds in scaled GUI coordinates.
        int left = Math.round(x * scaleX);
        int top = Math.round(y * scaleY);
        int right = Math.round((x + width) * scaleX);
        int bottom = Math.round((y + height) * scaleY);
        boolean closeUp = KothHalo.NAME.equals(module);
        // Open wings span about three player widths, so the width allows a larger player than before.
        int size = Math.max(1, Math.min(Math.round((right - left) / (closeUp ? 2f : 3.2f)),
            Math.round((bottom - top) * (closeUp ? .72f : .42f))));
        float centerX = (left + right) / 2f;
        float centerY = (top + bottom) / 2f;
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        graphics.createNewRootLayer();
        extractingPreview = new AvatarPreview(module, motion);
        try {
            pose.identity();
            InventoryScreen.drawEntity(graphics, left, top, right, bottom, size,
                closeUp ? .78f : 0, centerX + Math.clamp(mouseX * scaleX - centerX, -60, 60),
                centerY + (closeUp ? 33 : 0) + Math.clamp(mouseY * scaleY - centerY, -25, 25), player);
        } finally {
            extractingPreview = null;
            pose.popMatrix();
            graphics.createNewRootLayer();
        }
        return true;
    }

    public static void markPreview(PlayerEntityRenderState state) {
        if (extractingPreview != null) previewStates.put(state, extractingPreview);
    }

    public static AvatarPreview preview(PlayerEntityRenderState state) { return previewStates.get(state); }

    /** Marks a render state built by the dashboard's preview studio as a preview of wings or a halo. */
    public static void tagPreview(PlayerEntityRenderState state, String module, boolean motion) {
        previewStates.put(state, new AvatarPreview(module, motion));
    }

    private static final class Feature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
        private final WingAnimationController worldAnimation = new WingAnimationController();
        private final WingAnimationController previewAnimation = new WingAnimationController();
        private final WingMeshBuilder.WingGeometryEmitter worldGeometry = new WingMeshBuilder.WingGeometryEmitter();
        private final WingMeshBuilder.WingGeometryEmitter previewGeometry = new WingMeshBuilder.WingGeometryEmitter();
        private long lastFlap;

        public Feature(PlayerEntityRenderer<?> renderer) {
            super(renderer);
        }

        @Override
        public void render(MatrixStack stack, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float yaw, float pitch) {
            var request = preview(state);
            boolean preview = request != null;
            if (preview ? !NAME.equals(request.module()) : !wears(state)) return;
            var animation = preview ? previewAnimation : worldAnimation;
            var geometry = preview ? previewGeometry : worldGeometry;
            if (preview && lastFlap != flapRequest) {
                lastFlap = flapRequest;
                animation.act(WingAnimationController.WingAction.FLAP, 1.1f);
            }
            var design = WingDesign.byLabel(KothRuntimeModules.choice(MODULE, "Wings", "Seraph"));
            var options = new Options(
                KothRuntimeModules.choice(MODULE, "At rest", "Folded").equals("Unfolded"),
                KothRuntimeModules.flag(MODULE, "Beat as you jump", true),
                (float) KothRuntimeModules.number(MODULE, "Size", .9, .5, 1.3)
            );
            int tint = tint();
            float glow = (float) KothRuntimeModules.number(MODULE, "Glow", .7, 0, 1);
            if (animation.update(state, preview ? null : MinecraftClient.getInstance().player, options, preview)) {
                geometry.clear();
                float glide = state.isGliding ? state.getGlidingProgress() : 0;
                geometry.lightFrom(0, -.9f * (1 - glide), .9f * glide);
                float z = state.equippedChestStack.isEmpty() ? 2.2f : 3.25f;
                var anchor = new Vector3f(1.7f, 2.6f, z);
                WingMeshBuilder.build(geometry, animation.firstWingPose, true, anchor, design, tint, glow, animation.time());
                anchor.z += .15f;
                WingMeshBuilder.build(geometry, animation.secondWingPose, false, anchor, design, tint, glow, animation.time());
            }
            if (geometry.vertexCount == 0) return;

            int overlay = LivingEntityRenderer.getOverlay(state, 0);
            stack.push();
            try {
                getContextModel().getRootPart().applyTransform(stack);
                getContextModel().body.applyTransform(stack);
                queue.submitCustom(stack, RenderLayers.itemEntityTranslucentCull(FEATHERS_ID),
                    (entry, vertices) -> geometry.emit(entry, vertices, light, overlay));
                if (geometry.hasGlow) {
                    queue.submitCustom(stack, RenderLayers.eyes(design.glowsFromFeatherTexture ? FEATHERS_ID : GLOW_ID),
                        (entry, vertices) -> geometry.emitLight(entry, vertices, light));
                }
            } finally {
                stack.pop();
            }
        }
    }

    private static int tint() {
        String custom = KothRuntimeModules.choice(MODULE, "Colour", "");
        return custom.matches("#[0-9a-fA-F]{6}") ? 0xff000000 | Integer.parseInt(custom.substring(1), 16)
            : KothRuntimeModules.accent();
    }
}
