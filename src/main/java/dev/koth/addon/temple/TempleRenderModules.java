package dev.koth.addon.temple;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.FloatSetting;
import dev.koth.IntSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.addon.module.VisualFx;
import dev.koth.event.ClientTickEvent;
import dev.koth.event.Render3DEvent;
import dev.koth.render.Render2D;
import dev.koth.render.ShapeRenderer;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Ported Temple Client Render & ESP modules (8 real working Yarn 1.21.11 modules).
 */
public final class TempleRenderModules {
    private TempleRenderModules() {}

    static void registerAll(List<Object> out) {
        out.add(new OreEsp());
        out.add(new LogoutSpots());
        out.add(new Chams());
        out.add(new PlacePreview());
        out.add(new CinematicCamera());
        out.add(new CleanView());
        out.add(new Vitals());
    }

    // 1. Ore ESP
    public static final class OreEsp extends Module {
        private final IntSetting radius = TempleSupport.num(this, "Scan Radius", 16, 6, 32);
        private final BoolSetting diamond = TempleSupport.bool(this, "Diamond", true);
        private final BoolSetting debris = TempleSupport.bool(this, "Ancient Debris", true);
        private final BoolSetting emerald = TempleSupport.bool(this, "Emerald", true);
        private final BoolSetting goldIron = TempleSupport.bool(this, "Gold & Iron", false);
        private final List<OreHit> cache = new ArrayList<>();
        private int scanTick = 0;

        private record OreHit(BlockPos pos, Color color) {}

        public OreEsp() {
            super("Ore ESP", "Scans nearby terrain and renders clean color-coded outlines around valuable ores.", Category.Visual.ordinal());
        }

        @Override
        public void onDisable() {
            cache.clear();
        }

        @Subscribe
        public void onTick(ClientTickEvent event) {
            if (!TempleSupport.ready()) { cache.clear(); return; }
            if (++scanTick % 12 != 0) return;
            cache.clear();
            BlockPos me = mc.player.getBlockPos();
            int r = radius.getValue();
            int yMin = Math.max(mc.world.getBottomY(), me.getY() - r);
            int yMax = Math.min(mc.world.getBottomY() + mc.world.getHeight() - 1, me.getY() + r);
            BlockPos.Mutable probe = new BlockPos.Mutable();
            for (int x = me.getX() - r; x <= me.getX() + r; x++) {
                for (int z = me.getZ() - r; z <= me.getZ() + r; z++) {
                    for (int y = yMin; y <= yMax; y++) {
                        probe.set(x, y, z);
                        Color c = oreColor(mc.world.getBlockState(probe).getBlock());
                        if (c != null) {
                            cache.add(new OreHit(probe.toImmutable(), c));
                            if (cache.size() >= 240) return;
                        }
                    }
                }
            }
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            if (cache.isEmpty()) return;
            for (int i = 0; i < cache.size(); i++) {
                OreHit h = cache.get(i);
                BlockPos p = h.pos;
                ShapeRenderer.drawFilledBox(event.context, event.renderer,
                        p.getX() + 0.04f, p.getY() + 0.04f, p.getZ() + 0.04f,
                        p.getX() + 0.96f, p.getY() + 0.96f, p.getZ() + 0.96f,
                        VisualFx.withAlpha(h.color, 44), false);
                ShapeRenderer.drawBoxOutline(event.context, event.renderer,
                        p.getX(), p.getY(), p.getZ(), p.getX() + 1f, p.getY() + 1f, p.getZ() + 1f,
                        VisualFx.withAlpha(h.color, 210));
            }
        }

        private Color oreColor(Block b) {
            if (diamond.getValue() && (b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE)) return new Color(56, 224, 248);
            if (debris.getValue() && b == Blocks.ANCIENT_DEBRIS) return new Color(255, 118, 72);
            if (emerald.getValue() && (b == Blocks.EMERALD_ORE || b == Blocks.DEEPSLATE_EMERALD_ORE)) return new Color(52, 232, 128);
            if (goldIron.getValue()) {
                if (b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE || b == Blocks.NETHER_GOLD_ORE) return new Color(252, 206, 68);
                if (b == Blocks.IRON_ORE || b == Blocks.DEEPSLATE_IRON_ORE) return new Color(220, 198, 178);
            }
            return null;
        }
    }

