package dev.koth.render;

import dev.koth.data.CameraMatrices;
import dev.koth.type.GlPrimitive;
import dev.koth.world.MeshBuilder;
import java.awt.Color;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector4f;

public class ShapeRenderer {
    public static AtomicReference drawQueue = new AtomicReference();
    private static final ThreadLocal SCRATCH_MATRIX = ThreadLocal.withInitial(Matrix4f::new);
    private static final Matrix4f TEMP_MATRIX = new Matrix4f();
    private static final ThreadLocal SCRATCH_VECTOR = ThreadLocal.withInitial(Vector3d::new);
    private static final float[] UNIT_100_COS = new float[101];
    private static final float[] UNIT_100_SIN = new float[101];
    private static final float[] UNIT_64_COS = new float[65];
    private static final float[] UNIT_64_SIN = new float[65];
    private static final int[] GLOW_RING_100_INDICES = new int[1800];

    static {
        for (int i = 0; i <= 100; i++) {
            double a = (Math.PI * 2.0 * i) / 100.0;
            UNIT_100_COS[i] = (float) Math.cos(a);
            UNIT_100_SIN[i] = (float) Math.sin(a);
        }
        for (int i = 0; i <= 64; i++) {
            double a = (Math.PI * 2.0 * i) / 64.0;
            UNIT_64_COS[i] = (float) Math.cos(a);
            UNIT_64_SIN[i] = (float) Math.sin(a);
        }
        int p = 0;
        for (int seg = 0; seg < 100; seg++) {
            int base = seg * 4;
            int nextBase = ((seg + 1) % 101) * 4;
            GLOW_RING_100_INDICES[p++] = base;
            GLOW_RING_100_INDICES[p++] = base + 1;
            GLOW_RING_100_INDICES[p++] = nextBase + 1;
            GLOW_RING_100_INDICES[p++] = nextBase + 1;
            GLOW_RING_100_INDICES[p++] = nextBase;
            GLOW_RING_100_INDICES[p++] = base;

            GLOW_RING_100_INDICES[p++] = base + 1;
            GLOW_RING_100_INDICES[p++] = base + 2;
            GLOW_RING_100_INDICES[p++] = nextBase + 2;
            GLOW_RING_100_INDICES[p++] = nextBase + 2;
            GLOW_RING_100_INDICES[p++] = nextBase + 1;
            GLOW_RING_100_INDICES[p++] = base + 1;

            GLOW_RING_100_INDICES[p++] = base + 2;
            GLOW_RING_100_INDICES[p++] = base + 3;
            GLOW_RING_100_INDICES[p++] = nextBase + 3;
            GLOW_RING_100_INDICES[p++] = nextBase + 3;
            GLOW_RING_100_INDICES[p++] = nextBase + 2;
            GLOW_RING_100_INDICES[p++] = base + 2;
        }
    }

    public static void initDrawQueue() {
        if (drawQueue.get() == null) {
            drawQueue.compareAndSet(null, new DrawCommandQueue());
        }
    }

    public static DrawCommandQueue getDrawQueue() {
        DrawCommandQueue queue = (DrawCommandQueue)drawQueue.get();
        if (queue == null) {
            initDrawQueue();
            queue = (DrawCommandQueue)drawQueue.get();
        }

        return queue;
    }

    public static void flushDrawQueue() {
        getDrawQueue().flush(Render2D.currentContext);
    }

    public static void drawPath(CameraMatrices context, BufferSource buffers, ArrayList points, Color color) {
        if (!points.isEmpty()) {
            MappedMeshBuilder builder = buffers.getBuffer(DrawPipelines.LINES_NO_DEPTH);
            int abgr = toAbgr(color);
            builder.beginShape();
            Vector3d relative = (Vector3d)SCRATCH_VECTOR.get();

            for (Vec3d point : (Iterable<Vec3d>)(points)) {
                RenderCore.toCameraRelative(context, point.x, point.y, point.z, relative);
                builder.appendPosition((float)relative.x, (float)relative.y, (float)relative.z).appendInt(abgr);
            }

            builder.generateIndices(GlPrimitive.DEBUG_LINE_STRIP).clearBaseVertex();
        }
    }

