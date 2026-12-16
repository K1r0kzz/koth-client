package dev.koth.module;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import dev.koth.combat.PortModule;
import dev.koth.combat.Render3D;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Waypoints (Visuals), replacing the engine's. Each waypoint remembers the server and the dimension it was made in;
 * Overworld waypoints also show in the Nether at 1/8 of their coordinates and Nether ones in the Overworld at 8x.
 * Share copies a waypoint to the clipboard as plain text ("Base: 120 64 -340 (Overworld)"), and Paste reads that
 * or any text with coordinates in it. They live in config/koth-waypoints.json, not in configs, so loading a config
 * never adds or removes waypoints.
 */
public final class KothWaypoints {
    public static final String NAME = "Waypoints";
    public static final String OVERWORLD = "minecraft:overworld", NETHER = "minecraft:the_nether", END = "minecraft:the_end";
    private static final Module MODULE = new Module();
    private static final List<Point> points = new ArrayList<>();
    private static final int[] COLORS = {0xFF5AC8FA, 0xFFFF6B6B, 0xFF6BE08A, 0xFFFFC857, 0xFFB78CFF, 0xFFFF8AD8, 0xFF4FE0D0};
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(?:\\.\\d+)?");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static boolean loaded;
    private static long clearArmed;

    /**
     * One saved waypoint. {@code server} is empty for waypoints that show on every server (imported ones);
     * {@code icon} is a picture file in config/koth-waypoint-icons, or null / "" for none.
     */
    public record Point(String name, int x, int y, int z, String dimension, String server, int color, String icon) {
        public Point withIcon(String next) { return new Point(name, x, y, z, dimension, server, color, next); }
        public boolean hasIcon() { return icon != null && !icon.isEmpty(); }
    }

    private KothWaypoints() {}

    public static void register(Consumer<PortModule> register) { register.accept(MODULE); }

    private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

    // ---- where we are -----------------------------------------------------------------------

    /** Registry id of the current dimension ("minecraft:overworld"), or "" outside a world. */
    public static String dimension() {
        var world = mc().world;
        return world == null ? "" : world.getRegistryKey().getValue().toString();
    }

    /** The server address, "world:<name>" in singleplayer, or "" when neither is known. */
    public static String server() {
        var client = mc();
        var entry = client.getCurrentServerEntry();
        if (entry != null && entry.address != null) return entry.address.strip().toLowerCase(Locale.ROOT);
        var integrated = client.getServer();
        if (integrated != null) return "world:" + integrated.getSaveProperties().getLevelName();
        return "";
    }

    public static String dimensionLabel(String id) {
        return switch (id) {
            case OVERWORLD -> "Overworld";
            case NETHER -> "Nether";
            case END -> "End";
            default -> id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        };
    }

    // ---- the list ---------------------------------------------------------------------------

    /** Waypoints of this server (all dimensions), the current dimension first. */
    public static List<Point> here() {
        load();
        String server = server(), dimension = dimension();
        var list = new ArrayList<Point>();
        for (var point : points) if (point.server().isEmpty() || point.server().equals(server)) list.add(point);
        list.sort((a, b) -> Boolean.compare(!a.dimension().equals(dimension), !b.dimension().equals(dimension)));
        return list;
    }

    /** Position of a waypoint in the current dimension (8:1 between Overworld and Nether), or null if it has none. */
    public static Vec3d position(Point point) {
        String dimension = dimension();
        double x = point.x() + .5, y = point.y(), z = point.z() + .5;
        if (point.dimension().equals(dimension)) return new Vec3d(x, y, z);
        if (!otherDimension()) return null;
        if (point.dimension().equals(OVERWORLD) && dimension.equals(NETHER)) return new Vec3d(x / 8.0, y, z / 8.0);
        if (point.dimension().equals(NETHER) && dimension.equals(OVERWORLD)) return new Vec3d(x * 8.0, y, z * 8.0);
        return null;
    }

