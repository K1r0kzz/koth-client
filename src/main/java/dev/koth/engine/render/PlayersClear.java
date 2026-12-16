/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.render;

import dev.koth.engine.categories.misc.NameProtect;
import dev.koth.engine.config.PlayerSkinResolver;
import dev.koth.engine.gui.ClearEdit;
import dev.koth.engine.gui.ClearIcons;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.gui.MatrixPeekUtilsRender;
import dev.koth.engine.render.CardMatrixUtils;
import dev.koth.engine.render.IcoGenUtils;
import dev.koth.engine.render.KothRoundedUtils;
import dev.koth.engine.render.MatrixClearUtils;
import dev.koth.engine.render.MatrixEspUtils;
import dev.koth.engine.render.MatrixIdentifierUtils;
import dev.koth.engine.render.MatrixStackUtilsAmount;
import dev.koth.engine.render.VertexTextureFont;
import dev.koth.engine.utils.FriendListBase;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import org.joml.Matrix3x2fStack;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;

public class PlayersClear {
    private int friendsValue = -1;
    private final List<RowM> focusModeItems;
    private final MatrixStackUtilsAmount.Hits hintClearHits;
    private int friendsEmptyValue = 0;
    private final ClearIcons clearIcons;
    private static final String CLEAR_ALL = "Clear all?";
    private static final String ROW = "row:";
    private final FriendListBase friendListBase;
    private long nanoTimeIconsClear = 0L;
    private String playersClearText = null;
    private String copiedFlashText = null;
    private float thumbDragStartAmount = 0.0f;
    private int empty;
    private long nanoTimeFlashArm = 0L;
    private long flashCopiedDeadline = 0L;
    private long lastNanoTime = 0L;
    private int friendsSearchValue;
    private boolean barOfflineFlag = true;
    private long clearArmDeadlineMs = 0L;
    private boolean thumbHintFlag = false;
    private String append = "";
    private boolean barFocusActive = false;
    private boolean thumbActive = false;
    private long removedFriendTime = 0L;
    private final MatrixStackUtilsAmount.Anims friendsPlayersAnims;
    private static final String MORE_LABEL = "more:";
    private final List<Shown> playersMatchItems;
    private String hintText = null;
    private int scaledY;
    private final MatrixStackUtilsAmount.Entrance friendsPlayersEntrance;
    private float thumbAmount = 0.0f;
    private static final String PLAYERS_IGNORED_SELECTED = "Players ignored by selected modules";
    private int rebuildGeneration = 0;
    private String clipboard = null;
    private float maxScrollOffset = 0.0f;
    private boolean friendsFlag = false;
    private final MatrixStackUtilsAmount.Anims hintClearAnims;
    private final Vector2f vectorTransformVector2f;
    private long hintTime = 0L;
    private int playersUserValue;
    private final MatrixStackUtilsAmount.Hits friendsPlayersHits = new MatrixStackUtilsAmount.Hits();
    private final MatrixStackUtilsAmount.Hits flashArmHits;
    private float barThumbAmount = 0.0f;
    private String hintIgnoredText = null;
    private final MatrixStackUtilsAmount.Entrance focusModeEntrance;
    private boolean playersClearActive = false;
    private static final String[] tabsOnlineTexts = new String[]{"All", "Online"};
    private long clearArmTime = 0L;
    private long lastNanoTimeFriendsPlayers = 0L;
    private int friendsValueFriendsPlayers = 0;
    private double iconsClearAmount = 0.0;
    private int scaledX;
    private boolean friendsPlayersActive = false;
    private final ClearEdit focusHintClearEdit;
    private boolean lastFriendsPlayersFlag = false;
    private long nanoTimeFocusHint = 0L;
    private static final String CARD = "card:";
    private static final String SEARCH_ENTER_PLAYER = "Search or enter player name...";
    private float barAddedAmount = 0.0f;
    private static final String ROWBTN = "rowbtn:";
    private int friendsTabsValue;
    private boolean modePlayersFlag = false;
    private static final int UNUSED_ONE = 1;
    private int friendsPlayersValue = -1;
    private static final String CLEAR_ARM = "clear:arm";
    private double playersClearAmount = 0.0;
    private int tabs = 0;
    private boolean flashArmFlag = false;
    private boolean iconsClearActive = false;
    private boolean clearArmFlag = false;
    private boolean armConfirmFlag = false;
    private boolean focusEnterFlag = true;

    public void handleThumbAmount(double thumbValue, double minmaxValue, int button) {
        float thumbDivisor;
        if (this.clipboard == null && this.barFocusActive && !this.thumbActive && this.thumbHintFlag && !((thumbDivisor = 150.0f - this.thumbAmount) <= 0.0f) && !(this.maxScrollOffset <= 0.0f)) {
            float thumbFactor = (float)(minmaxValue - this.playersClearAmount) / thumbDivisor;
            this.barAddedAmount = MatrixStackUtilsAmount.getAmount(PlayersClear.getAmount(this.thumbDragStartAmount + thumbFactor * this.maxScrollOffset, 0.0f, this.maxScrollOffset));
        }
    }

    public void handleThumbHint(double thumbHintValue, double mouseReleasedValue, int button) {
        this.thumbHintFlag = false;
    }

    private static boolean isPressedWindow() {
        Window window = MinecraftClient.getInstance().getWindow();
        return !InputUtil.isKeyPressed((Window)window, (int)75) ? false : InputUtil.isKeyPressed((Window)window, (int)341) || InputUtil.isKeyPressed((Window)window, (int)345) || InputUtil.isKeyPressed((Window)window, (int)343) || InputUtil.isKeyPressed((Window)window, (int)347);
    }