    public static void drawDisc(CameraMatrices context, BufferSource buffers, float x, float y, float z, float radius, Color centerColor, Color edgeColor) {
        Vector3d center = RenderCore.toCameraRelative(context, x, y, z, (Vector3d)SCRATCH_VECTOR.get());
        MappedMeshBuilder builder = buffers.getBuffer(DrawPipelines.TRIANGLES_NO_DEPTH);
        float cx = (float)center.x;
        float cy = (float)center.y;
        float cz = (float)center.z;
        int centerAbgr = toAbgr(centerColor);
        int edgeAbgr = toAbgr(edgeColor);
        builder.beginShape();
        builder.appendPosition(cx, cy, cz).appendInt(centerAbgr);

        for (int i = 0; i <= 100; i++) {
            builder.appendPosition(cx + radius * UNIT_100_COS[i], cy, cz + radius * UNIT_100_SIN[i]).appendInt(edgeAbgr);
        }

        builder.generateIndices(GlPrimitive.TRIANGLES_FAN).clearBaseVertex();
    }

    public static void drawDisc(CameraMatrices context, BufferSource buffers, Matrix4f matrix, float x, float y, float z, float radius, Color centerColor, Color edgeColor) {
        Vector3d center = RenderCore.toCameraRelative(context, x, y, z, (Vector3d)SCRATCH_VECTOR.get());
        MappedMeshBuilder builder = buffers.getBuffer(DrawPipelines.TRIANGLES_NO_DEPTH);
        float cx = (float)center.x;
        float cy = (float)center.y;
        float cz = (float)center.z;
        int centerAbgr = toAbgr(centerColor);
        int edgeAbgr = toAbgr(edgeColor);
        builder.beginShape();
        builder.appendTransformedPosition(matrix, cx, cy, cz).appendInt(centerAbgr);

        for (int i = 0; i <= 100; i++) {
            builder.appendTransformedPosition(matrix, cx + radius * UNIT_100_COS[i], cy, cz + radius * UNIT_100_SIN[i]).appendInt(edgeAbgr);
        }

        builder.generateIndices(GlPrimitive.TRIANGLES_FAN).clearBaseVertex();
    }

    public static void drawGlowDisc3D(CameraMatrices context, BufferSource buffers, float x, float y, float z, float radius, Color centerColor, Color edgeColor, boolean depthTest) {
        Vector3d center = RenderCore.toCameraRelative(context, x, y, z, (Vector3d)SCRATCH_VECTOR.get());
        MappedMeshBuilder builder = buffers.getBuffer(depthTest ? DrawPipelines.TRIANGLES_ADDITIVE_DEPTH : DrawPipelines.TRIANGLES_ADDITIVE_NO_DEPTH);
        float cx = (float)center.x;
        float cy = (float)center.y;
        float cz = (float)center.z;
        int centerAbgr = toAbgr(centerColor);
        int edgeAbgr = toAbgr(edgeColor);
        builder.beginShape();
        builder.appendPosition(cx, cy, cz).appendInt(centerAbgr);

        for (int i = 0; i <= 64; i++) {
            builder.appendPosition(cx + radius * UNIT_64_COS[i], cy, cz + radius * UNIT_64_SIN[i]).appendInt(edgeAbgr);
        }

        builder.generateIndices(GlPrimitive.TRIANGLES_FAN).clearBaseVertex();
    }

    public static void drawGlowRing(CameraMatrices context, BufferSource buffers, float x, float y, float z, float radius, float thickness, float glowWidth, Color color, Color glowColor) {
        drawGlowRing(context, buffers, x, y, z, radius, thickness, glowWidth, color, glowColor, true);
    }

