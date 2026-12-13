package dev.koth.module.visual;

import dev.koth.addon.fx.event.impl.Render3DEvent;
import dev.koth.addon.fx.util.FoglessLines;
import net.minecraft.client.render.Frustum;
import org.joml.Vector3fc;
import dev.koth.module.KothRuntimeModules;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.world.debug.gizmo.Gizmo;
import net.minecraft.world.debug.gizmo.GizmoDrawer;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

/**
 * Glass look for Sus Chunk Finder: every flagged chunk becomes a floating frosted-glass plate with rounded corners
 * and a glowing rim, blue stars circle along its edge and drift up from it, a slim light column rises from it
 * (taller the surer the find is) and thin threads of light join the found blocks to their plate.
 * The detection is the engine's own; only the drawing is replaced. Everything is read from the engine module's
 * render list, so nothing extra is scanned and nothing is sent to the server.
 */
public final class SusChunkGlass {
    private SusChunkGlass() {}

    public static final String NAME = "Sus Chunk Finder";
    /** KOTH-side settings of the glass look (stored with the module, not in the engine). */
    public static final Set<String> KEYS = Set.of("Glass Style", "Preview", "Glass Color", "Star Color", "Stars", "Signal Threads", "Beacon", "Plate Glow");

    private static final double INSET = 0.55, RADIUS = 3.0, THICK = 0.035;
    private static final int ARC_STEPS = 9;
    private static int detail = 2;
    private static final Map<Long, Long> born = new HashMap<>();
    /** Last known state of each find and when it was last in the engine's list: a find that drops out for a moment
     *  (the engine rebuilds its list now and then) stays on screen instead of blinking and growing in again. */
    private static final Map<Long, Find> recent = new HashMap<>();
    private static final Map<Long, Long> lastSeen = new HashMap<>();
    private static final long KEEP_MS = 6000, FADE_MS = 2500;
    private static Field renderOrder, packed, flag, minY, maxY, score, signals, blocks;
    private static boolean broken;

    /** Whether the glass look replaces the engine's flat red overlay. */
    public static boolean active() {
        try { return !broken && KothRuntimeModules.flag(NAME, "Glass Style", true); }
        catch (RuntimeException error) { return false; }
    }

    // ---- reading the engine's render list ---------------------------------------------------------------------

    private record Find(long key, int cx, int cz, int minY, int maxY, int score, int signals, List<int[]> blocks) {}

    private static List<Find> finds(Object finder) throws ReflectiveOperationException {
        if (renderOrder == null) {
            renderOrder = field(finder.getClass(), "renderOrder");
        }
        List<?> order = (List<?>)renderOrder.get(finder);
        List<Find> out = new ArrayList<>(order.size());
        for (Object entry : order.toArray()) {
            if (entry == null) continue;
            if (packed == null) { packed = field(entry.getClass(), "packedChunkPos"); flag = field(entry.getClass(), "flag"); }
            Object f = flag.get(entry);
            if (f == null) continue;
            if (minY == null) {
                Class<?> type = f.getClass();
                minY = field(type, "minY"); maxY = field(type, "maxY"); score = field(type, "score");
                signals = field(type, "distinctSignalCount"); blocks = field(type, "blockPositions");
            }
            long key = packed.getLong(entry);
            @SuppressWarnings("unchecked") List<int[]> list = (List<int[]>)blocks.get(f);
            out.add(new Find(key, ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key), minY.getInt(f), maxY.getInt(f),
                score.getInt(f), signals.getInt(f), list == null ? List.of() : list));
        }
        return out;
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    // ---- drawing -----------------------------------------------------------------------------------------------

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("KOTH/SusChunkGlass");
    private static volatile Object finder;
    private static volatile long capturedAt;
    private static boolean listening;
    private static long lastReport;
    private static Vec3d viewer = Vec3d.ZERO;
    private static Vector3fc forward;
    private static double pixelPerDepth;
    /** Everything of one frame goes into one gizmo (instead of thousands), which is far cheaper for the game. */
    private static Batch batch;
    /** Finds and settings are read at most every 100 ms / 250 ms instead of every frame. */
    private static List<Find> cachedFinds = List.of();
    private static long findsReadAt, settingsReadAt;
    private static int sGlass, sStar, sStars;
    private static boolean sThreads, sBeacon, sGlow, sPreview;
    private static float sOpacity;

