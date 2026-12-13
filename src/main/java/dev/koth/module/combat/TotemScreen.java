package dev.koth.module.combat;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.entity.player.PlayerEntity;

/** Pvp InventoryScreenOverride: the inventory Auto Totem opens, ignoring your clicks and hotbar keys. */
public final class TotemScreen extends InventoryScreen {
    public TotemScreen(PlayerEntity player) { super(player); }
    @Override protected boolean handleHotbarKeyPressed(KeyInput input) { return false; }
    @Override public boolean mouseClicked(Click click, boolean doubled) { return false; }
}
