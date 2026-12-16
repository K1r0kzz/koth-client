package dev.koth.hud.pill;

import dev.koth.hud.KothReferenceHud;
import dev.koth.module.KothLyrics;
import dev.koth.module.KothSpotifyBridge;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.util.List;
import net.minecraft.client.gui.DrawContext;

/**
 * Lyrics at the bottom of the music card. The card grows when the song has lyrics and closes again when it has none.
 * The line being sung is white and fills from left to right, the others are dim, and the list glides from line to line.
 * A line wider than the card slides sideways while it is sung. Settings: the Spotify HUD module (Lyrics, Lyrics Lines,
 * Karaoke Fill, Lyrics Offset, Online Lyrics).
 */
public final class PillLyrics {
    private PillLyrics() {}

    private static final int PITCH = 11, BOTTOM = 2, LEFT = 8, SIZE = 7;
    /** The lines start this much inside the player, in the free space under its buttons. */
    static final int TUCK = 6;
    private static final int NOW = 0xFFFFFFFF, DIM = 0x66FFFFFF, UNSUNG = 0x8CFFFFFF;
    private static final long SAMPLE_LENGTH = 12_500;

    /** Shown in the chat editor while nothing plays. */
    private static final KothLyrics.Doc SAMPLE = new KothLyrics.Doc("sample", KothLyrics.State.FOUND, List.of(
        new KothLyrics.Line(0, "The lyrics show up here"), new KothLyrics.Line(2500, "One line after another"),
        new KothLyrics.Line(5000, "In time with the song"), new KothLyrics.Line(7500, ""),
        new KothLyrics.Line(10_000, "Until it ends")), true);

    private static KothLyrics.Doc doc = SAMPLE;
    private static long position, duration;
    private static float open;
    private static float scroll = Float.NaN;
    private static String scrollKey = "";
    private static long lastFrame;

    /** Once per frame, before the card is measured: finds the song's lyrics and moves the opening and the scroll. */
    static void update(boolean motion) {
        boolean wanted = KothReferenceHud.flag("Lyrics", true);
        if (wanted) {
            var song = KothSpotifyBridge.snapshot();
            if (song.duration() <= 0) {
                doc = SAMPLE;
                duration = SAMPLE_LENGTH;
                position = System.currentTimeMillis() % SAMPLE_LENGTH;
            } else {
                var found = KothLyrics.get(song.title(), song.artist(), song.duration(), KothReferenceHud.flag("Online Lyrics", true));
                wanted = found.state() == KothLyrics.State.FOUND && !found.lines().isEmpty();
                // Without lyrics the last ones stay while the card closes.
                if (wanted) {
                    doc = found;
                    duration = song.duration();
                    position = song.position() + Math.round(KothReferenceHud.number("Lyrics Offset", 0));
                }
            }
        }
        advance(doc, position, wanted, motion);
    }