    /**
     * Called from the engine's render pass (which it replaces): remembers the module, and the drawing happens in
     * KOTH's world pass, whose lines and plates show through walls like the other chunk finders.
     */
    public static boolean render(Object source) {
        if (broken) return false;
        finder = source;
        capturedAt = System.currentTimeMillis();
        if (!listening) {
            listening = true;
            Render3DEvent.TYPE.listen(SusChunkGlass.class, event -> draw(event.partialTick, event.frustum));
            LOG.info("Sus Chunk Finder glass look is on");
        }
        return true;
    }

    private static void draw(float partialTick, Frustum frustum) {
        Object source = finder;
        long clock = System.currentTimeMillis();
        if (source == null || clock - capturedAt > 250) return;
        var mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        if (clock - settingsReadAt > 250) readSettings(clock);
        List<Find> list;
        if (clock - findsReadAt > 100) {
            try { cachedFinds = finds(source); findsReadAt = clock; }
            catch (ReflectiveOperationException | RuntimeException error) {
                broken = true;
                LOG.warn("Sus Chunk Finder glass look is unavailable, using the classic look", error);
                return;
            }
        }
        list = cachedFinds;
        if (sPreview) list = withPreview(list, mc);
        try {
            var camera = mc.gameRenderer.getCamera();
            forward = camera.getHorizontalPlane();
            pixelPerDepth = FoglessLines.pixelScale(partialTick);
            batch = new Batch();
            paint(list, frustum);
            if (!batch.isEmpty()) GizmoDrawing.collect(batch).ignoreOcclusion();
        } catch (RuntimeException error) {
            broken = true;
            LOG.warn("Sus Chunk Finder glass look failed, using the classic look", error);
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastReport > 60_000L) { lastReport = now; LOG.info("Sus Chunk Finder: {} chunk(s) drawn in glass", list.size()); }
    }

    /** Preview: a sample plate on one chunk out of every 4 (each way) around you, to see the look without a real find. */
    private static List<Find> withPreview(List<Find> real, MinecraftClient mc) {
        List<Find> all = new ArrayList<>(real);
        int pcx = mc.player.getBlockX() >> 4, pcz = mc.player.getBlockZ() >> 4, y = mc.player.getBlockY() - 3;
        for (int cx = pcx - 8; cx <= pcx + 8; cx++) for (int cz = pcz - 8; cz <= pcz + 8; cz++) {
            if (Math.floorMod(cx, 4) != 0 || Math.floorMod(cz, 4) != 0) continue;
            long key = ChunkPos.toLong(cx, cz);
            if (real.stream().anyMatch(find -> find.key == key)) continue;
            all.add(new Find(key, cx, cz, y, y, 40, 2, List.of()));
        }
        return all;
    }

    private static void readSettings(long clock) {
        settingsReadAt = clock;
        sGlass = color("Glass Color", 0xFF8FD8FF);
        sStar = color("Star Color", 0xFF4FA8FF);
        sStars = (int)KothRuntimeModules.number(NAME, "Stars", 6, 0, 16);
        sThreads = KothRuntimeModules.flag(NAME, "Signal Threads", true);
        sBeacon = KothRuntimeModules.flag(NAME, "Beacon", false);
        sGlow = KothRuntimeModules.flag(NAME, "Plate Glow", true);
        sPreview = KothRuntimeModules.flag(NAME, "Preview", false);
        sOpacity = MathHelper.clamp(alphaSetting() / 255f, 0.08f, 1f);
    }

