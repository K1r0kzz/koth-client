package dev.koth.module.mace;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.koth.combat.Port;
import dev.koth.combat.PortModule;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.LoggerFactory;

/**
 * A KOTH module driving one of the combat engine's original modules from the bundled combat engine
 * (dev.koth.combatengine, the combat engine's build only renamed): Auto Mace, Mace Swap, Shield Breaker (Auto Shield Disabler), Auto Crystal (Crystal Aura), Auto Anchor (Anchor Aura), Displace, Pearl Catch (Auto Pearl Catch) and Targets.
 * the combat engine's code, handlers and mixins run exactly as built; this class only switches the module with the KOTH
 * toggle, copies KOTH's values into the combat engine's settings of the same name, and asks the engine which settings to show.
 *
 * <p>Engine setting types map to KOTH controls: Boolean = check, Float/Int = number, Choice = select,
 * FloatRange = range, MultiChoice = multi (option names), HotbarSlots = multi ("1".."9"), ItemList = items
 * (KOTH's item picker, item IDs), Keybind = key, and Mace Swap's Priority Order = one check, Position and Fall Distance per entry.
 */
public final class EngineModule extends PortModule {
    private static final String ENGINE = "dev.koth.combatengine.client.";
    private static final String POSITION = " Position", FALL = " Fall Distance";
    private static final List<EngineModule> all = new ArrayList<>();
    /** True only while a bridge switches its engine module; ImportedModuleToggleMixin lets that call through. */
    private static boolean switching;

    private final String engineClass;
    /** Targets is always on in the engine: its KOTH toggle picks your values (on) or the combat engine's defaults (off). */
    private final boolean settingsOnly;
    private Object engine;
    private boolean missing;
    /** When the engine last had no module for this bridge; it is looked up again a few seconds later. */
    private long missingAt;
    private static final long RETRY_MS = 3000;
    private boolean reportedMissing;
    private Map<String, JsonElement> defaults;
    private long lastSync;

    private EngineModule(String name, String engineClass, boolean settingsOnly) {
        super(name);
        this.engineClass = engineClass;
        this.settingsOnly = settingsOnly;
        all.add(this);
    }

    public EngineModule() { this("Auto Mace", "modules.impl.combat.AutoMace", false); }
    public static EngineModule maceSwap() { return new EngineModule("Mace Swap", "modules.impl.combat.MaceSwap", false); }
    /** KOTH's "Auto Shield Disabler", driving the combat engine's Shield Breaker. */
    public static EngineModule shieldBreaker() { return new EngineModule("Auto Shield Disabler", "modules.impl.combat.ShieldBreaker", false); }
    /** KOTH's "Crystal Aura", driving the combat engine's Auto Crystal (separate from KOTH's own Auto Crystal). */
    public static EngineModule crystalAura() { return new EngineModule("Crystal Aura", "modules.impl.combat.AutoCrystal", false); }
    /** KOTH's "Anchor Aura", driving the combat engine's Auto Anchor in its aura style (separate from KOTH's own Auto Anchor). */
    public static EngineModule anchorAura() { return new EngineModule("Anchor Aura", "modules.impl.combat.AutoAnchor", false); }
    /** the combat engine's Displace. */
    public static EngineModule displace() { return new EngineModule("Displace", "modules.impl.combat.Displace", false); }
    /** Surround: a block on all four sides of your feet, then it switches itself off. */
    public static EngineModule surround() { return new EngineModule("Surround", "modules.impl.utility.Surround", false); }
    /** KOTH's "Auto Pearl Catch", driving the combat engine's Pearl Catch (High / Low / Instant catch keys). */
    public static EngineModule pearlCatch() { return new EngineModule("Auto Pearl Catch", "modules.impl.utility.PearlCatch", false); }
    public static EngineModule speed() { return new EngineModule("Speed", "modules.impl.movement.Speed", false); }
    public static EngineModule timer() { return new EngineModule("Timer", "modules.impl.movement.Timer", false); }
    public static EngineModule noSlow() { return new EngineModule("No Slow", "modules.impl.movement.NoSlow", false); }
    public static EngineModule fastStairs() { return new EngineModule("Fast Stairs", "modules.impl.movement.FastStairs", false); }
    public static EngineModule chestStealer() { return new EngineModule("Chest Stealer", "modules.impl.world.ChestStealer", false); }
    public static EngineModule targets() { return new EngineModule("Targets", "modules.internals.Targets", true); }

