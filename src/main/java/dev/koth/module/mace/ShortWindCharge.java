package dev.koth.module.mace;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.Keys;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

/**
 * Pvp ShortWindCharge: a short wind-charge hop. Legit looks down with the camera, throws and looks back;
 * Silent throws with a server-side rotation only.
 */
public final class ShortWindCharge extends PortModule implements Rotation.Source {
    private final Range delay = range("Min Delay");
    private final Timer timer = new Timer();
    private float startPitch;
    private int stage, previousSlot = -1;
    private boolean throwNow;

    public ShortWindCharge() { super("Short Wind Charge"); }

    @Override public void onEnable() {
        Rotations.add(this);
        startPitch = mc.player.getPitch();
        stage = 0;
        previousSlot = -1;
        throwNow = false;
        timer.reset();
        delay.reroll();
    }
    @Override public void onDisable() { Rotations.remove(this); }

    @Override public Rotation rotation() {
        if (mc.currentScreen != null || !mc.isWindowFocused()) return null;
        if (throwNow) {
            if (mc.player.isOnGround() && bool("Auto Jump")) Keys.jump();
            Inv.use(Hand.MAIN_HAND);
            throwNow = false;
        }
        if (!is("Mode", "Silent")) return null;
        if (previousSlot != -1) { Inv.select(previousSlot); previousSlot = -1; toggle(); return null; }
        float pitch = num("Pitch 1") - 1.0F + RANDOM.nextFloat() * 2.0F;
        int slot = windChargeSlot();
        if (slot == -1) return null;
        previousSlot = Inv.selected();
        if (mc.player.isOnGround() && bool("Auto Jump")) Keys.jump();
        Inv.withSlot(slot, () -> {
            float previous = mc.player.getPitch();
            mc.player.setPitch(pitch);
            Inv.use(Hand.MAIN_HAND);
            mc.player.setPitch(previous);
        }, false);
        return new Rotation(mc.player.getYaw(), pitch);
    }

    @Override public void onFrame() {
        if (mc.currentScreen != null || !mc.isWindowFocused() || !is("Mode", "Legit") || !timer.passed(delay)) return;
        float smoothing = num("Smoothing") / 2.0F;
        switch (stage) {
            case 0 -> {
                if (Inv.windCharge(mc.player.getMainHandStack())) { next(); return; }
                int slot = windChargeSlot();
                if (slot == -1) { toggle(); return; }
                previousSlot = Inv.selected();
                Inv.select(slot);
                next();
            }
            case 1 -> {
                float pitch = num("Pitch 1") - 1.0F + RANDOM.nextFloat() * 2.0F;
                if (Aim.smooth(new Rotation(mc.player.getYaw(), pitch), smoothing, 0.0F, 0.5F)) { throwNow = true; next(); }
            }
            case 2 -> {
                if (throwNow) return;
                if (Aim.smoothPitch(new Rotation(0.0F, startPitch), smoothing, 0.0F, 0.5F)) {
                    if (!bool("Switch Back")) toggle(); else next();
                }
            }
            case 3 -> {
                if (bool("Switch Back")) { Inv.select(previousSlot); previousSlot = -1; toggle(); }
            }
            default -> {}
        }
    }

    private void next() { timer.reset(); delay.reroll(); stage++; }

    private int windChargeSlot() {
        for (int slot = 0; slot <= 8; slot++) if (mc.player.getInventory().getStack(slot).getItem().equals(Items.WIND_CHARGE)) return slot;
        return -1;
    }
}
