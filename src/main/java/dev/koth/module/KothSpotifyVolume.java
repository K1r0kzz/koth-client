package dev.koth.module;

import java.util.Locale;

/**
 * Spotify's own volume in the Windows volume mixer (per-app Core Audio session), so the game and other apps keep
 * theirs. {@link KothSpotifyAudio} reads and sets it inside the game.
 * Drags send only the latest value, so a fast slider never queues up commands.
 */
public final class KothSpotifyVolume {
    private static volatile float volume = -1;
    private static volatile long setAt;

    private KothSpotifyVolume() {}

    /** Last known volume 0-1, or -1 when unknown. Right after a change it shows the value you set. */
    public static float volume() { return volume; }

    /** Keeps the volume up to date while it is shown. */
    public static void refresh() {
        if (KothSpotifyAudio.failed()) {
            volume = -1;
            return;
        }
        KothSpotifyAudio.touch();
        float known = KothSpotifyAudio.volume();
        if (System.nanoTime() - setAt > 600_000_000L) volume = known;
    }

    /** Sets Spotify's volume; consecutive calls collapse into the last one. */
    public static void set(float value) {
        if (!windows() || KothSpotifyAudio.failed()) return;
        float clamped = Math.clamp(value, 0f, 1f);
        volume = clamped;
        setAt = System.nanoTime();
        KothSpotifyAudio.setVolume(clamped);
    }

    public static void adjust(float delta) {
        if (volume < 0) return;
        set(volume + delta);
    }

    private static boolean windows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }
}
