package dev.koth.module.emote;

import dev.koth.client.KothClient;
import dev.koth.config.KothSettings;
import dev.koth.module.KothRuntimeModules;
import dev.koth.ui.KothUiSounds;
import dev.koth.ui.screen.KothEmoteWheelScreen;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.particle.ParticleTypes;
import org.lwjgl.glfw.GLFW;

/**
 * Runtime controller for KOTH's 90-dance 3D Emotes module:
 * active emote playback, smooth blend-in/out, Auto Third-Person camera restore,
 * Stop-on-Move, traversal dances, epic dance particles, live 3D wheel preview registry,
 * and direct per-dance + module keybinds.
 */
public final class KothEmotes {
    public static final String MODULE = "Emotes";

    private record PreviewRequest(EmoteCatalog.Emote emote, long startedAtNs) {}

    private static final Map<PlayerEntityRenderState, PreviewRequest> PREVIEWS =
        Collections.synchronizedMap(new WeakHashMap<>());

    private static EmoteCatalog.Emote activeEmote;
    private static long startedAtNs;
    private static EmoteCatalog.Emote fadingEmote;
    private static long fadeStartedNs;
    private static double fadeFrozenElapsed;
    private static Perspective savedPerspective;
    private static boolean changedPerspective;
    private static int particleTick;

    // Rising-edge key state tracking for module bind & per-emote direct hotkeys
    private static final Set<Integer> pressedKeys = new HashSet<>();
    private static KeyBinding wheelKeyBinding;

    private KothEmotes() {}

    public static void setWheelKeyBinding(KeyBinding binding) {
        wheelKeyBinding = binding;
    }

    public static KeyBinding wheelKeyBinding() {
        return wheelKeyBinding;
    }

    public static boolean isPlaying() {
        return activeEmote != null;
    }

    public static EmoteCatalog.Emote activeEmote() {
        return activeEmote;
    }

    /** Opens the Fortnite-style radial Emote Wheel over {@code parent}. */
    public static void openWheel(Screen parent) {
        var client = MinecraftClient.getInstance();
        var settings = KothClient.settings();
        if (client == null || settings == null) return;
        if (client.currentScreen instanceof KothEmoteWheelScreen) return;
        client.setScreen(new KothEmoteWheelScreen(settings, parent));
    }

    /** Plays an emote immediately in-game (handles Auto Third-Person + sound + notice). */
    public static void play(EmoteCatalog.Emote emote) {
        if (emote == null) return;
        var client = MinecraftClient.getInstance();
        var settings = KothClient.settings();
        activeEmote = emote;
        fadingEmote = null;
        startedAtNs = System.nanoTime();
        particleTick = 0;

        // Ensure module state reflects active emoting cleanly without recursion
        if (settings != null) {
            var state = settings.preferences.modules.computeIfAbsent(MODULE, ignored -> new KothSettings.ModuleState());
            state.enabled = true;
            state.explicitlySet = true;
        }

        if (client != null && client.player != null && autoThirdPerson()) {
            Perspective current = client.options.getPerspective();
            if (!changedPerspective) {
                savedPerspective = current;
                changedPerspective = true;
            }
            Perspective target = "Back".equals(KothRuntimeModules.choice(MODULE, "Camera View", "Front"))
                ? Perspective.THIRD_PERSON_BACK
                : Perspective.THIRD_PERSON_FRONT;
            if (current != target) client.options.setPerspective(target);
        }

        KothUiSounds.sparkle();
        if (settings != null) {
            settings.notices.add("emote:" + emote.id(), "Emote: " + emote.name(), true);
        }
    }

    /** Stops the currently playing emote with a smooth fade-out and restores camera perspective. */
    public static void stop(boolean silent) {
        if (activeEmote != null) {
            fadingEmote = activeEmote;
            fadeFrozenElapsed = ((System.nanoTime() - startedAtNs) / 1_000_000_000.0) * danceSpeed();
            fadeStartedNs = System.nanoTime();
            activeEmote = null;
        }
        var settings = KothClient.settings();
        if (settings != null) {
            var state = settings.preferences.modules.get(MODULE);
            if (state != null) state.enabled = false;
        }
        restorePerspective();
        if (!silent) KothUiSounds.panelClose();
    }

    public static void toggle(EmoteCatalog.Emote emote) {
        if (emote == null) return;
        if (activeEmote != null && activeEmote.id().equals(emote.id())) stop(false);
        else play(emote);
    }

