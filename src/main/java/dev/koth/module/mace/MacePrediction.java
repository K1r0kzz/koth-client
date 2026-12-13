package dev.koth.module.mace;

import dev.koth.combat.PortModule;
import dev.koth.combat.Render3D;
import dev.koth.combat.Targets;
import dev.koth.combat.World;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp MacePrediction: while the target is airborne it draws the target's predicted air path and landing spot; on the
 * ground it draws their predicted ground path, plus range circles around the landing point.
 */
public final class MacePrediction extends PortModule {
    public MacePrediction() { super("Mace Prediction"); }

    @Override public void onRenderWorld(float tickDelta) {
        PlayerEntity target = Targets.closestPlayer();
        if (target == null) return;
        if (World.heightAboveGround(target) < 0.3F) {
            if (!bool("Predict Ground Path")) return;
            if (bool("Range Circles")) circles(target.getEntityPos());
            groundPath(target);
            return;
        }
        if (!bool("Predict Air Path")) return;
        Vec3d landing = airPath(target);
        if (landing != null && bool("Range Circles")) circles(landing);
    }

    private void circles(Vec3d at) {
        float alpha = num("Circle Alpha") / 255.0F;
        Render3D.ring(at, 3.0F, Render3D.alpha(color("Circle Inner"), 0.8F), Render3D.alpha(color("Circle Outer"), 0.2F * alpha * 5.0F));
    }

    private Vec3d airPath(Entity target) {
        Vec3d pos = target.getEntityPos(), velocity = target.getVelocity(), previous = pos, drawn = null;
        int ticks = integer("Max Air Pred. Ticks");
        for (int i = 0; i < ticks; i++) {
            previous = pos;
            pos = pos.add(velocity);
            BlockPos below = new BlockPos((int)Math.floor(pos.x), (int)Math.floor(pos.y - 0.1), (int)Math.floor(pos.z));
            if (!target.getEntityWorld().getBlockState(below).isAir() || pos.y <= target.getEntityWorld().getBottomY()) {
                marker(previous, color("Air Landing Color"));
                return new Vec3d(previous.x, below.getY() + 1, previous.z);
            }
            if (drawn == null || drawn.squaredDistanceTo(pos) >= 0.1) { marker(pos, color("Air Path Color")); drawn = pos; }
            velocity = velocity.subtract(0.0, 0.08, 0.0).multiply(0.98, 0.98, 0.98);
        }
        return previous;
    }

    private void groundPath(PlayerEntity target) {
        Vec3d pos = target.getEntityPos(), last = World.lastPos(target);
        Vec3d velocity = new Vec3d(pos.x - last.x, pos.y, pos.z - last.z), drawn = null;
        int ticks = integer("Ground Pred. Ticks");
        for (int i = 0; i < ticks; i++) {
            pos = pos.add(velocity.x, 0.0, velocity.z);
            BlockPos below = new BlockPos((int)Math.floor(pos.x), (int)Math.floor(pos.y - 0.1), (int)Math.floor(pos.z));
            if (target.getEntityWorld() != null && target.getEntityWorld().getBlockState(below).isAir()) break;
            velocity = velocity.multiply(0.999, 1.0, 0.999);
            if (Math.abs(velocity.x) < 0.005 && Math.abs(velocity.z) < 0.005) break;
            if (drawn == null || drawn.squaredDistanceTo(pos) >= 0.1) { marker(pos, color("Ground Path Color")); drawn = pos; }
        }
    }

    private void marker(Vec3d at, int color) {
        Box box = new Box(at.x - 0.25, at.y, at.z - 0.25, at.x + 0.25, at.y + 2.0, at.z + 0.25);
        switch (mode("Mode")) {
            case "Box" -> Render3D.box(box, color, 0);
            case "Outline" -> Render3D.box(box, 0, color);
            default -> Render3D.box(box, Render3D.alpha(color, 0.5F), color);
        }
    }
}