    // 2. Logout Spots
    public static final class LogoutSpots extends Module {
        private final ColorSetting color = TempleSupport.col(this, "Ghost Color", new Color(255, 92, 138, 190));
        private final IntSetting expireSec = TempleSupport.num(this, "Keep Time (s)", 180, 30, 600);
        private final Map<UUID, SeenPlayer> tracked = new HashMap<>();
        private final Map<UUID, LogoutMarker> logouts = new HashMap<>();

        private record SeenPlayer(String name, Vec3d pos, Box box) {}
        private record LogoutMarker(String name, Vec3d pos, Box box, long timeMs) {}

        public LogoutSpots() {
            super("Logout Spots", "Marks the exact 3D ghost bounding box where an opponent logged out.", Category.Visual.ordinal());
        }

        @Override
        public void onDisable() {
            tracked.clear();
            logouts.clear();
        }

        @Subscribe
        public void onTick(ClientTickEvent event) {
            if (!TempleSupport.ready()) { tracked.clear(); logouts.clear(); return; }
            Map<UUID, SeenPlayer> nowPresent = new HashMap<>();
            for (PlayerEntity p : mc.world.getPlayers()) {
                if (p == mc.player) continue;
                nowPresent.put(p.getUuid(), new SeenPlayer(p.getName().getString(), p.getEntityPos(), p.getBoundingBox()));
                logouts.remove(p.getUuid());
            }
            long now = System.currentTimeMillis();
            for (Map.Entry<UUID, SeenPlayer> prev : tracked.entrySet()) {
                if (!nowPresent.containsKey(prev.getKey())) {
                    SeenPlayer sp = prev.getValue();
                    if (mc.player.getEntityPos().distanceTo(sp.pos) < 96.0) {
                        logouts.put(prev.getKey(), new LogoutMarker(sp.name, sp.pos, sp.box, now));
                        TempleSupport.actionBar("\u00A7d[Logout] " + sp.name + " logged out at " + BlockPos.ofFloored(sp.pos).toShortString());
                    }
                }
            }
            long maxAge = expireSec.getValue() * 1000L;
            logouts.values().removeIf(m -> now - m.timeMs > maxAge);
            tracked.clear();
            tracked.putAll(nowPresent);
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            if (logouts.isEmpty()) return;
            Color c = color.getValue();
            for (LogoutMarker m : logouts.values()) {
                Box b = m.box;
                ShapeRenderer.drawFilledBox(event.context, event.renderer,
                        (float) b.minX, (float) b.minY, (float) b.minZ,
                        (float) b.maxX, (float) b.maxY, (float) b.maxZ,
                        VisualFx.withAlpha(c, 55), false);
                ShapeRenderer.drawBoxOutline(event.context, event.renderer,
                        (float) b.minX, (float) b.minY, (float) b.minZ,
                        (float) b.maxX, (float) b.maxY, (float) b.maxZ,
                        VisualFx.withAlpha(c, 230));
            }
        }
    }

    // 3. Chams
    public static final class Chams extends Module {
        private final ColorSetting fillColor = TempleSupport.col(this, "Player Color", new Color(116, 98, 255, 110));
        private final BoolSetting throughWalls = TempleSupport.bool(this, "Through Walls", true);
        private final BoolSetting outline = TempleSupport.bool(this, "Glow Rim", true);

