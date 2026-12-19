/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine;

import dev.koth.client.KothClient;
import dev.koth.engine.categories.bots.AutoBuilder;
import dev.koth.engine.categories.donutsmp.GamblingRigger;
import dev.koth.engine.categories.settings.GUISettings;
import dev.koth.engine.categories.visuals.ShowHUD;
import dev.koth.engine.config.ClientFonts;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DiscordRichPresence;
import dev.koth.engine.config.KeybindSetting;
import dev.koth.engine.config.ModuleConfigAutosave;
import dev.koth.engine.core.LicenseRuntime;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.entity.ClientThreadUtils;
import dev.koth.engine.gui.AcBanner;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.gui.OfflineAccountsScreen;
import dev.koth.engine.render.BlockStateHelper;
import dev.koth.engine.render.FillDraw;
import dev.koth.engine.render.FrustumUtils;
import dev.koth.engine.render.GhostBuilderUtils;
import dev.koth.engine.render.KothRoundedUtils;
import dev.koth.engine.render.MatrixEspUtils;
import dev.koth.engine.render.QueueCommand;
import dev.koth.engine.render.VertexBuilderUtils;
import dev.koth.engine.render.VertexTextureFont;
import dev.koth.engine.utils.AutoYourUtils;
import dev.koth.engine.utils.ConnectionTimeUtils;
import dev.koth.engine.utils.DirExtractionUtils;
import dev.koth.engine.utils.EntityDamageUtils;
import dev.koth.engine.utils.InventoryPlayerUtils;
import dev.koth.engine.utils.PageRaltUtils;
import dev.koth.engine.utils.PngIcons;
import dev.koth.engine.utils.SusOwnCheck;
import dev.koth.engine.utils.ToggleSanitizedUtils;
import dev.koth.engine.utils.Utils170;
import dev.koth.engine.utils.visualfx.AngelWings;
import dev.koth.engine.utils.visualfx.Constellations;
import dev.koth.engine.utils.visualfx.DepthOfField;
import dev.koth.engine.utils.visualfx.DynamicMist;
import dev.koth.engine.utils.visualfx.DynamicReflections;
import dev.koth.engine.utils.visualfx.FallingLeaves;
import dev.koth.engine.utils.visualfx.Footsteps;
import dev.koth.engine.utils.visualfx.LandingFX;
import dev.koth.engine.utils.visualfx.MeteorShower;
import dev.koth.engine.utils.visualfx.PollenDrift;
import dev.koth.engine.utils.visualfx.Shockwave;
import dev.koth.engine.utils.visualfx.VisualQuality;
import dev.koth.engine.utils.visualfx.WindFX;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.ingame.Generic3x3ContainerScreen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.text.Text;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

