package dev.koth.client;

import dev.koth.module.KothRuntimeModules;
import dev.koth.ui.screen.KothDashboard;
import dev.koth.ui.screen.KothDropdownGui;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.util.ScreenshotRecorder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Developer check, never on for players: only with {@code -Dkoth.autotest=<world folder>} (gradle prodClient
 * -PprodTest=<world>). Takes screenshots of the title screen, the HUD in that world, the Dashboard and the Dropdown at
 * every GUI scale the window allows, into screenshots/autotest-*.png, logs the average FPS per step, then quits.
 */
public final class KothAutoTest {
    private static final Logger LOG = LoggerFactory.getLogger("KOTH autotest");
    private static final String WORLD = System.getProperty("koth.autotest");

    private record Step(String name, Runnable action, int waitTicks) {}

    private static final List<Step> steps = new ArrayList<>();
    private static int index, wait, frames;
    private static long started;
    private static boolean planned;

    private KothAutoTest() {}

    public static void init() {
        if (WORLD == null || WORLD.isBlank()) return;
        LOG.info("Autotest on, world {}", WORLD);
        ClientTickEvents.END_CLIENT_TICK.register(KothAutoTest::tick);
    }

    private static int maxScale(MinecraftClient client) {
        return client.getWindow().calculateScaleFactor(0, client.forcesUnicodeFont());
    }

    private static void scale(MinecraftClient client, int scale) {
        client.options.getGuiScale().setValue(scale);
        client.onResolutionChanged();
    }

    private static void shot(MinecraftClient client, String name) {
        LOG.info("shot {} gui={} fb={}x{} scaled={}x{} fps~{}", name, client.options.getGuiScale().getValue(),
            client.getWindow().getFramebufferWidth(), client.getWindow().getFramebufferHeight(),
            client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight(), Math.round(client.getCurrentFps()));
        ScreenshotRecorder.saveScreenshot(client.runDirectory, "autotest-" + name + ".png", client.getFramebuffer(), 1,
            message -> {});
    }

    /** {@code -Dkoth.autotest.only=orbit}: only the Orbit GUI, shot from the title menu (no world needed). */
    private static final String ONLY = System.getProperty("koth.autotest.only", "");

    private static dev.koth.ui.screen.KothOrbitGui orbit(MinecraftClient client) {
        if (client.currentScreen instanceof dev.koth.ui.screen.KothOrbitGui open) return open;
        var gui = new dev.koth.ui.screen.KothOrbitGui(KothClient.settings(), KothRuntimeModules.catalog(KothClient.catalog()), null);
        client.setScreen(gui);
        return gui;
    }

    private static void planOrbit(MinecraftClient client) {
        client.getWindow().setWindowedSize(1920, 1080);
        client.options.getMaxFps().setValue(260);
        client.options.getEnableVsync().setValue(false);
        var catalog = KothRuntimeModules.catalog(KothClient.catalog());
        String module = catalog.modules().stream().filter(item -> item.category().equals("Combat") && !item.settings().isEmpty())
            .map(dev.koth.config.KothCatalog.Entry::name).findFirst().orElse("");
        String colorModule = catalog.modules().stream()
            .filter(item -> item.settings().stream().anyMatch(option -> option.size() > 1 && option.get(1).getAsString().equals("color")))
            .map(dev.koth.config.KothCatalog.Entry::name).findFirst().orElse("");
        steps.add(new Step("resize", () -> scale(client, 2), 40));
        int[][] sizes = {{1920, 1080}, {1280, 720}};
        for (int[] size : sizes) {
            String res = size[0] + "x" + size[1];
            steps.add(new Step("resize-" + res, () -> { client.setScreen(null); client.getWindow().setWindowedSize(size[0], size[1]); scale(client, 2); }, 40));
            steps.add(new Step("orbit-assemble", () -> { orbit(client).showNode("Combat", false); }, 5));
            steps.add(new Step("orbit-assemble-shot", () -> shot(client, "orbit-assemble-" + res), 2));
            steps.add(new Step("orbit-ring-open", () -> orbit(client).showNode("Combat", false), 40));
            steps.add(new Step("orbit-ring-shot", () -> shot(client, "orbit-ring-" + res), 2));
            steps.add(new Step("orbit-turn", () -> orbit(client).showNode("Visuals", false), 6));
            steps.add(new Step("orbit-turn-shot", () -> shot(client, "orbit-turning-" + res), 2));
            steps.add(new Step("orbit-turned", () -> {}, 30));
            steps.add(new Step("orbit-turned-shot", () -> shot(client, "orbit-visuals-" + res), 2));
            steps.add(new Step("orbit-page", () -> orbit(client).showNode("Combat", true), 40));
            steps.add(new Step("orbit-page-shot", () -> shot(client, "orbit-combat-" + res), 2));
            steps.add(new Step("orbit-settings", () -> orbit(client).focusModule(module), 40));
            steps.add(new Step("orbit-settings-shot", () -> shot(client, "orbit-settings-" + res), 2));
            steps.add(new Step("orbit-drawer-slider", () -> {
                LOG.info("drawer before: {}", KothClient.settings().preferences.modules.get(module) == null ? "{}" : KothClient.settings().preferences.modules.get(module).options);
                LOG.info("drawer {}", orbit(client).autotestDrawerSlider());
                LOG.info("drawer after: {}", KothClient.settings().preferences.modules.get(module).options);
            }, 20));
            steps.add(new Step("orbit-drawer-shot", () -> shot(client, "orbit-drawer-" + res), 2));
            steps.add(new Step("orbit-popup", () -> LOG.info("drawer {}", orbit(client).autotestDrawerOpen(false)), 20));
            steps.add(new Step("orbit-popup-shot", () -> shot(client, "orbit-popup-" + res), 2));
            steps.add(new Step("orbit-popup-pick", () -> {
                LOG.info("drawer {}", orbit(client).autotestPopupPick());
                LOG.info("drawer options now: {}", KothClient.settings().preferences.modules.get(module).options);
            }, 10));
            steps.add(new Step("orbit-picker-module", () -> { if (!colorModule.isEmpty()) orbit(client).focusModule(colorModule); }, 40));
            steps.add(new Step("orbit-picker", () -> LOG.info("drawer {} ({})", orbit(client).autotestDrawerOpen(true), colorModule), 20));
            steps.add(new Step("orbit-picker-shot", () -> shot(client, "orbit-picker-" + res), 2));
            steps.add(new Step("orbit-overlays-close", () -> orbit(client).autotestCloseOverlays(), 10));
            steps.add(new Step("orbit-profile", () -> orbit(client).showNode("Profile", true), 40));
            steps.add(new Step("orbit-profile-shot", () -> shot(client, "orbit-profile-" + res), 2));
            steps.add(new Step("orbit-configs", () -> orbit(client).showNode("Configs", true), 40));
            steps.add(new Step("orbit-configs-shot", () -> shot(client, "orbit-configs-" + res), 2));
        }
        steps.add(new Step("resize-back", () -> { client.setScreen(null); client.getWindow().setWindowedSize(1920, 1080); scale(client, 2); }, 40));
        fps(client, "orbit-ring", () -> new dev.koth.ui.screen.KothOrbitGui(KothClient.settings(), KothRuntimeModules.catalog(KothClient.catalog()), null));
        steps.add(new Step("fps-page", () -> { orbit(client).showNode("Combat", true); frames = 0; started = 0; }, 40));
        steps.add(new Step("fps-sample", () -> {}, 0));
        steps.add(new Step("fps-report-orbit-page", () -> LOG.info("fps {} (avg of 10 s): {}", "orbit-page", started / Math.max(1, frames)), 2));
        steps.add(new Step("done", () -> {
            LOG.info("Autotest done");
            client.scheduleStop();
        }, 1000));
    }

