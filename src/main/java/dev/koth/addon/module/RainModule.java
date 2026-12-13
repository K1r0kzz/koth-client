package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.EnumSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.ClientTickEvent;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.DrawPipelines;
import dev.koth.render.MappedMeshBuilder;
import dev.koth.type.GlPrimitive;
import dev.koth.ui.mc.StreamProofManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap.Type;
import net.minecraft.world.LightType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

@Environment(EnvType.CLIENT)
public class RainModule extends Module {
    public final EnumSetting preset;
    public final FloatSetting density;
    public final FloatSetting radius;
    public final FloatSetting altitude;
    public final FloatSetting dropSize;
    public final FloatSetting fallSpeed;
    public final FloatSetting wind;
    public final FloatSetting opacity;
    public final BoolSetting splashes;
    public final BoolSetting droplets;
    public final BoolSetting groundMist;
    public final BoolSetting lightning;
    public final BoolSetting skyCheck;
    public final BoolSetting onlyWhenRaining;
    public final EnumSetting colorMode;
    public final ColorSetting customColor;
    public final BoolSetting wetGround;
    public final FloatSetting wetness;
    public final FloatSetting puddleCoverage;
    public final FloatSetting reflectionStrength;
    public final FloatSetting reflectionDistance;
    public final EnumSetting reflectionQuality;
    public final BoolSetting puddleRipples;
    public final FloatSetting rippleStrength;

    public final Matrix4f viewMatrixScratch;
    public final Random random;
    public float clock;
    public float flash;
    public int cacheTicks;
    public float nextFlashIn;
    public float cachedPresetWind;
    public float cachedPresetDensity;
    public float cachedPresetMass;
    public long lastFrameNanos;

    public final List<RainModule.Drop> drops;
    public final List<RainModule.Splash> splashList;
    public final List<RainModule.Droplet> dropletList;
    public final List<RainModule.Mist> mistList;
    public final List<RainModule.Drop> dropPool;
    public final List<RainModule.Splash> splashPool;
    public final List<RainModule.Droplet> dropletPool;
    public final List<RainModule.Mist> mistPool;
    public final long[] groundCacheKeys;
    public final int[] groundCacheValues;
    public final Mutable mutablePos;
    public final Mutable blockCheckPos;
    public final WetSurfacePostProcessor.Parameters wetParameters;
    private final MatrixStack renderMatrices = new MatrixStack();
    private Object lastWorld;

    public static final float[] SIN_TABLE = new float[4096];
    public static final float[] RIPPLE_SIN = new float[15];
    public static final float[] RIPPLE_COS = new float[15];
    public static RainModule instance;

    static {
        for (int i = 0; i < 4096; i++) {
            SIN_TABLE[i] = (float) Math.sin((i + 0.5F) / 4096.0F * (Math.PI * 2.0));
        }
        for (int i = 0; i <= 14; i++) {
            double ang = (Math.PI / 7.0) * i;
            RIPPLE_COS[i] = (float) Math.cos(ang);
            RIPPLE_SIN[i] = (float) Math.sin(ang);
        }
    }

