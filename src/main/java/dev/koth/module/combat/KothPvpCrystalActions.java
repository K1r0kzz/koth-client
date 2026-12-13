package dev.koth.module.combat;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.*;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

/** Vanilla interaction/slot/loot contracts from Pvp InventoryUtil[2,3]. */
public final class KothPvpCrystalActions {
    private KothPvpCrystalActions() {}

    public static boolean crystalInHand(ClientPlayerEntity player) {
        return player.getMainHandStack().isOf(item("end_crystal"));
    }

    public static boolean switchToCrystal(ClientPlayerEntity player) {
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getStack(slot).isOf(item("end_crystal"))) {
                player.getInventory().setSelectedSlot(slot);
                return true;
            }
        }
        return false;
    }

    public static void attack(MinecraftClient client, Entity entity, Runnable recordInteraction) {
        client.interactionManager.attackEntity(client.player, entity);
        client.player.swingHand(Hand.MAIN_HAND);
        recordInteraction.run();
    }

    public static boolean place(MinecraftClient client, BlockHitResult hit, Runnable recordInteraction) {
        var result = client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND, hit);
        if (!client.player.isSpectator()) recordInteraction.run();
        if (!result.isAccepted()) return false;
        client.player.swingHand(Hand.MAIN_HAND);
        return true;
    }

    public static boolean crystalBase(ClientWorld world, BlockPos pos) {
        var block = world.getBlockState(pos).getBlock();
        if (block != block("obsidian") && block != block("bedrock")) return false;
        var above = pos.up();
        if (world.getBlockState(above).getBlock() != block("air")) return false;
        var box = new Box(above);
        return world.getOtherEntities(null, box, entity -> !(entity instanceof ItemEntity)).isEmpty();
    }

    public static boolean pauseOnKill(ClientWorld world, BlockPos pos) {
        int count = 0;
        for (var entity : world.getEntities()) {
            if (entity instanceof ItemEntity drop && drop.getY() >= pos.getY()
                && Loot.ITEMS.contains(drop.getStack().getItem())
                && Math.sqrt(drop.squaredDistanceTo(pos.toCenterPos())) <= 15) count++;
        }
        return count > 3;
    }

    private static Item item(String name) { return Registries.ITEM.get(Identifier.of("minecraft:" + name)); }
    private static Block block(String name) { return Registries.BLOCK.get(Identifier.of("minecraft:" + name)); }
    private static final class Loot {
        public static final Set<Item> ITEMS = new HashSet<>();
        static {
            for (String material : new String[]{"diamond", "netherite"})
                for (String piece : new String[]{"helmet", "chestplate", "leggings", "boots", "pickaxe", "sword", "axe"}) ITEMS.add(item(material + "_" + piece));
            for (String name : new String[]{"totem_of_undying", "golden_apple", "enchanted_golden_apple", "ender_pearl", "experience_bottle", "end_crystal", "respawn_anchor", "glowstone"}) ITEMS.add(item(name));
        }
    }
}