    private static dev.koth.ui.screen.KothPvpGui pvp(MinecraftClient client) {
        if (client.currentScreen instanceof dev.koth.ui.screen.KothPvpGui open) return open;
        var gui = new dev.koth.ui.screen.KothPvpGui(KothClient.settings(), KothRuntimeModules.catalog(KothClient.catalog()), null);
        client.setScreen(gui);
        return gui;
    }

    private static void pvpDo(MinecraftClient client, String action) {
        LOG.info("pvp {}", pvp(client).autotest(action));
    }

    /** {@code -Dkoth.autotest.only=pvp}: the PvP GUI (open animation, pages, sidebar, settings panel, light mode, scales). */
    private static void planPvp(MinecraftClient client) {
        client.options.getMaxFps().setValue(260);
        client.options.getEnableVsync().setValue(false);
        var catalog = KothRuntimeModules.catalog(KothClient.catalog());
        String module = catalog.modules().stream().filter(item -> item.category().equals("Combat") && item.settings().size() > 3)
            .map(dev.koth.config.KothCatalog.Entry::name).findFirst().orElse("");
        boolean wasLight = KothClient.settings().preferences.pvpLight;
        steps.add(new Step("resize", () -> { client.getWindow().setWindowedSize(1920, 1080); scale(client, 2); }, 40));
        // Open animation: frames 2, 5, 9 and settled.
        steps.add(new Step("pvp-open", () -> { pvpDo(client, "light:false"); pvpDo(client, "page:Combat"); }, 2));
        steps.add(new Step("pvp-open-2", () -> shot(client, "pvp-open-a"), 3));
        steps.add(new Step("pvp-open-5", () -> shot(client, "pvp-open-b"), 4));
        steps.add(new Step("pvp-open-9", () -> shot(client, "pvp-open-c"), 40));
        steps.add(new Step("pvp-combat", () -> shot(client, "pvp-combat"), 2));
        steps.add(new Step("pvp-sidebar", () -> pvpDo(client, "sidebar:true"), 30));
        steps.add(new Step("pvp-sidebar-shot", () -> shot(client, "pvp-sidebar"), 2));
        steps.add(new Step("pvp-sidebar-off", () -> pvpDo(client, "sidebar:false"), 30));
        steps.add(new Step("pvp-settings", () -> pvpDo(client, "settings:" + module), 40));
        steps.add(new Step("pvp-settings-shot", () -> shot(client, "pvp-settings"), 2));
        steps.add(new Step("pvp-settings-close", () -> pvpDo(client, "settings:"), 30));
        for (String page : new String[] {"Movement", "Visuals", "Player", "DonutSMP", "Bots", "Network", "Configs", "Friends", "Themes", "Client Settings"}) {
            steps.add(new Step("pvp-page-" + page, () -> pvpDo(client, "page:" + page), 40));
            steps.add(new Step("pvp-page-shot-" + page, () -> shot(client, "pvp-" + page.toLowerCase(java.util.Locale.ROOT)), 2));
        }
        steps.add(new Step("pvp-search", () -> { pvpDo(client, "page:Combat"); pvpDo(client, "search:ra"); }, 40));
        steps.add(new Step("pvp-search-shot", () -> shot(client, "pvp-search"), 2));
        steps.add(new Step("pvp-light", () -> { pvpDo(client, "search:"); pvpDo(client, "light:true"); pvpDo(client, "settings:" + module); }, 40));
        steps.add(new Step("pvp-light-shot", () -> shot(client, "pvp-light"), 2));
        steps.add(new Step("pvp-light-themes", () -> { pvpDo(client, "settings:"); pvpDo(client, "page:Themes"); }, 40));
        steps.add(new Step("pvp-light-themes-shot", () -> shot(client, "pvp-light-themes"), 2));
        steps.add(new Step("pvp-dark", () -> { pvpDo(client, "light:" + wasLight); pvpDo(client, "page:Combat"); }, 10));
        for (int guiScale : new int[] {3, 4}) {
            steps.add(new Step("pvp-scale-" + guiScale, () -> { scale(client, guiScale); pvpDo(client, "settings:" + module); }, 40));
            steps.add(new Step("pvp-scale-shot-" + guiScale, () -> shot(client, "pvp-scale" + guiScale), 2));
        }
        steps.add(new Step("pvp-720", () -> { client.getWindow().setWindowedSize(1280, 720); scale(client, 2); }, 40));
        steps.add(new Step("pvp-720-shot", () -> shot(client, "pvp-720-settings"), 2));
        steps.add(new Step("pvp-close", () -> { pvpDo(client, "settings:"); pvpDo(client, "close"); }, 3));
        steps.add(new Step("pvp-close-shot", () -> shot(client, "pvp-close-a"), 30));
        steps.add(new Step("pvp-fps-open", () -> { client.getWindow().setWindowedSize(1920, 1080); scale(client, 2); pvpDo(client, "page:Combat"); frames = 0; started = 0; }, 40));
        steps.add(new Step("fps-sample", () -> {}, 0));
        steps.add(new Step("pvp-fps-report", () -> LOG.info("fps {} (avg of 10 s): {}", "pvp", started / Math.max(1, frames)), 2));
        steps.add(new Step("done", () -> { LOG.info("Autotest done"); client.scheduleStop(); }, 20));
    }