    public RainModule() {
        super("Rain", "Realistic volumetric rain with wet ground, puddles, splashes, mist and lightning", Category.Visual.ordinal());

        this.preset = new EnumSetting("Preset", "Rain", new String[]{"Rain", "Drizzle", "Downpour", "Storm"});
        this.density = new FloatSetting("Density", 1.0F, 0.1F, 3.0F);
        this.radius = new FloatSetting("Radius", 26.0F, 8.0F, 64.0F);
        this.altitude = new FloatSetting("Spawn Altitude", 16.0F, 6.0F, 40.0F);
        this.dropSize = new FloatSetting("Drop Size", 1.0F, 0.3F, 2.5F);
        this.fallSpeed = new FloatSetting("Fall Speed", 1.0F, 0.3F, 2.5F);
        this.wind = new FloatSetting("Wind", 1.0F, 0.0F, 3.0F);
        this.opacity = new FloatSetting("Opacity", 1.0F, 0.1F, 2.0F);
        this.splashes = new BoolSetting("Splashes", true);
        this.droplets = new BoolSetting("Droplets", true);
        this.droplets.visibleWhen(v -> this.splashes.getValue());
        this.groundMist = new BoolSetting("Ground Mist", true);
        this.lightning = new BoolSetting("Lightning Flashes", false);
        this.skyCheck = new BoolSetting("Sky Check", true);
        this.onlyWhenRaining = new BoolSetting("Only When Raining", false);
        this.colorMode = new EnumSetting("Color Mode", "Realistic", new String[]{"Realistic", "Theme", "Custom"});
        // Exact RGB of original -4204314 (0xFFBFD9F6)
        this.customColor = new ColorSetting("Drop Color", new Color(0xBF, 0xD9, 0xF6, 0xFF));
        this.customColor.visibleWhen(v -> "Custom".equals(this.colorMode.getValue()));

        this.wetGround = new BoolSetting("Wet Ground", true);
        this.wetness = new FloatSetting("Wetness", 1.25F, 0.1F, 2.0F);
        this.wetness.visibleWhen(v -> this.wetGround.getValue());
        this.puddleCoverage = new FloatSetting("Puddle Coverage", 0.9F, 0.05F, 1.0F);
        this.puddleCoverage.visibleWhen(v -> this.wetGround.getValue());
        this.reflectionStrength = new FloatSetting("Reflection Strength", 1.55F, 0.1F, 2.0F);
        this.reflectionStrength.visibleWhen(v -> this.wetGround.getValue());
        this.reflectionDistance = new FloatSetting("Reflection Distance", 56.0F, 12.0F, 96.0F);
        this.reflectionDistance.visibleWhen(v -> this.wetGround.getValue());
        this.reflectionQuality = new EnumSetting("Reflection Quality", "Balanced", new String[]{"Balanced", "Performance", "High"});
        this.reflectionQuality.visibleWhen(v -> this.wetGround.getValue());
        this.puddleRipples = new BoolSetting("Puddle Ripples", true);
        this.puddleRipples.visibleWhen(v -> this.wetGround.getValue());
        this.rippleStrength = new FloatSetting("Ripple Strength", 0.8F, 0.0F, 1.6F);
        this.rippleStrength.visibleWhen(v -> this.wetGround.getValue() && this.puddleRipples.getValue());

        this.settings.add(this.preset);
        this.settings.add(this.density);
        this.settings.add(this.radius);
        this.settings.add(this.altitude);
        this.settings.add(this.dropSize);
        this.settings.add(this.fallSpeed);
        this.settings.add(this.wind);
        this.settings.add(this.opacity);
        this.settings.add(this.splashes);
        this.settings.add(this.droplets);
        this.settings.add(this.groundMist);
        this.settings.add(this.lightning);
        this.settings.add(this.skyCheck);
        this.settings.add(this.onlyWhenRaining);
        this.settings.add(this.colorMode);
        this.settings.add(this.customColor);
        this.settings.add(this.wetGround);
        this.settings.add(this.wetness);
        this.settings.add(this.puddleCoverage);
        this.settings.add(this.reflectionStrength);
        this.settings.add(this.reflectionDistance);
        this.settings.add(this.reflectionQuality);
        this.settings.add(this.puddleRipples);
        this.settings.add(this.rippleStrength);

        this.drops = new ArrayList<>();
        this.splashList = new ArrayList<>();
        this.dropletList = new ArrayList<>();
        this.mistList = new ArrayList<>();
        this.dropPool = new ArrayList<>();
        this.splashPool = new ArrayList<>();
        this.dropletPool = new ArrayList<>();
        this.mistPool = new ArrayList<>();
        this.groundCacheKeys = new long[4096];
        this.groundCacheValues = new int[4096];
        this.mutablePos = new Mutable();
        this.blockCheckPos = new Mutable();
        this.wetParameters = new WetSurfacePostProcessor.Parameters();
        this.viewMatrixScratch = new Matrix4f();
        this.random = new Random();
        this.cachedPresetDensity = 1.0F;
        this.cachedPresetWind = 1.0F;
        this.cachedPresetMass = 1.0F;
        this.nextFlashIn = 9.0F;
        instance = this;
        Arrays.fill(this.groundCacheKeys, Long.MIN_VALUE);
    }

    public static RainModule getInstance() {
        if (instance == null) {
            instance = new RainModule();
        }
        return instance;
    }

    public void renderDirect(Render3DEvent event) {
        if (++this.cacheTicks > 30) {
            this.cacheTicks = 0;
            Arrays.fill(this.groundCacheKeys, Long.MIN_VALUE);
        }
        this.onRender3D(event);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        this.lastFrameNanos = 0L;
        WetSurfacePostProcessor.getInstance().reset();
        this.clearAll();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.resetDirect();
    }

    public void resetDirect() {
        this.lastFrameNanos = 0L;
        WetSurfacePostProcessor.getInstance().reset();
        this.clearAll();
    }

    @Subscribe
    public void onTick(ClientTickEvent event) {
        if (mc.player == null || mc.world == null) {
            this.clearAll();
            this.lastWorld = null;
            return;
        }
        if (this.lastWorld != mc.world) {
            this.lastWorld = mc.world;
            this.clearAll();
        }
        if (++this.cacheTicks > 30) {
            this.cacheTicks = 0;
            Arrays.fill(this.groundCacheKeys, Long.MIN_VALUE);
        }
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (!this.isEnabled()) return;
        if (mc.player == null || mc.world == null || mc.gameRenderer == null) return;
        if (StreamProofManager.shouldHideMainWorldShaders()) return;

        if (this.onlyWhenRaining.getValue() && !mc.world.isRaining()) {
            this.clearAll();
            return;
        }
        if (mc.player.isSubmergedInWater()) {
            this.clearAll();
            return;
        }

        this.updatePresets();
        long now = System.nanoTime();
        if (this.lastFrameNanos == 0L) {
            this.lastFrameNanos = now;
        }
        float dt = (float) ((now - this.lastFrameNanos) / 1.0E9);
        this.lastFrameNanos = now;
        dt = MathHelper.clamp(dt, 0.0F, 0.05F);
        this.clock += dt;

        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) return;
        Vec3d camPos = camera.getCameraPos();

        this.updateDrops(camPos, dt);
        this.updateSplashes(dt);
        this.updateDroplets(dt);
        this.updateMist(camPos, dt);
        this.updateLightning(dt);

