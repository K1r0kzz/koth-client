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

import net.minecraft.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Uses the rotation that the vanilla movement sender actually consumed. No packets are emitted here. */
public final class KothCrystalMovement {
    private static ClientWorld world;
    private static ClientPlayerEntity player;
    private static float yaw, pitch;
    private KothCrystalMovement() {}

    public static void capture() {
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) { world = null; player = null; return; }
        player = client.player;
        world = client.world;
        yaw = player.getYaw();
        pitch = player.getPitch();
    }
    public static float yaw(Object ignored) { return yaw; }
    public static float pitch(Object ignored) { return pitch; }
    public static Vec3d sentLook(Object ignored) {
        var client = MinecraftClient.getInstance();
        if (player == null || player != client.player || world == null || world != client.world)
            return Vec3d.ZERO;
        return Vec3d.fromPolar(pitch, yaw);
    }

    public static boolean canHit(Entity target) {
        var client = MinecraftClient.getInstance();
        if (player == null || player != client.player || world == null || world != client.world
            || target == null || !target.isAlive() || client.currentScreen != null) return false;
        var eye = player.getEyePos();
        var delta = Vec3d.fromPolar(pitch, yaw).multiply(3);
        var end = eye.add(delta);
        // Do not enlarge the crystal hitbox to manufacture a valid intersection.
        if (target.getBoundingBox().raycast(eye, end).isEmpty()) return false;
        var block = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.valueOf("OUTLINE"),
            RaycastContext.FluidHandling.valueOf("NONE"), player));
        double distance = Math.min(9, eye.squaredDistanceTo(block.getPos()));
        var picked = ProjectileUtil.raycast(player, eye, end, player.getBoundingBox().stretch(delta).expand(1),
            entity -> !entity.isSpectator() && entity.canHit(), distance);
        return picked != null && picked.getEntity() == target;
    }
}
