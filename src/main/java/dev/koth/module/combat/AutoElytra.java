package dev.koth.module.combat;

import dev.koth.combat.Inv;
import dev.koth.combat.Keys;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import java.util.List;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;

/**
 * Pvp AutoElytra: swaps your chestplate for an elytra, takes off with a firework, and after Fly Time (or when
 * you switch it off) puts the chestplate back. Firework on Space fires a rocket each time you press space while gliding.
 */
public final class AutoElytra extends PortModule {
    private final Range delay = range("Delay"), spaceCooldown = range("Space Cooldown");
    private final Timer step = new Timer(), flying = new Timer(), space = new Timer();
    private boolean takingOff, unequipPhase, landed, silent;
    private int stage, fireworkSlot = -1, chestSlot = -1;
    /** Auto Elytra is running its sequence (Pvp AutoElytra.u). */
    public static boolean running;

    public AutoElytra() { super("Auto Elytra"); }

    @Override public void onEnable() {
        if (unequipPhase) return;
        takingOff = false;
        stage = 0;
        step.reset();
        delay.reroll();
        flying.reset();
        fireworkSlot = chestSlot = -1;
        landed = false;
        running = true;
        silent = false;
    }

    @Override public void onDisable() {
        if (!bool("Auto Disable")) {
            if (unequipPhase) { unequipPhase = false; return; }
            unequipPhase = true;
            toggle();
        }
        if (!unequipPhase && mc.player.getEquippedStack(EquipmentSlot.CHEST).getItem() == Items.ELYTRA) unequipPhase = true;
        running = false;
    }

    private void next() { step.reset(); delay.reroll(); }

