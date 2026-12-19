package dev.koth.addon.fx.module.impl.render;

import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * How the first-person hand moves on screen, for the aura: its smoothed velocity in screen heights per second (right and
 * up positive) and how lively it is. Holds no Minecraft classes. Every spring is solved exactly, so 30 and
 * 300 frames per second give the same curve, and a pause or a teleport cannot make it swing.
 */
final class HandAuraMotion {
    /** Half of the hand's field of view, which Minecraft keeps at 70 degrees whatever the player chose. */
    private static final double SCALE = 1 / Math.tan(Math.toRadians(35));
    private static final double VELOCITY_HALF_LIFE = 0.045, LONG_PAUSE = 0.25;
    private static final double TURN = Math.toRadians(1) * 0.71 * 0.55;

    private double vx, vy, ax, ay, energy, lastX = Double.NaN, lastY, bob, phase;
    private float lastYaw, lastPitch;

    float velocityX() { return (float)vx; }
    float velocityY() { return (float)vy; }
    float energy() { return (float)energy; }

    /**
     * @param speed  horizontal speed in blocks per tick while on the ground, otherwise 0
     * @param rise   vertical speed in blocks per tick
     */
    void step(double dt, float yaw, float pitch, float swing, float equip, double speed, double rise, boolean sprinting, boolean left) {
        if (dt <= 0) return;
        boolean fresh = dt > LONG_PAUSE || Double.isNaN(lastX);
        double turnX = wrap(yaw - lastYaw) / dt, turnY = (pitch - lastPitch) / dt;
        lastYaw = yaw;
        lastPitch = pitch;

        double amount = Math.min(speed * 0.45, 0.1);
        bob += (amount - bob) * (1 - Math.exp(-dt / 0.1));
        phase = (phase + dt * (sprinting ? 3.4 : 2.6)) % 2;
        Vector4f tip = tip(swing, equip, left);
        double x = tip.x + Math.sin(phase * Math.PI) * bob * 0.5, y = tip.y - Math.abs(Math.cos(phase * Math.PI) * bob);
        double depth = Math.max(-tip.z, 0.2), screenX = 0.5 * SCALE * x / depth, screenY = 0.5 * SCALE * y / depth;

        if (fresh) {
            vx = vy = ax = ay = energy = 0;
        } else {
            double goalX = (screenX - lastX) / dt + limit(turnX, 900) * TURN;
            double goalY = (screenY - lastY) / dt - limit(turnY, 900) * TURN - limit(rise, 1.5) * 0.45;
            // critically damped: never overshoots by itself, however far the goal jumps
            double stiff = 2 * Math.log(2) / VELOCITY_HALF_LIFE, fade = Math.exp(-stiff * dt);
            double jx = vx - goalX, kx = ax + jx * stiff, jy = vy - goalY, ky = ay + jy * stiff;
            vx = fade * (jx + kx * dt) + goalX;
            ax = fade * (ax - kx * stiff * dt);
            vy = fade * (jy + ky * dt) + goalY;
            ay = fade * (ay - ky * stiff * dt);
            double goal = Math.min(1, Math.hypot(vx, vy) * 0.6 + (sprinting && speed > 0.05 ? 0.35 : 0) + (swing > 0 ? 0.6 : 0));
            energy += (goal - energy) * (1 - Math.exp(-dt / (goal > energy ? 0.05 : 0.22)));
        }
        lastX = screenX;
        lastY = screenY;
    }

    /** The upper half of a held tool, moved as vanilla's HeldItemRenderer moves it. */
    private static Vector4f tip(float swing, float equip, boolean left) {
        double root = Math.sqrt(swing) * Math.PI;
        float side = left ? -1 : 1, f = (float)Math.sin(swing * swing * Math.PI), g = (float)Math.sin(root);
        return new Matrix4f()
            .translate(side * -0.4f * g, 0.2f * (float)Math.sin(root * 2), -0.2f * (float)Math.sin(swing * Math.PI))
            .translate(side * 0.56f, -0.52f - equip * 0.6f, -0.72f)
            .rotateY((float)Math.toRadians(side * (45 - f * 20))).rotateZ((float)Math.toRadians(side * g * -20)).rotateX((float)Math.toRadians(g * -80)).rotateY((float)Math.toRadians(side * -45))
            .translate(side * 1.13f / 16, 3.2f / 16, 1.13f / 16).rotateY((float)Math.toRadians(side * -90)).rotateZ((float)Math.toRadians(side * 25)).scale(0.68f)
            .transform(new Vector4f(side * 0.12f, 0.12f, 0, 1));
    }

    private static double limit(double value, double most) { return most * Math.tanh(value / most); }

    private static double wrap(double degrees) { return degrees - 360 * Math.rint(degrees / 360); }
}