    /** Adds a waypoint where you stand. */
    public static Point addHere() {
        var player = mc().player;
        if (player == null || mc().world == null) {
            notice("Join a world to add a waypoint");
            return null;
        }
        String name;
        try { name = MODULE.text("Name").strip(); } catch (RuntimeException missing) { name = ""; }
        if (name.isEmpty()) name = "Waypoint";
        var block = player.getBlockPos();
        var point = new Point(unique(name), block.getX(), block.getY(), block.getZ(), dimension(), server(), nextColor(), "");
        load();
        points.add(point);
        save();
        notice("Added " + point.name() + " at " + point.x() + " " + point.y() + " " + point.z());
        return point;
    }

    public static void remove(Point point) {
        load();
        if (points.remove(point)) {
            save();
            dropUnusedIcon(point.icon());
            notice("Deleted " + point.name());
        }
    }

    // ---- pictures -----------------------------------------------------------------------------

    private static final int ICON_SIZE = 64;
    private static final java.util.Map<String, net.minecraft.util.Identifier> ICONS = new java.util.HashMap<>();
    private static final java.util.Set<String> BROKEN_ICONS = new java.util.HashSet<>();
    private static volatile boolean choosing;

    private static Path iconFolder() { return dev.koth.KothEdition.configDir().resolve("koth-waypoint-icons"); }

