package dev.koth.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.lang.reflect.Field;
import java.util.Arrays;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Many plain colour quads drawn as one GUI element. Minecraft compares every new GUI element against the ones already
 * drawn, so hundreds of small fills (the panel waves) cost far more than the pixels; batched they are one element and
 * look exactly the same (same pipeline and vertices as {@link DrawContext#fill} and {@link DrawContext#fillGradient}).
 * Draw with {@link #fill}/{@link #fillGradient}, then {@link #flush} where the vanilla calls would have ended.
 */
public final class KothQuadBatch {
    /** Read by the ScissorStack mixin: the scissor rectangle DrawContext is using now. */
    public interface ScissorPeek {
        ScreenRect koth$peek();
    }

    private static Field scissorField;
    private static boolean scissorLookedUp;

    private int[] quads = new int[6 * 64];
    private int count;
    /** Set when batching is not possible: quads then go straight to this DrawContext. */
    private DrawContext direct;

    /** Starts a batch on g (drawing straight on it if batching is not possible here). */
    public KothQuadBatch begin(DrawContext g) {
        count = 0;
        direct = available(g) ? null : g;
        return this;
    }

    /** Same corners and colours as DrawContext#fill (which sorts the corners first). */
    public void fill(int x1, int y1, int x2, int y2, int color) {
        if (direct != null) { direct.fill(x1, y1, x2, y2, color); return; }
        if (x1 < x2) { int t = x1; x1 = x2; x2 = t; }
        if (y1 < y2) { int t = y1; y1 = y2; y2 = t; }
        add(x1, y1, x2, y2, color, color);
    }

    /** Same corners and colours as DrawContext#fillGradient (top colour, bottom colour). */
    public void fillGradient(int x1, int y1, int x2, int y2, int top, int bottom) {
        if (direct != null) { direct.fillGradient(x1, y1, x2, y2, top, bottom); return; }
        add(x1, y1, x2, y2, top, bottom);
    }

    private void add(int x0, int y0, int x1, int y1, int c1, int c2) {
        if ((c1 >>> 24) == 0 && (c2 >>> 24) == 0) return; // fully transparent: draws nothing
        if (count * 6 + 6 > quads.length) quads = Arrays.copyOf(quads, quads.length * 2);
        int i = count * 6;
        quads[i] = x0;
        quads[i + 1] = y0;
        quads[i + 2] = x1;
        quads[i + 3] = y1;
        quads[i + 4] = c1;
        quads[i + 5] = c2;
        count++;
    }

    /** Hands the quads drawn so far to Minecraft as one element, inside the current scissor, and starts over. */
    public void flush(DrawContext g) {
        if (count == 0) return;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
        for (int q = 0; q < count; q++) {
            int i = q * 6;
            minX = Math.min(minX, Math.min(quads[i], quads[i + 2]));
            maxX = Math.max(maxX, Math.max(quads[i], quads[i + 2]));
            minY = Math.min(minY, Math.min(quads[i + 1], quads[i + 3]));
            maxY = Math.max(maxY, Math.max(quads[i + 1], quads[i + 3]));
        }
        Matrix3x2f pose = new Matrix3x2f(g.getMatrices());
        ScreenRect scissor = scissor(g);
        ScreenRect bounds = new ScreenRect(minX, minY, Math.max(0, maxX - minX), Math.max(0, maxY - minY))
            .transformEachVertex(pose);
        if (scissor != null) bounds = bounds.intersection(scissor);
        if (bounds != null) {
            ((dev.koth.mixin.DrawContextStateAccessor) g).koth$state().addSimpleElement(new Batch(RenderPipelines.GUI, TextureSetup.empty(), pose,
                Arrays.copyOf(quads, count * 6), count, scissor, bounds));
        }
        count = 0;
    }

    private static ScreenRect scissor(DrawContext g) {
        if (!scissorLookedUp) {
            scissorLookedUp = true;
            for (Field field : DrawContext.class.getDeclaredFields()) {
                if (ScissorPeek.class.isAssignableFrom(field.getType())) {
                    try {
                        field.setAccessible(true);
                        scissorField = field;
                    } catch (RuntimeException ignored) {
                    }
                    break;
                }
            }
        }
        if (scissorField == null) return null;
        try {
            Object stack = scissorField.get(g);
            return stack instanceof ScissorPeek peek ? peek.koth$peek() : null;
        } catch (IllegalAccessException failure) {
            return null;
        }
    }

    /** Whether batching works here (the mixins applied); otherwise callers draw quad by quad. */
    public static boolean available(DrawContext g) {
        if (!((Object) g instanceof dev.koth.mixin.DrawContextStateAccessor)) return false;
        scissor(g);
        return scissorField != null;
    }

    private record Batch(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2fc pose, int[] quads, int count,
                         ScreenRect scissorArea, ScreenRect bounds) implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer vertices) {
            for (int q = 0; q < count; q++) {
                int i = q * 6;
                float x0 = quads[i], y0 = quads[i + 1], x1 = quads[i + 2], y1 = quads[i + 3];
                int c1 = quads[i + 4], c2 = quads[i + 5];
                vertices.vertex(pose, x0, y0).color(c1);
                vertices.vertex(pose, x0, y1).color(c2);
                vertices.vertex(pose, x1, y1).color(c2);
                vertices.vertex(pose, x1, y0).color(c1);
            }
        }
    }
}