    private static final String ANCHOR_AURA = "Anchor Aura";
    private static final dev.koth.module.combat.KothPvpCrystalHighlight anchorHighlight =
        new dev.koth.module.combat.KothPvpCrystalHighlight(System::currentTimeMillis);
    private static Method anchorPlacement;

    /**
     * Anchor Aura's target block in KOTH's style: the same gliding, fading accent box KOTH's Auto Crystal draws,
     * at the spot the engine picks for the next anchor. Null when there is nothing to draw.
     */
    public static dev.koth.module.combat.KothPvpCrystalHighlight.Frame anchorFrame() {
        EngineModule aura = null;
        for (EngineModule bridge : all) if (bridge.name.equals(ANCHOR_AURA)) aura = bridge;
        if (aura == null || Port.host() == null) return null;
        var client = net.minecraft.client.MinecraftClient.getInstance();
        JsonElement render = Port.host().value(ANCHOR_AURA, "Render Position");
        boolean show = aura.isEnabled() && client.player != null && client.world != null
            && (render == null || !render.isJsonPrimitive() || render.getAsBoolean());
        net.minecraft.util.math.BlockPos position = null;
        Object engine = show ? aura.engine() : null;
        if (engine != null) {
            try {
                if (anchorPlacement == null) {
                    anchorPlacement = engine.getClass().getDeclaredMethod("findAnchorPlacement", float.class);
                    anchorPlacement.setAccessible(true);
                }
                Object target = anchorPlacement.invoke(engine, client.getRenderTickCounter().getTickProgress(true));
                if (target != null) position = (net.minecraft.util.math.BlockPos) target.getClass().getMethod("position").invoke(target);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Nothing to draw this frame.
            }
        }
        if (position != null) anchorHighlight.target(position.getX(), position.getY(), position.getZ());
        JsonElement color = Port.host().value(ANCHOR_AURA, "Color");
        int argb = dev.koth.module.combat.KothPvpCrystalSettings.color(color != null && color.isJsonPrimitive() ? color.getAsString() : null);
        return anchorHighlight.render(true, show, position != null, true, argb);
    }

    private static boolean offeringHit;

    /**
     * Displace only sees real attack clicks. KOTH modules that hit the entity under the crosshair themselves
     * (Trigger Bot and others, through Inv.attack) offer that hit to the engine the same way a click does, so
     * Displace can delay and redirect it. Returns true when the engine took the hit (the caller must not attack).
     */
    public static boolean engineTakesHit(net.minecraft.entity.Entity target) {
        if (offeringHit || !(target instanceof net.minecraft.entity.LivingEntity)) return false;
        var client = net.minecraft.client.MinecraftClient.getInstance();
        if (client.player == null || !(client.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult hit)
                || hit.getEntity() != target) return false;
        EngineModule displace = null;
        for (EngineModule bridge : all) if (bridge.name.equals("Displace")) displace = bridge;
        if (displace == null || !displace.isEnabled() || !displace.engineEnabled()) return false;
        offeringHit = true;
        try {
            Object event = Class.forName(ENGINE + "event.interaction.AttackAttemptEvent")
                .getConstructor(net.minecraft.entity.player.PlayerEntity.class, net.minecraft.entity.Entity.class)
                .newInstance(client.player, target);
            event.getClass().getMethod("post").invoke(event);
            return event.getClass().getField("cancelled").getBoolean(event);
        } catch (ReflectiveOperationException | LinkageError failure) {
            return false;
        } finally {
            offeringHit = false;
        }
    }

    private static Method pendingSwaps;

