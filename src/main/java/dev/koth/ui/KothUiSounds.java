package dev.koth.ui;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.screen.*;

import com.google.gson.JsonPrimitive;
import dev.koth.module.KothRuntimeModules;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/**
 * KOTH interface sounds (assets/kothclient/sounds/ui): short, matte cues that play on the frame of the
 * input. They are on by default; the "Client Sounds" module only tunes volume and turns groups off.
 * Every cue gets a tiny random pitch change so repeated clicks never sound robotic.
 */
public final class KothUiSounds {
    private static final String MODULE = "Client Sounds";
    private static long lastPlayed, lastHover;
    private static int played;
    /** No sounds while true: a GUI is being drawn for a picture, not opened (GuiShot). */
    public static boolean muted;

    private KothUiSounds() {}

    public static void hover() {
        long now = System.nanoTime();
        if (now - lastHover < 45_000_000L || !group("Hover Sound")) return;
        lastHover = now;
        play("ui.hover", 1, option("Hover Volume", .45) * .7f * interfaceVolume());
    }

    public static void click() { play("ui.click", 1, volume()); }
    public static void category() { if (group("Category Click Sound")) play("ui.tab", 1, volume()); }
    public static void card() { panelOpen(); }
    public static void panelOpen() { if (group("Module Card Sound")) play("ui.panel_open", 1, volume() * .85f); }
    public static void panelClose() { if (group("Module Card Sound")) play("ui.panel_close", 1, volume() * .8f); }
    public static void keyLatch() { play("ui.key_latch", 1, volume()); }
    public static void reject() { play("ui.reject", 1, volume()); }
    public static void slider() { play("ui.slider", 1, volume() * .6f); }

    private static long lastSliderTick;

    /** Pitch-scaled tactile detent while dragging sliders (0..1 maps 0.86x -> 1.28x pitch, throttled). */
    public static void sliderDetent(float normalized) {
        var settings = dev.koth.client.KothClient.settings();
        if (settings != null && !settings.preferences.dropdownAudioHaptics) return;
        long now = System.nanoTime();
        if (now - lastSliderTick < 38_000_000L) return;
        lastSliderTick = now;
        float pitch = .86f + Math.clamp(normalized, 0f, 1f) * .42f;
        play("ui.slider", pitch, volume() * .48f);
    }

    /** Crisp magnetic click when a dragged column snaps onto an alignment guide. */
    public static void snapLock() {
        var settings = dev.koth.client.KothClient.settings();
        if (settings != null && !settings.preferences.dropdownAudioHaptics) return;
        play("ui.pluck", 1.34f, volume() * .55f);
    }

    /** Soft pentatonic glass chime as you sweep across Radial Ring slices. */
    public static void radialSweep(int sliceIndex) {
        var settings = dev.koth.client.KothClient.settings();
        if (settings != null && !settings.preferences.dropdownAudioHaptics) return;
        float[] pentatonic = {.89f, 1.0f, 1.12f, 1.26f, 1.33f, 1.50f, 1.68f, 1.78f};
        float pitch = pentatonic[Math.floorMod(sliceIndex, pentatonic.length)];
        play("ui.pluck", pitch, volume() * .46f);
    }

    /** Climbing velvety pop for multi-select combos and favorite stars. */
    public static void comboPop(int count) {
        var settings = dev.koth.client.KothClient.settings();
        if (settings != null && !settings.preferences.dropdownAudioHaptics) return;
        float pitch = .92f + Math.min(8, Math.max(0, count)) * .065f;
        pop(pitch);
    }

