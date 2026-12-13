package dev.koth.module.mace;

import dev.koth.combat.Inv;
import dev.koth.combat.Keys;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BundleS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.Hand;

/** Pvp PearlWindCharge: throws a pearl and, once teleported, a wind charge under your feet. */
public final class PearlWindCharge extends PortModule implements Rotation.Source {
    private boolean thrown, teleported;

    public PearlWindCharge() { super("Pearl Wind Charge"); }

    @Override public void onEnable() { Rotations.add(this); thrown = false; teleported = false; }
    @Override public void onDisable() { Rotations.remove(this); }

    @Override public Rotation rotation() {
        if (!thrown) {
            if (bool("Auto Swap") && !Inv.holding(Items.ENDER_PEARL)) {
                Integer slot = Inv.find(Items.ENDER_PEARL);
                if (slot == null) { toggle(); return null; }
                Inv.select(slot);
                return null;
            }
            if (Inv.holding(Items.ENDER_PEARL)) { Inv.use(Hand.MAIN_HAND); thrown = true; }
            return null;
        }
        if (teleported) {
            int slot = windChargeSlot();
            if (slot != -1) {
                float previous = mc.player.getPitch();
                mc.player.setPitch(90.0F);
                Inv.select(slot);
                Inv.use(Hand.MAIN_HAND);
                if (bool("Jump") && mc.player.isOnGround()) Keys.jump();
                mc.player.setPitch(previous);
                toggle();
                return new Rotation(mc.player.getYaw(), 90.0F);
            }
            toggle();
        }
        return null;
    }

    @Override public boolean onPacketIn(Packet<?> packet) {
        if (packet instanceof PlayerPositionLookS2CPacket) teleported = true;
        if (packet instanceof BundleS2CPacket bundle) {
            for (var inner : bundle.getPackets()) if (inner instanceof PlayerPositionLookS2CPacket) { teleported = true; break; }
        }
        return false;
    }

    private int windChargeSlot() {
        for (int slot = 0; slot <= 8; slot++) if (Inv.windCharge(mc.player.getInventory().getStack(slot))) return slot;
        return -1;
    }
}
