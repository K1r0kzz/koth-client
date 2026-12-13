package dev.koth.render;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import dev.koth.client.KothClient;

/** Resolution follows the actual pose and framebuffer, not Minecraft GUI units. */
public final class KothRasterQuality {
    private KothRasterQuality() {}

    public static int density(DrawContext graphics, int minimum, int width, int height) {
        var pose = graphics.getMatrices();
        double x = Math.hypot(pose.m00(), pose.m01());
        double y = Math.hypot(pose.m10(), pose.m11());
        var client = MinecraftClient.getInstance();
        double framebuffer = client.getWindow().getFramebufferWidth() / (double)Math.max(1, graphics.getScaledWindowWidth());
        return density(Math.max(x, y) * framebuffer, minimum, width, height);
    }

    public static int density(double pixelsPerUnit, int minimum, int width, int height) {
        int requested = Double.isFinite(pixelsPerUnit) ? (int)Math.ceil(Math.max(1, pixelsPerUnit) * 1.5) : minimum;
        int budget = (int)Math.sqrt(4_194_304.0 / (Math.max(1, width) * (double)Math.max(1, height)));
        return Math.clamp(Math.max(minimum, requested), 1, Math.max(1, Math.min(24, budget)));
    }
}
