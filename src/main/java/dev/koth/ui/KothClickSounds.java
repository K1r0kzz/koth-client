package dev.koth.ui;

import dev.koth.combat.PortModule;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.openal.AL10;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.LoggerFactory;

/**
 * Click Sounds: swaps the KOTH interface sounds (clicks, toggles, tabs, hover, sliders) for another sound, or for
 * your own .ogg file from config/kothclient/sounds. Custom files are decoded once with the game's own Vorbis decoder
 * and played through the game's OpenAL device.
 */
public final class KothClickSounds {
    public static final String NAME = "Click Sounds";
    private static final Module MODULE = new Module();

    private static File loadedFile;
    private static long loadedStamp;
    private static int buffer = -1;
    private static final List<Integer> sources = new ArrayList<>();

    private KothClickSounds() {}

    public static void register(Consumer<PortModule> register) { register.accept(MODULE); }

    /** Called by KothUiSounds for every cue; true when this module played its own sound instead. */
    public static boolean replace(String cue, float pitch, float volume) {
        try {
            if (!MODULE.isEnabled()) return false;
            String group = switch (cue) {
                case "ui.click", "ui.key_latch", "ui.reject" -> "Clicks";
                case "ui.toggle_on", "ui.toggle_off" -> "Toggles";
                case "ui.tab", "ui.panel_open", "ui.panel_close" -> "Tabs";
                case "ui.hover" -> "Hover";
                case "ui.slider" -> "Sliders";
                default -> null;
            };
            if (group == null || !MODULE.replaces(group)) return false;
            float cuePitch = cue.equals("ui.toggle_off") ? .94f : cue.equals("ui.toggle_on") ? 1.06f : 1f;
            play(MODULE.sound(), Math.clamp(pitch * cuePitch * MODULE.pitch(), .5f, 2f), volume * MODULE.volume());
            return true;
        } catch (RuntimeException notReady) {
            return false;
        }
    }

    /** Dashboard buttons. */
    public static boolean action(String key) {
        switch (key) {
            case "Open Sound Folder" -> {
                File folder = folder();
                folder.mkdirs();
                Util.getOperatingSystem().open(folder);
            }
            case "Test Sound" -> play(MODULE.sound(), MODULE.pitch(), .8f * MODULE.volume());
            default -> { return false; }
        }
        return true;
    }

    private static File folder() { return new File(MinecraftClient.getInstance().runDirectory, "config/kothclient/sounds"); }

    private static void play(String sound, float pitch, float volume) {
        var manager = MinecraftClient.getInstance().getSoundManager();
        switch (sound) {
            case "Custom File" -> { if (!playCustom(pitch, volume)) manager.play(PositionedSoundInstance.ui(koth("ui.pluck"), pitch, volume)); }
            case "Pluck" -> manager.play(PositionedSoundInstance.ui(koth("ui.pluck"), pitch, volume));
            case "Vanilla Click" -> manager.play(ui(SoundEvents.UI_BUTTON_CLICK, pitch, volume));
            case "Pling" -> manager.play(ui(SoundEvents.BLOCK_NOTE_BLOCK_PLING, pitch, volume));
            case "Bell" -> manager.play(ui(SoundEvents.BLOCK_NOTE_BLOCK_BELL, pitch, volume));
            case "Hat" -> manager.play(ui(SoundEvents.BLOCK_NOTE_BLOCK_HAT, pitch, volume));
            case "Chime" -> manager.play(PositionedSoundInstance.ui(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, pitch, volume));
            case "XP Orb" -> manager.play(PositionedSoundInstance.ui(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, pitch, volume * .6f));
            case "Item Pickup" -> manager.play(PositionedSoundInstance.ui(SoundEvents.ENTITY_ITEM_PICKUP, pitch, volume));
            default -> manager.play(PositionedSoundInstance.ui(koth("ui.pop"), pitch, volume));
        }
    }

