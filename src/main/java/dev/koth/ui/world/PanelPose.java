package dev.koth.ui.world;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Where a world panel is and how you move it. Below each panel sits a grab bar: hold left click on it and the panel
 * follows your crosshair (the wheel pushes it away or pulls it closer while you hold it); the wheel on the bar
 * without holding makes the panel bigger or smaller.
 */
final class PanelPose {
    static final double BAR_WIDTH = .36, BAR_HEIGHT = .045, BAR_GAP = .07;
    /** The bar is easier to hit than it looks. */
    private static final double BAR_HIT_WIDTH = .62, BAR_HIT_HEIGHT = .17;
    private static final double MIN_SCALE = .4, MAX_SCALE = 2.5, MIN_DISTANCE = .8, MAX_DISTANCE = 10;

    Vec3d center = Vec3d.ZERO, right = new Vec3d(1, 0, 0), up = new Vec3d(0, 1, 0), normal = new Vec3d(0, 0, 1);
    /** Size at scale 1, in blocks. */
    double baseWidth = 1.6, baseHeight = 1;
    double scale = 1;

    boolean grabbing;
    private double grabDistance, grabX, grabY;

    double width() {
        return baseWidth * scale;
    }

    double height() {
        return baseHeight * scale;
    }

    /** Puts the panel {@code distance} blocks from the eye along a heading, facing back at the eye. */
    void place(Vec3d eye, double yawDegrees, double distance) {
        double radians = Math.toRadians(yawDegrees);
        Vec3d forward = new Vec3d(-Math.sin(radians), 0, Math.cos(radians));
        center = eye.add(forward.multiply(distance)).add(0, -0.08, 0);
        face(forward);
    }

    private void face(Vec3d forward) {
        Vec3d flat = new Vec3d(forward.x, 0, forward.z);
        if (flat.lengthSquared() < 1.0E-6) return;
        flat = flat.normalize();
        normal = flat.negate();
        up = new Vec3d(0, 1, 0);
        right = flat.crossProduct(up).normalize();
    }

    /** Where a ray meets the panel's plane, as {x, y} in blocks from the centre (y up), or null. */
    double[] local(Vec3d origin, Vec3d direction, double reach) {
        double facing = direction.dotProduct(normal);
        if (facing > -1.0E-4) return null;
        double distance = center.subtract(origin).dotProduct(normal) / facing;
        if (distance <= 0 || distance > reach) return null;
        Vec3d hit = origin.add(direction.multiply(distance)).subtract(center);
        return new double[] {hit.dotProduct(right), hit.dotProduct(up), distance};
    }

    /** The hit as picture fractions {u, v} (v down), or null outside the panel. */
    double[] uv(double[] local) {
        if (local == null) return null;
        double u = local[0] / width() + .5, v = .5 - local[1] / height();
        return u < 0 || u > 1 || v < 0 || v > 1 ? null : new double[] {u, v};
    }

    boolean overBar(double[] local, double barX, double barY) {
        return local != null && Math.abs(local[0] - barX) <= BAR_HIT_WIDTH * Math.max(.7, scale) / 2
            && Math.abs(local[1] - barY) <= BAR_HIT_HEIGHT / 2;
    }

    void startGrab(double[] local) {
        grabbing = true;
        grabDistance = local[2];
        grabX = local[0];
        grabY = local[1];
    }

    /** While held: the grabbed point stays under the crosshair, and the panel turns to face you. */
    void drag(Vec3d origin, Vec3d direction) {
        if (!grabbing) return;
        Vec3d target = origin.add(direction.multiply(grabDistance));
        face(target.subtract(origin));
        center = target.subtract(right.multiply(grabX)).subtract(up.multiply(grabY));
    }

    /** Wheel while holding: away (positive) or closer. */
    void push(double notches) {
        grabDistance = Math.clamp(grabDistance + notches * .25, MIN_DISTANCE, MAX_DISTANCE);
    }

    /** Wheel on the bar: bigger (positive) or smaller, around the centre. */
    void resize(double notches) {
        double before = scale;
        scale = Math.clamp(scale * Math.pow(1.08, notches), MIN_SCALE, MAX_SCALE);
        grabX *= scale / before;
        grabY *= scale / before;
    }

    // ---- drawing ----

    /** The grab bar: a pill under the panel (brighter while pointed at or held). */
    void drawBar(VertexConsumerProvider.Immediate immediate, MatrixStack.Entry entry, Vec3d camera, double barX, double barY,
                 boolean hover, float fade) {
        double barWidth = BAR_WIDTH * Math.max(.7, scale);
        int alpha = Math.round((grabbing ? 245 : hover ? 215 : 120) * fade);
        int shade = grabbing || hover ? 255 : 225;
        VertexConsumer buffer = immediate.getBuffer(PanelSurface.SHAPES);
        Vec3d origin = center.subtract(camera).add(right.multiply(barX)).add(up.multiply(barY));
        double radius = BAR_HEIGHT / 2, straight = barWidth / 2 - radius;
        int strips = 28;
        for (int i = 0; i < strips; i++) {
            double x0 = -barWidth / 2 + barWidth * i / strips, x1 = -barWidth / 2 + barWidth * (i + 1) / strips;
            double mid = Math.abs((x0 + x1) / 2), half = radius;
            if (mid > straight) {
                double d = Math.min(radius, mid - straight);
                half = Math.sqrt(Math.max(0, radius * radius - d * d));
            }
            vertex(buffer, entry, origin, x0, half, shade, alpha);
            vertex(buffer, entry, origin, x0, -half, shade, alpha);
            vertex(buffer, entry, origin, x1, -half, shade, alpha);
            vertex(buffer, entry, origin, x1, half, shade, alpha);
        }
        immediate.draw(PanelSurface.SHAPES);
    }

    private void vertex(VertexConsumer buffer, MatrixStack.Entry entry, Vec3d origin, double x, double y, int shade, int alpha) {
        Vec3d at = origin.add(right.multiply(x)).add(up.multiply(y));
        buffer.vertex(entry, (float)at.x, (float)at.y, (float)at.z).color(shade, shade, shade, alpha);
    }

    /**
     * A line of text lying on the panel's plane, centred at a point of the panel, with a dark plate behind it.
     * Returns its half width in blocks (for hit testing).
     */
    double drawText(MatrixStack matrices, VertexConsumerProvider.Immediate immediate, Vec3d camera, double x, double y,
                    String text, boolean hover, float size) {
        MinecraftClient client = MinecraftClient.getInstance();
        TextRenderer font = client.textRenderer;
        Vec3d at = center.subtract(camera).add(right.multiply(x)).add(up.multiply(y)).add(normal.multiply(.002));
        matrices.push();
        matrices.translate(at.x, at.y, at.z);
        Matrix4f basis = new Matrix4f().set(
            (float)right.x, (float)right.y, (float)right.z, 0,
            (float)up.x, (float)up.y, (float)up.z, 0,
            (float)normal.x, (float)normal.y, (float)normal.z, 0,
            0, 0, 0, 1);
        matrices.multiplyPositionMatrix(basis);
        matrices.scale(size, -size, size);
        Matrix4f pose = matrices.peek().getPositionMatrix();
        int width = font.getWidth(text);
        font.draw(text, -width / 2f, -4, hover ? 0xFFFFFFFF : 0xFFE6E6EA, false, pose, immediate,
            TextRenderer.TextLayerType.SEE_THROUGH, hover ? 0xE02E7D4F : 0xC0141418, LightmapTextureManager.MAX_LIGHT_COORDINATE);
        immediate.draw();
        matrices.pop();
        return (width / 2.0 + 2) * size;
    }
}
