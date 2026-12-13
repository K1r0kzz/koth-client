package dev.koth.module.visual;

import dev.koth.BoolSetting;
import dev.koth.IntSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.client.KothVisuals;
import dev.koth.event.AttackEntityEvent;
import dev.koth.event.PacketReceiveEvent;
import dev.koth.event.Render3DEvent;
import dev.koth.math.HitParticle;
import dev.koth.math.UiMath;
import dev.koth.module.misc.CrystalOptimizer;
import dev.koth.render.GlTextureHandle;
import dev.koth.render.Render2D;
import dev.koth.render.StopWatch;
import dev.koth.render.RenderCore;
import dev.koth.render.RoundedTextureShader;
import dev.koth.render.TextureLoader;
import dev.koth.type.AnimationMode;
import dev.koth.world.PositionUtil;
import java.awt.Color;
import java.util.ArrayList;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3d;

public class HitEffect extends Module {
    public HitEffect() {
        dev.koth.ui.bridge.Bootstrap.pre(this);
    }

    private IntSetting amount;
    private IntSetting lifespan;
    private BoolSetting physics;
    private BoolSetting totemPop;
    private static GlTextureHandle glowTexture;
    private static GlTextureHandle popTexture;
    private static final Matrix4f SCRATCH_MATRIX = new Matrix4f();
    private ArrayList particles = new ArrayList();
    private final ArrayList shockwaves = new ArrayList();
    private StopWatch frameTimer = new StopWatch();
    private float stepAccumulatorMs = 0.0F;
    private Object lastWorld = null;

    private static final class ImpactRing {
        final double x, y, z;
        final long startMs;
        final boolean pop;
        ImpactRing(double x, double y, double z, long startMs, boolean pop) {
            this.x = x; this.y = y; this.z = z; this.startMs = startMs; this.pop = pop;
        }
    }

    private static int qualityBudget(int baseCount) {
        String vq = dev.koth.ui.aurora.AuroraState.visualQuality;
        if ("Performance".equalsIgnoreCase(vq)) {
            return Math.max(1, Math.round(baseCount * 0.45F));
        } else if ("Balanced".equalsIgnoreCase(vq)) {
            return Math.max(1, Math.round(baseCount * 0.72F));
        }
        return baseCount;
    }

    @Override
    public void onEnable() {
        this.stepAccumulatorMs = 0.0F;
        this.frameTimer.reset();
    }

    @Override
    public void onDisable() {
        this.particles.clear();
        this.shockwaves.clear();
        this.stepAccumulatorMs = 0.0F;
        this.lastWorld = null;
    }

    @Subscribe
    public void onAttackEntity(AttackEntityEvent event) {
        Entity target = event.getTarget();
        if (target == null) {
            return;
        }

        if (this.shockwaves.size() < 16) {
            this.shockwaves.add(new ImpactRing(target.getX(), target.getY() + target.getHeight() * 0.5, target.getZ(), System.currentTimeMillis(), false));
        }
        for (int particleIndex = 0; particleIndex < qualityBudget(this.amount.getValue()); particleIndex++) {
            if (this.particles.size() <= this.lifespan.getValue() * 20) {
                this.particles
                    .add(
                        new HitParticle(
                            PositionUtil.getEntityPos(target),
                            new Vec3d(
                                target.getX() + (Math.random() - 0.5) * 0.5, target.getY() + Math.random() * 1.0 + 0.5, target.getZ() + (Math.random() - 0.5) * 0.5
                            ),
                            AnimationMode.LEGACY
                        )
                    );
            }
        }
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null) {
            this.particles.clear();
            this.shockwaves.clear();
            this.frameTimer.reset();
            this.stepAccumulatorMs = 0.0F;
            this.lastWorld = null;
            return;
        }
        if (this.lastWorld != mc.world) {
            this.lastWorld = mc.world;
            this.particles.clear();
            this.shockwaves.clear();
            this.stepAccumulatorMs = 0.0F;
            this.frameTimer.reset();
            return;
        }

