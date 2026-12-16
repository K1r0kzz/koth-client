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
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Geometry from OpenPvp AutoCrystal/WorldUtil, separate from the old KOTH guard. */
public final class KothPvpCrystalGeometry {
    private KothPvpCrystalGeometry() {}

    public static double exposure(ClientWorld world, Entity entity, Vec3d explosion) {
        var box = entity.getBoundingBox();
        var bounds = new KothPvpCrystalExposure.Bounds(box.minX, box.minY, box.minZ,
            box.maxX, box.maxY, box.maxZ);
        var center = new KothPvpCrystalExposure.Point(explosion.x, explosion.y, explosion.z);
        return KothPvpCrystalExposure.exposure(bounds, center, (from, to) -> {
            var hit = world.raycast(new RaycastContext(new Vec3d(from.x(), from.y(), from.z()),
                new Vec3d(to.x(), to.y(), to.z()), RaycastContext.ShapeType.valueOf("COLLIDER"),
                RaycastContext.FluidHandling.valueOf("NONE"), entity));
            return hit.getType().name().equals("MISS");
        });
    }

    /** The pitch towards the box's nearest point that hits it at this yaw, or NaN. */
    public static float headBobPitch(net.minecraft.util.math.Box box, Vec3d eye, float yaw, float cameraPitch) {
        double dx = Math.max(box.minX - eye.x, Math.max(0, eye.x - box.maxX));
        double dy = Math.max(box.minY - eye.y, Math.max(0, eye.y - box.maxY));
        double dz = Math.max(box.minZ - eye.z, Math.max(0, eye.z - box.maxZ));
        if (Math.sqrt(dx * dx + dy * dy + dz * dz) > 2.7F) return Float.NaN;
        double x = Math.clamp(eye.x, box.minX, box.maxX);
        double y = Math.clamp(eye.y, box.minY, box.maxY);
        double z = Math.clamp(eye.z, box.minZ, box.maxZ);
        var closest = new Vec3d(x, y, z);
        var center = new Vec3d((box.minX + box.maxX) / 2,
            (box.minY + box.maxY) / 2, (box.minZ + box.maxZ) / 2);
        if (closest.equals(eye)) closest = center;
        var aim = closest.add(center.subtract(closest).multiply(.3));
        // WorldUtil accepts float coordinates before calculating relative angles.
        double ax = (float)aim.x - eye.x;
        double ay = (float)aim.y - eye.y;
        double az = (float)aim.z - eye.z;
        float target = (float)-Math.toDegrees(Math.atan2(ay, Math.sqrt(ax * ax + az * az)));
        float pitch = Math.clamp(cameraPitch + wrap(target - cameraPitch), -89.9F, 89.9F);
        return rayHits(box, eye, yaw, pitch) ? pitch : Float.NaN;
    }

    public static boolean deferredRayHits(Entity entity, Vec3d eye, float yaw, float pitch) {
        return rayHits(entity.getBoundingBox(), eye, yaw, pitch);
    }

    private static boolean rayHits(net.minecraft.util.math.Box box, Vec3d eye, float yaw, float pitch) {
        if (box.expand(.1).contains(eye)) return true;
        var hit = box.expand(.1).raycast(eye,
            eye.add(Vec3d.fromPolar(pitch, yaw).multiply(3)));
        return hit.isPresent() && eye.distanceTo(hit.get()) <= 2.9;
    }

    public static KothPvpCrystalEngine.Aimed<Entity> headBob(
        Iterable<Entity> entities, BlockPos base, Vec3d eye,
        float yaw, float cameraPitch, Predicate<EndCrystalEntity> pauseOnKill) {
        Vec3d above = base.up().toCenterPos();
        for (Entity entity : entities) {
            if (!(entity instanceof EndCrystalEntity crystal)) continue;
            var position = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
            if (position.distanceTo(above) >= 1) continue;
            var box = entity.getBoundingBox();
            float pitch = headBobPitch(box, eye, yaw, cameraPitch);
            if (!Float.isFinite(pitch) || pauseOnKill.test(crystal)) continue;
            return new KothPvpCrystalEngine.Aimed<>(entity, pitch);
        }
        return null;
    }

    private static float wrap(float angle) {
        float result = angle % 360;
        if (result >= 180) result -= 360;
        if (result < -180) result += 360;
        return result;
    }
}
