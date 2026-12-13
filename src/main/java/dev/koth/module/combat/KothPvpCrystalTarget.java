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

import java.util.function.Predicate;
import net.minecraft.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;

/** CombatUtil nearest-player selection and AutoCrystal Damage Tick bookkeeping. */
public final class KothPvpCrystalTarget {
    private final KothPvpCrystalDamage damage = new KothPvpCrystalDamage();
    private PlayerEntity selected;

    public KothPvpCrystalEngine.Damage evaluate(MinecraftClient client, float remembered, boolean damageTick,
                                             Predicate<PlayerEntity> friend, Predicate<PlayerEntity> validTarget) {
        selected = null;
        double best = Double.POSITIVE_INFINITY;
        for (PlayerEntity player : client.world.getPlayers()) {
            if (!player.isAlive() || player == client.player || friend.test(player) || !validTarget.test(player)) continue;
            double dx = client.player.getX() - player.getX();
            double dy = client.player.getY() - player.getY();
            double dz = client.player.getZ() - player.getZ();
            double distance = dx * dx + dy * dy + dz * dz;
            if (selected == null || distance < best) { selected = player; best = distance; }
        }
        if (!damageTick || selected == null) return new KothPvpCrystalEngine.Damage(true, remembered);
        if (selected.hurtTime == 0) remembered = 0;
        Vec3d position = Vec3d.ZERO;
        if (client.crosshairTarget instanceof BlockHitResult block) position = block.getPos().add(0, 1, 0);
        else if (client.crosshairTarget instanceof EntityHitResult entity) position = position(entity.getEntity());
        float predicted = (float)damage.damage(client, selected, position);
        return new KothPvpCrystalEngine.Damage(!(predicted < remembered), remembered);
    }

    public float remember(MinecraftClient client, Entity crystal, float previous) {
        return selected == null ? previous : (float)damage.damage(client, selected, position(crystal));
    }

    private static Vec3d position(Entity entity) {
        return new Vec3d(entity.getX(), entity.getY(), entity.getZ());
    }
}
