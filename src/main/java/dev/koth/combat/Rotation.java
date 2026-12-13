package dev.koth.combat;

/** A yaw/pitch pair (Pvp RenderBatch). */
public final class Rotation {
    public float yaw, pitch;
    public boolean flag;

    public Rotation(float yaw, float pitch) { this.yaw = yaw; this.pitch = pitch; }

    /** A module that wants to steer the server-side rotation (Pvp RenderContract3). */
    public interface Source {
        /** The rotation wanted this tick, or null. */
        Rotation rotation();
        default int priority() { return 0; }
    }
}