    private static void restorePerspective() {
        var client = MinecraftClient.getInstance();
        if (changedPerspective && savedPerspective != null && client != null && client.options != null) {
            client.options.setPerspective(savedPerspective);
        }
        changedPerspective = false;
        savedPerspective = null;
    }

    /** Tags a GUI preview PlayerEntityRenderState so the Fortnite Emote Wheel animates it live! */
    public static void tagPreview(PlayerEntityRenderState state, EmoteCatalog.Emote emote, long previewStartNs) {
        if (state == null) return;
        if (emote == null) PREVIEWS.remove(state);
        else PREVIEWS.put(state, new PreviewRequest(emote, previewStartNs));
    }

    /** Clears all GUI preview tags when the Emote Wheel closes so in-world state is never affected. */
    public static void clearPreviews() {
        PREVIEWS.clear();
    }

    /**
     * Resolves the 3D emote pose for either a live Emote Wheel 3D avatar preview
     * OR the local player in-world. Returns null when no emote applies.
     */
    public static EmotePose resolvePose(PlayerEntityRenderState state) {
        if (state == null) return null;
        PreviewRequest preview = PREVIEWS.get(state);
        if (preview != null && preview.emote() != null) {
            double elapsed = ((System.nanoTime() - preview.startedAtNs()) / 1_000_000_000.0) * danceSpeed();
            float blend = (float) Math.clamp(elapsed / 0.14, 0.0, 1.0);
            return EmoteAnimator.evaluate(preview.emote(), Math.max(0.0, elapsed), blend);
        }
        var client = MinecraftClient.getInstance();
        if (client == null || client.player == null || state.id != client.player.getId()) return null;

        if (activeEmote != null) {
            double rawSec = (System.nanoTime() - startedAtNs) / 1_000_000_000.0;
            float blendIn = (float) Math.clamp(rawSec / 0.18, 0.0, 1.0);
            return EmoteAnimator.evaluate(activeEmote, rawSec * danceSpeed(), blendIn);
        }
        if (fadingEmote != null) {
            double fadeSec = (System.nanoTime() - fadeStartedNs) / 1_000_000_000.0;
            if (fadeSec >= 0.16) {
                fadingEmote = null;
                return null;
            }
            float blendOut = (float) (1.0 - fadeSec / 0.16);
            return EmoteAnimator.evaluate(fadingEmote, fadeFrozenElapsed + fadeSec * 0.4, blendOut);
        }
        return null;
    }

    public static void tick(MinecraftClient client) {
        if (client == null) return;
        var settings = KothClient.settings();
        if (settings == null) return;

        // 1. Dedicated Emote Wheel Minecraft KeyBinding (default B)
        if (wheelKeyBinding != null) {
            while (wheelKeyBinding.wasPressed()) {
                if (client.player != null && client.currentScreen == null) {
                    openWheel(null);
                }
            }
        }

        // 2. Module keybind & per-emote direct hotkeys when in-world with no screen open
        if (client.player != null && client.currentScreen == null) {
            long win = client.getWindow().getHandle();
            int modKey = settings.preferences.emoteModuleKey;
            if (modKey > 0 && pollRisingEdge(win, modKey)) {
                openWheel(null);
                return;
            }
            if (!settings.preferences.emoteKeybinds.isEmpty()) {
                for (var entry : settings.preferences.emoteKeybinds.entrySet()) {
                    Integer code = entry.getValue();
                    if (code != null && code > 0 && pollRisingEdge(win, code)) {
                        EmoteCatalog.Emote e = EmoteCatalog.byId(entry.getKey());
                        if (e != null) {
                            toggle(e);
                            break;
                        }
                    }
                }
            }
            // Release any stale held codes not currently active
            pressedKeys.removeIf(code -> !isCodeDown(win, code));
        } else {
            pressedKeys.clear();
        }

        // 3. Active emote lifecycle (Stop On Move, Non-Loop auto-finish, Particles)
        if (activeEmote == null) return;
        if (client.player == null || client.world == null) {
            stop(true);
            return;
        }

        double elapsed = ((System.nanoTime() - startedAtNs) / 1_000_000_000.0) * danceSpeed();
        if (!loopDances() && elapsed >= activeEmote.cycleSec()) {
            stop(true);
            return;
        }

        // Stop non-traversal emotes cleanly when player presses movement keys (after a 300ms grace period)
        if (stopOnMove() && !activeEmote.traversal() && client.currentScreen == null
            && (System.nanoTime() - startedAtNs) > 300_000_000L) {
            boolean moving = client.options.forwardKey.isPressed()
                || client.options.backKey.isPressed()
                || client.options.leftKey.isPressed()
                || client.options.rightKey.isPressed()
                || client.options.jumpKey.isPressed()
                || client.options.sneakKey.isPressed();
            if (moving) {
                stop(true);
                return;
            }
        }

        // Subtle stylish particles for epic & music emotes!
        if (emoteParticles() && (activeEmote.epic() || "Music".equals(activeEmote.category()))) {
            particleTick++;
            if (particleTick % 3 == 0) {
                double px = client.player.getX();
                double py = client.player.getY();
                double pz = client.player.getZ();
                double angle = particleTick * 0.45;
                double rad = 0.65;
                if ("Music".equals(activeEmote.category())) {
                    client.world.addParticleClient(ParticleTypes.NOTE,
                        px + Math.cos(angle) * rad, py + 1.55 + 0.25 * Math.sin(angle), pz + Math.sin(angle) * rad,
                        (particleTick % 12) / 12.0, 0.0, 0.0);
                } else if ("Combat".equals(activeEmote.category())) {
                    client.world.addParticleClient(ParticleTypes.ELECTRIC_SPARK,
                        px + Math.cos(angle) * rad, py + 0.55 + (particleTick % 10) * 0.12, pz + Math.sin(angle) * rad,
                        0.0, 0.04, 0.0);
                } else {
                    client.world.addParticleClient(ParticleTypes.END_ROD,
                        px + Math.cos(angle) * rad, py + 0.45 + 0.65 * Math.abs(Math.sin(angle * 0.5)), pz + Math.sin(angle) * rad,
                        0.0, 0.02, 0.0);
                }
            }
        }
    }

