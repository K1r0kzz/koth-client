package dev.koth.addon.fx;

import dev.koth.module.KothRuntimeModules;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.LoggerFactory;

/**
 * Two visuals that draw the same thing at once (two skies, two zooms, two sets of name tags) look broken, so only one
 * of each group stays on: the one you switched on last. Visuals that simply sit side by side are not listed here.
 */
final class KothVisualRivals {
    /** The ported visual first, then the ones of KOTH that do the same. */
    private static final List<List<String>> GROUPS = List.of(
        List.of("Sky +", "Sky", "Custom Sky", "Cosmic Sky"),
        List.of("Zoom +", "Zoom"),
        List.of("Fullbright +", "Fullbright"),
        List.of("Target ESP +", "Target ESP"),
        List.of("Name Tags +", "Name Tags"),
        List.of("Jump Circles +", "Jump Circles"),
        List.of("Shockwave +", "Shockwave"),
        List.of("Custom Crosshair +", "Custom Crosshair"),
        List.of("Freelook +", "Freelook"),
        List.of("Ambience +", "Ambience"),
        List.of("Block Entity Debug +", "Block Entity Debug"),
        List.of("Player ESP", "PlayerESP"),
        List.of("Storage ESP", "StorageESP"),
        List.of("Block ESP", "BlockESP"),
        List.of("Block Outline", "Block Overlay", "BlockHighlight"),
        List.of("Bokeh", "Depth of Field"),
        List.of("Mist", "Dynamic Mist"),
        List.of("Time", "Time Changer"),
        List.of("Weather", "WeatherChanger"),
        List.of("Low Fire", "No Flame", "Custom Flame"),
        List.of("Hand Movement", "Animations", "Swing Animation"),
        List.of("3D Skins", "3D Character"));
    private static final Map<String, Boolean> before = new HashMap<>();

    private KothVisualRivals() {}

    static void tick() {
        for (var group : GROUPS) {
            if (!KothPortedVisuals.owns(group.getFirst())) continue;
            String keep = null;
            int on = 0;
            for (String name : group) {
                boolean now = on(name);
                if (now) {
                    on++;
                    // Just switched on: it wins. Both at once (a config was loaded): KOTH's own, which comes later.
                    if (!before.getOrDefault(name, false) || keep == null) keep = name;
                }
                before.put(name, now);
            }
            if (on < 2) continue;
            for (String name : group) {
                if (name.equals(keep) || !on(name)) continue;
                try {
                    KothRuntimeModules.setEnabled(name, false);
                } catch (RuntimeException | LinkageError error) {
                    LoggerFactory.getLogger("KOTH/Visuals").warn("{} could not be switched off for {}", name, keep, error);
                }
                before.put(name, on(name));
            }
        }
    }

    private static boolean on(String name) {
        return KothRuntimeModules.implemented(name) && KothRuntimeModules.enabled(name);
    }
}