    private static void paint(List<Find> list, Frustum frustum) {
        var mc = MinecraftClient.getInstance();
        long now = System.currentTimeMillis();
        double t = (System.nanoTime() / 1_000_000L) / 1000.0;
        int glass = sGlass, star = sStar, stars = sStars;
        boolean threads = sThreads, beacon = sBeacon, glow = sGlow;
        float opacity = sOpacity;

        var camera = mc.gameRenderer.getCamera();
        Vec3d eye = camera.getCameraPos();
        viewer = eye;
        Vec3d[] axes = billboard(camera.getYaw(), camera.getPitch());

        for (Find find : list) { recent.put(find.key, find); lastSeen.put(find.key, now); }
        lastSeen.entrySet().removeIf(entry -> now - entry.getValue() > KEEP_MS);
        recent.keySet().retainAll(lastSeen.keySet());
        born.keySet().retainAll(lastSeen.keySet());
        for (Find find : recent.values()) {
            long missing = now - lastSeen.get(find.key);
            float stay = missing <= KEEP_MS - FADE_MS ? 1f : MathHelper.clamp((KEEP_MS - missing) / (float)FADE_MS, 0f, 1f);
            long start = born.computeIfAbsent(find.key, k -> now);
            double x0 = (find.cx << 4) + INSET, z0 = (find.cz << 4) + INSET;
            double x1 = (find.cx << 4) + 16 - INSET, z1 = (find.cz << 4) + 16 - INSET;
            double y = find.maxY + 1.15;
            Vec3d center = new Vec3d((x0 + x1) / 2, y, (z0 + z1) / 2);
            double distance = Math.sqrt(center.squaredDistanceTo(eye));
            if (distance > 640) continue;
            // Skip plates that are off screen (nothing you could see is dropped).
            double cullTop = y + 3.5 + (beacon ? 16 : 0);
            double bottom = threads ? Math.min(y - 1, find.minY) : y - 1;
            if (frustum != null && !frustum.isVisible(new Box(x0 - 2, bottom, z0 - 2, x1 + 2, cullTop, z1 + 2))) continue;
            // Level of detail: far plates use fewer, larger pieces; at that size it looks the same.
            detail = distance < 40 ? 2 : distance < 110 ? 1 : 0;

            // Appear: grows from its centre with a soft overshoot, then breathes slowly.
            float age = Math.min(1f, (now - start) / 520f);
            float grow = easeOutBack(age);
            float phase = (float)((find.key * 0.618033) % 1.0) * 6.2832f;
            float breathe = 0.86f + 0.14f * (float)Math.sin(t * 1.7 + phase);
            float far = (float)MathHelper.clamp(1.25 - distance / 420.0, 0.35, 1.0);
            float a = opacity * age * breathe * far * stay;
            float half = (float)((x1 - x0) / 2 * (0.55 + 0.45 * grow));
            double gx0 = center.x - half, gx1 = center.x + half, gz0 = center.z - half, gz1 = center.z + half;
            double radius = RADIUS * (0.55 + 0.45 * grow);
            boolean near = distance < 200;

            // Frosted body, then a soft light band that is brightest at the edge and fades inward.
            int frost = mix(glass, 0xFFFFFFFF, 0.25f), edgeLight = mix(glass, 0xFFFFFFFF, 0.55f);
            plate(gx0, gz0, gx1, gz1, y, radius, alpha(frost, 0.30f * a));
            double[] bands = {0, 0.3, 0.75, 1.4, 2.3};
            float[] bandAlpha = {0.34f, 0.20f, 0.10f, 0.045f};
            for (int b = 0; b < bandAlpha.length; b++) {
                double i0 = bands[b] * grow, i1 = bands[b + 1] * grow;
                ring(outline(gx0 + i0, gz0 + i0, gx1 - i0, gz1 - i0, y + 0.003, Math.max(0.2, radius - i0)),
                     outline(gx0 + i1, gz0 + i1, gx1 - i1, gz1 - i1, y + 0.003, Math.max(0.2, radius - i1)), alpha(edgeLight, bandAlpha[b] * a));
            }
            List<Vec3d> rim = outline(gx0, gz0, gx1, gz1, y + THICK + 0.002, radius);
            if (glow && near) {
                polyline(rim, alpha(glass, 0.16f * a), 9f);
                polyline(rim, alpha(edgeLight, 0.30f * a), 4f);
            }
            polyline(rim, alpha(mix(glass, 0xFFFFFFFF, 0.7f), Math.min(1f, 0.95f * a + 0.1f)), 2.2f);
            if (near) {
                polyline(outline(gx0 + 0.4, gz0 + 0.4, gx1 - 0.4, gz1 - 0.4, y + THICK + 0.003, Math.max(0.3, radius - 0.4)),
                    alpha(0xFFFFFFFF, 0.18f * a), 1f);
                sheen(gx0, gz0, gx1, gz1, y + THICK + 0.004, t + phase, a);
            }

            int strength = Math.max(find.signals, 1);
            if (beacon) {
                double height = (3.5 + Math.min(12, strength * 2.2 + find.score * 0.15)) * grow;
                Vec3d base = new Vec3d(center.x, y + THICK, center.z), top = base.add(0, height, 0);
                if (glow) line(base, top, alpha(glass, 0.14f * a), 9f);
                line(base, top, alpha(mix(glass, 0xFFFFFFFF, 0.6f), 0.75f * a), 1.8f);
                sparkle(top, axes, 0.55f * (0.85f + 0.15f * (float)Math.sin(t * 3 + phase)), star, a, near && glow);
            }

            if (threads && near) {
                int drawn = 0;
                for (int[] pos : find.blocks) {
                    if (pos == null || pos.length < 3 || drawn++ >= 24) continue;
                    Vec3d block = new Vec3d(pos[0] + 0.5, pos[1] + 0.5, pos[2] + 0.5);
                    line(block, new Vec3d(block.x, y, block.z), alpha(star, 0.30f * a), 1.2f);
                    box(new Box(block, block).expand(0.18), alpha(mix(star, 0xFFFFFFFF, 0.5f), 0.9f * a), 1.5f);
                }
            }

            // Stars: glowing light orbs with a comet trail, like in the reference. Half glide along the rim,
            // the rest wander in slow loops over the plate.
            int count = Math.max(0, stars);
            final Track track = count > 0 ? Track.of(rim) : null;
            final double fx = center.x, fz = center.z, fy = y, fh = half;
            for (int i = 0; i < count; i++) {
                final int n = i;
                final float ph = phase;
                java.util.function.DoubleFunction<Vec3d> path;
                if (i % 2 == 0) {
                    final Track edge = track;
                    path = time -> edge.at((((time * 0.07 + n / (double)count + ph) % 1.0) + 1.0) % 1.0)
                        .add(0, 0.3 + 0.15 * Math.sin(time * 2.1 + n * 1.7), 0);
                } else {
                    path = time -> new Vec3d(fx + Math.cos(time * 0.55 + n * 2.1 + ph) * fh * 0.75,
                        fy + 1.2 + 0.9 * Math.sin(time * 0.8 + n),
                        fz + Math.sin(time * 0.42 + n * 1.3 + ph) * fh * 0.75);
                }
                float twinkle = 0.75f + 0.25f * (float)Math.sin(t * 4.3 + i * 2.39 + phase);
                wisp(path, t, axes, star, a * twinkle, 0.2f * grow, glow);
            }
        }
    }