    @Override public void onTick() {
        if (!mc.isWindowFocused() || mc.currentScreen != null && !(mc.currentScreen instanceof InventoryScreen)) return;
        if (mc.player.isOnGround() && !unequipPhase) {
            if (bool("Auto Jump") && stage == 0) Keys.jump();
            takingOff = false;
            flying.reset();
            landed = true;
            if (stage >= 3) return;
        }
        if (!step.passed(delay) || !(landed || !bool("Require Land"))) return;
        List<Integer> elytras = Inv.all(Items.ELYTRA, true), rockets = Inv.all(Items.FIREWORK_ROCKET, true);
        boolean wearing = false;
        if (stage == 0 && mc.player.getEquippedStack(EquipmentSlot.CHEST).getItem() == Items.ELYTRA) { stage = 1; wearing = true; }
        if (stage < 2) {
            if (!wearing && elytras.isEmpty()) { toggle(); return; }
            if (bool("Firework") && rockets.isEmpty()) { toggle(); return; }
            int elytra = wearing ? 0 : elytras.getFirst(), rocket = !bool("Firework") ? 0 : rockets.getFirst();
            silent = bool("Silent Inventory") || elytra < 9 && rocket < 9;
        }
        if (stage == 8 && mc.player.getEquippedStack(EquipmentSlot.CHEST).getItem() != Items.ELYTRA) { toggle(); return; }
        int sync = mc.player.currentScreenHandler.syncId;
        switch (stage) {
            case 0, 5 -> { if (!silent) mc.setScreen(new InventoryScreen(mc.player)); next(); stage++; }
            case 1 -> {
                if (mc.currentScreen == null && !silent) { stage = 0; return; }
                if (!elytras.isEmpty()) {
                    int elytra = elytras.getFirst();
                    if (elytra < 9) Inv.select(elytra);
                    else {
                        mc.interactionManager.clickSlot(sync, elytra, 0, SlotActionType.PICKUP, mc.player);
                        mc.interactionManager.clickSlot(sync, 6, 0, SlotActionType.PICKUP, mc.player);
                        mc.interactionManager.clickSlot(sync, elytra, 0, SlotActionType.PICKUP, mc.player);
                    }
                    chestSlot = elytra;
                } else {
                    var chest = Inv.all(Items.NETHERITE_CHESTPLATE, true);
                    if (chest.isEmpty()) chest = Inv.all(Items.DIAMOND_CHESTPLATE, true);
                    if (!chest.isEmpty()) chestSlot = chest.getFirst();
                }
                if (bool("Firework")) {
                    int rocket = rockets.getFirst();
                    if (rocket < 9) { if (!elytras.isEmpty() && elytras.getFirst() > 9) Inv.select(rocket); }
                    else mc.interactionManager.clickSlot(sync, rocket, Inv.selected(), SlotActionType.SWAP, mc.player);
                    fireworkSlot = rocket;
                }
                stage++;
                next();
            }
            case 2, 7 -> { mc.setScreen(null); stage++; next(); }
            case 3 -> {
                if (mc.currentScreen != null) return;
                if (mc.player.getEquippedStack(EquipmentSlot.CHEST).getItem() != Items.ELYTRA) {
                    if (mc.player.getMainHandStack().isOf(Items.ELYTRA)) Inv.use(Hand.MAIN_HAND);
                    next();
                    return;
                }
                if (mc.player.isOnGround()) return;
                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.START_FALL_FLYING));
                mc.player.startGliding();
                takingOff = true;
                flying.reset();
                stage++;
                next();
            }
            case 4 -> {
                if (bool("Firework")) {
                    if (!mc.player.getMainHandStack().isOf(Items.FIREWORK_ROCKET)) {
                        if (rockets.isEmpty()) return;
                        Inv.select(rockets.getFirst());
                        next();
                        return;
                    }
                    Inv.use(Hand.MAIN_HAND);
                    next();
                }
                stage++;
            }
            case 6 -> {
                if (mc.currentScreen == null && !silent) { stage = 5; return; }
                if (bool("Firework")) {
                    if (fireworkSlot < 9) Inv.select(fireworkSlot);
                    else mc.interactionManager.clickSlot(sync, fireworkSlot, Inv.selected(), SlotActionType.SWAP, mc.player);
                    next();
                }
                stage++;
            }
            case 8 -> {
                if (bool("Auto Disable")) { if (!flying.passed(num("Fly Time"))) return; }
                else if (!unequipPhase) return;
                if (!silent) mc.setScreen(new InventoryScreen(mc.player));
                next();
                stage++;
            }
            case 9 -> {
                if (mc.currentScreen == null && !silent) { stage = 8; return; }
                if (chestSlot == -1) {
                    var empty = Inv.all(Items.AIR, false);
                    if (empty.isEmpty()) { stage++; next(); return; }
                    chestSlot = empty.getFirst();
                }
                if (chestSlot < 9) { Inv.select(chestSlot); Inv.use(Hand.MAIN_HAND); }
                else {
                    mc.interactionManager.clickSlot(sync, chestSlot, 0, SlotActionType.PICKUP, mc.player);
                    mc.interactionManager.clickSlot(sync, 6, 0, SlotActionType.PICKUP, mc.player);
                    mc.interactionManager.clickSlot(sync, chestSlot, 0, SlotActionType.PICKUP, mc.player);
                }
                stage++;
                next();
            }
            case 10 -> { mc.setScreen(null); if (mc.currentScreen == null) toggle(); }
            default -> {}
        }
    }

    @Override public boolean onPacketOut(Packet<?> packet) {
        return takingOff && packet instanceof ClientCommandC2SPacket command && command.getMode() == ClientCommandC2SPacket.Mode.START_FALL_FLYING;
    }

    @Override public void onKey(int key, int action) {
        if (!bool("Firework on Space") || action != 1 || key != 32 || mc.currentScreen != null || !mc.isWindowFocused()) return;
        if (!mc.player.isGliding() || running && !(stage >= 4 && stage <= 8)) return;
        if (!space.passed(spaceCooldown) || Rotations.actedThisTick()) return;
        if (Inv.holding(Items.FIREWORK_ROCKET)) {
            Inv.use(Hand.MAIN_HAND);
            space.reset();
            spaceCooldown.reroll();
            return;
        }
        boolean[] used = {false};
        Inv.withItem(Items.FIREWORK_ROCKET, () -> {
            if (mc.player.getMainHandStack().isOf(Items.FIREWORK_ROCKET)) { Inv.use(Hand.MAIN_HAND); used[0] = true; }
        }, true);
        if (used[0]) { space.reset(); spaceCooldown.reroll(); }
    }
}
