package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.EnumSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.Render3DEvent;
import dev.koth.render.ShapeRenderer;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;

/**
 * Ultra-high-quality true-additive 3D Cosmic Sky phenomena rendered high across the sky dome:
 *  - Black Hole: Interstellar Gargantua tilted 3D accretion disk with relativistic Doppler beaming,
 *    96-segment singularity shadow, swirling plasma filaments, double Einstein lensing arches & polar jets
 *  - Aurora Borealis: 6 staggered 72-segment undulating silk curtains + 48 shimmering vertical sky rays
 *  - Purple Nebula: Hubble/JWST multi-scale volumetric cosmic clouds, dark dust cores, star nurseries & spiral galaxy
 *  - Solar Eclipse: 96-segment eclipsed moon with earthshine rim, 16 sculpted coronal streamers, solar flares & 6-spike diamond ring
 *  - Cosmic Galaxy: Andromeda-style dual-arm grand spiral galaxy + atmospheric ringed exoplanet
 *  + 260-star Fibonacci-sphere spectral starfield with 4-point diffraction hero stars, diagonal Milky Way band & shooting stars!
 */
public final class CosmicSky extends Module {
    private final EnumSetting mode = addEnum("Sky Mode", "Black Hole",
            new String[]{"Black Hole", "Aurora Borealis", "Purple Nebula", "Solar Eclipse", "Cosmic Galaxy"});
    private final FloatSetting scale = new FloatSetting("Scale", 1.0f, 0.5f, 2.0f);
    private final FloatSetting opacity = new FloatSetting("Brightness", 0.94f, 0.25f, 1.0f);
    private final FloatSetting speed = new FloatSetting("Anim Speed", 1.0f, 0.1f, 3.0f);
    private final BoolSetting stars = new BoolSetting("Starfield", true);
    private final FloatSetting starDensity = new FloatSetting("Star Density", 1.0f, 0.25f, 2.0f);
    private final BoolSetting milkyWay = new BoolSetting("Milky Way", true);
    private final BoolSetting shootingStars = new BoolSetting("Shooting Stars", true);

    private static final Color[] SPECTRAL_COLORS = {
            new Color(155, 190, 255), // O/B blue-white
            new Color(202, 222, 255), // A ice-white
            new Color(248, 250, 255), // F crisp white
            new Color(255, 244, 214), // G warm solar white
            new Color(255, 214, 158), // K amber-gold
            new Color(255, 178, 118)  // M warm orange
    };

    public CosmicSky() {
        super("Cosmic Sky", "Renders an ultra-high-quality 3D Black Hole, Aurora Borealis, Purple Nebula, Solar Eclipse, or Cosmic Galaxy in the sky.", Category.Visual.ordinal());
        settings.add(scale);
        settings.add(opacity);
        settings.add(speed);
        settings.add(stars);
        settings.add(starDensity);
        settings.add(milkyWay);
        settings.add(shootingStars);
        starDensity.visibleWhen(v -> stars.getValue());
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null) return;
        VisualEnvironment.update(mc);
        // Never draw open-sky celestial domes inside the closed Nether cavern
        if (VisualEnvironment.dimension == VisualEnvironment.DIM_NETHER) return;

        Vec3d cam = event.context.camera().getCameraPos();
        double tSec = VisualFx.timeSec();
        double t = tSec * 0.85 * speed.getValue();
        // Smooth environmental integration: fuller brilliance at dusk/night/End, gentle storm attenuation during heavy rain
        float weatherDim = 1.0f - VisualEnvironment.rainGrad * 0.48f - VisualEnvironment.thunderGrad * 0.22f;
        float skyMood = (VisualEnvironment.dimension == VisualEnvironment.DIM_END)
                ? 1.0f
                : (0.76f + 0.24f * (1.0f - VisualEnvironment.dayFactor));
        float starMood = (VisualEnvironment.dimension == VisualEnvironment.DIM_END)
                ? 1.0f
                : (0.38f + 0.62f * (1.0f - VisualEnvironment.dayFactor * 0.85f));
        float op = Math.max(0.05f, opacity.getValue() * weatherDim * skyMood);
        float starOp = Math.max(0.04f, opacity.getValue() * weatherDim * starMood);
        double sc = scale.getValue();
        boolean perf = "Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality);

        if (milkyWay.getValue()) {
            drawMilkyWay(event, cam, tSec, starOp, perf);
        }
        if (stars.getValue()) {
            drawStarfield(event, cam, tSec, starOp, perf);
        }
        if (shootingStars.getValue()) {
            drawShootingStars(event, cam, tSec * speed.getValue(), starOp, perf);
        }

