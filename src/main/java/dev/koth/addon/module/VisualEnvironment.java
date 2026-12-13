package dev.koth.addon.module;

import dev.koth.render.RenderCore;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.LightType;
import net.minecraft.world.World;

import java.awt.Color;

/**
 * Shared, per-frame cached environmental awareness system for all KOTH visual modules.
 *
 * Computes physically consistent lighting direction (sun/moon orbital elevation from world sky angle),
 * color temperature across Dawn/Day/Sunset/Dusk/Night, rain/thunder overcast attenuation,
 * dimension palette (Overworld / Nether / End), temporally smoothed cave/indoor sky exposure,
 * and a coherent 3D curl-inspired wind field so every visual feature integrates naturally with Minecraft.
 */
public final class VisualEnvironment {
    private VisualEnvironment() {}

    public static final int DIM_OVERWORLD = 0;
    public static final int DIM_NETHER = 1;
    public static final int DIM_END = 2;

    // Cached per-frame values (zero heap allocations)
    public static float sunDirX = 0.35f, sunDirY = 0.85f, sunDirZ = 0.38f;
    public static float sunR = 1.0f, sunG = 0.96f, sunB = 0.88f;
    public static float skyR = 0.36f, skyG = 0.58f, skyB = 0.94f;
    public static float horizonR = 0.68f, horizonG = 0.80f, horizonB = 0.96f;

    public static float dayFactor = 1.0f;       // 0 = midnight, 1 = noon
    public static float sunsetFactor = 0.0f;    // 0..1 golden hour peak
    public static float rainGrad = 0.0f;        // 0..1 rain intensity
    public static float thunderGrad = 0.0f;     // 0..1 thunder storm intensity
    public static float skyExposure = 1.0f;     // 0 = deep cave, 1 = open sky (temporally smoothed)
    public static float lightningFlash = 0.0f;  // 0..1 transient storm flash boost
    public static int dimension = DIM_OVERWORLD;

    private static long lastFrame = Long.MIN_VALUE;
    private static long lastSampleNs = 0L;
    private static Object lastWorldRef = null;
    private static final BlockPos.Mutable PROBE_POS = new BlockPos.Mutable();

