package dev.koth.module.misc;

import dev.koth.combat.PortModule;
import dev.koth.module.KothRuntimeModules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

/**
 * Freecam: the camera leaves your body and flies with WASD / jump / sneak while the body keeps doing what it was
 * doing (walking, sneaking) and keeps its real aim for mining. Chunks around the camera stay loaded so you can fly
 * far, and your own body is drawn so you can see where you stand.
 */
public final class KothFreecam extends PortModule {
    public static final String NAME = "Freecam";
    private static KothFreecam instance;

    private double currentX, currentY, currentZ, prevX, prevY, prevZ;
    private float currentYaw, currentPitch, prevYaw, prevPitch;
    private boolean savedAbilitiesFlying, savedSmartCull;
    private Perspective perspectiveBefore;
    private boolean switchedPerspective, viewSaved;
    private ChunkPos lastCamChunk;
    private int lastLoadDistance = Integer.MIN_VALUE;
    private boolean activationPending, active;
    private boolean latchedForward, latchedBack, latchedLeft, latchedRight, latchedJump, latchedSneak, latchedSprint;
    private int warmupTicks;
    /** The world the camera was placed in; a new one (dimension change) starts again from the body. */
    private net.minecraft.world.World activeWorld;

    public KothFreecam() {
        super(NAME);
        instance = this;
    }

    public static KothFreecam get() { return instance; }

    /** True while the camera is detached (the module is on and has taken over the view). */
    public static boolean detached() {
        KothFreecam freecam = instance;
        return freecam != null && freecam.isActive();
    }

    // ---- settings ----------------------------------------------------------------------------
    private float speed() { return num("Speed"); }
    private float verticalSpeed() { return num("Vertical Speed"); }
    private boolean smoothing() { return bool("Smoothing"); }
    public boolean showOwnBody() { return bool("Show Own Body"); }
    public boolean showHands() { return bool("Show Hands"); }
    private boolean bodyUsesKeys() { return bool("Body Uses Movement Keys"); }
    public float lookSensitivity() { return num("Look Sensitivity"); }
    private int chunkDistance() { return Math.round(num("Chunk Distance")); }

    // ---- lifecycle ---------------------------------------------------------------------------
    @Override
    public void onEnable() {
        activationPending = true;
        active = false;
    }

