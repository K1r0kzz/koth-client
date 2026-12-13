package dev.koth.ui.menu;

import static dev.koth.ui.menu.KothMenuStyle.*;

import dev.koth.ui.KothUiSounds;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.SplittableRandom;
import net.minecraft.client.gui.DrawContext;

/**
 * The title screen's living sky, all in GUI space with float positions drawn through the matrix:
 * stars that dodge the cursor and spring back, a cursor trail, click shockwaves, shooting stars and the
 * "catch the bright star" mini-game. Everything is a handful of fills per frame.
 */
public final class KothMenuStars {
    /** Score callback: points earned and the current combo. */
    public interface Catch { void caught(int points, int combo, boolean shooting); }

    private static final class Star {
        float nx, ny, depth, speed, phase, warm;
        float ox, oy, vx, vy;
    }

    private static final class Particle {
        float x, y, vx, vy, life, max, size;
        int color;
    }

    private static final class Wave { float x, y, age; }

    private static final class Shooting {
        float x, y, vx, vy, age, life;
        boolean caught;
    }

    private static final class Bright { float x, y, age, life; boolean caught; }

    private final List<Star> stars = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private final List<Wave> waves = new ArrayList<>();
    private final List<Shooting> shooting = new ArrayList<>();
    private Bright bright;
    private final SplittableRandom random = new SplittableRandom();
    private float lastMouseX = Float.NaN, lastMouseY;
    private float trailCarry;
    private double nextShooting = 6 + Math.random() * 10, nextBright = 3 + Math.random() * 3, clock;
    private int combo;

    public KothMenuStars() {
        var seed = new SplittableRandom(0x6B07);
        for (int i = 0; i < 170; i++) {
            var s = new Star();
            s.nx = (float)seed.nextDouble();
            s.ny = (float)seed.nextDouble();
            s.depth = (float)(.2 + .8 * Math.pow(seed.nextDouble(), 2));
            s.speed = (float)(.6 + seed.nextDouble() * 1.8);
            s.phase = (float)(seed.nextDouble() * Math.PI * 2);
            s.warm = (float)seed.nextDouble();
            stars.add(s);
        }
    }

    public int combo() { return combo; }

    // ------------------------------------------------------------------ input

    /** A click on empty sky: shockwave that pushes stars away. Returns true when it hit a catchable star instead. */
    public boolean click(float x, float y, Catch onCatch) {
        // Shooting stars are generous to hit: anywhere near the bright head.
        for (Shooting s : shooting) {
            if (s.caught) continue;
            float dx = x - s.x, dy = y - s.y;
            if (dx * dx + dy * dy < 14 * 14) {
                s.caught = true;
                combo++;
                burst(s.x, s.y, 26, accent(), 1.4f);
                KothUiSounds.starCaught(1.25f);
                onCatch.caught(5, combo, true);
                return true;
            }
        }
        if (bright != null && !bright.caught) {
            float dx = x - bright.x, dy = y - bright.y;
            if (dx * dx + dy * dy < 11 * 11) {
                bright.caught = true;
                combo++;
                burst(bright.x, bright.y, 18, mix(accent(), 0xFFFFFFFF, .5f), 1f);
                KothUiSounds.starCaught(Math.min(1.6f, .9f + combo * .07f));
                onCatch.caught(1, combo, false);
                nextBright = clock + .8 + random.nextDouble() * 1.6;
                return true;
            }
        }
        shockwave(x, y, 1f);
        KothUiSounds.pluck(.92f + random.nextFloat() * .16f);
        return false;
    }

    public void shockwave(float x, float y, float strength) {
        var w = new Wave();
        w.x = x; w.y = y;
        waves.add(w);
        lastShock = new float[]{x, y, strength};
    }

    private float[] lastShock;

    /** A shower of shooting stars (easter egg). */
    public void shower(int count) {
        for (int i = 0; i < count; i++) spawnShooting(i * .09f);
        KothUiSounds.whoosh();
    }

    public void burst(float x, float y, int count, int color, float speed) {
        for (int i = 0; i < count; i++) {
            var p = new Particle();
            double a = random.nextDouble() * Math.PI * 2, v = (20 + random.nextDouble() * 60) * speed;
            p.x = x; p.y = y;
            p.vx = (float)(Math.cos(a) * v);
            p.vy = (float)(Math.sin(a) * v);
            p.max = p.life = .45f + random.nextFloat() * .45f;
            p.size = random.nextFloat() < .3f ? 2 : 1;
            p.color = random.nextFloat() < .5f ? color : 0xFFFFFFFF;
            particles.add(p);
        }
    }

    // ------------------------------------------------------------------ frame

