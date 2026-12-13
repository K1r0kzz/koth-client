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

import java.util.function.LongSupplier;
import net.minecraft.client.MinecraftClient;

/** Module lifecycle/event endpoints for the Pvp port; runtime registration is separate. */
public final class KothPvpCrystalModule {
    public static final String NAME = "Auto Crystal";
    private final MinecraftClient client;
    private final KothPvpCrystalEngine<net.minecraft.entity.Entity, net.minecraft.util.math.BlockPos> engine;
    private KothPvpCrystalEngine.Options options = KothPvpCrystalEngine.Options.defaults();
    private boolean enabled;
    private int key = -1;

    public KothPvpCrystalModule(MinecraftClient client, KothPvpCrystalBinding.Policies policies, LongSupplier clock) {
        this.client = client;
        engine = new KothPvpCrystalEngine<>(new KothPvpCrystalBinding(client, policies, () -> options), clock);
    }
    public boolean enabled() { return enabled; }
    public void options(KothPvpCrystalEngine.Options value) { options = java.util.Objects.requireNonNull(value); }
    public void key(int value) { key = value; }
    public void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        if (value) engine.enable(); else engine.disable();
    }
    public void toggle() {
        if (enabled && !engine.requestDisable(options)) return;
        setEnabled(!enabled);
    }
    public void tick19() { if (enabled) engine.tick19(); }
    public Movement movementPre(float yaw, float pitch) {
        var movement = new Movement(yaw, pitch);
        if (enabled) engine.movementPre(movement, options);
        return movement;
    }
    public void movementPost() { if (enabled) engine.movementPost(); }
    public boolean cancelVanillaUse() {
        return enabled && key == 9998 && client.player != null
            && KothPvpCrystalActions.crystalInHand(client.player);
    }

    public static final class Movement implements KothPvpCrystalEngine.Frame {
        private final float yaw;
        private float pitch;
        private boolean changed;
        public Movement(float yaw, float pitch) { this.yaw = yaw; this.pitch = pitch; }
        public float yaw() { return yaw; }
        public float pitch() { return pitch; }
        public void pitch(float value) { pitch = value; }
        public void cancel() { changed = true; }
        public boolean changed() { return changed; }
    }
}
