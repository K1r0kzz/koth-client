package dev.koth.ui.preview;

import java.util.Locale;

/**
 * Decides which stage a visual module is previewed on. Modules are matched by their normalised name
 * (lower case, letters and digits only), so engine, KothVisuals and Pvp ports all land somewhere sensible
 * and a module we have never heard of still gets the studio with a soft aura.
 */
public final class PreviewScene {
    public enum Kind {
        /** Your player in the studio, wearing or showing the module. */
        AVATAR("Player"),
        /** Your player with the module's overlay (boxes, tags, tracers) drawn on top. */
        ESP("ESP"),
        /** An isometric diorama of real block textures. */
        BLOCKS("World"),
        /** A sky over a small landscape, with weather or particles in front. */
        SKY("Sky"),
        /** A first-person arm and held item. */
        HAND("Hand"),
        /** A frozen game frame with the HUD element on it. */
        HUD("HUD");

        public final String label;
        Kind(String label) { this.label = label; }
    }

    public record Spec(Kind kind, String key) {
        public boolean has(String... words) {
            for (String word : words) if (key.contains(word)) return true;
            return false;
        }
    }

    private PreviewScene() {}

    public static String normalise(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    public static Spec of(String name) {
        String key = normalise(name);
        return new Spec(kind(key), key);
    }

    private static Kind kind(String key) {
        if (key.equals("wingshalos")) return Kind.AVATAR;
        // The utility bots: the player with a scene of what the bot does.
        if (any(key, "areaminer", "autobuilder", "elytrapilot", "elytrafinder", "auctionflipper", "villagertrade",
            "tpahere", "rtpbasealert", "spawnerprotect")) return Kind.AVATAR;
        if (any(key, "customsky", "cosmicsky", "sky", "atmosphere", "aurora", "meteor", "constellation", "timechanger",
            "weather", "rain", "atmospheric", "firefly", "pollen", "leaves", "sakura", "wind", "mist", "volumetric",
            "fullbright", "colorgrading", "ambience", "vignette", "motionblur", "depthoffield", "cinematic", "cleanview",
            "wetworld", "visualperformance", "renderoptimizer", "customworld", "fovslider", "zoom")) return Kind.SKY;
        if (any(key, "blockesp", "storage", "loot", "hole", "spawner", "xray", "ore", "chunk", "lightesp", "lightdebug",
            "blockentity", "blockhighlight", "blockoverlay", "placepreview", "blockchips", "farmlag", "itemesp",
            "itemphysics", "explosion", "pearl", "waypoint", "water", "reflection", "terrain", "netherite", "nobounce",
            "activityradar")) return Kind.BLOCKS;
        if (any(key, "showhud", "spotify", "crosshair", "vitals", "totemcounter", "notification", "shulkerpreview",
            "pickupstreak", "hud")) return Kind.HUD;
        if (any(key, "glint", "hand", "swordinspect", "swing", "animations", "totemanimation", "customflame",
            "noflame")) return Kind.HAND;
        if (any(key, "esp", "nametag", "heatcolor", "hitbox", "chams", "healthindicator", "tracer", "targethalo",
            "logout")) return Kind.ESP;
        return Kind.AVATAR;
    }

    private static boolean any(String key, String... words) {
        for (String word : words) if (key.contains(word)) return true;
        return false;
    }
}
