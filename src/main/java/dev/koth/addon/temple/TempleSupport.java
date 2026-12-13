package dev.koth.addon.temple;

import dev.koth.BoolSetting;
import dev.koth.ColorSetting;
import dev.koth.EnumSetting;
import dev.koth.FloatSetting;
import dev.koth.IntSetting;
import dev.koth.Module;
import dev.koth.inventory.InventoryUtil;
import dev.koth.render.MinecraftAccess;
import dev.koth.render.Rotation;
import dev.koth.world.BlockUtil;
import dev.koth.world.RotationUtil;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;
import java.util.function.Predicate;

/**
 * Shared Yarn 1.21.11 utility helpers for ported Temple Client modules.
 */
final class TempleSupport implements MinecraftAccess {
    private TempleSupport() {}

    static BoolSetting bool(Module m, String name, boolean def) {
        BoolSetting s = new BoolSetting(name, def);
        m.settings.add(s);
        return s;
    }

    static FloatSetting flt(Module m, String name, float def, float min, float max) {
        FloatSetting s = new FloatSetting(name, def, min, max);
        m.settings.add(s);
        return s;
    }

    static IntSetting num(Module m, String name, int def, int min, int max) {
        IntSetting s = new IntSetting(name, def, min, max);
        m.settings.add(s);
        return s;
    }

    static EnumSetting mode(Module m, String name, String def, String... options) {
        EnumSetting s = new EnumSetting(name, def, options);
        m.settings.add(s);
        return s;
    }

    static ColorSetting col(Module m, String name, Color def) {
        ColorSetting s = new ColorSetting(name, def);
        m.settings.add(s);
        return s;
    }

    static boolean ready() {
        return mc.player != null && mc.world != null && mc.interactionManager != null;
    }

    static void actionBar(String msg) {
        if (mc.player != null) {
            mc.player.sendMessage(Text.literal(msg), true);
        }
    }

    static int findBlockSlot(Predicate<Block> match) {
        if (mc.player == null) return -1;
        for (int i = 0; i < 9; i++) {
            ItemStack st = mc.player.getInventory().getStack(i);
            if (!st.isEmpty() && st.getItem() instanceof BlockItem bi && match.test(bi.getBlock())) {
                return i;
            }
        }
        return -1;
    }

    static int findAnySolidBlockSlot() {
        return findBlockSlot(b -> b != Blocks.AIR && b != Blocks.TNT && b != Blocks.SAND && b != Blocks.GRAVEL
                && b != Blocks.COBWEB && b != Blocks.TORCH && b != Blocks.SOUL_TORCH);
    }

    static int findItemSlot(Predicate<Item> match) {
        if (mc.player == null) return -1;
        for (int i = 0; i < 9; i++) {
            ItemStack st = mc.player.getInventory().getStack(i);
            if (!st.isEmpty() && match.test(st.getItem())) return i;
        }
        return -1;
    }

    static int bestWeaponSlot(boolean preferAxe, boolean allowMace) {
        if (mc.player == null) return -1;
        int best = -1;
        float bestScore = 0f;
        for (int i = 0; i < 9; i++) {
            ItemStack st = mc.player.getInventory().getStack(i);
            if (st.isEmpty()) continue;
            float sc = weaponScore(st, preferAxe, allowMace);
            if (sc > bestScore) {
                bestScore = sc;
                best = i;
            }
        }
        return best;
    }

    static float weaponScore(ItemStack st, boolean preferAxe, boolean allowMace) {
        Item it = st.getItem();
        if (allowMace && it == Items.MACE) return 11.0f;
        if (it == Items.NETHERITE_SWORD) return preferAxe ? 8.2f : 9.6f;
        if (it == Items.DIAMOND_SWORD) return preferAxe ? 7.4f : 8.8f;
        if (it == Items.IRON_SWORD) return preferAxe ? 6.4f : 7.5f;
        if (it == Items.STONE_SWORD) return 5.5f;
        if (it == Items.GOLDEN_SWORD || it == Items.WOODEN_SWORD) return 4.5f;
        if (it == Items.NETHERITE_AXE) return preferAxe ? 10.2f : 8.0f;
        if (it == Items.DIAMOND_AXE) return preferAxe ? 9.4f : 7.2f;
        if (it == Items.IRON_AXE) return preferAxe ? 8.1f : 6.2f;
        if (it == Items.STONE_AXE) return preferAxe ? 6.8f : 5.0f;
        if (it == Items.TRIDENT) return 8.4f;
        return 0f;
    }

