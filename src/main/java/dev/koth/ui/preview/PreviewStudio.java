package dev.koth.ui.preview;

import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.TextureManager;

/**
 * State of the showcase stage between frames: the turntable spring and the two painted layers.
 * Layers are repainted at most ~40 times a second (and only when something changes with motion off).
 */
public final class PreviewStudio implements AutoCloseable {
    private PreviewLayer back, front;
    private final List<PreviewPainter.Label> labels = new ArrayList<>();
    private double yaw = -24, target = -24, velocity;
    private long painted;
    private String paintedKey = "";
    private int paintedW, paintedH;
    private double paintedYaw = Double.NaN;

    /** Body yaw in degrees; 0 faces the viewer. */
    public double yaw() { return yaw; }

    /** Turns the target by a drag delta (degrees). */
    public void push(double degrees) { target += degrees; }

    /** Momentum after letting go of a drag (degrees). */
    public void fling(double degrees) { target += Math.clamp(degrees, -240, 240); }

    /** Back to the default three-quarter view, by the shortest way round. */
    public void reset() {
        double rest = -24;
        target = yaw + Math.IEEEremainder(rest - yaw, 360);
    }

    /** Advances the spring: stiff while dragging (direct control), soft and settling otherwise. */
    public void step(double seconds, boolean idleSpin, boolean dragging) {
        if (idleSpin) target += 14 * seconds;
        double stiffness = dragging ? 520 : 70, damping = 2 * Math.sqrt(stiffness);
        double steps = Math.max(1, Math.ceil(seconds / .008));
        double dt = seconds / steps;
        for (int i = 0; i < steps; i++) {
            velocity += ((target - yaw) * stiffness - velocity * damping) * dt;
            yaw += velocity * dt;
        }
        if (Math.abs(yaw) > 3600) { double wrap = Math.floor(yaw / 360) * 360; yaw -= wrap; target -= wrap; }
    }

    public void paint(TextureManager textures, PreviewScene.Spec spec, int w, int h, double t, int accent, boolean motion,
                      boolean world, boolean externalSky, PreviewPainter.Placement at, List<PreviewPainter.Label> out) {
        if (back == null) { back = new PreviewLayer(textures, "back"); front = new PreviewLayer(textures, "front"); }
        long now = System.nanoTime();
        String key = spec.key() + "|" + accent + "|" + world + "|" + motion + "|" + at;
        boolean changed = !key.equals(paintedKey) || w != paintedW || h != paintedH;
        boolean turned = Double.isNaN(paintedYaw) || Math.abs(yaw - paintedYaw) > .4;
        boolean due = motion ? now - painted >= 33_000_000L : turned;
        if (changed || due) {
            painted = now;
            paintedKey = key;
            paintedW = w;
            paintedH = h;
            paintedYaw = yaw;
            labels.clear();
            float scale = Math.clamp(600f / Math.max(w, h), 1f, 1.4f);
            var corner = new RoundRectangle2D.Float(0, 0, w, h, 18, 18);
            var g = back.begin(w, h, scale);
            try {
                g.clip(corner);
                PreviewPainter.back(new PreviewPainter.Frame(g, w, h, t, accent, motion, world, externalSky, (float) yaw, at, labels), spec);
            } finally { g.dispose(); }
            back.upload();
            g = front.begin(w, h, scale);
            try {
                g.clip(corner);
                PreviewPainter.front(new PreviewPainter.Frame(g, w, h, t, accent, motion, world, externalSky, (float) yaw, at, labels), spec);
            } finally { g.dispose(); }
            front.upload();
        }
        out.addAll(labels);
    }

    public void drawBack(DrawContext graphics, int x, int y, int w, int h) { if (back != null) back.draw(graphics, x, y, w, h); }

    public void drawFront(DrawContext graphics, int x, int y, int w, int h) { if (front != null) front.draw(graphics, x, y, w, h); }

    @Override public void close() {
        if (back != null) back.close();
        if (front != null) front.close();
        back = front = null;
        painted = 0;
        paintedKey = "";
    }
}
