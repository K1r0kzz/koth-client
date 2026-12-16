/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.inventory;

import dev.koth.engine.categories.bots.VillagerTradeBot;
import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.VillagerTradeRule;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.gui.ButtonMin;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.gui.GuiClickScreen;
import dev.koth.engine.gui.MatrixPeekUtilsRender;
import dev.koth.engine.gui.MatrixStackHelper;
import dev.koth.engine.gui.MatrixStackUtilsRelease;
import dev.koth.engine.gui.PreviewText;
import dev.koth.engine.gui.RenderPillUtils;
import dev.koth.engine.inventory.DrawMatricesUtils;
import dev.koth.engine.inventory.IngotBallUtils;
import dev.koth.engine.inventory.OfferTrade;
import dev.koth.engine.inventory.ProtectionCurseUtils;
import dev.koth.engine.render.CardMatrixUtils;
import dev.koth.engine.render.ChestStorageUtils;
import dev.koth.engine.render.IcoGenUtils;
import dev.koth.engine.render.KothRoundedUtils;
import dev.koth.engine.render.MatrixEspUtils;
import dev.koth.engine.render.MatrixStackUtilsAmount;
import dev.koth.engine.utils.AmountPreviewUtils;
import dev.koth.engine.utils.MaxMax2;
import dev.koth.engine.utils.NoneCartographerUtils;
import dev.koth.engine.utils.ScannedSkipped;
import dev.koth.engine.world.RoleDimension;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntConsumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.item.Item;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradedItem;
import org.joml.Matrix3x2fStack;

