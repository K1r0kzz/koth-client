package dev.koth.combat;


import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** World drawing for the ports (Pvp RenderState box/outline/circle), done by KOTH's 3D batch. */
public final class Render3D {
    private Render3D() {}

    public static void box(Box box, int fill, int outline) {
        if (Port.host != null) Port.host.box(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, fill, outline);
    }
    public static void line(Vec3d from, Vec3d to, int color, float width) {
        if (Port.host != null) Port.host.line(from.x, from.y, from.z, to.x, to.y, to.z, color, width);
    }
    /**
     * chat-v4 BufferedRenderPrimitives.drawCylinderSides: open cylinder from y to y + height, opaque colour at the
     * bottom fading to alpha 0 at the top, one gradient quad per segment.
     */
    public static void cylinder(double worldX, double worldY, double worldZ, float segments, float radius, float height, int color) {
        if (Port.host == null) return;
        double bottomY = worldY;
        double topY = worldY + height;
        int transparentColor = color & 0xFFFFFF;
        int opaqueColor = color;
        double previousX = 0.0;
        double previousZ = 0.0;
        boolean hasPreviousPoint = false;
        for (int segmentIndex = 0; segmentIndex <= segments; segmentIndex++) {
            float angle = (float)((Math.PI * 2) * segmentIndex / segments);
            double currentX = (float)(radius * Math.cos(angle)) + worldX;
            double currentZ = (float)(radius * Math.sin(angle)) + worldZ;
            if (!hasPreviousPoint) {
                hasPreviousPoint = true;
            } else {
                // RenderBatchBuilder.addGradientQuad vertex order: v2, v1 (start colour), v3, v4 (end colour)
                Port.host.quad(previousX, topY, previousZ, transparentColor, currentX, topY, currentZ, transparentColor,
                    previousX, bottomY, previousZ, opaqueColor, currentX, bottomY, currentZ, opaqueColor);
            }
            previousX = currentX;
            previousZ = currentZ;
        }
    }
    /** Flat ring on the ground made of line segments (RenderState.d: inner and outer colour across the radius). */
    public static void ring(Vec3d center, float radius, int inner, int outer) {
        int segments = 48;
        Vec3d previous = null;
        for (int i = 0; i <= segments; i++) {
            double angle = Math.PI * 2.0 * i / segments;
            Vec3d point = center.add(Math.cos(angle) * radius, 0.02, Math.sin(angle) * radius);
            if (previous != null) {
                line(previous, point, outer, 2.0F);
                Vec3d innerFrom = center.add((previous.x - center.x) * 0.5, 0.02, (previous.z - center.z) * 0.5);
                Vec3d innerTo = center.add((point.x - center.x) * 0.5, 0.02, (point.z - center.z) * 0.5);
                line(innerFrom, innerTo, inner, 1.5F);
            }
            previous = point;
        }
    }
    /**
     * Pvp MatrixStack world-to-screen: scaled-GUI x/y of a world point, z = depth in [0,1), or null when it is
     * behind the camera.
     */
    public static Vec3d toScreen(Vec3d point, float tickDelta) {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        var camera = mc.gameRenderer.getCamera();
        float fov = ((dev.koth.mixin.GameRendererAccessor)mc.gameRenderer).koth$getFov(camera, tickDelta, true);
        org.joml.Matrix4f projection = mc.gameRenderer.getBasicProjectionMatrix(fov);
        Vec3d relative = point.subtract(camera.getCameraPos());
        org.joml.Vector3f view = new org.joml.Vector3f((float)relative.x, (float)relative.y, (float)relative.z)
            .rotate(camera.getRotation().conjugate(new org.joml.Quaternionf()));
        org.joml.Vector4f clip = new org.joml.Vector4f(view, 1.0F).mul(projection);
        if (clip.w <= 0.0F) return null;
        float nx = clip.x / clip.w, ny = clip.y / clip.w, nz = clip.z / clip.w;
        double width = mc.getWindow().getScaledWidth(), height = mc.getWindow().getScaledHeight();
        return new Vec3d((nx * 0.5 + 0.5) * width, (1.0 - (ny * 0.5 + 0.5)) * height, nz * 0.5 + 0.5);
    }
    /** ARGB with the alpha multiplied (MathHelper4.b). */
    public static int alpha(int color, float factor) {
        int a = Math.round(((color >>> 24) & 255) * Math.max(0.0F, Math.min(1.0F, factor)));
        return (a << 24) | (color & 0xFFFFFF);
    }
}