    /** Refreshes environmental data once per render frame. */
    public static void update(MinecraftClient mc) {
        long frame = RenderCore.getFrameCount();
        if (frame == lastFrame && lastFrame != Long.MIN_VALUE) return;
        lastFrame = frame;

        long nowNs = System.nanoTime();
        float dt = (lastSampleNs == 0L) ? 0.016f : MathHelper.clamp((nowNs - lastSampleNs) * 1e-9f, 0.001f, 0.08f);
        lastSampleNs = nowNs;

        if (mc == null || mc.world == null || mc.player == null) {
            dayFactor = 1.0f;
            sunsetFactor = 0.0f;
            rainGrad = 0.0f;
            thunderGrad = 0.0f;
            skyExposure = 1.0f;
            dimension = DIM_OVERWORLD;
            return;
        }

        ClientWorld world = mc.world;
        boolean worldSwitched = (world != lastWorldRef);
        lastWorldRef = world;

        if (world.getRegistryKey() == World.NETHER) {
            dimension = DIM_NETHER;
        } else if (world.getRegistryKey() == World.END) {
            dimension = DIM_END;
        } else {
            dimension = DIM_OVERWORLD;
        }

        float td = VisualFx.tickDelta();
        rainGrad = MathHelper.clamp(world.getRainGradient(td), 0.0f, 1.0f);
        thunderGrad = MathHelper.clamp(world.getThunderGradient(td), 0.0f, 1.0f);

        // Smooth cave / indoor sky-light exposure around camera eye
        float targetExposure = 1.0f;
        if (dimension == DIM_OVERWORLD) {
            PROBE_POS.set(mc.player.getBlockX(), (int) Math.floor(mc.player.getEyeY()), mc.player.getBlockZ());
            int skyLight = world.getLightLevel(LightType.SKY, PROBE_POS);
            targetExposure = MathHelper.clamp(skyLight / 15.0f, 0.06f, 1.0f);
        } else if (dimension == DIM_NETHER) {
            targetExposure = 0.28f;
        } else {
            targetExposure = 0.65f;
        }
        if (worldSwitched) {
            skyExposure = targetExposure;
        } else {
            float k = 1.0f - (float) Math.exp(-5.0 * dt);
            skyExposure += (targetExposure - skyExposure) * k;
        }

        // Decay transient lightning boost from RainModule if present
        lightningFlash = Math.max(0.0f, lightningFlash - dt * 4.5f);
        if (RainModule.instance != null && RainModule.instance.isEnabled()) {
            lightningFlash = Math.max(lightningFlash, MathHelper.clamp(RainModule.instance.flash, 0.0f, 1.0f));
        }

        if (dimension == DIM_NETHER) {
            dayFactor = 0.25f;
            sunsetFactor = 0.0f;
            sunDirX = 0.22f; sunDirY = 0.92f; sunDirZ = 0.32f;
            sunR = 0.98f; sunG = 0.44f; sunB = 0.20f;
            skyR = 0.26f; skyG = 0.07f; skyB = 0.05f;
            horizonR = 0.44f; horizonG = 0.14f; horizonB = 0.08f;
            return;
        }

        if (dimension == DIM_END) {
            dayFactor = 0.15f;
            sunsetFactor = 0.0f;
            sunDirX = -0.30f; sunDirY = 0.88f; sunDirZ = -0.37f;
            sunR = 0.72f; sunG = 0.56f; sunB = 0.98f;
            skyR = 0.07f; skyG = 0.05f; skyB = 0.14f;
            horizonR = 0.16f; horizonG = 0.10f; horizonB = 0.26f;
            return;
        }

        // Overworld orbital sun/moon direction from world time-of-day (0..24000 ticks)
        long tod = Math.floorMod(world.getTimeOfDay(), 24000L);
        double cycle = (tod / 24000.0) * Math.PI * 2.0; // 0 = sunrise (east), PI/2 = noon, PI = sunset (west)
        double sunSin = Math.sin(cycle); // +1 noon, 0 sunrise/sunset, -1 midnight
        double sunCos = Math.cos(cycle);

        // At night, use opposing Moon vector so moonlight still catches specular water/wet glints naturally
        boolean isNight = sunSin < -0.05;
        double dirX = isNight ? -sunCos : sunCos;
        double dirY = Math.max(0.12, isNight ? -sunSin : sunSin);
        double dirZ = 0.24; // subtle southern inclination like real skies for richer shading
        double invL = 1.0 / Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
        sunDirX = (float) (dirX * invL);
        sunDirY = (float) (dirY * invL);
        sunDirZ = (float) (dirZ * invL);

        dayFactor = MathHelper.clamp((float) ((sunSin + 0.20) / 1.05), 0.0f, 1.0f);
        sunsetFactor = MathHelper.clamp((float) Math.exp(-Math.pow(sunSin * 4.4, 2.0)), 0.0f, 1.0f) * (1.0f - rainGrad * 0.65f);

        // Physically balanced sun/moon & sky palette (sRGB 0..1)
        float rainOvercast = rainGrad * 0.62f + thunderGrad * 0.25f;

        // Day -> Night base sun/moon light color
        float sr = lerp(0.42f, 1.00f, dayFactor);
        float sg = lerp(0.54f, 0.97f, dayFactor);
        float sb = lerp(0.82f, 0.88f, dayFactor);
        // Warm golden hour sunrise/sunset shift
        sr = lerp(sr, 1.00f, sunsetFactor * 0.85f);
        sg = lerp(sg, 0.56f, sunsetFactor * 0.78f);
        sb = lerp(sb, 0.28f, sunsetFactor * 0.82f);
        // Overcast storm desaturation
        float overcastL = sr * 0.30f + sg * 0.55f + sb * 0.15f;
        sunR = lerp(sr, overcastL * 0.82f, rainOvercast);
        sunG = lerp(sg, overcastL * 0.88f, rainOvercast);
        sunB = lerp(sb, overcastL * 0.96f, rainOvercast);

        // Zenith sky color
        float kr = lerp(0.04f, 0.28f, dayFactor);
        float kg = lerp(0.07f, 0.54f, dayFactor);
        float kb = lerp(0.16f, 0.94f, dayFactor);
        kr = lerp(kr, 0.42f, sunsetFactor * 0.55f);
        kg = lerp(kg, 0.26f, sunsetFactor * 0.45f);
        kb = lerp(kb, 0.48f, sunsetFactor * 0.35f);
        skyR = lerp(kr, 0.22f * (0.35f + 0.65f * dayFactor), rainOvercast);
        skyG = lerp(kg, 0.26f * (0.35f + 0.65f * dayFactor), rainOvercast);
        skyB = lerp(kb, 0.33f * (0.35f + 0.65f * dayFactor), rainOvercast);

        // Horizon sky color
        float hr = lerp(0.08f, 0.64f, dayFactor);
        float hg = lerp(0.12f, 0.78f, dayFactor);
        float hb = lerp(0.24f, 0.96f, dayFactor);
        hr = lerp(hr, 0.98f, sunsetFactor * 0.82f);
        hg = lerp(hg, 0.52f, sunsetFactor * 0.75f);
        hb = lerp(hb, 0.36f, sunsetFactor * 0.65f);
        horizonR = lerp(hr, 0.34f * (0.35f + 0.65f * dayFactor), rainOvercast);
        horizonG = lerp(hg, 0.38f * (0.35f + 0.65f * dayFactor), rainOvercast);
        horizonB = lerp(hb, 0.44f * (0.35f + 0.65f * dayFactor), rainOvercast);

        if (lightningFlash > 0.01f) {
            float fl = lightningFlash * 0.75f;
            skyR = Math.min(1f, skyR + fl * 0.75f);
            skyG = Math.min(1f, skyG + fl * 0.85f);
            skyB = Math.min(1f, skyB + fl * 1.00f);
            horizonR = Math.min(1f, horizonR + fl * 0.80f);
            horizonG = Math.min(1f, horizonG + fl * 0.88f);
            horizonB = Math.min(1f, horizonB + fl * 1.00f);
        }
    }

