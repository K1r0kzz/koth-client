package dev.koth.module;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.FloatByReference;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Spotify's own loudness and volume, read straight from the Windows volume mixer (Core Audio): no other program is
 * started. Only the level meter is read, never the sound itself. One thread samples it while something on screen
 * asks for it ({@link #touch}) and lets go of Windows' objects a moment after nobody does.
 */
public final class KothSpotifyAudio {
    private KothSpotifyAudio() {}

    private static final long IDLE = 3_000_000_000L, RESCAN = 3_000_000_000L;
    private static final int SAMPLE_MS = 20;

    private static volatile long wantedAt;
    private static volatile float level, volume = -1;
    private static volatile boolean failed;
    private static final AtomicReference<Float> setVolume = new AtomicReference<>();
    private static Thread thread;

    /** Keeps the meter running for a few seconds; call it every frame it is shown. */
    public static void touch() {
        wantedAt = System.nanoTime();
        if (failed) return;
        synchronized (KothSpotifyAudio.class) {
            if (thread != null) return;
            if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
                failed = true;
                return;
            }
            thread = new Thread(KothSpotifyAudio::run, "KOTH Spotify level");
            thread.setDaemon(true);
            thread.start();
        }
    }

    /** How loud Spotify is right now, 0 to 1 (0 when silent or unknown). */
    public static float level() { return level; }

    /** Spotify's volume in the mixer, 0 to 1, or -1 while unknown. */
    public static float volume() { return volume; }

    /** True when Windows' mixer cannot be used here at all. */
    public static boolean failed() { return failed; }

    public static void setVolume(float value) {
        setVolume.set(Math.clamp(value, 0f, 1f));
        touch();
    }

    private record Session(Pointer meter, Pointer volume) {}

    private static void run() {
        NativeLibrary ole = null;
        List<Session> sessions = new ArrayList<>();
        boolean initialized = false;
        try {
            ole = NativeLibrary.getInstance("ole32");
            initialized = ole.getFunction("CoInitializeEx").invokeInt(new Object[]{Pointer.NULL, 0}) >= 0;
            long scanned = 0;
            while (true) {
                long now = System.nanoTime();
                if (now - wantedAt > IDLE) {
                    synchronized (KothSpotifyAudio.class) {
                        if (System.nanoTime() - wantedAt > IDLE) { thread = null; return; }
                    }
                }
                if (scanned == 0 || now - scanned > RESCAN) {
                    release(sessions);
                    scan(ole, sessions);
                    scanned = now;
                    if (sessions.isEmpty()) volume = -1;
                }
                Float wanted = setVolume.getAndSet(null);
                float loudest = 0;
                for (Session session : sessions) {
                    if (wanted != null) com(session.volume, 3, wanted, NO_CONTEXT);
                    var value = new FloatByReference();
                    if (com(session.meter, 3, value) >= 0) loudest = Math.max(loudest, value.getValue());
                    if (com(session.volume, 4, value) >= 0) volume = value.getValue();
                }
                level = loudest;
                Thread.sleep(SAMPLE_MS);
            }
        } catch (Throwable error) {
            failed = true;
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Spotify level unavailable", error);
        } finally {
            level = 0;
            try {
                release(sessions);
                if (initialized) ole.getFunction("CoUninitialize").invokeVoid(new Object[0]);
            } catch (Throwable ignored) {
                // Windows is already letting go of it.
            }
        }
    }

    /** Finds Spotify's sessions on the default output device (it may change while playing, so this runs again). */
    private static void scan(NativeLibrary ole, List<Session> found) {
        Pointer enumerator = null, device = null, manager = null, list = null;
        try {
            var out = new PointerByReference();
            if (ole.getFunction("CoCreateInstance").invokeInt(new Object[]{ENUMERATOR_CLASS, Pointer.NULL, 23, ENUMERATOR, out}) < 0) return;
            enumerator = out.getValue();
            if (com(enumerator, 4, 0, 1, out) < 0) return;
            device = out.getValue();
            if (com(device, 3, SESSION_MANAGER, 23, Pointer.NULL, out) < 0) return;
            manager = out.getValue();
            if (com(manager, 5, out) < 0) return;
            list = out.getValue();
            var count = new IntByReference();
            if (com(list, 3, count) < 0) return;
            for (int i = 0; i < count.getValue(); i++) {
                if (com(list, 4, i, out) < 0) continue;
                Pointer base = out.getValue(), control = null;
                try {
                    if (com(base, 0, SESSION_CONTROL, out) < 0) continue;
                    control = out.getValue();
                    var pid = new IntByReference();
                    if (com(control, 14, pid) < 0 || pid.getValue() == 0 || !spotify(pid.getValue())) continue;
                    if (com(control, 0, METER, out) < 0) continue;
                    Pointer meter = out.getValue();
                    if (com(control, 0, SIMPLE_VOLUME, out) < 0) { com(meter, 2); continue; }
                    found.add(new Session(meter, out.getValue()));
                } finally {
                    if (control != null) com(control, 2);
                    com(base, 2);
                }
            }
        } finally {
            for (Pointer object : new Pointer[]{list, manager, device, enumerator}) if (object != null) com(object, 2);
        }
    }

    private static boolean spotify(int pid) {
        String command = ProcessHandle.of(pid).flatMap(process -> process.info().command()).orElse("");
        return command.toLowerCase(Locale.ROOT).endsWith("spotify.exe");
    }

    private static void release(List<Session> sessions) {
        for (Session session : sessions) {
            com(session.meter, 2);
            com(session.volume, 2);
        }
        sessions.clear();
    }

    /** Calls method {@code slot} of a COM object. */
    private static int com(Pointer object, int slot, Object... args) {
        Object[] all = new Object[args.length + 1];
        all[0] = object;
        System.arraycopy(args, 0, all, 1, args.length);
        Pointer method = object.getPointer(0).getPointer((long)slot * com.sun.jna.Native.POINTER_SIZE);
        return Function.getFunction(method, Function.ALT_CONVENTION).invokeInt(all);
    }

    private static final Memory ENUMERATOR_CLASS = guid("BCDE0395-E52F-467C-8E3D-C4579291692E");
    private static final Memory ENUMERATOR = guid("A95664D2-9614-4F35-A746-DE8DB63617E6");
    private static final Memory SESSION_MANAGER = guid("77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F");
    private static final Memory SESSION_CONTROL = guid("BFB7FF88-7239-4FC9-8FA2-07C950BE9C6D");
    private static final Memory SIMPLE_VOLUME = guid("87CE5498-68D6-44E5-9215-6DA47EF883D8");
    private static final Memory METER = guid("C02216F6-8C67-4B5B-9D00-D008E73E0064");
    private static final Memory NO_CONTEXT = guid("00000000-0000-0000-0000-000000000000");

    private static Memory guid(String text) {
        var id = java.util.UUID.fromString(text);
        long high = id.getMostSignificantBits(), low = id.getLeastSignificantBits();
        var memory = new Memory(16);
        memory.setInt(0, (int)(high >>> 32));
        memory.setShort(4, (short)(high >>> 16));
        memory.setShort(6, (short)high);
        for (int i = 0; i < 8; i++) memory.setByte(8 + i, (byte)(low >>> 56 - i * 8));
        return memory;
    }
}
