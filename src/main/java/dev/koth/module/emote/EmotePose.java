package dev.koth.module.emote;

/**
 * Full 3D body & limb pose evaluated for a single frame of a KOTH emote.
 *
 * <p>Whole-body fields ({@code offset*}, {@code bodyPitch/Yaw/Roll}, {@code pivotY}) are applied in
 * {@code PlayerEntityRenderer.setupTransforms} (+Y up, -Z forward, +X pitch tilts backward for backflips).
 * Limb fields are applied in {@code PlayerEntityModel.setAngles} in radians.
 */
public final class EmotePose {
    public float blend = 1f;
    public float offsetX, offsetY, offsetZ;
    public float pivotY = 0.9f;
    public float bodyPitch, bodyYaw, bodyRoll;

    public float headPitch, headYaw, headRoll;
    public float torsoPitch, torsoYaw, torsoRoll;
    public float rightArmPitch, rightArmYaw, rightArmRoll;
    public float leftArmPitch, leftArmYaw, leftArmRoll;
    public float rightLegPitch, rightLegYaw, rightLegRoll;
    public float leftLegPitch, leftLegYaw, leftLegRoll;

    /** When true, blends natural walking legs when moving during traversal emotes. */
    public boolean keepWalkingLegs;

    public void setArms(float rp, float ry, float rr, float lp, float ly, float lr) {
        this.rightArmPitch = rp; this.rightArmYaw = ry; this.rightArmRoll = rr;
        this.leftArmPitch = lp; this.leftArmYaw = ly; this.leftArmRoll = lr;
    }

    public void setLegs(float rp, float ry, float rr, float lp, float ly, float lr) {
        this.rightLegPitch = rp; this.rightLegYaw = ry; this.rightLegRoll = rr;
        this.leftLegPitch = lp; this.leftLegYaw = ly; this.leftLegRoll = lr;
    }

    public void setHead(float p, float y, float r) {
        this.headPitch = p; this.headYaw = y; this.headRoll = r;
    }

    public void setTorso(float p, float y, float r) {
        this.torsoPitch = p; this.torsoYaw = y; this.torsoRoll = r;
    }

    public void scaleAll(float k) {
        offsetX *= k; offsetY *= k; offsetZ *= k;
        bodyPitch *= k; bodyYaw *= k; bodyRoll *= k;
        headPitch *= k; headYaw *= k; headRoll *= k;
        torsoPitch *= k; torsoYaw *= k; torsoRoll *= k;
        rightArmPitch *= k; rightArmYaw *= k; rightArmRoll *= k;
        leftArmPitch *= k; leftArmYaw *= k; leftArmRoll *= k;
        rightLegPitch *= k; rightLegYaw *= k; rightLegRoll *= k;
        leftLegPitch *= k; leftLegYaw *= k; leftLegRoll *= k;
    }
}
