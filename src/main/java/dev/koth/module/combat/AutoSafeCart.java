package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Damage;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import dev.koth.combat.World;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Pvp AutoSafeCart: when a TNT minecart near you would hurt you enough, places a block (logs, planks, cobble or
 * obsidian) between you and the cart that cuts the explosion damage.
 */
public final class AutoSafeCart extends PortModule implements Rotation.Source {
    private record Threat(TntMinecartEntity cart, Vec3d pos, double power, double damage) {}
    private record Cover(BlockPos pos, BlockHitResult hit, double damage) {}
    private record Placed(BlockPos pos, long time) {}
    private static final String[] KINDS = {"Logs", "Planks", "Cobblestone", "Obsidian"};
    private final Range delay = range("Delay");
    private final Timer timer = new Timer();
    private final Map<UUID, Integer> covered = new HashMap<>();
    private final List<Placed> own = new ArrayList<>();
    private BlockPos last;
    private long lastTime;
    private boolean threatened;

    public AutoSafeCart() { super("Auto Safe Cart"); }

    @Override public void onEnable() { Rotations.add(this); }
    @Override public void onDisable() { Rotations.remove(this); covered.clear(); own.clear(); last = null; threatened = false; }
    @Override public void onJoin() { covered.clear(); own.clear(); last = null; threatened = false; }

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

    @Override public void onTick() {
        prune();
        if (!is("Mode", "Legit") || mc.player.isUsingItem() || Rotations.actedThisTick()) return;
        Block block = coverBlock();
        if (block == null) return;
        List<Threat> threats = threats();
        noteThreat(threats);
        if (threats.isEmpty() || !timer.passed(delay) || !(mc.crosshairTarget instanceof BlockHitResult hit)) return;
        BlockPos at = !World.is(hit.getBlockPos(), Blocks.FIRE) && !World.is(hit.getBlockPos(), Blocks.SHORT_GRASS) ? World.offset(hit) : hit.getBlockPos();
        if (!mc.world.getBlockState(at).isReplaceable() || World.occupied(at) || at.equals(last)) return;
        for (Threat threat : threats) {
            double damage = Damage.explosion(mc.player, threat.pos(), threat.power(), null, at, block.getDefaultState(), false);
            if (!(damage >= threat.damage() - 0.5) && place(block, new Cover(at, hit, damage), threat)) return;
        }
    }

    @Override public Rotation rotation() {
        if (!is("Mode", "Silent") || mc.player.isUsingItem() || Rotations.actedThisTick()) return null;
        Block block = coverBlock();
        if (block == null) return null;
        List<Threat> threats = threats();
        noteThreat(threats);
        if (threats.isEmpty() || !timer.passed(delay)) return null;
        for (Threat threat : threats) {
            Cover cover = bestCover(threat, block);
            if (cover == null) continue;
            Rotation rotation = Rotations.limitedTowards(cover.hit().getPos());
            float yaw = MathHelper.wrapDegrees(rotation.yaw - mc.player.getYaw());
            if (yaw > num("FOV") || yaw < -num("FOV")) continue;
            if (rotation.flag) return rotation;
            HitResult look = Aim.raycast(rotation);
            if (!(look.getPos().distanceTo(cover.hit().getPos()) > 0.5) && place(block, cover, threat)) return rotation;
        }
        return null;
    }