    private static boolean pollRisingEdge(long win, int code) {
        boolean down = isCodeDown(win, code);
        if (down) return pressedKeys.add(code);
        pressedKeys.remove(code);
        return false;
    }

    private static boolean isCodeDown(long win, int code) {
        if (code >= 1000) return GLFW.glfwGetMouseButton(win, code - 1000) == GLFW.GLFW_PRESS;
        return GLFW.glfwGetKey(win, code) == GLFW.GLFW_PRESS;
    }

    // ---- Module setting readers & favorites / keybinds ------------------------------------------

    public static boolean autoThirdPerson() { return KothRuntimeModules.flag(MODULE, "Auto Third-Person", true); }
    public static boolean stopOnMove() { return KothRuntimeModules.flag(MODULE, "Stop On Move", true); }
    public static boolean loopDances() { return KothRuntimeModules.flag(MODULE, "Loop Dances", true); }
    public static boolean emoteParticles() { return KothRuntimeModules.flag(MODULE, "Emote Particles", true); }
    public static boolean wheelHoldMode() { return KothRuntimeModules.flag(MODULE, "Wheel Hold Mode", false); }
    public static float danceSpeed() { return (float) KothRuntimeModules.number(MODULE, "Dance Speed", 1.0, 0.4, 2.0); }

    public static boolean isFavorite(String emoteId) {
        var s = KothClient.settings();
        return s != null && s.preferences.favoriteEmotes.contains(emoteId);
    }

    public static boolean toggleFavorite(String emoteId) {
        var s = KothClient.settings();
        if (s == null || emoteId == null) return false;
        boolean added;
        if (s.preferences.favoriteEmotes.contains(emoteId)) {
            s.preferences.favoriteEmotes.remove(emoteId);
            added = false;
        } else {
            s.preferences.favoriteEmotes.add(emoteId);
            added = true;
        }
        s.save();
        return added;
    }

    public static int keybindFor(String emoteId) {
        var s = KothClient.settings();
        if (s == null || emoteId == null) return -1;
        return s.preferences.emoteKeybinds.getOrDefault(emoteId, -1);
    }

    public static void setKeybind(String emoteId, int code) {
        var s = KothClient.settings();
        if (s == null || emoteId == null) return;
        if (code <= 0) {
            s.preferences.emoteKeybinds.remove(emoteId);
        } else {
            // Keep 1-to-1 cleanliness: remove this code from any previous emote before assigning
            s.preferences.emoteKeybinds.values().removeIf(existing -> existing != null && existing == code);
            s.preferences.emoteKeybinds.put(emoteId, code);
        }
        s.save();
    }

    public static boolean action(String key) {
        if ("Open Emote Wheel".equals(key)) {
            openWheel(null);
            return true;
        }
        if ("Stop Current Emote".equals(key)) {
            stop(false);
            return true;
        }
        return false;
    }
}