    /** One flat glass sheet with rounded corners, drawn through walls. */
    private static void plate(double x0, double z0, double x1, double z1, double y, double r, int fill) {
        if (fill >>> 24 == 0) return;
        List<Vec3d> shape = outline(x0, z0, x1, z1, y, r);
        batch.polygon(shape.subList(0, shape.size() - 1).toArray(new Vec3d[0]), fill);
    }

    /** Band between two outlines with the same number of points (outer edge to an inset copy). */
    private static void ring(List<Vec3d> outer, List<Vec3d> inner, int color) {
        if (color >>> 24 == 0 || outer.size() != inner.size()) return;
        // The game culls faces turned away: draw only the winding that faces you (from above or below).
        boolean above = viewer.y >= outer.get(0).y;
        for (int i = 1; i < outer.size(); i++) {
            if (above) batch.quad(inner.get(i - 1), inner.get(i), outer.get(i), outer.get(i - 1), color);
            else batch.quad(outer.get(i - 1), outer.get(i), inner.get(i), inner.get(i - 1), color);
        }
    }

    /** One frame's quads and polygons, drawn in the order they were added. */
    private static final class Batch implements Gizmo {
        private final ArrayList<Vec3d[]> shapes = new ArrayList<>(4096);
        private int[] colors = new int[4096];
        boolean isEmpty() { return shapes.isEmpty(); }
        void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color) { add(new Vec3d[]{a, b, c, d}, color); }
        void polygon(Vec3d[] points, int color) { add(points, color | 0); polygons.set(shapes.size() - 1); }
        private final java.util.BitSet polygons = new java.util.BitSet();
        private void add(Vec3d[] points, int color) {
            if (shapes.size() == colors.length) colors = java.util.Arrays.copyOf(colors, colors.length * 2);
            colors[shapes.size()] = color;
            shapes.add(points);
        }
        @Override public void draw(GizmoDrawer primitives, float alpha) {
            for (int i = 0; i < shapes.size(); i++) {
                Vec3d[] p = shapes.get(i);
                int c = alpha(colors[i], alpha);
                if (polygons.get(i)) primitives.addPolygon(p, c);
                else primitives.addQuad(p[0], p[1], p[2], p[3], c);
            }
        }
    }

    /** Screen-space line of {@code width} pixels drawn as a quad (same maths as FoglessLines), into the batch. */
    private static void line(Vec3d from, Vec3d to, int color, float width) {
        if (color >>> 24 == 0) return;
        double depthFrom = depth(from), depthTo = depth(to);
        if (depthFrom < 0.05 && depthTo < 0.05) return;
        if (depthFrom < 0.05) { from = from.lerp(to, (0.05 - depthFrom) / (depthTo - depthFrom)); depthFrom = 0.05; }
        else if (depthTo < 0.05) { to = to.lerp(from, (0.05 - depthTo) / (depthFrom - depthTo)); depthTo = 0.05; }
        Vec3d side = from.subtract(viewer).crossProduct(to.subtract(from));
        double length = side.length();
        if (length < 1.0E-9) return;
        double scale = width * 0.5 * pixelPerDepth / length;
        Vec3d atFrom = side.multiply(scale * depthFrom), atTo = side.multiply(scale * depthTo);
        batch.quad(from.add(atFrom), to.add(atTo), to.subtract(atTo), from.subtract(atFrom), color);
    }

    private static double depth(Vec3d point) {
        return (point.x - viewer.x) * forward.x() + (point.y - viewer.y) * forward.y() + (point.z - viewer.z) * forward.z();
    }

    /** ARGB with the alpha multiplied. */
    private static int alpha(int color, float factor) {
        int a = Math.round(((color >>> 24) & 255) * Math.max(0.0F, Math.min(1.0F, factor)));
        return (a << 24) | (color & 0xFFFFFF);
    }

    /** Closed rounded-rectangle outline as a list of points (first point repeated at the end). */
    private static List<Vec3d> outline(double x0, double z0, double x1, double z1, double y, double r) {
        r = Math.min(r, Math.min(x1 - x0, z1 - z0) / 2);
        int arc = detail == 2 ? ARC_STEPS : detail == 1 ? 6 : 4;
        List<Vec3d> points = new ArrayList<>(arc * 4 + 1);
        double[][] corners = {{x1 - r, z0 + r, -90}, {x1 - r, z1 - r, 0}, {x0 + r, z1 - r, 90}, {x0 + r, z0 + r, 180}};
        for (double[] c : corners) {
            for (int s = 0; s <= arc; s++) {
                double angle = Math.toRadians(c[2] + 90.0 * s / arc);
                points.add(new Vec3d(c[0] + Math.cos(angle) * r, y, c[1] + Math.sin(angle) * r));
            }
        }
        points.add(points.get(0));
        return points;
    }

    private static void polyline(List<Vec3d> points, int color, float width) {
        if (color >>> 24 == 0) return;
        for (int i = 1; i < points.size(); i++) line(points.get(i - 1), points.get(i), color, width);
    }

    private static void box(Box b, int color, float width) {
        Vec3d[] c = new Vec3d[8];
        for (int i = 0; i < 8; i++) c[i] = new Vec3d((i & 1) == 0 ? b.minX : b.maxX, (i & 2) == 0 ? b.minY : b.maxY, (i & 4) == 0 ? b.minZ : b.maxZ);
        int[][] edges = {{0,1},{2,3},{4,5},{6,7},{0,2},{1,3},{4,6},{5,7},{0,4},{1,5},{2,6},{3,7}};
        for (int[] e : edges) line(c[e[0]], c[e[1]], color, width);
    }

    /** A closed outline with its running lengths, so a point along it is found by a quick search. */
    private record Track(List<Vec3d> points, double[] run) {
        static Track of(List<Vec3d> points) {
            double[] run = new double[points.size()];
            for (int i = 1; i < points.size(); i++) run[i] = run[i - 1] + points.get(i).distanceTo(points.get(i - 1));
            return new Track(points, run);
        }
        /** Point at fraction {@code u} (0..1) of the way around. */
        Vec3d at(double u) {
            double total = run[run.length - 1];
            if (total <= 0) return points.get(0);
            double goal = u * total;
            int i = java.util.Arrays.binarySearch(run, goal);
            if (i < 0) i = -i - 1;
            i = Math.max(1, Math.min(run.length - 1, i));
            double length = run[i] - run[i - 1];
            return length <= 0 ? points.get(i) : points.get(i - 1).lerp(points.get(i), (goal - run[i - 1]) / length);
        }
    }

    /** A soft light streak gliding diagonally across the glass, like a reflection. */
    private static void sheen(double x0, double z0, double x1, double z1, double y, double t, float a) {
        double size = x1 - x0;
        double pos = ((t * 0.12) % 1.0 + 1.0) % 1.0 * 1.6 - 0.3;
        for (int k = 0; k < 2; k++) {
            double offset = (pos + k * 0.09) * size;
            double ax = x0 + offset, az = z0, bx = x0, bz = z0 + offset;
            if (offset > size) { ax = x1; az = z0 + offset - size; bx = x0 + offset - size; bz = z1; }
            float strength = (float)Math.sin(MathHelper.clamp((pos + 0.3) / 1.6, 0, 1) * Math.PI);
            line(new Vec3d(ax, y, az), new Vec3d(bx, y, bz), alpha(0xFFFFFFFF, (k == 0 ? 0.22f : 0.10f) * a * strength), k == 0 ? 2.2f : 1.2f);
        }
    }

    /**
     * A light orb with a comet tail. The tail is a smooth ribbon facing the camera (adjacent quads, so no bright
     * beads at the joints), sized in blocks so it reads at any distance: a wide soft glow, a mid layer and a thin
     * bright core, all tapering and fading toward the end.
     */
    private static void wisp(java.util.function.DoubleFunction<Vec3d> path, double t, Vec3d[] axes, int color, float a, float size, boolean glow) {
        if (a <= 0.01f || size <= 0.005f) return;
        int steps = detail == 2 ? 44 : detail == 1 ? 26 : 14;
        double dt = 1.32 / steps;
        Vec3d[] points = new Vec3d[steps + 1];
        for (int k = 0; k <= steps; k++) points[k] = path.apply(t - k * dt);
        int white = mix(color, 0xFFFFFFFF, 0.8f);
        if (glow) ribbon(points, size * 3.4f, color, 0.13f * a, 1.6f);
        ribbon(points, size * 1.6f, mix(color, 0xFFFFFFFF, 0.25f), 0.38f * a, 1.3f);
        ribbon(points, size * 0.55f, white, 0.95f * a, 1.0f);
        Vec3d head = points[0];
        if (glow) orb(head, axes, size * 5.5f, alpha(color, 0.06f * a));
        if (glow) orb(head, axes, size * 3.4f, alpha(color, 0.12f * a));
        orb(head, axes, size * 2.0f, alpha(color, 0.30f * a));
        orb(head, axes, size * 1.3f, alpha(mix(color, 0xFFFFFFFF, 0.5f), 0.6f * a));
        orb(head, axes, size * 0.8f, alpha(white, a));
    }

    /** Tapered camera-facing strip along {@code points}; alpha falls off by {@code fade} power toward the tail. */
    private static void ribbon(Vec3d[] points, float width, int color, float a, float fade) {
        int n = points.length - 1;
        Vec3d[] left = new Vec3d[n + 1], right = new Vec3d[n + 1];
        for (int k = 0; k <= n; k++) {
            Vec3d tangent = points[Math.min(n, k + 1)].subtract(points[Math.max(0, k - 1)]);
            Vec3d side = points[k].subtract(viewer).crossProduct(tangent); // same winding as FoglessLines, so the quads face the camera
            double length = side.length();
            side = length < 1e-6 ? Vec3d.ZERO : side.multiply(1.0 / length);
            double taper = Math.pow(1.0 - k / (double)n, 0.85);
            Vec3d offset = side.multiply(width * 0.5 * taper);
            left[k] = points[k].add(offset);
            right[k] = points[k].subtract(offset);
        }
        for (int k = 0; k < n; k++) {
            float strength = (float)Math.pow(1.0 - (k + 0.5) / n, fade);
            int c = alpha(color, a * strength);
            if (c >>> 24 == 0) continue;
            batch.quad(left[k], left[k + 1], right[k + 1], right[k], c);
        }
    }

    /** A small filled disc facing the camera. */
    private static void orb(Vec3d at, Vec3d[] axes, float radius, int color) {
        if (color >>> 24 == 0) return;
        int segments = detail == 2 ? 20 : detail == 1 ? 14 : 10;
        Vec3d[] points = new Vec3d[segments];
        for (int i = 0; i < segments; i++) {
            double angle = Math.PI * 2 * i / segments;
            points[i] = at.add(axes[0].multiply(Math.cos(angle) * radius)).add(axes[1].multiply(Math.sin(angle) * radius));
        }
        batch.polygon(points, color);
    }

    /** A four-point star facing the camera, with a soft halo. */
    private static void sparkle(Vec3d at, Vec3d[] axes, float size, int color, float a, boolean halo) {
        if (a <= 0.01f || size <= 0.01f) return;
        Vec3d right = axes[0].multiply(size), up = axes[1].multiply(size);
        Vec3d diagA = axes[0].add(axes[1]).multiply(size * 0.32), diagB = axes[0].subtract(axes[1]).multiply(size * 0.32);
        int core = mix(color, 0xFFFFFFFF, 0.65f);
        if (halo) {
            line(at.subtract(right.multiply(0.6)), at.add(right.multiply(0.6)), alpha(color, 0.18f * a), 7f);
            line(at.subtract(up.multiply(0.6)), at.add(up.multiply(0.6)), alpha(color, 0.18f * a), 7f);
        }
        line(at.subtract(right), at.add(right), alpha(color, 0.85f * a), 2f);
        line(at.subtract(up), at.add(up), alpha(color, 0.85f * a), 2f);
        line(at.subtract(diagA), at.add(diagA), alpha(color, 0.55f * a), 1.4f);
        line(at.subtract(diagB), at.add(diagB), alpha(color, 0.55f * a), 1.4f);
        line(at.subtract(right.multiply(0.35)), at.add(right.multiply(0.35)), alpha(core, a), 2.6f);
        line(at.subtract(up.multiply(0.35)), at.add(up.multiply(0.35)), alpha(core, a), 2.6f);
    }

    /** Camera right and up vectors, so stars always face you. */
    private static Vec3d[] billboard(float yaw, float pitch) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        Vec3d forward = new Vec3d(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
        Vec3d right = forward.crossProduct(new Vec3d(0, 1, 0));
        if (right.lengthSquared() < 1e-6) right = new Vec3d(1, 0, 0);
        right = right.normalize();
        Vec3d up = right.crossProduct(forward).normalize();
        return new Vec3d[]{right, up};
    }

    // ---- small helpers -----------------------------------------------------------------------------------------

    private static float easeOutBack(float x) {
        float c1 = 1.70158f, c3 = c1 + 1;
        return 1 + c3 * (float)Math.pow(x - 1, 3) + c1 * (float)Math.pow(x - 1, 2);
    }

    private static int mix(int a, int b, float f) {
        int r = (int)(((a >> 16) & 255) + ((((b >> 16) & 255) - ((a >> 16) & 255)) * f));
        int g = (int)(((a >> 8) & 255) + ((((b >> 8) & 255) - ((a >> 8) & 255)) * f));
        int bl = (int)((a & 255) + (((b & 255) - (a & 255)) * f));
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static float alphaSetting() {
        try {
            var value = KothRuntimeModules.settingValue(NAME, "Alpha", new com.google.gson.JsonPrimitive(80));
            return value.getAsFloat() * 2.2f;
        } catch (RuntimeException error) { return 176; }
    }

    private static int color(String key, int fallback) {
        try {
            var value = KothRuntimeModules.currentSetting(NAME, key, new com.google.gson.JsonPrimitive(""));
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) return 0xFF000000 | value.getAsInt();
            String text = value.getAsString().trim();
            if (text.startsWith("#")) text = text.substring(1);
            if (text.length() == 6) return 0xFF000000 | Integer.parseInt(text, 16);
            if (text.length() == 8) return 0xFF000000 | (int)Long.parseLong(text.substring(2), 16);
        } catch (RuntimeException ignored) {}
        return fallback;
    }
}
