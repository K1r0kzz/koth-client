package dev.koth.combat;


import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;

/** Pvp CombatUtil + TargetManager + FriendManager (friends come from KOTH). */
public final class Targets {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    /** Players AntiBot has confirmed as real (TargetManager.a). */
    static final Set<PlayerEntity> verified = new HashSet<>();
    private static final Map<Entity, Boolean> cache = new IdentityHashMap<>();
    /** Set by the AntiBot port while it is on (TickEvent6 / PlayerEvent listeners). */
    static BotFilter botFilter;
    private Targets() {}

    public interface BotFilter {
        boolean filtering();
        boolean bot(PlayerEntity player);
    }

    public static void setBotFilter(BotFilter filter) { botFilter = filter; cache.clear(); }

    static void tick() { cache.clear(); verified.removeIf(player -> !player.isAlive()); }
    static void join() { verified.clear(); }
    public static void verify(PlayerEntity player) { verified.add(player); }
    public static Set<PlayerEntity> verified() { return verified; }

    public static boolean friend(Entity entity) {
        return Port.host != null && Port.host.friend(entity.getName().getString());
    }
    /** TargetManager.a_boolean_: not yourself and not filtered as a bot. */
    public static boolean valid(Entity entity) {
        if (entity == mc.player) return false;
        return cache.computeIfAbsent(entity, Targets::compute);
    }
    private static boolean compute(Entity entity) {
        if (!(entity instanceof PlayerEntity player)) return true;
        var filter = botFilter;
        if (filter == null || !filter.filtering()) return true;
        if (filter.bot(player)) return false;
        return verified.contains(player) && player.isAlive();
    }

    /** CombatUtil.a: a player, or a living entity whose name is on the tab list. */
    public static boolean playerLike(Entity entity) {
        if (entity instanceof PlayerEntity) return true;
        if (!(entity instanceof LivingEntity) || mc.getNetworkHandler() == null) return false;
        String name = entity.getName().getString();
        for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) if (entry.getProfile().name().equals(name)) return true;
        return false;
    }
    /** CombatUtil.a_class_1657: closest valid player. */
    public static PlayerEntity closestPlayer() {
        PlayerEntity best = null;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player.isAlive() && !player.equals(mc.player) && !friend(player) && valid(player)
                && (best == null || mc.player.squaredDistanceTo(player) < mc.player.squaredDistanceTo(best))) best = player;
        }
        return best;
    }
    /** CombatUtil.b: closest valid player inside an aim angle. */
    public static PlayerEntity closestPlayer(float fov) {
        PlayerEntity best = null;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player.isAlive() && !player.equals(mc.player) && !friend(player) && valid(player)
                && (best == null || mc.player.squaredDistanceTo(player) < mc.player.squaredDistanceTo(best))
                && !(Aim.distance(Aim.to(player.getEyePos())) > fov)) best = player;
        }
        return best;
    }
    /** CombatUtil.a_class_1297: closest attackable valid entity. */
    public static Entity closestEntity() {
        Entity best = null;
        for (Entity entity : mc.world.getEntities()) {
            if (entity.isAlive() && !entity.equals(mc.player) && !friend(entity) && entity.isAttackable() && valid(entity)
                && (best == null || mc.player.squaredDistanceTo(entity) < mc.player.squaredDistanceTo(best))) best = entity;
        }
        return best;
    }
    /** CombatUtil.b_boolean: the player is blocking with a shield that faces you. */
    public static boolean shielding(PlayerEntity player) {
        return (player.getMainHandStack().getItem() == Items.SHIELD
                || player.getOffHandStack().getItem() == Items.SHIELD && player.getMainHandStack().get(DataComponentTypes.FOOD) == null)
            && player.isUsingItem() && !behind(player);
    }
    private static boolean behind(PlayerEntity player) {
        if (mc.player == null || player == null) return false;
        Vec3d direction = mc.player.getEntityPos().subtract(player.getEntityPos()).normalize();
        float yaw = player.getYaw(), pitch = player.getPitch();
        Vec3d look = new Vec3d(-Math.sin(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch)), -Math.sin(Math.toRadians(pitch)),
            Math.cos(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch))).normalize();
        return look.dotProduct(direction) < 0.0;
    }
}