    /** {@code -Dkoth.autotest.only=dashboard}: every Dashboard view over the title menu, at 1080p and 720p. */
    private static void planDashboard(MinecraftClient client) {
        client.options.getMaxFps().setValue(260);
        client.options.getEnableVsync().setValue(false);
        var catalog = KothRuntimeModules.catalog(KothClient.catalog());
        String module = catalog.modules().stream().filter(item -> item.category().equals("Combat") && !item.settings().isEmpty())
            .map(dev.koth.config.KothCatalog.Entry::name).findFirst().orElse("");
        String[] views = {"Modules", "Themes", "Keybinds", "Configs", "HUD editor"};
        int[][] sizes = {{1920, 1080}, {1280, 720}};
        for (int[] size : sizes) {
            String res = size[0] + "x" + size[1];
            steps.add(new Step("resize-" + res, () -> { client.setScreen(null); client.getWindow().setWindowedSize(size[0], size[1]); scale(client, 2); }, 40));
            steps.add(new Step("dashboard-open", () -> client.setScreen(new KothDashboard(KothClient.settings(), catalog, null)), 6));
            steps.add(new Step("dashboard-opening-shot", () -> shot(client, "dashboard-opening-" + res), 2));
            for (String view : views) {
                String tag = view.toLowerCase().replace(' ', '-');
                steps.add(new Step("dashboard-" + tag, () -> { if (client.currentScreen instanceof KothDashboard d) d.showPage(view); }, 40));
                steps.add(new Step("dashboard-" + tag + "-shot", () -> shot(client, "dashboard-" + tag + "-" + res), 2));
            }
            steps.add(new Step("dashboard-module", () -> { if (client.currentScreen instanceof KothDashboard d) { d.showPage("Modules"); d.focusModule(module); } }, 40));
            steps.add(new Step("dashboard-module-shot", () -> shot(client, "dashboard-module-" + res), 2));
        }
        steps.add(new Step("resize-back", () -> { client.setScreen(null); client.getWindow().setWindowedSize(1920, 1080); scale(client, 2); }, 40));
        fps(client, "dashboard", () -> new KothDashboard(KothClient.settings(), catalog, null));
        steps.add(new Step("done", () -> {
            LOG.info("Autotest done");
            client.scheduleStop();
        }, 1000));
    }

    private static dev.koth.ui.menu.KothSetupWizard wizard(MinecraftClient client) {
        if (client.currentScreen instanceof dev.koth.ui.menu.KothSetupWizard open) return open;
        var wizard = new dev.koth.ui.menu.KothSetupWizard(client.currentScreen);
        client.setScreen(wizard);
        return wizard;
    }

