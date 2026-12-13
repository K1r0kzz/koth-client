package dev.koth.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.query.QueryPingC2SPacket;
import net.minecraft.util.Util;

/**
 * Connection monitor for the Connection HUD card.
 * <ul>
 *   <li>TPS: the server sends its world time about once a second; game ticks passed over real time passed.</li>
 *   <li>Ping: a ping request once a second, the same one the F3 network chart sends; jitter is the average change
 *       between one round trip and the next.</li>
 *   <li>Lag: how long since the server last sent its time; a frozen server shows up here before TPS drops.</li>
 * </ul>
 * Pings only go out while the card is shown.
 */
public final class KothConnection {
    private static final int PING_SAMPLES = 20, TPS_SAMPLES = 5;
    private static final long[] pings = new long[PING_SAMPLES];
    private static int pingCount, pingCursor;
    private static final double[] tps = new double[TPS_SAMPLES];
    private static int tpsCount, tpsCursor;
    private static long lastTime = -1, lastTimeAt;
    private static Object session;
    private static int ticks;
    private static boolean wanted;

    private KothConnection() {}

    /** Client tick: sends a ping each second while {@code show} is true. */
    public static void tick(MinecraftClient client, boolean show) {
        var handler = client.getNetworkHandler();
        if (handler == null || client.world == null) {
            reset(null);
            return;
        }
        if (session != handler) reset(handler);
        wanted = show;
        if (show && ++ticks % 20 == 0) {
            try {
                handler.sendPacket(new QueryPingC2SPacket(Util.getMeasuringTimeMs()));
            } catch (RuntimeException closed) {
                // The connection is going away; the next session resets the samples.
            }
        }
    }

    /** Server world time arrived (main thread). */
    public static void timeUpdate(long time) {
        long now = Util.getMeasuringTimeMs();
        synchronized (KothConnection.class) {
            if (lastTime >= 0) {
                long gameTicks = time - lastTime, millis = now - lastTimeAt;
                // Skip time jumps (/time, sleeping, a new world) and bursts of packets that arrive together.
                if (gameTicks > 0 && gameTicks <= 200 && millis >= 250) {
                    tps[tpsCursor] = Math.min(20, gameTicks * 1000.0 / millis);
                    tpsCursor = (tpsCursor + 1) % TPS_SAMPLES;
                    tpsCount = Math.min(TPS_SAMPLES, tpsCount + 1);
                }
            }
            lastTime = time;
            lastTimeAt = now;
        }
    }

    /** A ping result arrived (network thread). */
    public static void pingResult(long startTime) {
        long rtt = Util.getMeasuringTimeMs() - startTime;
        if (rtt < 0 || rtt > 30_000) return;
        synchronized (KothConnection.class) {
            pings[pingCursor] = rtt;
            pingCursor = (pingCursor + 1) % PING_SAMPLES;
            pingCount = Math.min(PING_SAMPLES, pingCount + 1);
        }
    }

    public static boolean wanted() { return wanted; }

    /** Average TPS of the last few seconds, or NaN before two time updates arrived. */
    public static synchronized double tps() {
        if (tpsCount == 0) return Double.NaN;
        double sum = 0;
        for (int i = 0; i < tpsCount; i++) sum += tps[i];
        return sum / tpsCount;
    }

    /** Latest round trip in ms; falls back to the tab list latency before the first ping returns. */
    public static synchronized long ping() {
        if (pingCount > 0) return pings[(pingCursor - 1 + PING_SAMPLES) % PING_SAMPLES];
        var client = MinecraftClient.getInstance();
        var handler = client.getNetworkHandler();
        if (handler == null || client.player == null) return -1;
        var entry = handler.getPlayerListEntry(client.player.getUuid());
        return entry == null ? -1 : entry.getLatency();
    }

    /** Mean change between consecutive round trips, in ms, or -1 with fewer than three samples. */
    public static synchronized double jitter() {
        if (pingCount < 3) return -1;
        double sum = 0;
        int start = (pingCursor - pingCount + PING_SAMPLES) % PING_SAMPLES;
        for (int i = 1; i < pingCount; i++) {
            long a = pings[(start + i - 1) % PING_SAMPLES], b = pings[(start + i) % PING_SAMPLES];
            sum += Math.abs(b - a);
        }
        return sum / (pingCount - 1);
    }

    /** Round trips oldest first, for the graph. */
    public static synchronized long[] pingHistory() {
        long[] out = new long[pingCount];
        int start = (pingCursor - pingCount + PING_SAMPLES) % PING_SAMPLES;
        for (int i = 0; i < pingCount; i++) out[i] = pings[(start + i) % PING_SAMPLES];
        return out;
    }

    /** Milliseconds since the server last sent its time, or 0 before the first one. */
    public static synchronized long silence() {
        return lastTime < 0 ? 0 : Util.getMeasuringTimeMs() - lastTimeAt;
    }

    private static synchronized void reset(Object next) {
        if (session == next) return;
        session = next;
        pingCount = pingCursor = tpsCount = tpsCursor = 0;
        lastTime = -1;
        ticks = 0;
    }
}