        public Chams() {
            super("Chams", "Renders translucent glowing player silhouettes visible through terrain and walls.", Category.Visual.ordinal());
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            if (!TempleSupport.ready()) return;
            Color c = fillColor.getValue();
            boolean depth = !throughWalls.getValue();
            for (PlayerEntity p : mc.world.getPlayers()) {
                if (p == mc.player || !p.isAlive()) continue;
                Vec3d ip = Render2D.getInterpolatedPos(p);
                float hw = p.getWidth() * 0.5f;
                float h = p.getHeight();
                ShapeRenderer.drawFilledBox(event.context, event.renderer,
                        (float) (ip.x - hw), (float) ip.y, (float) (ip.z - hw),
                        (float) (ip.x + hw), (float) (ip.y + h), (float) (ip.z + hw),
                        VisualFx.withAlpha(c, MathHelper.clamp(c.getAlpha(), 35, 130)), depth);
                if (outline.getValue()) {
                    ShapeRenderer.drawBoxOutline(event.context, event.renderer,
                            (float) (ip.x - hw), (float) ip.y, (float) (ip.z - hw),
                            (float) (ip.x + hw), (float) (ip.y + h), (float) (ip.z + hw),
                            VisualFx.withAlpha(c, 225));
                }
            }
        }
    }

    // 4. Place Preview
    public static final class PlacePreview extends Module {
        private final ColorSetting color = TempleSupport.col(this, "Preview Color", new Color(90, 210, 255, 175));
        private final BoolSetting pulse = TempleSupport.bool(this, "Breathing Pulse", true);

        public PlacePreview() {
            super("Place Preview", "Displays a soft translucent 3D ghost cube where your held block will be placed.", Category.Visual.ordinal());
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            if (!TempleSupport.ready()) return;
            if (!(mc.player.getMainHandStack().getItem() instanceof BlockItem)) return;
            if (!(mc.crosshairTarget instanceof BlockHitResult bhr)) return;
            BlockPos target = bhr.getBlockPos().offset(bhr.getSide());
            if (!mc.world.getBlockState(target).isReplaceable()) return;
            float wave = pulse.getValue() ? (0.75f + 0.25f * (float) Math.sin(VisualFx.timeSec() * 4.5)) : 1.0f;
            Color c = color.getValue();
            ShapeRenderer.drawFilledBox(event.context, event.renderer,
                    target.getX() + 0.02f, target.getY() + 0.02f, target.getZ() + 0.02f,
                    target.getX() + 0.98f, target.getY() + 0.98f, target.getZ() + 0.98f,
                    VisualFx.withAlpha(c, Math.round(52 * wave)), true);
            ShapeRenderer.drawBoxOutline(event.context, event.renderer,
                    target.getX(), target.getY(), target.getZ(),
                    target.getX() + 1f, target.getY() + 1f, target.getZ() + 1f,
                    VisualFx.withAlpha(c, Math.round(220 * wave)));
        }
    }

    // 5. Cinematic Camera
    public static final class CinematicCamera extends Module {
        public CinematicCamera() {
            super("Cinematic Camera", "Enables ultra-smooth damped camera motion for clean PvP montages and showcases.", Category.Visual.ordinal());
        }

        @Override
        public void onEnable() {
            if (mc.options != null) mc.options.smoothCameraEnabled = true;
        }

        @Override
        public void onDisable() {
            if (mc.options != null) mc.options.smoothCameraEnabled = false;
        }
    }

    // 6. Clean View
    public static final class CleanView extends Module {
        private final BoolSetting clearBob = TempleSupport.bool(this, "Disable View Bob", true);
        private final BoolSetting clearFovEffect = TempleSupport.bool(this, "Steady FOV", true);
        private boolean prevBob = true;
        private double prevFovScale = 1.0;

        public CleanView() {
            super("Clean View", "Removes distracting view bobbing and dynamic sprint FOV distortion for sharper aim.", Category.Visual.ordinal());
        }

        @Override
        public void onEnable() {
            if (mc.options == null) return;
            prevBob = mc.options.getBobView().getValue();
            prevFovScale = mc.options.getFovEffectScale().getValue();
            if (clearBob.getValue()) mc.options.getBobView().setValue(false);
            if (clearFovEffect.getValue()) mc.options.getFovEffectScale().setValue(0.0);
        }

