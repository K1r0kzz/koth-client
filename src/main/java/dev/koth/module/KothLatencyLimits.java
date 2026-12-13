package dev.koth.module;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.LoggerFactory;

/**
 * Latency settings (Back Track, Knockback Delay, Fake Lag) keep their slider limit, but the exact-value field next to
 * the slider accepts a custom value up to {@link #CUSTOM_MAX} ms. The engine clamps every value to its own limit, so
 * that limit is raised for these settings while the slider keeps showing the original one.
 */
public final class KothLatencyLimits {
    /** Highest custom value (ms) that can be typed for a latency setting. */
    public static final double CUSTOM_MAX = 10_000;

    /** KOTH module name -> setting labels that accept a custom value. */
    private static final Map<String, Set<String>> SETTINGS = Map.of(
        "Back Track", Set.of("Latency"),
        "Knockback Delay", Set.of("Air Delay", "Ground Delay"),
        "Fake Lag", Set.of("Delay"));
    /** Same settings, by engine module class. */
    private static final Map<String, Set<String>> ENGINE = Map.of(
        "BackTrack", Set.of("Latency"),
        "KnockbackDelay", Set.of("Air Delay", "Ground Delay"),
        "FakeLag", Set.of("Delay"));
    /** Engine setting -> its original (slider) limit. */
    private static final Map<Object, Number> sliderMax = new IdentityHashMap<>();

    private KothLatencyLimits() {}

    /** The highest value the exact-value field accepts for this setting. */
    public static double typedMax(String module, String label, double sliderLimit) {
        return SETTINGS.getOrDefault(module, Set.of()).contains(label) ? Math.max(sliderLimit, CUSTOM_MAX) : sliderLimit;
    }

    /** The slider limit to show: the original one for a raised setting. */
    public static Number sliderMax(Object setting, Number engineLimit) {
        return sliderMax.getOrDefault(setting, engineLimit);
    }

    /** How long (ms) the inbound packet queue may hold packets: past the highest custom Knockback Delay. */
    public static long inboundHold() {
        return (long) CUSTOM_MAX + 1000L;
    }

    /** Raises the engine's own limit of this module's latency settings. Runs before the engine loads its config. */
    public static void raise(Object module, List<?> settings, Method settingName) {
        Set<String> labels = ENGINE.get(module.getClass().getSimpleName());
        if (labels == null) return;
        if (module.getClass().getSimpleName().equals("KnockbackDelay")) widenInboundQueue(module);
        for (Object setting : settings) {
            try {
                if (sliderMax.containsKey(setting) || !labels.contains((String) settingName.invoke(setting))) continue;
                String type = setting.getClass().getSimpleName();
                if (type.equals("RangeSetting")) {
                    Field limit = field(setting, "rangeMax");
                    sliderMax.put(setting, limit.getDouble(setting));
                    limit.setDouble(setting, CUSTOM_MAX);
                } else if (type.equals("IntegerSetting")) {
                    Field limit = field(setting, "maxLimit");
                    sliderMax.put(setting, limit.getInt(setting));
                    limit.setInt(setting, (int) CUSTOM_MAX);
                }
            } catch (ReflectiveOperationException | RuntimeException failure) {
                LoggerFactory.getLogger("KOTH").warn("Could not allow custom values for {}", module.getClass().getSimpleName(), failure);
            }
        }
    }

    /** The inbound queue lets every packet through after a fixed 1000 ms; widen it so a custom delay can finish. */
    private static void widenInboundQueue(Object module) {
        try {
            Class<?> inbound = Class.forName("dev.koth.engine.utils.ConnectionTimeUtils$Inbound", true, module.getClass().getClassLoader());
            Field queueField = inbound.getDeclaredField("INBOUND_PACKET_QUEUE");
            queueField.setAccessible(true);
            Object queue = queueField.get(null);
            Field window = field(queue, "windowTimeMs");
            if (window.getLong(queue) < inboundHold()) window.setLong(queue, inboundHold());
        } catch (ReflectiveOperationException | RuntimeException failure) {
            LoggerFactory.getLogger("KOTH").warn("Could not widen the inbound packet queue", failure);
        }
    }

    private static Field field(Object setting, String name) throws NoSuchFieldException {
        Field field = setting.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
