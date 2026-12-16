/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.inventory;

import dev.koth.engine.categories.donutsmp.SpecialItemBuyer;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.gui.ButtonMin;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.gui.GuiClickScreen;
import dev.koth.engine.gui.MatrixMatricesScreen;
import dev.koth.engine.gui.MatrixPeekUtilsRender;
import dev.koth.engine.gui.MatrixStackHelper;
import dev.koth.engine.gui.MatrixStackUtilsRelease;
import dev.koth.engine.gui.PreviewText;
import dev.koth.engine.inventory.DrawMatricesUtils;
import dev.koth.engine.render.CardMatrixUtils;
import dev.koth.engine.render.IcoGenUtils;
import dev.koth.engine.render.MatrixStackUtilsAmount;
import dev.koth.engine.utils.BuyerAppendUtils;
import dev.koth.engine.utils.ComparingUtils;
import dev.koth.engine.utils.DaysHoursUtils;
import dev.koth.engine.utils.DealBoardUtils;
import dev.koth.engine.utils.ElseMaxData;
import dev.koth.engine.utils.ElseMaxUtils;
import dev.koth.engine.utils.FormatFakesUtils;
import dev.koth.engine.utils.MaxDataOver;
import dev.koth.engine.utils.MaxMax2;
import dev.koth.engine.utils.ScannedSkipped;
import dev.koth.engine.utils.ShardAxeType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

