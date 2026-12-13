package dev.koth.module.emote;

/**
 * Procedural 3D kinematics evaluator for all 90 KOTH emotes.
 *
 * <p>Coordinate conventions (verified against MC 1.21.11 {@code LivingEntityRenderer} & {@code BipedEntityModel}):
 * <ul>
 *   <li>Whole-body transform ({@code setupTransforms}): +Y is UP, -Z is FRONT, +Z is BACK.
 *       {@code bodyPitch > 0} pitches top backward (Backflip / Matrix limbo); {@code bodyPitch < 0} pitches forward (Frontflip / Pushups).</li>
 *   <li>Limbs ({@code BipedEntityModel}): negative {@code pitch} raises arms/legs forward/overhead ({@code -PI} = straight up,
 *       {@code -PI/2} = straight forward); positive {@code rightArmRoll} / negative {@code leftArmRoll} abducts limbs outward.</li>
 * </ul>
 */
public final class EmoteAnimator {
    private static final float PI = (float) Math.PI;
    private static final float TAU = (float) (Math.PI * 2.0);
    private static final float HALF_PI = PI * 0.5f;

    private EmoteAnimator() {}

    public static EmotePose evaluate(EmoteCatalog.Emote emote, double elapsedSec, float blend) {
        EmotePose p = new EmotePose();
        p.blend = Math.clamp(blend, 0f, 1f);
        if (emote == null || p.blend <= 0.001f) return p;

        float cycle = Math.max(0.25f, emote.cycleSec());
        float u = (float) ((elapsedSec / cycle) % 1.0);
        if (u < 0f) u += 1f;
        float w = u * TAU;
        float s = (float) Math.sin(w);
        float c = (float) Math.cos(w);
        float s2 = (float) Math.sin(w * 2f);
        float c2 = (float) Math.cos(w * 2f);
        float absS = Math.abs(s);

        switch (emote.id()) {
            // ================= 1. ACROBATICS & FLIPS (12) =================
            case "backflip" -> animateFlip(p, u, 1f, 0f, 0f, 0.92f, true);
            case "frontflip" -> animateFlip(p, u, -1f, 0f, 0f, 0.88f, false);
            case "double_backflip" -> animateFlip(p, u, 2f, 0f, 0f, 1.32f, true);
            case "side_flip" -> animateFlip(p, u, 0f, 0f, 1f, 0.92f, true);
            case "corkscrew" -> animateFlip(p, u, 1f, 1f, 0.28f, 1.05f, true);
            case "cartwheel" -> {
                float roll = u * TAU;
                float hop = 0.22f * (float) Math.sin(u * PI);
                p.offsetY = hop;
                p.offsetX = 0.28f * (float) Math.sin(w);
                p.pivotY = 0.92f;
                p.bodyRoll = roll;
                p.setArms(-2.65f, 0f, 0.42f, -2.65f, 0f, -0.42f);
                p.setLegs(0f, 0f, 0.48f, 0f, 0f, -0.48f);
                p.setHead(-0.2f, 0f, 0f);
            }
            case "back_handspring" -> {
                if (u < 0.22f) {
                    float k = smooth(u / 0.22f);
                    p.offsetY = -0.18f * k;
                    p.bodyPitch = 0.25f * k;
                    p.setArms(0.95f * k, 0f, 0.15f, 0.95f * k, 0f, -0.15f);
                    p.setLegs(-0.55f * k, 0f, 0.08f, -0.55f * k, 0f, -0.08f);
                } else if (u < 0.78f) {
                    float k = (u - 0.22f) / 0.56f;
                    float arc = (float) Math.sin(k * PI);
                    p.offsetY = 0.55f * arc - 0.08f * (1f - arc);
                    p.bodyPitch = k * TAU;
                    p.setArms(-2.85f, 0f, 0.16f, -2.85f, 0f, -0.16f);
                    p.setLegs(0.35f * (float) Math.sin(k * TAU), 0f, 0.12f, -0.25f * (float) Math.sin(k * TAU), 0f, -0.12f);
                } else {
                    float k = 1f - smooth((u - 0.78f) / 0.22f);
                    p.offsetY = -0.14f * k;
                    p.setArms(-0.8f * k, 0f, 0.45f * k, -0.8f * k, 0f, -0.45f * k);
                    p.setLegs(-0.35f * k, 0f, 0.15f * k, -0.35f * k, 0f, -0.15f * k);
                }
            }
            case "wall_flip" -> {
                if (u < 0.28f) {
                    float k = u / 0.28f;
                    p.offsetY = 0.52f * k;
                    p.offsetZ = -0.25f * (float) Math.sin(k * PI);
                    p.bodyPitch = -0.25f * (1f - k);
                    p.setLegs(-1.1f * (float) Math.sin(k * PI), 0f, 0.1f, 0.65f * (float) Math.sin(k * PI), 0f, -0.1f);
                    p.setArms(-1.6f * k, 0f, 0.25f, -1.6f * k, 0f, -0.25f);
                } else if (u < 0.82f) {
                    float k = (u - 0.28f) / 0.54f;
                    p.offsetY = 0.52f * (1f - k) + 0.62f * (float) Math.sin(k * PI);
                    p.bodyPitch = smooth(k) * TAU;
                    p.setArms(-2.1f, 0f, 0.45f, -2.1f, 0f, -0.45f);
                    p.setLegs(-1.25f * (float) Math.sin(k * PI), 0f, 0.12f, -1.25f * (float) Math.sin(k * PI), 0f, -0.12f);
                } else {
                    float k = 1f - smooth((u - 0.82f) / 0.18f);
                    p.offsetY = -0.16f * k;
                    p.setArms(-0.6f * k, 0f, 0.6f * k, -0.6f * k, 0f, -0.6f * k);
                }
            }
            case "gainer" -> {
                if (u < 0.20f) {
                    float k = smooth(u / 0.20f);
                    p.offsetY = -0.16f * k;
                    p.setLegs(-0.9f * k, 0f, 0.1f, 0.35f * k, 0f, -0.1f);
                    p.setArms(-1.4f * k, 0f, 0.3f, -1.4f * k, 0f, -0.3f);
                } else if (u < 0.82f) {
                    float k = (u - 0.20f) / 0.62f;
                    float arc = (float) Math.sin(k * PI);
                    p.offsetY = 1.02f * arc;
                    p.bodyPitch = k * TAU;
                    // Open heroic layout pose
                    p.setArms(-1.55f, 0f, 1.15f, -1.55f, 0f, -1.15f);
                    p.setLegs(0.35f * arc, 0f, 0.18f, -0.25f * arc, 0f, -0.18f);
                } else {
                    float k = 1f - smooth((u - 0.82f) / 0.18f);
                    p.offsetY = -0.14f * k;
                    p.setArms(-0.4f * k, 0f, 0.7f * k, -0.4f * k, 0f, -0.7f * k);
                }
            }
            case "butterfly_twist" -> {
                float arc = (float) Math.sin(u * PI);
                p.offsetY = 0.78f * arc;
                p.pivotY = 0.95f;
                p.bodyPitch = -1.35f * arc;
                p.bodyYaw = u * TAU;
                p.bodyRoll = 0.35f * s;
                p.setArms(-1.4f, 0f, 1.35f, -1.4f, 0f, -1.35f);
                p.setLegs(0.25f * s, 0f, 0.32f, -0.25f * s, 0f, -0.32f);
            }
            case "air_roll" -> {
                p.offsetY = 0.65f + 0.14f * s;
                p.pivotY = 0.92f;
                p.bodyPitch = 0.35f * c;
                p.bodyRoll = u * TAU;
                p.bodyYaw = 0.45f * s;
                p.setArms(-1.2f + 0.25f * s, 0f, 0.95f, -1.2f - 0.25f * s, 0f, -0.95f);
                p.setLegs(-0.45f, 0f, 0.20f, -0.25f, 0f, -0.20f);
            }
            case "cannonball" -> {
                float arc = (float) Math.sin(u * PI);
                float tuck = smooth(Math.min(1f, arc * 1.6f));
                p.offsetY = 1.05f * arc;
                p.bodyPitch = -u * TAU;
                p.setHead(0.55f * tuck, 0f, 0f);
                p.setArms(-1.35f * tuck, -0.55f * tuck, -0.35f * tuck, -1.35f * tuck, 0.55f * tuck, 0.35f * tuck);
                p.setLegs(-1.65f * tuck, 0f, 0.14f, -1.65f * tuck, 0f, -0.14f);
            }

            // ================= 2. FORTNITE & VIRAL DANCES (14) =================
            case "griddy" -> {
                float hop = Math.abs(s2) * 0.14f;
                p.offsetY = hop;
                p.bodyYaw = 0.16f * s;
                p.bodyRoll = 0.08f * s;
                p.setHead(0.18f + 0.12f * absS, 0.22f * s, 0.10f * c);
                // Iconic rhythmic arm swing forward-back + occasional b-glasses raise
                float glassPhase = u > 0.62f && u < 0.90f ? (float) Math.sin(((u - 0.62f) / 0.28f) * PI) : 0f;
                float swing = 1.15f * s;
                float rArmP = lerp(-0.45f + swing, -2.05f, glassPhase);
                float lArmP = lerp(-0.45f - swing, -2.05f, glassPhase);
                p.setArms(rArmP, -0.45f * glassPhase, 0.28f + 0.18f * absS, lArmP, 0.45f * glassPhase, -0.28f - 0.18f * absS);
                p.setLegs(-0.78f * Math.max(0f, s) + 0.25f * Math.max(0f, -s), 0f, 0.14f,
                          -0.78f * Math.max(0f, -s) + 0.25f * Math.max(0f, s), 0f, -0.14f);
            }
            case "floss" -> {
                float hip = s;
                p.offsetX = 0.14f * hip;
                p.bodyRoll = -0.12f * hip;
                p.setTorso(0f, 0.22f * hip, 0.10f * hip);
                p.setHead(0.05f, -0.18f * hip, -0.08f * hip);
                // Fast opposing front/back arm sweeps across the body
                float cross = -hip * 0.95f;
                float backFront = s2 > 0 ? 0.52f : -0.58f;
                p.setArms(backFront, cross, 0.15f - 0.55f * hip, -backFront * 0.85f, cross, -0.15f - 0.55f * hip);
                p.setLegs(0.12f * c, 0f, 0.18f + 0.12f * hip, -0.12f * c, 0f, -0.18f + 0.12f * hip);
            }
            case "orange_justice" -> {
                float bounce = 0.12f * Math.abs(s2);
                p.offsetY = -0.12f + bounce;
                p.bodyRoll = 0.14f * s;
                p.bodyYaw = 0.24f * s;
                p.setHead(0.10f * c2, -0.20f * s, 0.15f * s);
                // Wide dramatic clapping & swinging orange-shirt arms
                float clap = Math.max(0f, s2);
                p.setArms(-1.35f + 0.65f * s, -0.75f * clap, 0.95f * (1f - clap) + 0.15f,
                          -1.35f - 0.65f * s, 0.75f * clap, -0.95f * (1f - clap) - 0.15f);
                p.setLegs(-0.55f - 0.30f * absS, 0.22f * s, 0.34f + 0.15f * s,
                          -0.55f - 0.30f * absS, -0.22f * s, -0.34f + 0.15f * s);
            }
            case "take_the_l" -> {
                float hop = 0.18f * Math.abs(s);
                p.offsetY = hop;
                p.bodyRoll = 0.10f * s;
                p.setHead(-0.08f, 0.15f * s, 0.12f * c);
                // Right hand making L on forehead, left hand on hip
                p.setArms(-2.35f, -0.42f, 0.22f, -0.45f, 0.35f, -0.58f);
                // Alternating high goofy kicks!
                p.setLegs(s > 0 ? -1.45f * s : 0.25f * -s, 0f, 0.25f * Math.max(0f, s),
                          s < 0 ? -1.45f * -s : 0.25f * s, 0f, -0.25f * Math.max(0f, -s));
            }
            case "default_dance" -> {
                // Iconic 4-phase choreography: clap -> groove -> double-step -> triumphant point!
                if (u < 0.22f) {
                    float k = (float) Math.sin((u / 0.22f) * PI);
                    p.offsetY = 0.08f * k;
                    p.setArms(-1.35f, -0.68f * k, 0.25f * (1f - k), -1.35f, 0.68f * k, -0.25f * (1f - k));
                    p.setLegs(-0.22f * k, 0f, 0.12f, 0.22f * k, 0f, -0.12f);
                } else if (u < 0.55f) {
                    float k = (u - 0.22f) / 0.33f;
                    float g = (float) Math.sin(k * TAU * 2f);
                    p.offsetY = 0.10f * Math.abs(g);
                    p.bodyYaw = 0.35f * g;
                    p.setArms(-0.95f + 0.65f * g, -0.35f * g, 0.72f, -0.95f - 0.65f * g, 0.35f * g, -0.72f);
                    p.setLegs(-0.55f * g, 0f, 0.24f, 0.55f * g, 0f, -0.24f);
                } else if (u < 0.78f) {
                    float k = (u - 0.55f) / 0.23f;
                    float spin = smooth(k);
                    p.offsetY = 0.14f * (float) Math.sin(k * PI);
                    p.bodyYaw = spin * TAU;
                    p.setArms(-1.2f, 0f, 0.85f, -1.2f, 0f, -0.85f);
                    p.setLegs(-0.35f, 0f, 0.18f, 0.35f, 0f, -0.18f);
                } else {
                    float k = smooth((u - 0.78f) / 0.22f);
                    float pop = (float) Math.sin(k * PI);
                    p.offsetY = 0.07f * pop;
                    p.setHead(-0.10f, -0.25f * pop, 0.12f * pop);
                    p.setArms(-1.75f * pop - 0.3f, -0.2f, 0.45f, -0.55f, 0.35f, -0.55f);
                    p.setLegs(-0.18f, 0f, 0.22f, 0.18f, 0f, -0.22f);
                }
            }
            case "electro_shuffle" -> {
                float beat = (float) Math.sin(w * 2f);
                p.offsetY = 0.13f * Math.abs(beat);
                p.bodyYaw = 0.32f * s;
                p.bodyRoll = 0.10f * c;
                p.setHead(0.12f * beat, -0.25f * s, 0.12f * s);
                p.setArms(-1.45f + 0.85f * beat, -0.35f * s, 0.55f + 0.35f * c,
                          -1.45f - 0.85f * beat, 0.35f * s, -0.55f - 0.35f * c);
                p.setLegs(-0.95f * s, 0.25f * beat, 0.22f, 0.95f * s, -0.25f * beat, -0.22f);
            }
            case "hype" -> {
                float hop = 0.20f * Math.max(0f, s2);
                p.offsetY = hop;
                p.bodyRoll = 0.15f * s;
                p.setHead(0.15f * s2, 0.20f * s, 0.14f * s);
                // Shoot dance: both arms pumping forward & out on beat while kicking out right leg!
                float pump = Math.max(0f, s2);
                p.setArms(-1.55f - 0.55f * pump, -0.25f, 0.35f + 0.55f * pump,
                          -1.15f - 0.45f * pump, 0.25f, -0.35f - 0.55f * pump);
                p.setLegs(-0.95f * pump, 0f, 0.55f * pump + 0.12f, -0.25f * (1f - pump), 0f, -0.15f);
            }
            case "scenario" -> {
                p.offsetY = 0.09f * absS;
                p.offsetX = 0.16f * s;
                p.bodyYaw = 0.22f * c;
                p.setHead(0.08f * s2, 0.18f * s, 0.12f * c);
                p.setArms(-1.25f + 0.65f * s, -0.35f * c, 0.65f + 0.35f * s2,
                          -1.25f - 0.65f * s, 0.35f * c, -0.65f - 0.35f * s2);
                p.setLegs(-0.62f * s, 0.20f * c, 0.24f, 0.62f * s, -0.20f * c, -0.24f);
            }
            case "billy_bounce" -> {
                p.offsetY = 0.12f * Math.abs(s2);
                p.bodyRoll = 0.16f * s;
                p.setHead(0.14f * c2, 0.22f * s, -0.18f * s);
                p.setArms(-0.85f + 0.55f * s, -0.28f * c, 0.45f + 0.30f * s,
                          -0.85f - 0.55f * s, 0.28f * c, -0.45f + 0.30f * s);
                p.setLegs(-0.68f * s, 0f, 0.18f, 0.68f * s, 0f, -0.18f);
                p.keepWalkingLegs = true;
            }
            case "smooth_moves" -> {
                if (u < 0.5f) {
                    float k = u / 0.5f;
                    p.offsetX = 0.24f * (float) Math.sin(k * TAU);
                    p.offsetY = 0.08f * Math.abs((float) Math.sin(k * TAU * 2f));
                    p.bodyYaw = 0.35f * (float) Math.sin(k * TAU);
                    p.setArms(-1.65f, -0.3f * (float) Math.cos(k * TAU), 0.75f, -0.95f, 0.3f, -0.65f);
                    p.setLegs(-0.45f * (float) Math.sin(k * TAU), 0f, 0.22f, 0.45f * (float) Math.sin(k * TAU), 0f, -0.22f);
                } else {
                    float k = (u - 0.5f) / 0.5f;
                    p.bodyYaw = smooth(k) * TAU;
                    p.offsetY = 0.14f * (float) Math.sin(k * PI);
                    p.setArms(-1.75f, 0f, 0.35f, -1.75f, 0f, -0.35f);
                    p.setLegs(-0.2f, 0f, 0.18f, 0.2f, 0f, -0.18f);
                }
            }
            case "dab" -> {
                float hold = smooth(Math.min(1f, (float) Math.sin(u * PI) * 1.8f));
                p.bodyYaw = -0.38f * hold;
                p.bodyRoll = -0.14f * hold;
                p.setHead(0.55f * hold, -0.52f * hold, 0.22f * hold);
                p.setArms(-1.85f * hold, -0.95f * hold, 0.32f * hold, -2.05f * hold, 0.15f * hold, -1.15f * hold);
                p.setLegs(-0.22f * hold, 0f, 0.22f * hold, 0.18f * hold, 0f, -0.22f * hold);
            }
            case "infinite_dab" -> {
                float side = s >= 0 ? 1f : -1f;
                float snap = smooth(Math.min(1f, absS * 2.1f));
                p.offsetY = 0.06f * snap;
                p.bodyYaw = -0.40f * side * snap;
                p.setHead(0.55f * snap, -0.55f * side * snap, 0.22f * side * snap);
                if (side > 0) {
                    p.setArms(-1.85f * snap, -0.95f * snap, 0.30f, -2.05f * snap, 0.15f, -1.20f * snap);
                } else {
                    p.setArms(-2.05f * snap, -0.15f, 1.20f * snap, -1.85f * snap, 0.95f * snap, -0.30f);
                }
                p.setLegs(-0.25f * side * snap, 0f, 0.20f, 0.25f * side * snap, 0f, -0.20f);
            }
            case "gangnam" -> {
                float bounce = 0.14f * Math.abs(s2);
                p.offsetY = -0.12f + bounce;
                p.bodyRoll = 0.10f * s;
                boolean lasso = u > 0.5f;
                if (lasso) {
                    p.setArms(-2.75f + 0.25f * s2, 0.45f * c2, 0.35f + 0.35f * s2, -1.15f, 0.45f, -0.22f);
                } else {
                    p.setArms(-1.15f + 0.18f * s2, -0.52f, 0.18f, -1.15f + 0.18f * s2, 0.52f, -0.18f);
                }
                p.setLegs(-0.55f - 0.22f * Math.max(0f, s), 0f, 0.38f, -0.55f - 0.22f * Math.max(0f, -s), 0f, -0.38f);
            }
            case "macarena" -> {
                int step = (int) (u * 8f);
                float sub = (u * 8f) - step;
                float k = smooth(Math.min(1f, sub * 2.2f));
                p.offsetY = 0.05f * (float) Math.sin(sub * PI);
                switch (step) {
                    case 0 -> p.setArms(-1.55f * k, 0f, 0.12f, 0f, 0f, -0.08f);
                    case 1 -> p.setArms(-1.55f, 0f, 0.12f, -1.55f * k, 0f, -0.12f);
                    case 2 -> p.setArms(-1.55f, -0.35f * k, 0.25f, -1.55f, 0f, -0.12f);
                    case 3 -> p.setArms(-1.55f, -0.35f, 0.25f, -1.55f, 0.35f * k, -0.25f);
                    case 4 -> p.setArms(-1.15f, -0.85f * k, 0.10f, -1.55f, 0.35f, -0.25f);
                    case 5 -> p.setArms(-1.15f, -0.85f, 0.10f, -1.15f, 0.85f * k, -0.10f);
                    case 6 -> {
                        p.bodyRoll = 0.16f * (float) Math.sin(sub * TAU);
                        p.setArms(-0.45f, -0.35f, 0.52f, -0.45f, 0.35f, -0.52f);
                    }
                    default -> {
                        p.offsetY = 0.20f * (float) Math.sin(sub * PI);
                        p.bodyYaw = smooth(sub) * HALF_PI;
                        p.setArms(-0.75f, 0f, 0.55f, -0.75f, 0f, -0.55f);
                    }
                }
            }

            // ================= 3. BREAKDANCE & STREET (12) =================
            case "headspin" -> {
                p.offsetY = 0.08f;
                p.pivotY = 0.92f;
                p.bodyPitch = PI; // Upside down!
                p.bodyYaw = u * TAU * 2f;
                p.setArms(-1.2f, 0f, 1.35f, -1.2f, 0f, -1.35f);
                p.setLegs(-0.45f, 0f, 0.88f + 0.18f * s, -0.45f, 0f, -0.88f - 0.18f * s);
            }
            case "windmill" -> {
                p.offsetY = -0.38f + 0.08f * absS;
                p.pivotY = 0.85f;
                p.bodyPitch = 1.95f + 0.28f * s;
                p.bodyYaw = u * TAU;
                p.bodyRoll = 0.55f * c;
                p.setArms(-1.1f, -0.4f, 0.85f, -1.1f, 0.4f, -0.85f);
                p.setLegs(-0.35f + 0.35f * s, 0f, 0.92f, -0.35f - 0.35f * s, 0f, -0.92f);
            }
            case "flare" -> {
                p.offsetY = -0.18f + 0.12f * absS;
                p.pivotY = 0.92f;
                p.bodyPitch = 2.35f + 0.25f * c;
                p.bodyYaw = u * TAU;
                p.bodyRoll = 0.35f * s;
                p.setArms(-2.75f, 0f, 0.32f, -2.75f, 0f, -0.32f);
                p.setLegs(-0.85f + 0.45f * s, 0f, 0.95f, -0.85f - 0.45f * s, 0f, -0.95f);
            }
            case "handstand" -> {
                p.offsetY = 0.06f;
                p.pivotY = 0.92f;
                p.bodyPitch = PI + 0.06f * s;
                p.bodyRoll = 0.07f * c;
                p.setArms(-3.05f, 0f, 0.10f, -3.05f, 0f, -0.10f);
                p.setLegs(-0.25f * s, 0f, 0.28f + 0.18f * c, 0.25f * s, 0f, -0.28f - 0.18f * c);
            }
            case "handstand_spin" -> {
                p.offsetY = 0.08f;
                p.pivotY = 0.92f;
                p.bodyPitch = PI;
                p.bodyYaw = u * TAU;
                p.setArms(-3.05f, 0f, 0.14f, -3.05f, 0f, -0.14f);
                p.setLegs(-0.35f, 0f, 0.65f, 0.35f, 0f, -0.65f);
            }
            case "turtle_freeze" -> {
                p.offsetY = -0.44f + 0.04f * s;
                p.pivotY = 0.85f;
                p.bodyPitch = -1.32f + 0.06f * s;
                p.bodyRoll = 0.32f;
                p.bodyYaw = 0.25f * c;
                p.setHead(-0.75f, 0.25f, 0f);
                p.setArms(-1.65f, -0.25f, 0.25f, -0.75f, 0f, -1.25f);
                p.setLegs(-0.45f + 0.18f * s, 0f, 0.72f, 0.35f - 0.18f * s, 0f, -0.58f);
            }
            case "moonwalk" -> {
                p.offsetY = 0.04f * absS;
                p.bodyPitch = -0.12f;
                p.setHead(0.15f, 0.18f * s, 0.08f * c);
                p.setArms(-0.65f + 0.45f * s, -0.15f, 0.22f, -0.65f - 0.45f * s, 0.15f, -0.22f);
                // Smooth gliding reverse foot drag
                float rSlide = s > 0 ? -0.68f * s : 0.55f * -s;
                float lSlide = s < 0 ? -0.68f * -s : 0.55f * s;
                p.setLegs(rSlide, 0f, 0.08f, lSlide, 0f, -0.08f);
            }
            case "robot" -> {
                // Quantized 6-step sharp mechanical snaps!
                float q = (float) Math.floor(u * 6f) / 6f;
                float sub = smooth(Math.min(1f, ((u * 6f) % 1f) * 3.5f));
                float prev = (float) Math.floor(((u + 5f / 6f) % 1f) * 6f) / 6f;
                float a = lerp((float) Math.sin(prev * TAU), (float) Math.sin(q * TAU), sub);
                float b = lerp((float) Math.cos(prev * TAU), (float) Math.cos(q * TAU), sub);
                p.setHead(0.28f * a, 0.52f * b, 0.24f * a);
                p.bodyYaw = 0.22f * b;
                p.setArms(-1.55f + 0.75f * a, 0.35f * b, 0.55f + 0.45f * b,
                          -1.55f - 0.75f * a, -0.35f * b, -0.55f + 0.45f * b);
                p.setLegs(-0.28f * a, 0f, 0.12f, 0.28f * a, 0f, -0.12f);
            }
            case "toprock" -> {
                p.offsetY = 0.12f * Math.abs(s2);
                p.bodyYaw = 0.38f * s;
                p.bodyRoll = 0.14f * c;
                p.setArms(-1.15f, -0.45f * s, 0.85f + 0.35f * c, -1.15f, 0.45f * s, -0.85f - 0.35f * c);
                p.setLegs(-0.75f * Math.max(0f, s), -0.35f * s, 0.22f, -0.75f * Math.max(0f, -s), 0.35f * s, -0.22f);
            }
            case "helicopter" -> {
                p.offsetY = 0.16f + 0.08f * absS;
                p.bodyYaw = u * TAU * 2f;
                p.setArms(-0.15f, 0f, 1.52f, -0.15f, 0f, -1.52f);
                p.setLegs(-0.15f, 0f, 0.16f, 0.15f, 0f, -0.16f);
            }
            case "shuffle" -> {
                p.offsetY = 0.11f * Math.abs(s2);
                p.offsetX = 0.15f * s;
                p.bodyYaw = 0.28f * s;
                p.setArms(-0.75f + 0.65f * s, 0f, 0.32f, -0.75f - 0.65f * s, 0f, -0.32f);
                p.setLegs(-0.92f * s, 0.25f * c, 0.20f, 0.92f * s, -0.25f * c, -0.20f);
            }
            case "cossack_kick" -> {
                p.offsetY = -0.34f + 0.10f * absS;
                p.bodyPitch = -0.10f;
                // Folded arms across chest!
                p.setArms(-1.18f, -0.92f, 0.15f, -1.18f, 0.92f, -0.15f);
                // Rapid alternating high forward leg kicks!
                p.setLegs(s > 0 ? -1.52f * s : -0.45f, 0f, 0.18f, s < 0 ? -1.52f * -s : -0.45f, 0f, -0.18f);
            }

            // ================= 4. COMBAT & ANIME (14) =================
            case "naruto_run" -> {
                p.offsetY = -0.10f + 0.05f * absS;
                p.bodyPitch = -0.78f; // Deep stealth forward lean!
                p.setHead(0.68f, 0f, 0f); // Eyes locked straight ahead!
                p.setArms(1.25f + 0.12f * s, 0f, 0.36f, 1.25f - 0.12f * s, 0f, -0.36f);
                p.setLegs(-0.85f * s, 0f, 0.08f, 0.85f * s, 0f, -0.08f);
                p.keepWalkingLegs = true;
            }
            case "spinjitzu" -> {
                p.offsetY = 0.24f + 0.10f * s;
                p.bodyYaw = u * TAU * 3f;
                p.bodyPitch = 0.08f * c;
                p.setArms(-1.35f, -0.55f, 0.72f, -1.35f, 0.55f, -0.72f);
                p.setLegs(-0.35f, 0f, 0.18f, -0.35f, 0f, -0.18f);
            }
            case "kamehameha" -> {
                if (u < 0.58f) {
                    // Dramatic hip charge-up with trembling energy!
                    float k = smooth(u / 0.58f);
                    float tremor = (float) Math.sin(u * 90f) * 0.04f * k;
                    p.offsetY = -0.16f * k;
                    p.bodyYaw = -0.68f * k;
                    p.bodyPitch = -0.14f * k;
                    p.setHead(0.08f, 0.58f * k, tremor);
                    p.setArms(-0.75f * k + tremor, -0.65f * k, 0.18f, -0.82f * k - tremor, 0.92f * k, -0.10f);
                    p.setLegs(-0.48f * k, 0f, 0.38f * k, 0.35f * k, 0f, -0.38f * k);
                } else {
                    // HAAA!! Full two-hand beam blast forward!
                    float k = smooth(Math.min(1f, (u - 0.58f) / 0.12f));
                    float shake = (float) Math.sin(u * 110f) * 0.035f;
                    p.offsetY = -0.12f;
                    p.bodyYaw = lerp(-0.68f, 0.08f, k);
                    p.bodyPitch = -0.22f * k + shake;
                    p.setHead(0.18f, 0f, shake);
                    p.setArms(-1.58f + shake, -0.22f, 0.08f, -1.58f - shake, 0.22f, -0.08f);
                    p.setLegs(-0.52f, 0f, 0.36f, 0.42f, 0f, -0.36f);
                }
            }
            case "super_saiyan" -> {
                float power = smooth(Math.min(1f, (float) Math.sin(u * PI) * 1.6f));
                float vibrate = (float) Math.sin(u * 120f) * 0.03f * power;
                p.offsetY = 0.18f * power + vibrate * 0.5f;
                p.bodyPitch = 0.28f * power; // Roaring back!
                p.setHead(-0.55f * power, vibrate * 2f, vibrate);
                p.setArms(-0.68f * power + vibrate, -0.22f, 0.68f * power, -0.68f * power - vibrate, 0.22f, -0.68f * power);
                p.setLegs(-0.32f * power, 0f, 0.36f * power, -0.32f * power, 0f, -0.36f * power);
            }
            case "matrix_dodge" -> {
                float lean = smooth(Math.min(1f, (float) Math.sin(u * PI) * 1.45f));
                p.offsetY = -0.38f * lean;
                p.pivotY = 0.45f;
                p.bodyPitch = 1.24f * lean; // 71° dramatic backward bullet-time limbo!
                p.setHead(-0.65f * lean, 0.22f * s, 0f);
                p.setArms(-1.35f + 0.45f * s2, 0f, 1.05f * lean + 0.25f * c2,
                          -1.35f - 0.45f * s2, 0f, -1.05f * lean - 0.25f * c2);
                p.setLegs(-0.95f * lean, 0f, 0.32f * lean, -0.95f * lean, 0f, -0.32f * lean);
            }
            case "roundhouse_kick" -> {
                float spin = smooth(u);
                float kick = (float) Math.sin(u * PI);
                p.offsetY = 0.14f * kick;
                p.bodyYaw = spin * TAU;
                p.bodyRoll = -0.45f * kick;
                p.setArms(-1.15f, -0.35f, 0.65f, -0.85f, 0.35f, -0.65f);
                p.setLegs(-1.85f * kick, 0f, 0.55f * kick, 0.15f * kick, 0f, -0.15f);
            }
            case "tornado_kick" -> {
                float arc = (float) Math.sin(u * PI);
                p.offsetY = 0.78f * arc;
                p.bodyYaw = u * TAU * 1.5f;
                p.bodyRoll = -0.38f * arc;
                p.setArms(-1.35f, 0f, 0.95f, -1.35f, 0f, -0.95f);
                p.setLegs(-1.95f * arc, 0f, 0.52f * arc, -0.65f * arc, 0f, -0.25f);
            }
            case "shadow_boxing" -> {
                p.offsetY = 0.07f * Math.abs(s2);
                p.bodyYaw = 0.38f * s;
                p.bodyPitch = -0.14f;
                p.setHead(0.14f, -0.25f * s, 0.10f * c);
                float rPunch = Math.max(0f, s);
                float lPunch = Math.max(0f, -s);
                p.setArms(-1.15f - 0.62f * rPunch, -0.35f + 0.30f * rPunch, 0.25f,
                          -1.15f - 0.62f * lPunch, 0.35f - 0.30f * lPunch, -0.25f);
                p.setLegs(-0.35f, 0f, 0.24f, 0.35f, 0f, -0.24f);
            }
            case "uppercut" -> {
                if (u < 0.35f) {
                    float k = smooth(u / 0.35f);
                    p.offsetY = -0.22f * k;
                    p.bodyYaw = -0.45f * k;
                    p.bodyPitch = -0.25f * k;
                    p.setArms(0.35f * k, 0f, 0.35f, -1.1f * k, 0.4f * k, -0.25f);
                    p.setLegs(-0.45f * k, 0f, 0.22f, 0.35f * k, 0f, -0.22f);
                } else {
                    float k = (u - 0.35f) / 0.65f;
                    float arc = (float) Math.sin(k * PI);
                    p.offsetY = 0.58f * arc;
                    p.bodyYaw = lerp(-0.45f, 0.55f, smooth(Math.min(1f, k * 2.2f)));
                    p.setArms(-2.95f * Math.min(1f, arc * 1.4f), -0.15f, 0.18f, -0.65f, 0.35f, -0.55f);
                    p.setLegs(-0.65f * arc, 0f, 0.16f, 0.45f * arc, 0f, -0.16f);
                }
            }
            case "ninja_spin" -> {
                p.offsetY = -0.20f + 0.12f * absS;
                p.bodyPitch = -0.38f;
                p.bodyYaw = u * TAU;
                p.setArms(-1.25f, -0.85f, 0.35f, -1.25f, 0.85f, -0.35f);
                p.setLegs(-0.55f, 0f, 0.35f, 0.35f, 0f, -0.35f);
            }
            case "samurai_bow" -> {
                float bow = smooth(Math.min(1f, (float) Math.sin(u * PI) * 1.6f));
                p.pivotY = 0.72f;
                p.bodyPitch = -0.92f * bow;
                p.setHead(0.32f * bow, 0f, 0f);
                p.setArms(0.18f * bow, 0f, 0.12f, 0.18f * bow, 0f, -0.12f);
                p.setLegs(0.92f * bow, 0f, 0.08f, 0.92f * bow, 0f, -0.08f);
            }
            case "sword_flourish" -> {
                p.bodyYaw = 0.55f * s;
                p.setHead(0f, -0.28f * s, 0f);
                p.setArms(-1.65f + 0.95f * s, -0.65f * c, 0.55f + 0.55f * s2, -0.55f, 0.35f, -0.52f);
                p.setLegs(-0.28f, 0f, 0.25f, 0.28f, 0f, -0.25f);
            }
            case "magic_cast" -> {
                float surge = (float) Math.sin(u * PI);
                p.offsetY = 0.22f * surge;
                p.setHead(-0.28f * surge, 0f, 0f);
                p.setArms(-1.65f - 0.85f * surge + 0.25f * s2, -0.45f * c2, 0.55f + 0.45f * surge,
                          -1.65f - 0.85f * surge - 0.25f * s2, 0.45f * c2, -0.55f - 0.45f * surge);
                p.setLegs(-0.18f * surge, 0f, 0.16f, 0.12f * surge, 0f, -0.16f);
            }
            case "telekinesis" -> {
                float trem = (float) Math.sin(u * 80f) * 0.03f;
                p.offsetY = 0.34f + 0.09f * s;
                p.bodyPitch = 0.10f * c;
                p.setHead(-0.12f, 0.08f * s, 0f);
                p.setArms(-1.58f + trem, -0.18f, 0.22f + trem, -1.58f - trem, 0.18f, -0.22f - trem);
                p.setLegs(-0.22f + 0.08f * s, 0f, 0.12f, -0.12f - 0.08f * s, 0f, -0.12f);
            }

            // ================= 5. FITNESS & STUNTS (10) =================
            case "pushups" -> {
                float dip = 0.5f - 0.5f * c; // 0 = up, 1 = down
                p.offsetY = -0.66f - 0.12f * dip;
                p.pivotY = 0.88f;
                p.bodyPitch = -1.46f + 0.16f * dip; // Face-down horizontal!
                p.setHead(-0.85f, 0f, 0f);
                p.setArms(-1.52f + 0.65f * dip, 0f, 0.28f + 0.55f * dip,
                          -1.52f + 0.65f * dip, 0f, -0.28f - 0.55f * dip);
                p.setLegs(0.06f, 0f, 0.10f, 0.06f, 0f, -0.10f);
            }
            case "one_arm_pushup" -> {
                float dip = 0.5f - 0.5f * c;
                p.offsetY = -0.64f - 0.12f * dip;
                p.pivotY = 0.88f;
                p.bodyPitch = -1.44f + 0.16f * dip;
                p.bodyRoll = 0.22f;
                p.setHead(-0.82f, 0.25f, 0f);
                // Right arm pressing, left arm flexed behind back!
                p.setArms(-1.52f + 0.62f * dip, 0f, 0.30f + 0.45f * dip, 0.85f, -0.45f, -0.25f);
                p.setLegs(0.08f, 0f, 0.22f, 0.08f, 0f, -0.22f);
            }
            case "situps" -> {
                float crunch = 0.5f - 0.5f * c;
                p.offsetY = -0.70f;
                p.pivotY = 0.72f;
                p.bodyPitch = lerp(1.48f, 0.42f, crunch); // Lying on back -> crunching up!
                p.setHead(0.45f * crunch, 0f, 0f);
                p.setArms(-2.35f, -0.45f, 0.35f, -2.35f, 0.45f, -0.35f);
                p.setLegs(-1.35f + 0.45f * crunch, 0f, 0.16f, -1.35f + 0.45f * crunch, 0f, -0.16f);
            }
            case "jumping_jacks" -> {
                float open = 0.5f - 0.5f * c;
                p.offsetY = 0.24f * open;
                p.setArms(-2.95f * open, 0f, 0.25f + 1.35f * (float) Math.sin(open * PI),
                          -2.95f * open, 0f, -0.25f - 1.35f * (float) Math.sin(open * PI));
                p.setLegs(0f, 0f, 0.55f * open, 0f, 0f, -0.55f * open);
            }
            case "squats" -> {
                float down = 0.5f - 0.5f * c;
                p.offsetY = -0.34f * down;
                p.bodyPitch = -0.24f * down;
                p.setArms(-1.55f * down, 0f, 0.14f, -1.55f * down, 0f, -0.14f);
                p.setLegs(-0.88f * down, 0f, 0.24f * down + 0.08f, -0.88f * down, 0f, -0.24f * down - 0.08f);
            }
            case "plank" -> {
                p.offsetY = -0.68f + 0.015f * s;
                p.pivotY = 0.88f;
                p.bodyPitch = -1.52f;
                p.setHead(-0.75f, 0f, 0f);
                p.setArms(-1.58f, -0.25f, 0.20f, -1.58f, 0.25f, -0.20f);
                p.setLegs(0f, 0f, 0.08f, 0f, 0f, -0.08f);
            }
            case "burpees" -> {
                if (u < 0.35f) {
                    float k = (float) Math.sin((u / 0.35f) * PI);
                    p.offsetY = 0.58f * k;
                    p.setArms(-2.95f * k, 0f, 0.32f * k, -2.95f * k, 0f, -0.32f * k);
                    p.setLegs(0.20f * k, 0f, 0.18f * k, 0.20f * k, 0f, -0.18f * k);
                } else {
                    float k = (float) Math.sin(((u - 0.35f) / 0.65f) * PI);
                    float flat = smooth(Math.min(1f, k * 1.6f));
                    p.offsetY = -0.68f * flat;
                    p.bodyPitch = -1.48f * flat;
                    p.setHead(-0.75f * flat, 0f, 0f);
                    p.setArms(-1.55f * flat, 0f, 0.30f * flat, -1.55f * flat, 0f, -0.30f * flat);
                }
            }
            case "star_jump" -> {
                float arc = (float) Math.sin(u * PI);
                p.offsetY = 0.86f * arc;
                p.setArms(-2.35f * arc, 0f, 0.95f * arc, -2.35f * arc, 0f, -0.95f * arc);
                p.setLegs(-0.15f * arc, 0f, 0.78f * arc, -0.15f * arc, 0f, -0.78f * arc);
            }
            case "splits" -> {
                float drop = smooth(Math.min(1f, (float) Math.sin(u * PI) * 1.8f));
                p.offsetY = -0.58f * drop;
                p.setArms(-2.65f * drop, 0f, 0.55f * drop, -2.65f * drop, 0f, -0.55f * drop);
                p.setLegs(0f, 0f, 1.48f * drop, 0f, 0f, -1.48f * drop);
            }
            case "boxer_shuffle" -> {
                p.offsetY = 0.08f * Math.abs(s2);
                p.bodyYaw = 0.18f * s;
                p.setArms(-1.28f + 0.15f * s2, -0.45f, 0.22f, -1.38f - 0.15f * s2, 0.45f, -0.22f);
                p.setLegs(-0.48f * s, 0f, 0.18f, 0.48f * s, 0f, -0.18f);
            }

            // ================= 6. MUSIC & PARTY (10) =================
            case "air_guitar" -> {
                p.offsetY = -0.08f + 0.06f * Math.abs(s2);
                p.bodyYaw = -0.28f;
                p.bodyPitch = 0.10f * s2;
                p.setHead(0.32f * s2, 0.20f, 0.12f * s);
                // Right hand rapidly strumming across belly, left hand fretting neck!
                p.setArms(-0.95f + 0.48f * s2, -0.68f, 0.25f, -1.18f + 0.12f * s, 0.35f, -0.45f);
                p.setLegs(-0.22f, 0f, 0.32f, 0.22f, 0f, -0.32f);
            }
            case "drum_solo" -> {
                p.offsetY = -0.06f + 0.05f * absS;
                p.setHead(0.22f * s2, 0.25f * s, 0.14f * c);
                p.setArms(-1.15f + 0.68f * s2, -0.28f + 0.25f * s, 0.32f,
                          -1.15f - 0.68f * s2, 0.28f + 0.25f * s, -0.32f);
                p.setLegs(-0.22f * Math.max(0f, s2), 0f, 0.20f, -0.22f * Math.max(0f, -s2), 0f, -0.20f);
            }
            case "dj_scratch" -> {
                p.offsetY = 0.06f * Math.abs(s2);
                p.bodyRoll = 0.08f * s;
                p.setHead(0.18f * s2, -0.18f, -0.22f);
                // Left hand holding headphones to ear, right hand furiously scratching vinyl!
                p.setArms(-1.15f + 0.22f * s2, -0.35f + 0.45f * s2, 0.28f, -2.25f, 0.38f, -0.42f);
                p.setLegs(-0.18f, 0f, 0.22f, 0.18f, 0f, -0.22f);
            }
            case "violin" -> {
                p.bodyRoll = -0.08f + 0.06f * s;
                p.setHead(0.18f, 0.35f, 0.24f);
                // Left hand holding violin neck, right arm gliding bow smoothly across!
                p.setArms(-1.35f + 0.28f * s, -0.65f + 0.55f * s, 0.38f + 0.22f * c, -1.55f, 0.48f, -0.22f);
                p.setLegs(0f, 0f, 0.12f, 0f, 0f, -0.12f);
            }
            case "conductor" -> {
                p.setHead(0.14f * s, 0.22f * c, 0.10f * s);
                p.setArms(-1.55f + 0.58f * s, -0.45f * c, 0.55f + 0.45f * s2,
                          -1.45f + 0.48f * c, 0.45f * s, -0.55f - 0.35f * s);
            }
            case "salsa" -> {
                p.offsetX = 0.14f * s;
                p.offsetY = 0.06f * absS;
                p.bodyYaw = 0.32f * s;
                p.bodyRoll = 0.14f * c;
                p.setArms(-1.15f + 0.25f * s, -0.35f, 0.62f, -1.15f - 0.25f * s, 0.35f, -0.62f);
                p.setLegs(-0.55f * s, 0.22f * c, 0.20f, 0.55f * s, -0.22f * c, -0.20f);
            }
            case "ballet_pirouette" -> {
                p.offsetY = 0.12f;
                p.bodyYaw = u * TAU;
                p.setArms(-2.75f, -0.22f, 0.28f, -2.75f, 0.22f, -0.28f);
                p.setLegs(-0.92f, 0f, 0.42f, 0f, 0f, -0.05f);
            }
            case "irish_jig" -> {
                p.offsetY = 0.14f * Math.abs(s2);
                p.setArms(0.10f, 0f, 0.08f, 0.10f, 0f, -0.08f); // Stiff straight Irish dance arms!
                p.setLegs(-0.95f * Math.max(0f, s2) + 0.45f * Math.max(0f, -s2), 0.25f * s, 0.15f,
                          -0.95f * Math.max(0f, -s2) + 0.45f * Math.max(0f, s2), -0.25f * s, -0.15f);
            }
            case "disco_point" -> {
                float dir = s >= 0 ? 1f : -1f;
                p.offsetY = 0.08f * absS;
                p.bodyRoll = -0.14f * s;
                p.setHead(-0.18f * Math.max(0f, s), -0.22f * s, 0.12f * s);
                // Right arm sweeping dramatically from high-right corner to low-left hip!
                p.setArms(lerp(-0.45f, -2.65f, 0.5f + 0.5f * s), -0.45f * (1f - s), 0.55f * (0.5f + 0.5f * s),
                          -0.45f, 0.35f, -0.52f);
                p.setLegs(-0.22f * dir * absS, 0f, 0.24f, 0.22f * dir * absS, 0f, -0.24f);
            }
            case "headbang" -> {
                p.offsetY = -0.06f * absS;
                p.bodyPitch = -0.22f * (0.5f + 0.5f * s);
                p.setHead(0.75f * s, 0f, 0.12f * c);
                p.setArms(-1.75f + 0.45f * s, 0f, 0.42f, -1.75f + 0.45f * s, 0f, -0.42f);
                p.setLegs(-0.18f, 0f, 0.26f, -0.18f, 0f, -0.26f);
            }

            // ================= 7. SOCIAL & REACTIONS (10) =================
            case "wave" -> {
                p.setHead(-0.08f, 0.12f * s, -0.14f);
                p.setArms(-2.75f, 0f, 0.42f + 0.38f * s2, 0.08f, 0f, -0.12f);
            }
            case "salute" -> {
                float hold = smooth(Math.min(1f, (float) Math.sin(u * PI) * 2.2f));
                p.setHead(-0.05f * hold, 0f, 0f);
                p.setArms(-2.15f * hold, -0.55f * hold, 0.48f * hold, 0.08f * hold, 0f, -0.08f);
            }
            case "clap" -> {
                float hit = 0.5f + 0.5f * s2;
                p.setHead(0.08f * hit, 0f, 0f);
                p.setArms(-1.25f, -0.68f * hit - 0.12f, 0.32f * (1f - hit),
                          -1.25f, 0.68f * hit + 0.12f, -0.32f * (1f - hit));
            }
            case "slow_clap" -> {
                float hit = smooth(Math.max(0f, s));
                p.setHead(0.10f, 0.16f, 0.14f);
                p.setArms(-1.18f, -0.72f * hit - 0.06f, 0.42f * (1f - hit),
                          -1.18f, 0.72f * hit + 0.06f, -0.42f * (1f - hit));
            }
            case "facepalm" -> {
                float hold = smooth(Math.min(1f, (float) Math.sin(u * PI) * 2.0f));
                p.setHead(0.28f * hold, 0.22f * s * hold, 0.08f * hold);
                p.setArms(-2.25f * hold, -0.58f * hold, 0.18f * hold, 0.10f, 0f, -0.12f);
            }
            case "laugh" -> {
                float shake = (float) Math.sin(w * 3f);
                p.offsetY = -0.12f + 0.05f * Math.abs(shake);
                p.bodyPitch = -0.34f + 0.10f * shake;
                p.setHead(-0.22f + 0.20f * shake, 0.15f * s, 0.10f * c);
                p.setArms(-0.95f + 0.35f * shake, -0.45f, 0.25f, -0.95f - 0.35f * shake, 0.45f, -0.25f);
                p.setLegs(-0.25f, 0f, 0.18f, -0.25f, 0f, -0.18f);
            }
            case "shrug" -> {
                float hold = smooth(Math.min(1f, (float) Math.sin(u * PI) * 1.9f));
                p.setHead(0.08f * hold, 0.12f * hold, 0.28f * hold);
                p.setArms(-0.88f * hold, 0.32f * hold, 0.78f * hold, -0.88f * hold, -0.32f * hold, -0.78f * hold);
            }
            case "victory_fist" -> {
                float jump = (float) Math.sin(u * PI);
                p.offsetY = 0.42f * jump;
                p.setHead(-0.22f * jump, 0f, 0f);
                p.setArms(-2.75f * jump - 0.35f, 0f, 0.42f * jump, -2.75f * jump - 0.35f, 0f, -0.42f * jump);
                p.setLegs(-0.45f * jump, 0f, 0.20f * jump, 0.35f * jump, 0f, -0.20f * jump);
            }
            case "drop_mic" -> {
                if (u < 0.45f) {
                    float k = smooth(u / 0.45f);
                    p.setArms(-1.45f * k, -0.15f * k, 0.45f * k, 0.10f, 0f, -0.14f);
                    p.setHead(-0.08f * k, 0.18f * k, 0.10f * k);
                } else {
                    float k = smooth((u - 0.45f) / 0.55f);
                    p.bodyPitch = 0.16f * k;
                    p.setHead(-0.14f * k, 0.22f, 0.12f);
                    p.setArms(-1.45f + 0.25f * k, 0.25f * k, 0.65f, 0.15f, 0f, -0.22f);
                }
            }
            case "crown_flex" -> {
                if (u < 0.45f) {
                    float k = smooth(u / 0.45f);
                    p.setHead(-0.15f * k, 0.18f * k, 0f);
                    p.setArms(-2.65f * k, -0.35f * k, 0.35f * k, -0.55f * k, 0.35f * k, -0.55f * k);
                } else {
                    float k = smooth(Math.min(1f, (u - 0.45f) / 0.20f));
                    p.offsetY = 0.05f * (float) Math.sin((u - 0.45f) * 18f);
                    p.setArms(-1.55f * k, -0.55f * k, 1.25f * k, -1.55f * k, 0.55f * k, -1.25f * k);
                    p.setLegs(-0.15f, 0f, 0.22f, -0.15f, 0f, -0.22f);
                }
            }

            // ================= 8. CHILL, SCI-FI & FUNNY (8) =================
            case "levitate" -> {
                p.offsetY = 0.48f + 0.12f * s;
                p.bodyYaw = 0.12f * c;
                p.setHead(0.14f + 0.06f * s, 0f, 0f);
                // Serene floating lotus meditation pose!
                p.setArms(-0.78f, -0.42f, 0.52f, -0.78f, 0.42f, -0.52f);
                p.setLegs(-1.32f, -0.55f, 0.42f, -1.32f, 0.55f, -0.42f);
            }
            case "ascend" -> {
                p.offsetY = 0.68f + 0.16f * s;
                p.bodyPitch = 0.24f + 0.06f * c;
                p.setHead(-0.48f, 0f, 0f);
                p.setArms(-0.65f, 0f, 1.32f + 0.12f * s, -0.65f, 0f, -1.32f - 0.12f * s);
                p.setLegs(0.18f, 0f, 0.12f, 0.28f, 0f, -0.12f);
            }
            case "zero_g_tumble" -> {
                p.offsetY = 0.62f + 0.18f * s;
                p.pivotY = 0.92f;
                p.bodyPitch = u * TAU;
                p.bodyYaw = 0.65f * s;
                p.bodyRoll = 0.45f * c;
                p.setArms(-1.35f + 0.35f * s, 0f, 0.75f, -1.05f - 0.35f * c, 0f, -0.75f);
                p.setLegs(-0.45f + 0.25f * c, 0f, 0.18f, -0.25f - 0.25f * s, 0f, -0.18f);
            }
            case "tpose_glide" -> {
                p.offsetY = 0.14f + 0.06f * s;
                p.setHead(0f, 0f, 0f);
                p.setArms(0f, 0f, HALF_PI, 0f, 0f, -HALF_PI);
                p.setLegs(0f, 0f, 0.02f, 0f, 0f, -0.02f);
            }
            case "sit" -> {
                p.offsetY = -0.54f;
                p.setHead(0.06f * s, 0.14f * c, 0f);
                p.setArms(-0.45f, 0f, 0.18f, -0.45f, 0f, -0.18f);
                p.setLegs(-1.42f + 0.15f * s, 0f, 0.12f, -1.42f - 0.15f * s, 0f, -0.12f);
            }
            case "sleep" -> {
                p.offsetY = -0.74f;
                p.pivotY = 0.85f;
                p.bodyPitch = 1.54f; // Lying flat on back!
                p.setHead(0.08f, 0.18f, 0.15f);
                p.setArms(-0.35f + 0.05f * s, -0.22f, 0.25f, -0.35f + 0.05f * s, 0.22f, -0.25f);
                p.setLegs(0.04f, 0f, 0.10f, 0.04f, 0f, -0.10f);
            }
            case "zombie_walk" -> {
                p.bodyRoll = 0.14f * s;
                p.setHead(0.22f, 0.18f * c, 0.24f * s);
                p.setArms(-1.55f + 0.12f * s, 0f, 0.10f, -1.55f - 0.12f * s, 0f, -0.10f);
                p.setLegs(-0.62f * s, 0f, 0.10f, 0.62f * s, 0f, -0.10f);
                p.keepWalkingLegs = true;
            }
            case "chicken_dance" -> {
                p.offsetY = -0.08f + 0.10f * Math.abs(s2);
                p.bodyYaw = 0.25f * s;
                p.setHead(0.28f * s2, 0.15f * s, 0f);
                // Flapping bent wings!
                p.setArms(-0.65f, -0.35f, 0.65f + 0.65f * absS, -0.65f, 0.35f, -0.65f - 0.65f * absS);
                p.setLegs(-0.42f * Math.max(0f, s2), 0f, 0.26f, -0.42f * Math.max(0f, -s2), 0f, -0.26f);
            }
            default -> {
                p.offsetY = 0.10f * absS;
                p.setArms(-1.45f, 0f, 0.55f + 0.35f * s, -1.45f, 0f, -0.55f - 0.35f * s);
            }
        }

        if (p.blend < 0.999f) p.scaleAll(p.blend);
        return p;
    }

