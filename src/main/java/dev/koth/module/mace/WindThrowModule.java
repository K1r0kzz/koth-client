package dev.koth.module.mace;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.TeleportConfirmC2SPacket;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Base of the wind charge throwing modules. Every throw happens at the start of a client tick (before the player moves),
 * so the server spawns the projectile from the position it already knows, and it is a plain vanilla right click
 * (MinecraftClient.doItemUse: main hand first, then offhand, exactly the packets the game sends).
 *
 * Silent Aim is the combat engine's own (the one its Pearl Catch uses): the engine sends a mouse-quantized rotation with
 * the item use and the movement packet of the same tick, then hands the rotation back to your camera.
 */
abstract class WindThrowModule extends PortModule {
    private Vec3d sentPosition, previousSent;
    private boolean sentOnGround = true;

    protected WindThrowModule(String name) {
        super(name);
        if (name.equals("Wind No Fall")) EngineRotations.check();
    }

    @Override public void onJoin() { sentPosition = previousSent = null; sentOnGround = true; }

    // ---- what the server knows about you -----------------------------------------------------------
    /** Your position as the server last received it (where it spawns your projectiles). */
    protected Vec3d serverPosition() { return sentPosition != null ? sentPosition : mc.player.getEntityPos(); }
    /** The movement the server adds to your projectiles (your last movement packet's delta, no y on the ground). */
    protected Vec3d knownMovement() {
        if (sentPosition == null || previousSent == null) return Vec3d.ZERO;
        Vec3d delta = sentPosition.subtract(previousSent);
        return sentOnGround ? new Vec3d(delta.x, 0.0, delta.z) : delta;
    }

    @Override public boolean onPacketOut(Packet<?> packet) {
        if (packet instanceof PlayerMoveC2SPacket move) {
            if (move.changesPosition()) {
                Vec3d position = new Vec3d(move.getX(0.0), move.getY(0.0), move.getZ(0.0));
                previousSent = sentPosition != null ? sentPosition : position;
                sentPosition = position;
            } else previousSent = sentPosition;
            sentOnGround = move.isOnGround();
        } else if (packet instanceof TeleportConfirmC2SPacket) {
            sentPosition = previousSent = null;
        }
        return false;
    }

    // ---- throwing ----------------------------------------------------------------------------------
    protected boolean coolingDown(Item item) { return mc.player.getItemCooldownManager().isCoolingDown(new ItemStack(item)); }

    /** Main-hand items whose right click does nothing, so a vanilla right click reaches the offhand. */
    private static boolean passiveMainHand() {
        var stack = mc.player.getMainHandStack();
        return stack.isEmpty() || Inv.sword(stack) || Inv.axe(stack) || Inv.pickaxe(stack) || Inv.mace(stack)
            || stack.getItem() == Items.STICK;
    }

    /** Whether a right click can throw the item now: in the main hand, in the hotbar, or in the offhand behind a passive main hand. */
    protected boolean canThrow(Item item) {
        if (mc.player.getMainHandStack().getItem() == item || Inv.find(item) != null) return true;
        return mc.player.getOffHandStack().getItem() == item && passiveMainHand();
    }

    /** Turns server-side only (engine Silent Aim) for this tick, without throwing. False if the engine is busy. */
    protected boolean preRotate(Rotation rotation) { return EngineRotations.aim(rotation.yaw, rotation.pitch); }

    /**
     * Throws the item with the rotation through a vanilla right click. Silent keeps your camera where it is (engine
     * Silent Aim); otherwise your camera turns to the rotation first.
     */
    protected boolean throwItem(Item item, Rotation rotation, boolean silent, boolean switchBack) {
        if (mc.player == null || mc.interactionManager == null || coolingDown(item) || mc.player.isUsingItem()) return false;
        int previous = Inv.selected(), slot = previous;
        if (mc.player.getMainHandStack().getItem() != item) {
            Integer found = Inv.find(item);
            if (found != null) slot = found;
            else if (!(mc.player.getOffHandStack().getItem() == item && passiveMainHand())) return false;
        }
        if (silent) {
            if (!EngineRotations.aim(rotation.yaw, rotation.pitch)) return false;
        } else {
            mc.player.setYaw(rotation.yaw);
            mc.player.setPitch(rotation.pitch);
        }
        if (slot != previous) Inv.select(slot);
        EngineRotations.useItem();
        Rotations.acted();
        boolean thrown = coolingDown(item);
        if (switchBack && slot != previous) Inv.select(previous);
        return thrown;
    }

    // ---- math --------------------------------------------------------------------------------------
    protected static Vec3d direction(float yaw, float pitch) {
        float f = MathHelper.cos(-yaw * 0.017453292F - (float)Math.PI);
        float g = MathHelper.sin(-yaw * 0.017453292F - (float)Math.PI);
        float h = -MathHelper.cos(-pitch * 0.017453292F);
        float i = MathHelper.sin(-pitch * 0.017453292F);
        return new Vec3d(g * h, i, f * h);
    }
    protected static Rotation rotationOf(Vec3d direction) {
        Vec3d normal = direction.normalize();
        float yaw = (float)Math.toDegrees(Math.atan2(-normal.x, normal.z));
        float pitch = (float)Math.toDegrees(-Math.asin(MathHelper.clamp(normal.y, -1.0, 1.0)));
        return new Rotation(yaw, MathHelper.clamp(pitch, -90.0F, 90.0F));
    }
    /** Keeps the yaw close to the player's own so the packet doesn't show a full spin. */
    protected static Rotation nearPlayer(Rotation rotation) {
        float base = mc.player.getYaw();
        return new Rotation(base + MathHelper.wrapDegrees(rotation.yaw - base), rotation.pitch);
    }
}
