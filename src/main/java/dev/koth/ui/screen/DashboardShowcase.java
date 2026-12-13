package dev.koth.ui.screen;

import dev.koth.addon.fx.KothFxVisuals;
import dev.koth.config.KothCatalog;
import dev.koth.config.KothSettings;
import dev.koth.module.KothRuntimeModules;
import dev.koth.module.visual.halo.KothHalo;
import dev.koth.module.visual.sky.KothSky;
import dev.koth.module.visual.sky.KothSkyPreview;
import dev.koth.module.visual.wings.KothWings;
import dev.koth.ui.KothShowcaseForce;
import dev.koth.ui.preview.PreviewAvatar;
import dev.koth.ui.preview.PreviewPainter;
import dev.koth.ui.preview.PreviewScene;
import dev.koth.ui.preview.PreviewStudio;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.screen.Screen;

/**
 * The showcase: a panel that slides out to the right of the dashboard while a visual module is selected.
 * Every visual gets a stage (see {@link PreviewScene}); player stages show a turntable Steve, Herobrine or
 * you that turns on its own, follows the cursor with its head and spins when dragged.
 */
public abstract class DashboardShowcase extends DashboardModules {
    /** Modules outside the Visuals category that still change how things look. */
    protected static final Set<String> EXTRA_SHOWCASE = Set.of(
        "Capes Library", "CustomSkin", "SkinProtect", "Name Protect", "Custom Crosshair", "Time Changer",
        "WeatherChanger", "Zoom", "FOVSlider", "Hit Boxes");
    /** engine cosmetics whose renderer draws on the preview player while it is forced on. */
    private static final Set<String> FORCED_KOTH = Set.of("China Hat", "Capes Library", "CustomSkin", "SkinProtect");
    /** Modules whose whole point is your own skin. */
    private static final Set<String> OWN_SKIN = Set.of("CustomSkin", "SkinProtect", "Capes Library");

    /** Width of the folded preview tab. */
    protected static final int SHOWCASE_TAB = 34;

    private final PreviewStudio studio = new PreviewStudio();
    private String studioModule;
    private long studioSince;
    private long studioFrame;
    private Slider spin;
    private double spinLastX;
    private double spinVelocity;
    private boolean spun;

    protected DashboardShowcase(KothSettings settings, KothCatalog catalog, Screen parentScreen) {
        super(settings, catalog, parentScreen);
    }

    /** The module the showcase previews, or null when nothing visual is selected. */
    protected KothCatalog.Entry showcaseModule() {
        if (!view.equals("Modules") || selectedModule == null) return null;
        return catalog.modules().stream().filter(item -> item.name().equals(selectedModule))
            .filter(item -> ("Visuals".equals(item.category()) || "Bots".equals(item.category()) || EXTRA_SHOWCASE.contains(item.name()))
                && playerPreview(item.name()) || visualStyleKey(item.name()) != null)
            .findFirst().orElse(null);
    }

    /** Only modules that show on a player get the preview; world, sky, hand and HUD effects don't. */
    private static boolean playerPreview(String name) {
        if (FORCED_KOTH.contains(name) || OWN_SKIN.contains(name) || name.equals("Name Protect")) return true;
        return PreviewPainter.showsOnPlayer(PreviewScene.of(name));
    }