        if (this.particles.isEmpty() && this.shockwaves.isEmpty()) {
            this.frameTimer.reset();
            this.stepAccumulatorMs = 0.0F;
        } else {
            if (!this.shockwaves.isEmpty()) {
                long nowMs = System.currentTimeMillis();
                Color ac = UiMath.getAccentColor();
                Color hot = dev.koth.addon.module.VisualFx.blend(ac, Color.WHITE, 0.58F);
                this.shockwaves.removeIf(o -> nowMs - ((ImpactRing)o).startMs > (((ImpactRing)o).pop ? 560L : 360L));
                for (Object o : this.shockwaves) {
                    ImpactRing ir = (ImpactRing) o;
                    float dur = ir.pop ? 560F : 360F;
                    float p = MathHelper.clamp((nowMs - ir.startMs) / dur, 0F, 1F);
                    float ease = 1F - (1F - p) * (1F - p);
                    float fade = (1F - p) * (1F - p);
                    float rad = (ir.pop ? 0.25F : 0.14F) + (ir.pop ? 1.55F : 0.85F) * ease;
                    Color baseC = ir.pop ? new Color(255, 214, 72) : ac;
                    Color coreC = ir.pop ? new Color(255, 248, 210) : hot;
                    dev.koth.render.ShapeRenderer.drawGlowRing(event.context, event.renderer,
                            (float) ir.x, (float) ir.y, (float) ir.z, rad, ir.pop ? 0.032F : 0.020F, ir.pop ? 0.20F : 0.12F,
                            dev.koth.addon.module.VisualFx.withAlpha(coreC, Math.round(235F * fade)),
                            dev.koth.addon.module.VisualFx.withAlpha(baseC, Math.round(165F * fade)));
                }
            }
            if (this.particles.isEmpty()) return;
            boolean physicsEnabled = this.physics.getValue();
            float elapsedMs = Math.min(this.frameTimer.getElapsed(), 50.0F);
            this.frameTimer.reset();
            this.stepAccumulatorMs += elapsedMs;
            int steps = Math.min(12, (int)(this.stepAccumulatorMs / 4.0F));
            this.stepAccumulatorMs -= steps * 4.0F;

            for (int step = 0; step < steps; step++) {
                for (HitParticle particle : (Iterable<HitParticle>)(this.particles)) {
                    particle.update(physicsEnabled);
                }
            }

            this.particles.removeIf(candidate -> {
                if (!(Math.sqrt(mc.player.squaredDistanceTo(((dev.koth.math.HitParticle)candidate).getPos())) > 20.0)) {
                    StopWatch ageTimer = ((dev.koth.math.HitParticle)candidate).getAgeTimer();
                    float lifespanMs = this.lifespan.getValue() * 1000;
                    if (!ageTimer.hasElapsed(lifespanMs)) {
                        return false;
                    }
                }

                return true;
            });
            this.renderParticles(
                event,
                    this.particles,
                    UiMath.getAccentColor().brighter(),
                    UiMath.getAccentColor().darker()
            );
        }
    }

    public void renderParticles(Render3DEvent event, ArrayList particleList, Color brightColor, Color darkColor) {
        for (int index = 0, size = particleList.size(); index < size; index++) {
            HitParticle particle = (HitParticle)particleList.get(index);
            Vec3d particlePos = particle.getPos();
            double distance = PositionUtil.getPlayerPos().distanceTo(particlePos);
            if (mc.world.getBlockState(BlockPos.ofFloored(particlePos)).isAir() && (index % 10 == 0 || !(distance > 25.0)) && (index % 3 != 0 || !(distance > 15.0))) {
                int alpha = (int)(255.0F * (1.0F - particle.getLifeProgress(this.lifespan.getValue().intValue() * 1000.0F)));
                alpha = MathHelper.clamp(alpha, 0, 255);
                Color waveColor = getWaveColor(index / 5.0F, 0.5F, brightColor, darkColor);
                renderParticle(event, particle, new Color(waveColor.getRed(), waveColor.getGreen(), waveColor.getBlue(), alpha), particle.mode.equals(AnimationMode.POP) ? 7.0F : 4.5F);
            }
        }
    }

    public static void renderParticle(Render3DEvent event, HitParticle particle, Color tint, float quadSize) {
        if (glowTexture == null) {
            glowTexture = TextureLoader.loadTexture("assets/kothfx/particles/glow.png");
        }

        if (popTexture == null) {
            popTexture = TextureLoader.loadTexture("assets/kothfx/particles/pop.png");
        }

        Vector3d cameraRelativePos = RenderCore.toCameraRelative(event.context, particle.pos.x, particle.pos.y, particle.pos.z);
        GlTextureHandle texture = particle.mode.equals(AnimationMode.POP) ? popTexture : glowTexture;
        if (texture == null) {
            return;
        }
        Matrix4f matrix = SCRATCH_MATRIX.identity();
        matrix.translate((float)cameraRelativePos.x, (float)cameraRelativePos.y, (float)cameraRelativePos.z);
        matrix.scale(0.04F);
        matrix.rotateY((float)Math.toRadians(-event.context.camera().getYaw()));
        matrix.rotateX((float)Math.toRadians(event.context.camera().getPitch()));
        float half = quadSize * 0.5F;
        RoundedTextureShader.drawWorldGlow(event.renderer, event.context, matrix, texture, -half, -half, 0.0F, half, half, 0.0F, tint, true);
        if (!particle.mode.equals(AnimationMode.POP) && tint.getAlpha() > 24) {
            float coreHalf = half * 0.44F;
            RoundedTextureShader.drawWorldGlow(event.renderer, event.context, matrix, texture, -coreHalf, -coreHalf, 0.0F, coreHalf, coreHalf, 0.0F, new Color(255, 255, 255, Math.min(255, tint.getAlpha())), true);
        }
    }

    public static Color getWaveColor(float phaseOffset, float speed, Color firstColor, Color secondColor) {
        Color fallback = Color.BLACK;
        if (firstColor != null && secondColor != null) {
            return blendColors(firstColor, secondColor, (Math.sin(System.currentTimeMillis() / 1.0E8 * speed * 400000.0 + phaseOffset * 0.55F) + 1.0) * 0.5);
        } else {
            return fallback;
        }
    }

    public static Color blendColors(Color first, Color second, double ratio) {
        double inverseRatio = 1.0 - ratio;
        int red = (int)(first.getRed() * ratio + second.getRed() * inverseRatio);
        int green = (int)(first.getGreen() * ratio + second.getGreen() * inverseRatio);
        int blue = (int)(first.getBlue() * ratio + second.getBlue() * inverseRatio);
        if (red < 0 || red > 255) {
            red = Math.max(0, Math.min(255, red));
        }

        if (green < 0 || green > 255) {
            green = Math.max(0, Math.min(255, green));
        }

        if (blue < 0 || blue > 255) {
            blue = Math.max(0, Math.min(255, blue));
        }

        return new Color(red, green, blue);
    }

    @Subscribe
    public void onPacketReceive(PacketReceiveEvent event) {
        // Packets are handled on the network thread; particles are used on the main thread.
        if (this.totemPop.getValue()) {
            if (event.getPacket() instanceof EntityStatusS2CPacket statusPacket && statusPacket.getStatus() == 35) {
                mc.execute(() -> {
                    if (mc.world == null || !(statusPacket.getEntity(mc.world) instanceof PlayerEntity player)) {
                        return;
                    }

                    if (this.shockwaves.size() < 16) {
                        this.shockwaves.add(new ImpactRing(player.getX(), player.getY() + player.getHeight() * 0.55, player.getZ(), System.currentTimeMillis(), true));
                    }
                    for (int particleIndex = 0; particleIndex < qualityBudget(this.amount.getValue() * 2); particleIndex++) {
                        if (this.particles.size() <= this.lifespan.getValue() * 20) {
                            this.particles
                                .add(
                                    new HitParticle(
                                        PositionUtil.getEntityPos(player),
                                        new Vec3d(
                                            player.getX() + (Math.random() - 0.5) * 0.5,
                                            player.getY() + Math.random() * 1.0 + 0.5,
                                            player.getZ() + (Math.random() - 0.5) * 0.5
                                        ),
                                        AnimationMode.POP
                                    )
                                );
                        }
                    }
                });
            }
        }
    }
}
