package dev.koth.combat;


import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.util.math.Box;

/**
 * Registry and event dispatcher of the ported modules. KOTH calls {@link #install} once; the mixins in
 * dev.koth.port.mixin call the static hooks below, which fan out to every switched-on module.
 */
public final class Port {
    static PortHost host;
    /** The KOTH bridge (null until KOTH installs it). */
    public static PortHost host() { return host; }
    private static final Map<String, PortModule> modules = new LinkedHashMap<>();
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static boolean dispatching;
    /** The module whose hook is running on the client thread (null outside a hook or on another thread). */
    private static PortModule current;
    private Port() {}

    /** The module whose hook is running right now on the client thread, or null. */
    public static PortModule current() { return mc.isOnThread() ? current : null; }
    /** Runs a module's hook with {@link #current} set to it (restored after, so nested hooks work). */
    private static void enter(PortModule module, Runnable hook) {
        if (!mc.isOnThread()) { hook.run(); return; }
        PortModule outer = current;
        current = module;
        try { hook.run(); } finally { current = outer; }
    }

    public static void install(PortHost bridge) {
        host = bridge;
        if (modules.isEmpty()) PortModules.registerAll(Port::register);
    }
    /** Modules that change entity boxes: Entity#getBoundingBox runs very often, so only these are asked. */
    private static final java.util.List<PortModule> boxModules = new java.util.ArrayList<>();

    private static void register(PortModule module) {
        modules.put(module.name, module);
        try {
            if (module.getClass().getMethod("onBoundingBox", Entity.class, Box.class).getDeclaringClass() != PortModule.class) boxModules.add(module);
        } catch (NoSuchMethodException impossible) {
            boxModules.add(module);
        }
    }
    public static Collection<String> names() { return modules.keySet(); }
    public static boolean owns(String name) { return modules.containsKey(name); }
    public static PortModule module(String name) { return modules.get(name); }
    /** Whether a ported module is switched on (Pvp: SomeModule.v.isEnabled()). */
    public static boolean enabled(String name) { return host != null && host.enabled(name); }
    public static void setEnabled(String name, boolean enabled) { if (host != null) host.setEnabled(name, enabled); }

    /** Calls onEnable/onDisable for modules whose KOTH state changed. Pvp queues these until a world exists. */
    public static void sync() {
        if (host == null) return;
        boolean inGame = mc.player != null && mc.world != null;
        for (var module : modules.values()) {
            boolean wanted = host.enabled(module.name);
            if (wanted == module.active || !inGame) continue;
            module.active = wanted;
            try {
                if (wanted) module.onEnable(); else module.onDisable();
            } catch (Throwable error) { report(module, error); }
        }
    }

    private static final java.util.Set<String> reported = new java.util.HashSet<>();
    /** Logs a module error; the full stack trace only the first time per module and error type, so a failing tick does not flood the log. */
    private static void report(PortModule module, Throwable error) {
        String key = module.name + "|" + error.getClass().getName();
        if (reported.add(key)) {
            System.err.println("[koth-port] " + module.name + " failed: " + error);
            error.printStackTrace();
        }
    }

    private static void each(java.util.function.Consumer<PortModule> action) {
        if (host == null) return;
        for (var module : modules.values()) {
            if (!module.active) continue;
            try { enter(module, () -> action.accept(module)); } catch (Throwable error) { report(module, error); }
        }
    }
    private static boolean any(Predicate<PortModule> action) {
        if (host == null) return false;
        boolean cancel = false;
        for (var module : modules.values()) {
            if (!module.active) continue;
            boolean[] said = new boolean[1];
            try { enter(module, () -> said[0] = action.test(module)); } catch (Throwable error) { report(module, error); }
            cancel |= said[0];
        }
        return cancel;
    }
    private static boolean ready() { return host != null && mc.player != null && mc.world != null; }

    // ---- hooks called by the mixins ----------------------------------------------------------
    public static void tickHead() {
        sync();
        Rotations.tickHead();
        Rotations.hold(false);
        Hotbar.tick();
        if (!ready()) return;
        Loot.watch();
        // chat-v4 EventPreTick order: RotationManager HIGHEST, modules, RotationManager LOWEST, LOWEST modules (SilentAura).
        dev.koth.simon.rotation.RotationManager.INSTANCE.onTickHighest();
        each(PortModule::onTickHead);
        dev.koth.simon.rotation.RotationManager.INSTANCE.onTick();
        each(PortModule::onTickHeadLowest);
        Rotations.hold(dev.koth.module.mace.AutoMace.hitsThisTick());
    }
    public static void tick() {
        if (!ready()) return;
        sync();
        Targets.tick();
        Keys.tick();
        Rotations.tick();
        each(PortModule::onTick);
    }
    public static boolean attackKey() {
        if (!ready()) return false;
        // Attack after a use in one tick is out of order (Grim PacketOrderI), so this one tick has none.
        if (dev.koth.combatengine.client.modules.impl.utility.PearlCatch.threwThisTick()
            || dev.koth.module.combat.KothPvpAnchor.clickedThisTick()) return true;
        syntheticAttack = dev.koth.simon.input.AttackKeyController.takeSyntheticPress();
        try { return any(PortModule::onAttackKey); } finally { syntheticAttack = false; }
    }
    private static boolean syntheticAttack;
    /** True while onAttackKey runs for an attack a module pressed (chat-v4 AttackKeyController), not the mouse. */
    public static boolean syntheticAttack() { return syntheticAttack; }
    public static boolean useKey() { return ready() && any(PortModule::onUseKey); }
    public static boolean blockBreaking() { return ready() && any(PortModule::onBlockBreaking); }
    /** Pvp TickEvent12: posted by attacking modules right before they hit. */
    public static void preAttack() { if (ready()) each(PortModule::onPreAttack); }
    /** Pvp TickEvent15. */
    public static void spearAttack() { if (ready()) each(PortModule::onSpearAttack); }

