package dev.koth.module.combat;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.config.KothCatalog;
import dev.koth.config.KothSettings;
import dev.koth.module.KothRuntimeModules;
import com.google.gson.JsonElement;

/**
 * Bridge between KOTH and the Pvp ports compiled in 06-pvp-port (Yarn source, intermediary jar).
 * Each ported module gets a {@link Module} (KOTH settings, bind and switch); the port itself hooks the game
 * through its own mixins (koth-port.mixins.json) and reads its state through {@link Host}.
 */
public final class KothPvpPort {
    private KothPvpPort() {}

    /** KOTH-side state of one ported module; the behaviour lives in dev.koth.port. */
    public static final class Module extends KothPvpCombatModule {
        public Module(KothSettings settings, KothCatalog.Entry entry) { super(settings, entry); }
    }

    public static void install() { dev.koth.combat.Port.install(new Host()); }
    /** Called inside the engine 3D batch (same place as the Auto Crystal highlight). */
    public static void renderWorld() { dev.koth.combat.Port.renderWorld(); }

    /** engine VertexBuilderUtils through reflection, like KothPvpCrystalDraw (names are relocated at release). */
    private static final class Draw {
        private static java.lang.reflect.Method matrix, x, y, z, fill, outline, line, immediate, vertexColor;
        private static boolean failed;
        private static boolean bind() {
            if (matrix != null) return true;
            if (failed) return false;
            try {
                var type = Class.forName("dev.koth.engine.render.VertexBuilderUtils");
                matrix = type.getMethod("getMatrix");
                x = type.getMethod("getAmountX", double.class); y = type.getMethod("getAmount", double.class); z = type.getMethod("getAmountForDouble", double.class);
                fill = type.getMethod("handle", org.joml.Matrix4f.class, float.class, float.class, float.class, float.class, float.class, float.class, float.class, float.class, float.class, float.class);
                outline = type.getMethod("handle", org.joml.Matrix4f.class, float.class, float.class, float.class, float.class, float.class, float.class, int.class, float.class);
                line = type.getMethod("handleForMatrix4fFloat", org.joml.Matrix4f.class, float.class, float.class, float.class, float.class, float.class, float.class, int.class, float.class);
                immediate = type.getMethod("getBufferIMMEDIATE");
                vertexColor = type.getMethod("handleVertexColor", net.minecraft.client.render.VertexConsumer.class, org.joml.Matrix4f.class,
                    float.class, float.class, float.class, int.class, float.class, float.class, float.class, int.class,
                    float.class, float.class, float.class, int.class, float.class, float.class, float.class, int.class);
                return true;
            } catch (ReflectiveOperationException error) { failed = true; return false; }
        }
        static void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int fillColor, int outlineColor) {
            if (!bind()) return;
            try {
                Object transform = matrix.invoke(null);
                float x0 = (float)x.invoke(null, minX), y0 = (float)y.invoke(null, minY), z0 = (float)z.invoke(null, minZ);
                float x1 = (float)x.invoke(null, maxX), y1 = (float)y.invoke(null, maxY), z1 = (float)z.invoke(null, maxZ);
                if (fillColor != 0) fill.invoke(null, transform, x0, y0, z0, x1, y1, z1, ((fillColor >> 16) & 255) / 255f,
                    ((fillColor >> 8) & 255) / 255f, (fillColor & 255) / 255f, (fillColor >>> 24) / 255f);
                if (outlineColor != 0) outline.invoke(null, transform, x0, y0, z0, x1, y1, z1, outlineColor, 1f);
            } catch (ReflectiveOperationException ignored) {}
        }
        static void line(double ax, double ay, double az, double bx, double by, double bz, int color, float width) {
            if (!bind()) return;
            try {
                line.invoke(null, matrix.invoke(null), (float)x.invoke(null, ax), (float)y.invoke(null, ay), (float)z.invoke(null, az),
                    (float)x.invoke(null, bx), (float)y.invoke(null, by), (float)z.invoke(null, bz), color, width);
            } catch (ReflectiveOperationException ignored) {}
        }
        /** Same buffer as the filled box (esp_filled pipeline, no culling), one colour per vertex. */
        static void quad(double[] v, int[] c) {
            if (!bind()) return;
            try {
                Object consumer = immediate.invoke(null);
                Object transform = matrix.invoke(null);
                Object[] args = new Object[18];
                args[0] = consumer; args[1] = transform;
                for (int i = 0; i < 4; i++) {
                    args[2 + i * 4] = (float)x.invoke(null, v[i * 3]);
                    args[3 + i * 4] = (float)y.invoke(null, v[i * 3 + 1]);
                    args[4 + i * 4] = (float)z.invoke(null, v[i * 3 + 2]);
                    args[5 + i * 4] = c[i];
                }
                vertexColor.invoke(null, args);
            } catch (ReflectiveOperationException ignored) {}
        }
    }
    public static boolean ported(String name) { return dev.koth.combat.Port.owns(name); }

    private static final class Host implements dev.koth.combat.PortHost {
        @Override public JsonElement value(String module, String key) { return KothPvpCombat.value(module, key); }
        @Override public boolean enabled(String module) { return KothPvpCombat.owns(module) && KothPvpCombat.enabled(module); }
        @Override public void setEnabled(String module, boolean enabled) { KothRuntimeModules.setEnabled(module, enabled); }
        @Override public void notify(String module, String message) { KothPvpCombat.notice(module, message); }
        @Override public void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int fill, int outline) {
            Draw.box(minX, minY, minZ, maxX, maxY, maxZ, fill, outline);
        }
        @Override public void line(double x1, double y1, double z1, double x2, double y2, double z2, int color, float width) {
            Draw.line(x1, y1, z1, x2, y2, z2, color, width);
        }
        @Override public void quad(double x1, double y1, double z1, int c1, double x2, double y2, double z2, int c2,
                                   double x3, double y3, double z3, int c3, double x4, double y4, double z4, int c4) {
            Draw.quad(new double[]{x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4}, new int[]{c1, c2, c3, c4});
        }
        @Override public int accent() { return dev.koth.client.KothClient.accent(); }
        @Override public boolean friend(String name) {
            return name != null && KothRuntimeModules.friends().stream().anyMatch(friend -> friend.equalsIgnoreCase(name));
        }
    }
}
