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

/** Default (no prediction/block substitutions) path of Pvp DamageUtil.a/b/c/o/p. */
public final class KothPvpCrystalExposure {
    public record Point(double x, double y, double z) {}
    public record Bounds(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {}
    public interface CollisionRay { boolean misses(Point from, Point explosion); }
    private KothPvpCrystalExposure() {}

    public static double exposure(Bounds box, Point explosion, CollisionRay ray) {
        double sx = 1 / ((box.maxX - box.minX) * 2 + 1);
        double sy = 1 / ((box.maxY - box.minY) * 2 + 1);
        double sz = 1 / ((box.maxZ - box.minZ) * 2 + 1);
        double ox = (1 - Math.floor(1 / sx) * sx) / 2;
        double oz = (1 - Math.floor(1 / sz) * sz) / 2;
        if (!(sx >= 0 && sy >= 0 && sz >= 0)) return 0;
        int visible = 0, total = 0;
        for (double x = 0; x <= 1; x += sx) {
            for (double y = 0; y <= 1; y += sy) {
                for (double z = 0; z <= 1; z += sz) {
                    var sample = new Point(box.minX + x * (box.maxX - box.minX) + ox,
                        box.minY + y * (box.maxY - box.minY),
                        box.minZ + z * (box.maxZ - box.minZ) + oz);
                    if (ray.misses(sample, explosion)) visible++;
                    total++;
                }
            }
        }
        return (double)visible / total;
    }

    public static double rawDamage(Point entityPosition, Point explosion, double exposure) {
        double dx = entityPosition.x - explosion.x, dy = entityPosition.y - explosion.y, dz = entityPosition.z - explosion.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance > 12) return 0;
        double impact = (1 - distance / 12) * exposure;
        return (impact * impact + impact) / 2 * 7 * 12 + 1;
    }

    public enum Difficulty { PEACEFUL, EASY, NORMAL, HARD }
    public static double difficulty(double damage, Difficulty difficulty) {
        return switch (difficulty) {
            case PEACEFUL -> 0;
            case EASY -> Math.min(damage / 2 + 1, damage);
            case NORMAL -> damage;
            case HARD -> damage * 3 / 2;
        };
    }

    public static double resistance(double damage, Integer amplifier) {
        double reduced = amplifier == null ? damage : damage * (1 - (amplifier + 1) * .2);
        return reduced < 0 ? 0 : reduced;
    }
}
