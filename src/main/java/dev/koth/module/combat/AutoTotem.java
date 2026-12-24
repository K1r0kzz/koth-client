package dev.koth.module.combat;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Targets;
import dev.koth.combat.Timer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.BundlePacket;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * Pvp AutoTotem. Crystal: after a totem pops it opens the inventory, puts a new totem in the offhand, refills the
 * totem hotbar slot and closes the inventory (Dynamic Delay speeds it up when you are in danger). SMP: keeps a totem in
 * the offhand when your health drops below Health.
 */
public final class AutoTotem extends PortModule {
    private record Hit(long time, float amount) {}
    private final Range delay = range("Delay"), hoverDelay = range("Hover Delay"), mouseSpeed = range("Mouse Speed"), mouseDelay = range("Mouse Move Delay");
    private final Timer actionTimer = new Timer(), hoverTimer = new Timer(), resetTimer = new Timer(), mouseTimer = new Timer(), stepTimer = new Timer();
    private final java.util.Random random = new java.util.Random();
    private List<Point> path = new java.util.ArrayList<>();
    private int pathIndex;
    private Point pathTarget;
    private net.minecraft.screen.slot.Slot mouseSlot;
    private final Deque<Hit> damage = new ArrayDeque<>();
    private boolean popped;
    private InventoryScreen opened;
    private int offhandFrom = -1, restoreSlot = -1;
    private float lastHealth = Float.NaN, lastTargetY = Float.NaN;
    /** Anti Totem Guard Test: ignore a pop until this time (a manual totem check was detected). */
    private volatile long guardUntil;

    public AutoTotem() { super("Auto Totem"); }

    @Override public void onEnable() { reset(); }
    @Override public void onDisable() { closeOwn(); reset(); }
    @Override public void onJoin() { reset(); }
    private void reset() {
        popped = false; offhandFrom = restoreSlot = -1; damage.clear();
        lastHealth = lastTargetY = Float.NaN; opened = null; guardUntil = 0L;
        delay.reroll(); hoverDelay.reroll();
    }
    private boolean waiting() { return !actionTimer.passed(delay); }
    /** One action done: wait the (dynamic) delay before the next. */
    private boolean acted() {
        delay.reroll();
        actionTimer.reset();
        return true;
    }
    /** Whether a totem goes into your hands now, so nothing else may use the hotbar (see TotemFirst). */
    public static boolean needsHands() {
        return dev.koth.combat.Port.module("Auto Totem") instanceof AutoTotem module && module.isEnabled() && inGame() && module.totemOnItsWay();
    }
    private boolean totemOnItsWay() {
        boolean offhandReady = Inv.offhand(Items.TOTEM_OF_UNDYING);
        if (is("Mode", "SMP")) {
            if (restoreSlot != -1) return true;
            if (waiting() || bool("Wait When Shielding") && Inv.blocking()) return false;
            if (mc.player.getHealth() + mc.player.getAbsorptionAmount() > num("Health")) return offhandFrom != -1 && !mc.player.isUsingItem();
            return !offhandReady && offhandFrom == -1 && !Inv.all(Items.TOTEM_OF_UNDYING, true).isEmpty();
        }
        if (opened != null && mc.currentScreen == opened) return true;
        if (!popped || offhandReady || Inv.find(Items.TOTEM_OF_UNDYING) == null) return false;
        if (multi("Actions", "Double Hand") && Inv.holding(Items.TOTEM_OF_UNDYING)) return true; // it is all that keeps you alive now
        return !waiting() && (multi("Actions", "Double Hand") || multi("Extra", "Only Inventory on Both Pops"));
    }
    private void closeOwn() {
        InventoryScreen screen = opened;
        opened = null;
        if (screen != null && mc.currentScreen == screen) {
            if (mc.getNetworkHandler() != null) Inv.send(new CloseHandledScreenC2SPacket(screen.getScreenHandler().syncId));
            mc.setScreen(null);
        }
    }
    private void close(InventoryScreen screen) {
        Inv.send(new CloseHandledScreenC2SPacket(screen.getScreenHandler().syncId));
        mc.setScreen(null);
        if (opened == screen) opened = null;
    }