        if (this.drops.isEmpty() && this.splashList.isEmpty() && this.dropletList.isEmpty() && this.mistList.isEmpty()) {
            return;
        }

        float[] rgb = this.resolveColor();
        float ambient = this.ambientLight();
        float lit = MathHelper.clamp(ambient + this.flash * 0.9F, 0.0F, 1.65F);
        float alphaMul = this.opacity.getValue() * lit;

        if (this.wetGround.getValue()) {
            this.renderWetSurface(event);
        }

        MatrixStack ms = this.renderMatrices;
        while (!ms.isEmpty()) ms.pop();
        ms.peek().getPositionMatrix().identity();
        ms.peek().getNormalMatrix().identity();

        MappedMeshBuilder translucent = event.renderer.getBuffer(DrawPipelines.TRIANGLES_TRANSLUCENT_DEPTH, 16384, 24576);
        translucent.beginShape();
        if (this.groundMist.getValue()) {
            this.drawMist(translucent, ms, camera, camPos, rgb, alphaMul);
        }
        this.drawStreaks(translucent, ms, camera, camPos, rgb, alphaMul, false);
        if (this.splashes.getValue()) {
            this.drawRipples(translucent, ms, camPos, rgb, alphaMul);
        }
        translucent.generateIndices(GlPrimitive.QUADS).clearBaseVertex();