    public static void drawGlowRing(CameraMatrices context, BufferSource buffers, float x, float y, float z, float radius, float thickness, float glowWidth, Color color, Color glowColor, boolean depthTest) {
        Vector3d center = RenderCore.toCameraRelative(context, x, y, z, (Vector3d)SCRATCH_VECTOR.get());
        MappedMeshBuilder builder = buffers.getBuffer(depthTest ? DrawPipelines.TRIANGLES_ADDITIVE_DEPTH : DrawPipelines.TRIANGLES_ADDITIVE_NO_DEPTH);
        float cx = (float)center.x;
        float cy = (float)center.y;
        float cz = (float)center.z;
        int abgr = toAbgr(color);
        int glowAbgr = toAbgr(glowColor) & 16777215;
        float halfT = thickness * 0.5F;
        float rOuterGlow = radius + halfT + glowWidth;
        float rOuter = radius + halfT;
        float rInner = radius - halfT;
        float rInnerGlow = radius - halfT - glowWidth;
        builder.beginShape();

        for (int i = 0; i <= 100; i++) {
            float cos = UNIT_100_COS[i];
            float sin = UNIT_100_SIN[i];
            builder.appendPosition(cx + rOuterGlow * cos, cy, cz + rOuterGlow * sin).appendInt(glowAbgr);
            builder.appendPosition(cx + rOuter * cos, cy, cz + rOuter * sin).appendInt(abgr);
            builder.appendPosition(cx + rInner * cos, cy, cz + rInner * sin).appendInt(abgr);
            builder.appendPosition(cx + rInnerGlow * cos, cy, cz + rInnerGlow * sin).appendInt(glowAbgr);
        }

        builder.appendIndices(GLOW_RING_100_INDICES);
        builder.clearBaseVertex();
    }

    public static void drawBoxOutline(CameraMatrices context, BufferSource buffers, float minX, float minY, float minZ, float maxX, float maxY, float maxZ, Color color) {
        Vector3d v = (Vector3d)SCRATCH_VECTOR.get();
        RenderCore.toCameraRelative(context, minX, minY, minZ, v);
        float x1 = (float)v.x, y1 = (float)v.y, z1 = (float)v.z;
        RenderCore.toCameraRelative(context, maxX, maxY, maxZ, v);
        float x2 = (float)v.x, y2 = (float)v.y, z2 = (float)v.z;
        MappedMeshBuilder builder = buffers.getBuffer(DrawPipelines.LINES_NO_DEPTH);
        int abgr = toAbgr(color);
        builder.beginShape();
        builder.appendPosition(x1, y1, z1).appendInt(abgr)
            .appendPosition(x1, y1, z2).appendInt(abgr)
            .appendPosition(x2, y1, z2).appendInt(abgr)
            .appendPosition(x2, y1, z1).appendInt(abgr)
            .appendPosition(x1, y1, z1).appendInt(abgr)
            .appendPosition(x1, y2, z1).appendInt(abgr)
            .appendPosition(x1, y2, z2).appendInt(abgr)
            .appendPosition(x1, y1, z2).appendInt(abgr)
            .appendPosition(x2, y1, z2).appendInt(abgr)
            .appendPosition(x2, y2, z2).appendInt(abgr)
            .appendPosition(x1, y2, z2).appendInt(abgr)
            .appendPosition(x2, y2, z2).appendInt(abgr)
            .appendPosition(x2, y2, z1).appendInt(abgr)
            .appendPosition(x2, y1, z1).appendInt(abgr)
            .appendPosition(x2, y2, z1).appendInt(abgr)
            .appendPosition(x1, y2, z1).appendInt(abgr)
            .generateIndices(GlPrimitive.DEBUG_LINE_STRIP).clearBaseVertex();
    }

    public static void drawFilledBox(CameraMatrices context, BufferSource buffers, float minX, float minY, float minZ, float maxX, float maxY, float maxZ, Color color) {
        drawFilledBox(context, buffers, minX, minY, minZ, maxX, maxY, maxZ, color, false);
    }

