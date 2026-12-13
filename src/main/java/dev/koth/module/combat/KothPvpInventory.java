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

import net.minecraft.*;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

/** InventoryUtil hotbar and WorldUtil2 block contracts used by the two ports. */
public final class KothPvpInventory {
    private static final java.util.Map<String,Item> ITEMS = new java.util.HashMap<>();
    private static final java.util.Map<String,Block> BLOCKS = new java.util.HashMap<>();
    private KothPvpInventory() {}
    public static Item item(String id) { return ITEMS.computeIfAbsent(id, key -> Registries.ITEM.get(Identifier.of("minecraft:" + key))); }
    public static Block block(String id) { return BLOCKS.computeIfAbsent(id, key -> Registries.BLOCK.get(Identifier.of("minecraft:" + key))); }
    public static boolean held(MinecraftClient client, String id) { return client.player.getMainHandStack().isOf(item(id)); }
    public static int selected(MinecraftClient client) { return client.player.getInventory().getSelectedSlot(); }
    public static void select(MinecraftClient client, int slot) { if (slot >= 0 && slot < 9) client.player.getInventory().setSelectedSlot(slot); }
    public static int find(MinecraftClient client, String id) {
        var item = item(id); for (int i = 0; i < 9; i++) if (client.player.getInventory().getStack(i).isOf(item)) return i; return -1;
    }
    public static boolean switchTo(MinecraftClient client, String id) { int slot = find(client, id); if (slot == -1) return false; select(client, slot); return true; }
    public static boolean pressed(MinecraftClient client, int key) {
        long window = client.getWindow().getHandle();
        if (key >= 1000 && key <= 1004) return GLFW.glfwGetMouseButton(window, key - 1000) == GLFW.GLFW_PRESS;
        return key >= 0 && key <= GLFW.GLFW_KEY_LAST && GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
    }
    public static boolean is(MinecraftClient client, BlockPos pos, String block) { return client.world.getBlockState(pos).getBlock() == block(block); }
    public static boolean usable(MinecraftClient client, BlockPos pos) {
        var state = client.world.getBlockState(pos);
        return !state.isReplaceable() || is(client, pos, "fire") || is(client, pos, "short_grass")
            || is(client, pos, "snow") && state.get(Properties.LAYERS) == 1;
    }
    public static int charges(MinecraftClient client, BlockPos pos) { return client.world.getBlockState(pos).get(Properties.CHARGES); }
    public static BlockPos offset(BlockHitResult hit) { return hit.getBlockPos().offset(hit.getSide()); }
    public static boolean sword(ItemStack stack) {
        for (String material : new String[]{"diamond", "netherite", "iron", "golden", "stone", "wooden"})
            if (stack.isOf(item(material + "_sword"))) return true;
        return false;
    }
    public static boolean mace(ItemStack stack) { return stack.isOf(item("mace")); }
}