        MappedMeshBuilder additive = event.renderer.getBuffer(DrawPipelines.TRIANGLES_ADDITIVE_DEPTH, 16384, 24576);
        additive.beginShape();
        this.drawStreaks(additive, ms, camera, camPos, rgb, alphaMul, true);
        if (this.splashes.getValue()) {
            this.drawCrowns(additive, ms, camera, camPos, rgb, alphaMul);
            if (this.droplets.getValue()) {
                this.drawDroplets(additive, ms, camera, camPos, rgb, alphaMul);
            }
        }
        additive.generateIndices(GlPrimitive.QUADS).clearBaseVertex();
    }

    public float[] resolveColor() {
        int colorInt;
        String mode = this.colorMode.getValue();
        if ("Custom".equals(mode)) {
            Color c = this.customColor.getValue();
            colorInt = c != null ? c.getRGB() : -4204314;
        } else if ("Theme".equals(mode)) {
            colorInt = UiMath.getAccentColor().getRGB();
        } else {
            colorInt = -3613464;
        }
        float r = (colorInt >> 16 & 0xFF) / 255.0F;
        float g = (colorInt >> 8 & 0xFF) / 255.0F;
        float b = (colorInt & 0xFF) / 255.0F;
        return new float[]{r, g, b};
    }

    public void updatePresets() {
        String p = this.preset.getValue();
        if ("Drizzle".equals(p)) {
            this.cachedPresetDensity = 0.45F;
            this.cachedPresetWind = 0.5F;
            this.cachedPresetMass = 0.55F;
        } else if ("Downpour".equals(p)) {
            this.cachedPresetDensity = 1.9F;
            this.cachedPresetWind = 1.35F;
            this.cachedPresetMass = 1.25F;
        } else if ("Storm".equals(p)) {
            this.cachedPresetDensity = 2.8F;
            this.cachedPresetWind = 2.4F;
            this.cachedPresetMass = 1.5F;
        } else {
            this.cachedPresetDensity = 1.0F;
            this.cachedPresetWind = 1.0F;
            this.cachedPresetMass = 1.0F;
        }
    }

    public static float fastSin(float rad) {
        return SIN_TABLE[(int) (rad * 651.8986F) & 4095];
    }

    public float ambientLight() {
        try {
            ClientWorld world = mc.world;
            BlockPos pos = mc.gameRenderer.getCamera().getBlockPos();
            int skyLight = world.getLightLevel(LightType.SKY, pos);
            int level = skyLight - world.getAmbientDarkness();
            return MathHelper.clamp(level / 15.0F, 0.3F, 1.0F);
        } catch (Throwable ignored) {
            return 1.0F;
        }
    }

    public int targetDropCount() {
        float r = this.radius.getValue();
        float area = r * r * 0.0155F;
        int count = (int) (area * this.density.getValue() * this.cachedPresetDensity * 26.0F);
        return MathHelper.clamp(count, 40, 4200);
    }

    public boolean isBlocking(double x, double y, double z) {
        if (mc.world == null) return false;
        int bx = MathHelper.floor(x);
        int by = MathHelper.floor(y);
        int bz = MathHelper.floor(z);
        if (!mc.world.isChunkLoaded(bx >> 4, bz >> 4)) return false;
        try {
            this.blockCheckPos.set(bx, by, bz);
            BlockState state = mc.world.getBlockState(this.blockCheckPos);
            if (state.isAir()) return false;
            if (!state.getFluidState().isEmpty()) return true;
            return state.isOpaqueFullCube() || !state.getCollisionShape(mc.world, this.blockCheckPos).isEmpty();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public boolean isWater(double x, double y, double z) {
        if (mc.world == null) return false;
        try {
            this.blockCheckPos.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
            BlockState state = mc.world.getBlockState(this.blockCheckPos);
            return !state.getFluidState().isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public int surfaceY(int x, int z) {
        long key = ((long) x << 32) ^ (z & 4294967295L);
        int slot = (int) ((key ^ (key >>> 16) ^ (key >>> 32)) & 4095L);
        if (this.groundCacheKeys[slot] == key) {
            return this.groundCacheValues[slot];
        }
        int topY;
        try {
            this.mutablePos.set(x, 0, z);
            topY = mc.world.getTopPosition(Type.WORLD_SURFACE, this.mutablePos).getY();
        } catch (Throwable ignored) {
            topY = mc.world != null ? mc.world.getBottomY() : 0;
        }
        this.groundCacheKeys[slot] = key;
        this.groundCacheValues[slot] = topY;
        return topY;
    }

    public boolean skyVisible(double x, double y, double z) {
        if (this.skyCheck.getValue() && mc.world != null) {
            return this.surfaceY(MathHelper.floor(x), MathHelper.floor(z)) <= y;
        }
        return true;
    }

    public void spawnDrop(Vec3d center, boolean fromTop) {
        float r = this.radius.getValue();
        double angle = this.random.nextDouble() * Math.PI * 2.0;
        double dist = Math.sqrt(this.random.nextDouble()) * r;
        double x = center.x + Math.cos(angle) * dist;
        double z = center.z + Math.sin(angle) * dist;
        double y = fromTop
                ? center.y + this.altitude.getValue() * this.random(0.75F, 1.0F)
                : center.y + this.random(-4.0F, this.altitude.getValue());
        if (this.skyVisible(x, y, z)) {
            RainModule.Drop drop = this.obtainDrop();
            drop.x = x;
            drop.y = y;
            drop.z = z;
            drop.mass = this.random(0.6F, 1.4F) * this.cachedPresetMass;
            drop.vx = 0.0;
            drop.vy = -this.random(6.0F, 11.0F) * drop.mass;
            drop.vz = 0.0;
            drop.phase = this.random(0.0F, 62.8F);
            drop.brightness = this.random(0.55F, 1.0F);
            drop.dead = false;
            drop.ground = this.surfaceY(MathHelper.floor(x), MathHelper.floor(z));
            this.drops.add(drop);
        }
    }

    public void addSplash(double x, double y, double z, RainModule.Drop d) {
        if (this.splashList.size() > 700) return;
        double sy = Math.floor(y) + 1.0005;
        RainModule.Splash splash = this.obtainSplash();
        splash.x = x;
        splash.y = sy;
        splash.z = z;
        splash.life = 0.0F;
        splash.maxLife = this.random(0.3F, 0.52F);
        splash.scale = (float) (0.32 + 0.22 * d.mass);
        splash.water = this.isWater(x, y - 0.15, z);
        this.splashList.add(splash);

        if (this.droplets.getValue() && this.dropletList.size() <= 1400) {
            int count = splash.water ? 4 : 3;
            for (int i = 0; i < count; i++) {
                double ang = this.random.nextDouble() * Math.PI * 2.0;
                double spd = this.random(1.1F, 2.6F) * d.mass;
                RainModule.Droplet dl = this.obtainDroplet();
                dl.x = x;
                dl.y = sy + 0.02;
                dl.z = z;
                dl.vx = Math.cos(ang) * spd * 0.45 + d.vx * 0.08;
                dl.vz = Math.sin(ang) * spd * 0.45 + d.vz * 0.08;
                dl.vy = this.random(1.9F, 4.1F);
                dl.life = 0.0F;
                dl.maxLife = this.random(0.28F, 0.5F);
                this.dropletList.add(dl);
            }
        }
    }

    public void updateDrops(Vec3d center, float dt) {
        int target = this.targetDropCount();
        float r = this.radius.getValue();
        float cullR = r + 6.0F;
        float cullR2 = cullR * cullR;
        double minY = center.y - this.altitude.getValue() - 12.0;

        int keep = 0;
        for (int i = 0, n = this.drops.size(); i < n; i++) {
            RainModule.Drop d = this.drops.get(i);
            double dx = d.x - center.x;
            double dz = d.z - center.z;
            if (!d.dead && !(dx * dx + dz * dz > cullR2) && !(d.y < minY)) {
                if (keep != i) {
                    this.drops.set(keep, d);
                }
                keep++;
            } else {
                this.releaseDrop(d);
            }
        }
        while (this.drops.size() > keep) {
            this.drops.remove(this.drops.size() - 1);
        }

        boolean coldFill = this.drops.size() < target / 2;
        int toSpawn = coldFill ? Math.min(target - this.drops.size(), 900) : Math.min(target - this.drops.size(), 260);
        for (int i = 0; i < toSpawn; i++) {
            this.spawnDrop(center, !coldFill);
        }

        float fallMul = this.fallSpeed.getValue();
        float windAmt = this.wind.getValue() * this.cachedPresetWind;
        for (int i = 0, n = this.drops.size(); i < n; i++) {
            RainModule.Drop d = this.drops.get(i);
            float gust = 0.65F + 0.35F * fastSin(this.clock * 0.55F + d.phase * 0.15F) + 0.18F * fastSin(this.clock * 1.7F + d.phase);
            float targetVx = windAmt * 3.1F * gust;
            float targetVz = windAmt * 1.7F * fastSin(this.clock * 0.31F + d.phase * 0.05F) * gust;
            double drag = 1.0 - Math.min(0.92, Math.abs(d.vy) / (34.0 * d.mass));
            d.vy -= 22.0 * d.mass * drag * dt;
            if (d.vy < -34.0 * d.mass) {
                d.vy = -34.0 * d.mass;
            }
            d.vx += (targetVx - d.vx) * Math.min(1.0, dt * 3.2);
            d.vz += (targetVz - d.vz) * Math.min(1.0, dt * 3.2);
            double nx = d.x + d.vx * dt * fallMul;
            double ny = d.y + d.vy * dt * fallMul;
            double nz = d.z + d.vz * dt * fallMul;

            if (ny <= d.ground + 2.5) {
                if (this.isBlocking(nx, ny, nz)) {
                    if (this.splashes.getValue()) {
                        this.addSplash(nx, ny, nz, d);
                    }
                    d.dead = true;
                    continue;
                }
                if (ny <= d.ground - 3.0) {
                    d.dead = true;
                }
            }
            if (this.isWater(nx, ny, nz)) {
                if (this.splashes.getValue()) {
                    this.addSplash(nx, ny, nz, d);
                }
                d.dead = true;
            } else {
                d.x = nx;
                d.y = ny;
                d.z = nz;
            }
        }
    }

    public void updateSplashes(float dt) {
        for (int i = this.splashList.size() - 1; i >= 0; i--) {
            RainModule.Splash s = this.splashList.get(i);
            s.life += dt;
            if (s.life >= s.maxLife) {
                this.releaseSplash(s);
                int last = this.splashList.size() - 1;
                if (i != last) {
                    this.splashList.set(i, this.splashList.remove(last));
                } else {
                    this.splashList.remove(last);
                }
            }
        }
    }

    public void updateDroplets(float dt) {
        for (int i = this.dropletList.size() - 1; i >= 0; i--) {
            RainModule.Droplet d = this.dropletList.get(i);
            d.life += dt;
            if (d.life >= d.maxLife) {
                this.releaseDroplet(d);
                int last = this.dropletList.size() - 1;
                if (i != last) {
                    this.dropletList.set(i, this.dropletList.remove(last));
                } else {
                    this.dropletList.remove(last);
                }
            } else {
                d.vy -= 12.100000000000001 * dt;
                d.x += d.vx * dt;
                d.y += d.vy * dt;
                d.z += d.vz * dt;
            }
        }
    }

    public void updateMist(Vec3d center, float dt) {
        if (!this.groundMist.getValue()) {
            for (int i = 0, n = this.mistList.size(); i < n; i++) {
                this.releaseMist(this.mistList.get(i));
            }
            this.mistList.clear();
            return;
        }
        int target = (int) MathHelper.clamp(22.0F * this.density.getValue() * this.cachedPresetDensity, 6.0F, 90.0F);
        float r = this.radius.getValue();
        float r2 = r * r;
        for (int i = this.mistList.size() - 1; i >= 0; i--) {
            RainModule.Mist m = this.mistList.get(i);
            m.life += dt;
            double dx = m.x - center.x;
            double dz = m.z - center.z;
            m.x += m.vx * dt;
            m.z += m.vz * dt;
            if (m.life > m.maxLife || dx * dx + dz * dz > r2) {
                this.releaseMist(m);
                int last = this.mistList.size() - 1;
                if (i != last) {
                    this.mistList.set(i, this.mistList.remove(last));
                } else {
                    this.mistList.remove(last);
                }
            }
        }
        while (this.mistList.size() < target) {
            double ang = this.random.nextDouble() * Math.PI * 2.0;
            double dist = Math.sqrt(this.random.nextDouble()) * r * 0.85;
            double mx = center.x + Math.cos(ang) * dist;
            double mz = center.z + Math.sin(ang) * dist;
            int sy = this.surfaceY(MathHelper.floor(mx), MathHelper.floor(mz));
            RainModule.Mist m = this.obtainMist();
            m.x = mx;
            m.z = mz;
            m.y = sy + this.random(0.05F, 0.9F);
            m.size = this.random(2.2F, 5.6F);
            m.maxLife = this.random(2.4F, 5.5F);
            m.life = this.random(0.0F, 1.0F);
            m.vx = this.random(-0.35F, 0.35F) * this.wind.getValue();
            m.vz = this.random(-0.35F, 0.35F) * this.wind.getValue();
            this.mistList.add(m);
        }
    }

    public void updateLightning(float dt) {
        if (!this.lightning.getValue()) {
            this.flash = 0.0F;
        } else {
            this.flash = Math.max(0.0F, this.flash - dt * 3.4F);
            this.nextFlashIn -= dt;
            if (this.nextFlashIn <= 0.0F) {
                this.flash = this.random(0.55F, 1.0F);
                this.nextFlashIn = this.random(6.0F, 16.0F);
            }
        }
    }

    public void drawMist(MappedMeshBuilder buf, MatrixStack ms, Camera camera, Vec3d camPos, float[] rgb, float alphaMul) {
        if (this.mistList.isEmpty()) return;
        Quaternionf rot = RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw());
        float cr = rgb[0], cg = rgb[1], cb = rgb[2];
        for (int i = 0, n = this.mistList.size(); i < n; i++) {
            RainModule.Mist m = this.mistList.get(i);
            float p = MathHelper.clamp(m.life / m.maxLife, 0.0F, 1.0F);
            float env = fastSin(p * (float) Math.PI);
            float a = alphaMul * env * 0.05F;
            if (a <= 0.004F) continue;
            ms.push();
            ms.translate(m.x - camPos.x, m.y - camPos.y, m.z - camPos.z);
            ms.multiply(rot);
            Matrix4f mat = ms.peek().getPositionMatrix();
            float hw = m.size * 0.5F;
            float h = m.size * 0.42F;
            quad(buf, mat, -hw, h, 0.0F, hw, h, 0.0F, hw, 0.0F, a, -hw, 0.0F, a, cr, cg, cb);
            ms.pop();
        }
    }

    public void drawStreaks(MappedMeshBuilder buf, MatrixStack ms, Camera camera, Vec3d camPos, float[] rgb, float alphaMul, boolean highlight) {
        if (this.drops.isEmpty()) return;
        float sizeMul = this.dropSize.getValue();
        float r = this.radius.getValue();
        float fadeStart = r * 0.62F;
        float yaw = camera.getYaw();
        float yawRad = (float) Math.toRadians(yaw);
        double cosY = Math.cos(yawRad);
        double sinY = Math.sin(yawRad);
        Quaternionf billboard = RotationAxis.POSITIVE_Y.rotationDegrees(-yaw);
        float cr = rgb[0], cg = rgb[1], cb = rgb[2];

        for (int i = 0, n = this.drops.size(); i < n; i++) {
            RainModule.Drop d = this.drops.get(i);
            double rx = d.x - camPos.x;
            double ry = d.y - camPos.y;
            double rz = d.z - camPos.z;
            double dist = Math.sqrt(rx * rx + ry * ry + rz * rz);
            if (dist > r + 4.0) continue;

            float distFade;
            if (dist <= fadeStart) {
                distFade = 1.0F;
            } else {
                distFade = 1.0F - MathHelper.clamp((float) ((dist - fadeStart) / (r - fadeStart + 1.0F)), 0.0F, 1.0F);
                if (distFade <= 0.02F) continue;
            }
            float nearFade = dist < 0.7 ? (float) (dist / 0.7) : 1.0F;
            double speed = Math.sqrt(d.vx * d.vx + d.vy * d.vy + d.vz * d.vz);
            if (speed < 1.0E-4) continue;

            float streakLen = (float) MathHelper.clamp(speed * 0.055 * sizeMul, 0.16, 2.6);
            float streakW = (float) (0.014 + 0.019 * d.mass) * sizeMul * (highlight ? 0.45F : 1.0F);
            float a = alphaMul * d.brightness * distFade * nearFade * (highlight ? 0.3F : 0.42F);
            if (a <= 0.006F) continue;
            a = Math.min(a, 0.95F);

            double sideVel = d.vx * cosY + d.vz * sinY;
            float tilt = MathHelper.clamp((float) Math.toDegrees(Math.atan2(sideVel, Math.abs(d.vy) + 1.0E-4)), -55.0F, 55.0F);

            ms.push();
            ms.translate(rx, ry, rz);
            ms.multiply(billboard);
            ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-tilt));
            Matrix4f mat = ms.peek().getPositionMatrix();
            float hw = streakW * 0.5F;
            float topY = streakLen * 0.5F;
            float botY = -streakLen * 0.5F;
            float topHw = hw * 0.35F;

            quad(buf, mat, -topHw, topY, 0.0F, topHw, topY, 0.0F, hw, botY, a, -hw, botY, a, cr, cg, cb);
            if (!highlight) {
                float glowHw = hw * 2.6F;
                float glowA = a * 0.22F;
                quad(buf, mat, -glowHw * 0.5F, topY, 0.0F, glowHw * 0.5F, topY, 0.0F, glowHw, botY, glowA, -glowHw, botY, glowA, cr, cg, cb);
            } else {
                float tipTop = botY + streakLen * 0.34F;
                float tipHw = hw * 1.25F;
                quad(buf, mat, -tipHw, tipTop, 0.0F, tipHw, tipTop, 0.0F, tipHw, botY, a * 0.85F, -tipHw, botY, a * 0.85F, 1.0F, 1.0F, 1.0F);
            }
            ms.pop();
        }
    }

    public void drawRipples(MappedMeshBuilder buf, MatrixStack ms, Vec3d camPos, float[] rgb, float alphaMul) {
        if (this.splashList.isEmpty()) return;
        float cr = rgb[0], cg = rgb[1], cb = rgb[2];
        for (int i = 0, n = this.splashList.size(); i < n; i++) {
            RainModule.Splash s = this.splashList.get(i);
            float p = MathHelper.clamp(s.life / s.maxLife, 0.0F, 1.0F);
            float ease = 1.0F - (1.0F - p) * (1.0F - p);
            float outerR = s.scale * (0.18F + ease * (s.water ? 1.35F : 0.85F));
            float innerR = outerR * (0.55F + 0.35F * ease);
            float a = alphaMul * (1.0F - p) * (s.water ? 0.5F : 0.38F);
            if (a <= 0.01F) continue;

            ms.push();
            ms.translate(s.x - camPos.x, s.y - camPos.y, s.z - camPos.z);
            Matrix4f mat = ms.peek().getPositionMatrix();
            int innerCol = packAbgr(cr, cg, cb, a);
            int outerCol = packAbgr(cr, cg, cb, 0.0F);
            for (int seg = 0; seg < 14; seg++) {
                float ix0 = RIPPLE_COS[seg] * innerR;
                float iz0 = RIPPLE_SIN[seg] * innerR;
                float ix1 = RIPPLE_COS[seg + 1] * innerR;
                float iz1 = RIPPLE_SIN[seg + 1] * innerR;
                float ox0 = RIPPLE_COS[seg] * outerR;
                float oz0 = RIPPLE_SIN[seg] * outerR;
                float ox1 = RIPPLE_COS[seg + 1] * outerR;
                float oz1 = RIPPLE_SIN[seg + 1] * outerR;
                buf.appendTransformedPosition(mat, ix0, 0.0F, iz0).appendInt(innerCol);
                buf.appendTransformedPosition(mat, ix1, 0.0F, iz1).appendInt(innerCol);
                buf.appendTransformedPosition(mat, ox1, 0.0F, oz1).appendInt(outerCol);
                buf.appendTransformedPosition(mat, ox0, 0.0F, oz0).appendInt(outerCol);
            }
            ms.pop();
        }
    }

    public void drawCrowns(MappedMeshBuilder buf, MatrixStack ms, Camera camera, Vec3d camPos, float[] rgb, float alphaMul) {
        if (this.splashList.isEmpty()) return;
        Quaternionf rot = RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw());
        float cr = rgb[0], cg = rgb[1], cb = rgb[2];
        for (int i = 0, n = this.splashList.size(); i < n; i++) {
            RainModule.Splash s = this.splashList.get(i);
            float p = MathHelper.clamp(s.life / s.maxLife, 0.0F, 1.0F);
            if (p > 0.55F) continue;
            float cp = p / 0.55F;
            float h = s.scale * (0.55F * fastSin(cp * (float) Math.PI));
            float a = alphaMul * (1.0F - cp) * 0.32F;
            if (a <= 0.01F || h <= 0.005F) continue;

            ms.push();
            ms.translate(s.x - camPos.x, s.y - camPos.y, s.z - camPos.z);
            ms.multiply(rot);
            Matrix4f mat = ms.peek().getPositionMatrix();
            float w = s.scale * 0.16F;
            quad(buf, mat, -w * 0.25F, h, 0.0F, w * 0.25F, h, 0.0F, w, 0.0F, a, -w, 0.0F, a, cr, cg, cb);
            ms.pop();
        }
    }

    public void drawDroplets(MappedMeshBuilder buf, MatrixStack ms, Camera camera, Vec3d camPos, float[] rgb, float alphaMul) {
        if (this.dropletList.isEmpty()) return;
        float sizeMul = this.dropSize.getValue();
        float yaw = camera.getYaw();
        float yawRad = (float) Math.toRadians(yaw);
        double cosY = Math.cos(yawRad);
        double sinY = Math.sin(yawRad);
        Quaternionf rot = RotationAxis.POSITIVE_Y.rotationDegrees(-yaw);
        float cr = rgb[0], cg = rgb[1], cb = rgb[2];

        for (int i = 0, n = this.dropletList.size(); i < n; i++) {
            RainModule.Droplet d = this.dropletList.get(i);
            float p = MathHelper.clamp(d.life / d.maxLife, 0.0F, 1.0F);
            float a = alphaMul * (1.0F - p) * 0.5F;
            if (a <= 0.01F) continue;

            double spd = Math.sqrt(d.vx * d.vx + d.vy * d.vy + d.vz * d.vz);
            float len = (float) MathHelper.clamp(spd * 0.03 * sizeMul, 0.04, 0.4);
            float hw = 0.016F * sizeMul;
            double sideVel = d.vx * cosY + d.vz * sinY;
            float tilt = (float) Math.toDegrees(Math.atan2(sideVel, -d.vy + 1.0E-4));

            ms.push();
            ms.translate(d.x - camPos.x, d.y - camPos.y, d.z - camPos.z);
            ms.multiply(rot);
            ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-tilt));
            Matrix4f mat = ms.peek().getPositionMatrix();
            quad(buf, mat, -hw * 0.4F, len * 0.5F, 0.0F, hw * 0.4F, len * 0.5F, 0.0F, hw, -len * 0.5F, a, -hw, -len * 0.5F, a, cr, cg, cb);
            ms.pop();
        }
    }

    public void renderWetSurface(Render3DEvent event) {
        this.wetParameters.wetness = this.wetness.getValue();
        this.wetParameters.puddleCoverage = this.puddleCoverage.getValue();
        this.wetParameters.reflectionStrength = this.reflectionStrength.getValue();
        this.wetParameters.maxDistance = this.reflectionDistance.getValue();
        this.wetParameters.rippleStrength = this.rippleStrength.getValue();
        this.wetParameters.rainAmount = MathHelper.clamp(0.55F + this.density.getValue() * this.cachedPresetDensity * 0.28F, 0.55F, 1.45F);
        this.wetParameters.ripples = this.puddleRipples.getValue();
        String rq = this.reflectionQuality.getValue();
        this.wetParameters.reflectionSteps = "High".equals(rq) ? 16 : ("Performance".equals(rq) ? 6 : 10);

        if (event.context != null && event.context.modelView() != null) {
            this.viewMatrixScratch.set(event.context.modelView());
        } else {
            this.viewMatrixScratch.identity();
        }
        Matrix4f proj = (event.context != null && event.context.projection() != null)
                ? event.context.projection()
                : mc.gameRenderer.getBasicProjectionMatrix(mc.options.getFov().getValue().floatValue());
        WetSurfacePostProcessor.getInstance().apply(this.viewMatrixScratch, proj, this.wetParameters);
    }

    public static void quad(
            MappedMeshBuilder buf,
            Matrix4f mat,
            float x0, float y0, float a0,
            float x1, float y1, float a1,
            float x2, float y2, float a2,
            float x3, float y3, float a3,
            float r, float g, float b
    ) {
        buf.appendTransformedPosition(mat, x0, y0, 0.0F).appendInt(packAbgr(r, g, b, a0));
        buf.appendTransformedPosition(mat, x1, y1, 0.0F).appendInt(packAbgr(r, g, b, a1));
        buf.appendTransformedPosition(mat, x2, y2, 0.0F).appendInt(packAbgr(r, g, b, a2));
        buf.appendTransformedPosition(mat, x3, y3, 0.0F).appendInt(packAbgr(r, g, b, a3));
    }

    private static int packAbgr(float r, float g, float b, float a) {
        int ri = MathHelper.clamp((int) (r * 255.0F + 0.5F), 0, 255);
        int gi = MathHelper.clamp((int) (g * 255.0F + 0.5F), 0, 255);
        int bi = MathHelper.clamp((int) (b * 255.0F + 0.5F), 0, 255);
        int ai = MathHelper.clamp((int) (a * 255.0F + 0.5F), 0, 255);
        return (ai << 24) | (bi << 16) | (gi << 8) | ri;
    }

    public void clearAll() {
        for (int i = 0, n = this.drops.size(); i < n; i++) this.releaseDrop(this.drops.get(i));
        this.drops.clear();
        for (int i = 0, n = this.splashList.size(); i < n; i++) this.releaseSplash(this.splashList.get(i));
        this.splashList.clear();
        for (int i = 0, n = this.dropletList.size(); i < n; i++) this.releaseDroplet(this.dropletList.get(i));
        this.dropletList.clear();
        for (int i = 0, n = this.mistList.size(); i < n; i++) this.releaseMist(this.mistList.get(i));
        this.mistList.clear();
        Arrays.fill(this.groundCacheKeys, Long.MIN_VALUE);
        this.flash = 0.0F;
    }

    public float random(float min, float max) {
        return min + this.random.nextFloat() * (max - min);
    }

    public RainModule.Drop obtainDrop() {
        return this.dropPool.isEmpty() ? new RainModule.Drop() : this.dropPool.remove(this.dropPool.size() - 1);
    }

    public void releaseDrop(RainModule.Drop d) {
        if (this.dropPool.size() < 4200) {
            d.dead = false;
            this.dropPool.add(d);
        }
    }

    public RainModule.Splash obtainSplash() {
        return this.splashPool.isEmpty() ? new RainModule.Splash() : this.splashPool.remove(this.splashPool.size() - 1);
    }

    public void releaseSplash(RainModule.Splash s) {
        if (this.splashPool.size() < 700) this.splashPool.add(s);
    }

    public RainModule.Droplet obtainDroplet() {
        return this.dropletPool.isEmpty() ? new RainModule.Droplet() : this.dropletPool.remove(this.dropletPool.size() - 1);
    }

    public void releaseDroplet(RainModule.Droplet d) {
        if (this.dropletPool.size() < 1400) this.dropletPool.add(d);
    }

    public RainModule.Mist obtainMist() {
        return this.mistPool.isEmpty() ? new RainModule.Mist() : this.mistPool.remove(this.mistPool.size() - 1);
    }

    public void releaseMist(RainModule.Mist m) {
        if (this.mistPool.size() < 90) this.mistPool.add(m);
    }

    @Environment(EnvType.CLIENT)
    public static final class Drop {
        public double mass = 1.0;
        public double vx, vy, vz;
        public double x, y, z;
        public double ground;
        public float phase;
        public float brightness = 1.0F;
        public boolean dead;
    }

    @Environment(EnvType.CLIENT)
    public static final class Droplet {
        public double vx, vy, vz;
        public double x, y, z;
        public float life;
        public float maxLife = 0.4F;
    }

    @Environment(EnvType.CLIENT)
    public static final class Mist {
        public double vx, vz;
        public double x, y, z;
        public float size = 3.0F;
        public float life;
        public float maxLife = 4.0F;
    }

    @Environment(EnvType.CLIENT)
    public static final class Splash {
        public double x, y, z;
        public float life;
        public float maxLife = 0.4F;
        public float scale;
        public boolean water;
    }
}
