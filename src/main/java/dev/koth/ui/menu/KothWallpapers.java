package dev.koth.ui.menu;

import dev.koth.client.KothClient;
import dev.koth.render.KothUiTexture;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

/** Menu wallpapers: each is a palette for the painted sky plus how strong the aurora and stars are. */
public final class KothWallpapers {
    public enum Wallpaper {
        NEBULA("Nebula", "Your accent colour, drifting clouds", 0, 1f),
        AURORA("Aurora", "Northern lights over a dark sky", 1, 1f),
        SUNSET("Sunset", "Warm dusk clouds", 0, .8f),
        OCEAN("Ocean", "Deep blue currents", 0, .9f),
        VOID("Void", "Almost black, only the stars", 0, 1.35f);

        public final String label, description;
        /** 0 = aurora only at night, 1 = always on. */
        public final int aurora;
        public final float stars;

        Wallpaper(String label, String description, int aurora, float stars) {
            this.label = label;
            this.description = description;
            this.aurora = aurora;
            this.stars = stars;
        }

        /** Deep, mid and glow colours of the painted sky. */
        public int[] palette(int accent) {
            return switch (this) {
                case NEBULA -> new int[]{0xFF08050F, KothMenuStyle.mix(accent, 0xFF120A22, .62f), KothMenuStyle.mix(accent, 0xFFFFFFFF, .12f)};
                case AURORA -> new int[]{0xFF03070B, 0xFF0B3138, 0xFF5BE3C2};
                case SUNSET -> new int[]{0xFF12060A, 0xFF6E2234, 0xFFFFA36B};
                case OCEAN -> new int[]{0xFF020812, 0xFF0F3A72, 0xFF6FD2FF};
                case VOID -> new int[]{0xFF040306, 0xFF0B0910, 0xFF1C1826};
            };
        }

        public static Wallpaper of(String name) {
            if (name != null) for (Wallpaper w : values()) if (w.label.equalsIgnoreCase(name)) return w;
            return NEBULA;
        }
    }

    private static final int PREVIEW_W = 160, PREVIEW_H = 90;
    private static final Map<Wallpaper, Identifier> previews = new EnumMap<>(Wallpaper.class);
    private static final Map<Wallpaper, KothUiTexture> previewTextures = new EnumMap<>(Wallpaper.class);
    private static final Map<Wallpaper, CompletableFuture<int[]>> pending = new EnumMap<>(Wallpaper.class);
    private static final Map<Wallpaper, Integer> previewAccent = new EnumMap<>(Wallpaper.class);

    private KothWallpapers() {}

    public static Wallpaper current() {
        var settings = KothClient.settings();
        return settings == null ? Wallpaper.NEBULA : Wallpaper.of(settings.preferences.menuWallpaper);
    }

    public static void select(Wallpaper wallpaper) {
        var settings = KothClient.settings();
        if (settings == null) return;
        settings.preferences.menuWallpaper = wallpaper.label;
        settings.save();
    }

    /** A small painted preview of the wallpaper, or null while it is still being painted. */
    public static Identifier preview(Wallpaper wallpaper) {
        int accent = KothMenuStyle.accent();
        var manager = MinecraftClient.getInstance().getTextureManager();
        Identifier id = previews.get(wallpaper);
        KothUiTexture texture = previewTextures.get(wallpaper);
        boolean alive = id != null && texture != null && manager.getTexture(id) == texture
            && texture.getGlTexture() != null && !texture.getGlTexture().isClosed();
        if (alive && previewAccent.getOrDefault(wallpaper, 0) == accent) return id;
        var job = pending.get(wallpaper);
        if (job == null) {
            pending.put(wallpaper, CompletableFuture.supplyAsync(() -> KothMenuStyle.paintSky(wallpaper, accent, PREVIEW_W, PREVIEW_H)));
            previewAccent.put(wallpaper, accent);
            return alive ? id : null;
        }
        if (!job.isDone()) return alive ? id : null;
        pending.remove(wallpaper);
        int[] pixels = job.getNow(null);
        if (pixels == null) return null;
        var image = new NativeImage(PREVIEW_W, PREVIEW_H, false);
        for (int y = 0; y < PREVIEW_H; y++) for (int x = 0; x < PREVIEW_W; x++) image.setColorArgb(x, y, pixels[y * PREVIEW_W + x]);
        Identifier fresh = Identifier.of("kothclient", "menu/wallpaper_" + wallpaper.name().toLowerCase(Locale.ROOT) + "_" + System.nanoTime());
        texture = new KothUiTexture(() -> "KOTH wallpaper preview", image);
        manager.registerTexture(fresh, texture);
        if (id != null) manager.destroyTexture(id);
        previews.put(wallpaper, fresh);
        previewTextures.put(wallpaper, texture);
        return fresh;
    }

    public static int previewWidth() { return PREVIEW_W; }
    public static int previewHeight() { return PREVIEW_H; }
}
