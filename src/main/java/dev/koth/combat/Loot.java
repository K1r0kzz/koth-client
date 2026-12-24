package dev.koth.combat;

import dev.koth.module.KothRuntimeModules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Crystal Aura's "Loot Protect": keeps what a player drops at death from being blown up. A dropped item has 5 health in
 * vanilla, and every blast within reach takes at least 1 of it, even from behind a wall. In the open one crystal is enough.
 * Only what falls at a death counts: broken blocks lie everywhere in a crystal fight.
 *
 * <p>Some servers do not announce a death. A player seen without health counts too, and so does equipment that falls in one
 * tick at one place: nothing but a death (or a broken chest) does that.
 */
public final class Loot {
    /** Power of an end crystal and of a respawn anchor. */
    public static final double CRYSTAL = 6.0, ANCHOR = 5.0;
    private static final int ITEM_HEALTH = 5;
    /** Health an item has to keep. Others set off crystals too, and those are not counted here. */
    private static final int SPARE = 2;
    /** How long the loot of one death is kept safe, so that what nobody wants does not stop the crystals for ever. */
    private static final int PROTECT_TICKS = 400;
    /** How long after a death its items can still show up, and how far from it. */
    private static final int DROP_TICKS = 40, DROP_RANGE = 8;
    /** A death and its items belong together when no more than this lies between them: some servers drop them a bit later. */
    private static final int SAME_TICKS = 5;
    /** Until the first items are there the place itself counts, for this long at most. */
    private static final int PENDING_TICKS = 5;
    /** Items still fly at first: whatever covers them now may not a moment later. */
    private static final int FLYING_TICKS = 20;
    /** Without an announcement: this many pieces of equipment, this new, this close together and to you. */
    private static final int BURST_PIECES = 2, BURST_AGE = 3;
    private static final double BURST_SPREAD = 3.0, BURST_RANGE = 24.0;

    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private static final class Death {
        final Vec3d at;
        final int tick;
        boolean dropped;
        Death(Vec3d at, int tick) { this.at = at; this.tick = tick; }
    }

    private static final class Drop {
        final ItemEntity item;
        final int until;
        int health = ITEM_HEALTH;
        Drop(ItemEntity item, int until) { this.item = item; this.until = until; }
    }

    private record Blast(Vec3d center, double power) {}

    private static final List<Death> deaths = new ArrayList<>();
    private static final Map<Integer, Drop> drops = new HashMap<>();
    /** Players without health whose death is noted already. */
    private static final Set<Integer> dead = new HashSet<>();
    /** What was asked in this tick already: Crystal Aura and Anchor Aura look at the same places. */
    private static final Map<Blast, Boolean> answers = new HashMap<>();
    private static ClientWorld world;
    private static int checkedTick = -1;

    private Loot() {}

    public static boolean on() {
        return KothRuntimeModules.flag("Crystal Aura", "Loot Protect", false)
            && "Auto".equals(KothRuntimeModules.choice("Crystal Aura", "Mode", "Auto"));
    }

    /** A player died here; the server says so at the moment the items fall. */
    public static void died(LivingEntity entity) {
        if (entity instanceof PlayerEntity && entity != mc.player && mc.world != null) note(entity.getEntityPos(), tick());
    }

    /** The same death can show up in more than one way. */
    private static void note(Vec3d at, int tick) {
        for (Death death : deaths) if (Math.abs(death.tick - tick) <= SAME_TICKS && death.at.distanceTo(at) <= 4.0) return;
        deaths.add(new Death(at, tick));
    }

    /** Every tick, whatever the modules are doing: loot has to be seen when it falls. */
    public static void watch() {
        if (on() && mc.world != null && mc.player != null) update();
    }

    /**
     * Whether a blast here would destroy loot.
     *
     * @param air the block that explodes, or null
     */
    public static boolean threatened(Vec3d center, double power, BlockPos air) {
        if (!on() || mc.world == null) return false;
        update();
        if (deaths.isEmpty() && drops.isEmpty()) return false;
        return answers.computeIfAbsent(new Blast(center, power), blast -> hitsLoot(center, power, air));
    }

    /** You set one off here: what it took from the loot counts for the next one. */
    public static void blast(Vec3d center, double power, BlockPos air) {
        if (!on() || mc.world == null) return;
        update();
        for (Drop drop : drops.values()) drop.health = (int)(drop.health - damage(drop.item, center, power, air));
        answers.clear();
    }

