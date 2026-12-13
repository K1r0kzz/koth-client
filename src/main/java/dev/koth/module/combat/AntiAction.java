package dev.koth.module.combat;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.World;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;

/**
 * Pvp AntiAction: blocks misclicks that cost fights: a second glowstone into a charged anchor, opening an
 * ender chest while holding combat items, placing glowstone on blocks, ground fireworks and sword hits on shields.
 */
public final class AntiAction extends PortModule {
    public AntiAction() { super("Anti Action"); }

    @Override public boolean onUseKey() {
        if (bool("Ground Firework") && Inv.holding(Items.FIREWORK_ROCKET) && !mc.player.isGliding()
            && !mc.player.getOffHandStack().isOf(Items.CROSSBOW)) return true;
        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getBlockPos() == null) return false;
        boolean cancel = false;
        var pos = hit.getBlockPos();
        boolean anchor = World.is(pos, Blocks.RESPAWN_ANCHOR);
        if (anchor && bool("Double Glowstone") && !mc.player.isSneaking() && Inv.holding(Items.GLOWSTONE) && World.charges(pos) != 0) cancel = true;
        if (World.is(pos, Blocks.ENDER_CHEST) && bool("Open E-Chest") && !mc.player.isSneaking()
            && (combatItem(mc.player.getMainHandStack()) || combatItem(mc.player.getOffHandStack()))) cancel = true;
        if (Inv.holding(Items.GLOWSTONE) && (!anchor || mc.player.isSneaking()) && bool("Place Glowstone") && World.solid(pos)) cancel = true;
        return cancel;
    }

    @Override public boolean onAttackKey() {
        return mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof PlayerEntity player
            && bool("Sword Shield") && Inv.sword(mc.player.getMainHandStack()) && player.isUsingItem()
            && player.getActiveItem().isOf(Items.SHIELD);
    }

    private static boolean combatItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (Inv.sword(stack) || Inv.axe(stack) || Inv.mace(stack)) return true;
        return stack.isOf(Items.END_CRYSTAL) || stack.isOf(Items.OBSIDIAN) || stack.isOf(Items.CRYING_OBSIDIAN)
            || stack.isOf(Items.TOTEM_OF_UNDYING) || stack.isOf(Items.EXPERIENCE_BOTTLE) || stack.isOf(Items.GLOWSTONE);
    }
}