    /**
     * True while the combat engine is in the middle of a hotbar swap (Auto Mace / Mace Swap / Shield Breaker swap
     * through one shared queue). KOTH's spear modules wait for it instead of switching slots underneath it.
     */
    public static boolean engineSwapping() {
        try {
            if (pendingSwaps == null) {
                pendingSwaps = Class.forName(ENGINE + "handlers.DeferredActionQueue").getMethod("hasPendingActions");
            }
            return (boolean) pendingSwaps.invoke(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            return false;
        }
    }

    /**
     * True when Auto Mace will take the mace hit itself at this fall distance (it is on and the fall is past its
     * Fall Distance), so a spear module that swapped to the mace leaves the hit to it instead of hitting twice.
     */
    public static boolean autoMaceHits(double fallDistance) {
        if (AutoMace.willSmash(fallDistance)) return true;
        EngineModule autoMace = null;
        for (EngineModule bridge : all) if (bridge.name.equals("Auto Mace")) autoMace = bridge;
        if (autoMace == null || !autoMace.isEnabled() || !autoMace.engineEnabled() || Port.host() == null) return false;
        JsonElement fall = Port.host().value("Auto Mace", "Fall Distance");
        double needed = fall != null && fall.isJsonPrimitive() ? fall.getAsDouble() : 1.5;
        return fallDistance > needed;
    }

    /** Switches an engine module on or off from KOTH code (ImportedModuleToggleMixin lets it through). */
    static void switchEngine(Object module, boolean value) {
        if (module == null) return;
        switching = true;
        try {
            module.getClass().getMethod("setEnabled", boolean.class).invoke(module, value);
        } catch (ReflectiveOperationException failure) {
            LoggerFactory.getLogger("KOTH").warn("Could not switch engine module", failure);
        } finally {
            switching = false;
        }
    }

    /** Read by ImportedModuleToggleMixin: the engine's modules may only be enabled from here. */
    public static boolean switching() { return switching; }

    /** Whether the KOTH GUI should show this setting, using the combat engine's own visibility rules. Null if not an engine module. */
    public static Boolean shows(String module, String label) {
        for (EngineModule bridge : all) {
            if (!bridge.name.equals(module)) continue;
            Object engine = bridge.engine();
            if (engine == null) return Boolean.TRUE;
            bridge.syncThrottled();
            try {
                Object setting = bridge.settingFor(engine, label);
                return setting == null || (boolean) setting.getClass().getMethod("isVisible").invoke(setting);
            } catch (ReflectiveOperationException failure) {
                return Boolean.TRUE;
            }
        }
        return null;
    }

    private Object engine() {
        if (engine != null) return engine;
        // A lookup that found nothing is tried again after a short wait instead of giving up for the whole session.
        if (missing && System.currentTimeMillis() - missingAt < RETRY_MS) return null;
        try {
            Class<?> type = Class.forName(ENGINE + engineClass);
            Method find = Class.forName(ENGINE + "modules.ModuleManager").getMethod("find", Class.class);
            engine = ((java.util.Optional<?>) find.invoke(null, type)).orElse(null);
        } catch (ReflectiveOperationException | LinkageError failure) {
            if (!missing) LoggerFactory.getLogger("KOTH").warn("Engine module {} is not available", name, failure);
        }
        missing = engine == null;
        if (missing) missingAt = System.currentTimeMillis();
        return engine;
    }

    /**
     * Why the combat engine has no module for this bridge, as a sentence for the notice. The full cause goes to
     * latest.log once, so a report from another computer says what went wrong there.
     */
    private String whyMissing() {
        String reason = "The combat engine has no " + name + " module";
        Throwable cause = null;
        try {
            Class<?> bootstrap = Class.forName(ENGINE + "init.ClientBootstrap");
            String state = String.valueOf(bootstrap.getMethod("state").invoke(null));
            switch (state) {
                case "NEW", "PREPARED" -> reason = "The combat engine did not start";
                case "INITIALIZING" -> reason = "The combat engine is still starting, try again in a moment";
                case "FAILED" -> {
                    reason = "The combat engine failed to start";
                    try {
                        bootstrap.getMethod("initializeCatalog").invoke(null);
                    } catch (java.lang.reflect.InvocationTargetException failed) {
                        // The engine rethrows "failed" with the original startup error as its cause.
                        Throwable thrown = failed.getCause();
                        cause = thrown != null && thrown.getCause() != null ? thrown.getCause() : thrown;
                    }
                }
                default -> {
                    Object result = bootstrap.getMethod("initializeCatalog").invoke(null);
                    String wanted = simple(engineClass.substring(engineClass.lastIndexOf('.') + 1));
                    for (Object skipped : (List<?>) result.getClass().getMethod("skipped").invoke(result)) {
                        String skippedName = String.valueOf(skipped.getClass().getMethod("name").invoke(skipped));
                        if (!simple(skippedName).equals(wanted) && !simple(skippedName).equals(simple(name))) continue;
                        reason = "The combat engine could not create " + name + " at startup";
                        cause = (Throwable) skipped.getClass().getMethod("cause").invoke(skipped);
                    }
                    if (cause == null && engineShutDown()) reason = "The combat engine was shut down, restart the game";
                }
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            reason = "The combat engine is missing from this KOTH jar";
            cause = failure;
        }
        if (!reportedMissing) {
            reportedMissing = true;
            LoggerFactory.getLogger("KOTH").warn("{} cannot run: {}", name, reason, cause);
        }
        return reason + (cause == null ? "" : " (" + cause.getClass().getSimpleName() + ")") + ". Details in latest.log";
    }

    /** Whether the engine's module list was cleared (its Self Destruct does that), so every lookup now finds nothing. */
    private static boolean engineShutDown() {
        try {
            Object manager = Class.forName(ENGINE + "KothCombatClient").getField("ModuleManager").get(null);
            if (manager == null) return true;
            var field = manager.getClass().getDeclaredField("shuttingDown");
            field.setAccessible(true);
            return field.getBoolean(manager);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            return false;
        }
    }

    /** Autotest: how many engine modules were found, and why any missing one is missing. */
    public static String autotestReport() {
        int found = 0;
        var missingOnes = new StringBuilder();
        for (EngineModule bridge : all) {
            if (bridge.engine() != null) found++;
            else missingOnes.append(" | ").append(bridge.name).append(": ").append(bridge.whyMissing());
        }
        return found + " of " + all.size() + " found" + missingOnes;
    }

    private static String simple(String text) {
        return text.replaceAll("[^A-Za-z0-9]", "").toLowerCase(java.util.Locale.ROOT);
    }

    private void setEngineEnabled(boolean value) {
        Object module = engine();
        if (module == null || settingsOnly) return;
        switching = true;
        try {
            module.getClass().getMethod("setEnabled", boolean.class).invoke(module, value);
        } catch (ReflectiveOperationException failure) {
            LoggerFactory.getLogger("KOTH").warn("Could not switch engine module {}", name, failure);
        } finally {
            switching = false;
        }
    }

    @Override public void onEnable() {
        if (engine() == null) { notice(whyMissing()); return; }
        syncAll();
        setEngineEnabled(true);
    }

    @Override public void onDisable() {
        setEngineEnabled(false);
        sync();
    }

    @Override public void onTickHead() {
        syncAll();
        // No engine module (yet): onEnable already said why; engine() looks again every few seconds and the
        // module starts by itself once it is there.
        if (engine() == null) return;
        // Keeps the engine module on while the KOTH toggle is on (another engine path may have switched it off).
        if (!settingsOnly && !engineEnabled()) {
            setEngineEnabled(true);
            if (!engineEnabled() && !warnedOff) {
                warnedOff = true;
                LoggerFactory.getLogger("KOTH").warn("Engine module {} refused to switch on", name);
                notice(name + " could not be switched on");
            }
        }
    }

    private boolean warnedOff;

    private boolean engineEnabled() {
        Object module = engine();
        if (module == null) return false;
        try {
            return (boolean) module.getClass().getMethod("isEnabled").invoke(module);
        } catch (ReflectiveOperationException failure) {
            return false;
        }
    }

    private static void syncAll() { for (EngineModule bridge : all) bridge.sync(); }

    private void syncThrottled() {
        long now = System.currentTimeMillis();
        if (now - lastSync < 50) return;
        sync();
    }

    private List<?> settings(Object module) throws ReflectiveOperationException {
        return (List<?>) module.getClass().getField("settings").get(module);
    }

    private static String label(Object setting) throws ReflectiveOperationException {
        return (String) setting.getClass().getMethod("getName").invoke(setting);
    }

    /** The engine setting behind a KOTH label (Priority Order entries resolve to the group). */
    private Object settingFor(Object module, String label) throws ReflectiveOperationException {
        for (Object setting : settings(module)) {
            String name = label(setting);
            if (name.equals(label)) return setting;
            if (setting.getClass().getSimpleName().equals("NamedRangeGroupSetting")) {
                for (Object range : ranges(setting)) {
                    String entry = String.valueOf(range.getClass().getMethod("getLabel").invoke(range));
                    if (label.equals(entry) || label.equals(entry + POSITION) || label.equals(entry + FALL)) return setting;
                }
            }
        }
        return null;
    }

    /** Copies KOTH's values (or the combat engine's defaults while a settings-only module is off) into the combat engine's settings. */
    private void sync() {
        Object module = engine();
        if (module == null || Port.host() == null) return;
        lastSync = System.currentTimeMillis();
        try {
            if (defaults == null) defaults = snapshot(module);
            boolean useDefaults = settingsOnly && !isEnabled();
            for (Object setting : settings(module)) {
                try {
                    write(setting, useDefaults);
                } catch (RuntimeException ignored) {
                    // A value KOTH stores in another shape keeps the combat engine's current value.
                }
            }
        } catch (ReflectiveOperationException failure) {
            if (!missing) LoggerFactory.getLogger("KOTH").warn("Could not sync engine module {} settings", name, failure);
            missing = true;
            missingAt = System.currentTimeMillis();
            engine = null;
        }
    }

    private JsonElement value(String label, boolean useDefaults) {
        // Anchor Aura's block is drawn by KOTH (anchorFrame), so the engine's own box always stays off.
        if (name.equals(ANCHOR_AURA) && label.equals("Render Position")) return new JsonPrimitive(false);
        if (useDefaults) return defaults.get(label);
        return Port.host().value(name, label);
    }

    /** the combat engine's values before KOTH changed anything, keyed by KOTH label. */
    private Map<String, JsonElement> snapshot(Object module) throws ReflectiveOperationException {
        Map<String, JsonElement> values = new HashMap<>();
        for (Object setting : settings(module)) {
            Class<?> type = setting.getClass();
            String label = label(setting);
            switch (type.getSimpleName()) {
                case "BooleanSetting" -> values.put(label, new JsonPrimitive((boolean) type.getMethod("getValue").invoke(setting)));
                case "FloatSetting" -> values.put(label, new JsonPrimitive((float) type.getMethod("getValue").invoke(setting)));
                case "IntSetting" -> values.put(label, new JsonPrimitive((int) type.getMethod("getValue").invoke(setting)));
                case "ChoiceSetting" -> values.put(label, new JsonPrimitive(String.valueOf(type.getMethod("getValue").invoke(setting))));
                case "FloatRangeSetting" -> {
                    JsonArray pair = new JsonArray();
                    pair.add((float) type.getMethod("getLower").invoke(setting));
                    pair.add((float) type.getMethod("getUpper").invoke(setting));
                    values.put(label, pair);
                }
                case "MultiChoiceSetting" -> {
                    JsonArray chosen = new JsonArray();
                    for (var option : ((Map<?, ?>) type.getMethod("getOptions").invoke(setting)).entrySet())
                        if (Boolean.TRUE.equals(option.getValue())) chosen.add(option.getKey().toString());
                    values.put(label, chosen);
                }
                case "HotbarSlotsSetting" -> {
                    JsonArray chosen = new JsonArray();
                    for (int slot = 0; slot < 9; slot++)
                        if ((boolean) type.getMethod("isSelected", int.class).invoke(setting, slot)) chosen.add(String.valueOf(slot + 1));
                    values.put(label, chosen);
                }
                case "ItemListSetting" -> values.put(label, new JsonPrimitive(itemIds(setting)));
                case "KeybindSetting" -> values.put(label, new JsonPrimitive(keyCode(setting)));
                case "NamedRangeGroupSetting" -> {
                    List<?> ranges = ranges(setting);
                    for (int index = 0; index < ranges.size(); index++) {
                        Object range = ranges.get(index);
                        String entry = String.valueOf(range.getClass().getMethod("getLabel").invoke(range));
                        values.put(entry, new JsonPrimitive((boolean) range.getClass().getMethod("isEnabled").invoke(range)));
                        values.put(entry + POSITION, new JsonPrimitive(index + 1));
                        JsonArray pair = new JsonArray();
                        pair.add((float) range.getClass().getMethod("getLower").invoke(range));
                        pair.add(Math.min(20.0f, (float) range.getClass().getMethod("getUpper").invoke(range)));
                        values.put(entry + FALL, pair);
                    }
                }
                default -> { }
            }
        }
        return values;
    }

    private void write(Object setting, boolean useDefaults) throws ReflectiveOperationException {
        Class<?> type = setting.getClass();
        String label = label(setting);
        if (type.getSimpleName().equals("NamedRangeGroupSetting")) { writeRanges(setting, useDefaults); return; }
        JsonElement value = value(label, useDefaults);
        if (value == null || value.isJsonNull()) return;
        switch (type.getSimpleName()) {
            case "BooleanSetting" -> {
                boolean wanted = value.getAsBoolean();
                if ((boolean) type.getMethod("getValue").invoke(setting) != wanted)
                    type.getMethod("setValue", boolean.class).invoke(setting, wanted);
            }
            case "FloatSetting" -> {
                float wanted = value.getAsFloat();
                if ((float) type.getMethod("getValue").invoke(setting) != wanted)
                    type.getMethod("setValue", float.class).invoke(setting, wanted);
            }
            case "IntSetting" -> {
                int wanted = Math.round(value.getAsFloat());
                if ((int) type.getMethod("getValue").invoke(setting) != wanted)
                    type.getMethod("setValue", int.class).invoke(setting, wanted);
            }
            case "ChoiceSetting" -> {
                String wanted = value.getAsString();
                if (wanted.equals(String.valueOf(type.getMethod("getValue").invoke(setting)))) return;
                for (Object option : (List<?>) type.getMethod("getOptions").invoke(setting)) {
                    if (option.toString().equals(wanted)) {
                        type.getMethod("setValue", CharSequence.class).invoke(setting, option);
                        return;
                    }
                }
            }
            case "FloatRangeSetting" -> {
                if (!value.isJsonArray()) return;
                float lower = value.getAsJsonArray().get(0).getAsFloat();
                float upper = value.getAsJsonArray().get(1).getAsFloat();
                if ((float) type.getMethod("getUpper").invoke(setting) != upper)
                    type.getMethod("setUpper", float.class).invoke(setting, upper);
                if ((float) type.getMethod("getLower").invoke(setting) != lower)
                    type.getMethod("setLower", float.class).invoke(setting, lower);
            }
            case "MultiChoiceSetting" -> {
                if (!value.isJsonArray()) return;
                List<String> wanted = strings(value);
                Map<?, ?> options = new LinkedHashMap<>((Map<?, ?>) type.getMethod("getOptions").invoke(setting));
                for (var option : options.entrySet()) {
                    boolean on = wanted.contains(option.getKey().toString());
                    if (!Boolean.valueOf(on).equals(option.getValue()))
                        type.getMethod("setSelected", CharSequence.class, boolean.class).invoke(setting, option.getKey(), on);
                }
            }
            case "HotbarSlotsSetting" -> {
                if (!value.isJsonArray()) return;
                List<String> wanted = strings(value);
                for (int slot = 0; slot < 9; slot++) {
                    boolean on = wanted.contains(String.valueOf(slot + 1));
                    if ((boolean) type.getMethod("isSelected", int.class).invoke(setting, slot) != on)
                        type.getMethod("setSelected", int.class, boolean.class).invoke(setting, slot, on);
                }
            }
            case "ItemListSetting" -> {
                // KOTH's item picker stores comma-separated item IDs; the engine keeps a set of the same IDs.
                if (!value.isJsonPrimitive()) return;
                String wanted = value.getAsString();
                if (wanted.equals(itemIds(setting))) return;
                List<net.minecraft.util.Identifier> ids = new ArrayList<>();
                for (String token : wanted.split(",")) {
                    var id = net.minecraft.util.Identifier.tryParse(token.trim());
                    if (!token.isBlank() && id != null) ids.add(id);
                }
                type.getMethod("replaceSelectedIds", java.util.Collection.class).invoke(setting, ids);
            }
            case "KeybindSetting" -> {
                int wanted;
                try { wanted = value.getAsInt(); } catch (RuntimeException error) { wanted = -1; }
                if (keyCode(setting) == wanted) return;
                Class<?> keys = Class.forName(ENGINE + "keyboard.InputKey");
                // KOTH bind codes from 1000 are mouse buttons; the engine keeps mouse keys in their own table.
                Object key = wanted >= 1000
                    ? keys.getMethod("fromMouseCode", int.class).invoke(null, wanted - 1000)
                    : keys.getMethod("fromCode", int.class).invoke(null, wanted);
                type.getMethod("setKey", keys).invoke(setting, key);
            }
            default -> { }
        }
    }

    /** Mace Swap's Priority Order: per entry an on/off check, its place in the list and its fall distance band. */
    private void writeRanges(Object group, boolean useDefaults) throws ReflectiveOperationException {
        Class<?> type = group.getClass();
        List<?> ranges = new ArrayList<>(ranges(group));
        Map<Object, Integer> wantedPosition = new HashMap<>();
        for (int index = 0; index < ranges.size(); index++) {
            Object range = ranges.get(index);
            Class<?> rangeType = range.getClass();
            String entry = String.valueOf(rangeType.getMethod("getLabel").invoke(range));
            JsonElement on = value(entry, useDefaults);
            if (on != null && on.isJsonPrimitive() && (boolean) rangeType.getMethod("isEnabled").invoke(range) != on.getAsBoolean())
                type.getMethod("toggleRange", int.class).invoke(group, index);
            JsonElement fall = value(entry + FALL, useDefaults);
            if (fall != null && fall.isJsonArray()) {
                float lower = fall.getAsJsonArray().get(0).getAsFloat();
                float upper = fall.getAsJsonArray().get(1).getAsFloat();
                float currentUpper = Math.min(20.0f, (float) rangeType.getMethod("getUpper").invoke(range));
                if ((float) rangeType.getMethod("getLower").invoke(range) != lower || currentUpper != upper)
                    type.getMethod("setRange", range.getClass(), float.class, float.class).invoke(group, range, lower, upper);
            }
            JsonElement position = value(entry + POSITION, useDefaults);
            wantedPosition.put(range, position == null || !position.isJsonPrimitive() ? index + 1 : Math.round(position.getAsFloat()));
        }
        // Stable order by wanted position; ties keep the current order.
        List<Object> sorted = new ArrayList<>(ranges);
        sorted.sort((first, second) -> Integer.compare(wantedPosition.get(first), wantedPosition.get(second)));
        for (int target = 0; target < sorted.size(); target++) {
            List<?> current = ranges(group);
            int from = current.indexOf(sorted.get(target));
            if (from != target) type.getMethod("moveRange", int.class, int.class).invoke(group, from, target);
        }
    }

    private static List<?> ranges(Object group) throws ReflectiveOperationException {
        return (List<?>) group.getClass().getMethod("getRanges").invoke(group);
    }

    /** the combat engine's selected item IDs, sorted, comma-separated (the "items" setting format). */
    private static String itemIds(Object setting) throws ReflectiveOperationException {
        List<String> ids = new ArrayList<>();
        for (Object id : (java.util.Collection<?>) setting.getClass().getMethod("getSelectedIds").invoke(setting)) ids.add(id.toString());
        java.util.Collections.sort(ids);
        return String.join(",", ids);
    }

    private static int keyCode(Object setting) throws ReflectiveOperationException {
        Object key = setting.getClass().getMethod("getKey").invoke(setting);
        if (key == null) return -1;
        int code = (int) key.getClass().getMethod("code").invoke(key);
        if (code < 0) return -1;
        return (boolean) key.getClass().getMethod("isMouse").invoke(key) ? code + 1000 : code;
    }

    private static List<String> strings(JsonElement array) {
        List<String> values = new ArrayList<>();
        for (JsonElement item : array.getAsJsonArray()) values.add(item.getAsString());
        return values;
    }
}