    private void handleFriendBase(String friendText) {
        this.handleFocusRow(friendText);
        this.friendListBase.handleForString(friendText);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderOfflineTrash(DrawContext context, RowM rowM, String offlineTrashText, float offlineTrashValue, float configsLikeValue, float materialFactor, float offlineTrashLimit, int matrixStackLimit, int mouseY) {
        VertexTextureFont fontRenderer = MatrixStackUtilsAmount.getFontRenderer();
        if (offlineTrashLimit > 0.004f) {
            MatrixPeekUtilsRender.renderMatrixPeek(context, offlineTrashValue, configsLikeValue, materialFactor, 28.0f, 6.0f, rowM.offlineTrashActive ? CardMatrixUtils.getReleaseRight(0.1 * (double)offlineTrashLimit) : MatrixStackUtilsAmount.getValue(-1, 0.05f * offlineTrashLimit));
        }
        MatrixStackUtilsAmount.renderReleaseRight(context, rowM.friendName, offlineTrashValue + 4.0f, configsLikeValue + 4.0f, 20.0f);
        float matrixStackValue = offlineTrashValue + 4.0f + 20.0f + 8.0f;
        float releaseRightValue = offlineTrashValue + materialFactor - 5.0f - 16.0f;
        float btnKeyOffset = configsLikeValue + 6.0f;
        MatrixStackUtilsAmount.handle(fontRenderer.formatText(NameProtect.getString(rowM.friendName), releaseRightValue - 6.0f - matrixStackValue), matrixStackValue, MatrixStackUtilsAmount.getAmount(configsLikeValue + 3.0f, 11.0f, 1.0f), -920587);
        boolean offlineTrashFlag = PlayerSkinResolver.isPlayerListed(rowM.friendName);
        MatrixStackUtilsAmount.getAmount(context, offlineTrashFlag, offlineTrashFlag ? "Online" : "Offline", matrixStackValue, MatrixStackUtilsAmount.getAmount(configsLikeValue + 14.0f, 11.0f, 0.82f), this.barOfflineFlag);
        if (rowM.offlineTrashActive) {
            MatrixStackUtilsAmount.renderReleaseRight(context, MatrixStackUtilsAmount.Hits.INSTANCE, this.hintClearAnims, offlineTrashText, IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("plus"), releaseRightValue, btnKeyOffset, 16.0f, 12.0f, matrixStackLimit, mouseY, false, offlineTrashLimit, null);
        } else {
            float panelOverlay = KothRoundedUtils.getPanelOverlay(0.34f + 0.66f * offlineTrashLimit);
            boolean translatePush = MatrixStackUtilsAmount.canTranslatePush(context, releaseRightValue + 8.0f, btnKeyOffset + 8.0f, 0.86f + 0.14f * offlineTrashLimit);
            try {
                MatrixStackUtilsAmount.render(context, MatrixStackUtilsAmount.Hits.INSTANCE, this.hintClearAnims, offlineTrashText, IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("trash"), releaseRightValue, btnKeyOffset, 16.0f, 12.0f, matrixStackLimit, mouseY, true, null);
            } finally {
                MatrixStackUtilsAmount.renderPopMatrices(context, translatePush);
                KothRoundedUtils.handlePanelOverlay(panelOverlay);
            }
        }
    }

    private void updateBarFocus() {
        this.barFocusActive = false;
        this.thumbActive = false;
        this.append = "";
        this.focusEnterFlag = false;
        this.barThumbAmount = 0.0f;
        this.barAddedAmount = 0.0f;
        this.focusModeItems.clear();
        this.hintClearHits.update();
        this.hintClearAnims.handle(barFocusText -> !barFocusText.startsWith(ROW) && !barFocusText.startsWith(ROWBTN));
    }

    private void updateFriendsIcons() {
        this.friendsFlag = true;
        this.clearIcons.update();
        this.friendsPlayersHits.update();
        this.updateArmClearClearArmTime();
    }

    private void updateScaledMouse() {
        MinecraftClient instance = MinecraftClient.getInstance();
        Window window = instance.getWindow();
        this.scaledX = (int)instance.mouse.getScaledX(window);
        this.scaledY = (int)instance.mouse.getScaledY(window);
    }

    private void updateTextTime() {
        this.playersClearText = null;
        this.playersClearActive = true;
        this.nanoTimeIconsClear = System.nanoTime();
    }

    private static String formatText(String playersClearText, float playersClearValue) {
        VertexTextureFont fontRenderer = MatrixStackUtilsAmount.getFontRenderer();
        if (playersClearValue <= 0.0f) {
            return "";
        }
        String kothfontText = playersClearText;
        while (kothfontText.length() > 1 && fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(kothfontText) > playersClearValue) {
            kothfontText = kothfontText.substring(1);
        }
        return kothfontText;
    }

    public void render(DrawContext context, int playersClearValue, int mouseY) {
        this.renderFriendsPlayers(context, playersClearValue, mouseY);
        this.updateTimeText();
    }

    private void updateTimeText() {
        long deltaNanotime;
        if (this.nanoTimeIconsClear != 0L && (deltaNanotime = System.nanoTime() - this.nanoTimeIconsClear) >= 70000000L) {
            String playersClearText = this.playersClearText;
            boolean playersClearActive3 = this.playersClearActive;
            this.playersClearText = null;
            this.playersClearActive = false;
            this.nanoTimeIconsClear = 0L;
            if (deltaNanotime <= 400000000L) {
                if (playersClearActive3) {
                    this.updateFocusHint();
                } else {
                    this.handleFlashArm(playersClearText);
                }
            }
        }
    }

    private void updateFlashCopied() {
        this.clipboard = null;
        this.flashArmFlag = false;
        this.armConfirmFlag = false;
        this.copiedFlashText = null;
        this.flashArmHits.update();
    }

    private void updateFocusHint() {
        this.updateFriendsIcons();
        this.updateFlashCopied();
        this.barFocusActive = true;
        this.thumbActive = false;
        this.nanoTimeFocusHint = System.nanoTime();
        this.append = "";
        this.focusEnterFlag = true;
        this.focusHintClearEdit.updateTime();
        this.barThumbAmount = 0.0f;
        this.barAddedAmount = 0.0f;
        this.thumbHintFlag = false;
        this.clearArmFlag = false;
        this.updateHintText();
        this.hintClearAnims.handle("m:hint", 0.0f);
        this.hintClearAnims.handle("m:arm", 0.0f);
        this.hintClearAnims.handle("m:mode", 0.0f);
        this.hintClearAnims.handle("m:focus", 0.0f);
        this.focusModeItems.clear();
        this.modePlayersFlag = false;
        this.updateFocusMode();
    }

    private boolean canFlashArm(double flashArmValue, double iconsClearValue) {
        if (this.flashArmFlag) {
            return true;
        }
        if (!MatrixStackUtilsAmount.canFlag(flashArmValue, iconsClearValue, PlayersClear.getScaledWidth(220), PlayersClear.getScaledHeight(124), 220.0f, 124.0f)) {
            this.updateFlashArm();
            return true;
        }
        this.flashArmHits.canAnimsPress(flashArmValue, iconsClearValue);
        return true;
    }

    private void updateFriendsSaved() {
        long currentMillis = System.currentTimeMillis();
        if (currentMillis < this.clearArmTime) {
            if (currentMillis < this.clearArmTime - 2500L + 300L) {
                return;
            }
            this.updateArmClearClearArmTime();
            this.friendListBase.update();
            this.updateRootFriends();
            DisabledEnabled.getInstance().handleDisabledEnabled("Friends Cleared", "All saved players removed", false);
        } else {
            this.clearArmTime = currentMillis + 2500L;
        }
    }

    private void renderFlagArm(DrawContext context) {
        this.updateScaledMouse();
        float armLimit = PlayersClear.getAmount(this.nanoTimeFocusHint, this.thumbActive);
        if (this.thumbActive && armLimit >= 1.0f) {
            this.updateBarFocus();
        } else {
            if (this.clearArmFlag && System.currentTimeMillis() > this.clearArmDeadlineMs) {
                this.clearArmFlag = false;
            }
            this.hintClearHits.update();
            int scaledWidth = PlayersClear.getScaledWidth(280);
            int scaledHeight = PlayersClear.getScaledHeight(277);
            this.renderScaledWidth(context, scaledWidth, scaledHeight, 280, 277, armLimit, this.thumbActive, () -> this.renderHintClear(context, scaledWidth, scaledHeight));
        }
    }

    public boolean canIconsClear(double iconsClearValue, double amount, int modulesValue) {
        if (modulesValue != 0) {
            return this.isFlashCopied();
        }
        this.friendsPlayersActive = true;
        if (this.clipboard != null) {
            return this.canFlashArm(iconsClearValue, amount);
        }
        if (!this.barFocusActive) {
            if (this.nanoTimeIconsClear != 0L) {
                return true;
            }
            boolean iconsClearFlag = this.iconsClearActive && this.clearIcons.canMin(iconsClearValue, amount);
            this.clearIcons.canClearModules(iconsClearValue, amount, modulesValue);
            if (!this.iconsClearActive) {
                this.clearIcons.update();
            }
            return iconsClearFlag ? true : this.friendsPlayersHits.canAnimsPress(iconsClearValue, amount);
        }
        if (this.thumbActive) {
            return true;
        }
        if (!MatrixStackUtilsAmount.canFlag(iconsClearValue, amount, PlayersClear.getScaledWidth(280), PlayersClear.getScaledHeight(277), 280.0f, 277.0f)) {
            this.updateFlagThumb();
            return true;
        }
        this.iconsClearAmount = amount;
        this.hintClearHits.canAnimsPress(iconsClearValue, amount);
        return true;
    }

    private void updateFocusMode() {
        String lowerCase = this.append.trim().toLowerCase(Locale.ROOT);
        boolean modePlayersFlag = !lowerCase.isEmpty();
        LinkedHashMap<String, Boolean> linkedHashMap = new LinkedHashMap<String, Boolean>();
        if (modePlayersFlag) {
            MinecraftClient instance = MinecraftClient.getInstance();
            ClientPlayNetworkHandler clientPlayNetworkHandler = instance.getNetworkHandler();
            if (clientPlayNetworkHandler != null) {
                for (PlayerListEntry playerListEntry : clientPlayNetworkHandler.getPlayerList()) {
                    String string = playerListEntry.getProfile() != null ? playerListEntry.getProfile().name() : null;
                    if (string == null || string.isEmpty() || this.friendListBase.canFlag(string) || !string.toLowerCase(Locale.ROOT).contains(lowerCase)) continue;
                    linkedHashMap.putIfAbsent(string, true);
                }
            }
        } else {
            for (String string : this.friendListBase.getItems()) {
                linkedHashMap.put(string, false);
            }
        }
        if (modePlayersFlag == this.modePlayersFlag && !this.focusModeItems.isEmpty()) {
            HashSet<String> hashSet = new HashSet<String>();
            for (String focusModeText3 : linkedHashMap.keySet()) {
                hashSet.add(focusModeText3.toLowerCase(Locale.ROOT));
            }
            Iterator<RowM> iterator = this.focusModeItems.iterator();
            while (iterator.hasNext()) {
                RowM rowM = iterator.next();
                if (rowM.focusModeActive || hashSet.contains(rowM.lowerCase)) continue;
                if (!modePlayersFlag) {
                    rowM.focusModeActive = true;
                    rowM.lastNanoTime = System.nanoTime();
                    continue;
                }
                iterator.remove();
            }
            HashSet<String> hashSet2 = new HashSet<String>();
            for (RowM rowM : this.focusModeItems) {
                if (rowM.focusModeActive) continue;
                hashSet2.add(rowM.lowerCase);
            }
            for (Map.Entry entry : linkedHashMap.entrySet()) {
                String tickx = ((String)entry.getKey()).toLowerCase(Locale.ROOT);
                if (hashSet2.contains(tickx)) continue;
                this.focusModeItems.add(new RowM((String)entry.getKey(), (Boolean)entry.getValue(), -1, 0));
                hashSet2.add(tickx);
            }
        } else {
            this.focusModeItems.clear();
            ++this.rebuildGeneration;
            for (Map.Entry entry : linkedHashMap.entrySet()) {
                this.focusModeItems.add(new RowM((String)entry.getKey(), (Boolean)entry.getValue(), this.rebuildGeneration, this.focusModeItems.size()));
            }
            this.focusModeEntrance.updateTimeFlag();
            this.modePlayersFlag = modePlayersFlag;
        }
    }

    public PlayersClear(FriendListBase friendListBase, int empty, int friendsTabsValue, int playersUserValue, int friendsSearchValue) {
        this.friendsPlayersAnims = new MatrixStackUtilsAmount.Anims();
        this.friendsPlayersEntrance = new MatrixStackUtilsAmount.Entrance();
        this.clearIcons = new ClearIcons(0, 0, 0, 18);
        this.playersMatchItems = new ArrayList<Shown>();
        this.vectorTransformVector2f = new Vector2f();
        this.flashArmHits = new MatrixStackUtilsAmount.Hits();
        this.hintClearHits = new MatrixStackUtilsAmount.Hits();
        this.hintClearAnims = new MatrixStackUtilsAmount.Anims();
        this.focusModeEntrance = new MatrixStackUtilsAmount.Entrance();
        this.focusHintClearEdit = new ClearEdit();
        this.focusModeItems = new ArrayList<RowM>();
        this.friendListBase = friendListBase;
        this.empty = empty;
        this.friendsTabsValue = friendsTabsValue;
        this.playersUserValue = playersUserValue;
        this.friendsSearchValue = friendsSearchValue;
        this.clearIcons.handleModulesSearch("Search friends...");
        this.clearIcons.setModulesSearchFlag(false);
        this.clearIcons.setModulesSearchValue(6);
        this.updateFocusMode();
        this.updateRootFriends();
    }

    public void updateIconsClear() {
        this.clearIcons.update();
    }

    private void handleHintText(String hintText) {
        this.hintText = hintText;
        this.hintTime = System.currentTimeMillis() + 1600L;
    }

    private static boolean isHandleGlfw() {
        return GLFW.glfwGetMouseButton((long)MinecraftClient.getInstance().getWindow().getHandle(), (int)0) == 1;
    }

    private void renderArmFlash(DrawContext context) {
        this.updateScaledMouse();
        float armFlashLimit = PlayersClear.getAmount(this.nanoTimeFlashArm, this.flashArmFlag);
        if (this.flashArmFlag && armFlashLimit >= 1.0f) {
            this.updateFlashCopied();
        } else {
            if (this.armConfirmFlag && System.currentTimeMillis() > this.removedFriendTime) {
                this.armConfirmFlag = false;
            }
            String flashArmText = this.clipboard;
            this.flashArmHits.update();
            int scaledWidth = PlayersClear.getScaledWidth(220);
            int scaledHeight = PlayersClear.getScaledHeight(124);
            this.renderScaledWidth(context, scaledWidth, scaledHeight, 220, 124, armFlashLimit, this.flashArmFlag, () -> this.renderFlashArm(context, scaledWidth, scaledHeight, flashArmText));
        }
    }

    private void handleFlashArm(String copiedFlashText) {
        if (copiedFlashText != null) {
            this.updateFriendsIcons();
            this.clipboard = copiedFlashText;
            this.flashArmFlag = false;
            this.nanoTimeFlashArm = System.nanoTime();
            this.armConfirmFlag = false;
            this.copiedFlashText = null;
            this.hintClearAnims.handle("fp:flash", 0.0f);
            this.hintClearAnims.handle("fp:arm", 0.0f);
        }
    }

    public int getTime() {
        if (System.nanoTime() - this.lastNanoTime > 100000000L) {
            this.updateRootFriends();
        }
        return 28 + this.getMatchPlayers();
    }

    private void updateHintText() {
        this.hintText = null;
        this.hintTime = 0L;
    }

    public boolean isFlashCopied() {
        return this.barFocusActive || this.clipboard != null;
    }

    private void updateFlashArm() {
        if (this.clipboard != null && !this.flashArmFlag) {
            this.flashArmFlag = true;
            this.nanoTimeFlashArm = System.nanoTime();
            this.armConfirmFlag = false;
        }
    }

    private void updateArmClear() {
        long currentMillis = System.currentTimeMillis();
        if (!this.friendListBase.getItems().isEmpty()) {
            if (this.clearArmFlag && currentMillis <= this.clearArmDeadlineMs) {
                if (currentMillis < this.clearArmDeadlineMs - 2500L + 300L) {
                    return;
                }
                this.friendListBase.update();
                this.clearArmFlag = false;
                this.updateFocusMode();
            } else {
                this.clearArmFlag = true;
                this.clearArmDeadlineMs = currentMillis + 2500L;
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderBarThumb(DrawContext context, int barThumbValue, int barThumbLimit, int w, int matrixStackLimit, int mouseY) {
        long nanoTime = System.nanoTime();
        this.focusModeEntrance.isTimeFlag();
        int focusmodeitemsSize = this.focusModeItems.size();
        float[] floats = new float[focusmodeitemsSize];
        float barThumbTotal = 0.0f;
        int barThumbCounter = 0;
        for (int i = 0; i < focusmodeitemsSize; ++i) {
            RowM focusmodeitem = this.focusModeItems.get(i);
            float barThumbValue4 = 1.0f;
            if (focusmodeitem.focusModeActive) {
                barThumbValue4 = 1.0f - MatrixStackUtilsAmount.getAmount3((float)(nanoTime - focusmodeitem.lastNanoTime) / 2.0E8f);
            } else {
                ++barThumbCounter;
            }
            floats[i] = 30.0f * barThumbValue4;
            barThumbTotal += floats[i];
        }
        float max = Math.max(0.0f, barThumbTotal - 150.0f);
        this.barAddedAmount = PlayersClear.getAmount(this.barAddedAmount, 0.0f, max);
        this.barThumbAmount = (float)MatrixIdentifierUtils.getAmount(this.barThumbAmount, this.barAddedAmount, this.thumbHintFlag ? 40.0 : 18.0, MatrixClearUtils.getAmount());
        if (Math.abs(this.barThumbAmount - this.barAddedAmount) < 0.05f) {
            this.barThumbAmount = this.barAddedAmount;
        }
        this.barThumbAmount = PlayersClear.getAmount(this.barThumbAmount, 0.0f, max);
        this.barOfflineFlag = this.barThumbAmount == this.barAddedAmount && barThumbCounter == focusmodeitemsSize;
        this.maxScrollOffset = max;
        float panelOverlayLimit = this.hintClearAnims.getAmount("m:bar", max > 0.0f ? 1.0f : 0.0f, 14.0f);
        float identifierText = (float)w - 6.0f * panelOverlayLimit;
        if (barThumbCounter == 0) {
            if (this.modePlayersFlag) {
                MatrixStackUtilsAmount.renderMatricesPop(context, MatrixStackUtilsAmount.Hits.INSTANCE, this.hintClearAnims, "m:none", barThumbValue, barThumbLimit, w, 150.0f, IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("search"), "No online players match", "Press Enter to add the name anyway.", null, matrixStackLimit, mouseY, null);
            } else {
                MatrixStackUtilsAmount.renderMatricesPop(context, MatrixStackUtilsAmount.Hits.INSTANCE, this.hintClearAnims, "m:empty", barThumbValue, barThumbLimit, w, 150.0f, IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("user"), "No saved players yet", "Type a name above to add one.", null, matrixStackLimit, mouseY, null);
            }
        }
        int barThumbValue7 = mouseY >= barThumbLimit && mouseY <= barThumbLimit + 150 ? matrixStackLimit : -4000;
        context.enableScissor(barThumbValue - 2, barThumbLimit, barThumbValue + w + 2, barThumbLimit + 150);
        try {
            float barThumbTotal2 = (float)barThumbLimit - this.barThumbAmount;
            for (int j = 0; j < focusmodeitemsSize; ++j) {
                float rowBound = barThumbTotal2;
                barThumbTotal2 += floats[j];
                if (floats[j] <= 0.0f || rowBound + 28.0f < (float)barThumbLimit || rowBound > (float)(barThumbLimit + 150)) continue;
                this.renderRowAmount(context, this.focusModeItems.get(j), barThumbValue, rowBound, identifierText, barThumbLimit, barThumbValue7, mouseY, nanoTime);
            }
        } finally {
            context.disableScissor();
        }
        this.focusModeItems.removeIf(nowNs -> nowNs.focusModeActive && (float)(nanoTime - nowNs.lastNanoTime) >= 2.0E8f);
        if (max <= 0.0f) {
            this.thumbAmount = 0.0f;
        } else {
            float thumbAmount = MatrixStackUtilsAmount.getAmount(Math.max(18.0f, 22500.0f / barThumbTotal));
            float matrixStackValue = (float)barThumbLimit + (150.0f - thumbAmount) * (this.barThumbAmount / max);
            if (this.barThumbAmount == this.barAddedAmount) {
                matrixStackValue = MatrixStackUtilsAmount.getAmount(matrixStackValue);
            }
            this.thumbAmount = thumbAmount;
            float matrixPeekValue = barThumbValue + w - 2;
            float cardMatrixFactor = this.hintClearAnims.getAmount("m:thumb", this.thumbHintFlag || MatrixStackUtilsAmount.canFlag(matrixStackLimit, mouseY, matrixPeekValue - 2.0f, barThumbLimit, 6.0f, 150.0f));
            float panelOverlay = KothRoundedUtils.getPanelOverlay(panelOverlayLimit);
            try {
                MatrixPeekUtilsRender.renderMatrixPeek(context, matrixPeekValue, barThumbLimit, 2.0f, 150.0f, 1.0f, MatrixStackUtilsAmount.getValue(-1, 0.05f));
                MatrixPeekUtilsRender.renderMatrixPeek(context, matrixPeekValue, matrixStackValue, 2.0f, thumbAmount, 1.0f, CardMatrixUtils.getValue(MatrixStackUtilsAmount.getValue(-1, 0.24f), MatrixStackUtilsAmount.getValue(MatrixEspUtils.releaseRightValue, 0.92f), cardMatrixFactor));
            } finally {
                KothRoundedUtils.handlePanelOverlay(panelOverlay);
            }
            this.hintClearHits.handle(matrixPeekValue - 2.0f, barThumbLimit, 6.0f, 150.0f, this::updateThumbAmount);
        }
    }

    private static float getAmount(long playersClearValue, boolean playersClearFlag) {
        float playersClearDivisor = (playersClearFlag ? 130.0f : 240.0f) * 1000000.0f;
        return (float)(System.nanoTime() - playersClearValue) / playersClearDivisor;
    }

    private void updateCopiedFlash() {
        try {
            MinecraftClient.getInstance().keyboard.setClipboard(this.clipboard);
            this.copiedFlashText = "Copied";
        } catch (Exception e) {
            this.copiedFlashText = "Copy failed";
        }
        this.flashCopiedDeadline = System.currentTimeMillis() + 1600L;
    }

    private void updateArmClearClearArmTime() {
        this.clearArmTime = 0L;
        this.friendsPlayersAnims.handle(CLEAR_ARM, 0.0f);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void render(DrawContext context, String playersClearText, float playersClearValue, float sideBuildingValue, float sideWalkAmount, float panelOverlayLimit) {
        if (!(panelOverlayLimit <= 0.002f)) {
            float panelOverlay = KothRoundedUtils.getPanelOverlay(panelOverlayLimit);
            try {
                MatrixStackUtilsAmount.renderRoot(context, playersClearText, playersClearValue, sideBuildingValue, sideWalkAmount);
            } finally {
                KothRoundedUtils.handlePanelOverlay(panelOverlay);
            }
        }
    }

    public boolean canBarAdded(double barAddedValue, double heightAmount, double keybindBindValue) {
        if (this.clipboard != null) {
            return true;
        }
        if (this.barFocusActive && !this.thumbActive) {
            this.barAddedAmount = MatrixStackUtilsAmount.getAmount(PlayersClear.getAmount(this.barAddedAmount - (float)keybindBindValue * 30.0f, 0.0f, this.maxScrollOffset));
            return true;
        }
        return false;
    }

    private void renderOnlineDots(DrawContext context, MatrixStackUtilsAmount.Hits hits, Shown shown, String onlineDotsText, int onlineDotsValue, int vectorTransformValue, int identifierText, int matrixStackLimit, int mouseY) {
        VertexTextureFont fontRenderer = MatrixStackUtilsAmount.getFontRenderer();
        Runnable runnable = () -> this.handleTextTime(shown.name());
        boolean onlineDotsFlag = MatrixStackUtilsAmount.canFlag(matrixStackLimit, mouseY, onlineDotsValue, vectorTransformValue, identifierText, 36.0f);
        MatrixStackUtilsAmount.render(context, onlineDotsValue, vectorTransformValue, identifierText, 36.0f, this.friendsPlayersAnims.getAmount(onlineDotsText, onlineDotsFlag), 0.0f, 0.0f);
        hits.handleFlag(onlineDotsValue, vectorTransformValue, identifierText, 36.0f, runnable, this.friendsPlayersAnims, onlineDotsText);
        MatrixStackUtilsAmount.renderReleaseRight(context, shown.name(), onlineDotsValue + 6, (float)vectorTransformValue + 6.0f, 24.0f);
        float matrixStackValue = (float)(onlineDotsValue + 6 + 24) + 8.0f;
        float onlineDotsValue7 = onlineDotsValue + identifierText - 6 - 16;
        String formatText = fontRenderer.formatText(NameProtect.getString(shown.name()), onlineDotsValue7 - 3.0f - matrixStackValue);
        MatrixStackUtilsAmount.handle(formatText, matrixStackValue, MatrixStackUtilsAmount.getAmount((float)vectorTransformValue + 7.0f, 11.0f, 1.0f), -920587);
        MatrixStackUtilsAmount.getAmount(context, shown.online(), shown.online() ? "Online" : "Offline", matrixStackValue, MatrixStackUtilsAmount.getAmount((float)vectorTransformValue + 18.0f, 11.0f, 0.82f));
        MatrixStackUtilsAmount.render(context, hits, this.friendsPlayersAnims, MORE_LABEL + shown.key(), IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("dots"), onlineDotsValue7, (float)vectorTransformValue + 10.0f, 16.0f, 12.0f, matrixStackLimit, mouseY, false, runnable);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderRowAmount(DrawContext context, RowM rowM, float rowValue, float rowBound, float identifierText, int barThumbLimit, int rowValue4, int mouseY, long nanoTime) {
        float rowFactor;
        float panelOverlayLimit;
        float rowLimit = 0.0f;
        boolean rowFlag = true;
        boolean matrixScissorActive2 = true;
        if (rowM.rowGeneration == this.rebuildGeneration) {
            MatrixStackUtilsAmount.Entrance amountFlag = this.focusModeEntrance.getAmountFlag(rowM.rowValue);
            panelOverlayLimit = amountFlag.entranceProgress;
            rowFactor = amountFlag.matrixScissorAmount;
            rowLimit = amountFlag.tabsSettingsAmount;
            rowFlag = amountFlag.activeFlag;
            matrixScissorActive2 = amountFlag.matrixScissorActive;
        } else {
            float matrixStackValue = MatrixStackUtilsAmount.getMax((float)(nanoTime - rowM.nanoTimeRow) / 2.0E8f);
            panelOverlayLimit = MatrixStackUtilsAmount.getAmountForFloat(matrixStackValue / 0.7f);
            rowFactor = 0.965f + 0.035f * MatrixStackUtilsAmount.getAmount(matrixStackValue, 1.1f);
        }
        if (rowM.focusModeActive) {
            float max8 = MatrixStackUtilsAmount.getMax((float)(nanoTime - rowM.lastNanoTime) / 2.0E8f);
            panelOverlayLimit *= 1.0f - MatrixStackUtilsAmount.getMax(max8 / 0.5f);
            rowFactor *= 1.0f - 0.04f * max8;
            rowLimit = 0.0f;
            rowFlag = false;
            matrixScissorActive2 = false;
        }
        if (!(panelOverlayLimit <= 0.002f) || !(rowLimit <= 0.004f)) {
            String offlineTrashText;
            String rowText;
            block14: {
                rowText = ROW + rowM.lowerCase;
                offlineTrashText = ROWBTN + rowM.lowerCase;
                int matrixStackLimit = rowFlag ? rowValue4 : -4000;
                float offlineTrashLimit = this.hintClearAnims.getAmount(rowText, MatrixStackUtilsAmount.canFlag(matrixStackLimit, mouseY, rowValue, rowBound, identifierText, 28.0f));
                boolean translatePush = MatrixStackUtilsAmount.canTranslatePush(context, rowValue + identifierText / 2.0f, rowBound + 14.0f, rowFactor * this.hintClearAnims.getTime(rowText, 0.025f));
                try {
                    if (rowLimit > 0.004f) {
                        MatrixPeekUtilsRender.renderMatrixPeek(context, rowValue, rowBound, identifierText, 28.0f, 6.0f, MatrixStackUtilsAmount.getValue(-1, 0.1f * rowLimit));
                    }
                    if (!(panelOverlayLimit > 0.002f)) break block14;
                    float panelOverlay = KothRoundedUtils.getPanelOverlay(panelOverlayLimit);
                    try {
                        this.renderOfflineTrash(context, rowM, offlineTrashText, rowValue, rowBound, identifierText, offlineTrashLimit, matrixStackLimit, mouseY);
                    } finally {
                        KothRoundedUtils.handlePanelOverlay(panelOverlay);
                    }
                } finally {
                    MatrixStackUtilsAmount.renderPopMatrices(context, translatePush);
                }
            }
            float maxTop = Math.max((float)barThumbLimit, rowBound);
            float min11 = Math.min((float)(barThumbLimit + 150), rowBound + 28.0f);
            if (matrixScissorActive2 && !(min11 <= maxTop)) {
                if (rowM.offlineTrashActive) {
                    this.hintClearHits.handleFlag(rowValue, maxTop, identifierText, min11 - maxTop, () -> this.handleFriendBar(rowM.friendName), this.hintClearAnims, rowText);
                } else {
                    this.hintClearHits.handleFlag(rowValue + identifierText - 16.0f - 9.0f, maxTop, 25.0f, min11 - maxTop, () -> this.handleFriendBase(rowM.friendName), this.hintClearAnims, offlineTrashText);
                }
            }
        }
    }

    private void updateAddedEnter() {
        String trim = this.append.trim();
        if (trim.isEmpty()) {
            this.handleHintText("Enter a player name");
        } else if (this.friendListBase.canFlag(trim)) {
            this.handleHintText("Already added");
        } else {
            this.friendListBase.handle3(trim);
            this.append = "";
            this.barAddedAmount = 0.0f;
            this.updateHintText();
            this.updateFocusMode();
            this.clearIcons.handleSubstringClear("");
            if (!PlayerSkinResolver.isPlayerListed(trim)) {
                this.tabs = 0;
            }
        }
    }

    public boolean canAppendIcons(int appendIconsValue, int scancode, int modifiers) {
        if (this.clipboard != null) {
            if (appendIconsValue == 256) {
                this.updateFlashArm();
            }
            return true;
        }
        if (!this.barFocusActive) {
            if (!this.clearIcons.isClearModulesFlag()) {
                return false;
            }
            this.clearIcons.canClearSubstring(appendIconsValue, scancode, modifiers);
            this.updateRootFriends();
            return true;
        }
        if (this.thumbActive) {
            return true;
        }
        if (appendIconsValue == 256) {
            this.updateFlagThumb();
            return true;
        }
        if (appendIconsValue != 257 && appendIconsValue != 335) {
            if (this.focusEnterFlag && appendIconsValue == 259 && !this.append.isEmpty()) {
                this.append = this.append.substring(0, this.append.length() - 1);
                this.barAddedAmount = 0.0f;
                this.updateHintText();
                this.updateFocusMode();
                this.focusHintClearEdit.updateTime();
            }
            return true;
        }
        this.updateAddedEnter();
        return true;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderFriendsPlayers(DrawContext context, int friendsPlayersValue, int mouseY) {
        boolean flag;
        long nanoTime = System.nanoTime();
        if (this.lastNanoTimeFriendsPlayers != 0L && nanoTime - this.lastNanoTimeFriendsPlayers > 400000000L) {
            this.clearIcons.update();
        }
        this.lastNanoTimeFriendsPlayers = nanoTime;
        if (this.clearIcons.isClearModulesFlag() && PlayersClear.isPressedWindow()) {
            this.clearIcons.update();
        }
        if ((flag = PlayersClear.isHandleGlfw()) && !this.lastFriendsPlayersFlag && !this.friendsPlayersActive) {
            this.clearIcons.update();
        }
        if (!flag) {
            this.friendsPlayersActive = false;
        }
        this.lastFriendsPlayersFlag = flag;
        this.updateRootFriends();
        this.friendsPlayersHits.update();
        boolean timeFlag = this.friendsPlayersEntrance.isTimeFlag();
        int friendsValue = this.tabs + 1;
        for (int i = 0; i < this.playersMatchItems.size(); ++i) {
            friendsValue = friendsValue * 31 + this.playersMatchItems.get(i).key().hashCode();
        }
        if (timeFlag) {
            if (this.friendsFlag && friendsValue == this.friendsValueFriendsPlayers) {
                this.friendsPlayersEntrance.updateTimeFlagEntranceValue();
            } else {
                this.friendsPlayersEntrance.updateTimeFlag();
            }
        } else if (friendsValue != this.friendsValueFriendsPlayers) {
            if (this.tabs == this.friendsPlayersValue && !this.playersMatchItems.isEmpty() && this.playersMatchItems.size() <= this.friendsValue) {
                this.friendsPlayersEntrance.updateTimeFlagEntranceValue();
            } else {
                this.friendsPlayersEntrance.updateTimeFlag();
            }
        }
        this.friendsFlag = false;
        this.friendsValueFriendsPlayers = friendsValue;
        this.friendsValue = this.playersMatchItems.size();
        this.friendsPlayersValue = this.tabs;
        float amountForDrawContextString = MatrixStackUtilsAmount.getAmountForDrawContextString(context, "Friends", this.empty, this.friendsTabsValue, 22.0f);
        if (this.friendsEmptyValue > 0) {
            String valueOf = String.valueOf(this.friendsEmptyValue);
            float scaleValue = amountForDrawContextString + 5.0f;
            MatrixStackUtilsAmount.handlePushScale(valueOf, scaleValue, MatrixStackUtilsAmount.getAmount(this.friendsTabsValue, 22.0f, 0.82f) + 1.25f, 0.82f, -7630437);
            amountForDrawContextString = scaleValue + MatrixStackUtilsAmount.getAmount(valueOf, 0.82f);
        }
        float friendsPlayersValue5 = MatrixStackUtilsAmount.getAmount(context, this.friendsPlayersHits, this.friendsPlayersAnims, "tabs", tabsOnlineTexts, this.tabs, amountForDrawContextString + 10.0f, (float)this.friendsTabsValue, 22.0f, friendsPlayersValue, mouseY, this::handleTabs);
        float friendsTabsValueOffset = (float)this.friendsTabsValue + 2.0f;
        float friendsPlayersValue6 = MatrixStackUtilsAmount.getAmount(context, this.friendsPlayersHits, this.friendsPlayersAnims, "add", "Add", IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("plus"), (float)(this.empty + this.playersUserValue), friendsTabsValueOffset, 18.0f, friendsPlayersValue, mouseY, true, this::updateTextTime);
        if (this.friendsEmptyValue > 0) {
            friendsPlayersValue6 = this.getClearAll(context, friendsPlayersValue6 - 4.0f, friendsPlayersValue, mouseY);
        }
        int ceil7 = (int)Math.ceil(friendsPlayersValue5 + 8.0f);
        int friendsPlayersLimit = Math.min(130, (int)Math.floor(friendsPlayersValue6 - 8.0f) - ceil7);
        boolean bl = this.iconsClearActive = friendsPlayersLimit >= 56;
        if (this.iconsClearActive) {
            this.clearIcons.handleMin(ceil7, Math.round(friendsTabsValueOffset), friendsPlayersLimit, 18);
            this.clearIcons.renderModulesClear(context, friendsPlayersValue, mouseY, 0.0f);
        } else {
            this.clearIcons.update();
        }
        int downloadCommunityValue = this.friendsTabsValue + 22 + 6;
        if (this.friendsEmptyValue == 0) {
            MatrixStackUtilsAmount.renderMatricesPop(context, this.friendsPlayersHits, this.friendsPlayersAnims, "empty", this.empty, downloadCommunityValue, this.playersUserValue, 120.0f, IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("user"), "No saved players", "Add a player and your modules will never target them.", "Add player", friendsPlayersValue, mouseY, this::updateTextTime);
        } else if (this.playersMatchItems.isEmpty()) {
            MatrixStackUtilsAmount.renderMatricesPop(context, this.friendsPlayersHits, this.friendsPlayersAnims, "none", this.empty, downloadCommunityValue, this.playersUserValue, 88.0f, IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("search"), "No players match", this.formatTryDifferent(), null, friendsPlayersValue, mouseY, null);
        } else {
            boolean friendsPlayersFlag = true;
            for (int j = 0; j < this.playersMatchItems.size(); ++j) {
                MatrixStackUtilsAmount.Entrance amountFlag;
                Shown playersmatchitem = this.playersMatchItems.get(j);
                int matrixStackFactor = j % 3;
                int valueForInt = MatrixStackUtilsAmount.getValueForInt(this.empty, this.playersUserValue, 3, 4, matrixStackFactor);
                int materialFactor = MatrixStackUtilsAmount.getValue(this.empty, this.playersUserValue, 3, 4, matrixStackFactor);
                int vectorTransformValue = downloadCommunityValue + j / 3 * 40;
                if (matrixStackFactor == 0) {
                    friendsPlayersFlag = this.canVectorTransform(context, vectorTransformValue);
                }
                if (!friendsPlayersFlag || (amountFlag = this.friendsPlayersEntrance.getAmountFlag(j)).isAmount()) continue;
                float tabsSettingsAmount = amountFlag.tabsSettingsAmount;
                float entranceProgress = amountFlag.entranceProgress;
                MatrixStackUtilsAmount.Hits hits = amountFlag.matrixScissorActive ? this.friendsPlayersHits : MatrixStackUtilsAmount.Hits.INSTANCE;
                int matrixStackLimit = amountFlag.activeFlag ? friendsPlayersValue : this.empty - 4000;
                String friendsPlayersText = CARD + playersmatchitem.key();
                boolean translatePush = MatrixStackUtilsAmount.canTranslatePush(context, (float)valueForInt + (float)materialFactor / 2.0f, (float)vectorTransformValue + 18.0f, amountFlag.matrixScissorAmount * this.friendsPlayersAnims.getTime(friendsPlayersText, 0.025f));
                try {
                    if (tabsSettingsAmount > 0.004f) {
                        float panelOverlay = KothRoundedUtils.getPanelOverlay(tabsSettingsAmount);
                        try {
                            MatrixStackUtilsAmount.render(context, valueForInt, vectorTransformValue, materialFactor, 36.0f, 0.0f, 0.0f, 0.0f);
                        } finally {
                            KothRoundedUtils.handlePanelOverlay(panelOverlay);
                        }
                    }
                    if (!(entranceProgress > 0.002f)) continue;
                    float panelOverlay2 = KothRoundedUtils.getPanelOverlay(entranceProgress);
                    try {
                        this.renderOnlineDots(context, hits, playersmatchitem, friendsPlayersText, valueForInt, vectorTransformValue, materialFactor, matrixStackLimit, mouseY);
                        continue;
                    } finally {
                        KothRoundedUtils.handlePanelOverlay(panelOverlay2);
                    }
                } finally {
                    MatrixStackUtilsAmount.renderPopMatrices(context, translatePush);
                }
            }
        }
    }

    private String formatTryDifferent() {
        boolean differentFlag;
        boolean bl = differentFlag = !this.clearIcons.getSubstring().trim().isEmpty();
        if (this.tabs == 1) {
            return differentFlag ? "Try a different name or switch to All." : "None of your saved players are on this server.";
        }
        return "Try a different name.";
    }

    public boolean canIconsAppend(char ch, int iconsAppendValue) {
        if (this.clipboard != null) {
            return true;
        }
        if (!this.barFocusActive) {
            if (!this.clearIcons.isClearModulesFlag()) {
                return false;
            }
            this.clearIcons.canClearSubstring(ch, iconsAppendValue);
            this.updateRootFriends();
            return true;
        }
        if (this.thumbActive) {
            return true;
        }
        if (this.focusEnterFlag && PlayersClear.canFlag(ch)) {
            this.append = this.append + ch;
            this.barAddedAmount = 0.0f;
            this.updateHintText();
            this.updateFocusMode();
            this.focusHintClearEdit.updateTime();
        }
        return true;
    }

    private void handleFriendBar(String friendBarText) {
        this.friendListBase.handle3(friendBarText);
        this.append = "";
        this.barAddedAmount = 0.0f;
        this.updateFocusMode();
        this.clearIcons.handleSubstringClear("");
    }

    private void handleTextTime(String text) {
        this.playersClearText = text;
        this.playersClearActive = false;
        this.nanoTimeIconsClear = System.nanoTime();
    }

    private static int getScaledWidth(int scaledWidthValue) {
        return (MinecraftClient.getInstance().getWindow().getScaledWidth() - scaledWidthValue) / 2;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderHintClear(DrawContext context, int hintClearValue, int scaledHeight) {
        boolean hintClearFlag;
        VertexTextureFont fontRenderer = MatrixStackUtilsAmount.getFontRenderer();
        int matrixStackLimit = this.thumbActive ? -4000 : this.scaledX;
        int scaledY = this.scaledY;
        int topOffset = hintClearValue + 12;
        int sideWalkAmount = 256;
        int matrixStackValue = topOffset + sideWalkAmount;
        int itemsSize = this.friendListBase.getItems().size();
        int leftOffset = scaledHeight + 12;
        float amountForDrawContextString = MatrixStackUtilsAmount.getAmountForDrawContextString(context, "Friends", topOffset, leftOffset, 16.0f);
        MatrixStackUtilsAmount.handlePushScale(itemsSize + " saved", amountForDrawContextString + 6.0f, MatrixStackUtilsAmount.getAmount(leftOffset, 16.0f, 0.82f) + 1.25f, 0.82f, -7630437);
        MatrixStackUtilsAmount.render(context, this.hintClearHits, this.hintClearAnims, "m:x", IcoGenUtils.getCrossIco(), matrixStackValue - 16, (float)leftOffset + 0.0f, 16.0f, 10.0f, matrixStackLimit, scaledY, false, this::updateFlagThumb);
        boolean bl = hintClearFlag = this.hintText != null && System.currentTimeMillis() < this.hintTime;
        if (hintClearFlag) {
            this.hintIgnoredText = this.hintText;
        }
        float hintClearLimit = this.hintClearAnims.getAmount("m:hint", hintClearFlag ? 1.0f : 0.0f, 16.0f);
        float hintClearValue7 = MatrixStackUtilsAmount.getAmount(leftOffset + 16, 10.0f, 0.82f);
        if (hintClearLimit < 0.998f) {
            MatrixStackUtilsAmount.handlePushScale(PLAYERS_IGNORED_SELECTED, topOffset, hintClearValue7 - 3.0f * hintClearLimit, 0.82f, MatrixStackUtilsAmount.getValue(-7630437, 1.0f - hintClearLimit));
        }
        if (hintClearLimit > 0.002f && this.hintIgnoredText != null) {
            MatrixStackUtilsAmount.handlePushScale(this.hintIgnoredText, topOffset, hintClearValue7 + 3.0f * (1.0f - hintClearLimit), 0.82f, MatrixStackUtilsAmount.getValue(-1750963, hintClearLimit));
        }
        int brownValue = scaledHeight + 46;
        boolean matrixStackFlag = !this.append.trim().isEmpty();
        float hitsValue = MatrixStackUtilsAmount.getAmount(context, this.hintClearHits, this.hintClearAnims, "m:add", "Add", IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("plus"), (float)matrixStackValue, (float)brownValue, 22.0f, 54.0f, matrixStackLimit, scaledY, matrixStackFlag, this::updateAddedEnter);
        if (!matrixStackFlag) {
            this.hintClearHits.handle(hitsValue, (float)brownValue - 1.0f, (float)matrixStackValue - hitsValue, 24.0f, this::updateAddedEnter);
        }
        float identifierText = hitsValue - 6.0f - (float)topOffset;
        float releaseRightBound = this.hintClearAnims.getAmount("m:focus", this.focusEnterFlag ? 1.0f : 0.0f, 16.0f);
        float hintClearValue11 = this.hintClearAnims.getAmount("m:field", MatrixStackUtilsAmount.canFlag(matrixStackLimit, scaledY, topOffset, brownValue, identifierText, 22.0f));
        float releaseRight = MatrixStackUtilsAmount.getReleaseRight(context, topOffset, brownValue, identifierText, 22.0f, IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("search"), releaseRightBound, hintClearValue11, hintClearLimit);
        int abcdefghijklmnopqrstuvwxyzBrown = fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown(brownValue, 22);
        float playersClearValue = (float)topOffset + identifierText - 8.0f - releaseRight;
        String matrixStackText = PlayersClear.formatText(this.append, playersClearValue);
        if (this.append.isEmpty()) {
            MatrixStackUtilsAmount.handle(fontRenderer.formatText(SEARCH_ENTER_PLAYER, playersClearValue), releaseRight, abcdefghijklmnopqrstuvwxyzBrown, MatrixStackUtilsAmount.getValue(-7630437, 0.72f));
        } else {
            MatrixStackUtilsAmount.handle(matrixStackText, releaseRight, abcdefghijklmnopqrstuvwxyzBrown, -920587);
        }
        if (this.focusEnterFlag) {
            int n4 = (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() - 2;
            this.focusHintClearEdit.renderAmountTime(context, releaseRight + (this.append.isEmpty() ? 0.0f : MatrixStackUtilsAmount.getAmount3(matrixStackText) + 1.0f), brownValue + (22 - n4) / 2, n4, MatrixEspUtils.releaseRightValue, MatrixClearUtils.getAmount());
        }
        this.hintClearHits.handle(topOffset, (float)brownValue - 1.0f, identifierText, 24.0f, this::updateEnterFocus);
        float panelOverlayLimit = this.hintClearAnims.getAmount("m:mode", this.modePlayersFlag ? 1.0f : 0.0f, 14.0f);
        PlayersClear.render(context, "Saved players", topOffset, scaledHeight + 77, sideWalkAmount, 1.0f - panelOverlayLimit);
        PlayersClear.render(context, "On this server", topOffset, scaledHeight + 77, sideWalkAmount, panelOverlayLimit);
        this.renderBarThumb(context, topOffset, scaledHeight + 89, sideWalkAmount, matrixStackLimit, scaledY);
        int targetOffset = scaledHeight + 247;
        boolean hintClearFlag3 = itemsSize > 0;
        float hintClearValue16 = this.hintClearAnims.getAmount("m:arm", this.clearArmFlag ? 1.0f : 0.0f, 16.0f);
        float panelOverlay = KothRoundedUtils.getPanelOverlay(0.42f + 0.58f * this.hintClearAnims.getAmount("m:clearable", hintClearFlag3 ? 1.0f : 0.0f, 12.0f));
        try {
            MatrixStackUtilsAmount.getAmount(context, hintClearFlag3 ? this.hintClearHits : MatrixStackUtilsAmount.Hits.INSTANCE, this.hintClearAnims, "m:clear", this.clearArmFlag ? "Confirm clear?" : "Clear all", (float)topOffset, (float)targetOffset, 18.0f, hintClearFlag3 ? matrixStackLimit : -4000, scaledY, true, hintClearValue16, this::updateArmClear);
        } finally {
            KothRoundedUtils.handlePanelOverlay(panelOverlay);
        }
        MatrixStackUtilsAmount.getAmount(context, this.hintClearHits, this.hintClearAnims, "m:close", "Close", (float)matrixStackValue, (float)targetOffset, 18.0f, matrixStackLimit, scaledY, false, this::updateFlagThumb);
    }

    private static boolean canFlag(char playersClearLimit) {
        return playersClearLimit >= 'a' && playersClearLimit <= 'z' || playersClearLimit >= 'A' && playersClearLimit <= 'Z' || playersClearLimit >= '0' && playersClearLimit <= '9' || playersClearLimit == '_';
    }

    private int getMatchPlayers() {
        if (this.friendsEmptyValue == 0) {
            return 120;
        }
        if (this.playersMatchItems.isEmpty()) {
            return 88;
        }
        int matchPlayersValue = (this.playersMatchItems.size() + 3 - 1) / 3;
        return matchPlayersValue * 36 + (matchPlayersValue - 1) * 4;
    }

    private void updateFlagThumb() {
        if (!this.thumbActive) {
            this.thumbActive = true;
            this.nanoTimeFocusHint = System.nanoTime();
            this.focusEnterFlag = false;
            this.thumbHintFlag = false;
            this.clearArmFlag = false;
        }
    }

    private void handleFocusRow(String focusRowText) {
        String lowerCase = focusRowText.toLowerCase(Locale.ROOT);
        for (RowM rowM : this.focusModeItems) {
            if (rowM.focusModeActive || !rowM.lowerCase.equals(lowerCase)) continue;
            rowM.focusModeActive = true;
            rowM.lastNanoTime = System.nanoTime();
            return;
        }
    }

    private static float getAmount(float playersClearLimit, float playersClearLimit2, float playersClearValue) {
        return playersClearLimit < playersClearLimit2 ? playersClearLimit2 : (playersClearLimit > playersClearValue ? playersClearValue : playersClearLimit);
    }

    private boolean canVectorTransform(DrawContext context, int vectorTransformValue) {
        Matrix3x2fStack matrices = context.getMatrices();
        float vectorTransformValue2 = (float)this.empty + (float)this.playersUserValue / 2.0f;
        for (int i = -16; i <= 52; i += 17) {
            matrices.transformPosition(vectorTransformValue2, (float)(vectorTransformValue + i), this.vectorTransformVector2f);
            if (!context.scissorContains(Math.round(this.vectorTransformVector2f.x), Math.round(this.vectorTransformVector2f.y))) continue;
            return true;
        }
        return false;
    }

    private static int getScaledHeight(int scaledHeightValue) {
        return (MinecraftClient.getInstance().getWindow().getScaledHeight() - scaledHeightValue) / 2;
    }

    private void updateFriendRemoved() {
        long currentMillis = System.currentTimeMillis();
        if (this.armConfirmFlag && currentMillis <= this.removedFriendTime) {
            if (currentMillis < this.removedFriendTime - 2500L + 300L) {
                return;
            }
            String friendText = this.clipboard;
            this.friendListBase.handleForString(friendText);
            this.handleFocusRow(friendText);
            this.updateFocusMode();
            this.updateRootFriends();
            this.updateFlashArm();
            DisabledEnabled.getInstance().handleDisabledEnabled("Friend Removed", friendText + " is no longer saved", false);
        } else {
            this.armConfirmFlag = true;
            this.removedFriendTime = currentMillis + 2500L;
        }
    }

    public void handleFriendsUser(int empty, int friendsTabsValue, int playersUserValue, int friendsSearchValue) {
        this.empty = empty;
        this.friendsTabsValue = friendsTabsValue;
        this.playersUserValue = playersUserValue;
        this.friendsSearchValue = friendsSearchValue;
    }

    public void renderFlashCopied(DrawContext context) {
        if (this.clipboard != null) {
            this.renderArmFlash(context);
        }
        if (this.barFocusActive) {
            this.renderFlagArm(context);
        }
    }

    private void updateThumbAmount() {
        this.thumbHintFlag = true;
        this.playersClearAmount = this.iconsClearAmount;
        this.thumbDragStartAmount = this.barThumbAmount;
    }

    private void handleTabs(int tabs) {
        this.tabs = tabs;
        this.updateRootFriends();
    }

    private void updateRootFriends() {
        List<String> list = this.friendListBase.getItems();
        if (list.size() != this.friendsEmptyValue) {
            HashSet<String> hashSet = new HashSet<String>();
            for (String rootFriendsText : list) {
                hashSet.add(rootFriendsText.toLowerCase(Locale.ROOT));
            }
            this.friendsPlayersAnims.handle(rootFriendsText2 -> !rootFriendsText2.startsWith(CARD) && !rootFriendsText2.startsWith(MORE_LABEL) || hashSet.contains(rootFriendsText2.substring(CARD.length())));
        }
        String lowerCase = this.clearIcons.getSubstring().trim().toLowerCase(Locale.ROOT);
        this.playersMatchItems.clear();
        for (String jsonMetadataText : list) {
            boolean rootFriendsFlag = PlayerSkinResolver.isPlayerListed(jsonMetadataText);
            if (this.tabs == 1 && !rootFriendsFlag) continue;
            String lowerCase2 = jsonMetadataText.toLowerCase(Locale.ROOT);
            if (!lowerCase.isEmpty() && !lowerCase2.contains(lowerCase) && !NameProtect.getString(jsonMetadataText).toLowerCase(Locale.ROOT).contains(lowerCase)) continue;
            this.playersMatchItems.add(new Shown(jsonMetadataText, lowerCase2, rootFriendsFlag));
        }
        this.friendsEmptyValue = list.size();
        this.lastNanoTime = System.nanoTime();
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderScaledWidth(DrawContext context, int scaledWidthValue, int scaledHeight, int materialFactor, int scaledWidthValue4, float matrixStackValue, boolean scaledWidthFlag, Runnable runnable) {
        Window window = MinecraftClient.getInstance().getWindow();
        MatrixStackUtilsAmount.render(context, window.getScaledWidth(), window.getScaledHeight(), 0.56f * MatrixStackUtilsAmount.getAmountFloat(matrixStackValue, scaledWidthFlag));
        boolean translatePush = MatrixStackUtilsAmount.canTranslatePush(context, (float)scaledWidthValue + (float)materialFactor / 2.0f, (float)scaledHeight + (float)scaledWidthValue4 / 2.0f, MatrixStackUtilsAmount.getAmount(matrixStackValue, scaledWidthFlag));
        float panelOverlay = KothRoundedUtils.getPanelOverlay(MatrixStackUtilsAmount.getAmountForFloatFlag(matrixStackValue, scaledWidthFlag));
        try {
            MatrixStackUtilsAmount.render(context, scaledWidthValue, scaledHeight, materialFactor, scaledWidthValue4);
            runnable.run();
        } finally {
            KothRoundedUtils.handlePanelOverlay(panelOverlay);
            MatrixStackUtilsAmount.renderPopMatrices(context, translatePush);
        }
    }

    private void updateEnterFocus() {
        this.focusEnterFlag = true;
        this.focusHintClearEdit.updateTime();
    }

    private void renderFlashArm(DrawContext context, int flashArmValue, int scaledHeight, String flashArmText) {
        VertexTextureFont fontRenderer = MatrixStackUtilsAmount.getFontRenderer();
        int flashArmValue3 = this.flashArmFlag ? -4000 : this.scaledX;
        int scaledY = this.scaledY;
        int ctxOffset = flashArmValue + 12;
        int releaseRightBound = 196;
        int flashArmValue5 = ctxOffset + releaseRightBound;
        MatrixStackUtilsAmount.renderReleaseRight(context, flashArmText, ctxOffset, scaledHeight + 12, 36.0f);
        float matrixStackValue = flashArmValue5 - 16;
        MatrixStackUtilsAmount.render(context, this.flashArmHits, this.hintClearAnims, "fp:x", IcoGenUtils.getCrossIco(), matrixStackValue, scaledHeight + 12, 16.0f, 10.0f, flashArmValue3, scaledY, false, this::updateFlashArm);
        float scaleValue = (float)(ctxOffset + 36) + 10.0f;
        boolean flashArmFlag = PlayerSkinResolver.isPlayerListed(flashArmText);
        String formatText = fontRenderer.formatText(NameProtect.getString(flashArmText), (matrixStackValue - 6.0f - scaleValue) / 1.1f);
        MatrixStackUtilsAmount.handlePushScale(formatText, scaleValue, MatrixStackUtilsAmount.getAmount((float)(scaledHeight + 12) + 5.0f, 12.0f, 1.1f), 1.1f, -920587);
        MatrixStackUtilsAmount.getAmount(context, flashArmFlag, flashArmFlag ? "Online" : "Offline", scaleValue, MatrixStackUtilsAmount.getAmount((float)(scaledHeight + 12) + 19.0f, 11.0f, 0.82f));
        MatrixPeekUtilsRender.renderMatrixPeek(context, ctxOffset, scaledHeight + 58, releaseRightBound, MatrixPeekUtilsRender.getAmount(), CardMatrixUtils.getValueInt());
        boolean flashArmFlag2 = this.copiedFlashText != null && System.currentTimeMillis() < this.flashCopiedDeadline;
        float flashArmValue8 = this.hintClearAnims.getAmount("fp:flash", flashArmFlag2 ? 1.0f : 0.0f, 16.0f);
        int leftOffset = scaledHeight + 68;
        MatrixStackUtilsAmount.getAmount(context, this.flashArmHits, this.hintClearAnims, "fp:copy", flashArmFlag2 ? this.copiedFlashText : "Copy name", flashArmValue5, (float)leftOffset, 20.0f, (float)releaseRightBound, flashArmValue3, scaledY, false, flashArmValue8, this::updateCopiedFlash);
        float matrixStackLimit = this.hintClearAnims.getAmount("fp:arm", this.armConfirmFlag ? 1.0f : 0.0f, 16.0f);
        MatrixStackUtilsAmount.getAmount(context, this.flashArmHits, this.hintClearAnims, "fp:remove", this.armConfirmFlag ? "Confirm remove?" : "Remove from friends", flashArmValue5, (float)(leftOffset + 20 + 4), 20.0f, (float)releaseRightBound, flashArmValue3, scaledY, true, matrixStackLimit, this::updateFriendRemoved);
    }

    private float getClearAll(DrawContext context, float playersClearValue, int matrixStackLimit, int mouseY) {
        float materialFactor = 18.0f;
        float releaseRightValue = playersClearValue - materialFactor;
        float matrixStackValue = (float)this.friendsTabsValue + (22.0f - materialFactor) / 2.0f;
        float playersClearValue7 = releaseRightValue - 2.0f;
        float playersClearFactor = (float)Math.ceil(MatrixStackUtilsAmount.getAmount(CLEAR_ALL, 0.82f)) + 14.0f;
        float deltaVar = playersClearValue7 - playersClearFactor;
        boolean playersClearFlag = System.currentTimeMillis() < this.clearArmTime;
        float playersClearLimit = this.friendsPlayersAnims.getAmount(CLEAR_ARM, playersClearFlag ? 1.0f : 0.0f, 18.0f);
        if (playersClearLimit > 0.01f) {
            float max8 = Math.max(10.0f, playersClearFactor * playersClearLimit);
            float matrixPeekValue = playersClearLimit >= 1.0f ? deltaVar : playersClearValue7 - max8;
            float max10 = MatrixStackUtilsAmount.getMax(playersClearLimit / 0.35f);
            float amountForFloat = MatrixStackUtilsAmount.getAmountForFloat((playersClearLimit - 0.86f) / 0.14f);
            MatrixPeekUtilsRender.renderForDrawContextFloat(context, matrixPeekValue, matrixStackValue, playersClearValue7 - matrixPeekValue, materialFactor, 5.0f, MatrixStackUtilsAmount.getValue(-1750963, 0.13f * max10), MatrixStackUtilsAmount.getValue(-1750963, 0.42f * max10));
            if (amountForFloat > 0.01f) {
                MatrixStackUtilsAmount.handlePushScale(CLEAR_ALL, deltaVar + 7.0f, MatrixStackUtilsAmount.getAmount(matrixStackValue, materialFactor, 0.82f) + 3.0f * (1.0f - amountForFloat), 0.82f, MatrixStackUtilsAmount.getValue(CardMatrixUtils.getValue(-1750963, -1, 0.18), amountForFloat));
            }
        }
        if (playersClearFlag) {
            this.friendsPlayersHits.handle(deltaVar, matrixStackValue - 1.0f, playersClearValue - deltaVar, materialFactor + 2.0f, this::updateFriendsSaved);
        }
        MatrixStackUtilsAmount.renderReleaseRight(context, this.friendsPlayersHits, this.friendsPlayersAnims, "clear", IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("trash"), releaseRightValue, matrixStackValue, materialFactor, 12.0f, matrixStackLimit, mouseY, true, playersClearLimit, this::updateFriendsSaved);
        return deltaVar;
    }

    private static final class RowM {
        boolean focusModeActive = false;
        final int rowGeneration;
        long lastNanoTime = 0L;
        final String lowerCase;
        final long nanoTimeRow = System.nanoTime();
        final int rowValue;
        final boolean offlineTrashActive;
        final String friendName;

        RowM(String key, boolean value, int value2, int value3) {
            this.friendName = key;
            this.lowerCase = key.toLowerCase(Locale.ROOT);
            this.offlineTrashActive = value;
            this.rowGeneration = value2;
            this.rowValue = value3;
        }
    }

    private record Shown(String name, String key, boolean online) {
    }
}