    /**
     * The welcome chime (a rising bell arpeggio, assets/kothclient/sounds/ui/welcome.ogg) when the client has started.
     * Played without pitch jitter so the chord stays in tune; at most once every 2 seconds.
     */
    public static void welcome() {
        long now = System.nanoTime();
        if (now - lastWelcome < 2_000_000_000L || !group("Welcome Voice")) return;
        lastWelcome = now;
        var event = SoundEvent.of(Identifier.of("kothclient", "ui.welcome"));
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(event, 1, Math.min(1, volume() * 1.15f)));
    }
    private static long lastWelcome;

    // ---- main menu cues (assets/kothclient/sounds/ui): all synthesized bells and textures, same family as the welcome chime.
    /** Soft glassy pluck: clicking the empty background. */
    public static void pluck(float pitch) { play("ui.pluck", pitch, volume() * .75f); }
    /** Two-tone ping: a star caught; pitch climbs with the combo. */
    public static void starCaught(float pitch) { playAlways("ui.catch", pitch, volume() * .8f); }
    /** Rising sparkle: a secret found. */
    public static void sparkle() { playAlways("ui.sparkle", 1, volume() * .9f); }
    /** Whisper of air: a shooting star crossing. */
    public static void whoosh() { playAlways("ui.whoosh", 1, volume() * .45f); }

    /** The PvP GUI opening (played from its constructor, before it is the current screen). */
    public static void pvpOpen() { playAlways("pvp.whoosh", 1, volume() * .7f); }

    /** Cues the PvP GUI has its own, quieter and drier version of (assets/kothclient/sounds/pvp/). */
    private static final java.util.Set<String> PVP_CUES = java.util.Set.of("ui.hover", "ui.click", "ui.tab", "ui.toggle_on",
        "ui.toggle_off", "ui.slider", "ui.key_latch", "ui.reject", "ui.panel_open", "ui.panel_close", "ui.whoosh");

    /** "ui.x" becomes "pvp.x" while the PvP GUI is open, for the cues it has; anything else is unchanged. */
    private static String styled(String sound) {
        if (!PVP_CUES.contains(sound)) return sound;
        var screen = MinecraftClient.getInstance().currentScreen;
        return screen instanceof dev.koth.ui.screen.KothPvpGui ? "pvp." + sound.substring(3) : sound;
    }
    /** Velvety pop: letters jumping, Snake eating. */
    public static void pop(float pitch) { playAlways("ui.pop", pitch, volume() * .7f); }

    /** Like {@link #play} without the same-instant guard, for cues that may land together with a click. */
    private static void playAlways(String sound, float pitch, float volume) {
        if (muted) return;
        played++;
        float jitter = 1 + (float)ThreadLocalRandom.current().nextDouble(-.02, .02);
        var event = SoundEvent.of(Identifier.of("kothclient", styled(sound)));
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(event, Math.clamp(pitch * jitter, .5f, 2f), volume));
    }

    public static void toggle(String module, boolean enabled) {
        if (MODULE.equals(module) || !group("Module Sound")) return;
        // Directional pitch: enabling lands slightly higher, disabling slightly lower.
        play(enabled ? "ui.toggle_on" : "ui.toggle_off", enabled ? 1.03f : .97f, volume());
    }

    /** A counter that changes whenever a cue plays, so callers can tell whether an action made a sound. */
    public static int playedCount() { return played; }

    private static float volume() {
        return Math.clamp(option("Volume", 1.0) / 1.7f, .05f, 1.2f) * .8f * interfaceVolume();
    }

    /** The "Interface volume" preference (0-200 %), so the GUI sounds can sit louder than the game in recordings. */
    private static float interfaceVolume() {
        var settings = dev.koth.client.KothClient.settings();
        return settings == null ? 1 : Math.clamp(settings.preferences.uiVolume, 0, 200) / 100f;
    }

    private static boolean group(String setting) {
        if (!KothRuntimeModules.enabled(MODULE)) return true;
        return KothRuntimeModules.settingValue(MODULE, setting, new JsonPrimitive(true)).getAsBoolean();
    }

    private static float option(String key, double fallback) {
        var current = KothRuntimeModules.settingValue(MODULE, key, new JsonPrimitive(fallback));
        try {
            return current.getAsFloat();
        } catch (RuntimeException notNumber) {
            return (float)fallback;
        }
    }

    private static void play(String sound, float pitch, float volume) {
        if (muted) return;
        long now = System.nanoTime();
        // Two cues in the same instant would stack into a muddy click; keep the first.
        if (now - lastPlayed < 12_000_000L) return;
        lastPlayed = now;
        played++;
        // Click Sounds module: your chosen (or imported) sound instead of the KOTH cue.
        if (KothClickSounds.replace(sound, pitch, volume)) return;
        float jitter = 1 + (float)ThreadLocalRandom.current().nextDouble(-.025, .025);
        var event = SoundEvent.of(Identifier.of("kothclient", styled(sound)));
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(event, pitch * jitter, volume));
    }
}
