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

import java.util.function.LongSupplier;

/** Animation state from OpenPvp AutoCrystalHelper; renderer receives source float bounds. */
public final class KothPvpCrystalHighlight {
    public record Frame(float minX, float minY, float minZ, float maxX, float maxY, float maxZ, int fill, int outline) {}
    private final LongSupplier clock;
    private long last;
    private boolean target, box;
    private int x, y, z;
    private double bx, by, bz;
    private float alpha;

    public KothPvpCrystalHighlight(LongSupplier clock) { this.clock = clock; reset(); }
    public void target(int x, int y, int z) { this.x = x; this.y = y; this.z = z; target = true; }
    public void reset() { target = false; box = false; alpha = 0; last = clock.getAsLong(); }

    public Frame render(boolean show, boolean enabled, boolean crystalInHand, boolean crosshairBlock, int color) {
        if (!show) return null;
        long now = clock.getAsLong();
        float delta = (float)(now - last) * .005F;
        last = now;
        if (delta > 1 || !target) return null;
        float desired = enabled && crystalInHand && crosshairBlock ? (color >>> 24) / 255f : 0;
        alpha -= (alpha - desired) * Math.clamp(delta, 0, 1);
        if (alpha <= .01F) { target = false; return null; }
        if (!box) { bx = x; by = y; bz = z; box = true; }
        bx += (x - bx) * .05F; by += (y - by) * .05F; bz += (z - bz) * .05F;
        int rgb = color & 0xFFFFFF;
        return new Frame((float)bx, (float)by, (float)bz, (float)(bx + 1), (float)(by + 1), (float)(bz + 1),
            ((int)(alpha / 4f * 255) << 24) | rgb, ((int)(alpha * 255) << 24) | rgb);
    }
}