public final class DealBoard
extends GuiClickScreen {
    private long cachedTimeKey = -1L;
    private boolean thumbsActive;
    private final Runnable more;
    private final Runnable scan;
    private static final ShardAxeType[] inspectsShardAxeTypes = ShardAxeType.values();
    private String limitMaxText = "";
    private static final int skippedNothingValue = CardMatrixUtils.getValue(-7630437, -8393375, 0.45);
    private View maxFakes;
    private boolean spendsRankedFlag;
    private float column1X;
    private boolean skippedLimActive;
    private String rankedDestructText = "";
    private static final String GENERAL = "General";
    private String limitsWordingText = "";
    private static final String DEAL_BOARD = "Deal Board";
    private float durabilityPageAmount;
    private int limitsValue = -2;
    private final String[] dealBoardTexts;
    private ElseMaxData elseMaxData;
    private static final int HIGHLIGHT_COLOR = CardMatrixUtils.getValue(-920587, -8393375, 0.7);
    private float skippedLimAmount;
    private boolean limitsWordingFlag;
    private final SpecialItemBuyer specialItemBuyer;
    private final IntegerSetting integerHelper;
    private float dealBoardAmount;
    private int lastThumbsValue = -1;
    private long timeMillis;
    private String workingCartText = "";
    private final IntegerSetting nextLimit;
    private final IntegerSetting nextInteger;
    private boolean dealBoardActive;
    private final IntConsumer intConsumer;
    private String listing;
    private float maxContentWidth = 140.0f;
    private static final String PRESS_CONFIRM_BUY = "Press Confirm to buy it. This spends your coins.";
    private static final int fakesReadValue = CardMatrixUtils.getValue(-7630437, -1750963, 0.65);
    private static final String SCAN = "Scan again first";
    private final ItemStack[] dealBoardItemStacks = new ItemStack[inspectsShardAxeTypes.length];
    private float column2X;
    private final IntConsumer skippedLimIntConsumer;
    private int limitValue = -1;
    private float column3X;
    private int dealBoardValue;
    private boolean matrixStackActive;
    private long limitsWordingTime;
    private final Runnable action;
    private float column4X;
    private final IntConsumer dealBoardIntConsumer;
    private String limitText = "";
    private float cubeAmount;
    private static Screen currentScreenMatrixStack;
    private final float[] spendAmounts;
    private MatrixStackHelper matrixStackHelper;
    private float detailPanelWidth;
    private int limitMaxValue = -1;
    private float elseAmount;
    private final List<String> dealBoardStringList;
    private final MaxMax2 limitsPanelAnim;
    private String elseText = "";
    private ElseMaxData elseMaxDataElse;
    private boolean durabilityPageActive;
    private float maxColumnWidth = 128.0f;
    private MaxDataOver maxData;
    private static final String SPENDS_COINS_TEXT;
    private final IntConsumer maxPriceStepConsumer;
    private long currentMillis;
    private static final String RANKED_PRICE_HOUR = "Ranked by price per hour of self-destruct time left.";
    private float lastAvailableWidth = -1.0f;
    private int noneLittleValue = -1;
    private String cubeText;
    private String joinFakeFakes = "";
    private String workingScannedText = "";
    private ComparingUtils.Rules maxDataThumbs;
    private float column5X;
    private static final String SHIFT_CLICK_SMALL = "Shift-click for small steps.";
    private int fakeValue = -1;
    private final Runnable back;
    private final MaxMax2 pagePanelAnim;
    private final View[] dealBoardMaxFakess = new View[inspectsShardAxeTypes.length];
    private final IntConsumer minTimeStepConsumer;
    private String littleTimeText = "";
    private final float[] dealBoardTable;
    private final IntConsumer maxSpendStepConsumer;
    private boolean scanCartFlag;
    private boolean extraColumnVisible;
    private boolean scanSettingsFlag;
    private float pageWidth;
    private String littleText = "";
    private boolean schematicsActive;
    private static final String SETTINGS_LIMITS_SPEED = "More settings  \u00b7  limits, speed and server wording";
    private static final String[] pageDurabilityTexts;
    private final String[] formattedTextCache;
    private static int floorMod;

    private IntegerSetting getNext(String dealBoardText) {
        for (ConfigSetting autoEspBase : this.specialItemBuyer.getSettings()) {
            if (!(autoEspBase instanceof IntegerSetting)) continue;
            IntegerSetting next = (IntegerSetting)autoEspBase;
            if (!dealBoardText.equals(autoEspBase.getSettingName())) continue;
            return next;
        }
        return null;
    }

    private void handle(float dealBoardValue, float matrixStackValue, float dealBoardValue3, String dealBoardText, String matrixStackText, int dealBoardValue4) {
        float dealBoardValue5 = MatrixStackUtilsRelease.getAmount(matrixStackText, 0.82f);
        MatrixStackUtilsRelease.handle(this.formatTextsAmounts(dealBoardText, Math.max(10.0f, dealBoardValue3 - dealBoardValue5 - 8.0f), 0.82f), dealBoardValue, matrixStackValue, 13.0f, 0.82f, -7630437);
        MatrixStackUtilsRelease.handle(matrixStackText, MatrixStackUtilsAmount.getAmount(dealBoardValue + dealBoardValue3 - dealBoardValue5), matrixStackValue, 13.0f, 0.82f, dealBoardValue4);
    }

    private static boolean isPressedWindow() {
        Window window = MinecraftClient.getInstance().getWindow();
        return window != null && (InputUtil.isKeyPressed((Window)window, (int)340) || InputUtil.isKeyPressed((Window)window, (int)344));
    }

    @Override
    public void handleInspectsSchematics(int floorMod2) {
        if (floorMod2 >= 0 && floorMod2 < inspectsShardAxeTypes.length) {
            floorMod = floorMod2;
            this.updateElseMax();
        }
    }

    private void handle(IntegerSetting integerHelper, int dealBoardValue) {
        if (integerHelper != null) {
            integerHelper.handleMax(DealBoardUtils.getValue(integerHelper.getValue(), dealBoardValue, DealBoard.isPressedWindow(), integerHelper.getMaxValue()));
            this.updateElseMax();
        }
    }

    private float getAmountCube(DrawContext context, ButtonMin buttonMin, View view, ElseMaxData elseMaxData, float cubeValue, boolean cubeFlag) {
        boolean guidePackageFlag = buttonMin.guidePackageFlag;
        float matrixPeekValue = buttonMin.cubeKnifeAmount + cubeValue;
        float cubeValue3 = buttonMin.cubeSchematicAmount2Cube - cubeValue * 2.0f;
        float matrixStackValue = buttonMin.cubeSchematicAmount + cubeValue;
        float cubeValue5 = matrixPeekValue + 9.0f;
        float didnScanValue = Math.max(0.0f, cubeValue3 - 18.0f);
        String cubeText = view.didnOpenTexts[0];
        float didnScan = DealBoard.getDidnScan(view, didnScanValue, cubeFlag);
        float materialFactor = cubeFlag ? 16.0f : 22.0f;
        boolean canDidnScan2 = DealBoard.canDidnScan(view, didnScanValue, didnScan);
        float cubeValue8 = this.getAmount(view, didnScanValue, cubeFlag);
        MatrixPeekUtilsRender.renderForDrawContextFloat(context, matrixPeekValue, matrixStackValue, cubeValue3, cubeValue8, 8.0f, MatrixStackUtilsRelease.getValue(-8393375, 0.075f), MatrixStackUtilsRelease.getValue(-8393375, 0.32f));
        float cubeValue9 = matrixStackValue + 9.0f - 1.0f;
        MatrixStackUtilsRelease.handle(this.formatTextsAmounts(view.fitsNothingText, didnScanValue, 0.78f), cubeValue5, cubeValue9, 9.0f, 0.78f, MatrixStackUtilsRelease.getValue(-8393375, 0.85f));
        float cubeValue10 = cubeValue9 + 9.0f + 2.0f;
        String formatTextsAmounts = this.formatTextsAmounts(cubeText, canDidnScan2 ? didnScanValue : didnScanValue - view.scanAmount - 12.0f, didnScan);
        MatrixStackUtilsRelease.handle(formatTextsAmounts, cubeValue5, cubeValue10, materialFactor, didnScan, -8393375);
        MatrixStackUtilsRelease.handle(formatTextsAmounts, cubeValue5 + MatrixPeekUtilsRender.getAmount(), cubeValue10, materialFactor, didnScan, MatrixStackUtilsRelease.getValue(-8393375, 0.55f));
        float cubeValue11 = cubeValue10 + materialFactor;
        long secondsLeft = FormatFakesUtils.getSecondsLeft(elseMaxData, view.scanData.scannedAtMs(), this.currentMillis);
        if (!cubeFlag) {
            float cubeValue12 = cubeValue11 + 2.0f;
            String matrixStackText = this.formatTextsAmounts(this.formatTextElse(view, elseMaxData, secondsLeft), didnScanValue, 0.82f);
            MatrixStackUtilsRelease.handle(matrixStackText, cubeValue5, cubeValue12, 11.0f, 0.82f, -5854026);
            if (secondsLeft < 10800L && matrixStackText.equals(this.cubeText)) {
                MatrixStackUtilsRelease.handle(this.elseText, cubeValue5 + this.elseAmount, cubeValue12, 11.0f, 0.82f, -1535700);
            }
            cubeValue11 = cubeValue12 + 11.0f;
        }
        if (canDidnScan2) {
            this.renderBuyScan(context, buttonMin, guidePackageFlag, view, elseMaxData, secondsLeft, cubeValue5, cubeValue11 + 6.0f, didnScanValue);
        } else {
            this.renderBuyScan(context, buttonMin, guidePackageFlag, view, elseMaxData, secondsLeft, cubeValue5 + didnScanValue - view.scanAmount, MatrixStackUtilsAmount.getAmount(cubeValue10 + (materialFactor - 16.0f) / 2.0f), view.scanAmount);
        }
        return matrixStackValue + cubeValue8;
    }

    public static void handleInstance(SpecialItemBuyer specialItemBuyer, int dealBoardValue) {
        if (specialItemBuyer != null) {
            MinecraftClient instance = MinecraftClient.getInstance();
            DealBoard.handleExecuteThread(instance, () -> {
                floorMod = Math.floorMod(dealBoardValue, inspectsShardAxeTypes.length);
                Screen currentScreen = instance.currentScreen;
                if (currentScreen instanceof DealBoard) {
                    DealBoard dealBoard = (DealBoard)currentScreen;
                    dealBoard.handleLimitsWording(floorMod);
                } else {
                    if (currentScreen instanceof MatrixMatricesScreen) {
                        currentScreenMatrixStack = currentScreen;
                    } else if (currentScreen instanceof HandledScreen && !(currentScreen instanceof InventoryScreen) && !(currentScreen instanceof CreativeInventoryScreen) && instance.player != null) {
                        instance.player.closeHandledScreen();
                    } else if (currentScreen != null) {
                        return;
                    }
                    instance.setScreen((Screen)new DealBoard(currentScreenMatrixStack, specialItemBuyer));
                }
            });
        }
    }

    private float getMinusPlus(DrawContext context, ScannedSkipped scannedSkipped, String minusPlusText, String scannedSkippedText, float minusPlusValue, float matrixStackValue, float dealBoardBound, String matrixStackText, String dealBoardText, IntConsumer intConsumer, IntConsumer intConsumer2) {
        float minusPlus;
        float sideBuilding;
        float scannedSkippedValue;
        float minusPlusValue4 = 16.0f;
        float sideWalkAmount = Math.min(96.0f, dealBoardBound - MatrixStackUtilsRelease.getAmount(matrixStackText, 0.82f) - 8.0f);
        if (sideWalkAmount < 70.0f) {
            sideWalkAmount = dealBoardBound;
            MatrixStackUtilsRelease.handle(this.formatTextsAmounts(matrixStackText, dealBoardBound, 0.82f), minusPlusValue, matrixStackValue, 13.0f, 0.82f, -7630437);
            scannedSkippedValue = minusPlusValue;
            sideBuilding = MatrixStackUtilsAmount.getAmount(matrixStackValue + 13.0f);
            minusPlus = sideBuilding + minusPlusValue4 + 4.0f;
        } else {
            MatrixStackUtilsRelease.handle(matrixStackText, minusPlusValue, matrixStackValue, 20.0f, 0.82f, -7630437);
            scannedSkippedValue = minusPlusValue + dealBoardBound - sideWalkAmount;
            sideBuilding = MatrixStackUtilsAmount.getAmount(matrixStackValue + (20.0f - minusPlusValue4) / 2.0f);
            minusPlus = matrixStackValue + 20.0f;
        }
        float cardMatrixFactor = scannedSkipped.getMin(minusPlusText, scannedSkippedValue, sideBuilding, sideWalkAmount, minusPlusValue4);
        MatrixStackUtilsRelease.render(context, scannedSkippedValue, sideBuilding, sideWalkAmount, minusPlusValue4, cardMatrixFactor, 0.0f);
        int minusPlusValue9 = CardMatrixUtils.getValue(-7630437, -920587, cardMatrixFactor);
        float roundOffset = MatrixStackUtilsAmount.getAmount(sideBuilding + (minusPlusValue4 - 7.0f) / 2.0f);
        MatrixStackUtilsRelease.handle(IcoGenUtils.getIdentifier("minus"), MatrixStackUtilsAmount.getAmount(scannedSkippedValue + 6.0f), roundOffset, 7.0f, minusPlusValue9);
        MatrixStackUtilsRelease.handle(IcoGenUtils.getIdentifier("plus"), MatrixStackUtilsAmount.getAmount(scannedSkippedValue + sideWalkAmount - 6.0f - 7.0f), roundOffset, 7.0f, minusPlusValue9);
        String formatTextsAmounts = this.formatTextsAmounts(dealBoardText, sideWalkAmount - 32.0f, 0.82f);
        float minusPlusValue11 = MatrixStackUtilsRelease.getAmount(formatTextsAmounts, 0.82f);
        MatrixStackUtilsRelease.handle(formatTextsAmounts, MatrixStackUtilsAmount.getAmount(scannedSkippedValue + (sideWalkAmount - minusPlusValue11) / 2.0f), sideBuilding, minusPlusValue4, 0.82f, CardMatrixUtils.getValue(-920587, -1, 0.2 * (double)cardMatrixFactor));
        float materialFactor = sideWalkAmount / 2.0f;
        scannedSkipped.handle(minusPlusText, scannedSkippedValue + materialFactor, sideBuilding, materialFactor, minusPlusValue4, intConsumer);
        scannedSkipped.handle(scannedSkippedText, scannedSkippedValue, sideBuilding, materialFactor, minusPlusValue4, intConsumer2);
        return minusPlus;
    }

    private float getFlag(float dealBoardValue, float dealBoardValue2, float dealBoardValue3, float dealBoardValue4, float dealBoardValue5) {
        return dealBoardValue - dealBoardValue2 - 8.0f - dealBoardValue3 - (this.durabilityPageActive ? 8.0f + dealBoardValue4 : 0.0f) - (this.extraColumnVisible ? 8.0f + dealBoardValue5 : 0.0f);
    }

    @Override
    public String formatTextsInspects(int index2) {
        return index2 >= 0 && index2 < inspectsShardAxeTypes.length ? inspectsShardAxeTypes[index2].getCommandName() : "";
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderBuyScan(DrawContext context, ButtonMin buttonMin, boolean buyScanFlag, View view, ElseMaxData elseMaxData, long buyScanLimit, float buyScanValue, float buyScanValue2, float cubeSchematicValue) {
        float materialFactor = 16.0f;
        boolean scanned = ElseMaxUtils.canScanned(view.scanData, this.currentMillis);
        boolean buyScanFlag2 = !this.scanCartFlag && buyScanLimit > 0L && !scanned;
        boolean buyScanFlag3 = buyScanFlag2 && elseMaxData.equals(this.elseMaxData);
        float releaseRightLimit = buyScanFlag && buyScanFlag2 ? buttonMin.getMin("buy", buyScanValue, buyScanValue2, cubeSchematicValue, materialFactor) : 0.0f;
        boolean translatePush = MatrixStackUtilsRelease.canTranslatePush(context, buyScanValue + cubeSchematicValue / 2.0f, buyScanValue2 + materialFactor / 2.0f, buttonMin.getMin("buy", 0.05f), 0.0f);
        try {
            int matrixStackValue;
            if (!buyScanFlag2) {
                MatrixStackUtilsRelease.render(context, buyScanValue, buyScanValue2, cubeSchematicValue, materialFactor, 0.0f, 0.0f);
                matrixStackValue = -11117467;
            } else if (buyScanFlag3) {
                if (releaseRightLimit > 0.01f) {
                    MatrixPeekUtilsRender.renderMatrixPeekForDrawContextFloat(context, buyScanValue, buyScanValue2, cubeSchematicValue, materialFactor, 5.0f, MatrixStackUtilsRelease.getValue(-1535700, 0.22f * releaseRightLimit), 4.0f, 0.5f);
                }
                MatrixPeekUtilsRender.renderMatrixPeek(context, buyScanValue, buyScanValue2, cubeSchematicValue, materialFactor, 5.0f, CardMatrixUtils.getValue(-1535700, -1, 0.08 * (double)releaseRightLimit));
                matrixStackValue = -15002616;
            } else {
                MatrixStackUtilsRelease.renderReleaseRight(context, buyScanValue, buyScanValue2, cubeSchematicValue, materialFactor, releaseRightLimit);
                matrixStackValue = MatrixStackUtilsAmount.getReleaseRight();
            }
            String formatTextsAmounts = this.formatTextsAmounts(scanned ? SCAN : (buyScanFlag3 ? view.scanText : view.scanFitsText), cubeSchematicValue - 8.0f, 0.82f);
            float buyScanValue6 = MatrixStackUtilsRelease.getAmount(formatTextsAmounts, 0.82f);
            MatrixStackUtilsRelease.handle(formatTextsAmounts, MatrixStackUtilsAmount.getAmount(buyScanValue + (cubeSchematicValue - buyScanValue6) / 2.0f), buyScanValue2, materialFactor, 0.82f, matrixStackValue);
        } finally {
            MatrixStackUtilsRelease.renderPopMatrices(context, translatePush);
        }
        if (buyScanFlag && buyScanFlag2) {
            buttonMin.handle("buy", buyScanValue, buyScanValue2, cubeSchematicValue, materialFactor, this.action);
        }
    }

    private String formatLittleText() {
        this.formatLittleTime();
        return this.littleTimeText;
    }

    private void renderAmountTexts(DrawContext context, ButtonMin buttonMin, boolean dealBoardFlag, View view, int index, float dealBoardBound, float dealBoardValue, float dealBoardValue2, float rocketsElytraBound, float hashHuntBound) {
        long secondsLeft;
        boolean dealBoardFlag2;
        ElseMaxData ranked = view.scanData.ranked().get(index);
        float buttonValue = dealBoardValue - 4.0f;
        float cubeSchematicValue = dealBoardValue2 + 8.0f;
        float matrixStackValue = Math.max(dealBoardBound, rocketsElytraBound);
        float dealBoardLimit = Math.min(dealBoardBound + 16.0f, hashHuntBound) - matrixStackValue;
        float matrixStackLimit = dealBoardFlag && dealBoardLimit > 1.0f ? buttonMin.getMin(this.formatText(index), buttonValue, matrixStackValue, cubeSchematicValue, dealBoardLimit) : 0.0f;
        MatrixStackUtilsRelease.render(context, buttonValue, dealBoardBound, cubeSchematicValue, 16.0f, index, matrixStackLimit);
        boolean bl = dealBoardFlag2 = index == 0;
        if (dealBoardFlag2) {
            MatrixPeekUtilsRender.renderMatrixPeek(context, buttonValue, dealBoardBound, cubeSchematicValue, 16.0f, 5.0f, MatrixStackUtilsRelease.getValue(-8393375, 0.07f));
        }
        boolean dealBoardFlag3 = (secondsLeft = FormatFakesUtils.getSecondsLeft(ranked, view.scanData.scannedAtMs(), this.currentMillis)) < 10800L;
        int dealBoardValue7 = dealBoardFlag2 ? HIGHLIGHT_COLOR : CardMatrixUtils.getValue(-920587, -1, 0.15 * (double)matrixStackLimit);
        int dealBoardValue8 = dealBoardFlag2 ? HIGHLIGHT_COLOR : CardMatrixUtils.getValue(-5854026, -920587, matrixStackLimit);
        float matrixStackFactor = 0.82f;
        MatrixStackUtilsRelease.handle(view.viewTexts[index], dealBoardValue, dealBoardBound, 16.0f, matrixStackFactor, dealBoardFlag2 ? skippedNothingValue : -7630437);
        DealBoard.handle(view.fitsNothingTexts[index], this.column1X, dealBoardBound, 16.0f, matrixStackFactor, dealBoardValue7);
        MatrixStackUtilsRelease.handle(view.formatTextsTimes(index, secondsLeft), this.column2X, dealBoardBound, 16.0f, matrixStackFactor, dealBoardFlag3 ? -1535700 : dealBoardValue8);
        if (this.dealBoardActive && this.detailPanelWidth > 1.0f) {
            int dealBoardValue12;
            float configsLikeValue = MatrixStackUtilsAmount.getAmount(dealBoardBound + 6.5f);
            MatrixPeekUtilsRender.renderMatrixPeek(context, this.dealBoardAmount, configsLikeValue, this.detailPanelWidth, 3.0f, 1.5f, MatrixStackUtilsRelease.getValue(-1, 0.08f));
            float materialFactor = Math.max(3.0f, this.detailPanelWidth * FormatFakesUtils.getMax(secondsLeft));
            dealBoardValue12 = dealBoardFlag3 ? -1535700 : (dealBoardFlag2 ? MatrixStackUtilsRelease.getValue(-8393375, 0.85f) : MatrixStackUtilsRelease.getValue(CardMatrixUtils.getReleaseRight(), 0.85f));
            if (secondsLeft > 0L) {
                MatrixPeekUtilsRender.renderMatrixPeek(context, this.dealBoardAmount, configsLikeValue, materialFactor, 3.0f, 1.5f, dealBoardValue12);
            }
        }
        DealBoard.handle(view.didnOpenTexts[index], this.column3X, dealBoardBound, 16.0f, matrixStackFactor, dealBoardValue7);
        if (this.durabilityPageActive) {
            DealBoard.handle(view.elseTexts[index], this.column4X, dealBoardBound, 16.0f, matrixStackFactor, dealBoardValue8);
        }
        if (this.extraColumnVisible) {
            DealBoard.handle(view.pageNumberTexts[index], this.column5X, dealBoardBound, 16.0f, matrixStackFactor, -7630437);
        }
    }

    private DealBoard(Screen screen, SpecialItemBuyer specialItemBuyer) {
        super(screen, DEAL_BOARD);
        this.pagePanelAnim = new MaxMax2();
        this.limitsPanelAnim = new MaxMax2();
        this.scan = this::updateSpecialBuyer;
        this.action = this::updateDestructedDeal;
        this.more = this::updateMatrixStack;
        this.back = this::updateMatrixStackMatrixStackHelper;
        this.intConsumer = this::handleIntegerNextLimit;
        this.maxPriceStepConsumer = dealBoardValue -> this.handleIntegerNextLimit(-dealBoardValue);
        this.minTimeStepConsumer = this::handleIntegerForInt;
        this.dealBoardIntConsumer = dealBoardValue2 -> this.handleIntegerForInt(-dealBoardValue2);
        this.skippedLimIntConsumer = this::handleInteger;
        this.maxSpendStepConsumer = dealBoardValue3 -> this.handleInteger(-dealBoardValue3);
        this.dealBoardStringList = new ArrayList<String>();
        this.spendAmounts = new float[pageDurabilityTexts.length];
        this.dealBoardTexts = new String[48];
        this.formattedTextCache = new String[48];
        this.dealBoardTable = new float[48];
        this.specialItemBuyer = specialItemBuyer;
        this.nextLimit = this.getNext("Max Price");
        this.nextInteger = this.getNext("Min Time Left");
        this.integerHelper = this.getNext("Max Total Spend");
        for (int i = 0; i < inspectsShardAxeTypes.length; ++i) {
            this.dealBoardItemStacks[i] = DealBoard.getNetheriteIngot(inspectsShardAxeTypes[i]);
        }
        Arrays.fill(this.spendAmounts, -1.0f);
        floorMod = Math.floorMod(floorMod, inspectsShardAxeTypes.length);
        this.previewRail.handleCrossfadeFlag(floorMod, false);
    }

    @Override
    public void handleMatrixParse(ButtonMin buttonMin, double matrixParseValue, double minmaxValue, double matrixParseValue3, double matrixParseValue4, int button) {
        if (this.matrixStackActive && this.matrixStackHelper != null) {
            this.matrixStackHelper.handleForDoubleInt(matrixParseValue, minmaxValue, button);
        }
    }

    private Map<String, List<ConfigSetting>> getGeneralSpecial() {
        LinkedHashMap<String, List<ConfigSetting>> linkedHashMap = new LinkedHashMap<String, List<ConfigSetting>>();
        linkedHashMap.put(GENERAL, new ArrayList());
        for (ConfigSetting autoEspBase : this.specialItemBuyer.getSettings()) {
            if (autoEspBase.isHiddenFromList()) continue;
            String generalSpecialText = autoEspBase.getGroupName();
            ((List)linkedHashMap.computeIfAbsent(generalSpecialText == null ? GENERAL : generalSpecialText, obj -> new ArrayList())).add(autoEspBase);
        }
        linkedHashMap.values().removeIf(obj2 -> ((List)obj2).isEmpty());
        return linkedHashMap;
    }

    private void handleLimitsWording(int limitsWordingValue) {
        this.updateElseMax();
        if (!this.matrixStackActive) {
            this.previewRail.handleCrossfadeFlag(Math.floorMod(limitsWordingValue, inspectsShardAxeTypes.length), true);
        }
        this.previewRail.updateFadeCrossfade();
    }

    @Override
    public boolean canMaxSubstring(int substringValue, int modifiers) {
        if (!this.matrixStackActive) {
            return false;
        }
        if (this.matrixStackHelper != null && this.matrixStackHelper.canGlfwListening(substringValue, modifiers)) {
            return true;
        }
        if (substringValue == 256) {
            this.updateMatrixStackMatrixStackHelper();
            return true;
        }
        return false;
    }

    @Override
    public void renderCubeAmount(DrawContext context, ButtonMin buttonMin) {
        if (!this.matrixStackActive && this.thumbsActive) {
            MatrixStackUtilsRelease.render(context, this.cubeAmount, this.durabilityPageAmount + 2.0f, Math.max(0.0f, this.pageWidth - 4.0f), this.pagePanelAnim);
        }
    }

    @Override
    public void handleFolderDone(PreviewText previewText) {
        if (this.matrixStackActive) {
            previewText.getClassPreviewText("back", "Back", this.back).getFlag().getClass073("done", "Done", this.back);
        } else {
            String folderDoneText2;
            boolean folderDoneFlag;
            boolean bl = folderDoneFlag = !this.scanCartFlag && this.isModMax();
            String folderDoneText = this.scanCartFlag ? (this.workingCartText.isEmpty() ? "Working..." : this.workingCartText) : (this.elseMaxData != null ? PRESS_CONFIRM_BUY : (folderDoneFlag ? SPENDS_COINS_TEXT : (this.spendsRankedFlag && !this.rankedDestructText.isEmpty() ? this.rankedDestructText : RANKED_PRICE_HOUR)));
            previewText.getText(folderDoneText);
            previewText.getFlag().getClassPreviewText("more", "More settings", this.more);
            String string = folderDoneText2 = this.scanSettingsFlag ? "Scan again" : "Scan";
            if (this.scanCartFlag) {
                previewText.getClassForString("scan", folderDoneText2);
            } else if (this.scanSettingsFlag && !folderDoneFlag) {
                previewText.getClassPreviewText("scan", folderDoneText2, this.scan);
            } else {
                previewText.getClass073("scan", folderDoneText2, this.scan);
            }
        }
    }

    private int getNextInteger() {
        return this.nextInteger == null ? 0 : Math.max(0, this.nextInteger.getValue());
    }

   private String formatLimitMax() {
      int limitMaxValue = this.integerHelper.getValue();
      if (limitMaxValue != this.limitMaxValue) {
         this.limitMaxValue = limitMaxValue;
         this.limitText = limitMaxValue <= 0 ? "No limit" : formatText((long)limitMaxValue);
      }

      return this.limitText;
   }

    @Override
    public boolean canMatrixStack(int matrixStackValue, int rendererValue) {
        return this.matrixStackActive && this.matrixStackHelper != null && this.matrixStackHelper.canFlag(matrixStackValue, rendererValue);
    }

    private static String formatText(long dealBoardValue) {
        return BuyerAppendUtils.formatText(dealBoardValue);
    }

    private String formatTextElse(View view, ElseMaxData elseMaxData, long time) {
        if (elseMaxData == this.elseMaxDataElse && time == this.cachedTimeKey && this.cubeText != null) {
            return this.cubeText;
        }
        this.elseMaxDataElse = elseMaxData;
        this.cachedTimeKey = time;
        String elseText = view.fitsNothingTexts[0] + "  \u00b7  ";
        this.elseText = DaysHoursUtils.formatText(time) + " left";
        this.elseAmount = MatrixStackUtilsRelease.getAmount(elseText, 0.82f);
        this.cubeText = elseText + this.elseText + "  \u00b7  " + view.elseTexts[0] + " durability  \u00b7  page " + elseMaxData.page();
        return this.cubeText;
    }

    private String formatTextsAmounts(String dealBoardText, float dealBoardBound, float dealBoardDivisor) {
        if (dealBoardText != null && !dealBoardText.isEmpty()) {
            float dealBoardValue = Math.max(0.0f, dealBoardBound) / dealBoardDivisor;
            for (int i = 0; i < 48; ++i) {
                if (this.dealBoardTable[i] != dealBoardValue || !dealBoardText.equals(this.dealBoardTexts[i])) continue;
                return this.formattedTextCache[i];
            }
            int dealBoardValue2 = this.dealBoardValue;
            this.dealBoardValue = (this.dealBoardValue + 1) % 48;
            this.dealBoardTexts[dealBoardValue2] = dealBoardText;
            this.dealBoardTable[dealBoardValue2] = dealBoardValue;
            this.formattedTextCache[dealBoardValue2] = MatrixStackUtilsAmount.getFontRenderer().formatText(dealBoardText, dealBoardValue);
            return this.formattedTextCache[dealBoardValue2];
        }
        return "";
    }

    private void handleInteger(int integerValue) {
        this.handle(this.integerHelper, integerValue);
    }

    public static void handleInstance(SpecialItemBuyer specialItemBuyer) {
        if (specialItemBuyer != null) {
            MinecraftClient instance = MinecraftClient.getInstance();
            DealBoard.handleExecuteThread(instance, () -> {
                Screen currentScreen = instance.currentScreen;
                if (currentScreen instanceof DealBoard) {
                    DealBoard dealBoard = (DealBoard)currentScreen;
                    dealBoard.handleLimitsWording(floorMod);
                } else {
                    currentScreenMatrixStack = currentScreen instanceof MatrixMatricesScreen ? currentScreen : null;
                    instance.setScreen((Screen)new DealBoard(currentScreenMatrixStack, specialItemBuyer));
                }
            });
        }
    }

    @Override
    public void renderCubeSchematic(DrawContext context, ButtonMin buttonMin) {
        if (this.matrixStackActive) {
            if (this.matrixStackHelper != null) {
                this.matrixStackHelper.renderAmountCube(context, buttonMin);
            }
        } else {
            int cubeSchematicLimit = buttonMin.selectedIndex;
            if (cubeSchematicLimit >= 0 && cubeSchematicLimit < inspectsShardAxeTypes.length) {
                ElseMaxData elseMaxData;
                View fakessMax = this.getFakessMax(cubeSchematicLimit);
                float cubeSchematicValue = buttonMin.cubeSchematicAmount2Cube < 200.0f ? 7.0f : 10.0f;
                float cubeSchematicValue2 = buttonMin.cubeSchematicAmount + buttonMin.cubeSchematicAmount3Cube - cubeSchematicValue;
                ElseMaxData elseMaxData2 = elseMaxData = fakessMax == null ? null : fakessMax.scanData.getRanked();
                if (elseMaxData == null) {
                    if (buttonMin.guidePackageFlag) {
                        this.spendsRankedFlag = false;
                    }
                    this.renderScanPress(context, buttonMin, cubeSchematicLimit, fakessMax);
                } else {
                    boolean cubeFlag;
                    boolean cubeSchematicFlag = !this.previewRail.getNonMaxFlag().isAmount() && !this.formatFakeFakes(fakessMax).isEmpty();
                    float max3 = Math.max(0.0f, buttonMin.cubeSchematicAmount2Cube - cubeSchematicValue * 2.0f - 18.0f);
                    float cubeSchematicValue4 = cubeSchematicValue2 - (buttonMin.cubeSchematicAmount + cubeSchematicValue) - (cubeSchematicFlag ? 15.0f : 0.0f) - this.getAmount(fakessMax, max3, false) - 8.0f - 13.0f - 3.0f;
                    boolean bl = cubeFlag = cubeSchematicValue4 < 32.0f;
                    if (buttonMin.guidePackageFlag) {
                        boolean bl2 = this.spendsRankedFlag = cubeFlag && cubeSchematicFlag;
                    }
                    if (cubeSchematicFlag && !cubeFlag) {
                        float matrixStackValue = cubeSchematicValue2 - 11.0f;
                        String formatTextsAmounts = this.formatTextsAmounts(this.rankedDestructText, buttonMin.cubeSchematicAmount2Cube - cubeSchematicValue * 2.0f, 0.82f);
                        MatrixStackUtilsRelease.handle(formatTextsAmounts, buttonMin.cubeKnifeAmount + cubeSchematicValue, matrixStackValue, 11.0f, 0.82f, -7630437);
                        cubeSchematicValue2 = matrixStackValue - 4.0f;
                    }
                    float amountCube = this.getAmountCube(context, buttonMin, fakessMax, elseMaxData, cubeSchematicValue, cubeFlag);
                    this.renderDurabilityPage(context, buttonMin, fakessMax, cubeSchematicValue, amountCube + 8.0f, cubeSchematicValue2);
                }
            }
        }
    }

    private View getFakessMax(int index) {
        if (index >= 0 && index < inspectsShardAxeTypes.length) {
            MaxDataOver dealScan = this.specialItemBuyer.getDealScan(inspectsShardAxeTypes[index]);
            if (dealScan == null) {
                this.dealBoardMaxFakess[index] = null;
                return null;
            }
            ComparingUtils.Rules rules = this.maxDataThumbs != null ? this.maxDataThumbs : this.specialItemBuyer.getCurrentRules();
            long fakessValue = Math.max(0L, this.currentMillis - dealScan.scannedAtMs()) / 1000L;
            View fakessMax = this.dealBoardMaxFakess[index];
            if (fakessMax == null || fakessMax.maxData != dealScan || fakessMax.snapshotTime != fakessValue || !fakessMax.rules.equals(rules)) {
                this.dealBoardMaxFakess[index] = fakessMax = new View(dealScan, ElseMaxUtils.getLeftSeconds(dealScan, rules, this.currentMillis), rules, fakessValue, this.currentMillis);
            }
            return fakessMax;
        }
        return null;
    }

    @Override
    public void handleMatrixStack(ButtonMin buttonMin, double matrixStackValue, double mouseReleasedValue, int button) {
        if (this.matrixStackActive && this.matrixStackHelper != null) {
            this.matrixStackHelper.handle(matrixStackValue, mouseReleasedValue, button);
        }
    }

    private static void handleExecuteThread(MinecraftClient client, Runnable runnable) {
        if (client.isOnThread()) {
            runnable.run();
        } else {
            client.execute(runnable);
        }
    }

    private static void handle(String dealBoardText, float dealBoardValue, float dealBoardBound, float materialFactor, float matrixStackValue, int dealBoardValue5) {
        MatrixStackUtilsRelease.handle(dealBoardText, MatrixStackUtilsAmount.getAmount(dealBoardValue - MatrixStackUtilsRelease.getAmount(dealBoardText, matrixStackValue)), dealBoardBound, materialFactor, matrixStackValue, dealBoardValue5);
    }

    private void render(DrawContext context, float dealBoardValue, float dealBoardValue2, float sideWalkAmount, int matrixStackValue, String dealBoardText, String matrixStackText, int dealBoardValue5) {
        float configsLikeValue = MatrixStackUtilsAmount.getAmount(dealBoardValue2 + 4.0f);
        MatrixPeekUtilsRender.renderMatrixPeek(context, dealBoardValue, configsLikeValue, 5.0f, 5.0f, 2.5f, matrixStackValue);
        this.handle(dealBoardValue + 5.0f + 6.0f, dealBoardValue2, sideWalkAmount - 5.0f - 6.0f, dealBoardText, matrixStackText, dealBoardValue5);
    }

    private void updateElseMax() {
        this.elseMaxData = null;
    }

    private void updateMatrixStack() {
        if (this.matrixStackHelper == null) {
            this.matrixStackHelper = new MatrixStackHelper(this.getGeneralSpecial());
        }
        this.updateElseMax();
        this.matrixStackActive = true;
        this.previewRail.updateFadeCrossfade();
    }

    @Override
    public float getAmount() {
        return 340.0f;
    }

    @Override
    protected void updateMatrixStack3() {
        super.updateMatrixStack3();
        if (this.matrixStackHelper != null) {
            this.matrixStackHelper.updateGlfwListening();
        }
        currentScreenMatrixStack = null;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void renderMatrixPop(DrawContext context, ItemStack itemStack, float matrixPopValue, float matrixPopValue2) {
        if (itemStack != null && !itemStack.isEmpty()) {
            Matrix3x2fStack matrices = context.getMatrices();
            matrices.pushMatrix();
            try {
                matrices.translate(matrixPopValue, matrixPopValue2);
                DrawMatricesUtils.renderMatricesMatrix(context, itemStack, 0, 0, 16);
            } finally {
                matrices.popMatrix();
            }
        }
    }

    @Override
    public boolean canAmountMatrix(ButtonMin buttonMin, double matrixValue, double matrixValue2, double matrixStackValue) {
        if (this.matrixStackActive) {
            if (this.matrixStackHelper != null) {
                this.matrixStackHelper.handleMax(matrixStackValue);
            }
            return true;
        }
        this.pagePanelAnim.handleAmount(matrixStackValue, 24.0f);
        return true;
    }

    private float getAmount(View view, float dealBoardValue, boolean dealBoardFlag) {
        float dealBoardTotal = 19.0f + (dealBoardFlag ? 16.0f : 22.0f) + 9.0f - 2.0f;
        if (!dealBoardFlag) {
            dealBoardTotal += 13.0f;
        }
        if (DealBoard.canDidnScan(view, dealBoardValue, DealBoard.getDidnScan(view, dealBoardValue, dealBoardFlag))) {
            dealBoardTotal += 22.0f;
        }
        return dealBoardTotal;
    }

    private String formatText(int index) {
        while (this.dealBoardStringList.size() <= index) {
            this.dealBoardStringList.add("row:" + this.dealBoardStringList.size());
        }
        return this.dealBoardStringList.get(index);
    }

    @Override
    public float getSchematicMaterialsAmount() {
        return 560.0f;
    }

    @Override
    public boolean isClericLimits() {
        return this.matrixStackActive;
    }

    private void updateDestructedDeal() {
        if (!this.matrixStackActive) {
            ElseMaxData elseMaxData;
            View fakessMax = this.getFakessMax(floorMod);
            ElseMaxData elseMaxData2 = elseMaxData = fakessMax == null ? null : fakessMax.scanData.getRanked();
            if (elseMaxData != null && !this.specialItemBuyer.isRunning()) {
                long timeMillis = System.currentTimeMillis();
                if (ElseMaxUtils.canScanned(fakessMax.scanData, timeMillis)) {
                    this.updateElseMax();
                } else if (FormatFakesUtils.getSecondsLeft(elseMaxData, fakessMax.scanData.scannedAtMs(), timeMillis) <= 0L) {
                    this.updateElseMax();
                    DisabledEnabled.getInstance().handleDisabledEnabled(DEAL_BOARD, "That one self-destructed. Press Scan again.", false);
                } else if (!elseMaxData.equals(this.elseMaxData) || timeMillis - this.timeMillis > 2500L) {
                    this.elseMaxData = elseMaxData;
                    this.timeMillis = timeMillis;
                } else if (timeMillis - this.timeMillis >= 400L) {
                    this.updateElseMax();
                    SpecialItemBuyer specialItemBuyer = this.specialItemBuyer;
                    int floorMod2 = floorMod;
                    specialItemBuyer.onBoardBuyPressed(elseMaxData, () -> DealBoard.handleInstance(specialItemBuyer, floorMod2));
                }
            } else {
                this.updateElseMax();
            }
        }
    }

   private String formatFakeFakes(DealBoard.View maxFakes) {
      int fakeValue = this.getNextInteger();
      if (maxFakes == this.maxFakes && fakeValue == this.fakeValue) {
         return this.joinFakeFakes;
      } else {
         this.maxFakes = maxFakes;
         this.fakeValue = fakeValue;
         MaxDataOver scanData = maxFakes.scanData;
         ArrayList arrayList = new ArrayList(4);
         if (scanData.fakes() > 0) {
            arrayList.add(formatText(scanData.fakes(), "fake"));
         }

         if (scanData.unread() > 0) {
            arrayList.add(scanData.unread() + " couldn't be read");
         }

         if (scanData.tooShort() > 0) {
            arrayList.add(scanData.tooShort() + " under " + (fakeValue <= 0 ? "your Min Time Left" : DaysHoursUtils.formatText(fakeValue * 60L)));
         }

         if (scanData.overPrice() > 0) {
            arrayList.add(scanData.overPrice() + " over Max Price");
         }

         if (scanData.overBudget() > 0) {
            arrayList.add(scanData.overBudget() + " over budget");
         }

         this.joinFakeFakes = String.join("  ·  ", arrayList);
         this.rankedDestructText = "Skipped " + this.joinFakeFakes;
         return this.joinFakeFakes;
      }
   }

    private static String formatText(ElseMaxData elseMaxData) {
        return FormatFakesUtils.formatSecondsPrice(elseMaxData);
    }

    @Override
    public float getSettingsCleric() {
        if (this.matrixStackActive) {
            return 0.0f;
        }
        this.updateMaxAmount();
        return this.maxContentWidth;
    }

   private static ItemStack getNetheriteIngot(ShardAxeType shardAxeType) {
      Item item = switch (shardAxeType.getShovelPickaxeType()) {
         case PICKAXE -> Items.NETHERITE_PICKAXE;
         case AXE -> Items.NETHERITE_AXE;
         case SHOVEL -> Items.NETHERITE_SHOVEL;
         case OTHER -> Items.NETHERITE_INGOT;
      };
      ItemStack itemStack = new ItemStack(item);
      itemStack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
      return itemStack;
   }

    @Override
    public boolean canMaxAmount(ScannedSkipped scannedSkipped, double dealBoardValue, double dealBoardValue2, double d) {
        this.limitsPanelAnim.handleAmount(d, 24.0f);
        return true;
    }

    private String formatLittleTime() {
        int noneLittleValue = this.getNextInteger();
        if (noneLittleValue != this.noneLittleValue) {
            this.noneLittleValue = noneLittleValue;
            this.littleText = noneLittleValue <= 0 ? "None" : DaysHoursUtils.formatText((long)noneLittleValue * 60L);
            this.littleTimeText = noneLittleValue <= 0 ? "Too little time" : "Under " + this.littleText;
        }
        return this.littleText;
    }

    private boolean isModMax() {
        View fakessMax = this.getFakessMax(floorMod);
        return fakessMax != null && fakessMax.scanData.getRanked() != null && ElseMaxUtils.canScanned(fakessMax.scanData, this.currentMillis);
    }

    @Override
    public float getMax() {
        this.updateMaxAmount();
        return this.maxColumnWidth;
    }

    private static String formatText(int dealBoardValue, String dealBoardText) {
        return dealBoardValue + " " + dealBoardText + (dealBoardValue == 1 ? "" : "s");
    }

    @Override
    public int getShowSchematics() {
        return this.matrixStackActive ? 0 : inspectsShardAxeTypes.length;
    }

    private void renderScanPress(DrawContext context, ButtonMin buttonMin, int pressValue, View view) {
        String dealBoardText;
        String pressText;
        Identifier identifier;
        if (view == null) {
            if (this.scanCartFlag) {
                identifier = IcoGenUtils.getIdentifier("shopping-cart");
                pressText = "Scanning /ah";
                dealBoardText = this.workingCartText.isEmpty() ? null : this.workingCartText;
            } else {
                identifier = IcoGenUtils.getIdentifier("shopping-cart");
                pressText = "No scan yet";
                dealBoardText = "Press Scan to check /ah";
            }
        } else if (!view.scanData.opened()) {
            identifier = IcoGenUtils.getIdentifier("x");
            pressText = "The auction house didn't open";
            dealBoardText = "Wait a moment, then press Scan again";
        } else if (view.scanData.listings() == 0 && view.scanData.fakes() == 0 && view.scanData.unread() == 0) {
            identifier = IcoGenUtils.getIdentifier("package");
            pressText = "No listings on /ah right now";
            dealBoardText = "Press Scan again later";
        } else if (view.scanData.listings() == 0 && view.scanData.unread() > 0) {
            identifier = IcoGenUtils.getIdentifierForString("cross");
            pressText = "Couldn't read the listings";
            dealBoardText = "Check Self Destruct Word and Price Keyword in More settings";
        } else if (view.scanData.listings() == 0) {
            identifier = IcoGenUtils.getIdentifierForString("shield");
            pressText = "Only fakes on /ah right now";
            dealBoardText = "Fakes are never bought. Press Scan again later";
        } else {
            identifier = IcoGenUtils.getIdentifierForString("shield");
            pressText = "Nothing fits your limits";
            dealBoardText = this.formatFakeFakes(view).isEmpty() ? "Change your limits in More settings" : this.rankedDestructText;
        }
        float dealBoardBound = Math.max(0.0f, buttonMin.cubeSchematicAmount2Cube - 16.0f);
        MatrixStackUtilsRelease.render(context, buttonMin.cubeKnifeAmount, buttonMin.cubeSchematicAmount, buttonMin.cubeSchematicAmount2Cube, buttonMin.cubeSchematicAmount3Cube, identifier, this.formatTextsAmounts(pressText, dealBoardBound, 1.0f), dealBoardText == null ? null : this.formatTextsAmounts(dealBoardText, dealBoardBound, 0.82f));
    }

    @Override
    public boolean isFlag() {
        return true;
    }

    @Override
    public String formatSchematicsText() {
        MaxDataOver maxData;
        int limitsValue = this.previewRail.getFadeValue();
        MaxDataOver maxDataOver = maxData = !this.matrixStackActive && limitsValue >= 0 && limitsValue < inspectsShardAxeTypes.length ? this.specialItemBuyer.getDealScan(inspectsShardAxeTypes[limitsValue]) : null;
        if (this.listing != null && limitsValue == this.limitsValue && this.scanCartFlag == this.schematicsActive && this.matrixStackActive == this.limitsWordingFlag && maxData == this.maxData && this.workingScannedText.equals(this.limitsWordingText) && this.currentMillis - this.limitsWordingTime < 400L) {
            return this.listing;
        }
        this.limitsValue = limitsValue;
        this.schematicsActive = this.scanCartFlag;
        this.limitsWordingFlag = this.matrixStackActive;
        this.maxData = maxData;
        this.limitsWordingText = this.workingScannedText;
        this.limitsWordingTime = this.currentMillis;
        this.listing = this.matrixStackActive ? SETTINGS_LIMITS_SPEED : (this.scanCartFlag ? (this.workingCartText.isEmpty() ? "Working..." : this.workingCartText) : (!this.workingScannedText.isEmpty() ? this.workingScannedText : (maxData == null ? "Not scanned yet. Press Scan." : "Scanned " + FormatFakesUtils.formatTextForLong(maxData.scannedAtMs(), this.currentMillis) + "  \u00b7  " + DealBoard.formatText(maxData.pages(), "page") + "  \u00b7  " + DealBoard.formatText(maxData.listings(), "listing"))));
        return this.listing;
    }

    private void updateMaxAmount() {
        float amount = Math.min(560.0f, Math.max(220.0f, (float)this.width - 24.0f)) - 24.0f;
        if (amount != this.lastAvailableWidth) {
            float floor2;
            this.lastAvailableWidth = amount;
            float dealBoardValue = 16.0f;
            float min2 = Math.min(1.0f, (amount - dealBoardValue) / 520.0f);
            float max = (float)Math.floor(Math.max(96.0f, 128.0f * min2));
            if (amount - dealBoardValue - max - (floor2 = (float)Math.floor(Math.max(120.0f, 140.0f * min2))) >= 210.0f) {
                this.maxColumnWidth = max;
                this.maxContentWidth = floor2;
            } else {
                this.maxColumnWidth = (float)Math.floor(Math.max(96.0f, (amount - 8.0f) * 128.0f / 380.0f));
                this.maxContentWidth = 0.0f;
            }
        }
    }

    private static boolean canDidnScan(View view, float didnScanValue, float matrixStackValue) {
        return didnScanValue < MatrixStackUtilsRelease.getAmount(view.didnOpenTexts[0], matrixStackValue) + 12.0f + view.scanAmount;
    }

   private String formatLimitText() {
      int limitValue = this.nextLimit.getValue();
      if (limitValue != this.limitValue) {
         this.limitValue = limitValue;
         this.limitMaxText = limitValue <= 0 ? "No limit" : formatText((long)limitValue);
      }

      return this.limitMaxText;
   }

    @Override
    public void renderThumbsInspects(DrawContext context, int index2, float thumbsInspectsValue, float thumbsInspectsValue2, float thumbsInspectsValue3) {
        if (index2 >= 0 && index2 < inspectsShardAxeTypes.length) {
            DealBoard.renderMatrixPop(context, this.dealBoardItemStacks[index2], thumbsInspectsValue + (thumbsInspectsValue3 - 16.0f) / 2.0f, thumbsInspectsValue2 + (thumbsInspectsValue3 - 16.0f) / 2.0f);
        }
    }

    private void handleIntegerForInt(int integerValue) {
        if (this.nextInteger != null) {
            this.nextInteger.handleMax(DealBoardUtils.getValueForIntFlag(this.nextInteger.getValue(), integerValue, DealBoard.isPressedWindow(), this.nextInteger.getMaxValue()));
            this.updateElseMax();
        }
    }

    private void handleFlagMax(View view, float dealBoardValue, float dealBoardValue2) {
        float amount;
        float dealBoardValue3 = 8.0f;
        float maxSpendAmounts = Math.max(view.viewMaxWidth, this.getSpendAmounts(0));
        float max2 = Math.max(view.ceilViewBound, this.getSpendAmounts(1));
        float max3 = Math.max(view.column3Width, this.getSpendAmounts(3));
        float max4 = Math.max(view.column4Width, this.getSpendAmounts(4));
        float max5 = Math.max(view.viewAmount, this.getSpendAmounts(5));
        float dealBoardValue4 = maxSpendAmounts + dealBoardValue3 + max2 + dealBoardValue3;
        float pilotStatusBound = Math.max(view.column2Width, this.getSpendAmounts(2));
        float dealBoardBound = view.column2Width + 5.0f + 14.0f;
        float dealBoardLimit = Math.max(pilotStatusBound, dealBoardBound);
        this.durabilityPageActive = true;
        this.extraColumnVisible = true;
        this.dealBoardActive = true;
        if (this.getFlag(dealBoardValue2, dealBoardValue4, max3, max4, max5) < dealBoardLimit) {
            this.extraColumnVisible = false;
        }
        if (this.getFlag(dealBoardValue2, dealBoardValue4, max3, max4, max5) < dealBoardLimit) {
            this.dealBoardActive = false;
        }
        if (!this.dealBoardActive) {
            this.extraColumnVisible = true;
            if (this.getFlag(dealBoardValue2, dealBoardValue4, max3, max4, max5) < pilotStatusBound) {
                this.extraColumnVisible = false;
            }
        }
        if (this.getFlag(dealBoardValue2, dealBoardValue4, max3, max4, max5) < pilotStatusBound) {
            this.durabilityPageActive = false;
        }
        if (!this.durabilityPageActive && !this.dealBoardActive && !this.extraColumnVisible && this.getFlag(dealBoardValue2, dealBoardValue4, max3, max4, max5) >= dealBoardLimit) {
            this.dealBoardActive = true;
        }
        float dealBoardValue5 = this.getFlag(dealBoardValue2, dealBoardValue4, max3, max4, max5);
        this.column1X = dealBoardValue + maxSpendAmounts + dealBoardValue3 + max2;
        this.column2X = this.column1X + dealBoardValue3;
        this.dealBoardAmount = this.column2X + view.column2Width + 5.0f;
        this.detailPanelWidth = this.dealBoardActive ? Math.min(64.0f, dealBoardValue5 - view.column2Width - 5.0f) : 0.0f;
        this.column5X = amount = dealBoardValue + dealBoardValue2;
        if (this.extraColumnVisible) {
            amount -= max5 + dealBoardValue3;
        }
        this.column4X = amount;
        if (this.durabilityPageActive) {
            amount -= max4 + dealBoardValue3;
        }
        this.column3X = amount;
    }

    private void updateSpecialBuyer() {
        if (!this.matrixStackActive && !this.specialItemBuyer.isRunning()) {
            this.updateElseMax();
            SpecialItemBuyer specialItemBuyer = this.specialItemBuyer;
            int floorMod2 = floorMod;
            specialItemBuyer.onBoardScanPressed(() -> DealBoard.handleInstance(specialItemBuyer, floorMod2));
            this.previewRail.updateFadeCrossfade();
        }
    }

    private void updateMatrixStackMatrixStackHelper() {
        if (this.matrixStackHelper != null) {
            this.matrixStackHelper.updateGlfwListening();
        }
        this.matrixStackActive = false;
        this.previewRail.handleCrossfadeFlag(floorMod, false);
        this.previewRail.updateFadeCrossfade();
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public void renderSkippedLim(DrawContext context, ScannedSkipped scannedSkipped) {
        float skippedLimValue4;
        float sideBuildingAmount = scannedSkipped.sideBuildingAmount;
        float sideWalkAmount = scannedSkipped.sideWalkAmount;
        int skippedLimValue = this.previewRail.getFadeValue();
        View fakessMax = this.getFakessMax(skippedLimValue);
        this.skippedLimActive = scannedSkipped.skippedLimActive && scannedSkipped.canScannedSkipped(scannedSkipped.hoverX, scannedSkipped.scannedSkippedAmount);
        this.limitsPanelAnim.handleMaxAmount(this.skippedLimAmount, scannedSkipped.skippedLimAmount);
        float skippedLimValue2 = MatrixStackUtilsAmount.getAmount(this.limitsPanelAnim.getDisplayedScroll());
        float sideBuildingValue = scannedSkipped.skippedScannedAmount - skippedLimValue2;
        MatrixStackUtilsRelease.renderScissorEnable(context, sideBuildingAmount - 2.0f, scannedSkipped.skippedScannedAmount, sideWalkAmount + 4.0f, scannedSkipped.skippedLimAmount);
        try {
            float skippedLimTotal = DealBoard.getAmount(context, sideBuildingAmount, sideWalkAmount, sideBuildingValue, "Skipped");
            if (fakessMax == null) {
                MatrixStackUtilsRelease.handle("Not scanned yet", sideBuildingAmount, skippedLimTotal, 13.0f, 0.82f, -11117467);
                skippedLimTotal += 13.0f;
            } else {
                int skippedLimCounter = 0;
                MaxDataOver scanData = fakessMax.scanData;
                if (scanData.fakes() > 0) {
                    this.render(context, sideBuildingAmount, skippedLimTotal, sideWalkAmount, -1750963, "Fakes", fakessMax.fakesReadText, fakesReadValue);
                    skippedLimTotal += 13.0f;
                    ++skippedLimCounter;
                }
                if (scanData.unread() > 0) {
                    this.render(context, sideBuildingAmount, skippedLimTotal, sideWalkAmount, -1535700, "Couldn't read", fakessMax.readCouldnText, -1535700);
                    skippedLimTotal += 13.0f;
                    ++skippedLimCounter;
                }
                if (scanData.tooShort() > 0) {
                    this.render(context, sideBuildingAmount, skippedLimTotal, sideWalkAmount, -1535700, this.formatLittleText(), fakessMax.priceReadText, -1535700);
                    skippedLimTotal += 13.0f;
                    ++skippedLimCounter;
                }
                if (scanData.overPrice() > 0) {
                    this.render(context, sideBuildingAmount, skippedLimTotal, sideWalkAmount, -7630437, "Over Max Price", fakessMax.priceMaxText, -5854026);
                    skippedLimTotal += 13.0f;
                    ++skippedLimCounter;
                }
                if (scanData.overBudget() > 0) {
                    this.render(context, sideBuildingAmount, skippedLimTotal, sideWalkAmount, -7630437, "Over budget", fakessMax.budgetSkippedText, -5854026);
                    skippedLimTotal += 13.0f;
                    ++skippedLimCounter;
                }
                if (skippedLimCounter == 0) {
                    MatrixStackUtilsRelease.handle("Nothing skipped", sideBuildingAmount, skippedLimTotal, 13.0f, 0.82f, skippedNothingValue);
                    skippedLimTotal += 13.0f;
                }
                if (scanData.fakes() > 0) {
                    MatrixStackUtilsRelease.handle(this.formatTextsAmounts("Fakes are never bought.", sideWalkAmount, 0.82f), sideBuildingAmount, skippedLimTotal, 13.0f, 0.82f, -11117467);
                    skippedLimTotal += 13.0f;
                }
                if (scanData.unread() > 0) {
                    MatrixStackUtilsRelease.handle(this.formatTextsAmounts("Check Server Wording.", sideWalkAmount, 0.82f), sideBuildingAmount, skippedLimTotal, 13.0f, 0.82f, -11117467);
                    skippedLimTotal += 13.0f;
                }
            }
            float matrixStackValue = DealBoard.getAmount(context, sideBuildingAmount, sideWalkAmount, skippedLimTotal + 12.0f, "Your limits");
            if (this.nextLimit != null) {
                matrixStackValue = this.getMinusPlus(context, scannedSkipped, "lim:price", "lim:price-", sideBuildingAmount, matrixStackValue, sideWalkAmount, "Max Price", this.formatLimitText(), this.intConsumer, this.maxPriceStepConsumer);
            }
            if (this.nextInteger != null) {
                matrixStackValue = this.getMinusPlus(context, scannedSkipped, "lim:min", "lim:min-", sideBuildingAmount, matrixStackValue, sideWalkAmount, "Min Time Left", this.formatLittleTime(), this.minTimeStepConsumer, this.dealBoardIntConsumer);
            }
            if (this.integerHelper != null) {
                matrixStackValue = this.getMinusPlus(context, scannedSkipped, "lim:spend", "lim:spend-", sideBuildingAmount, matrixStackValue, sideWalkAmount, "Max Total Spend", this.formatLimitMax(), this.skippedLimIntConsumer, this.maxSpendStepConsumer);
            }
            MatrixStackUtilsRelease.handle(this.formatTextsAmounts(SHIFT_CLICK_SMALL, sideWalkAmount, 0.82f), sideBuildingAmount, matrixStackValue, 13.0f, 0.82f, -11117467);
            skippedLimValue4 = matrixStackValue + 13.0f;
        } finally {
            context.disableScissor();
        }
        this.skippedLimAmount = skippedLimValue4 + skippedLimValue2 - scannedSkipped.skippedScannedAmount;
        MatrixStackUtilsRelease.render(context, sideBuildingAmount + sideWalkAmount, scannedSkipped.skippedScannedAmount + 2.0f, Math.max(0.0f, scannedSkipped.skippedLimAmount - 4.0f), this.limitsPanelAnim);
    }

    private void handleIntegerNextLimit(int integerValue) {
        this.handle(this.nextLimit, integerValue);
    }

    private void handleModLimits(int modLimitsValue) {
        if (!this.matrixStackActive) {
            int floorMod2 = Math.floorMod(modLimitsValue, inspectsShardAxeTypes.length);
            this.previewRail.handleCrossfadeFlag(floorMod2, true);
            floorMod = floorMod2;
            this.updateElseMax();
        }
    }

    @Override
    public void handleThumbsAmount(float thumbsValue) {
        this.currentMillis = System.currentTimeMillis();
        this.maxDataThumbs = this.specialItemBuyer.getCurrentRules();
        this.scanCartFlag = this.specialItemBuyer.isRunning();
        String thumbsText = this.scanCartFlag ? this.specialItemBuyer.getStatusText() : "";
        this.workingCartText = thumbsText == null ? "" : thumbsText;
        this.workingScannedText = this.specialItemBuyer.getRecentResultMessage(this.currentMillis);
        this.scanSettingsFlag = false;
        for (int i = 0; i < inspectsShardAxeTypes.length; ++i) {
            this.scanSettingsFlag |= this.getFakessMax(i) != null;
        }
        int value = this.previewRail.getFadeValue();
        if (value != this.lastThumbsValue) {
            this.lastThumbsValue = value;
            this.pagePanelAnim.handleAmountMax(0.0f);
        }
        this.pagePanelAnim.handleAmountMax(thumbsValue, this.previewRail.getButtonMin().thumbsActive);
        this.limitsPanelAnim.handleAmountMax(thumbsValue, this.skippedLimActive);
        this.thumbsActive = false;
        if (this.elseMaxData != null) {
            View fakessMax = this.getFakessMax(floorMod);
            if (this.scanCartFlag || this.currentMillis - this.timeMillis > 2500L || fakessMax == null || !this.elseMaxData.equals(fakessMax.scanData.getRanked()) || ElseMaxUtils.canScanned(fakessMax.scanData, this.currentMillis)) {
                this.updateElseMax();
            }
        }
    }

    private static float getAmount(DrawContext context, float dealBoardValue, float sideWalkAmount, float sideBuildingValue, String dealBoardText) {
        MatrixStackUtilsAmount.renderRoot(context, dealBoardText, dealBoardValue, sideBuildingValue, sideWalkAmount);
        return sideBuildingValue + 12.0f + 5.0f;
    }

    private static float getDidnScan(View view, float didnScanValue, boolean didnScanFlag) {
        if (!didnScanFlag) {
            return 2.0f;
        }
        float didnScanDivisor = MatrixStackUtilsRelease.getAmount(view.didnOpenTexts[0], 1.0f);
        if (didnScanDivisor <= 0.0f) {
            return 1.4f;
        }
        float didnScanLimit = (didnScanValue - 12.0f - view.scanAmount) / didnScanDivisor;
        return didnScanLimit >= 1.0f ? Math.min(1.4f, didnScanLimit) : Math.max(1.0f, Math.min(1.4f, didnScanValue / didnScanDivisor));
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderDurabilityPage(DrawContext context, ButtonMin buttonMin, View view, float durabilityPageValue, float matrixStackValue, float durabilityPageValue3) {
        boolean guidePackageFlag = buttonMin.guidePackageFlag;
        float durabilityPageValue4 = buttonMin.cubeKnifeAmount + durabilityPageValue;
        float durabilityPageValue5 = buttonMin.cubeSchematicAmount2Cube - durabilityPageValue * 2.0f;
        float amount = matrixStackValue + 13.0f + 3.0f;
        float max = Math.max(0.0f, durabilityPageValue3 - amount);
        if (max < 16.0f) {
            if (guidePackageFlag) {
                this.pagePanelAnim.handleMaxAmount(0.0f, 0.0f);
            }
        } else {
            this.handleFlagMax(view, durabilityPageValue4, durabilityPageValue5);
            int durabilityPageValue6 = -11117467;
            MatrixStackUtilsRelease.handle(pageDurabilityTexts[0], durabilityPageValue4, matrixStackValue, 13.0f, 0.75f, durabilityPageValue6);
            DealBoard.handle(pageDurabilityTexts[1], this.column1X, matrixStackValue, 13.0f, 0.75f, durabilityPageValue6);
            MatrixStackUtilsRelease.handle(pageDurabilityTexts[2], this.column2X, matrixStackValue, 13.0f, 0.75f, durabilityPageValue6);
            DealBoard.handle(pageDurabilityTexts[3], this.column3X, matrixStackValue, 13.0f, 0.75f, durabilityPageValue6);
            if (this.durabilityPageActive) {
                DealBoard.handle(pageDurabilityTexts[4], this.column4X, matrixStackValue, 13.0f, 0.75f, durabilityPageValue6);
            }
            if (this.extraColumnVisible) {
                DealBoard.handle(pageDurabilityTexts[5], this.column5X, matrixStackValue, 13.0f, 0.75f, durabilityPageValue6);
            }
            float rootDivisor = MatrixPeekUtilsRender.getAmount();
            MatrixPeekUtilsRender.renderMatrixPeek(context, durabilityPageValue4 - 4.0f, MatrixStackUtilsAmount.getAmount(matrixStackValue + 13.0f), durabilityPageValue5 + 8.0f, rootDivisor, CardMatrixUtils.getValueInt());
            float durabilityPageValue8 = 0.0f;
            if (guidePackageFlag) {
                this.pagePanelAnim.handleMaxAmount((float)view.rankedCount * 16.0f, max);
                this.thumbsActive = true;
                this.cubeAmount = buttonMin.cubeKnifeAmount + buttonMin.cubeSchematicAmount2Cube - 5.0f;
                this.durabilityPageAmount = amount;
                this.pageWidth = max;
                durabilityPageValue8 = MatrixStackUtilsAmount.getAmount(this.pagePanelAnim.getDisplayedScroll());
            }
            if (!(max <= 1.0f) && view.rankedCount != 0) {
                int max9 = Math.max(0, (int)Math.floor(durabilityPageValue8 / 16.0f));
                int durabilityPageLimit = Math.min(view.rankedCount - 1, (int)Math.floor((durabilityPageValue8 + max) / 16.0f));
                MatrixStackUtilsRelease.renderScissorEnable(context, buttonMin.cubeKnifeAmount, amount, buttonMin.cubeSchematicAmount2Cube, max);
                try {
                    for (int i = max9; i <= durabilityPageLimit; ++i) {
                        this.renderAmountTexts(context, buttonMin, guidePackageFlag, view, i, amount + (float)i * 16.0f - durabilityPageValue8, durabilityPageValue4, durabilityPageValue5, amount, amount + max);
                    }
                } finally {
                    context.disableScissor();
                }
            }
        }
    }

    @Override
    public boolean canMatrixStack(ButtonMin buttonMin, double matrixStackValue, double mouseY, int glfwValue) {
        return this.matrixStackActive && this.matrixStackHelper != null && this.matrixStackHelper.canAmountGlfw(matrixStackValue, mouseY, glfwValue);
    }

    @Override
    public String formatSoldBought(int soldBoughtLimit) {
        if (soldBoughtLimit >= 0 && soldBoughtLimit < inspectsShardAxeTypes.length) {
            View fakessMax = this.getFakessMax(soldBoughtLimit);
            return fakessMax != null ? fakessMax.fakesListingsText : "Not scanned";
        }
        return "";
    }

    private float getSpendAmounts(int index) {
        if (this.spendAmounts[index] < 0.0f) {
            this.spendAmounts[index] = MatrixStackUtilsRelease.getAmount(pageDurabilityTexts[index], 0.75f);
        }
        return this.spendAmounts[index];
    }

    static {
        SPENDS_COINS_TEXT = "This scan is over " + DaysHoursUtils.formatText(600L) + " old. Press Scan again to buy.";
        pageDurabilityTexts = new String[]{"#", "Price", "Time left", "Per hour", "Durability", "Page"};
    }

    private static final class View {
        final float scanAmount;
        final String scanText;
        final String[] viewTexts;
        final float viewMaxWidth;
        final String readCouldnText;
        final String fakesListingsText;
        final String fitsNothingText;
        final float ceilViewBound;
        final String[] didnOpenTexts;
        final MaxDataOver scanData;
        final String priceMaxText;
        final long snapshotTime;
        final MaxDataOver maxData;
        final long[] viewTable;
        final String[] timeTexts;
        final String priceReadText;
        final String scanFitsText;
        final ComparingUtils.Rules rules;
        final float viewAmount;
        final int rankedCount;
        final String[] elseTexts;
        final float column3Width;
        final float column2Width;
        final String budgetSkippedText;
        final float column4Width;
        final String[] pageNumberTexts;
        final String fakesReadText;
        final String[] fitsNothingTexts;

        String formatTextsTimes(int index, long viewValue) {
            if (this.viewTable[index] != viewValue || this.timeTexts[index] == null) {
                this.viewTable[index] = viewValue;
                this.timeTexts[index] = DaysHoursUtils.formatText(viewValue);
            }
            return this.timeTexts[index];
        }

        View(MaxDataOver maxData, MaxDataOver maxData2, ComparingUtils.Rules maxData3, long time, long viewValue) {
            this.maxData = maxData;
            this.scanData = maxData2;
            this.rules = maxData3;
            this.snapshotTime = time;
            List<ElseMaxData> ranked = maxData2.ranked();
            this.rankedCount = ranked.size();
            this.viewTexts = new String[this.rankedCount];
            this.fitsNothingTexts = new String[this.rankedCount];
            this.didnOpenTexts = new String[this.rankedCount];
            this.elseTexts = new String[this.rankedCount];
            this.pageNumberTexts = new String[this.rankedCount];
            this.timeTexts = new String[this.rankedCount];
            this.viewTable = new long[this.rankedCount];
            Arrays.fill(this.viewTable, -1L);
            float matrixStackValue = 0.82f;
            float viewBound = 0.0f;
            float max2 = 0.0f;
            float max3 = 0.0f;
            float max4 = 0.0f;
            float pilotStatusBound = 0.0f;
            float max6 = Math.max(MatrixStackUtilsRelease.getAmount("59m 59s", matrixStackValue), MatrixStackUtilsRelease.getAmount("23h 59m", matrixStackValue));
            for (int i = 0; i < this.rankedCount; ++i) {
                ElseMaxData elseMaxData = ranked.get(i);
                this.viewTexts[i] = Integer.toString(i + 1);
                this.fitsNothingTexts[i] = DealBoard.formatText(elseMaxData.price());
                this.didnOpenTexts[i] = FormatFakesUtils.formatPrice(elseMaxData, maxData2.scannedAtMs(), viewValue);
                this.elseTexts[i] = Math.round(Math.max(0.0, Math.min(1.0, elseMaxData.durability())) * 100.0) + "%";
                this.pageNumberTexts[i] = Integer.toString(elseMaxData.page());
                viewBound = Math.max(viewBound, MatrixStackUtilsRelease.getAmount(this.viewTexts[i], matrixStackValue));
                max2 = Math.max(max2, MatrixStackUtilsRelease.getAmount(this.fitsNothingTexts[i], matrixStackValue));
                max3 = Math.max(max3, MatrixStackUtilsRelease.getAmount(this.didnOpenTexts[i], matrixStackValue));
                max4 = Math.max(max4, MatrixStackUtilsRelease.getAmount(this.elseTexts[i], matrixStackValue));
                pilotStatusBound = Math.max(pilotStatusBound, MatrixStackUtilsRelease.getAmount(this.pageNumberTexts[i], matrixStackValue));
                max6 = Math.max(max6, MatrixStackUtilsRelease.getAmount(DaysHoursUtils.formatText(elseMaxData.secondsLeft()), matrixStackValue));
            }
            this.viewMaxWidth = (float)Math.ceil(viewBound);
            this.ceilViewBound = (float)Math.ceil(max2);
            this.column3Width = (float)Math.ceil(max3);
            this.column4Width = (float)Math.ceil(max4);
            this.viewAmount = (float)Math.ceil(pilotStatusBound);
            this.column2Width = (float)Math.ceil(max6);
            ElseMaxData ranked2 = maxData2.getRanked();
            this.fakesListingsText = ranked2 != null ? "Best " + this.didnOpenTexts[0] : (!maxData2.opened() ? "Didn't open" : (maxData2.listings() == 0 && maxData2.unread() > 0 ? "Couldn't read" : (maxData2.listings() == 0 && maxData2.fakes() > 0 ? "Only fakes" : (maxData2.listings() == 0 ? "No listings" : "Nothing fits"))));
            this.fitsNothingText = "BEST " + maxData2.kind().getCommandName().toUpperCase(Locale.ROOT);
            this.scanFitsText = ranked2 == null ? "" : "Buy for " + this.fitsNothingTexts[0];
            this.scanText = ranked2 == null ? "" : "Confirm " + this.fitsNothingTexts[0];
            this.scanAmount = ranked2 == null ? 0.0f : (float)Math.ceil(Math.max(Math.max(MatrixStackUtilsRelease.getAmount(this.scanFitsText, matrixStackValue), MatrixStackUtilsRelease.getAmount(this.scanText, matrixStackValue)), MatrixStackUtilsRelease.getAmount(DealBoard.SCAN, matrixStackValue))) + 18.0f;
            this.fakesReadText = Integer.toString(maxData2.fakes());
            this.readCouldnText = Integer.toString(maxData2.unread());
            this.priceReadText = Integer.toString(maxData2.tooShort());
            this.priceMaxText = Integer.toString(maxData2.overPrice());
            this.budgetSkippedText = Integer.toString(maxData2.overBudget());
        }
    }
}