    protected void drawShowcase(KothCatalog.Entry item, Box panel) {
        String name = item.name();
        var spec = PreviewScene.of(name);
        boolean wings = name.equals(KothWings.MODULE), sky = name.equals(KothSky.NAME);
        boolean player = spec.kind() == PreviewScene.Kind.AVATAR || spec.kind() == PreviewScene.Kind.ESP
            || spec.kind() == PreviewScene.Kind.SKY && !sky;
        if (!name.equals(studioModule)) { studioModule = name; studioSince = frameTime; spun = false; }
        float entry = (float) progress(studioSince, 420);

        if (settings.preferences.showcaseCollapsed) {
            drawFoldedShowcase(panel);
            return;
        }
        plate(panel, 13, PANEL_FILL, PANEL_FILL, 0x24FFFFFF);
        // Header: eyebrow and stage kind, name, live state, and the button that folds the panel away.
        int x = panel.x + 18, right = panel.right() - 18;
        text("PREVIEW", x, panel.y + 15, 10, MUTED, true);
        button(new Box(right - 22, panel.y + 10, 24, 21), "›", false, () -> foldShowcase(true));
        String kind = spec.kind().label;
        int kindW = textWidth(kind, 10, false) + 16;
        Box pill = new Box(right - 28 - kindW, panel.y + 12, kindW, 17);
        plate(pill, 8, alpha(accent, .14f), alpha(accent, .14f), alpha(accent, .35f));
        text(kind, pill.x + 8, pill.y + 3, 10, mix(accent, INK, .45f), false);
        text(fit(KothCatalog.displayName(name), right - x, 15, true), x, panel.y + 32, 15, INK, true);
        boolean live = enabled(name);
        paint.fadingPanel(graphics, x, panel.y + 56, 6, 6, 3, live ? 0xFF5BE08A : 0xFF6E6A78, 0, 255);
        text(live ? "On in game" : "Off in game · previewing", x + 11, panel.y + 52, 10, MUTED, false);

        // Footer: controls and the description.
        List<String> description = wrap(moduleDescription(item), panel.w - 36);
        if (description.size() > 2) description = List.of(description.get(0), fit(description.get(1) + "…", panel.w - 36, 11, false));
        int descH = description.isEmpty() ? 0 : description.size() * 14 + 6;
        boolean picker = player && !wings && !dev.koth.ui.preview.BotAvatar.ownCharacter(spec);
        int rows = (wings ? 2 : 0) + (sky ? 1 : 0) + (picker ? 1 : 0);
        int controlsH = rows * 29;
        int bottom = panel.bottom() - 14;
        Box stage = new Box(panel.x + 14, panel.y + 72, panel.w - 28, Math.max(80, bottom - descH - controlsH - (panel.y + 72) - 4));

        drawStage(item, spec, stage, entry, wings, sky);

        int y = stage.bottom() + 8;
        if (wings) {
            int half = (stage.w - 6) / 2;
            button(new Box(stage.x, y, half, 24), "Wings", !haloTab, () -> selectCosmeticTab(false));
            button(new Box(stage.x + half + 6, y, stage.w - half - 6, 24), "Halos", haloTab, () -> selectCosmeticTab(true));
            y += 29;
            styleSelector(item, stage.x, stage.right(), y);
            y += 29;
        } else if (sky) {
            styleSelector(item, stage.x, stage.right(), y);
            y += 29;
        } else if (picker) {
            skinPicker(new Box(stage.x, y, stage.w, 24), OWN_SKIN.contains(name));
            y += 29;
        }
        int ty = bottom - descH + 4;
        for (String line : description) {
            text(line, x - 4, ty, 11, alpha(MUTED, .95f), false);
            ty += 14;
        }
    }

    /** The folded preview: a narrow tab with the word PREVIEW down it; a click opens the panel again. */
    private void drawFoldedShowcase(Box panel) {
        boolean hover = panel.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        plate(panel, 11, hover ? mix(PANEL_FILL, accent, .12f) : PANEL_FILL, PANEL_FILL, hover ? alpha(accent, .45f) : 0x24FFFFFF);
        int cx = panel.x + panel.w / 2;
        String arrow = "‹";
        text(arrow, cx - textWidth(arrow, 14, true) / 2, panel.y + 12, 14, hover ? INK : MUTED, true);
        String word = "PREVIEW";
        int y = panel.y + 40;
        for (int i = 0; i < word.length(); i++) {
            String letter = word.substring(i, i + 1);
            text(letter, cx - textWidth(letter, 10, true) / 2, y, 10, hover ? mix(accent, INK, .4f) : MUTED, true);
            y += 13;
        }
        tap(panel, () -> foldShowcase(false), null);
    }