public final class VillagerTrader
extends GuiClickScreen {
    private final BooleanSetting booleanBase;
    private ScannedSkipped buttonScannedSkipped;
    private final Runnable chevronEarlierAction;
    private float smoothScrollAmount;
    private boolean autoActive;
    private final Runnable dropSideAction;
    private final Runnable overlaySideAction;
    private List<OfferTrade> clericBottlesItems;
    private String tradeClericText = "";
    private static final String TRADE = "Use this trade";
    private static final int soldFullValue = CardMatrixUtils.getValue(-7630437, -1750963, 0.65);
    private final Runnable start;
    private final Runnable[] actions;
    private final VillagerTradeBot villagerTradeBot;
    private VillagerTradeBot.TradeFacts tradeFacts;
    private final Runnable again;
    private int tradingTradeValue = -1;
    private final float[] startAmounts;
    private final Runnable stop;
    private MatrixStackHelper matrixStackHelper;
    private boolean skippedLimActive;
    private final Runnable add;
    private String villagerBuyText;
    private static final String LEVEL_LEAST = "Level at least";
    private final Map<String, ItemStack> enchantLevelItemStackMap;
    private float cachedLeastMax = -1.0f;
    private final String[] villagerTraderTexts;
    private final Runnable xp;
    private final Runnable action;
    private int tradeVillagerValue;
    private static final int tradedRunValue = CardMatrixUtils.getValue(-7630437, -8393375, 0.45);
    private int lastThumbsValue = -1;
    private float villagerTraderAmount = 150.0f;
    private final Runnable sideGenAction;
    private static final String STOP = "Stop after";
    private final IntConsumer intConsumer;
    private final Runnable cancel;
    private static final int[] chestTable = new int[]{0, 1, 2, 4, 8, 16, 32, 64, 128, 256, 512, 1024};
    private final String[] formattedTextCache;
    private final IntConsumer villagersSoldIntConsumer;
    private final List<Runnable> bottlesClericsItems;
    private final BooleanSetting nextSideLabels;
    private String schematicsText;
    private static final String BOTTLES = "Add XP bottles";
    private static final String START = "Or start with";
    private static final int[] chestValues = new int[]{0, 16, 32, 64, 128, 256, 512, 1024, 1728, 3456};
    private final float[] villagerTraderTable;
    private final Runnable back;
    private float cubeAmount;
    private final ItemStack itemStack;
    private static final RoleDimension.Role[] tradingChangeOutputsEmeraldsTypes = new RoleDimension.Role[]{RoleDimension.Role.EMERALDS, RoleDimension.Role.MATERIALS, RoleDimension.Role.OUTPUTS, RoleDimension.Role.DROP};
    private int villagerTraderValue;
    private static final String[] sideMarkTexts = new String[]{"Emerald chest", "Material chest", "Output chest", "Drop spot"};
    private final BooleanSetting sideLabelsBooleanBase;
    private static final String[] markTradingTexts = new String[]{"side:mark:emerald", "side:mark:material", "side:mark:output", "side:mark:drop"};
    private long timeMillis;
    private static final String GENERAL = "General";
    private static final String[] sideClearTexts = new String[]{"side:clear:emerald", "side:clear:material", "side:clear:output", "side:clear:drop"};
    private float thumbsAmount;
    private boolean buyVillagerActive;
    private float earlierLaterAmount = -1.0f;
    private float skippedLimAmount;
    private String append;
    private final Runnable[] markTradingRunnables;
    private final IntConsumer villagerTraderIntConsumer;
    private float autoAmount = -1.0f;
    private State tradesRunningType;
    private static final String MASTER_CLERICS_EMERALDS = "From Master Clerics  \u00b7  about 3 emeralds each";
    private VillagerTradeRule enchantJson;
    private final Runnable confirmAction;
    private static final String MAX_PRICE = "Max price";
    private float matrixAmount;
    private final Runnable laterDownAction;
    private long timeMillisThumbs;
    private float scrollOffset;
    private final MaxMax2 schematicScroller;
    private static final String YOUR_TRADER = "Set up your trader";
    private boolean settingsBackFlag;
    private long timeMillisTradeTrading;
    private float emeraldAutomateAmount;
    private boolean joinWorldFlag;
    private final IntConsumer targetAmountConsumer;
    private final IntConsumer emeraldCostConsumer;
    private static final String[] pressTradeTexts = new String[]{"Add a trade", "Mark your chests", "Press Start"};
    private static final String[] comesWalksTexts = new String[]{"Press Add trade, then right-click a villager and pick what to buy.", "An emerald chest to take from, an output chest or drop spot to fill.", "It walks, trades and comes back after villagers restock."};
    private final BooleanSetting villagerTraderBooleanBase;
    private final Map<String, Integer> levelIntegerMap;
    private final IntConsumer enchantLevelConsumer;
    private VillagerTradeRule enchantJsonBuyVillager;
    private static final String XP_BOTTLES_LABEL = "XP bottles";
    private float settingsClericAmount = 176.0f;
    private final Runnable sideLabelsAction;
    private final Runnable more = this::updateMatrixStackClericBottlesItems;
    private ButtonMin buttonMin;
    private final BooleanSetting navigationToggle;
    private int parseInt = -1;
    private float viewportHeight;
    private static final String[] villagerAutoTexts = new String[]{"", "Novice ", "Apprentice ", "Journeyman ", "Expert ", "Master "};
    private final Runnable sideWalkAction;
    private static final String STOP_TRADING_CHANGE = "Stop trading to change chests";
    private final Map<String, String[]> villagerTraderStringArrayMap;
    private float outputAutoAmount = -1.0f;
    private static final Set<String> OVERLAY_STATUS_SET = Set.of("Auto Drop Output", "Auto Acquire Emeralds", "Navigation", "Villager ESP", "Status Overlay");

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderSureSold(DrawContext context, String sureSoldText, float sureSoldValue, float matrixStackValue, float cubeSchematicValue, boolean sureSoldFlag, boolean villagerTraderFlag, Runnable runnable) {
        float cardMatrixFactor = villagerTraderFlag ? this.getMinButton(sureSoldText, sureSoldValue, matrixStackValue, cubeSchematicValue, 16.0f) : 0.0f;
        boolean translatePush = MatrixStackUtilsRelease.canTranslatePush(context, sureSoldValue + cubeSchematicValue / 2.0f, matrixStackValue + 8.0f, this.previewRail.getButtonMinButton().getAmount(sureSoldText, 0.05f), 0.0f);
        try {
            MatrixStackUtilsRelease.render(context, sureSoldValue, matrixStackValue, cubeSchematicValue, 16.0f, cardMatrixFactor, 0.0f);
            if (sureSoldFlag) {
                MatrixPeekUtilsRender.renderMatrixPeek(context, sureSoldValue + 1.0f, matrixStackValue + 1.0f, cubeSchematicValue - 2.0f, 14.0f, 4.0f, MatrixStackUtilsRelease.getValue(-1750963, 0.14f));
                String matrixStackText = "Sure?";
                float sureSoldValue5 = MatrixStackUtilsRelease.getAmount(matrixStackText, 0.82f);
                MatrixStackUtilsRelease.handle(matrixStackText, MatrixStackUtilsAmount.getAmount(sureSoldValue + (cubeSchematicValue - sureSoldValue5) / 2.0f), matrixStackValue, 16.0f, 0.82f, soldFullValue);
            } else {
                int sureSoldValue6 = villagerTraderFlag ? CardMatrixUtils.getValue(-7630437, soldFullValue, cardMatrixFactor) : -11117467;
                MatrixStackUtilsRelease.handle(IcoGenUtils.getIdentifier("x"), MatrixStackUtilsAmount.getAmount(sureSoldValue + (cubeSchematicValue - 8.0f) / 2.0f), MatrixStackUtilsAmount.getAmount(matrixStackValue + 4.0f), 8.0f, sureSoldValue6);
            }
        } finally {
            MatrixStackUtilsRelease.renderPopMatrices(context, translatePush);
        }
        if (villagerTraderFlag) {
            this.handleMinButton(sureSoldText, sureSoldValue, matrixStackValue, cubeSchematicValue, 16.0f, runnable);
        }
    }

    private void updateBottlesCleric() {
        if (this.clericBottlesItems != null) {
            this.clericBottlesItems = null;
            this.bottlesClericsItems.clear();
            this.previewRail.updateFadeCrossfade();
        }
    }

    private void handleTraderVillager(String traderVillagerText, boolean traderVillagerFlag) {
        DisabledEnabled.getInstance().handleDisabledEnabled("Villager Trader", traderVillagerText, traderVillagerFlag);
    }

    private int getLevelMax(String levelText) {
        if (levelText != null && !"Any".equals(levelText)) {
            int botCrystalValue;
            Integer levelMax = this.levelIntegerMap.get(levelText);
            if (levelMax != null) {
                return levelMax;
            }
            try {
                Optional<RegistryEntry.Reference<Enchantment>> empty = VillagerTrader.getEmpty(levelText);
                botCrystalValue = empty.isPresent() ? ((Enchantment)empty.get().value()).getMaxLevel() : -1;
            } catch (Exception e) {
                botCrystalValue = -1;
            }
            if (botCrystalValue < 1) {
                return 1;
            }
            this.levelIntegerMap.put(levelText, botCrystalValue);
            return botCrystalValue;
        }
        return 5;
    }

    @Override
    public void renderCubeAmountForDrawContextButtonMin(DrawContext context, ButtonMin buttonMin) {
    }

    private void handle(float villagerTraderValue, float villagerTraderValue2, float villagerTraderBound, String villagerTraderText, String villagerTraderText2, int matrixStackValue) {
        MatrixStackUtilsRelease.handle(villagerTraderText, villagerTraderValue, villagerTraderValue2, 13.0f, 0.82f, -7630437);
        float villagerTraderValue5 = MatrixStackUtilsRelease.getAmount(villagerTraderText, 0.82f) + 10.0f;
        String formatTextsAmounts = this.formatTextsAmounts(villagerTraderText2, Math.max(10.0f, villagerTraderBound - villagerTraderValue5), 0.82f);
        float villagerTraderValue6 = MatrixStackUtilsRelease.getAmount(formatTextsAmounts, 0.82f);
        MatrixStackUtilsRelease.handle(formatTextsAmounts, villagerTraderValue + villagerTraderBound - villagerTraderValue6, villagerTraderValue2, 13.0f, 0.82f, matrixStackValue);
    }

    private String formatBuyVillager(VillagerTradeRule enchantJson, boolean flag) {
        String buyVillagerText;
        if (enchantJson == this.enchantJsonBuyVillager && flag == this.buyVillagerActive && this.villagerBuyText != null) {
            return this.villagerBuyText;
        }
        this.enchantJsonBuyVillager = enchantJson;
        this.buyVillagerActive = flag;
        int buyVillagerLimit = enchantJson.action == VillagerTradeRule.Action.BUY ? enchantJson.getBuyItemValue() : 0;
        String string = buyVillagerText = buyVillagerLimit > 0 ? NoneCartographerUtils.formatExpertMaster(buyVillagerLimit) + " " + enchantJson.profession : enchantJson.profession;
        String buyVillagerText2 = enchantJson.action == VillagerTradeRule.Action.SELL ? "Sell to a " + enchantJson.profession : ("Any".equals(enchantJson.profession) ? "Buy from any villager" : "Buy from a " + buyVillagerText);
        this.villagerBuyText = flag ? buyVillagerText2 + "  \u00b7  first choice" : buyVillagerText2;
        return this.villagerBuyText;
    }

    private static String formatFarEye(List<RoleDimension> traderVillager) {
        MinecraftClient instance = MinecraftClient.getInstance();
        if (instance.player != null && !traderVillager.isEmpty()) {
            double farEyeBound = Double.MAX_VALUE;
            for (RoleDimension roleDimension : traderVillager) {
                farEyeBound = Math.min(farEyeBound, roleDimension.getVec3d().distanceTo(instance.player.getEyePos()));
            }
            return farEyeBound > 999.0 ? "Far" : Math.round(farEyeBound) + "m";
        }
        return "Set";
    }

    @Override
    public int getShowSchematics() {
        return !this.settingsBackFlag && this.clericBottlesItems == null ? this.villagerTradeBot.getTargets().size() : 0;
    }

    private String formatTextsAmounts(String villagerTraderText, float villagerTraderBound, float villagerTraderDivisor) {
        if (villagerTraderText != null && !villagerTraderText.isEmpty()) {
            float villagerTraderValue = Math.max(0.0f, villagerTraderBound) / villagerTraderDivisor;
            for (int i = 0; i < 64; ++i) {
                if (this.villagerTraderTable[i] != villagerTraderValue || !villagerTraderText.equals(this.villagerTraderTexts[i])) continue;
                return this.formattedTextCache[i];
            }
            int villagerTraderValue2 = this.villagerTraderValue;
            this.villagerTraderValue = (this.villagerTraderValue + 1) % 64;
            this.villagerTraderTexts[villagerTraderValue2] = villagerTraderText;
            this.villagerTraderTable[villagerTraderValue2] = villagerTraderValue;
            this.formattedTextCache[villagerTraderValue2] = MatrixStackUtilsAmount.getFontRenderer().formatText(villagerTraderText, villagerTraderValue);
            return this.formattedTextCache[villagerTraderValue2];
        }
        return "";
    }

    private float getLeastMax() {
        if (this.cachedLeastMax < 0.0f) {
            this.cachedLeastMax = Math.max(MatrixStackUtilsRelease.getAmount(MAX_PRICE, 0.82f), Math.max(MatrixStackUtilsRelease.getAmount(STOP, 0.82f), MatrixStackUtilsRelease.getAmount(LEVEL_LEAST, 0.82f)));
        }
        return this.cachedLeastMax;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderEmeraldAutomate(DrawContext context, ButtonMin buttonMin, boolean emeraldAutomateFlag, int index, OfferTrade offerTrade, float emeraldAutomateValue, float emeraldAutomateBound, float cubeSchematicValue, float rocketsElytraBound) {
        int emeraldAutomateValue5;
        Object emeraldAutomateText4;
        String emeraldAutomateText3;
        String emeraldAutomateText2;
        VillagerTradeRule enchantJson = VillagerTradeBot.createTargetFromOffer(offerTrade, this.tradeClericText);
        boolean hasVar = enchantJson != null;
        boolean emeraldAutomateFlag2 = hasVar && this.villagerTradeBot.indexOfTarget(enchantJson) >= 0;
        String emeraldAutomateText = "offer:" + index;
        float emeraldAutomateLimit = emeraldAutomateFlag && hasVar ? buttonMin.getMin(emeraldAutomateText, emeraldAutomateValue, Math.max(emeraldAutomateBound, rocketsElytraBound), cubeSchematicValue, 30.0f) : 0.0f;
        MatrixStackUtilsRelease.render(context, emeraldAutomateValue, emeraldAutomateBound, cubeSchematicValue, 30.0f, index, emeraldAutomateLimit);
        ItemStack itemStack = offerTrade.itemStack ? VillagerTrader.getEmerald(offerTrade.primaryCostItem != Items.EMERALD ? offerTrade.primaryCostItem : offerTrade.secondaryCostItem) : offerTrade.copy;
        VillagerTrader.renderMatrixPop(context, itemStack, emeraldAutomateValue + 8.0f, emeraldAutomateBound + 7.0f, 1.0f);
        float matrixStackValue = emeraldAutomateValue + 32.0f;
        if (offerTrade.itemStack) {
            Item item = offerTrade.primaryCostItem != Items.EMERALD ? offerTrade.primaryCostItem : offerTrade.secondaryCostItem;
            int emeraldAutomateValue4 = offerTrade.primaryCostItem != Items.EMERALD ? offerTrade.primaryCostCount : offerTrade.count2UnconfirmedFull;
            emeraldAutomateText2 = "Sell " + IngotBallUtils.getKey(item);
            emeraldAutomateText3 = "Gives " + offerTrade.emeraldAutomateValue + (offerTrade.emeraldAutomateValue == 1 ? " emerald" : " emeralds") + " for " + emeraldAutomateValue4;
        } else {
            emeraldAutomateText2 = offerTrade.formatLevelMax() + (String)(offerTrade.emeraldAutomateValue > 1 ? "  \u00d7" + offerTrade.emeraldAutomateValue : "");
            emeraldAutomateText3 = "Costs " + VillagerTrader.formatNothing(offerTrade);
        }
        if (!hasVar) {
            emeraldAutomateText4 = "Can't automate";
            emeraldAutomateValue5 = -11117467;
        } else if (emeraldAutomateFlag2) {
            emeraldAutomateText4 = "In your list";
            emeraldAutomateValue5 = tradedRunValue;
        } else if (!offerTrade.isDisabled()) {
            emeraldAutomateText4 = "Sold out now";
            emeraldAutomateValue5 = soldFullValue;
        } else {
            emeraldAutomateText4 = offerTrade.getMax() + " left";
            emeraldAutomateValue5 = -7630437;
        }
        float emeraldAutomateValue6 = MatrixStackUtilsRelease.getAmount((String)emeraldAutomateText4, 0.82f);
        float emeraldAutomateValue7 = cubeSchematicValue - 32.0f - emeraldAutomateValue6 - 18.0f;
        int emeraldAutomateValue8 = hasVar ? CardMatrixUtils.getValue(-920587, -1, 0.2 * (double)emeraldAutomateLimit) : -7630437;
        MatrixStackUtilsRelease.handle(MatrixStackUtilsAmount.getFontRenderer().formatText(emeraldAutomateText2, emeraldAutomateValue7 / 0.95f), matrixStackValue, emeraldAutomateBound + 4.0f, 11.0f, 0.95f, emeraldAutomateValue8);
        MatrixStackUtilsRelease.handle(MatrixStackUtilsAmount.getFontRenderer().formatText(emeraldAutomateText3, emeraldAutomateValue7 / 0.82f), matrixStackValue, emeraldAutomateBound + 15.0f, 10.0f, 0.82f, -7630437);
        float emeraldAutomateTotal = emeraldAutomateValue + cubeSchematicValue - 10.0f - emeraldAutomateValue6;
        if (hasVar && emeraldAutomateLimit > 0.01f && !emeraldAutomateFlag2) {
            String matrixStackText = "Add";
            float emeraldAutomateFactor = MatrixStackUtilsRelease.getAmount(matrixStackText, 0.82f) + 14.0f;
            float releaseRightValue = emeraldAutomateValue + cubeSchematicValue - 8.0f - emeraldAutomateFactor;
            float amountMax = MatrixStackUtilsAmount.getAmount(emeraldAutomateBound + 7.0f);
            float panelOverlay = KothRoundedUtils.getPanelOverlay(emeraldAutomateLimit);
            try {
                MatrixStackUtilsRelease.renderReleaseRight(context, releaseRightValue, amountMax, emeraldAutomateFactor, 16.0f, 1.0f);
                MatrixStackUtilsRelease.handle(matrixStackText, MatrixStackUtilsAmount.getAmount(releaseRightValue + 7.0f), amountMax, 16.0f, 0.82f, MatrixStackUtilsAmount.getReleaseRight());
            } finally {
                KothRoundedUtils.handlePanelOverlay(panelOverlay);
            }
            emeraldAutomateTotal -= emeraldAutomateFactor * emeraldAutomateLimit;
        }
        MatrixStackUtilsRelease.handle((String)emeraldAutomateText4, emeraldAutomateTotal, emeraldAutomateBound, 30.0f, 0.82f, emeraldAutomateValue5);
        if (emeraldAutomateFlag && hasVar) {
            float max11 = Math.max(emeraldAutomateBound, rocketsElytraBound);
            float materialFactor = Math.min(emeraldAutomateBound + 30.0f, rocketsElytraBound + this.emeraldAutomateAmount) - max11;
            if (materialFactor > 1.0f && index < this.bottlesClericsItems.size()) {
                buttonMin.handle(emeraldAutomateText, emeraldAutomateValue, max11, cubeSchematicValue, materialFactor, this.bottlesClericsItems.get(index));
            }
        }
    }

    private static String formatEmeraldEmeralds(Item emerald, int emeraldEmeraldsValue) {
        return emerald == Items.EMERALD ? emeraldEmeraldsValue + (emeraldEmeraldsValue == 1 ? " emerald" : " emeralds") : emeraldEmeraldsValue + " " + IngotBallUtils.getKey(emerald);
    }

    private float getVillagersSold(DrawContext context, ButtonMin buttonMin, VillagerTradeRule enchantJsonProfession, int villagersSoldValue, float cubeSchematicValue, float configsLikeValue) {
        float villagersSold;
        VillagerTradeBot.TradeFacts tradeFacts;
        int villagersSoldLimit;
        boolean villagersSoldFlag;
        boolean guidePackageFlag = buttonMin.guidePackageFlag;
        float villagersSoldValue4 = buttonMin.cubeKnifeAmount + cubeSchematicValue;
        float villagersSoldValue5 = buttonMin.cubeSchematicAmount2Cube - cubeSchematicValue * 2.0f;
        MatrixStackUtilsRelease.render(context, villagersSoldValue4, configsLikeValue, 30.0f);
        VillagerTrader.renderMatrixPop(context, this.getEnchantLevel(enchantJsonProfession), villagersSoldValue4 + 3.0f, configsLikeValue + 3.0f, 1.5f);
        float scaleValue = villagersSoldValue4 + 30.0f + 10.0f;
        float villagerTraderBound = villagersSoldValue5 - 30.0f - 10.0f;
        MatrixStackUtilsAmount.handlePushScale(this.formatTextsAmounts(enchantJsonProfession.formatTargetName(), villagerTraderBound, 1.1f), scaleValue, configsLikeValue + 3.0f, 1.1f, -920587);
        MatrixStackUtilsRelease.handle(this.formatTextsAmounts(this.formatBuyVillager(enchantJsonProfession, villagersSoldValue == 0 && this.villagerTradeBot.getTargets().size() > 1), villagerTraderBound, 0.82f), scaleValue, configsLikeValue + 17.0f, 11.0f, 0.82f, -7630437);
        float min8 = Math.min(104.0f, villagersSoldValue5 - this.getLeastMax() - 8.0f);
        boolean bl = villagersSoldFlag = min8 < 84.0f;
        if (villagersSoldFlag) {
            min8 = villagersSoldValue5;
        }
        float minusPlusValue = configsLikeValue + 30.0f + 12.0f;
        if (enchantJsonProfession.action == VillagerTradeRule.Action.BUY) {
            minusPlusValue = this.getMinusPlus(context, buttonMin, guidePackageFlag, "ed:price", "ed:price:m", minusPlusValue, villagersSoldValue4, villagersSoldValue5, min8, villagersSoldFlag, MAX_PRICE, (String)(enchantJsonProfession.maxEmeraldCost > 0 ? enchantJsonProfession.maxEmeraldCost + " emeralds" : "Any price"), this.emeraldCostConsumer, this.intConsumer);
        }
        String villagersSoldText = enchantJsonProfession.targetAmount <= 0 ? "Never" : enchantJsonProfession.targetAmount + (enchantJsonProfession.action == VillagerTradeRule.Action.SELL ? " sold" : " bought");
        float minusPlus = this.getMinusPlus(context, buttonMin, guidePackageFlag, "ed:stop", "ed:stop:m", minusPlusValue, villagersSoldValue4, villagersSoldValue5, min8, villagersSoldFlag, STOP, villagersSoldText, this.targetAmountConsumer, this.villagersSoldIntConsumer);
        if (enchantJsonProfession.kind == VillagerTradeRule.OutputKind.ENCHANTED_BOOK && this.getLevelMax(enchantJsonProfession.enchant) > 1) {
            minusPlus = this.getMinusPlus(context, buttonMin, guidePackageFlag, "ed:level", "ed:level:m", minusPlus, villagersSoldValue4, villagersSoldValue5, min8, villagersSoldFlag, LEVEL_LEAST, ProtectionCurseUtils.getMax(Math.max(1, enchantJsonProfession.enchantLevel)), this.enchantLevelConsumer, this.villagerTraderIntConsumer);
        }
        float cardMatrixFactor = guidePackageFlag ? buttonMin.getMin("ed:on", villagersSoldValue4, minusPlus, villagersSoldValue5, 20.0f) : 0.0f;
        float pillLimit = this.previewRail.getButtonMinButton().getAmount("ed:on:k", enchantJsonProfession.enabled ? 1.0f : 0.0f, 16.0f);
        VillagerTrader.handle(villagersSoldValue4, minusPlus, this.formatTextsAmounts(TRADE, villagersSoldValue5 - 22.0f - 6.0f, 0.82f), cardMatrixFactor);
        RenderPillUtils.render(context, Math.round(villagersSoldValue4 + villagersSoldValue5 - 22.0f), Math.round(minusPlus + 5.0f), pillLimit, cardMatrixFactor);
        if (guidePackageFlag) {
            buttonMin.handle("ed:on", villagersSoldValue4, minusPlus, villagersSoldValue5, 20.0f, this.action);
        }
        float villagersSoldValue12 = minusPlus + 28.0f;
        float chevronEarlier = this.getChevronEarlier(context, buttonMin, guidePackageFlag, villagersSoldValue4, villagersSoldValue12, villagersSoldValue5, villagersSoldValue);
        float villagersSoldValue13 = chevronEarlier + 12.0f;
        MatrixPeekUtilsRender.renderMatrixPeek(context, villagersSoldValue4, MatrixStackUtilsAmount.getAmount(villagersSoldValue13), villagersSoldValue5, MatrixPeekUtilsRender.getAmount(), CardMatrixUtils.getValueInt());
        float villagersSoldValue14 = villagersSoldValue13 + 8.0f;
        boolean iliIlllilIi = this.villagerTradeBot.isEnabled();
        String villagersSoldText2 = enchantJsonProfession.action == VillagerTradeRule.Action.SELL ? "Sold this run" : "Bought this run";
        this.handle(villagersSoldValue4, villagersSoldValue14, villagersSoldValue5, villagersSoldText2, (String)(enchantJsonProfession.targetAmount > 0 ? enchantJsonProfession.tradedAmount + " of " + enchantJsonProfession.targetAmount : Integer.toString(enchantJsonProfession.tradedAmount)), enchantJsonProfession.tradedAmount > 0 ? tradedRunValue : -7630437);
        float villagersSoldTotal = villagersSoldValue14 + 13.0f;
        int n = villagersSoldLimit = enchantJsonProfession.action == VillagerTradeRule.Action.BUY ? enchantJsonProfession.getBuyItemValue() : 0;
        if (villagersSoldLimit > 0) {
            String villagersSoldText3 = "Any".equals(enchantJsonProfession.profession) ? "villagers" : enchantJsonProfession.profession + "s";
            this.handle(villagersSoldValue4, villagersSoldTotal, villagersSoldValue5, "Sold by", NoneCartographerUtils.formatExpertMaster(villagersSoldLimit) + " " + villagersSoldText3, -7630437);
            villagersSoldTotal += 13.0f;
        }
        VillagerTradeBot.TradeFacts tradeFacts2 = tradeFacts = this.enchantJson == enchantJsonProfession ? this.tradeFacts : null;
        if (iliIlllilIi && tradeFacts != null) {
            Object villagersSoldText4 = tradeFacts.bestCost() >= 0 ? tradeFacts.bestCost() + "e  \u00b7  " + tradeFacts.bestWhere() : (tradeFacts.unchecked() > 0 ? "Checking..." : "None in stock");
            this.handle(villagersSoldValue4, villagersSoldTotal, villagersSoldValue5, enchantJsonProfession.action == VillagerTradeRule.Action.SELL ? "Buyer" : "Cheapest now", (String)villagersSoldText4, tradeFacts.bestCost() >= 0 ? -920587 : -7630437);
            float matrixStackValue = villagersSoldTotal + 13.0f;
            String villagerTraderText = tradeFacts.inStock() + " in stock  \u00b7  " + tradeFacts.restocking() + " restocking" + (String)(tradeFacts.unchecked() > 0 ? "  \u00b7  " + tradeFacts.unchecked() + " unchecked" : "");
            this.handle(villagersSoldValue4, matrixStackValue, villagersSoldValue5, "Villagers", villagerTraderText, -7630437);
            villagersSold = matrixStackValue + 13.0f;
            if (villagersSoldLimit > 0 && tradeFacts.belowLevel() > 0) {
                int belowLevel = tradeFacts.belowLevel();
                this.handle(villagersSoldValue4, villagersSold, villagersSoldValue5, "Not " + NoneCartographerUtils.formatExpertMaster(villagersSoldLimit) + " yet", belowLevel + (belowLevel == 1 ? " villager" : " villagers"), -7630437);
                villagersSold += 13.0f;
            }
        } else {
            this.handle(villagersSoldValue4, villagersSoldTotal, villagersSoldValue5, "Villagers", "Shown while trading", -11117467);
            villagersSold = villagersSoldTotal + 13.0f;
        }
        String formatEmeraldsRight = this.villagerTradeBot.getPauseReason(enchantJsonProfession);
        if (!formatEmeraldsRight.isEmpty()) {
            String[] texts;
            for (String textsItem : texts = this.getTexts("Paused: " + formatEmeraldsRight, villagersSoldValue5, 3, 0.82f)) {
                MatrixStackUtilsRelease.handle(textsItem, villagersSoldValue4, villagersSold, 13.0f, 0.82f, soldFullValue);
                villagersSold += 11.0f;
            }
        }
        return villagersSold;
    }

    private static int[] getChestMax(VillagerTradeRule enchantJsonProfession) {
        Item buyAction = enchantJsonProfession.getBuyItem();
        return buyAction != null && buyAction.getMaxCount() >= 64 ? chestValues : chestTable;
    }

    @Override
    public boolean canMatrixStack(ButtonMin buttonMin, double matrixStackValue, double mouseY, int glfwValue) {
        return !this.settingsBackFlag ? false : this.matrixStackHelper != null && this.matrixStackHelper.canAmountGlfw(matrixStackValue, mouseY, glfwValue);
    }

    private float getCubeSchematic(DrawContext context, ButtonMin buttonMin, float cubeSchematicBound, float cubeSchematicValue, boolean cubeSchematicFlag) {
        float villagerTraderBound = Math.min(300.0f, buttonMin.cubeSchematicAmount2Cube - cubeSchematicBound * 2.0f);
        float tradedReleaseValue = buttonMin.cubeKnifeAmount + (buttonMin.cubeSchematicAmount2Cube - villagerTraderBound) / 2.0f;
        float outputAutoAmount = villagerTraderBound - 28.0f;
        if (outputAutoAmount != this.outputAutoAmount) {
            this.outputAutoAmount = outputAutoAmount;
            for (int i = 0; i < comesWalksTexts.length; ++i) {
                this.startAmounts[i] = Math.max(36.0f, 17.0f + (float)this.getTexts(comesWalksTexts[i], outputAutoAmount, 4, 0.82f).length * 9.5f);
            }
        }
        float cubeSchematicTotal = 78.0f;
        for (float cubeSchematicValue4 : this.startAmounts) {
            cubeSchematicTotal += cubeSchematicValue4;
        }
        float priceValue = !cubeSchematicFlag && cubeSchematicTotal + cubeSchematicBound * 2.0f <= buttonMin.cubeSchematicAmount3Cube ? buttonMin.cubeSchematicAmount + Math.max(cubeSchematicBound, (buttonMin.cubeSchematicAmount3Cube - cubeSchematicTotal) / 2.0f) : buttonMin.cubeSchematicAmount + cubeSchematicBound - cubeSchematicValue;
        String formatTextsAmounts = this.formatTextsAmounts(YOUR_TRADER, buttonMin.cubeSchematicAmount2Cube - cubeSchematicBound * 2.0f, 1.1f);
        MatrixStackUtilsAmount.handlePushScale(formatTextsAmounts, MatrixStackUtilsAmount.getAmount(buttonMin.cubeKnifeAmount + (buttonMin.cubeSchematicAmount2Cube - MatrixStackUtilsAmount.getAmount(formatTextsAmounts, 1.1f)) / 2.0f), priceValue, 1.1f, -920587);
        float cubeSchematicTotal2 = priceValue + 22.0f;
        boolean cubeSchematicFlag2 = !this.villagerTradeBot.getStoragesForRole(RoleDimension.Role.EMERALDS).isEmpty() || !this.villagerTradeBot.getStoragesForRole(RoleDimension.Role.OUTPUTS).isEmpty() || !this.villagerTradeBot.getStoragesForRole(RoleDimension.Role.DROP).isEmpty();
        for (int j = 0; j < pressTradeTexts.length; ++j) {
            this.renderTradedRelease(context, tradedReleaseValue, cubeSchematicTotal2, villagerTraderBound, j + 1, pressTradeTexts[j], comesWalksTexts[j], j == 1 && cubeSchematicFlag2);
            cubeSchematicTotal2 += this.startAmounts[j];
        }
        float matrixStackValue = cubeSchematicTotal2 + 12.0f;
        MatrixStackUtilsRelease.handle(this.formatTextsAmounts(START, villagerTraderBound, 0.82f), tradedReleaseValue, matrixStackValue, 12.0f, 0.82f, -7630437);
        float cubeSchematicValue7 = matrixStackValue + 14.0f;
        this.renderGuideMaster(context, buttonMin, tradedReleaseValue, cubeSchematicValue7, villagerTraderBound);
        return cubeSchematicValue7 + 30.0f;
    }

    @Override
    public boolean canMatrixStack(int matrixStackValue, int rendererValue) {
        return this.settingsBackFlag && this.matrixStackHelper != null && this.matrixStackHelper.canFlag(matrixStackValue, rendererValue);
    }

    private VillagerTradeRule getEnchantJson() {
        return this.getBotVillager(this.previewRail.getFadeValue());
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void renderMatrixPop(DrawContext context, ItemStack stack2, float matrixPopValue, float matrixPopValue2, float matrixPopValue3) {
        if (stack2 != null && !stack2.isEmpty()) {
            Matrix3x2fStack matrices = context.getMatrices();
            matrices.pushMatrix();
            try {
                matrices.translate(matrixPopValue, matrixPopValue2);
                if (matrixPopValue3 != 1.0f) {
                    matrices.scale(matrixPopValue3, matrixPopValue3);
                }
                DrawMatricesUtils.renderMatricesMatrix(context, stack2, 0, 0, 16);
            } finally {
                matrices.popMatrix();
            }
        }
    }

    private void updateTradeTrading() {
        int tradingTradeValue = this.previewRail.getFadeValue();
        VillagerTradeRule botVillager = this.getBotVillager(tradingTradeValue);
        if (botVillager != null) {
            if (this.villagerTradeBot.isEnabled()) {
                this.handleTraderVillager("Stop trading to remove a trade", false);
            } else {
                long timeMillis = System.currentTimeMillis();
                if (this.tradingTradeValue == tradingTradeValue && timeMillis - this.timeMillisTradeTrading <= 2500L) {
                    this.tradingTradeValue = -1;
                    this.villagerTradeBot.removeTarget(tradingTradeValue);
                    this.handleTraderVillager("Removed " + botVillager.formatTargetName(), true);
                    int unmodifiablelistSize = this.villagerTradeBot.getTargets().size();
                    if (unmodifiablelistSize > 0) {
                        this.previewRail.handleCrossfadeFlag(Math.min(tradingTradeValue, unmodifiablelistSize - 1), false);
                    }
                    this.previewRail.updateFadeCrossfade();
                } else {
                    this.tradingTradeValue = tradingTradeValue;
                    this.timeMillisTradeTrading = timeMillis;
                }
            }
        }
    }

    private static ItemStack getEmerald(Item item2) {
        return item2 == null ? new ItemStack((ItemConvertible)Items.EMERALD) : new ItemStack((ItemConvertible)item2);
    }

    private void updateEnabledBot() {
        VillagerTradeRule enchantJson = this.getEnchantJson();
        if (enchantJson != null) {
            enchantJson.enabled = !enchantJson.enabled;
            this.villagerTradeBot.clearPause(enchantJson);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void render(DrawContext context, ButtonMin buttonMin, boolean villagerTraderFlag, String villagerTraderText, float villagerTraderValue, float villagerTraderValue2, float cubeSchematicValue, String identifierText, String villagerTraderText3, boolean villagerTraderFlag2, Runnable runnable) {
        float cardMatrixFactor = villagerTraderFlag && villagerTraderFlag2 ? buttonMin.getMin(villagerTraderText, villagerTraderValue, villagerTraderValue2, cubeSchematicValue, 16.0f) : 0.0f;
        boolean translatePush = MatrixStackUtilsRelease.canTranslatePush(context, villagerTraderValue + cubeSchematicValue / 2.0f, villagerTraderValue2 + 8.0f, buttonMin.getMin(villagerTraderText, 0.05f), 0.0f);
        try {
            float villagerTraderLimit;
            MatrixStackUtilsRelease.render(context, villagerTraderValue, villagerTraderValue2, cubeSchematicValue, 16.0f, cardMatrixFactor, 0.0f);
            int villagerTraderValue5 = villagerTraderFlag2 ? MatrixStackUtilsRelease.getReleaseRight(cardMatrixFactor, 0.0f) : -11117467;
            String formatTextsAmounts = this.formatTextsAmounts(villagerTraderText3, cubeSchematicValue - 8.0f, 0.82f);
            float villagerTraderValue6 = MatrixStackUtilsRelease.getAmount(formatTextsAmounts, 0.82f);
            float f = villagerTraderLimit = identifierText == null ? 0.0f : 12.0f;
            if (villagerTraderLimit + villagerTraderValue6 > cubeSchematicValue - 10.0f) {
                villagerTraderLimit = 0.0f;
            }
            float matrixStackValue = MatrixStackUtilsAmount.getAmount(villagerTraderValue + (cubeSchematicValue - villagerTraderLimit - villagerTraderValue6) / 2.0f);
            if (villagerTraderLimit > 0.0f) {
                MatrixStackUtilsRelease.handle(IcoGenUtils.getIdentifier(identifierText), matrixStackValue, MatrixStackUtilsAmount.getAmount(villagerTraderValue2 + 4.0f), 8.0f, villagerTraderValue5);
            }
            MatrixStackUtilsRelease.handle(formatTextsAmounts, matrixStackValue + villagerTraderLimit, villagerTraderValue2, 16.0f, 0.82f, villagerTraderValue5);
        } finally {
            MatrixStackUtilsRelease.renderPopMatrices(context, translatePush);
        }
        if (villagerTraderFlag && villagerTraderFlag2) {
            buttonMin.handle(villagerTraderText, villagerTraderValue, villagerTraderValue2, cubeSchematicValue, 16.0f, runnable);
        }
    }

    @Override
    public void handleMatrixParse(ButtonMin buttonMin, double matrixParseValue, double minmaxValue, double matrixParseValue3, double matrixParseValue4, int button) {
        if (this.settingsBackFlag && this.matrixStackHelper != null) {
            this.matrixStackHelper.handleForDoubleInt(matrixParseValue, minmaxValue, button);
        }
    }

    @Override
    public boolean canMaxAmount(ScannedSkipped scannedSkipped, double villagerTraderValue, double villagerTraderValue2, double villagerTraderValue3) {
        this.scrollOffset = Math.max(0.0f, Math.min(Math.max(0.0f, this.skippedLimAmount - this.viewportHeight), this.scrollOffset - (float)villagerTraderValue3 * 24.0f));
        return true;
    }

    @Override
    protected Screen getJoinFlag() {
        return this.joinWorldFlag ? null : this.currentScreen;
    }

    @Override
    public float getAmount() {
        return 360.0f;
    }

    private static void handle(float villagerTraderValue, float minusPlus, String villagerTraderText, float cardMatrixFactor) {
        MatrixStackUtilsRelease.handle(villagerTraderText, villagerTraderValue, minusPlus, 20.0f, 0.82f, CardMatrixUtils.getValue(-5854026, -920587, cardMatrixFactor));
    }

    private Map<String, List<ConfigSetting>> getGeneralOverlay() {
        LinkedHashMap<String, List<ConfigSetting>> linkedHashMap = new LinkedHashMap<String, List<ConfigSetting>>();
        linkedHashMap.put(GENERAL, new ArrayList());
        for (ConfigSetting autoEspBase : this.villagerTradeBot.getSettings()) {
            if (autoEspBase.isHiddenFromList() || OVERLAY_STATUS_SET.contains(autoEspBase.getSettingName())) continue;
            String generalOverlayText = autoEspBase.getGroupName();
            ((List)linkedHashMap.computeIfAbsent(generalOverlayText == null ? GENERAL : generalOverlayText, obj -> new ArrayList())).add(autoEspBase);
        }
        linkedHashMap.values().removeIf(obj2 -> ((List)obj2).isEmpty());
        return linkedHashMap;
    }

    private float getDropTrading(DrawContext context, float dropTradingValue, float villagerTraderBound, float skippedLimValue) {
        float dropTradingValue4 = VillagerTrader.getAmount(context, dropTradingValue, villagerTraderBound, skippedLimValue, "Storage");
        boolean dropTradingFlag = this.villagerTradeBot.isEnabled();
        boolean dropTradingFlag2 = false;
        float dropTrading = dropTradingValue4;
        for (int i = 0; i < tradingChangeOutputsEmeraldsTypes.length; ++i) {
            List<RoleDimension> traderVillager = this.villagerTradeBot.getStoragesForRole(tradingChangeOutputsEmeraldsTypes[i]);
            if (tradingChangeOutputsEmeraldsTypes[i] == RoleDimension.Role.DROP && !traderVillager.isEmpty()) {
                dropTradingFlag2 = true;
            }
            this.renderMarkTrading(context, i, traderVillager, dropTradingValue, dropTrading, villagerTraderBound, dropTradingFlag);
            dropTrading += 20.0f;
        }
        if (this.booleanBase != null) {
            String dropTradingText = dropTradingFlag2 ? "Drop items at the spot" : "Throw bought items away";
            this.render(context, "side:drop", "side:drop:on", dropTradingValue, dropTrading, villagerTraderBound, dropTradingText, this.booleanBase, this.dropSideAction);
            dropTrading += 20.0f;
        }
        if (dropTradingFlag) {
            MatrixStackUtilsRelease.handle(this.formatTextsAmounts(STOP_TRADING_CHANGE, villagerTraderBound, 0.82f), dropTradingValue, dropTrading, 13.0f, 0.82f, -11117467);
            dropTrading += 13.0f;
        }
        return dropTrading;
    }

    @Override
    public void renderCubeSchematic(DrawContext context, ButtonMin buttonMin) {
        if (this.settingsBackFlag) {
            if (this.matrixStackHelper != null) {
                this.matrixStackHelper.renderAmountCube(context, buttonMin);
            }
        } else if (this.clericBottlesItems != null) {
            this.renderCubeAmountClericBottlesItems(context, buttonMin);
        } else {
            float cubeSchematic3;
            boolean cubeSchematicFlag;
            float cubeSchematicValue = buttonMin.cubeSchematicAmount2Cube < 180.0f ? 10.0f : 14.0f;
            float cubeSchematicValue2 = MatrixStackUtilsAmount.getAmount(this.schematicScroller.getDisplayedScroll());
            boolean bl = cubeSchematicFlag = !this.previewRail.getNonMaxFlag().isAmount();
            if (this.villagerTradeBot.getTargets().isEmpty()) {
                cubeSchematic3 = this.getCubeSchematic(context, buttonMin, cubeSchematicValue, cubeSchematicValue2, cubeSchematicFlag);
            } else {
                VillagerTradeRule botVillager = this.getBotVillager(buttonMin.selectedIndex);
                float f = cubeSchematic3 = botVillager == null ? buttonMin.cubeSchematicAmount + cubeSchematicValue - cubeSchematicValue2 : this.getVillagersSold(context, buttonMin, botVillager, buttonMin.selectedIndex, cubeSchematicValue, buttonMin.cubeSchematicAmount + cubeSchematicValue - cubeSchematicValue2);
            }
            if (cubeSchematicFlag) {
                cubeSchematic3 = this.getCubeMin(context, buttonMin, cubeSchematicValue, cubeSchematic3);
            }
            if (buttonMin.guidePackageFlag) {
                this.schematicScroller.handleMaxAmount(cubeSchematic3 + cubeSchematicValue2 + cubeSchematicValue - buttonMin.cubeSchematicAmount, buttonMin.cubeSchematicAmount3Cube);
            }
        }
    }

    @Override
    public void handleMatrixStack(ButtonMin buttonMin, double matrixStackValue, double mouseReleasedValue, int button) {
        if (this.settingsBackFlag && this.matrixStackHelper != null) {
            this.matrixStackHelper.handle(matrixStackValue, mouseReleasedValue, button);
        }
    }

    private void handleTradeTrading(int tradeTradingValue) {
        int tradeTradingLimit = this.previewRail.getFadeValue();
        if (tradeTradingLimit >= 0) {
            this.tradingTradeValue = -1;
            int tradesTrade = this.villagerTradeBot.moveTarget(tradeTradingLimit, tradeTradingValue);
            if (tradesTrade != tradeTradingLimit) {
                this.previewRail.handleCrossfadeFlag(tradesTrade, false);
            }
        }
    }

    private void renderTradedRelease(DrawContext context, float tradedReleaseValue, float tradedReleaseValue2, float tradedReleaseValue3, int logoProfileCounter, String tradedReleaseText, String villagerTraderText, boolean tradedReleaseFlag) {
        float kothLicenseLimit = 9.0f;
        float tradedReleaseValue6 = tradedReleaseValue + kothLicenseLimit;
        float tradedReleaseValue7 = tradedReleaseValue2 + kothLicenseLimit;
        int n7 = tradedReleaseFlag ? tradedRunValue : MatrixStackUtilsRelease.getValue(MatrixEspUtils.releaseRightValue, 0.85f);
        MatrixPeekUtilsRender.renderMatrixPeek(context, tradedReleaseValue6 - kothLicenseLimit, tradedReleaseValue7 - kothLicenseLimit, kothLicenseLimit * 2.0f, kothLicenseLimit * 2.0f, kothLicenseLimit, MatrixStackUtilsRelease.getValue(tradedReleaseFlag ? -8393375 : MatrixEspUtils.releaseRightValue, 0.12f));
        MatrixPeekUtilsRender.renderMatrixPeek(context, tradedReleaseValue6 - kothLicenseLimit, tradedReleaseValue7 - kothLicenseLimit, kothLicenseLimit * 2.0f, kothLicenseLimit * 2.0f, kothLicenseLimit, MatrixPeekUtilsRender.getAmount() * 1.5f, n7);
        String matrixStackText = Integer.toString(logoProfileCounter);
        float tradedReleaseValue9 = MatrixStackUtilsRelease.getAmount(matrixStackText, 0.82f);
        MatrixStackUtilsRelease.handle(matrixStackText, MatrixStackUtilsAmount.getAmount(tradedReleaseValue6 - tradedReleaseValue9 / 2.0f), tradedReleaseValue7 - kothLicenseLimit, kothLicenseLimit * 2.0f, 0.82f, tradedReleaseFlag ? tradedRunValue : -920587);
        float matrixStackValue = tradedReleaseValue + kothLicenseLimit * 2.0f + 10.0f;
        float villagerTraderBound = tradedReleaseValue3 - (matrixStackValue - tradedReleaseValue);
        MatrixStackUtilsRelease.handle(this.formatTextsAmounts(tradedReleaseText, villagerTraderBound, 0.95f), matrixStackValue, tradedReleaseValue2, 11.0f, 0.95f, -920587);
        String[] texts = this.getTexts(villagerTraderText, villagerTraderBound, 4, 0.82f);
        for (int i = 0; i < texts.length; ++i) {
            MatrixStackUtilsRelease.handle(texts[i], matrixStackValue, tradedReleaseValue2 + 11.0f + (float)i * 9.5f, 10.0f, 0.82f, -7630437);
        }
    }

    public static String getAppend(String appendText) {
        VillagerTradeBot villagerTradeBot2;
        VillagerTradeBot villagerTradeBot;
        MinecraftClient instance = MinecraftClient.getInstance();
        String appendText2 = appendText == null ? "" : appendText.trim().toLowerCase(Locale.ROOT);
        Module module = ModuleRegistry.getModule(VillagerTradeBot.class);
        VillagerTradeBot villagerTradeBot3 = villagerTradeBot = module instanceof VillagerTradeBot ? (villagerTradeBot2 = (VillagerTradeBot)module) : null;
        if (villagerTradeBot == null) {
            return "trader: module missing";
        }
        if (appendText2.equals("open")) {
            VillagerTrader.handleScreenInstance(villagerTradeBot);
            return "trader: opened";
        }
        if (appendText2.equals("demo")) {
            VillagerTrader.handleScreenInstance(villagerTradeBot, VillagerTrader.getEmeraldUnbreaking(), "Librarian", 4);
            return "trader: demo offers opened";
        }
        if (appendText2.startsWith("demo cleric")) {
            int appendValue = 5;
            try {
                if (appendText2.length() > 11) {
                    appendValue = Math.max(1, Math.min(5, Integer.parseInt(appendText2.substring(11).trim())));
                }
            } catch (NumberFormatException numberFormatException) {
                // empty catch block
            }
            VillagerTrader.handleScreenInstance(villagerTradeBot, VillagerTrader.getEmeraldBottle(appendValue), "Cleric", appendValue);
            return "trader: cleric demo (level " + appendValue + ") opened";
        }
        Screen appendValue = instance.currentScreen;
        if (appendValue instanceof VillagerTrader) {
            VillagerTrader villagerTrader = (VillagerTrader)appendValue;
            String[] split = appendText2.split("\\s+");
            try {
                String appendText3;
                switch (appendText3 = split[0]) {
                    case "settings": {
                        villagerTrader.updateMatrixStackClericBottlesItems();
                        break;
                    }
                    case "back": {
                        villagerTrader.updateMatrixStack();
                        break;
                    }
                    case "add": {
                        villagerTrader.updateTradeJoin();
                        break;
                    }
                    case "start": {
                        villagerTrader.updateTradeBot();
                        break;
                    }
                    case "stop": {
                        villagerTrader.updateBotVillager();
                        break;
                    }
                    case "cancel": {
                        villagerTrader.updateBottlesCleric();
                        break;
                    }
                    case "pick": {
                        villagerTrader.handleClericBottles(Integer.parseInt(split[1]));
                        break;
                    }
                    case "sel": {
                        villagerTrader.previewRail.handleCrossfadeFlag(Integer.parseInt(split[1]), true);
                        break;
                    }
                    case "mark": {
                        villagerTrader.handleTradingChangeForInt(Integer.parseInt(split[1]));
                        break;
                    }
                    case "clear": {
                        villagerTrader.handleTradingChange(Integer.parseInt(split[1]));
                        break;
                    }
                    case "up": {
                        villagerTrader.handleTradeTrading(-1);
                        break;
                    }
                    case "down": {
                        villagerTrader.handleTradeTrading(1);
                        break;
                    }
                    case "remove": {
                        villagerTrader.updateTradeTrading();
                        break;
                    }
                    case "price": {
                        villagerTrader.handleEmeraldCost(Integer.parseInt(split[1]));
                        break;
                    }
                    case "xp": {
                        villagerTrader.updateBottlesTrade();
                        break;
                    }
                    case "stopafter": {
                        villagerTrader.handleTargetAmount(Integer.parseInt(split[1]));
                        break;
                    }
                    default: {
                        return "trader: unknown " + appendText;
                    }
                }
            } catch (RuntimeException e2) {
                return "trader: bad args " + appendText;
            }
            return "trader: " + appendText2 + " -> state=" + String.valueOf((Object)villagerTrader.tradesRunningType) + " settingsMode=" + villagerTrader.settingsBackFlag + " picking=" + (villagerTrader.clericBottlesItems != null) + " trades=" + villagerTradeBot.getTargets().size() + " selected=" + villagerTrader.previewRail.getFadeValue();
        }
        return "trader: not open";
    }

    private void updateTradeJoin() {
        if (this.villagerTradeBot.isEnabled()) {
            this.handleTraderVillager("Stop trading first, then add the trade", false);
        } else if (!this.villagerTradeBot.beginTradePick()) {
            this.handleTraderVillager("Join a world first", false);
        } else {
            this.joinWorldFlag = true;
            this.updateRailPreview();
        }
    }

    private VillagerTradeRule getBotVillager(int index) {
        List<VillagerTradeRule> unmodifiableList = this.villagerTradeBot.getTargets();
        return index >= 0 && index < unmodifiableList.size() ? unmodifiableList.get(index) : null;
    }

    private float getChevronEarlier(DrawContext context, ButtonMin buttonMin, boolean chevronEarlierFlag, float chevronEarlierValue, float matrixStackValue, float villagerTraderBound, int chevronEarlierLimit) {
        boolean chevronEarlierFlag3;
        float chevronEarlierBound = 62.0f;
        float chevronEarlierValue4 = chevronEarlierValue + 62.0f + 4.0f;
        float chevronEarlierValue5 = chevronEarlierValue + villagerTraderBound - 70.0f;
        float cubeSchematicValue = 70.0f;
        float matrixStackValue2 = matrixStackValue;
        boolean chevronEarlierFlag2 = true;
        if (villagerTraderBound < 206.0f) {
            float chevronEarlierLimit2 = (villagerTraderBound - 8.0f) / 3.0f;
            if (chevronEarlierLimit2 >= 40.0f) {
                cubeSchematicValue = chevronEarlierLimit2;
                chevronEarlierBound = chevronEarlierLimit2;
                chevronEarlierValue4 = chevronEarlierValue + chevronEarlierLimit2 + 4.0f;
                chevronEarlierValue5 = chevronEarlierValue4 + chevronEarlierLimit2 + 4.0f;
            } else {
                chevronEarlierBound = (villagerTraderBound - 4.0f) / 2.0f;
                chevronEarlierValue4 = chevronEarlierValue + chevronEarlierBound + 4.0f;
                chevronEarlierValue5 = chevronEarlierValue;
                cubeSchematicValue = villagerTraderBound;
                matrixStackValue2 = matrixStackValue + 16.0f + 4.0f;
            }
            chevronEarlierFlag2 = 12.0f + this.getEarlierLater() <= Math.min(chevronEarlierBound, cubeSchematicValue) - 10.0f;
        }
        int unmodifiablelistSize = this.villagerTradeBot.getTargets().size();
        this.render(context, buttonMin, chevronEarlierFlag, "ed:up", chevronEarlierValue, matrixStackValue, chevronEarlierBound, chevronEarlierFlag2 ? "chevron-up" : null, "Earlier", chevronEarlierLimit > 0, this.chevronEarlierAction);
        this.render(context, buttonMin, chevronEarlierFlag, "ed:down", chevronEarlierValue4, matrixStackValue, chevronEarlierBound, chevronEarlierFlag2 ? "chevron-down" : null, "Later", chevronEarlierLimit < unmodifiablelistSize - 1, this.laterDownAction);
        boolean bl = chevronEarlierFlag3 = this.tradingTradeValue == chevronEarlierLimit;
        if (chevronEarlierFlag3) {
            MatrixPeekUtilsRender.renderMatrixPeek(context, chevronEarlierValue5 - 1.0f, matrixStackValue2 - 1.0f, cubeSchematicValue + 2.0f, 18.0f, 6.0f, MatrixStackUtilsRelease.getValue(-1750963, 0.16f));
        }
        this.render(context, buttonMin, chevronEarlierFlag, "ed:remove", chevronEarlierValue5, matrixStackValue2, cubeSchematicValue, chevronEarlierFlag2 ? "x" : null, chevronEarlierFlag3 ? "Confirm" : "Remove", true, this.confirmAction);
        return matrixStackValue2 + 16.0f;
    }

    private void handleTargetAmount(int targetLimit) {
        VillagerTradeRule enchantJson = this.getEnchantJson();
        if (enchantJson != null) {
            int[] chestMax = VillagerTrader.getChestMax(enchantJson);
            int index = 0;
            for (int i = 0; i < chestMax.length; ++i) {
                if (chestMax[i] > enchantJson.targetAmount) continue;
                index = i;
            }
            int max2 = Math.max(0, Math.min(chestMax.length - 1, index + (targetLimit > 0 ? 1 : -1)));
            if (targetLimit < 0 && chestMax[index] < enchantJson.targetAmount) {
                max2 = index;
            }
            enchantJson.targetAmount = chestMax[max2];
            this.villagerTradeBot.clearPause(enchantJson);
        }
    }

    @Override
    public float getSchematicMaterialsAmount() {
        return 600.0f;
    }

    @Override
    public boolean isClericLimits() {
        return this.settingsBackFlag || this.clericBottlesItems != null;
    }

    private static void handle(BooleanSetting booleanBase) {
        if (booleanBase != null) {
            booleanBase.handle(!booleanBase.isEnabled());
        }
    }

    private void renderGuideMaster(DrawContext context, ButtonMin buttonMin, float guideMasterValue, float matrixStackValue, float cubeSchematicValue) {
        boolean guidePackageFlag = buttonMin.guidePackageFlag;
        float matrixStackLimit = guidePackageFlag ? buttonMin.getMin("guide:xp", guideMasterValue, matrixStackValue, cubeSchematicValue, 30.0f) : 0.0f;
        MatrixStackUtilsRelease.render(context, guideMasterValue, matrixStackValue, cubeSchematicValue, 30.0f, 0, matrixStackLimit);
        VillagerTrader.renderMatrixPop(context, this.itemStack, guideMasterValue + 8.0f, matrixStackValue + 7.0f, 1.0f);
        String guideMasterText = "Add";
        float materialFactor = MatrixStackUtilsRelease.getAmount(guideMasterText, 0.82f) + 14.0f;
        float releaseRightValue = guideMasterValue + cubeSchematicValue - 8.0f - materialFactor;
        float amountMax = MatrixStackUtilsAmount.getAmount(matrixStackValue + 7.0f);
        MatrixStackUtilsRelease.renderReleaseRight(context, releaseRightValue, amountMax, materialFactor, 16.0f, matrixStackLimit);
        MatrixStackUtilsRelease.handle(guideMasterText, MatrixStackUtilsAmount.getAmount(releaseRightValue + 7.0f), amountMax, 16.0f, 0.82f, MatrixStackUtilsAmount.getReleaseRight());
        float guideMasterValue8 = guideMasterValue + 32.0f;
        float villagerTraderBound = Math.max(0.0f, releaseRightValue - 8.0f - guideMasterValue8);
        int guideMasterValue10 = CardMatrixUtils.getValue(-920587, -1, 0.2 * (double)matrixStackLimit);
        MatrixStackUtilsRelease.handle(this.formatTextsAmounts(XP_BOTTLES_LABEL, villagerTraderBound, 0.95f), guideMasterValue8, matrixStackValue + 4.0f, 11.0f, 0.95f, guideMasterValue10);
        MatrixStackUtilsRelease.handle(this.formatTextsAmounts(MASTER_CLERICS_EMERALDS, villagerTraderBound, 0.82f), guideMasterValue8, matrixStackValue + 15.0f, 10.0f, 0.82f, -7630437);
        if (guidePackageFlag) {
            buttonMin.handle("guide:xp", guideMasterValue, matrixStackValue, cubeSchematicValue, 30.0f, this.xp);
        }
    }

    @Override
    protected void updateMatrixStack3() {
        super.updateMatrixStack3();
        if (this.matrixStackHelper != null) {
            this.matrixStackHelper.updateGlfwListening();
        }
    }

    public static void handleScreenInstance(VillagerTradeBot villagerTradeBot) {
        if (villagerTradeBot != null) {
            MinecraftClient instance = MinecraftClient.getInstance();
            instance.setScreen((Screen)new VillagerTrader(instance.currentScreen, villagerTradeBot, null, "", 0));
        }
    }

    @Override
    public boolean isFlag() {
        return true;
    }

    @Override
    public float getMax() {
        this.updateMaxAuto();
        return this.villagerTraderAmount;
    }

    private void handleMinButton(String buttonText, float buttonValue, float matrixStackValue, float cubeSchematicValue, float materialFactor, Runnable runnable) {
        if (this.skippedLimActive) {
            if (this.buttonScannedSkipped != null) {
                this.buttonScannedSkipped.handle(buttonText, buttonValue, matrixStackValue, cubeSchematicValue, materialFactor, runnable);
            } else {
                this.buttonMin.handle(buttonText, buttonValue, matrixStackValue, cubeSchematicValue, materialFactor, runnable);
            }
        }
    }

    private float getMinButton(String buttonText, float buttonValue, float sideBuilding, float cubeSchematicValue, float materialFactor) {
        if (!this.skippedLimActive) {
            return 0.0f;
        }
        return this.buttonScannedSkipped != null ? this.buttonScannedSkipped.getMin(buttonText, buttonValue, sideBuilding, cubeSchematicValue, materialFactor) : this.buttonMin.getMin(buttonText, buttonValue, sideBuilding, cubeSchematicValue, materialFactor);
    }

    @Override
    public void renderThumbsInspects(DrawContext context, int thumbsInspectsValue, float thumbsInspectsValue2, float thumbsInspectsValue3, float thumbsInspectsValue4) {
        VillagerTradeRule botVillager = this.getBotVillager(thumbsInspectsValue);
        if (botVillager != null) {
            VillagerTrader.renderMatrixPop(context, this.getEnchantLevel(botVillager), thumbsInspectsValue2 + (thumbsInspectsValue4 - 16.0f) / 2.0f, thumbsInspectsValue3 + (thumbsInspectsValue4 - 16.0f) / 2.0f, 1.0f);
        }
    }

    public static void handleScreenInstance(VillagerTradeBot villagerTradeBot, List<OfferTrade> list, String screenText, int screenValue) {
        if (villagerTradeBot != null) {
            MinecraftClient instance = MinecraftClient.getInstance();
            instance.setScreen((Screen)new VillagerTrader(instance.currentScreen, villagerTradeBot, list == null ? List.of() : list, screenText, screenValue));
        }
    }

    private float getMinusPlus(DrawContext context, ButtonMin buttonMin, boolean minusPlusFlag, String minusPlusText, String buttonText, float minusPlusValue, float matrixStackValue, float villagerTraderBound, float minusPlusValue4, boolean villagersSoldFlag, String villagerTraderText, String villagersSoldText, IntConsumer intConsumer, IntConsumer intConsumer2) {
        float cardMatrixFactor;
        float minusPlus;
        float minusPlusValue6;
        float buttonValue;
        if (villagersSoldFlag) {
            buttonValue = matrixStackValue;
            minusPlusValue6 = MatrixStackUtilsAmount.getAmount(minusPlusValue + 13.0f);
            minusPlus = minusPlusValue6 + 16.0f + 4.0f;
        } else {
            buttonValue = matrixStackValue + villagerTraderBound - minusPlusValue4;
            minusPlusValue6 = MatrixStackUtilsAmount.getAmount(minusPlusValue + 2.0f);
            minusPlus = minusPlusValue + 20.0f;
        }
        float f = cardMatrixFactor = minusPlusFlag ? buttonMin.getMin(minusPlusText, buttonValue, minusPlusValue6, minusPlusValue4, 16.0f) : 0.0f;
        if (villagersSoldFlag) {
            MatrixStackUtilsRelease.handle(this.formatTextsAmounts(villagerTraderText, villagerTraderBound, 0.82f), matrixStackValue, minusPlusValue, 13.0f, 0.82f, -5854026);
        } else {
            VillagerTrader.handle(matrixStackValue, minusPlusValue, this.formatTextsAmounts(villagerTraderText, villagerTraderBound - minusPlusValue4 - 8.0f, 0.82f), 0.0f);
        }
        MatrixStackUtilsRelease.render(context, buttonValue, minusPlusValue6, minusPlusValue4, 16.0f, cardMatrixFactor, 0.0f);
        float peekPositionFactor = 7.0f;
        int minusPlusValue9 = CardMatrixUtils.getValue(-7630437, -920587, cardMatrixFactor);
        MatrixStackUtilsRelease.handle(IcoGenUtils.getIdentifier("minus"), MatrixStackUtilsAmount.getAmount(buttonValue + 6.0f), MatrixStackUtilsAmount.getAmount(minusPlusValue6 + (16.0f - peekPositionFactor) / 2.0f), peekPositionFactor, minusPlusValue9);
        MatrixStackUtilsRelease.handle(IcoGenUtils.getIdentifier("plus"), MatrixStackUtilsAmount.getAmount(buttonValue + minusPlusValue4 - 6.0f - peekPositionFactor), MatrixStackUtilsAmount.getAmount(minusPlusValue6 + (16.0f - peekPositionFactor) / 2.0f), peekPositionFactor, minusPlusValue9);
        String formatTextsAmounts = this.formatTextsAmounts(villagersSoldText, minusPlusValue4 - (6.0f + peekPositionFactor + 3.0f) * 2.0f, 0.82f);
        float minusPlusValue10 = MatrixStackUtilsRelease.getAmount(formatTextsAmounts, 0.82f);
        int minusPlusValue11 = CardMatrixUtils.getValue(-920587, CardMatrixUtils.getValue(MatrixEspUtils.releaseRightValue, -1, 0.22), cardMatrixFactor);
        MatrixStackUtilsRelease.handle(formatTextsAmounts, MatrixStackUtilsAmount.getAmount(buttonValue + (minusPlusValue4 - minusPlusValue10) / 2.0f), minusPlusValue6, 16.0f, 0.82f, minusPlusValue11);
        if (!minusPlusFlag) {
            return minusPlus;
        }
        float cubeSchematicValue = minusPlusValue4 / 2.0f;
        buttonMin.handle(minusPlusText, buttonValue + cubeSchematicValue, minusPlusValue6, cubeSchematicValue, 16.0f, intConsumer);
        buttonMin.handle(buttonText, buttonValue, minusPlusValue6, cubeSchematicValue, 16.0f, intConsumer2);
        return minusPlus;
    }

    private void handleTradingChange(int parseInt) {
        if (parseInt >= 0 && parseInt < tradingChangeOutputsEmeraldsTypes.length) {
            if (this.villagerTradeBot.isEnabled()) {
                this.handleTraderVillager("Stop trading to change your chests", false);
            } else {
                long timeMillis = System.currentTimeMillis();
                if (this.parseInt == parseInt && timeMillis - this.timeMillis <= 2500L) {
                    this.parseInt = -1;
                    int traderVillager = this.villagerTradeBot.removeStorages(tradingChangeOutputsEmeraldsTypes[parseInt]);
                    this.handleTraderVillager((String)(traderVillager == 0 ? "Nothing to clear" : "Cleared the " + sideMarkTexts[parseInt].toLowerCase(Locale.ROOT) + (traderVillager > 1 ? "s" : "")), traderVillager > 0);
                } else {
                    this.parseInt = parseInt;
                    this.timeMillis = timeMillis;
                }
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void render(DrawContext context, String villagerTraderText, float villagerTraderValue, float sideBuilding, float cubeSchematicValue, String matrixStackText, boolean villagerTraderFlag, boolean villagerTraderFlag2, Runnable runnable) {
        float cardMatrixFactor = villagerTraderFlag ? this.getMinButton(villagerTraderText, villagerTraderValue, sideBuilding, cubeSchematicValue, 16.0f) : 0.0f;
        boolean translatePush = MatrixStackUtilsRelease.canTranslatePush(context, villagerTraderValue + cubeSchematicValue / 2.0f, sideBuilding + 8.0f, this.previewRail.getButtonMinButton().getAmount(villagerTraderText, 0.05f), 0.0f);
        try {
            MatrixStackUtilsRelease.render(context, villagerTraderValue, sideBuilding, cubeSchematicValue, 16.0f, cardMatrixFactor, villagerTraderFlag2 && villagerTraderFlag ? 0.55f : 0.0f);
            int matrixStackValue = villagerTraderFlag ? MatrixStackUtilsRelease.getReleaseRight(cardMatrixFactor, villagerTraderFlag2 ? 0.55f : 0.0f) : -11117467;
            float villagerTraderValue6 = MatrixStackUtilsRelease.getAmount(matrixStackText, 0.82f);
            MatrixStackUtilsRelease.handle(matrixStackText, MatrixStackUtilsAmount.getAmount(villagerTraderValue + (cubeSchematicValue - villagerTraderValue6) / 2.0f), sideBuilding, 16.0f, 0.82f, matrixStackValue);
        } finally {
            MatrixStackUtilsRelease.renderPopMatrices(context, translatePush);
        }
        if (villagerTraderFlag) {
            this.handleMinButton(villagerTraderText, villagerTraderValue, sideBuilding, cubeSchematicValue, 16.0f, runnable);
        }
    }

    @Override
    public void renderCubeAmount(DrawContext context, ButtonMin buttonMin) {
        if (!this.settingsBackFlag && this.clericBottlesItems == null) {
            MatrixStackUtilsRelease.render(context, buttonMin.cubeKnifeAmount + buttonMin.cubeSchematicAmount2Cube - 5.0f, buttonMin.cubeSchematicAmount + 4.0f, buttonMin.cubeSchematicAmount3Cube - 8.0f, this.schematicScroller);
        }
    }

    private float getEarlierLater() {
        if (this.earlierLaterAmount < 0.0f) {
            this.earlierLaterAmount = Math.max(Math.max(MatrixStackUtilsRelease.getAmount("Earlier", 0.82f), MatrixStackUtilsRelease.getAmount("Later", 0.82f)), Math.max(MatrixStackUtilsRelease.getAmount("Remove", 0.82f), MatrixStackUtilsRelease.getAmount("Confirm", 0.82f)));
        }
        return this.earlierLaterAmount;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public void renderSkippedLim(DrawContext context, ScannedSkipped min) {
        float sideLabels2;
        this.viewportHeight = min.skippedLimAmount;
        float max = Math.max(0.0f, this.skippedLimAmount - min.skippedLimAmount);
        if (this.scrollOffset > max) {
            this.scrollOffset = max;
        }
        float skippedLimValue = min.skippedScannedAmount - MatrixStackUtilsAmount.getAmount(this.thumbsAmount);
        this.buttonScannedSkipped = min;
        this.buttonMin = null;
        this.skippedLimActive = true;
        MatrixStackUtilsRelease.renderScissorEnable(context, min.sideBuildingAmount - 2.0f, min.skippedScannedAmount, min.sideWalkAmount + 4.0f, min.skippedLimAmount);
        try {
            float tradeBot = this.getTradeBot(context, min.sideBuildingAmount, min.sideWalkAmount, skippedLimValue);
            float dropTrading = this.getDropTrading(context, min.sideBuildingAmount, min.sideWalkAmount, tradeBot + 12.0f);
            sideLabels2 = this.getSideLabels(context, min.sideBuildingAmount, min.sideWalkAmount, dropTrading + 12.0f);
        } finally {
            context.disableScissor();
        }
        this.skippedLimAmount = sideLabels2 + MatrixStackUtilsAmount.getAmount(this.thumbsAmount) - min.skippedScannedAmount;
    }

    @Override
    public String formatTextsInspects(int inspectsValue) {
        VillagerTradeRule botVillager = this.getBotVillager(inspectsValue);
        return botVillager == null ? "" : botVillager.formatTargetName();
    }

    private boolean isClericBottles() {
        if (this.clericBottlesItems != null && "Cleric".equals(this.tradeClericText)) {
            for (OfferTrade offerTrade : this.clericBottlesItems) {
                if (!IngotBallUtils.canExperienceBottle(offerTrade.emeraldStackItem)) continue;
                return false;
            }
            return true;
        }
        return false;
    }

    private static List<OfferTrade> getEmeraldUnbreaking() {
        ArrayList<OfferTrade> arrayList = new ArrayList<OfferTrade>();
        ArrayList<TradeOffer> arrayList2 = new ArrayList<TradeOffer>();
        arrayList2.add(new TradeOffer(new TradedItem((ItemConvertible)Items.PAPER, 24), new ItemStack((ItemConvertible)Items.EMERALD), 16, 2, 0.05f));
        arrayList2.add(new TradeOffer(new TradedItem((ItemConvertible)Items.EMERALD, 9), new ItemStack((ItemConvertible)Items.BOOKSHELF), 12, 1, 0.05f));
        arrayList2.add(new TradeOffer(new TradedItem((ItemConvertible)Items.EMERALD, 14), Optional.of(new TradedItem((ItemConvertible)Items.BOOK, 1)), VillagerTrader.getBookEnchanted("Mending", 1), 12, 5, 0.2f));
        arrayList2.add(new TradeOffer(new TradedItem((ItemConvertible)Items.EMERALD, 11), Optional.of(new TradedItem((ItemConvertible)Items.BOOK, 1)), VillagerTrader.getBookEnchanted("Unbreaking", 3), 12, 12, 10, 0.2f));
        arrayList2.add(new TradeOffer(new TradedItem((ItemConvertible)Items.EMERALD, 1), new ItemStack((ItemConvertible)Items.LANTERN), 12, 5, 0.05f));
        arrayList2.add(new TradeOffer(new TradedItem((ItemConvertible)Items.BOOK, 4), new ItemStack((ItemConvertible)Items.EMERALD), 12, 10, 0.05f));
        for (int i = 0; i < arrayList2.size(); ++i) {
            arrayList.add(OfferTrade.getDisplayedUses((TradeOffer)arrayList2.get(i), i));
        }
        return arrayList;
    }

    @Override
    public String formatSchematicsText() {
        if (this.settingsBackFlag) {
            return "More settings  \u00b7  villagers, emeralds, walking and timing";
        }
        String text = this.clericBottlesItems != null ? "o|" + this.tradeClericText + "|" + this.tradeVillagerValue : (this.tradesRunningType == State.RUNNING ? "r|" + this.villagerTradeBot.getCachedStatusText() : String.valueOf((Object)this.tradesRunningType) + "|" + this.villagerTradeBot.getTargets().size() + "|" + this.villagerTradeBot.getEmeraldCount());
        if (!text.equals(this.schematicsText)) {
            this.schematicsText = text;
            if (this.clericBottlesItems != null) {
                boolean schematicsFlag = this.tradeClericText.isEmpty() || "Any".equals(this.tradeClericText);
                String schematicsText = this.tradeVillagerValue > 0 && this.tradeVillagerValue < villagerAutoTexts.length ? villagerAutoTexts[this.tradeVillagerValue] : "";
                this.append = schematicsFlag ? "Pick a trade from this villager" : "Pick a trade from this " + schematicsText + this.tradeClericText;
            } else {
                int unmodifiablelistSize;
                this.append = this.tradesRunningType == State.RUNNING ? this.villagerTradeBot.getCachedStatusText() : (this.tradesRunningType == State.NO_TRADES ? "Add a trade, mark your chests, then press Start" : (unmodifiablelistSize = this.villagerTradeBot.getTargets().size()) + (unmodifiablelistSize == 1 ? " trade" : " trades") + "  \u00b7  " + this.villagerTradeBot.getEmeraldCount() + " emeralds on you");
            }
        }
        return this.append;
    }

    private String[] getTexts(String villagerTraderText, float villagerTraderLimit, int villagerTraderValue, float villagerTraderDivisor) {
        if (villagerTraderText != null && !villagerTraderText.isEmpty()) {
            String botCrystalText = villagerTraderText + "\u0000" + Math.round(villagerTraderLimit) + ":" + villagerTraderValue + ":" + villagerTraderDivisor;
            String[] texts = this.villagerTraderStringArrayMap.get(botCrystalText);
            if (texts != null) {
                return texts;
            }
            if (this.villagerTraderStringArrayMap.size() > 96) {
                this.villagerTraderStringArrayMap.clear();
            }
            ArrayList<String> arrayList = new ArrayList<String>();
            String[] split = villagerTraderText.split(" ");
            StringBuilder stringBuilder = new StringBuilder();
            int index = 0;
            while (index < split.length) {
                String matrixStackText;
                String villagerTraderText3 = split[index];
                String string = matrixStackText = stringBuilder.length() == 0 ? villagerTraderText3 : String.valueOf(stringBuilder) + " " + villagerTraderText3;
                if (!(MatrixStackUtilsRelease.getAmount(matrixStackText, villagerTraderDivisor) <= villagerTraderLimit) && stringBuilder.length() != 0) {
                    arrayList.add(stringBuilder.toString());
                    stringBuilder.setLength(0);
                    if (arrayList.size() != villagerTraderValue - 1) continue;
                    StringBuilder stringBuilder2 = new StringBuilder();
                    for (int i = index; i < split.length; ++i) {
                        stringBuilder2.append(i > index ? " " : "").append(split[i]);
                    }
                    stringBuilder.append((CharSequence)stringBuilder2);
                    break;
                }
                stringBuilder.setLength(0);
                stringBuilder.append(matrixStackText);
                ++index;
            }
            if (stringBuilder.length() > 0) {
                arrayList.add(stringBuilder.toString());
            }
            for (int j = 0; j < arrayList.size(); ++j) {
                if (!(MatrixStackUtilsRelease.getAmount((String)arrayList.get(j), villagerTraderDivisor) > villagerTraderLimit)) continue;
                arrayList.set(j, MatrixStackUtilsAmount.getFontRenderer().formatText((String)arrayList.get(j), villagerTraderLimit / villagerTraderDivisor));
            }
            String[] array = arrayList.toArray(new String[0]);
            this.villagerTraderStringArrayMap.put(botCrystalText, array);
            return array;
        }
        return new String[0];
    }

    private float getSideLabels(DrawContext context, float sideLabelsValue, float cubeSchematicValue, float skippedLimValue) {
        float dropTrading;
        float sideLabels = dropTrading = VillagerTrader.getAmount(context, sideLabelsValue, cubeSchematicValue, skippedLimValue, "Options") - 2.0f;
        if (this.villagerTraderBooleanBase != null) {
            this.render(context, "side:gen", "side:gen:on", sideLabelsValue, dropTrading, cubeSchematicValue, "Make emeralds when short", this.villagerTraderBooleanBase, this.sideGenAction);
            sideLabels = dropTrading + 20.0f;
        }
        if (this.navigationToggle != null) {
            this.render(context, "side:walk", "side:walk:on", sideLabelsValue, sideLabels, cubeSchematicValue, "Walk around by itself", this.navigationToggle, this.sideWalkAction);
            sideLabels += 20.0f;
        }
        if (this.nextSideLabels != null) {
            this.render(context, "side:labels", "side:labels:on", sideLabelsValue, sideLabels, cubeSchematicValue, "Show villager labels", this.nextSideLabels, this.sideLabelsAction);
            sideLabels += 20.0f;
        }
        if (this.sideLabelsBooleanBase != null) {
            this.render(context, "side:overlay", "side:overlay:on", sideLabelsValue, sideLabels, cubeSchematicValue, "Status card on screen", this.sideLabelsBooleanBase, this.overlaySideAction);
            sideLabels += 20.0f;
        }
        return sideLabels;
    }

    private void updateTradeBot() {
        if (this.villagerTradeBot.getTargets().isEmpty()) {
            this.handleTraderVillager("Add a trade first", false);
        } else {
            boolean tradeBotFlag = false;
            for (VillagerTradeRule enchantJsonProfession : this.villagerTradeBot.getTargets()) {
                tradeBotFlag |= enchantJsonProfession.enabled;
            }
            if (!tradeBotFlag) {
                this.handleTraderVillager("Turn on at least one trade", false);
            } else {
                if (!this.villagerTradeBot.isEnabled()) {
                    this.villagerTradeBot.setEnabled(true);
                }
                if (this.villagerTradeBot.isEnabled()) {
                    this.joinWorldFlag = true;
                    this.updateRailPreview();
                }
            }
        }
    }

    private float getTradeBot(DrawContext context, float tradeBotValue, float villagerTraderLimit, float skippedLimValue) {
        String villagerTraderText;
        int tradeBotValue5;
        float tradeBotValue4 = VillagerTrader.getAmount(context, tradeBotValue, villagerTraderLimit, skippedLimValue, "Status");
        boolean tradeBotFlag = this.villagerTradeBot.isEnabled();
        tradeBotValue5 = !tradeBotFlag ? -11117467 : (this.villagerTradeBot.isPaused() ? -1535700 : -8393375);
        String tradeBotText = tradeBotFlag ? this.villagerTradeBot.getCachedStatusText() : (this.tradesRunningType == State.NO_TRADES ? "Add a trade to begin" : "Stopped  \u00b7  ready to start");
        String[] texts = this.getTexts(tradeBotText, villagerTraderLimit - 5.0f - 6.0f, 2, 0.82f);
        float configsLikeValue = MatrixStackUtilsAmount.getAmount(tradeBotValue4 + 4.0f);
        MatrixPeekUtilsRender.renderMatrixPeek(context, tradeBotValue, configsLikeValue, 5.0f, 5.0f, 2.5f, tradeBotFlag ? MatrixStackUtilsRelease.getValue(tradeBotValue5, 0.75f + 0.25f * ChestStorageUtils.getAmountFloat()) : tradeBotValue5);
        float tradeBotTotal = tradeBotValue4;
        for (String textsItem : texts) {
            MatrixStackUtilsRelease.handle(textsItem, tradeBotValue + 5.0f + 6.0f, tradeBotTotal, 13.0f, 0.82f, -920587);
            tradeBotTotal += 12.0f;
        }
        float tradeBotValue7 = tradeBotTotal + 4.0f;
        this.handle(tradeBotValue, tradeBotValue7, villagerTraderLimit, "Emeralds on you", Integer.toString(this.villagerTradeBot.getEmeraldCount()), -920587);
        float matrixStackValue = tradeBotValue7 + 13.0f;
        int soldTrades = this.villagerTradeBot.getTotalTradedCount();
        this.handle(tradeBotValue, matrixStackValue, villagerTraderLimit, "Traded this run", Integer.toString(soldTrades), soldTrades > 0 ? tradedRunValue : -7630437);
        float tradeBot = matrixStackValue + 13.0f;
        String string = villagerTraderText = tradeBotFlag ? this.villagerTradeBot.getStatusMessage() : "";
        if (!villagerTraderText.isEmpty()) {
            tradeBot += 2.0f;
            for (String getTextsItem : this.getTexts(villagerTraderText, villagerTraderLimit, 4, 0.82f)) {
                MatrixStackUtilsRelease.handle(getTextsItem, tradeBotValue, tradeBot, 13.0f, 0.82f, soldFullValue);
                tradeBot += 11.0f;
            }
        }
        return tradeBot;
    }

    private float getCubeMin(DrawContext context, ButtonMin buttonMin, float cubeValue, float tradeBot2) {
        float tradeBotValue = buttonMin.cubeKnifeAmount + cubeValue;
        float villagerTraderLimit = buttonMin.cubeSchematicAmount2Cube - cubeValue * 2.0f;
        this.buttonScannedSkipped = null;
        this.buttonMin = buttonMin;
        this.skippedLimActive = buttonMin.guidePackageFlag;
        tradeBot2 = this.getTradeBot(context, tradeBotValue, villagerTraderLimit, tradeBot2 + 12.0f);
        tradeBot2 = this.getDropTrading(context, tradeBotValue, villagerTraderLimit, tradeBot2 + 12.0f);
        return this.getSideLabels(context, tradeBotValue, villagerTraderLimit, tradeBot2 + 12.0f);
    }

    @Override
    public void handleFolderDone(PreviewText previewText) {
        if (this.settingsBackFlag) {
            previewText.getClassPreviewText("back", "Back", this.back).getFlag().getClass073("done", "Done", this.back);
        } else if (this.clericBottlesItems == null) {
            previewText.getClassPreviewText("more", "More settings", this.more);
            switch (this.tradesRunningType.ordinal()) {
                case 0: {
                    previewText.getFlag().getClass073("add", "Add trade", this.add);
                    break;
                }
                case 1: {
                    previewText.getClassPreviewText("add", "Add trade", this.add);
                    if (!this.isBotVillager()) {
                        previewText.getClassPreviewText("xp", BOTTLES, this.xp);
                    }
                    previewText.getFlag().getClass073("start", "Start trading", this.start);
                    break;
                }
                case 2: {
                    previewText.getFlag().getClassPreviewText("stop", "Stop trading", this.stop);
                }
            }
        } else {
            boolean folderDoneFlag = this.isClericBottles() && !this.isBotVillager();
            previewText.getText(folderDoneFlag ? "XP bottles need a Master Cleric" : "Click a trade to add it").getFlag();
            if (folderDoneFlag) {
                previewText.getClassPreviewText("xp", BOTTLES, this.xp);
            }
            previewText.getClassPreviewText("again", "Other villager", this.again).getClassPreviewText("cancel", "Cancel", this.cancel);
        }
    }

    @Override
    public void handleThumbsAmount(float thumbsValue) {
        this.thumbsAmount = AmountPreviewUtils.getAmount(this.thumbsAmount, this.scrollOffset, 18.0f, thumbsValue, 0.05f);
        this.smoothScrollAmount = AmountPreviewUtils.getAmount(this.smoothScrollAmount, this.matrixAmount, 18.0f, thumbsValue, 0.05f);
        int value = this.previewRail.getFadeValue();
        if (value != this.lastThumbsValue) {
            this.lastThumbsValue = value;
            this.schematicScroller.handleAmountMax(0.0f);
        }
        this.schematicScroller.handleAmountMax(thumbsValue, this.previewRail.getButtonMin().thumbsActive);
        this.tradesRunningType = this.villagerTradeBot.isEnabled() ? State.RUNNING : (this.villagerTradeBot.getTargets().isEmpty() ? State.NO_TRADES : State.READY);
        VillagerTradeRule enchantJson = this.getEnchantJson();
        long timeMillis = System.currentTimeMillis();
        if (enchantJson != this.enchantJson || timeMillis - this.timeMillisThumbs > 250L) {
            this.enchantJson = enchantJson;
            this.timeMillisThumbs = timeMillis;
            VillagerTradeBot.TradeFacts tradeFacts = this.tradeFacts = enchantJson == null ? null : this.villagerTradeBot.getTradeFacts(enchantJson);
        }
        if (this.tradingTradeValue >= 0 && timeMillis - this.timeMillisTradeTrading > 2500L) {
            this.tradingTradeValue = -1;
        }
        if (this.parseInt >= 0 && timeMillis - this.timeMillis > 2500L) {
            this.parseInt = -1;
        }
    }

    private static ItemStack getBookEnchanted(String bookEnchantedText, int bookEnchantedBound) {
        try {
            Optional<RegistryEntry.Reference<Enchantment>> empty = VillagerTrader.getEmpty(bookEnchantedText);
            if (empty.isPresent()) {
                return EnchantmentHelper.getEnchantedBookWith((EnchantmentLevelEntry)new EnchantmentLevelEntry((RegistryEntry)empty.get(), Math.max(1, bookEnchantedBound)));
            }
        } catch (Exception exception) {
            // empty catch block
        }
        return new ItemStack((ItemConvertible)Items.ENCHANTED_BOOK);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (!this.settingsBackFlag && this.clericBottlesItems == null && this.schematicScroller.isFlag() && this.previewRail.isFlag() && this.previewRail.getNonMaxFlag().canAmountMax(mouseX, mouseY)) {
            this.schematicScroller.handleAmount(verticalAmount, 24.0f);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private static Optional<RegistryEntry.Reference<Enchantment>> getEmpty(String emptyText) {
        MinecraftClient instance = MinecraftClient.getInstance();
        RegistryKey<Enchantment> protectionFire = ProtectionCurseUtils.getProtectionFire(emptyText);
        if (protectionFire != null && instance.world != null) {
            try {
                Optional optional = instance.world.getRegistryManager().getOptional(RegistryKeys.ENCHANTMENT);
                return optional.isEmpty() ? Optional.empty() : ((Registry)optional.get()).getOptional(protectionFire);
            } catch (Exception e) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    @Override
   public String formatSoldBought(int soldBoughtValue) {
      VillagerTradeRule botVillager = this.getBotVillager(soldBoughtValue);
      if (botVillager == null) {
         return "";
      } else if (!botVillager.enabled) {
         return "Turned off";
      } else {
         String soldBoughtText = botVillager.targetAmount > 0
            ? botVillager.tradedAmount + "/" + botVillager.targetAmount
            : (botVillager.tradedAmount > 0 ? botVillager.tradedAmount + (botVillager.action == VillagerTradeRule.Action.SELL ? " sold" : " bought") : null);
         String soldBoughtText2 = botVillager.action == VillagerTradeRule.Action.SELL
            ? "Sell to " + botVillager.profession
            : (botVillager.maxEmeraldCost > 0 ? "Up to " + botVillager.maxEmeraldCost + "e" : "Any price");
         return soldBoughtText == null ? soldBoughtText2 : soldBoughtText2 + "  ·  " + soldBoughtText;
      }
   }

    @Override
    public boolean canMaxSubstring(int substringValue, int modifiers) {
        if (this.settingsBackFlag) {
            if (this.matrixStackHelper != null && this.matrixStackHelper.canGlfwListening(substringValue, modifiers)) {
                return true;
            }
            if (substringValue == 256) {
                this.updateMatrixStack();
                return true;
            }
            return false;
        }
        if (this.clericBottlesItems != null && substringValue == 256) {
            this.updateBottlesCleric();
            return true;
        }
        return false;
    }

    private ItemStack getEnchantLevel(VillagerTradeRule enchantJsonProfession) {
        String enchantLevelText = String.valueOf((Object)enchantJsonProfession.kind) + "|" + enchantJsonProfession.enchant + "|" + enchantJsonProfession.enchantLevel + "|" + enchantJsonProfession.item;
        ItemStack enchantLevel = this.enchantLevelItemStackMap.get(enchantLevelText);
        if (enchantLevel != null) {
            return enchantLevel;
        }
        ItemStack botCrystalValue = switch (enchantJsonProfession.kind) {
            default -> throw new MatchException(null, null);
            case VillagerTradeRule.OutputKind.ENCHANTED_BOOK -> VillagerTrader.getBookEnchanted(enchantJsonProfession.enchant, enchantJsonProfession.enchantLevel);
            case VillagerTradeRule.OutputKind.ITEM, VillagerTradeRule.OutputKind.EMERALD -> VillagerTrader.getEmerald(IngotBallUtils.getDefaultedRegistry(enchantJsonProfession.item));
        };
        this.enchantLevelItemStackMap.put(enchantLevelText, botCrystalValue);
        return botCrystalValue;
    }

    @Override
    public float getSettingsCleric() {
        if (!this.settingsBackFlag && this.clericBottlesItems == null) {
            this.updateMaxAuto();
            return this.settingsClericAmount;
        }
        return 0.0f;
    }

    private void handleTradingChangeForInt(int index) {
        if (index >= 0 && index < tradingChangeOutputsEmeraldsTypes.length) {
            if (this.villagerTradeBot.isEnabled()) {
                this.handleTraderVillager("Stop trading to change your chests", false);
            } else if (!this.villagerTradeBot.beginStoragePick(tradingChangeOutputsEmeraldsTypes[index])) {
                this.handleTraderVillager("Join a world first", false);
            } else {
                this.joinWorldFlag = true;
                this.updateRailPreview();
            }
        }
    }

    private static float getAmount(DrawContext context, float villagerTraderValue, float villagerTraderBound, float skippedLimValue, String villagerTraderText) {
        MatrixStackUtilsAmount.renderRoot(context, villagerTraderText, villagerTraderValue, skippedLimValue, villagerTraderBound);
        return skippedLimValue + 12.0f + 5.0f;
    }

    private void updateMatrixStack() {
        if (this.matrixStackHelper != null) {
            this.matrixStackHelper.updateGlfwListening();
        }
        this.settingsBackFlag = false;
        this.previewRail.updateFadeCrossfade();
    }

    private BooleanSetting getNext(String villagerTraderText) {
        for (ConfigSetting autoEspBase : this.villagerTradeBot.getSettings()) {
            if (!(autoEspBase instanceof BooleanSetting)) continue;
            BooleanSetting next = (BooleanSetting)autoEspBase;
            if (!villagerTraderText.equals(autoEspBase.getSettingName())) continue;
            return next;
        }
        return null;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderCubeAmountClericBottlesItems(DrawContext context, ButtonMin buttonMin) {
        boolean guidePackageFlag = buttonMin.guidePackageFlag;
        if (this.clericBottlesItems.isEmpty()) {
            MatrixStackUtilsRelease.render(context, buttonMin.cubeKnifeAmount, buttonMin.cubeSchematicAmount, buttonMin.cubeSchematicAmount2Cube, buttonMin.cubeSchematicAmount3Cube, IcoGenUtils.getIdentifier("package"), "No trades here", "This villager has nothing to trade yet. Try another one.");
        } else {
            float cubeValue = Math.min(460.0f, buttonMin.cubeSchematicAmount2Cube - 28.0f);
            float emeraldAutomateValue = buttonMin.cubeKnifeAmount + (buttonMin.cubeSchematicAmount2Cube - cubeValue) / 2.0f;
            float cubeLimit = buttonMin.cubeSchematicAmount + 8.0f;
            this.emeraldAutomateAmount = buttonMin.cubeSchematicAmount3Cube - 16.0f;
            this.cubeAmount = (float)this.clericBottlesItems.size() * 32.0f - 2.0f;
            float max = Math.max(0.0f, this.cubeAmount - this.emeraldAutomateAmount);
            if (this.matrixAmount > max) {
                this.matrixAmount = max;
            }
            float cubeTotal = cubeLimit - MatrixStackUtilsAmount.getAmount(this.smoothScrollAmount);
            MatrixStackUtilsRelease.renderScissorEnable(context, buttonMin.cubeKnifeAmount, cubeLimit, buttonMin.cubeSchematicAmount2Cube, this.emeraldAutomateAmount);
            try {
                int i = 0;
                while (i < this.clericBottlesItems.size()) {
                    if (!(cubeTotal + 30.0f < cubeLimit) && !(cubeTotal > cubeLimit + this.emeraldAutomateAmount)) {
                        this.renderEmeraldAutomate(context, buttonMin, guidePackageFlag, i, this.clericBottlesItems.get(i), emeraldAutomateValue, cubeTotal, cubeValue, cubeLimit);
                    }
                    ++i;
                    cubeTotal += 32.0f;
                }
            } finally {
                context.disableScissor();
            }
        }
    }

    private VillagerTrader(Screen screen, VillagerTradeBot villagerTradeBot, List<OfferTrade> list, String villagerTraderText, int villagerTraderValue) {
        super(screen, "Villager Trader");
        this.back = this::updateMatrixStack;
        this.start = this::updateTradeBot;
        this.stop = this::updateBotVillager;
        this.add = this::updateTradeJoin;
        this.cancel = this::updateBottlesCleric;
        this.again = this::updateTradeJoin;
        this.chevronEarlierAction = () -> this.handleTradeTrading(-1);
        this.laterDownAction = () -> this.handleTradeTrading(1);
        this.confirmAction = this::updateTradeTrading;
        this.action = this::updateEnabledBot;
        this.xp = this::updateBottlesTrade;
        this.emeraldCostConsumer = this::handleEmeraldCost;
        this.targetAmountConsumer = this::handleTargetAmount;
        this.enchantLevelConsumer = this::handleEnchantLevel;
        this.intConsumer = villagerTraderValue2 -> this.handleEmeraldCost(-villagerTraderValue2);
        this.villagersSoldIntConsumer = villagerTraderValue3 -> this.handleTargetAmount(-villagerTraderValue3);
        this.villagerTraderIntConsumer = villagerTraderValue4 -> this.handleEnchantLevel(-villagerTraderValue4);
        this.actions = new Runnable[tradingChangeOutputsEmeraldsTypes.length];
        this.markTradingRunnables = new Runnable[tradingChangeOutputsEmeraldsTypes.length];
        this.bottlesClericsItems = new ArrayList<Runnable>();
        this.enchantLevelItemStackMap = new HashMap<String, ItemStack>();
        this.itemStack = new ItemStack((ItemConvertible)Items.EXPERIENCE_BOTTLE);
        this.villagerTraderStringArrayMap = new HashMap<String, String[]>();
        this.levelIntegerMap = new HashMap<String, Integer>();
        this.schematicScroller = new MaxMax2();
        this.villagerTraderTexts = new String[64];
        this.formattedTextCache = new String[64];
        this.villagerTraderTable = new float[64];
        this.startAmounts = new float[pressTradeTexts.length];
        this.tradesRunningType = State.NO_TRADES;
        this.villagerTradeBot = villagerTradeBot;
        this.booleanBase = this.getNext("Auto Drop Output");
        this.villagerTraderBooleanBase = this.getNext("Auto Acquire Emeralds");
        this.navigationToggle = this.getNext("Navigation");
        this.nextSideLabels = this.getNext("Villager ESP");
        this.sideLabelsBooleanBase = this.getNext("Status Overlay");
        this.dropSideAction = () -> VillagerTrader.handle(this.booleanBase);
        this.sideGenAction = () -> VillagerTrader.handle(this.villagerTraderBooleanBase);
        this.sideWalkAction = () -> VillagerTrader.handle(this.navigationToggle);
        this.sideLabelsAction = () -> VillagerTrader.handle(this.nextSideLabels);
        this.overlaySideAction = () -> VillagerTrader.handle(this.sideLabelsBooleanBase);
        for (int i = 0; i < tradingChangeOutputsEmeraldsTypes.length; ++i) {
            int villagerTraderValue5 = i;
            this.actions[i] = () -> this.handleTradingChangeForInt(villagerTraderValue5);
            this.markTradingRunnables[i] = () -> this.handleTradingChange(villagerTraderValue5);
        }
        if (list != null) {
            this.handleBottlesCleric(list, villagerTraderText, villagerTraderValue);
        }
    }

    private void updateMatrixStackClericBottlesItems() {
        if (this.clericBottlesItems == null) {
            if (this.matrixStackHelper == null) {
                this.matrixStackHelper = new MatrixStackHelper(this.getGeneralOverlay());
            }
            this.settingsBackFlag = true;
            this.previewRail.updateFadeCrossfade();
        }
    }

    private void handleBottlesCleric(List<OfferTrade> list2, String bottlesClericText, int tradeVillagerValue) {
        this.clericBottlesItems = new ArrayList<OfferTrade>(list2);
        this.tradeClericText = bottlesClericText == null ? "" : bottlesClericText;
        this.tradeVillagerValue = tradeVillagerValue;
        this.matrixAmount = 0.0f;
        this.smoothScrollAmount = 0.0f;
        this.bottlesClericsItems.clear();
        int i = 0;
        while (i < this.clericBottlesItems.size()) {
            int bottlesClericValue = i++;
            this.bottlesClericsItems.add(() -> this.handleClericBottles(bottlesClericValue));
        }
    }

    private void handleEmeraldCost(int emeraldCostValue) {
        VillagerTradeRule enchantJson = this.getEnchantJson();
        if (enchantJson != null) {
            enchantJson.maxEmeraldCost = Math.max(0, Math.min(64, enchantJson.maxEmeraldCost + emeraldCostValue));
            this.villagerTradeBot.clearPause(enchantJson);
        }
    }

    private void handleClericBottles(int index) {
        if (this.clericBottlesItems != null && index >= 0 && index < this.clericBottlesItems.size()) {
            VillagerTradeRule enchantJson = VillagerTradeBot.createTargetFromOffer(this.clericBottlesItems.get(index), this.tradeClericText);
            if (enchantJson == null) {
                this.handleTraderVillager("The bot can't do this trade", false);
            } else {
                int tradesTrade = this.villagerTradeBot.indexOfTarget(enchantJson);
                if (tradesTrade >= 0) {
                    this.handleTraderVillager(enchantJson.formatTargetName() + " is already in your list", false);
                } else {
                    tradesTrade = this.villagerTradeBot.addTargetIfAbsent(enchantJson);
                    this.handleTraderVillager("Added " + enchantJson.formatTargetName(), true);
                }
                this.clericBottlesItems = null;
                this.bottlesClericsItems.clear();
                this.previewRail.updateFadeCrossfade();
                this.previewRail.handleCrossfadeFlag(Math.max(0, tradesTrade), false);
            }
        }
    }

    private void renderMarkTrading(DrawContext context, int index, List<RoleDimension> traderVillager, float markTradingValue, float dropTrading, float villagerTraderBound, boolean markTradingFlag) {
        int markTradingValue10;
        Object matrixStackText;
        boolean sureSoldFlag;
        boolean villagerTraderFlag;
        boolean empty2 = !traderVillager.isEmpty();
        int storageChest = ChestStorageUtils.getStorageChest(tradingChangeOutputsEmeraldsTypes[index]);
        float configsLikeValue = MatrixStackUtilsAmount.getAmount(dropTrading + 7.5f);
        MatrixPeekUtilsRender.renderMatrixPeek(context, markTradingValue, configsLikeValue, 5.0f, 5.0f, 2.5f, empty2 ? storageChest : MatrixStackUtilsRelease.getValue(storageChest, 0.35f));
        float markTradingValue5 = markTradingValue + villagerTraderBound;
        boolean bl = villagerTraderFlag = !markTradingFlag;
        String markTradingText = empty2 ? (tradingChangeOutputsEmeraldsTypes[index] == RoleDimension.Role.DROP ? "Move" : "Add") : "Mark";
        float cubeSchematicValue = Math.max(34.0f, (float)Math.ceil(MatrixStackUtilsRelease.getAmount(markTradingText, 0.82f)) + 14.0f);
        float sideBuilding = MatrixStackUtilsAmount.getAmount(dropTrading + 2.0f);
        this.render(context, markTradingTexts[index], markTradingValue5 - cubeSchematicValue, sideBuilding, cubeSchematicValue, markTradingText, villagerTraderFlag, !empty2, this.actions[index]);
        float markTradingTotal = markTradingValue5 - (cubeSchematicValue + 4.0f);
        boolean bl2 = sureSoldFlag = this.parseInt == index;
        if (empty2) {
            float markTradingValue8 = sureSoldFlag ? 44.0f : 16.0f;
            this.renderSureSold(context, sideClearTexts[index], markTradingTotal - markTradingValue8, sideBuilding, markTradingValue8, sureSoldFlag, villagerTraderFlag, this.markTradingRunnables[index]);
            markTradingTotal -= markTradingValue8 + 4.0f;
        }
        float matrixStackValue = markTradingValue + 5.0f + 6.0f;
        String formatTextsAmounts = this.formatTextsAmounts(sideMarkTexts[index], markTradingTotal - 4.0f - matrixStackValue, 0.82f);
        MatrixStackUtilsRelease.handle(formatTextsAmounts, matrixStackValue, dropTrading, 20.0f, 0.82f, empty2 ? -5854026 : -7630437);
        if (!empty2) {
            matrixStackText = "Not set";
            markTradingValue10 = -11117467;
        } else {
            boolean markTradingFlag5 = false;
            for (RoleDimension roleDimension : traderVillager) {
                markTradingFlag5 |= this.villagerTradeBot.isStorageFullWhileRunning(roleDimension);
            }
            if (markTradingFlag5) {
                matrixStackText = "Full";
                markTradingValue10 = soldFullValue;
            } else if (traderVillager.size() > 1 && tradingChangeOutputsEmeraldsTypes[index] != RoleDimension.Role.DROP) {
                matrixStackText = traderVillager.size() + " chests";
                markTradingValue10 = -7630437;
            } else {
                matrixStackText = VillagerTrader.formatFarEye(traderVillager);
                markTradingValue10 = -7630437;
            }
        }
        float markTradingValue11 = MatrixStackUtilsRelease.getAmount((String)matrixStackText, 0.82f);
        float markTradingValue12 = matrixStackValue + MatrixStackUtilsRelease.getAmount(formatTextsAmounts, 0.82f) + 4.0f;
        if (markTradingTotal - 4.0f - markTradingValue11 >= markTradingValue12) {
            MatrixStackUtilsRelease.handle((String)matrixStackText, markTradingTotal - 4.0f - markTradingValue11, dropTrading, 20.0f, 0.82f, markTradingValue10);
        }
    }

    private void updateBottlesTrade() {
        if (this.villagerTradeBot.isEnabled()) {
            this.handleTraderVillager("Stop trading first, then add the trade", false);
        } else {
            VillagerTradeRule clericExperience = VillagerTradeRule.createBuyExperienceBottleRule();
            int tradesTrade = this.villagerTradeBot.indexOfTarget(clericExperience);
            if (tradesTrade >= 0) {
                this.handleTraderVillager("XP bottles are already in your list", false);
            } else {
                tradesTrade = this.villagerTradeBot.addTargetIfAbsent(clericExperience);
                this.handleTraderVillager("Added XP bottles  \u00b7  bought from Master Clerics", true);
            }
            this.clericBottlesItems = null;
            this.bottlesClericsItems.clear();
            this.previewRail.updateFadeCrossfade();
            this.previewRail.handleCrossfadeFlag(Math.max(0, tradesTrade), false);
        }
    }

    private static List<OfferTrade> getEmeraldBottle(int emeraldBottleLimit) {
        ArrayList<TradeOffer> arrayList = new ArrayList<TradeOffer>();
        arrayList.add(new TradeOffer(new TradedItem((ItemConvertible)Items.ROTTEN_FLESH, 32), new ItemStack((ItemConvertible)Items.EMERALD), 16, 2, 0.05f));
        arrayList.add(new TradeOffer(new TradedItem((ItemConvertible)Items.EMERALD, 1), new ItemStack((ItemConvertible)Items.REDSTONE, 2), 12, 1, 0.05f));
        if (emeraldBottleLimit >= 2) {
            arrayList.add(new TradeOffer(new TradedItem((ItemConvertible)Items.GOLD_INGOT, 3), new ItemStack((ItemConvertible)Items.EMERALD), 12, 10, 0.05f));
            arrayList.add(new TradeOffer(new TradedItem((ItemConvertible)Items.EMERALD, 1), new ItemStack((ItemConvertible)Items.LAPIS_LAZULI), 12, 5, 0.05f));
        }
        if (emeraldBottleLimit >= 3) {
            arrayList.add(new TradeOffer(new TradedItem((ItemConvertible)Items.RABBIT_FOOT, 2), new ItemStack((ItemConvertible)Items.EMERALD), 12, 20, 0.05f));
            arrayList.add(new TradeOffer(new TradedItem((ItemConvertible)Items.EMERALD, 4), new ItemStack((ItemConvertible)Items.GLOWSTONE), 12, 10, 0.05f));
        }
        if (emeraldBottleLimit >= 4) {
            arrayList.add(new TradeOffer(new TradedItem((ItemConvertible)Items.GLASS_BOTTLE, 9), new ItemStack((ItemConvertible)Items.EMERALD), 12, 30, 0.05f));
            arrayList.add(new TradeOffer(new TradedItem((ItemConvertible)Items.EMERALD, 5), new ItemStack((ItemConvertible)Items.ENDER_PEARL), 12, 15, 0.05f));
        }
        if (emeraldBottleLimit >= 5) {
            arrayList.add(new TradeOffer(new TradedItem((ItemConvertible)Items.NETHER_WART, 22), new ItemStack((ItemConvertible)Items.EMERALD), 12, 30, 0.05f));
            arrayList.add(new TradeOffer(new TradedItem((ItemConvertible)Items.EMERALD, 3), new ItemStack((ItemConvertible)Items.EXPERIENCE_BOTTLE), 12, 30, 0.05f));
        }
        ArrayList<OfferTrade> arrayList2 = new ArrayList<OfferTrade>();
        for (int i = 0; i < arrayList.size(); ++i) {
            arrayList2.add(OfferTrade.getDisplayedUses((TradeOffer)arrayList.get(i), i));
        }
        return arrayList2;
    }

    private void handleEnchantLevel(int enchantLevelValue) {
        VillagerTradeRule enchantJson = this.getEnchantJson();
        if (enchantJson != null) {
            enchantJson.enchantLevel = Math.max(1, Math.min(this.getLevelMax(enchantJson.enchant), enchantJson.enchantLevel + enchantLevelValue));
            this.villagerTradeBot.clearPause(enchantJson);
        }
    }

    private void updateBotVillager() {
        if (this.villagerTradeBot.isEnabled()) {
            this.villagerTradeBot.setEnabled(false);
        }
    }

    private void updateMaxAuto() {
        boolean flag = !this.villagerTradeBot.getTargets().isEmpty();
        float autoAmount = Math.min(600.0f, Math.max(220.0f, (float)this.width - 24.0f)) - 24.0f;
        if (autoAmount != this.autoAmount || flag != this.autoActive) {
            this.autoAmount = autoAmount;
            this.autoActive = flag;
            float autoValue = flag ? 16.0f : 8.0f;
            float min2 = Math.min(1.0f, (autoAmount - autoValue) / ((flag ? 150.0f : 0.0f) + 176.0f + 234.0f));
            float max = (float)Math.floor(Math.max(96.0f, 150.0f * min2));
            float floor2 = (float)Math.floor(Math.max(124.0f, 176.0f * min2));
            float f = flag ? max : 0.0f;
            if (autoAmount - autoValue - f - floor2 >= 132.0f) {
                this.villagerTraderAmount = max;
                this.settingsClericAmount = floor2;
            } else {
                this.villagerTraderAmount = (float)Math.floor(Math.max(96.0f, (autoAmount - 8.0f) * 150.0f / 384.0f));
                this.settingsClericAmount = 0.0f;
            }
        }
    }

    private static String formatNothing(OfferTrade offerTrade) {
        StringBuilder stringBuilder = new StringBuilder();
        if (offerTrade.primaryCostItem != null) {
            stringBuilder.append(VillagerTrader.formatEmeraldEmeralds(offerTrade.primaryCostItem, offerTrade.primaryCostCount));
        }
        if (offerTrade.isFlag()) {
            stringBuilder.append(" + ").append(VillagerTrader.formatEmeraldEmeralds(offerTrade.secondaryCostItem, offerTrade.count2UnconfirmedFull));
        }
        return stringBuilder.length() == 0 ? "nothing" : stringBuilder.toString();
    }

    private boolean isBotVillager() {
        for (VillagerTradeRule enchantJsonProfession : this.villagerTradeBot.getTargets()) {
            if (!enchantJsonProfession.isExperienceBottleRule()) continue;
            return true;
        }
        return false;
    }

    private void render(DrawContext context, String villagerTraderText, String buttonText, float villagerTraderValue, float dropTrading, float cubeSchematicValue, String dropTradingText, BooleanSetting booleanBase, Runnable runnable) {
        float minButton = this.getMinButton(villagerTraderText, villagerTraderValue, dropTrading, cubeSchematicValue, 20.0f);
        float pillLimit = this.previewRail.getButtonMinButton().getAmount(buttonText, booleanBase.isEnabled() ? 1.0f : 0.0f, 16.0f);
        VillagerTrader.handle(villagerTraderValue, dropTrading, this.formatTextsAmounts(dropTradingText, cubeSchematicValue - 22.0f - 6.0f, 0.82f), minButton);
        RenderPillUtils.render(context, Math.round(villagerTraderValue + cubeSchematicValue - 22.0f), Math.round(dropTrading + 5.0f), pillLimit, minButton);
        this.handleMinButton(villagerTraderText, villagerTraderValue, dropTrading, cubeSchematicValue, 20.0f, runnable);
    }

    @Override
    public boolean canAmountMatrix(ButtonMin buttonMin, double matrixValue, double matrixValue2, double matrixStackValue) {
        if (this.settingsBackFlag) {
            if (this.matrixStackHelper != null) {
                this.matrixStackHelper.handleMax(matrixStackValue);
            }
            return true;
        }
        if (this.clericBottlesItems != null) {
            float matrixBound = Math.max(0.0f, this.cubeAmount - this.emeraldAutomateAmount);
            this.matrixAmount = Math.max(0.0f, Math.min(matrixBound, this.matrixAmount - (float)matrixStackValue * 24.0f));
            return true;
        }
        return false;
    }

    private static enum State {
        NO_TRADES,
        READY,
        RUNNING;

    }
}

