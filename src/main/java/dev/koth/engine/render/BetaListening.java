/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.render;

import dev.koth.engine.KothEngine;
import dev.koth.engine.categories.configs.Configs;
import dev.koth.engine.categories.settings.ClientSounds;
import dev.koth.engine.categories.settings.License;
import dev.koth.engine.categories.settings.Panic;
import dev.koth.engine.categories.settings.SelfDestruct;
import dev.koth.engine.categories.socials.Friends;
import dev.koth.engine.categories.theme.ThemeCustomizer;
import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigBrowserPanel;
import dev.koth.engine.config.ConfigListSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.config.KeybindSetting;
import dev.koth.engine.config.RadioSetting;
import dev.koth.engine.config.RangeSetting;
import dev.koth.engine.config.StringBase;
import dev.koth.engine.core.Module;
import dev.koth.engine.gui.ButtonBase;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.gui.FlagHandle;
import dev.koth.engine.gui.IntegerFlag;
import dev.koth.engine.gui.MatrixPeekUtilsRender;
import dev.koth.engine.gui.MaxRenderer;
import dev.koth.engine.gui.MinmaxHandle;
import dev.koth.engine.gui.PressOpen;
import dev.koth.engine.gui.RenderBeta;
import dev.koth.engine.gui.RenderPillUtils;
import dev.koth.engine.gui.RendererPress;
import dev.koth.engine.gui.RotateQuaternionfApi;
import dev.koth.engine.gui.ScissorDisable;
import dev.koth.engine.gui.ThemeWhole;
import dev.koth.engine.gui.TwoDidUtils;
import dev.koth.engine.gui.VertexGuiUtils;
import dev.koth.engine.inventory.ItemList;
import dev.koth.engine.inventory.SearchEdit;
import dev.koth.engine.render.CardMatrixUtils;
import dev.koth.engine.render.KothRoundedUtils;
import dev.koth.engine.render.ListeningGlfw;
import dev.koth.engine.render.MatrixClearUtils;
import dev.koth.engine.render.MatrixEspUtils;
import dev.koth.engine.render.MatrixIdentifierUtils;
import dev.koth.engine.render.MatrixPeekUtilsIdentifier;
import dev.koth.engine.render.MatrixStackUtilsAmount;
import dev.koth.engine.render.PlayersClear;
import dev.koth.engine.render.RenderMatrixUtilsRelease;
import dev.koth.engine.render.ScissorMax;
import dev.koth.engine.render.VertexTextureFont;
import dev.koth.engine.utils.AutoYourUtils;
import dev.koth.engine.utils.ConstAmountUtils;
import dev.koth.engine.utils.FriendListBase;
import dev.koth.engine.utils.GlfwListeningApi;
import dev.koth.engine.utils.PageRaltUtils;
import dev.koth.engine.utils.PaletteBase;
import dev.koth.engine.utils.PeekBetaUtils;
import dev.koth.engine.utils.PngIcons;
import dev.koth.engine.utils.QuintBounceType;
import dev.koth.engine.utils.QuintScissor;
import dev.koth.engine.utils.RadioCom;
import dev.koth.engine.utils.ToggleSanitizedUtils;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class BetaListening
implements GlfwListeningApi {
    private double resetProgress = 0.0;
    private boolean keybindBindActive = true;
    private double resetAmount = 0.0;
    private final QuintScissor fadeAnimation;
    private float clampedMaxProgress;
    private double keybindAmount = 0.0;
    private long nanoTimeKeybind = 0L;
    private String keybindBindText = "";
    private boolean listeningBindFlag = false;
    private boolean keybindListeningActive = false;
    private double keybindBindAmount = 1.0;
    private static final Identifier blatantCautionIdentifier = Identifier.of((String)"kothengine", (String)"textures/gui/icons/info.png");
    private boolean listeningActive = false;
    private double keybindListeningAmount;
    private int rowHeightPx = 36;
    private boolean betaListeningActive = false;
    private long nanoTimeNano = 0L;
    private static final int UNIT_VALUE = 1;
    private static final Identifier anywayEnableIdentifier = Identifier.of((String)"kothengine", (String)"textures/gui/icons/warning.png");
    private float blatantCautionAmount = 1.0f;
    private double betaListeningAmount = 0.0;
    private int betaListeningValue = -1;
    private boolean listeningPending = false;
    private double bindPillProgress = 0.0;
    private static final Identifier betaListeningIdentifier = Identifier.of((String)"kothengine", (String)"textures/gui/icons/star.png");
    private double listeningSlideOffset = 0.0;
    private float cachedMaxWidth = -1.0f;
    private boolean anywayEnableActive = false;
    private boolean blatantCautionFlag = false;
    private final QuintScissor keybindQuintScissor;
    private String listeningText = null;
    private String betaListeningText = "";
    private double listeningAmount = 0.0;
    private int bindKeybindValue;
    private double maxBetaListeningBound = 0.0;
    private static final String BETA = "BETA";
    private double listeningFadeProgress;
    private int keybindBindValue = -7630437;
    private int currentTextColor = -7630437;
    private final QuintScissor keybindBindQuintScissor;
    private boolean anywayEnableFlag = false;
    private MatrixStackUtilsAmount.Swap timeMax;
    private boolean anywayActive = false;
    private static final Identifier LOCK_ICON = Identifier.of((String)"kothengine", (String)"textures/gui/icons/lock.png");
    private static final Identifier identifier = Identifier.of((String)"kothengine", (String)"textures/gui/icons/bind.png");
    private final Module next;
    private boolean wasHovered = false;
    private final MatrixIdentifierUtils.Spring keybindSpring;
    private String blatantCautionText = null;
    private int blatantCautionValue;
    private String displayText = "";
    private long timeMillis = 0L;
    private long lastTimeMillis = 0L;
    private double listeningFlag = 36.0;
    private String cachedText = null;
    private static final Identifier CHECK_ICON = Identifier.of((String)"kothengine", (String)"textures/gui/icons/check.png");
    private static final int ROW_HEIGHT = 15;
    private final List<String> betaListeningStringList;
    private int lastCautionLevel = 0;
    private final Map<String, Boolean> betaListeningBooleanMap;
    private double bindAmount = 0.0;
    private int cautionColor;
    private final Map<String, Double> betaListeningDoubleMap;
    private final QuintScissor scaledWindowQuintScissor;
    private static final String AGREE_MODULE = "I agree to use this module.";
    private int targetTextColor = -7630437;
    private static int texturesIconsValue = Integer.MIN_VALUE;
    private boolean betaBadgeVisible = true;
    private ListeningGlfw listeningGlfw;
    private final QuintScissor anywayEnableQuintScissor = new QuintScissor(QuintBounceType.CUBIC_OUT, 160, 0.0);
    private boolean keybindActive = false;
    private final List<SettingComponent> keybindScissorSettingCompone;
    private int listeningKeybindValue;
    private final MatrixIdentifierUtils.Spring anywayEnableSpring = new MatrixIdentifierUtils.Spring(0.0);
    private static int texturesIconsValue4TexturesI = Integer.MAX_VALUE;

    private void renderListeningText(DrawContext context, int listeningValue, int amountKeybindListeningAmount, int listeningValue3) {
        if (this.listeningText != null) {
            VertexTextureFont fontRenderer = KothEngine.fontRenderer();
            int listeningValue4 = (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown();
            int abcdefghijklmnopqrstuvwxyzBrown = amountKeybindListeningAmount + 22 - listeningValue4 - 3;
            Color color = new Color(138, 138, 150, 255);
            int listeningValue2 = listeningValue;
            for (int i = 0; i < this.listeningText.length(); ++i) {
                String valueOf = String.valueOf(this.listeningText.charAt(i));
                fontRenderer.handle(valueOf, listeningValue2, abcdefghijklmnopqrstuvwxyzBrown, color);
                listeningValue2 += (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(valueOf) + 1;
            }
            int matrixPeekValue = listeningValue2 + 7;
            int f2 = abcdefghijklmnopqrstuvwxyzBrown + listeningValue4 / 2;
            if (matrixPeekValue < listeningValue + listeningValue3) {
                MatrixPeekUtilsRender.renderMatrixPeek(context, matrixPeekValue, f2, listeningValue + listeningValue3 - matrixPeekValue, MatrixPeekUtilsRender.getAmount(), new Color(255, 255, 255, 26).getRGB());
            }
        }
    }

    public Module getNext() {
        return this.next;
    }

    private int getRendererFont() {
        return (int)KothEngine.fontRenderer().getAbcdefghijklmnopqrstuvwxyzBrown() + 1;
    }

    private void render(DrawContext context, int betaListeningValue, int pillLimit, int betaListeningLimit) {
        this.renderKeybindAmount(context, betaListeningValue, 36, 8, pillLimit, betaListeningLimit);
    }

    private void update() {
        this.updateTimeFlag();
    }

    private void updateKeybindListening() {
        if (this.betaListeningActive) {
            int keybindListeningTotal = this.getAmount() + 20;
            int keybindListeningValue = this.bindKeybindValue + ConstAmountUtils.getValue();
            int valueForInt = ConstAmountUtils.getValueForInt(this.listeningKeybindValue);
            for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
                settingComponent.handle(keybindListeningValue, keybindListeningTotal, valueForInt);
                keybindListeningTotal += settingComponent.getBetaText();
            }
        } else if (this.listeningActive) {
            int value3 = this.getValue3();
            int keybindListeningTotal2 = this.getAmountKeybindListeningAmount() + (this.listeningText != null ? 22 : 0) + (this.isFlag7() ? 0 : 18 + (this.isFlag8() ? 20 : 4));
            for (SettingComponent settingComponent2 : this.keybindScissorSettingCompone) {
                settingComponent2.handle(this.bindKeybindValue + value3, keybindListeningTotal2, this.listeningKeybindValue - value3 * 2);
                keybindListeningTotal2 += settingComponent2.getBetaText();
            }
        } else {
            int amountKeybindListeningAmount = this.getAmountKeybindListeningAmount();
            int editClusterValue = amountKeybindListeningAmount + 36 + this.getValueInt();
            int bindKeybindValueOffset = this.bindKeybindValue + 8;
            int width = this.listeningKeybindValue - 16;
            for (SettingComponent settingComponent3 : this.keybindScissorSettingCompone) {
                settingComponent3.handle(bindKeybindValueOffset, editClusterValue, width);
                editClusterValue += settingComponent3.getBetaText();
            }
        }
    }

    private void renderAmountReset(DrawContext context, int resetLimit, int mouseY, int resetValue) {
        double matrixIdentifierFactor = MatrixClearUtils.getAmount();
        int resetRenderer = this.getResetRenderer();
        int rendererFont = this.getRendererFont();
        int keybindListening = this.getKeybindListening();
        boolean resetFlag = resetLimit >= keybindListening && resetLimit <= keybindListening + resetRenderer && mouseY >= resetValue && mouseY <= resetValue + rendererFont;
        this.resetAmount = MatrixIdentifierUtils.getAmount(this.resetAmount, resetFlag ? 1.0 : 0.0, resetFlag ? 16.0 : 12.0, matrixIdentifierFactor);
        this.resetProgress = MatrixIdentifierUtils.getAmount(this.resetProgress, 0.0, 15.0, matrixIdentifierFactor);
        if (this.resetAmount < 5.0E-4) {
            this.resetAmount = 0.0;
        }
        if (this.resetProgress < 5.0E-4) {
            this.resetProgress = 0.0;
        }
        double resetAmount2 = this.resetAmount;
        double betaListeningFactor = this.resetProgress;
        int resetValue4 = this.getValue(-15461350, -14474452, resetAmount2);
        int matrixStackValue = this.getValue(resetValue4, -15395557, betaListeningFactor);
        int round6 = (int)Math.round(36.0 * Math.max(resetAmount2, betaListeningFactor * 0.6));
        int resetValue7 = this.getValue(round6 << 24 | 0xFFFFFF, CardMatrixUtils.getReleaseRight(0.22), resetAmount2 * 0.5);
        int brownValue = resetValue + (int)Math.round(betaListeningFactor);
        MatrixPeekUtilsRender.render(context, keybindListening, brownValue, resetRenderer, rendererFont, 2, matrixStackValue, resetValue7);
        String resetText = "Reset";
        float resetValue9 = KothEngine.fontRenderer().getAbcdefghijklmnopqrstuvwxyzKothfont(resetText);
        MatrixStack matrixStack = MatrixPeekUtilsRender.getMatrixStack();
        matrixStack.push();
        matrixStack.scale(0.95f, 0.95f, 1.0f);
        float resetValue10 = (float)keybindListening + ((float)resetRenderer - resetValue9 * 0.95f) / 2.0f;
        float resetValue11 = brownValue - 2;
        int resetValue12 = this.getValue(-7630437, -920587, resetAmount2);
        KothEngine.fontRenderer().handleForStringFloat(resetText, resetValue10 / 0.95f, resetValue11 / 0.95f, new Color(resetValue12, true));
        matrixStack.pop();
    }

    private void renderBindKeybind(DrawContext context, int bindKeybindValue) {
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        float x = 0.95f;
        MatrixStack matrixStack = MatrixPeekUtilsRender.getMatrixStack();
        matrixStack.push();
        matrixStack.scale(x, x, 1.0f);
        fontRenderer.handleForStringFloat("Menu Bind", (int)((float)(this.bindKeybindValue + 6) / x), (int)((float)bindKeybindValue / x), new Color(-7630437));
        matrixStack.pop();
        this.renderListeningRenderer(context, this.bindKeybindValue + this.listeningKeybindValue - 6, bindKeybindValue - 3);
    }

    private int[] getAgreeScaled() {
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        int agreeScaledFactor = (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() + 3;
        int agreeScaledValue = 272;
        int rendererfontSize = this.getRendererFont(this.formatYouWant(), agreeScaledValue).size();
        int size2 = this.getRendererFont(this.formatTextNext(), agreeScaledValue).size();
        int max2 = Math.max(15, (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown());
        int agreeScaledValue3 = 41 + rendererfontSize * agreeScaledFactor + 6 + size2 * agreeScaledFactor + 10 + max2 + 12 + 22 + 14;
        Window window = MinecraftClient.getInstance().getWindow();
        int agreeScaledValue4 = (window.getScaledWidth() - 300) / 2;
        int agreeScaledValue5 = (window.getScaledHeight() - agreeScaledValue3) / 2;
        int agreeScaledValue6 = agreeScaledValue5 + 14 + 18 + 9 + rendererfontSize * agreeScaledFactor + 6 + size2 * agreeScaledFactor + 10;
        int agreeScaledValue7 = 22 + (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(AGREE_MODULE);
        int agreeScaledValue8 = agreeScaledValue4 + (300 - agreeScaledValue7) / 2;
        int agreeScaledValue9 = agreeScaledValue5 + agreeScaledValue3 - 14 - 22;
        int agreeScaledValue10 = 132;
        int agreeScaledValue11 = agreeScaledValue4 + 14;
        int agreeScaledValue12 = agreeScaledValue11 + agreeScaledValue10 + 8;
        return new int[]{agreeScaledValue4, agreeScaledValue5, 300, agreeScaledValue3, agreeScaledValue8, agreeScaledValue6, agreeScaledValue7, max2, agreeScaledValue11, agreeScaledValue9, agreeScaledValue10, 22, agreeScaledValue12, agreeScaledValue9, agreeScaledValue10, 22};
    }

    public int getListeningKeybindValue() {
        return this.listeningKeybindValue;
    }

    private boolean isFlag() {
        return !this.listeningActive && this.next instanceof RotateQuaternionfApi;
    }

    private boolean canKeybindBind(double keybindBindLimit, double mouseY) {
        if (this.betaListeningActive) {
            return false;
        }
        int keybindBindValue = this.getAmountKeybindListeningAmount();
        return keybindBindLimit >= (double)this.bindKeybindValue && keybindBindLimit <= (double)(this.bindKeybindValue + this.listeningKeybindValue) && mouseY >= (double)keybindBindValue && mouseY <= (double)(keybindBindValue + 36);
    }

    public int getBindKeybindValue() {
        return this.bindKeybindValue;
    }

    private int getAmount() {
        return this.getAmountKeybindListeningAmount() + 58 - (int)Math.floor(BetaListening.getAmount(this.listeningSlideOffset));
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderScaledWindow(DrawContext context) {
        double scaledWindowValue = Math.max(0.0, Math.min(1.0, this.scaledWindowQuintScissor.getAmount()));
        if (!(scaledWindowValue <= 0.001)) {
            MinecraftClient instance = MinecraftClient.getInstance();
            int scaledWidth = instance.getWindow().getScaledWidth();
            int scaledHeight = instance.getWindow().getScaledHeight();
            int scaledX = (int)instance.mouse.getScaledX(instance.getWindow());
            int scaledY = (int)instance.mouse.getScaledY(instance.getWindow());
            VertexTextureFont fontRenderer = KothEngine.fontRenderer();
            MatrixStack matrixStack = MatrixPeekUtilsRender.getMatrixStack();
            VertexGuiUtils.handle(-scaledWidth, -scaledHeight, scaledWidth * 2, scaledHeight * 2, ((int)(178.0 * scaledWindowValue) & 0xFF) << 24);
            int[] scaledRenderer = this.getScaledRenderer();
            int matrixPeekValue = scaledRenderer[0];
            int matrixStackValue = scaledRenderer[1];
            int scaledWindowValue4 = scaledRenderer[2];
            int materialFactor = scaledRenderer[3];
            int kothLicenseLimit = 10;
            int scaledWindowValue7 = CardMatrixUtils.getReleaseRight(1.0) & 0xFFFFFF;
            float panelOverlay = KothRoundedUtils.getPanelOverlay((float)scaledWindowValue);
            try {
                MatrixPeekUtilsRender.renderMatrixStack(context, matrixPeekValue - 2, matrixStackValue - 2, scaledWindowValue4 + 4, materialFactor + 4, kothLicenseLimit + 1, new Color(scaledWindowValue7 >> 16 & 0xFF, scaledWindowValue7 >> 8 & 0xFF, scaledWindowValue7 & 0xFF, 90).getRGB(), 9.0f, 0.5f);
                MatrixPeekUtilsRender.renderForDrawContextFloat(context, matrixPeekValue, matrixStackValue, scaledWindowValue4, materialFactor, kothLicenseLimit, -65990120, scaledWindowValue7 | 0x60000000);
                int scaledWindowValue8 = matrixPeekValue + scaledWindowValue4 / 2;
                float roundOffset = matrixStackValue + 14;
                int peekPositionFactor = 18;
                MatrixPeekUtilsIdentifier.handle((float)scaledWindowValue8 - (float)peekPositionFactor / 2.0f, roundOffset, peekPositionFactor, peekPositionFactor, identifier, new Color(CardMatrixUtils.getReleaseRight(1.0), true), matrixStack);
                float scaledWindowTotal = roundOffset + (float)(peekPositionFactor + 9);
                int scaledWindowValue11 = (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() + 3;
                int rendererFontValue = scaledWindowValue4 - 28;
                for (String scaledWindowText : this.getRendererFont(this.formatKeybind(), rendererFontValue)) {
                    fontRenderer.handleForStringFloat(scaledWindowText, (float)matrixPeekValue + ((float)scaledWindowValue4 - fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(scaledWindowText)) / 2.0f, scaledWindowTotal, new Color(-920587));
                    scaledWindowTotal += (float)scaledWindowValue11;
                }
                float f13 = scaledWindowTotal + 6.0f;
                for (String getRendererFontItem : this.getRendererFont(this.formatTextBetaListeningValue(), rendererFontValue)) {
                    fontRenderer.handleForStringFloat(getRendererFontItem, (float)matrixPeekValue + ((float)scaledWindowValue4 - fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(getRendererFontItem)) / 2.0f, f13, new Color(12765135));
                    f13 += (float)scaledWindowValue11;
                }
                this.renderRendererFont(context, scaledRenderer[4], scaledRenderer[5], scaledRenderer[6], scaledRenderer[7], "Rebind", CardMatrixUtils.getReleaseRight(1.0), scaledX, scaledY, true);
                this.renderRendererFont(context, scaledRenderer[8], scaledRenderer[9], scaledRenderer[10], scaledRenderer[11], "Unbind", -6642766, scaledX, scaledY, true);
                this.renderRendererFont(context, scaledRenderer[12], scaledRenderer[13], scaledRenderer[14], scaledRenderer[15], "Use Both", -6642766, scaledX, scaledY, true);
            } finally {
                KothRoundedUtils.handlePanelOverlay(panelOverlay);
            }
        }
    }

    private boolean canKeybindBindForDouble(double keybindBindLimit, double betaListeningLimit) {
        int keybindBindValue = this.getAmount();
        return this.canFlag(betaListeningLimit) && keybindBindLimit >= (double)(this.bindKeybindValue + ConstAmountUtils.getValue()) && keybindBindLimit <= (double)(this.bindKeybindValue + ConstAmountUtils.getValue(this.listeningKeybindValue)) && betaListeningLimit >= (double)keybindBindValue && betaListeningLimit < (double)(keybindBindValue + 20);
    }

    public void handleTimeFlag(long nanoTime, boolean flag) {
        this.nanoTimeNano = nanoTime;
        this.betaBadgeVisible = flag;
    }

    public void handleFlag(double betaListeningValue, double heightAmount, int button) {
        if (this.keybindBindActive) {
            if (this.betaListeningActive && this.keybindListeningActive) {
                this.handleMaxAmountForDouble(heightAmount);
            } else {
                Module module = this.next;
                if (module instanceof RotateQuaternionfApi) {
                    RotateQuaternionfApi rotateQuaternionfApi = (RotateQuaternionfApi)((Object)module);
                    rotateQuaternionfApi.handleQuaternionfRotate(betaListeningValue, heightAmount);
                }
                for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
                    settingComponent.handleForDoubleInt(betaListeningValue, heightAmount, button);
                }
                if (this.isFlagTime() || this.listeningActive || this.listeningPending) {
                    // empty if block
                }
            }
        }
    }

    public void handleKeybindListening(int bindKeybindValue, int amount, int listeningKeybindValue, int value) {
        if (bindKeybindValue != this.bindKeybindValue || (double)amount != this.keybindListeningAmount || listeningKeybindValue != this.listeningKeybindValue || value != this.rowHeightPx) {
            this.bindKeybindValue = bindKeybindValue;
            this.keybindListeningAmount = amount;
            this.listeningKeybindValue = listeningKeybindValue;
            this.rowHeightPx = value;
            this.listeningFlag = value;
            this.updateKeybindListening();
        }
    }

    private void updateListeningBind() {
        this.updateTimeFlag();
        this.listeningBindFlag = true;
        this.timeMillis = System.currentTimeMillis();
    }

    private String formatText() {
        return BetaListening.formatGlfw(this.next.getBindKey());
    }

    private void handleAnywayEnable(double anywayEnableLimit, double mouseY) {
        int[] agreeScaled = this.getAgreeScaled();
        if (anywayEnableLimit >= (double)agreeScaled[4] && anywayEnableLimit <= (double)(agreeScaled[4] + agreeScaled[6]) && mouseY >= (double)agreeScaled[5] && mouseY <= (double)(agreeScaled[5] + agreeScaled[7])) {
            this.anywayEnableFlag = !this.anywayEnableFlag;
        } else if (anywayEnableLimit >= (double)agreeScaled[12] && anywayEnableLimit <= (double)(agreeScaled[12] + agreeScaled[14]) && mouseY >= (double)agreeScaled[13] && mouseY <= (double)(agreeScaled[13] + agreeScaled[15])) {
            if (this.anywayEnableFlag) {
                this.updateTimeFlagAnywayEnableActive();
            }
        } else if (anywayEnableLimit >= (double)agreeScaled[8] && anywayEnableLimit <= (double)(agreeScaled[8] + agreeScaled[10]) && mouseY >= (double)agreeScaled[9] && mouseY <= (double)(agreeScaled[9] + agreeScaled[11])) {
            this.updateTimeFlag4();
        } else if (anywayEnableLimit < (double)agreeScaled[0] || anywayEnableLimit > (double)(agreeScaled[0] + agreeScaled[2]) || mouseY < (double)agreeScaled[1] || mouseY > (double)(agreeScaled[1] + agreeScaled[3])) {
            this.updateTimeFlag4();
        }
    }

    public double getKeybindListeningAmount() {
        return this.keybindListeningAmount;
    }

    public boolean isFlagTime() {
        if (!(this.keybindBindActive && (this.anywayEnableActive || this.anywayEnableQuintScissor.getAmount() > 0.01 || this.anywayActive || this.scaledWindowQuintScissor.getAmount() > 0.01))) {
            for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
                if (!settingComponent.isFlag()) continue;
                return true;
            }
            return false;
        }
        return true;
    }

    public boolean isBetaBadgeVisible() {
        return this.betaBadgeVisible;
    }

    private double getAmountNext() {
        return this.next.getSettings().isEmpty() ? 26.0 : ConstAmountUtils.getAmount((double)this.getValue());
    }

    private void renderRendererFont(DrawContext context, int rendererFontValue, int brownValue, int materialFactor, int boxHeight, String rendererFontText, int cardMatrixValue, int rendererFontLimit, int scaledY, boolean rendererFontFlag) {
        int rendererFontValue8;
        int matrixStackValue;
        int rendererFontValue6;
        boolean rendererFontFlag3;
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        boolean rendererFontFlag2 = cardMatrixValue == -7465964;
        boolean bl = rendererFontFlag3 = rendererFontFlag && rendererFontLimit >= rendererFontValue && rendererFontLimit <= rendererFontValue + materialFactor && scaledY >= brownValue && scaledY <= brownValue + boxHeight;
        if (rendererFontFlag2) {
            if (rendererFontFlag) {
                rendererFontValue6 = rendererFontFlag3 ? -5760486 : -7465964;
                matrixStackValue = CardMatrixUtils.getValue(rendererFontValue6, -1, 0.12);
                rendererFontValue8 = -594708;
            } else {
                rendererFontValue6 = -14411236;
                matrixStackValue = 0x14FFFFFF;
                rendererFontValue8 = -8753552;
            }
        } else {
            matrixStackValue = CardMatrixUtils.getValue(0x14FFFFFF, cardMatrixValue & 0xFFFFFF | 0xFF000000, 0.22 + (rendererFontFlag3 ? 0.78 : 0.0));
            rendererFontValue6 = CardMatrixUtils.getValue(-15329252, cardMatrixValue, 0.05 + (rendererFontFlag3 ? 0.15 : 0.0));
            rendererFontValue8 = CardMatrixUtils.getValue(cardMatrixValue, -1, rendererFontFlag3 ? 0.35 : 0.0);
        }
        MatrixPeekUtilsRender.render(context, rendererFontValue, brownValue, materialFactor, boxHeight, 5, rendererFontValue6, matrixStackValue);
        fontRenderer.handleForStringFloat(rendererFontText, (float)rendererFontValue + ((float)materialFactor - fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(rendererFontText)) / 2.0f, fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown(brownValue, boxHeight), new Color(rendererFontValue8, true));
    }

    public static void updateTexturesIcons() {
        texturesIconsValue = Integer.MIN_VALUE;
        texturesIconsValue4TexturesI = Integer.MAX_VALUE;
    }

    public void updateNext() {
        if (AutoYourUtils.isContains(this.next) && !AutoYourUtils.isContainsPVP_CRYSTAL_SET(this.next)) {
            this.updateAnywayEnable();
        }
    }

    public int getListeningFlag() {
        if (this.betaListeningActive) {
            return this.rowHeightPx;
        }
        if (this.listeningActive) {
            int listeningFlag;
            int n = listeningFlag = this.listeningText != null ? 22 : 0;
            if (!this.isFlag7()) {
                listeningFlag += 18 + (this.isFlag8() ? 20 : 4);
            }
            for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
                listeningFlag += settingComponent.getBetaText();
            }
            return listeningFlag;
        }
        if (this.next.getSettings().isEmpty()) {
            return 36;
        }
        int listeningTotal = 0;
        for (SettingComponent settingComponent2 : this.keybindScissorSettingCompone) {
            listeningTotal += settingComponent2.getBetaText();
        }
        return 36 + this.getValueInt() + listeningTotal + 6 + 11 + 6;
    }

    private int getValue() {
        int betaListeningTotal = 0;
        for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
            betaListeningTotal += settingComponent.getBetaText();
        }
        return betaListeningTotal;
    }

    private void handle(int value) {
        if (value >= 0) {
            this.betaListeningStringList.clear();
            for (Module getItem : PngIcons.getInstance().getItems()) {
                if (getItem != this.next && getItem.getBindKey() == value) {
                    this.betaListeningStringList.add(getItem.getCategory());
                }
                for (ConfigSetting autoEspBase : getItem.getSettings()) {
                    KeybindSetting keybindBase;
                    if (!(autoEspBase instanceof KeybindSetting) || !(keybindBase = (KeybindSetting)autoEspBase).isGlobalHotkey() || !ToggleSanitizedUtils.canFlag(value, keybindBase.getKeyCode())) continue;
                    this.betaListeningStringList.add(getItem.getCategory() + ": " + keybindBase.getSettingName());
                }
            }
            if (!this.betaListeningStringList.isEmpty()) {
                this.betaListeningValue = value;
                this.updateTimeFlagAnywayActive();
            }
        }
    }

    private boolean canListeningRenderer(double listeningRendererLimit, double mouseY) {
        if (!this.isFlag8()) {
            return false;
        }
        int listeningRendererValue = this.getAmountKeybindListeningAmount();
        int listeningRendererValue2 = listeningRendererValue + (this.listeningText != null ? 22 : 0) + 18;
        String listeningRendererText = this.listeningBindFlag ? "Listening..." : this.formatText();
        float listeningRendererValue3 = KothEngine.fontRenderer().getAbcdefghijklmnopqrstuvwxyzKothfont(listeningRendererText) + 10.0f;
        float listeningRendererValue4 = KothEngine.fontRenderer().getAbcdefghijklmnopqrstuvwxyzBrown() + 6.0f;
        float listeningRendererValue5 = (float)(this.bindKeybindValue + this.listeningKeybindValue - 6) - listeningRendererValue3;
        float listeningRendererValue6 = listeningRendererValue2 - 3;
        return listeningRendererLimit >= (double)listeningRendererValue5 && listeningRendererLimit <= (double)(listeningRendererValue5 + listeningRendererValue3) && mouseY >= (double)listeningRendererValue6 && mouseY <= (double)(listeningRendererValue6 + listeningRendererValue4);
    }

    public double getMaxBetaListeningBound() {
        return this.maxBetaListeningBound;
    }

    public void handleKeybindListening(int keybindListeningValue, double keybindListeningValue2, int listeningKeybindValue) {
        this.listeningKeybindValue = listeningKeybindValue;
        this.handleKeybindBind(keybindListeningValue, keybindListeningValue2);
    }

    private int getValueInt() {
        return this.isFlag() ? 126 : 0;
    }

    private String formatTextBetaListeningValue() {
        String formatGlfw2 = BetaListening.formatGlfw(this.betaListeningValue);
        int itemsSize = this.betaListeningStringList.size();
        String betaListeningText = itemsSize == 1 ? "\"" + this.betaListeningStringList.get(0) + "\"" : (itemsSize == 2 ? "\"" + this.betaListeningStringList.get(0) + "\" and \"" + this.betaListeningStringList.get(1) + "\"" : "\"" + this.betaListeningStringList.get(0) + "\" and " + (itemsSize - 1) + " other modules");
        return formatGlfw2 + " is already bound to " + betaListeningText + ".";
    }

    private boolean isNext() {
        return this.next instanceof Configs || this.next instanceof Friends;
    }

    private int getKeybindListening() {
        return this.bindKeybindValue + this.listeningKeybindValue - (this.betaListeningActive ? 12 : 8) - this.getResetRenderer();
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderKeybindBind(DrawContext context, int keybindBindValue, int betaListeningLimit) {
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        int amountKeybindListeningAmount = this.getAmountKeybindListeningAmount();
        int keybindBindValue4 = 8;
        this.keybindBindAmount = MatrixIdentifierUtils.getAmount(this.keybindBindAmount, 1.0, 12.0, MatrixClearUtils.getAmount());
        if (this.keybindBindAmount > 0.999) {
            this.keybindBindAmount = 1.0;
        }
        this.currentTextColor = CardMatrixUtils.getValue(this.keybindBindValue, this.targetTextColor, this.keybindBindAmount);
        MatrixStackUtilsAmount.getPopPush(this.betaListeningText, this.bindKeybindValue + keybindBindValue4, MatrixStackUtilsAmount.getAmount(amountKeybindListeningAmount + 7, 10.0f, 0.8f), 0.8f, 1.0f, -11117467);
        String text = this.next.getCategory();
        float amount = ConstAmountUtils.getValue(this.listeningKeybindValue, this.getFontRenderer());
        if (!text.equals(this.cachedText) || amount != this.cachedMaxWidth) {
            this.cachedText = text;
            this.cachedMaxWidth = amount;
            this.keybindBindText = fontRenderer.formatText(text, amount / 1.22f);
        }
        int matrixStackValue = AutoYourUtils.isContainsForIlIllIiIll(this.next) ? CardMatrixUtils.getReleaseRight() : -920587;
        float priceValue = MatrixStackUtilsAmount.getAmount(amountKeybindListeningAmount + 18, 18.0f, 1.22f);
        MatrixStackUtilsAmount.handlePushScale(this.keybindBindText, this.bindKeybindValue + keybindBindValue4, priceValue, 1.22f, matrixStackValue);
        MatrixStackUtilsAmount.handlePushScale(this.keybindBindText, (float)(this.bindKeybindValue + keybindBindValue4) + MatrixPeekUtilsRender.getAmount(), priceValue, 1.22f, MatrixStackUtilsAmount.getValue(matrixStackValue, 0.55f));
        this.renderBlatantCaution(context, this.bindKeybindValue + keybindBindValue4, (int)Math.ceil(MatrixStackUtilsAmount.getAmount(this.keybindBindText, 1.22f)), amountKeybindListeningAmount + 27, keybindBindValue, betaListeningLimit);
        this.renderKeybindAmount(context, amountKeybindListeningAmount + 18, 18, 12, keybindBindValue, betaListeningLimit);
        this.timeMax.getAmount(this.displayText, this.bindKeybindValue + keybindBindValue4, MatrixStackUtilsAmount.getAmount(amountKeybindListeningAmount + 37, 10.0f, 0.82f), 0.82f, this.currentTextColor, this.bindKeybindValue + this.listeningKeybindValue - keybindBindValue4);
        RenderMatrixUtilsRelease.renderForDrawContextInt(context, this.bindKeybindValue + keybindBindValue4, amountKeybindListeningAmount + 54, this.listeningKeybindValue - keybindBindValue4 * 2, 1.0);
        int keybindListeningValue = amountKeybindListeningAmount + 58;
        int keybindBindLimit = ConstAmountUtils.getMaxInt(this.rowHeightPx);
        if (keybindBindLimit > 0) {
            double hashRegistryValue = BetaListening.getAmount(this.listeningSlideOffset);
            int floor9 = (int)Math.floor(hashRegistryValue);
            float deltaVar = (float)(hashRegistryValue - (double)floor9);
            int deltaVar2 = keybindListeningValue - floor9;
            int keybindScissorValue = this.canFlag(betaListeningLimit) ? keybindBindValue : this.bindKeybindValue - 4000;
            int mouseY = (int)Math.floor((float)betaListeningLimit + deltaVar);
            context.enableScissor(this.bindKeybindValue, keybindListeningValue, this.bindKeybindValue + this.listeningKeybindValue, keybindListeningValue + keybindBindLimit);
            MatrixStack matrixStack = MatrixPeekUtilsRender.getMatrixStack();
            matrixStack.push();
            matrixStack.translate(0.0f, -deltaVar, 0.0f);
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(0.0f, -deltaVar);
            try {
                this.renderKeybindBind(context, deltaVar2);
                this.renderKeybindScissor(context, keybindScissorValue, mouseY, this.bindKeybindValue + ConstAmountUtils.getValue(), deltaVar2 + 20, ConstAmountUtils.getValueForInt(this.listeningKeybindValue));
                if (!this.next.getSettings().isEmpty()) {
                    this.renderAmountReset(context, keybindScissorValue, mouseY, deltaVar2 + 20 + this.getValue() + 6);
                }
            } finally {
                context.getMatrices().popMatrix();
                matrixStack.pop();
                context.disableScissor();
            }
            this.handleKeybindListening(keybindListeningValue, keybindBindLimit);
        }
        this.renderKeybindAmount(context, keybindBindValue, betaListeningLimit);
    }

    public void setListeningText(String listeningText) {
        this.listeningText = listeningText;
    }

    private int getAmountKeybindListeningAmount() {
        return (int)Math.floor(this.keybindListeningAmount);
    }

    public boolean isListeningPending() {
        return this.listeningPending;
    }

    private int getFontRenderer() {
        int fontRendererTotal;
        int fontRendererValue = (int)KothEngine.fontRenderer().getAbcdefghijklmnopqrstuvwxyzBrown();
        int fontRendererValue2 = Math.max(10, Math.min(14, Math.round((float)fontRendererValue * 0.85f))) & 0xFFFFFFFE;
        int fontRendererValue3 = Math.max(10, Math.round((float)fontRendererValue2 * 0.88f)) & 0xFFFFFFFE;
        int n = fontRendererTotal = AutoYourUtils.isContainsKeyForIlIllIiIll(this.next) ? 7 + BetaListening.getBeta(KothEngine.fontManager.getSmallFont()) + 7 : 6;
        if (AutoYourUtils.isContainsForIlIllIiIll(this.next)) {
            fontRendererTotal += fontRendererValue2 + 7;
        }
        int fontRenderer = fontRendererTotal + fontRendererValue2;
        if (AutoYourUtils.canPvpCrystal(this.next)) {
            fontRenderer += 7 + fontRendererValue3;
        }
        if (AutoYourUtils.isContainsKey(this.next)) {
            fontRenderer += 7 + fontRendererValue2;
        }
        return fontRenderer;
    }

    public void handleListeningGlfw(int listeningGlfwValue) {
        if (this.listeningGlfw != null) {
            ListeningGlfw listeningGlfw = this.listeningGlfw;
            this.listeningGlfw = null;
            listeningGlfw.handleForInt(listeningGlfwValue);
        } else {
            boolean listeningGlfwFlag = PageRaltUtils.canFlagForInt(listeningGlfwValue);
            this.next.setBindKey(listeningGlfwFlag ? -1 : listeningGlfwValue);
            this.listeningBindFlag = false;
            this.timeMillis = 0L;
            if (!listeningGlfwFlag) {
                this.handle(this.next.getBindKey());
            }
        }
    }

    public boolean canFlagListening(double listeningValue, double mouseY, int button) {
        int[] nArray;
        RotateQuaternionfApi rotateQuaternionfApi;
        Module module;
        if (!this.keybindBindActive) {
            return false;
        }
        if (this.anywayEnableActive) {
            this.handleAnywayEnable(listeningValue, mouseY);
            return true;
        }
        if (this.anywayActive) {
            this.handle(listeningValue, mouseY);
            return true;
        }
        for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
            if (!settingComponent.isFlag()) continue;
            return settingComponent.canBetaListening(listeningValue, mouseY, button);
        }
        if (this.betaListeningActive) {
            return this.canKeybindBind(listeningValue, mouseY, button);
        }
        if (this.listeningActive) {
            if (this.canListeningRenderer(listeningValue, mouseY)) {
                this.listeningBindFlag = true;
                this.timeMillis = System.currentTimeMillis();
                return true;
            }
            for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
                if (!settingComponent.canBetaListening(listeningValue, mouseY, button)) continue;
                return true;
            }
            return false;
        }
        if (this.listeningPending && (module = this.next) instanceof RotateQuaternionfApi && (rotateQuaternionfApi = (RotateQuaternionfApi)((Object)module)).canQuaternionfRotate(listeningValue, mouseY, (nArray = this.getKeybindListeningBindKeybindValue())[0], nArray[1], nArray[2], nArray[3], button)) {
            return true;
        }
        if (!this.listeningPending && this.canKeybindBind(listeningValue, mouseY)) {
            this.listeningAmount = 1.0;
        }
        if (this.canBindKeybind(listeningValue, mouseY)) {
            this.listeningBindFlag = true;
            this.timeMillis = System.currentTimeMillis();
            return true;
        }
        if (this.canFlag(listeningValue, mouseY)) {
            this.resetProgress = 1.0;
            this.next.syncSettingHandlers();
            return true;
        }
        if (this.canKeybindListening(listeningValue, mouseY)) {
            this.updateLockedModule();
            return true;
        }
        if (this.canKeybindBind(listeningValue, mouseY)) {
            if (!this.next.getSettings().isEmpty()) {
                boolean bl = this.listeningPending = !this.listeningPending;
                if (this.listeningPending) {
                    ClientSounds.updateCardOpen();
                }
            }
            return true;
        }
        if (this.listeningPending) {
            for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
                if (!settingComponent.canBetaListening(listeningValue, mouseY, button)) continue;
                return true;
            }
        }
        return false;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderKeybindAmount(DrawContext context, int keybindLimit, int betaListeningLimit) {
        double maxInt;
        int keybindValue = this.getAmountKeybindListeningAmount() + 62;
        int constFactor = ConstAmountUtils.getMax(this.rowHeightPx);
        double amountNext = this.getAmountNext();
        int materialFactor = ConstAmountUtils.getValue(amountNext, maxInt = (double)ConstAmountUtils.getMaxInt(this.rowHeightPx), constFactor);
        if (materialFactor <= 0) {
            this.keybindAmount = 0.0;
        } else {
            float betaListeningFactor = ConstAmountUtils.getAmount(amountNext, maxInt, this.listeningSlideOffset, keybindValue, constFactor);
            int matrixPeekValue = this.bindKeybindValue + ConstAmountUtils.getValueInt(this.listeningKeybindValue);
            boolean keybindFlag = this.keybindListeningActive || keybindLimit >= matrixPeekValue - 2 && keybindLimit <= matrixPeekValue + 2 + 3 && (float)betaListeningLimit >= betaListeningFactor && (float)betaListeningLimit <= betaListeningFactor + (float)materialFactor;
            long nanoTime = System.nanoTime();
            if (keybindFlag || this.canFlag(betaListeningLimit) && keybindLimit >= this.bindKeybindValue && keybindLimit <= this.bindKeybindValue + this.listeningKeybindValue || Math.abs(this.listeningSlideOffset - this.maxBetaListeningBound) > 0.5) {
                this.nanoTimeKeybind = nanoTime;
            }
            boolean keybindFlag2 = this.nanoTimeKeybind != 0L && nanoTime - this.nanoTimeKeybind < 900000000L;
            this.keybindAmount = MatrixIdentifierUtils.getAmount(this.keybindAmount, keybindFlag2 ? 1.0 : 0.0, keybindFlag2 ? 18.0 : 5.0, MatrixClearUtils.getAmount());
            if (!(this.keybindAmount < 0.01)) {
                float panelOverlay = KothRoundedUtils.getPanelOverlay((float)this.keybindAmount);
                try {
                    MatrixPeekUtilsRender.renderMatrixPeek(context, matrixPeekValue, (float)BetaListening.getAmount(betaListeningFactor), 2.0f, materialFactor, 1.0f, keybindFlag ? CardMatrixUtils.getReleaseRight(0.75) : 0x33FFFFFF);
                } finally {
                    KothRoundedUtils.handlePanelOverlay(panelOverlay);
                }
            }
        }
    }

    public void updateAmountTime() {
        this.blatantCautionText = null;
        this.handle(MatrixClearUtils.getAmount());
        if (this.betaListeningActive) {
            this.updateAmountMax();
        } else if (this.listeningActive) {
            this.listeningFadeProgress = 1.0;
            this.listeningFlag = this.getListeningFlag();
        } else {
            double betaListeningValue;
            double d = betaListeningValue = this.listeningPending ? 1.0 : 0.0;
            if (Math.abs(this.fadeAnimation.getTargetAmount() - betaListeningValue) > 0.01) {
                this.fadeAnimation.handleAmountTime(betaListeningValue);
            }
            this.listeningFadeProgress = this.fadeAnimation.getAmount();
            this.listeningFlag = BetaListening.getAmount(36.0 + (double)(this.getListeningFlag() - 36) * this.listeningFadeProgress);
        }
    }

    private int[] getScaledRenderer() {
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        int scaledRendererFactor = (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() + 3;
        int scaledRendererValue = 292;
        int rendererfontSize = this.getRendererFont(this.formatKeybind(), scaledRendererValue).size();
        int size2 = this.getRendererFont(this.formatTextBetaListeningValue(), scaledRendererValue).size();
        int scaledRendererValue2 = 41 + rendererfontSize * scaledRendererFactor + 6 + size2 * scaledRendererFactor + 14 + 22 + 14;
        Window window = MinecraftClient.getInstance().getWindow();
        int scaledRendererValue3 = (window.getScaledWidth() - 320) / 2;
        int scaledRendererValue4 = (window.getScaledHeight() - scaledRendererValue2) / 2;
        int scaledRendererValue5 = scaledRendererValue4 + scaledRendererValue2 - 14 - 22;
        int scaledRendererValue6 = 92;
        int scaledRendererValue7 = scaledRendererValue3 + 14;
        int scaledRendererValue8 = scaledRendererValue7 + scaledRendererValue6 + 8;
        int scaledRendererValue9 = scaledRendererValue8 + scaledRendererValue6 + 8;
        return new int[]{scaledRendererValue3, scaledRendererValue4, 320, scaledRendererValue2, scaledRendererValue7, scaledRendererValue5, scaledRendererValue6, 22, scaledRendererValue8, scaledRendererValue5, scaledRendererValue6, 22, scaledRendererValue9, scaledRendererValue5, scaledRendererValue6, 22};
    }

    private float getListeningBind() {
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        boolean listeningBindFlag = this.isFlagNext() && !this.listeningBindFlag;
        float listeningBindValue = fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() + 6.0f;
        float round = Math.round(listeningBindValue * 0.4f);
        float listeningBindValue3 = round * 1.0f;
        return listeningBindFlag ? listeningBindValue3 + 14.0f : fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(this.listeningBindFlag ? "Listening..." : this.formatText()) + 10.0f;
    }

    private boolean canFlag(double betaListeningLimit, double mouseY) {
        if (!this.listeningPending || this.next.getSettings().isEmpty()) {
            return false;
        }
        if (this.betaListeningActive) {
            int betaListeningValue = this.getAmount() + 20 + this.getValue() + 6;
            int keybindListening = this.getKeybindListening();
            return this.canFlag(mouseY) && betaListeningLimit >= (double)keybindListening && betaListeningLimit <= (double)(keybindListening + this.getResetRenderer()) && mouseY >= (double)betaListeningValue && mouseY <= (double)(betaListeningValue + this.getRendererFont());
        }
        int amountKeybindListeningAmount = this.getAmountKeybindListeningAmount();
        int betaListeningTotal = 0;
        for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
            betaListeningTotal += settingComponent.getBetaText();
        }
        int betaListeningValue3 = amountKeybindListeningAmount + 36 + this.getValueInt() + betaListeningTotal + 6;
        int resetRenderer = this.getResetRenderer();
        int rendererFont = this.getRendererFont();
        int keybindListening2 = this.getKeybindListening();
        return betaListeningLimit >= (double)keybindListening2 && betaListeningLimit <= (double)(keybindListening2 + resetRenderer) && mouseY >= (double)betaListeningValue3 && mouseY <= (double)(betaListeningValue3 + rendererFont);
    }

    public void handleMax(float betaListeningBound) {
        this.clampedMaxProgress = Math.max(0.0f, Math.min(1.0f, betaListeningBound));
    }

    public boolean canAnywayFlag(int anywayValue, int scancode, int modifiers) {
        if (!this.keybindBindActive) {
            return false;
        }
        if (this.anywayEnableActive) {
            if (anywayValue != 257 && anywayValue != 335) {
                if (anywayValue == 32) {
                    this.anywayEnableFlag = !this.anywayEnableFlag;
                } else if (anywayValue == 256 || anywayValue == 259) {
                    this.updateTimeFlag4();
                }
            } else if (this.anywayEnableFlag) {
                this.updateTimeFlagAnywayEnableActive();
            }
            return true;
        }
        if (!this.anywayActive) {
            for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
                if (!settingComponent.isFlag()) continue;
                return settingComponent.canFlag(anywayValue, scancode, modifiers);
            }
            if (this.listeningActive) {
                for (SettingComponent settingComponent2 : this.keybindScissorSettingCompone) {
                    if (!settingComponent2.canFlag(anywayValue, scancode, modifiers)) continue;
                    return true;
                }
                return false;
            }
            if (!this.listeningPending) {
                return false;
            }
            for (SettingComponent settingComponent3 : this.keybindScissorSettingCompone) {
                if (!settingComponent3.canFlag(anywayValue, scancode, modifiers)) continue;
                return true;
            }
            return false;
        }
        if (anywayValue == 257 || anywayValue == 335) {
            this.updateListeningBind();
        } else if (anywayValue == 256 || anywayValue == 259) {
            this.update();
        }
        return true;
    }

    private void render(DrawContext context, Identifier id, int betaListeningValue, int betaListeningValue2, int betaListeningFactor, int betaListeningValue3, float betaListeningLimit, float betaListeningFactor2, float betaListeningFactor3, int betaListeningValue4) {
        if (betaListeningLimit > 0.01f) {
            int iconSize = betaListeningFactor / 2 + 2;
            MatrixPeekUtilsRender.renderMatrixStack(context, betaListeningValue - iconSize, betaListeningValue2 - iconSize, iconSize * 2, iconSize * 2, iconSize, new Color((int)(betaListeningLimit * 45.0f) << 24 | betaListeningValue4 & 0xFFFFFF, true).getRGB());
        }
        float configsLikeValue = (float)betaListeningValue - betaListeningFactor2 * (float)betaListeningFactor;
        float glfwLimit = (float)betaListeningValue2 - betaListeningFactor3 * (float)betaListeningFactor;
        MatrixPeekUtilsIdentifier.handle(Math.round(configsLikeValue), Math.round(glfwLimit), betaListeningFactor, betaListeningFactor, id, new Color(betaListeningValue3, true), MatrixPeekUtilsRender.getMatrixStack());
    }

    private static int getBeta(VertexTextureFont vertexTextureFont) {
        float betaTotal = 0.0f;
        for (int i = 0; i < BETA.length(); ++i) {
            betaTotal += vertexTextureFont.getAbcdefghijklmnopqrstuvwxyzKothfont(String.valueOf(BETA.charAt(i)));
        }
        return Math.round(betaTotal) + 1 * (BETA.length() - 1);
    }

    private void handle(double betaListeningValue) {
        for (Map.Entry<String, Boolean> entry : this.betaListeningBooleanMap.entrySet()) {
            double thumbAmount;
            double orDefault = this.betaListeningDoubleMap.getOrDefault(entry.getKey(), 0.0);
            double botCrystalValue = MatrixIdentifierUtils.getAmount(orDefault, thumbAmount = entry.getValue() != false ? 1.0 : 0.0, 14.0, betaListeningValue);
            if (Math.abs(botCrystalValue - thumbAmount) < 0.001) {
                botCrystalValue = thumbAmount;
            }
            this.betaListeningDoubleMap.put(entry.getKey(), botCrystalValue);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderAnywayEnable(DrawContext context) {
        double anywayEnableValue = Math.max(0.0, Math.min(1.0, this.anywayEnableQuintScissor.getAmount()));
        if (!(anywayEnableValue <= 0.001)) {
            MinecraftClient instance = MinecraftClient.getInstance();
            int scaledWidth = instance.getWindow().getScaledWidth();
            int scaledHeight = instance.getWindow().getScaledHeight();
            int scaledX = (int)instance.mouse.getScaledX(instance.getWindow());
            int scaledY = (int)instance.mouse.getScaledY(instance.getWindow());
            VertexTextureFont fontRenderer = KothEngine.fontRenderer();
            MatrixStack matrixStack = MatrixPeekUtilsRender.getMatrixStack();
            VertexGuiUtils.handle(-scaledWidth, -scaledHeight, scaledWidth * 2, scaledHeight * 2, ((int)(178.0 * anywayEnableValue) & 0xFF) << 24);
            int[] agreeScaled = this.getAgreeScaled();
            int matrixPeekValue = agreeScaled[0];
            int matrixStackValue = agreeScaled[1];
            int anywayEnableValue4 = agreeScaled[2];
            int materialFactor = agreeScaled[3];
            int kothLicenseLimit = 10;
            int anywayEnableValue7 = 10492704;
            float panelOverlay = KothRoundedUtils.getPanelOverlay((float)anywayEnableValue);
            try {
                MatrixPeekUtilsRender.renderMatrixStack(context, matrixPeekValue - 2, matrixStackValue - 2, anywayEnableValue4 + 4, materialFactor + 4, kothLicenseLimit + 1, new Color(anywayEnableValue7 >> 16 & 0xFF, anywayEnableValue7 >> 8 & 0xFF, anywayEnableValue7 & 0xFF, 120).getRGB(), 9.0f, 0.6f);
                MatrixPeekUtilsRender.renderForDrawContextFloat(context, matrixPeekValue, matrixStackValue, anywayEnableValue4, materialFactor, kothLicenseLimit, -65990120, anywayEnableValue7 | 0xB0000000);
                int anywayEnableValue8 = matrixPeekValue + anywayEnableValue4 / 2;
                float roundOffset = matrixStackValue + 14;
                int anywayEnableValue10 = 18;
                MatrixPeekUtilsIdentifier.handle((float)anywayEnableValue8 - (float)anywayEnableValue10 / 2.0f, roundOffset, anywayEnableValue10, anywayEnableValue10, anywayEnableIdentifier, new Color(-6284512), matrixStack);
                float anywayEnableTotal = roundOffset + (float)(anywayEnableValue10 + 9);
                int anywayEnableValue11 = (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() + 3;
                int rendererFontValue = anywayEnableValue4 - 28;
                for (String string : this.getRendererFont(this.formatYouWant(), rendererFontValue)) {
                    fontRenderer.handleForStringFloat(string, (float)matrixPeekValue + ((float)anywayEnableValue4 - fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(string)) / 2.0f, anywayEnableTotal, new Color(-920587));
                    anywayEnableTotal += (float)anywayEnableValue11;
                }
                float f13 = anywayEnableTotal + 6.0f;
                for (String getRendererFontItem : this.getRendererFont(this.formatTextNext(), rendererFontValue)) {
                    fontRenderer.handleForStringFloat(getRendererFontItem, (float)matrixPeekValue + ((float)anywayEnableValue4 - fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(getRendererFontItem)) / 2.0f, f13, new Color(12765135));
                    f13 += (float)anywayEnableValue11;
                }
                double d = MatrixClearUtils.getAmount();
                this.anywayEnableSpring.handleAmount(this.anywayEnableFlag ? 1.0 : 0.0, 190.0, 14.0, d);
                if (this.anywayEnableSpring.springPosition < -0.25) {
                    this.anywayEnableSpring.springPosition = -0.25;
                    this.anywayEnableSpring.anywayEnableCount = 0.0;
                }
                double anywayEnableLimit = Math.max(0.0, Math.min(1.0, this.anywayEnableSpring.springPosition));
                int anywayEnableValue14 = agreeScaled[4];
                int brownValue = agreeScaled[5];
                int boxHeight = agreeScaled[7];
                int anywayEnableValue17 = brownValue + (boxHeight - 15) / 2;
                MatrixPeekUtilsRender.render(context, anywayEnableValue14, anywayEnableValue17, 15, 15, 4, CardMatrixUtils.getValue(CardMatrixUtils.getValue7(), CardMatrixUtils.getReleaseRight(1.0), anywayEnableLimit), CardMatrixUtils.getValue(0x14FFFFFF, CardMatrixUtils.getReleaseRight(1.0), anywayEnableLimit));
                if (anywayEnableLimit > 0.01) {
                    float max18 = (float)Math.max(0.0, this.anywayEnableSpring.springPosition);
                    float peekPositionFactor = 12.0f * max18;
                    MatrixPeekUtilsIdentifier.handle((float)anywayEnableValue14 + (15.0f - peekPositionFactor) / 2.0f, (float)anywayEnableValue17 + (15.0f - peekPositionFactor) / 2.0f, peekPositionFactor, peekPositionFactor, CHECK_ICON, new Color(255, 255, 255, (int)(255.0 * anywayEnableLimit)), matrixStack);
                }
                fontRenderer.handleForStringFloat(AGREE_MODULE, anywayEnableValue14 + 15 + 7, fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown(brownValue, boxHeight), new Color(this.anywayEnableFlag ? -920587 : 12765135));
                this.renderRendererFont(context, agreeScaled[8], agreeScaled[9], agreeScaled[10], agreeScaled[11], "Cancel", -6642766, scaledX, scaledY, true);
                this.renderRendererFont(context, agreeScaled[12], agreeScaled[13], agreeScaled[14], agreeScaled[15], "Enable Anyway", -7465964, scaledX, scaledY, this.anywayEnableFlag);
            } finally {
                KothRoundedUtils.handlePanelOverlay(panelOverlay);
            }
        }
    }

    public void updateLockedModule() {
        if (AutoYourUtils.isContainsKey(this.next)) {
            DisabledEnabled.getInstance().handleDisabledEnabled("Module Locked", AutoYourUtils.getOrDefaultForIlIllIiIll(this.next), false);
        } else if (!this.next.isEnabled() && AutoYourUtils.isContains(this.next) && !AutoYourUtils.isContainsPVP_CRYSTAL_SET(this.next)) {
            this.updateAnywayEnable();
        } else {
            this.next.toggle();
        }
    }

    private void renderListeningRenderer(DrawContext context, float listeningRendererValue, float editValue) {
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        String listeningRendererText = this.listeningBindFlag ? this.formatTime() : this.formatText();
        boolean listeningRendererFlag = this.isFlagNext() && !this.listeningBindFlag;
        float listeningRendererValue3 = fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() + 6.0f;
        float round = Math.round(listeningRendererValue3 * 0.4f);
        float peekPositionFactor = round * 1.0f;
        float listeningRendererValue6 = listeningRendererFlag ? peekPositionFactor + 14.0f : fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(this.listeningBindFlag ? "Listening..." : listeningRendererText) + 10.0f;
        float peekBetaValue = listeningRendererValue - listeningRendererValue6;
        if (listeningRendererFlag) {
            PeekBetaUtils.handle(peekBetaValue, editValue, (int)listeningRendererValue6, (int)listeningRendererValue3, 3.0f, new Color(-15461350), MatrixPeekUtilsRender.getMatrixStack());
            this.handleIdentifier(peekBetaValue + (listeningRendererValue6 - peekPositionFactor) / 2.0f, editValue + (listeningRendererValue3 - round) / 2.0f, peekPositionFactor, round, 1.0f);
        } else {
            PeekBetaUtils.handle(peekBetaValue, editValue, (int)listeningRendererValue6, (int)listeningRendererValue3, 3.0f, new Color(-15461350), MatrixPeekUtilsRender.getMatrixStack());
            if (this.listeningBindFlag) {
                this.renderTime(context, peekBetaValue + 5.0f, editValue + (listeningRendererValue3 - KothEngine.fontRenderer().getAbcdefghijklmnopqrstuvwxyzBrown()) / 2.0f - 1.0f);
            } else {
                int listeningRendererValue8 = this.next.getBindKey() >= 0 ? -920587 : -7630437;
                KothEngine.fontRenderer().handleForStringFloat(listeningRendererText, peekBetaValue + 5.0f, editValue + (listeningRendererValue3 - KothEngine.fontRenderer().getAbcdefghijklmnopqrstuvwxyzBrown()) / 2.0f - 1.0f, new Color(listeningRendererValue8));
            }
        }
    }

    private String formatKeybind() {
        return "Keybind already in use";
    }

    private void renderBlatantCaution(DrawContext context, int blatantCautionValue, int blatantCautionValue2, int blatantCautionValue3, int blatantCautionLimit, int betaListeningLimit) {
        float max;
        float blatantCautionValue19;
        int value;
        boolean blatantCautionFlag;
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        int blatantCautionValue4 = (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown();
        int max5 = Math.max(10, Math.min(14, Math.round((float)blatantCautionValue4 * 0.85f)));
        int blatantCautionValue6 = max5 & 0xFFFFFFFE;
        int maxRound = Math.max(10, Math.round((float)blatantCautionValue6 * 0.88f));
        int betaListeningFactor = maxRound & 0xFFFFFFFE;
        boolean pvpCrystal = AutoYourUtils.canPvpCrystal(this.next);
        boolean contains = AutoYourUtils.isContainsForIlIllIiIll(this.next);
        boolean containsKey = AutoYourUtils.isContainsKey(this.next);
        boolean containsKeyForIlIllIiIll = AutoYourUtils.isContainsKeyForIlIllIiIll(this.next);
        VertexTextureFont vertexTexture = KothEngine.fontManager.getSmallFont();
        int round = Math.round(vertexTexture.getAbcdefghijklmnopqrstuvwxyzBrown());
        int beta = BetaListening.getBeta(vertexTexture);
        int betaTotal = blatantCautionValue + blatantCautionValue2 + 7;
        int brownValue = blatantCautionValue3 - round / 2;
        int blatantCautionValue11 = containsKeyForIlIllIiIll ? betaTotal + beta + 7 : blatantCautionValue + blatantCautionValue2 + 6;
        int blatantCautionValue12 = contains ? blatantCautionValue11 + blatantCautionValue6 + 7 : blatantCautionValue11;
        int blatantCautionValue13 = blatantCautionValue12 + blatantCautionValue6 + 7;
        int blatantCautionValue14 = pvpCrystal ? blatantCautionValue13 + betaListeningFactor + 7 : blatantCautionValue13;
        int blatantCautionValue15 = blatantCautionValue12 + blatantCautionValue6 / 2;
        int blatantCautionValue16 = blatantCautionValue13 + blatantCautionValue6 / 2;
        int blatantCautionValue17 = blatantCautionValue14 + blatantCautionValue6 / 2;
        boolean bl = blatantCautionFlag = containsKeyForIlIllIiIll && blatantCautionLimit >= betaTotal - 5 && blatantCautionLimit <= betaTotal + beta + 5 && betaListeningLimit >= brownValue - 5 && betaListeningLimit <= brownValue + round + 5;
        value = this.canFlag(blatantCautionLimit, betaListeningLimit, blatantCautionValue15, blatantCautionValue3) ? 1 : (pvpCrystal && this.canFlag(blatantCautionLimit, betaListeningLimit, blatantCautionValue16, blatantCautionValue3) ? 2 : (containsKey && this.canFlag(blatantCautionLimit, betaListeningLimit, blatantCautionValue17, blatantCautionValue3) ? 3 : (blatantCautionFlag ? 4 : 0)));
        if (value != this.lastCautionLevel) {
            this.lastCautionLevel = value;
            this.lastTimeMillis = System.currentTimeMillis();
        }
        long blatantCautionValue18 = System.currentTimeMillis() - this.lastTimeMillis;
        float f = blatantCautionValue19 = value == 0 ? 0.0f : (float)Math.min(1.0, (double)blatantCautionValue18 / 120.0);
        if (contains) {
            this.render(context, betaListeningIdentifier, blatantCautionValue11 + blatantCautionValue6 / 2, blatantCautionValue3, blatantCautionValue6, CardMatrixUtils.getReleaseRight(1.0), 0.0f, 0.482f, 0.482f, MatrixEspUtils.releaseRightValue & 0xFFFFFF);
        }
        this.render(context, blatantCautionIdentifier, blatantCautionValue15, blatantCautionValue3, blatantCautionValue6, -1, value == 1 ? blatantCautionValue19 : 0.0f, 0.482f, 0.5f, 0xFFFFFF);
        if (pvpCrystal) {
            this.render(context, anywayEnableIdentifier, blatantCautionValue16, blatantCautionValue3, betaListeningFactor, -1750963, value == 2 ? blatantCautionValue19 : 0.0f, 0.482f, 0.501f, 15026253);
        }
        if (containsKey) {
            this.render(context, LOCK_ICON, blatantCautionValue17, blatantCautionValue3, blatantCautionValue6, -7630437, value == 3 ? blatantCautionValue19 : 0.0f, 0.5f, 0.5f, 0xFFFFFF);
        }
        if (containsKeyForIlIllIiIll) {
            this.handleBeta(vertexTexture, betaTotal, vertexTexture.getAbcdefghijklmnopqrstuvwxyzBrown(brownValue, round), value == 4 ? 0.82 + 0.18000000000000005 * (double)blatantCautionValue19 : 0.82);
        }
        if (value != 0 && (max = (float)Math.max(0.0, Math.min(1.0, (double)(blatantCautionValue18 - 320L) / 140.0))) > 0.0f) {
            this.blatantCautionText = switch (value) {
                case 1 -> {
                    if (AutoYourUtils.getOrDefault(this.next).isEmpty()) {
                        yield "No description available.";
                    }
                    yield AutoYourUtils.getOrDefault(this.next);
                }
                case 2 -> "This module is blatant, use with caution.";
                case 3 -> AutoYourUtils.getOrDefaultForIlIllIiIll(this.next);
                default -> AutoYourUtils.getOrDefaultBOT_PVP_MAP(this.next);
            };
            this.blatantCautionFlag = value == 2;
            this.blatantCautionAmount = max;
            this.cautionColor = switch (value) {
                case 1 -> blatantCautionValue15;
                case 2 -> blatantCautionValue16;
                case 3 -> blatantCautionValue17;
                default -> betaTotal + beta / 2;
            };
            this.blatantCautionValue = blatantCautionValue3 - blatantCautionValue6 / 2;
        }
    }

    public void handleMaxAmount(double betaListeningBound) {
        this.listeningSlideOffset = this.maxBetaListeningBound = Math.max(0.0, betaListeningBound);
        this.keybindListeningActive = false;
    }

    private void update3() {
        this.updateTimeFlag();
        for (Module getItem : PngIcons.getInstance().getItems()) {
            if (getItem == this.next || getItem.getBindKey() != this.betaListeningValue) continue;
            getItem.setBindKey(-1);
        }
    }

    private void renderKeybindAmount(DrawContext context, int keybindValue, int keybindValue2, int keybindValue3, int pillLimit, int betaListeningLimit) {
        boolean keybindFlag = this.next.isEnabled();
        double keybindValue6 = MatrixClearUtils.getAmount();
        double springValue = keybindFlag ? 1.0 : 0.0;
        this.keybindSpring.handleAmount(springValue, 140.0, 22.0, keybindValue6);
        if (this.keybindSpring.springPosition < -0.15) {
            this.keybindSpring.springPosition = -0.15;
            this.keybindSpring.anywayEnableCount = 0.0;
        }
        if (this.keybindSpring.springPosition > 1.15) {
            this.keybindSpring.springPosition = 1.15;
            this.keybindSpring.anywayEnableCount = 0.0;
        }
        double amountForDouble = BetaListening.getAmountForDouble(Math.max(0.0, Math.min(1.0, this.keybindSpring.springPosition)));
        boolean canFlag2 = RenderPillUtils.canFlag(pillLimit, betaListeningLimit, this.bindKeybindValue + this.listeningKeybindValue, keybindValue, keybindValue2, keybindValue3, 7);
        if (canFlag2 && !this.keybindActive) {
            this.keybindActive = true;
            this.keybindQuintScissor.handleAmountTime(1.0);
        }
        if (!canFlag2 && this.keybindActive) {
            this.keybindActive = false;
            this.keybindQuintScissor.handleAmountTime(0.0);
        }
        double keybindValue9 = this.keybindQuintScissor.getAmount();
        boolean containsKey = AutoYourUtils.isContainsKey(this.next);
        RenderPillUtils.render(context, this.bindKeybindValue + this.listeningKeybindValue, keybindValue, keybindValue2, keybindValue3, amountForDouble, containsKey ? 0.0 : keybindValue9, containsKey ? 0.32 : 1.0);
    }

    public void handleTimeFlag(boolean flag) {
        this.listeningActive = flag;
        if (flag) {
            this.listeningPending = true;
            this.fadeAnimation.handleAmountFlag(1.0);
            this.fadeAnimation.handleAmountTime(1.0);
        }
        this.updateKeybindListening();
    }

    private boolean canKeybindListening(double keybindListeningValue, double mouseY) {
        if (this.betaListeningActive) {
            return RenderPillUtils.canFlag(keybindListeningValue, mouseY, this.bindKeybindValue + this.listeningKeybindValue, this.getAmountKeybindListeningAmount() + 18, 18, 12, 5);
        }
        int amountKeybindListeningAmount = this.getAmountKeybindListeningAmount();
        return RenderPillUtils.canFlag(keybindListeningValue, mouseY, this.bindKeybindValue + this.listeningKeybindValue, amountKeybindListeningAmount, 36, 8, 5);
    }

    public void renderBlatantCaution(DrawContext context) {
        if (this.keybindBindActive) {
            for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
                settingComponent.render(context);
            }
            if (this.blatantCautionText != null) {
                this.renderKeybindBind(context, this.blatantCautionText, this.cautionColor, this.blatantCautionValue);
            }
            if (this.anywayEnableActive || this.anywayEnableQuintScissor.getAmount() > 0.001) {
                this.renderAnywayEnable(context);
            }
            if (this.anywayActive || this.scaledWindowQuintScissor.getAmount() > 0.001) {
                this.renderScaledWindow(context);
            }
        }
    }

    private int getValue3() {
        return this.isNext() ? 0 : 6;
    }

    private void renderKeybindBind(DrawContext context, String keybindBindText, int keybindBindValue, int keybindBindValue2) {
        int matrixStackValue;
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        int keybindBindValue3 = (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown();
        int rendererFontValue = 168;
        int keybindBindValue5 = 8;
        int keybindBindValue6 = 6;
        int keybindBindValue7 = 3;
        int kothLicenseLimit = 8;
        boolean blatantCautionFlag = this.blatantCautionFlag;
        int keybindBindBound = blatantCautionFlag ? 11 : 0;
        int keybindBindValue9 = blatantCautionFlag ? 7 : 0;
        List<String> rendererFont = this.getRendererFont(keybindBindText, rendererFontValue);
        int keybindBindFactor = keybindBindValue3 + keybindBindValue7;
        int aggroPreemptBound = 0;
        for (String rendererFontItem : rendererFont) {
            aggroPreemptBound = Math.max(aggroPreemptBound, (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(rendererFontItem));
        }
        int rocketsBuyBound = rendererFont.size() * keybindBindFactor - keybindBindValue7;
        int materialFactor = keybindBindBound + keybindBindValue9 + aggroPreemptBound + keybindBindValue5 * 2;
        int keybindBindValue11 = Math.max(keybindBindBound, rocketsBuyBound) + keybindBindValue6 * 2;
        int matrixPeekValue = keybindBindValue - materialFactor / 2;
        if (matrixPeekValue < this.bindKeybindValue + 3) {
            matrixPeekValue = this.bindKeybindValue + 3;
        }
        if (matrixPeekValue + materialFactor > this.bindKeybindValue + this.listeningKeybindValue - 3) {
            matrixPeekValue = this.bindKeybindValue + this.listeningKeybindValue - 3 - materialFactor;
        }
        if ((matrixStackValue = keybindBindValue2 - keybindBindValue11 - 7) < 3) {
            matrixStackValue = keybindBindValue2 + 20 + 7;
        }
        float max2 = Math.max(0.0f, Math.min(1.0f, this.blatantCautionAmount));
        MatrixStack matrixStack = MatrixPeekUtilsRender.getMatrixStack();
        int keybindBindValue14 = blatantCautionFlag ? -6284512 : -1;
        int keybindBindValue15 = blatantCautionFlag ? 10492704 : 0;
        MatrixPeekUtilsRender.renderMatrixStack(context, matrixPeekValue - 2, matrixStackValue, materialFactor + 4, keybindBindValue11 + 3, kothLicenseLimit + 1, new Color(keybindBindValue15 >> 16 & 0xFF, keybindBindValue15 >> 8 & 0xFF, keybindBindValue15 & 0xFF, (int)((float)(blatantCautionFlag ? 95 : 140) * max2)).getRGB(), blatantCautionFlag ? 7.5f : 6.0f, (blatantCautionFlag ? 0.6f : 0.5f) * max2);
        MatrixPeekUtilsRender.renderForDrawContextFloat(context, matrixPeekValue, matrixStackValue, materialFactor, keybindBindValue11, kothLicenseLimit, new Color(17, 18, 24, (int)(252.0f * max2)).getRGB(), new Color(keybindBindValue14 >> 16 & 0xFF, keybindBindValue14 >> 8 & 0xFF, keybindBindValue14 & 0xFF, (int)((float)(blatantCautionFlag ? 175 : 22) * max2)).getRGB());
        int keybindBindValue16 = matrixPeekValue + keybindBindValue5;
        if (blatantCautionFlag) {
            int roundOffset = matrixStackValue + (keybindBindValue11 - keybindBindBound) / 2;
            MatrixPeekUtilsIdentifier.handle(matrixPeekValue + keybindBindValue5, roundOffset, keybindBindBound, keybindBindBound, anywayEnableIdentifier, new Color(0xA01B20 | (int)(255.0f * max2) << 24, true), matrixStack);
            keybindBindValue16 = matrixPeekValue + keybindBindValue5 + keybindBindBound + keybindBindValue9;
        }
        int keybindBindValue18 = blatantCautionFlag ? -6284512 : -920587;
        Color color = new Color(keybindBindValue18 >> 16 & 0xFF, keybindBindValue18 >> 8 & 0xFF, keybindBindValue18 & 0xFF, (int)(255.0f * max2));
        int keybindBindTotal = matrixStackValue + (keybindBindValue11 - rocketsBuyBound) / 2 - 2;
        for (String kothfontText : rendererFont) {
            int keybindBindValue19 = (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(kothfontText);
            float vertexTextureValue = blatantCautionFlag ? (float)keybindBindValue16 + (float)(aggroPreemptBound - keybindBindValue19) / 2.0f : (float)matrixPeekValue + (float)(materialFactor - keybindBindValue19) / 2.0f;
            fontRenderer.handleForStringFloat(kothfontText, vertexTextureValue, keybindBindTotal, color);
            keybindBindTotal += keybindBindFactor;
        }
    }

    public static void handleTexturesIcons(int texturesIconsValue3, int texturesIconsValue4) {
        texturesIconsValue = texturesIconsValue3;
        texturesIconsValue4TexturesI = texturesIconsValue4;
    }

    private boolean isFlagNext() {
        return this.next.getBindKey() < 0;
    }

    private void handleIdentifier(float identifierValue, float roundOffset, float peekPositionFactor, float round, float colorFactor) {
        if (!(peekPositionFactor <= 0.5f || round <= 0.5f || colorFactor <= 0.004f)) {
            MatrixPeekUtilsIdentifier.handle(identifierValue, roundOffset, peekPositionFactor, round, identifier, BetaListening.getColor(-7630437, colorFactor), MatrixPeekUtilsRender.getMatrixStack());
        }
    }

    private static Color getColor(int colorValue, float colorFactor) {
        int colorFactor2 = colorValue >>> 24 & 0xFF;
        if (colorFactor2 == 0) {
            colorFactor2 = 255;
        }
        return new Color(colorValue >> 16 & 0xFF, colorValue >> 8 & 0xFF, colorValue & 0xFF, Math.max(0, Math.min(255, Math.round((float)colorFactor2 * colorFactor))));
    }

    private int getValue(int betaListeningValue, int betaListeningValue2, double betaListeningFactor) {
        betaListeningFactor = Math.max(0.0, Math.min(1.0, betaListeningFactor));
        int betaListeningValue3 = betaListeningValue >> 24 & 0xFF;
        int betaListeningValue4 = betaListeningValue >> 16 & 0xFF;
        int betaListeningValue5 = betaListeningValue >> 8 & 0xFF;
        int betaListeningValue6 = betaListeningValue & 0xFF;
        int betaListeningValue7 = betaListeningValue2 >> 24 & 0xFF;
        int betaListeningValue8 = betaListeningValue2 >> 16 & 0xFF;
        int betaListeningValue9 = betaListeningValue2 >> 8 & 0xFF;
        int betaListeningValue10 = betaListeningValue2 & 0xFF;
        return (int)((double)betaListeningValue3 + (double)(betaListeningValue7 - betaListeningValue3) * betaListeningFactor) << 24 | (int)((double)betaListeningValue4 + (double)(betaListeningValue8 - betaListeningValue4) * betaListeningFactor) << 16 | (int)((double)betaListeningValue5 + (double)(betaListeningValue9 - betaListeningValue5) * betaListeningFactor) << 8 | (int)((double)betaListeningValue6 + (double)(betaListeningValue10 - betaListeningValue6) * betaListeningFactor);
    }

    public int getValue4() {
        return this.getAmountKeybindListeningAmount();
    }

    private int getResetRenderer() {
        return (int)(KothEngine.fontRenderer().getAbcdefghijklmnopqrstuvwxyzKothfont("Reset") * 0.95f) + 10;
    }

    public boolean isListeningGlfw() {
        return this.listeningBindFlag || this.listeningGlfw != null;
    }

    private void renderListeningRenderer(DrawContext context, float listeningRendererValue, float f13, float listeningRendererFactor) {
        long listeningRendererValue3 = System.currentTimeMillis() - this.timeMillis;
        double listeningRendererFactor2 = (0.7 + 0.3 * Math.sin((double)listeningRendererValue3 / 300.0)) * (double)listeningRendererFactor;
        KothEngine.fontRenderer().handleForStringFloat("Listening", listeningRendererValue, f13, this.getReleaseRight((int)(255.0 * listeningRendererFactor2)));
        float listeningRendererTotal = listeningRendererValue + KothEngine.fontRenderer().getAbcdefghijklmnopqrstuvwxyzKothfont("Listening");
        for (int i = 0; i < 3; ++i) {
            double max4 = Math.max(0.0, Math.min(1.0, 0.5 + 0.5 * Math.sin((double)(listeningRendererValue3 - (long)(i * 200)) / 500.0 * Math.PI * 2.0)));
            KothEngine.fontRenderer().handleForStringFloat(".", listeningRendererTotal, f13, this.getReleaseRight((int)(255.0 * max4 * listeningRendererFactor2)));
            listeningRendererTotal += KothEngine.fontRenderer().getAbcdefghijklmnopqrstuvwxyzKothfont(".");
        }
    }

    public boolean canKeybindBind(double keybindBindLimit, double heightAmount, double keybindBindValue) {
        if (!this.keybindBindActive) {
            return false;
        }
        for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
            if (!settingComponent.canFlag(keybindBindLimit, heightAmount, keybindBindValue)) continue;
            return true;
        }
        if (this.betaListeningActive && keybindBindLimit >= (double)this.bindKeybindValue && keybindBindLimit <= (double)(this.bindKeybindValue + this.listeningKeybindValue) && heightAmount >= (double)this.getAmountKeybindListeningAmount() && heightAmount <= (double)(this.getAmountKeybindListeningAmount() + this.rowHeightPx)) {
            this.maxBetaListeningBound = ConstAmountUtils.getAmountForDouble(this.maxBetaListeningBound - keybindBindValue * 28.0, this.getAmountNext(), ConstAmountUtils.getMaxInt(this.rowHeightPx));
            this.nanoTimeKeybind = System.nanoTime();
            return true;
        }
        return false;
    }

    public void handleFlagTime(boolean flag) {
        if (this.listeningActive) {
            this.listeningPending = true;
            this.fadeAnimation.handleAmountFlag(1.0);
            this.fadeAnimation.handleAmountTime(1.0);
        } else {
            this.listeningPending = flag;
        }
    }

    public void updateAmountFlag() {
        if (!this.listeningActive) {
            this.listeningPending = false;
            this.fadeAnimation.handleAmountFlag(0.0);
            this.listeningFadeProgress = 0.0;
            this.listeningFlag = 36.0;
        }
    }

    private void renderTime(DrawContext context, float betaListeningValue, float f13) {
        if (this.timeMillis == 0L) {
            this.timeMillis = System.currentTimeMillis();
        }
        this.renderListeningRenderer(context, betaListeningValue, f13, 1.0f);
    }

    public int getAmountFlag() {
        return this.listeningActive ? this.getListeningFlag() : (int)Math.ceil(this.listeningFlag);
    }

    private SettingComponent getClassForConfigSettingInt(ConfigSetting autoEspBase, int classValue, int classValue2, int classValue3, int classValue4) {
        SettingComponent settingComponent;
        if (autoEspBase instanceof BooleanSetting) {
            BooleanSetting booleanBase = (BooleanSetting)autoEspBase;
            return new SettingComponent(new RenderBeta(booleanBase, classValue, classValue2, classValue3, classValue4), classValue4);
        }
        if (autoEspBase instanceof ButtonBase) {
            ButtonBase buttonBase = (ButtonBase)autoEspBase;
            return new SettingComponent(new RendererPress(buttonBase, classValue, classValue2, classValue3, classValue4), classValue4);
        }
        if (autoEspBase instanceof IntegerSetting) {
            IntegerSetting integerHelper = (IntegerSetting)autoEspBase;
            return new SettingComponent(new IntegerFlag(integerHelper, classValue, classValue2, classValue3, classValue4), classValue4);
        }
        if (autoEspBase instanceof DoubleSetting) {
            DoubleSetting doubleHelper = (DoubleSetting)autoEspBase;
            return new SettingComponent(new FlagHandle(doubleHelper, classValue, classValue2, classValue3, classValue4), classValue4);
        }
        if (autoEspBase instanceof RangeSetting) {
            RangeSetting minmax2 = (RangeSetting)autoEspBase;
            return new SettingComponent(new MinmaxHandle(minmax2, classValue, classValue2, classValue3, classValue4), classValue4);
        }
        if (autoEspBase instanceof EnumSetting) {
            EnumSetting enumHelper = (EnumSetting)autoEspBase;
            return new SettingComponent(new ScissorDisable(enumHelper, classValue, classValue2, classValue3, classValue4), classValue4);
        }
        if (autoEspBase instanceof StringBase) {
            StringBase stringBase = (StringBase)autoEspBase;
            return new SettingComponent(new MaxRenderer(stringBase, classValue, classValue2, classValue3, classValue4), classValue4);
        }
        if (autoEspBase instanceof ColorSetting) {
            ColorSetting colorBase = (ColorSetting)autoEspBase;
            return new SettingComponent(new ScissorMax(colorBase, classValue, classValue2, classValue3, classValue4), classValue4);
        }
        if (autoEspBase instanceof ItemList) {
            ItemList itemList = (ItemList)autoEspBase;
            return new SettingComponent(new SearchEdit(itemList, classValue, classValue2, classValue3, classValue4), classValue4);
        }
        if (autoEspBase instanceof FriendListBase) {
            FriendListBase friendListBase = (FriendListBase)autoEspBase;
            return new SettingComponent(new PlayersClear(friendListBase, classValue, classValue2, classValue3, classValue4), classValue4);
        }
        if (autoEspBase instanceof ConfigListSetting) {
            ConfigListSetting configListBase = (ConfigListSetting)autoEspBase;
            return new SettingComponent(new ConfigBrowserPanel(configListBase, classValue, classValue2, classValue3, classValue4), classValue4);
        }
        if (autoEspBase instanceof RadioSetting) {
            RadioSetting radioBase = (RadioSetting)autoEspBase;
            return new SettingComponent(new RadioCom(radioBase, classValue, classValue2, classValue3, classValue4), classValue4);
        }
        if (autoEspBase instanceof PaletteBase) {
            PaletteBase paletteBase = (PaletteBase)autoEspBase;
            return new SettingComponent(new ThemeWhole(paletteBase, classValue, classValue2, classValue3, classValue4), classValue4);
        }
        if (autoEspBase instanceof KeybindSetting) {
            KeybindSetting keybindBase = (KeybindSetting)autoEspBase;
            settingComponent = new SettingComponent(new ListeningGlfw(keybindBase, classValue, classValue2, classValue3, classValue4, this), classValue4);
        } else {
            settingComponent = null;
        }
        return settingComponent;
    }

    public boolean isKeybindBindActive() {
        return this.keybindBindActive;
    }

    private void handle(double betaListeningLimit, double mouseY) {
        int[] scaledRenderer = this.getScaledRenderer();
        if (betaListeningLimit >= (double)scaledRenderer[4] && betaListeningLimit <= (double)(scaledRenderer[4] + scaledRenderer[6]) && mouseY >= (double)scaledRenderer[5] && mouseY <= (double)(scaledRenderer[5] + scaledRenderer[7])) {
            this.updateListeningBind();
        } else if (betaListeningLimit >= (double)scaledRenderer[8] && betaListeningLimit <= (double)(scaledRenderer[8] + scaledRenderer[10]) && mouseY >= (double)scaledRenderer[9] && mouseY <= (double)(scaledRenderer[9] + scaledRenderer[11])) {
            this.update3();
        } else if (betaListeningLimit >= (double)scaledRenderer[12] && betaListeningLimit <= (double)(scaledRenderer[12] + scaledRenderer[14]) && mouseY >= (double)scaledRenderer[13] && mouseY <= (double)(scaledRenderer[13] + scaledRenderer[15])) {
            this.update();
        } else if (betaListeningLimit < (double)scaledRenderer[0] || betaListeningLimit > (double)(scaledRenderer[0] + scaledRenderer[2]) || mouseY < (double)scaledRenderer[1] || mouseY > (double)(scaledRenderer[1] + scaledRenderer[3])) {
            this.update();
        }
    }

    private void renderBindListening(DrawContext context, int bindListeningValue) {
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        int bindKeybindValueOffset = this.bindKeybindValue + 8;
        int round = Math.round((float)bindListeningValue + fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() + 1.0f);
        String bindListeningText = "KeyBind: ";
        float bindListeningValue3 = fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(bindListeningText);
        boolean bindListeningFlag = this.isFlagNext();
        this.bindAmount = MatrixIdentifierUtils.getAmount(this.bindAmount, this.listeningBindFlag ? 1.0 : 0.0, 17.0, MatrixClearUtils.getAmount());
        if (this.bindAmount < 5.0E-4) {
            this.bindAmount = 0.0;
        }
        if (this.bindAmount > 0.9995) {
            this.bindAmount = 1.0;
        }
        float bindListeningLimit = (float)BetaListening.getAmountForDouble(this.bindAmount);
        float bindListeningValue4 = fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() + 1.0f;
        float bindListeningFactor = Math.round(bindListeningValue4 * 0.5f);
        float bindListeningFactor2 = bindListeningFactor * 1.0f;
        float bindListeningValue5 = bindListeningFlag ? bindListeningFactor2 + 8.0f : fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(this.formatText()) + 1.0f;
        float bindListeningValue6 = fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont("Listening...") + 1.0f;
        float bindListeningValue7 = bindListeningValue5 + (bindListeningValue6 - bindListeningValue5) * bindListeningLimit;
        int matrixPeekValue = Math.round((float)bindKeybindValueOffset + bindListeningValue3);
        int configsLikeValue = round + 3;
        MatrixStack matrixStack = MatrixPeekUtilsRender.getMatrixStack();
        float materialFactor = !(bindListeningLimit <= 0.001f) && !(bindListeningLimit >= 0.999f) ? bindListeningValue7 : (float)((int)bindListeningValue7);
        MatrixPeekUtilsRender.renderMatrixPeek(context, matrixPeekValue, configsLikeValue, materialFactor, (int)bindListeningValue4, 3.0f, -15461350);
        fontRenderer.handleForStringFloat(bindListeningText, bindKeybindValueOffset, round, new Color(-7630437));
        if (bindListeningLimit > 0.004f) {
            this.renderListeningRenderer(context, (float)bindKeybindValueOffset + bindListeningValue3, round, bindListeningLimit);
        }
        if (!bindListeningFlag && bindListeningLimit < 0.996f) {
            fontRenderer.handleForStringFloat(this.formatText(), (float)bindKeybindValueOffset + bindListeningValue3, round, BetaListening.getColor(-920587, 1.0f - bindListeningLimit));
        }
        if (bindListeningFlag && bindListeningLimit < 0.996f) {
            float bindListeningFactor3 = 1.0f - 0.45f * bindListeningLimit;
            float peekPositionFactor = bindListeningFactor2 * bindListeningFactor3;
            float bindListeningValue12 = bindListeningFactor * bindListeningFactor3;
            this.handleIdentifier((float)matrixPeekValue + (bindListeningValue5 - peekPositionFactor) / 2.0f, (float)configsLikeValue + ((float)((int)bindListeningValue4) - bindListeningValue12) / 2.0f, peekPositionFactor, bindListeningValue12, 1.0f - bindListeningLimit);
        }
    }

    private int[] getKeybindListeningBindKeybindValue() {
        int keybindListeningValue = this.getAmountKeybindListeningAmount();
        return new int[]{this.bindKeybindValue + 8, keybindListeningValue + 36 + 2, this.listeningKeybindValue - 16, 120};
    }

    public double getAmountFlagListeningActive() {
        return this.listeningActive ? (double)this.getListeningFlag() : this.listeningFlag;
    }

    private void handleKeybindListening(int keybindListeningValue, int keybindBindLimit) {
        if (!CardMatrixUtils.isModernFlag()) {
            float min3 = ConstAmountUtils.getMin(this.listeningSlideOffset);
            float matrixStackLimit = ConstAmountUtils.getMin(ConstAmountUtils.getAmount(this.getAmountNext(), keybindBindLimit) - this.listeningSlideOffset);
            if (!(min3 <= 0.01f) || !(matrixStackLimit <= 0.01f)) {
                int matrixStackValue = TwoDidUtils.getValue(CardMatrixUtils.getValue(CardMatrixUtils.getValue4(), MatrixEspUtils.releaseRightValue, 0.05 * (double)this.clampedMaxProgress));
                float bindKeybindValueOffset = this.bindKeybindValue + 4;
                float keybindListeningValue6 = (float)this.listeningKeybindValue - 8.0f;
                MatrixStackUtilsAmount.handleVertexColor(bindKeybindValueOffset, keybindListeningValue, keybindListeningValue6, 10.0f, matrixStackValue, min3, true);
                MatrixStackUtilsAmount.handleVertexColor(bindKeybindValueOffset, keybindListeningValue + keybindBindLimit - 10, keybindListeningValue6, 10.0f, matrixStackValue, matrixStackLimit, false);
            }
        }
    }

    public String formatSecuritySocial() {
        if (this.next instanceof Friends) {
            return "SOCIAL";
        }
        if (this.next instanceof License) {
            return "SECURITY";
        }
        return !(this.next instanceof Panic) && !(this.next instanceof SelfDestruct) ? "INTERFACE" : "SYSTEM";
    }

    public int getValue5() {
        return 36;
    }

    public boolean isBetaListeningActive() {
        return this.betaListeningActive;
    }

    private Color getReleaseRight(int releaseRightBound) {
        return new Color(MatrixEspUtils.releaseRightValue >> 16 & 0xFF, MatrixEspUtils.releaseRightValue >> 8 & 0xFF, MatrixEspUtils.releaseRightValue & 0xFF, Math.max(0, Math.min(255, releaseRightBound)));
    }

    private String formatTextNext() {
        return "\"" + this.next.getCategory() + "\" is a very blatant module. Using it on a server with an anti-cheat can get you banned instantly, or very fast. Use at your own risk.";
    }

    public void updateKeybindScissorSettingCompone() {
        this.updateListeningGlfw();
        for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
            settingComponent.update();
        }
    }

    private void renderRendererFont(DrawContext context, String rendererFontText, int rendererFontValue, int keybindScissorTotal, int width, boolean rendererFontFlag, boolean rendererFontFlag2) {
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        int rendererFontValue4 = (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown();
        int f13 = keybindScissorTotal + (15 - rendererFontValue4) / 2;
        Color color = new Color(rendererFontFlag2 ? -920587 : -7630437);
        String vertexTextureText = rendererFontFlag ? "-" : "+";
        fontRenderer.handleForStringFloat(vertexTextureText, rendererFontValue, f13, color);
        int rendererFontValue6 = (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(vertexTextureText) + 5;
        fontRenderer.handleForStringFloat(rendererFontText, rendererFontValue + rendererFontValue6, f13, color);
        int matrixPeekValue = rendererFontValue + rendererFontValue6 + (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(rendererFontText) + 8;
        int f2 = keybindScissorTotal + 7;
        if (matrixPeekValue < rendererFontValue + width) {
            MatrixPeekUtilsRender.renderMatrixPeek(context, matrixPeekValue, f2, rendererFontValue + width - matrixPeekValue, MatrixPeekUtilsRender.getAmount(), new Color(255, 255, 255, rendererFontFlag2 ? 52 : 30).getRGB());
        }
    }

    public void handleFlagForDoubleInt(double betaListeningValue, double mouseReleasedValue, int button) {
        if (this.keybindBindActive) {
            this.keybindListeningActive = false;
            Module module = this.next;
            if (module instanceof RotateQuaternionfApi) {
                RotateQuaternionfApi rotateQuaternionfApi = (RotateQuaternionfApi)((Object)module);
                rotateQuaternionfApi.updateQuaternionfRotate();
            }
            for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
                settingComponent.handle(betaListeningValue, mouseReleasedValue, button);
            }
        }
    }

    public void handleKeybindBind(int bindKeybindValue, double keybindBindValue) {
        this.bindKeybindValue = bindKeybindValue;
        this.keybindListeningAmount = BetaListening.getAmount(keybindBindValue);
        this.updateKeybindListening();
    }

    public boolean canFlag(char ch, int betaListeningValue) {
        if (!this.keybindBindActive) {
            return false;
        }
        for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
            if (!settingComponent.isFlag()) continue;
            return settingComponent.canFlag(ch, betaListeningValue);
        }
        if (this.listeningActive) {
            for (SettingComponent settingComponent2 : this.keybindScissorSettingCompone) {
                if (!settingComponent2.canFlag(ch, betaListeningValue)) continue;
                return true;
            }
            return false;
        }
        if (!this.listeningPending) {
            return false;
        }
        for (SettingComponent settingComponent3 : this.keybindScissorSettingCompone) {
            if (!settingComponent3.canFlag(ch, betaListeningValue)) continue;
            return true;
        }
        return false;
    }

    private void updateText() {
        PressOpen openDeal = PressOpen.getOpenDeal(this.next);
        if (openDeal != null) {
            this.keybindScissorSettingCompone.clear();
            this.keybindScissorSettingCompone.add(new SettingComponent(openDeal, 44));
        } else {
            this.keybindScissorSettingCompone.clear();
            String betaListeningText = null;
            for (ConfigSetting autoEspBase : this.next.getSettings()) {
                if (autoEspBase.isHiddenFromList()) continue;
                String text = autoEspBase.getGroupName();
                if (text != null && !text.equals(betaListeningText)) {
                    this.keybindScissorSettingCompone.add(new SettingComponent(new GroupHeaderComponent(text), 15));
                    this.betaListeningBooleanMap.putIfAbsent(text, false);
                    this.betaListeningDoubleMap.putIfAbsent(text, 0.0);
                }
                betaListeningText = text;
                int betaListeningValue = autoEspBase instanceof BooleanSetting ? 20 : (autoEspBase instanceof ButtonBase ? 24 : (autoEspBase instanceof EnumSetting ? 24 : (autoEspBase instanceof StringBase ? 44 : (autoEspBase instanceof ColorSetting ? 24 : (autoEspBase instanceof ItemList ? 32 : (autoEspBase instanceof FriendListBase ? 24 : (autoEspBase instanceof RadioSetting ? 24 : (autoEspBase instanceof KeybindSetting ? 24 : 32))))))));
                SettingComponent classForConfigSettingInt = this.getClassForConfigSettingInt(autoEspBase, 0, 0, 0, betaListeningValue);
                if (classForConfigSettingInt == null) continue;
                classForConfigSettingInt.betaText = text;
                this.keybindScissorSettingCompone.add(classForConfigSettingInt);
            }
        }
    }

    private List<String> getRendererFont(String rendererFontText, int rendererFontValue) {
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        ArrayList<String> arrayList = new ArrayList<String>();
        StringBuilder stringBuilder = new StringBuilder();
        for (String rendererFontText2 : rendererFontText.split(" ")) {
            String kothfontText;
            String string = kothfontText = stringBuilder.length() == 0 ? rendererFontText2 : String.valueOf(stringBuilder) + " " + rendererFontText2;
            if (fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(kothfontText) > (float)rendererFontValue && stringBuilder.length() > 0) {
                arrayList.add(stringBuilder.toString());
                stringBuilder = new StringBuilder(rendererFontText2);
                continue;
            }
            stringBuilder.setLength(0);
            stringBuilder.append(kothfontText);
        }
        if (stringBuilder.length() > 0) {
            arrayList.add(stringBuilder.toString());
        }
        return arrayList;
    }

    private void renderKeybindBind(DrawContext context, int keybindBindValue) {
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        fontRenderer.handleForStringFloat("Keybind", this.bindKeybindValue + ConstAmountUtils.getValue() + 4, fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown(keybindBindValue, 20), new Color(-3947581));
        this.renderListeningRenderer(context, this.bindKeybindValue + ConstAmountUtils.getValue(this.listeningKeybindValue), (float)keybindBindValue + (20.0f - (fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() + 6.0f)) / 2.0f);
    }

    public boolean isFlagKeybindScissorSettingCompone() {
        for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
            if (!settingComponent.isBetaObject()) continue;
            return true;
        }
        return false;
    }

    private boolean canFlag(int betaListeningValue, int betaListeningLimit, int betaListeningValue3, int betaListeningValue4) {
        int betaListeningFactor2 = betaListeningValue - betaListeningValue3;
        int betaListeningFactor3 = betaListeningLimit - betaListeningValue4;
        int betaListeningFactor = 10;
        return betaListeningFactor2 * betaListeningFactor2 + betaListeningFactor3 * betaListeningFactor3 <= betaListeningFactor * betaListeningFactor;
    }

    private boolean isFlag7() {
        return this.next instanceof Friends || this.next instanceof License || this.next instanceof SelfDestruct || this.next instanceof Configs;
    }

    private void updateTimeFlag() {
        this.anywayActive = false;
        this.scaledWindowQuintScissor.handleAmountFlag(0.0);
    }

    private boolean isFlag8() {
        return !this.isFlag7() && !(this.next instanceof ThemeCustomizer) && !(this.next instanceof Configs);
    }

    private void updateTimeFlagAnywayEnableActive() {
        this.anywayEnableActive = false;
        this.anywayEnableQuintScissor.handleAmountFlag(0.0);
        AutoYourUtils.handlePvpCrystal(this.next);
        this.next.setEnabled(true);
    }

    private String formatYouWant() {
        return "Are you sure you want to enable this module?";
    }

    @Override
    public void handleListeningGlfw(ListeningGlfw listeningGlfw) {
        this.listeningBindFlag = false;
        this.timeMillis = 0L;
        this.listeningGlfw = listeningGlfw;
    }

    private void updateAmountMax() {
        this.listeningFadeProgress = 1.0;
        this.listeningFlag = this.rowHeightPx;
        double betaListeningValue = ConstAmountUtils.getMaxInt(this.rowHeightPx);
        double amountNext = this.getAmountNext();
        this.maxBetaListeningBound = ConstAmountUtils.getAmountForDouble(this.maxBetaListeningBound, amountNext, betaListeningValue);
        this.listeningSlideOffset = MatrixIdentifierUtils.getAmount(this.listeningSlideOffset, this.maxBetaListeningBound, 18.0, MatrixClearUtils.getAmount());
        if (Math.abs(this.listeningSlideOffset - this.maxBetaListeningBound) < 0.05) {
            this.listeningSlideOffset = this.maxBetaListeningBound;
        }
        this.listeningSlideOffset = ConstAmountUtils.getAmountForDouble(this.listeningSlideOffset, amountNext, betaListeningValue);
        this.updateKeybindListening();
    }

    private String formatTime() {
        if (this.timeMillis == 0L) {
            this.timeMillis = System.currentTimeMillis();
        }
        return "Listening" + ".".repeat((int)((System.currentTimeMillis() - this.timeMillis) / 400L % 4L));
    }

    private void renderKeybindScissor(DrawContext context, int keybindScissorValue, int mouseY, int rendererFontValue, int keybindScissorTotal, int width) {
        int index = 0;
        while (index < this.keybindScissorSettingCompone.size()) {
            SettingComponent settingComponent = this.keybindScissorSettingCompone.get(index);
            Object object = settingComponent.betaObject;
            if (object instanceof GroupHeaderComponent) {
                int index2;
                GroupHeaderComponent groupHeaderComponent = (GroupHeaderComponent)object;
                double keybindScissorFactor = this.getAmount(groupHeaderComponent.keybindScissorText);
                groupHeaderComponent.handle(rendererFontValue, keybindScissorTotal, width);
                this.renderRendererFont(context, groupHeaderComponent.keybindScissorText, rendererFontValue, keybindScissorTotal, width, this.betaListeningBooleanMap.getOrDefault(groupHeaderComponent.keybindScissorText, false), groupHeaderComponent.canFlag(keybindScissorValue, mouseY));
                keybindScissorTotal += 15;
                int keybindScissorTotal2 = 0;
                for (index2 = index + 1; index2 < this.keybindScissorSettingCompone.size() && groupHeaderComponent.keybindScissorText.equals(this.keybindScissorSettingCompone.get((int)index2).betaText); ++index2) {
                    keybindScissorTotal2 += this.keybindScissorSettingCompone.get((int)index2).componentHeight;
                }
                int keybindScissorLimit = (int)Math.round((double)keybindScissorTotal2 * keybindScissorFactor);
                if (keybindScissorLimit > 1) {
                    context.enableScissor(this.bindKeybindValue, keybindScissorTotal, this.bindKeybindValue + this.listeningKeybindValue, keybindScissorTotal + keybindScissorLimit);
                    int my2 = keybindScissorTotal;
                    for (int i = index + 1; i < index2; ++i) {
                        SettingComponent settingComponent2 = this.keybindScissorSettingCompone.get(i);
                        settingComponent2.handle(rendererFontValue, my2, width);
                        settingComponent2.renderBetaText(context, keybindScissorValue, mouseY);
                        my2 += settingComponent2.componentHeight;
                    }
                    context.disableScissor();
                }
                keybindScissorTotal += keybindScissorLimit;
                index = index2;
                continue;
            }
            settingComponent.handle(rendererFontValue, keybindScissorTotal, width);
            settingComponent.renderBetaText(context, keybindScissorValue, mouseY);
            keybindScissorTotal += settingComponent.getBetaText();
            ++index;
        }
    }

    public void handleTimeFlag(String betaListeningText) {
        this.betaListeningActive = true;
        this.listeningActive = false;
        this.betaListeningText = betaListeningText == null ? "" : betaListeningText;
        this.listeningPending = true;
        this.fadeAnimation.handleAmountFlag(1.0);
        this.fadeAnimation.handleAmountTime(1.0);
        this.listeningFadeProgress = 1.0;
        if (this.timeMax == null) {
            this.timeMax = new MatrixStackUtilsAmount.Swap();
        }
        this.updateKeybindListening();
    }

    private void renderRendererFont(DrawContext context, int rendererFontValue, int blatantCautionLimit, int betaListeningLimit) {
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        this.renderBlatantCaution(context, this.bindKeybindValue + 8, (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(this.next.getCategory()), rendererFontValue + (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() / 2 + 3, blatantCautionLimit, betaListeningLimit);
    }

    public float getAmountFloat() {
        return (float)(this.keybindListeningAmount - Math.floor(this.keybindListeningAmount));
    }

    public void handleListeningGlfwForInt(int listeningGlfwValue) {
        if (this.listeningGlfw != null) {
            ListeningGlfw listeningGlfw = this.listeningGlfw;
            this.listeningGlfw = null;
            listeningGlfw.handle(listeningGlfwValue);
        } else {
            this.next.setBindKey(PageRaltUtils.getValueForInt(listeningGlfwValue));
            this.listeningBindFlag = false;
            this.timeMillis = 0L;
            this.handle(this.next.getBindKey());
        }
    }

    private static String formatGlfw(int glfwValue) {
        String formatNone = PageRaltUtils.formatNone(glfwValue);
        if (formatNone != null) {
            return formatNone;
        }
        String glfwGetKeyName = GLFW.glfwGetKeyName((int)glfwValue, (int)0);
        return glfwGetKeyName != null ? glfwGetKeyName.toUpperCase() : PageRaltUtils.formatText(glfwValue);
    }

    private void handleMaxAmountForDouble(double betaListeningValue) {
        double maxInt;
        int betaListeningValue2 = this.getAmountKeybindListeningAmount() + 62;
        int constFactor = ConstAmountUtils.getMax(this.rowHeightPx);
        double amountNext = this.getAmountNext();
        int betaListeningValue6 = ConstAmountUtils.getValue(amountNext, maxInt = (double)ConstAmountUtils.getMaxInt(this.rowHeightPx), constFactor);
        if (betaListeningValue6 <= 0) {
            this.keybindListeningActive = false;
        } else {
            this.listeningSlideOffset = this.maxBetaListeningBound = ConstAmountUtils.getAmount(betaListeningValue - this.betaListeningAmount, betaListeningValue2, constFactor, betaListeningValue6, ConstAmountUtils.getAmount(amountNext, maxInt));
            this.nanoTimeKeybind = System.nanoTime();
        }
    }

    private void updateTimeFlagAnywayActive() {
        this.anywayActive = true;
        this.scaledWindowQuintScissor.handleAmountTime(1.0);
    }

    private void updateAnywayEnable() {
        this.anywayEnableActive = true;
        this.anywayEnableFlag = false;
        this.anywayEnableSpring.springPosition = 0.0;
        this.anywayEnableSpring.anywayEnableCount = 0.0;
        this.anywayEnableQuintScissor.handleAmountTime(1.0);
    }

    private boolean canKeybindListeningForDouble(double keybindListeningLimit, double keybindListeningLimit2) {
        int keybindValue = this.getAmountKeybindListeningAmount() + 62;
        int keybindListeningValue = ConstAmountUtils.getMax(this.rowHeightPx);
        double amountNext = this.getAmountNext();
        double maxInt = ConstAmountUtils.getMaxInt(this.rowHeightPx);
        int keybindListeningLimit4 = ConstAmountUtils.getValue(amountNext, maxInt, keybindListeningValue);
        int keybindListeningValue4 = this.bindKeybindValue + ConstAmountUtils.getValueInt(this.listeningKeybindValue);
        if (!(keybindListeningLimit4 <= 0 || keybindListeningLimit < (double)(keybindListeningValue4 - 2) || keybindListeningLimit > (double)(keybindListeningValue4 + 2 + 3) || keybindListeningLimit2 < (double)keybindValue || keybindListeningLimit2 > (double)(keybindValue + keybindListeningValue))) {
            float keybindListeningValue5 = ConstAmountUtils.getAmount(amountNext, maxInt, this.listeningSlideOffset, keybindValue, keybindListeningValue);
            this.betaListeningAmount = keybindListeningLimit2 >= (double)keybindListeningValue5 && keybindListeningLimit2 <= (double)(keybindListeningValue5 + (float)keybindListeningLimit4) ? keybindListeningLimit2 - (double)keybindListeningValue5 : (double)keybindListeningLimit4 / 2.0;
            this.keybindListeningActive = true;
            this.handleMaxAmountForDouble(keybindListeningLimit2);
            return true;
        }
        return false;
    }

    public long getNanoTimeNano() {
        return this.nanoTimeNano;
    }

    @Override
    public boolean canGlfwListening(ListeningGlfw listeningGlfw) {
        return this.listeningGlfw == listeningGlfw;
    }

    public static double getAmount(double betaListeningFactor) {
        double betaListeningFactor2 = 1.0 / (double)KothRoundedUtils.getFramebufferHeight();
        return Math.rint(betaListeningFactor * betaListeningFactor2) / betaListeningFactor2;
    }

    public void handleFlagTimeForFlag(boolean flag) {
        this.keybindBindActive = flag;
        if (!flag) {
            if (this.anywayEnableActive) {
                this.anywayEnableActive = false;
                this.anywayEnableQuintScissor.handleAmountFlag(0.0);
            }
            if (this.anywayActive) {
                this.anywayActive = false;
                this.scaledWindowQuintScissor.handleAmountFlag(0.0);
            }
        }
    }

    public BetaListening(int bindKeybindValue, int amount, int listeningKeybindValue, Module next) {
        this.betaListeningStringList = new ArrayList<String>();
        this.scaledWindowQuintScissor = new QuintScissor(QuintBounceType.CUBIC_OUT, 160, 0.0);
        this.keybindScissorSettingCompone = new ArrayList<SettingComponent>();
        this.betaListeningBooleanMap = new HashMap<String, Boolean>();
        this.betaListeningDoubleMap = new HashMap<String, Double>();
        this.bindKeybindValue = bindKeybindValue;
        this.listeningKeybindValue = listeningKeybindValue;
        this.next = next;
        this.fadeAnimation = new QuintScissor(QuintBounceType.CUBIC_OUT, 250, 0.0);
        this.keybindBindQuintScissor = new QuintScissor(QuintBounceType.SINE_IN_OUT, 260, next.isEnabled() ? 1.0 : 0.0);
        this.keybindQuintScissor = new QuintScissor(QuintBounceType.CUBIC_OUT, 100, 0.0);
        this.keybindListeningAmount = amount;
        this.updateText();
        this.updateKeybindListening();
        this.keybindSpring = new MatrixIdentifierUtils.Spring(next.isEnabled() ? 1.0 : 0.0);
    }

    private double getAmount(String betaListeningText) {
        if (betaListeningText == null) {
            return 1.0;
        }
        Double double2 = this.betaListeningDoubleMap.get(betaListeningText);
        return double2 == null ? 1.0 : double2;
    }

    private boolean canKeybindBind(double keybindBindLimit, double betaListeningLimit, int keybindBindValue) {
        boolean keybindBind;
        boolean bl = keybindBind = keybindBindLimit >= (double)this.bindKeybindValue && keybindBindLimit <= (double)(this.bindKeybindValue + this.listeningKeybindValue) && betaListeningLimit >= (double)this.getAmountKeybindListeningAmount() && betaListeningLimit <= (double)(this.getAmountKeybindListeningAmount() + this.rowHeightPx);
        if (keybindBindValue == 0 && this.canKeybindListeningForDouble(keybindBindLimit, betaListeningLimit)) {
            return true;
        }
        if (this.canKeybindListening(keybindBindLimit, betaListeningLimit)) {
            this.updateLockedModule();
            return true;
        }
        if (!this.canFlag(betaListeningLimit)) {
            return keybindBind;
        }
        if (this.canKeybindBindForDouble(keybindBindLimit, betaListeningLimit)) {
            this.listeningBindFlag = true;
            this.timeMillis = System.currentTimeMillis();
            return true;
        }
        if (this.canFlag(keybindBindLimit, betaListeningLimit)) {
            this.resetProgress = 1.0;
            this.next.syncSettingHandlers();
            return true;
        }
        for (SettingComponent settingComponent : this.keybindScissorSettingCompone) {
            if (!settingComponent.canBetaListening(keybindBindLimit, betaListeningLimit, keybindBindValue)) continue;
            return true;
        }
        return keybindBind;
    }

    public void updateListeningGlfw() {
        this.listeningBindFlag = false;
        this.timeMillis = 0L;
        this.listeningGlfw = null;
    }

    private void updateTimeFlag4() {
        this.anywayEnableActive = false;
        this.anywayEnableQuintScissor.handleAmountFlag(0.0);
    }

    private boolean canBindKeybind(double bindKeybindLimit, double mouseY) {
        VertexTextureFont fontRenderer = KothEngine.fontRenderer();
        int bindKeybindValue = this.getAmountKeybindListeningAmount();
        int round = Math.round((float)(bindKeybindValue + 8 - 4) + fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() + 1.0f);
        float bindKeybindValue3 = fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() + 1.0f;
        float bindKeybindValue4 = this.isFlagNext() ? (float)Math.round(bindKeybindValue3 * 0.5f) * 1.0f + 8.0f : fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(this.formatText()) + 1.0f;
        int max3 = Math.max(this.bindKeybindValue + 8 + (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont("KeyBind: None"), Math.round((float)(this.bindKeybindValue + 8) + fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont("KeyBind: ")) + (int)bindKeybindValue4);
        return bindKeybindLimit >= (double)(this.bindKeybindValue + 8) && bindKeybindLimit <= (double)max3 && mouseY >= (double)round && mouseY <= (double)(round + 3 + (int)bindKeybindValue3);
    }

    private static double getAmountForDouble(double betaListeningFactor) {
        betaListeningFactor = Math.max(0.0, Math.min(1.0, betaListeningFactor));
        return betaListeningFactor * betaListeningFactor * (3.0 - 2.0 * betaListeningFactor);
    }

    private void handleBeta(VertexTextureFont vertexTextureFont, float betaTotal, float betaValue, double betaValue2) {
        Color color = BetaListening.getColor(-1535700, (float)betaValue2);
        for (int i = 0; i < BETA.length(); ++i) {
            String valueOf = String.valueOf(BETA.charAt(i));
            vertexTextureFont.handle(valueOf, betaTotal, betaValue, color);
            betaTotal += vertexTextureFont.getAbcdefghijklmnopqrstuvwxyzKothfont(valueOf) + 1.0f;
        }
    }

    public void handleTextAmount(String betaListeningText, int value) {
        String string = this.displayText = betaListeningText == null ? "" : betaListeningText;
        if (value != this.targetTextColor) {
            this.keybindBindValue = this.currentTextColor;
            this.targetTextColor = value;
            this.keybindBindAmount = 0.0;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public void renderKeybindBind(DrawContext context, int keybindBindValue, int betaListeningLimit, float modulesClearValue) {
        if (this.keybindBindActive) {
            this.blatantCautionText = null;
            if (this.betaListeningActive) {
                this.renderKeybindBind(context, keybindBindValue, betaListeningLimit);
            } else if (this.listeningActive) {
                int amountKeybindListeningAmount;
                this.listeningPending = true;
                int keybindBindTotal = amountKeybindListeningAmount = this.getAmountKeybindListeningAmount();
                int value3 = this.getValue3();
                if (this.listeningText != null) {
                    this.renderListeningText(context, this.bindKeybindValue + value3, amountKeybindListeningAmount, this.listeningKeybindValue - value3 * 2);
                    keybindBindTotal = amountKeybindListeningAmount + 22;
                }
                if (!this.isFlag7()) {
                    KothEngine.fontRenderer().handleForStringFloat(this.next.getCategory(), this.bindKeybindValue + 6, keybindBindTotal, new Color(-920587));
                    keybindBindTotal += 18;
                    if (this.isFlag8()) {
                        this.renderBindKeybind(context, keybindBindTotal);
                        keybindBindTotal += 20;
                    } else {
                        keybindBindTotal += 4;
                    }
                }
                this.renderKeybindScissor(context, keybindBindValue, betaListeningLimit, this.bindKeybindValue + value3, keybindBindTotal, this.listeningKeybindValue - value3 * 2);
            } else {
                double keybindBindValue8;
                boolean flag;
                double listeningFadeProgress11 = this.listeningFadeProgress;
                int vectorTransformValue = this.getAmountKeybindListeningAmount();
                int listeningFlag = this.getListeningFlag();
                float hashRegistryValue = (float)this.listeningFlag;
                double matrixIdentifierFactor = MatrixClearUtils.getAmount();
                boolean bl = flag = !this.listeningActive && !this.listeningPending && this.canKeybindBind(keybindBindValue, betaListeningLimit);
                if (flag && !this.wasHovered) {
                    ClientSounds.updateScrollHover();
                }
                this.wasHovered = flag;
                this.bindPillProgress = MatrixIdentifierUtils.getAmount(this.bindPillProgress, flag ? 1.0 : 0.0, flag ? 16.0 : 11.0, matrixIdentifierFactor);
                this.listeningAmount = MatrixIdentifierUtils.getAmount(this.listeningAmount, 0.0, 10.0, matrixIdentifierFactor);
                if (this.bindPillProgress < 5.0E-4) {
                    this.bindPillProgress = 0.0;
                }
                if (this.listeningAmount < 5.0E-4) {
                    this.listeningAmount = 0.0;
                }
                double d = keybindBindValue8 = this.next.isEnabled() ? 1.0 : 0.0;
                if (Math.abs(this.keybindBindQuintScissor.getTargetAmount() - keybindBindValue8) > 0.001) {
                    this.keybindBindQuintScissor.handleAmountTime(keybindBindValue8);
                }
                double releaseRightLimit = this.keybindBindQuintScissor.getAmount();
                boolean keybindBindFlag = listeningFadeProgress11 > 0.001 && !this.next.getSettings().isEmpty();
                boolean contains = AutoYourUtils.isContainsForIlIllIiIll(this.next);
                if (!((float)vectorTransformValue + hashRegistryValue < (float)texturesIconsValue) && vectorTransformValue <= texturesIconsValue4TexturesI) {
                    if (keybindBindFlag) {
                        RenderMatrixUtilsRelease.renderForDrawContextFloat(context, this.bindKeybindValue, vectorTransformValue, this.listeningKeybindValue, hashRegistryValue, 7.0f, releaseRightLimit, this.bindPillProgress, this.listeningAmount);
                    } else {
                        RenderMatrixUtilsRelease.render(context, this.bindKeybindValue, vectorTransformValue, this.listeningKeybindValue, hashRegistryValue, 7.0f, releaseRightLimit, this.bindPillProgress, this.listeningAmount);
                    }
                    int bindListeningValue = vectorTransformValue + 8 - 4;
                    int keybindBindValue11 = contains ? CardMatrixUtils.getReleaseRight() : -920587;
                    KothEngine.fontRenderer().handleForStringFloat(this.next.getCategory(), this.bindKeybindValue + 8, bindListeningValue, new Color(keybindBindValue11, true));
                    this.renderBindListening(context, bindListeningValue);
                    this.render(context, vectorTransformValue, keybindBindValue, betaListeningLimit);
                    this.renderRendererFont(context, bindListeningValue, keybindBindValue, betaListeningLimit);
                    if (keybindBindFlag) {
                        RenderMatrixUtilsRelease.renderForDrawContextInt(context, this.bindKeybindValue + 8, vectorTransformValue + 36 - 2, this.listeningKeybindValue - 16, Math.min(1.0, listeningFadeProgress11 * 2.0));
                        int keybindBindValue12 = vectorTransformValue + 36;
                        int keybindBindLimit = (int)Math.floor(hashRegistryValue) - 36;
                        if (keybindBindLimit > 0) {
                            Module module = this.next;
                            if (module instanceof RotateQuaternionfApi) {
                                RotateQuaternionfApi rotateQuaternionfApi = (RotateQuaternionfApi)((Object)module);
                                if (listeningFadeProgress11 > 0.9) {
                                    int[] keybindListening = this.getKeybindListeningBindKeybindValue();
                                    rotateQuaternionfApi.renderQuaternionfRotate(context, keybindListening[0], keybindListening[1], keybindListening[2], keybindListening[3]);
                                }
                            }
                            context.enableScissor(this.bindKeybindValue, keybindBindValue12, this.bindKeybindValue + this.listeningKeybindValue, keybindBindValue12 + keybindBindLimit);
                            float y = (float)((1.0 - listeningFadeProgress11) * -5.0);
                            MatrixStack matrixStack = MatrixPeekUtilsRender.getMatrixStack();
                            matrixStack.push();
                            matrixStack.translate(0.0f, y, 0.0f);
                            context.getMatrices().pushMatrix();
                            context.getMatrices().translate(0.0f, y);
                            try {
                                this.renderKeybindScissor(context, keybindBindValue, betaListeningLimit, this.bindKeybindValue + 8, vectorTransformValue + 36 + this.getValueInt(), this.listeningKeybindValue - 16);
                                this.renderAmountReset(context, keybindBindValue, betaListeningLimit, vectorTransformValue + listeningFlag - 6 - 11);
                            } finally {
                                context.getMatrices().popMatrix();
                                matrixStack.pop();
                                context.disableScissor();
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean canFlag(double betaListeningLimit) {
        int betaListeningValue = this.getAmountKeybindListeningAmount() + 58;
        return betaListeningLimit >= (double)betaListeningValue && betaListeningLimit < (double)(betaListeningValue + ConstAmountUtils.getMaxInt(this.rowHeightPx));
    }

    private class SettingComponent {
        private String betaText;
        private final int componentHeight;
        private final Object betaObject;

        boolean canFlag(char ch, int settingComponentValue) {
            boolean bl;
            Object object = this.betaObject;
            if (object instanceof MaxRenderer) {
                MaxRenderer maxRenderer = (MaxRenderer)object;
                return maxRenderer.canMaxTime(ch, settingComponentValue);
            }
            object = this.betaObject;
            if (object instanceof ScissorMax) {
                ScissorMax scissorMax = (ScissorMax)object;
                return scissorMax.canFlag(ch, settingComponentValue);
            }
            object = this.betaObject;
            if (object instanceof SearchEdit) {
                SearchEdit searchEdit = (SearchEdit)object;
                return searchEdit.canAppendFocus(ch, settingComponentValue);
            }
            object = this.betaObject;
            if (object instanceof PlayersClear) {
                PlayersClear playersClear = (PlayersClear)object;
                return playersClear.canIconsAppend(ch, settingComponentValue);
            }
            Object object2 = this.betaObject;
            if (object2 instanceof ConfigBrowserPanel) {
                ConfigBrowserPanel configShare = (ConfigBrowserPanel)object2;
                bl = configShare.onCharTyped(ch, settingComponentValue);
            } else {
                bl = false;
            }
            return bl;
        }

        boolean isFlag() {
            boolean bl;
            Object object = this.betaObject;
            if (object instanceof SearchEdit) {
                SearchEdit searchEdit = (SearchEdit)object;
                return searchEdit.isClusterOpen();
            }
            object = this.betaObject;
            if (object instanceof PlayersClear) {
                PlayersClear playersClear = (PlayersClear)object;
                return playersClear.isFlashCopied();
            }
            Object object2 = this.betaObject;
            if (object2 instanceof ConfigBrowserPanel) {
                ConfigBrowserPanel configShare = (ConfigBrowserPanel)object2;
                bl = configShare.isOverlayOpen();
            } else {
                bl = false;
            }
            return bl;
        }

        void handle(double settingComponentValue, double mouseReleasedValue, int button) {
            Object object = this.betaObject;
            if (object instanceof IntegerFlag) {
                IntegerFlag integerFlag = (IntegerFlag)object;
                integerFlag.handleFlag(settingComponentValue, mouseReleasedValue, button);
            } else {
                object = this.betaObject;
                if (object instanceof FlagHandle) {
                    FlagHandle flagHandle = (FlagHandle)object;
                    flagHandle.handleFlag(settingComponentValue, mouseReleasedValue, button);
                } else {
                    object = this.betaObject;
                    if (object instanceof MinmaxHandle) {
                        MinmaxHandle minmaxHandle = (MinmaxHandle)object;
                        minmaxHandle.handleFlag(settingComponentValue, mouseReleasedValue, button);
                    } else {
                        object = this.betaObject;
                        if (object instanceof ScissorMax) {
                            ScissorMax scissorMax = (ScissorMax)object;
                            scissorMax.handleFlagForDoubleInt(settingComponentValue, mouseReleasedValue, button);
                        } else {
                            object = this.betaObject;
                            if (object instanceof SearchEdit) {
                                SearchEdit searchEdit = (SearchEdit)object;
                                searchEdit.handleAmountFlag(settingComponentValue, mouseReleasedValue, button);
                            } else {
                                object = this.betaObject;
                                if (object instanceof PlayersClear) {
                                    PlayersClear playersClear = (PlayersClear)object;
                                    playersClear.handleThumbHint(settingComponentValue, mouseReleasedValue, button);
                                } else {
                                    object = this.betaObject;
                                    if (object instanceof ConfigBrowserPanel) {
                                        ConfigBrowserPanel configShare = (ConfigBrowserPanel)object;
                                        configShare.onMouseReleased(settingComponentValue, mouseReleasedValue, button);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        boolean canBetaListening(double betaListeningValue, double mouseY, int button) {
            boolean bl;
            Object object = this.betaObject;
            if (object instanceof PressOpen) {
                PressOpen pressOpen = (PressOpen)object;
                return pressOpen.canMatrixStack(betaListeningValue, mouseY, button);
            }
            object = this.betaObject;
            if (object instanceof GroupHeaderComponent) {
                GroupHeaderComponent groupHeaderComponent = (GroupHeaderComponent)object;
                if (groupHeaderComponent.canFlag(betaListeningValue, mouseY)) {
                    BetaListening.this.betaListeningBooleanMap.put(groupHeaderComponent.keybindScissorText, BetaListening.this.betaListeningBooleanMap.getOrDefault(groupHeaderComponent.keybindScissorText, false) == false);
                    return true;
                }
                return false;
            }
            if (this.betaText != null && BetaListening.this.getAmount(this.betaText) < 0.5) {
                return false;
            }
            object = this.betaObject;
            if (object instanceof RenderBeta) {
                RenderBeta renderBeta = (RenderBeta)object;
                return renderBeta.canFlag(betaListeningValue, mouseY, button);
            }
            object = this.betaObject;
            if (object instanceof RendererPress) {
                RendererPress rendererPress = (RendererPress)object;
                return rendererPress.canTime(betaListeningValue, mouseY, button);
            }
            object = this.betaObject;
            if (object instanceof IntegerFlag) {
                IntegerFlag integerFlag = (IntegerFlag)object;
                return integerFlag.canFlag(betaListeningValue, mouseY, button);
            }
            object = this.betaObject;
            if (object instanceof FlagHandle) {
                FlagHandle flagHandle = (FlagHandle)object;
                return flagHandle.canFlag(betaListeningValue, mouseY, button);
            }
            object = this.betaObject;
            if (object instanceof MinmaxHandle) {
                MinmaxHandle minmaxHandle = (MinmaxHandle)object;
                return minmaxHandle.canMinmaxFlag(betaListeningValue, mouseY, button);
            }
            object = this.betaObject;
            if (object instanceof ScissorDisable) {
                ScissorDisable scissorDisable = (ScissorDisable)object;
                return scissorDisable.canAmount(betaListeningValue, mouseY, button);
            }
            object = this.betaObject;
            if (object instanceof MaxRenderer) {
                MaxRenderer maxRenderer = (MaxRenderer)object;
                return maxRenderer.canRendererFont(betaListeningValue, mouseY, button);
            }
            object = this.betaObject;
            if (object instanceof ScissorMax) {
                ScissorMax scissorMax = (ScissorMax)object;
                return scissorMax.canFlagTime(betaListeningValue, mouseY, button);
            }
            object = this.betaObject;
            if (object instanceof SearchEdit) {
                SearchEdit searchEdit = (SearchEdit)object;
                return searchEdit.canOpenCluster(betaListeningValue, mouseY, button);
            }
            object = this.betaObject;
            if (object instanceof PlayersClear) {
                PlayersClear playersClear = (PlayersClear)object;
                return playersClear.canIconsClear(betaListeningValue, mouseY, button);
            }
            object = this.betaObject;
            if (object instanceof ConfigBrowserPanel) {
                ConfigBrowserPanel configShare = (ConfigBrowserPanel)object;
                return configShare.onMouseClicked(betaListeningValue, mouseY, button);
            }
            object = this.betaObject;
            if (object instanceof ThemeWhole) {
                ThemeWhole themeWhole = (ThemeWhole)object;
                return themeWhole.canTheme(betaListeningValue, mouseY, button);
            }
            object = this.betaObject;
            if (object instanceof RadioCom) {
                RadioCom radioCom = (RadioCom)object;
                return radioCom.canFlag(betaListeningValue, mouseY, button);
            }
            Object object2 = this.betaObject;
            if (object2 instanceof ListeningGlfw) {
                ListeningGlfw listeningGlfw = (ListeningGlfw)object2;
                bl = listeningGlfw.canApi(betaListeningValue, mouseY, button);
            } else {
                bl = false;
            }
            return bl;
        }

        void handleForDoubleInt(double settingComponentValue, double minmaxValue, int button) {
            Object object = this.betaObject;
            if (object instanceof IntegerFlag) {
                IntegerFlag integerFlag = (IntegerFlag)object;
                integerFlag.handleFlagForDoubleInt(settingComponentValue, minmaxValue, button);
            } else {
                object = this.betaObject;
                if (object instanceof FlagHandle) {
                    FlagHandle flagHandle = (FlagHandle)object;
                    flagHandle.handleFlagForDoubleInt(settingComponentValue, minmaxValue, button);
                } else {
                    object = this.betaObject;
                    if (object instanceof MinmaxHandle) {
                        MinmaxHandle minmaxHandle = (MinmaxHandle)object;
                        minmaxHandle.handleMinmaxFlag(settingComponentValue, minmaxValue, button);
                    } else {
                        object = this.betaObject;
                        if (object instanceof ScissorMax) {
                            ScissorMax scissorMax = (ScissorMax)object;
                            scissorMax.handleFlag(settingComponentValue, minmaxValue, button);
                        } else {
                            object = this.betaObject;
                            if (object instanceof SearchEdit) {
                                SearchEdit searchEdit = (SearchEdit)object;
                                searchEdit.handleAmountThumb(settingComponentValue, minmaxValue, button);
                            } else {
                                object = this.betaObject;
                                if (object instanceof PlayersClear) {
                                    PlayersClear playersClear = (PlayersClear)object;
                                    playersClear.handleThumbAmount(settingComponentValue, minmaxValue, button);
                                } else {
                                    object = this.betaObject;
                                    if (object instanceof ConfigBrowserPanel) {
                                        ConfigBrowserPanel configShare = (ConfigBrowserPanel)object;
                                        configShare.onMouseDragged(settingComponentValue, minmaxValue, button);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        boolean canFlag(double settingComponentValue, double heightAmount, double keybindBindValue) {
            boolean bl;
            Object object = this.betaObject;
            if (object instanceof SearchEdit) {
                SearchEdit searchEdit = (SearchEdit)object;
                return searchEdit.canAmountCluster(settingComponentValue, heightAmount, keybindBindValue);
            }
            object = this.betaObject;
            if (object instanceof PlayersClear) {
                PlayersClear playersClear = (PlayersClear)object;
                return playersClear.canBarAdded(settingComponentValue, heightAmount, keybindBindValue);
            }
            Object object2 = this.betaObject;
            if (object2 instanceof ConfigBrowserPanel) {
                ConfigBrowserPanel configShare = (ConfigBrowserPanel)object2;
                bl = configShare.onMouseScrolled(settingComponentValue, heightAmount, keybindBindValue);
            } else {
                bl = false;
            }
            return bl;
        }

        boolean canFlag(int settingComponentValue, int scancode, int modifiers) {
            boolean bl;
            Object object = this.betaObject;
            if (object instanceof MaxRenderer) {
                MaxRenderer maxRenderer = (MaxRenderer)object;
                return maxRenderer.canMaxTime(settingComponentValue, scancode, modifiers);
            }
            object = this.betaObject;
            if (object instanceof ScissorMax) {
                ScissorMax scissorMax = (ScissorMax)object;
                return scissorMax.canFlag(settingComponentValue, scancode, modifiers);
            }
            object = this.betaObject;
            if (object instanceof SearchEdit) {
                SearchEdit searchEdit = (SearchEdit)object;
                return searchEdit.canAppendFocus(settingComponentValue, scancode, modifiers);
            }
            object = this.betaObject;
            if (object instanceof PlayersClear) {
                PlayersClear playersClear = (PlayersClear)object;
                return playersClear.canAppendIcons(settingComponentValue, scancode, modifiers);
            }
            Object object2 = this.betaObject;
            if (object2 instanceof ConfigBrowserPanel) {
                ConfigBrowserPanel configShare = (ConfigBrowserPanel)object2;
                bl = configShare.onKeyPressed(settingComponentValue, scancode, modifiers);
            } else {
                bl = false;
            }
            return bl;
        }

        void render(DrawContext context) {
            Object object = this.betaObject;
            if (object instanceof SearchEdit) {
                SearchEdit searchEdit = (SearchEdit)object;
                searchEdit.renderSwitchSelected(context);
            } else {
                object = this.betaObject;
                if (object instanceof PlayersClear) {
                    PlayersClear playersClear = (PlayersClear)object;
                    playersClear.renderFlashCopied(context);
                } else {
                    object = this.betaObject;
                    if (object instanceof ConfigBrowserPanel) {
                        ConfigBrowserPanel configShare = (ConfigBrowserPanel)object;
                        configShare.renderTooltip(context);
                    }
                }
            }
        }

        void update() {
            Object object = this.betaObject;
            if (object instanceof MaxRenderer) {
                MaxRenderer maxRenderer = (MaxRenderer)object;
                maxRenderer.handleMaxTime(false);
            } else {
                object = this.betaObject;
                if (object instanceof PlayersClear) {
                    PlayersClear playersClear = (PlayersClear)object;
                    playersClear.updateIconsClear();
                } else {
                    object = this.betaObject;
                    if (object instanceof ConfigBrowserPanel) {
                        ConfigBrowserPanel configShare = (ConfigBrowserPanel)object;
                        configShare.clearInputFocus();
                    }
                }
            }
        }

        int getBetaText() {
            int betaFactor;
            if (this.betaObject instanceof GroupHeaderComponent) {
                return 15;
            }
            Object object = this.betaObject;
            if (object instanceof ScissorMax) {
                ScissorMax scissorMax = (ScissorMax)object;
                betaFactor = scissorMax.getTimeFlag();
            } else {
                object = this.betaObject;
                if (object instanceof SearchEdit) {
                    SearchEdit searchEdit = (SearchEdit)object;
                    betaFactor = searchEdit.getValue();
                } else {
                    object = this.betaObject;
                    if (object instanceof PlayersClear) {
                        PlayersClear playersClear = (PlayersClear)object;
                        betaFactor = playersClear.getTime();
                    } else {
                        object = this.betaObject;
                        if (object instanceof ConfigBrowserPanel) {
                            ConfigBrowserPanel configShare = (ConfigBrowserPanel)object;
                            betaFactor = configShare.getContentHeight();
                        } else {
                            object = this.betaObject;
                            if (object instanceof ThemeWhole) {
                                ThemeWhole themeWhole = (ThemeWhole)object;
                                betaFactor = themeWhole.getValueInt();
                            } else {
                                object = this.betaObject;
                                if (object instanceof RadioCom) {
                                    RadioCom radioCom = (RadioCom)object;
                                    betaFactor = radioCom.getPlaylistsStations();
                                } else {
                                    betaFactor = this.componentHeight;
                                }
                            }
                        }
                    }
                }
            }
            return this.betaText != null ? (int)Math.round((double)betaFactor * BetaListening.this.getAmount(this.betaText)) : betaFactor;
        }

        void renderBetaText(DrawContext context, int betaValue, int mouseY) {
            Object object = this.betaObject;
            if (object instanceof PressOpen) {
                PressOpen pressOpen = (PressOpen)object;
                pressOpen.renderPressStart(context, betaValue, mouseY);
            } else if (!(this.betaObject instanceof GroupHeaderComponent || this.betaText != null && BetaListening.this.getAmount(this.betaText) < 0.02)) {
                Object object2 = this.betaObject;
                if (object2 instanceof RenderBeta) {
                    RenderBeta renderBeta = (RenderBeta)object2;
                    renderBeta.renderTimeRenderer(context, betaValue, mouseY);
                } else {
                    object2 = this.betaObject;
                    if (object2 instanceof RendererPress) {
                        RendererPress rendererPress = (RendererPress)object2;
                        rendererPress.renderTimeRenderer(context, betaValue, mouseY);
                    } else {
                        object2 = this.betaObject;
                        if (object2 instanceof IntegerFlag) {
                            IntegerFlag integerFlag = (IntegerFlag)object2;
                            integerFlag.renderRendererFont(context, betaValue, mouseY);
                        } else {
                            object2 = this.betaObject;
                            if (object2 instanceof FlagHandle) {
                                FlagHandle flagHandle = (FlagHandle)object2;
                                flagHandle.renderTimeRenderer(context, betaValue, mouseY);
                            } else {
                                object2 = this.betaObject;
                                if (object2 instanceof MinmaxHandle) {
                                    MinmaxHandle minmaxHandle = (MinmaxHandle)object2;
                                    minmaxHandle.renderMinmaxTime(context, betaValue, mouseY);
                                } else {
                                    object2 = this.betaObject;
                                    if (object2 instanceof ScissorDisable) {
                                        ScissorDisable scissorDisable = (ScissorDisable)object2;
                                        scissorDisable.renderTextTime(context, betaValue, mouseY);
                                    } else {
                                        object2 = this.betaObject;
                                        if (object2 instanceof MaxRenderer) {
                                            MaxRenderer maxRenderer = (MaxRenderer)object2;
                                            maxRenderer.renderMaxRelease(context, betaValue, mouseY);
                                        } else {
                                            object2 = this.betaObject;
                                            if (object2 instanceof ScissorMax) {
                                                ScissorMax scissorMax = (ScissorMax)object2;
                                                scissorMax.renderScissorDisable(context, betaValue, mouseY);
                                            } else {
                                                object2 = this.betaObject;
                                                if (object2 instanceof SearchEdit) {
                                                    SearchEdit searchEdit = (SearchEdit)object2;
                                                    searchEdit.renderEditSelected(context, betaValue, mouseY);
                                                } else {
                                                    object2 = this.betaObject;
                                                    if (object2 instanceof PlayersClear) {
                                                        PlayersClear playersClear = (PlayersClear)object2;
                                                        playersClear.render(context, betaValue, mouseY);
                                                    } else {
                                                        object2 = this.betaObject;
                                                        if (object2 instanceof ConfigBrowserPanel) {
                                                            ConfigBrowserPanel configShare = (ConfigBrowserPanel)object2;
                                                            configShare.renderPanel(context, betaValue, mouseY);
                                                        } else {
                                                            object2 = this.betaObject;
                                                            if (object2 instanceof ThemeWhole) {
                                                                ThemeWhole themeWhole = (ThemeWhole)object2;
                                                                themeWhole.renderPaletteWhole(context, betaValue, mouseY);
                                                            } else {
                                                                object2 = this.betaObject;
                                                                if (object2 instanceof RadioCom) {
                                                                    RadioCom radioCom = (RadioCom)object2;
                                                                    radioCom.renderPlaylistsReload(context, betaValue, mouseY);
                                                                } else {
                                                                    object2 = this.betaObject;
                                                                    if (object2 instanceof ListeningGlfw) {
                                                                        ListeningGlfw listeningGlfw = (ListeningGlfw)object2;
                                                                        listeningGlfw.renderListeningRelease(context, betaValue, mouseY);
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        void handle(int settingComponentValue, int editClusterValue, int width) {
            int betaText = this.getBetaText();
            Object object = this.betaObject;
            if (object instanceof PressOpen) {
                PressOpen pressOpen = (PressOpen)object;
                pressOpen.handleBuilderMatrix(settingComponentValue, editClusterValue, width, betaText);
            } else {
                object = this.betaObject;
                if (object instanceof GroupHeaderComponent) {
                    GroupHeaderComponent groupHeaderComponent = (GroupHeaderComponent)object;
                    groupHeaderComponent.handle(settingComponentValue, editClusterValue, width);
                } else {
                    Object object2 = this.betaObject;
                    if (object2 instanceof RenderBeta) {
                        RenderBeta renderBeta = (RenderBeta)object2;
                        renderBeta.handle(settingComponentValue, editClusterValue, width, betaText);
                    } else {
                        object2 = this.betaObject;
                        if (object2 instanceof RendererPress) {
                            RendererPress rendererPress = (RendererPress)object2;
                            rendererPress.handle(settingComponentValue, editClusterValue, width, betaText);
                        } else {
                            object2 = this.betaObject;
                            if (object2 instanceof IntegerFlag) {
                                IntegerFlag integerFlag = (IntegerFlag)object2;
                                integerFlag.handle(settingComponentValue, editClusterValue, width, betaText);
                            } else {
                                object2 = this.betaObject;
                                if (object2 instanceof FlagHandle) {
                                    FlagHandle flagHandle = (FlagHandle)object2;
                                    flagHandle.handle(settingComponentValue, editClusterValue, width, betaText);
                                } else {
                                    object2 = this.betaObject;
                                    if (object2 instanceof MinmaxHandle) {
                                        MinmaxHandle minmaxHandle = (MinmaxHandle)object2;
                                        minmaxHandle.handle(settingComponentValue, editClusterValue, width, betaText);
                                    } else {
                                        object2 = this.betaObject;
                                        if (object2 instanceof ScissorDisable) {
                                            ScissorDisable scissorDisable = (ScissorDisable)object2;
                                            scissorDisable.handle(settingComponentValue, editClusterValue, width, betaText);
                                        } else {
                                            object2 = this.betaObject;
                                            if (object2 instanceof MaxRenderer) {
                                                MaxRenderer maxRenderer = (MaxRenderer)object2;
                                                maxRenderer.handle(settingComponentValue, editClusterValue, width, betaText);
                                            } else {
                                                object2 = this.betaObject;
                                                if (object2 instanceof ScissorMax) {
                                                    ScissorMax scissorMax = (ScissorMax)object2;
                                                    scissorMax.handle(settingComponentValue, editClusterValue, width, betaText);
                                                } else {
                                                    object2 = this.betaObject;
                                                    if (object2 instanceof SearchEdit) {
                                                        SearchEdit searchEdit = (SearchEdit)object2;
                                                        searchEdit.handleEditSelected(settingComponentValue, editClusterValue, width, betaText);
                                                    } else {
                                                        object2 = this.betaObject;
                                                        if (object2 instanceof PlayersClear) {
                                                            PlayersClear playersClear = (PlayersClear)object2;
                                                            playersClear.handleFriendsUser(settingComponentValue, editClusterValue, width, betaText);
                                                        } else {
                                                            object2 = this.betaObject;
                                                            if (object2 instanceof ConfigBrowserPanel) {
                                                                ConfigBrowserPanel configShare = (ConfigBrowserPanel)object2;
                                                                configShare.setLayout(settingComponentValue, editClusterValue, width, betaText);
                                                            } else {
                                                                object2 = this.betaObject;
                                                                if (object2 instanceof ThemeWhole) {
                                                                    ThemeWhole themeWhole = (ThemeWhole)object2;
                                                                    themeWhole.handlePaletteWhole(settingComponentValue, editClusterValue, width, betaText);
                                                                } else {
                                                                    object2 = this.betaObject;
                                                                    if (object2 instanceof RadioCom) {
                                                                        RadioCom radioCom = (RadioCom)object2;
                                                                        radioCom.handlePlaylistsReload(settingComponentValue, editClusterValue, width, betaText);
                                                                    } else {
                                                                        object2 = this.betaObject;
                                                                        if (object2 instanceof ListeningGlfw) {
                                                                            ListeningGlfw listeningGlfw = (ListeningGlfw)object2;
                                                                            listeningGlfw.handleListening(settingComponentValue, editClusterValue, width, betaText);
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        boolean isBetaObject() {
            MaxRenderer maxRenderer;
            Object object = this.betaObject;
            return object instanceof MaxRenderer && (maxRenderer = (MaxRenderer)object).isFlag();
        }

        SettingComponent(Object object, int value) {
            this.betaObject = object;
            this.componentHeight = value;
        }
    }

    private static class GroupHeaderComponent {
        int headerX;
        int groupHeaderValue;
        static final int HEADER_HEIGHT = 15;
        final String keybindScissorText;
        int headerY;

        boolean canFlag(double groupHeaderLimit, double mouseY) {
            return groupHeaderLimit >= (double)this.headerX && groupHeaderLimit <= (double)(this.headerX + this.groupHeaderValue) && mouseY >= (double)this.headerY && mouseY <= (double)(this.headerY + 15);
        }

        GroupHeaderComponent(String text) {
            this.keybindScissorText = text;
        }

        void handle(int value, int keybindScissorTotal, int width) {
            this.headerX = value;
            this.headerY = keybindScissorTotal;
            this.groupHeaderValue = width;
        }
    }
}

