package dev.koth.addon.module;

import dev.koth.event.Render3DEvent;
import dev.koth.render.GlTextureHandle;
import dev.koth.render.Render2D;
import dev.koth.render.RenderCore;
import dev.koth.render.RoundedTextureShader;
import dev.koth.render.ShapeRenderer;
import dev.koth.render.TextureLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3d;

import java.awt.Color;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Shared 3D cosmetic rendering engine:
 *  - High-precision monotonic clock (eliminates float32 epoch phase quantization/teleporting!)
 *  - Unified PoseFrame system accurately tracking Standing, Sneaking, Jumping, Crawling/Swimming,
 *    Elytra Gliding, and Sleeping with smooth exponential pose blending (zero snapping or floating!)
 *  - True additive neon bloom billboards, volumetric 3D ribbons, oriented crystals, and basis-aligned rings
 */
public final class VisualFx {
    private VisualFx() {}

    private static final long START_NS = System.nanoTime();
    private static GlTextureHandle glowTex;
    private static final Matrix4f BILLBOARD_MAT = new Matrix4f();
    private static final Matrix4f BILLBOARD_ROT_CACHE = new Matrix4f();
    private static float cachedCamYaw = Float.NaN;
    private static float cachedCamPitch = Float.NaN;
    private static final Vector3d SCRATCH_REL = new Vector3d();
    private static final double[] WING_KIN_SCRATCH = new double[2];
    private static final double[] CRYSTAL_X = new double[4];
    private static final double[] CRYSTAL_Z = new double[4];
    private static final double[] SHARD_X = new double[4];
    private static final double[] SHARD_Y = new double[4];
    private static final double[] SHARD_Z = new double[4];

    private static final Map<Integer, PoseState> POSE_STATES = new HashMap<>();
    private static Object lastPoseWorld = null;
    private static long lastPruneNs = 0L;

    /** Smoothly interpolated per-player pose & kinematic state. */
    private static final class PoseState {
        double smoothSneak;
        double smoothLean;
        double smoothTorsoPitch;
        double smoothHeight = 1.8;
        double smoothEyeHeight = 1.62;
        double smoothSpeed;
        double smoothVy;
        double wingPhase;
        double smoothWingMult = 1.0;
        double smoothSweepBonus;
        boolean initialized;
        long lastNs;
        long cachedFrame = Long.MIN_VALUE;
        PoseFrame cachedPose;
    }

    /**
     * Exact 3D pose-accurate coordinate frame for a player in any pose
     * (Standing, Sneaking, Jumping, Swimming/Crawling/Lying, Elytra Gliding, Sleeping).
     */
    public static final class PoseFrame {
        public final Vec3d pos;
        public final Vec3d pelvis;
        public final Vec3d back;
        public final Vec3d shoulder;
        public final Vec3d neck;
        public final Vec3d headCenter;
        public final Vec3d headTop;

        // Orthonormal torso basis: right (player's right), torsoUp (pelvis->neck), torsoBack (out of back)
        public final Vec3d right;
        public final Vec3d left;
        public final Vec3d torsoUp;
        public final Vec3d torsoBack;
        public final Vec3d torsoFwd;

        // Horizontal facing vectors from interpolated bodyYaw
        public final Vec3d horizFwd;
        public final Vec3d horizBack;

        // Full 3D head basis tracking headYaw + headPitch + body lean
        public final Vec3d headRight;
        public final Vec3d headUp;
        public final Vec3d headFwd;

        // Gentler hat/crown/halo head basis (tilts smoothly with body lean + mild pitch so hats never clip)
        public final Vec3d hatRight;
        public final Vec3d hatUp;
        public final Vec3d hatFwd;

        public final double bodyYawRad;
        public final double headYawRad;
        public final double headPitchRad;
        public final double torsoPitchRad;
        public final double sneakFactor;
        public final double leanFactor;
        public final double smoothHeight;
        public final double smoothEyeHeight;
        public final double smoothSpeed;
        public final double smoothVy;
        public final double dt;
        public final boolean sleeping;
        public final boolean gliding;
        public final boolean crawlingOrSwimming;