    public static void drawFilledBox(CameraMatrices context, BufferSource buffers, float minX, float minY, float minZ, float maxX, float maxY, float maxZ, Color color, boolean depthTest) {
        Vector3d v = (Vector3d)SCRATCH_VECTOR.get();
        RenderCore.toCameraRelative(context, minX, minY, minZ, v);
        float x1 = (float)v.x, y1 = (float)v.y, z1 = (float)v.z;
        RenderCore.toCameraRelative(context, maxX, maxY, maxZ, v);
        float x2 = (float)v.x, y2 = (float)v.y, z2 = (float)v.z;
        MappedMeshBuilder builder = buffers.getBuffer(depthTest ? DrawPipelines.TRIANGLES_DOUBLE_DEPTH : DrawPipelines.TRIANGLES_NO_DEPTH);
        int abgr = toAbgr(color);
        builder.beginShape();
        builder.appendPosition(x1, y2, z1).appendInt(abgr).appendPosition(x1, y2, z2).appendInt(abgr).appendPosition(x2, y2, z2).appendInt(abgr).appendPosition(x2, y2, z1).appendInt(abgr)
            .appendPosition(x1, y1, z1).appendInt(abgr).appendPosition(x2, y1, z1).appendInt(abgr).appendPosition(x2, y1, z2).appendInt(abgr).appendPosition(x1, y1, z2).appendInt(abgr)
            .appendPosition(x1, y1, z2).appendInt(abgr).appendPosition(x2, y1, z2).appendInt(abgr).appendPosition(x2, y2, z2).appendInt(abgr).appendPosition(x1, y2, z2).appendInt(abgr)
            .appendPosition(x1, y1, z1).appendInt(abgr).appendPosition(x1, y2, z1).appendInt(abgr).appendPosition(x2, y2, z1).appendInt(abgr).appendPosition(x2, y1, z1).appendInt(abgr)
            .appendPosition(x1, y1, z1).appendInt(abgr).appendPosition(x1, y1, z2).appendInt(abgr).appendPosition(x1, y2, z2).appendInt(abgr).appendPosition(x1, y2, z1).appendInt(abgr)
            .appendPosition(x2, y1, z1).appendInt(abgr).appendPosition(x2, y2, z1).appendInt(abgr).appendPosition(x2, y2, z2).appendInt(abgr).appendPosition(x2, y1, z2).appendInt(abgr)
            .generateIndices(GlPrimitive.QUADS).clearBaseVertex();
    }

    public static void drawLine3D(CameraMatrices context, BufferSource buffers, double x1, double y1, double z1, double x2, double y2, double z2, Color c1, Color c2, boolean depthTest) {
        Vector3d v = (Vector3d)SCRATCH_VECTOR.get();
        RenderCore.toCameraRelative(context, x1, y1, z1, v);
        float ax = (float)v.x, ay = (float)v.y, az = (float)v.z;
        RenderCore.toCameraRelative(context, x2, y2, z2, v);
        float bx = (float)v.x, by = (float)v.y, bz = (float)v.z;
        MappedMeshBuilder builder = buffers.getBuffer(depthTest ? DrawPipelines.LINES_DEPTH : DrawPipelines.LINES_NO_DEPTH);
        builder.beginShape();
        builder.appendPosition(ax, ay, az).appendInt(toAbgr(c1))
            .appendPosition(bx, by, bz).appendInt(toAbgr(c2))
            .generateIndices(GlPrimitive.DEBUG_LINE_STRIP).clearBaseVertex();
    }

