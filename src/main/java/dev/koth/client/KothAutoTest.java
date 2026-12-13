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
            steps.add(new Step("wizard-open-shot", () -> shot(client, "wizard-opening-" + res), 2));
            steps.add(new Step("wizard-slide", () -> { wizard(client).showStep(0); }, 20));
            steps.add(new Step("wizard-slide-go", () -> wizard(client).goTo(1), 3));
            steps.add(new Step("wizard-slide-shot", () -> shot(client, "wizard-sliding-" + res), 2));
            for (int i = 0; i < 5; i++) {
                int index = i;
                steps.add(new Step("wizard-step", () -> wizard(client).showStep(index), 30));
                steps.add(new Step("wizard-step-shot", () -> shot(client, "wizard-" + (index + 1) + "-" + res), 2));
            }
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
        for (String kind : List.of("tap", "held", "obsidian", "bedrock", "sword", "entity", "double", "none", "blocked")) for (int run = 1; run <= 4; run++) {
            steps.add(new Step("prepare", () -> {
                client.options.getMaxFps().setValue(120);
                hitCrystalOption("Crystal", new com.google.gson.JsonPrimitive(kind.equals("double") ? "Double Tap" : kind.equals("none") ? "None" : "Single Tap"));
                hitCrystalOption("Sword Only", new com.google.gson.JsonPrimitive(kind.equals("sword")));
                client.player.getInventory().setSelectedSlot(0);
                client.options.useKey.setPressed(kind.equals("held"));
                var server = client.getServer();
                server.execute(() -> {
                    var world = server.getOverworld();
                    var player = server.getPlayerManager().getPlayerList().getFirst();
                    world.getEntitiesByType(net.minecraft.entity.EntityType.END_CRYSTAL, e -> true).forEach(net.minecraft.entity.Entity::discard);
                    world.getEntitiesByType(net.minecraft.entity.EntityType.ARMOR_STAND, e -> true).forEach(net.minecraft.entity.Entity::discard);
                    // A floor and a player the explosions do not move.
                    var floor = new net.minecraft.util.math.BlockPos(0, 100, 0);
                    for (var pos : net.minecraft.util.math.BlockPos.iterate(floor.add(-5, 0, -5), floor.add(5, 4, 5)))
                        world.setBlockState(pos, (pos.getY() > 100 ? net.minecraft.block.Blocks.AIR : kind.equals("bedrock") || kind.equals("sword") ? net.minecraft.block.Blocks.BEDROCK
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
                if (!kind.equals("bedrock") && !kind.equals("sword") && !kind.equals("obsidian")) base = base.up();
                pressTick = ticks + 1; // the watcher still counts the tick this runs in
                crystalTick = placedTick = goneTick = -1;
                clicks.clear();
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
        if (ONLY.equals("wizard")) { planWizard(client); return; }
        if (ONLY.equals("hitcrystal")) { planHitCrystal(client); return; }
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
