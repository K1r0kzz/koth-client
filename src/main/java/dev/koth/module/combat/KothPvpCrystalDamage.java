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

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.explosion.Explosion;

/** Pvp DamageUtil's default crystal path (no motion prediction or block substitution). */
public final class KothPvpCrystalDamage {
    private record Key(LivingEntity entity, double x, double y, double z) {}
    private final ConcurrentHashMap<Key, Double> cache = new ConcurrentHashMap<>();
    private long time = Long.MIN_VALUE;

    public double damage(MinecraftClient client, LivingEntity entity, Vec3d explosion) {
        long tick = client.world.getTime();
        if (tick != time) { cache.clear(); time = tick; }
        var key = new Key(entity, explosion.x, explosion.y, explosion.z);
        Double saved = cache.get(key);
        if (saved != null) return saved;
        double damage = calculate(client, entity, explosion);
        cache.put(key, damage);
        return damage;
    }

    private double calculate(MinecraftClient client, LivingEntity entity, Vec3d explosion) {
        if (entity instanceof PlayerEntity) {
            var entry = client.getNetworkHandler().getPlayerListEntry(entity.getUuid());
            if (entry != null && entry.getGameMode() != null && entry.getGameMode().name().equals("CREATIVE")) return 0;
        }
        var position = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
        if (position.distanceTo(explosion) > 12) return 0;
        double exposure = KothPvpCrystalGeometry.exposure(client.world, entity, explosion);
        double value = KothPvpCrystalExposure.rawDamage(point(position), point(explosion), exposure);
        value = KothPvpCrystalExposure.difficulty(value,
            KothPvpCrystalExposure.Difficulty.valueOf(client.world.getDifficulty().name()));
        return mitigate(client, entity, value, false);
    }

    public static double mitigate(MinecraftClient client, LivingEntity entity, double value, boolean resistanceFirst) {
        var source = client.world.getDamageSources().explosion((Explosion)null);
        var resistance = entity.removeStatusEffectInternal(StatusEffects.RESISTANCE);
        if (resistanceFirst) value = KothPvpCrystalExposure.resistance(value, resistance == null ? null : resistance.getAmplifier());
        value = DamageUtil.getDamageLeft(entity, (float)value, source, entity.getArmor(),
            (float)entity.getAttributeInstance(EntityAttributes.ARMOR_TOUGHNESS).getValue());
        if (!resistanceFirst) value = KothPvpCrystalExposure.resistance(value, resistance == null ? null : resistance.getAmplifier());
        // Preserve DamageUtil.j, including server-supplied damage type tags.
        if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return value < 0 ? 0 : value;
        int protection = 0;
        for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var stack = entity.getEquippedStack(slot);
            if (stack.isEmpty()) continue;
            boolean book = stack.isOf(Registries.ITEM.get(Identifier.of("minecraft:enchanted_book")));
            var enchantments = book ? stack.getOrDefault(DataComponentTypes.STORED_ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT) : stack.getEnchantments();
            for (var entry : enchantments.getEnchantmentEntries()) {
                if (entry.getKey().matchesKey(Enchantments.PROTECTION)) protection += entry.getIntValue();
                if (entry.getKey().matchesKey(Enchantments.FIRE_PROTECTION) && source.isIn(DamageTypeTags.IS_FIRE)) protection += 2 * entry.getIntValue();
                if (entry.getKey().matchesKey(Enchantments.BLAST_PROTECTION) && source.isIn(DamageTypeTags.IS_EXPLOSION)) protection += 2 * entry.getIntValue();
                if (entry.getKey().matchesKey(Enchantments.PROJECTILE_PROTECTION) && source.isIn(DamageTypeTags.IS_PROJECTILE)) protection += 2 * entry.getIntValue();
                if (entry.getKey().matchesKey(Enchantments.FEATHER_FALLING) && source.isIn(DamageTypeTags.IS_FALL)) protection += 3 * entry.getIntValue();
            }
        }
        value = DamageUtil.getInflictedDamage((float)value, protection);
        return value < 0 ? 0 : value;
    }

    private static KothPvpCrystalExposure.Point point(Vec3d vector) {
        return new KothPvpCrystalExposure.Point(vector.x, vector.y, vector.z);
    }
}

