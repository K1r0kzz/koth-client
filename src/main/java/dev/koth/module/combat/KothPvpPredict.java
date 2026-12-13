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

import java.util.HashSet;
import net.minecraft.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;

/** PredictDoubleHand from the supplied OpenPvp source, including the Pearl packet path. */
public final class KothPvpPredict extends KothPvpCombatModule {
    private final KothPvpThreats threats = new KothPvpThreats();
    private long evaluatedWorldTime = Long.MIN_VALUE;
    public KothPvpPredict(KothSettings settings,KothCatalog.Entry entry) { super(settings,entry); }
    private boolean paused() {
        return selected("Pause","Auto Crystal") && KothRuntimeModules.enabled("Auto Crystal")
            || selected("Pause","Auto Hit Crystal") && KothPvpCombat.crystalSequenceActive();
    }
    @Override public void outbound(Packet<?> packet) {
        if (!paused() && selected("Triggers","Pearl") && packet instanceof PlayerInteractItemC2SPacket
            && KothPvpInventory.held(client,"ender_pearl") && !KothPvpInventory.held(client,"totem_of_undying")) {
            int slot = KothPvpInventory.find(client,"totem_of_undying");
            if (slot != -1) KothPvpInventory.select(client,slot);
        }
    }
    @Override public void frame() {
        if (paused() || !delayReady() || client.currentScreen != null || !client.isWindowFocused()) return;
        long time = client.world.getTime(); if (time == evaluatedWorldTime) return; evaluatedWorldTime = time;
        if (KothPvpInventory.held(client,"totem_of_undying")) return;
        int slot = KothPvpInventory.find(client,"totem_of_undying"); if (slot == -1) return;
        PlayerEntity opponent = null; double closest = Double.POSITIVE_INFINITY;
        for (var player : client.world.getPlayers()) {
            if (!player.isAlive() || player == client.player
                || KothRuntimeModules.friends().stream().anyMatch(name -> name.equalsIgnoreCase(player.getName().getString()))
                || !KothPvpCrystalEvents.targets.valid(player)) continue;
            double dx = player.getX()-client.player.getX(),dy=player.getY()-client.player.getY(),dz=player.getZ()-client.player.getZ();
            double distance = dx*dx+dy*dy+dz*dz; if (opponent == null || distance < closest) { opponent=player;closest=distance; }
        }
        if (opponent == null || client.player.distanceTo(opponent) > 10F) return;
        if (selected("Pause","Shield") && KothPvpInventory.held(client,"shield") && client.player.isUsingItem()) return;
        float health = client.player.getHealth()+client.player.getAbsorptionAmount();
        var triggers = new HashSet<String>(); for (var value : value("Triggers").getAsJsonArray()) triggers.add(value.getAsString());
        if (threats.predict(client,opponent,triggers,number("Sensitivity")).lethal(health)) { swap(slot); return; }
        var stack = opponent.getMainHandStack();
        if (selected("Triggers","Sword Pop") && (KothPvpInventory.sword(stack) || stack.getItem() instanceof AxeItem) && health < 1) swap(slot);
    }
    private void swap(int slot) {
        if (client.player.isUsingItem()) return;
        KothPvpInventory.select(client,slot); reroll("Re-swap Delay");
    }
}
