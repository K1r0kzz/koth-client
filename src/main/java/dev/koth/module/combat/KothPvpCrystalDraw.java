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

import dev.koth.client.KothClient;

import java.lang.reflect.Method;
import org.joml.Matrix4f;

/** Submit source highlight bounds through the destination's existing 3D batch. */
public final class KothPvpCrystalDraw {
    private static Method matrix, x, y, z, fill, outline;
    private static boolean unavailable;
    public static void draw(KothPvpCrystalHighlight.Frame frame) {
        if (frame == null || unavailable) return;
        try {
            if (matrix == null) {
                var type = Class.forName("dev.koth.engine.render.VertexBuilderUtils");
                matrix = type.getMethod("getMatrix");
                x = type.getMethod("getAmountX", double.class); y = type.getMethod("getAmount", double.class); z = type.getMethod("getAmountForDouble", double.class);
                fill = type.getMethod("handle", Matrix4f.class, float.class, float.class, float.class, float.class, float.class, float.class, float.class, float.class, float.class, float.class);
                outline = type.getMethod("handle", Matrix4f.class, float.class, float.class, float.class, float.class, float.class, float.class, int.class, float.class);
            }
            Object transform = matrix.invoke(null);
            float x0 = (float)x.invoke(null, (double)frame.minX()), y0 = (float)y.invoke(null, (double)frame.minY()), z0 = (float)z.invoke(null, (double)frame.minZ());
            float x1 = (float)x.invoke(null, (double)frame.maxX()), y1 = (float)y.invoke(null, (double)frame.maxY()), z1 = (float)z.invoke(null, (double)frame.maxZ());
            int color = frame.fill();
            fill.invoke(null, transform, x0, y0, z0, x1, y1, z1, ((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
            outline.invoke(null, transform, x0, y0, z0, x1, y1, z1, frame.outline(), 1f);
        } catch (ClassNotFoundException missing) { unavailable = true; return;
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Pvp highlight renderer binding failed", error); }
    }
}
