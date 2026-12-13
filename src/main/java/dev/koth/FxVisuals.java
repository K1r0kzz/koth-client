package dev.koth;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.koth.combat.Port;
import dev.koth.combat.PortModule;
import dev.koth.client.KothVisuals;
import dev.koth.data.CameraMatrices;
import dev.koth.event.AttackEntityEvent;
import dev.koth.event.ClientTickEvent;
import dev.koth.event.ExplosionEvent;
import dev.koth.event.FrameEvent;
import dev.koth.event.PacketReceiveEvent;
import dev.koth.event.Render2DEvent;
import dev.koth.event.Render3DEvent;
import dev.koth.render.GlStateSnapshot;
import dev.koth.render.Render2D;
import dev.koth.render.RenderCallback;
import dev.koth.render.RenderCore;
import dev.koth.render.RenderEvents;
import dev.koth.render.ShapeRenderer;
import dev.koth.ui.aurora.AuroraState;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.Packet;
import org.joml.Matrix4f;
import org.slf4j.LoggerFactory;

/**
 * Bridge for the visuals ported from KothVisuals's main client (dev.koth.port.tc). Each module is listed in KOTH's
 * Visuals category with its own settings; KOTH owns switch and values, and this class copies them onto the
 * KothVisuals module every tick. The mixins in dev.koth.mixin.Tc* feed KothVisuals's events and render passes.
 */
public final class FxVisuals {
    private static List<Module> modules;
    private static boolean started;
    /** KothVisuals names already covered by KOTH, or not visuals. */
    private static final Set<String> SKIPPED = Set.of("Footsteps", "Spinbot");
    private FxVisuals() {}

    public static List<Module> modules() {
        if (modules != null) return modules;
        modules = new ArrayList<>();
        List<Supplier<Object>> factories = List.of(
            dev.koth.addon.module.ArcaneCircle::new, dev.koth.addon.module.BackKatanas::new,
            dev.koth.addon.module.Breadcrumbs::new, dev.koth.addon.module.CosmicSky::new,
            dev.koth.addon.module.Crown::new, dev.koth.addon.module.CrystalChams::new,
            dev.koth.addon.module.CrystalHalo::new, dev.koth.addon.module.DamagePopups::new,
            dev.koth.addon.module.DemonHorns::new, dev.koth.addon.module.ExplosionVisualizer::new,
            dev.koth.addon.module.FloorReflection::new, dev.koth.addon.module.FlowingScarf::new,
            dev.koth.addon.module.HitboxESP::new, dev.koth.addon.module.JellyfishPet::new,
            dev.koth.addon.module.KillEffect::new, dev.koth.addon.module.NeonLightning::new,
            dev.koth.addon.module.OrbitAura::new, dev.koth.addon.module.PrismHalo::new,
            dev.koth.addon.module.RainRipples::new, dev.koth.addon.module.SakuraPetals::new,
            dev.koth.addon.module.SoulLanterns::new, dev.koth.addon.module.SpiritDragon::new,
            dev.koth.addon.module.SpiritTails::new, dev.koth.addon.module.SwordSlash::new,
            dev.koth.addon.module.TargetHalo::new, dev.koth.addon.module.TotemPopChams::new,
            dev.koth.addon.module.Vignette::new, dev.koth.addon.module.WetWorldModule::new,
            dev.koth.addon.module.RainModule::new,
            // KothVisuals main-client visuals (settings built by Bootstrap from kothfx/manifest_visuals.json).
            dev.koth.module.visual.Ambience::new, dev.koth.module.visual.HealthIndicators::new,
            dev.koth.module.visual.HitEffect::new, dev.koth.module.visual.NoBounce::new,
            dev.koth.module.visual.OreSimulation::new, dev.koth.module.visual.RenderOptimizer::new,
            dev.koth.module.visual.TotemAnimation::new, dev.koth.module.visual.TwoDESP::new);
        List<Object> built = new ArrayList<>();
        for (var factory : factories) {
            try { built.add(factory.get()); } catch (RuntimeException | LinkageError error) { log("Could not create a KothVisuals visual", error); }
        }
        try { built.addAll(dev.koth.addon.temple.TempleVisuals.all()); } catch (RuntimeException | LinkageError error) { log("Could not create the Temple visuals", error); }
        for (Object object : built) {
            if (object instanceof Module module && module.getName() != null && !SKIPPED.contains(module.getName())) modules.add(module);
        }
        return modules;
    }

