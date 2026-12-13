package dev.koth.module.mace;

import dev.koth.combat.Inv;
import dev.koth.combat.Keys;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import dev.koth.combat.World;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/** Pvp ElytraWindCharge: equips an elytra, takes off and boosts with wind charges thrown straight down. */
public final class ElytraWindCharge extends PortModule implements Rotation.Source {
    private final Timer glideTimer = new Timer(), chargeTimer = new Timer();
    private boolean equipping;
    private int backSlot = -1;

    public ElytraWindCharge() { super("Elytra Wind Charge"); }

    @Override public void onEnable() { Rotations.add(this); }
    @Override public void onDisable() {
        Rotations.remove(this);
        Keys.release(mc.options.jumpKey);
    }

    @Override public boolean onUseKey() {
        if (!equipping && (Inv.holding(Items.NETHERITE_CHESTPLATE) || Inv.holding(Items.DIAMOND_CHESTPLATE))) toggle();
        return false;
    }

    @Override public Rotation rotation() {
        if (mc.currentScreen != null || !mc.isWindowFocused()) return null;
        equipping = false;
        if (backSlot != -1) { Inv.select(backSlot); backSlot = -1; return null; }
        if (mc.player.getEquippedStack(EquipmentSlot.CHEST).getItem() != Items.ELYTRA) {
            if (Inv.holding(Items.ELYTRA)) { equipping = true; Inv.use(Hand.MAIN_HAND); }
            else { Integer slot = Inv.find(Items.ELYTRA); if (slot != null) Inv.select(slot); }
            return null;
        }
        if (mc.player.isOnGround()) { mc.options.jumpKey.setPressed(true); return null; }
        mc.options.jumpKey.setPressed(false);
        if (!mc.player.isGliding()) {
            if (!mc.player.isOnGround() && glideTimer.passed(400.0F)) {
                mc.player.startGliding();
                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.START_FALL_FLYING));
                mc.options.jumpKey.setPressed(true);
                glideTimer.reset();
            }
            return null;
        }
        if (!chargeTimer.passed(400.0F)) return null;
        Vec3d velocity = mc.player.getVelocity();
        double yaw = Math.toRadians(mc.player.getYaw());
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0.0, Math.cos(yaw)).normalize();
        float speed = Math.max(0.0F, Math.min(1.0F, (float)(velocity.x * forward.x + velocity.z * forward.z)));
        float maxHeight = 1.2F - (1.2F - 0.4F) * speed;
        if (World.heightAboveGround(mc.player) > maxHeight) return null;
        float pitch = 87.0F + RANDOM.nextFloat() * 3.0F;
        int slot = windChargeSlot();
        if (slot == -1) return null;
        backSlot = Inv.selected();
        Inv.withSlot(slot, () -> {
            float previous = mc.player.getPitch();
            mc.player.setPitch(pitch);
            Inv.use(Hand.MAIN_HAND);
            mc.player.setPitch(previous);
        }, false);
        chargeTimer.reset();
        return new Rotation(mc.player.getYaw(), pitch);
    }

    private int windChargeSlot() {
        for (int slot = 0; slot <= 8; slot++) if (mc.player.getInventory().getStack(slot).getItem().equals(Items.WIND_CHARGE)) return slot;
        return -1;
    }
}