    public static void drawTri3D(CameraMatrices context, BufferSource buffers, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, Color c1, Color c2, Color c3, boolean depthTest) {
        Vector3d v = (Vector3d)SCRATCH_VECTOR.get();
        RenderCore.toCameraRelative(context, x1, y1, z1, v);
        float ax = (float)v.x, ay = (float)v.y, az = (float)v.z;
        RenderCore.toCameraRelative(context, x2, y2, z2, v);
        float bx = (float)v.x, by = (float)v.y, bz = (float)v.z;
        RenderCore.toCameraRelative(context, x3, y3, z3, v);
        float cx = (float)v.x, cy = (float)v.y, cz = (float)v.z;
        MappedMeshBuilder builder = buffers.getBuffer(depthTest ? DrawPipelines.TRIANGLES_DOUBLE_DEPTH : DrawPipelines.TRIANGLES_NO_DEPTH);
        builder.beginShape();
        builder.appendPosition(ax, ay, az).appendInt(toAbgr(c1))
            .appendPosition(bx, by, bz).appendInt(toAbgr(c2))
            .appendPosition(cx, cy, cz).appendInt(toAbgr(c3))
            .generateIndices(GlPrimitive.TRIANGLES).clearBaseVertex();
    }

    public static void drawQuad3D(CameraMatrices context, BufferSource buffers, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, double x4, double y4, double z4, Color c1, Color c2, Color c3, Color c4, boolean depthTest) {
        Vector3d v = (Vector3d)SCRATCH_VECTOR.get();
        RenderCore.toCameraRelative(context, x1, y1, z1, v);
        float ax = (float)v.x, ay = (float)v.y, az = (float)v.z;
        RenderCore.toCameraRelative(context, x2, y2, z2, v);
        float bx = (float)v.x, by = (float)v.y, bz = (float)v.z;
        RenderCore.toCameraRelative(context, x3, y3, z3, v);
        float cx = (float)v.x, cy = (float)v.y, cz = (float)v.z;
        RenderCore.toCameraRelative(context, x4, y4, z4, v);
        float dx = (float)v.x, dy = (float)v.y, dz = (float)v.z;
        MappedMeshBuilder builder = buffers.getBuffer(depthTest ? DrawPipelines.TRIANGLES_TRANSLUCENT_DEPTH : DrawPipelines.TRIANGLES_NO_DEPTH);
        builder.beginShape();
        builder.appendPosition(ax, ay, az).appendInt(toAbgr(c1))
            .appendPosition(bx, by, bz).appendInt(toAbgr(c2))
            .appendPosition(cx, cy, cz).appendInt(toAbgr(c3))
            .appendPosition(dx, dy, dz).appendInt(toAbgr(c4))
            .generateIndices(GlPrimitive.QUADS).clearBaseVertex();
    }

    public static void drawSolidQuad3D(CameraMatrices context, BufferSource buffers, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, double x4, double y4, double z4, Color c1, Color c2, Color c3, Color c4, boolean depthTest) {
        Vector3d v = (Vector3d)SCRATCH_VECTOR.get();
        RenderCore.toCameraRelative(context, x1, y1, z1, v);
        float ax = (float)v.x, ay = (float)v.y, az = (float)v.z;
        RenderCore.toCameraRelative(context, x2, y2, z2, v);
        float bx = (float)v.x, by = (float)v.y, bz = (float)v.z;
        RenderCore.toCameraRelative(context, x3, y3, z3, v);
        float cx = (float)v.x, cy = (float)v.y, cz = (float)v.z;
        RenderCore.toCameraRelative(context, x4, y4, z4, v);
        float dx = (float)v.x, dy = (float)v.y, dz = (float)v.z;
        MappedMeshBuilder builder = buffers.getBuffer(depthTest ? DrawPipelines.TRIANGLES_DOUBLE_DEPTH : DrawPipelines.TRIANGLES_NO_DEPTH);
        builder.beginShape();
        builder.appendPosition(ax, ay, az).appendInt(toAbgr(c1))
            .appendPosition(bx, by, bz).appendInt(toAbgr(c2))
            .appendPosition(cx, cy, cz).appendInt(toAbgr(c3))
            .appendPosition(dx, dy, dz).appendInt(toAbgr(c4))
            .generateIndices(GlPrimitive.QUADS).clearBaseVertex();
    }

    public static void drawGlowQuad3D(CameraMatrices context, BufferSource buffers, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, double x4, double y4, double z4, Color c1, Color c2, Color c3, Color c4, boolean depthTest) {
        drawGlowQuad3DAbgr(context, buffers, x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4, toAbgr(c1), toAbgr(c2), toAbgr(c3), toAbgr(c4), depthTest);
    }

