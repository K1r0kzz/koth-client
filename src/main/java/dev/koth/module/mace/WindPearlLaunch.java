package dev.koth.module.mace;

import dev.koth.combat.Keys;
import dev.koth.combat.Rotation;
import net.minecraft.item.Items;

/**
 * Wind Pearl Launch: one press runs the whole combo and switches itself off.
 * 1. Launch: throws a wind charge at your feet (and jumps with it for extra height).
 * 2. Pearl catch: after Pearl Throw Delay ticks (and once the wind charge cooldown is over), runs the combat engine's own
 *    Pearl Catch in High mode: it throws the pearl and catches it with a wind charge after Wind Charge Delay ticks, with
 *    the engine's Auto Aim and Silent Aim.
 * Every throw is a vanilla right click at the start of a tick.
 */
public final class WindPearlLaunch extends WindThrowModule {
    private static final int START_TIMEOUT = 40, CATCH_TIMEOUT = 120;
    private enum Stage { LAUNCH, PEARL, CATCH }
    private Stage stage = Stage.LAUNCH;
    private int stageTick;

    public WindPearlLaunch() { super("Wind Pearl Launch"); }

    @Override public void onEnable() {
        stage = Stage.LAUNCH;
        stageTick = mc.player == null ? 0 : mc.player.age;
        if (mc.player == null) return;
        if (!EnginePearlCatch.ready()) { finish("The combat engine's Pearl Catch is not available"); return; }
        if (!canThrow(Items.ENDER_PEARL)) { finish("No ender pearl in your hotbar"); return; }
        if (!canThrow(Items.WIND_CHARGE)) finish("No wind charge you can throw");
    }
    @Override public void onDisable() { EnginePearlCatch.release(); }
    @Override public void onJoin() { super.onJoin(); if (isEnabled()) toggle(); }

    @Override public void onTickHead() {
        if (mc.currentScreen != null) return;
        int age = mc.player.age;
        switch (stage) {
            case LAUNCH -> {
                if (EngineModule.engineSwapping()) return;
                if (!mc.player.isOnGround()) { next(Stage.PEARL); return; } // already in the air: go straight to the catch
                if (coolingDown(Items.WIND_CHARGE)) { if (age - stageTick > 20) finish("Wind charge is on cooldown"); return; }
                if (bool("Jump")) Keys.jump();
                var launch = new Rotation(mc.player.getYaw(), num("Launch Pitch"));
                if (!throwItem(Items.WIND_CHARGE, launch, bool("Silent Aim"), bool("Switch Back"))) {
                    finish("Couldn't throw the launch wind charge");
                    return;
                }
                next(Stage.PEARL);
            }
            case PEARL -> {
                if (age - stageTick < integer("Pearl Throw Delay")) return;
                // The engine only starts when neither the pearl nor the wind charge is cooling down.
                if (coolingDown(Items.ENDER_PEARL) || coolingDown(Items.WIND_CHARGE) || EngineModule.engineSwapping()) {
                    if (age - stageTick > integer("Pearl Throw Delay") + START_TIMEOUT) finish("Pearl or wind charge stayed on cooldown");
                    return;
                }
                boolean silent = bool("Silent Aim");
                if (is("Pearl Direction", "Straight Up")) {
                    // The engine throws the pearl with the rotation the server sees this tick.
                    if (silent) preRotate(new Rotation(mc.player.getYaw(), -90.0F));
                    else mc.player.setPitch(-90.0F);
                }
                if (EnginePearlCatch.start(bool("Auto Aim"), silent, integer("Wind Charge Delay"), bool("Switch Back"))) next(Stage.CATCH);
                else if (age - stageTick > integer("Pearl Throw Delay") + START_TIMEOUT) finish("The engine's Pearl Catch could not start");
            }
            case CATCH -> {
                if (!EnginePearlCatch.busy() || age - stageTick > CATCH_TIMEOUT) finish(null);
            }
        }
    }

    private void next(Stage next) { stage = next; stageTick = mc.player.age; }
    private void finish(String message) {
        if (message != null) notice(message);
        if (isEnabled()) toggle();
    }
}
