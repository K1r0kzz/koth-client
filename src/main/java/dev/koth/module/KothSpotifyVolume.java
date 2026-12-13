package dev.koth.module;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Spotify's own volume in the Windows volume mixer (per-app Core Audio session), so the game and other apps keep
 * theirs. One hidden PowerShell stays open and answers "get" / "set 0.42" with "V0.42" (or "V-1" when Spotify has
 * no audio session yet). Drags send only the latest value, so a fast slider never queues up commands.
 */
public final class KothSpotifyVolume {
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        var thread = new Thread(r, "KOTH Spotify volume");
        thread.setDaemon(true);
        return thread;
    });
    private static final AtomicReference<Float> wanted = new AtomicReference<>();
    private static volatile float volume = -1;
    private static volatile long setAt;
    private static volatile Process process;
    private static Writer input;
    private static volatile boolean failed;
    private static volatile long askedAt;

    private KothSpotifyVolume() {}

    /** Last known volume 0-1, or -1 when unknown. Right after a change it shows the value you set. */
    public static float volume() { return volume; }

    /** Asks for the current volume (at most every 1.5 s). */
    public static void refresh() {
        if (failed || !windows()) return;
        long now = System.nanoTime();
        if (now - askedAt < 1_500_000_000L || now - setAt < 1_500_000_000L) return;
        askedAt = now;
        WORKER.execute(() -> send("get"));
    }

    /** Sets Spotify's volume; consecutive calls collapse into the last one. */
    public static void set(float value) {
        if (failed || !windows()) return;
        float clamped = Math.clamp(value, 0f, 1f);
        volume = clamped;
        setAt = System.nanoTime();
        if (wanted.getAndSet(clamped) != null) return;
        WORKER.execute(() -> {
            Float next = wanted.getAndSet(null);
            if (next != null) send(String.format(Locale.ROOT, "set %.3f", next));
        });
    }

    public static void adjust(float delta) {
        if (volume < 0) return;
        set(volume + delta);
    }

    private static boolean windows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    /** Worker thread only. */
    private static void send(String command) {
        try {
            if (process == null || !process.isAlive() || input == null) start();
            input.write(command + System.lineSeparator());
            input.flush();
        } catch (Exception error) {
            stop();
            failed = true;
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Spotify volume unavailable", error);
        }
    }

    private static void start() throws Exception {
        stop();
        var file = Files.createTempFile("koth_volume", ".ps1");
        file.toFile().deleteOnExit();
        Files.writeString(file, SCRIPT, StandardCharsets.UTF_8);
        Process child = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
            "-WindowStyle", "Hidden", "-File", file.toString()).redirectErrorStream(true).start();
        process = child;
        input = new OutputStreamWriter(child.getOutputStream(), StandardCharsets.US_ASCII);
        var reader = new Thread(() -> read(child), "KOTH Spotify volume answers");
        reader.setDaemon(true);
        reader.start();
    }

    private static void read(Process child) {
        try (var in = new BufferedReader(new InputStreamReader(child.getInputStream(), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null; ) {
                if (!line.startsWith("V")) continue;
                try {
                    float value = Float.parseFloat(line.substring(1).trim());
                    // A reply to an older "get" must not undo a drag that is still going on.
                    if (System.nanoTime() - setAt > 600_000_000L || value < 0) volume = value < 0 ? -1 : Math.clamp(value, 0f, 1f);
                } catch (NumberFormatException ignored) {
                    // Not an answer line.
                }
            }
        } catch (java.io.IOException ignored) {
            // The process ended; the next command starts a new one.
        }
    }

    private static void stop() {
        var child = process;
        process = null;
        try { if (input != null) input.close(); } catch (java.io.IOException ignored) { }
        input = null;
        if (child != null) child.destroyForcibly();
    }

    private static final String SCRIPT = String.join(System.lineSeparator(),
        "$ErrorActionPreference = 'Stop'",
        "Add-Type -TypeDefinition @'",
        "using System;",
        "using System.Diagnostics;",
        "using System.Runtime.InteropServices;",
        "public static class KothSpotifyAudio {",
        "  [ComImport, Guid(\"BCDE0395-E52F-467C-8E3D-C4579291692E\")] class MMDeviceEnumerator {}",
        "  [Guid(\"A95664D2-9614-4F35-A746-DE8DB63617E6\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]",
        "  interface IMMDeviceEnumerator { int EnumAudioEndpoints(); [PreserveSig] int GetDefaultAudioEndpoint(int flow, int role, out IMMDevice device); }",
        "  [Guid(\"D666063F-1587-4E43-81F1-B948E807363F\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]",
        "  interface IMMDevice { [PreserveSig] int Activate(ref Guid iid, int context, IntPtr parameters, [MarshalAs(UnmanagedType.IUnknown)] out object result); }",
        "  [Guid(\"77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]",
        "  interface IAudioSessionManager2 { int GetAudioSessionControl(); int GetSimpleAudioVolume(); [PreserveSig] int GetSessionEnumerator(out IAudioSessionEnumerator sessions); }",
        "  [Guid(\"E2F5BB11-0570-40CA-ACDD-3AA01277DEE8\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]",
        "  interface IAudioSessionEnumerator { [PreserveSig] int GetCount(out int count); [PreserveSig] int GetSession(int index, out IAudioSessionControl2 session); }",
        "  [Guid(\"bfb7ff88-7239-4fc9-8fa2-07c950be9c6d\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]",
        "  interface IAudioSessionControl2 {",
        "    int GetState(); int GetDisplayName(); int SetDisplayName(); int GetIconPath(); int SetIconPath();",
        "    int GetGroupingParam(); int SetGroupingParam(); int RegisterAudioSessionNotification(); int UnregisterAudioSessionNotification();",
        "    int GetSessionIdentifier(); int GetSessionInstanceIdentifier(); [PreserveSig] int GetProcessId(out uint pid);",
        "  }",
        "  [Guid(\"87CE5498-68D6-44E5-9215-6DA47EF883D8\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]",
        "  interface ISimpleAudioVolume {",
        "    [PreserveSig] int SetMasterVolume(float level, ref Guid context); [PreserveSig] int GetMasterVolume(out float level);",
        "  }",
        "  static System.Collections.Generic.List<ISimpleAudioVolume> Spotify() {",
        "    var found = new System.Collections.Generic.List<ISimpleAudioVolume>();",
        "    var enumerator = (IMMDeviceEnumerator)(new MMDeviceEnumerator());",
        "    IMMDevice device; if (enumerator.GetDefaultAudioEndpoint(0, 1, out device) != 0) return found;",
        "    Guid iid = typeof(IAudioSessionManager2).GUID; object manager;",
        "    if (device.Activate(ref iid, 23, IntPtr.Zero, out manager) != 0) return found;",
        "    IAudioSessionEnumerator sessions; if (((IAudioSessionManager2)manager).GetSessionEnumerator(out sessions) != 0) return found;",
        "    int count; sessions.GetCount(out count);",
        "    for (int i = 0; i < count; i++) {",
        "      IAudioSessionControl2 session; if (sessions.GetSession(i, out session) != 0) continue;",
        "      uint pid; if (session.GetProcessId(out pid) != 0 || pid == 0) continue;",
        "      try { if (Process.GetProcessById((int)pid).ProcessName.Equals(\"Spotify\", StringComparison.OrdinalIgnoreCase)) found.Add((ISimpleAudioVolume)session); }",
        "      catch (Exception) { }",
        "    }",
        "    return found;",
        "  }",
        "  public static float Get() { foreach (var v in Spotify()) { float level; if (v.GetMasterVolume(out level) == 0) return level; } return -1; }",
        "  public static float Set(float level) { Guid none = Guid.Empty; float done = -1; foreach (var v in Spotify()) { if (v.SetMasterVolume(level, ref none) == 0) done = level; } return done; }",
        "}",
        "'@",
        "$culture = [System.Globalization.CultureInfo]::InvariantCulture",
        "while ($null -ne ($line = [Console]::In.ReadLine())) {",
        "  $answer = -1",
        "  try {",
        "    $parts = $line.Trim().Split(' ')",
        "    if ($parts[0] -eq 'get') { $answer = [KothSpotifyAudio]::Get() }",
        "    elseif ($parts[0] -eq 'set') { $answer = [KothSpotifyAudio]::Set([float]::Parse($parts[1], $culture)) }",
        "  } catch { $answer = -1 }",
        "  [Console]::Out.WriteLine('V' + $answer.ToString($culture))",
        "  [Console]::Out.Flush()",
        "}",
        "");
}
