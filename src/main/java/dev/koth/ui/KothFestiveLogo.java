package dev.koth.ui;

import java.time.LocalDate;
import java.time.Month;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;

/** The Santa hat the KOTH mark wears around Christmas. It is drawn over the mark, so the mark keeps its own colour. */
public final class KothFestiveLogo {
    /** The hat covers 96 x 72 units of the 128 unit mark, from this corner. */
    private static final int LEFT = -24, TOP = -36, WIDTH = 96, HEIGHT = 72;
    /** One picture per size, so a small mark never samples a large picture and shimmers. */
    private static final int[] SIZES = {24, 48, 96, 384};
    private static final Identifier[] HATS = new Identifier[SIZES.length];
    private static final boolean SEASON = inSeason(LocalDate.now());

    static {
        for (int i = 0; i < SIZES.length; i++) HATS[i] = Identifier.of("kothclient", "textures/gui/logo-hat-" + SIZES[i] + ".png");
    }

    private KothFestiveLogo() {}

    /** From the first of December to the tenth of January. */
    public static boolean season() {
        return SEASON;
    }

    static boolean inSeason(LocalDate day) {
        return day.getMonth() == Month.DECEMBER || day.getMonth() == Month.JANUARY && day.getDayOfMonth() <= 10;
    }

    /** Puts the hat on a mark drawn at x, y with this size, in the current coordinates of the context. */
    public static void hat(DrawContext g, float x, float y, float size, float alpha) {
        int opacity = Math.round(255 * Math.clamp(alpha, 0, 1));
        if (!SEASON || opacity <= 2 || size <= 0) return;
        var pose = g.getMatrices();
        Matrix3x2f now = new Matrix3x2f(pose);
        double stretch = Math.hypot(now.m00(), now.m01()) * MinecraftClient.getInstance().getWindow().getScaleFactor();
        double wide = size / 128.0 * WIDTH * stretch;
        int pick = 0;
        while (pick < SIZES.length - 1 && SIZES[pick] < wide * .85) pick++;
        int w = SIZES[pick], h = w * HEIGHT / WIDTH;
        pose.pushMatrix();
        try {
            pose.translate(x, y);
            pose.scale(size / 128f, size / 128f);
            g.drawTexture(RenderPipelines.GUI_TEXTURED, HATS[pick], LEFT, TOP, 0, 0, WIDTH, HEIGHT, w, h, w, h, opacity << 24 | 0xFFFFFF);
        } finally {
            pose.popMatrix();
        }
    }
}
