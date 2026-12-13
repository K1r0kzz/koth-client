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
import dev.koth.event.SendMovementPacketsEvent;
import dev.koth.render.Render2D;
import dev.koth.render.ShapeRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Ported Temple Client Cosmetics (9 volumetric, delta-time animated Yarn 1.21.11 visual modules).
 */
public final class TempleCosmeticModules {
    private TempleCosmeticModules() {}

    static void registerAll(List<Object> out) {
        out.add(new AuroraSky());
        out.add(new Footsteps());
        out.add(new Contrails());
        out.add(new ProjectileTrails());
        out.add(new PickupStreaks());
        out.add(new TeleportEffects());
        out.add(new PlayerAura());
        out.add(new Spinbot());
        out.add(new BlockChips());
    }

    // 1. Aurora
    public static final class AuroraSky extends Module {
        private final FloatSetting altitude = TempleSupport.flt(this, "Altitude", 52f, 20f, 110f);
        private final FloatSetting width = TempleSupport.flt(this, "Span", 64f, 24f, 120f);
        private final ColorSetting colorA = TempleSupport.col(this, "Primary", new Color(46, 242, 198, 175));
        private final ColorSetting colorB = TempleSupport.col(this, "Secondary", new Color(138, 92, 255, 165));

        public AuroraSky() {
            super("Aurora", "Paints drifting volumetric northern-lights curtains high across the sky above you.", Category.Visual.ordinal());
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            if (!TempleSupport.ready()) return;
            Vec3d p = Render2D.getInterpolatedPos(mc.player);
            double t = VisualFx.timeSec();
            double baseY = p.y + altitude.getValue();
            double span = width.getValue();
            int segs = 28;
            Color cA = colorA.getValue();
            Color cB = colorB.getValue();

            for (int ribbon = 0; ribbon < 2; ribbon++) {
                double zOff = (ribbon == 0 ? -18.0 : 20.0);
                for (int i = 0; i < segs; i++) {
                    double u0 = (double) i / segs;
                    double u1 = (double) (i + 1) / segs;
                    double x0 = p.x + (u0 - 0.5) * span * 2.0;
                    double x1 = p.x + (u1 - 0.5) * span * 2.0;
                    double z0 = p.z + zOff + Math.sin(u0 * 5.2 + t * 0.45 + ribbon * 1.9) * 14.0;
                    double z1 = p.z + zOff + Math.sin(u1 * 5.2 + t * 0.45 + ribbon * 1.9) * 14.0;
                    double h0 = 9.0 + Math.sin(u0 * 8.0 - t * 0.8 + ribbon) * 3.5;
                    double h1 = 9.0 + Math.sin(u1 * 8.0 - t * 0.8 + ribbon) * 3.5;
                    float edgeFade0 = (float) Math.sin(u0 * Math.PI);
                    float edgeFade1 = (float) Math.sin(u1 * Math.PI);
                    Color bot0 = VisualFx.withAlpha(VisualFx.blend(cA, cB, (float) u0), Math.round(135 * edgeFade0));
                    Color bot1 = VisualFx.withAlpha(VisualFx.blend(cA, cB, (float) u1), Math.round(135 * edgeFade1));
                    Color top = VisualFx.withAlpha(cB, 0);
                    ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                            x0, baseY, z0, x1, baseY, z1, x1, baseY + h1, z1, x0, baseY + h0, z0,
                            bot0, bot1, top, top, true);
                }
            }
        }
    }

    // 2. Footsteps
    public static final class Footsteps extends Module {
        private final ColorSetting color = TempleSupport.col(this, "Ring Color", new Color(110, 198, 255, 200));
        private final FloatSetting duration = TempleSupport.flt(this, "Duration (s)", 1.3f, 0.4f, 3.0f);
        private final List<StepRing> rings = new ArrayList<>();
        private Vec3d lastStepPos = null;
        private boolean leftFoot = false;

        private record StepRing(double x, double y, double z, double bornSec) {}

        public Footsteps() {
            super("Footsteps", "Leaves softly expanding luminous ripples beneath each footstep as you walk or sprint.", Category.Visual.ordinal());
        }

        @Override
        public void onDisable() {
            rings.clear();
            lastStepPos = null;
        }

        @Subscribe
        public void onTick(ClientTickEvent event) {
            if (!TempleSupport.ready()) { rings.clear(); return; }
            Vec3d pos = mc.player.getEntityPos();
            if (mc.player.isOnGround() && (lastStepPos == null || pos.distanceTo(lastStepPos) > 0.72)) {
                double yaw = Math.toRadians(mc.player.getYaw());
                double side = leftFoot ? 0.14 : -0.14;
                leftFoot = !leftFoot;
                rings.add(new StepRing(pos.x + Math.cos(yaw) * side, pos.y + 0.03, pos.z + Math.sin(yaw) * side, VisualFx.timeSec()));
                if (rings.size() > 36) rings.remove(0);
                lastStepPos = pos;
            }
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            if (rings.isEmpty()) return;
            double now = VisualFx.timeSec();
            double life = duration.getValue();
            Color base = color.getValue();
            Iterator<StepRing> it = rings.iterator();
            while (it.hasNext()) {
                StepRing r = it.next();
                double age = now - r.bornSec;
                if (age > life) { it.remove(); continue; }
                float t = (float) (age / life);
                float alpha = (1f - t) * (1f - t);
                VisualFx.drawVolumetricRing(event, r.x, r.y, r.z,
                        0.12 + t * 0.42, 0.032 * (1f - t * 0.5f), 0.0, 0.0, 24,
                        VisualFx.withAlpha(base, Math.round(190 * alpha)),
                        VisualFx.withAlpha(base, 0), true);
            }
        }
    }

    // 3. Contrails
    public static final class Contrails extends Module {
        private final ColorSetting color = TempleSupport.col(this, "Trail Color", new Color(185, 232, 255, 210));
        private final IntSetting maxPoints = TempleSupport.num(this, "Length", 36, 12, 80);
        private final Deque<Vec3d> leftTrail = new ArrayDeque<>();
        private final Deque<Vec3d> rightTrail = new ArrayDeque<>();

        public Contrails() {
            super("Contrails", "Streams twin aerodynamic wingtip ribbons while gliding with an Elytra.", Category.Visual.ordinal());
        }

        @Override
        public void onDisable() {
            leftTrail.clear();
            rightTrail.clear();
        }

        @Subscribe
        public void onTick(ClientTickEvent event) {
            if (!TempleSupport.ready() || mc.player.getPose() != EntityPose.GLIDING) {
                if (!leftTrail.isEmpty()) leftTrail.pollFirst();
                if (!rightTrail.isEmpty()) rightTrail.pollFirst();
                return;
            }
            Vec3d pos = mc.player.getEntityPos().add(0, 0.55, 0);
            double yaw = Math.toRadians(mc.player.getYaw());
            double rx = Math.cos(yaw) * 0.68;
            double rz = Math.sin(yaw) * 0.68;
            leftTrail.addLast(pos.add(-rx, 0, -rz));
            rightTrail.addLast(pos.add(rx, 0, rz));
            int cap = maxPoints.getValue();
            while (leftTrail.size() > cap) leftTrail.pollFirst();
            while (rightTrail.size() > cap) rightTrail.pollFirst();
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            drawStream(event, leftTrail);
            drawStream(event, rightTrail);
        }

        private void drawStream(Render3DEvent event, Deque<Vec3d> pts) {
            if (pts.size() < 2) return;
            Color base = color.getValue();
            Vec3d prev = null;
            int idx = 0;
            int total = pts.size();
            for (Vec3d cur : pts) {
                if (prev != null) {
                    float f0 = (float) idx / total;
                    float f1 = (float) (idx + 1) / total;
                    VisualFx.drawGlowRibbon3D(event, prev.x, prev.y, prev.z, cur.x, cur.y, cur.z,
                            0.015 + f0 * 0.06, 0.015 + f1 * 0.06,
                            VisualFx.withAlpha(base, Math.round(180 * f0)),
                            VisualFx.withAlpha(base, Math.round(180 * f1)), true);
                }
                prev = cur;
                idx++;
            }
        }
    }

    // 4. Projectile Trails
    public static final class ProjectileTrails extends Module {
        private final ColorSetting color = TempleSupport.col(this, "Ribbon Color", new Color(142, 120, 255, 220));
        private final IntSetting maxPoints = TempleSupport.num(this, "Trail Length", 24, 8, 50);
        private final Map<Integer, Deque<Vec3d>> trails = new HashMap<>();

        public ProjectileTrails() {
            super("Projectile Trails", "Renders smooth glowing 3D ribbons behind arrows, pearls, wind charges, and potions.", Category.Visual.ordinal());
        }

        @Override
        public void onDisable() {
            trails.clear();
        }

        @Subscribe
        public void onTick(ClientTickEvent event) {
            if (!TempleSupport.ready()) { trails.clear(); return; }
            int cap = maxPoints.getValue();
            trails.keySet().removeIf(id -> mc.world.getEntityById(id) == null);
            for (Entity e : mc.world.getEntities()) {
                if (!(e instanceof ProjectileEntity)) continue;
                Deque<Vec3d> q = trails.computeIfAbsent(e.getId(), k -> new ArrayDeque<>());
                q.addLast(e.getEntityPos());
                while (q.size() > cap) q.pollFirst();
            }
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            if (trails.isEmpty()) return;
            Color base = color.getValue();
            for (Deque<Vec3d> q : trails.values()) {
                if (q.size() < 2) continue;
                Vec3d prev = null;
                int i = 0, n = q.size();
                for (Vec3d cur : q) {
                    if (prev != null) {
                        float f0 = (float) i / n;
                        float f1 = (float) (i + 1) / n;
                        VisualFx.drawGlowRibbon3D(event, prev.x, prev.y, prev.z, cur.x, cur.y, cur.z,
                                0.01 + f0 * 0.05, 0.01 + f1 * 0.05,
                                VisualFx.withAlpha(base, Math.round(200 * f0)),
                                VisualFx.withAlpha(base, Math.round(200 * f1)), true);
                    }
                    prev = cur;
                    i++;
                }
            }
        }
    }

    // 5. Pickup Streaks
    public static final class PickupStreaks extends Module {
        private final ColorSetting color = TempleSupport.col(this, "Streak Color", new Color(72, 245, 198, 220));
        private final Map<Integer, Vec3d> knownItems = new HashMap<>();
        private final List<Streak> streaks = new ArrayList<>();

        private record Streak(Vec3d start, double bornSec) {}

        public PickupStreaks() {
            super("Pickup Streaks", "Draws brief luminous light arcs from picked-up loot items into your character.", Category.Visual.ordinal());
        }

        @Override
        public void onDisable() {
            knownItems.clear();
            streaks.clear();
        }

        @Subscribe
        public void onTick(ClientTickEvent event) {
            if (!TempleSupport.ready()) { knownItems.clear(); streaks.clear(); return; }
            Map<Integer, Vec3d> current = new HashMap<>();
            for (Entity e : mc.world.getEntities()) {
                if (e instanceof ItemEntity) current.put(e.getId(), e.getEntityPos());
            }
            Vec3d me = mc.player.getEntityPos();
            double now = VisualFx.timeSec();
            for (Map.Entry<Integer, Vec3d> prev : knownItems.entrySet()) {
                if (!current.containsKey(prev.getKey()) && prev.getValue().distanceTo(me) < 3.4) {
                    streaks.add(new Streak(prev.getValue(), now));
                    if (streaks.size() > 16) streaks.remove(0);
                }
            }
            knownItems.clear();
            knownItems.putAll(current);
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            if (streaks.isEmpty() || mc.player == null) return;
            Vec3d me = Render2D.getInterpolatedPos(mc.player).add(0, 0.9, 0);
            double now = VisualFx.timeSec();
            Color base = color.getValue();
            Iterator<Streak> it = streaks.iterator();
            while (it.hasNext()) {
                Streak s = it.next();
                double age = now - s.bornSec;
                if (age > 0.45) { it.remove(); continue; }
                float fade = 1f - (float) (age / 0.45);
                VisualFx.drawGlowRibbon3D(event, s.start.x, s.start.y + 0.15, s.start.z, me.x, me.y, me.z,
                        0.02 * fade, 0.055 * fade,
                        VisualFx.withAlpha(base, Math.round(140 * fade)),
                        VisualFx.withAlpha(Color.WHITE, Math.round(215 * fade)), true);
            }
        }
    }

    // 6. Teleport Effects
    public static final class TeleportEffects extends Module {
        private final ColorSetting color = TempleSupport.col(this, "Burst Color", new Color(172, 102, 255, 225));
        private final List<WarpBurst> bursts = new ArrayList<>();
        private Vec3d lastPos = null;

        private record WarpBurst(Vec3d pos, double bornSec) {}

        public TeleportEffects() {
            super("Teleport Effects", "Triggers a 3D prismatic shockwave ring and pillar whenever you pearl or teleport.", Category.Visual.ordinal());
        }

        @Override
        public void onDisable() {
            bursts.clear();
            lastPos = null;
        }

        @Subscribe
        public void onTick(ClientTickEvent event) {
            if (!TempleSupport.ready()) { bursts.clear(); lastPos = null; return; }
            Vec3d cur = mc.player.getEntityPos();
            if (lastPos != null && cur.distanceTo(lastPos) > 4.5 && cur.distanceTo(lastPos) < 200.0) {
                double now = VisualFx.timeSec();
                bursts.add(new WarpBurst(lastPos, now));
                bursts.add(new WarpBurst(cur, now));
            }
            lastPos = cur;
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            if (bursts.isEmpty()) return;
            double now = VisualFx.timeSec();
            Color base = color.getValue();
            Iterator<WarpBurst> it = bursts.iterator();
            while (it.hasNext()) {
                WarpBurst b = it.next();
                double age = now - b.bornSec;
                if (age > 1.0) { it.remove(); continue; }
                float t = (float) age;
                float fade = (1f - t) * (1f - t);
                VisualFx.drawVolumetricRing(event, b.pos.x, b.pos.y + 0.1 + t * 1.4, b.pos.z,
                        0.3 + t * 1.45, 0.07 * fade, 0.0, 0.0, 36,
                        VisualFx.withAlpha(base, Math.round(220 * fade)),
                        VisualFx.withAlpha(base, 0), true);
                VisualFx.drawGlowRibbon3D(event, b.pos.x, b.pos.y, b.pos.z, b.pos.x, b.pos.y + 2.8 * (1f - t * 0.4f), b.pos.z,
                        0.12 * fade, 0.02 * fade,
                        VisualFx.withAlpha(base, Math.round(180 * fade)),
                        VisualFx.withAlpha(Color.WHITE, Math.round(80 * fade)), true);
            }
        }
    }

    // 7. Player Aura
    public static final class PlayerAura extends Module {
        private final ColorSetting color = TempleSupport.col(this, "Aura Color", new Color(118, 134, 255, 200));
        private final FloatSetting radius = TempleSupport.flt(this, "Radius", 0.72f, 0.4f, 1.5f);
        private final BoolSetting firstPerson = TempleSupport.bool(this, "Show In 1st Person", false);

        public PlayerAura() {
            super("Player Aura", "Surrounds your character with dual counter-rotating volumetric light rings.", Category.Visual.ordinal());
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            if (!TempleSupport.ready()) return;
            if (!firstPerson.getValue() && mc.options.getPerspective().isFirstPerson()) return;
            Vec3d p = Render2D.getInterpolatedPos(mc.player);
            double t = VisualFx.timeSec();
            Color base = color.getValue();
            Color accent = VisualFx.blend(base, Color.WHITE, 0.35f);
            double r = radius.getValue();
            VisualFx.drawVolumetricRing(event, p.x, p.y + 0.92 + Math.sin(t * 2.2) * 0.16, p.z,
                    r, 0.042, Math.sin(t * 1.4) * 0.35, Math.cos(t * 1.4) * 0.35, 44,
                    VisualFx.withAlpha(base, 185), VisualFx.withAlpha(base, 0), true);
            VisualFx.drawVolumetricRing(event, p.x, p.y + 0.92 - Math.sin(t * 2.2) * 0.16, p.z,
                    r * 0.86, 0.034, -Math.cos(t * 1.6) * 0.42, Math.sin(t * 1.6) * 0.42, 44,
                    VisualFx.withAlpha(accent, 155), VisualFx.withAlpha(accent, 0), true);
        }
    }

    // 8. Spinbot
    public static final class Spinbot extends Module {
        private final FloatSetting speed = TempleSupport.flt(this, "Spin Speed", 28f, 5f, 90f);
        private final BoolSetting pitchNod = TempleSupport.bool(this, "Pitch Wave", false);
        private float spinYaw = 0f;

        public Spinbot() {
            super("Spinbot", "Spins your server-side character yaw smoothly without disturbing your client camera.", Category.Visual.ordinal());
        }

        @Subscribe
        public void onMovePackets(SendMovementPacketsEvent event) {
            if (!TempleSupport.ready()) return;
            spinYaw = (spinYaw + speed.getValue()) % 360f;
            event.setYaw(spinYaw);
            if (pitchNod.getValue()) {
                event.setPitch((float) Math.sin(VisualFx.timeSec() * 4.0) * 65f);
            }
        }
    }

    // 9. Block Chips
    public static final class BlockChips extends Module {
        private final ColorSetting color = TempleSupport.col(this, "Spark Color", new Color(255, 214, 130, 220));
        private final List<Chip> chips = new ArrayList<>();
        private long lastEmitNs = 0L;

        private static final class Chip {
            double x, y, z, vx, vy, vz, bornSec;
            Chip(double x, double y, double z, double vx, double vy, double vz, double bornSec) {
                this.x = x; this.y = y; this.z = z;
                this.vx = vx; this.vy = vy; this.vz = vz;
                this.bornSec = bornSec;
            }
        }

        public BlockChips() {
            super("Block Chips", "Emits crisp 3D luminous shard sparks whenever you mine or chisel blocks.", Category.Visual.ordinal());
        }

        @Override
        public void onDisable() {
            chips.clear();
        }

        @Subscribe
        public void onTick(ClientTickEvent event) {
            if (!TempleSupport.ready()) { chips.clear(); return; }
            if (mc.options.attackKey.isPressed() && mc.crosshairTarget instanceof BlockHitResult bhr) {
                long nowNs = System.nanoTime();
                if (nowNs - lastEmitNs > 70_000_000L) {
                    lastEmitNs = nowNs;
                    BlockPos p = bhr.getBlockPos();
                    Vec3d c = Vec3d.ofCenter(p);
                    double now = VisualFx.timeSec();
                    for (int i = 0; i < 4; i++) {
                        double a = (now * 7.0 + i * 1.57);
                        chips.add(new Chip(c.x, c.y, c.z,
                                Math.cos(a) * 1.4, 1.3 + (i % 2) * 0.5, Math.sin(a) * 1.4, now));
                    }
                    while (chips.size() > 48) chips.remove(0);
                }
            }
        }

        @Subscribe
        public void onRender3D(Render3DEvent event) {
            if (chips.isEmpty()) return;
            double now = VisualFx.timeSec();
            Color base = color.getValue();
            Iterator<Chip> it = chips.iterator();
            while (it.hasNext()) {
                Chip c = it.next();
                double age = now - c.bornSec;
                if (age > 0.65) { it.remove(); continue; }
                float t = (float) (age / 0.65);
                double px = c.x + c.vx * age;
                double py = c.y + c.vy * age - 4.2 * age * age;
                double pz = c.z + c.vz * age;
                float s = 0.045f * (1f - t * 0.7f);
                ShapeRenderer.drawFilledBox(event.context, event.renderer,
                        (float) (px - s), (float) (py - s), (float) (pz - s),
                        (float) (px + s), (float) (py + s), (float) (pz + s),
                        VisualFx.withAlpha(base, Math.round(210 * (1f - t))), true);
            }
        }
    }
}