    /** Danger score 0..100 from the selected Measures (Dynamic Delay). */
    private float danger() {
        PlayerEntity enemy = Targets.closestPlayer();
        if (enemy == null || mc.player.distanceTo(enemy) > 20.0F) return 0.0F;
        float health = mc.player.getHealth() + mc.player.getAbsorptionAmount(), distance = mc.player.distanceTo(enemy);
        float score = 0.0F;
        int count = 0;
        if (multi("Measures", "Health")) { score += Math.max(0.0F, Math.min(1.0F, (20.0F - health) / 18.0F)); count++; }
        if (multi("Measures", "Distance")) { score += Math.max(0.0F, Math.min(1.0F, (10.0F - distance) / 6.0F)); count++; }
        if (multi("Measures", "Y Level")) { score += (float)Math.max(0.0, Math.min(1.0, (mc.player.getY() - enemy.getY()) / 100.0)); count++; }
        if (multi("Measures", "Recent Damage Rate")) {
            float total = 0.0F;
            for (Hit hit : damage) total += hit.amount();
            score += Math.min(1.0F, total / 20.0F);
            count++;
        }
        return count > 0 ? score / count * 100.0F : 0.0F;
    }

    @Override public void onFrame() {
        if (!mc.isWindowFocused() || is("Mode", "SMP") || !popped || waiting()) return;
        if (Inv.holding(Items.SHIELD) && mc.player.isUsingItem()) return;
        Integer hotbarTotem = Inv.find(Items.TOTEM_OF_UNDYING);
        if (hotbarTotem != null && mc.currentScreen == null && multi("Actions", "Double Hand") && !Inv.holding(Items.TOTEM_OF_UNDYING)) {
            Inv.select(hotbarTotem);
            if (acted()) return;
        }
        List<Integer> totems = Inv.all(Items.TOTEM_OF_UNDYING, true);
        if (totems.isEmpty()) {
            if (mc.currentScreen instanceof InventoryScreen screen && multi("Actions", "Close Inventory")) close(screen);
            popped = false;
            return;
        }
        boolean refill = hotbarTotem == null && multi("Actions", "Refill Hotbar Totem");
        boolean needInventory = mc.currentScreen == null && (refill || !Inv.offhand(Items.TOTEM_OF_UNDYING));
        if (multi("Extra", "Only Inventory on Both Pops")) {
            needInventory = mc.currentScreen == null && refill && !Inv.offhand(Items.TOTEM_OF_UNDYING);
            if (!needInventory && mc.currentScreen == null && !Inv.offhand(Items.TOTEM_OF_UNDYING) && hotbarTotem != null) {
                Inv.select(hotbarTotem);
                Inv.send(new UpdateSelectedSlotC2SPacket(Inv.selected()));
                Inv.send(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
                if (acted()) return;
            }
        }
        if (needInventory) {
            mouseTimer.reset();
            mouseDelay.reroll();
            path = new java.util.ArrayList<>();
            pathIndex = 0;
            pathTarget = null;
            mouseSlot = null;
            if (!multi("Actions", "Open Inventory")) return;
            InventoryScreen screen = multi("Actions", "Switch") ? new TotemScreen(mc.player) : new InventoryScreen(mc.player);
            mc.setScreen(screen);
            if (mc.currentScreen == screen) opened = screen;
            hoverTimer.reset();
            hoverDelay.reroll();
            acted();
            return;
        }
        if (mc.currentScreen instanceof InventoryScreen screen) {
            if (bool("Legit Mouse Movement (BETA)") && mouseTimer.passed(mouseDelay)) moveMouse(screen);
            boolean offhandReady = Inv.offhand(Items.TOTEM_OF_UNDYING);
            boolean hoverOnly = bool("Legit") || bool("Legit Mouse Movement (BETA)");
            if (!offhandReady && multi("Actions", "Switch")) {
                if (!hoverOnly) {
                    List<Integer> stored = Inv.all(Items.TOTEM_OF_UNDYING, false);
                    List<Integer> pool = stored.isEmpty() ? totems : stored;
                    int index = pool.get(PortModule.RANDOM.nextInt(pool.size()));
                    int slot = stored.isEmpty() ? 36 + index : index;
                    if (Inv.swapSlot(slot, 40) && acted()) return;
                } else {
                    var hovered = ((dev.koth.mixin.HandledScreenAccessor)screen).kothPort$focusedSlot();
                    if (hovered == null || hovered.getStack().getItem() != Items.TOTEM_OF_UNDYING) { hoverTimer.reset(); hoverDelay.reroll(); return; }
                    if (hoverTimer.passed(hoverDelay) && Inv.swapSlot(hovered.id, 40) && acted()) return;
                }
            }
            if (refill && multi("Actions", "Switch")) {
                List<Integer> stored = Inv.all(Items.TOTEM_OF_UNDYING, false);
                if (!stored.isEmpty()) {
                    if (!hoverOnly) {
                        int slot = stored.get(PortModule.RANDOM.nextInt(stored.size()));
                        if (Inv.swapSlot(slot, integer("Totem Slot") - 1) && acted()) return;
                    } else {
                        var hovered = ((dev.koth.mixin.HandledScreenAccessor)screen).kothPort$focusedSlot();
                        if (hovered == null || hovered.getStack().getItem() != Items.TOTEM_OF_UNDYING) { hoverTimer.reset(); hoverDelay.reroll(); return; }
                        if (hoverTimer.passed(hoverDelay) && Inv.swapSlot(hovered.id, integer("Totem Slot") - 1) && acted()) return;
                    }
                }
            }
            if (!multi("Actions", "Close Inventory") || refill || !offhandReady) return;
            close(screen);
            if (acted()) return;
        }
        if (resetTimer.passed(150.0F)) popped = false;
    }

    @Override public boolean onPacketIn(Packet<?> packet) {
        if (packet instanceof PlayerRespawnS2CPacket) { mc.execute(this::reset); return false; }
        if (packet instanceof net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket hurt) guardCheck(hurt);
        if (packet instanceof EntityStatusS2CPacket status) checkPop(status);
        if (packet instanceof BundlePacket<?> bundle) for (var inner : bundle.getPackets()) if (inner instanceof EntityStatusS2CPacket status) checkPop(status);
        return false;
    }
    /** Pvp: a generic, causeless hurt packet is how a manual totem check is done; the next pop is ignored. */
    private void guardCheck(net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket hurt) {
        if (!multi("Extra", "Anti Totem Guard Test") || mc.player == null || hurt.entityId() != mc.player.getId()) return;
        var type = hurt.sourceType().value();
        if (type.msgId().equals("generic") && type.exhaustion() == 0.0F && type.effects() == net.minecraft.entity.damage.DamageEffects.HURT
            && hurt.sourceCauseId() == -1 && hurt.sourceType().getType() == net.minecraft.registry.entry.RegistryEntry.Type.REFERENCE) {
            guardUntil = System.currentTimeMillis() + 500L;
            mc.execute(() -> {
                if (mc.player == null || mc.world == null) return;
                notice("Detected a manual totem check, ignoring pop.");
                mc.world.playSoundFromEntity(mc.player, mc.player, net.minecraft.sound.SoundEvents.BLOCK_ANVIL_PLACE, net.minecraft.sound.SoundCategory.AMBIENT, 13.0F, 5.0F);
            });
        }
    }
    private boolean guarded() {
        long until = guardUntil;
        guardUntil = 0L;
        return multi("Extra", "Anti Totem Guard Test") && until != 0L && System.currentTimeMillis() <= until;
    }
    private void checkPop(EntityStatusS2CPacket status) {
        mc.execute(() -> {
            if (mc.world == null || mc.player == null) return;
            if (status.getEntity(mc.world) == mc.player && status.getStatus() == 35) { if (guarded()) return; acted(); popped = true; resetTimer.reset(); }
        });
    }
    @Override public boolean onPacketOut(Packet<?> packet) {
        if (!is("Mode", "Crystal") || !multi("Extra", "Pause Interactions")) return false;
        if (!(packet instanceof PlayerInteractBlockC2SPacket) && !(packet instanceof PlayerInteractItemC2SPacket)) return false;
        if (opened != null && mc.currentScreen != opened) opened = null;
        return opened != null;
    }

    @Override public void onTick() {
        if (bool("Dynamic Delay (BETA)")) {
            float health = mc.player.getHealth() + mc.player.getAbsorptionAmount();
            if (!Float.isNaN(lastHealth) && lastHealth - health > 0.0F) damage.addLast(new Hit(System.currentTimeMillis(), lastHealth - health));
            lastHealth = health;
            long now = System.currentTimeMillis();
            damage.removeIf(hit -> now - hit.time() > 5000L);
            if (is("Mode", "Crystal")) {
                float danger = danger(), drawn = delay.rolled();
                float shortened = Math.max(delay.low(), drawn - (drawn - delay.low()) * (float)Math.pow(danger / 100.0F, 2.0));
                if (shortened < drawn) actionTimer.reset();
            }
        }
        if (is("Mode", "SMP") && mc.isWindowFocused()) smp();
        if (multi("Extra", "Double Hand On GUI") && mc.currentScreen != null) {
            Integer totem = Inv.find(Items.TOTEM_OF_UNDYING);
            if (totem != null) Inv.select(totem);
        }
    }

    private void smp() {
        boolean maceThreat = false;
        if (bool("Anti Mace") && !Inv.blocking()) {
            PlayerEntity enemy = Targets.closestPlayer();
            if (enemy != null) {
                if (!Float.isNaN(lastTargetY) && enemy.getY() - lastTargetY >= 0.4F && mc.player.getY() < enemy.getY()
                    && Math.sqrt(mc.player.squaredDistanceTo(enemy.getX(), mc.player.getY(), enemy.getZ())) < 8.0) maceThreat = true;
                lastTargetY = (float)enemy.getY();
            }
        }
        if (waiting() && !maceThreat) return;
        if (restoreSlot != -1) { Inv.select(restoreSlot); restoreSlot = -1; return; }
        if (bool("Wait When Shielding") && Inv.blocking()) return;
        boolean safe = mc.player.getHealth() + mc.player.getAbsorptionAmount() > num("Health") && !maceThreat;
        if (safe) {
            if (offhandFrom != -1 && !mc.player.isUsingItem()) {
                if (offhandFrom < 9) {
                    restoreSlot = Inv.selected();
                    if (Inv.selected() != offhandFrom) { Inv.select(offhandFrom); Inv.send(new UpdateSelectedSlotC2SPacket(Inv.selected())); }
                    Inv.send(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
                } else Inv.swapSlot(offhandFrom, 40);
                offhandFrom = -1;
                acted();
            }
        } else if (!Inv.offhand(Items.TOTEM_OF_UNDYING) && offhandFrom == -1) {
            List<Integer> totems = Inv.all(Items.TOTEM_OF_UNDYING, true);
            if (!totems.isEmpty()) {
                int slot = totems.getFirst();
                if (slot < 9) {
                    restoreSlot = Inv.selected();
                    if (Inv.selected() != slot) { Inv.select(slot); Inv.send(new UpdateSelectedSlotC2SPacket(Inv.selected())); }
                    Inv.send(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
                } else Inv.swapSlot(slot, 40);
                offhandFrom = slot;
                acted();
            }
        }
    }

    private float speed() { return mouseSpeed.low() + random.nextFloat() * (mouseSpeed.high() - mouseSpeed.low()); }

    /**
     * Pvp: moves the game cursor to a random totem slot (not the offhand or totem slot). Glide walks a human-like path,
     * Teleport jumps straight onto the slot. The cursor is set through GLFW in window coordinates, so it stays inside the
     * game window and follows its GUI scale and DPI.
     */
    private void moveMouse(InventoryScreen screen) {
        var access = (dev.koth.mixin.HandledScreenAccessor)screen;
        var hovered = access.kothPort$focusedSlot();
        if (hovered != null && hovered.getStack().getItem() == Items.TOTEM_OF_UNDYING) return;
        if (mouseSlot != null && mouseSlot.getStack().getItem() != Items.TOTEM_OF_UNDYING) mouseSlot = null;
        if (mouseSlot == null) {
            List<net.minecraft.screen.slot.Slot> slots = new java.util.ArrayList<>();
            for (var slot : screen.getScreenHandler().slots)
                if (slot.id != 45 && slot.id != 36 + (integer("Totem Slot") - 1) && slot.getStack().getItem() == Items.TOTEM_OF_UNDYING) slots.add(slot);
            if (!slots.isEmpty()) mouseSlot = slots.get(random.nextInt(slots.size()));
        }
        if (mouseSlot == null) return;
        var window = mc.getWindow();
        if (window.getScaledWidth() <= 0 || window.getScaledHeight() <= 0) return;
        double toWindowX = (double)window.getWidth() / window.getScaledWidth(), toWindowY = (double)window.getHeight() / window.getScaledHeight();
        // A point inside the slot, not always its exact centre.
        double guiX = access.kothPort$x() + mouseSlot.x + 8 + Math.clamp(random.nextGaussian() * 2.2, -5.0, 5.0);
        double guiY = access.kothPort$y() + mouseSlot.y + 8 + Math.clamp(random.nextGaussian() * 2.2, -5.0, 5.0);
        Point target = new Point(guiX * toWindowX, guiY * toWindowY);
        if (is("Mouse Style", "Teleport")) {
            setCursor(target);
            return;
        }
        Point from = new Point(mc.mouse.getX(), mc.mouse.getY());
        if (pathTarget == null || pathTarget.distance(target) > 6.0 * toWindowX || pathIndex >= path.size()) {
            pathTarget = target;
            path = path(from, target);
            pathIndex = 0;
        }
        float wait = (21.0F - speed()) * 2.0F;
        if (pathIndex < path.size() && stepTimer.passed(wait)) {
            Point point = path.get(pathIndex);
            double progress = (double)pathIndex / path.size();
            double jitter = Math.max(0.0, 1.0 - progress * 2.5);
            setCursor(new Point(point.x() + random.nextGaussian() * 0.8 * jitter, point.y() + random.nextGaussian() * 0.8 * jitter));
            pathIndex++;
            stepTimer.reset();
        }
    }

    private record Point(double x, double y) {
        double distance(Point other) { return Math.hypot(x - other.x, y - other.y); }
    }

    private void setCursor(Point point) {
        var window = mc.getWindow();
        double x = Math.clamp(point.x(), 0.0, window.getWidth() - 1.0), y = Math.clamp(point.y(), 0.0, window.getHeight() - 1.0);
        org.lwjgl.glfw.GLFW.glfwSetCursorPos(window.getHandle(), x, y);
    }

    /** Pvp AutoTotem.b: cubic Bezier with eased timing, a sideways bow and an occasional overshoot. */
    private List<Point> path(Point from, Point to) {
        List<Point> points = new java.util.ArrayList<>();
        double distance = from.distance(to);
        int steps = (int)Math.max(8.0, Math.min(60.0, distance / speed() * 3.5));
        double angle = Math.atan2(to.y() - from.y(), to.x() - from.x()), side = angle + Math.PI / 2;
        double bow = Math.min(distance * 0.18, 22.0);
        double bend1 = (random.nextGaussian() * 0.4 + (random.nextBoolean() ? 1 : -1)) * bow * (0.4 + random.nextDouble() * 0.6);
        double bend2 = random.nextGaussian() * 0.3 * bow * 0.5;
        double c1x = from.x() + (to.x() - from.x()) * (0.25 + random.nextDouble() * 0.15) + Math.cos(side) * bend1;
        double c1y = from.y() + (to.y() - from.y()) * (0.25 + random.nextDouble() * 0.15) + Math.sin(side) * bend1;
        double c2x = from.x() + (to.x() - from.x()) * (0.6 + random.nextDouble() * 0.15) + Math.cos(side) * bend2;
        double c2y = from.y() + (to.y() - from.y()) * (0.6 + random.nextDouble() * 0.15) + Math.sin(side) * bend2;
        boolean overshoot = random.nextDouble() < 0.25 && distance > 30.0;
        double over = overshoot ? 3.0 + random.nextDouble() * 5.0 : 0.0, overAngle = angle + random.nextGaussian() * 0.15;
        Point end = overshoot ? new Point(to.x() + Math.cos(overAngle) * over, to.y() + Math.sin(overAngle) * over) : to;
        for (int i = 0; i <= steps; i++) {
            double t = (double)i / steps;
            double e = t < 0.5 ? 4.0 * t * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 3.0) / 2.0, u = 1.0 - e;
            points.add(new Point(u * u * u * from.x() + 3.0 * u * u * e * c1x + 3.0 * u * e * e * c2x + e * e * e * end.x(),
                u * u * u * from.y() + 3.0 * u * u * e * c1y + 3.0 * u * e * e * c2y + e * e * e * end.y()));
        }
        if (overshoot) {
            int back = 4 + random.nextInt(4);
            for (int i = 1; i <= back; i++) {
                double t = (double)i / back, e = t * t * (3.0 - 2.0 * t);
                points.add(new Point(end.x() + (to.x() - end.x()) * e, end.y() + (to.y() - end.y()) * e));
            }
        }
        points.add(to);
        return points;
    }
}