    public static void drawGlowQuad3DAbgr(CameraMatrices context, BufferSource buffers, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, double x4, double y4, double z4, int abgr1, int abgr2, int abgr3, int abgr4, boolean depthTest) {
        Vec3d cam = context.camera().getCameraPos();
        float ax = (float)(x1 - cam.x), ay = (float)(y1 - cam.y), az = (float)(z1 - cam.z);
        float bx = (float)(x2 - cam.x), by = (float)(y2 - cam.y), bz = (float)(z2 - cam.z);
        float cx = (float)(x3 - cam.x), cy = (float)(y3 - cam.y), cz = (float)(z3 - cam.z);
        float dx = (float)(x4 - cam.x), dy = (float)(y4 - cam.y), dz = (float)(z4 - cam.z);
        MappedMeshBuilder builder = buffers.getBuffer(depthTest ? DrawPipelines.TRIANGLES_ADDITIVE_DEPTH : DrawPipelines.TRIANGLES_ADDITIVE_NO_DEPTH);
        builder.beginShape();
        builder.appendPosition(ax, ay, az).appendInt(abgr1)
            .appendPosition(bx, by, bz).appendInt(abgr2)
            .appendPosition(cx, cy, cz).appendInt(abgr3)
            .appendPosition(dx, dy, dz).appendInt(abgr4)
            .generateIndices(GlPrimitive.QUADS).clearBaseVertex();
    }

    public static void drawGlowTri3D(CameraMatrices context, BufferSource buffers, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, Color c1, Color c2, Color c3, boolean depthTest) {
        Vec3d cam = context.camera().getCameraPos();
        float ax = (float)(x1 - cam.x), ay = (float)(y1 - cam.y), az = (float)(z1 - cam.z);
        float bx = (float)(x2 - cam.x), by = (float)(y2 - cam.y), bz = (float)(z2 - cam.z);
        float cx = (float)(x3 - cam.x), cy = (float)(y3 - cam.y), cz = (float)(z3 - cam.z);
        MappedMeshBuilder builder = buffers.getBuffer(depthTest ? DrawPipelines.TRIANGLES_ADDITIVE_DEPTH : DrawPipelines.TRIANGLES_ADDITIVE_NO_DEPTH);
        builder.beginShape();
        builder.appendPosition(ax, ay, az).appendInt(toAbgr(c1))
            .appendPosition(bx, by, bz).appendInt(toAbgr(c2))
            .appendPosition(cx, cy, cz).appendInt(toAbgr(c3))
            .generateIndices(GlPrimitive.TRIANGLES).clearBaseVertex();
    }

    public static void drawGlowLine3D(CameraMatrices context, BufferSource buffers, double x1, double y1, double z1, double x2, double y2, double z2, Color c1, Color c2, boolean depthTest) {
        Vec3d cam = context.camera().getCameraPos();
        float ax = (float)(x1 - cam.x), ay = (float)(y1 - cam.y), az = (float)(z1 - cam.z);
        float bx = (float)(x2 - cam.x), by = (float)(y2 - cam.y), bz = (float)(z2 - cam.z);
        MappedMeshBuilder builder = buffers.getBuffer(depthTest ? DrawPipelines.LINES_ADDITIVE_DEPTH : DrawPipelines.LINES_ADDITIVE_NO_DEPTH);
        builder.beginShape();
        builder.appendPosition(ax, ay, az).appendInt(toAbgr(c1))
            .appendPosition(bx, by, bz).appendInt(toAbgr(c2))
            .generateIndices(GlPrimitive.DEBUG_LINE_STRIP).clearBaseVertex();
    }

