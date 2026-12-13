package dev.koth.combat;


import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Pvp WorldUtil: rotation maths, smoothed aiming and look raycasts. */
public final class Aim {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private Aim() {}

    /** Wraps an angle to [-180, 180). */
    public static float wrap(float angle) {
        float value = angle % 360.0F;
        if (value >= 180.0F) value -= 360.0F;
        if (value < -180.0F) value += 360.0F;
        return value;
    }

    /** Rotation from the player's eyes to a point, continuous with the current rotation. */
    public static Rotation to(Vec3d point) { return to((float)point.x, (float)point.y, (float)point.z); }
    public static Rotation to(float x, float y, float z) { return from(mc.player, x, y, z); }
    public static Rotation from(Entity entity, Vec3d point) { return from(entity, (float)point.x, (float)point.y, (float)point.z); }
    public static Rotation from(Entity entity, float x, float y, float z) {
        Vec3d eyes = entity.getEyePos();
        double dx = x - eyes.x, dy = y - eyes.y, dz = z - eyes.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float)(-Math.toDegrees(Math.atan2(dy, horizontal)));
        return new Rotation(entity.getYaw() + wrap(yaw - entity.getYaw()), entity.getPitch() + wrap(pitch - entity.getPitch()));
    }

    /** Rotation from a base rotation towards a point, with the yaw step clamped (WorldUtil.e). */
    public static Rotation limited(Rotation base, Vec3d point, float maxStep) {
        Vec3d eyes = mc.player.getEyePos();
        double dx = point.x - eyes.x, dy = point.y - eyes.y, dz = point.z - eyes.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float)(-Math.toDegrees(Math.atan2(dy, horizontal)));
        float step = wrap(yaw - base.yaw);
        boolean clamped = Math.abs(step) > maxStep;
        step = MathHelper.clamp(step, -maxStep, maxStep);
        var result = new Rotation(base.yaw + step, base.pitch + wrap(pitch - base.pitch));
        result.flag = clamped;
        return result;
    }

    /** Tiny distance-scaled jitter (WorldUtil.d_RenderBatch). */
    public static Rotation jitter(Rotation rotation, Vec3d point) {
        double distance = mc.player.getEyePos().distanceTo(point);
        float amount = (float)MathHelper.clamp(0.18 / Math.max(distance, 1.0), 0.005, 0.15);
        float yaw = rand(-amount, amount), pitch = rand(-amount, amount);
        var result = new Rotation(rotation.yaw + yaw, MathHelper.clamp(rotation.pitch + pitch, -89.9F, 89.9F));
        result.flag = rotation.flag;
        return result;
    }

    /** Angular distance between the player's look and a rotation (WorldUtil.a). */
    public static float distance(Rotation rotation) {
        float yaw = Math.abs(Math.abs(rotation.yaw) - Math.abs(mc.player.getYaw()));
        float pitch = Math.abs(rotation.pitch - Math.abs(mc.player.getPitch()));
        return (float)Math.sqrt(yaw * yaw + pitch * pitch);
    }
    /** WorldUtil.f: whether two rotations are within an angle. */
    public static boolean within(Rotation a, Rotation b, float angle) {
        float yaw = Math.abs(Math.abs(b.yaw) - Math.abs(a.yaw));
        float pitch = Math.abs(b.pitch - Math.abs(a.pitch));
        return (float)Math.sqrt(yaw * yaw + pitch * pitch) <= angle;
    }

    /** Moves the camera a smoothed step towards a rotation (WorldUtil.c). Returns whether it is within 5 degrees. */
    public static boolean smooth(Rotation target, float smoothing, float offset, float divider) {
        float yaw = step(mc.player.getYaw(), target.yaw + offset, Port.frameFactor() * (1.1F - smoothing) * 7.0F / divider * rand(0.5F, 1.0F));
        float pitch = step(mc.player.getPitch(), target.pitch + offset / 2.0F, Port.frameFactor() * (1.1F - smoothing) * 7.0F / divider * rand(0.5F, 1.0F));
        look(new Rotation(yaw, pitch));
        return mc.player.getYaw() - 5.0F < target.yaw && mc.player.getYaw() + 5.0F > target.yaw
            && mc.player.getPitch() - 5.0F < target.pitch && mc.player.getPitch() + 5.0F > target.pitch;
    }
    /** Pitch-only variant (WorldUtil.d). Returns whether it is within 1 degree. */
    public static boolean smoothPitch(Rotation target, float smoothing, float offset, float divider) {
        float pitch = step(mc.player.getPitch(), target.pitch + offset / 2.0F, Port.frameFactor() * (1.1F - smoothing) * 7.0F / divider * rand(0.5F, 1.0F));
        look(new Rotation(mc.player.getYaw(), pitch));
        return mc.player.getPitch() - 1.0F < target.pitch && mc.player.getPitch() + 1.0F > target.pitch;
    }
    private static float step(float from, float to, float factor) { return from - (from - to) * Math.max(0.0F, Math.min(factor, 1.0F)); }

    public static void look(Rotation rotation) { mc.player.setYaw(rotation.yaw); mc.player.setPitch(rotation.pitch); }
    public static Rotation current() { return new Rotation(mc.player.getYaw(), mc.player.getPitch()); }

    /** Unit look vector of a rotation. */
    public static Vec3d vector(Rotation rotation) {
        float rad = (float)(Math.PI / 180.0), pi = (float)Math.PI;
        float cos = MathHelper.cos(-rotation.yaw * rad - pi), sin = MathHelper.sin(-rotation.yaw * rad - pi);
        float pitchCos = -MathHelper.cos(-rotation.pitch * rad), pitchSin = MathHelper.sin(-rotation.pitch * rad);
        return new Vec3d(sin * pitchCos, pitchSin, cos * pitchCos).normalize();
    }
    public static HitResult raycast(Rotation rotation) { return raycast(rotation, 6.0F); }
    public static HitResult raycast(Rotation rotation, float range) {
        Vec3d eyes = mc.player.getEyePos();
        return mc.world.raycast(new RaycastContext(eyes, vector(rotation).multiply(range).add(eyes),
            RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
    }

    public static float rand(float low, float high) { return Math.max(low, Math.min(high, low + PortModule.RANDOM.nextFloat() * (high - low))); }
    public static int rand(int low, int high) { return low + PortModule.RANDOM.nextInt(high - low + 1); }
}
