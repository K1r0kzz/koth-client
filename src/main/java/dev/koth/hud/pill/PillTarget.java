package dev.koth.hud.pill;

import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;

/**
 * Combat target card: rounded head, name, health value and an animated health bar.
 *
 * Measured on the reference (GUI units): card 102 x 30 radius 5, head 20 x 20 at (5, 5) radius 2.5, name Inter 7,
 * health Inter SemiBold 6 ending at 96, bar 65.5 x 3 at (29.5, 18.5).
 */
public final class PillTarget {
    private PillTarget() {}

    public static final int WIDTH = 102, HEIGHT = 30;
    /** Neutral near-black, unlike the violet PillKit fills (observed 12,12,12 over 22,17,19). */
    public static final int FILL = 0xEB0B0B0B;

    private static final int HEAD_X = 5, HEAD_Y = 5, HEAD = 20;
    private static final int NAME_X = 30, NAME_Y = 6, NAME_SIZE = 7;
    private static final int HEALTH_RIGHT = 96, HEALTH_Y = 8, HEALTH_SIZE = 6;
    /** Half GUI units: the bar sits on odd screenshot pixels. */
    private static final int BAR_X = 59, BAR_Y = 37, BAR_W = 131, BAR_H = 6;
    /** Head corner radius in half GUI units. */
    private static final int CORNER = 5;

    private static final long KEEP = 2_000_000_000L;
    private static final long TRAIL_HOLD = 350_000_000L;

    public record Data(LivingEntity entity, String name, float health, float maxHealth) {}

    private static LivingEntity target;
    private static long targetSeen;

    private static int shownId = Integer.MIN_VALUE;
    private static float shown, trail, lastRatio;
    private static long lastFrame, trailHold;

    private static int healthTenths = Integer.MIN_VALUE;
    private static String healthText = "";

    /** Same rule as the old TARGET widget: the living entity last under the crosshair, kept 2 s and up to 32 blocks. Null = hide. */
    public static Data sample(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) {
            target = null;
            return null;
        }
        long now = System.nanoTime();
        if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity living
            && living != mc.player && living.isAlive()) {
            target = living;
            targetSeen = now;
        }
        if (target != null && (!target.isAlive() || target.getEntityWorld() != mc.world
            || mc.player.distanceTo(target) > 32 || now - targetSeen > KEEP)) target = null;
        return target == null ? null : data(target);
    }

    /** HUD editor: the local player, or a placeholder when no world is loaded. */
    public static Data preview(MinecraftClient mc) {
        return mc.player == null ? new Data(null, "Player", 20, 20) : data(mc.player);
    }

    private static Data data(LivingEntity entity) {
        return new Data(entity, entity.getName().getString(), entity.getHealth(), entity.getMaxHealth());
    }

    public static int width(KothTypography type, Data data) { return WIDTH; }

    public static int height(Data data) { return HEIGHT; }

    /** Draws with the top-left at (0, 0). {@code motion} false makes the bar jump to its value. */
    public static void draw(DrawContext g, KothPaint paint, KothTypography type, int accent, Data data, boolean motion) {
        if (data == null) return;
        accent |= 0xFF000000;
        animate(data, motion);

        PillKit.card(g, paint, 0, 0, WIDTH, HEIGHT, 5, FILL);
        if (data.entity() instanceof PlayerEntity player) head(g, player);
        else {
            PillKit.card(g, paint, HEAD_X, HEAD_Y, HEAD, HEAD, 3, 0x18FFFFFF);
            PillKit.icon(g, paint, PillKit.Icons.SWORDS, HEAD_X + 5, HEAD_Y + 5, 10, accent);
        }

        String health = healthText(data.health());
        int healthX = HEALTH_RIGHT - type.width(health, HEALTH_SIZE, true);
        type.draw(g, type.fit(data.name(), healthX - 4 - NAME_X, NAME_SIZE, false), NAME_X, NAME_Y, NAME_SIZE, PillKit.INK, false);
        type.draw(g, health, healthX, HEALTH_Y, HEALTH_SIZE, accent, true);

        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.scale(.5f, .5f);
        int lost = Math.round(BAR_W * trail), now = Math.round(BAR_W * shown);
        if (lost > now) bar(g, paint, lost, 0xA6000000 | KothPaint.mix(accent, 0xFFFFFFFF, .45f) & 0xFFFFFF);
        if (now > 0) bar(g, paint, now, accent);
        pose.popMatrix();
    }

    private static void bar(DrawContext g, KothPaint paint, int width, int color) {
        paint.fadingPanel(g, BAR_X, BAR_Y, Math.max(2, width), BAR_H, 3, color, 0, 255);
    }

    private static void animate(Data data, boolean motion) {
        float ratio = Math.clamp(data.health() / Math.max(1, data.maxHealth()), 0, 1);
        int id = data.entity() == null ? -1 : data.entity().getId();
        long now = System.nanoTime();
        float dt = Math.min(.1f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        if (id != shownId || !motion) {
            shownId = id;
            shown = trail = lastRatio = ratio;
            return;
        }
        if (ratio < lastRatio) trailHold = now + TRAIL_HOLD;
        lastRatio = ratio;
        shown += (ratio - shown) * (1 - (float)Math.exp(-14 * dt));
        if (now >= trailHold) trail += (ratio - trail) * (1 - (float)Math.exp(-6 * dt));
        trail = Math.max(trail, shown);
    }

    private static String healthText(float health) {
        int tenths = Math.round(health * 10);
        if (tenths != healthTenths) {
            healthTenths = tenths;
            healthText = String.format(Locale.ROOT, "%.1f", tenths / 10f);
        }
        return healthText;
    }

    private static void head(DrawContext g, PlayerEntity player) {
        var network = MinecraftClient.getInstance().getNetworkHandler();
        var entry = network == null ? null : network.getPlayerListEntry(player.getUuid());
        var skin = entry == null ? DefaultSkinHelper.getSkinTextures(player.getUuid()) : entry.getSkinTextures();
        Identifier texture = skin.body().texturePath();
        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(HEAD_X, HEAD_Y);
        pose.scale(.5f, .5f);
        face(g, texture, 40);
        face(g, texture, 200);
        pose.popMatrix();
    }

    /**
     * One 8 x 8 skin layer as a rounded 40 x 40 half-unit square. The corners are cut from the texture itself, row by
     * row with a partly transparent edge pixel, because the card behind is translucent and cannot be painted over them.
     */
    private static void face(DrawContext g, Identifier texture, int u) {
        int size = HEAD * 2;
        strip(g, texture, u, 0, CORNER, size, size - CORNER * 2, 0xFFFFFFFF);
        for (int row = 0; row < CORNER; row++) {
            double rise = CORNER - row - .5;
            double cut = CORNER - Math.sqrt(CORNER * CORNER - rise * rise);
            int inset = (int)Math.ceil(cut);
            int edge = (int)Math.round((inset - cut) * 255) << 24 | 0xFFFFFF;
            for (int y : new int[]{row, size - 1 - row}) {
                strip(g, texture, u, inset, y, size - inset * 2, 1, 0xFFFFFFFF);
                strip(g, texture, u, inset - 1, y, 1, 1, edge);
                strip(g, texture, u, size - inset, y, 1, 1, edge);
            }
        }
    }

    /** The 64 x 64 skin is addressed as 320 x 320, so one half unit is one texture unit. */
    private static void strip(DrawContext g, Identifier texture, int u, int x, int y, int w, int h, int color) {
        g.drawTexture(RenderPipelines.GUI_TEXTURED, texture, x, y, (float)(u + x), (float)(40 + y), w, h, w, h, 320, 320, color);
    }
}
