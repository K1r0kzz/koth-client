/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.gui;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.config.KeybindSetting;
import dev.koth.engine.config.StringBase;
import dev.koth.engine.gui.ButtonBase;
import dev.koth.engine.gui.ButtonMin;
import dev.koth.engine.gui.FlagHandle;
import dev.koth.engine.gui.IntegerFlag;
import dev.koth.engine.gui.MatrixPeekUtilsRender;
import dev.koth.engine.gui.MatrixStackUtilsRelease;
import dev.koth.engine.gui.MaxRenderer;
import dev.koth.engine.gui.RenderBeta;
import dev.koth.engine.gui.RendererPress;
import dev.koth.engine.gui.ScissorDisable;
import dev.koth.engine.render.CardMatrixUtils;
import dev.koth.engine.render.IcoGenUtils;
import dev.koth.engine.render.KothRoundedUtils;
import dev.koth.engine.render.ListeningGlfw;
import dev.koth.engine.render.MatrixStackUtilsAmount;
import dev.koth.engine.utils.AmountPreviewUtils;
import dev.koth.engine.utils.GlfwListeningApi;
import dev.koth.engine.utils.QuintBounceType;
import dev.koth.engine.utils.QuintScissor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionfc;

public final class MatrixStackHelper
implements GlfwListeningApi {
    private float panelY;
    private final Map<String, Float> cubeFloatMap;
    private float cubeAmount;
    private float targetScroll;
    private float cubeSchematicAmount;
    private final Map<String, Boolean> matrixStackBooleanMap;
    private float matrixStackAmount;
    private final Map<String, QuintScissor> matrixStackQuintScissorMap;
    private float glfwAmount;
    private final Map<String, float[]> matrixStackFloatArrayMap;
    private final List<Row> cubeRowList = new ArrayList<Row>();
    private ListeningGlfw listeningGlfw;
    private Row next;
    private final Map<String, Float> glfwFloatMap;
    private float viewportHeight;

    private static void handle(Row row, int matrixStackValue, int y, int width) {
        Object obj = row.glfwObject;
        if (obj instanceof RenderBeta) {
            RenderBeta renderBeta = (RenderBeta)obj;
            renderBeta.handle(matrixStackValue, y, width, row.rowHeight);
        } else if (obj instanceof RendererPress) {
            RendererPress rendererPress = (RendererPress)obj;
            rendererPress.handle(matrixStackValue, y, width, row.rowHeight);
        } else if (obj instanceof IntegerFlag) {
            IntegerFlag integerFlag = (IntegerFlag)obj;
            integerFlag.handle(matrixStackValue, y, width, row.rowHeight);
        } else if (obj instanceof FlagHandle) {
            FlagHandle flagHandle = (FlagHandle)obj;
            flagHandle.handle(matrixStackValue, y, width, row.rowHeight);
        } else if (obj instanceof ScissorDisable) {
            ScissorDisable scissorDisable = (ScissorDisable)obj;
            scissorDisable.handle(matrixStackValue, y, width, row.rowHeight);
        } else if (obj instanceof MaxRenderer) {
            MaxRenderer maxRenderer = (MaxRenderer)obj;
            maxRenderer.handle(matrixStackValue, y, width, row.rowHeight);
        } else if (obj instanceof ListeningGlfw) {
            ListeningGlfw listeningGlfw = (ListeningGlfw)obj;
            listeningGlfw.handleListening(matrixStackValue, y, width, row.rowHeight);
        }
    }

    private static void render(DrawContext context, Row row, int matrixStackValue, int mouseY) {
        Object obj = row.glfwObject;
        if (obj instanceof RenderBeta) {
            RenderBeta renderBeta = (RenderBeta)obj;
            renderBeta.renderTimeRenderer(context, matrixStackValue, mouseY);
        } else if (obj instanceof RendererPress) {
            RendererPress rendererPress = (RendererPress)obj;
            rendererPress.renderTimeRenderer(context, matrixStackValue, mouseY);
        } else if (obj instanceof IntegerFlag) {
            IntegerFlag integerFlag = (IntegerFlag)obj;
            integerFlag.renderRendererFont(context, matrixStackValue, mouseY);
        } else if (obj instanceof FlagHandle) {
            FlagHandle flagHandle = (FlagHandle)obj;
            flagHandle.renderTimeRenderer(context, matrixStackValue, mouseY);
        } else if (obj instanceof ScissorDisable) {
            ScissorDisable scissorDisable = (ScissorDisable)obj;
            scissorDisable.renderTextTime(context, matrixStackValue, mouseY);
        } else if (obj instanceof MaxRenderer) {
            MaxRenderer maxRenderer = (MaxRenderer)obj;
            maxRenderer.renderMaxRelease(context, matrixStackValue, mouseY);
        } else if (obj instanceof ListeningGlfw) {
            ListeningGlfw listeningGlfw = (ListeningGlfw)obj;
            listeningGlfw.renderListeningRelease(context, matrixStackValue, mouseY);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void handleTranslatePop(Identifier id, float translatePopValue, float roundOffset, float translatePopValue3, int matrixStackValue) {
        MatrixStack matrixStack = MatrixPeekUtilsRender.getMatrixStack();
        float degreesOffset = translatePopValue + 4.0f;
        float argbOffset = roundOffset + 4.0f;
        matrixStack.push();
        try {
            matrixStack.translate(degreesOffset, argbOffset, 0.0f);
            matrixStack.multiply((Quaternionfc)RotationAxis.POSITIVE_Z.rotationDegrees(translatePopValue3));
            matrixStack.translate(-degreesOffset, -argbOffset, 0.0f);
            MatrixStackUtilsRelease.handle(id, translatePopValue, roundOffset, 8.0f, matrixStackValue);
        } finally {
            matrixStack.pop();
        }
    }

    public void renderAmountCube(DrawContext context, ButtonMin buttonMin) {
        this.glfwAmount = buttonMin.cubeKnifeAmount + 10.0f;
        this.cubeSchematicAmount = buttonMin.cubeSchematicAmount2Cube - 20.0f;
        this.panelY = buttonMin.cubeSchematicAmount + 6.0f;
        this.viewportHeight = buttonMin.cubeSchematicAmount3Cube - 12.0f;
        this.matrixStackAmount = AmountPreviewUtils.getAmount(this.matrixStackAmount, this.targetScroll, 18.0f, buttonMin.frameDelta, 0.05f);
        this.cubeAmount = this.getAmount();
        this.updateMaxAmount();
        int roundMaterialAmount = Math.round(buttonMin.materialAmount);
        int cubeLimit = Math.round(buttonMin.cursorY);
        boolean thumbsActive = buttonMin.thumbsActive;
        float deltaAmount = this.panelY - MatrixStackUtilsAmount.getAmount(this.matrixStackAmount);
        this.glfwFloatMap.clear();
        int index = 0;
        int itemsSize = this.cubeRowList.size();
        while (index < itemsSize) {
            String cubeText = this.cubeRowList.get((int)index).sectionTitle;
            int i = index;
            int cubeTotal = 0;
            while (i < itemsSize && this.cubeRowList.get((int)i).sectionTitle.equals(cubeText)) {
                cubeTotal += this.cubeRowList.get((int)i++).rowHeight;
            }
            float orDefault = this.cubeFloatMap.getOrDefault(cubeText, Float.valueOf(0.0f)).floatValue();
            this.glfwFloatMap.put(cubeText, Float.valueOf(deltaAmount));
            this.renderAmount(context, cubeText, deltaAmount, orDefault, thumbsActive && (float)cubeLimit >= deltaAmount && (float)cubeLimit < deltaAmount + 20.0f && (float)roundMaterialAmount >= this.glfwAmount && (float)roundMaterialAmount <= this.glfwAmount + this.cubeSchematicAmount, buttonMin.frameDelta);
            float cubeValue = deltaAmount + 20.0f;
            int round = Math.round((float)cubeTotal * orDefault);
            this.renderCubeSchematic(context, buttonMin, index, i, cubeValue, round, orDefault, thumbsActive ? roundMaterialAmount : -10000, thumbsActive ? cubeLimit : -10000);
            deltaAmount = cubeValue + (float)round;
            index = i;
        }
    }

    public void handle(double matrixStackValue, double mouseReleasedValue, int button) {
        if (this.next != null) {
            Object object = this.next.glfwObject;
            if (object instanceof IntegerFlag) {
                IntegerFlag integerFlag = (IntegerFlag)object;
                integerFlag.handleFlag(matrixStackValue, mouseReleasedValue, button);
            } else {
                object = this.next.glfwObject;
                if (object instanceof FlagHandle) {
                    FlagHandle flagHandle = (FlagHandle)object;
                    flagHandle.handleFlag(matrixStackValue, mouseReleasedValue, button);
                }
            }
            this.next = null;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderCubeSchematic(DrawContext context, ButtonMin buttonMin, int cubeSchematicValue, int cubeSchematicLimit, float cubeSchematicBound, int round, float panelOverlayLimit, int cubeSchematicValue2, int mouseY) {
        block8: {
            boolean flag = panelOverlayLimit >= 1.0f;
            float amount = flag ? cubeSchematicBound : cubeSchematicBound - (float)Math.round(8.0f * (1.0f - panelOverlayLimit));
            for (int i = cubeSchematicValue; i < cubeSchematicLimit; ++i) {
                Row row = this.cubeRowList.get(i);
                row.rowY = amount;
                row.cubeSchematicActive = flag;
                amount += (float)row.rowHeight;
            }
            if (round <= 0) break block8;
            if (flag) {
                for (int j = cubeSchematicValue; j < cubeSchematicLimit; ++j) {
                    this.renderAmount(context, this.cubeRowList.get(j), buttonMin.cubeSchematicAmount, buttonMin.cubeSchematicAmount + buttonMin.cubeSchematicAmount3Cube, cubeSchematicValue2, mouseY);
                }
            } else {
                MatrixStackUtilsRelease.renderScissorEnable(context, this.glfwAmount - 4.0f, cubeSchematicBound, this.cubeSchematicAmount + 8.0f, round);
                float panelOverlay = KothRoundedUtils.getPanelOverlay(panelOverlayLimit);
                try {
                    float maxCubeSchematicAmount = Math.max(buttonMin.cubeSchematicAmount, cubeSchematicBound);
                    float matrixStackLimit = Math.min(buttonMin.cubeSchematicAmount + buttonMin.cubeSchematicAmount3Cube, cubeSchematicBound + (float)round);
                    for (int k = cubeSchematicValue; k < cubeSchematicLimit; ++k) {
                        this.renderAmount(context, this.cubeRowList.get(k), maxCubeSchematicAmount, matrixStackLimit, -10000, -10000);
                    }
                } finally {
                    KothRoundedUtils.handlePanelOverlay(panelOverlay);
                    context.disableScissor();
                }
            }
        }
    }

    public String formatAmount(int matrixStackValue) {
        int matrixStackCounter = 0;
        for (Map.Entry<String, Float> entry : this.glfwFloatMap.entrySet()) {
            if (matrixStackCounter++ != matrixStackValue) continue;
            float glfwLimit = this.glfwAmount + this.cubeSchematicAmount / 2.0f;
            float mouseY = entry.getValue().floatValue() + 10.0f;
            boolean amountGlfw = this.canAmountGlfw(glfwLimit, mouseY, 0);
            return entry.getKey() + " at " + Math.round(glfwLimit) + "," + Math.round(mouseY) + " hit=" + amountGlfw + " open=" + String.valueOf(this.matrixStackBooleanMap.get(entry.getKey()));
        }
        return "no section " + matrixStackValue + " of " + this.glfwFloatMap.size();
    }

    public MatrixStackHelper(Map<String, List<ConfigSetting>> map) {
        this.matrixStackBooleanMap = new LinkedHashMap<String, Boolean>();
        this.matrixStackQuintScissorMap = new HashMap<String, QuintScissor>();
        this.matrixStackFloatArrayMap = new HashMap<String, float[]>();
        this.cubeFloatMap = new HashMap<String, Float>();
        this.glfwFloatMap = new LinkedHashMap<String, Float>();
        boolean matrixStackFlag = true;
        for (Map.Entry<String, List<ConfigSetting>> entry : map.entrySet()) {
            this.matrixStackBooleanMap.put(entry.getKey(), matrixStackFlag);
            this.matrixStackQuintScissorMap.put(entry.getKey(), new QuintScissor(QuintBounceType.CUBIC_OUT, 200, matrixStackFlag ? 1.0 : 0.0));
            matrixStackFlag = false;
            for (ConfigSetting autoEspBase : entry.getValue()) {
                Row classForStringConfigSetting = this.getClassForStringConfigSetting(entry.getKey(), autoEspBase);
                if (classForStringConfigSetting == null) continue;
                this.cubeRowList.add(classForStringConfigSetting);
            }
        }
    }

    private void updateMaxAmount() {
        float max = Math.max(0.0f, this.cubeAmount - this.viewportHeight);
        if (this.targetScroll > max) {
            this.targetScroll = max;
        }
        if (this.targetScroll < 0.0f) {
            this.targetScroll = 0.0f;
        }
        if (this.matrixStackAmount > max) {
            this.matrixStackAmount = max;
        }
    }

    private void handle(Object obj) {
        for (Row row : this.cubeRowList) {
            MaxRenderer maxRenderer;
            Object object = row.glfwObject;
            if (!(object instanceof MaxRenderer) || (maxRenderer = (MaxRenderer)object) == obj || !maxRenderer.isFlag()) continue;
            maxRenderer.handleMaxTime(false);
        }
    }

    public boolean canAmountGlfw(double glfwLimit, double mouseY, int glfwValue) {
        if (this.listeningGlfw != null) {
            ListeningGlfw listeningGlfw = this.listeningGlfw;
            this.listeningGlfw = null;
            listeningGlfw.handle(glfwValue);
            return true;
        }
        if (!(glfwLimit < (double)(this.glfwAmount - 4.0f) || glfwLimit > (double)(this.glfwAmount + this.cubeSchematicAmount + 4.0f) || mouseY < (double)this.panelY || mouseY > (double)(this.panelY + this.viewportHeight))) {
            for (Map.Entry<String, Float> entry : this.glfwFloatMap.entrySet()) {
                float glfwValue2 = entry.getValue().floatValue();
                if (!(mouseY >= (double)glfwValue2) || !(mouseY < (double)(glfwValue2 + 20.0f))) continue;
                if (glfwValue == 0) {
                    this.handleFlag(entry.getKey());
                }
                this.handle(null);
                return true;
            }
            for (Row next : this.cubeRowList) {
                if (!next.cubeSchematicActive || mouseY < (double)next.rowY || mouseY >= (double)(next.rowY + (float)next.rowHeight)) continue;
                this.handle(next.glfwObject);
                if (!MatrixStackHelper.canFlag(next, glfwLimit, mouseY, glfwValue)) {
                    return false;
                }
                if (next.glfwObject instanceof IntegerFlag || next.glfwObject instanceof FlagHandle) {
                    this.next = next;
                }
                return true;
            }
            this.handle(null);
            return false;
        }
        return false;
    }

    private float getAmount() {
        float matrixStackTotal = 0.0f;
        this.cubeFloatMap.clear();
        int index = 0;
        int itemsSize = this.cubeRowList.size();
        while (index < itemsSize) {
            String matrixStackText = this.cubeRowList.get((int)index).sectionTitle;
            int i = index;
            int matrixStackTotal2 = 0;
            while (i < itemsSize && this.cubeRowList.get((int)i).sectionTitle.equals(matrixStackText)) {
                matrixStackTotal2 += this.cubeRowList.get((int)i++).rowHeight;
            }
            float matrixStackFactor = this.getAmount(matrixStackText);
            this.cubeFloatMap.put(matrixStackText, Float.valueOf(matrixStackFactor));
            matrixStackTotal += (float)(20 + Math.round((float)matrixStackTotal2 * matrixStackFactor));
            index = i;
        }
        return matrixStackTotal;
    }

    private void renderAmount(DrawContext context, String matrixStackText, float matrixStackValue, float matrixStackBound, boolean matrixStackFlag, float previewFactor) {
        float[] ifAbsent = this.matrixStackFloatArrayMap.computeIfAbsent(matrixStackText, matrixStackText2 -> new float[1]);
        ifAbsent[0] = AmountPreviewUtils.getAmount(ifAbsent[0], matrixStackFlag ? 1.0f : 0.0f, matrixStackFlag ? 16.0f : 11.0f, previewFactor, 0.002f);
        float matrixStackLimit = ifAbsent[0];
        float rootDivisor = MatrixPeekUtilsRender.getAmount();
        if (matrixStackLimit > 0.002f) {
            MatrixPeekUtilsRender.renderMatrixPeek(context, this.glfwAmount - 4.0f, matrixStackValue + 1.0f, this.cubeSchematicAmount + 8.0f, 18.0f, 5.0f, MatrixStackUtilsAmount.getValue(-1, 0.04f * matrixStackLimit));
        }
        float matrixStackValue4 = this.glfwAmount + 1.0f;
        MatrixStackHelper.handle(matrixStackValue4, MatrixStackUtilsAmount.getAmount(matrixStackValue + 10.0f - 4.0f), matrixStackBound, CardMatrixUtils.getValue(-7630437, -920587, matrixStackBound));
        MatrixStackUtilsRelease.handle(matrixStackText, matrixStackValue4 + 8.0f + 6.0f, matrixStackValue, 20.0f, 0.82f, CardMatrixUtils.getValue(-7630437, -920587, Math.max(matrixStackLimit, matrixStackBound)));
        MatrixPeekUtilsRender.renderMatrixPeek(context, this.glfwAmount, MatrixStackUtilsAmount.getAmount(matrixStackValue + 20.0f - rootDivisor), this.cubeSchematicAmount, rootDivisor, CardMatrixUtils.getValueInt());
    }

    private static void handle(float matrixStackValue, float roundOffset, float matrixStackLimit, int matrixStackValue3) {
        if (!(matrixStackLimit <= 0.0f) && !(matrixStackLimit >= 1.0f)) {
            MatrixStackHelper.handleTranslatePop(IcoGenUtils.getChevronIco(), matrixStackValue, roundOffset, 90.0f * matrixStackLimit, MatrixStackUtilsAmount.getValue(matrixStackValue3, AmountPreviewUtils.getMin(2.0f - 2.0f * matrixStackLimit)));
            MatrixStackHelper.handleTranslatePop(IcoGenUtils.getChevrondnIco(), matrixStackValue, roundOffset, 90.0f * (matrixStackLimit - 1.0f), MatrixStackUtilsAmount.getValue(matrixStackValue3, AmountPreviewUtils.getMin(2.0f * matrixStackLimit)));
        } else {
            MatrixStackUtilsRelease.handle(matrixStackLimit >= 1.0f ? IcoGenUtils.getChevrondnIco() : IcoGenUtils.getChevronIco(), matrixStackValue, roundOffset, 8.0f, matrixStackValue3);
        }
    }

    private Row getClassForStringConfigSetting(String classText, ConfigSetting autoEspBase) {
        Row row;
        if (autoEspBase instanceof BooleanSetting) {
            BooleanSetting booleanBase = (BooleanSetting)autoEspBase;
            return new Row(classText, new RenderBeta(booleanBase, 0, 0, 0, 20), 20);
        }
        if (autoEspBase instanceof ButtonBase) {
            ButtonBase buttonBase = (ButtonBase)autoEspBase;
            return new Row(classText, new RendererPress(buttonBase, 0, 0, 0, 24), 24);
        }
        if (autoEspBase instanceof IntegerSetting) {
            IntegerSetting integerHelper = (IntegerSetting)autoEspBase;
            return new Row(classText, new IntegerFlag(integerHelper, 0, 0, 0, 32), 32);
        }
        if (autoEspBase instanceof DoubleSetting) {
            DoubleSetting doubleHelper = (DoubleSetting)autoEspBase;
            return new Row(classText, new FlagHandle(doubleHelper, 0, 0, 0, 32), 32);
        }
        if (autoEspBase instanceof EnumSetting) {
            EnumSetting enumHelper = (EnumSetting)autoEspBase;
            return new Row(classText, new ScissorDisable(enumHelper, 0, 0, 0, 24), 24);
        }
        if (autoEspBase instanceof StringBase) {
            StringBase stringBase = (StringBase)autoEspBase;
            return new Row(classText, new MaxRenderer(stringBase, 0, 0, 0, 44), 44);
        }
        if (autoEspBase instanceof KeybindSetting) {
            KeybindSetting keybindBase = (KeybindSetting)autoEspBase;
            row = new Row(classText, new ListeningGlfw(keybindBase, 0, 0, 0, 24, this), 24);
        } else {
            row = null;
        }
        return row;
    }

    public boolean canGlfwListening(int glfwListeningValue, int modifiers) {
        if (this.listeningGlfw != null) {
            ListeningGlfw listeningGlfw = this.listeningGlfw;
            this.listeningGlfw = null;
            listeningGlfw.handleForInt(glfwListeningValue);
            return true;
        }
        for (Row row : this.cubeRowList) {
            MaxRenderer maxRenderer;
            Object object = row.glfwObject;
            if (!(object instanceof MaxRenderer) || !(maxRenderer = (MaxRenderer)object).isFlag()) continue;
            return maxRenderer.canMaxTime(glfwListeningValue, 0, modifiers);
        }
        return false;
    }

    public boolean canFlag(int matrixStackValue, int rendererValue) {
        for (Row row : this.cubeRowList) {
            MaxRenderer maxRenderer;
            Object object = row.glfwObject;
            if (!(object instanceof MaxRenderer) || !(maxRenderer = (MaxRenderer)object).isFlag()) continue;
            return maxRenderer.canMaxTime((char)matrixStackValue, rendererValue);
        }
        return false;
    }

    @Override
    public void handleListeningGlfw(ListeningGlfw listeningGlfw) {
        this.listeningGlfw = listeningGlfw;
    }

    public void handleMax(double matrixStackValue) {
        this.targetScroll -= (float)matrixStackValue * 26.0f;
        this.updateMaxAmount();
    }

    private static boolean canFlag(Row row, double matrixStackValue, double mouseY, int button) {
        boolean bl;
        Object obj = row.glfwObject;
        if (obj instanceof RenderBeta) {
            RenderBeta renderBeta = (RenderBeta)obj;
            return renderBeta.canFlag(matrixStackValue, mouseY, button);
        }
        if (obj instanceof RendererPress) {
            RendererPress rendererPress = (RendererPress)obj;
            return rendererPress.canTime(matrixStackValue, mouseY, button);
        }
        if (obj instanceof IntegerFlag) {
            IntegerFlag integerFlag = (IntegerFlag)obj;
            return integerFlag.canFlag(matrixStackValue, mouseY, button);
        }
        if (obj instanceof FlagHandle) {
            FlagHandle flagHandle = (FlagHandle)obj;
            return flagHandle.canFlag(matrixStackValue, mouseY, button);
        }
        if (obj instanceof ScissorDisable) {
            ScissorDisable scissorDisable = (ScissorDisable)obj;
            return scissorDisable.canAmount(matrixStackValue, mouseY, button);
        }
        if (obj instanceof MaxRenderer) {
            MaxRenderer maxRenderer = (MaxRenderer)obj;
            return maxRenderer.canRendererFont(matrixStackValue, mouseY, button);
        }
        if (obj instanceof ListeningGlfw) {
            ListeningGlfw listeningGlfw = (ListeningGlfw)obj;
            bl = listeningGlfw.canApi(matrixStackValue, mouseY, button);
        } else {
            bl = false;
        }
        return bl;
    }

    private float getAmount(String matrixStackText) {
        QuintScissor quintScissor = this.matrixStackQuintScissorMap.get(matrixStackText);
        if (quintScissor == null) {
            return this.matrixStackBooleanMap.getOrDefault(matrixStackText, false) != false ? 1.0f : 0.0f;
        }
        return AmountPreviewUtils.getMin((float)quintScissor.getAmount());
    }

    private void handleFlag(String matrixStackText) {
        boolean matrixStackFlag = this.matrixStackBooleanMap.getOrDefault(matrixStackText, false) == false;
        this.matrixStackBooleanMap.put(matrixStackText, matrixStackFlag);
        QuintScissor quintScissor = this.matrixStackQuintScissorMap.get(matrixStackText);
        if (quintScissor != null) {
            quintScissor.handleAmountTime(matrixStackFlag ? 1.0 : 0.0);
        }
        for (Row row : this.cubeRowList) {
            if (!row.sectionTitle.equals(matrixStackText)) continue;
            row.cubeSchematicActive = false;
        }
    }

    public void updateGlfwListening() {
        this.listeningGlfw = null;
        this.next = null;
        this.handle(null);
    }

    @Override
    public boolean canGlfwListening(ListeningGlfw listeningGlfw) {
        return this.listeningGlfw == listeningGlfw;
    }

    public void handleForDoubleInt(double matrixStackValue, double minmaxValue, int button) {
        if (this.next != null) {
            Object object = this.next.glfwObject;
            if (object instanceof IntegerFlag) {
                IntegerFlag integerFlag = (IntegerFlag)object;
                integerFlag.handleFlagForDoubleInt(matrixStackValue, minmaxValue, button);
            } else {
                object = this.next.glfwObject;
                if (object instanceof FlagHandle) {
                    FlagHandle flagHandle = (FlagHandle)object;
                    flagHandle.handleFlagForDoubleInt(matrixStackValue, minmaxValue, button);
                }
            }
        }
    }

    private void renderAmount(DrawContext context, Row row, float matrixStackValue, float matrixStackLimit, int matrixStackValue2, int mouseY) {
        MatrixStackHelper.handle(row, (int)this.glfwAmount, Math.round(row.rowY), (int)this.cubeSchematicAmount);
        if (row.rowY + (float)row.rowHeight >= matrixStackValue && row.rowY <= matrixStackLimit) {
            MatrixStackHelper.render(context, row, matrixStackValue2, mouseY);
        }
    }

    private static final class Row {
        final Object glfwObject;
        boolean cubeSchematicActive;
        final String sectionTitle;
        final int rowHeight;
        float rowY;

        Row(String key, Object object, int value) {
            this.sectionTitle = key;
            this.glfwObject = object;
            this.rowHeight = value;
        }
    }
}

