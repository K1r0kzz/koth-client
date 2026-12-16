/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.gui;

import dev.koth.engine.categories.bots.AutoBuilder;
import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.gui.ButtonBase;
import dev.koth.engine.gui.ButtonMin;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.gui.MatrixPeekUtilsRender;
import dev.koth.engine.gui.MatrixStackHelper;
import dev.koth.engine.gui.MatrixStackUtilsRelease;
import dev.koth.engine.gui.PreviewSchematic;
import dev.koth.engine.gui.PreviewText;
import dev.koth.engine.gui.RenderPillUtils;
import dev.koth.engine.render.CardMatrixUtils;
import dev.koth.engine.render.IcoGenUtils;
import dev.koth.engine.render.MatrixEspUtils;
import dev.koth.engine.render.MatrixStackUtilsAmount;
import dev.koth.engine.utils.AmountPreviewUtils;
import dev.koth.engine.utils.CardStatusUtilsActive;
import dev.koth.engine.utils.DoneMaxUtils;
import dev.koth.engine.utils.MaxMaterialsUtils;
import dev.koth.engine.utils.ScannedSkipped;
import dev.koth.engine.world.ElseBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

public final class SideNudgeSchematic
extends PreviewSchematic {
    private final Runnable sideBuyAction;
    private final Runnable back;
    private float scrollOffset;
    private static final int folderMaterialsValue = CardMatrixUtils.getValue(-7630437, -1750963, 0.65);
    private final Runnable refillSideAction;
    private final IntConsumer intConsumer;
    private final ButtonBase buttonBase;
    private final ButtonBase autoBuilderButtonReady;
    private final BooleanSetting booleanBase;
    private String checkingPlacedText;
    private static final int placedAllValue = CardMatrixUtils.getValue(-7630437, -8393375, 0.45);
    private String blocksText;
    private final Runnable stop;
    private final ButtonBase buttonReadyButtonBase;
    private final IntConsumer sideLookIntConsumer;
    private long lastNanoTime;
    private final ButtonBase sideNudgeButtonBase;
    private final Runnable crosshair;
    private final ButtonBase nudgeYMinusButton;
    private final Runnable viewGiveAction;
    private float contentHeight;
    private final ButtonBase buyMaterialsButton;
    private final Runnable cancel;
    private final ButtonBase autoBuilderBuilding;
    private static final String BUILDING = "Building";
    private final Runnable start;
    private long thumbsValue = 1000000000L;
    private static final Set<String> CANCEL_PREVIEW_SET = Set.of("Open Folder", "Refresh", "Show Materials", "Creative Materials Get", "Paste Schematic", "Preview Schematic", "Capture Snapshot", "Build Mode", "Auto Move", "Origin: Player", "Origin: Looking", "Nudge X+", "Nudge X-", "Nudge Y+", "Nudge Y-", "Nudge Z+", "Nudge Z-", "Rotation", "Mirror", "Restock When Empty", "Buy Materials", "Cancel Preview");
    private final ButtonBase nudgeXMinusButton;
    private final AutoBuilder autoBuilder;
    private final Runnable paste;
    private float skippedLimAmount;
    private final ButtonBase autoBuilderFolderDone;
    private String showText;
    private static final String[] sideCancelTexts = new String[]{"X", "Y", "Z"};
    private final Runnable mapPin;
    private final BooleanSetting autoBuilderSideRefill;
    private int showOriginValue = -1;
    private Object thumbsObject;
    private MaxMaterialsUtils.Summary typesTotal;
    private float thumbsAmount;
    private MatrixStackHelper matrixStackHelper;
    private final EnumSetting enumHelper;
    private boolean settingsMode;
    private static boolean showFlag;
    private final ButtonBase autoBuilderBuilderButton;
    private boolean schematicBuilderFlag;
    private String sideNudgeText;
    private String checkingCheckText;
    private final Runnable sideRefillAction;
    private final EnumSetting autoBuilderEnumReady;
    private State buildState;
    private int checkingPlacedValue;
    private final Runnable folder;
    private final ButtonBase nudgeYPlusButton;
    private String blocksPercentText;
    private final ButtonBase autoBuilderViewGive;
    private final Runnable giveViewAction;
    private final Runnable more = this::updateMatrixStackMatrixStackHelper;
    private String schematicsPickText;
    private String enumText;
    private static final String[] sideTexts;
    private String degreesText;
    private final Runnable[] actions;
    private String schematicsPickTextSchematics;
    private final ButtonBase nudgeZPlusButton;
    private String format;

    private static boolean isSingleplayerAbilities() {
        MinecraftClient instance = MinecraftClient.getInstance();
        return instance.isInSingleplayer() && instance.player != null && instance.player.getAbilities().creativeMode;
    }

    @Override
    public float getAmount() {
        return 372.0f;
    }

    private void updateStateBuilding() {
        if (this.buildState == State.READY || this.buildState == State.BUILDING) {
            SideNudgeSchematic.handle(this.autoBuilderViewGive);
        }
    }

    public static void handleScreenInstance(AutoBuilder autoBuilder) {
        if (autoBuilder != null) {
            try {
                autoBuilder.schematicBuilder.refreshFolderList();
            } catch (Throwable throwable) {
                // empty catch block
            }
            MinecraftClient instance = MinecraftClient.getInstance();
            instance.setScreen((Screen)new SideNudgeSchematic(instance.currentScreen, autoBuilder));
        }
    }

    @Override
    public void handleMatrixStack(ButtonMin buttonMin, double matrixStackValue, double mouseReleasedValue, int button) {
        if (this.settingsMode) {
            if (this.matrixStackHelper != null) {
                this.matrixStackHelper.handle(matrixStackValue, mouseReleasedValue, button);
            }
        } else {
            super.handleMatrixStack(buttonMin, matrixStackValue, mouseReleasedValue, button);
        }
    }

    private float getBlocksText(DrawContext context, ScannedSkipped scannedSkipped, float blocksValue) {
        long blocksLimit;
        int blocksValue2;
        int total;
        float sideBuilding = SideNudgeSchematic.getSideBuilding(context, scannedSkipped, blocksValue, BUILDING);
        float sideBuildingAmount = scannedSkipped.sideBuildingAmount;
        float sideWalkAmount = scannedSkipped.sideWalkAmount;
        int placed = CardStatusUtilsActive.getPlaced();
        String blocksText = placed + "|" + (total = CardStatusUtilsActive.getTotal()) + "|" + (blocksValue2 = CardStatusUtilsActive.getValue()) + "|" + (blocksLimit = DoneMaxUtils.isAmount() ? Math.round(DoneMaxUtils.getAmount()) : -1L);
        if (!blocksText.equals(this.blocksText)) {
            this.blocksText = blocksText;
            this.blocksPercentText = blocksValue2 + "%";
            this.sideNudgeText = blocksLimit > 0L ? "about " + DoneMaxUtils.formatDone(blocksLimit) + " left" : "";
            this.format = String.format(Locale.ROOT, "%,d of %,d blocks", placed, total);
        }
        MatrixStackUtilsRelease.handle(this.blocksPercentText, sideBuildingAmount, sideBuilding, 12.0f, 1.0f, -920587);
        if (!this.sideNudgeText.isEmpty()) {
            float blocksValue3 = MatrixStackUtilsRelease.getAmount(this.sideNudgeText, 0.82f);
            MatrixStackUtilsRelease.handle(this.sideNudgeText, sideBuildingAmount + sideWalkAmount - blocksValue3, sideBuilding, 12.0f, 0.82f, -7630437);
        }
        float configsLikeValue = MatrixStackUtilsAmount.getAmount(sideBuilding + 12.0f + 4.0f);
        MatrixPeekUtilsRender.renderMatrixPeek(context, sideBuildingAmount, configsLikeValue, sideWalkAmount, 2.0f, 1.0f, MatrixStackUtilsAmount.getValue(-1, 0.06f));
        float materialFactor = Math.max(2.0f, sideWalkAmount * CardStatusUtilsActive.getAmount());
        MatrixPeekUtilsRender.renderMatrixPeek(context, sideBuildingAmount, configsLikeValue, materialFactor, 2.0f, 1.0f, MatrixStackUtilsAmount.getValue(MatrixEspUtils.releaseRightValue, 0.9f));
        MatrixStackUtilsRelease.handle(this.format, sideBuildingAmount, configsLikeValue + 2.0f + 4.0f, 12.0f, 0.82f, -7630437);
        return configsLikeValue + 2.0f + 4.0f + 12.0f;
    }

    @Override
    public void handleFolderDone(PreviewText previewText) {
        if (this.settingsMode) {
            previewText.getClassPreviewText("back", "Back", this.back).getFlag().getClass073("done", "Done", this.back);
        } else if (this.buildState == State.EMPTY) {
            previewText.getText("kothengine/schematics").getFlag().getClass073("folder", "Open folder", this.folder);
        } else {
            previewText.getClassPreviewText("folder", "Open folder", this.folder).getClassPreviewText("more", "More settings", this.more).getFlag();
            if (this.buildState == State.BUILDING) {
                previewText.getClassPreviewText("stop", "Stop building", this.stop);
            } else {
                if (this.buildState != State.NONE && this.autoBuilderBuilderButton != null) {
                    previewText.getClassPreviewText("cancel", "Cancel preview", this.cancel);
                }
                if (this.buildState == State.READY && SideNudgeSchematic.isInSingleplayer() && this.autoBuilderFolderDone != null) {
                    previewText.getClassPreviewText("paste", "Paste", this.paste);
                }
                if (this.buildState == State.READY) {
                    previewText.getClass073("start", "Start building", this.start);
                } else {
                    previewText.getClassPreviewText("start", "Start building", this.start);
                }
            }
        }
    }

    private float getSideLook(DrawContext context, ScannedSkipped scannedSkipped, float sideLookValue, boolean sideLookFlag) {
        float sideBuilding = SideNudgeSchematic.getSideBuilding(context, scannedSkipped, sideLookValue, "Place it");
        float sideBuildingAmount = scannedSkipped.sideBuildingAmount;
        float sideWalkAmount = scannedSkipped.sideWalkAmount;
        float sideLookValue2 = (sideWalkAmount - 4.0f) / 2.0f;
        this.render(context, scannedSkipped, "side:feet", sideBuildingAmount, sideBuilding, sideLookValue2, "map-pin", "At my feet", sideLookFlag, this.mapPin);
        this.render(context, scannedSkipped, "side:look", sideBuildingAmount + sideLookValue2 + 4.0f, sideBuilding, sideLookValue2, "crosshair", "Where I look", sideLookFlag, this.crosshair);
        float matrixStackValue = sideBuilding + 16.0f + 4.0f;
        this.renderReleaseRight(context, scannedSkipped, "side:rot", sideBuildingAmount, matrixStackValue, sideLookValue2, "Rotate", this.formatTextEnum(), sideLookFlag, this.sideLookIntConsumer);
        this.renderReleaseRight(context, scannedSkipped, "side:mir", sideBuildingAmount + sideLookValue2 + 4.0f, matrixStackValue, sideLookValue2, "Mirror", this.formatNoneEnum(), sideLookFlag, this.intConsumer);
        float sideLookValue4 = matrixStackValue + 16.0f + 4.0f;
        this.renderSideTexts(context, scannedSkipped, sideBuildingAmount, sideLookValue4, sideWalkAmount, sideLookFlag);
        return sideLookValue4 + 16.0f;
    }

    private void updateBase() {
        if (this.autoBuilderSideRefill != null) {
            this.autoBuilderSideRefill.handle(!this.autoBuilderSideRefill.isEnabled());
        }
    }

   private String formatCheckingPlaced(boolean checkingPlacedFlag) {
      String checkingCheckText;
      if (!checkingPlacedFlag) {
         checkingCheckText = this.buildState == SideNudgeSchematic.State.LOADING ? "load" : "none";
      } else if (this.typesTotal == null) {
         checkingCheckText = "check";
      } else {
         checkingCheckText = this.typesTotal.remaining + "|" + this.typesTotal.missingTypes + "|" + this.typesTotal.types;
      }

      if (checkingCheckText.equals(this.checkingCheckText)) {
         return this.checkingPlacedText;
      } else {
         this.checkingCheckText = checkingCheckText;
         if (!checkingPlacedFlag) {
            this.checkingPlacedText = this.buildState == SideNudgeSchematic.State.LOADING ? "Checking..." : "-";
            this.checkingPlacedValue = -7630437;
         } else if (this.typesTotal == null) {
            this.checkingPlacedText = "Checking...";
            this.checkingPlacedValue = -7630437;
         } else if (this.typesTotal.remaining == 0) {
            this.checkingPlacedText = "All placed";
            this.checkingPlacedValue = placedAllValue;
         } else if (this.typesTotal.missingTypes == 0) {
            this.checkingPlacedText = "None";
            this.checkingPlacedValue = placedAllValue;
         } else {
            this.checkingPlacedText = this.typesTotal.missingTypes + " of " + this.typesTotal.types + " types";
            this.checkingPlacedValue = folderMaterialsValue;
         }

         return this.checkingPlacedText;
      }
   }

    private void updateButtonReady() {
        if (this.buildState == State.READY) {
            SideNudgeSchematic.handle(this.autoBuilderButtonReady);
        }
    }

    @Override
    protected Screen getJoinFlag() {
        return this.schematicBuilderFlag ? null : this.currentScreen;
    }

    public static String getAppend(String appendText) {
        String appendText2;
        MinecraftClient instance = MinecraftClient.getInstance();
        String string = appendText2 = appendText == null ? "" : appendText.trim().toLowerCase(Locale.ROOT);
        if (appendText2.equals("open")) {
            SideNudgeSchematic.handleScreenInstance((AutoBuilder)ModuleRegistry.getModule(AutoBuilder.class));
            return "builder: opened";
        }
        Object object = instance.currentScreen;
        if (object instanceof SideNudgeSchematic) {
            SideNudgeSchematic sideNudgeSchematic = (SideNudgeSchematic)object;
            if (!appendText2.startsWith("fold ")) {
                switch (appendText2) {
                    case "settings": {
                        sideNudgeSchematic.updateMatrixStackMatrixStackHelper();
                        break;
                    }
                    case "build": {
                        sideNudgeSchematic.updateMatrixStack();
                        break;
                    }
                    case "stop": {
                        sideNudgeSchematic.updateAutoBuilder();
                        break;
                    }
                    case "start": {
                        sideNudgeSchematic.updateSchematicBuilder();
                        break;
                    }
                    case "more": {
                        sideNudgeSchematic.updateShowFlag();
                        break;
                    }
                    case "cancel": {
                        sideNudgeSchematic.updateBuilderButton();
                        break;
                    }
                    default: {
                        return "builder: unknown " + appendText;
                    }
                }
                return "builder: " + appendText2 + " -> state=" + String.valueOf((Object)sideNudgeSchematic.buildState) + " settingsMode=" + sideNudgeSchematic.settingsMode;
            }
            return "builder: fold " + (sideNudgeSchematic.settingsMode && sideNudgeSchematic.matrixStackHelper != null ? sideNudgeSchematic.matrixStackHelper.formatAmount(Integer.parseInt(appendText2.substring(5).trim())) : "not on More settings");
        }
        return "builder: not open";
    }

    private static void handle(ButtonBase buttonBase) {
        if (buttonBase != null) {
            buttonBase.updateAction();
        }
    }

    private void renderReleaseRight(DrawContext context, ScannedSkipped scannedSkipped, String releaseRightText, float releaseRightValue, float matrixStackValue, float materialFactor, String matrixStackText, String releaseRightText3, boolean releaseRightFlag, IntConsumer intConsumer) {
        float cardMatrixFactor = releaseRightFlag ? scannedSkipped.getMin(releaseRightText, releaseRightValue, matrixStackValue, materialFactor, 16.0f) : 0.0f;
        MatrixStackUtilsRelease.render(context, releaseRightValue, matrixStackValue, materialFactor, 16.0f, cardMatrixFactor, 0.0f);
        float releaseRightValue5 = MatrixStackUtilsRelease.getAmount(matrixStackText, 0.82f);
        float releaseRightValue6 = MatrixStackUtilsRelease.getAmount(releaseRightText3, 0.82f);
        float releaseRightValue7 = 3.5f;
        float releaseRightValue8 = MatrixStackUtilsAmount.getAmount(releaseRightValue + (materialFactor - releaseRightValue5 - releaseRightValue7 - releaseRightValue6) / 2.0f);
        int releaseRightValue9 = releaseRightFlag ? CardMatrixUtils.getValue(-7630437, -5854026, cardMatrixFactor) : -11117467;
        int releaseRightValue10 = releaseRightFlag ? CardMatrixUtils.getValue(-920587, CardMatrixUtils.getValue(MatrixEspUtils.releaseRightValue, -1, 0.22), cardMatrixFactor) : -11117467;
        MatrixStackUtilsRelease.handle(matrixStackText, releaseRightValue8, matrixStackValue, 16.0f, 0.82f, releaseRightValue9);
        MatrixStackUtilsRelease.handle(releaseRightText3, releaseRightValue8 + releaseRightValue5 + releaseRightValue7, matrixStackValue, 16.0f, 0.82f, releaseRightValue10);
        if (releaseRightFlag) {
            scannedSkipped.handle(releaseRightText, releaseRightValue, matrixStackValue, materialFactor, 16.0f, intConsumer);
        }
    }

    @Override
    public boolean canMaxAmount(ScannedSkipped scannedSkipped, double sideNudgeValue, double sideNudgeValue2, double sideNudgeValue3) {
        this.scrollOffset = Math.max(0.0f, Math.min(Math.max(0.0f, this.contentHeight - this.skippedLimAmount), this.scrollOffset - (float)sideNudgeValue3 * 24.0f));
        return true;
    }

    private void updateMatrixStack() {
        if (this.matrixStackHelper != null) {
            this.matrixStackHelper.updateGlfwListening();
        }
        this.settingsMode = false;
        this.updateSchematicsSelected();
        this.previewRail.updateFadeCrossfade();
    }

    private void updateBuilderButton() {
        if (this.autoBuilderBuilderButton != null && (this.buildState == State.READY || this.buildState == State.LOADING || this.buildState == State.FAILED)) {
            if (this.autoBuilder.schematicBuilder.getLoadedSchematic() != null) {
                SideNudgeSchematic.handle(this.autoBuilderBuilderButton);
            }
            this.autoBuilder.schematicBuilder.clearLoadedSchematic();
            this.updateMeshText();
            this.previewRail.updateFadeCrossfade();
        }
    }

    private static float getSideBuilding(DrawContext context, ScannedSkipped scannedSkipped, float sideBuildingValue, String sideBuildingText) {
        MatrixStackUtilsAmount.renderRoot(context, sideBuildingText, scannedSkipped.sideBuildingAmount, sideBuildingValue, scannedSkipped.sideWalkAmount);
        return sideBuildingValue + 12.0f + 5.0f;
    }

    @Override
    public boolean canAmountMatrix(ButtonMin buttonMin, double matrixValue, double matrixValue2, double matrixStackValue) {
        if (this.settingsMode) {
            if (this.matrixStackHelper != null) {
                this.matrixStackHelper.handleMax(matrixStackValue);
            }
            return true;
        }
        return super.canAmountMatrix(buttonMin, matrixValue, matrixValue2, matrixStackValue);
    }

    private void updateButtonReadyBuildState() {
        if (this.buildState == State.READY) {
            SideNudgeSchematic.handle(this.buttonReadyButtonBase);
        }
    }

    private String formatTextEnum() {
        String text;
        String string = text = this.autoBuilderEnumReady == null ? "0" : this.autoBuilderEnumReady.getCurrentOption();
        if (!text.equals(this.enumText)) {
            this.enumText = text;
            this.degreesText = text + "\u00b0";
        }
        return this.degreesText;
    }

    private String formatNoneEnum() {
        String noneEnumText = this.enumHelper == null ? "None" : this.enumHelper.getCurrentOption();
        return "None".equals(noneEnumText) ? "Off" : noneEnumText;
    }

    @Override
    public void renderCubeAmount(DrawContext context, ButtonMin buttonMin) {
        if (!this.settingsMode) {
            super.renderCubeAmount(context, buttonMin);
        }
    }

    private void updateAutoBuilder() {
        if (this.autoBuilder.isEnabled()) {
            this.autoBuilder.setEnabled(false);
        }
    }

    private void renderSideTexts(DrawContext context, ScannedSkipped scannedSkipped, float sideValue, float matrixStackValue, float sideWalkAmount, boolean sideFlag) {
        MatrixPeekUtilsRender.renderForDrawContextFloat(context, sideValue, matrixStackValue, sideWalkAmount, 16.0f, 5.0f, CardMatrixUtils.getValue7(), CardMatrixUtils.getValueInt());
        float ctxScaled = sideWalkAmount / 3.0f;
        float releaseRightBound = MatrixPeekUtilsRender.getAmount();
        for (int i = 1; i < 3; ++i) {
            MatrixPeekUtilsRender.renderMatrixPeek(context, MatrixStackUtilsAmount.getAmount(sideValue + ctxScaled * (float)i), matrixStackValue + 4.0f, releaseRightBound, 8.0f, CardMatrixUtils.getValueInt());
        }
        String[] sideCancelTexts2 = sideCancelTexts;
        for (int j = 0; j < 3; ++j) {
            float minusPlusValue = sideValue + ctxScaled * (float)j;
            float sideValue6 = ctxScaled / 2.0f;
            this.renderMinusPlus(context, scannedSkipped, sideTexts[j * 2], minusPlusValue, matrixStackValue, sideValue6, true, sideFlag, this.actions[j * 2]);
            this.renderMinusPlus(context, scannedSkipped, sideTexts[j * 2 + 1], minusPlusValue + sideValue6, matrixStackValue, sideValue6, false, sideFlag, this.actions[j * 2 + 1]);
            float sideValue7 = MatrixStackUtilsRelease.getAmount(sideCancelTexts2[j], 0.82f);
            MatrixStackUtilsRelease.handle(sideCancelTexts2[j], MatrixStackUtilsAmount.getAmount(minusPlusValue + (ctxScaled - sideValue7) / 2.0f), matrixStackValue, 16.0f, 0.82f, sideFlag ? -920587 : -11117467);
        }
    }

    @Override
    public float getSettingsCleric() {
        return !this.settingsMode && this.buildState != State.EMPTY ? 176.0f : 0.0f;
    }

    private void updateMatrixStackMatrixStackHelper() {
        if (this.matrixStackHelper == null) {
            this.matrixStackHelper = new MatrixStackHelper(this.getBuildingSchematic());
        }
        this.settingsMode = true;
        this.previewRail.updateFadeCrossfade();
    }

    private void handleEnumReady(int enumReadyLimit) {
        if (this.autoBuilderEnumReady != null && this.buildState == State.READY) {
            if (enumReadyLimit >= 0) {
                this.autoBuilderEnumReady.selectNext();
            } else {
                this.autoBuilderEnumReady.selectPrevious();
            }
        }
    }

    private static void handle(float sideNudgeValue, float matrixStackValue, String sideNudgeText, float cardMatrixFactor) {
        MatrixStackUtilsRelease.handle(sideNudgeText, sideNudgeValue, matrixStackValue, 20.0f, 0.82f, CardMatrixUtils.getValue(-5854026, -920587, cardMatrixFactor));
    }

    private void render(DrawContext context, ScannedSkipped scannedSkipped, String sideNudgeText, String scannedSkippedText, float sideNudgeValue, float matrixStackValue, float sideWalkAmount, String sideNudgeText3, BooleanSetting booleanBase, Runnable runnable) {
        if (booleanBase != null) {
            float cardMatrixFactor = scannedSkipped.getMin(sideNudgeText, sideNudgeValue, matrixStackValue, sideWalkAmount, 20.0f);
            float pillLimit = scannedSkipped.getMin(scannedSkippedText, booleanBase.isEnabled() ? 1.0f : 0.0f, 16.0f);
            SideNudgeSchematic.handle(sideNudgeValue, matrixStackValue, sideNudgeText3, cardMatrixFactor);
            RenderPillUtils.render(context, Math.round(sideNudgeValue + sideWalkAmount - 22.0f), Math.round(matrixStackValue + 5.0f), pillLimit, cardMatrixFactor);
            scannedSkipped.handle(sideNudgeText, sideNudgeValue, matrixStackValue, sideWalkAmount, 20.0f, runnable);
        }
    }

    @Override
    public boolean canMatrixStack(int matrixStackValue, int rendererValue) {
        return this.settingsMode && this.matrixStackHelper != null && this.matrixStackHelper.canFlag(matrixStackValue, rendererValue);
    }

    @Override
    public boolean canMatrixStack(ButtonMin buttonMin, double matrixStackValue, double mouseY, int glfwValue) {
        return !this.settingsMode ? super.canMatrixStack(buttonMin, matrixStackValue, mouseY, glfwValue) : this.matrixStackHelper != null && this.matrixStackHelper.canAmountGlfw(matrixStackValue, mouseY, glfwValue);
    }

    private float getViewGive(DrawContext context, ScannedSkipped scannedSkipped, float viewGiveValue) {
        float sideBuilding = SideNudgeSchematic.getSideBuilding(context, scannedSkipped, viewGiveValue, "Materials");
        float sideBuildingAmount = scannedSkipped.sideBuildingAmount;
        float sideWalkAmount = scannedSkipped.sideWalkAmount;
        boolean viewGiveFlag = this.buildState == State.READY || this.buildState == State.BUILDING;
        MatrixStackUtilsRelease.handle("Missing", sideBuildingAmount, sideBuilding, 12.0f, 0.82f, -7630437);
        String formatCheckingPlaced = this.formatCheckingPlaced(viewGiveFlag);
        float viewGiveValue2 = MatrixStackUtilsRelease.getAmount(formatCheckingPlaced, 0.82f);
        MatrixStackUtilsRelease.handle(formatCheckingPlaced, sideBuildingAmount + sideWalkAmount - viewGiveValue2, sideBuilding, 12.0f, 0.82f, this.checkingPlacedValue);
        float viewGiveValue3 = sideBuilding + 12.0f + 4.0f;
        if (viewGiveFlag && SideNudgeSchematic.isSingleplayerAbilities() && this.autoBuilderViewGive != null) {
            float viewGiveValue4 = (sideWalkAmount - 4.0f) / 2.0f;
            this.render(context, scannedSkipped, "side:view", sideBuildingAmount, viewGiveValue3, viewGiveValue4, null, "View list", true, this.viewGiveAction);
            this.render(context, scannedSkipped, "side:give", sideBuildingAmount + viewGiveValue4 + 4.0f, viewGiveValue3, viewGiveValue4, null, "Give me all", true, this.giveViewAction);
        } else {
            this.render(context, scannedSkipped, "side:view", sideBuildingAmount, viewGiveValue3, sideWalkAmount, null, "View list", viewGiveFlag, this.viewGiveAction);
        }
        return viewGiveValue3 + 16.0f;
    }

    private void updateButtonReady3() {
        if (this.buildState == State.READY && !this.autoBuilder.isBuyMaterialsFlag()) {
            SideNudgeSchematic.handle(this.buyMaterialsButton);
        }
    }

    private static boolean isInSingleplayer() {
        return MinecraftClient.getInstance().isInSingleplayer();
    }

    private void updateBaseBooleanBase() {
        if (this.booleanBase != null) {
            this.booleanBase.handle(!this.booleanBase.isEnabled());
        }
    }

    private void handleEnumReadyForInt(int enumReadyLimit) {
        if (this.enumHelper != null && this.buildState == State.READY) {
            if (enumReadyLimit >= 0) {
                this.enumHelper.selectNext();
            } else {
                this.enumHelper.selectPrevious();
            }
        }
    }

    @Override
    public void renderCubeSchematic(DrawContext context, ButtonMin buttonMin) {
        if (this.settingsMode) {
            if (this.matrixStackHelper != null) {
                this.matrixStackHelper.renderAmountCube(context, buttonMin);
            }
        } else {
            super.renderCubeSchematic(context, buttonMin);
        }
    }

    private float getSideRefill(DrawContext context, ScannedSkipped scannedSkipped, float sideRefillValue) {
        float matrixStackValue = SideNudgeSchematic.getSideBuilding(context, scannedSkipped, sideRefillValue, "While building") - 2.0f;
        float sideBuildingAmount = scannedSkipped.sideBuildingAmount;
        float sideWalkAmount = scannedSkipped.sideWalkAmount;
        this.render(context, scannedSkipped, "side:walk", "side:walk:on", sideBuildingAmount, matrixStackValue, sideWalkAmount, "Walk around by itself", this.autoBuilderSideRefill, this.sideRefillAction);
        this.render(context, scannedSkipped, "side:refill", "side:refill:on", sideBuildingAmount, matrixStackValue + 20.0f, sideWalkAmount, "Refill from my chests", this.booleanBase, this.refillSideAction);
        float sideBuilding = matrixStackValue + 40.0f;
        boolean buyMaterialsFlag = this.autoBuilder.isBuyMaterialsFlag();
        boolean sideRefillFlag = this.buildState == State.READY && !buyMaterialsFlag;
        float cardMatrixFactor = sideRefillFlag ? scannedSkipped.getMin("side:buy", sideBuildingAmount, sideBuilding, sideWalkAmount, 20.0f) : 0.0f;
        SideNudgeSchematic.handle(sideBuildingAmount, sideBuilding, "Buy missing on /ah", cardMatrixFactor);
        String sideRefillText = buyMaterialsFlag ? "Buying" : "Buy";
        float materialFactor = Math.max(34.0f, (float)Math.ceil(MatrixStackUtilsRelease.getAmount(sideRefillText, 0.82f)) + 14.0f);
        float sideRefillValue6 = sideBuildingAmount + sideWalkAmount - materialFactor;
        float configsLikeValue = MatrixStackUtilsAmount.getAmount(sideBuilding + 2.0f);
        MatrixStackUtilsRelease.render(context, sideRefillValue6, configsLikeValue, materialFactor, 16.0f, cardMatrixFactor, buyMaterialsFlag ? 1.0f : 0.0f);
        float sideRefillValue8 = MatrixStackUtilsRelease.getAmount(sideRefillText, 0.82f);
        int sideRefillValue9 = !sideRefillFlag && !buyMaterialsFlag ? -11117467 : MatrixStackUtilsRelease.getReleaseRight(cardMatrixFactor, buyMaterialsFlag ? 1.0f : 0.0f);
        MatrixStackUtilsRelease.handle(sideRefillText, MatrixStackUtilsAmount.getAmount(sideRefillValue6 + (materialFactor - sideRefillValue8) / 2.0f), configsLikeValue, 16.0f, 0.82f, sideRefillValue9);
        if (sideRefillFlag) {
            scannedSkipped.handle("side:buy", sideBuildingAmount, sideBuilding, sideWalkAmount, 20.0f, this.sideBuyAction);
        }
        return sideBuilding + 20.0f;
    }

    private boolean canFlag(int sideNudgeLimit) {
        return sideNudgeLimit > 10 && this.getSelectedSchematicsValue() < 8;
    }

    @Override
    public int getShowSchematics() {
        if (this.settingsMode) {
            return 0;
        }
        int schematicsTexts = this.getSchematicsTexts();
        if (schematicsTexts > 10 && this.getSelectedSchematicsValue() >= 8) {
            showFlag = true;
        }
        return this.canFlag(schematicsTexts) && !showFlag ? 8 : schematicsTexts;
    }

    @Override
    protected void updateMatrixStack3() {
        super.updateMatrixStack3();
        if (this.matrixStackHelper != null) {
            this.matrixStackHelper.updateGlfwListening();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void render(DrawContext context, ScannedSkipped scannedSkipped, String sideNudgeText, float sideNudgeValue, float sideBuilding, float sideWalkAmount, String identifierText, String matrixStackText, boolean sideNudgeFlag, Runnable runnable) {
        float cardMatrixFactor = sideNudgeFlag ? scannedSkipped.getMin(sideNudgeText, sideNudgeValue, sideBuilding, sideWalkAmount, 16.0f) : 0.0f;
        boolean translatePush = MatrixStackUtilsRelease.canTranslatePush(context, sideNudgeValue + sideWalkAmount / 2.0f, sideBuilding + 8.0f, scannedSkipped.getMin(sideNudgeText, 0.05f), 0.0f);
        try {
            float sideNudgeLimit;
            MatrixStackUtilsRelease.render(context, sideNudgeValue, sideBuilding, sideWalkAmount, 16.0f, cardMatrixFactor, 0.0f);
            int matrixStackValue = sideNudgeFlag ? MatrixStackUtilsRelease.getReleaseRight(cardMatrixFactor, 0.0f) : -11117467;
            float sideNudgeValue6 = MatrixStackUtilsRelease.getAmount(matrixStackText, 0.82f);
            float f = sideNudgeLimit = identifierText == null ? 0.0f : 12.0f;
            if (sideNudgeLimit + sideNudgeValue6 > sideWalkAmount - 10.0f) {
                sideNudgeLimit = 0.0f;
            }
            float sideNudgeValue7 = MatrixStackUtilsAmount.getAmount(sideNudgeValue + (sideWalkAmount - sideNudgeLimit - sideNudgeValue6) / 2.0f);
            if (sideNudgeLimit > 0.0f) {
                MatrixStackUtilsRelease.handle(IcoGenUtils.getIdentifier(identifierText), sideNudgeValue7, MatrixStackUtilsAmount.getAmount(sideBuilding + 4.0f), 8.0f, matrixStackValue);
            }
            MatrixStackUtilsRelease.handle(matrixStackText, sideNudgeValue7 + sideNudgeLimit, sideBuilding, 16.0f, 0.82f, matrixStackValue);
        } finally {
            MatrixStackUtilsRelease.renderPopMatrices(context, translatePush);
        }
        if (sideNudgeFlag) {
            scannedSkipped.handle(sideNudgeText, sideNudgeValue, sideBuilding, sideWalkAmount, 16.0f, runnable);
        }
    }

    @Override
    public float getSchematicMaterialsAmount() {
        return 620.0f;
    }

    @Override
    public boolean isClericLimits() {
        return this.buildState == State.BUILDING || this.autoBuilder.isEnabled();
    }

    private void renderMinusPlus(DrawContext context, ScannedSkipped scannedSkipped, String minusPlusText, float minusPlusValue, float sideBuilding, float sideWalkAmount, boolean minusPlusFlag, boolean sideFlag, Runnable runnable) {
        float minusPlusLimit;
        float f = minusPlusLimit = sideFlag ? scannedSkipped.getMin(minusPlusText, minusPlusValue, sideBuilding, sideWalkAmount, 16.0f) : 0.0f;
        if (minusPlusLimit > 0.01f) {
            MatrixPeekUtilsRender.renderMatrixPeek(context, minusPlusValue + 1.5f, sideBuilding + 1.5f, sideWalkAmount - 3.0f, 13.0f, 3.5f, MatrixStackUtilsAmount.getValue(-1, 0.06f * minusPlusLimit));
        }
        float minusPlusValue4 = minusPlusFlag ? minusPlusValue + 6.0f : minusPlusValue + sideWalkAmount - 6.0f - 7.0f;
        int matrixStackValue = sideFlag ? CardMatrixUtils.getValue(-7630437, -920587, minusPlusLimit) : -11117467;
        MatrixStackUtilsRelease.handle(IcoGenUtils.getIdentifier(minusPlusFlag ? "minus" : "plus"), MatrixStackUtilsAmount.getAmount(minusPlusValue4), MatrixStackUtilsAmount.getAmount(sideBuilding + 4.5f), 7.0f, matrixStackValue);
        if (sideFlag) {
            scannedSkipped.handle(minusPlusText, minusPlusValue, sideBuilding, sideWalkAmount, 16.0f, runnable);
        }
    }

    private SideNudgeSchematic(Screen screen, AutoBuilder autoBuilder) {
        super(screen, autoBuilder.schematicBuilder, "Auto Builder");
        this.back = this::updateMatrixStack;
        this.start = this::updateSchematicBuilder;
        this.stop = this::updateAutoBuilder;
        this.paste = this::updateButtonReady4;
        this.folder = () -> this.update();
        this.sideRefillAction = this::updateBase;
        this.refillSideAction = this::updateBaseBooleanBase;
        this.sideBuyAction = this::updateButtonReady3;
        this.mapPin = this::updateButtonReadyBuildState;
        this.crosshair = this::updateButtonReady;
        this.viewGiveAction = this::updateStateBuildingBuildState;
        this.giveViewAction = this::updateStateBuilding;
        this.cancel = this::updateBuilderButton;
        this.sideLookIntConsumer = this::handleEnumReady;
        this.intConsumer = this::handleEnumReadyForInt;
        this.buildState = State.NONE;
        this.autoBuilder = autoBuilder;
        this.buttonReadyButtonBase = this.getAutoBuilder(ButtonBase.class, "Origin: Player");
        this.autoBuilderButtonReady = this.getAutoBuilder(ButtonBase.class, "Origin: Looking");
        this.autoBuilderBuilding = this.getAutoBuilder(ButtonBase.class, "Show Materials");
        this.autoBuilderViewGive = this.getAutoBuilder(ButtonBase.class, "Creative Materials Get");
        this.autoBuilderFolderDone = this.getAutoBuilder(ButtonBase.class, "Paste Schematic");
        this.buyMaterialsButton = this.getAutoBuilder(ButtonBase.class, "Buy Materials");
        this.autoBuilderBuilderButton = this.getAutoBuilder(ButtonBase.class, "Cancel Preview");
        this.sideNudgeButtonBase = this.getAutoBuilder(ButtonBase.class, "Nudge X+");
        this.nudgeXMinusButton = this.getAutoBuilder(ButtonBase.class, "Nudge X-");
        this.nudgeYPlusButton = this.getAutoBuilder(ButtonBase.class, "Nudge Y+");
        this.nudgeYMinusButton = this.getAutoBuilder(ButtonBase.class, "Nudge Y-");
        this.nudgeZPlusButton = this.getAutoBuilder(ButtonBase.class, "Nudge Z+");
        this.buttonBase = this.getAutoBuilder(ButtonBase.class, "Nudge Z-");
        this.autoBuilderEnumReady = this.getAutoBuilder(EnumSetting.class, "Rotation");
        this.enumHelper = this.getAutoBuilder(EnumSetting.class, "Mirror");
        this.autoBuilderSideRefill = this.getAutoBuilder(BooleanSetting.class, "Auto Move");
        this.booleanBase = this.getAutoBuilder(BooleanSetting.class, "Restock When Empty");
        this.actions = new Runnable[]{() -> SideNudgeSchematic.handle(this.nudgeXMinusButton), () -> SideNudgeSchematic.handle(this.sideNudgeButtonBase), () -> SideNudgeSchematic.handle(this.nudgeYMinusButton), () -> SideNudgeSchematic.handle(this.nudgeYPlusButton), () -> SideNudgeSchematic.handle(this.buttonBase), () -> SideNudgeSchematic.handle(this.nudgeZPlusButton)};
    }

    private void updateSchematicBuilder() {
        if (this.buildState != State.READY) {
            String schematicBuilderText = this.buildState == State.LOADING ? "Wait for the schematic to load" : "Pick a schematic first";
            DisabledEnabled.getInstance().handleDisabledEnabled("Auto Builder", schematicBuilderText, false);
        } else {
            if (!this.autoBuilder.isEnabled()) {
                this.autoBuilder.setEnabled(true);
            }
            this.schematicBuilderFlag = true;
            this.updateRailPreview();
        }
    }

    private Map<String, List<ConfigSetting>> getBuildingSchematic() {
        LinkedHashMap<String, List<ConfigSetting>> linkedHashMap = new LinkedHashMap<String, List<ConfigSetting>>();
        linkedHashMap.put(BUILDING, new ArrayList());
        for (ConfigSetting autoEspBase : this.autoBuilder.getSettings()) {
            if (autoEspBase.isHiddenFromList() || CANCEL_PREVIEW_SET.contains(autoEspBase.getSettingName())) continue;
            String buildingSchematicText = autoEspBase.getGroupName();
            ((List)linkedHashMap.computeIfAbsent(buildingSchematicText != null && !"Schematic".equals(buildingSchematicText) ? buildingSchematicText : BUILDING, obj -> new ArrayList())).add(autoEspBase);
        }
        linkedHashMap.values().removeIf(obj2 -> ((List)obj2).isEmpty());
        return linkedHashMap;
    }

    @Override
    public String formatShowOrigin() {
        int showOriginValue = this.getSchematicsTexts();
        if (this.settingsMode || !this.canFlag(showOriginValue)) {
            return null;
        }
        if (showFlag) {
            return "Show less";
        }
        if (showOriginValue != this.showOriginValue) {
            this.showOriginValue = showOriginValue;
            this.showText = "Show all " + showOriginValue;
        }
        return this.showText;
    }

    @Override
    public void handleMatrixParse(ButtonMin buttonMin, double matrixParseValue, double minmaxValue, double orbitValue, double rotateQuaternionfValue, int button) {
        if (this.settingsMode) {
            if (this.matrixStackHelper != null) {
                this.matrixStackHelper.handleForDoubleInt(matrixParseValue, minmaxValue, button);
            }
        } else {
            super.handleMatrixParse(buttonMin, matrixParseValue, minmaxValue, orbitValue, rotateQuaternionfValue, button);
        }
    }

    @Override
    public String formatSchematicsText() {
        if (this.settingsMode) {
            return "More settings  \u00b7  restock, buying, preview, safety and team";
        }
        String gpuMeshText = this.getGpuMeshText();
        int schematicsValue = this.buildState == State.BUILDING ? CardStatusUtilsActive.getValue() : -1;
        String schematicsPickText = String.valueOf((Object)this.buildState) + "|" + gpuMeshText + "|" + schematicsValue;
        if (!schematicsPickText.equals(this.schematicsPickTextSchematics)) {
            this.schematicsPickTextSchematics = schematicsPickText;
            String formatText = SideNudgeSchematic.formatTextForString(gpuMeshText);
            this.schematicsPickText = switch (this.buildState.ordinal()) {
                default -> throw new MatchException(null, null);
                case 0 -> "No schematics yet";
                case 1 -> "Pick a schematic on the left";
                case 2 -> "Loading " + formatText + "...";
                case 3 -> formatText + " couldn't be loaded";
                case 4 -> formatText + "  \u00b7  place it, then press Start";
                case 5 -> "Building " + formatText + "  \u00b7  " + schematicsValue + "%";
            };
        }
        return this.schematicsPickText;
    }

    @Override
    public void renderCubeAmountForDrawContextButtonMin(DrawContext context, ButtonMin buttonMin) {
        if (!this.settingsMode) {
            super.renderCubeAmountForDrawContextButtonMin(context, buttonMin);
        }
    }

    @Override
    public void updateShowFlag() {
        showFlag = !showFlag;
        this.updateSchematicsSelected();
    }

    private void updateButtonReady4() {
        if (this.buildState == State.READY) {
            SideNudgeSchematic.handle(this.autoBuilderFolderDone);
        }
    }

    @Override
    public void handleThumbsAmount(float thumbsValue) {
        super.handleThumbsAmount(thumbsValue);
        this.thumbsAmount = AmountPreviewUtils.getAmount(this.thumbsAmount, this.scrollOffset, 18.0f, thumbsValue, 0.05f);
        this.buildState = !this.isSchematicsTexts() ? State.EMPTY : (this.autoBuilder.isEnabled() ? State.BUILDING : (this.getGpuMeshText().isEmpty() ? State.NONE : (this.isMeshGpu() ? State.FAILED : (this.isMeshGpuSchematicBuilder() ? State.READY : State.LOADING))));
        boolean thumbsFlag = this.buildState == State.READY || this.buildState == State.BUILDING;
        ElseBuilder object = thumbsFlag ? this.autoBuilder.schematicBuilder.getLoadedSchematic() : null;
        long nanoTime = System.nanoTime();
        if (object != this.thumbsObject || thumbsFlag && nanoTime - this.lastNanoTime > this.thumbsValue) {
            this.thumbsObject = object;
            try {
                this.typesTotal = thumbsFlag ? this.autoBuilder.getMaterialTypesSummary() : null;
            } catch (Throwable e) {
                this.typesTotal = null;
            }
            this.lastNanoTime = System.nanoTime();
            this.thumbsValue = Math.max(1000000000L, (this.lastNanoTime - nanoTime) * 50L);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public void renderSkippedLim(DrawContext context, ScannedSkipped scannedSkipped) {
        float sideRefill2;
        this.skippedLimAmount = scannedSkipped.skippedLimAmount;
        float max = Math.max(0.0f, this.contentHeight - scannedSkipped.skippedLimAmount);
        if (this.scrollOffset > max) {
            this.scrollOffset = max;
        }
        float skippedLimValue = scannedSkipped.skippedScannedAmount - MatrixStackUtilsAmount.getAmount(this.thumbsAmount);
        MatrixStackUtilsRelease.renderScissorEnable(context, scannedSkipped.sideBuildingAmount - 2.0f, scannedSkipped.skippedScannedAmount, scannedSkipped.sideWalkAmount + 4.0f, scannedSkipped.skippedLimAmount);
        try {
            float skippedLimValue3 = this.buildState == State.BUILDING ? this.getBlocksText(context, scannedSkipped, skippedLimValue) : this.getSideLook(context, scannedSkipped, skippedLimValue, this.buildState == State.READY);
            float viewGive = this.getViewGive(context, scannedSkipped, skippedLimValue3 + 12.0f);
            sideRefill2 = this.getSideRefill(context, scannedSkipped, viewGive + 12.0f);
        } finally {
            context.disableScissor();
        }
        this.contentHeight = sideRefill2 + MatrixStackUtilsAmount.getAmount(this.thumbsAmount) - scannedSkipped.skippedScannedAmount;
    }

    private <T extends ConfigSetting> T getAutoBuilder(Class<T> class2, String autoBuilderText) {
        for (ConfigSetting autoEspBase : this.autoBuilder.getSettings()) {
            if (!class2.isInstance(autoEspBase) || !autoBuilderText.equals(autoEspBase.getSettingName())) continue;
            return (T)((ConfigSetting)class2.cast(autoEspBase));
        }
        return null;
    }

    private void updateStateBuildingBuildState() {
        if (this.buildState == State.READY || this.buildState == State.BUILDING) {
            SideNudgeSchematic.handle(this.autoBuilderBuilding);
        }
    }

    @Override
    public boolean isShowFlag() {
        return showFlag;
    }

    @Override
    public float getMax() {
        return 134.0f;
    }

    @Override
   public boolean canMaxSubstring(int substringValue, int modifiers) {
      if (this.settingsMode) {
         return this.matrixStackHelper != null && this.matrixStackHelper.canGlfwListening(substringValue, modifiers);
      } else {
         int schematicsTexts = this.getSchematicsTexts();
         if (schematicsTexts >= 2
            && (
               substringValue == 262
                  || substringValue == 263
                  || substringValue == 264
                  || substringValue == 265
                  || substringValue == 268
                  || substringValue == 269
            )) {
            if (this.isClericLimits()) {
               return true;
            } else {
               int max3 = Math.max(0, this.getSelectedSchematicsValue());

               int substringLimit = switch (substringValue) {
                  case 262, 264 -> Math.floorMod(max3 + 1, schematicsTexts);
                  case 263, 265 -> Math.floorMod(max3 - 1, schematicsTexts);
                  default -> schematicsTexts - 1;
                  case 268 -> 0;
               };
               if (substringLimit >= 8) {
                  showFlag = true;
               }

               this.handleSchematicsSelected(substringLimit);
               return true;
            }
         } else {
            return super.canMaxSubstring(substringValue, modifiers);
         }
      }
   }

    static {
        sideTexts = new String[]{"side:nx-", "side:nx+", "side:ny-", "side:ny+", "side:nz-", "side:nz+"};
    }

    private static enum State {
        EMPTY,
        NONE,
        LOADING,
        FAILED,
        READY,
        BUILDING;

    }
}

