/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.render;

import dev.koth.engine.categories.settings.ClientSounds;
import dev.koth.engine.categories.settings.GUISettings;
import dev.koth.engine.categories.settings.License;
import dev.koth.engine.categories.settings.MiddleClickFriend;
import dev.koth.engine.categories.settings.Notifications;
import dev.koth.engine.categories.settings.Panic;
import dev.koth.engine.categories.settings.SelfDestruct;
import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.ModuleConfigAutosave;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.gui.ButtonBase;
import dev.koth.engine.gui.ClearIcons;
import dev.koth.engine.gui.RenderPillUtils;
import dev.koth.engine.render.CardMatrixUtils;
import dev.koth.engine.render.IcoGenUtils;
import dev.koth.engine.render.KothRoundedUtils;
import dev.koth.engine.render.MatrixStackUtilsAmount;
import dev.koth.engine.render.VertexTextureFont;
import dev.koth.engine.utils.PageRaltUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

public class BindPill {
    private final String[] tabs;
    private final MatrixStackUtilsAmount.Anims listenSettingAnims;
    private DoubleSetting doubleHelper = null;
    private double targetAmount;
    private final int[] settingsSearchValues;
    private final ClearIcons clearIcons;
    private int animationDurationMs;
    private final GUISettings gui3d;
    private static final int UNIT_VALUE = 1;
    private int bindPillValue;
    private int settingsTabsValue = 0;
    private final MatrixStackUtilsAmount.Hits settingsTabsHits;
    private final List<Row> matchDifferentItems;
    private final MatrixStackUtilsAmount.Entrance settingsTabsEntrance;
    private int settingsSearchValue;
    private static final String PILL_BIND = "pill:bind";
    private boolean listen = false;
    private static final String[] systemLicenseTexts = new String[]{"Interface", "Sounds", "License", "System"};
    private int settingsTabsCount = 0;
    private final List<List<Row>> clickguiHotkeyItems = new ArrayList<List<Row>>();
    private boolean settingsTabsActive = false;
    private int tabsPanelWidth = 200;
    private static int systemLicenseValue = -1;
    private final MiddleClickFriend friend;
    private int lastTabsLayoutWidth = -1;

    private void handleSettingsSearch(int settingsSearchValue) {
        this.settingsSearchValue = settingsSearchValue;
        systemLicenseValue = this.settingsSearchValues[settingsSearchValue];
        this.clearIcons.handleSubstringClear("");
    }

    public int getTabsPanelWidth() {
        return this.tabsPanelWidth;
    }

    private void updateListenIcons() {
        this.clearIcons.update();
        this.listen = true;
    }