    /** Expressive 3-stage acrobatic flip choreography: Crouch -> Soaring Tucked Rotation -> Heroic Landing. */
    private static void animateFlip(EmotePose p, float u, float pitchTurns, float yawTurns, float rollTurns,
                                    float peakHeight, boolean backArch) {
        if (u < 0.18f) {
            // Stage 1: Explosive crouch preparation
            float k = smooth(u / 0.18f);
            p.offsetY = -0.24f * k;
            p.bodyPitch = (backArch ? -0.22f : 0.22f) * k;
            p.setArms(backArch ? 0.95f * k : -1.15f * k, 0f, 0.22f * k,
                      backArch ? 0.95f * k : -1.15f * k, 0f, -0.22f * k);
            p.setLegs(-0.62f * k, 0f, 0.12f, -0.62f * k, 0f, -0.12f);
        } else if (u < 0.82f) {
            // Stage 2: High aerial arc + crisp 360°/720° tucked rotation!
            float k = (u - 0.18f) / 0.64f;
            float arc = (float) Math.sin(k * PI);
            float rot = smooth(k);
            float tuck = (float) Math.sin(k * PI);
            p.offsetY = peakHeight * arc;
            p.pivotY = 0.92f;
            p.bodyPitch = pitchTurns * TAU * rot;
            p.bodyYaw = yawTurns * TAU * rot;
            p.bodyRoll = rollTurns * TAU * rot;
            p.setHead(backArch ? -0.45f * tuck : 0.55f * tuck, 0f, 0f);
            p.setArms(-2.35f * tuck - 0.45f * (1f - tuck), -0.35f * tuck, 0.38f,
                      -2.35f * tuck - 0.45f * (1f - tuck), 0.35f * tuck, -0.38f);
            p.setLegs(-1.45f * tuck, 0f, 0.16f, -1.45f * tuck, 0f, -0.16f);
        } else {
            // Stage 3: Superhero knee-bend landing absorb & arm flair!
            float k = 1f - smooth((u - 0.82f) / 0.18f);
            p.offsetY = -0.20f * k;
            p.bodyPitch = (backArch ? -0.14f : 0.14f) * k;
            p.setArms(-0.75f * k, 0f, 0.72f * k, -0.75f * k, 0f, -0.72f * k);
            p.setLegs(-0.48f * k, 0f, 0.22f * k, -0.48f * k, 0f, -0.22f * k);
        }
    }

    private static float smooth(float t) {
        float x = Math.clamp(t, 0f, 1f);
        return x * x * (3f - 2f * x);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * Math.clamp(t, 0f, 1f);
    }
}