    public static void drawTriangle(Matrix4f matrix, float x1, float y1, float x2, float y2, float x3, float y3, int argb) {
        getDrawQueue().enqueue(new CallbackDrawCommand(DrawPipelines.TRIANGLES_DEPTH_TESTED, (depth, builder) -> {
            int abgr = argbToAbgr(argb);
            ((dev.koth.world.MeshBuilder)builder).beginShape().putTransformedVertex(matrix, x1, y1, ((java.lang.Float)depth)).putColor(abgr).putTransformedVertex(matrix, x2, y2, ((java.lang.Float)depth)).putColor(abgr).putTransformedVertex(matrix, x3, y3, ((java.lang.Float)depth)).putColor(abgr).generateIndices(GlPrimitive.TRIANGLES).resetBaseVertex();
        }));
    }

    public static void drawRect(Matrix4f matrix, float x1, float y1, float x2, float y2, Color color) {
        drawRectArgb(matrix, x1, y1, x2, y2, color.getRGB());
    }

    public static void drawRectArgb(Matrix4f matrix, float x1, float y1, float x2, float y2, int argb) {
        getDrawQueue().enqueue(new CallbackDrawCommand(DrawPipelines.TRIANGLES_DEPTH_TESTED, (depth, builder) -> {
            int abgr = argbToAbgr(argb);
            ((dev.koth.world.MeshBuilder)builder).beginShape().putTransformedVertex(matrix, x1, y2, ((java.lang.Float)depth)).putColor(abgr).putTransformedVertex(matrix, x2, y2, ((java.lang.Float)depth)).putColor(abgr).putTransformedVertex(matrix, x2, y1, ((java.lang.Float)depth)).putColor(abgr).putTransformedVertex(matrix, x1, y1, ((java.lang.Float)depth)).putColor(abgr).generateIndices(GlPrimitive.QUADS).resetBaseVertex();
        }));
    }

    public static void drawRoundedRect(Matrix4f matrix, float x1, float y1, float x2, float y2, Color color, Vector4f radii) {
        getDrawQueue()
            .enqueue(
                new CallbackDrawCommand(
                        DrawPipelines.getRoundedRect(radii),
                        (depth, builder) -> {
                            int abgr = argbToAbgr(color.getRGB());
                            float width = x2 - x1;
                            float height = y2 - y1;
                            ((dev.koth.world.MeshBuilder)builder).beginShape()
                                .putTransformedVertex(matrix, x1, y2, ((java.lang.Float)depth))
                                .putFloat2(0.0F, 0.0F).putFloat2(width, height).putColor(abgr)
                                .putTransformedVertex(matrix, x2, y2, ((java.lang.Float)depth))
                                .putFloat2(width, 0.0F).putFloat2(width, height).putColor(abgr)
                                .putTransformedVertex(matrix, x2, y1, ((java.lang.Float)depth))
                                .putFloat2(width, height).putFloat2(width, height).putColor(abgr)
                                .putTransformedVertex(matrix, x1, y1, ((java.lang.Float)depth))
                                .putFloat2(0.0F, height).putFloat2(width, height).putColor(abgr)
                                .generateIndices(GlPrimitive.QUADS).resetBaseVertex();
                        }
                    )
            );
    }

    public static void drawGradientRoundedRect(Matrix4f matrix, float x1, float y1, float x2, float y2, Color bottomLeft, Color bottomRight, Color topRight, Color topLeft, Vector4f radii) {
        getDrawQueue()
            .enqueue(
                new CallbackDrawCommand(
                        DrawPipelines.getRoundedRect(radii),
                        (depth, builder) -> {
                            int bottomLeftAbgr = toAbgr(bottomLeft);
                            int bottomRightAbgr = toAbgr(bottomRight);
                            int topRightAbgr = toAbgr(topRight);
                            int topLeftAbgr = toAbgr(topLeft);
                            float width = x2 - x1;
                            float height = y2 - y1;
                            ((dev.koth.world.MeshBuilder)builder).beginShape()
                                .putTransformedVertex(matrix, x1, y2, ((java.lang.Float)depth))
                                .putFloat2(0.0F, 0.0F).putFloat2(width, height).putColor(bottomLeftAbgr)
                                .putTransformedVertex(matrix, x2, y2, ((java.lang.Float)depth))
                                .putFloat2(width, 0.0F).putFloat2(width, height).putColor(bottomRightAbgr)
                                .putTransformedVertex(matrix, x2, y1, ((java.lang.Float)depth))
                                .putFloat2(width, height).putFloat2(width, height).putColor(topRightAbgr)
                                .putTransformedVertex(matrix, x1, y1, ((java.lang.Float)depth))
                                .putFloat2(0.0F, height).putFloat2(width, height).putColor(topLeftAbgr)
                                .generateIndices(GlPrimitive.QUADS).resetBaseVertex();
                        }
                    )
            );
    }