        String m = mode.getValue();
        if ("Aurora Borealis".equals(m)) {
            drawAurora(event, cam, t, sc, op, perf);
        } else if ("Purple Nebula".equals(m)) {
            drawNebula(event, cam, t, sc, op, perf);
        } else if ("Solar Eclipse".equals(m)) {
            drawEclipse(event, cam, t, sc, op, perf);
        } else if ("Cosmic Galaxy".equals(m)) {
            drawCosmicGalaxy(event, cam, t, sc, op, perf);
        } else {
            drawBlackHole(event, cam, t, sc, op, perf);
        }
    }

    /** Diagonal Milky Way galactic core band with layered dust lanes, cosmic clouds & dense star clusters. */
    private void drawMilkyWay(Render3DEvent event, Vec3d cam, double tSec, float op, boolean perf) {
        int clouds = perf ? 28 : 64;
        double r = 132.0;
        double tilt = 0.58;
        double cosT = Math.cos(tilt), sinT = Math.sin(tilt);
        Color indigo = new Color(58, 72, 165);
        Color violet = new Color(138, 72, 215);
        Color rose = new Color(195, 95, 195);
        Color coreGold = new Color(255, 204, 148);
        Color cyan = new Color(82, 175, 240);

        for (int i = 0; i < clouds; i++) {
            double u = (double) i / (clouds - 1); // 0..1 across sky arch
            double az = (u - 0.5) * Math.PI * 1.65 + 0.35;
            double h1 = frac(Math.sin(i * 91.7 + 17.3) * 43758.5453);
            double h2 = frac(Math.sin(i * 213.1 + 73.9) * 28461.1731);
            double spread = (h1 - 0.5) * 0.24;

            // Galactic band point on unit sphere rotated by tilt
            double bx = Math.sin(az) * Math.cos(spread);
            double by = Math.cos(az) * Math.cos(spread);
            double bz = Math.sin(spread);

            double wx = bx;
            double wy = by * cosT - bz * sinT;
            double wz = by * sinT + bz * cosT;
            if (wy < 0.04) continue;

            double px = cam.x + wx * r;
            double py = cam.y + wy * r;
            double pz = cam.z + wz * r;

            float archFade = (float) Math.sin(Math.min(1.0, Math.max(0.0, wy / 0.85)) * Math.PI * 0.5);
            float coreProx = (float) Math.exp(-Math.pow((u - 0.48) * 3.4, 2.0));
            Color c;
            if (coreProx > 0.55f && i % 2 == 0) {
                c = VisualFx.blend(rose, coreGold, (coreProx - 0.55f) * 1.9f);
            } else if (i % 4 == 0) {
                c = VisualFx.blend(indigo, cyan, (float) h2);
            } else {
                c = VisualFx.blend(indigo, violet, (float) h2);
            }
            float sz = (float) ((16.5 + h2 * 18.0) * (0.85 + 0.35 * coreProx));
            float breath = 0.90f + 0.10f * (float) Math.sin(tSec * 0.35 + i * 0.9);
            int alpha = Math.round((26f + 30f * coreProx) * op * archFade * breath);
            VisualFx.drawGlowSprite(event, px, py, pz, sz, VisualFx.withAlpha(c, alpha), true);
        }
    }

    /** 260-star Fibonacci-sphere spectral starfield + 24 hero diffraction-spike stars. */
    private void drawStarfield(Render3DEvent event, Vec3d cam, double tSec, float op, boolean perf) {
        int baseCount = perf ? 95 : 240;
        int count = Math.max(32, Math.min(360, Math.round(baseCount * starDensity.getValue())));
        double goldenAngle = 2.399963229728653;
        double r = 122.0;

        for (int i = 0; i < count; i++) {
            double fracI = (i + 0.5) / count;
            // Uniform upper-hemisphere Fibonacci distribution (el from ~5 deg to zenith)
            double sinEl = 0.09 + fracI * 0.90;
            double cosEl = Math.sqrt(Math.max(0.0, 1.0 - sinEl * sinEl));
            double az = i * goldenAngle;

            double jitter1 = frac(Math.sin(i * 127.1 + 311.7) * 43758.5453);
            double jitter2 = frac(Math.sin(i * 269.5 + 183.3) * 43758.5453);
            az += (jitter1 - 0.5) * 0.18;

            double dirX = cosEl * Math.cos(az);
            double dirY = sinEl;
            double dirZ = cosEl * Math.sin(az);
            double sx = cam.x + dirX * r;
            double sy = cam.y + dirY * r;
            double sz = cam.z + dirZ * r;

            float phase = (float) (tSec * (1.8 + jitter2 * 2.6) + i * 2.17);
            float twinkle = 0.45f + 0.55f * (float) (0.5 + 0.5 * Math.sin(phase));
            Color tint = SPECTRAL_COLORS[i % SPECTRAL_COLORS.length];

            boolean hero = (!perf && i % 11 == 0) || (perf && i % 16 == 0);
            if (hero) {
                float coreSize = (float) (1.65 + jitter1 * 0.75);
                VisualFx.drawGlowSprite(event, sx, sy, sz, coreSize * 2.2f,
                        VisualFx.withAlpha(tint, Math.round(110 * op * twinkle)), true);
                VisualFx.drawGlowSprite(event, sx, sy, sz, coreSize * 0.85f,
                        VisualFx.withAlpha(Color.WHITE, Math.round(245 * op * twinkle)), true);

                // Crisp 4-point cross diffraction spikes tangent to sky dome
                double tx = -Math.sin(az), ty = 0.0, tz = Math.cos(az);
                double bx = -dirY * Math.cos(az), by = cosEl, bz = -dirY * Math.sin(az);
                double spikeLen = (2.8 + jitter2 * 2.2) * (0.75 + 0.25 * twinkle);
                Color spikeCore = VisualFx.withAlpha(VisualFx.blend(tint, Color.WHITE, 0.55f), Math.round(180 * op * twinkle));
                Color spikeTip = VisualFx.withAlpha(tint, 0);
                VisualFx.drawGlowRibbon3D(event, sx - tx * spikeLen, sy - ty * spikeLen, sz - tz * spikeLen,
                        sx, sy, sz, 0.05, 0.24, spikeTip, spikeCore, true);
                VisualFx.drawGlowRibbon3D(event, sx, sy, sz,
                        sx + tx * spikeLen, sy + ty * spikeLen, sz + tz * spikeLen, 0.24, 0.05, spikeCore, spikeTip, true);
                VisualFx.drawGlowRibbon3D(event, sx - bx * spikeLen, sy - by * spikeLen, sz - bz * spikeLen,
                        sx, sy, sz, 0.05, 0.24, spikeTip, spikeCore, true);
                VisualFx.drawGlowRibbon3D(event, sx, sy, sz,
                        sx + bx * spikeLen, sy + by * spikeLen, sz + bz * spikeLen, 0.24, 0.05, spikeCore, spikeTip, true);
            } else {
                float starSize = (float) (0.58 + jitter1 * 0.85);
                int alpha = (int) Math.round((135.0 + 100.0 * jitter2) * op * twinkle);
                VisualFx.drawGlowSprite(event, sx, sy, sz, starSize, VisualFx.withAlpha(tint, alpha), true);
            }
        }
    }

    /** Dynamic periodic shooting stars / meteors zipping cleanly across the high sky dome. */
    private void drawShootingStars(Render3DEvent event, Vec3d cam, double tSec, float op, boolean perf) {
        int slots = perf ? 2 : 4;
        double r = 112.0;
        for (int s = 0; s < slots; s++) {
            double period = 7.5 + s * 3.1;
            double localT = (tSec + s * 2.7) % period;
            double flight = 1.15;
            if (localT > flight) continue;

            long cycle = (long) Math.floor((tSec + s * 2.7) / period);
            double h1 = frac(Math.sin(cycle * 97.3 + s * 41.9) * 43758.5453);
            double h2 = frac(Math.sin(cycle * 211.7 + s * 83.1) * 28461.1731);
            double h3 = frac(Math.sin(cycle * 353.1 + s * 19.7) * 19283.7412);

            double prog = localT / flight; // 0..1
            float fade = (float) Math.sin(prog * Math.PI);
            double startAz = h1 * Math.PI * 2.0;
            double startEl = 0.35 + h2 * 0.65;
            double dirAz = (h3 - 0.5) * 0.95 + (h3 > 0.5 ? 0.35 : -0.35);
            double dirEl = -0.22 - h1 * 0.22;

            double headAz = startAz + dirAz * prog;
            double headEl = Math.max(0.08, startEl + dirEl * prog);
            double tailProg = Math.max(0.0, prog - 0.16);
            double tailAz = startAz + dirAz * tailProg;
            double tailEl = Math.max(0.08, startEl + dirEl * tailProg);

            double hx = cam.x + Math.cos(headEl) * Math.cos(headAz) * r;
            double hy = cam.y + Math.sin(headEl) * r;
            double hz = cam.z + Math.cos(headEl) * Math.sin(headAz) * r;
            double tx = cam.x + Math.cos(tailEl) * Math.cos(tailAz) * r;
            double ty = cam.y + Math.sin(tailEl) * r;
            double tz = cam.z + Math.cos(tailEl) * Math.sin(tailAz) * r;

            Color tailCol = VisualFx.withAlpha(s % 2 == 0 ? new Color(120, 215, 255) : new Color(255, 210, 145), 0);
            Color headCol = VisualFx.withAlpha(Color.WHITE, Math.round(240 * op * fade));
            VisualFx.drawGlowRibbon3D(event, tx, ty, tz, hx, hy, hz, 0.08, 0.55, tailCol, headCol, true);
            VisualFx.drawGlowSprite(event, hx, hy, hz, 1.85f * fade, VisualFx.withAlpha(Color.WHITE, Math.round(255 * op * fade)), true);
        }
    }

    /** Mode 1: Cinematic Interstellar Gargantua Black Hole with tilted 3D accretion disk & relativistic Doppler beaming! */
    private void drawBlackHole(Render3DEvent event, Vec3d cam, double t, double sc, float op, boolean perf) {
        double dist = 116.0;
        double cx = cam.x;
        double cy = cam.y + 36.0;
        double cz = cam.z - dist;
        double rHole = 13.8 * sc;
        int segs = perf ? 56 : 96;

        // Disk tilt (roll ~13 deg, inclination ~76 deg so we see front/back 3D depth)
        double roll = Math.toRadians(12.5);
        double cosR = Math.cos(roll), sinR = Math.sin(roll);
        double pitchScale = 0.24; // perspective foreshortening of disk vertical axis

        // 1. Wide multi-layered cosmic bloom & distant violet-amber accretion dust halo
        VisualFx.drawGlowSprite(event, cx, cy, cz + 4.0, (float) (rHole * 5.2),
                VisualFx.withAlpha(new Color(140, 58, 125), Math.round(38 * op)), true);
        VisualFx.drawGlowSprite(event, cx, cy, cz + 3.2, (float) (rHole * 3.9),
                VisualFx.withAlpha(new Color(255, 118, 28), Math.round(88 * op)), true);
        VisualFx.drawGlowSprite(event, cx, cy, cz + 2.4, (float) (rHole * 2.45),
                VisualFx.withAlpha(new Color(255, 198, 96), Math.round(135 * op)), true);

        // 2. Subtle relativistic polar jets (faint ionized blue-violet beams perpendicular to disk)
        for (int pole = -1; pole <= 1; pole += 2) {
            double jx0 = cx - sinR * pole * (rHole * 1.15);
            double jy0 = cy + cosR * pole * (rHole * 1.15);
            double jx1 = cx - sinR * pole * (rHole * 4.4);
            double jy1 = cy + cosR * pole * (rHole * 4.4);
            VisualFx.drawGlowRibbon3D(event, jx0, jy0, cz + 1.4, jx1, jy1, cz + 1.4,
                    rHole * 0.18, rHole * 0.55,
                    VisualFx.withAlpha(new Color(165, 205, 255), Math.round(48 * op)),
                    VisualFx.withAlpha(new Color(95, 120, 255), 0), true);
        }

        // 3. BACK HALF of tilted 3D swirling accretion disk (rendered behind event horizon)
        drawAccretionDiskHalf(event, cx, cy, cz, rHole, t, op, cosR, sinR, pitchScale, true, perf);

        // 4. Upper & lower Einstein gravitational lensing light-bending arches (warped light from behind disk!)
        int arcSegs = perf ? 32 : 56;
        for (int arch = -1; arch <= 1; arch += 2) {
            for (int layer = 0; layer < 2; layer++) {
                double prevX = 0, prevY = 0;
                double radScale = (arch > 0 ? 1.54 : 1.38) + layer * 0.14;
                float layerAlpha = layer == 0 ? 1.0f : 0.45f;
                for (int i = 0; i <= arcSegs; i++) {
                    double u = (double) i / arcSegs;
                    double ang = Math.PI * (0.04 + u * 0.92);
                    double lx = Math.cos(ang) * rHole * (1.46 + layer * 0.16);
                    double ly = arch * Math.sin(ang) * rHole * radScale;
                    double ax = cx + lx * cosR - ly * sinR;
                    double ay = cy + lx * sinR + ly * cosR;
                    if (i > 0) {
                        float edge = (float) Math.sin(u * Math.PI);
                        // Doppler shift: left side hotter white-gold, right side deeper orange
                        float doppler = (float) (0.5 - 0.5 * Math.cos(ang));
                        Color base = VisualFx.blend(new Color(255, 130, 38), new Color(255, 244, 205), doppler);
                        float pulse = 0.85f + 0.15f * (float) Math.sin(u * 14.0 - t * 2.8 + layer);
                        Color arcC = VisualFx.withAlpha(base, Math.round(185 * op * edge * layerAlpha * pulse));
                        double w = (layer == 0 ? 1.55 : 2.65) * sc * edge;
                        VisualFx.drawGlowRibbon3D(event, prevX, prevY, cz + 0.65, ax, ay, cz + 0.65, w, w, arcC, arcC, true);
                    }
                    prevX = ax;
                    prevY = ay;
                }
            }
        }

        // 5. Pitch-black 96-segment Event Horizon shadow disc
        Color voidCore = new Color(1, 1, 3, Math.min(255, Math.round(255 * op)));
        Color voidEdge = new Color(5, 3, 9, Math.min(255, Math.round(252 * op)));
        double rCore = rHole * 0.97;
        for (int i = 0; i < segs; i++) {
            double a0 = (Math.PI * 2.0 * i) / segs;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segs;
            ShapeRenderer.drawTri3D(event.context, event.renderer,
                    cx, cy, cz + 0.45,
                    cx + Math.cos(a0) * rCore, cy + Math.sin(a0) * rCore, cz + 0.45,
                    cx + Math.cos(a1) * rCore, cy + Math.sin(a1) * rCore, cz + 0.45,
                    voidCore, voidEdge, voidEdge, true);
        }

        // 6. Razor-sharp relativistic Photon Ring + asymmetric Doppler corona
        double rRingIn = rHole * 0.965;
        double rRingMid = rHole * 1.13;
        double rRingOut = rHole * 1.78;
        Color outerZero = VisualFx.withAlpha(new Color(220, 75, 15), 0);
        for (int i = 0; i < segs; i++) {
            double a0 = (Math.PI * 2.0 * i) / segs;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segs;
            double c0 = Math.cos(a0), s0 = Math.sin(a0);
            double c1 = Math.cos(a1), s1 = Math.sin(a1);

            float dop0 = (float) (0.5 - 0.5 * c0); // left approaching = brighter & whiter
            float dop1 = (float) (0.5 - 0.5 * c1);
            float shimmer0 = 0.84f + 0.16f * (float) Math.sin(a0 * 4.0 - t * 3.2);
            float shimmer1 = 0.84f + 0.16f * (float) Math.sin(a1 * 4.0 - t * 3.2);

            Color pIn0 = VisualFx.withAlpha(VisualFx.blend(new Color(255, 225, 165), Color.WHITE, dop0),
                    Math.round((200 + 55 * dop0) * op * shimmer0));
            Color pIn1 = VisualFx.withAlpha(VisualFx.blend(new Color(255, 225, 165), Color.WHITE, dop1),
                    Math.round((200 + 55 * dop1) * op * shimmer1));
            Color pMid0 = VisualFx.withAlpha(VisualFx.blend(new Color(255, 132, 34), new Color(255, 212, 118), dop0),
                    Math.round((135 + 65 * dop0) * op));
            Color pMid1 = VisualFx.withAlpha(VisualFx.blend(new Color(255, 132, 34), new Color(255, 212, 118), dop1),
                    Math.round((135 + 65 * dop1) * op));

            ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                    cx + c0 * rRingIn, cy + s0 * rRingIn, cz + 0.32,
                    cx + c1 * rRingIn, cy + s1 * rRingIn, cz + 0.32,
                    cx + c1 * rRingMid, cy + s1 * rRingMid, cz + 0.32,
                    cx + c0 * rRingMid, cy + s0 * rRingMid, cz + 0.32,
                    pIn0, pIn1, pMid1, pMid0, true);
            ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                    cx + c0 * rRingMid, cy + s0 * rRingMid, cz + 0.32,
                    cx + c1 * rRingMid, cy + s1 * rRingMid, cz + 0.32,
                    cx + c1 * rRingOut, cy + s1 * rRingOut, cz + 0.32,
                    cx + c0 * rRingOut, cy + s0 * rRingOut, cz + 0.32,
                    pMid0, pMid1, outerZero, outerZero, true);
        }

        // 7. FRONT HALF of tilted 3D swirling accretion disk sweeping brightly across the Event Horizon!
        drawAccretionDiskHalf(event, cx, cy, cz, rHole, t, op, cosR, sinR, pitchScale, false, perf);
    }

    private void drawAccretionDiskHalf(Render3DEvent event, double cx, double cy, double cz,
                                       double rHole, double t, float op, double cosR, double sinR,
                                       double pitchScale, boolean backHalf, boolean perf) {
        int rings = perf ? 6 : 11;
        int segs = perf ? 28 : 44;
        double startAng = backHalf ? 0.0 : Math.PI;
        double spanAng = Math.PI;

        for (int r = 0; r < rings; r++) {
            double rf0 = (double) r / rings;
            double rf1 = (double) (r + 1) / rings;
            double rad0 = rHole * (1.08 + rf0 * 3.95);
            double rad1 = rHole * (1.08 + rf1 * 3.95);
            double rotSpeed = t * (2.2 - rf0 * 1.35);
            float radialAlpha = (float) (Math.pow(1.0 - rf0, 1.35) * (0.55 + 0.45 * Math.sin(rf0 * Math.PI * 0.92 + 0.15)));
            float nextRadialAlpha = (float) (Math.pow(1.0 - rf1, 1.35) * (0.55 + 0.45 * Math.sin(rf1 * Math.PI * 0.92 + 0.15)));

            for (int i = 0; i < segs; i++) {
                double a0 = startAng + spanAng * i / segs;
                double a1 = startAng + spanAng * (i + 1) / segs;

                // Spiral plasma density streaks
                float streak0 = 0.62f + 0.38f * (float) (0.5 + 0.5 * Math.sin(a0 * 3.0 + rf0 * 16.0 - rotSpeed * 2.4));
                float streak1 = 0.62f + 0.38f * (float) (0.5 + 0.5 * Math.sin(a1 * 3.0 + rf0 * 16.0 - rotSpeed * 2.4));

                // Relativistic Doppler beaming: approaching left side (cos < 0) is blindingly white-gold!
                float dop0 = (float) (0.5 - 0.5 * Math.cos(a0));
                float dop1 = (float) (0.5 - 0.5 * Math.cos(a1));
                float boost0 = 0.58f + 0.62f * dop0;
                float boost1 = 0.58f + 0.62f * dop1;

                Color hotInner = new Color(255, 248, 220);
                Color midGold = new Color(255, 168, 56);
                Color coolCrimson = new Color(175, 42, 12);

                Color base0 = VisualFx.blend(VisualFx.blend(hotInner, midGold, (float) Math.min(1.0, rf0 * 1.5)),
                        coolCrimson, (float) Math.max(0.0, (rf0 - 0.35) * 1.45) * (1.0f - dop0 * 0.55f));
                Color base1 = VisualFx.blend(VisualFx.blend(hotInner, midGold, (float) Math.min(1.0, rf0 * 1.5)),
                        coolCrimson, (float) Math.max(0.0, (rf0 - 0.35) * 1.45) * (1.0f - dop1 * 0.55f));

                int alIn0 = Math.min(245, Math.round(158 * op * radialAlpha * streak0 * boost0));
                int alIn1 = Math.min(245, Math.round(158 * op * radialAlpha * streak1 * boost1));
                int alOut0 = (r == rings - 1) ? 0 : Math.min(245, Math.round(145 * op * nextRadialAlpha * streak0 * boost0));
                int alOut1 = (r == rings - 1) ? 0 : Math.min(245, Math.round(145 * op * nextRadialAlpha * streak1 * boost1));

                double lx00 = Math.cos(a0) * rad0, ly00 = Math.sin(a0) * rad0 * pitchScale;
                double lx10 = Math.cos(a1) * rad0, ly10 = Math.sin(a1) * rad0 * pitchScale;
                double lx11 = Math.cos(a1) * rad1, ly11 = Math.sin(a1) * rad1 * pitchScale;
                double lx01 = Math.cos(a0) * rad1, ly01 = Math.sin(a0) * rad1 * pitchScale;

                // Z offset separates backHalf (+1.0 behind event horizon) vs frontHalf (-0.25 in front!)
                double zOff = backHalf ? 1.1 : -0.22;

                ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                        cx + lx00 * cosR - ly00 * sinR, cy + lx00 * sinR + ly00 * cosR, cz + zOff,
                        cx + lx10 * cosR - ly10 * sinR, cy + lx10 * sinR + ly10 * cosR, cz + zOff,
                        cx + lx11 * cosR - ly11 * sinR, cy + lx11 * sinR + ly11 * cosR, cz + zOff,
                        cx + lx01 * cosR - ly01 * sinR, cy + lx01 * sinR + ly01 * cosR, cz + zOff,
                        VisualFx.withAlpha(base0, alIn0), VisualFx.withAlpha(base1, alIn1),
                        VisualFx.withAlpha(base1, alOut1), VisualFx.withAlpha(base0, alOut0), true);
            }
        }
    }

    /** Mode 2: 6 staggered 72-segment undulating Nordic Aurora Borealis curtains with vertical shimmering ionization pillars! */
    private void drawAurora(Render3DEvent event, Vec3d cam, double t, double sc, float op, boolean perf) {
        int ribbons = perf ? 3 : 6;
        int segs = perf ? 42 : 72;
        Color mint = new Color(55, 255, 195);
        Color emerald = new Color(25, 245, 150);
        Color cyan = new Color(45, 215, 255);
        Color violet = new Color(165, 65, 255);
        Color crimson = new Color(242, 62, 168);

        for (int r = 0; r < ribbons; r++) {
            double baseDist = 74.0 + r * 12.5;
            double baseY = cam.y + (16.5 + r * 5.2) * sc;
            double curtainH = (32.0 + r * 7.5) * sc;
            double startAng = -Math.PI * 0.88 + r * 0.24;
            double spanAng = Math.PI * 1.76;
            float layerMul = 1.0f - r * 0.10f;

            for (int i = 0; i < segs; i++) {
                double u0 = (double) i / segs;
                double u1 = (double) (i + 1) / segs;
                double a0 = startAng + u0 * spanAng;
                double a1 = startAng + u1 * spanAng;

                // Multi-harmonic ribbon folding like real magnetospheric curtains
                double wave0 = Math.sin(u0 * 10.5 + t * 1.15 + r * 1.7) * 14.5
                        + Math.cos(u0 * 5.8 - t * 0.92 + r * 0.8) * 7.5
                        + Math.sin(u0 * 21.0 + t * 1.85) * 2.8;
                double wave1 = Math.sin(u1 * 10.5 + t * 1.15 + r * 1.7) * 14.5
                        + Math.cos(u1 * 5.8 - t * 0.92 + r * 0.8) * 7.5
                        + Math.sin(u1 * 21.0 + t * 1.85) * 2.8;

                double d0 = baseDist + wave0, d1 = baseDist + wave1;
                double x0 = cam.x + Math.sin(a0) * d0, z0 = cam.z - Math.cos(a0) * d0;
                double x1 = cam.x + Math.sin(a1) * d1, z1 = cam.z - Math.cos(a1) * d1;

                double yBot0 = baseY + Math.sin(u0 * 7.0 + t * 0.9 + r) * 4.2 * sc;
                double yBot1 = baseY + Math.sin(u1 * 7.0 + t * 0.9 + r) * 4.2 * sc;
                double yCore0 = yBot0 + curtainH * 0.12;
                double yCore1 = yBot1 + curtainH * 0.12;
                double yMid0 = yBot0 + curtainH * 0.42;
                double yMid1 = yBot1 + curtainH * 0.42;
                double yUpper0 = yBot0 + curtainH * 0.72;
                double yUpper1 = yBot1 + curtainH * 0.72;
                double yTop0 = yBot0 + curtainH;
                double yTop1 = yBot1 + curtainH;

                // Shimmering vertical ray modulation
                float ray0 = 0.52f + 0.48f * (float) Math.pow(0.5 + 0.5 * Math.sin(u0 * 44.0 + t * 2.6 + r * 2.3), 1.6);
                float ray1 = 0.52f + 0.48f * (float) Math.pow(0.5 + 0.5 * Math.sin(u1 * 44.0 + t * 2.6 + r * 2.3), 1.6);
                float edge0 = (float) Math.sin(u0 * Math.PI) * layerMul * ray0;
                float edge1 = (float) Math.sin(u1 * Math.PI) * layerMul * ray1;

                Color bot0 = VisualFx.blend(emerald, mint, (float) (0.5 + 0.5 * Math.sin(u0 * 6.0 + t)));
                Color bot1 = VisualFx.blend(emerald, mint, (float) (0.5 + 0.5 * Math.sin(u1 * 6.0 + t)));
                Color mid0 = VisualFx.blend(cyan, violet, (float) (0.25 + 0.55 * (0.5 + 0.5 * Math.cos(u0 * 4.5 - t * 0.7 + r))));
                Color mid1 = VisualFx.blend(cyan, violet, (float) (0.25 + 0.55 * (0.5 + 0.5 * Math.cos(u1 * 4.5 - t * 0.7 + r))));
                Color up0 = (r % 2 == 0) ? violet : crimson;
                Color up1 = up0;

                Color cBot0 = VisualFx.withAlpha(bot0, 0);
                Color cBot1 = VisualFx.withAlpha(bot1, 0);
                Color cCore0 = VisualFx.withAlpha(VisualFx.blend(bot0, Color.WHITE, 0.30f), Math.round(152 * op * edge0));
                Color cCore1 = VisualFx.withAlpha(VisualFx.blend(bot1, Color.WHITE, 0.30f), Math.round(152 * op * edge1));
                Color cMid0 = VisualFx.withAlpha(mid0, Math.round(108 * op * edge0));
                Color cMid1 = VisualFx.withAlpha(mid1, Math.round(108 * op * edge1));
                Color cUp0 = VisualFx.withAlpha(up0, Math.round(52 * op * edge0));
                Color cUp1 = VisualFx.withAlpha(up1, Math.round(52 * op * edge1));
                Color cTop0 = VisualFx.withAlpha(up0, 0);
                Color cTop1 = VisualFx.withAlpha(up1, 0);

                // 4-tier altitude gradient: soft bottom -> electric mint core -> cyan/violet mid -> crimson upper -> fade
                ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                        x0, yBot0, z0, x1, yBot1, z1, x1, yCore1, z1, x0, yCore0, z0,
                        cBot0, cBot1, cCore1, cCore0, true);
                ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                        x0, yCore0, z0, x1, yCore1, z1, x1, yMid1, z1, x0, yMid0, z0,
                        cCore0, cCore1, cMid1, cMid0, true);
                ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                        x0, yMid0, z0, x1, yMid1, z1, x1, yUpper1, z1, x0, yUpper0, z0,
                        cMid0, cMid1, cUp1, cUp0, true);
                ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                        x0, yUpper0, z0, x1, yUpper1, z1, x1, yTop1, z1, x0, yTop0, z0,
                        cUp0, cUp1, cTop1, cTop0, true);

                // Shimmering vertical ionization sky pillar along bright curtain peaks
                if (!perf && i % 6 == (r % 6) && ray0 > 0.72f) {
                    Color pillarBase = VisualFx.withAlpha(VisualFx.blend(mint, Color.WHITE, 0.4f), Math.round(92 * op * edge0));
                    Color pillarTop = VisualFx.withAlpha(up0, 0);
                    VisualFx.drawGlowRibbon3D(event, x0, yCore0, z0, x0, yTop0 + 8.0 * sc, z0,
                            0.95 * sc, 1.85 * sc, pillarBase, pillarTop, true);
                }
            }
        }
    }

    /** Mode 3: Hubble/JWST multi-scale volumetric Purple Nebula + star nurseries + distant spiral galaxy! */
    private void drawNebula(Render3DEvent event, Vec3d cam, double t, double sc, float op, boolean perf) {
        Color[] palette = {
                new Color(148, 62, 255),
                new Color(238, 88, 228),
                new Color(72, 165, 255),
                new Color(255, 186, 128),
                new Color(110, 48, 225),
                new Color(198, 72, 182)
        };
        int count = perf ? 28 : 58;
        for (int i = 0; i < count; i++) {
            double h1 = frac(Math.sin(i * 127.1 + 19.3) * 43758.5453);
            double h2 = frac(Math.sin(i * 269.5 + 83.7) * 43758.5453);
            double h3 = frac(Math.sin(i * 419.2 + 51.1) * 28461.1731);

            double ang = (Math.PI * 2.0 * i) / count + t * (i % 2 == 0 ? 0.025 : -0.018);
            double dist = 76.0 + h1 * 42.0;
            double nx = cam.x + Math.cos(ang) * dist;
            double ny = cam.y + (18.0 + h2 * 56.0 + Math.sin(t * 0.6 + i) * 2.2) * sc;
            double nz = cam.z + Math.sin(ang) * dist;

            Color c = palette[i % palette.length];
            float size = (float) ((20.0 + h3 * 24.0) * sc);
            float breath = 0.88f + 0.12f * (float) Math.sin(t * 0.7 + i * 1.3);

            // Outer ethereal cloud
            VisualFx.drawGlowSprite(event, nx, ny, nz, size,
                    VisualFx.withAlpha(c, Math.round(52 * op * breath)), true);
            // Bright ionized ridge
            if (i % 2 == 0) {
                VisualFx.drawGlowSprite(event, nx + (h1 - 0.5) * 6.0, ny + (h2 - 0.5) * 4.0, nz,
                        size * 0.46f, VisualFx.withAlpha(VisualFx.blend(c, Color.WHITE, 0.45f), Math.round(78 * op * breath)), true);
            }
            // Pinpoint OB star cluster embedded in nebula nursery
            if (i % 4 == 0) {
                VisualFx.drawGlowSprite(event, nx, ny, nz, 1.45f,
                        VisualFx.withAlpha(Color.WHITE, Math.round(230 * op)), true);
            }
        }
        // Embedded distant spiral galaxy in the northern sky
        drawSpiralGalaxy(event, cam.x + 26.0, cam.y + 52.0 * sc, cam.z - 102.0, 22.0 * sc, t, op * 0.85f, perf);
    }

    /** Mode 4: Dramatic Totality Solar Eclipse with 16 sculpted coronal streamers, ruby prominences & 6-spike diamond ring! */
    private void drawEclipse(Render3DEvent event, Vec3d cam, double t, double sc, float op, boolean perf) {
        double dist = 116.0;
        double cx = cam.x;
        double cy = cam.y + 40.0;
        double cz = cam.z - dist;
        double rMoon = 13.0 * sc;
        int segs = perf ? 56 : 96;

        // 1. Wide pearly-blue outer coronal atmosphere
        VisualFx.drawGlowSprite(event, cx, cy, cz + 3.2, (float) (rMoon * 5.0),
                VisualFx.withAlpha(new Color(95, 160, 255), Math.round(62 * op)), true);
        VisualFx.drawGlowSprite(event, cx, cy, cz + 2.4, (float) (rMoon * 2.8),
                VisualFx.withAlpha(new Color(255, 228, 178), Math.round(138 * op)), true);

        // 2. Pitch-black eclipsed moon with subtle indigo earthshine shading
        Color moonCenter = new Color(5, 8, 18, Math.min(255, Math.round(255 * op)));
        Color moonLimb = new Color(1, 2, 6, Math.min(255, Math.round(255 * op)));
        for (int i = 0; i < segs; i++) {
            double a0 = (Math.PI * 2.0 * i) / segs;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segs;
            ShapeRenderer.drawTri3D(event.context, event.renderer,
                    cx, cy, cz + 0.45,
                    cx + Math.cos(a0) * rMoon, cy + Math.sin(a0) * rMoon, cz + 0.45,
                    cx + Math.cos(a1) * rMoon, cy + Math.sin(a1) * rMoon, cz + 0.45,
                    moonCenter, moonLimb, moonLimb, true);
        }

        // 3. Asymmetric solar helmet coronal streamers (elongated along solar equator!)
        Color cWhite = VisualFx.withAlpha(new Color(255, 253, 245), Math.round(252 * op));
        Color cPearl = VisualFx.withAlpha(new Color(210, 232, 255), Math.round(175 * op));
        Color cGold = VisualFx.withAlpha(new Color(255, 204, 128), Math.round(145 * op));
        Color cZero = VisualFx.withAlpha(new Color(120, 180, 255), 0);

        for (int i = 0; i < segs; i++) {
            double a0 = (Math.PI * 2.0 * i) / segs;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segs;
            double eq0 = Math.pow(Math.abs(Math.cos(a0 - 0.22)), 2.2);
            double eq1 = Math.pow(Math.abs(Math.cos(a1 - 0.22)), 2.2);
            double ray0 = 1.48 + 1.35 * eq0 + 0.42 * Math.pow(0.5 + 0.5 * Math.sin(a0 * 8.0 + t * 0.9), 2.0)
                    + 0.22 * Math.sin(a0 * 15.0 - t * 1.4);
            double ray1 = 1.48 + 1.35 * eq1 + 0.42 * Math.pow(0.5 + 0.5 * Math.sin(a1 * 8.0 + t * 0.9), 2.0)
                    + 0.22 * Math.sin(a1 * 15.0 - t * 1.4);
            double c0 = Math.cos(a0), s0 = Math.sin(a0);
            double c1 = Math.cos(a1), s1 = Math.sin(a1);

            ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                    cx + c0 * rMoon * 0.985, cy + s0 * rMoon * 0.985, cz + 0.25,
                    cx + c1 * rMoon * 0.985, cy + s1 * rMoon * 0.985, cz + 0.25,
                    cx + c1 * rMoon * 1.15, cy + s1 * rMoon * 1.15, cz + 0.25,
                    cx + c0 * rMoon * 1.15, cy + s0 * rMoon * 1.15, cz + 0.25,
                    cWhite, cWhite, cPearl, cPearl, true);
            ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                    cx + c0 * rMoon * 1.15, cy + s0 * rMoon * 1.15, cz + 0.25,
                    cx + c1 * rMoon * 1.15, cy + s1 * rMoon * 1.15, cz + 0.25,
                    cx + c1 * rMoon * ray1, cy + s1 * rMoon * ray1, cz + 0.25,
                    cx + c0 * rMoon * ray0, cy + s0 * rMoon * ray0, cz + 0.25,
                    cGold, cGold, cZero, cZero, true);
        }

        // 4. Ruby-pink chromosphere prominences (solar flare loops around the eclipsed limb!)
        double[] promAngles = {0.85, 2.35, 3.95, 5.15};
        for (int p = 0; p < promAngles.length; p++) {
            double pa = promAngles[p] + Math.sin(t * 0.5 + p) * 0.04;
            double px = cx + Math.cos(pa) * rMoon * 1.03;
            double py = cy + Math.sin(pa) * rMoon * 1.03;
            float pPulse = 0.78f + 0.22f * (float) Math.sin(t * 2.4 + p * 1.9);
            VisualFx.drawGlowSprite(event, px, py, cz + 0.15, (float) (rMoon * 0.26 * pPulse),
                    VisualFx.withAlpha(new Color(255, 68, 128), Math.round(215 * op * pPulse)), true);
        }

        // 5. Iconic Diamond-Ring Effect with 6-point anamorphic lens flare spikes!
        double dAng = Math.PI * 0.22 + Math.sin(t * 0.45) * 0.05;
        double dx = cx + Math.cos(dAng) * rMoon * 1.015;
        double dy = cy + Math.sin(dAng) * rMoon * 1.015;
        float flarePulse = 0.88f + 0.12f * (float) Math.sin(t * 3.6);
        VisualFx.drawGlowSprite(event, dx, dy, cz - 0.1, (float) (rMoon * 1.45 * flarePulse),
                VisualFx.withAlpha(new Color(255, 224, 155), Math.round(210 * op)), true);
        VisualFx.drawGlowSprite(event, dx, dy, cz - 0.18, (float) (rMoon * 0.52 * flarePulse),
                VisualFx.withAlpha(Color.WHITE, Math.round(255 * op)), true);
        for (int sp = 0; sp < 3; sp++) {
            double sa = sp * (Math.PI / 3.0) + 0.12;
            double sLen = rMoon * (sp == 0 ? 3.2 : 1.75) * flarePulse;
            double sx = Math.cos(sa) * sLen, sy = Math.sin(sa) * sLen;
            Color tip = VisualFx.withAlpha(new Color(210, 232, 255), 0);
            Color mid = VisualFx.withAlpha(Color.WHITE, Math.round(215 * op));
            VisualFx.drawGlowRibbon3D(event, dx - sx, dy - sy, cz - 0.15, dx, dy, cz - 0.15, 0.12 * sc, 0.72 * sc, tip, mid, true);
            VisualFx.drawGlowRibbon3D(event, dx, dy, cz - 0.15, dx + sx, dy + sy, cz - 0.15, 0.72 * sc, 0.12 * sc, mid, tip, true);
        }
    }

    /** Mode 5: Grand Andromeda-style Dual-Arm Spiral Galaxy + Ringed Exoplanet! */
    private void drawCosmicGalaxy(Render3DEvent event, Vec3d cam, double t, double sc, float op, boolean perf) {
        drawSpiralGalaxy(event, cam.x - 10.0, cam.y + 46.0 * sc, cam.z - 108.0, 42.0 * sc, t, op, perf);
        drawRingedPlanet(event, cam.x + 54.0, cam.y + 30.0 * sc, cam.z - 96.0, 12.5 * sc, t, op, perf);
    }

    private void drawSpiralGalaxy(Render3DEvent event, double cx, double cy, double cz,
                                  double radius, double t, float op, boolean perf) {
        double tilt = Math.toRadians(22.0);
        double cosT = Math.cos(tilt), sinT = Math.sin(tilt);
        double foreshorten = 0.42;

        // Luminous galactic bulge core
        VisualFx.drawGlowSprite(event, cx, cy, cz + 1.5, (float) (radius * 0.95),
                VisualFx.withAlpha(new Color(145, 115, 255), Math.round(62 * op)), true);
        VisualFx.drawGlowSprite(event, cx, cy, cz + 0.9, (float) (radius * 0.48),
                VisualFx.withAlpha(new Color(255, 212, 160), Math.round(145 * op)), true);
        VisualFx.drawGlowSprite(event, cx, cy, cz + 0.5, (float) (radius * 0.22),
                VisualFx.withAlpha(new Color(255, 250, 238), Math.round(235 * op)), true);

        int knotsPerArm = perf ? 22 : 46;
        for (int arm = 0; arm < 2; arm++) {
            double armBase = arm * Math.PI + t * 0.08;
            for (int k = 1; k <= knotsPerArm; k++) {
                double u = (double) k / knotsPerArm; // 0..1 outward along spiral
                double r = radius * (0.10 + Math.pow(u, 0.88) * 0.96);
                double ang = armBase + u * Math.PI * 2.45;
                double h = frac(Math.sin((k + arm * 61) * 127.1) * 43758.5453);
                double jitterR = (h - 0.5) * radius * 0.08 * u;

                double lx = Math.cos(ang) * (r + jitterR);
                double ly = Math.sin(ang) * (r + jitterR) * foreshorten;
                double px = cx + lx * cosT - ly * sinT;
                double py = cy + lx * sinT + ly * cosT;

                float fade = (float) Math.pow(1.0 - u, 0.72);
                Color c;
                if (u < 0.28) {
                    c = VisualFx.blend(new Color(255, 232, 185), new Color(195, 165, 255), (float) (u / 0.28));
                } else if (k % 5 == 0) {
                    c = new Color(255, 105, 205); // pink H-II star-forming knot
                } else {
                    c = VisualFx.blend(new Color(140, 175, 255), new Color(115, 78, 240), (float) ((u - 0.28) / 0.72));
                }
                float sz = (float) (radius * (0.14 + 0.14 * (1.0 - u)) * (0.75 + 0.5 * h));
                VisualFx.drawGlowSprite(event, px, py, cz + 0.3, sz, VisualFx.withAlpha(c, Math.round(88 * op * fade)), true);
                if (k % 4 == 0) {
                    VisualFx.drawGlowSprite(event, px, py, cz + 0.15, sz * 0.25f,
                            VisualFx.withAlpha(Color.WHITE, Math.round(170 * op * fade)), true);
                }
            }
        }
    }

    private void drawRingedPlanet(Render3DEvent event, double cx, double cy, double cz,
                                  double rPlanet, double t, float op, boolean perf) {
        int segs = perf ? 40 : 64;
        double tilt = Math.toRadians(-18.0);
        double cosT = Math.cos(tilt), sinT = Math.sin(tilt);

        // Back half of planetary rings
        drawPlanetRingHalf(event, cx, cy, cz, rPlanet, op, cosT, sinT, true, perf);

        // Shaded exoplanet sphere (lit upper-left crescent -> deep night-side indigo)
        Color lit = new Color(125, 175, 255, Math.min(255, Math.round(230 * op)));
        Color mid = new Color(36, 44, 92, Math.min(255, Math.round(240 * op)));
        Color dark = new Color(8, 10, 24, Math.min(255, Math.round(248 * op)));
        for (int i = 0; i < segs; i++) {
            double a0 = (Math.PI * 2.0 * i) / segs;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segs;
            float sun0 = (float) Math.max(0.0, Math.cos(a0 - 2.35));
            float sun1 = (float) Math.max(0.0, Math.cos(a1 - 2.35));
            Color c0 = VisualFx.blend(dark, lit, (float) Math.pow(sun0, 1.35));
            Color c1 = VisualFx.blend(dark, lit, (float) Math.pow(sun1, 1.35));
            ShapeRenderer.drawTri3D(event.context, event.renderer,
                    cx, cy, cz + 0.35,
                    cx + Math.cos(a0) * rPlanet, cy + Math.sin(a0) * rPlanet, cz + 0.35,
                    cx + Math.cos(a1) * rPlanet, cy + Math.sin(a1) * rPlanet, cz + 0.35,
                    mid, c0, c1, true);
        }

        // Atmospheric crescent rim glow
        VisualFx.drawGlowSprite(event, cx - rPlanet * 0.45, cy + rPlanet * 0.45, cz + 0.15, (float) (rPlanet * 1.45),
                VisualFx.withAlpha(new Color(115, 205, 255), Math.round(85 * op)), true);

        // Front half of planetary rings
        drawPlanetRingHalf(event, cx, cy, cz, rPlanet, op, cosT, sinT, false, perf);
    }

    private void drawPlanetRingHalf(Render3DEvent event, double cx, double cy, double cz,
                                    double rPlanet, float op, double cosT, double sinT,
                                    boolean backHalf, boolean perf) {
        int segs = perf ? 24 : 40;
        double start = backHalf ? 0.0 : Math.PI;
        double zOff = backHalf ? 0.75 : -0.15;
        double[] bands = {1.38, 1.62, 1.72, 2.12, 2.24, 2.52};
        Color[] cols = {
                new Color(170, 200, 255),
                new Color(235, 215, 255),
                new Color(135, 175, 245)
        };
        for (int b = 0; b < 3; b++) {
            double rIn = rPlanet * bands[b * 2];
            double rOut = rPlanet * bands[b * 2 + 1];
            Color bc = cols[b];
            for (int i = 0; i < segs; i++) {
                double a0 = start + Math.PI * i / segs;
                double a1 = start + Math.PI * (i + 1) / segs;
                float edge = (float) Math.sin(Math.PI * (i + 0.5) / segs);
                Color cIn = VisualFx.withAlpha(bc, Math.round((85 + 45 * edge) * op));
                Color cOut = VisualFx.withAlpha(bc, Math.round(35 * op));
                double x00 = Math.cos(a0) * rIn, y00 = Math.sin(a0) * rIn * 0.28;
                double x10 = Math.cos(a1) * rIn, y10 = Math.sin(a1) * rIn * 0.28;
                double x11 = Math.cos(a1) * rOut, y11 = Math.sin(a1) * rOut * 0.28;
                double x01 = Math.cos(a0) * rOut, y01 = Math.sin(a0) * rOut * 0.28;
                ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                        cx + x00 * cosT - y00 * sinT, cy + x00 * sinT + y00 * cosT, cz + zOff,
                        cx + x10 * cosT - y10 * sinT, cy + x10 * sinT + y10 * cosT, cz + zOff,
                        cx + x11 * cosT - y11 * sinT, cy + x11 * sinT + y11 * cosT, cz + zOff,
                        cx + x01 * cosT - y01 * sinT, cy + x01 * sinT + y01 * cosT, cz + zOff,
                        cIn, cIn, cOut, cOut, true);
            }
        }
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }
}
