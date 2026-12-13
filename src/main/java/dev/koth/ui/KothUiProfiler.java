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

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development-only counters for the dashboard: how many panel and text textures are rasterized
 * and uploaded each second, and how long the dashboard takes to build a frame on the CPU.
 * Active in runClient, or with -Dkoth.ui.profile=true. Logs once per second while the dashboard draws.
 */
public final class KothUiProfiler {
    private static final boolean ENABLED = Boolean.getBoolean("koth.ui.profile")
        || FabricLoader.getInstance().isDevelopmentEnvironment();
    private static final Logger LOG = LoggerFactory.getLogger("KOTH UI profile");
    private static int panels, texts, frames;
    private static long uploadedPixels, frameNanos, worstFrame, windowStart, frameStart;

    private KothUiProfiler() {}

    public static void panelUploaded(int pixels) { if (ENABLED) { panels++; uploadedPixels += pixels; } }
    public static void textUploaded(int pixels) { if (ENABLED) { texts++; uploadedPixels += pixels; } }

    public static void frameStarted() { if (ENABLED) frameStart = System.nanoTime(); }

    public static void frameFinished() {
        if (!ENABLED || frameStart == 0) return;
        long now = System.nanoTime(), spent = now - frameStart;
        frames++;
        frameNanos += spent;
        worstFrame = Math.max(worstFrame, spent);
        if (windowStart == 0) windowStart = now;
        if (now - windowStart < 1_000_000_000L) return;
        LOG.info("frames={} cpu avg={}ms worst={}ms | new panel textures={} new text textures={} uploaded={}k px",
            frames, String.format("%.2f", frameNanos / 1e6 / frames), String.format("%.2f", worstFrame / 1e6),
            panels, texts, uploadedPixels / 1000);
        panels = texts = frames = 0;
        uploadedPixels = frameNanos = worstFrame = 0;
        windowStart = now;
    }
}