    /** {@code -Dkoth.autotest.only=wizard}: every step of the setup wizard over the title menu, at 1080p and 720p. */
    private static void planWizard(MinecraftClient client) {
        client.getWindow().setWindowedSize(1920, 1080);
        client.options.getMaxFps().setValue(260);
        client.options.getEnableVsync().setValue(false);
        steps.add(new Step("resize", () -> scale(client, 2), 40));
        int[][] sizes = {{1920, 1080}, {1280, 720}};
        for (int[] size : sizes) {
            String res = size[0] + "x" + size[1];
            steps.add(new Step("resize-" + res, () -> { client.getWindow().setWindowedSize(size[0], size[1]); scale(client, 2); }, 40));
            steps.add(new Step("wizard-open", () -> wizard(client), 4));
            steps.add(new Step("wizard-open-shot", () -> shot(client, "wizard-opening-" + res), 10));
            steps.add(new Step("wizard-intro-shot", () -> shot(client, "wizard-intro-" + res), 13));
            steps.add(new Step("wizard-glide-shot", () -> shot(client, "wizard-glide-" + res), 2));
            steps.add(new Step("wizard-slide", () -> { wizard(client).showStep(0); }, 20));
            steps.add(new Step("wizard-slide-go", () -> wizard(client).goTo(1), 3));
            steps.add(new Step("wizard-slide-shot", () -> shot(client, "wizard-sliding-" + res), 2));
            for (int i = 0; i < dev.koth.ui.menu.KothSetupWizard.STEP_COUNT; i++) {
                int index = i;
                steps.add(new Step("wizard-step", () -> wizard(client).showStep(index), 30));
                steps.add(new Step("wizard-step-shot", () -> shot(client, "wizard-" + (index + 1) + "-" + res), 2));
            }
        }
        steps.add(new Step("wizard-walk", () -> { var w = wizard(client); w.showStep(0); w.slowestSlide = 0; }, 30));
        for (int i = 1; i < dev.koth.ui.menu.KothSetupWizard.STEP_COUNT; i++) {
            int index = i;
            steps.add(new Step("wizard-walk", () -> wizard(client).goTo(index), 45));
            steps.add(new Step("wizard-walk-report", () -> {
                LOG.info("wizard slide to page {}: slowest frame {} ms", index + 1, Math.round(wizard(client).slowestSlide));
                wizard(client).slowestSlide = 0;
            }, 1));
        }
        fps(client, "wizard", () -> { var w = new dev.koth.ui.menu.KothSetupWizard(client.currentScreen); w.showStep(1); return w; });
        steps.add(new Step("done", () -> {
            LOG.info("Autotest done");
            client.scheduleStop();
        }, 1000));
    }

    private static int pressTick, crystalTick, placedTick, goneTick, ticks;
    private static net.minecraft.util.math.BlockPos base;