        PoseFrame(Vec3d pos, Vec3d pelvis, Vec3d back, Vec3d shoulder, Vec3d neck, Vec3d headCenter, Vec3d headTop,
                  Vec3d right, Vec3d left, Vec3d torsoUp, Vec3d torsoBack, Vec3d torsoFwd,
                  Vec3d horizFwd, Vec3d horizBack,
                  Vec3d headRight, Vec3d headUp, Vec3d headFwd,
                  Vec3d hatRight, Vec3d hatUp, Vec3d hatFwd,
                  double bodyYawRad, double headYawRad, double headPitchRad, double torsoPitchRad,
                  double sneakFactor, double leanFactor, double smoothHeight, double smoothEyeHeight,
                  double smoothSpeed, double smoothVy, double dt,
                  boolean sleeping, boolean gliding, boolean crawlingOrSwimming) {
            this.pos = pos;
            this.pelvis = pelvis;
            this.back = back;
            this.shoulder = shoulder;
            this.neck = neck;
            this.headCenter = headCenter;
            this.headTop = headTop;
            this.right = right;
            this.left = left;
            this.torsoUp = torsoUp;
            this.torsoBack = torsoBack;
            this.torsoFwd = torsoFwd;
            this.horizFwd = horizFwd;
            this.horizBack = horizBack;
            this.headRight = headRight;
            this.headUp = headUp;
            this.headFwd = headFwd;
            this.hatRight = hatRight;
            this.hatUp = hatUp;
            this.hatFwd = hatFwd;
            this.bodyYawRad = bodyYawRad;
            this.headYawRad = headYawRad;
            this.headPitchRad = headPitchRad;
            this.torsoPitchRad = torsoPitchRad;
            this.sneakFactor = sneakFactor;
            this.leanFactor = leanFactor;
            this.smoothHeight = smoothHeight;
            this.smoothEyeHeight = smoothEyeHeight;
            this.smoothSpeed = smoothSpeed;
            this.smoothVy = smoothVy;
            this.dt = dt;
            this.sleeping = sleeping;
            this.gliding = gliding;
            this.crawlingOrSwimming = crawlingOrSwimming;
        }
    }

    /** Monotonic high-precision elapsed time in seconds (starts at 0, never loses precision). */
    public static double timeSec() {
        return (System.nanoTime() - START_NS) * 1e-9;
    }

