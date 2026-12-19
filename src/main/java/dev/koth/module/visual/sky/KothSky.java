package dev.koth.module.visual.sky;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class KothSky {
    public static final String NAME = "Sky";
    public static final Logger LOGGER = LoggerFactory.getLogger("KOTH/Sky");
    private static final List<String> QUALITY = List.of("Low", "Medium", "High");

    public record Colours(boolean original, int colour) {}

    public static String palette() {
        return KothRuntimeModules.choice(NAME, "Palette", "KOTH");
    }

    public static int index(String setting, String value) {
        if (setting.equals("Quality")) {
            int index = QUALITY.indexOf(value);
            return index < 0 ? 2 : index;
        }
        for (var style : SkyAppearancePreset.values()) {
            if (style.displayName.equals(value)) return style.ordinal();
        }
        return 0;
    }

    /** The colours of the Colorway style. */
    public static Colorway colorway() {
        return Colorway.of(KothRuntimeModules.choice(NAME, "Sky colorway", Colorway.DEFAULT), () -> new Colorway(
            picked("Sky colour 1", 0xFF8E45F7), picked("Sky colour 2", 0xFF2F8CFF), picked("Sky colour 3", 0xFFFFD8E5)));
    }

    private static int picked(String setting, int fallback) {
        String colour = KothRuntimeModules.choice(NAME, setting, "");
        return colour.matches("#[0-9a-fA-F]{6}") ? Integer.parseInt(colour.substring(1), 16) | 0xFF000000 : fallback;
    }

    /** Horizon (and fog) of a style by night or by day. */
    public static int horizon(SkyAppearancePreset style, boolean day) {
        if (style != SkyAppearancePreset.COLORWAY) return day ? style.secondSkyColor : style.firstSkyColor;
        Colorway way = colorway();
        return (day ? Colorway.mix(Colorway.mix(way.second(), way.main(), .6f), way.light(), .25f)
            : Colorway.mix(0xFF0B0A12, Colorway.mix(way.second(), way.main(), .5f), .42f)) & 0xFFFFFF;
    }

    public static Colours colours(SkyAppearancePreset style) {
        if (style == SkyAppearancePreset.COLORWAY) return new Colours(true, style.colorVariation.key());
        String mode = KothRuntimeModules.choice(NAME, style.displayName + " colours", "Original");
        int base = style == SkyAppearancePreset.GALAXY
            ? SkyPresetCatalog.SIGNATURE.colorVariation.key() : style.colorVariation.key();
        if (mode.equals("Accent")) return new Colours(false, KothRuntimeModules.accent());
        if (mode.equals("Custom")) {
            String color = KothRuntimeModules.choice(NAME, style.displayName + " colour", "");
            if (color.matches("#[0-9a-fA-F]{6}")) return new Colours(false, Integer.parseInt(color.substring(1), 16));
        }
        return new Colours(true, base);
    }

    public static boolean showsSetting(String label) {
        String style = KothRuntimeModules.choice(NAME, "Sky style", "Galaxy");
        boolean galaxy = style.equals("Galaxy");
        boolean colorway = style.equals("Colorway"), holes = style.equals("Black Holes");
        if (label.startsWith("Sky colour ")) {
            return colorway && KothRuntimeModules.choice(NAME, "Sky colorway", Colorway.DEFAULT).equals(Colorway.CUSTOM);
        }
        if (label.endsWith(" colours")) return label.equals(style + " colours");
        if (label.endsWith(" colour")) {
            return label.equals(style + " colour")
                && KothRuntimeModules.choice(NAME, style + " colours", "Original").equals("Custom");
        }
        return switch (label) {
            case "Pattern intensity" -> !galaxy;
            case "Black hole count", "Pull" -> holes;
            case "Sky colorway", "Glass", "Softness" -> colorway;
            case "Palette", "Nebula", "Stars", "Comets", "Aurora", "Planet", "Singularity", "Sun & moon",
                "Tint clouds" -> galaxy;
            case "Shooting stars" -> galaxy && KothRuntimeModules.number(NAME, "Stars", .75, 0, 1) > 0;
            case "Breathing speed" -> KothRuntimeModules.number(NAME, "Liveliness", .6, 0, 1) > 0;
            default -> true;
        };
    }
}