    private static void log(String message, Throwable error) { LoggerFactory.getLogger("KOTH/KothVisuals").error(message, error); }

    /** PortModule stand-ins, so KOTH sees each ported visual as a port module (switch, bind, settings). */
    public static void register(java.util.function.Consumer<PortModule> register) {
        for (Module module : modules()) register.accept(new Entry(module.getName()));
    }
    private static final class Entry extends PortModule { Entry(String name) { super(name); } }

    /** KOTH catalog rows (same shape as pvp-port-settings.json), category Visuals. */
    public static String catalogJson() {
        JsonArray all = new JsonArray();
        for (Module module : modules()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("name", module.getName());
            entry.addProperty("category", "Visuals");
            entry.addProperty("icon", "✦");
            JsonArray rows = new JsonArray();
            for (Object object : module.settings) {
                JsonArray row = row((Setting)object);
                if (row != null) rows.add(row);
            }
            entry.add("settings", rows);
            entry.add("modes", new JsonArray());
            all.add(entry);
        }
        return all.toString();
    }

    private static JsonArray row(Setting setting) {
        JsonArray row = new JsonArray();
        String name = setting.getName();
        if (name == null) return null;
        String description = setting.getDescription() == null ? "" : setting.getDescription();
        row.add(name);
        if (setting instanceof BoolSetting bool) { row.add("check"); row.add(bool.getValue()); row.add(description); }
        else if (setting instanceof IntSetting number) { row.add("number"); row.add(number.getValue()); row.add(description); row.add(number.getMin()); row.add(number.getMax()); row.add(1); }
        else if (setting instanceof FloatSetting number) {
            row.add("number"); row.add(number.getValue()); row.add(description); row.add(number.getMin()); row.add(number.getMax());
            row.add(step(number.getMax() - number.getMin()));
        }
        else if (setting instanceof EnumSetting choice) {
            row.add("select"); row.add(choice.getValue()); row.add(description);
            JsonArray options = new JsonArray();
            for (String option : choice.getOptions()) options.add(option);
            row.add(options);
        }
        else if (setting instanceof ColorSetting color) {
            Color value = color.getValue();
            row.add("color"); row.add(String.format("#%02X%02X%02X%02X", value.getRed(), value.getGreen(), value.getBlue(), value.getAlpha())); row.add(description);
        }
        else return null;
        return row;
    }

    private static float step(float range) {
        if (range <= 1) return 0.01f;
        if (range <= 10) return 0.05f;
        if (range <= 100) return 0.5f;
        return 1f;
    }

    // ---- runtime ---------------------------------------------------------------------------------

    private static void start() {
        if (started) return;
        started = true;
        KothVisuals.ensureStarted();
        RenderCore.setRenderThread(Thread.currentThread());
        // KothVisuals's own render callbacks (client/KothVisuals.java).
        RenderEvents.WORLD_RENDER.register((RenderCallback)(renderer, context) -> {
            var mc = MinecraftClient.getInstance();
            if (mc.world == null || mc.player == null) return;
            try {
                Render2D.captureViewport();
                new Render3DEvent(renderer, context).post();
            } catch (Throwable error) { log("World visual failed", error); }
        });
        RenderEvents.HUD_RENDER.register((RenderCallback)(renderer, context) -> {
            var mc = MinecraftClient.getInstance();
            if (mc.world == null || mc.player == null) return;
            try {
                if ((mc.currentScreen == null || mc.currentScreen instanceof ChatScreen) && KothVisuals.eventBus.hasListeners(Render2DEvent.class)) {
                    new Render2DEvent(renderer, context).post();
                }
                new FrameEvent(renderer, context).post();
                ShapeRenderer.flushDrawQueue();
            } catch (Throwable error) { log("HUD visual failed", error); }
        });
    }

