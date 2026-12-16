package dev.koth.hud.pill;

import dev.koth.combat.Targets;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Radar card: dark rounded square, faint dashed range circle, soft violet glow ahead of the player marker (an
 * outlined rounded triangle in the accent colour) and dots for nearby living entities.
 *
 * Default orientation: the map turns with the player so "up" is the facing direction and the marker points up.
 * With {@link #northUp} the map stays north-up and the marker rotates with the player's yaw instead.
 */
public final class PillRadar {
    private PillRadar() {}

    // ---- settings -------------------------------------------------------------------------------------------------
    /** Blocks shown at the dashed circle's radius. */
    public static float range = 32f;
    /** False: map rotates, facing = up. True: north = up, the marker rotates. */
    public static boolean northUp = false;

    // ---- measured geometry (GUI units) ----------------------------------------------------------------------------
    private static final int SIZE = 120;
    private static final int RADIUS = 7;
    private static final float CENTER = SIZE / 2f;
    private static final float RING_R = 36.3f;
    private static final float RING_STROKE = 0.55f;
    private static final int RING_DASHES = 29;
    private static final float RING_ON = 0.57f;
    /** Dots stay visible past the ring, fading out until this radius. */
    private static final float DOT_LIMIT = CENTER - 4;

    private static final float ARROW_HEIGHT = 6.3f;
    private static final float ARROW_BASE = 6.3f;
    private static final float ARROW_STROKE = 0.7f;
    private static final float ARROW_CORNER = 0.8f;
    private static final int ARROW_BOX = 10;

    private static final int GLOW_BOX = 32;
    private static final float GLOW_SIGMA = 5f;
    private static final float GLOW_AHEAD = 4.5f;

    // ---- measured colours -----------------------------------------------------------------------------------------
    /** ~84% opaque near-black (solved against the sky and the blocks around the card). */
    private static final int CARD_FILL = 0xD60B0C0F;
    private static final int RING_COLOR = 0x16FFFFFF;
    private static final int GLOW_ALPHA = 0x29;
    private static final int FRIEND = 0xFF4ADE80;
    private static final int HOSTILE = 0xFFEF5350;
    private static final int PASSIVE = 0xFF9A96A3;
    private static final float PLAYER_DOT = 3f;
    private static final float MOB_DOT = 2.2f;

    // ---- data -----------------------------------------------------------------------------------------------------
    /** One frame of radar contents; positions are GUI offsets from the card centre. Reused between frames. */
    public static final class Data {
        private static final int MAX = 160;
        /** Marker rotation in radians, clockwise from up. */
        public float heading;
        public int count;
        public final float[] x = new float[MAX], y = new float[MAX], size = new float[MAX];
        public final int[] color = new int[MAX];

        private void add(float dx, float dy, float diameter, int argb) {
            if (count >= MAX) return;
            x[count] = dx;
            y[count] = dy;
            size[count] = diameter;
            color[count] = argb;
            count++;
        }
    }

    /** Colour slot meaning "use the accent passed to draw". */
    private static final int ACCENT = 0x00000001;

    private static final Data live = new Data();
    private static Data preview;

    public static Data sample(MinecraftClient mc) {
        Data data = live;
        data.count = 0;
        data.heading = 0;
        if (mc.player == null || mc.world == null) return data;

        float delta = mc.getRenderTickCounter().getTickProgress(false);
        Vec3d self = mc.player.getLerpedPos(delta);
        double heading = Math.toRadians(mc.player.getYaw(delta) + 180f);
        data.heading = northUp ? (float)heading : 0f;
        double turn = northUp ? 0 : -heading;
        double cos = Math.cos(turn), sin = Math.sin(turn);
        float scale = RING_R / Math.max(1f, range);
        double limit = DOT_LIMIT / scale;

        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player || !(entity instanceof LivingEntity living) || entity instanceof ArmorStandEntity) continue;
            if (!living.isAlive()) continue;
            Vec3d pos = entity.getLerpedPos(delta);
            double dx = pos.x - self.x, dz = pos.z - self.z;
            if (dx * dx + dz * dz > limit * limit) continue;
            float sx = (float)((dx * cos - dz * sin) * scale);
            float sy = (float)((dx * sin + dz * cos) * scale);
            if (entity instanceof PlayerEntity) data.add(sx, sy, PLAYER_DOT, Targets.friend(entity) ? FRIEND : ACCENT);
            else data.add(sx, sy, MOB_DOT, entity instanceof Monster ? HOSTILE : PASSIVE);
        }

        return data;
    }

    /** HUD-editor contents: the marker as in the reference screenshot plus a few sample dots. */
    public static Data preview() {
        if (preview == null) {
            preview = new Data();
            preview.heading = (float)Math.toRadians(-71.4);
            preview.add(-18, -14, PLAYER_DOT, ACCENT);
            preview.add(22, 9, PLAYER_DOT, FRIEND);
            preview.add(9, -27, MOB_DOT, HOSTILE);
            preview.add(-30, 20, MOB_DOT, HOSTILE);
            preview.add(14, 24, MOB_DOT, PASSIVE);
            preview.add(40, -30, MOB_DOT, PASSIVE);
        }

        return preview;
    }

    public static int width(KothTypography type) {
        return SIZE;
    }

    public static int height() {
        return SIZE;
    }

    public static void draw(DrawContext g, KothPaint paint, KothTypography type, int accent, Data data) {
        PillKit.card(g, paint, 0, 0, SIZE, SIZE, RADIUS, CARD_FILL);

        float sin = (float)Math.sin(data.heading), cos = (float)Math.cos(data.heading);
        float glowX = CENTER + sin * GLOW_AHEAD, glowY = CENTER - cos * GLOW_AHEAD;
        var m = g.getMatrices();
        m.pushMatrix();
        m.translate(glowX - GLOW_BOX / 2f, glowY - GLOW_BOX / 2f);
        PillKit.shape(g, paint, "pill/radar/glow", 0, 0, GLOW_BOX, GLOW_BOX, GLOW_ALPHA << 24 | accent & 0xFFFFFF, PillRadar::paintGlow);
        m.popMatrix();

        PillKit.shape(g, paint, "pill/radar/ring", 0, 0, SIZE, SIZE, RING_COLOR, PillRadar::paintRing);

        for (int i = 0; i < data.count; i++) {
            float px = data.x[i], py = data.y[i];
            float distance = (float)Math.sqrt(px * px + py * py);
            if (distance > DOT_LIMIT) continue;
            float fade = distance <= RING_R ? 1f : 1f - (distance - RING_R) / (DOT_LIMIT - RING_R);
            int base = data.color[i] == ACCENT ? 0xFF000000 | accent : data.color[i];
            int alpha = Math.round((base >>> 24) * fade);
            if (alpha <= 0) continue;
            m.pushMatrix();
            m.translate(CENTER + px, CENTER + py);
            PillKit.dot(g, paint, 0, 0, data.size[i], alpha << 24 | base & 0xFFFFFF);
            m.popMatrix();
        }

        m.pushMatrix();
        m.translate(CENTER, CENTER);
        if (data.heading != 0) m.rotate(data.heading);
        PillKit.shape(g, paint, "pill/radar/arrow", -ARROW_BOX / 2, -ARROW_BOX / 2, ARROW_BOX, ARROW_BOX, 0xFF000000 | accent, PillRadar::paintArrow);
        m.popMatrix();
    }

    // ---- cached pictures ------------------------------------------------------------------------------------------
    private static void paintRing(java.awt.Graphics2D g2, double s) {
        double period = 2 * Math.PI * RING_R / RING_DASHES;
        float on = (float)(period * RING_ON * s), off = (float)(period * (1 - RING_ON) * s);
        // Phase centres a dash on the 3 o'clock point, as in the reference.
        g2.setStroke(new BasicStroke((float)(RING_STROKE * s), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f,
            new float[] {on, off}, on / 2));
        double r = RING_R * s, c = CENTER * s;
        g2.draw(new Ellipse2D.Double(c - r, c - r, 2 * r, 2 * r));
    }

    private static void paintGlow(java.awt.Graphics2D g2, double s) {
        int stops = 12;
        float[] fractions = new float[stops];
        Color[] colors = new Color[stops];
        float radius = GLOW_BOX / 2f;
        for (int i = 0; i < stops; i++) {
            float f = i / (stops - 1f);
            float d = f * radius;
            float a = (float)Math.exp(-d * d / (2 * GLOW_SIGMA * GLOW_SIGMA));
            if (i == stops - 1) a = 0;
            fractions[i] = f;
            colors[i] = new Color(1f, 1f, 1f, a);
        }

        double c = radius * s;
        g2.setPaint(new RadialGradientPaint((float)c, (float)c, (float)c, fractions, colors));
        g2.fill(new Ellipse2D.Double(0, 0, 2 * c, 2 * c));
    }

    /** Isosceles triangle pointing up, centroid in the middle of the box, corners rounded with quadratic curves. */
    private static void paintArrow(java.awt.Graphics2D g2, double s) {
        double c = ARROW_BOX / 2.0;
        double[][] p = {
            {c, c - ARROW_HEIGHT * 2 / 3},
            {c + ARROW_BASE / 2, c + ARROW_HEIGHT / 3},
            {c - ARROW_BASE / 2, c + ARROW_HEIGHT / 3},
        };
        Path2D.Double path = new Path2D.Double();
        for (int i = 0; i < 3; i++) {
            double[] prev = p[(i + 2) % 3], at = p[i], next = p[(i + 1) % 3];
            double[] a = toward(at, prev, ARROW_CORNER), b = toward(at, next, ARROW_CORNER);
            if (i == 0) path.moveTo(a[0] * s, a[1] * s);
            else path.lineTo(a[0] * s, a[1] * s);
            path.quadTo(at[0] * s, at[1] * s, b[0] * s, b[1] * s);
        }
        path.closePath();
        g2.setStroke(new BasicStroke((float)(ARROW_STROKE * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(path);
    }

    private static double[] toward(double[] from, double[] to, double distance) {
        double dx = to[0] - from[0], dy = to[1] - from[1];
        double length = Math.sqrt(dx * dx + dy * dy);
        return new double[] {from[0] + dx / length * distance, from[1] + dy / length * distance};
    }
}