    public static void drawCircle(Matrix4f matrix, float centerX, float centerY, float radius, int argb) {
        getDrawQueue().enqueue(new CallbackDrawCommand(DrawPipelines.TRIANGLES_DEPTH_TESTED, (depth, builder) -> {
            int abgr = argbToAbgr(argb);
            ((dev.koth.world.MeshBuilder)builder).beginShape();
            ((dev.koth.world.MeshBuilder)builder).putTransformedVertex(matrix, centerX, centerY, ((java.lang.Float)depth)).putColor(abgr);
            int segments = Math.max(12, (int)(radius * 2.0F));

            for (int i = 0; i < segments; i++) {
                float angle = (float)((Math.PI * 2) * i / segments);
                ((dev.koth.world.MeshBuilder)builder).putTransformedVertex(matrix, (float)(centerX + Math.sin(angle) * radius), (float)(centerY + Math.cos(angle) * radius), ((java.lang.Float)depth)).putColor(abgr);
            }

            ((dev.koth.world.MeshBuilder)builder).generateIndices(GlPrimitive.TRIANGLES_FAN).resetBaseVertex();
        }));
    }

    public static void drawRing(Matrix4f matrix, float centerX, float centerY, float radius, float thickness, int argb) {
        getDrawQueue().enqueue(new CallbackDrawCommand(DrawPipelines.TRIANGLES_DEPTH_TESTED, (depth, builder) -> {
            int abgr = argbToAbgr(argb);
            float halfThickness = thickness / 2.0F;
            float outerRadius = radius + halfThickness;
            float innerRadius = Math.max(0.0F, radius - halfThickness);
            ((dev.koth.world.MeshBuilder)builder).beginShape();

            for (int i = 0; i <= 100; i++) {
                float cos = UNIT_100_COS[i];
                float sin = UNIT_100_SIN[i];
                float outerX = centerX + outerRadius * cos;
                float outerY = centerY + outerRadius * sin;
                float innerX = centerX + innerRadius * cos;
                float innerY = centerY + innerRadius * sin;
                ((dev.koth.world.MeshBuilder)builder).putTransformedVertex(matrix, outerX, outerY, ((java.lang.Float)depth)).putColor(abgr);
                ((dev.koth.world.MeshBuilder)builder).putTransformedVertex(matrix, innerX, innerY, ((java.lang.Float)depth)).putColor(abgr);
            }

            ((dev.koth.world.MeshBuilder)builder).generateIndices(GlPrimitive.QUAD_STRIP).resetBaseVertex();
        }));
    }

    public static void drawRoundedRectOutline(BufferSource buffers, CameraMatrices context, Matrix4f matrix, float x1, float y1, float x2, float y2, Color color, float radius, float thickness) {
        RoundedOutlineShader.drawRoundedOutline(buffers, context, matrix, x1, y1, x2 - x1, y2 - y1, color, radius, thickness);
    }

    public static Color withAlpha(Color color, float alpha) {
        return new Color(color.getRed() / 255.0F, color.getGreen() / 255.0F, color.getBlue() / 255.0F, alpha);
    }

    public static int toAbgr(Color color) {
        return argbToAbgr(color.getRGB());
    }

    public static int argbToAbgr(int argb) {
        return (argb >> 24 & 0xFF) << 24 | (argb & 0xFF) << 16 | (argb >> 8 & 0xFF) << 8 | (argb >> 16 & 0xFF);
    }
}