    private static void advance(KothLyrics.Doc next, long at, boolean wanted, boolean motion) {
        doc = next;
        position = at;
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 1 : Math.min(.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        float target = wanted ? 1 : 0;
        open = motion ? open + (target - open) * (1 - (float)Math.exp(-dt * 12)) : target;
        if (Math.abs(target - open) < .01f) open = target;
        int index = index();
        if (!motion || !doc.key().equals(scrollKey) || Float.isNaN(scroll) || Math.abs(index - scroll) > 4) scroll = index;
        else scroll += (index - scroll) * (1 - (float)Math.exp(-dt * 11));
        scrollKey = doc.key();
    }

    private static int index() {
        if (doc.synced()) return doc.index(position);
        // Plain lyrics carry no times: follow the progress of the song.
        return (int)(Math.clamp(position / (double)Math.max(1, duration), 0, 1) * Math.max(0, doc.lines().size() - 1));
    }

    private static int lines() { return KothReferenceHud.lyricsLines(); }

    /** How much the lyrics add to the card right now (0 when closed). */
    public static int height() { return Math.round(open * (lines() * PITCH + BOTTOM)); }

    /** How far the card is open for the lyrics: 0 (player only) to 1. */
    static float open() { return open; }

    /** Draws at the origin, {@code width} wide. */
    static void draw(DrawContext g, KothPaint paint, KothTypography type, int width) {
        int height = height();
        if (height < PITCH / 2 || doc.lines().isEmpty()) return;
        int lines = lines(), count = doc.lines().size(), index = index(), room = width - LEFT * 2;
        // From three lines up, the line before stays visible on top.
        int anchor = lines >= 3 ? 1 : 0;
        boolean karaoke = doc.synced() && KothReferenceHud.flag("Karaoke Fill", true);
        boolean intro = doc.synced() && doc.lines().getFirst().start() > 2500;
        int first = (int)Math.floor(scroll) - anchor - 1;
        g.enableScissor(0, 0, width, height + TUCK);
        try {
            for (int i = Math.max(intro ? -1 : 0, first); i <= Math.min(count - 1, first + lines + 2); i++) {
                float slot = i - scroll + anchor;
                float shown = Math.clamp(Math.min(slot + .6f, lines - .4f - slot) / .6f, 0, 1) * open;
                if (shown <= .02f) continue;
                var pose = g.getMatrices();
                pose.pushMatrix();
                pose.translate(0, slot * PITCH);
                line(g, paint, type, i, i == index, karaoke, room, shown);
                pose.popMatrix();
            }
        } finally {
            g.disableScissor();
        }
    }

    private static void line(DrawContext g, KothPaint paint, KothTypography type, int i, boolean current, boolean karaoke, int room, float shown) {
        String text = i < 0 ? "" : doc.lines().get(i).text();
        if (text.isEmpty()) {
            // A pause: three dots that breathe while it lasts.
            for (int d = 0; d < 3; d++) {
                double wave = current ? .3 + .7 * (.5 + .5 * Math.sin(System.nanoTime() / 1e9 * 4.2 - d * .8)) : .4;
                PillKit.dot(g, paint, LEFT + 2 + d * 6, 6, 3, fade(NOW, shown * (float)wave));
            }
            return;
        }
        if (!current) {
            type.draw(g, type.fit(text, room, SIZE, true), LEFT, 2, SIZE, fade(DIM, shown), true);
            return;
        }
        int full = type.width(text, SIZE, true);
        float sung = 1;
        if (doc.synced()) {
            var line = doc.lines().get(i);
            long span = Math.min(doc.end(i, duration) - line.start(), text.length() * 95L + 400);
            sung = Math.clamp((position - line.start()) / (float)Math.max(1, span), 0, 1);
        }
        var pose = g.getMatrices();
        boolean wide = full > room && doc.synced();
        String visible = full > room && !wide ? type.fit(text, room, SIZE, true) : text;
        if (wide) g.enableScissor(LEFT - 2, -2, LEFT + room + 2, PITCH + 2);
        pose.pushMatrix();
        // The singing point stays near the middle of the card.
        if (wide) pose.translate(-Math.clamp(full * sung - room * .5f, 0, full - room), 0);
        if (karaoke && sung < 1) {
            int edge = Math.round(full * sung), done = fade(NOW, shown), todo = fade(UNSUNG, shown);
            type.drawShaded(g, visible, LEFT, 2, SIZE, true,
                column -> column <= edge - 3 ? done : column >= edge + 3 ? todo : mix(done, todo, (column - edge + 3) / 6f));
        } else type.draw(g, visible, LEFT, 2, SIZE, fade(NOW, shown), true);
        pose.popMatrix();
        if (wide) g.disableScissor();
    }

    private static int fade(int color, float amount) {
        return Math.round((color >>> 24) * Math.clamp(amount, 0, 1)) << 24 | color & 0xFFFFFF;
    }

    /** Both are white, so only the opacity changes. */
    private static int mix(int from, int to, float amount) {
        int a = from >>> 24, b = to >>> 24;
        return Math.round(a + (b - a) * amount) << 24 | from & 0xFFFFFF;
    }
}
