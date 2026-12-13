package dev.koth.module.mace;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Direction;
import org.slf4j.LoggerFactory;

/**
 * Bridge to the combat engine's Silent Aim (handlers.rotation.RotationManager), the same one its Pearl Catch uses:
 * override(owner, HIGH, rotation) + commit() makes the engine send a mouse-quantized rotation with the item use and
 * the next movement packet, then hand the rotation back to your camera on its own.
 * The item use itself is the vanilla MinecraftClient.doItemUse (main hand first, then offhand).
 */
public final class EngineRotations {
    private static final String ENGINE = "dev.koth.combatengine.client.";
    private static boolean loaded, available;
    private static Method manager, override, commit, doItemUse, find;
    private static Constructor<?> rotation;
    private static Object high, pearlCatchType, owner;
    private EngineRotations() {}

    private static synchronized boolean load() {
        if (loaded) return available;
        loaded = true;
        try {
            Class<?> client = Class.forName(ENGINE + "KothCombatClient", false, EngineRotations.class.getClassLoader());
            Class<?> handlers = Class.forName(ENGINE + "handlers.HandlerManager", false, EngineRotations.class.getClassLoader());
            Class<?> rotations = Class.forName(ENGINE + "handlers.rotation.RotationManager", false, EngineRotations.class.getClassLoader());
            Class<?> module = Class.forName(ENGINE + "modules.Module", false, EngineRotations.class.getClassLoader());
            Class<?> priority = Class.forName(ENGINE + "handlers.rotation.RotationPriority", false, EngineRotations.class.getClassLoader());
            Class<?> rotationType = Class.forName(ENGINE + "utils.Rotation", false, EngineRotations.class.getClassLoader());
            manager = handlers.getMethod("getRotationManager");
            override = rotations.getMethod("override", module, priority, rotationType);
            commit = Class.forName(ENGINE + "handlers.rotation.RotationScope", false, EngineRotations.class.getClassLoader()).getMethod("commit");
            doItemUse = Class.forName(ENGINE + "mixin.accessor.MinecraftClientAccessor", false, EngineRotations.class.getClassLoader()).getMethod("invokeDoItemUse");
            find = Class.forName(ENGINE + "modules.ModuleManager", false, EngineRotations.class.getClassLoader()).getMethod("find", Class.class);
            rotation = rotationType.getConstructor(float.class, float.class);
            high = priority.getMethod("valueOf", String.class).invoke(null, "HIGH");
            pearlCatchType = Class.forName(ENGINE + "modules.impl.utility.PearlCatch", false, EngineRotations.class.getClassLoader());
            client.getField("handlerManager");
            available = true;
        } catch (Throwable error) {
            available = false;
            LoggerFactory.getLogger("KOTH").warn("Engine Silent Aim is not available", error);
        }
        return available;
    }

    /** Loads the bridge at start-up and logs whether the engine's Silent Aim and Pearl Catch were found. */
    static void check() {
        LoggerFactory.getLogger("KOTH").info("Wind modules: engine Silent Aim {}, engine Pearl Catch {}",
            load() ? "ready" : "missing", EnginePearlCatch.ready() ? "ready" : "missing");
    }

    public static boolean available() { return load(); }

    /** Turns the engine's server-side rotation to yaw/pitch for this tick. False if the engine is busy aiming. */
    public static boolean aim(float yaw, float pitch) {
        if (!load()) return false;
        try {
            Object handlerManager = Class.forName(ENGINE + "KothCombatClient", false, EngineRotations.class.getClassLoader()).getField("handlerManager").get(null);
            if (handlerManager == null) return false;
            Object rotationManager = manager.invoke(handlerManager);
            Object result = override.invoke(rotationManager, owner(), high, rotation.newInstance(yaw, pitch));
            if (!(result instanceof Optional<?> scope) || scope.isEmpty()) return false;
            commit.invoke(scope.get());
            return true;
        } catch (Throwable error) {
            LoggerFactory.getLogger("KOTH").warn("Engine Silent Aim failed", error);
            return false;
        }
    }

    /**
     * Vanilla right click with the crosshair pointed at nothing (so it never opens or places on a block),
     * like the engine's Pearl Catch does.
     */
    public static void useItem() {
        var mc = MinecraftClient.getInstance();
        useOn(BlockHitResult.createMissed(mc.player.getEyePos(), Direction.UP, mc.player.getBlockPos()));
    }

    /** Vanilla right click on a target (a block face to place on, or a miss to just use the item). */
    public static void useOn(net.minecraft.util.hit.HitResult target) {
        var mc = MinecraftClient.getInstance();
        var previous = mc.crosshairTarget;
        mc.crosshairTarget = target;
        try {
            if (load()) doItemUse.invoke(mc);
            else mc.interactionManager.interactItem(mc.player, net.minecraft.util.Hand.MAIN_HAND);
        } catch (Throwable error) {
            LoggerFactory.getLogger("KOTH").warn("Item use failed", error);
        } finally {
            mc.crosshairTarget = previous;
        }
    }

    /** The engine module that owns the rotation: its Pearl Catch, as for its own pearl throws. */
    private static Object owner() throws ReflectiveOperationException {
        if (owner == null) owner = ((Optional<?>) find.invoke(null, pearlCatchType)).orElse(null);
        return owner;
    }
}
