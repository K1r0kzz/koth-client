/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.categories.misc;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.gui.ScreenCursor;
import dev.koth.engine.inventory.DequeEmpty;
import dev.koth.engine.inventory.InventoryStackUtilsConst;
import dev.koth.engine.inventory.InventoryStackUtilsHandle;
import dev.koth.engine.inventory.ItemList;
import dev.koth.engine.inventory.StackChestplateType;
import dev.koth.engine.inventory.StackEnchantmentsUtils;
import dev.koth.engine.utils.CleanerInventoryUtils;
import dev.koth.engine.utils.EqualComponents;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.InventoryPlayer;
import dev.koth.engine.utils.PlayerCrystalUtils;
import dev.koth.engine.utils.StackEmptyUtilsAbilities;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.screen.slot.SlotActionType;

public class InventoryCleaner
extends Module {
    private final BooleanSetting booleanBase;
    private Object world;
    private static final String TOGGLE = "Toggle";
    private final BooleanSetting removeFood;
    private final IntegerSetting integerHelper;
    private final EnumSetting enumHelper = new EnumSetting("Activation", "Toggle: cleans whenever needed. On Key: press the bind to clean once, then it turns off.", "Toggle", "Toggle", "On Key");
    private final BooleanSetting inventoryOnly = new BooleanSetting("Inventory Only", "Only clean while your inventory is open (On Key opens it for you). Off = clean in the background while you stand still.", true);
    private final EqualComponents equalComponents;
    private final BooleanSetting removeNegativePotions;
    private static final String ON_KEY_LABEL = "On Key";
    private final ItemList itemList;
    private final ScreenCursor screenCursor;
    private static final EquipmentSlot[] equipmentSlots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND};

    private void handle(List<CleanerInventoryUtils.Entry> list, ItemStack stack) {
        StackChestplateType armorCrossbow = StackChestplateType.getArmorCrossbow(stack);
        if (armorCrossbow != null) {
            list.add(InventoryCleaner.getDataForIntItemStack(-1, stack, armorCrossbow, true, false));
        }
    }

    @Override
    protected void onReset() {
        if (InventoryCleaner.mc.player != null && InventoryCleaner.mc.world != null && InventoryCleaner.mc.interactionManager != null) {
            ClientPlayerEntity player = InventoryCleaner.mc.player;
            if (InventoryCleaner.mc.world != this.world) {
                this.world = InventoryCleaner.mc.world;
                this.equalComponents.update();
            }
            boolean timeScreen = this.screenCursor.canTimeScreen(mc);
            this.equalComponents.handleTimeMax(kind -> StackEmptyUtilsAbilities.getEqualComponents(player, kind), this.screenCursor.getTime(), player.getX(), player.getY(), player.getZ());
            if (timeScreen) {
                boolean equals = ON_KEY_LABEL.equals(this.enumHelper.getCurrentOption());
                boolean iIiFlag = this.screenCursor.isFlag();
                if (!equals || !iIiFlag && this.screenCursor.getSwitchTickCount() <= 200) {
                    if (StackEmptyUtilsAbilities.canFlagForMinecraftClientObject(mc, this) && StackEmptyUtilsAbilities.isModifyWorld(player) && player.canDropItems()) {
                        int next = this.getNext(player);
                        if (next < 0) {
                            if (this.screenCursor.canScreenCursor(mc) && equals) {
                                this.setEnabled(false);
                            }
                        } else {
                            this.screenCursor.update();
                            DequeEmpty.Verdict stopTime = this.screenCursor.getStopTime(next, player.getInventory().getStack(next));
                            if (stopTime == DequeEmpty.Verdict.STOP) {
                                this.screenCursor.handleScreenCursor(mc);
                                if (equals) {
                                    this.setEnabled(false);
                                }
                            } else if (stopTime != DequeEmpty.Verdict.SKIP) {
                                boolean isInventoryScreen = InventoryCleaner.mc.currentScreen instanceof InventoryScreen;
                                if (equals || !this.screenCursor.isTime()) {
                                    if (this.inventoryOnly.isEnabled() && !isInventoryScreen) {
                                        if (equals) {
                                            this.screenCursor.handleScreenPlayer(mc);
                                        }
                                    } else if (!isInventoryScreen || this.screenCursor.isInventoryScreenTicks()) {
                                        boolean cursorInventoryFlag;
                                        boolean bl = cursorInventoryFlag = !isInventoryScreen && equals && !player.isSneaking() && StackEmptyUtilsAbilities.isFlag();
                                        if (isInventoryScreen || cursorInventoryFlag || StackEmptyUtilsAbilities.canSprinting(player)) {
                                            this.handleCursorInventory(player, next, cursorInventoryFlag);
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    this.updateCursorScreen();
                }
            }
        } else {
            this.screenCursor.updateFlagTime();
        }
    }

    public InventoryCleaner() {
        super("Inventory Cleaner", IconsPngType.MISC);
        this.integerHelper = new IntegerSetting("Delay", "Milliseconds between throws. Higher looks more human.", 150, 100, 500, 10);
        this.booleanBase = new BooleanSetting("Best Items", "Throw worse copies of your weapons, tools and armor. A copy with an enchantment your best one lacks is kept.", true);
        this.removeNegativePotions = new BooleanSetting("Remove Negative Potions", "Throw out potions that only have harmful effects (poison, weakness, slowness...).", true);
        this.removeFood = new BooleanSetting("Remove Food", "Throw out food except golden apples.", false);
        this.itemList = new ItemList("Blacklisted", "Items that are always thrown out. Totems, elytra, shulkers and renamed items are always kept.", List.of(Items.STICK, Items.STRING, Items.FLINT, Items.FEATHER, Items.GLASS_BOTTLE, Items.ROTTEN_FLESH, Items.POISONOUS_POTATO));
        this.screenCursor = new ScreenCursor(this);
        this.equalComponents = new EqualComponents();
        this.addSettings(this.enumHelper, this.inventoryOnly, this.integerHelper, this.booleanBase, this.removeNegativePotions, this.removeFood, this.itemList);
    }

    private void handleEmpty(List<CleanerInventoryUtils.Entry> list, int emptyValue, ItemStack stack, boolean emptyFlag) {
        if (!stack.isEmpty()) {
            StackChestplateType stackChestplateType;
            boolean inventoryCleanerFlag = StackEmptyUtilsAbilities.canEmptyStream(stack) || InventoryStackUtilsConst.canFlag(emptyValue) || InventoryStackUtilsConst.canFlagForInt(emptyValue);
            boolean emptyFlag3 = !inventoryCleanerFlag && this.canBaseEmpty(stack);
            StackChestplateType stackChestplateType2 = stackChestplateType = emptyFlag ? StackChestplateType.getArmorCrossbow(stack) : null;
            if (emptyFlag3 || stackChestplateType != null) {
                list.add(InventoryCleaner.getDataForIntItemStack(emptyValue, stack, stackChestplateType, inventoryCleanerFlag, emptyFlag3));
            }
        }
    }

    @Override
    protected void onEnable() {
        this.screenCursor.updateFlagTime();
        this.equalComponents.update();
        this.world = null;
    }

    private void updateCursorScreen() {
        this.screenCursor.handleScreenCursor(mc);
        this.setEnabled(false);
    }

    private static CleanerInventoryUtils.Entry getDataForIntItemStack(int inventoryCleanerValue, ItemStack stack, StackChestplateType stackChestplateType, boolean inventoryCleanerFlag, boolean inventoryCleanerFlag2) {
        double damageDamageable = StackEnchantmentsUtils.getDamageDamageable(stack);
        return stackChestplateType == null ? new CleanerInventoryUtils.Entry(inventoryCleanerValue, -1, 0.0, inventoryCleanerFlag, inventoryCleanerFlag2, damageDamageable) : new CleanerInventoryUtils.Entry(inventoryCleanerValue, stackChestplateType.ordinal(), StackEnchantmentsUtils.getUnbreakingMending(stack, stackChestplateType), inventoryCleanerFlag, inventoryCleanerFlag2, damageDamageable, StackEnchantmentsUtils.getMultiplierDamage(stack, stackChestplateType), StackEnchantmentsUtils.getEnchantmentEnchantments(stack, false), StackEnchantmentsUtils.getEnchantmentEnchantments(stack, true));
    }

    private int getNext(ClientPlayerEntity player) {
        PlayerInventory inventory = player.getInventory();
        boolean booleanValue = this.booleanBase.isEnabled();
        ArrayList<CleanerInventoryUtils.Entry> arrayList = new ArrayList<CleanerInventoryUtils.Entry>(41);
        if (booleanValue) {
            for (EquipmentSlot equipmentSlot : equipmentSlots) {
                this.handle(arrayList, player.getEquippedStack(equipmentSlot));
            }
        }
        for (int i = 0; i < 36; ++i) {
            this.handleEmpty(arrayList, i, inventory.getStack(i), booleanValue);
        }
        Iterator iterator = CleanerInventoryUtils.getJunkKind(arrayList, booleanValue).iterator();
        while (iterator.hasNext()) {
            ItemStack stack;
            int next = (Integer)iterator.next();
            if (this.screenCursor.canFlag(next, stack = inventory.getStack(next)) || this.equalComponents.canEqualComponents(stack)) continue;
            return next;
        }
        return -1;
    }

    @Override
    protected void onPacketSend(InventoryPlayer inventoryPlayer) {
        Packet<?> packet = inventoryPlayer.packet;
        if (packet instanceof PlayerInteractEntityC2SPacket) {
            PlayerInteractEntityC2SPacket playerInteractEntityC2SPacke = (PlayerInteractEntityC2SPacket)packet;
            if (mc.isOnThread() && PlayerCrystalUtils.canHandleFlag(playerInteractEntityC2SPacke)) {
                this.screenCursor.updateTime();
            }
        }
    }

    public boolean canBaseEmpty(ItemStack stack) {
        if (stack != null && !stack.isEmpty() && !StackEmptyUtilsAbilities.canEmptyStream(stack)) {
            if (this.itemList.isContains(stack.getItem())) {
                return true;
            }
            return this.removeNegativePotions.isEnabled() && StackEmptyUtilsAbilities.canPotionEffects(stack) ? true : this.removeFood.isEnabled() && StackEmptyUtilsAbilities.canAppleGolden(stack);
        }
        return false;
    }

    @Override
    protected void onDisable() {
        if (InventoryCleaner.mc.player != null) {
            this.screenCursor.handleScreenCursor(mc);
        }
        this.screenCursor.updateFlagTime();
        this.equalComponents.update();
        this.world = null;
    }

    private void handleCursorInventory(ClientPlayerEntity player, int cursorInventoryValue, boolean cursorInventoryFlag) {
        ItemStack copy = player.getInventory().getStack(cursorInventoryValue).copy();
        this.screenCursor.handleFlag(() -> {
            ItemStack var4x;
            ClientPlayerEntity player2;
            if (this.isEnabled() && StackEmptyUtilsAbilities.canAbilitiesInteraction(mc, this) && (player2 = InventoryCleaner.mc.player).canDropItems() && StackEmptyUtilsAbilities.isModifyWorld(player2) && !InventoryStackUtilsConst.canFlagForInt(cursorInventoryValue) && !InventoryStackUtilsConst.canFlag(cursorInventoryValue) && StackEmptyUtilsAbilities.canEmptyEqual(var4x = player2.getInventory().getStack(cursorInventoryValue), copy) && !StackEmptyUtilsAbilities.canEmptyStream(var4x) && InventoryStackUtilsHandle.canFlagForObject(this)) {
                try {
                    int syncId = player2.playerScreenHandler.syncId;
                    InventoryCleaner.mc.interactionManager.clickSlot(syncId, StackEmptyUtilsAbilities.getValue(cursorInventoryValue), 1, SlotActionType.THROW, (PlayerEntity)player2);
                    this.screenCursor.updateFlag();
                    this.screenCursor.handleTime(cursorInventoryValue, copy);
                    this.equalComponents.handleEmpty(copy, StackEmptyUtilsAbilities.getEqualComponents(player2, copy), this.screenCursor.getTime(), player2.getX(), player2.getY(), player2.getZ());
                    StackEmptyUtilsAbilities.handleNetworkHandler(mc, syncId);
                } finally {
                    InventoryStackUtilsHandle.handle(this);
                }
            }
        }, cursorInventoryFlag, this.integerHelper.getValue());
    }
}