    /** Client tick (after the HUD tick): sync KOTH state, then KothVisuals's ClientTickEvent. */
    public static void tick() {
        var mc = MinecraftClient.getInstance();
        if (modules == null || Port.host() == null) return;
        start();
        AuroraState.accent(Port.host().accent());
        boolean inWorld = mc.world != null && mc.player != null;
        for (Module module : modules) {
            String name = module.getName();
            boolean wanted = inWorld && Port.owns(name) && Port.host().enabled(name);
            if (wanted || module.isEnabled()) apply(module);
            if (wanted != module.isEnabled()) {
                try { module.toggle(); } catch (Throwable error) { log("Could not switch " + name, error); }
            }
        }
        if (!inWorld) return;
        KothVisuals.moduleManager.flush();
        new ClientTickEvent().post();
    }

    private static void apply(Module module) {
        for (Object object : module.settings) {
            Setting setting = (Setting)object;
            if (setting.getName() == null) continue;
            JsonElement value;
            try { value = Port.host().value(module.getName(), setting.getName()); } catch (RuntimeException missing) { continue; }
            if (value == null || !value.isJsonPrimitive()) continue;
            JsonPrimitive primitive = value.getAsJsonPrimitive();
            try {
                if (setting instanceof BoolSetting) setting.setValue(primitive.getAsBoolean());
                else if (setting instanceof IntSetting) setting.setValue(Math.round(primitive.getAsFloat()));
                else if (setting instanceof FloatSetting) setting.setValue(primitive.getAsFloat());
                else if (setting instanceof EnumSetting) setting.setValue(primitive.getAsString());
                else if (setting instanceof ColorSetting) setting.setValue(color(primitive.getAsString()));
            } catch (RuntimeException ignored) {}
        }
    }

    private static Color color(String text) {
        String hex = text.replace("#", "");
        long value = Long.parseLong(hex, 16);
        if (hex.length() <= 6) return new Color((int)value);
        return new Color((int)(value >> 24 & 255), (int)(value >> 16 & 255), (int)(value >> 8 & 255), (int)(value & 255));
    }

    // ---- render passes (KothVisuals WorldRendererMixin / GameRendererMixin) -----------------------

    private static boolean worldWork() { return KothVisuals.eventBus.hasListeners(Render3DEvent.class); }
    private static boolean hudWork() {
        return worldWork() || KothVisuals.eventBus.hasListeners(Render2DEvent.class) || KothVisuals.eventBus.hasListenerOfType(FrameEvent.class, Module.class);
    }

    public static void renderWorld(Matrix4f projection, Camera camera) {
        if (!started || !RenderCore.isOpenGlAvailable()) return;
        List<?> tasks = RenderCore.drainTasks();
        boolean work = worldWork();
        if (hudWork()) {
            Render2D.projectionMatrix.set(projection);
            if (!work) Render2D.captureViewport();
        }
        if (!work && tasks.isEmpty()) return;
        GlStateSnapshot state = GlStateSnapshot.capture();
        try {
            RenderCore.runTasks(tasks);
            if (work) RenderCore.renderWorld(new CameraMatrices(projection, new Matrix4f(com.mojang.blaze3d.systems.RenderSystem.getModelViewStack()), camera));
        } finally {
            state.restore();
        }
    }

    public static void renderHud(Matrix4f projection) {
        if (!started || !RenderCore.isOpenGlAvailable()) return;
        if (!hudWork()) { RenderCore.nextFrame(); return; }
        GlStateSnapshot state = GlStateSnapshot.capture();
        try {
            RenderCore.renderHud(new CameraMatrices(projection, new Matrix4f().setTranslation(0.0F, 0.0F, -10000.0F), null));
        } finally {
            state.restore();
        }
    }

    // ---- other events ----------------------------------------------------------------------------

    public static boolean attack(Entity target) { return started && new AttackEntityEvent(target).post(); }
    public static boolean packet(Packet<?> packet) { return started && new PacketReceiveEvent(packet).post(); }
    public static void explosion(float power, double x, double y, double z) { if (started) new ExplosionEvent(power, x, y, z).post(); }
}