        @Override
        public void onDisable() {
            if (mc.options == null) return;
            mc.options.getBobView().setValue(prevBob);
            mc.options.getFovEffectScale().setValue(prevFovScale);
        }
    }

    // 7. Storage Radar
    public static final class StorageRadar extends Module {
        private final IntSetting chunkRadius = TempleSupport.num(this, "Chunk Radius", 4, 1, 8);
        private final BoolSetting tracers = TempleSupport.bool(this, "Beam Lines", true);
        private final List<StorageHit> hits = new ArrayList<>();
        private int tick = 0;

        private record StorageHit(BlockPos pos, Color color) {}

        public StorageRadar() {
            super("Storage Radar", "Highlights chests, barrels, shulkers, and ender chests with optional distance beams.", Category.Visual.ordinal());
        }

        @Override
        public void onDisable() {
            hits.clear();
        }

        @Subscribe
        public void onTick(ClientTickEvent event) {
            if (!TempleSupport.ready()) { hits.clear(); return; }
            if (++tick % 16 != 0) return;
            hits.clear();
            int cx = mc.player.getChunkPos().x;
            int cz = mc.player.getChunkPos().z;
            int r = chunkRadius.getValue();
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    WorldChunk ch = mc.world.getChunk(cx + dx, cz + dz);
                    if (ch == null) continue;
                    for (BlockEntity be : ch.getBlockEntities().values()) {
                        Color c = null;
                        if (be instanceof ShulkerBoxBlockEntity) c = new Color(216, 108, 255);
                        else if (be instanceof EnderChestBlockEntity) c = new Color(110, 140, 255);
                        else if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) c = new Color(255, 190, 74);
                        if (c != null) hits.add(new StorageHit(be.getPos(), c));
                    }
                }
            }
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            if (hits.isEmpty() || mc.player == null) return;
            Vec3d camEye = mc.player.getEyePos().add(mc.player.getRotationVector().multiply(1.5));
            for (int i = 0; i < hits.size(); i++) {
                StorageHit h = hits.get(i);
                BlockPos p = h.pos;
                ShapeRenderer.drawBoxOutline(event.context, event.renderer,
                        p.getX(), p.getY(), p.getZ(), p.getX() + 1f, p.getY() + 1f, p.getZ() + 1f,
                        VisualFx.withAlpha(h.color, 210));
                if (tracers.getValue() && i < 24) {
                    ShapeRenderer.drawLine3D(event.context, event.renderer,
                            camEye.x, camEye.y, camEye.z,
                            p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                            VisualFx.withAlpha(h.color, 95), VisualFx.withAlpha(h.color, 180), false);
                }
            }
        }
    }

    // 8. Vitals
    public static final class Vitals extends Module {
        private final FloatSetting range = TempleSupport.flt(this, "Range", 24f, 6f, 48f);

        public Vitals() {
            super("Vitals", "Renders clean 3D health rings around nearby players color-coded from emerald to crimson.", Category.Visual.ordinal());
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            if (!TempleSupport.ready()) return;
            double maxSq = range.getValue() * range.getValue();
            for (Entity e : mc.world.getEntities()) {
                if (!(e instanceof PlayerEntity p) || p == mc.player || !p.isAlive()) continue;
                if (mc.player.squaredDistanceTo(p) > maxSq) continue;
                float pct = MathHelper.clamp((p.getHealth() + p.getAbsorptionAmount()) / Math.max(1f, p.getMaxHealth()), 0f, 1.5f);
                Color col = pct > 0.65f ? new Color(56, 232, 152)
                        : (pct > 0.35f ? new Color(255, 198, 64) : new Color(255, 76, 98));
                Vec3d ip = Render2D.getInterpolatedPos(p);
                VisualFx.drawVolumetricRing(event, ip.x, ip.y + 0.08, ip.z,
                        0.48 + (1.0 - Math.min(1f, pct)) * 0.14, 0.045, 0.0, 0.0, 36,
                        VisualFx.withAlpha(col, 195), VisualFx.withAlpha(col, 0), true);
            }
        }
    }
}