public class KothEngine
implements ClientModInitializer {
    public static ClientFonts fontManager;
    private static final Map<Module, Boolean> keyDown;
    private static boolean guiKeyWasPressed;

    private static boolean ownsKeyAsSetting(Module Module2, int ownsAsValue) {
        for (ConfigSetting autoEspBase : Module2.getSettings()) {
            KeybindSetting keybindBase;
            if (!(autoEspBase instanceof KeybindSetting) || !(keybindBase = (KeybindSetting)autoEspBase).isGlobalHotkey() || !ToggleSanitizedUtils.canFlag(ownsAsValue, keybindBase.getKeyCode())) continue;
            return true;
        }
        return false;
    }

    private static boolean isBindPressed(Window window, int bindDownValue) {
        if (bindDownValue < 0) {
            return false;
        }
        return PageRaltUtils.canFlag(bindDownValue) ? GLFW.glfwGetMouseButton((long)window.getHandle(), (int)PageRaltUtils.getValue(bindDownValue)) == 1 : InputUtil.isKeyPressed((Window)window, (int)bindDownValue);
    }

    public static VertexTextureFont fontRenderer() {
        return fontManager.getLargeFont();
    }

    private static void pollContainerBind(Window window, Module Module2) {
        int pollContainerLimit = Module2.getBindKey();
        if (pollContainerLimit >= 0 && !KothEngine.ownsKeyAsSetting(Module2, pollContainerLimit)) {
            boolean bindPressed = KothEngine.isBindPressed(window, pollContainerLimit);
            boolean orDefault = keyDown.getOrDefault(Module2, false);
            keyDown.put(Module2, bindPressed);
            if (Module2.isEnabled() || !AutoYourUtils.isContains(Module2) || AutoYourUtils.isContainsPVP_CRYSTAL_SET(Module2)) {
                if (Module2.getBindMode() == Module.BindMode.HOLD) {
                    if (bindPressed && !orDefault) {
                        Module2.setEnabled(true);
                    } else if (!bindPressed && orDefault) {
                        Module2.setEnabled(false);
                    }
                } else if (bindPressed && !orDefault) {
                    Module2.toggle();
                }
            }
        } else {
            keyDown.put(Module2, false);
        }
    }

    public void onInitializeClient() {
        LicenseRuntime.initialize();
        fontManager = new ClientFonts();
        ModuleRegistry.registerAllModules();
        MeteorShower.init();
        Constellations.init();
        PollenDrift.init();
        LandingFX.init();
        VisualQuality.init();
        Footsteps.init();
        AngelWings.init();
        FallingLeaves.init();
        WindFX.init();
        DynamicMist.init();
        DepthOfField.init();
        DynamicReflections.init();
        Shockwave.init();
        DiscordRichPresence.startPresenceUpdates();
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> DiscordRichPresence.shutdownPresence());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> SusOwnCheck.saveOnShutdown());
        ClientPlayConnectionEvents.DISCONNECT.register((client, handler) -> BlockStateHelper.updateHashOpen());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            Module patt0$temp = ModuleRegistry.getModule(AutoBuilder.class);
            if (patt0$temp instanceof AutoBuilder) {
                AutoBuilder autoBuilder = (AutoBuilder)patt0$temp;
                autoBuilder.leaveMultiplayerSession();
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ConnectionTimeUtils.update2();
            EntityDamageUtils.updateTime();
            ClientThreadUtils.updateDequeFlag();
            InventoryPlayerUtils.updateTimeSelected();
        });
        GhostBuilderUtils.update();
        WorldRenderEvents.END_EXTRACTION.register(context -> FrustumUtils.handleFrustum(context.frustum()));
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (!DirExtractionUtils.isFlag()) {
                MinecraftClient instance = MinecraftClient.getInstance();
                if (instance.world != null && instance.player != null) {
                    float tickProgress = instance.getRenderTickCounter().getTickProgress(false);
                    QueueCommand queueCommand = new QueueCommand(context.matrices(), new Matrix4f(), tickProgress);
                    queueCommand.commandQueue = context.commandQueue();
                    ModuleRegistry.dispatchRender3D(queueCommand);
                    VertexBuilderUtils.updateDrawImmediate();
                }
            }
        });
        ScreenEvents.AFTER_INIT.register((screen, client, scaledWidth, scaledHeight) -> {
            if (client instanceof TitleScreen) {
                Screens.getButtons((Screen)client).add(ButtonWidget.builder((Text)Text.literal((String)"Offline accounts"), button -> screen.setScreen((Screen)new OfflineAccountsScreen(client))).dimensions(8, 8, 120, 20).build());
            }
            if (client instanceof Generic3x3ContainerScreen) {
                Generic3x3ContainerScreen generic3x3ContainerScreen = (Generic3x3ContainerScreen)client;
                GamblingRigger gamblingRigger = (GamblingRigger)ModuleRegistry.getModule(GamblingRigger.class);
                if (gamblingRigger != null) {
                    FillDraw fillDraw = new FillDraw((HandledScreen<?>)generic3x3ContainerScreen, gamblingRigger);
                    ScreenEvents.afterRender((Screen)client).register((screen2, context2, ctx, initializeClientValue, panel) -> { if (!dev.koth.hud.KothCapture.publicPass()) fillDraw.renderGamblingRigger(context2, ctx, initializeClientValue); });
                    ScreenMouseEvents.allowMouseClick((Screen)client).register((screen3, panel) -> !fillDraw.canGamblingRigger(panel.x(), panel.y(), panel.button()));
                }
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!DirExtractionUtils.isFlag()) {
                int initializeClientLimit;
                ModuleRegistry.onEndClientTick();
                ModuleConfigAutosave.saveIfPendingAndDue();
                GUISettings guiSettings = (GUISettings)ModuleRegistry.getModule(GUISettings.class);
                if (guiSettings != null && client.currentScreen == null && client.player != null && (initializeClientLimit = guiSettings.getBindKey()) >= 0) {
                    Window window = client.getWindow();
                    boolean bindPressed = KothEngine.isBindPressed(window, initializeClientLimit);
                    if (bindPressed && !guiKeyWasPressed) {
                        boolean openImportedGui;
                        boolean bl = openImportedGui = InputUtil.isKeyPressed((Window)window, (int)341) || InputUtil.isKeyPressed((Window)window, (int)345);
                        if (openImportedGui) {
                            client.setScreen(GUISettings.isInstanceBase() ? KothClient.moduleDashboard() : KothClient.moduleDashboard());
                        } else {
                            KothClient.openFromModuleRuntime();
                        }
                    }
                    guiKeyWasPressed = bindPressed;
                }
                if (client.currentScreen == null) {
                    Window window2 = client.getWindow();
                    for (Module getItem : PngIcons.getInstance().getItems()) {
                        int iIIilIIiiIIi;
                        if (getItem instanceof GUISettings || (iIIilIIiiIIi = getItem.getBindKey()) >= 0 && KothEngine.ownsKeyAsSetting(getItem, iIIilIIiiIIi) || iIIilIIiiIIi < 0) continue;
                        boolean botCrystalValue = KothEngine.isBindPressed(window2, iIIilIIiiIIi);
                        boolean orDefault = keyDown.getOrDefault(getItem, false);
                        keyDown.put(getItem, botCrystalValue);
                        if (botCrystalValue && !orDefault && !getItem.isEnabled() && AutoYourUtils.isContains(getItem) && !AutoYourUtils.isContainsPVP_CRYSTAL_SET(getItem)) {
                            client.setScreen(KothClient.moduleDashboard((Object)getItem));
                            continue;
                        }
                        if (getItem.getBindMode() == Module.BindMode.HOLD) {
                            if (botCrystalValue && !orDefault) {
                                getItem.setEnabled(true);
                                continue;
                            }
                            if (botCrystalValue || !orDefault) continue;
                            getItem.setEnabled(false);
                            continue;
                        }
                        if (!botCrystalValue || orDefault) continue;
                        getItem.toggle();
                    }
                } else {
                    boolean isGenericContainerScreen = client.currentScreen instanceof GenericContainerScreen;
                    for (Module Module2 : PngIcons.getInstance().getItems()) {
                        if (isGenericContainerScreen && Module2.requiresContainerBindPolling()) {
                            KothEngine.pollContainerBind(client.getWindow(), Module2);
                            continue;
                        }
                        if (Module2.getBindMode() == Module.BindMode.HOLD && Module2.isEnabled()) {
                            Module2.setEnabled(false);
                        }
                        keyDown.put(Module2, false);
                    }
                    guiKeyWasPressed = false;
                }
            }
        });
        HudRenderCallback.EVENT.register((tick, ctx) -> {
            if (dev.koth.hud.KothCapture.publicPass()) return;
            if (!DirExtractionUtils.isFlag()) {
                Utils170.update();
                if (MatrixEspUtils.isFlag()) {
                    MatrixEspUtils.updateFlagTime();
                }
                MinecraftClient instance2 = MinecraftClient.getInstance();
                fontManager.setMatrixStack(null);
                KothRoundedUtils.update();
                try {
                    Module patt0$temp;
                    boolean initializeClientFlag3 = ShowHUD.isFlag();
                    if (!initializeClientFlag3) {
                        DisabledEnabled.getInstance().renderScaledWindow(tick);
                    }
                    if ((patt0$temp = ModuleRegistry.getModule(ShowHUD.class)) instanceof ShowHUD) {
                        ShowHUD showHUD = (ShowHUD)patt0$temp;
                        showHUD.renderScaledMatrices(tick);
                    }
                    if (initializeClientFlag3) {
                        DisabledEnabled.getInstance().renderScaledWindow(tick);
                    }
                    AcBanner.renderScaledWindow(tick);
                } finally {
                    KothRoundedUtils.updateBufferCloseCount();
                }
            }
        });
    }

    static {
        keyDown = new HashMap<Module, Boolean>();
        guiKeyWasPressed = false;
    }
}