    private void foldShowcase(boolean folded) {
        settings.preferences.showcaseCollapsed = folded;
        settings.save();
    }

    private void skinPicker(Box row, boolean ownSkin) {
        String current = ownSkin ? PreviewAvatar.YOU : settings.preferences.previewSkin;
        String[] skins = {PreviewAvatar.STEVE, PreviewAvatar.HEROBRINE, PreviewAvatar.YOU};
        int gap = 5, w = (row.w - gap * 2) / 3;
        for (int i = 0; i < 3; i++) {
            String skin = skins[i];
            Box box = new Box(row.x + i * (w + gap), row.y, i == 2 ? row.right() - (row.x + i * (w + gap)) : w, row.h);
            boolean selected = skin.equals(current);
            button(box, skin, selected, ownSkin ? () -> { } : () -> {
                settings.preferences.previewSkin = skin;
                settings.save();
            });
        }
    }

    private void drawStage(KothCatalog.Entry item, PreviewScene.Spec spec, Box stage, float entry, boolean wings, boolean sky) {
        String name = item.name();
        boolean motion = settings.preferences.motion;
        double seconds = Math.clamp((frameTime - studioFrame) / 1_000_000_000.0, 0, .05);
        studioFrame = frameTime;
        double t = (frameTime - opened) / 1_000_000_000.0;
        boolean hover = hitClip == null ? stage.has(mouseX, mouseY) : hitClip.has(mouseX, mouseY) && stage.has(mouseX, mouseY);

        plate(stage, 10, 0xFF0D0C10, 0xFF0D0C10, 0);
        Box art = new Box(stage.x + 1, stage.y + 1, stage.w - 2, stage.h - 2);
        var placement = PreviewPainter.placement(spec, art.w, art.h, wings && haloTab);
        boolean hasPlayer = placement.size() > 0;

        // Turntable: drag to spin with momentum; otherwise it turns slowly on its own.
        boolean dragging = spin != null && drag == spin;
        if (spin != null && !dragging) { spin = null; studio.fling(spinVelocity * .22); spinVelocity = 0; }
        studio.step(seconds, motion && !dragging && !hover && !spun, dragging);
        if (hasPlayer) {
            tap(art, () -> {
                spinLastX = mouseX;
                spinVelocity = 0;
                spun = true;
                spin = new Slider(art, art.x, art.right(), 0, value -> {
                    double delta = value - spinLastX;
                    spinLastX = value;
                    studio.push(delta * 1.15);
                    spinVelocity = spinVelocity * .6 + delta * 1.15 / Math.max(.008, seconds) * .4;
                });
                drag = spin;
            }, null);
        }

        // Layers: Java2D backdrop, the 3D player, Java2D foreground, then labels.
        int[] scissor = {art.x, art.y, art.right(), art.bottom()};
        graphics.enableScissor(scissor[0], scissor[1], scissor[2], scissor[3]);
        try {
            if (sky) {
                if (skyPreview == null) skyPreview = new KothSkyPreview(client.getTextureManager());
                skyPreview.draw(graphics, art.x, art.y, art.w, art.h, motion);
            }
            var labels = new ArrayList<PreviewPainter.Label>();
            studio.paint(client.getTextureManager(), spec, art.w, art.h, t, accent, motion, PreviewAvatar.inWorld(), sky,
                placement, labels);
            studio.drawBack(graphics, art.x, art.y, art.w, art.h);
            if (hasPlayer) drawPlayer(item, spec, art, placement, t, motion, hover, wings);
            studio.drawFront(graphics, art.x, art.y, art.w, art.h);
            for (var label : labels) {
                int size = label.size();
                int lx = Math.round(art.x + label.x() - (label.centered() ? textWidth(label.text(), size, label.bold()) / 2f : 0));
                int ly = Math.round(art.y + label.y());
                text(label.text(), lx + 1, ly + 1, size, alpha(0xFF000000, ((label.color() >>> 24) / 255f) * .55f), label.bold());
                text(label.text(), lx, ly, size, label.color(), label.bold());
            }
            if (hasPlayer && !spun && art.h > 150) {
                String hint = "Drag to turn";
                float fade = hover ? 1 : .55f;
                text(hint, art.x + (art.w - textWidth(hint, 10, false)) / 2, art.y + 9, 10, alpha(MUTED, .8f * fade), false);
            }
            if (entry < 1) paint.fadingPanel(graphics, art.x, art.y, art.w, art.h, 9, 0xFF0D0C10, 0, Math.round(255 * (1 - entry)));
        } finally {
            graphics.disableScissor();
        }
        plate(stage, 10, 0, 0, hover ? alpha(accent, .35f) : 0x1AFFFFFF);

        if (wings && !haloTab && art.w >= 120 && art.h >= 80) {
            button(new Box(art.right() - 52, art.bottom() - 30, 46, 22), "Flap", false, KothWings::flapPreview);
        }
        if (hasPlayer && spun && art.w >= 120) {
            button(new Box(art.right() - 30, art.y + 6, 24, 22), "↺", false, () -> { studio.reset(); spun = false; });
        }
    }