    private static SoundEvent koth(String id) { return SoundEvent.of(Identifier.of("kothclient", id)); }
    private static PositionedSoundInstance ui(RegistryEntry<SoundEvent> sound, float pitch, float volume) {
        return PositionedSoundInstance.ui(sound.value(), pitch, volume);
    }

    // ---- custom .ogg ------------------------------------------------------------------------------------------------

    /** The first .ogg in the sounds folder (click.ogg if there is one). */
    private static File customFile() {
        File folder = folder();
        File click = new File(folder, "click.ogg");
        if (click.isFile()) return click;
        File[] files = folder.listFiles((dir, name) -> name.toLowerCase(java.util.Locale.ROOT).endsWith(".ogg"));
        if (files == null || files.length == 0) return null;
        java.util.Arrays.sort(files);
        return files[0];
    }

    private static boolean playCustom(float pitch, float volume) {
        if (dev.koth.hud.KothCapture.muteClientSounds()) return true;
        File file = customFile();
        if (file == null) {
            MODULE.notice("Put a .ogg file in config/kothclient/sounds (Open Sound Folder)");
            return false;
        }
        try {
            if (!file.equals(loadedFile) || file.lastModified() != loadedStamp || buffer < 0) load(file);
            if (buffer < 0) return false;
            sources.removeIf(source -> {
                if (AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) == AL10.AL_PLAYING) return false;
                AL10.alDeleteSources(source);
                return true;
            });
            if (sources.size() >= 12) return true;
            int source = AL10.alGenSources();
            if (AL10.alGetError() != AL10.AL_NO_ERROR) return false;
            var mc = MinecraftClient.getInstance();
            float gain = volume * mc.options.getSoundVolume(SoundCategory.MASTER);
            AL10.alSourcei(source, AL10.AL_BUFFER, buffer);
            AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
            AL10.alSource3f(source, AL10.AL_POSITION, 0, 0, 0);
            AL10.alSourcef(source, AL10.AL_GAIN, Math.clamp(gain, 0f, 2f));
            AL10.alSourcef(source, AL10.AL_PITCH, pitch);
            AL10.alSourcePlay(source);
            sources.add(source);
            return AL10.alGetError() == AL10.AL_NO_ERROR;
        } catch (Throwable error) {
            LoggerFactory.getLogger("KOTH").warn("Custom click sound failed", error);
            return false;
        }
    }

    private static void load(File file) throws java.io.IOException {
        if (buffer >= 0) { AL10.alDeleteBuffers(buffer); buffer = -1; }
        loadedFile = file;
        loadedStamp = file.lastModified();
        byte[] bytes = Files.readAllBytes(file.toPath());
        if (bytes.length > 4_000_000) { MODULE.notice(file.getName() + " is too big (max 4 MB)"); return; }
        ByteBuffer data = MemoryUtil.memAlloc(bytes.length);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            data.put(bytes).flip();
            IntBuffer channels = stack.mallocInt(1), rate = stack.mallocInt(1);
            ShortBuffer pcm = STBVorbis.stb_vorbis_decode_memory(data, channels, rate);
            if (pcm == null) { MODULE.notice(file.getName() + " is not a valid .ogg file"); return; }
            try {
                int id = AL10.alGenBuffers();
                AL10.alBufferData(id, channels.get(0) == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16, pcm, rate.get(0));
                if (AL10.alGetError() != AL10.AL_NO_ERROR) { AL10.alDeleteBuffers(id); return; }
                buffer = id;
            } finally {
                org.lwjgl.system.libc.LibCStdlib.free(pcm);
            }
        } finally {
            MemoryUtil.memFree(data);
        }
    }

    static final class Module extends PortModule {
        Module() { super(NAME); }
        boolean replaces(String group) { return multi("Replace", group); }
        String sound() { return mode("Sound"); }
        float pitch() { return num("Pitch"); }
        float volume() { return num("Volume"); }
        @Override public void onEnable() {
            folder().mkdirs();
            if (sound().equals("Custom File") && customFile() == null) notice("Put a .ogg file in config/kothclient/sounds (Open Sound Folder)");
        }
    }
}
