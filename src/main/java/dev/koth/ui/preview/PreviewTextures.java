package dev.koth.ui.preview;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

/**
 * Vanilla block and item textures read from the active resource packs, cropped to their first animation
 * frame, for the isometric dioramas and the first-person hand. Missing textures come back as null.
 */
final class PreviewTextures {
    private static final Map<String, BufferedImage> CACHE = new HashMap<>();
    private static final BufferedImage MISSING = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);

    private PreviewTextures() {}

    static BufferedImage block(String name) { return load("textures/block/" + name + ".png"); }

    static BufferedImage item(String name) { return load("textures/item/" + name + ".png"); }

    /** Forget everything, e.g. after a resource reload. */
    static void clear() { CACHE.clear(); }

    private static BufferedImage load(String path) {
        BufferedImage cached = CACHE.get(path);
        if (cached != null) return cached == MISSING ? null : cached;
        BufferedImage image = null;
        try {
            var resource = MinecraftClient.getInstance().getResourceManager().getResource(Identifier.of("minecraft", path));
            if (resource.isPresent()) {
                try (InputStream stream = resource.get().getInputStream()) {
                    BufferedImage read = ImageIO.read(stream);
                    if (read != null) {
                        int size = Math.min(read.getWidth(), read.getHeight());
                        image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
                        var g = image.createGraphics();
                        g.drawImage(read, 0, 0, size, size, 0, 0, size, size, null);
                        g.dispose();
                    }
                }
            }
        } catch (Exception | LinkageError ignored) {
            image = null;
        }
        CACHE.put(path, image == null ? MISSING : image);
        return image;
    }

    /** The image multiplied by a colour (grass tops, leaves, water). */
    static BufferedImage tinted(String key, BufferedImage source, int rgb) {
        if (source == null) return null;
        String cacheKey = "tint:" + key + ":" + Integer.toHexString(rgb);
        BufferedImage cached = CACHE.get(cacheKey);
        if (cached != null) return cached;
        var copy = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        int r = rgb >> 16 & 255, gr = rgb >> 8 & 255, b = rgb & 255;
        for (int y = 0; y < source.getHeight(); y++) for (int x = 0; x < source.getWidth(); x++) {
            int c = source.getRGB(x, y);
            copy.setRGB(x, y, c & 0xFF000000 | (c >> 16 & 255) * r / 255 << 16 | (c >> 8 & 255) * gr / 255 << 8 | (c & 255) * b / 255);
        }
        CACHE.put(cacheKey, copy);
        return copy;
    }
}