    private void drawPlayer(KothCatalog.Entry item, PreviewScene.Spec spec, Box art, PreviewPainter.Placement at,
                            double t, boolean motion, boolean hover, boolean wings) {
        String name = item.name();
        String skin = OWN_SKIN.contains(name) ? PreviewAvatar.YOU : settings.preferences.previewSkin;
        var state = PreviewAvatar.state(skin, PreviewAvatar.YOU.equals(skin));
        var pose = PreviewPainter.pose(spec, t, motion);
        state.hurt = pose.hurt();
        state.handSwingProgress = pose.swing();
        state.limbSwingAnimationProgress = pose.walk();
        state.limbSwingAmplitude = pose.walkAmount();
        if (wings) KothWings.tagPreview(state, haloTab ? KothHalo.NAME : KothWings.NAME, motion);
        // Show a switched-off cosmetic on the preview player; cleared at the end of the frame.
        if (!enabled(name)) {
            if (FORCED_KOTH.contains(name)) KothShowcaseForce.force(KothRuntimeModules.runtimeSource(name));
            else if (spec.has("pharaoh", "character")) KothShowcaseForce.force(KothFxVisuals.module(name));
        }

        float feet = art.y + at.feet() - at.size() * pose.lift();
        float cx = art.x + at.cx();
        float centreY = feet - at.size() * .9625f;
        // Head follows the cursor over the stage, like the inventory player.
        double lookX = 0, lookY = 0;
        if (hover) {
            lookX = Math.atan((cx - mouseX) * unitX / 40.0) * 20;
            lookY = -Math.atan(((feet - at.size() * 1.55f) - mouseY) * unitY / 40.0) * 20;
        } else if (motion) {
            lookX = Math.sin(t * .5) * 6;
            lookY = Math.sin(t * .37) * 3;
        }
        double headYaw = ease(studioLook, "x", lookX, hover ? 14 : 4);
        double headPitch = ease(studioLook, "y", lookY, hover ? 14 : 4);

        var pose3 = graphics.getMatrices();
        pose3.pushMatrix();
        try {
            pose3.identity();
            int halfW = Math.round(Math.max(art.w, at.size() * 3.6f) / 2f * unitX);
            int halfH = Math.round(Math.max(art.h, at.size() * 2.6f) / 2f * unitY);
            int px = Math.round(cx * unitX), py = Math.round(centreY * unitY);
            PreviewAvatar.draw(graphics, dev.koth.ui.preview.BotAvatar.dress(spec, state), px - halfW, py - halfH, px + halfW, py + halfH, at.size() * unitY,
                (float) studio.yaw(), (float) headYaw, (float) headPitch, wings && haloTab ? -4 : 6);
        } finally {
            pose3.popMatrix();
        }
    }

    private final java.util.Map<String, Double> studioLook = new java.util.HashMap<>();

    /** Frees the preview textures when the dashboard closes. */
    protected void closeShowcase() { studio.close(); }
}
