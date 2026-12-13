package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;

/**
 * Pvp HitFlick: when you hit someone it first flicks your server rotation sideways for one tick, then hits
 * on the next tick looking back at them (a knockback-direction trick).
 */
public final class HitFlick extends PortModule implements Rotation.Source {
    private enum State { IDLE, FLICK, ATTACK }
    private State state = State.IDLE;
    private Entity target;
    private float flickYaw;
    private boolean attacking;

    public HitFlick() { super("Hit Flick"); }

    @Override public void onEnable() { Rotations.add(this); state = State.IDLE; target = null; }
    @Override public void onDisable() { Rotations.remove(this); state = State.IDLE; target = null; }

    @Override public boolean onAttackEntity(Entity entity) {
        if (attacking || mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem() || state != State.IDLE) return false;
        if (bool("Require Sprint") && !mc.player.isSprinting()) return false;
        if (entity == null || entity == mc.player || bool("Players Only") && !(entity instanceof PlayerEntity)) return false;
        if (entity instanceof PlayerEntity player && Targets.friend(player)) return false;
        if (!Targets.valid(entity)) return false;
        String direction = mode("Direction");
        float side = direction.equals("Left") ? -1.0F : direction.equals("Right") ? 1.0F : Math.random() < 0.5 ? -1.0F : 1.0F;
        float low = Math.min(num("Min Angle"), num("Max Angle")), high = Math.max(num("Min Angle"), num("Max Angle"));
        flickYaw = mc.player.getYaw() + side * (low + (float)(Math.random() * (high - low)));
        target = entity;
        state = State.FLICK;
        return true;
    }

    @Override public Rotation rotation() {
        if (state == State.IDLE) return null;
        if (state == State.FLICK) {
            state = State.ATTACK;
            return new Rotation(flickYaw + (float)(Math.random() * 3.0 - 1.5),
                MathHelper.clamp(mc.player.getPitch() + (float)(Math.random() * 2.0 - 1.0), -89.9F, 89.9F));
        }
        state = State.IDLE;
        Entity entity = target;
        target = null;
        if (entity == null || !entity.isAlive()) return null;
        Rotation look = Aim.to(entity.getEyePos());
        attacking = true;
        Inv.attack(entity);
        attacking = false;
        return new Rotation(look.yaw + (float)(Math.random() * 3.0 - 1.5), MathHelper.clamp(look.pitch + (float)(Math.random() * 2.0 - 1.0), -89.9F, 89.9F));
    }
}
