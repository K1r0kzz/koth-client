package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Flags;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import dev.koth.combat.World;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Pvp CartAura: breaks enemy TNT minecarts near you with your sword before they explode (never your own carts). */
public final class CartAura extends PortModule implements Rotation.Source {
    private record Placed(BlockPos pos, long time) {}
    private final Range reaction = range("Reaction Delay"), attackDelay = range("Attack Delay");
    private final Timer seen = new Timer(), swapped = new Timer(), swapBack = new Timer(), attacked = new Timer();
    private final List<Placed> own = new ArrayList<>();
    private TntMinecartEntity cart;
    private int previousSlot = -1, stage;

    public CartAura() { super("Cart Aura"); }

    @Override public void onEnable() { reset(); Rotations.add(this); }
    @Override public void onDisable() { Rotations.remove(this); restore(); cart = null; own.clear(); }
    @Override public void onJoin() { own.clear(); }

    @Override public boolean onPacketOut(Packet<?> packet) {
        if (packet instanceof PlayerInteractBlockC2SPacket place) {
            var stack = place.getHand().equals(Hand.MAIN_HAND) ? mc.player.getMainHandStack() : mc.player.getOffHandStack();
            if (stack.getItem() == Items.TNT_MINECART) {
                long now = System.currentTimeMillis();
                own.add(new Placed(place.getBlockHitResult().getBlockPos(), now));
                own.add(new Placed(World.offset(place.getBlockHitResult()), now));
            }
        }
        return false;
    }

    @Override public Rotation rotation() {
        if (mc.player == null || mc.world == null) { reset(); return null; }
        if (stage == 2) { if (swapBack.passed(num("Swap Back Delay"))) restore(); return null; }
        if (mc.player.isUsingItem() || Flags.obbyCrystalBusy || Rotations.actedThisTick()) return null;
        if (cart != null) {
            Vec3d center = cart.getBoundingBox().getCenter();
            if (!cart.isAlive() || mine(cart) || Math.sqrt(mc.player.squaredDistanceTo(center.x, center.y, center.z)) > 5.0) cart = null;
        }
        if (cart == null) {
            cart = find(num("Target FOV"));
            if (cart != null) { reaction.reroll(); seen.reset(); }
        }
        if (cart == null) { if (stage == 1) restore(); return null; }
        Vec3d center = cart.getBoundingBox().getCenter();
        Rotation rotation = Rotations.limitedTowards(center);
        if (bool("Humanized Aim") && !rotation.flag) rotation = Aim.jitter(rotation, center);
        if (!mc.player.canSee(cart) || reach(cart) > 3.0) return null;
        if (!seen.passed(reaction)) return rotation;
        if (stage == 1) {
            if (!swapped.passed(num("Swap Delay"))) return rotation;
            if (!Inv.sword(mc.player.getMainHandStack())) { restore(); return rotation; }
        } else if (!Inv.sword(mc.player.getMainHandStack())) {
            int sword = swordSlot();
            if (sword == -1) return null;
            previousSlot = Inv.selected();
            Inv.select(sword);
            stage = 1;
            swapped.reset();
            return rotation;
        }
        if (!attacked.passed(attackDelay) || rotation.flag) return rotation;
        Inv.attack(cart);
        attacked.reset();
        attackDelay.reroll();
        if (stage == 1) {
            if (bool("Swap Back")) { stage = 2; swapBack.reset(); }
            else { previousSlot = -1; stage = 0; }
        }
        return rotation;
    }

    private TntMinecartEntity find(float fov) {
        long now = System.currentTimeMillis();
        own.removeIf(placed -> now - placed.time() > 5000L);
        TntMinecartEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        Rotation look = Aim.current();
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof TntMinecartEntity tnt) || !tnt.isAlive() || mine(tnt)) continue;
            Vec3d center = tnt.getBoundingBox().getCenter();
            double distance = mc.player.squaredDistanceTo(center.x, center.y, center.z);
            if (Math.sqrt(distance) > 5.0) continue;
            if (fov < 360.0F && !Aim.within(look, Aim.to(center), fov)) continue;
            if (distance < bestDistance) { best = tnt; bestDistance = distance; }
        }
        return best;
    }
    private boolean mine(TntMinecartEntity tnt) {
        Vec3d pos = tnt.getEntityPos();
        long now = System.currentTimeMillis();
        for (Placed placed : own) if (now - placed.time() <= 5000L && pos.isInRange(placed.pos().toCenterPos(), 1.5)) return true;
        return false;
    }
    private int swordSlot() {
        for (int slot = 0; slot <= 8; slot++) if (Inv.sword(mc.player.getInventory().getStack(slot))) return slot;
        return -1;
    }
    private double reach(Entity entity) {
        Vec3d eyes = mc.player.getEyePos();
        Box box = entity.getBoundingBox();
        double x = eyes.x - MathHelper.clamp(eyes.x, box.minX, box.maxX);
        double y = eyes.y - MathHelper.clamp(eyes.y, box.minY, box.maxY);
        double z = eyes.z - MathHelper.clamp(eyes.z, box.minZ, box.maxZ);
        return Math.sqrt(x * x + y * y + z * z);
    }
    private void restore() {
        if (previousSlot != -1) { int slot = previousSlot; Rotations.runNextTick(() -> Inv.select(slot)); previousSlot = -1; }
        stage = 0;
    }
    private void reset() { cart = null; own.clear(); previousSlot = -1; stage = 0; }
}
