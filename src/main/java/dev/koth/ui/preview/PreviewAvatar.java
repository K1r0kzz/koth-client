package dev.koth.ui.preview;

import java.io.InputStream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The preview player. In a world it starts from your own render state (so cosmetics that only draw on you
 * still show up); anywhere else it is a fresh player state, which the player renderer draws just the same.
 * Either way the skin can be swapped for Steve, Herobrine or your own (loaded from your profile in the menus) and armour and held items are cleared, so the
 * module is the only thing on show.
 */
public final class PreviewAvatar {
    public static final String STEVE = "Steve", HEROBRINE = "Herobrine", YOU = "You";
    private static final Identifier HEROBRINE_ID = Identifier.of("kothclient", "preview/herobrine");
    private static SkinTextures herobrine;
    private static boolean herobrineFailed;

    private PreviewAvatar() {}

    public static boolean inWorld() { return MinecraftClient.getInstance().player != null; }

    /** A fresh render state for this frame. */
    public static PlayerEntityRenderState state(String skin, boolean keepGear) {
        var client = MinecraftClient.getInstance();
        PlayerEntityRenderState state = null;
        if (client.player != null) {
            try {
                if (client.getEntityRenderDispatcher().getAndUpdateRenderState(client.player, 1f) instanceof PlayerEntityRenderState own) state = own;
            } catch (RuntimeException ignored) {
                state = null;
            }
        }
        if (state == null) {
            state = new PlayerEntityRenderState();
            state.entityType = EntityType.PLAYER;
            state.width = .6f;
            state.height = 1.8f;
            state.age = (float) ((System.nanoTime() / 50_000_000L) % 100_000);
        }
        state.displayName = null;
        state.light = 15728880;
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.invisible = false;
        state.hurt = false;
        state.deathTime = 0;
        state.limbSwingAnimationProgress = 0;
        state.limbSwingAmplitude = 0;
        state.handSwingProgress = 0;
        // Always standing in the studio, whatever you are doing in game (flying, swimming, sneaking, riding, asleep).
        state.pose = net.minecraft.entity.EntityPose.STANDING;
        state.isGliding = false;
        state.isSwimming = false;
        state.isInSneakingPose = false;
        state.leaningPitch = 0;
        state.hasVehicle = false;
        state.usingRiptide = false;
        state.sleepingDirection = null;
        state.flipUpsideDown = false;
        state.shaking = false;
        state.onFire = false;
        state.glidingTicks = 0;
        state.applyFlyingRotation = false;
        state.flyingRotation = 0;
        if (!keepGear) {
            state.equippedHeadStack = ItemStack.EMPTY;
            state.equippedChestStack = ItemStack.EMPTY;
            state.equippedLegsStack = ItemStack.EMPTY;
            state.equippedFeetStack = ItemStack.EMPTY;
            state.rightHandItemState.clear();
            state.leftHandItemState.clear();
            state.headItemRenderState.clear();
        }
        if (YOU.equals(skin) && client.player == null) {
            state.skinTextures = ownSkin();
        } else if (!YOU.equals(skin)) {
            SkinTextures textures = HEROBRINE.equals(skin) ? herobrine() : null;
            state.skinTextures = textures != null ? textures : DefaultSkinHelper.getSteve();
        }
        return state;
    }

    /**
     * Draws the state centred in the GUI-pixel rectangle. {@code size} is pixels per block; {@code yaw} turns
     * the body (0 faces you), the head adds {@code headYaw} and {@code headPitch}, and {@code view} tilts the
     * camera down onto the model.
     */
    public static void draw(DrawContext graphics, net.minecraft.client.render.entity.state.LivingEntityRenderState state, int x1, int y1, int x2, int y2, float size,
                            float yaw, float headYaw, float headPitch, float view) {
        state.bodyYaw = 180f + yaw;
        state.relativeHeadYaw = headYaw;
        state.pitch = headPitch;
        state.width = state.width / Math.max(.001f, state.baseScale);
        state.height = state.height / Math.max(.001f, state.baseScale);
        state.baseScale = 1f;
        var camera = new Quaternionf().rotateX((float) Math.toRadians(view));
        var rotation = new Quaternionf().rotateZ((float) Math.PI).mul(camera);
        graphics.addEntity(state, size, new Vector3f(0, state.height / 2f + .0625f, 0), rotation, camera,
            x1, y1, x2, y2);
    }

    /** Your real skin outside a world: the signed-in account, or the name set on the profile card. */
    private static SkinTextures ownSkin() {
        try {
            var settings = dev.koth.client.KothClient.settings();
            String override = settings == null ? "" : settings.preferences.minecraftName;
            SkinTextures textures = dev.koth.ui.KothMinecraftProfile.skin(override);
            if (textures != null) return textures;
        } catch (RuntimeException | LinkageError ignored) {
            // Fall back to Steve below.
        }
        return DefaultSkinHelper.getSteve();
    }

    /** Steve with blank white eyes, painted from the active Steve texture the first time it is needed. */
    private static SkinTextures herobrine() {
        if (herobrine != null || herobrineFailed) return herobrine;
        try {
            var steve = DefaultSkinHelper.getSteve();
            var path = steve.body().texturePath();
            var client = MinecraftClient.getInstance();
            var resource = client.getResourceManager().getResource(path);
            if (resource.isEmpty()) throw new IllegalStateException("No Steve texture");
            NativeImage image;
            try (InputStream stream = resource.get().getInputStream()) { image = NativeImage.read(stream); }
            int eye = 0xFFFFFFFF, glow = 0xFFE9F4FF;
            // Face front is x 8..15, y 8..15; the eyes sit on row 12.
            for (int x : new int[]{9, 10, 13, 14}) image.setColorArgb(x, 12, eye);
            for (int x : new int[]{10, 13}) image.setColorArgb(x, 12, glow);
            // Hat layer: keep it clear so the eyes are not covered.
            var texture = new NativeImageBackedTexture(() -> "KOTH Herobrine preview skin", image);
            client.getTextureManager().registerTexture(HEROBRINE_ID, texture);
            herobrine = SkinTextures.create(new AssetInfo.TextureAssetInfo(HEROBRINE_ID, HEROBRINE_ID), null, null,
                PlayerSkinType.WIDE);
        } catch (Exception | LinkageError error) {
            herobrineFailed = true;
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Cannot build the Herobrine preview skin", error);
        }
        return herobrine;
    }
}
