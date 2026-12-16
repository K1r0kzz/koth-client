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

import dev.koth.client.KothClient;

/** Explicit hook endpoint. A fully constructed runtime must be attached before it executes. */
public final class KothPvpCrystalEvents {
    private static KothPvpCrystalRuntime runtime;
    private static boolean firstHudTick = true;
    public static float inputPitch = Float.NaN, requestedPitch = Float.NaN;
    public static final KothPvpTargetRules.Listeners<net.minecraft.entity.player.PlayerEntity> targetListeners = new KothPvpTargetRules.Listeners<>();
    public static final KothPvpTargetRules<net.minecraft.entity.player.PlayerEntity> targets = new KothPvpTargetRules<>(
        player -> player.isAlive(), () -> net.minecraft.client.MinecraftClient.getInstance().player, targetListeners);
    private static net.minecraft.client.world.ClientWorld targetWorld;
    private static void dispatchTick19() {
        var world = net.minecraft.client.MinecraftClient.getInstance().world;
        if (targetWorld != world) { targets.worldReset(); targetWorld = world; }
        targets.tick19(); runtime.tick19(); KothPvpCombat.tick19();
    }
    private KothPvpCrystalEvents() {}
    public static void attach(KothPvpCrystalRuntime value) { runtime = java.util.Objects.requireNonNull(value); }
    public static void initialize(KothSettings settings) {
        if (runtime != null) return;
        var coordinator = new KothPvpCrystalCoordination();
        attach(new KothPvpCrystalRuntime(settings,
            player -> KothRuntimeModules.friends().stream().anyMatch(name -> name.equalsIgnoreCase(player.getName().getString())),
            targets::valid,
            coordinator));
    }
    public static boolean owns(String name) { return active() && KothPvpCrystalModule.NAME.equals(name); }
    public static boolean requestEnabled(boolean enabled) { return runtime.requestEnabled(enabled); }
    public static int key() { return runtime.key(); }
    public static void key(int value) { runtime.key(value); }
    public static boolean hold() { return runtime.hold(); }
    public static void hold(boolean value) { runtime.hold(value); }
    public static void profileApplied() { if (runtime != null) runtime.profileApplied(); KothPvpCombat.profileApplied(); }
    public static void input(int key, int action, boolean mouse) { if (runtime != null) runtime.input(key, action, mouse); KothPvpCombat.input(key,action,mouse); KothRuntimeModules.nativeKeyInput(key, action); }
    public static boolean interactionBlocked() { return runtime != null && runtime.controllerBlocked(); }
    public static void recordInteraction() { if (runtime != null) runtime.recordInteraction(); }
    public static boolean legacy(Object source) { return source.getClass().getName().equals("dev.koth.engine.categories.combat.CrystalAura"); }
    public static boolean active() { return runtime != null; }
    public static void tickHead() {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        // Source Tick19 is delivered while disconnected too: it clears queued hits and base.
        // AFTER HUD is not guaranteed when no player/world exists.
        if (runtime != null && (client.player == null || client.world == null || firstHudTick)) dispatchTick19();
    }
    public static void tick19() {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        if (runtime != null && client.player != null && client.world != null) {
            firstHudTick = false;
            dispatchTick19();
        }
    }
    public static void render() { KothPvpCombat.frame(); KnockbackDelayBox.render(); KothPvpPort.renderWorld(); if (runtime != null) KothPvpCrystalDraw.draw(runtime.renderFrame()); KothPvpCrystalDraw.draw(dev.koth.module.mace.EngineModule.anchorFrame()); }
    public static float movementPre(float yaw, float pitch) {
        if (runtime == null) return Float.NaN;
        inputPitch = pitch;
        var movement = runtime.movementPre(yaw, pitch);
        requestedPitch = movement.changed() ? movement.pitch() : Float.NaN;
        return requestedPitch;
    }
    /** Auto Hit Crystal V2 leaves the crystal to Auto Crystal, if that is on. */
    public static void takeOver(net.minecraft.util.math.BlockPos base, boolean now) { if (runtime != null) runtime.takeOver(base, now); }
    public static void movementPost() { if (runtime != null) runtime.movementPost(); }
    public static boolean cancelVanillaUse() { return runtime != null && runtime.cancelVanillaUse(); }
}
