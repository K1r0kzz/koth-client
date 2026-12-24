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

import java.util.Objects;
import java.util.Random;
import java.util.function.Predicate;
import net.minecraft.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;

/** Concrete runtime policies; event registration and draw submission are explicit integration sites. */
public final class KothPvpCrystalRuntime implements KothPvpCrystalBinding.Policies {
    private final KothSettings settings;
    private final KothPvpCrystalSettings controls;
    private final KothPvpCrystalModule module;
    private final KothPvpCrystalHighlight highlight = new KothPvpCrystalHighlight(System::currentTimeMillis);
    private final Predicate<PlayerEntity> friend, validTarget;
    private final KothPvpCrystalCoordination coordinator;
    private final Random random = new Random();
    private boolean interacted;
    /** Client ticks seen by tick19: Auto Crystal's delay clock, since its actions can only happen once per tick. */
    private long ticks;
    public int key() {
        controls.initialize();
        var state = settings.preferences.modules.get(KothPvpCrystalModule.NAME);
        return state == null || !state.options.containsKey("__Koth Bind") ? -1 : state.options.get("__Koth Bind").getAsInt();
    }
    public void key(int value) {
        controls.initialize();
        var options = settings.preferences.modules.get(KothPvpCrystalModule.NAME).options;
        options.put("__Koth Bind", new com.google.gson.JsonPrimitive(value));
        // A new key starts in Hold: Auto Crystal runs only while the key is held down.
        if (value != -1) options.put("__Koth Hold", new com.google.gson.JsonPrimitive(true));
        settings.save();
    }
    public boolean hold() {
        controls.initialize();
        return settings.preferences.modules.get(KothPvpCrystalModule.NAME).options
            .getOrDefault("__Koth Hold", new com.google.gson.JsonPrimitive(true)).getAsBoolean();
    }
    public void hold(boolean value) {
        controls.initialize();
        settings.preferences.modules.get(KothPvpCrystalModule.NAME).options.put("__Koth Hold", new com.google.gson.JsonPrimitive(value));
        settings.save();
    }
    public void input(int key, int action, boolean mouse) {
        var client = MinecraftClient.getInstance();
        if (KothPvpCrystalInput.toggle(hold(), module.enabled(), client.currentScreen != null, key(), key, action, mouse))
            KothRuntimeModules.setEnabled(KothPvpCrystalModule.NAME, !module.enabled());
    }

    public KothPvpCrystalRuntime(KothSettings settings, Predicate<PlayerEntity> friend,
                              Predicate<PlayerEntity> validTarget, KothPvpCrystalCoordination coordinator) {
        this.settings = Objects.requireNonNull(settings);
        this.friend = Objects.requireNonNull(friend);
        this.validTarget = Objects.requireNonNull(validTarget);
        this.coordinator = Objects.requireNonNull(coordinator);
        controls = new KothPvpCrystalSettings(settings);
        controls.initialize();
        module = new KothPvpCrystalModule(MinecraftClient.getInstance(), this, () -> ticks);
    }

    public void tick19() {
        interacted = false; // Renderer2D.TickEvent19 resets before AutoCrystal consumes its queue.
        ticks++;
        synchronize(); module.tick19();
    }
    public KothPvpCrystalModule.Movement movementPre(float yaw, float pitch) {
        synchronize(); return module.movementPre(yaw, pitch);
    }
    public void takeOver(BlockPos base, boolean now) { synchronize(); module.takeOver(base, now); }
    public void movementPost() { module.movementPost(); }
    public boolean cancelVanillaUse() { return module.cancelVanillaUse(); }
    private void synchronize() {
        controls.initialize();
        module.options(controls.options());
        int key = key();
        module.key(key >= 1000 ? 9999 - (key - 1000) : key);
        var state = settings.preferences.modules.get(KothPvpCrystalModule.NAME);
        module.setEnabled(state != null && state.enabled);
    }
    public boolean requestEnabled(boolean enabled) {
        synchronize();
        if (enabled) module.setEnabled(true);
        else if (module.enabled()) module.toggle();
        var state = settings.preferences.modules.computeIfAbsent(KothPvpCrystalModule.NAME, ignored -> new KothSettings.ModuleState());
        state.enabled = module.enabled(); state.explicitlySet = true;
        settings.save();
        return state.enabled;
    }
    public void profileApplied() {
        boolean before = module.enabled();
        synchronize();
        if (before != module.enabled()) settings.notices.add(KothPvpCrystalModule.NAME, module.enabled());
    }
    public KothPvpCrystalHighlight.Frame renderFrame() {
        var client = MinecraftClient.getInstance();
        var options = controls.options();
        return highlight.render(options.render(), module.enabled(), client.player != null
            && KothPvpCrystalActions.crystalInHand(client.player),
            client.crosshairTarget instanceof BlockHitResult hit && hit.getType().name().equals("BLOCK"), options.color());
    }
    public boolean controllerBlocked() { return interacted || coordinator.blocked(); }
    public void recordInteraction() { interacted = true; coordinator.record(); }
    public boolean otherCrystalModuleActive() { return coordinator.otherCrystalActive(); }
    public boolean friend(PlayerEntity player) { return friend.test(player); }
    public boolean validTarget(PlayerEntity player) { return validTarget.test(player); }
    public float currentDelay() { return controls.currentDelay(); }
    public float rolledDelay() { return controls.rolledDelay(); }
    public void rerollDelay() { controls.reroll(random); }
    public void highlight(BlockPos base) { highlight.target(base.getX(), base.getY(), base.getZ()); }
    public void resetHighlight() { highlight.reset(); }
    public void disableModule() {
        module.setEnabled(false);
        var state = settings.preferences.modules.get(KothPvpCrystalModule.NAME);
        if (state != null) {
            if (state.enabled) settings.notices.add(KothPvpCrystalModule.NAME, false);
            state.enabled = false; state.explicitlySet = true; settings.save();
        }
    }
}