    /** Coherent 3D curl-inspired organic wind vector so particles/petals/lanterns move in unified air streams. */
    public static double windX(double x, double y, double z, double tSec) {
        double gust = 0.65 + 0.35 * Math.sin(tSec * 0.42) + 0.45 * rainGrad;
        return (Math.sin(z * 0.28 + tSec * 0.75) * 0.55 + Math.cos(y * 0.34 - tSec * 0.52) * 0.35 + 0.30) * gust;
    }

    public static double windY(double x, double y, double z, double tSec) {
        return Math.sin(x * 0.32 + z * 0.24 + tSec * 0.68) * 0.18;
    }

    public static double windZ(double x, double y, double z, double tSec) {
        double gust = 0.65 + 0.35 * Math.cos(tSec * 0.37) + 0.45 * rainGrad;
        return (Math.cos(x * 0.26 - tSec * 0.64) * 0.50 + Math.sin(y * 0.30 + tSec * 0.48) * 0.30 + 0.15) * gust;
    }

    /** Triggers a transient storm/lightning sky illumination pulse felt by wet surfaces & rain reflections. */
    public static void triggerLightningFlash(float intensity) {
        lightningFlash = Math.max(lightningFlash, MathHelper.clamp(intensity, 0.0f, 1.0f));
    }

    /** Subtly harmonizes an effect color with the active sky/sunset color temperature without washing out identity. */
    public static Color tintWithEnvironment(Color base, float amount) {
        if (base == null || amount <= 0.001f) return base;
        float r = MathHelper.clamp(lerp(base.getRed() / 255f, horizonR, amount), 0f, 1f);
        float g = MathHelper.clamp(lerp(base.getGreen() / 255f, horizonG, amount), 0f, 1f);
        float b = MathHelper.clamp(lerp(base.getBlue() / 255f, horizonB, amount), 0f, 1f);
        return new Color(Math.round(r * 255f), Math.round(g * 255f), Math.round(b * 255f), base.getAlpha());
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * MathHelper.clamp(t, 0f, 1f);
    }
}
