package dev.koth.ui.menu;

import static dev.koth.ui.menu.KothMenuStyle.*;

import dev.koth.ui.KothUiSounds;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.SplittableRandom;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

/** Secret Snake on the title screen (type "snake"). Arrows/WASD, Space restarts, Esc closes. */
public final class KothSnake {
    private static final int COLS = 22, ROWS = 14, CELL = 8;
    private final Deque<int[]> body = new ArrayDeque<>();
    private final SplittableRandom random = new SplittableRandom();
    private final IntConsumer bestSaver;
    private int dirX = 1, dirY = 0, nextX = 1, nextY = 0;
    private int foodX, foodY, score, best;
    private boolean dead, started;
    private double accumulator;
    private long openedAt = System.nanoTime(), eatenAt;
    private float eatX, eatY;

    public KothSnake(int best, IntConsumer bestSaver) {
        this.best = best;
        this.bestSaver = bestSaver;
        reset();
    }

    private void reset() {
        body.clear();
        for (int i = 0; i < 4; i++) body.addLast(new int[]{8 - i, ROWS / 2});
        dirX = nextX = 1;
        dirY = nextY = 0;
        score = 0;
        dead = false;
        started = false;
        food();
    }

    private void food() {
        do {
            foodX = random.nextInt(COLS);
            foodY = random.nextInt(ROWS);
        } while (occupied(foodX, foodY));
    }

    private boolean occupied(int x, int y) {
        for (int[] c : body) if (c[0] == x && c[1] == y) return true;
        return false;
    }

    /** Returns false when the panel should close. */
    public boolean key(int key) {
        if (key == GLFW.GLFW_KEY_ESCAPE) return false;
        if (key == GLFW.GLFW_KEY_SPACE && dead) { reset(); KothUiSounds.pop(1f); return true; }
        int x = 0, y = 0;
        if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_W) y = -1;
        else if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_S) y = 1;
        else if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_A) x = -1;
        else if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_D) x = 1;
        else return true;
        if (x == -dirX && y == -dirY) return true;
        nextX = x;
        nextY = y;
        started = true;
        return true;
    }

    private void step() {
        dirX = nextX;
        dirY = nextY;
        int[] head = body.peekFirst();
        int hx = head[0] + dirX, hy = head[1] + dirY;
        if (hx < 0 || hy < 0 || hx >= COLS || hy >= ROWS || occupied(hx, hy) && !(body.peekLast()[0] == hx && body.peekLast()[1] == hy)) {
            dead = true;
            KothUiSounds.reject();
            if (score > best) { best = score; bestSaver.accept(best); }
            return;
        }
        body.addFirst(new int[]{hx, hy});
        if (hx == foodX && hy == foodY) {
            score++;
            eatenAt = System.nanoTime();
            eatX = foodX;
            eatY = foodY;
            KothUiSounds.pop(1f + Math.min(.6f, score * .03f));
            food();
        } else {
            body.removeLast();
        }
    }

    public void render(DrawContext g, int width, int height, float dt) {
        if (started && !dead) {
            accumulator += dt;
            double tick = Math.max(.06, .12 - score * .002);
            while (accumulator >= tick && !dead) { accumulator -= tick; step(); }
        }
        var paint = paint();
        var type = type();
        int accent = accent();
        int w = COLS * CELL + 16, h = ROWS * CELL + 38;
        int x = width / 2 - w / 2, y = height / 2 - h / 2;
        float in = ease((System.nanoTime() - openedAt) / 1e9 / .3);
        g.fill(0, 0, width, height, alpha(0xFF05030A, .55f * in));
        var m = g.getMatrices();
        m.pushMatrix();
        m.translate(0, 12 * (1 - in));
        paint.fadingPanel(g, x, y, w, h, 9, 0xE80E0A16, alpha(accent, .45f), Math.round(255 * in));
        type.draw(g, "SNAKE", x + 9, y + 8, 9, alpha(INK, in), true);
        String sc = score + "  ·  best " + best;
        type.draw(g, sc, x + w - 9 - type.width(sc, 8, false), y + 9, 8, alpha(MUTED, in), false);
        int gx = x + 8, gy = y + 24;
        g.fill(gx, gy, gx + COLS * CELL, gy + ROWS * CELL, alpha(0xFF000000, .35f * in));
        // Food pulses; the snake's tail fades toward the end.
        float pulse = .5f + .5f * (float)Math.sin(System.nanoTime() / 1e9 * 6);
        paint.fadingPanel(g, gx + foodX * CELL + 1, gy + foodY * CELL + 1, CELL - 2, CELL - 2, 3, mix(accent, 0xFFFFFFFF, .3f), 0, Math.round(255 * in * (.7f + .3f * pulse)));
        int i = 0, n = body.size();
        for (int[] c : body) {
            float f = 1 - i / (float)Math.max(1, n) * .6f;
            int color = i == 0 ? 0xFFFFFFFF : mix(accent, 0xFF140E1E, 1 - f);
            g.fill(gx + c[0] * CELL + 1, gy + c[1] * CELL + 1, gx + c[0] * CELL + CELL - 1, gy + c[1] * CELL + CELL - 1, alpha(color, in * (dead ? .45f : 1)));
            i++;
        }
        float eat = 1 - ease((System.nanoTime() - eatenAt) / 1e9 / .35);
        if (eat > 0) paint.fadingPanel(g, gx + Math.round(eatX * CELL) - 3, gy + Math.round(eatY * CELL) - 3, CELL + 6, CELL + 6, 5, 0, alpha(accent, .9f), Math.round(255 * eat));
        String hint = dead ? "Game over  ·  Space to retry" : started ? "Esc to close" : "Arrows or WASD to start";
        type.draw(g, hint, x + w / 2 - type.width(hint, 8, false) / 2, gy + ROWS * CELL + 1 + 2, 8, alpha(dead ? accent : MUTED, in), false);
        m.popMatrix();
    }
}