    public static float tickDelta() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return (mc != null && mc.getRenderTickCounter() != null)
                ? mc.getRenderTickCounter().getTickProgress(false)
                : 1.0f;
    }

    /** Smoothly interpolated body yaw at render frame rate (zero 20Hz stutter). */
    public static float lerpBodyYaw(PlayerEntity player) {
        return MathHelper.lerpAngleDegrees(tickDelta(), player.lastBodyYaw, player.bodyYaw);
    }

    /** Smoothly interpolated head yaw at render frame rate (zero 20Hz stutter). */
    public static float lerpHeadYaw(PlayerEntity player) {
        return MathHelper.lerpAngleDegrees(tickDelta(), player.lastHeadYaw, player.headYaw);
    }

    /** Smoothly interpolated head pitch at render frame rate. */
    public static float lerpPitch(PlayerEntity player) {
        return MathHelper.lerp(tickDelta(), player.lastPitch, player.getPitch());
    }

    /** Computes a smoothly filtered, pose-accurate 3D coordinate frame for any player in any pose. */
    public static PoseFrame getPoseFrame(PlayerEntity player) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Object world = mc != null ? mc.world : null;
        if (world != lastPoseWorld) {
            POSE_STATES.clear();
            lastPoseWorld = world;
        }
        long nowNs = System.nanoTime();
        if (nowNs - lastPruneNs > 2_000_000_000L) {
            lastPruneNs = nowNs;
            Iterator<Map.Entry<Integer, PoseState>> it = POSE_STATES.entrySet().iterator();
            while (it.hasNext()) {
                if (nowNs - it.next().getValue().lastNs > 3_000_000_000L) {
                    it.remove();
                }
            }
        }

        PoseState st = POSE_STATES.computeIfAbsent(player.getId(), id -> {
            PoseState ps = new PoseState();
            ps.wingPhase = (id & 255) * 0.7;
            return ps;
        });

        long frame = RenderCore.getFrameCount();
        if (st.cachedPose != null && st.cachedFrame == frame) {
            return st.cachedPose;
        }

        double dt;
        if (!st.initialized || st.lastNs == 0L) {
            dt = 0.016;
        } else {
            double rawDt = (nowNs - st.lastNs) * 1e-9;
            // Multiple modules may query the same player within the same render frame
            dt = rawDt < 0.00025 ? 0.0 : Math.min(0.05, rawDt);
        }
        if (!st.initialized || dt > 0.0) {
            st.lastNs = nowNs;
        }

        float td = tickDelta();
        Vec3d pos = Render2D.getInterpolatedPos(player);
        EntityPose pose = player.getPose();
        boolean sleeping = pose == EntityPose.SLEEPING;
        boolean gliding = player.isGliding() || pose == EntityPose.GLIDING;
        float rawLean = MathHelper.clamp(player.getLeaningPitch(td), 0.0f, 1.0f);
        boolean swimmingOrCrawling = !sleeping && !gliding && (pose == EntityPose.SWIMMING || rawLean > 0.01f);
        boolean sneaking = !sleeping && !gliding && !swimmingOrCrawling && (player.isSneaking() || pose == EntityPose.CROUCHING);

        // Compute real kinematic velocity from tick displacement (reliable for BOTH local & remote players)
        double tickDx = player.getX() - player.lastX;
        double tickDy = player.getY() - player.lastY;
        double tickDz = player.getZ() - player.lastZ;
        double instHorizSpeed = Math.hypot(tickDx, tickDz);
        double instVy = tickDy;

        double bodyYawDeg = lerpBodyYaw(player);
        if (sleeping) {
            Direction sleepDir = player.getSleepingDirection();
            if (sleepDir != null) {
                bodyYawDeg = sleepDir.getPositiveHorizontalDegrees();
            }
        }
        double headYawDeg = lerpHeadYaw(player);
        double headPitchDeg = lerpPitch(player);
        double bodyYawRad = Math.toRadians(bodyYawDeg);
        double headYawRad = Math.toRadians(headYawDeg);
        double headPitchRad = Math.toRadians(headPitchDeg);

        // Compute target torso lean pitch (radians; + leans chest forward, - leans onto back)
        double targetSneak = sneaking ? 1.0 : 0.0;
        double targetLean = gliding ? 1.0 : (swimmingOrCrawling ? Math.max(rawLean, pose == EntityPose.SWIMMING ? 1.0 : 0.0) : 0.0);
        double targetPitch;
        if (sleeping) {
            targetPitch = -Math.PI * 0.5;
        } else if (gliding) {
            double hSpd = Math.hypot(tickDx, tickDz);
            double vx = hSpd > 0.002 ? tickDx : player.getVelocity().x;
            double vy = hSpd > 0.002 ? tickDy : player.getVelocity().y;
            double vz = hSpd > 0.002 ? tickDz : player.getVelocity().z;
            double vh = Math.hypot(vx, vz);
            double dive = vh > 0.005 ? Math.atan2(-vy, vh) : MathHelper.clamp(headPitchRad, -1.0, 1.0);
            targetPitch = MathHelper.clamp(Math.PI * 0.5 + dive, 0.35, 2.45);
        } else if (swimmingOrCrawling) {
            double waterPitch = player.isTouchingWater() ? MathHelper.clamp(headPitchRad, -1.05, 1.05) : 0.0;
            targetPitch = targetLean * (Math.PI * 0.5 + waterPitch);
        } else if (sneaking) {
            targetPitch = 0.48; // ~27.5 deg exact Minecraft crouch pitch
        } else {
            targetPitch = 0.0;
        }

        double targetHeight = player.getHeight();
        double targetEyeHeight = player.getEyeHeight(pose);

        if (!st.initialized) {
            st.smoothSneak = targetSneak;
            st.smoothLean = targetLean;
            st.smoothTorsoPitch = targetPitch;
            st.smoothHeight = targetHeight;
            st.smoothEyeHeight = targetEyeHeight;
            st.smoothSpeed = instHorizSpeed;
            st.smoothVy = instVy;
            st.initialized = true;
        } else if (dt > 0.0) {
            double kPose = 1.0 - Math.exp(-16.0 * dt);
            double kVel = 1.0 - Math.exp(-10.0 * dt);
            st.smoothSneak += (targetSneak - st.smoothSneak) * kPose;
            st.smoothLean += (targetLean - st.smoothLean) * kPose;
            st.smoothTorsoPitch += (targetPitch - st.smoothTorsoPitch) * kPose;
            st.smoothHeight += (targetHeight - st.smoothHeight) * kPose;
            st.smoothEyeHeight += (targetEyeHeight - st.smoothEyeHeight) * kPose;
            st.smoothSpeed += (instHorizSpeed - st.smoothSpeed) * kVel;
            st.smoothVy += (instVy - st.smoothVy) * kVel;
        }

        // Horizontal basis from interpolated bodyYaw
        double sinB = Math.sin(bodyYawRad), cosB = Math.cos(bodyYawRad);
        Vec3d horizFwd = new Vec3d(-sinB, 0.0, cosB);
        Vec3d horizBack = new Vec3d(sinB, 0.0, -cosB);
        Vec3d right = new Vec3d(-cosB, 0.0, -sinB);
        Vec3d left = new Vec3d(cosB, 0.0, sinB);

        // Orthonormal 3D torso basis rotated around right axis by smoothTorsoPitch
        double ct = Math.cos(st.smoothTorsoPitch);
        double stp = Math.sin(st.smoothTorsoPitch);
        Vec3d torsoUp = new Vec3d(horizFwd.x * stp, ct, horizFwd.z * stp).normalize();
        Vec3d torsoBack = new Vec3d(horizBack.x * ct, stp, horizBack.z * ct).normalize();
        Vec3d torsoFwd = torsoBack.multiply(-1.0);

        // Compute pose-accurate pelvis anchor (seamlessly blends Standing -> Sneaking -> Crawling/Gliding -> Sleeping)
        double lean = st.smoothLean;
        double sneak = st.smoothSneak;
        double pelvisY;
        double pelvisBackOff;
        if (sleeping) {
            pelvisY = 0.20;
            pelvisBackOff = 0.0;
        } else {
            double uprightPelvisY = 0.72 - 0.10 * sneak;
            double pronePelvisY = gliding ? 0.30 : 0.24;
            pelvisY = uprightPelvisY + (pronePelvisY - uprightPelvisY) * lean;
            pelvisBackOff = 0.08 * sneak + 0.14 * lean;
        }
        Vec3d pelvis = pos.add(horizBack.x * pelvisBackOff, pelvisY, horizBack.z * pelvisBackOff);
        Vec3d back = pelvis.add(torsoUp.multiply(0.34)).add(torsoBack.multiply(0.16));
        Vec3d shoulder = pelvis.add(torsoUp.multiply(0.50)).add(torsoBack.multiply(0.15));
        Vec3d neck = pelvis.add(torsoUp.multiply(0.66 - 0.04 * sneak));

        // Full 3D head basis (tracks headYaw + headPitch accurately, plus forward tilt when crawling/swimming)
        double effectiveHeadPitch = headPitchRad;
        if (sleeping) {
            effectiveHeadPitch = -Math.PI * 0.5;
        } else if (lean > 0.01) {
            // While crawling/swimming/gliding, MC tilts head slightly forward relative to vertical
            double proneBias = gliding ? 0.52 : 0.35;
            effectiveHeadPitch = headPitchRad * (1.0 - lean * 0.35) + proneBias * lean;
        }
        double syH = Math.sin(headYawRad), cyH = Math.cos(headYawRad);
        double spH = Math.sin(effectiveHeadPitch), cpH = Math.cos(effectiveHeadPitch);
        Vec3d headFwd = new Vec3d(-syH * cpH, -spH, cyH * cpH).normalize();
        Vec3d headRight = new Vec3d(-cyH, 0.0, -syH);
        Vec3d headUp = new Vec3d(-syH * spH, cpH, cyH * spH).normalize();

        // Gentler hat/crown/halo basis: tilts with body lean and gentle 32% of head pitch (so crowns/hats follow cleanly without neck-clipping)
        double hatPitch = sleeping ? -Math.PI * 0.5
                : (MathHelper.clamp(headPitchRad, -0.85, 0.85) * 0.32 + (gliding ? 0.45 : 0.28) * lean);
        double spHat = Math.sin(hatPitch), cpHat = Math.cos(hatPitch);
        Vec3d hatFwd = new Vec3d(-syH * cpHat, -spHat, cyH * cpHat).normalize();
        Vec3d hatRight = headRight;
        Vec3d hatUp = new Vec3d(-syH * spHat, cpHat, cyH * spHat).normalize();

        Vec3d headCenter = neck.add(headUp.multiply(0.22));
        Vec3d headTop = neck.add(hatUp.multiply(0.42));

        PoseFrame pf = new PoseFrame(
                pos, pelvis, back, shoulder, neck, headCenter, headTop,
                right, left, torsoUp, torsoBack, torsoFwd,
                horizFwd, horizBack,
                headRight, headUp, headFwd,
                hatRight, hatUp, hatFwd,
                bodyYawRad, headYawRad, headPitchRad, st.smoothTorsoPitch,
                sneak, lean, st.smoothHeight, st.smoothEyeHeight,
                st.smoothSpeed, st.smoothVy, dt,
                sleeping, gliding, swimmingOrCrawling
        );
        st.cachedFrame = frame;
        st.cachedPose = pf;
        return pf;
    }

    /**
     * Smoothly integrates wing flap phase per player so jumping, landing, sprinting, or changing
     * speed NEVER causes a phase teleport or discontinuous wing jump!
     */
    public static double[] advanceWingKinematics(PlayerEntity player, float flapSpeed, PoseFrame pf) {
        PoseState st = POSE_STATES.get(player.getId());
        if (st == null) {
            WING_KIN_SCRATCH[0] = timeSec() * 2.6 * flapSpeed;
            WING_KIN_SCRATCH[1] = 0.0;
            return WING_KIN_SCRATCH;
        }
        boolean airborne = !player.isOnGround();
        double targetMult = pf.gliding ? 1.55 : (airborne ? 1.38 : (player.isSprinting() ? 1.18 : 1.0));
        double targetSweep = Math.min(18.0, pf.smoothSpeed * 42.0) + (pf.gliding ? 10.0 : (airborne ? -4.0 : 0.0));
        if (pf.dt > 0.0) {
            double k = 1.0 - Math.exp(-6.5 * pf.dt);
            st.smoothWingMult += (targetMult - st.smoothWingMult) * k;
            st.smoothSweepBonus += (targetSweep - st.smoothSweepBonus) * k;
            st.wingPhase += pf.dt * 2.6 * flapSpeed * st.smoothWingMult;
            if (st.wingPhase > Math.PI * 2000.0) {
                st.wingPhase -= Math.PI * 2000.0;
            }
        }
        WING_KIN_SCRATCH[0] = st.wingPhase;
        WING_KIN_SCRATCH[1] = st.smoothSweepBonus;
        return WING_KIN_SCRATCH;
    }

    /** Draws a true additive neon bloom billboard sprite (zero depth cutout artifacts). */
    public static void drawGlowSprite(Render3DEvent event, double x, double y, double z, float radius, Color color) {
        drawGlowSprite(event, x, y, z, radius, color, true);
    }

    public static void drawGlowSprite(Render3DEvent event, double x, double y, double z, float radius, Color color, boolean depthTest) {
        if (color == null || color.getAlpha() <= 3 || radius <= 0.001f) return;
        if (glowTex == null) {
            glowTex = TextureLoader.loadTexture("assets/kothfx/particles/glow.png");
        }
        if (glowTex == null) return;
        Vector3d rel = RenderCore.toCameraRelative(event.context, x, y, z, SCRATCH_REL);
        float yaw = event.context.camera().getYaw();
        float pitch = event.context.camera().getPitch();
        if (yaw != cachedCamYaw || pitch != cachedCamPitch) {
            cachedCamYaw = yaw;
            cachedCamPitch = pitch;
            BILLBOARD_ROT_CACHE.identity()
                    .rotateY((float) Math.toRadians(-yaw))
                    .rotateX((float) Math.toRadians(pitch));
        }
        Matrix4f m = BILLBOARD_MAT.set(BILLBOARD_ROT_CACHE);
        m.setTranslation((float) rel.x, (float) rel.y, (float) rel.z);
        RoundedTextureShader.drawWorldGlowArgb(event.renderer, m, glowTex,
                -radius, -radius, 0f, radius, radius, 0f, color.getRGB(), depthTest);
    }

    /**
     * Draws a volumetric camera-facing glowing 3D beam/ribbon segment from A to B with tapered
     * half-widths wA -> wB and a bright additive core + soft fading edges.
     */
    public static void drawGlowRibbon3D(Render3DEvent event,
                                        double ax, double ay, double az,
                                        double bx, double by, double bz,
                                        double wA, double wB,
                                        Color colA, Color colB, boolean depthTest) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double segLenSq = dx * dx + dy * dy + dz * dz;
        if (segLenSq < 1e-12) return;
        Vec3d cam = event.context.camera().getCameraPos();
        double mx = (ax + bx) * 0.5 - cam.x;
        double my = (ay + by) * 0.5 - cam.y;
        double mz = (az + bz) * 0.5 - cam.z;
        double sx = dy * mz - dz * my;
        double sy = dz * mx - dx * mz;
        double sz = dx * my - dy * mx;
        double slSq = sx * sx + sy * sy + sz * sz;
        if (slSq < 1e-12) { sx = 1; sy = 0; sz = 0; }
        else { double invSl = 1.0 / Math.sqrt(slSq); sx *= invSl; sy *= invSl; sz *= invSl; }

        int abgrA = ShapeRenderer.toAbgr(colA);
        int abgrB = ShapeRenderer.toAbgr(colB);
        int edgeA = abgrA & 0x00FFFFFF;
        int edgeB = abgrB & 0x00FFFFFF;

        ShapeRenderer.drawGlowQuad3DAbgr(event.context, event.renderer,
                ax - sx * wA, ay - sy * wA, az - sz * wA,
                ax, ay, az,
                bx, by, bz,
                bx - sx * wB, by - sy * wB, bz - sz * wB,
                edgeA, abgrA, abgrB, edgeB, depthTest);
        ShapeRenderer.drawGlowQuad3DAbgr(event.context, event.renderer,
                ax, ay, az,
                ax + sx * wA, ay + sy * wA, az + sz * wA,
                bx + sx * wB, by + sy * wB, bz + sz * wB,
                bx, by, bz,
                abgrA, edgeA, edgeB, abgrB, depthTest);
    }

    /** Draws a solid 3D extruded rectangular bar from A to B with width vector w and thickness vector t. */
    public static void drawSolidBar3D(Render3DEvent event,
                                      double ax, double ay, double az,
                                      double bx, double by, double bz,
                                      double wx, double wy, double wz,
                                      double tx, double ty, double tz,
                                      Color frontCol, Color sideCol, Color backCol, boolean depthTest) {
        double a0x = ax - wx - tx, a0y = ay - wy - ty, a0z = az - wz - tz;
        double a1x = ax + wx - tx, a1y = ay + wy - ty, a1z = az + wz - tz;
        double a2x = ax + wx + tx, a2y = ay + wy + ty, a2z = az + wz + tz;
        double a3x = ax - wx + tx, a3y = ay - wy + ty, a3z = az - wz + tz;

        double b0x = bx - wx - tx, b0y = by - wy - ty, b0z = bz - wz - tz;
        double b1x = bx + wx - tx, b1y = by + wy - ty, b1z = bz + wz - tz;
        double b2x = bx + wx + tx, b2y = by + wy + ty, b2z = bz + wz + tz;
        double b3x = bx - wx + tx, b3y = by - wy + ty, b3z = bz - wz + tz;

        ShapeRenderer.drawSolidQuad3D(event.context, event.renderer, a0x, a0y, a0z, a1x, a1y, a1z, b1x, b1y, b1z, b0x, b0y, b0z, backCol, backCol, backCol, backCol, depthTest);
        ShapeRenderer.drawSolidQuad3D(event.context, event.renderer, a3x, a3y, a3z, a2x, a2y, a2z, b2x, b2y, b2z, b3x, b3y, b3z, frontCol, frontCol, frontCol, frontCol, depthTest);
        ShapeRenderer.drawSolidQuad3D(event.context, event.renderer, a0x, a0y, a0z, a3x, a3y, a3z, b3x, b3y, b3z, b0x, b0y, b0z, sideCol, sideCol, sideCol, sideCol, depthTest);
        ShapeRenderer.drawSolidQuad3D(event.context, event.renderer, a1x, a1y, a1z, a2x, a2y, a2z, b2x, b2y, b2z, b1x, b1y, b1z, sideCol, sideCol, sideCol, sideCol, depthTest);
    }

    /** Draws a faceted 3D octahedron crystal / pearl / diamond centered at (cx, cy, cz). */
    public static void drawCrystal3D(Render3DEvent event, double cx, double cy, double cz,
                                     double rx, double ry, double rz,
                                     Color topCol, Color midCol, Color botCol, boolean depthTest) {
        CRYSTAL_X[0] = cx + rx; CRYSTAL_X[1] = cx; CRYSTAL_X[2] = cx - rx; CRYSTAL_X[3] = cx;
        CRYSTAL_Z[0] = cz; CRYSTAL_Z[1] = cz + rz; CRYSTAL_Z[2] = cz; CRYSTAL_Z[3] = cz - rz;
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) & 3;
            ShapeRenderer.drawTri3D(event.context, event.renderer,
                    cx, cy + ry, cz,
                    CRYSTAL_X[i], cy, CRYSTAL_Z[i],
                    CRYSTAL_X[j], cy, CRYSTAL_Z[j],
                    topCol, midCol, midCol, depthTest);
            ShapeRenderer.drawTri3D(event.context, event.renderer,
                    cx, cy - ry, cz,
                    CRYSTAL_X[j], cy, CRYSTAL_Z[j],
                    CRYSTAL_X[i], cy, CRYSTAL_Z[i],
                    botCol, midCol, midCol, depthTest);
        }
    }

    /** Draws a 3D oriented tapered diamond crystal along arbitrary direction (dx, dy, dz). */
    public static void drawOrientedShard(Render3DEvent event,
                                         double bx, double by, double bz,
                                         double dx, double dy, double dz,
                                         double length, double width,
                                         Color baseCol, Color tipCol, boolean depthTest) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-6) return;
        dx /= len; dy /= len; dz /= len;
        double ux = Math.abs(dy) < 0.9 ? -dz : 1.0;
        double uy = 0.0;
        double uz = Math.abs(dy) < 0.9 ? dx : 0.0;
        double ul = Math.sqrt(ux * ux + uz * uz);
        if (ul < 1e-6) { ux = 1; uz = 0; ul = 1; }
        ux /= ul; uz /= ul;
        double vx = dy * uz - dz * uy;
        double vy = dz * ux - dx * uz;
        double vz = dx * uy - dy * ux;

        double mx = bx + dx * (length * 0.34);
        double my = by + dy * (length * 0.34);
        double mz = bz + dz * (length * 0.34);
        double tx = bx + dx * length;
        double ty = by + dy * length;
        double tz = bz + dz * length;

        SHARD_X[0] = mx + ux * width; SHARD_X[1] = mx + vx * width; SHARD_X[2] = mx - ux * width; SHARD_X[3] = mx - vx * width;
        SHARD_Y[0] = my + uy * width; SHARD_Y[1] = my + vy * width; SHARD_Y[2] = my - uy * width; SHARD_Y[3] = my - vy * width;
        SHARD_Z[0] = mz + uz * width; SHARD_Z[1] = mz + vz * width; SHARD_Z[2] = mz - uz * width; SHARD_Z[3] = mz - vz * width;

        Color midBright = blend(baseCol, Color.WHITE, 0.32f);
        Color midShade = blend(baseCol, tipCol, 0.55f);
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) & 3;
            Color fc = (i == 0 || i == 1) ? midBright : midShade;
            ShapeRenderer.drawTri3D(event.context, event.renderer,
                    bx, by, bz, SHARD_X[i], SHARD_Y[i], SHARD_Z[i], SHARD_X[j], SHARD_Y[j], SHARD_Z[j],
                    baseCol, fc, fc, depthTest);
            ShapeRenderer.drawTri3D(event.context, event.renderer,
                    tx, ty, tz, SHARD_X[j], SHARD_Y[j], SHARD_Z[j], SHARD_X[i], SHARD_Y[i], SHARD_Z[i],
                    tipCol, fc, fc, depthTest);
        }
    }

    /** Draws a thick glowing additive 3D flat ribbon ring in an arbitrary orthonormal plane (axisA, axisB). */
    public static void drawVolumetricRingInBasis(Render3DEvent event, Vec3d center, Vec3d axisA, Vec3d axisB,
                                                 double radius, double halfWidth, int segs,
                                                 Color coreCol, Color edgeCol, boolean depthTest) {
        drawVolumetricRingRaw(event, center.x, center.y, center.z,
                axisA.x, axisA.y, axisA.z, axisB.x, axisB.y, axisB.z,
                radius, halfWidth, segs, ShapeRenderer.toAbgr(coreCol), ShapeRenderer.toAbgr(edgeCol), depthTest);
    }

    /** Draws a thick glowing additive 3D flat ribbon ring in a tilted plane around (cx, cy, cz). */
    public static void drawVolumetricRing(Render3DEvent event, double cx, double cy, double cz,
                                          double radius, double halfWidth, double tiltX, double tiltZ,
                                          int segs, Color coreCol, Color edgeCol, boolean depthTest) {
        double cX = Math.cos(tiltX), sX = Math.sin(tiltX);
        double cZ = Math.cos(tiltZ), sZ = Math.sin(tiltZ);
        // Rotated basis of (1, 0, 0) and (0, 0, 1) under rotXZ — zero heap allocations!
        double ax = cZ, ay = sZ, az = 0.0;
        double bx = sX * sZ, by = -sX * cZ, bz = cX;
        drawVolumetricRingRaw(event, cx, cy, cz, ax, ay, az, bx, by, bz,
                radius, halfWidth, segs, ShapeRenderer.toAbgr(coreCol), ShapeRenderer.toAbgr(edgeCol), depthTest);
    }

    private static void drawVolumetricRingRaw(Render3DEvent event,
                                              double cx, double cy, double cz,
                                              double ax, double ay, double az,
                                              double bx, double by, double bz,
                                              double radius, double halfWidth, int segs,
                                              int coreAbgr, int edgeAbgr, boolean depthTest) {
        if (segs <= 2) return;
        double rIn = Math.max(0.008, radius - halfWidth);
        double rOut = radius + halfWidth;
        double step = (Math.PI * 2.0) / segs;
        double dc = Math.cos(step), ds = Math.sin(step);
        double c0 = 1.0, s0 = 0.0;
        double d0x = ax, d0y = ay, d0z = az;

        for (int i = 0; i < segs; i++) {
            double c1 = (i == segs - 1) ? 1.0 : (c0 * dc - s0 * ds);
            double s1 = (i == segs - 1) ? 0.0 : (s0 * dc + c0 * ds);
            double d1x = ax * c1 + bx * s1;
            double d1y = ay * c1 + by * s1;
            double d1z = az * c1 + bz * s1;

            ShapeRenderer.drawGlowQuad3DAbgr(event.context, event.renderer,
                    cx + d0x * rIn, cy + d0y * rIn, cz + d0z * rIn,
                    cx + d1x * rIn, cy + d1y * rIn, cz + d1z * rIn,
                    cx + d1x * radius, cy + d1y * radius, cz + d1z * radius,
                    cx + d0x * radius, cy + d0y * radius, cz + d0z * radius,
                    edgeAbgr, edgeAbgr, coreAbgr, coreAbgr, depthTest);
            ShapeRenderer.drawGlowQuad3DAbgr(event.context, event.renderer,
                    cx + d0x * radius, cy + d0y * radius, cz + d0z * radius,
                    cx + d1x * radius, cy + d1y * radius, cz + d1z * radius,
                    cx + d1x * rOut, cy + d1y * rOut, cz + d1z * rOut,
                    cx + d0x * rOut, cy + d0y * rOut, cz + d0z * rOut,
                    coreAbgr, coreAbgr, edgeAbgr, edgeAbgr, depthTest);
            c0 = c1; s0 = s1;
            d0x = d1x; d0y = d1y; d0z = d1z;
        }
    }

    public static Color withAlpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), MathHelper.clamp(alpha, 0, 255));
    }

    public static Color blend(Color a, Color b, float t) {
        t = MathHelper.clamp(t, 0f, 1f);
        return new Color(
                Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t),
                Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * t)
        );
    }

    public static Color hsb(float hue, float sat, float bri, int alpha) {
        Color c = Color.getHSBColor(hue - (float) Math.floor(hue), MathHelper.clamp(sat, 0f, 1f), MathHelper.clamp(bri, 0f, 1f));
        return withAlpha(c, alpha);
    }
}