    public static PortModule.Motion motionPre(float yaw, float pitch) {
        var motion = new PortModule.Motion(true, yaw, pitch);
        if (!ready()) return motion;
        // chat-v4 EventPreMotion HIGHEST: RotationManager.onMotionUpdate puts the managed rotation in first
        var silentAim = dev.koth.simon.rotation.RotationManager.INSTANCE;
        boolean silent = silentAim.hasAdaptiveController();
        float[] managed = silentAim.onMotionUpdate(mc.player, yaw, pitch);
        if (silent) motion.set(managed[0], managed[1]);
        each(module -> module.onMotion(motion));
        if (!Rotations.held()) Rotations.motion(motion);
        else if (motion.yaw != managed[0] || motion.pitch != managed[1]) motion.set(managed[0], managed[1]);
        silentAim.onMotionSent(mc.player, motion.yaw, motion.pitch);
        return motion;
    }
    public static void motionPost(float yaw, float pitch) {
        if (!ready()) return;
        var motion = new PortModule.Motion(false, yaw, pitch);
        each(module -> module.onMotion(motion));
    }
    public static boolean motionChanged(PortModule.Motion motion) { return motion.changed; }

    public static boolean swing(boolean pre) { return ready() && any(module -> module.onSwing(pre)); }
    public static boolean attackEntity(Entity target) { return ready() && any(module -> module.onAttackEntity(target)); }
    public static void postAttackEntity(Entity target) { if (ready()) each(module -> module.onPostAttackEntity(target)); }
    public static boolean resetCooldown() { return ready() && any(PortModule::onResetCooldown); }
    public static boolean packetIn(Packet<?> packet) {
        if (!ready()) return false;
        Anchors.packetIn(packet);
        boolean cancel = any(module -> module.onPacketIn(packet));
        if (!cancel) dev.koth.simon.rotation.RotationManager.INSTANCE.onPacketReceive(packet);
        return cancel;
    }
    /** Returns null to cancel, or the (possibly replaced) packet to send. */
    public static Packet<?> packetOut(Packet<?> packet) {
        if (!ready() || dispatching) return packet;
        dispatching = true;
        try {
            if (any(module -> module.onPacketOut(packet))) return null;
            Anchors.packetOut(packet);
            Packet<?> out = Rotations.outbound(packet);
            // Rotations also has the last word on the movement packet (motionPre), so its use-item rotation stays.
            if (out != packet) return out;
            // chat-v4 RotationManager.onPacketSend (LOWEST): use-item packet carries the managed rotation
            return dev.koth.simon.rotation.RotationManager.INSTANCE.onPacketSend(out);
        } finally { dispatching = false; }
    }
    public static void join() { dev.koth.simon.rotation.RotationManager.INSTANCE.reset(); Targets.join(); Rotations.joined(); Hotbar.reset(); if (host != null) { sync(); each(PortModule::onJoin); } }

    private static long lastFrame, frameDelta;
    /** Pvp util.Timer: frame time * 0.005, used to make smoothed aiming frame-rate independent. */
    public static float frameFactor() { return frameDelta * 0.005F; }
    /** Pvp TickEvent24: once per rendered frame. */
    public static void frame() {
        long now = System.currentTimeMillis();
        frameDelta = now - lastFrame;
        lastFrame = now;
        if (frameDelta > 30) frameDelta = 0;
        if (ready()) each(PortModule::onFrame);
    }
    public static void entityStatus(LivingEntity entity, byte status) { if (ready()) each(module -> module.onEntityStatus(entity, status)); }
    public static void key(int key, int action) { if (ready()) each(module -> module.onKey(key, action)); }
    public static void mouse(int button, int action) { if (ready()) each(module -> module.onMouse(button, action)); }
    public static Box boundingBox(Entity entity, Box box) {
        if (boxModules.isEmpty() || !ready()) return box;
        Box result = box;
        for (var module : boxModules) {
            if (!module.active) continue;
            try { result = module.onBoundingBox(entity, result); } catch (Throwable error) { report(module, error); }
        }
        return result;
    }
    /** World render with the current partial tick. */
    public static void renderWorld() { renderWorld(mc.getRenderTickCounter().getTickProgress(true)); }
    public static void renderWorld(float tickDelta) { if (ready()) each(module -> module.onRenderWorld(tickDelta)); }
    public static void renderHud(DrawContext context, float tickDelta) { if (ready()) each(module -> module.onRenderHud(context, tickDelta)); }

}