    private List<Threat> threats() {
        List<Threat> list = new ArrayList<>();
        Vec3d me = mc.player.getEntityPos();
        BlockPos recent = recent();
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof TntMinecartEntity cart)) continue;
            Vec3d pos = cart.getEntityPos();
            if (me.distanceTo(pos) > num("Range") || !protect(cart) || covered.getOrDefault(cart.getUuid(), 0) >= integer("Max Blocks")) continue;
            double power = Math.hypot(cart.getVelocity().x, cart.getVelocity().z);
            double damage = Damage.explosion(mc.player, pos, power, recent, null, null, false);
            if (!(damage < num("Min Damage")) && !(damage <= num("Max Damage"))) list.add(new Threat(cart, pos, power, damage));
        }
        list.sort((a, b) -> Double.compare(b.damage(), a.damage()));
        return list;
    }
    private Cover bestCover(Threat threat, Block block) {
        Cover best = null;
        for (BlockPos pos : candidates(threat.cart())) {
            BlockHitResult hit = placeHit(pos);
            if (hit == null) continue;
            double damage = Damage.explosion(mc.player, threat.pos(), threat.power(), null, pos, block.getDefaultState(), false);
            if (!(damage >= threat.damage() - 0.5) && (best == null || damage < best.damage())) best = new Cover(pos, hit, damage);
        }
        return best;
    }
    private List<BlockPos> candidates(TntMinecartEntity cart) {
        Set<BlockPos> set = new LinkedHashSet<>();
        BlockPos me = mc.player.getBlockPos(), them = cart.getBlockPos();
        for (BlockPos base : new BlockPos[]{me, me.up(), them, them.up()})
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) set.add(base.add(x, 0, z));
        return new ArrayList<>(set);
    }
    private BlockHitResult placeHit(BlockPos pos) {
        if (!mc.world.getBlockState(pos).isReplaceable() || World.occupied(pos) || pos.equals(last)) return null;
        Vec3d eyes = mc.player.getEyePos();
        float reach = Inv.reach();
        for (Direction direction : new Direction[]{Direction.DOWN, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP}) {
            BlockPos against = pos.offset(direction);
            if (mc.world.getBlockState(against).isReplaceable()) continue;
            Direction face = direction.getOpposite();
            Vec3d point = against.toCenterPos().add(face.getOffsetX() * 0.5, face.getOffsetY() * 0.5, face.getOffsetZ() * 0.5);
            if (eyes.distanceTo(point) > reach) continue;
            BlockHitResult ray = mc.world.raycast(new RaycastContext(eyes, point, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
            if (ray != null && !(ray.getPos().distanceTo(point) > 0.1F)) return new BlockHitResult(point, face, against, false);
        }
        return null;
    }
    private boolean place(Block block, Cover cover, Threat threat) {
        boolean placed;
        if (is("Swap", "None")) {
            if (!Inv.holding(block.asItem())) return false;
            placed = Inv.interactBlock(cover.hit());
        } else {
            boolean[] done = {false};
            placed = Inv.withItem(block, () -> done[0] = Inv.interactBlock(cover.hit()), is("Swap", "Silent")) && done[0];
        }
        if (placed) {
            covered.merge(threat.cart().getUuid(), 1, Integer::sum);
            last = cover.pos();
            lastTime = System.currentTimeMillis();
            timer.reset();
            delay.reroll();
        }
        return placed;
    }

    private Block coverBlock() {
        boolean heldOnly = is("Swap", "None");
        for (String kind : KINDS) {
            if (!multi("Blocks", kind)) continue;
            Block block = switch (kind) {
                case "Logs" -> tagged(ItemTags.LOGS, heldOnly);
                case "Planks" -> tagged(ItemTags.PLANKS, heldOnly);
                case "Cobblestone" -> plain(Blocks.COBBLESTONE, heldOnly);
                case "Obsidian" -> plain(Blocks.OBSIDIAN, heldOnly);
                default -> null;
            };
            if (block != null) return block;
        }
        return null;
    }
    private Block plain(Block block, boolean heldOnly) {
        return heldOnly ? (Inv.holding(block.asItem()) ? block : null) : (Inv.find(block.asItem()) != null ? block : null);
    }
    private Block tagged(TagKey<net.minecraft.item.Item> tag, boolean heldOnly) {
        if (heldOnly) return blockOf(mc.player.getMainHandStack(), tag);
        for (int slot = 0; slot <= 8; slot++) { Block block = blockOf(mc.player.getInventory().getStack(slot), tag); if (block != null) return block; }
        return null;
    }
    private static Block blockOf(ItemStack stack, TagKey<net.minecraft.item.Item> tag) {
        return !stack.isEmpty() && stack.isIn(tag) && stack.getItem() instanceof BlockItem item ? item.getBlock() : null;
    }
    private boolean protect(TntMinecartEntity cart) {
        if (is("Protect", "Both")) return true;
        boolean mine = mine(cart);
        return is("Protect", "Only Self") ? mine : !mine;
    }
    private boolean mine(TntMinecartEntity cart) {
        Vec3d pos = cart.getEntityPos();
        long now = System.currentTimeMillis();
        for (Placed placed : own) if (now - placed.time() <= 5000L && pos.isInRange(placed.pos().toCenterPos(), 1.5)) return true;
        return false;
    }
    private void noteThreat(List<Threat> threats) {
        boolean any = !threats.isEmpty();
        if (any && !threatened) { timer.reset(); delay.reroll(); }
        threatened = any;
    }
    private BlockPos recent() {
        if (last == null) return null;
        if (System.currentTimeMillis() - lastTime <= 1000L && mc.world.getBlockState(last).isReplaceable()) return last;
        last = null;
        return null;
    }
    private void prune() {
        if (!covered.isEmpty()) {
            Set<UUID> alive = new HashSet<>();
            for (Entity entity : mc.world.getEntities()) if (entity instanceof TntMinecartEntity) alive.add(entity.getUuid());
            covered.keySet().removeIf(id -> !alive.contains(id));
        }
        long now = System.currentTimeMillis();
        own.removeIf(placed -> now - placed.time() > 5000L);
    }
}