    static int bestToolSlot(BlockState state) {
        if (mc.player == null || state == null) return -1;
        int best = -1;
        float bestSpeed = 1.0f;
        for (int i = 0; i < 9; i++) {
            ItemStack st = mc.player.getInventory().getStack(i);
            if (st.isEmpty()) continue;
            float spd = st.getMiningSpeedMultiplier(state);
            if (spd > bestSpeed) {
                bestSpeed = spd;
                best = i;
            }
        }
        return best;
    }

    static boolean placeBlock(BlockPos pos, int slot, boolean rotate, boolean swing, boolean airPlace) {
        if (!ready() || pos == null || slot < 0 || slot > 8) return false;
        if (!mc.world.getBlockState(pos).isReplaceable()) return false;
        if (BlockUtil.hasEntityAt(pos)) return false;

        Direction hitSide = null;
        BlockPos neighbor = null;
        for (Direction d : Direction.values()) {
            BlockPos n = pos.offset(d);
            if (BlockUtil.isClickableBlock(n)) {
                neighbor = n;
                hitSide = d.getOpposite();
                break;
            }
        }
        if (neighbor == null) {
            if (!airPlace) return false;
            neighbor = pos;
            hitSide = Direction.UP;
        }

        Vec3d hitVec = Vec3d.ofCenter(neighbor).add(
                hitSide.getOffsetX() * 0.5,
                hitSide.getOffsetY() * 0.5,
                hitSide.getOffsetZ() * 0.5);

        int prev = InventoryUtil.getSelectedSlot();
        if (prev != slot) InventoryUtil.selectSlot(slot);
        if (rotate) {
            Rotation rot = RotationUtil.getRotationTo(hitVec);
            RotationUtil.applyRotation(rot);
        }
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(hitVec, hitSide, neighbor, false));
        if (swing) mc.player.swingHand(Hand.MAIN_HAND);
        if (prev != slot) InventoryUtil.selectSlot(prev);
        return true;
    }

    static float durabilityPercent(ItemStack st) {
        if (st == null || st.isEmpty() || !st.isDamageable() || st.getMaxDamage() <= 0) return 100f;
        int rem = st.getMaxDamage() - st.getDamage();
        return MathHelper.clamp((rem * 100f) / st.getMaxDamage(), 0f, 100f);
    }

    static float lowestArmorDurabilityPercent() {
        if (mc.player == null) return 100f;
        float lowest = 100f;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack st = mc.player.getEquippedStack(slot);
            if (!st.isEmpty() && st.isDamageable()) {
                lowest = Math.min(lowest, durabilityPercent(st));
            }
        }
        return lowest;
    }

    static boolean isHostileOrPlayer(Entity e, boolean playersOnly) {
        if (!(e instanceof LivingEntity le) || !le.isAlive() || e == mc.player) return false;
        if (playersOnly) return e instanceof net.minecraft.entity.player.PlayerEntity;
        return e.isAttackable();
    }

    static double horizontalSpeed() {
        if (mc.player == null) return 0.0;
        Vec3d v = mc.player.getVelocity();
        return Math.hypot(v.x, v.z);
    }

    static boolean isMovingInput() {
        return mc.options.forwardKey.isPressed() || mc.options.backKey.isPressed()
                || mc.options.leftKey.isPressed() || mc.options.rightKey.isPressed();
    }

    static float moveYawDeg() {
        if (mc.player == null) return 0f;
        float yaw = mc.player.getYaw();
        float fwd = (mc.options.forwardKey.isPressed() ? 1f : 0f) - (mc.options.backKey.isPressed() ? 1f : 0f);
        float side = (mc.options.leftKey.isPressed() ? 1f : 0f) - (mc.options.rightKey.isPressed() ? 1f : 0f);
        if (fwd == 0f && side == 0f) return yaw;
        if (fwd < 0f) yaw += 180f;
        float factor = fwd == 0f ? 90f : (fwd > 0f ? 45f : -45f);
        if (side > 0f) yaw -= factor;
        else if (side < 0f) yaw += factor;
        return yaw;
    }
}