    /** {@code -Dkoth.autotest.only=hitcrystal}: Auto Hit Crystal V2 in a new flat world, logging the tick of every step. */
    private static void planHitCrystal(MinecraftClient client) {
        steps.add(new Step("create", () -> {
            var info = new net.minecraft.world.level.LevelInfo("hitcrystal-test", net.minecraft.world.GameMode.SURVIVAL, false,
                net.minecraft.world.Difficulty.PEACEFUL, true, new net.minecraft.world.rule.GameRules(net.minecraft.resource.featuretoggle.FeatureFlags.DEFAULT_ENABLED_FEATURES),
                net.minecraft.resource.DataConfiguration.SAFE_MODE);
            client.createIntegratedServerLoader().createAndStart("hitcrystal-test-" + System.currentTimeMillis(), info,
                new net.minecraft.world.gen.GeneratorOptions(1, false, false), net.minecraft.world.gen.WorldPresets::createTestOptions, client.currentScreen);
        }, 20));
        steps.add(new Step("wait-world", () -> {}, 0));
        steps.add(new Step("settle", () -> {}, 100));
        steps.add(new Step("items", () -> {
            client.setScreen(null);
            client.options.pauseOnLostFocus = false;
            KothRuntimeModules.setEnabled("Auto Hit Crystal V2", false);
            try {
                // A key nobody has (F25): the engine only tracks releases of modules with a key.
                Object module = KothRuntimeModules.runtimeSource("Auto Hit Crystal V2");
                module.getClass().getMethod("setBindKey", int.class).invoke(module, org.lwjgl.glfw.GLFW.GLFW_KEY_F25);
            } catch (ReflectiveOperationException error) { LOG.error("No key for the check", error); }
            ClientTickEvents.END_CLIENT_TICK.register(KothAutoTest::watchHitCrystal);
            // Every click the client makes, with the tick it was made in.
            net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
                if (world.isClient()) clicks.add((ticks + 1 - pressTick) + ":use " + player.getStackInHand(hand).getItem());
                return net.minecraft.util.ActionResult.PASS;
            });
            net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
                if (world.isClient()) clicks.add((ticks + 1 - pressTick) + ":hit " + entity.getType().getUntranslatedName());
                else {
                    // What an anticheat checks: the rotation the server has must point at what was hit, in reach.
                    var eye = player.getEyePos();
                    var end = eye.add(net.minecraft.util.math.Vec3d.fromPolar(player.getPitch(), player.getYaw()).multiply(3));
                    LOG.info("hitcrystal server: hit with pitch {} yaw {}, on target {}", player.getPitch(), player.getYaw(),
                        entity.getBoundingBox().contains(eye) || entity.getBoundingBox().raycast(eye, end).isPresent());
                }
                return net.minecraft.util.ActionResult.PASS;
            });
            client.player.setPitch(40);
        }, 5));
        // tap: plain ground. held: use key already down. obsidian and bedrock: already aiming at it. entity: an armor stand
        // under the crosshair leaves 4 ticks after the press. none, double: the other Crystal modes. sword: Sword Only.
        for (String kind : List.of("tap", "hold", "fire", "held", "obsidian", "bedrock", "sword", "entity", "double", "none", "blocked")) for (int run = 1; run <= 4; run++) {
            steps.add(new Step("prepare", () -> {
                client.options.getMaxFps().setValue(120);
                hitCrystalOption("Crystal", new com.google.gson.JsonPrimitive(kind.equals("double") ? "Double Tap" : kind.equals("none") ? "None" : kind.equals("held") ? "Single Tap" : "While Held"));
                hitCrystalOption("Sword Only", new com.google.gson.JsonPrimitive(kind.equals("sword")));
                client.player.getInventory().setSelectedSlot(0);
                client.options.useKey.setPressed(kind.equals("held"));
                var server = client.getServer();
                server.execute(() -> {
                    var world = server.getOverworld();
                    var player = server.getPlayerManager().getPlayerList().getFirst();
                    world.getEntitiesByType(net.minecraft.entity.EntityType.END_CRYSTAL, e -> true).forEach(net.minecraft.entity.Entity::discard);
                    world.getEntitiesByType(net.minecraft.entity.EntityType.ARMOR_STAND, e -> true).forEach(net.minecraft.entity.Entity::discard);
                    // hold: the key stays down. fire: burning floor, the obsidian takes the place of the flame.
                    // A floor and a player the explosions do not move.
                    var floor = new net.minecraft.util.math.BlockPos(0, 100, 0);
                    for (var pos : net.minecraft.util.math.BlockPos.iterate(floor.add(-5, 0, -5), floor.add(5, 4, 5)))
                        world.setBlockState(pos, (pos.getY() == 101 && kind.equals("fire") && Math.abs(pos.getX()) + Math.abs(pos.getZ()) > 1 ? net.minecraft.block.Blocks.FIRE : pos.getY() > 100 ? net.minecraft.block.Blocks.AIR : kind.equals("bedrock") || kind.equals("sword") ? net.minecraft.block.Blocks.BEDROCK
                            : kind.equals("obsidian") ? net.minecraft.block.Blocks.OBSIDIAN : net.minecraft.block.Blocks.REINFORCED_DEEPSLATE).getDefaultState());
                    player.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.EXPLOSION_KNOCKBACK_RESISTANCE).setBaseValue(1);
                    player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.RESISTANCE, 100000, 4));
                    player.networkHandler.requestTeleport(0.5, 101, 0.5, 0, 40);
                    player.getInventory().setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_SWORD));
                    player.getInventory().setStack(1, new net.minecraft.item.ItemStack(net.minecraft.item.Items.OBSIDIAN, 64));
                    player.getInventory().setStack(2, new net.minecraft.item.ItemStack(net.minecraft.item.Items.END_CRYSTAL, 64));
                });
            }, 20));
            steps.add(new Step("stand", () -> {
                if (!kind.equals("entity") && !kind.equals("blocked")) return;
                var ground = aimedBlock(client);
                var server = client.getServer();
                // blocked: floating over the spot, so the obsidian fits and the crystal does not.
                double up = kind.equals("blocked") ? 2.2 : 1;
                server.execute(() -> {
                    var stand = new net.minecraft.entity.decoration.ArmorStandEntity(server.getOverworld(), ground.getX() + .5, ground.getY() + up, ground.getZ() + .5);
                    stand.setNoGravity(true);
                    server.getOverworld().spawnEntity(stand);
                });
            }, 10));
            steps.add(new Step("press", () -> {
                base = aimedBlock(client);
                if (!kind.equals("bedrock") && !kind.equals("sword") && !kind.equals("obsidian") && !kind.equals("fire")) base = base.up();
                pressTick = ticks + 1; // the watcher still counts the tick this runs in
                crystalTick = placedTick = goneTick = -1;
                clicks.clear();
                dev.koth.module.combat.HitCrystalBind.testDown = kind.equals("hold");
                dev.koth.module.combat.HitCrystalBind.key(org.lwjgl.glfw.GLFW.GLFW_KEY_F25, org.lwjgl.glfw.GLFW.GLFW_PRESS);
            }, 3));
            steps.add(new Step("clear-way", () -> {
                if (!kind.equals("entity")) return;
                var server = client.getServer();
                server.execute(() -> server.getOverworld().getEntitiesByType(net.minecraft.entity.EntityType.ARMOR_STAND, e -> true).forEach(net.minecraft.entity.Entity::discard));
            }, 8));
            int number = run;
            steps.add(new Step("report", () -> {
                client.options.useKey.setPressed(false);
                dev.koth.module.combat.HitCrystalBind.testDown = false;
                LOG.info("hitcrystal {} {}: in hand {}, crystal seen {}, gone {}, clicks {}", kind, number, since(crystalTick), since(placedTick), since(goneTick), clicks);
            }, 30));
            steps.add(new Step("after", () -> LOG.info("hitcrystal {} {}: still on {}, clicks {}, focused {}", kind, number,
                KothRuntimeModules.enabled("Auto Hit Crystal V2"), clicks.size(), client.isWindowFocused()), 5));
        }
        steps.add(new Step("done", () -> { LOG.info("Autotest done"); client.scheduleStop(); }, 20));
    }

    private static final List<String> clicks = new ArrayList<>();

    private static void hitCrystalOption(String key, com.google.gson.JsonElement value) {
        if (!KothRuntimeModules.applySetting("Auto Hit Crystal V2", key, value)) LOG.error("hitcrystal option {} did not take {}", key, value);
    }

    /** {@code -Dkoth.autotest.only=worldgui}: the World GUI panel in a new flat world, pointed at and clicked. */
    private static void planWorldGui(MinecraftClient client) {
        client.getWindow().setWindowedSize(1920, 1080);
        steps.add(new Step("create", () -> {
            var info = new net.minecraft.world.level.LevelInfo("worldgui-test", net.minecraft.world.GameMode.CREATIVE, false,
                net.minecraft.world.Difficulty.PEACEFUL, true, new net.minecraft.world.rule.GameRules(net.minecraft.resource.featuretoggle.FeatureFlags.DEFAULT_ENABLED_FEATURES),
                net.minecraft.resource.DataConfiguration.SAFE_MODE);
            client.createIntegratedServerLoader().createAndStart("worldgui-test-" + System.currentTimeMillis(), info,
                new net.minecraft.world.gen.GeneratorOptions(1, false, false), net.minecraft.world.gen.WorldPresets::createTestOptions, client.currentScreen);
        }, 20));
        steps.add(new Step("wait-world", () -> {}, 0));
        steps.add(new Step("settle", () -> { client.setScreen(null); client.options.pauseOnLostFocus = false; scale(client, 2); }, 100));
        steps.add(new Step("open", () -> {
            client.player.setYaw(0);
            client.player.setPitch(0);
            KothClient.settings().preferences.worldGui = true;
            // Same as the open key: both GUI binds fire on one press, so toggle twice in a row.
            dev.koth.ui.world.DashboardHologram.toggle(KothClient.settings());
            dev.koth.ui.world.DashboardHologram.toggle(KothClient.settings());
        }, 40));
        steps.add(new Step("shot-front", () -> { LOG.info("worldgui {}", dev.koth.ui.world.DashboardHologram.debugState()); shot(client, "worldgui-front"); }, 2));
        steps.add(new Step("aim-left", () -> { client.player.setYaw(22); client.player.setPitch(-6); }, 10));
        steps.add(new Step("shot-aim", () -> { LOG.info("worldgui {}", dev.koth.ui.world.DashboardHologram.debugState()); shot(client, "worldgui-aim"); }, 2));
        steps.add(new Step("click", () -> {
            boolean down = dev.koth.ui.world.DashboardHologram.mouseButton(new net.minecraft.client.input.MouseInput(0, 0), org.lwjgl.glfw.GLFW.GLFW_PRESS);
            boolean up = dev.koth.ui.world.DashboardHologram.mouseButton(new net.minecraft.client.input.MouseInput(0, 0), org.lwjgl.glfw.GLFW.GLFW_RELEASE);
            LOG.info("worldgui click taken={}/{} {}", down, up, dev.koth.ui.world.DashboardHologram.debugState());
        }, 30));
        steps.add(new Step("shot-click", () -> shot(client, "worldgui-click"), 2));
        steps.add(new Step("side", () -> {
            client.player.setPosition(client.player.getX() + 1.6, client.player.getY(), client.player.getZ() + .4);
            client.player.setYaw(38);
            client.player.setPitch(4);
        }, 20));
        steps.add(new Step("shot-side", () -> { LOG.info("worldgui {}", dev.koth.ui.world.DashboardHologram.debugState()); shot(client, "worldgui-side"); }, 2));
        // The grab bar under the dashboard window: point at it, then drag the panel 30 degrees aside.
        steps.add(new Step("bar-aim", () -> {
            client.player.setPosition(client.player.getX() - 1.6, client.player.getY(), client.player.getZ() - .4);
            client.player.setYaw(0);
            client.player.setPitch(22);
        }, 10));
        steps.add(new Step("bar-shot", () -> { LOG.info("worldgui bar {}", dev.koth.ui.world.DashboardHologram.debugState()); shot(client, "worldgui-bar"); }, 2));
        steps.add(new Step("bar-resize", () -> {
            boolean taken = dev.koth.ui.world.DashboardHologram.scroll(0, -3);
            LOG.info("worldgui bar resize taken={} {}", taken, dev.koth.ui.world.DashboardHologram.debugState());
        }, 5));
        steps.add(new Step("bar-grab", () -> {
            client.player.setPitch(0);
            dev.koth.ui.world.DashboardHologram.debugGrab(-30);
            client.player.setYaw(-30);
            LOG.info("worldgui moved {}", dev.koth.ui.world.DashboardHologram.debugState());
        }, 10));
        steps.add(new Step("bar-moved", () -> { client.player.setYaw(-15); shot(client, "worldgui-moved"); }, 2));
        if (System.getProperty("koth.autotest.app") != null) {
            // The app panel: the first program listed (Spotify when open), beside the World GUI.
            steps.add(new Step("app-front", () -> {
                client.player.setPosition(client.player.getX() - 1.6, client.player.getY(), client.player.getZ() - .4);
                client.player.setYaw(0);
                client.player.setPitch(0);
            }, 10));
            steps.add(new Step("app-open", () -> {
                var apps = dev.koth.ui.world.AppWindowPanel.choices();
                LOG.info("worldapp choices {}", apps);
                String wanted = System.getProperty("koth.autotest.appname", "");
                String pick = apps.stream().filter(label -> label.toLowerCase().startsWith(wanted.toLowerCase())).findFirst().orElse(null);
                if (pick != null) dev.koth.ui.world.AppWindowPanel.openLabel(pick);
            }, 80));
            steps.add(new Step("app-look", () -> { client.player.setYaw(40); client.player.setPitch(0); }, 20));
            steps.add(new Step("app-shot", () -> { LOG.info("worldapp {}", dev.koth.ui.world.AppWindowPanel.debugState()); shot(client, "worldapp-look"); }, 2));
            steps.add(new Step("app-wide", () -> { client.player.setYaw(20); client.player.setPitch(0); }, 20));
            steps.add(new Step("app-shot-wide", () -> shot(client, "worldapp-wide"), 2));
            steps.add(new Step("app-scroll", () -> {
                client.player.setYaw(40);
                boolean taken = dev.koth.ui.world.AppWindowPanel.scroll(0, -3);
                LOG.info("worldapp scroll taken={} {}", taken, dev.koth.ui.world.AppWindowPanel.debugState());
            }, 40));
            steps.add(new Step("app-shot-scroll", () -> shot(client, "worldapp-scroll"), 2));
            String clickAt = System.getProperty("koth.autotest.appclick");
            if (clickAt != null) {
                String[] uv = clickAt.split(",");
                steps.add(new Step("app-click-aim", () -> {
                    float[] look = dev.koth.ui.world.AppWindowPanel.debugAim(Double.parseDouble(uv[0]), Double.parseDouble(uv[1]));
                    client.player.setYaw(look[0]);
                    client.player.setPitch(look[1]);
                }, 10));
                steps.add(new Step("app-click", () -> {
                    LOG.info("worldapp before click {}", dev.koth.ui.world.AppWindowPanel.debugState());
                    boolean down = dev.koth.ui.world.AppWindowPanel.mouseButton(new net.minecraft.client.input.MouseInput(0, 0), org.lwjgl.glfw.GLFW.GLFW_PRESS);
                    boolean up = dev.koth.ui.world.AppWindowPanel.mouseButton(new net.minecraft.client.input.MouseInput(0, 0), org.lwjgl.glfw.GLFW.GLFW_RELEASE);
                    LOG.info("worldapp click taken={}/{}", down, up);
                }, 40));
                steps.add(new Step("app-shot-click", () -> { client.player.setYaw(40); client.player.setPitch(0); }, 10));
                steps.add(new Step("app-shot-click2", () -> shot(client, "worldapp-click"), 2));
            }
            steps.add(new Step("app-bar", () -> {
                float[] look = dev.koth.ui.world.AppWindowPanel.debugAim(.5, 1.06);
                client.player.setYaw(look[0]);
                client.player.setPitch(look[1]);
            }, 10));
            steps.add(new Step("app-bar-shot", () -> { LOG.info("worldapp bar {}", dev.koth.ui.world.AppWindowPanel.debugState()); shot(client, "worldapp-bar"); }, 2));
            steps.add(new Step("app-close", () -> {
                client.player.setYaw(40);
                client.player.setPitch(0);
                boolean taken = dev.koth.ui.world.AppWindowPanel.key(org.lwjgl.glfw.GLFW.GLFW_PRESS, new net.minecraft.client.input.KeyInput(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE, 0, 0));
                LOG.info("worldapp escape taken={} {}", taken, dev.koth.ui.world.AppWindowPanel.debugState());
            }, 10));
        }
        steps.add(new Step("escape", () -> {
            boolean taken = dev.koth.ui.world.DashboardHologram.key(org.lwjgl.glfw.GLFW.GLFW_PRESS, new net.minecraft.client.input.KeyInput(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE, 0, 0));
            LOG.info("worldgui escape taken={}", taken);
        }, 40));
        steps.add(new Step("closed", () -> { LOG.info("worldgui after escape {}", dev.koth.ui.world.DashboardHologram.debugState()); shot(client, "worldgui-closed"); }, 20));
        steps.add(new Step("done", () -> { LOG.info("Autotest done"); client.scheduleStop(); }, 20));
    }

    /** {@code -Dkoth.autotest.only=modules}: every module in the menu, with where it comes from, to run-prod/modules.json. */
    private static void dumpModules(MinecraftClient client) {
        var catalog = dev.koth.module.KothRuntimeModules.catalog(KothClient.catalog());
        var out = new com.google.gson.JsonArray();
        for (var entry : catalog.modules()) {
            var item = new com.google.gson.JsonObject();
            item.addProperty("name", entry.name());
            item.addProperty("category", entry.category());
            item.addProperty("settings", entry.settings() == null ? 0 : entry.settings().size());
            item.addProperty("implemented", dev.koth.module.KothRuntimeModules.implemented(entry.name()));
            Object source = dev.koth.module.KothRuntimeModules.runtimeSource(entry.name());
            item.addProperty("source", source == null ? "" : source.getClass().getName());
            item.addProperty("blatant", dev.koth.module.KothRuntimeModules.blatant(entry.name()));
            out.add(item);
        }
        try {
            java.nio.file.Files.writeString(client.runDirectory.toPath().resolve("modules.json"), out.toString());
            LOG.info("modules dumped: {}", out.size());
        } catch (java.io.IOException error) {
            LOG.error("module dump failed", error);
        }
    }

    private static String since(int tick) { return tick < 0 ? "never" : "tick " + (tick - pressTick); }

    private static net.minecraft.util.math.BlockPos aimedBlock(MinecraftClient client) {
        return ((net.minecraft.util.hit.BlockHitResult) client.player.raycast(4.5, 1, false)).getBlockPos();
    }

    private static void watchHitCrystal(MinecraftClient client) {
        ticks++;
        if (client.player == null || client.world == null || base == null) return;
        if (crystalTick < 0 && client.player.getMainHandStack().isOf(net.minecraft.item.Items.END_CRYSTAL)) crystalTick = ticks;
        boolean crystal = !client.world.getEntitiesByType(net.minecraft.entity.EntityType.END_CRYSTAL, new net.minecraft.util.math.Box(base).expand(2), e -> true).isEmpty();
        if (placedTick < 0 && crystal) placedTick = ticks;
        if (placedTick > 0 && goneTick < 0 && !crystal) goneTick = ticks;
    }

    private static void plan(MinecraftClient client) {
        if (ONLY.equals("orbit")) { planOrbit(client); return; }
        if (ONLY.equals("pvp")) { planPvp(client); return; }
        if (ONLY.equals("dashboard")) { planDashboard(client); return; }
        if (ONLY.equals("wizard")) { planWizard(client); return; }
        if (ONLY.equals("hitcrystal")) { planHitCrystal(client); return; }
        if (ONLY.equals("worldgui")) { planWorldGui(client); return; }
        if (ONLY.equals("modules")) {
            steps.add(new Step("dump-modules", () -> { dumpModules(client); client.scheduleStop(); }, 40));
            return;
        }
        if (ONLY.equals("engine")) {
            // Whether every combat engine module KOTH drives is there (the engine is a nested mod Fabric may drop).
            steps.add(new Step("engine", () -> LOG.info("engine modules: {}", dev.koth.module.mace.EngineModule.autotestReport()), 40));
            steps.add(new Step("done", () -> { LOG.info("Autotest done"); client.scheduleStop(); }, 20));
            return;
        }
        client.getWindow().setWindowedSize(1920, 1080);
        // Uncapped, so the FPS numbers show what each screen costs.
        client.options.getMaxFps().setValue(260);
        client.options.getEnableVsync().setValue(false);
        int max = Math.max(1, Math.min(4, maxScale(client)));
        steps.add(new Step("resize", () -> {}, 40));
        for (int s = 1; s <= max; s++) {
            int scale = s;
            steps.add(new Step("title-scale", () -> scale(client, scale), 30));
            steps.add(new Step("title-shot", () -> shot(client, "title-gui" + scale), 2));
        }
        steps.add(new Step("join", () -> {
            scale(client, 2);
            client.createIntegratedServerLoader().start(WORLD, () -> LOG.warn("World {} could not be opened", WORLD));
        }, 20));
        steps.add(new Step("wait-world", () -> {}, 0));
        steps.add(new Step("settle", () -> {
            // Peaceful and alive, so nothing changes between the shots.
            if (client.getServer() != null) client.getServer().execute(() -> client.getServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true));
            if (client.player != null && client.player.isDead()) client.player.requestRespawn();
        }, 160));
        int[][] sizes = {{1920, 1080}, {1280, 720}};
        for (int[] size : sizes) {
            String res = size[0] + "x" + size[1];
            steps.add(new Step("resize-" + res, () -> client.getWindow().setWindowedSize(size[0], size[1]), 40));
            for (int s = 1; s <= 4; s++) {
                int scale = s;
                String tag = "-" + res + "-gui" + scale;
                steps.add(new Step("hud-scale", () -> { client.setScreen(null); scale(client, scale); }, 40));
                steps.add(new Step("hud-shot", () -> shot(client, "hud" + tag), 2));
                screen(client, "dashboard" + tag, () -> new KothDashboard(KothClient.settings(), KothRuntimeModules.catalog(KothClient.catalog()), null));
                screen(client, "dropdown" + tag, () -> new KothDropdownGui(KothClient.settings(), KothRuntimeModules.catalog(KothClient.catalog()), null));
                screen(client, "pause" + tag, () -> new net.minecraft.client.gui.screen.GameMenuScreen(true));
                screen(client, "inventory" + tag, () -> new net.minecraft.client.gui.screen.ingame.InventoryScreen(client.player));
                screen(client, "chat" + tag, () -> new net.minecraft.client.gui.screen.ChatScreen("", false));
                screen(client, "multiplayer" + tag, () -> new net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen(null));
            }
        }
        steps.add(new Step("resize-back", () -> { client.setScreen(null); client.getWindow().setWindowedSize(1920, 1080); scale(client, 2); }, 40));
        fps(client, "hud", () -> null);
        fps(client, "dashboard", () -> new KothDashboard(KothClient.settings(), KothRuntimeModules.catalog(KothClient.catalog()), null));
        fps(client, "dropdown", () -> new KothDropdownGui(KothClient.settings(), KothRuntimeModules.catalog(KothClient.catalog()), null));
        steps.add(new Step("done", () -> {
            LOG.info("Autotest done");
            client.scheduleStop();
        }, 1000));
    }

    private static void screen(MinecraftClient client, String name, java.util.function.Supplier<net.minecraft.client.gui.screen.Screen> screen) {
        steps.add(new Step("open-" + name, () -> client.setScreen(screen.get()), 30));
        steps.add(new Step("shot-" + name, () -> shot(client, name), 2));
    }

    /** Average FPS over 10 s with that screen open (null = only the HUD). */
    private static void fps(MinecraftClient client, String name, java.util.function.Supplier<net.minecraft.client.gui.screen.Screen> screen) {
        steps.add(new Step("fps-open-" + name, () -> { client.setScreen(screen.get()); frames = 0; started = 0; }, 40));
        steps.add(new Step("fps-sample", () -> {}, 0));
        steps.add(new Step("fps-report-" + name, () -> LOG.info("fps {} (avg of 10 s): {}", name, started / Math.max(1, frames)), 2));
    }

    private static void tick(MinecraftClient client) {
        if (!planned) {
            if (!(client.currentScreen instanceof TitleScreen || client.currentScreen instanceof dev.koth.ui.menu.KothTitleScreen)
                || client.getOverlay() != null) return;
            planned = true;
            plan(client);
            wait = 60;
            return;
        }
        if (index >= steps.size()) return;
        if (wait > 0) { wait--; return; }
        Step step = steps.get(index);
        if (step.name().equals("wait-world") && (client.world == null || client.player == null)) return;
        if (step.name().equals("fps-sample") && frames < 200) {
            // One sample per tick for 10 s.
            frames++;
            started += client.getCurrentFps();
            return;
        }
        try {
            step.action().run();
        } catch (RuntimeException failure) {
            LOG.error("Autotest step {} failed", step.name(), failure);
        }
        wait = step.waitTicks();
        index++;
    }
}
