package dev.koth.module.combat;

import com.google.gson.JsonPrimitive;
import dev.koth.engine.categories.combat.AutoHitCrystalV2;
import dev.koth.engine.utils.DirExtractionUtils;
import dev.koth.mixin.ItemUseCooldownAccessor;
import dev.koth.module.KothRuntimeModules;
import dev.koth.module.mace.EngineRotations;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Window;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import dev.koth.combatengine.client.modules.impl.utility.PearlCatch;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * Input side of Auto Hit Crystal V2: reads its key at the start of the tick and gives the sequence what a vanilla click has.
 * The engine reads every module key at the end of a tick, so the sequence started a tick later than a hotbar key pressed at
 * the same moment, and a tap shorter than a tick was lost. A press is stored in the engine's own key state, so its end of
 * tick check does not see it as a second one.
 */
public final class HitCrystalBind {
    private static final Logger LOG = LoggerFactory.getLogger("KOTH Hit Crystal");
    private static final String NAME = "Auto Hit Crystal V2";
    /** The engine numbers mouse buttons from here: 1001 is the right button. */
    private static final int MOUSE = 1000, RIGHT_MOUSE = 1001;

    private static boolean failed, tapped;
    /** While Held: the key is down now, a press that came while the sequence was running, and a round it still owes. */
    private static boolean down, pressedAgain, owed;
    /** Autotest only: as if the key was held. */
    public static boolean testDown;
    private static boolean betweenTicks, waiting;
    private static final StringBuilder steps = new StringBuilder();
    private static long pressNanos;
    private static BlockPos loggedBase;
    private static final long SHOW_PASSED_NANOS = 120_000_000L;
    private static int passedSlot = -1, passedTo = -1;
    private static long passedUntil;
    private static int passedFrames;
    private static int boundKey = -1;
    private static Object module;
    private static Map<Object, Boolean> keyDown;
    private static Object crystalMode, silentSetting, fastSetting;
    private static Method modeOption, setEnabled, silentOn;
    private static float aimYaw, aimPitch;
    private static int aimedAge = Integer.MIN_VALUE;
    private static Method pressed, bindKey, enabled, toggle, needsConfirm, confirmed;

    private HitCrystalBind() {}

    /** Every key press, so a tap that starts and ends between two ticks still counts, as it does for vanilla keys. */
    public static void key(int key, int action) {
        if (action == GLFW.GLFW_PRESS && key >= 0 && key == boundKey && MinecraftClient.getInstance().currentScreen == null) {
            tapped = true;
            if (fastPlace()) pressNow();
        }
    }