    @Override
    public void onDisable() {
        clearLatches();
        activationPending = false;
        active = false;
        if (switchedPerspective) {
            mc.options.setPerspective(perspectiveBefore);
            switchedPerspective = false;
        }
        if (viewSaved) {
            mc.chunkCullingEnabled = savedSmartCull;
            if (mc.player != null) mc.player.getAbilities().flying = savedAbilitiesFlying;
            viewSaved = false;
        }
        if (mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        restoreChunkLoading();
    }

    @Override
    public void onJoin() {
        // A new world: start again from where the body is.
        if (isEnabled()) {
            active = false;
            activationPending = true;
        }
    }

    private void completeActivation() {
        if (!isEnabled() || !activationPending || mc.player == null || mc.world == null) return;
        ClientPlayerEntity player = mc.player;
        currentX = prevX = player.getX();
        currentY = prevY = player.getY() + player.getStandingEyeHeight();
        currentZ = prevZ = player.getZ();
        currentYaw = prevYaw = player.getYaw();
        currentPitch = prevPitch = player.getPitch();
        if (!viewSaved) {
            savedAbilitiesFlying = player.getAbilities().flying;
            savedSmartCull = mc.chunkCullingEnabled;
            viewSaved = true;
        }
        if (!switchedPerspective && showOwnBody()) {
            perspectiveBefore = mc.options.getPerspective();
            if (perspectiveBefore.isFirstPerson()) {
                mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                switchedPerspective = true;
            }
        }
        activationPending = false;
        active = true;
        activeWorld = mc.world;
        captureLatches();
        latchFromVelocity(true);
        warmupTicks = 40;
        lastCamChunk = null;
        lastLoadDistance = Integer.MIN_VALUE;
        mc.chunkCullingEnabled = false;
        syncChunkLoading();
        reapplyBodyInput();
    }

    // ---- what the body keeps doing ---------------------------------------------------------
    private void captureLatches() {
        GameOptions o = mc.options;
        ClientPlayerEntity player = mc.player;
        PlayerInput keys = player != null ? player.input.playerInput : PlayerInput.DEFAULT;
        latchedForward = o.forwardKey.isPressed() || keys.forward();
        latchedBack = o.backKey.isPressed() || keys.backward();
        latchedLeft = o.leftKey.isPressed() || keys.left();
        latchedRight = o.rightKey.isPressed() || keys.right();
        latchedJump = o.jumpKey.isPressed() || keys.jump();
        latchedSneak = o.sneakKey.isPressed() || keys.sneak() || player != null && player.isSneaking();
        latchedSprint = o.sprintKey.isPressed() || keys.sprint();
        latchFromAutoWalk();
        latchFromLivingSpeed(player);
    }

    private void latchFromAutoWalk() {
        if (mc.player != null && KothRuntimeModules.movementInput("Auto Walk")) latchedForward = true;
    }

    private void mergeWarmup() {
        if (mc.player == null) return;
        latchFromAutoWalk();
        if (bodyUsesKeys()) {
            GameOptions o = mc.options;
            PlayerInput keys = mc.player.input.playerInput;
            latchedForward |= o.forwardKey.isPressed() || keys.forward();
            latchedBack |= o.backKey.isPressed() || keys.backward();
            latchedLeft |= o.leftKey.isPressed() || keys.left();
            latchedRight |= o.rightKey.isPressed() || keys.right();
            latchedJump |= o.jumpKey.isPressed() || keys.jump();
            latchedSneak |= o.sneakKey.isPressed() || keys.sneak();
            latchedSprint |= o.sprintKey.isPressed() || keys.sprint();
        } else {
            latchedSneak |= mc.player.isSneaking();
        }
        latchFromLivingSpeed(mc.player);
        latchFromVelocity(false);
    }

    private void latchFromLivingSpeed(ClientPlayerEntity player) {
        if (player == null) return;
        if (player.forwardSpeed > 0.015F) latchedForward = true;
        if (player.forwardSpeed < -0.015F) latchedBack = true;
        if (player.sidewaysSpeed > 0.015F) latchedLeft = true;
        if (player.sidewaysSpeed < -0.015F) latchedRight = true;
    }

    /** Keeps the body walking the way it was already moving. On activation only when nothing else latched yet. */
    private void latchFromVelocity(boolean firstTime) {
        if (mc.player == null) return;
        if (firstTime && (latchedForward || latchedBack || latchedLeft || latchedRight)) return;
        Vec3d velocity = mc.player.getVelocity();
        double vx = velocity.x, vz = velocity.z;
        if (vx * vx + vz * vz < (firstTime ? 1.0E-8 : 1.0E-10)) return;
        double yaw = Math.toRadians(mc.player.getYaw());
        double lookX = -Math.sin(yaw), lookZ = Math.cos(yaw);
        double along = vx * lookX + vz * lookZ;
        double across = vx * -lookZ + vz * lookX;
        if (Math.abs(along) >= Math.abs(across)) {
            if (along > 0.008) latchedForward = true;
            else if (along < -0.008) latchedBack = true;
        } else if (across > 0.008) latchedLeft = true;
        else if (across < -0.008) latchedRight = true;
    }

    private void clearLatches() {
        latchedForward = latchedBack = latchedLeft = latchedRight = false;
        latchedJump = latchedSneak = latchedSprint = false;
        warmupTicks = 0;
    }

    /** Gives the body its own movement keys back after the game read the real (camera) keys. */
    public static void reapply() {
        KothFreecam freecam = instance;
        if (freecam != null && freecam.isActive() && mc.player != null) freecam.reapplyBodyInput();
    }

    private void reapplyBodyInput() {
        ClientPlayerEntity player = mc.player;
        if (player == null) return;
        GameOptions o = mc.options;
        boolean physical = bodyUsesKeys();
        boolean fwd = latchedForward || physical && o.forwardKey.isPressed();
        boolean back = latchedBack || physical && o.backKey.isPressed();
        boolean left = latchedLeft || physical && o.leftKey.isPressed();
        boolean right = latchedRight || physical && o.rightKey.isPressed();
        boolean jump = latchedJump;
        boolean sneak = latchedSneak || physical && o.sneakKey.isPressed();
        boolean sprint = latchedSprint || physical && o.sprintKey.isPressed();
        if (physical) {
            if (o.backKey.isPressed()) latchedForward = false;
            if (o.forwardKey.isPressed()) latchedBack = false;
            if (o.rightKey.isPressed()) latchedLeft = false;
            if (o.leftKey.isPressed()) latchedRight = false;
        }
        player.input.playerInput = new PlayerInput(fwd, back, left, right, jump, sneak, sprint);
        float sideways = (left ? 1F : 0F) - (right ? 1F : 0F);
        float forward = (fwd ? 1F : 0F) - (back ? 1F : 0F);
        ((dev.koth.mixin.FreecamInputAccessor) player.input).koth$setMovementVector(new Vec2f(sideways, forward).normalize());
        player.setSneaking(sneak);
    }

    // ---- ticks -------------------------------------------------------------------------------
    @Override
    public void onTickHead() {
        reapply();
    }

    @Override
    public void onTick() {
        if (active && mc.world != activeWorld) {
            active = false;
            activationPending = true;
        }
        completeActivation();
        if (!active || mc.player == null) return;
        if (warmupTicks > 0) {
            warmupTicks--;
            mergeWarmup();
        }
        prevX = currentX;
        prevY = currentY;
        prevZ = currentZ;
        prevYaw = currentYaw;
        prevPitch = currentPitch;

        float spd = speed();
        float factor = smoothing() ? 0.5F : 1.0F;
        GameOptions o = mc.options;
        double forward = 0, strafe = 0, vertical = 0;
        if (o.forwardKey.isPressed()) forward++;
        if (o.backKey.isPressed()) forward--;
        if (o.leftKey.isPressed()) strafe++;
        if (o.rightKey.isPressed()) strafe--;
        if (o.jumpKey.isPressed()) vertical++;
        if (o.sneakKey.isPressed()) vertical--;
        if (mc.currentScreen != null) forward = strafe = vertical = 0;

        ClientPlayerEntity player = mc.player;
        if (player.getAbilities().creativeMode) player.getAbilities().flying = false;

        double yaw = Math.toRadians(currentYaw);
        double mx = -Math.sin(yaw) * forward * spd + Math.cos(yaw) * strafe * spd;
        double mz = Math.cos(yaw) * forward * spd + Math.sin(yaw) * strafe * spd;
        double my = vertical * spd * verticalSpeed();
        currentX += mx * factor;
        currentY += my * factor;
        currentZ += mz * factor;
        syncChunkLoading();
    }

    // ---- chunks around the camera ----------------------------------------------------------
    private void syncChunkLoading() {
        if (!active || mc.world == null || mc.player == null) return;
        ClientChunkManager chunks = mc.world.getChunkManager();
        ChunkPos camChunk = new ChunkPos((int) Math.floor(currentX) >> 4, (int) Math.floor(currentZ) >> 4);
        ChunkPos bodyChunk = mc.player.getChunkPos();
        ChunkPos center = camChunk;
        int apart = Math.max(Math.abs(camChunk.x - bodyChunk.x), Math.abs(camChunk.z - bodyChunk.z));
        if (apart + 4 > 32) center = new ChunkPos((camChunk.x + bodyChunk.x) / 2, (camChunk.z + bodyChunk.z) / 2);
        int spread = Math.max(Math.max(Math.abs(center.x - camChunk.x), Math.abs(center.z - camChunk.z)),
            Math.max(Math.abs(center.x - bodyChunk.x), Math.abs(center.z - bodyChunk.z)));
        int wanted = Math.min(32, Math.max(2, chunkDistance()));
        int distance = Math.min(32, Math.max(wanted, spread + 4));
        if (distance != lastLoadDistance) {
            chunks.updateLoadDistance(distance);
            lastLoadDistance = distance;
        }
        if (lastCamChunk == null || center.x != lastCamChunk.x || center.z != lastCamChunk.z) {
            chunks.setChunkMapCenter(center.x, center.z);
            lastCamChunk = center;
            if (mc.worldRenderer != null) mc.worldRenderer.scheduleTerrainUpdate();
        }
    }

    private void restoreChunkLoading() {
        lastCamChunk = null;
        lastLoadDistance = Integer.MIN_VALUE;
        if (mc.world == null) return;
        ClientChunkManager chunks = mc.world.getChunkManager();
        if (mc.player != null) {
            ChunkPos body = mc.player.getChunkPos();
            chunks.setChunkMapCenter(body.x, body.z);
        }
        chunks.updateLoadDistance(mc.options.getClampedViewDistance());
        if (mc.worldRenderer != null) mc.worldRenderer.scheduleTerrainUpdate();
    }

    // ---- camera ------------------------------------------------------------------------------
    public boolean isActive() { return active && isEnabled(); }

    public boolean renderHands() { return !isActive() || showHands(); }

    public Vec3d position(float tickDelta) {
        return new Vec3d(MathHelper.lerp(tickDelta, prevX, currentX), MathHelper.lerp(tickDelta, prevY, currentY),
            MathHelper.lerp(tickDelta, prevZ, currentZ));
    }

    public float yaw(float tickDelta) { return MathHelper.lerp(tickDelta, prevYaw, currentYaw); }

    public float pitch(float tickDelta) { return MathHelper.lerp(tickDelta, prevPitch, currentPitch); }

    /** Turns the camera by a mouse movement (already scaled like vanilla look). */
    public void turn(double dx, double dy) {
        currentYaw += (float) dx * 0.15F;
        currentPitch = MathHelper.clamp(currentPitch + (float) dy * 0.15F, -90.0F, 90.0F);
    }
}