    public boolean canIconsClear(double amount, double iconsClearValue, int modulesValue) {
        boolean iconsClearFlag = this.settingsTabsActive && this.clearIcons.canMin(amount, iconsClearValue);
        this.clearIcons.canClearModules(amount, iconsClearValue, modulesValue);
        if (!this.settingsTabsActive) {
            this.clearIcons.update();
        }
        if (iconsClearFlag) {
            return true;
        }
        if (modulesValue != 0) {
            return false;
        }
        this.targetAmount = amount;
        return this.settingsTabsHits.canAnimsPress(amount, iconsClearValue);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderTabsSettings(DrawContext context, Row row, int tabsSettingsValue, int vectorTransformValue, int w, int modulesClearLimit, int scaledY) {
        block12: {
            MatrixStackUtilsAmount.Entrance amountFlag;
            if (!(amountFlag = this.settingsTabsEntrance.getAmountFlag(this.settingsTabsCount++)).isAmount()) {
                float tabsSettingsAmount = amountFlag.tabsSettingsAmount;
                float tabsSettingsLimit = amountFlag.entranceProgress;
                MatrixStackUtilsAmount.Hits hits = amountFlag.matrixScissorActive ? this.settingsTabsHits : MatrixStackUtilsAmount.Hits.INSTANCE;
                int matrixStackLimit = amountFlag.activeFlag ? modulesClearLimit : tabsSettingsValue - 4000;
                String tabsSettingsText = "card:" + row.key();
                boolean translatePush = MatrixStackUtilsAmount.canTranslatePush(context, (float)tabsSettingsValue + (float)w / 2.0f, (float)vectorTransformValue + 18.0f, amountFlag.matrixScissorAmount * this.listenSettingAnims.getTime(tabsSettingsText, 0.025f));
                try {
                    if (tabsSettingsAmount > 0.004f) {
                        float panelOverlay = KothRoundedUtils.getPanelOverlay(tabsSettingsAmount);
                        try {
                            MatrixStackUtilsAmount.render(context, tabsSettingsValue, vectorTransformValue, w, 36.0f, 0.0f, 0.0f, 0.0f);
                        } finally {
                            KothRoundedUtils.handlePanelOverlay(panelOverlay);
                        }
                    }
                    if (!(tabsSettingsLimit > 0.002f)) break block12;
                    float panelOverlay2 = KothRoundedUtils.getPanelOverlay(tabsSettingsLimit);
                    try {
                        this.renderListenSetting(context, row, tabsSettingsText, hits, tabsSettingsValue, vectorTransformValue, w, matrixStackLimit, scaledY);
                    } finally {
                        KothRoundedUtils.handlePanelOverlay(panelOverlay2);
                    }
                } finally {
                    MatrixStackUtilsAmount.renderPopMatrices(context, translatePush);
                }
            }
        }
    }

    public boolean isListen() {
        return this.listen;
    }

    private static <T extends ConfigSetting> T getBaseForIlIllIiIllClass(Module Module2, Class<T> class2) {
        if (Module2 == null) {
            return null;
        }
        for (ConfigSetting autoEspBase : Module2.getSettings()) {
            if (!class2.isInstance(autoEspBase)) continue;
            return (T)((ConfigSetting)class2.cast(autoEspBase));
        }
        return null;
    }

    public void handlePillBind(int pillBindValue) {
        if (this.gui3d != null) {
            this.gui3d.setBindKey(PageRaltUtils.getValueForInt(pillBindValue));
        }
        this.listen = false;
        this.listenSettingAnims.handleTime(PILL_BIND);
    }

    private String formatGuiGlfw() {
        int guiGlfwValue = this.gui3d != null ? this.gui3d.getBindKey() : 344;
        String formatNone = PageRaltUtils.formatNone(guiGlfwValue);
        if (formatNone != null) {
            return formatNone;
        }
        String glfwGetKeyName = GLFW.glfwGetKeyName((int)guiGlfwValue, (int)0);
        return glfwGetKeyName != null ? glfwGetKeyName.toUpperCase() : PageRaltUtils.formatText(guiGlfwValue);
    }

    public void handlePillBindForInt(int pillBindValue) {
        if (this.gui3d != null) {
            this.gui3d.setBindKey(PageRaltUtils.canFlagForInt(pillBindValue) ? -1 : pillBindValue);
        }
        this.listen = false;
        this.listenSettingAnims.handleTime(PILL_BIND);
    }

    public BindPill() {
        this.matchDifferentItems = new ArrayList<Row>();
        this.clearIcons = new ClearIcons(0, 0, 0, 0);
        this.settingsTabsHits = new MatrixStackUtilsAmount.Hits();
        this.listenSettingAnims = new MatrixStackUtilsAmount.Anims();
        this.settingsTabsEntrance = new MatrixStackUtilsAmount.Entrance();
        this.gui3d = (GUISettings)ModuleRegistry.getModule(GUISettings.class);
        this.friend = (MiddleClickFriend)ModuleRegistry.getModule(MiddleClickFriend.class);
        ButtonBase base = BindPill.getBaseForIlIllIiIllClass(ModuleRegistry.getModule(License.class), ButtonBase.class);
        ButtonBase base2 = BindPill.getBaseForIlIllIiIllClass(ModuleRegistry.getModule(Panic.class), ButtonBase.class);
        ButtonBase base3 = BindPill.getBaseForIlIllIiIllClass(ModuleRegistry.getModule(SelfDestruct.class), ButtonBase.class);
        Module iliIiiliiiii = ModuleRegistry.getModule(ClientSounds.class);
        Module Module2 = ModuleRegistry.getModule(Notifications.class);
        for (int i = 0; i < systemLicenseTexts.length; ++i) {
            this.clickguiHotkeyItems.add(new ArrayList());
        }
        this.handleClickguiHotkey(0, Kind.BIND, "bind", "Menu Bind", "Key that opens this menu", null);
        this.handle(0, Kind.TOGGLE, "gui3d", (BooleanSetting)BindPill.getBaseForIlIllIiIllString(this.gui3d, "3D GUI"));
        if (this.friend != null) {
            this.handleClickguiHotkey(0, Kind.TOGGLE, "friend", this.friend.getCategory(), "Middle-click a player to add or remove a friend", null);
        }
        this.handle(0, Kind.TOGGLE, "toasts", (BooleanSetting)BindPill.getBaseForIlIllIiIllString(Module2, "Toast Notifications"));
        this.handle(0, Kind.TOGGLE, "toasts_mod", (BooleanSetting)BindPill.getBaseForIlIllIiIllString(Module2, "Module Toggle Toasts"));
        this.handle(1, Kind.TOGGLE, "cs_mod", (BooleanSetting)BindPill.getBaseForIlIllIiIllString(iliIiiliiiii, "Module Sound"));
        this.handle(1, Kind.TOGGLE, "cs_hov", (BooleanSetting)BindPill.getBaseForIlIllIiIllString(iliIiiliiiii, "Hover Sound"));
        this.handle(1, Kind.TOGGLE, "cs_cat", (BooleanSetting)BindPill.getBaseForIlIllIiIllString(iliIiiliiiii, "Category Click Sound"));
        this.handle(1, Kind.TOGGLE, "cs_card", (BooleanSetting)BindPill.getBaseForIlIllIiIllString(iliIiiliiiii, "Module Card Sound"));
        this.handle(1, Kind.CYCLE, "cs_pack", (EnumSetting)BindPill.getBaseForIlIllIiIllString(iliIiiliiiii, "Sound Pack"));
        this.handle(1, Kind.CYCLE, "cs_hstyle", (EnumSetting)BindPill.getBaseForIlIllIiIllString(iliIiiliiiii, "Hover Style"));
        this.handle(1, Kind.SLIDER, "cs_vol", (DoubleSetting)BindPill.getBaseForIlIllIiIllString(iliIiiliiiii, "Volume"));
        this.handle(1, Kind.SLIDER, "cs_hvol", (DoubleSetting)BindPill.getBaseForIlIllIiIllString(iliIiiliiiii, "Hover Volume"));
        if (base != null) {
            this.handleClickguiHotkey(2, Kind.LICENSE, "lic", "License", null, base);
        }
        if (base2 != null) {
            this.handleClickguiHotkey(3, Kind.ACTION, "panic", "Panic", base2.getSettingName(), base2);
        }
        if (base3 != null) {
            this.handleClickguiHotkey(3, Kind.ACTION, "destruct", base3.getSettingName(), "Hide the client for a screenshare", base3);
        }
        int bindPillCounter = 0;
        for (List<Row> list : this.clickguiHotkeyItems) {
            if (list.isEmpty()) continue;
            ++bindPillCounter;
        }
        this.tabs = new String[bindPillCounter + 1];
        this.settingsSearchValues = new int[bindPillCounter + 1];
        this.tabs[0] = "All";
        this.settingsSearchValues[0] = -1;
        int settingsSearchValue = 1;
        for (int j = 0; j < systemLicenseTexts.length; ++j) {
            if (this.clickguiHotkeyItems.get(j).isEmpty()) continue;
            this.tabs[settingsSearchValue] = systemLicenseTexts[j];
            this.settingsSearchValues[settingsSearchValue] = j;
            if (j == systemLicenseValue) {
                this.settingsSearchValue = settingsSearchValue;
            }
            ++settingsSearchValue;
        }
        this.clearIcons.handleModulesSearch("Search settings...");
        this.clearIcons.setModulesSearchFlag(false);
        this.clearIcons.setModulesSearchValue(6);
    }

    public void updateListen() {
        this.listen = false;
    }

    public boolean canIconsClear(char ch, int iconsClearValue) {
        if (!this.clearIcons.isClearModulesFlag()) {
            return false;
        }
        this.clearIcons.canClearSubstring(ch, iconsClearValue);
        return true;
    }

    private static ConfigSetting getBaseForIlIllIiIllString(Module Module2, String bindPillText) {
        if (Module2 == null) {
            return null;
        }
        for (ConfigSetting base : Module2.getSettings()) {
            if (!base.getSettingName().equalsIgnoreCase(bindPillText)) continue;
            return base;
        }
        return null;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public void renderSettingsTabs(DrawContext context, int settingsTabsValue, int ctxOffset, int w, int modulesClearLimit, int mouseY) {
        this.settingsTabsHits.update();
        boolean timeFlag = this.settingsTabsEntrance.isTimeFlag();
        String lowerCase = this.clearIcons.getSubstring().trim().toLowerCase(Locale.ROOT);
        boolean settingsTabsFlag = !lowerCase.isEmpty();
        int settingsTabsValue6 = -1 - this.settingsSearchValue;
        int size7 = -1;
        if (settingsTabsFlag) {
            this.matchDifferentItems.clear();
            settingsTabsValue6 = 1;
            for (List<Row> list : this.clickguiHotkeyItems) {
                for (Row row : list) {
                    if (!row.haystack().contains(lowerCase)) continue;
                    this.matchDifferentItems.add(row);
                    settingsTabsValue6 = settingsTabsValue6 * 31 + row.key().hashCode();
                }
            }
            size7 = this.matchDifferentItems.size();
            if (settingsTabsValue6 < 0) {
                settingsTabsValue6 ^= 0xFFFFFFFF;
            }
        }
        if (timeFlag) {
            this.settingsTabsEntrance.updateTimeFlag();
        } else if (settingsTabsValue6 != this.settingsTabsValue) {
            if (size7 > 0 && this.lastTabsLayoutWidth > 0 && size7 <= this.lastTabsLayoutWidth) {
                this.settingsTabsEntrance.updateTimeFlagEntranceValue();
            } else {
                this.settingsTabsEntrance.updateTimeFlag();
            }
        }
        this.settingsTabsValue = settingsTabsValue6;
        this.lastTabsLayoutWidth = size7;
        this.settingsTabsCount = 0;
        float amountForDrawContextString = MatrixStackUtilsAmount.getAmountForDrawContextString(context, "Settings", settingsTabsValue, ctxOffset, 22.0f);
        float settingsTabsValue9 = MatrixStackUtilsAmount.getAmount(context, this.settingsTabsHits, this.listenSettingAnims, "tabs", this.tabs, settingsTabsFlag ? 0 : this.settingsSearchValue, amountForDrawContextString + 10.0f, (float)ctxOffset, 22.0f, modulesClearLimit, mouseY, this::handleSettingsSearch);
        int ceil10 = (int)Math.ceil(settingsTabsValue9 + 8.0f);
        int settingsTabsLimit = Math.min(130, settingsTabsValue + w - ceil10);
        boolean bl = this.settingsTabsActive = settingsTabsLimit >= 56;
        if (this.settingsTabsActive) {
            this.clearIcons.handleMin(ceil10, ctxOffset + 2, settingsTabsLimit, 18);
            this.clearIcons.renderModulesClear(context, modulesClearLimit, mouseY, 0.0f);
        } else {
            this.clearIcons.update();
        }
        int settingsTabsTotal = ctxOffset + 22 + 6;
        if (settingsTabsFlag) {
            if (this.matchDifferentItems.isEmpty()) {
                MatrixStackUtilsAmount.renderMatricesPop(context, this.settingsTabsHits, this.listenSettingAnims, "none", settingsTabsValue, settingsTabsTotal, w, 88.0f, IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("search"), "No settings match", "Try a different name.", null, modulesClearLimit, mouseY, null);
                settingsTabsTotal += 88;
            } else {
                settingsTabsTotal += this.getLicenseKind(context, this.matchDifferentItems, settingsTabsValue, settingsTabsTotal, w, modulesClearLimit, mouseY);
            }
        } else if (this.settingsSearchValues[this.settingsSearchValue] < 0) {
            boolean settingsTabsFlag2 = true;
            for (int i = 0; i < systemLicenseTexts.length; ++i) {
                List<Row> clickguihotkeyitem = this.clickguiHotkeyItems.get(i);
                if (clickguihotkeyitem.isEmpty()) continue;
                if (!settingsTabsFlag2) {
                    settingsTabsTotal += 9;
                }
                settingsTabsFlag2 = false;
                float panelOverlay = KothRoundedUtils.getPanelOverlay(this.settingsTabsEntrance.getAmount(this.settingsTabsCount));
                try {
                    MatrixStackUtilsAmount.renderRoot(context, systemLicenseTexts[i], settingsTabsValue, settingsTabsTotal, w);
                } finally {
                    KothRoundedUtils.handlePanelOverlay(panelOverlay);
                }
                settingsTabsTotal += 12;
                settingsTabsTotal += this.getLicenseKind(context, clickguihotkeyitem, settingsTabsValue, settingsTabsTotal, w, modulesClearLimit, mouseY);
            }
        } else {
            settingsTabsTotal += this.getLicenseKind(context, this.clickguiHotkeyItems.get(this.settingsSearchValues[this.settingsSearchValue]), settingsTabsValue, settingsTabsTotal, w, modulesClearLimit, mouseY);
        }
        this.tabsPanelWidth = settingsTabsTotal - ctxOffset;
    }

    public boolean isFlag() {
        return false;
    }

    public void render(DrawContext context) {
    }

    public boolean isIconsClear() {
        return this.clearIcons.isClearModulesFlag();
    }

    private void handle(double bindPillValue) {
        if (this.doubleHelper != null && this.animationDurationMs > 0) {
            double bindPillFactor = Math.max(0.0, Math.min(1.0, (bindPillValue - (double)this.bindPillValue) / (double)this.animationDurationMs));
            double doubleBound = this.doubleHelper.getMinValue() + bindPillFactor * (this.doubleHelper.getMaxValue() - this.doubleHelper.getMinValue());
            double bindPillLimit = this.doubleHelper.getStepSize();
            if (bindPillLimit > 0.0) {
                doubleBound = (double)Math.round(doubleBound / bindPillLimit) * bindPillLimit;
            }
            this.doubleHelper.handleMaxAmount(doubleBound);
            ModuleConfigAutosave.updateFlag2();
        }
    }

    public void handle(double bindPillValue, double bindPillValue2, int button) {
        if (this.doubleHelper != null) {
            this.handle(bindPillValue);
        }
    }

    private float getAmount(DrawContext context, MatrixStackUtilsAmount.Hits hits, DoubleSetting doubleHelper, String bindPillText, int bindPillValue, int vectorTransformValue, int materialFactor, float abcdefghijklmnopqrstuvwxyzBrown, int matrixStackLimit, int scaledY) {
        int value = bindPillValue + 8;
        int releaseRightFactor = materialFactor - 16;
        int matrixStackValue = value - 6;
        int plusDismissValue = vectorTransformValue + 16;
        int identifierText = releaseRightFactor + 12;
        int segmentSlider = 20;
        float cardMatrixFactor = this.listenSettingAnims.getAmount("slide:" + bindPillText, this.doubleHelper == doubleHelper || MatrixStackUtilsAmount.canFlag(matrixStackLimit, scaledY, matrixStackValue, plusDismissValue, identifierText, segmentSlider));
        double deltaAmount = doubleHelper.getMaxValue() - doubleHelper.getMinValue();
        float bindPillValue12 = this.listenSettingAnims.getAmount("val:" + bindPillText, (float)doubleHelper.getValue(), 12.0f);
        float bindPillValue13 = deltaAmount <= 0.0 ? 0.0f : (float)(((double)bindPillValue12 - doubleHelper.getMinValue()) / deltaAmount);
        MatrixStackUtilsAmount.renderReleaseRight(context, value, vectorTransformValue + 24, releaseRightFactor, bindPillValue13, cardMatrixFactor);
        String roundOffset = Math.round(bindPillValue12 * 100.0f) + "%";
        float bindPillValue14 = (float)(bindPillValue + materialFactor - 8) - MatrixStackUtilsAmount.getAmount3(roundOffset);
        MatrixStackUtilsAmount.handle(roundOffset, bindPillValue14, abcdefghijklmnopqrstuvwxyzBrown, CardMatrixUtils.getValue(-7630437, -920587, cardMatrixFactor));
        hits.handle(matrixStackValue, plusDismissValue, identifierText, segmentSlider, () -> {
            this.doubleHelper = doubleHelper;
            this.bindPillValue = value;
            this.animationDurationMs = releaseRightFactor;
            this.handle(this.targetAmount);
        });
        return bindPillValue14;
    }

    private void handleClickguiHotkey(int index, Kind kind, String clickguiHotkeyText, String clickguiHotkeyText2, String builderText, ConfigSetting autoEspBase) {
        StringBuilder append = new StringBuilder(clickguiHotkeyText2).append(' ').append(systemLicenseTexts[index]);
        if (builderText != null) {
            append.append(' ').append(builderText);
        }
        if (autoEspBase != null && autoEspBase.getDescription() != null) {
            append.append(' ').append(autoEspBase.getDescription());
        }
        if (autoEspBase instanceof ButtonBase) {
            ButtonBase buttonBase = (ButtonBase)autoEspBase;
            append.append(' ').append(buttonBase.getText());
        }
        if (kind == Kind.BIND) {
            append.append(" keybind hotkey gui clickgui open");
        }
        this.clickguiHotkeyItems.get(index).add(new Row(clickguiHotkeyText, kind, clickguiHotkeyText2, builderText, autoEspBase, append.toString().toLowerCase(Locale.ROOT)));
    }

    public boolean canIconsClear(int iconsClearValue, int scancode, int modifiers) {
        if (!this.clearIcons.isClearModulesFlag()) {
            return false;
        }
        this.clearIcons.canClearSubstring(iconsClearValue, scancode, modifiers);
        return true;
    }

    public void updateListenIcons2() {
        this.listen = false;
        this.clearIcons.update();
        this.settingsTabsActive = false;
        this.settingsTabsHits.update();
    }

    private void renderListenSetting(DrawContext context, Row row, String listenSettingText, MatrixStackUtilsAmount.Hits hits, int listenSettingValue, int vectorTransformValue, int materialFactor, int matrixStackLimit, int scaledY) {
        VertexTextureFont fontRenderer = MatrixStackUtilsAmount.getFontRenderer();
        String bindPillText = row.key();
        float lockFactor = this.listenSettingAnims.getAmount(listenSettingText, MatrixStackUtilsAmount.canFlag(matrixStackLimit, scaledY, listenSettingValue, vectorTransformValue, materialFactor, 36.0f));
        float matrixStackValue = listenSettingValue + materialFactor - 8;
        float targetOffset = (float)vectorTransformValue + 10.0f;
        float listenSettingValue9 = listenSettingValue + 8;
        float abcdefghijklmnopqrstuvwxyzBrown = MatrixStackUtilsAmount.getAmount((float)vectorTransformValue + 7.0f, 11.0f, 1.0f);
        float listenSettingValue11 = switch (row.kind().ordinal()) {
            default -> throw new MatchException(null, null);
            case 0 -> {
                float listenSettingValue12 = this.listenSettingAnims.getAmount("listen", this.listen ? 1.0f : 0.0f, 16.0f);
                MatrixStackUtilsAmount.render(context, listenSettingValue, vectorTransformValue, materialFactor, 36.0f, lockFactor * 0.5f, 0.0f, listenSettingValue12);
                yield MatrixStackUtilsAmount.getAmount(context, hits, this.listenSettingAnims, PILL_BIND, this.listen ? "Press a key..." : this.formatGuiGlfw(), matrixStackValue, targetOffset, 16.0f, 44.0f, matrixStackLimit, scaledY, listenSettingValue12, this::updateListenIcons);
            }
            case 1 -> {
                Runnable v2;
                boolean v1;
                ConfigSetting var20_21 = row.setting();
                if (var20_21 instanceof BooleanSetting) {
                    BooleanSetting booleanBase = (BooleanSetting)var20_21;
                    v1 = booleanBase.isEnabled();
                } else {
                    v1 = this.friend.isEnabled();
                }
                boolean listenSettingFlag = v1;
                ConfigSetting var22_24 = row.setting();
                if (var22_24 instanceof BooleanSetting) {
                    BooleanSetting booleanBase2 = (BooleanSetting)var22_24;
                    v2 = booleanBase2::toggle;
                } else {
                    v2 = this.friend::toggle;
                }
                Runnable runnable = v2;
                Runnable runnable2 = v2;
                float releaseRightLimit = this.listenSettingAnims.getAmount("on:" + bindPillText, listenSettingFlag ? 1.0f : 0.0f, 16.0f);
                String animsText = "press:" + bindPillText;
                MatrixStackUtilsAmount.render(context, listenSettingValue, vectorTransformValue, materialFactor, 36.0f, lockFactor, this.listenSettingAnims.getAmount(animsText, 0.0f, 10.0f), releaseRightLimit);
                RenderPillUtils.render(context, listenSettingValue + materialFactor, vectorTransformValue, 36, 8, releaseRightLimit, lockFactor);
                hits.handleFlag(listenSettingValue, vectorTransformValue, materialFactor, 36.0f, () -> {
                    this.listenSettingAnims.handle(animsText, 1.0f);
                    runnable.run();
                }, this.listenSettingAnims, listenSettingText);
                yield matrixStackValue - 22.0f;
            }
            case 2 -> {
                EnumSetting setting = (EnumSetting)row.setting();
                MatrixStackUtilsAmount.render(context, listenSettingValue, vectorTransformValue, materialFactor, 36.0f, lockFactor * 0.5f, 0.0f, 0.0f);
                yield MatrixStackUtilsAmount.getAmount(context, hits, this.listenSettingAnims, "pill:" + bindPillText, setting.getCurrentOption(), IcoGenUtils.getChevrondnIco(), matrixStackValue, targetOffset, 16.0f, 66.0f, matrixStackLimit, scaledY, 0.0f, () -> {
                    int listSize = setting.getOptions().size();
                    if (listSize > 0) {
                        setting.handle((setting.getCurrentIndex() + 1) % listSize);
                    }
                });
            }
            case 3 -> {
                MatrixStackUtilsAmount.render(context, listenSettingValue, vectorTransformValue, materialFactor, 36.0f, lockFactor * 0.5f, 0.0f, 0.0f);
                yield this.getAmount(context, hits, (DoubleSetting)row.setting(), bindPillText, listenSettingValue, vectorTransformValue, materialFactor, abcdefghijklmnopqrstuvwxyzBrown, matrixStackLimit, scaledY);
            }
            case 4, 5 -> {
                ButtonBase buttonBase = (ButtonBase)row.setting();
                MatrixStackUtilsAmount.render(context, listenSettingValue, vectorTransformValue, materialFactor, 36.0f, lockFactor * 0.5f, 0.0f, 0.0f);
                yield MatrixStackUtilsAmount.getAmount(context, hits, this.listenSettingAnims, "btn:" + bindPillText, buttonBase.getText(), matrixStackValue, targetOffset, 16.0f, matrixStackLimit, scaledY, buttonBase.isButtonActive(), buttonBase::updateAction);
            }
        };
        float vertexTextureLimit = listenSettingValue11 - 8.0f - listenSettingValue9;
        MatrixStackUtilsAmount.handle(fontRenderer.formatText(row.label(), vertexTextureLimit), listenSettingValue9, abcdefghijklmnopqrstuvwxyzBrown, -920587);
        float priceValue = MatrixStackUtilsAmount.getAmount((float)vectorTransformValue + 18.0f, 11.0f, 0.82f);
        if (row.kind() == Kind.LICENSE) {
            ButtonBase setting3 = (ButtonBase)row.setting();
            MatrixStackUtilsAmount.getAmount(context, true, fontRenderer.formatText(setting3.formatSupplier(), (vertexTextureLimit - 8.0f) / 0.82f), listenSettingValue9, priceValue);
        } else if (row.kind() != Kind.SLIDER && row.desc() != null) {
            MatrixStackUtilsAmount.handlePushScale(fontRenderer.formatText(row.desc(), vertexTextureLimit / 0.82f), listenSettingValue9, priceValue, 0.82f, -7630437);
        }
    }

    public void handleForDoubleInt(double bindPillValue, double bindPillValue2, int button) {
        this.doubleHelper = null;
    }

    private int getLicenseKind(DrawContext context, List<Row> clickguihotkeyitem, int licenseKindValue, int settingsTabsTotal, int w, int modulesClearLimit, int mouseY) {
        if (clickguihotkeyitem.size() == 1 && clickguihotkeyitem.get(0).kind() == Kind.LICENSE) {
            this.renderTabsSettings(context, clickguihotkeyitem.get(0), licenseKindValue, settingsTabsTotal, w, modulesClearLimit, mouseY);
            return 36;
        }
        for (int i = 0; i < clickguihotkeyitem.size(); ++i) {
            int matrixStackFactor = i % 2;
            this.renderTabsSettings(context, clickguihotkeyitem.get(i), MatrixStackUtilsAmount.getValueForInt(licenseKindValue, w, 2, 4, matrixStackFactor), settingsTabsTotal + i / 2 * 40, MatrixStackUtilsAmount.getValue(licenseKindValue, w, 2, 4, matrixStackFactor), modulesClearLimit, mouseY);
        }
        int licenseKindValue7 = (clickguihotkeyitem.size() + 2 - 1) / 2;
        return licenseKindValue7 == 0 ? 0 : licenseKindValue7 * 40 - 4;
    }

    private void handle(int bindPillValue, Kind kind, String bindPillText, ConfigSetting autoEspBase) {
        if (autoEspBase != null) {
            this.handleClickguiHotkey(bindPillValue, kind, bindPillText, autoEspBase.getSettingName(), autoEspBase.getDescription(), autoEspBase);
        }
    }

    private record Row(String key, Kind kind, String label, String desc, ConfigSetting setting, String haystack) {
    }

    private static enum Kind {
        BIND,
        TOGGLE,
        CYCLE,
        SLIDER,
        LICENSE,
        ACTION;

    }
}

