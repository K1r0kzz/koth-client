package dev.koth.module.combat;

import dev.koth.combat.PortModule;
import dev.koth.combat.Targets;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityPositionS2CPacket;
import net.minecraft.world.GameMode;

/**
 * Pvp AntiBot: every targeting module ignores players flagged as bots (bad UUID, missing from the tab list,
 * zero ping) and, with Packet, players the server has not moved enough times yet.
 */
public final class AntiBot extends PortModule implements Targets.BotFilter {
    private static final UUID EMPTY = new UUID(0L, 0L);
    private final Map<PlayerEntity, Integer> moves = new IdentityHashMap<>();

    public AntiBot() { super("Anti Bot"); }

    @Override public void onEnable() { Targets.setBotFilter(this); }
    @Override public void onDisable() { Targets.setBotFilter(null); moves.clear(); }
    @Override public void onJoin() { moves.clear(); }
    @Override public void onTick() { if (!moves.isEmpty()) moves.keySet().removeIf(player -> !player.isAlive()); }

    @Override public boolean onPacketIn(Packet<?> packet) {
        if (!multi("Mode", "Packet") || !(packet instanceof EntityPositionS2CPacket position)) return false;
        mc.execute(() -> {
            if (mc.world == null) return;
            if (!(mc.world.getEntityById(position.entityId()) instanceof PlayerEntity player) || Targets.verified().contains(player)) return;
            int count = moves.getOrDefault(player, 0) + 1;
            if (count >= integer("Validation Threshold")) { Targets.verify(player); moves.remove(player); }
            else moves.put(player, count);
        });
        return false;
    }

    @Override public boolean filtering() { return true; }

    @Override public boolean bot(PlayerEntity player) {
        UUID id = player.getUuid();
        if (multi("Mode", "UUID") && (id.equals(EMPTY) || id.version() != 4)) return true;
        var entry = mc.getNetworkHandler() != null ? mc.getNetworkHandler().getPlayerListEntry(id) : null;
        if (multi("Mode", "TabList") && player.age * 50L >= integer("Tab-List Grace") && entry == null) return true;
        if (multi("Mode", "Ping") && entry != null) {
            GameMode mode = entry.getGameMode();
            boolean playing = mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE;
            return playing && entry.getLatency() == 0 && player.age * 50L >= integer("Ping Grace");
        }
        return false;
    }
}