    public void render(DrawContext g, int width, int height, float mouseX, float mouseY, float dt, float starAlpha, boolean playing, Catch onCatch) {
        clock += dt;
        double t = System.nanoTime() / 1e9;
        int accent = accent();
        if (width <= 0 || height <= 0) return;

        // Cursor trail: one mote every few pixels of travel, drifting and fading.
        if (!Float.isNaN(lastMouseX)) {
            float dx = mouseX - lastMouseX, dy = mouseY - lastMouseY;
            float dist = (float)Math.sqrt(dx * dx + dy * dy);
            trailCarry += dist;
            while (trailCarry > 4 && particles.size() < 260) {
                trailCarry -= 4;
                float f = trailCarry / Math.max(1, dist);
                var p = new Particle();
                p.x = mouseX - dx * f + (random.nextFloat() - .5f) * 2;
                p.y = mouseY - dy * f + (random.nextFloat() - .5f) * 2;
                p.vx = (random.nextFloat() - .5f) * 8;
                p.vy = (random.nextFloat() - .5f) * 8 - 4;
                p.max = p.life = .35f + random.nextFloat() * .3f;
                p.size = 1;
                p.color = random.nextFloat() < .7f ? accent : 0xFFFFFFFF;
                particles.add(p);
            }
        }
        lastMouseX = mouseX;
        lastMouseY = mouseY;

        // Stars: spring back home, pushed away by the cursor and by shockwaves.
        float[] shock = lastShock;
        lastShock = null;
        for (Star s : stars) {
            float hx = s.nx * width, hy = s.ny * height;
            float x = hx + s.ox, y = hy + s.oy;
            float dx = x - mouseX, dy = y - mouseY;
            float d2 = dx * dx + dy * dy;
            float radius = 42;
            if (d2 < radius * radius && d2 > .01f) {
                float d = (float)Math.sqrt(d2), push = (1 - d / radius) * 900 * s.depth;
                s.vx += dx / d * push * dt;
                s.vy += dy / d * push * dt;
            }
            if (shock != null) {
                float sx = x - shock[0], sy = y - shock[1];
                float sd = (float)Math.sqrt(sx * sx + sy * sy) + .001f;
                float reach = 150 * shock[2];
                if (sd < reach) {
                    float kick = (1 - sd / reach) * 260 * shock[2] * (.5f + s.depth);
                    s.vx += sx / sd * kick;
                    s.vy += sy / sd * kick;
                }
            }
            // Critically-damped-ish spring home.
            s.vx += (-s.ox * 38 - s.vx * 7.5f) * dt;
            s.vy += (-s.oy * 38 - s.vy * 7.5f) * dt;
            s.ox += s.vx * dt;
            s.oy += s.vy * dt;
        }
        var m = g.getMatrices();
        for (Star s : stars) {
            float twinkle = .45f + .55f * (float)Math.pow(.5 + .5 * Math.sin(t * s.speed + s.phase), 2);
            int color = s.warm > .82f ? mix(accent, 0xFFFFFFFF, .55f) : 0xFFFFFFFF;
            float a = twinkle * (.3f + .6f * s.depth) * starAlpha;
            float moved = Math.min(1, (Math.abs(s.vx) + Math.abs(s.vy)) / 120);
            a = Math.min(1, a + moved * .5f);
            if (a < .02f) continue;
            float size = s.depth > .9f ? 3.4f : 2.2f + s.depth;
            KothMenuSprites.draw(g, KothMenuSprites.Sprite.GLOW, s.nx * width + s.ox, s.ny * height + s.oy, size,
                alpha(moved > .3f ? mix(color, accent, moved) : color, Math.min(1, a * 1.2f)));
        }

        // Shockwave rings: 56 dots on an expanding circle, fading as they go.
        for (Iterator<Wave> it = waves.iterator(); it.hasNext(); ) {
            Wave w = it.next();
            w.age += dt;
            float life = .7f, p = w.age / life;
            if (p >= 1) { it.remove(); continue; }
            float r = 6 + ease(p) * 120, a = (1 - p) * .55f;
            for (int i = 0; i < 56; i++) {
                double ang = i / 56.0 * Math.PI * 2;
                KothMenuSprites.draw(g, KothMenuSprites.Sprite.GLOW, w.x + (float)Math.cos(ang) * r, w.y + (float)Math.sin(ang) * r,
                    2.2f, alpha(mix(accent, 0xFFFFFFFF, .3f), Math.min(1, a * 1.3f)));
            }
        }

        // Shooting stars.
        if (clock >= nextShooting) {
            spawnShooting(0);
            nextShooting = clock + 18 + random.nextDouble() * 30;
        }
        for (Iterator<Shooting> it = shooting.iterator(); it.hasNext(); ) {
            Shooting s = it.next();
            s.age += dt;
            if (s.age < 0) continue;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            if (s.age > s.life || s.caught || s.x > width + 80 || s.y > height + 80) { it.remove(); continue; }
            float fade = Math.min(1, s.age / .15f) * Math.min(1, (s.life - s.age) / .3f);
            float len = (float)Math.sqrt(s.vx * s.vx + s.vy * s.vy);
            float ux = s.vx / len, uy = s.vy / len;
            for (int i = 0; i < 26; i++) {
                float f = i / 26f;
                int c = i < 3 ? 0xFFFFFFFF : mix(0xFFFFFFFF, accent, f);
                KothMenuSprites.draw(g, KothMenuSprites.Sprite.GLOW, s.x - ux * i * 2.2f, s.y - uy * i * 2.2f,
                    (i < 2 ? 4f : 2.8f) * (1 - f * .45f), alpha(c, fade * (1 - f)));
            }
            // Clickable halo on the head.
            m.pushMatrix();
            m.translate(s.x - 3, s.y - 3);
            paint().fadingPanel(g, 0, 0, 7, 7, 3, alpha(accent, .35f), 0, Math.round(255 * fade));
            m.popMatrix();
        }

        // Catch-the-star: a bright, pulsing four-point star appears now and then; click it before it fades.
        if (playing) {
            if (bright == null && clock >= nextBright) {
                bright = new Bright();
                bright.x = width * (.12f + random.nextFloat() * .76f);
                bright.y = height * (.12f + random.nextFloat() * .62f);
                bright.life = Math.max(1.6f, 3.4f - combo * .12f);
            }
            if (bright != null) {
                bright.age += dt;
                if (bright.caught) {
                    bright = null;
                } else if (bright.age > bright.life) {
                    bright = null;
                    combo = 0;
                    nextBright = clock + 2 + random.nextDouble() * 4;
                } else {
                    drawBright(g, bright, accent, t);
                }
            }
        }

        // Particles (trail + bursts).
        for (Iterator<Particle> it = particles.iterator(); it.hasNext(); ) {
            Particle p = it.next();
            p.life -= dt;
            if (p.life <= 0) { it.remove(); continue; }
            p.vx *= (float)Math.exp(-dt * 3);
            p.vy = p.vy * (float)Math.exp(-dt * 3) + 14 * dt;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            float a = p.life / p.max;
            KothMenuSprites.draw(g, KothMenuSprites.Sprite.GLOW, p.x, p.y, p.size * 2.2f, alpha(p.color, a * a));
        }
    }