    private static boolean hitsLoot(Vec3d center, double power, BlockPos air) {
        for (Death death : deaths) {
            if (!death.dropped && tick() - death.tick <= PENDING_TICKS && death.at.distanceTo(center) <= power * 2.0) return true;
        }
        for (Drop drop : drops.values()) {
            double damage = damage(drop.item, center, power, air);
            if (damage > 0.0 && (int)(drop.health - damage) < SPARE) return true;
        }
        return false;
    }

    /** Vanilla's explosion damage. Items have no armour. */
    private static double damage(ItemEntity item, Vec3d center, double power, BlockPos air) {
        double reach = power * 2.0;
        double distance = Math.sqrt(item.squaredDistanceTo(center)) / reach;
        if (distance > 1.0) return 0.0;
        double exposure = item.getItemAge() < FLYING_TICKS ? 1.0 : Damage.exposure(center, item, false, air, null, null);
        double impact = (1.0 - distance) * exposure;
        return (impact * impact + impact) / 2.0 * 7.0 * reach + 1.0;
    }

    private static int tick() { return mc.inGameHud.getTicks(); }

    /** Once per tick: finds the items of the last deaths and forgets those that are gone or have had their time. */
    private static void update() {
        int now = tick();
        if (world != mc.world) {
            world = mc.world;
            drops.clear();
            dead.clear();
            deaths.removeIf(death -> now - death.tick > 1);
            checkedTick = -1;
        }
        if (now == checkedTick) return;
        checkedTick = now;
        answers.clear();
        deaths.removeIf(death -> now - death.tick > DROP_TICKS || now < death.tick);
        findUnannounced(now);
        for (Death death : deaths) {
            int since = now - death.tick;
            Box around = Box.of(death.at, DROP_RANGE * 2.0, DROP_RANGE * 2.0, DROP_RANGE * 2.0);
            // They show up with the death, so they are about as old as it is.
            for (ItemEntity item : mc.world.getEntitiesByClass(ItemEntity.class, around, item -> Math.abs(item.getItemAge() - since) <= SAME_TICKS)) {
                if (rubble(item.getStack())) continue;
                death.dropped = true;
                if (!drops.containsKey(item.getId()) && item.getStack().takesDamageFrom(mc.world.getDamageSources().explosion(null))) {
                    drops.put(item.getId(), new Drop(item, death.tick + PROTECT_TICKS));
                }
            }
        }
        drops.values().removeIf(drop -> now > drop.until || drop.item.isRemoved() || !drop.item.isAlive());
    }

    /** Deaths the server said nothing about. */
    private static void findUnannounced(int now) {
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) continue;
            if (!player.isDead()) dead.remove(player.getId());
            else if (dead.add(player.getId())) note(player.getEntityPos(), now);
        }
        List<ItemEntity> pieces = mc.world.getEntitiesByClass(ItemEntity.class, mc.player.getBoundingBox().expand(BURST_RANGE),
            item -> item.getItemAge() <= BURST_AGE && !drops.containsKey(item.getId()) && equipment(item.getStack()));
        for (ItemEntity piece : pieces) {
            int together = 0;
            for (ItemEntity other : pieces) {
                if (Math.abs(other.getItemAge() - piece.getItemAge()) <= 1 && other.distanceTo(piece) <= BURST_SPREAD) together++;
            }
            if (together >= BURST_PIECES) note(piece.getEntityPos(), now - piece.getItemAge());
        }
    }

    /** What players carry and no broken block gives. */
    private static boolean equipment(ItemStack stack) {
        return stack.getMaxCount() == 1 || stack.isOf(Items.END_CRYSTAL) || stack.isOf(Items.ENDER_PEARL) || stack.isOf(Items.GOLDEN_APPLE)
            || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE) || stack.isOf(Items.EXPERIENCE_BOTTLE) || stack.isOf(Items.RESPAWN_ANCHOR);
    }

    /** What the blasts break out of the ground falls at the same moment, and is not worth stopping for. */
    private static boolean rubble(ItemStack stack) {
        return stack.isIn(ItemTags.DIRT) || stack.isIn(ItemTags.SAND) || stack.isIn(ItemTags.STONE_CRAFTING_MATERIALS) || stack.isIn(ItemTags.LEAVES)
            || stack.isIn(ItemTags.SAPLINGS) || stack.isIn(ItemTags.FLOWERS) || stack.isIn(ItemTags.TERRACOTTA) || stack.isOf(Items.GRAVEL)
            || stack.isOf(Items.FLINT) || stack.isOf(Items.NETHERRACK) || stack.isOf(Items.END_STONE) || stack.isOf(Items.SNOWBALL)
            || stack.isOf(Items.WHEAT_SEEDS) || stack.isOf(Items.STICK) || stack.isOf(Items.STONE) || stack.isOf(Items.SANDSTONE);
    }
}
