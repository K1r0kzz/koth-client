/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.gui;

import dev.koth.engine.config.SchematicLoader;
import dev.koth.engine.gui.ButtonMin;
import dev.koth.engine.gui.GuiClickScreen;
import dev.koth.engine.gui.MatrixPeekUtilsRender;
import dev.koth.engine.gui.MatrixStackUtilsRelease;
import dev.koth.engine.gui.PreviewText;
import dev.koth.engine.render.BakedQuadUtils;
import dev.koth.engine.render.CardMatrixUtils;
import dev.koth.engine.render.GpuBufferHelper;
import dev.koth.engine.render.IcoGenUtils;
import dev.koth.engine.render.KothRoundedUtils;
import dev.koth.engine.render.MatrixRotateUtilsAmount2;
import dev.koth.engine.render.MatrixStackUtilsAmount;
import dev.koth.engine.render.SchemKothUtils;
import dev.koth.engine.render.TextureImageUtils;
import dev.koth.engine.utils.AmountPreviewUtils;
import dev.koth.engine.utils.RotateQuaternionfUtils;
import dev.koth.engine.world.ElseBuilder;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

public class PreviewSchematic
extends GuiClickScreen {
    private float parseFloat;
    private int layersAllValue = -1;
    private float panOffsetY;
    private static final String PARTIAL_PREVIEW = "Partial preview";
    private long lastNanoTime;
    private static final String FILE_MISSING = "File missing: ";
    private int layersAllValueChevronLnext = -1;
    private final IntConsumer intConsumer;
    private float loadingSchematicAmount = -1.0f;
    private final SchematicLoader schematicBuilder;
    private final Runnable resetAction;
    private final Matrix4f cubeMatrix4f;
    private boolean parseActive;
    private String append;
    private String gpuMeshText = "";
    private String meshText;
    private int lastLayersMax = -1;
    private float matrixAmount;
    private final IntConsumer chevronLnextIntConsumer;
    private static final String KOTHENGINE_SCHEMATICS = "kothengine/schematics";
    private float parseCount;
    private String schematicsText;
    private int layerCount;
    private final Runnable folder;
    private int floorMod = -1;
    private long lastNanoTimeLoadingSchematic;
    private static final String LOAD = "Failed to load ";
    private String[] schematicsTexts;
    private String schematicsSelectedText;
    private static final String SEPARATOR_CHARS = " -_+&\u00b7.,";
    private String partialPreviewText;
    private ElseBuilder activeBuilderEntry;
    private String layersText = "";
    private final Map<String, Slot> gpuMeshMap;
    private long lastNanoTimeThumbs;
    private static final Pattern compile = Pattern.compile("\\s*[\\[({][^\\])}]*[\\])}]?");
    private static boolean thumbsActive;
    private static final String DRAG_ROTATE_SCROLL = "Drag to rotate  \u00b7  Scroll to zoom  \u00b7  Right-drag to pan";
    private int selectedSchematicsValue = -1;
    private List<String> copyOf;
    private static final Pattern previewSchematicPattern;
    private int schematicsValue = -1;
    private final RotateQuaternionfUtils.Orbit cubeOrbit = new RotateQuaternionfUtils.Orbit(35.0f, 26.0f, 1.0f, 0.45f, 12.0f, 80.0f).getAmount(9.0f);
    private float layersAllAmount = -1.0f;
    private static final Set<String> REQUEST_DESIGN_SET;
    private final Runnable chevronLnextAction;
    private float dragPanAmount = -1.0f;
    private float uploadParseCount;
    private String previewSchematicText = "";
    private final Runnable lnextChevronAction;
    private float chevronLnextAmount;
    private int previewSchematicValue;
    private float floatParse;
    private static final String RESET_VIEW = "Reset view";
    private String layersAllText = "All layers";
    private String[] schematicsSelectedTexts;
    private static final String LOADING_SCHEMATIC = "Loading schematic";
    private static PreviewSchematic thisMeshGpu;
    private float thumbsAmount;
    private int lastLayersMin;

    protected final int getSchematicsTexts() {
        return this.schematicsSelectedTexts.length;
    }

    protected final void update() {
        this.updateBuilderSchematic();
    }

    protected final int getSelectedSchematicsValue() {
        return this.selectedSchematicsValue;
    }

    @Override
    protected void updateMatrixStack3() {
        this.updateMeshGpu();
    }

    @Override
    public float getMax() {
        return 134.0f;
    }

    private void renderChevronLnext(DrawContext context, ButtonMin buttonMin, float chevronLnextValue, float configsLikeValue, float materialFactor, boolean chevronLnextFlag) {
        int layersAllValue = this.layerCount;
        if (layersAllValue > 1) {
            String formatLayersAll = this.formatLayersAll();
            if (layersAllValue != this.layersAllValueChevronLnext) {
                this.layersAllValueChevronLnext = layersAllValue;
                this.chevronLnextAmount = 42.0f + (float)Math.ceil(MatrixStackUtilsRelease.getAmount("Layer " + layersAllValue + " of " + layersAllValue, 0.72f));
            }
            float chevronLnextAmount5 = this.chevronLnextAmount;
            boolean chevronLnextFlag2 = this.floorMod >= 0;
            MatrixStackUtilsRelease.renderReleaseRight(context, chevronLnextValue, configsLikeValue, chevronLnextAmount5, materialFactor, 4.0f, 0.0f, chevronLnextFlag2 ? 1.0f : 0.0f);
            int chevronLnextLimit = chevronLnextFlag2 ? this.floorMod : layersAllValue - 1;
            this.render(context, buttonMin, "ov:lprev", IcoGenUtils.getIdentifier("chevron-left"), chevronLnextValue, configsLikeValue, materialFactor, chevronLnextFlag && chevronLnextLimit > 0, this.chevronLnextAction);
            this.render(context, buttonMin, "ov:lnext", IcoGenUtils.getIdentifier("chevron-right"), chevronLnextValue + chevronLnextAmount5 - 12.0f, configsLikeValue, materialFactor, chevronLnextFlag && chevronLnextFlag2, this.lnextChevronAction);
            float cubeSchematicValue = chevronLnextAmount5 - 24.0f;
            float chevronLnextValue5 = 10.0f + MatrixStackUtilsRelease.getAmount(formatLayersAll, 0.72f);
            float chevronLnextValue6 = MatrixStackUtilsAmount.getAmount(chevronLnextValue + 12.0f + (cubeSchematicValue - chevronLnextValue5) / 2.0f);
            float releaseRightValue = chevronLnextFlag ? buttonMin.getMin("ov:layer", chevronLnextValue + 12.0f, configsLikeValue, cubeSchematicValue, materialFactor) : 0.0f;
            int matrixStackValue = chevronLnextFlag2 ? MatrixStackUtilsRelease.getReleaseRight(releaseRightValue, 1.0f) : CardMatrixUtils.getValue(-7630437, -920587, releaseRightValue);
            MatrixStackUtilsRelease.handle(IcoGenUtils.getIdentifier("layers"), chevronLnextValue6, MatrixStackUtilsAmount.getAmount(configsLikeValue + (materialFactor - 7.0f) / 2.0f), 7.0f, matrixStackValue);
            MatrixStackUtilsRelease.handle(formatLayersAll, chevronLnextValue6 + 7.0f + 3.0f, configsLikeValue, materialFactor, 0.72f, matrixStackValue);
            if (chevronLnextFlag) {
                buttonMin.handle("ov:layer", chevronLnextValue + 12.0f, configsLikeValue, cubeSchematicValue, materialFactor, this.chevronLnextIntConsumer);
            }
        }
    }

    private static float getAmount(String previewSchematicText) {
        return (float)Math.ceil(MatrixStackUtilsRelease.getAmount(previewSchematicText, 0.7f)) + 10.0f;
    }

    protected final void updateSchematicsSelected() {
        if (this.selectedSchematicsValue >= 0) {
            this.previewRail.handleCrossfadeFlag(this.selectedSchematicsValue, false);
        }
    }

    private static String formatText(String previewSchematicText) {
        int lastIndexOf = previewSchematicText.lastIndexOf(46);
        return lastIndexOf > 0 ? previewSchematicText.substring(0, lastIndexOf) : previewSchematicText;
    }

    private static void render(DrawContext context, String previewSchematicText, float previewSchematicValue, float configsLikeValue, float previewSchematicValue3, float materialFactor, int matrixStackValue) {
        MatrixStackUtilsRelease.renderReleaseRight(context, previewSchematicValue, configsLikeValue, previewSchematicValue3, materialFactor, 4.0f, 0.0f, 0.0f);
        MatrixStackUtilsRelease.handle(previewSchematicText, previewSchematicValue + 5.0f, configsLikeValue, materialFactor, 0.7f, matrixStackValue);
    }

    private void updateMinMax() {
        this.cubeOrbit.getAmount(0.0f);
        thumbsActive = true;
    }

    private void handleCapsSchem(Slot slot, BakedQuadUtils.CapsJob capsJob) {
        GpuBufferHelper gpuBufferHelper;
        BakedQuadUtils.Caps colorsModelsCaps = capsJob.getColorsModelsCaps();
        try {
            gpuBufferHelper = GpuBufferHelper.getVertexClose(colorsModelsCaps.unfinishedSink, colorsModelsCaps.unfinishedSink2CapsSchem, null, "koth_schem_preview_caps");
        } catch (Throwable e) {
            SchemKothUtils.handlePipelinesCompile("caps", e);
            return;
        }
        if (slot.gpuBufferHelperCapsSchem != null) {
            slot.gpuBufferHelperCapsSchem.close();
        }
        slot.gpuBufferHelperCapsSchem = gpuBufferHelper;
        slot.capsValue = colorsModelsCaps.capsSchemValue - slot.upload.capsSchemValue;
    }

    @Override
    protected void updateTimeMax() {
        this.lastNanoTimeThumbs = this.lastNanoTimeLoadingSchematic = System.nanoTime();
        thisMeshGpu = this;
    }

    private boolean isLoadingBuilder() {
        String schematicBuilderText = this.schematicBuilder.getStatusText();
        return schematicBuilderText != null && schematicBuilderText.startsWith("Loading ") && schematicBuilderText.endsWith("...");
    }

    @Override
    public boolean canAmountMatrix(ButtonMin buttonMin, double matrixValue, double matrixValue2, double exponent) {
        this.cubeOrbit.handleAmount(exponent);
        Slot gpumeshmap = this.gpuMeshMap.get(this.gpuMeshText);
        if (gpumeshmap != null && gpumeshmap.upload != null && gpumeshmap.cubeScale > 0.0f) {
            float matrixFactor = 1.0f / KothRoundedUtils.getFramebufferHeight();
            this.matrixAmount = (float)(matrixValue - (double)buttonMin.getCubeAmount()) * matrixFactor / gpumeshmap.cubeScale;
            this.panOffsetY = (float)(-(matrixValue2 - (double)buttonMin.getCubeSchematic())) * matrixFactor / gpumeshmap.cubeScale;
            this.parseActive = true;
        }
        return true;
    }

    protected final boolean isMeshGpu() {
        return this.canFileLoad(this.gpuMeshText);
    }

    protected final boolean isSchematicsTexts() {
        return this.schematicsSelectedTexts.length > 0 || this.schematicBuilder.getLoadedSchematic() != null;
    }

    @Override
    public void renderCubeSchematic(DrawContext context, ButtonMin buttonMin) {
        String formatSchematicsTexts = this.formatSchematicsTexts(buttonMin.selectedIndex);
        Slot gpumeshmap = this.gpuMeshMap.get(formatSchematicsTexts);
        if (gpumeshmap != null && gpumeshmap.gpuBufferHelper != null && gpumeshmap.upload != null) {
            float cubeValue;
            float cubeSchematicValue = gpumeshmap.lastNanoTime == 0L ? Float.MAX_VALUE : (float)(System.nanoTime() - gpumeshmap.lastNanoTime) / 1000000.0f;
            float f = cubeValue = gpumeshmap.lastNanoTime == 0L ? 1.0f : AmountPreviewUtils.getAmount10(cubeSchematicValue);
            if (cubeValue < 1.0f) {
                this.renderLoadingSchematic(context, buttonMin, 1.0f - cubeValue);
            }
            this.renderAmountCube(context, buttonMin, gpumeshmap, cubeValue, gpumeshmap.lastNanoTime == 0L ? 1.0f : AmountPreviewUtils.getAmountForFloat(cubeSchematicValue));
        } else if (this.schematicsSelectedTexts.length == 0 && this.schematicBuilder.getLoadedSchematic() == null) {
            MatrixStackUtilsRelease.render(context, buttonMin.cubeKnifeAmount, buttonMin.cubeSchematicAmount, buttonMin.cubeSchematicAmount2Cube, buttonMin.cubeSchematicAmount3Cube, IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("folder"), "No schematics yet", "Add .litematic or .schem files to the schematics folder");
        } else if (formatSchematicsTexts.isEmpty()) {
            MatrixStackUtilsRelease.render(context, buttonMin.cubeKnifeAmount, buttonMin.cubeSchematicAmount, buttonMin.cubeSchematicAmount2Cube, buttonMin.cubeSchematicAmount3Cube, MatrixStackUtilsRelease.getIdentifier("cube"), "Pick a schematic", "Choose one from the list");
        } else if (gpumeshmap != null && gpumeshmap.upload != null && gpumeshmap.upload.isUnfinishedSink()) {
            MatrixStackUtilsRelease.render(context, buttonMin.cubeKnifeAmount, buttonMin.cubeSchematicAmount, buttonMin.cubeSchematicAmount2Cube, buttonMin.cubeSchematicAmount3Cube, MatrixStackUtilsRelease.getIdentifier("cube"), "Nothing to preview", "This schematic has no blocks");
        } else if (gpumeshmap != null && gpumeshmap.upload != null && SchemKothUtils.isPipelinesCompile()) {
            this.renderCubePreview(context, buttonMin);
        } else if (this.canFileLoad(formatSchematicsTexts)) {
            MatrixStackUtilsRelease.render(context, buttonMin.cubeKnifeAmount, buttonMin.cubeSchematicAmount, buttonMin.cubeSchematicAmount2Cube, buttonMin.cubeSchematicAmount3Cube, MatrixStackUtilsRelease.getIdentifier("cross"), "Couldn't load this schematic", "The file may be damaged or from an unsupported version");
        } else if (gpumeshmap != null && gpumeshmap.couldnUnsupportedFlag) {
            MatrixStackUtilsRelease.render(context, buttonMin.cubeKnifeAmount, buttonMin.cubeSchematicAmount, buttonMin.cubeSchematicAmount2Cube, buttonMin.cubeSchematicAmount3Cube, MatrixStackUtilsRelease.getIdentifier("cube"), "Couldn't build the 3D preview", "The schematic itself loaded fine");
        } else {
            this.renderLoadingSchematic(context, buttonMin, 1.0f);
        }
    }

    private void handleModFloor(int modFloorValue) {
        int modFloorLimit = this.layerCount;
        if (modFloorLimit > 1 && modFloorValue != 0) {
            int modFloorValue2 = this.floorMod < 0 ? modFloorLimit - 1 : this.floorMod;
            int floorMod = Math.floorMod(modFloorValue2 - Integer.signum(modFloorValue), modFloorLimit);
            this.floorMod = floorMod >= modFloorLimit - 1 ? -1 : floorMod;
        }
    }

    private void renderCubePreview(DrawContext context, ButtonMin buttonMin) {
        MatrixStackUtilsRelease.render(context, buttonMin.cubeKnifeAmount, buttonMin.cubeSchematicAmount, buttonMin.cubeSchematicAmount2Cube, buttonMin.cubeSchematicAmount3Cube, MatrixStackUtilsRelease.getIdentifier("cube"), "3D preview unavailable", "The preview renderer was turned off after an error");
    }

    public static String getFormat(String previewSchematicText) {
        PreviewSchematic thisMeshGpu2 = thisMeshGpu;
        if (thisMeshGpu2 != null && MinecraftClient.getInstance().currentScreen == thisMeshGpu2) {
            String[] split = previewSchematicText.trim().split("\\s+");
            try {
                String lowerCase;
                switch (lowerCase = split[0].toLowerCase(Locale.ROOT)) {
                    case "orbit": {
                        thisMeshGpu2.updateMinMax();
                        float float2 = Float.parseFloat(split[1]);
                        float previewSchematicValue = split.length > 2 ? Float.parseFloat(split[2]) : 26.0f;
                        thisMeshGpu2.cubeOrbit.updateMaxAmount();
                        thisMeshGpu2.cubeOrbit.handleAmount(-(float2 - thisMeshGpu2.cubeOrbit.getSmoothedYaw()) / 1.6f, (previewSchematicValue - thisMeshGpu2.cubeOrbit.getSmoothedPitch()) / 0.6f);
                        thisMeshGpu2.cubeOrbit.updateMaxFlag();
                        break;
                    }
                    case "zoom": {
                        thisMeshGpu2.cubeOrbit.handleAmount(Float.parseFloat(split[1]));
                        break;
                    }
                    case "layer": {
                        int layerCount2 = thisMeshGpu2.layerCount;
                        int previewSchematicLimit = split[1].equalsIgnoreCase("all") ? -1 : Integer.parseInt(split[1]) - 1;
                        thisMeshGpu2.floorMod = previewSchematicLimit >= 0 && previewSchematicLimit < layerCount2 - 1 ? previewSchematicLimit : -1;
                        break;
                    }
                    case "pick": {
                        int index = Integer.parseInt(split[1]) - 1;
                        if (index >= 0 && index < thisMeshGpu2.schematicsSelectedTexts.length) {
                            thisMeshGpu2.handleMeshText(thisMeshGpu2.schematicsSelectedTexts[index]);
                            thisMeshGpu2.previewRail.handleCrossfadeFlag(thisMeshGpu2.selectedSchematicsValue, true);
                        }
                        break;
                    }
                    case "pan": {
                        thisMeshGpu2.updateMinMax();
                        thisMeshGpu2.parseFloat = Float.parseFloat(split[1]);
                        thisMeshGpu2.floatParse = Float.parseFloat(split[2]);
                        thisMeshGpu2.updateUploadParse();
                        break;
                    }
                    case "reset": {
                        thisMeshGpu2.updateParseMin();
                        break;
                    }
                    case "spin": {
                        thisMeshGpu2.cubeOrbit.getAmount(split.length > 1 && split[1].equalsIgnoreCase("off") ? 0.0f : 9.0f);
                        break;
                    }
                    default: {
                        return "schem: unknown " + previewSchematicText;
                    }
                }
            } catch (RuntimeException e) {
                return "schem: bad args " + previewSchematicText;
            }
            Slot gpumeshmap = thisMeshGpu2.gpuMeshMap.get(thisMeshGpu2.gpuMeshText);
            return String.format(Locale.ROOT, "schem %s -> file=%s mesh=%s layers=%d layer=%d yaw=%.1f pitch=%.1f zoom=%.2f gpu=%s", previewSchematicText, thisMeshGpu2.gpuMeshText, gpumeshmap != null && gpumeshmap.gpuBufferHelper != null, gpumeshmap != null && gpumeshmap.upload != null ? gpumeshmap.upload.gpuUploadValue : 0, thisMeshGpu2.layersAllValue, Float.valueOf(thisMeshGpu2.cubeOrbit.getSmoothedYaw()), Float.valueOf(thisMeshGpu2.cubeOrbit.getSmoothedPitch()), Float.valueOf(thisMeshGpu2.cubeOrbit.getSmoothedDistance()), SchemKothUtils.isPipelinesCompile() ? "failed" : "ok");
        }
        return "schem: preview not open";
    }

    public static String formatTextForString(String previewSchematicText) {
        return PreviewSchematic.formatConvertedCompile(previewSchematicText, true, false);
    }

    private void renderPartialPreview(DrawContext context, ButtonMin buttonMin, boolean partialPreviewFlag) {
        if (this.partialPreviewText != null && this.append != null) {
            float partialPreviewValue = 12.0f;
            float matrixStackValue = MatrixStackUtilsAmount.getAmount(buttonMin.cubeSchematicAmount + 6.0f);
            float partialPreviewValue3 = buttonMin.cubeKnifeAmount + buttonMin.cubeSchematicAmount2Cube - 6.0f;
            float partialPreviewValue4 = PreviewSchematic.getAmount(this.append);
            float partialPreviewValue5 = PreviewSchematic.getAmount(this.partialPreviewText);
            PreviewSchematic.render(context, this.append, partialPreviewValue3 - partialPreviewValue4, matrixStackValue, partialPreviewValue4, partialPreviewValue, -7630437);
            PreviewSchematic.render(context, this.partialPreviewText, partialPreviewValue3 - partialPreviewValue4 - 3.0f - partialPreviewValue5, matrixStackValue, partialPreviewValue5, partialPreviewValue, -7630437);
            if (partialPreviewFlag) {
                float materialFactor = PreviewSchematic.getAmount(PARTIAL_PREVIEW);
                PreviewSchematic.render(context, PARTIAL_PREVIEW, partialPreviewValue3 - partialPreviewValue4 - partialPreviewValue5 - 6.0f - materialFactor, matrixStackValue, materialFactor, partialPreviewValue, -1535700);
            }
        }
    }

    @Override
    public void handleMatrixParse(ButtonMin buttonMin, double matrixParseValue, double minmaxValue, double orbitValue, double rotateQuaternionfValue, int button) {
        if (button != 0) {
            float matrixParseDivisor;
            Slot gpumeshmap = this.gpuMeshMap.get(this.gpuMeshText);
            if (gpumeshmap != null && gpumeshmap.upload != null && !((matrixParseDivisor = gpumeshmap.cubeScale * this.cubeOrbit.getSmoothedDistance()) <= 0.0f)) {
                float matrixParseFactor = 1.0f / KothRoundedUtils.getFramebufferHeight();
                this.parseFloat += (float)orbitValue * matrixParseFactor / matrixParseDivisor;
                this.floatParse -= (float)rotateQuaternionfValue * matrixParseFactor / matrixParseDivisor;
                this.updateUploadParse();
            }
        } else {
            if (orbitValue != 0.0 || rotateQuaternionfValue != 0.0) {
                this.lastNanoTime = 0L;
            }
            this.cubeOrbit.handleAmount(orbitValue, rotateQuaternionfValue);
        }
    }

    protected final boolean isMeshGpuSchematicBuilder() {
        String loadedSchematicText = this.schematicBuilder.getLoadedFileName();
        return !this.gpuMeshText.isEmpty() && this.gpuMeshText.equals(loadedSchematicText) && this.schematicBuilder.getLoadedSchematic() != null && this.meshText == null && !this.isLoadingBuilder();
    }

    @Override
    public void removed() {
        super.removed();
        this.updateMeshGpu();
    }

    private void handleSchematicsSelected(String gpuMeshText) {
        this.previewSchematicText = this.gpuMeshText;
        this.gpuMeshText = gpuMeshText;
        this.selectedSchematicsValue = this.getSchematicsTexts(gpuMeshText);
        this.updateParseMod();
        if (this.selectedSchematicsValue >= 0) {
            this.previewRail.handleCrossfadeFlag(this.selectedSchematicsValue, true);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderAmountCube(DrawContext context, ButtonMin buttonMin, Slot slot, float cubeValue, float x2) {
        if (!SchemKothUtils.isPipelinesCompileSchemKothActive()) {
            this.renderCubePreview(context, buttonMin);
        } else if (!(cubeValue <= 0.002f)) {
            boolean equals;
            BakedQuadUtils.Result upload = slot.upload;
            float cubeFactor = 1.0f / KothRoundedUtils.getFramebufferHeight();
            int max = Math.max(1, Math.round(buttonMin.cubeSchematicAmount2Cube * cubeFactor));
            int max2 = Math.max(1, Math.round(buttonMin.cubeSchematicAmount3Cube * cubeFactor));
            if (slot.cachedLayerMax != max || slot.cubeValue != max2) {
                slot.cachedLayerMax = max;
                slot.cubeValue = max2;
                slot.cubeScale = MatrixRotateUtilsAmount2.getAmount(upload.primaryRed, upload.uploadParseAmount, upload.cubeAmount, max, max2, 26.0f);
            }
            int cubeLimit = (equals = slot.cubeText.equals(this.gpuMeshText)) ? this.layersAllValue : -1;
            float x = slot.cubeScale * this.cubeOrbit.getSmoothedDistance();
            float rotateTranslateBound = MatrixRotateUtilsAmount2.getAmount(upload.primaryRed, upload.uploadParseAmount, upload.cubeAmount);
            MatrixRotateUtilsAmount2.getRotateTranslate(this.cubeMatrix4f, upload.secondaryRed, upload.cubeScale, upload.secondaryBlue, rotateTranslateBound, this.cubeOrbit.getSmoothedYaw(), this.cubeOrbit.getSmoothedPitch(), x, equals ? this.parseCount : 0.0f, equals ? this.uploadParseCount : 0.0f, max, max2);
            GpuBufferHelper gpuBufferHelper = cubeLimit >= 0 && slot.capsValue == cubeLimit ? slot.gpuBufferHelperCapsSchem : null;
            int deviceTexture = SchemKothUtils.getDeviceTexture(max, max2);
            float panelOverlay = KothRoundedUtils.getPanelOverlay(cubeValue);
            boolean translatePush = MatrixStackUtilsRelease.canTranslatePush(context, buttonMin.getCubeAmount(), buttonMin.getCubeSchematic(), x2, 0.0f);
            try {
                SchemKothUtils.handleSchemSampler(slot.gpuBufferHelper, upload.getUploadCaps(cubeLimit), upload.getUnfinishedSink(cubeLimit), cubeLimit > 0 ? upload.getUploadCaps(cubeLimit - 1) : 0, cubeLimit > 0 ? upload.getUnfinishedSink(cubeLimit - 1) : 0, upload.getUnfinishedSinkForInt(cubeLimit), cubeLimit > 0 ? upload.getUnfinishedSinkForInt(cubeLimit - 1) : 0, gpuBufferHelper, this.cubeMatrix4f, max * deviceTexture, max2 * deviceTexture);
                SchemKothUtils.handleOrderFramebuffer(MatrixPeekUtilsRender.getMatrixStack().peek().getPositionMatrix(), buttonMin.cubeKnifeAmount, buttonMin.cubeSchematicAmount, buttonMin.cubeSchematicAmount2Cube, buttonMin.cubeSchematicAmount3Cube, buttonMin.renderAmount, KothRoundedUtils.getPanelOverlay());
            } catch (Throwable e) {
                SchemKothUtils.handlePipelinesCompile("render", e);
            } finally {
                MatrixStackUtilsRelease.renderPopMatrices(context, translatePush);
                KothRoundedUtils.handlePanelOverlay(panelOverlay);
            }
        }
    }

    @Override
    public float getSchematicMaterialsAmount() {
        return 500.0f;
    }

    @Override
    public void handleFolderDone(PreviewText previewText) {
        if (this.schematicsSelectedTexts.length == 0 && this.schematicBuilder.getLoadedSchematic() == null) {
            previewText.getText(KOTHENGINE_SCHEMATICS).getFlag().getClass073("folder", "Open folder", this.folder);
        }
    }

    public PreviewSchematic(Screen screen, SchematicLoader schematicBuilder) {
        this(screen, schematicBuilder, "Schematic Preview");
    }

    @Override
    public void handleInspectsSchematics(int index2) {
        if (index2 >= 0 && index2 < this.schematicsSelectedTexts.length) {
            this.handleMeshText(this.schematicsSelectedTexts[index2]);
        }
    }

    @Override
    public void handleThumbsAmount(float thumbsValue) {
        long nanoTime = System.nanoTime();
        if (nanoTime - this.lastNanoTimeThumbs > 1500000000L) {
            this.lastNanoTimeThumbs = nanoTime;
            this.updateSchematicsSelectedSchematicBuilder();
        }
        this.cubeOrbit.handleAmountMax(thumbsValue);
        this.handleAmountParse(thumbsValue);
        this.updateTextMesh();
        this.updateUploadUnsupported();
        this.updateModLayers();
        Slot gpumeshmap = this.gpuMeshMap.get(this.gpuMeshText);
        boolean thumbsFlag = gpumeshmap != null && gpumeshmap.gpuBufferHelper != null;
        this.thumbsAmount = AmountPreviewUtils.getAmount(this.thumbsAmount, !thumbsActive && thumbsFlag ? 1.0f : 0.0f, 8.0f, thumbsValue, 0.002f);
    }

    private String formatSchematicsTexts(int index) {
        return this.getShowSchematics() != 0 && index >= 0 && index < this.schematicsSelectedTexts.length ? this.schematicsSelectedTexts[index] : this.gpuMeshText;
    }

    private int getSchematicsTexts(String schematicsText) {
        if (schematicsText != null && !schematicsText.isEmpty()) {
            for (int i = 0; i < this.schematicsSelectedTexts.length; ++i) {
                if (!this.schematicsSelectedTexts[i].equals(schematicsText)) continue;
                return i;
            }
            return -1;
        }
        return -1;
    }

    private void handleTextsSchematics(List<String> arrayList) {
        this.copyOf = List.copyOf(arrayList);
        int listSize = arrayList.size();
        String[] array = arrayList.toArray(new String[0]);
        String[] strings = new String[listSize];
        HashMap<String, Object> hashMap = new HashMap<String, Object>();
        for (int i = 0; i < listSize; ++i) {
            strings[i] = PreviewSchematic.formatText(array[i], true);
            hashMap.merge(strings[i].toLowerCase(Locale.ROOT), 1, (obj, obj2) -> Integer.sum((Integer)obj, (Integer)obj2));
        }
        for (int j = 0; j < listSize; ++j) {
            if ((Integer)hashMap.get(strings[j].toLowerCase(Locale.ROOT)) <= 1) continue;
            strings[j] = PreviewSchematic.formatText(array[j], false);
        }
        Integer[] integers = new Integer[listSize];
        for (int k = 0; k < listSize; ++k) {
            integers[k] = k;
        }
        Arrays.sort(integers, (index, index2) -> {
            int var4x = String.CASE_INSENSITIVE_ORDER.compare(strings[index], strings[index2]);
            return var4x != 0 ? var4x : array[index].compareTo(array[index2]);
        });
        this.schematicsSelectedTexts = new String[listSize];
        this.schematicsTexts = new String[listSize];
        for (int m = 0; m < listSize; ++m) {
            this.schematicsSelectedTexts[m] = array[integers[m]];
            this.schematicsTexts[m] = strings[integers[m]];
        }
    }

    @Override
    public boolean canMatrixStack(ButtonMin buttonMin, double matrixStackValue, double mouseY, int glfwValue) {
        long nanoTime = System.nanoTime();
        if (glfwValue == 0) {
            if (this.lastNanoTime != 0L && nanoTime - this.lastNanoTime < 300000000L) {
                this.lastNanoTime = 0L;
                this.updateParseMin();
                return true;
            }
            this.lastNanoTime = nanoTime;
            this.updateMinMax();
            this.cubeOrbit.updateMaxAmount();
            return true;
        }
        this.updateMinMax();
        return true;
    }

    @Override
    public boolean canMaxSubstring(int substringValue, int modifiers) {
        switch (substringValue) {
            case 82: {
                this.updateParseMin();
                return true;
            }
            case 266: {
                this.handleModFloorForInt(1);
                return true;
            }
            case 267: {
                this.handleModFloorForInt(-1);
                return true;
            }
        }
        return false;
    }

    private void updateParseMin() {
        this.cubeOrbit.updateAmountMax();
        this.cubeOrbit.getAmount(9.0f);
        this.floatParse = 0.0f;
        this.parseFloat = 0.0f;
        this.parseActive = false;
    }

    private void updateSchematicsSelectedSchematicBuilder() {
        try {
            this.schematicBuilder.refreshFolderList();
        } catch (Throwable throwable) {
            // empty catch block
        }
        List<String> schematicsFolderItems = this.schematicBuilder.getFolderFileNames();
        if (!this.isEquals(schematicsFolderItems)) {
            int selectedSchematicsValue = this.selectedSchematicsValue;
            this.handleTextsSchematics(schematicsFolderItems);
            this.selectedSchematicsValue = this.getSchematicsTexts(this.gpuMeshText);
            if (this.selectedSchematicsValue >= 0) {
                this.previewRail.handleCrossfadeFlag(this.selectedSchematicsValue, false);
            } else if (this.schematicsSelectedTexts.length > 0 && !this.isClericLimits()) {
                int index = Math.max(0, Math.min(this.schematicsSelectedTexts.length - 1, selectedSchematicsValue));
                this.handleMeshText(this.schematicsSelectedTexts[index]);
                this.previewRail.handleCrossfadeFlag(this.selectedSchematicsValue, true);
            }
        }
    }

    @Override
    public int getShowSchematics() {
        return this.schematicsSelectedTexts.length >= 2 ? this.schematicsSelectedTexts.length : 0;
    }

    private void render(DrawContext context, ButtonMin buttonMin, String previewSchematicText, Identifier id2, float previewSchematicValue, float matrixStackValue, float materialFactor, boolean previewSchematicFlag, Runnable runnable) {
        float previewSchematicLimit;
        float f = previewSchematicLimit = previewSchematicFlag ? buttonMin.getMin(previewSchematicText, previewSchematicValue, matrixStackValue, 12.0f, materialFactor) : 0.0f;
        if (previewSchematicLimit > 0.01f) {
            MatrixPeekUtilsRender.renderMatrixPeek(context, previewSchematicValue + 1.5f, matrixStackValue + 1.5f, 9.0f, materialFactor - 3.0f, 2.5f, MatrixStackUtilsAmount.getValue(-1, 0.07f * previewSchematicLimit));
        }
        MatrixStackUtilsRelease.handle(id2, MatrixStackUtilsAmount.getAmount(previewSchematicValue + 3.0f), MatrixStackUtilsAmount.getAmount(matrixStackValue + (materialFactor - 6.0f) / 2.0f), 6.0f, previewSchematicFlag ? CardMatrixUtils.getValue(-7630437, -920587, previewSchematicLimit) : -11117467);
        if (previewSchematicFlag) {
            buttonMin.handle(previewSchematicText, previewSchematicValue, matrixStackValue, 12.0f, materialFactor, runnable);
        }
    }

    private void handleMeshText(String gpuMeshText) {
        if (gpuMeshText != null && !gpuMeshText.equals(this.gpuMeshText)) {
            this.previewSchematicText = this.gpuMeshText;
            this.gpuMeshText = gpuMeshText;
            this.selectedSchematicsValue = this.getSchematicsTexts(gpuMeshText);
            this.updateParseMod();
            String loadedSchematicText = this.schematicBuilder.getLoadedFileName();
            this.meshText = gpuMeshText.equals(loadedSchematicText) && this.schematicBuilder.getLoadedSchematic() != null ? null : gpuMeshText;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderResetView(DrawContext context, ButtonMin buttonMin, float viewValue, boolean viewFlag) {
        float materialFactor = 13.0f;
        float cubeSchematicValue = 10.0f + (float)Math.ceil(MatrixStackUtilsRelease.getAmount(RESET_VIEW, 0.72f)) + 10.0f;
        float buttonValue = MatrixStackUtilsAmount.getAmount(buttonMin.cubeKnifeAmount + buttonMin.cubeSchematicAmount2Cube - 6.0f - cubeSchematicValue);
        float cardMatrixFactor = viewFlag ? buttonMin.getMin("ov:reset", buttonValue, viewValue, cubeSchematicValue, materialFactor) : 0.0f;
        boolean translatePush = MatrixStackUtilsRelease.canTranslatePush(context, buttonValue + cubeSchematicValue / 2.0f, viewValue + materialFactor / 2.0f, buttonMin.getMin("ov:reset", 0.05f), 0.0f);
        try {
            MatrixStackUtilsRelease.renderReleaseRight(context, buttonValue, viewValue, cubeSchematicValue, materialFactor, 4.0f, cardMatrixFactor, 0.0f);
            float matrixStackValue = buttonValue + 5.0f;
            int releaseRight = MatrixStackUtilsRelease.getReleaseRight(cardMatrixFactor, 0.0f);
            MatrixStackUtilsRelease.handle(IcoGenUtils.getIdentifier("rotate-ccw"), matrixStackValue, MatrixStackUtilsAmount.getAmount(viewValue + (materialFactor - 7.0f) / 2.0f), 7.0f, releaseRight);
            MatrixStackUtilsRelease.handle(RESET_VIEW, matrixStackValue + 7.0f + 3.0f, viewValue, materialFactor, 0.72f, releaseRight);
        } finally {
            MatrixStackUtilsRelease.renderPopMatrices(context, translatePush);
        }
        if (viewFlag) {
            buttonMin.handle("ov:reset", buttonValue, viewValue, cubeSchematicValue, materialFactor, this.resetAction);
        }
    }

    private void handleGpuUpload(Slot slot, BakedQuadUtils.Result upload) {
        boolean hasGpubufferhelper;
        GpuBufferHelper gpuBufferHelper = null;
        if (!upload.isUnfinishedSink() && SchemKothUtils.isPipelinesCompileSchemKothActive()) {
            try {
                gpuBufferHelper = GpuBufferHelper.getVertexClose(upload.upload, upload.unfinishedSink, upload.unfinishedSink2UnfinishedSin, "koth_schem_preview");
            } catch (Throwable e) {
                SchemKothUtils.handlePipelinesCompile("upload", e);
            }
        }
        upload.upload.releaseVertexData();
        upload.unfinishedSink.releaseVertexData();
        upload.unfinishedSink2UnfinishedSin.releaseVertexData();
        boolean bl = hasGpubufferhelper = slot.gpuBufferHelper != null;
        if (slot.gpuBufferHelper != null) {
            slot.gpuBufferHelper.close();
        }
        if (slot.gpuBufferHelperCapsSchem != null) {
            slot.gpuBufferHelperCapsSchem.close();
        }
        if (slot.threadExecutor != null) {
            slot.threadExecutor.updateFlag();
        }
        slot.gpuBufferHelperCapsSchem = null;
        slot.threadExecutor = null;
        slot.capsValue = -1;
        slot.gpuBufferHelper = gpuBufferHelper;
        slot.upload = upload;
        slot.couldnUnsupportedFlag = false;
        slot.cubeValue = -1;
        slot.cachedLayerMax = -1;
        long l = slot.lastNanoTime = hasGpubufferhelper ? 0L : System.nanoTime();
        if (slot.cubeText.equals(this.gpuMeshText)) {
            this.layersAllValue = -1;
            if (this.floorMod >= upload.gpuUploadValue - 1) {
                this.floorMod = -1;
            }
        }
    }

    @Override
    public void handleMatrixStack(ButtonMin buttonMin, double matrixStackValue, double mouseReleasedValue, int button) {
        if (button == 0) {
            this.cubeOrbit.updateMaxFlag();
        }
    }

    private void updateMeshGpu() {
        for (Slot slot : this.gpuMeshMap.values()) {
            slot.updateGpuBuffer();
        }
        this.gpuMeshMap.clear();
        SchemKothUtils.updateCompositeSimple();
        if (thisMeshGpu == this) {
            thisMeshGpu = null;
        }
    }

    private static String formatConvertedCompile(String convertedCompileText, boolean convertedCompileFlag, boolean previewSchematicFlag) {
        int index;
        String trim2;
        Matcher matcher2;
        String moneyEnoughText;
        String formatText2;
        String compileCommandText = formatText2 = PreviewSchematic.formatText(convertedCompileText == null ? "" : convertedCompileText);
        do {
            moneyEnoughText = compileCommandText;
        } while (!(compileCommandText = compileCommandText.replaceAll("(?i)[-_ ]+(converted|copy|from-[\\w.-]+)$", "")).equals(moneyEnoughText) && !compileCommandText.isEmpty());
        if (convertedCompileFlag) {
            Matcher matcher = compile.matcher(compileCommandText);
            StringBuilder stringBuilder = new StringBuilder();
            while (matcher.find()) {
                int convertedCompileCounter = 0;
                for (int i = matcher.start(); i < matcher.end(); ++i) {
                    if (!Character.isLetter(compileCommandText.charAt(i))) continue;
                    ++convertedCompileCounter;
                }
                matcher.appendReplacement(stringBuilder, convertedCompileCounter >= 4 ? " " : Matcher.quoteReplacement(matcher.group()));
            }
            matcher.appendTail(stringBuilder);
            if (stringBuilder.toString().trim().length() >= 3) {
                compileCommandText = stringBuilder.toString();
            }
        }
        if (compileCommandText.indexOf(95) >= 0) {
            compileCommandText = compileCommandText.replaceAll("([A-Za-z0-9])_s(_|$)", "$1's ").replace('_', ' ');
        }
        if (compileCommandText.indexOf(32) < 0) {
            compileCommandText = compileCommandText.replace('-', ' ');
        }
        String trim = compileCommandText.replaceAll("\\s+", " ").trim();
        if (previewSchematicFlag && (matcher2 = previewSchematicPattern.matcher(trim)).find() && !matcher2.group(1).equalsIgnoreCase(matcher2.group(2)) && !REQUEST_DESIGN_SET.contains(matcher2.group(2).toLowerCase(Locale.ROOT)) && (trim2 = trim.substring(0, matcher2.end(1)).trim()).length() >= 3) {
            trim = trim2;
        }
        int varLength = trim.length();
        for (index = 0; index < varLength && SEPARATOR_CHARS.indexOf(trim.charAt(index)) >= 0; ++index) {
        }
        while (varLength > index && SEPARATOR_CHARS.indexOf(trim.charAt(varLength - 1)) >= 0) {
            --varLength;
        }
        String substring = trim.substring(index, varLength);
        if (substring.isEmpty()) {
            return formatText2;
        }
        boolean upperCase3 = false;
        for (int j = 0; j < substring.length() && !upperCase3; ++j) {
            upperCase3 = Character.isUpperCase(substring.charAt(j));
        }
        return upperCase3 ? substring : Character.toUpperCase(substring.charAt(0)) + substring.substring(1);
    }

    protected PreviewSchematic(Screen screen, SchematicLoader schematicBuilder, String previewSchematicText) {
        super(screen, previewSchematicText);
        String layersText;
        this.cubeMatrix4f = new Matrix4f();
        this.gpuMeshMap = new LinkedHashMap<String, Slot>();
        this.intConsumer = this::handleModFloorForInt;
        this.chevronLnextIntConsumer = this::handleModFloor;
        this.resetAction = this::updateParseMin;
        this.chevronLnextAction = () -> this.handleModFloorForInt(-1);
        this.lnextChevronAction = () -> this.handleModFloorForInt(1);
        this.folder = this::updateBuilderSchematic;
        this.schematicsSelectedTexts = new String[0];
        this.schematicsTexts = new String[0];
        this.copyOf = List.of();
        this.lastLayersMin = Integer.MIN_VALUE;
        this.previewSchematicValue = Integer.MIN_VALUE;
        this.schematicBuilder = schematicBuilder;
        this.handleTextsSchematics(schematicBuilder.getFolderFileNames());
        this.layersText = layersText = schematicBuilder.getLoadedFileName() == null ? "" : schematicBuilder.getLoadedFileName();
        this.gpuMeshText = !layersText.isEmpty() ? layersText : (this.schematicsSelectedTexts.length > 0 ? this.schematicsSelectedTexts[0] : "");
        this.selectedSchematicsValue = this.getSchematicsTexts(this.gpuMeshText);
        if (this.selectedSchematicsValue >= 0) {
            this.previewRail.handleCrossfadeFlag(this.selectedSchematicsValue, false);
        }
        if (!(this.gpuMeshText.isEmpty() || this.gpuMeshText.equals(layersText) && schematicBuilder.getLoadedSchematic() != null)) {
            this.meshText = this.gpuMeshText;
        }
    }

    private void updateTextMesh() {
        String layersText = this.schematicBuilder.getLoadedFileName() == null ? "" : this.schematicBuilder.getLoadedFileName();
        ElseBuilder loadedSchematic = this.schematicBuilder.getLoadedSchematic();
        boolean loadingBuilder = this.isLoadingBuilder();
        boolean clericLimits = this.isClericLimits();
        if (this.meshText == null && !loadingBuilder && !clericLimits && layersText.isEmpty() && loadedSchematic != null && this.selectedSchematicsValue >= 0 && !this.canFileLoad(this.gpuMeshText)) {
            this.meshText = this.gpuMeshText;
        }
        if (this.meshText != null && !loadingBuilder && !clericLimits) {
            String meshText = this.meshText;
            this.meshText = null;
            if (!meshText.equals(layersText) || loadedSchematic == null) {
                this.schematicBuilder.loadSchematicAsync(meshText);
                loadingBuilder = true;
            }
        }
        if (!layersText.equals(this.layersText)) {
            this.layersText = layersText;
            if (!(layersText.isEmpty() || layersText.equals(this.gpuMeshText) || this.meshText != null || loadingBuilder)) {
                this.handleSchematicsSelected(layersText);
            } else if (layersText.isEmpty() && loadedSchematic == null && this.meshText == null && !loadingBuilder && !this.gpuMeshText.isEmpty() && !this.canFileLoad(this.gpuMeshText)) {
                this.previewSchematicText = this.gpuMeshText;
                this.gpuMeshText = "";
                this.selectedSchematicsValue = -1;
                this.previewRail.updateMaxFlag();
            }
        }
        if (loadedSchematic != null && this.gpuMeshText.equals(layersText)) {
            this.handleUnsupportedElse(this.getMeshGpu(this.gpuMeshText), loadedSchematic);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void handleDragPan(ButtonMin buttonMin, float dragPanValue) {
        if (!(this.thumbsAmount <= 0.004f)) {
            if (this.dragPanAmount < 0.0f) {
                this.dragPanAmount = MatrixStackUtilsRelease.getAmount(DRAG_ROTATE_SCROLL, 0.72f);
            }
            if (!(this.dragPanAmount > buttonMin.cubeSchematicAmount2Cube - 16.0f)) {
                float panelOverlay = KothRoundedUtils.getPanelOverlay(this.thumbsAmount);
                try {
                    MatrixStackUtilsRelease.handle(DRAG_ROTATE_SCROLL, MatrixStackUtilsAmount.getAmount(buttonMin.getCubeAmount() - this.dragPanAmount / 2.0f), dragPanValue, 10.0f, 0.72f, -7630437);
                } finally {
                    KothRoundedUtils.handlePanelOverlay(panelOverlay);
                }
            }
        }
    }

    private String formatLayersAll() {
        int min;
        int max = Math.max(1, this.layerCount);
        int n = min = this.floorMod < 0 ? max - 1 : Math.min(this.floorMod, max - 1);
        if (min != this.lastLayersMin || max != this.lastLayersMax) {
            this.lastLayersMin = min;
            this.lastLayersMax = max;
            this.layersAllText = min >= max - 1 ? "All layers" : "Layer " + (min + 1) + " of " + max;
        }
        return this.layersAllText;
    }

    @Override
    public void renderCubeAmountForDrawContextButtonMin(DrawContext context, ButtonMin buttonMin) {
        TextureImageUtils.renderBackdropZoom(context, 0, buttonMin.cubeKnifeAmount, buttonMin.cubeSchematicAmount, buttonMin.cubeSchematicAmount2Cube, buttonMin.cubeSchematicAmount3Cube, buttonMin.renderAmount);
        float cubeAmount = buttonMin.getCubeAmount();
        float cubeValue = buttonMin.getCubeSchematic() - buttonMin.cubeSchematicAmount3Cube * 0.03f;
        float cubeBound = buttonMin.cubeSchematicAmount2Cube * 0.34f;
        float hashHuntBound = buttonMin.cubeSchematicAmount3Cube * 0.34f;
        MatrixPeekUtilsRender.renderMatrixPeekForDrawContextFloat(context, cubeAmount - cubeBound / 2.0f, cubeValue - hashHuntBound / 2.0f, cubeBound, hashHuntBound, Math.min(cubeBound, hashHuntBound) / 2.0f, CardMatrixUtils.getReleaseRight(0.07), Math.min(buttonMin.cubeSchematicAmount2Cube, buttonMin.cubeSchematicAmount3Cube) * 0.22f, 1.0f);
    }

    private void handleAmountParse(float parseValue) {
        float layersAllAmount = this.cubeOrbit.getSmoothedDistance();
        if (this.parseActive && this.layersAllAmount > 0.0f && layersAllAmount != this.layersAllAmount) {
            float parseFactor = 1.0f / layersAllAmount - 1.0f / this.layersAllAmount;
            float parseValue2 = this.matrixAmount * parseFactor;
            float parseValue3 = this.panOffsetY * parseFactor;
            this.parseCount += parseValue2;
            this.uploadParseCount += parseValue3;
            this.parseFloat += parseValue2;
            this.floatParse += parseValue3;
            this.updateUploadParse();
        }
        if (layersAllAmount == this.cubeOrbit.getAmount()) {
            this.parseActive = false;
        }
        this.layersAllAmount = layersAllAmount;
        this.parseCount = AmountPreviewUtils.getAmount(this.parseCount, this.parseFloat, 20.0f, parseValue, 1.0E-4f);
        this.uploadParseCount = AmountPreviewUtils.getAmount(this.uploadParseCount, this.floatParse, 20.0f, parseValue, 1.0E-4f);
    }

    protected final String formatSchematicsSelected() {
        return this.selectedSchematicsValue >= 0 && this.selectedSchematicsValue < this.schematicsTexts.length ? this.schematicsTexts[this.selectedSchematicsValue] : "";
    }

    private boolean isEquals(List<String> schematicsFolderItems) {
        return schematicsFolderItems.equals(this.copyOf);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public void renderCubeAmount(DrawContext context, ButtonMin buttonMin) {
        Slot gpumeshmap = this.gpuMeshMap.get(this.gpuMeshText);
        boolean cubeFlag = gpumeshmap != null && gpumeshmap.gpuBufferHelper != null && gpumeshmap.upload != null && this.isMeshGpuSchematicBuilder();
        float cubeValue = MatrixStackUtilsAmount.getAmount(buttonMin.cubeSchematicAmount + buttonMin.cubeSchematicAmount3Cube - 6.0f - 13.0f);
        if (cubeFlag) {
            float previewValue = gpumeshmap.lastNanoTime == 0L ? Float.MAX_VALUE : (float)(System.nanoTime() - gpumeshmap.lastNanoTime) / 1000000.0f;
            float cubeLimit = gpumeshmap.lastNanoTime == 0L ? 1.0f : AmountPreviewUtils.getAmount10(previewValue);
            float panelOverlay = KothRoundedUtils.getPanelOverlay(cubeLimit);
            try {
                this.updateElseBuilder();
                this.renderPartialPreview(context, buttonMin, gpumeshmap.upload.cubeActive);
                this.renderChevronLnext(context, buttonMin, MatrixStackUtilsAmount.getAmount(buttonMin.cubeKnifeAmount + 6.0f), cubeValue, 13.0f, cubeLimit > 0.5f);
                this.renderResetView(context, buttonMin, cubeValue, cubeLimit > 0.5f);
            } finally {
                KothRoundedUtils.handlePanelOverlay(panelOverlay);
            }
        }
        this.handleDragPan(buttonMin, cubeFlag ? cubeValue - 13.0f : buttonMin.cubeSchematicAmount + buttonMin.cubeSchematicAmount3Cube - 20.0f);
    }

    private void handleUnsupportedElse(Slot slot, ElseBuilder elseBuilder) {
        if (slot.else2UnsupportedElse != elseBuilder) {
            if (slot.threadExecutorUnsupportedEls != null) {
                slot.threadExecutorUnsupportedEls.updateFlag();
            }
            slot.else2UnsupportedElse = elseBuilder;
            slot.couldnUnsupportedFlag = false;
            try {
                slot.threadExecutorUnsupportedEls = BakedQuadUtils.getThreadExecutor(elseBuilder, BakedQuadUtils.Env.getDefaultColors());
            } catch (Throwable e) {
                slot.threadExecutorUnsupportedEls = null;
                slot.couldnUnsupportedFlag = true;
            }
        }
    }

    private boolean canFileLoad(String fileLoadText) {
        if (fileLoadText != null && !fileLoadText.isEmpty()) {
            String schematicBuilderText = this.schematicBuilder.getStatusText();
            return schematicBuilderText != null && schematicBuilderText.endsWith(fileLoadText) ? schematicBuilderText.startsWith(LOAD) && schematicBuilderText.length() == LOAD.length() + fileLoadText.length() || schematicBuilderText.startsWith(FILE_MISSING) && schematicBuilderText.length() == FILE_MISSING.length() + fileLoadText.length() : false;
        }
        return false;
    }

    private void updateModLayers() {
        Slot gpumeshmap = this.gpuMeshMap.get(this.gpuMeshText);
        if (gpumeshmap != null && gpumeshmap.upload != null && gpumeshmap.gpuBufferHelper != null) {
            int gpuUploadValue = gpumeshmap.upload.gpuUploadValue;
            if (this.floorMod >= gpuUploadValue - 1) {
                this.floorMod = -1;
            }
            if (this.floorMod < 0) {
                this.layersAllValue = -1;
            } else if (gpumeshmap.capsValue == this.floorMod) {
                this.layersAllValue = this.floorMod;
            } else {
                if (this.layersAllValue >= 0 && gpumeshmap.capsValue != this.layersAllValue) {
                    this.layersAllValue = -1;
                }
                int modLayersValue = gpumeshmap.upload.capsSchemValue + this.floorMod;
                if (gpumeshmap.threadExecutor == null || gpumeshmap.threadExecutor.getValue() != modLayersValue) {
                    if (gpumeshmap.threadExecutor != null) {
                        gpumeshmap.threadExecutor.updateFlag();
                    }
                    try {
                        gpumeshmap.threadExecutor = BakedQuadUtils.getThreadExecutor(gpumeshmap.upload.arrayMax, modLayersValue);
                    } catch (Throwable e) {
                        gpumeshmap.threadExecutor = null;
                    }
                }
            }
        } else {
            this.layersAllValue = -1;
        }
    }

    @Override
    public String formatSchematicsText() {
        if (!this.gpuMeshText.equals(this.schematicsText) || this.selectedSchematicsValue != this.previewSchematicValue || this.schematicsSelectedTexts.length != this.schematicsValue) {
            this.schematicsText = this.gpuMeshText;
            this.previewSchematicValue = this.selectedSchematicsValue;
            this.schematicsValue = this.schematicsSelectedTexts.length;
            ElseBuilder loadedSchematic = this.schematicBuilder.getLoadedSchematic();
            String schematicsText = !this.gpuMeshText.isEmpty() ? PreviewSchematic.formatText(this.gpuMeshText) : (loadedSchematic != null && loadedSchematic.orElse != null && !loadedSchematic.orElse.isBlank() ? loadedSchematic.orElse : (this.schematicsSelectedTexts.length == 0 ? "No schematics found" : "No schematic selected"));
            this.schematicsSelectedText = this.selectedSchematicsValue >= 0 && this.schematicsSelectedTexts.length >= 2 ? schematicsText + "  \u00b7  " + (this.selectedSchematicsValue + 1) + " of " + this.schematicsSelectedTexts.length : schematicsText;
        }
        return this.schematicsSelectedText;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderLoadingSchematic(DrawContext context, ButtonMin buttonMin, float loadingSchematicValue) {
        if (!(loadingSchematicValue <= 0.002f)) {
            float panelOverlay = KothRoundedUtils.getPanelOverlay(loadingSchematicValue);
            try {
                float seconds = (float)(System.nanoTime() - this.lastNanoTimeLoadingSchematic) / 1.0E9f;
                float cubeAmount = buttonMin.getCubeAmount();
                float loadingSchematicValue2 = buttonMin.getCubeSchematic() - 6.0f;
                for (int i = 0; i < 3; ++i) {
                    float loadingSchematicValue3 = 0.5f + 0.5f * (float)Math.sin((double)(seconds * 1.1f) * Math.PI * 2.0 - (double)i * 0.7);
                    float matrixPeekValue = cubeAmount + (float)(i - 1) * 11.0f - 2.0f;
                    float configsLikeValue = loadingSchematicValue2 - 2.0f - 1.5f * loadingSchematicValue3;
                    MatrixPeekUtilsRender.renderMatrixPeek(context, matrixPeekValue, configsLikeValue, 4.0f, 4.0f, 2.0f, CardMatrixUtils.getReleaseRight(0.3 + 0.7 * (double)loadingSchematicValue3));
                }
                if (this.loadingSchematicAmount < 0.0f) {
                    this.loadingSchematicAmount = MatrixStackUtilsRelease.getAmount(LOADING_SCHEMATIC, 0.82f);
                }
                MatrixStackUtilsRelease.handle(LOADING_SCHEMATIC, MatrixStackUtilsAmount.getAmount(cubeAmount - this.loadingSchematicAmount / 2.0f), loadingSchematicValue2 + 8.0f, 10.0f, 0.82f, -7630437);
            } finally {
                KothRoundedUtils.handlePanelOverlay(panelOverlay);
            }
        }
    }

    private void updateUploadParse() {
        Slot gpumeshmap = this.gpuMeshMap.get(this.gpuMeshText);
        if (gpumeshmap != null && gpumeshmap.upload != null) {
            float uploadParseValue = MatrixRotateUtilsAmount2.getAmount(gpumeshmap.upload.primaryRed, gpumeshmap.upload.uploadParseAmount, gpumeshmap.upload.cubeAmount);
            this.parseFloat = MatrixRotateUtilsAmount2.getAmount(this.parseFloat, uploadParseValue);
            this.floatParse = MatrixRotateUtilsAmount2.getAmount(this.floatParse, uploadParseValue);
            this.parseCount = MatrixRotateUtilsAmount2.getAmount(this.parseCount, uploadParseValue);
            this.uploadParseCount = MatrixRotateUtilsAmount2.getAmount(this.uploadParseCount, uploadParseValue);
        }
    }

    private void updateUploadUnsupported() {
        for (Slot slot : this.gpuMeshMap.values()) {
            BakedQuadUtils.CapsJob threadExecutor;
            BakedQuadUtils.BuildJob threadExecutorUnsupportedEls = slot.threadExecutorUnsupportedEls;
            if (threadExecutorUnsupportedEls != null && threadExecutorUnsupportedEls.isFlag()) {
                slot.threadExecutorUnsupportedEls = null;
                if (!threadExecutorUnsupportedEls.isElseArrayActive()) {
                    BakedQuadUtils.Result upload = threadExecutorUnsupportedEls.getUpload();
                    if (threadExecutorUnsupportedEls.getThrowable() == null && upload != null) {
                        this.handleGpuUpload(slot, upload);
                    } else {
                        slot.couldnUnsupportedFlag = true;
                        if (threadExecutorUnsupportedEls.getThrowable() != null) {
                            // empty if block
                        }
                    }
                }
            }
            if ((threadExecutor = slot.threadExecutor) == null || !threadExecutor.isFlag()) continue;
            slot.threadExecutor = null;
            if (threadExecutor.isElseArrayActive() || threadExecutor.getColorsModelsCaps() == null || slot.upload == null) continue;
            this.handleCapsSchem(slot, threadExecutor);
        }
    }

    private void updateElseBuilder() {
        Slot gpumeshmap;
        ElseBuilder else22;
        String elseBuilderText = this.schematicBuilder.getLoadedFileName() == null ? "" : this.schematicBuilder.getLoadedFileName();
        ElseBuilder loadedSchematic = this.schematicBuilder.getLoadedSchematic();
        ElseBuilder elseBuilder = else22 = loadedSchematic != null && this.gpuMeshText.equals(elseBuilderText) ? loadedSchematic : null;
        if (else22 != null && else22 != this.activeBuilderEntry) {
            this.activeBuilderEntry = else22;
            this.partialPreviewText = else22.orElse2BuilderElse + " \u00d7 " + else22.orElse3BuilderElse + " \u00d7 " + else22.orElse4BuilderElse;
            this.append = String.format(Locale.ROOT, "%,d", else22.builderAutoValue) + (else22.builderAutoValue == 1 ? " block" : " blocks");
        }
        if ((gpumeshmap = this.gpuMeshMap.get(this.gpuMeshText)) != null && gpumeshmap.upload != null) {
            this.layerCount = gpumeshmap.upload.gpuUploadValue;
        } else if (this.activeBuilderEntry != null) {
            this.layerCount = this.activeBuilderEntry.orElse3BuilderElse;
        }
    }

    @Override
    public String formatTextsInspects(int index2) {
        return index2 >= 0 && index2 < this.schematicsTexts.length ? this.schematicsTexts[index2] : "";
    }

    private void updateParseMod() {
        this.floatParse = 0.0f;
        this.parseFloat = 0.0f;
        this.uploadParseCount = 0.0f;
        this.parseCount = 0.0f;
        this.parseActive = false;
        this.floorMod = -1;
        this.layersAllValue = -1;
    }

    private void updateBuilderSchematic() {
        this.schematicBuilder.openSchematicsFolder();
    }

    protected final void handleSchematicsSelected(int substringLimit) {
        if (substringLimit >= 0 && substringLimit < this.schematicsSelectedTexts.length) {
            this.handleMeshText(this.schematicsSelectedTexts[substringLimit]);
            this.previewRail.handleCrossfadeFlag(this.selectedSchematicsValue, true);
        }
    }

    @Override
    public float getAmount() {
        return 340.0f;
    }

    protected final String getGpuMeshText() {
        return this.gpuMeshText;
    }

    private Slot getMeshGpu(String meshGpuText) {
        Slot gpumeshmap = this.gpuMeshMap.get(meshGpuText);
        if (gpumeshmap != null) {
            return gpumeshmap;
        }
        if (this.gpuMeshMap.size() >= 2) {
            Iterator<Map.Entry<String, Slot>> iterator = this.gpuMeshMap.entrySet().iterator();
            while (iterator.hasNext() && this.gpuMeshMap.size() >= 2) {
                Map.Entry<String, Slot> entry = iterator.next();
                if (entry.getKey().equals(this.gpuMeshText) || entry.getKey().equals(this.previewSchematicText)) continue;
                entry.getValue().updateGpuBuffer();
                iterator.remove();
            }
            if (this.gpuMeshMap.size() >= 2) {
                Iterator<Map.Entry<String, Slot>> iterator2 = this.gpuMeshMap.entrySet().iterator();
                while (iterator2.hasNext() && this.gpuMeshMap.size() >= 2) {
                    Map.Entry<String, Slot> next2 = iterator2.next();
                    if (next2.getKey().equals(this.gpuMeshText)) continue;
                    next2.getValue().updateGpuBuffer();
                    iterator2.remove();
                }
            }
        }
        Slot slot = new Slot(meshGpuText);
        this.gpuMeshMap.put(meshGpuText, slot);
        return slot;
    }

    protected final void updateMeshText() {
        this.meshText = null;
        if (!this.gpuMeshText.isEmpty()) {
            this.previewSchematicText = this.gpuMeshText;
            this.gpuMeshText = "";
            this.selectedSchematicsValue = -1;
            this.previewRail.updateMaxFlag();
        }
    }

    public static String formatTextString(String previewSchematicText) {
        return PreviewSchematic.formatText(previewSchematicText, true);
    }

    private static String formatText(String previewSchematicText, boolean previewSchematicFlag) {
        return PreviewSchematic.formatConvertedCompile(previewSchematicText, previewSchematicFlag, previewSchematicFlag);
    }

    private void handleModFloorForInt(int modFloorValue) {
        int modFloorLimit = this.layerCount;
        if (modFloorLimit > 1 && modFloorValue != 0) {
            int modFloorValue2 = this.floorMod < 0 ? modFloorLimit - 1 : this.floorMod;
            int max2 = Math.max(0, Math.min(modFloorLimit - 1, modFloorValue2 + Integer.signum(modFloorValue)));
            this.floorMod = max2 >= modFloorLimit - 1 ? -1 : max2;
        }
    }

    static {
        previewSchematicPattern = Pattern.compile("(?i)(\\S+)\\s+by\\s+(\\S+)$");
        REQUEST_DESIGN_SET = Set.of("me", "you", "us", "them", "hand", "day", "night", "default", "itself", "design", "request");
    }

    private static final class Slot {
        BakedQuadUtils.Result upload;
        boolean couldnUnsupportedFlag;
        final String cubeText;
        ElseBuilder else2UnsupportedElse;
        GpuBufferHelper gpuBufferHelper;
        BakedQuadUtils.CapsJob threadExecutor;
        long lastNanoTime;
        int cachedLayerMax = -1;
        int capsValue = -1;
        int cubeValue = -1;
        BakedQuadUtils.BuildJob threadExecutorUnsupportedEls;
        GpuBufferHelper gpuBufferHelperCapsSchem;
        float cubeScale = 1.0f;

        void updateGpuBuffer() {
            if (this.threadExecutorUnsupportedEls != null) {
                this.threadExecutorUnsupportedEls.updateFlag();
            }
            this.threadExecutorUnsupportedEls = null;
            if (this.threadExecutor != null) {
                this.threadExecutor.updateFlag();
            }
            this.threadExecutor = null;
            if (this.gpuBufferHelper != null) {
                this.gpuBufferHelper.close();
            }
            this.gpuBufferHelper = null;
            if (this.gpuBufferHelperCapsSchem != null) {
                this.gpuBufferHelperCapsSchem.close();
            }
            this.gpuBufferHelperCapsSchem = null;
            this.capsValue = -1;
            this.upload = null;
            this.else2UnsupportedElse = null;
        }

        Slot(String text) {
            this.cubeText = text;
        }
    }
}