    private void drawBright(DrawContext g, Bright b, int accent, double t) {
        float in = ease(b.age / .35f), out = Math.min(1, (b.life - b.age) / .5f);
        float a = in * out;
        float pulse = .5f + .5f * (float)Math.sin(t * 7);
        var m = g.getMatrices();
        m.pushMatrix();
        m.translate(b.x, b.y);
        paint().fadingPanel(g, -7, -7, 15, 15, 7, alpha(accent, .22f), 0, Math.round(255 * a * (.6f + .4f * pulse)));
        int core = mix(accent, 0xFFFFFFFF, .65f);
        float arm = 3 + 2 * pulse;
        KothMenuSprites.draw(g, KothMenuSprites.Sprite.SPARKLE, 0, 0, arm * 2 + 2, alpha(core, a * .95f));
        KothMenuSprites.draw(g, KothMenuSprites.Sprite.GLOW, 0, 0, 4, alpha(0xFFFFFFFF, a));
        // Countdown ring: dots disappear as time runs out.
        int dots = 16;
        int left = Math.round(dots * (1 - b.age / b.life));
        for (int i = 0; i < left; i++) {
            double ang = -Math.PI / 2 + i / (double)dots * Math.PI * 2;
            KothMenuSprites.draw(g, KothMenuSprites.Sprite.DOT, (float)Math.cos(ang) * 9, (float)Math.sin(ang) * 9, 1.4f, alpha(accent, a * .8f));
        }
        m.popMatrix();
    }

    private void spawnShooting(float delay) {
        var s = new Shooting();
        s.x = -40 + random.nextFloat() * 260;
        s.y = -30 + random.nextFloat() * 90;
        double ang = Math.toRadians(22 + random.nextDouble() * 18);
        float v = 210 + random.nextFloat() * 90;
        s.vx = (float)(Math.cos(ang) * v);
        s.vy = (float)(Math.sin(ang) * v);
        s.age = -delay;
        s.life = 2.6f;
        shooting.add(s);
        if (delay == 0) KothUiSounds.whoosh();
    }
}
