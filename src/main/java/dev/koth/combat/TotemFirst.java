package dev.koth.combat;

import dev.koth.engine.categories.combat.AutoInventoryTotem;
import dev.koth.module.combat.AutoTotem;
import net.minecraft.client.MinecraftClient;

/**
 * A totem on its way into your hands goes before any crystal or anchor. Crystal Aura and Anchor Aura ask here first, and
 * leave the hotbar alone for that tick: a click of theirs would hold the totem back or change the slot under it, and a hand
 * swap after a hit or a placement in the same tick is out of order (Grim PacketOrderG).
 */
public final class TotemFirst {
    /** A totem that takes longer than this is stuck, and nobody waits for it any more. */
    private static final int MAX_WAIT_TICKS = 20;
    private static int lastAge = -1, since;

    private TotemFirst() {}

    public static boolean needsHands() {
        var player = MinecraftClient.getInstance().player;
        if (player == null || !AutoInventoryTotem.needsHands() && !AutoTotem.needsHands()) return false;
        int age = player.age;
        if (lastAge < 0 || age < lastAge || age - lastAge > 1) since = age;
        lastAge = age;
        return age - since < MAX_WAIT_TICKS;
    }
}