    /**
     * Fast Place: the sequence starts inside the key event, up to a tick before the next tick would read the key. The server
     * gets the same packets in the same order as from a click at the start of that tick.
     */
    private static void pressNow() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (module == null || failed || client.player == null || client.world == null || !client.isOnThread() || client.isPaused()
            || DirExtractionUtils.isFlag()) return;
        tickHead();
        runNow();
    }

    /** The sequence waits for a block under the crosshair: look every frame, not every tick. */
    public static void frame() {
        if (waiting && !failed && fastPlace() && canClick() && !DirExtractionUtils.isFlag()) runNow();
    }

    public static void waiting(boolean value) {
        waiting = value;
    }

    /** One log line per press, with the milliseconds since the key of every step, to see where the time goes. */
    public static void mark(String step) {
        if (pressNanos != 0) steps.append(", ").append(step).append(" +").append((System.nanoTime() - pressNanos) / 1_000_000).append(" ms");
    }

    public static void placed(BlockPos base) {
        loggedBase = base;
        mark("obsidian");
    }

    private static void startLog() {
        endLog();
        pressNanos = System.nanoTime();
    }

    private static void endLog() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (pressNanos != 0 && client.world != null && client.player != null) {
            var entry = client.getNetworkHandler() == null ? null : client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            LOG.info("Hit crystal{}; obsidian slot drawn in {} frames, ping {}, block now {}", steps.isEmpty() ? ": nothing placed" : steps, passedFrames, entry == null ? -1 : entry.getLatency(),
                loggedBase == null ? "-" : client.world.getBlockState(loggedBase).getBlock());
        }
        pressNanos = 0;
        loggedBase = null;
        passedFrames = 0;
        steps.setLength(0);
    }

    private static void runNow() {
        if (!(module instanceof AutoHitCrystalV2 sequence) || !sequence.isEnabled()) return;
        betweenTicks = true;
        try {
            sequence.onMovementEvent(true);
        } finally {
            betweenTicks = false;
        }
    }

    /** True while the sequence runs from the key event. The silent aim waits for the tick, which sends it. */
    public static boolean betweenTicks() {
        return betweenTicks;
    }

    /** Obsidian and crystal in the same tick, from the moment of the press. */
    public static boolean fastPlace() {
        try {
            return fastSetting != null && (boolean) silentOn.invoke(fastSetting);
        } catch (ReflectiveOperationException error) {
            return false;
        }
    }

    /** The hotbar went through a slot too fast for any frame to show it: draw it there for a moment. Only the drawing waits. */
    public static void passedThrough(int slot) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        passedSlot = slot;
        passedTo = client.player.getInventory().getSelectedSlot();
        passedUntil = System.nanoTime() + SHOW_PASSED_NANOS;
    }

    /** The slot every hotbar draws as selected. */
    public static int shownSlot(int selected) {
        if (passedSlot < 0 || selected != passedTo || System.nanoTime() - passedUntil >= 0) return selected;
        passedFrames++;
        return passedSlot;
    }

    public static void mouse(int button, int action) {
        key(MOUSE + button, action);
    }

    public static void tickHead() {
        boolean tap = tapped;
        tapped = false;
        if (pressNanos != 0 && System.nanoTime() - pressNanos > 2_000_000_000L) endLog();
        if (failed) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.currentScreen != null) {
            down = false;
            return;
        }
        try {
            if (module == null && !connect()) return;
            boundKey = (int) bindKey.invoke(module);
            boolean real = boundKey >= 0 && (boolean) pressed.invoke(null, client.getWindow(), boundKey);
            down = real || testDown;
            if (boundKey < 0) return;
            if (!tap && (keyDown.getOrDefault(module, false) || !real)) return;
            if (PearlCatch.takesKey(boundKey)) {
                // Stored as seen, so the engine's own check at the end of the tick does not start the sequence either.
                keyDown.put(module, true);
                return;
            }
            if (whileHeld() && (boolean) enabled.invoke(module)) {
                // A second press means "again", not "stop": tapping fast must not cancel the crystal on its way.
                keyDown.put(module, true);
                pressedAgain = true;
                return;
            }
            pressedAgain = owed = false;
            startLog();
            // The engine opens a warning first for some modules: leave that to it.
            if (!(boolean) enabled.invoke(module) && (boolean) needsConfirm.invoke(null, module) && !(boolean) confirmed.invoke(null, module)) return;
            keyDown.put(module, true);
            toggle.invoke(module);
        } catch (ReflectiveOperationException error) {
            failed = true;
            LOG.warn("Auto Hit Crystal V2 key stays on the engine's own timing", error);
        }
    }

    /**
     * Switches a waiting sequence off. While it is on (up to five seconds without a block under the crosshair) every item
     * use is cancelled, so a pearl catch could throw nothing.
     */
    public static void giveWay() {
        if (module instanceof AutoHitCrystalV2 sequence && sequence.isEnabled()) sequence.setEnabled(false);
    }

    /** Vanilla looks again at what is under the crosshair right before a click; the sequence used the last frame's answer. */
    public static void refreshAim() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.world != null && client.currentScreen == null) client.gameRenderer.updateCrosshairTarget(1.0F);
    }

    /** An entity under the crosshair. Not with the module on the right button: waiting there would eat the normal click. */
    public static boolean entityInTheWay() {
        return boundKey != RIGHT_MOUSE && entityUnderCrosshair();
    }

    public static boolean entityUnderCrosshair() {
        return MinecraftClient.getInstance().crosshairTarget instanceof EntityHitResult;
    }

    /** Bedrock holds a crystal as it is: no obsidian needed. */
    public static boolean onBedrock() {
        MinecraftClient client = MinecraftClient.getInstance();
        BlockHitResult hit = aimedBlock();
        return hit != null && client.world != null && client.world.getBlockState(hit.getBlockPos()).isOf(Blocks.BEDROCK);
    }

    /** The engine only checks Sword Only in the step that bedrock skips. */
    public static boolean swordAllows() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player != null && (client.player.getMainHandStack().isIn(ItemTags.SWORDS)
            || !KothRuntimeModules.settingValue(NAME, "Sword Only", new JsonPrimitive(false)).getAsBoolean());
    }

    /** Called from the module's constructor: the engine has these two settings but never showed them. */
    public static void attach(Object hitCrystal) {
        try {
            ClassLoader loader = hitCrystal.getClass().getClassLoader();
            Class<?> type = Class.forName("dev.koth.engine.core.Module", true, loader);
            Method add = type.getMethod("addSetting", Class.forName("dev.koth.engine.config.ConfigSetting", true, loader));
            for (String name : new String[] {"crystal", "crystalDelay"}) {
                Field field = hitCrystal.getClass().getDeclaredField(name);
                field.setAccessible(true);
                Object setting = field.get(hitCrystal);
                add.invoke(hitCrystal, setting);
                if (name.equals("crystal")) {
                    modeOption = setting.getClass().getMethod("getCurrentOption");
                    setEnabled = type.getMethod("setEnabled", boolean.class);
                    crystalMode = setting;
                }
            }
            Class<?> booleanType = Class.forName("dev.koth.engine.config.BooleanSetting", true, loader);
            silentOn = booleanType.getMethod("isEnabled");
            silentSetting = booleanType.getConstructor(String.class, String.class, boolean.class)
                .newInstance("Silent Rotations", "Aim at the crystal without moving your camera when it is not under your crosshair.", true);
            add.invoke(hitCrystal, silentSetting);
            fastSetting = booleanType.getConstructor(String.class, String.class, boolean.class)
                .newInstance("Fast Place", "Obsidian and crystal go down the moment you press the key, both in one tick. Off: one click per tick, like vanilla.", true);
            add.invoke(hitCrystal, fastSetting);
        } catch (ReflectiveOperationException | RuntimeException error) {
            LOG.warn("Auto Hit Crystal V2 only swaps to the crystal", error);
        }
    }

    /** Crystal is not None: place and break it too. */
    public static boolean usesCrystal() {
        try {
            return crystalMode != null && !"None".equals(modeOption.invoke(crystalMode));
        } catch (ReflectiveOperationException error) {
            return false;
        }
    }

    public static boolean whileHeld() {
        try {
            return crystalMode != null && "While Held".equals(modeOption.invoke(crystalMode));
        } catch (ReflectiveOperationException error) {
            return false;
        }
    }

    /** While Held, with the key down. */
    public static boolean held() {
        return down && whileHeld();
    }

    /** After a hit: another crystal, because the key is down or was pressed again. */
    public static boolean repeats() {
        return down || owed;
    }

    /** A press that came while the sequence was running (once). */
    public static boolean takePress() {
        boolean taken = pressedAgain;
        pressedAgain = false;
        return taken;
    }

    public static void owe(boolean round) {
        owed = round;
    }

    /**
     * The crystal was hit: it leaves this client now, not when the server's answer comes back, so the next one can be placed
     * on the following tick at any ping. Not under Weakness, where the hit may do nothing.
     */
    public static void hit(EndCrystalEntity crystal) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || crystal.isRemoved() || !breaks()) return;
        client.world.removeEntity(crystal.getId(), Entity.RemovalReason.KILLED);
    }

    public static boolean breaks() {
        return !MinecraftClient.getInstance().player.hasStatusEffect(StatusEffects.WEAKNESS);
    }

    /** How long a placed crystal may take to show up before it counts as refused or already blown up: the ping and some ticks. */
    public static long patience() {
        MinecraftClient client = MinecraftClient.getInstance();
        var entry = client.getNetworkHandler() == null || client.player == null ? null : client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
        return Math.clamp((entry == null ? 0 : entry.getLatency()) + 150L, 200L, 600L);
    }

    /** The block under the crosshair can hold a crystal as it is. */
    public static BlockPos aimedBase() {
        MinecraftClient client = MinecraftClient.getInstance();
        BlockHitResult hit = aimedBlock();
        if (hit == null || client.world == null) return null;
        var state = client.world.getBlockState(hit.getBlockPos());
        return state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK) ? hit.getBlockPos().toImmutable() : null;
    }

    public static void stop(Object hitCrystal) {
        try {
            setEnabled.invoke(hitCrystal, false);
        } catch (ReflectiveOperationException error) {
            LOG.warn("Could not stop Auto Hit Crystal V2", error);
        }
    }

    public static BlockHitResult aimedBlock() {
        return MinecraftClient.getInstance().crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    /** Vanilla's own rule for the crystal item. A click that cannot place would only be sent again every tick. */
    public static boolean crystalFits(BlockPos base) {
        MinecraftClient client = MinecraftClient.getInstance();
        BlockHitResult hit = aimedBlock();
        if (client.world == null || hit == null || base != null && !base.equals(hit.getBlockPos())) return false;
        BlockPos above = hit.getBlockPos().up();
        return client.world.isAir(above) && client.world.getOtherEntities(null,
            new Box(above.getX(), above.getY(), above.getZ(), above.getX() + 1, above.getY() + 2, above.getZ() + 1)).isEmpty();
    }

    /** The crystal standing on the block, once the server has sent it. */
    public static EndCrystalEntity crystalOn(BlockPos base) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || base == null) return null;
        for (EndCrystalEntity crystal : client.world.getEntitiesByClass(EndCrystalEntity.class, new Box(base.up()), EndCrystalEntity::isAlive))
            if (crystal.getBlockPos().equals(base.up())) return crystal;
        return null;
    }

    /**
     * Turns the rotation the server sees to the crystal on the block (the combat engine's Silent Aim, sent with this tick's
     * normal movement packet), as little as it takes: the yaw stays yours and only the pitch moves, if that is enough.
     * Runs from the tick of the placing click, so the rotation is there before the crystal is.
     */
    public static void aimAt(BlockPos base) {
        MinecraftClient client = MinecraftClient.getInstance();
        try {
            if (client.player == null || base == null || silentSetting == null || !(boolean) silentOn.invoke(silentSetting)) return;
        } catch (ReflectiveOperationException error) {
            return;
        }
        // The edges are left out: you move between this tick and the hit.
        Box box = crystalBox(base).contract(0.2);
        float yaw = client.player.getYaw(), pitch = client.player.getPitch();
        if (hits(box, yaw, pitch)) return;
        for (float turn = 1; turn <= 90; turn++) {
            for (float side : new float[] {-turn, turn}) {
                if (Math.abs(pitch + side) <= 90 && hits(box, yaw, pitch + side)) {
                    aim(yaw, pitch + side);
                    return;
                }
            }
        }
        Vec3d to = box.getCenter().subtract(client.player.getEyePos());
        float centerYaw = yaw + MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - yaw);
        float centerPitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalLength()));
        if (hits(box, centerYaw, centerPitch)) aim(centerYaw, centerPitch);
    }

    private static void aim(float yaw, float pitch) {
        if (!EngineRotations.aim(yaw, pitch)) return;
        aimYaw = yaw;
        aimPitch = pitch;
        aimedAge = MinecraftClient.getInstance().player.age;
    }

    /** The rotation sent with the last movement packet points at the crystal, in reach and with nothing in between. */
    public static boolean aimedAt(EndCrystalEntity crystal) {
        MinecraftClient client = MinecraftClient.getInstance();
        return aimedAge == client.player.age - 1 && hits(crystal.getBoundingBox().contract(0.05), aimYaw, aimPitch);
    }

    static Box crystalBox(BlockPos base) {
        return EntityType.END_CRYSTAL.getDimensions().getBoxAt(Vec3d.ofBottomCenter(base.up()));
    }

    private static boolean hits(Box box, float yaw, float pitch) {
        MinecraftClient client = MinecraftClient.getInstance();
        Vec3d eye = client.player.getEyePos();
        Vec3d end = eye.add(Vec3d.fromPolar(pitch, yaw).multiply(client.player.getEntityInteractionRange()));
        Vec3d point = box.contains(eye) ? eye : box.raycast(eye, end).orElse(null);
        return point != null && client.world.raycast(new RaycastContext(eye, point, RaycastContext.ShapeType.OUTLINE,
            RaycastContext.FluidHandling.NONE, client.player)).getType() == HitResult.Type.MISS;
    }

    /** The checks the engine makes before every click, for the clicks made here: crystal on bedrock and the silent hit. */
    public static boolean canClick() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player != null && client.interactionManager != null && client.currentScreen == null && client.isWindowFocused()
            && !client.player.isDead() && !client.player.isUsingItem()
            && (client.player.isOnGround() || !KothRuntimeModules.settingValue(NAME, "Stop In Air", new JsonPrimitive(false)).getAsBoolean());
    }

    public static boolean holdingCrystal() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player != null && client.player.getMainHandStack().isOf(Items.END_CRYSTAL);
    }

    /** The crystal just came to hand: a held use key clicks now, as a fresh click would, not when the last click's wait ends. */
    public static void crystalInHand() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.options.useKey.isPressed()) ((ItemUseCooldownAccessor) client).koth$setItemUseCooldown(0);
    }

    /** The last click was the module's: a held use key goes on at its normal pace instead of adding a click to this tick. */
    public static void finished() {
        ((ItemUseCooldownAccessor) MinecraftClient.getInstance()).koth$setItemUseCooldown(4);
    }

    @SuppressWarnings("unchecked")
    private static boolean connect() throws ReflectiveOperationException {
        Object source = KothRuntimeModules.runtimeSource(NAME);
        if (source == null) return false;
        Class<?> type = Class.forName("dev.koth.engine.core.Module");
        Class<?> engine = Class.forName("dev.koth.engine.KothEngine");
        Class<?> warnings = Class.forName("dev.koth.engine.utils.AutoYourUtils");
        Field keys = engine.getDeclaredField("keyDown");
        keys.setAccessible(true);
        keyDown = (Map<Object, Boolean>) keys.get(null);
        pressed = engine.getDeclaredMethod("isBindPressed", Window.class, int.class);
        pressed.setAccessible(true);
        bindKey = type.getMethod("getBindKey");
        enabled = type.getMethod("isEnabled");
        toggle = type.getMethod("toggle");
        needsConfirm = warnings.getMethod("isContains", type);
        confirmed = warnings.getMethod("isContainsPVP_CRYSTAL_SET", type);
        module = source;
        return true;
    }
}
