package dev.koth.module.mace;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Targets;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;

/** Pvp ShieldDrain: spams hits on a shielding target during mace fights to drain the shield. */
public final class ShieldDrain extends PortModule {
    private static boolean draining;
    private int previousSlot = -1;

    public ShieldDrain() { super("Shield Drain"); }

    /** Whether Shield Drain is hitting this tick (read by other mace modules). */
    public static boolean draining() { return draining; }

    @Override public void onEnable() { previousSlot = -1; }
    @Override public void onDisable() { draining = false; restore(); }

    @Override public void onTick() {
        draining = false;
        if (mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem()) return;
        if (bool("Pause On Ground") && mc.player.isOnGround()) { restore(); return; }
        if (mc.player.fallDistance < num("Min Fall Distance")) { restore(); return; }
        PlayerEntity target = target();
        if (target == null || mc.player.distanceTo(target) > num("Max Range")) { restore(); return; }
        if (!Inv.mace(mc.player.getMainHandStack())) {
            if (bool("Require Mace") || !bool("Auto Swap")) return;
            Integer mace = Inv.findMace();
            if (mace == null) return;
            if (bool("Silent") && previousSlot == -1) previousSlot = Inv.selected();
            Inv.select(mace);
        }
        draining = true;
        int clicks = integer("Clicks Per Tick");
        for (int i = 0; i < clicks; i++) Inv.attack(target);
    }

    private PlayerEntity target() {
        if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof PlayerEntity player
            && Targets.shielding(player) && !Targets.friend(player)) return player;
        if (bool("Only On Crosshair")) return null;
        float range = num("Horizontal Target Dist");
        PlayerEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (!player.isAlive() || player.equals(mc.player) || Targets.friend(player) || !Targets.shielding(player)) continue;
            double distance = mc.player.squaredDistanceTo(new Vec3d(player.getX(), mc.player.getY(), player.getZ()));
            if (!(distance > range * range) && distance < bestDistance) { bestDistance = distance; best = player; }
        }
        return best;
    }

    private void restore() {
        if (previousSlot != -1) { Inv.select(previousSlot); previousSlot = -1; }
    }
}
