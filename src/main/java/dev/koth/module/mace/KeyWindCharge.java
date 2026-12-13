package dev.koth.module.mace;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Timer;
import net.minecraft.util.Hand;

/** Pvp KeyWindCharge: throws a wind charge when enabled, then switches itself off. */
public final class KeyWindCharge extends PortModule {
    private final Range delay = range("Delay");
    private final Timer timer = new Timer();
    private int previousSlot;
    private boolean thrown;

    public KeyWindCharge() { super("Key Wind Charge"); }

    @Override public void onEnable() { thrown = false; reset(); }

    @Override public void onTick() {
        if (mc.currentScreen != null || !mc.isWindowFocused()) return;
        switch (mode("Mode")) {
            case "Normal" -> {
                if (!timer.passed(delay)) return;
                if (thrown) { Inv.select(previousSlot); toggle(); return; }
                if (!Inv.windCharge(mc.player.getMainHandStack())) {
                    int slot = windChargeSlot();
                    if (slot == -1) { toggle(); return; }
                    previousSlot = Inv.selected();
                    Inv.select(slot);
                    reset();
                    return;
                }
                Inv.use(Hand.MAIN_HAND);
                thrown = true;
                reset();
            }
            case "Silent" -> {
                Inv.withSlot(windChargeSlot(), () -> Inv.use(Hand.MAIN_HAND), true);
                toggle();
            }
            default -> {}
        }
    }

    private int windChargeSlot() {
        for (int slot = 0; slot <= 8; slot++) if (Inv.windCharge(mc.player.getInventory().getStack(slot))) return slot;
        return -1;
    }

    private void reset() { delay.reroll(); timer.reset(); }
}
