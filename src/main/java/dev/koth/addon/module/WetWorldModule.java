package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.EnumSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.Render3DEvent;
import dev.koth.render.Render2D;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.awt.Color;

@Environment(EnvType.CLIENT)
public class WetWorldModule extends Module {
    public final EnumSetting quality;
    public final FloatSetting reflectionStrength;
    public final FloatSetting darkening;
    public final BoolSetting ripples;
    public final FloatSetting rippleSpeed;
    public final BoolSetting rainOnly;

    public WetWorldModule() {
        super("Wet World", "Makes blocks appear wet with real-time reflections and ripples", Category.Visual.ordinal());
        this.quality = new EnumSetting("Quality", "High", new String[]{"Low", "Medium", "High", "Ultra"});
        this.reflectionStrength = new FloatSetting("Reflection Strength", 0.75F, 0.1F, 1.5F);
        this.darkening = new FloatSetting("Wet Darkening", 0.3F, 0.0F, 0.8F);
        this.ripples = new BoolSetting("Ripples", true);
        this.rippleSpeed = new FloatSetting("Ripple Speed", 1.0F, 0.1F, 3.0F);
        this.rippleSpeed.visibleWhen(v -> this.ripples.getValue());
        this.rainOnly = new BoolSetting("Rain Only", false);

        this.settings.add(this.quality);
        this.settings.add(this.reflectionStrength);
        this.settings.add(this.darkening);
        this.settings.add(this.ripples);
        this.settings.add(this.rippleSpeed);
        this.settings.add(this.rainOnly);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        WetWorldDepthRenderer.getInstance().cleanupCopies();
    }

    public int getQualityIndex() {
        String q = this.quality.getValue();
        if ("Low".equalsIgnoreCase(q)) {
            return 0;
        }
        if ("Medium".equalsIgnoreCase(q)) {
            return 1;
        }
        if ("High".equalsIgnoreCase(q)) {
            return 2;
        }
        return "Ultra".equalsIgnoreCase(q) ? 3 : 2;
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (!this.isEnabled()) return;
        if (mc.world == null || mc.player == null || mc.gameRenderer == null || mc.options == null) return;

        float tickDelta = Render2D.getTickDelta();
        float rainGrad = mc.world.getRainGradient(tickDelta);
        if (this.rainOnly.getValue() && rainGrad <= 0.01F) {
            return;
        }

        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) return;

        Vec3d camPos = camera.getCameraPos();
        float fov = mc.options.getFov().getValue().floatValue();
        Matrix4f projMat;
        if (event.context != null && event.context.projection() != null && event.context.projection().m00() != 0.0F) {
            projMat = new Matrix4f(event.context.projection());
        } else {
            projMat = mc.gameRenderer.getBasicProjectionMatrix(fov);
        }
        if (projMat == null) return;

        Matrix4f invProj = new Matrix4f(projMat).invert();
        Matrix4f viewRot = new Matrix4f().rotation(camera.getRotation());
        float reflStrength = this.reflectionStrength.getValue();
        if (this.rainOnly.getValue()) {
            reflStrength *= MathHelper.clamp(rainGrad, 0.0F, 1.0F);
        }

        float time = (float) VisualFx.timeSec();
        float fogOverride = 0.0F;
        Color fogColor = new Color(0, 0, 0, 0);
        float fogAlpha = 1.0F;

        int viewDist = mc.options.getClampedViewDistance();
        float fogEnd = viewDist * 16.0F;
        float fogStart = fogEnd * 0.75F;

        WetWorldDepthRenderer.render(
                projMat,
                invProj,
                viewRot,
                camPos,
                fov,
                reflStrength,
                this.darkening.getValue(),
                time,
                this.getQualityIndex(),
                this.ripples.getValue(),
                this.rippleSpeed.getValue(),
                rainGrad,
                fogStart,
                fogEnd,
                fogOverride,
                fogColor,
                fogAlpha
        );
    }
}
