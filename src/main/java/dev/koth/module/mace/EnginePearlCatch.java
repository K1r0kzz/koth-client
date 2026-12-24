package dev.koth.module.mace;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;
import org.slf4j.LoggerFactory;

/**
 * Runs the combat engine's own Pearl Catch (modules.impl.utility.PearlCatch, the module behind Auto Pearl Catch) in its
 * High mode, as if its High Pearl Catch key was pressed: the engine throws the pearl with your current server rotation
 * and catches it with a wind charge using its Auto Aim and Silent Aim.
 * If the engine module is off, it is switched on for the catch and back off once the catch is over.
 */
final class EnginePearlCatch {
    private static final String ENGINE = "dev.koth.combatengine.client.";
    private static boolean loaded, available;
    private static Method find, start, throwPearl;
    private static Field stage, autoAim, silentAim, smoothLook, highDelay, switchBack;
    private static Object high, idle, type;
    private static Object module;
    private static boolean switchedOn;
    private EnginePearlCatch() {}

    private static synchronized boolean load() {
        if (loaded) return available;
        loaded = true;
        try {
            ClassLoader loader = EnginePearlCatch.class.getClassLoader();
            type = Class.forName(ENGINE + "modules.impl.utility.PearlCatch", false, loader);
            Class<?> catchType = (Class<?>) type;
            Class<?> mode = Class.forName(ENGINE + "modules.impl.utility.PearlCatchMode", false, loader);
            Class<?> stages = Class.forName(ENGINE + "modules.impl.utility.PearlCatchStage", false, loader);
            find = Class.forName(ENGINE + "modules.ModuleManager", false, loader).getMethod("find", Class.class);
            start = catchType.getDeclaredMethod("startNormalSequence", mode);
            throwPearl = catchType.getDeclaredMethod("handlePearlThrow");
            stage = catchType.getDeclaredField("normalStage");
            autoAim = catchType.getDeclaredField("autoAim");
            silentAim = catchType.getDeclaredField("silentAim");
            smoothLook = catchType.getDeclaredField("smoothLook");
            highDelay = catchType.getDeclaredField("highDelay");
            switchBack = catchType.getDeclaredField("switchBack");
            for (var member : new java.lang.reflect.AccessibleObject[] {start, throwPearl, stage, autoAim, silentAim, smoothLook, highDelay, switchBack})
                member.setAccessible(true);
            high = mode.getField("HIGH").get(null);
            idle = stages.getField("IDLE").get(null);
            available = true;
        } catch (Throwable error) {
            available = false;
            LoggerFactory.getLogger("KOTH").warn("Engine Pearl Catch is not available", error);
        }
        return available;
    }

    static boolean ready() { return load(); }

    private static Object module() throws ReflectiveOperationException {
        if (module == null) module = ((Optional<?>) find.invoke(null, type)).orElse(null);
        return module;
    }

    /**
     * Starts the engine's High pearl catch now: pushes the settings, switches the engine module on if needed, then
     * throws the pearl this tick. False if the engine could not start yet (slot swap pending, cooldown, busy): try again.
     */
    static boolean start(boolean aim, boolean silent, int catchDelay, boolean back) {
        if (!load()) return false;
        try {
            Object pearlCatch = module();
            if (pearlCatch == null) return false;
            if (stage.get(pearlCatch) != idle) return false;
            setBoolean(autoAim.get(null), aim);
            setBoolean(silentAim.get(null), silent);
            // The pearl leaves in this very tick, so there is no time for the look up.
            setBoolean(smoothLook.get(null), false);
            setBoolean(switchBack.get(null), back);
            setRange(highDelay.get(null), catchDelay);
            if (!(boolean) pearlCatch.getClass().getMethod("isEnabled").invoke(pearlCatch)) {
                EngineModule.switchEngine(pearlCatch, true);
                if (!(boolean) pearlCatch.getClass().getMethod("isEnabled").invoke(pearlCatch)) return false;
                switchedOn = true;
            }
            start.invoke(pearlCatch, high);
            if (stage.get(pearlCatch) == idle) return false;
            // Same as the engine's own key press: the pearl is thrown in the same tick the sequence starts.
            throwPearl.invoke(pearlCatch);
            return stage.get(pearlCatch) != idle;
        } catch (Throwable error) {
            LoggerFactory.getLogger("KOTH").warn("Engine Pearl Catch failed to start", error);
            return false;
        }
    }

    /** True while the engine is still throwing or catching. */
    static boolean busy() {
        if (!load()) return false;
        try {
            Object pearlCatch = module();
            return pearlCatch != null && stage.get(pearlCatch) != idle;
        } catch (Throwable error) {
            return false;
        }
    }

    /** Switches the engine module back off if it was only on for this catch. */
    static void release() {
        if (!switchedOn) return;
        switchedOn = false;
        try {
            Object pearlCatch = module();
            if (pearlCatch != null) EngineModule.switchEngine(pearlCatch, false);
        } catch (Throwable ignored) {}
    }

    private static void setBoolean(Object setting, boolean value) throws ReflectiveOperationException {
        setting.getClass().getMethod("setValue", boolean.class).invoke(setting, value);
    }

    private static void setRange(Object setting, float value) throws ReflectiveOperationException {
        var type = setting.getClass();
        for (int pass = 0; pass < 2; pass++) {
            type.getMethod("setUpper", float.class).invoke(setting, value);
            type.getMethod("setLower", float.class).invoke(setting, value);
        }
    }
}
