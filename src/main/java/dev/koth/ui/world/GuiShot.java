package dev.koth.ui.world;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.koth.client.KothClient;
import dev.koth.ui.KothUiSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screen.Screen;
import org.slf4j.LoggerFactory;

/**
 * A live picture of a KOTH GUI: the real screen, drawn off screen at the window's size with a see-through background,
 * kept in a texture with mipmaps so it stays sharp when it is shown small. The setup wizard uses it for its previews.
 * It is only redrawn for a while after {@link #refresh}, so a picture that stands still costs nothing.
 */
public final class GuiShot implements AutoCloseable {
    private static final List<GuiShot> OPEN = new ArrayList<>();
    /** The GUI's own opening animation is over by now; until then it is drawn with animations off. */
    private static final long SETTLED_NS = 1_250_000_000L;
    private static Framebuffer drawing;
    private static int turn;

    private final String name;
    private final boolean animated;
    private final Supplier<? extends Screen> source;
    private final PanelSurface surface;
    private Screen screen;
    private MipFramebuffer target;
    private long until, bornAt;
    private boolean stale = true, drawn, failed;

    /** {@code animated}: the GUI may play its colour animations while it is redrawn. */
    public GuiShot(String name, boolean animated, Supplier<? extends Screen> source) {
        this.name = name;
        this.animated = animated;
        this.source = source;
        this.surface = new PanelSurface("panel/setup_" + name.toLowerCase(java.util.Locale.ROOT));
        OPEN.add(this);
    }

    /** Draws it again now, and on every frame for this long. */
    public void refresh(long nanos) {
        stale = true;
        until = Math.max(until, System.nanoTime() + nanos);
    }

    public boolean ready() { return drawn && !failed && surface.ready(); }

    /** Drawn, or it never will be. */
    public boolean settled() { return drawn || failed; }

    /** The picture over the given area, as large as it takes to cover it; clip the area first. */
    public void draw(DrawContext g, int x, int y, int w, int h) {
        if (!ready() || target == null) return;
        int tw = target.textureWidth, th = target.textureHeight;
        double scale = Math.max(w / (double) tw, h / (double) th);
        int dw = (int) Math.round(tw * scale), dh = (int) Math.round(th * scale);
        // A render target is stored bottom-up, so the picture is read from its last row to its first.
        g.drawTexture(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, surface.id, x + (w - dw) / 2, y + (h - dh) / 2, 0, th,
            dw, dh, tw, -th, tw, th, 0xFFFFFFFF);
    }

    @Override
    public void close() {
        OPEN.remove(this);
        var client = MinecraftClient.getInstance();
        if (screen != null) {
            try {
                screen.removed();
            } catch (RuntimeException error) {
                LoggerFactory.getLogger("KOTH").warn("Closing the {} preview failed", name, error);
            }
        }
        screen = null;
        if (surface.ready()) client.getTextureManager().destroyTexture(surface.id);
        if (target != null) target.delete();
        target = null;
        drawn = false;
    }

    // ---- called by GuiShotMixin, once a frame before the game's own GUI ----

    /** The framebuffer the GUI renderer draws into right now, or null for the usual one. */
    public static Framebuffer drawingTarget() { return drawing; }

    /** The next picture that has to be drawn, one per frame in turns; null when none does. */
    public static GuiShot next() {
        long now = System.nanoTime();
        for (int i = 0; i < OPEN.size(); i++) {
            GuiShot shot = OPEN.get((turn + i) % OPEN.size());
            if (shot.failed || !shot.stale && shot.drawn && now >= shot.until) continue;
            turn = (turn + i + 1) % OPEN.size();
            return shot;
        }
        return null;
    }

    public void render(MinecraftClient client, GuiRenderer renderer, GuiRenderState state, GpuBufferSlice fog, float delta) {
        var settings = KothClient.settings();
        if (settings == null) return;
        var prefs = settings.preferences;
        boolean motion = prefs.motion, frosted = prefs.frosted, welcomed = prefs.welcomed;
        boolean quiet = KothUiSounds.muted;
        stale = false;
        KothUiSounds.muted = true;
        try {
            var window = client.getWindow();
            int fbW = Math.max(1, window.getFramebufferWidth()), fbH = Math.max(1, window.getFramebufferHeight());
            boolean settled = bornAt != 0 && System.nanoTime() - bornAt > SETTLED_NS;
            prefs.motion = motion && animated && settled;
            // Frosted glass blurs what is behind the GUI, and there is nothing behind it here.
            if (client.world != null) prefs.frosted = false;
            int w = window.getScaledWidth(), h = window.getScaledHeight();
            if (screen == null) {
                bornAt = System.nanoTime();
                screen = source.get();
                if (screen instanceof dev.koth.ui.screen.KothDashboard dashboard) dashboard.markHologram();
                screen.init(w, h);
            } else if (screen.width != w || screen.height != h) {
                screen.resize(w, h);
            }
            if (target == null) target = new MipFramebuffer("KOTH preview " + name, fbW, fbH);
            else if (target.textureWidth != fbW || target.textureHeight != fbH) target.resize(fbW, fbH);
            surface.show(target.getColorAttachment(), target.sampledView());
            state.clear();
            // Only the GUI itself: its background belongs to whoever shows the picture.
            screen.render(new DrawContext(client, state, -10_000, -10_000), -10_000, -10_000, delta);
            RenderSystem.getDevice().createCommandEncoder()
                .clearColorAndDepthTextures(target.getColorAttachment(), 0, target.getDepthAttachment(), 1.0);
            drawing = target;
            renderer.render(fog);
            drawing = null;
            PanelSurface.generateMips(target.getColorAttachment());
            drawn = true;
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            LoggerFactory.getLogger("KOTH").warn("The {} preview could not be drawn", name, error);
        } finally {
            drawing = null;
            state.clear();
            prefs.motion = motion;
            prefs.frosted = frosted;
            prefs.welcomed = welcomed;
            KothUiSounds.muted = quiet;
        }
    }
}
