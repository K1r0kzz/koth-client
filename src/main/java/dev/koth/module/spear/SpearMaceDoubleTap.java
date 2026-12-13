package dev.koth.module.spear;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Timer;
import dev.koth.module.mace.EngineModule;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.hit.EntityHitResult;

/**
 * Pvp SpearMaceDoubleTap: when an entity takes a hit (status 2) while you are falling, swaps to the best
 * mace (Breach for short falls, Density for long ones) and hits the target under your crosshair right after.
 * Works with Auto Mace: it waits while the combat engine is swapping, and leaves the mace hit to Auto Mace when
 * Auto Mace would smash at that fall distance anyway.
 */
public final class SpearMaceDoubleTap extends PortModule {
    private final Timer timer = new Timer();
    private boolean armed;

    public SpearMaceDoubleTap() { super("Spear Mace Double Tap"); }

    @Override public void onTick() {
        if (armed && !timer.passed(1000.0F)) {
            if (!(mc.crosshairTarget instanceof EntityHitResult hit)) return;
            // Auto Mace smashes with the mace itself at this fall: leave the hit to it instead of hitting twice.
            if (!EngineModule.autoMaceHits(mc.player.fallDistance)) Inv.attack(hit.getEntity());
        }
        armed = false;
    }

    @Override public boolean onPacketIn(Packet<?> packet) {
        if (packet instanceof EntityStatusS2CPacket status && status.getStatus() == 2) {
            mc.execute(() -> {
                if (mc.player == null) return;
                // Mace Swap / Auto Mace are already swapping: let them, so the slot isn't switched twice.
                if (EngineModule.engineSwapping()) return;
                int mace = bestMace();
                if (mace != -1 && mc.player.fallDistance > num("Trigger Fall Distance")) {
                    mc.player.stopUsingItem();
                    Inv.select(mace);
                    timer.reset();
                    armed = true;
                }
            });
        }
        return false;
    }

    private int bestMace() {
        int best = -1, bestLevel = -1;
        boolean shortFall = mc.player.fallDistance <= 7.0;
        for (int slot = 0; slot <= 8; slot++) {
            var stack = mc.player.getInventory().getStack(slot);
            if (!Inv.mace(stack)) continue;
            int level = Inv.level(stack, shortFall ? Enchantments.BREACH : Enchantments.DENSITY);
            if (level > bestLevel) { bestLevel = level; best = slot; }
        }
        return best;
    }
}
