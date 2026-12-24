package dev.koth.client;

import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.ui.screen.KothDashboard;

import java.util.ArrayList;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class KothClient implements ClientModInitializer {
    private static KothSettings settings;
    private static KothCatalog catalog;
    /** Current KOTH accent (for ported visuals that follow the theme). */
    public static int accent() { return settings == null ? 0xFF9B7BFF : settings.accent(); }

    /** Loaded settings, or null before the client initialised. */
    public static KothSettings settings() { return settings; }

    /** Loaded module and theme catalog, or null before the client initialised. */
    public static KothCatalog catalog() { return catalog; }

    /** Opens the active KOTH GUI (Dashboard or Dropdown) over {@code parent} (returns to it on close). */
    public static void openDashboard(Screen parent) {
        if (settings != null && catalog != null) openDashboard(MinecraftClient.getInstance(), parent);
    }

    /** Opens the KOTH Orbit GUI directly over {@code parent} (it becomes the main GUI). */
    public static void openOrbit(Screen parent) {
        if (settings != null && catalog != null) openOrbit(MinecraftClient.getInstance(), parent);
    }

    /** Opens the KOTH Dropdown GUI directly over {@code parent}. */
    public static void openDropdown(Screen parent) {
        if (settings != null && catalog != null) openDropdown(MinecraftClient.getInstance(), parent);
    }

    private static void openDashboard(MinecraftClient client, Screen parent) {
        if (client.currentScreen instanceof DashboardBase) return;
        // World GUI: in game, the Dashboard opens as a panel in front of you (the open key closes it again).
        if (!dev.koth.KothEdition.PVP && parent == null && settings.preferences.worldGui && "Dashboard".equals(settings.preferences.guiStyle)
            && client.world != null && client.player != null && client.currentScreen == null) {
            dev.koth.ui.world.DashboardHologram.toggle(settings);
            return;
        }
        if ("PvP".equals(settings.preferences.guiStyle)) {
            client.setScreen(new dev.koth.ui.screen.KothPvpGui(settings, KothRuntimeModules.catalog(catalog), parent));
        } else if ("Dropdown".equals(settings.preferences.guiStyle)) {
            client.setScreen(new KothDropdownGui(settings, KothRuntimeModules.catalog(catalog), parent));
        } else if ("Orbit".equals(settings.preferences.guiStyle)) {
            client.setScreen(new dev.koth.ui.screen.KothOrbitGui(settings, KothRuntimeModules.catalog(catalog), parent));
        } else {
            client.setScreen(new KothDashboard(settings, KothRuntimeModules.catalog(catalog), parent));
        }
    }

    private static void openDropdown(MinecraftClient client, Screen parent) {
        if (client.currentScreen instanceof KothDropdownGui) return;
        dev.koth.ui.world.DashboardHologram.close();
        settings.preferences.guiStyle = "Dropdown";
        settings.save();
        client.setScreen(new KothDropdownGui(settings, KothRuntimeModules.catalog(catalog), parent));
    }

    /** Opens the KOTH PvP GUI directly over {@code parent} (it becomes the main GUI). */
    public static void openPvp(Screen parent) {
        if (settings == null || catalog == null) return;
        var client = MinecraftClient.getInstance();
        if (client.currentScreen instanceof dev.koth.ui.screen.KothPvpGui) return;
        dev.koth.ui.world.DashboardHologram.close();
        settings.preferences.guiStyle = "PvP";
        settings.save();
        client.setScreen(new dev.koth.ui.screen.KothPvpGui(settings, KothRuntimeModules.catalog(catalog), parent));
    }

    /** Leaves the PvP GUI for the Dashboard (it becomes the main GUI again). */
    public static void openClassicDashboard(Screen parent) {
        if (settings == null || catalog == null) return;
        settings.preferences.guiStyle = "Dashboard";
        settings.save();
        MinecraftClient.getInstance().setScreen(new KothDashboard(settings, KothRuntimeModules.catalog(catalog), parent));
    }

    private static void openOrbit(MinecraftClient client, Screen parent) {
        if (client.currentScreen instanceof dev.koth.ui.screen.KothOrbitGui) return;
        dev.koth.ui.world.DashboardHologram.close();
        settings.preferences.guiStyle = "Orbit";
        settings.save();
        client.setScreen(new dev.koth.ui.screen.KothOrbitGui(settings, KothRuntimeModules.catalog(catalog), parent));
    }

    /** Menus where the open key brings up the GUI; text and inventory screens keep the key for themselves. */
    private static boolean opensDashboard(Screen screen) {
        return !(screen instanceof DashboardBase || screen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen
            || screen instanceof net.minecraft.client.gui.screen.ChatScreen || screen instanceof net.minecraft.client.gui.screen.option.KeybindsScreen
            || screen instanceof net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen || screen instanceof net.minecraft.client.gui.screen.ingame.BookEditScreen);
    }

    public static void openFromModuleRuntime(MinecraftClient client) {
        if (settings != null && catalog != null) openDashboard(client, null);
    }

    public static void openFromModuleRuntime() {
        openFromModuleRuntime(MinecraftClient.getInstance());
    }

    public static Screen moduleDashboard() {
        return moduleDashboard(null);
    }

    public static Screen moduleDashboard(Object source) {
        if (settings == null || catalog == null) return null;
        String target = KothRuntimeModules.runtimeModuleName(source);
        if ("PvP".equals(settings.preferences.guiStyle)) {
            var pvp = new dev.koth.ui.screen.KothPvpGui(settings, KothRuntimeModules.catalog(catalog), null);
            pvp.focusModule(target);
            return pvp;
        }
        if ("Dropdown".equals(settings.preferences.guiStyle)) {
            var dropdown = new KothDropdownGui(settings, KothRuntimeModules.catalog(catalog), null);
            dropdown.focusModule(target);
            return dropdown;
        }
        if ("Orbit".equals(settings.preferences.guiStyle)) {
            var orbit = new dev.koth.ui.screen.KothOrbitGui(settings, KothRuntimeModules.catalog(catalog), null);
            orbit.focusModule(target);
            return orbit;
        }
        var dashboard = new KothDashboard(settings, KothRuntimeModules.catalog(catalog), null);
        dashboard.focusModule(target);
        return dashboard;
    }

    @Override
    public void onInitializeClient() {
        dev.koth.config.KothSafeMode.begin();
        // Pictures are read from memory; the default writes each one to a temporary file first, on the render thread.
        javax.imageio.ImageIO.setUseCache(false);
        KothAutoTest.init();
        settings = new KothSettings();
        dev.koth.addon.fx.KothPortedVisuals.init();
        dev.koth.ui.menu.KothServerSwitcher.init();
        ClientTickEvents.END_CLIENT_TICK.register(client -> dev.koth.ui.menu.KothStarBoard.tick());
        // World GUI and app panel: not in the PvP edition.
        if (!dev.koth.KothEdition.PVP) {
            ClientTickEvents.END_CLIENT_TICK.register(dev.koth.ui.world.DashboardHologram::tick);
            net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.END_MAIN.register(dev.koth.ui.world.DashboardHologram::renderWorld);
            ClientTickEvents.END_CLIENT_TICK.register(dev.koth.ui.world.AppWindowPanel::tick);
            net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.END_MAIN.register(dev.koth.ui.world.AppWindowPanel::renderWorld);
        }
        var category = KeyBinding.Category.create(Identifier.of("kothclient", "controls"));
        var open = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kothclient.open", GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        var alternate = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kothclient.open_alternate", GLFW.GLFW_KEY_F7, category));
        var openDropdownKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kothclient.open_dropdown", GLFW.GLFW_KEY_UNKNOWN, category));
        var openOrbitKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kothclient.open_orbit", GLFW.GLFW_KEY_UNKNOWN, category));
        // Unbound by default: shows the last program (Spotify unless another was chosen) as a panel in the world.
        if (!dev.koth.KothEdition.PVP) {
            var appPanelKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kothclient.app_panel", GLFW.GLFW_KEY_UNKNOWN, category));
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                while (appPanelKey.wasPressed()) {
                    if (client.player != null && client.currentScreen == null && dev.koth.ui.world.AppWindowPanel.supported()) {
                        dev.koth.ui.world.AppWindowPanel.toggle();
                    }
                }
            });
        }
        // Unbound by default: set it in Controls to cycle through your saved configs in game.
        var nextConfig = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.kothclient.next_config", GLFW.GLFW_KEY_UNKNOWN, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (nextConfig.wasPressed()) {
                var names = new ArrayList<>(settings.preferences.profiles.keySet());
                if (names.isEmpty()) { settings.notices.add("config", "No saved configs yet", false); continue; }
                int index = names.indexOf(settings.preferences.loadedConfig);
                String next = names.get((index + 1) % names.size());
                try {
                    boolean ok = settings.loadConfig(next);
                    settings.notices.add("config", ok ? "Config: " + next : "Could not load " + next, ok);
                    if (ok) KothUiSounds.panelOpen();
                } catch (java.io.IOException missing) {
                    KothUiSounds.reject();
                }
            }
        });
        KothHud hud = new KothHud(settings);
        KothArrayList arrayList = new KothArrayList(settings);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            KothCapture.close();
            SkyEffectController.close();
            settings.notices.close();
            hud.close();
            arrayList.close();
            dev.koth.config.KothSafeMode.end();
        });
        hud.register();
        arrayList.register();
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> { if (settings.preferences.streamproof && !KothCapture.active()) KothCapture.toggle(); });
        catalog = KothCatalog.read();
        KothRuntimeModules.register(settings, category, catalog);
        KothWings.register();
        KothHalo.register();
        // The GUI opens from any menu (title, server list, worlds, options, pause...), not only in a world.
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!opensDashboard(screen)) return;
            ScreenKeyboardEvents.allowKeyPress(screen).register((parent, key) -> {
                if (openDropdownKey.matchesKey(key)) {
                    if (parent.getFocused() instanceof net.minecraft.client.gui.widget.TextFieldWidget) return true;
                    openDropdown(client, parent);
                    return false;
                }
                if (openOrbitKey.matchesKey(key)) {
                    if (parent.getFocused() instanceof net.minecraft.client.gui.widget.TextFieldWidget) return true;
                    openOrbit(client, parent);
                    return false;
                }
                if (!open.matchesKey(key) && !alternate.matchesKey(key)) return true;
                if (parent.getFocused() instanceof net.minecraft.client.gui.widget.TextFieldWidget) return true;
                openDashboard(client, parent);
                return false;
            });
            if (screen instanceof TitleScreen) {
                dev.koth.ui.menu.KothMenus.welcomeOnce();
                net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(net.minecraft.client.gui.widget.ButtonWidget.builder(
                    net.minecraft.text.Text.literal("KOTH"), button -> openDashboard(client, screen))
                    .dimensions(6, 6, 48, 20).build());
                // Classic title screen: one click brings the KOTH menu back.
                net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(net.minecraft.client.gui.widget.ButtonWidget.builder(
                    net.minecraft.text.Text.literal("KOTH menu"), button -> {
                        settings.preferences.customMenu = true;
                        settings.save();
                        client.setScreen(new dev.koth.ui.menu.KothTitleScreen());
                    }).dimensions(58, 6, 64, 20).build());
            }
        });
        // Dev only: -Dkoth.devPage=Configs opens the GUI on that page once in-game (for screenshots). No effect otherwise.
        String devPage = System.getProperty("koth.devPage");
        if (devPage != null) {
            int[] wait = {0};
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (wait[0] < 0 || client.player == null) return;
                if (++wait[0] < 80) return;
                wait[0] = -1;
                if (devPage.equals("Configs") && settings.preferences.profiles.isEmpty()) {
                    for (String name : new String[]{"Crystal PvP", "Mace Main", "Legit Closet"}) {
                        try { settings.createConfig(name); } catch (java.io.IOException ignored) {}
                    }
                }
                if (devPage.equals("Dropdown")) {
                    openDropdown(client, null);
                } else if (devPage.equals("Orbit")) {
                    openOrbit(client, null);
                } else {
                    openDashboard(client, null);
                    if (client.currentScreen instanceof KothDashboard dashboard) dashboard.showPage(devPage);
                }
            });
        }
        // Session time on the KOTH pause card.
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
            dev.koth.ui.menu.KothPauseOverlay.joinedAt = System.currentTimeMillis());
        ClientTickEvents.END_CLIENT_TICK.register(client -> KothDiscordProfile.tick(client, settings, () ->
            (int)KothRuntimeModules.catalog(catalog).modules().stream().filter(entry -> KothRuntimeModules.enabled(entry.name())).count()));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean openPressed = open.wasPressed() | alternate.wasPressed();
            boolean dropdownPressed = openDropdownKey.wasPressed();
            boolean orbitPressed = openOrbitKey.wasPressed();
            if (dropdownPressed && client.player != null && client.currentScreen == null) {
                openDropdown(client, null);
            } else if (orbitPressed && client.player != null && client.currentScreen == null) {
                openOrbit(client, null);
            } else if (openPressed && client.player != null && client.currentScreen == null) {
                openDashboard(client, null);
            }
        });
    }
}