    /** Opens a picture picker; the chosen image is copied (fitted into 64x64) and shown on the waypoint's label. */
    public static void chooseIcon(Point point) {
        if (choosing) return;
        choosing = true;
        Thread picker = new Thread(() -> {
            try {
                String selected;
                try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
                    var filter = stack.mallocPointer(5);
                    for (String pattern : new String[] {"*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"}) filter.put(stack.UTF8(pattern));
                    filter.flip();
                    selected = org.lwjgl.util.tinyfd.TinyFileDialogs.tinyfd_openFileDialog("Picture for " + point.name(),
                        System.getProperty("user.home") + java.io.File.separator, filter, "Pictures", false);
                }
                if (selected == null) return;
                String file = copyIcon(Path.of(selected));
                mc().execute(() -> setIcon(point, file));
            } catch (Exception | LinkageError failed) {
                org.slf4j.LoggerFactory.getLogger("KOTH Waypoints").warn("Could not use that picture", failed);
                mc().execute(() -> notice("Could not use that picture"));
            } finally {
                choosing = false;
            }
        }, "KOTH waypoint picture");
        picker.setDaemon(true);
        picker.start();
    }

    public static void clearIcon(Point point) {
        if (point.hasIcon()) setIcon(point, "");
    }

    private static void setIcon(Point point, String file) {
        load();
        int index = points.indexOf(point);
        if (index < 0) return;
        points.set(index, point.withIcon(file));
        save();
        dropUnusedIcon(point.icon());
        notice(file.isEmpty() ? "Removed the picture of " + point.name() : "Picture set for " + point.name());
    }

    /** Reads any picture Java can read and saves it as a 64x64 PNG (centred, transparent edges). */
    private static String copyIcon(Path source) throws IOException {
        var picture = javax.imageio.ImageIO.read(source.toFile());
        if (picture == null) throw new IOException("Not a picture: " + source.getFileName());
        double scale = Math.min((double) ICON_SIZE / picture.getWidth(), (double) ICON_SIZE / picture.getHeight());
        int w = Math.max(1, (int) Math.round(picture.getWidth() * scale)), h = Math.max(1, (int) Math.round(picture.getHeight() * scale));
        var square = new java.awt.image.BufferedImage(ICON_SIZE, ICON_SIZE, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var g = square.createGraphics();
        try {
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING, java.awt.RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(picture, (ICON_SIZE - w) / 2, (ICON_SIZE - h) / 2, w, h, null);
        } finally {
            g.dispose();
        }
        Files.createDirectories(iconFolder());
        String name = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16) + ".png";
        javax.imageio.ImageIO.write(square, "png", iconFolder().resolve(name).toFile());
        return name;
    }

    /** Deletes a picture file once no waypoint uses it. */
    private static void dropUnusedIcon(String file) {
        if (file == null || file.isEmpty() || points.stream().anyMatch(p -> file.equals(p.icon()))) return;
        var id = ICONS.remove(file);
        if (id != null) mc().getTextureManager().destroyTexture(id);
        try { Files.deleteIfExists(iconFolder().resolve(file)); } catch (IOException ignored) { }
    }

    /** The waypoint's picture as a texture (64x64), or null. Render thread only. */
    public static net.minecraft.util.Identifier icon(Point point) {
        if (!point.hasIcon() || BROKEN_ICONS.contains(point.icon())) return null;
        var known = ICONS.get(point.icon());
        if (known != null) return known;
        String file = point.icon();
        if (!file.matches("[0-9a-f]{16}\\.png")) { BROKEN_ICONS.add(file); return null; }
        try (var stream = Files.newInputStream(iconFolder().resolve(file))) {
            var image = net.minecraft.client.texture.NativeImage.read(stream);
            var id = net.minecraft.util.Identifier.of("kothclient", "waypoint/" + file.substring(0, 16));
            mc().getTextureManager().registerTexture(id, new dev.koth.render.KothUiTexture(() -> "KOTH waypoint picture", image));
            ICONS.put(file, id);
            return id;
        } catch (IOException | RuntimeException failed) {
            BROKEN_ICONS.add(file);
            return null;
        }
    }

    public static int iconSize() { return ICON_SIZE; }

    /** First click arms it, a second click within 3 s deletes this server's waypoints in the current dimension. */
    public static void clearDimension() {
        load();
        String server = server(), dimension = dimension();
        long count = points.stream().filter(p -> p.dimension().equals(dimension) && p.server().equals(server)).count();
        if (count == 0) {
            notice("No waypoints here to delete");
            return;
        }
        long now = System.currentTimeMillis();
        if (now - clearArmed > 3000) {
            clearArmed = now;
            notice("Click again to delete " + count + " waypoint" + (count == 1 ? "" : "s") + " in the " + dimensionLabel(dimension));
            return;
        }
        clearArmed = 0;
        points.removeIf(p -> p.dimension().equals(dimension) && p.server().equals(server));
        save();
        notice("Deleted " + count + " waypoint" + (count == 1 ? "" : "s"));
    }

    // ---- share and paste --------------------------------------------------------------------

    public static String shareText(Point point) {
        return point.name() + ": " + point.x() + " " + point.y() + " " + point.z() + " (" + dimensionLabel(point.dimension()) + ")";
    }

    public static void share(Point point) {
        mc().keyboard.setClipboard(shareText(point));
        notice("Copied " + point.name() + " to the clipboard");
    }

    /** Adds a waypoint from the clipboard: "x y z" or "x z", with an optional name before and dimension after. */
    public static Point paste() {
        if (mc().world == null) {
            notice("Join a world to paste a waypoint");
            return null;
        }
        String text = mc().keyboard.getClipboard();
        var point = parse(text == null ? "" : text.strip());
        if (point == null) {
            notice("No coordinates on the clipboard");
            return null;
        }
        load();
        points.add(point);
        save();
        notice("Added " + point.name() + " at " + point.x() + " " + point.y() + " " + point.z() + " (" + dimensionLabel(point.dimension()) + ")");
        return point;
    }

    static Point parse(String text) {
        if (text.isEmpty() || text.length() > 300) return null;
        String line = text.lines().findFirst().orElse("");
        Matcher numbers = NUMBER.matcher(line);
        var found = new ArrayList<Double>();
        int first = -1;
        while (numbers.find() && found.size() < 3) {
            if (first < 0) first = numbers.start();
            found.add(Double.parseDouble(numbers.group()));
        }
        if (found.size() < 2) return null;
        var player = mc().player;
        double x = found.get(0), y, z;
        if (found.size() == 3) { y = found.get(1); z = found.get(2); }
        else { y = player == null ? 64 : player.getBlockY(); z = found.get(1); }
        String lower = line.toLowerCase(Locale.ROOT);
        String dimension = lower.contains("nether") ? NETHER : lower.contains("(end)") || lower.contains(" end") ? END
            : lower.contains("overworld") ? OVERWORLD : dimension();
        String name = line.substring(0, first).replaceAll("(?i)[\\s:,=]*(x|pos|position|coords?)?[\\s:,=]*$", "").strip();
        if (name.isEmpty()) name = "Pasted";
        if (name.length() > 32) name = name.substring(0, 32).strip();
        return new Point(unique(name), (int)Math.floor(x), (int)Math.floor(y), (int)Math.floor(z), dimension, server(), nextColor(), "");
    }

    // ---- dashboard buttons ------------------------------------------------------------------

    /** Action rows of the Waypoints settings. Returns false for a row that is not one of them. */
    public static boolean action(String key) {
        switch (key) {
            case "Add Here" -> addHere();
            case "Paste" -> paste();
            case "Clear Dimension" -> clearDimension();
            default -> { return false; }
        }
        return true;
    }

    // ---- settings ---------------------------------------------------------------------------

    private static boolean option(String key, boolean fallback) {
        try { return MODULE.flag(key); } catch (RuntimeException missing) { return fallback; }
    }
    private static boolean otherDimension() { return option("Other Dimension", true); }

    private static void notice(String message) {
        try { MODULE.notice(message); } catch (RuntimeException notReady) { /* no settings yet */ }
    }

    private static String unique(String name) {
        load();
        String server = server();
        String candidate = name;
        for (int i = 2; ; i++) {
            String test = candidate;
            if (points.stream().noneMatch(p -> p.name().equalsIgnoreCase(test) && (p.server().equals(server) || p.server().isEmpty()))) return candidate;
            candidate = name + " " + i;
        }
    }

    private static int nextColor() {
        load();
        return COLORS[points.size() % COLORS.length];
    }

    // ---- storage ----------------------------------------------------------------------------

    private static Path file() { return dev.koth.KothEdition.configDir().resolve("koth-waypoints.json"); }

    private static void load() {
        if (loaded) return;
        loaded = true;
        Path file = file();
        try {
            if (Files.exists(file)) {
                List<Point> read = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), new TypeToken<List<Point>>(){}.getType());
                if (read != null) for (var point : read) if (valid(point)) points.add(point);
            } else {
                importEngine();
            }
        } catch (IOException | RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger("KOTH Waypoints").warn("Could not read {}", file, error);
        }
    }

    private static boolean valid(Point point) {
        return point != null && point.name() != null && point.dimension() != null && point.server() != null;
    }

    /** One time: brings over the engine's waypoints (no server or dimension stored, so Overworld on every server). */
    private static void importEngine() {
        for (String folder : new String[] {"kothclient", "kothengine"}) {
            // The engines write their modules.json in Fabric's own config folder, in both editions.
            Path modules = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve(folder).resolve("modules.json");
            if (!Files.exists(modules)) continue;
            try {
                JsonElement root = JsonParser.parseString(Files.readString(modules, StandardCharsets.UTF_8));
                JsonElement list = root.getAsJsonObject().getAsJsonObject("Waypoints").getAsJsonObject("extra").get("waypoints");
                if (!(list instanceof JsonArray array) || array.isEmpty()) continue;
                for (JsonElement element : array) {
                    if (!(element instanceof JsonObject object)) continue;
                    String name = object.has("name") ? object.get("name").getAsString() : "Waypoint";
                    int color = object.has("color") ? object.get("color").getAsInt() | 0xFF000000 : COLORS[points.size() % COLORS.length];
                    points.add(new Point(name, (int)Math.floor(object.get("x").getAsDouble()), (int)Math.floor(object.get("y").getAsDouble()),
                        (int)Math.floor(object.get("z").getAsDouble()), OVERWORLD, "", color, ""));
                }
                save();
                return;
            } catch (IOException | RuntimeException skipped) {
                // Not the engine's layout: nothing to import from this file.
            }
        }
    }

    private static void save() {
        Path file = file(), temp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.writeString(temp, GSON.toJson(points), StandardCharsets.UTF_8);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException error) {
            org.slf4j.LoggerFactory.getLogger("KOTH Waypoints").warn("Could not save {}", file, error);
        }
    }

    // ---- the module -------------------------------------------------------------------------

    static final class Module extends PortModule {
        Module() { super(NAME); }
        boolean flag(String key) { return bool(key); }
        String text(String key) { return mode(key); }

        @Override public void onKey(int key, int action) {
            if (action != 1 || mc.currentScreen != null || !mc.isWindowFocused()) return;
            int bind = key("Add Key");
            if (bind >= 0 && bind == key) addHere();
        }

        @Override public void onRenderWorld(float tickDelta) {
            if (!bool("Beam") || KothStreamer.hideWaypoints()) return;
            var camera = mc.gameRenderer.getCamera().getCameraPos();
            double reach = Math.max(48, mc.options.getClampedViewDistance() * 16 - 24);
            float height = num("Beam Height");
            String dimension = dimension();
            for (var point : here()) {
                Vec3d at = position(point);
                if (at == null) continue;
                at = within(at, camera, reach);
                boolean same = point.dimension().equals(dimension);
                int color = point.color();
                Render3D.box(new Box(at.x - .12, at.y, at.z - .12, at.x + .12, at.y + height, at.z + .12),
                    Render3D.alpha(color, same ? .34F : .18F), Render3D.alpha(color, same ? .8F : .4F));
            }
        }

        @Override public void onRenderHud(DrawContext context, float tickDelta) {
            if (!bool("Label") || mc.options.hudHidden || KothStreamer.hideWaypoints()) return;
            var eye = mc.player.getEyePos();
            var camera = mc.gameRenderer.getCamera().getCameraPos();
            double reach = Math.max(48, mc.options.getClampedViewDistance() * 16 - 24);
            String dimension = dimension();
            var text = mc.textRenderer;
            for (var point : here()) {
                Vec3d at = position(point);
                if (at == null) continue;
                int distance = (int)Math.round(eye.distanceTo(at));
                Vec3d screen = Render3D.toScreen(within(at, camera, reach).add(0, 1.2, 0), tickDelta);
                if (screen == null) continue;
                boolean same = point.dimension().equals(dimension);
                // Fades out as you reach it, so it never sits in your face.
                float fade = (float)Math.clamp((eye.distanceTo(at) - 3.0) / 6.0, 0.0, 1.0);
                if (fade <= .02F) continue;
                String label = point.name() + (same ? "" : " (" + dimensionLabel(point.dimension()) + ")") + "  " + distance + "m";
                int width = text.getWidth(label), x = (int)screen.x - width / 2, y = (int)screen.y - 5;
                context.fill(x - 4, y - 3, x + width + 4, y + 11, Render3D.alpha(same ? 0x96101014 : 0x64101014, fade));
                context.fill(x - 4, y - 3, x - 2, y + 11, Render3D.alpha(point.color(), (same ? 1F : .5F) * fade));
                context.drawText(text, label, x, y, Render3D.alpha(same ? 0xFFFFFFFF : 0xB4FFFFFF, Math.max(.1F, fade)), false);
                var picture = icon(point);
                if (picture != null) {
                    // The picture sits above the label, as wide as the label is tall plus a bit.
                    int size = 20;
                    context.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, picture, (int)screen.x - size / 2, y - 5 - size,
                        0, 0, size, size, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE, Render3D.alpha(0xFFFFFFFF, (same ? 1F : .6F) * fade));
                }
            }
        }

        /** Far waypoints are drawn at the edge of the render distance, in their direction, so they stay visible. */
        private static Vec3d within(Vec3d at, Vec3d camera, double reach) {
            double dx = at.x - camera.x, dz = at.z - camera.z, flat = Math.sqrt(dx * dx + dz * dz);
            if (flat <= reach) return at;
            double scale = reach / flat;
            return new Vec3d(camera.x + dx * scale, at.y, camera.z + dz * scale);
        }
    }
}
