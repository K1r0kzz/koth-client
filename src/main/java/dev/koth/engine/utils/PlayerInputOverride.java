/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.entity.ClientThreadUtils;
import dev.koth.engine.entity.FloorMathUtilsBlock;
import dev.koth.engine.mixins.AccessorInput;
import dev.koth.engine.render.CodeCategoryUtils;
import dev.koth.engine.utils.ConnectionTimeUtils;
import dev.koth.engine.utils.KeyInputSimulation;
import dev.koth.engine.world.MathClampUtils;
import java.lang.ref.WeakReference;
import java.lang.runtime.SwitchBootstraps;
import java.util.Objects;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;

public final class PlayerInputOverride {
    private static final int[] ZERO_DIRECTION = new int[]{0, 0};
    private static boolean rotationOverrideActive;
    private static final KeyInputSimulation.Dwell INPUT_DWELL;
    private static final KeyInputSimulation.SprintGuard SPRINT_GUARD;
    private static boolean inputAppliedThisTick;
    private static final TeleportFreeze TELEPORT_FREEZE;
    private static WeakReference<ClientPlayerEntity> lastPlayerRef;
    private static int[] lastDirection;
    private static Request pendingRequest;
    private static boolean physicalKeysPressed;
    private static long lastInputTick;
    private static KeyInputSimulation.Keys lastAppliedKeys;

    public static void applyInputOverride(AccessorInput accessorInput, ClientPlayerEntity player) {
        block31: {
            boolean var75_u = false;
            boolean var73_u = false;
            boolean var71_u = false;
            inputAppliedThisTick = false;
            rotationOverrideActive = false;
            physicalKeysPressed = false;
            if (accessorInput != null && player != null) {
                PlayerInput playerInput;
                MinecraftClient instance;
                if (lastPlayerRef.get() != player) {
                    INPUT_DWELL.resetToKeys(KeyInputSimulation.Keys.INSTANCE);
                    SPRINT_GUARD.reset();
                    TELEPORT_FREEZE.reset();
                    lastPlayerRef = new WeakReference<ClientPlayerEntity>(player);
                    lastDirection = ZERO_DIRECTION;
                    lastInputTick = Long.MIN_VALUE;
                }
                Request pendingRequest1312 = pendingRequest;
                pendingRequest = null;
                long teleportFreezeLimit = ClientThreadUtils.getTime();
                boolean inputBackwardFlag = TELEPORT_FREEZE.isFrozen(teleportFreezeLimit, ConnectionTimeUtils.getTime(), ConnectionTimeUtils.getTimeTimeMillis());
                if (!(pendingRequest1312 == null || pendingRequest1312.tick() != teleportFreezeLimit || (instance = MinecraftClient.getInstance()) == null || instance.options == null || instance.currentScreen != null || !player.isAlive() || player.hasVehicle() || player.isSpectator() || player.getAbilities().flying || player.isGliding() || (physicalKeysPressed = PlayerInputOverride.isAnyMovementKeyDown(instance.options)) || MathClampUtils.isClampActive() && !MathClampUtils.isClampSettled() || !((playerInput = accessorInput.getPlayerInput()) instanceof PlayerInput))) {
                    PlayerInput playerInput2 = playerInput;
                    try {
                        playerInput2.forward();
                    } catch (Throwable e) {
                        throw new MatchException(e.toString(), e);
                    }
                    playerInput2 = playerInput;
                    try {
                        playerInput2.backward();
                    } catch (Throwable e2) {
                        throw new MatchException(e2.toString(), e2);
                    }
                    playerInput2 = playerInput;
                    try {
                        playerInput2.left();
                    } catch (Throwable e3) {
                        throw new MatchException(e3.toString(), e3);
                    }
                    playerInput2 = playerInput;
                    try {
                        playerInput2.right();
                    } catch (Throwable e4) {
                        throw new MatchException(e4.toString(), e4);
                    }
                    playerInput2 = playerInput;
                    try {
                        var71_u = playerInput2.jump();
                    } catch (Throwable e5) {
                        throw new MatchException(e5.toString(), e5);
                    }
                    boolean var71_u2 = var71_u;
                    playerInput2 = playerInput;
                    try {
                        var73_u = playerInput2.sneak();
                    } catch (Throwable e6) {
                        throw new MatchException(e6.toString(), e6);
                    }
                    boolean var73_u2 = var73_u;
                    playerInput2 = playerInput;
                    try {
                        var75_u = playerInput2.sprint();
                    } catch (Throwable e7) {
                        throw new MatchException(e7.toString(), e7);
                    }
                    boolean var75_u2 = var75_u;
                    Intent intent = pendingRequest1312.intent();
                    if (intent instanceof Intent) {
                        int[] nArray;
                        boolean floorMin;
                        boolean inputBackwardFlag5;
                        float degrees;
                        boolean inputBackwardFlag3;
                        boolean bl;
                        Tri tri;
                        double d;
                        boolean inputBackwardFlag2;
                        boolean bl2;
                        Intent intent2 = intent;
                        try {
                            boolean bl3;
                            bl2 = bl3 = intent2.move();
                            if (!true) break block31;
                            inputBackwardFlag2 = bl3;
                        } catch (Throwable throwable) {
                            throw new MatchException(throwable.toString(), throwable);
                        }
                        double d2 = d = intent2.dirX();
                        if (!true) break block31;
                        double inputBackwardValue = d;
                        d2 = d = intent2.dirZ();
                        if (!true) break block31;
                        double inputBackwardValue2 = d;
                        Tri tri2 = tri = intent2.jump();
                        Tri tri22 = tri = intent2.sneak();
                        Tri tri3 = tri = intent2.sprint();
                        bl2 = bl = intent2.urgent();
                        if (!true) break block31;
                        boolean forwardFlag = inputBackwardFlag3 = bl;
                        boolean clampSettled = MathClampUtils.isClampSettled();
                        float f = degrees = clampSettled ? MathClampUtils.getYaw() : player.getYaw();
                        if (lastInputTick != teleportFreezeLimit - 1L) {
                            INPUT_DWELL.syncChangedKeys(PlayerInputOverride.fromPlayerInput(player.getLastPlayerInput()));
                        }
                        boolean bl4 = inputBackwardFlag5 = (floorMin = FloorMathUtilsBlock.canFloorMin(player)) || inputBackwardFlag;
                        if (!inputBackwardFlag5 && inputBackwardFlag2) {
                            nArray = KeyInputSimulation.chooseKeyDirection(inputBackwardValue, inputBackwardValue2, degrees, lastDirection);
                        } else {
                            int[] nArray2 = new int[2];
                            nArray2[0] = 0;
                            nArray = nArray2;
                            nArray2[1] = 0;
                        }
                        int[] values3 = nArray;
                        lastDirection = values3;
                        boolean inputBackwardFlag6 = inputBackwardFlag || player.isOnGround() && (FloorMathUtilsBlock.canFloorMinForClientPlayerEntity(player) || floorMin);
                        KeyInputSimulation.Keys keys = new KeyInputSimulation.Keys(values3[1] > 0, values3[1] < 0, values3[0] > 0, values3[0] < 0, PlayerInputOverride.resolveTriState(tri2, var71_u2) && !inputBackwardFlag6, PlayerInputOverride.resolveTriState(tri22, var73_u2), PlayerInputOverride.resolveTriState(tri3, var75_u2) && !inputBackwardFlag5);
                        KeyInputSimulation.Keys guardedKeys = SPRINT_GUARD.computeGuardedKeys(INPUT_DWELL, teleportFreezeLimit, keys, forwardFlag, tri3 == Tri.OFF, player.isSprinting() && !player.isSwimming(), PlayerInputOverride.isMovingForward(player.getLastPlayerInput()), PlayerInputOverride.getSprintWindow(instance.options));
                        if (inputBackwardFlag6 && PlayerInputOverride.isJumpKeySet(guardedKeys)) {
                            guardedKeys = PlayerInputOverride.withoutJump(guardedKeys);
                            INPUT_DWELL.syncChangedKeys(guardedKeys);
                        }
                        if (inputBackwardFlag5 && PlayerInputOverride.hasMovementOrSprintKey(guardedKeys)) {
                            guardedKeys = PlayerInputOverride.keepOnlyJumpAndSneak(guardedKeys);
                            INPUT_DWELL.syncChangedKeys(guardedKeys);
                        }
                        accessorInput.setPlayerInput(PlayerInputOverride.toPlayerInput(guardedKeys));
                        float[] forwardBack = KeyInputSimulation.getMovementVector(guardedKeys);
                        accessorInput.setMovementVector(new Vec2f(forwardBack[0], forwardBack[1]));
                        lastAppliedKeys = guardedKeys;
                        inputAppliedThisTick = true;
                        rotationOverrideActive = clampSettled;
                        lastInputTick = teleportFreezeLimit;
                    }
                }
            }
        }
    }

    static KeyInputSimulation.Keys keepOnlyJumpAndSneak(KeyInputSimulation.Keys guardedKeys) {
        boolean var30_u = false;
        boolean var28_u = false;
        if (guardedKeys instanceof KeyInputSimulation.Keys) {
            KeyInputSimulation.Keys guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.forward();
            } catch (Throwable e) {
                throw new MatchException(e.toString(), e);
            }
            guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.back();
            } catch (Throwable e2) {
                throw new MatchException(e2.toString(), e2);
            }
            guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.left();
            } catch (Throwable e3) {
                throw new MatchException(e3.toString(), e3);
            }
            guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.right();
            } catch (Throwable e4) {
                throw new MatchException(e4.toString(), e4);
            }
            guardedKeys3 = guardedKeys;
            try {
                var28_u = guardedKeys3.jump();
            } catch (Throwable e5) {
                throw new MatchException(e5.toString(), e5);
            }
            boolean var28_u2 = var28_u;
            guardedKeys3 = guardedKeys;
            try {
                var30_u = guardedKeys3.sneak();
            } catch (Throwable e6) {
                throw new MatchException(e6.toString(), e6);
            }
            boolean var30_u2 = var30_u;
            guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.sprint();
            } catch (Throwable e7) {
                throw new MatchException(e7.toString(), e7);
            }
            return new KeyInputSimulation.Keys(false, false, false, false, var28_u2, var30_u2, false);
        }
        return KeyInputSimulation.Keys.INSTANCE;
    }

    public static boolean isRotationOverrideActive() {
        return rotationOverrideActive;
    }

    public static void cancelRequestFrom(Object obj) {
        Request pendingRequest1312 = pendingRequest;
        if (obj != null && pendingRequest1312 != null && pendingRequest1312.owner() == obj) {
            pendingRequest = null;
        }
    }

    private static boolean isMovingForward(PlayerInput playerInput) {
        return playerInput != null && playerInput.forward() && !playerInput.backward();
    }

    static boolean hasMovementOrSprintKey(KeyInputSimulation.Keys guardedKeys) {
        boolean var34_u = false;
        boolean var30_u = false;
        boolean var28_u = false;
        boolean var26_u = false;
        boolean var24_u = false;
        if (guardedKeys instanceof KeyInputSimulation.Keys) {
            KeyInputSimulation.Keys guardedKeys3 = guardedKeys;
            try {
                var24_u = guardedKeys3.forward();
            } catch (Throwable e) {
                throw new MatchException(e.toString(), e);
            }
            boolean var24_u2 = var24_u;
            guardedKeys3 = guardedKeys;
            try {
                var26_u = guardedKeys3.back();
            } catch (Throwable e2) {
                throw new MatchException(e2.toString(), e2);
            }
            boolean var26_u2 = var26_u;
            guardedKeys3 = guardedKeys;
            try {
                var28_u = guardedKeys3.left();
            } catch (Throwable e3) {
                throw new MatchException(e3.toString(), e3);
            }
            boolean var28_u2 = var28_u;
            guardedKeys3 = guardedKeys;
            try {
                var30_u = guardedKeys3.right();
            } catch (Throwable e4) {
                throw new MatchException(e4.toString(), e4);
            }
            boolean var30_u2 = var30_u;
            guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.jump();
            } catch (Throwable e5) {
                throw new MatchException(e5.toString(), e5);
            }
            guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.sneak();
            } catch (Throwable e6) {
                throw new MatchException(e6.toString(), e6);
            }
            guardedKeys3 = guardedKeys;
            try {
                var34_u = guardedKeys3.sprint();
            } catch (Throwable e7) {
                throw new MatchException(e7.toString(), e7);
            }
            boolean var34_u2 = var34_u;
            if (var24_u2 || var26_u2 || var28_u2 || var30_u2 || var34_u2) {
                return true;
            }
        }
        return false;
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
   private static PlayerInput toPlayerInput(KeyInputSimulation.Keys guardedKeys) {
      Objects.requireNonNull(guardedKeys);
      return new PlayerInput(guardedKeys.forward(), guardedKeys.back(), guardedKeys.left(), guardedKeys.right(), guardedKeys.jump(),
         guardedKeys.sneak(), guardedKeys.sprint() && guardedKeys.forward() && !guardedKeys.back());
   }

    public static boolean arePhysicalKeysPressed() {
        return physicalKeysPressed;
    }

    private static boolean resolveTriState(Tri tri, boolean inputPlayerFlag) {
        if (tri == Tri.ON) {
            return true;
        }
        return tri == Tri.OFF ? false : inputPlayerFlag;
    }

    public static void updateFlagTick() {
        Request pendingRequest1312 = pendingRequest;
        if (pendingRequest1312 != null && pendingRequest1312.tick() != ClientThreadUtils.getTime()) {
            pendingRequest = null;
        }
        inputAppliedThisTick = false;
        rotationOverrideActive = false;
    }

    public static void submitRequest(Object obj, Intent intent, int prioTickLimit) {
        if (obj != null && intent != null) {
            long prioTickValue = ClientThreadUtils.getTime();
            Request pendingRequest1312 = pendingRequest;
            if (pendingRequest1312 == null || pendingRequest1312.tick() != prioTickValue || prioTickLimit > pendingRequest1312.prio()) {
                pendingRequest = new Request(obj, intent, prioTickLimit, prioTickValue);
            }
        }
    }

    private PlayerInputOverride() {
    }

    public static KeyInputSimulation.Keys getLastAppliedKeys() {
        return lastAppliedKeys;
    }

   public static void resetState() {
      pendingRequest = null;
      INPUT_DWELL.resetToKeys(KeyInputSimulation.Keys.INSTANCE);
      SPRINT_GUARD.reset();
      TELEPORT_FREEZE.reset();
      lastPlayerRef = new WeakReference<>(null);
      lastDirection = ZERO_DIRECTION;
      lastInputTick = Long.MIN_VALUE;
      inputAppliedThisTick = false;
      rotationOverrideActive = false;
      physicalKeysPressed = false;
      lastAppliedKeys = KeyInputSimulation.Keys.INSTANCE;
   }

    public static boolean wasInputAppliedThisTick() {
        return inputAppliedThisTick;
    }

    private static boolean isAnyMovementKeyDown(GameOptions gameOptions) {
        return CodeCategoryUtils.isKeyPressed(gameOptions.forwardKey) || CodeCategoryUtils.isKeyPressed(gameOptions.backKey) || CodeCategoryUtils.isKeyPressed(gameOptions.leftKey) || CodeCategoryUtils.isKeyPressed(gameOptions.rightKey) || CodeCategoryUtils.isKeyPressed(gameOptions.jumpKey) || CodeCategoryUtils.isKeyPressed(gameOptions.sneakKey);
    }

    static boolean isJumpKeySet(KeyInputSimulation.Keys guardedKeys) {
        boolean var28_u = false;
        if (guardedKeys instanceof KeyInputSimulation.Keys) {
            KeyInputSimulation.Keys guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.forward();
            } catch (Throwable e) {
                throw new MatchException(e.toString(), e);
            }
            guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.back();
            } catch (Throwable e2) {
                throw new MatchException(e2.toString(), e2);
            }
            guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.left();
            } catch (Throwable e3) {
                throw new MatchException(e3.toString(), e3);
            }
            guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.right();
            } catch (Throwable e4) {
                throw new MatchException(e4.toString(), e4);
            }
            guardedKeys3 = guardedKeys;
            try {
                var28_u = guardedKeys3.jump();
            } catch (Throwable e5) {
                throw new MatchException(e5.toString(), e5);
            }
            boolean var28_u2 = var28_u;
            guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.sneak();
            } catch (Throwable e6) {
                throw new MatchException(e6.toString(), e6);
            }
            guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.sprint();
            } catch (Throwable e7) {
                throw new MatchException(e7.toString(), e7);
            }
            if (var28_u2) {
                return true;
            }
        }
        return false;
    }

    static KeyInputSimulation.Keys withoutJump(KeyInputSimulation.Keys guardedKeys) {
        boolean var35_u = false;
        boolean var33_u = false;
        boolean var30_u = false;
        boolean var28_u = false;
        boolean var26_u = false;
        boolean var24_u = false;
        if (guardedKeys instanceof KeyInputSimulation.Keys) {
            KeyInputSimulation.Keys guardedKeys3 = guardedKeys;
            try {
                var24_u = guardedKeys3.forward();
            } catch (Throwable e) {
                throw new MatchException(e.toString(), e);
            }
            boolean var24_u2 = var24_u;
            guardedKeys3 = guardedKeys;
            try {
                var26_u = guardedKeys3.back();
            } catch (Throwable e2) {
                throw new MatchException(e2.toString(), e2);
            }
            boolean var26_u2 = var26_u;
            guardedKeys3 = guardedKeys;
            try {
                var28_u = guardedKeys3.left();
            } catch (Throwable e3) {
                throw new MatchException(e3.toString(), e3);
            }
            boolean var28_u2 = var28_u;
            guardedKeys3 = guardedKeys;
            try {
                var30_u = guardedKeys3.right();
            } catch (Throwable e4) {
                throw new MatchException(e4.toString(), e4);
            }
            boolean var30_u2 = var30_u;
            guardedKeys3 = guardedKeys;
            try {
                guardedKeys3.jump();
            } catch (Throwable e5) {
                throw new MatchException(e5.toString(), e5);
            }
            guardedKeys3 = guardedKeys;
            try {
                var33_u = guardedKeys3.sneak();
            } catch (Throwable e6) {
                throw new MatchException(e6.toString(), e6);
            }
            boolean var33_u2 = var33_u;
            guardedKeys3 = guardedKeys;
            try {
                var35_u = guardedKeys3.sprint();
            } catch (Throwable e7) {
                throw new MatchException(e7.toString(), e7);
            }
            boolean var35_u2 = var35_u;
            return new KeyInputSimulation.Keys(var24_u2, var26_u2, var28_u2, var30_u2, false, var33_u2, var35_u2);
        }
        return KeyInputSimulation.Keys.INSTANCE;
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    private static KeyInputSimulation.Keys fromPlayerInput(PlayerInput playerInput) {
        boolean backwardForwardFlag6;
        boolean backwardForwardFlag5;
        boolean backwardForwardFlag4;
        boolean backwardForwardFlag3;
        boolean backwardForwardFlag2;
        boolean backwardForwardFlag;
        boolean bl;
        KeyInputSimulation.Keys keys;
        if (!(playerInput instanceof PlayerInput)) {
            keys = KeyInputSimulation.Keys.INSTANCE;
            return keys;
        }
        PlayerInput playerInput2 = playerInput;
        try {
            boolean bl2 = bl = playerInput2.forward();
            backwardForwardFlag = bl;
            bl2 = bl = playerInput2.backward();
            backwardForwardFlag2 = bl;
            bl2 = bl = playerInput2.left();
            backwardForwardFlag3 = bl;
            bl2 = bl = playerInput2.right();
            backwardForwardFlag4 = bl;
            bl2 = bl = playerInput2.jump();
            backwardForwardFlag5 = bl;
            bl2 = bl = playerInput2.sneak();
            backwardForwardFlag6 = bl;
            bl2 = bl = playerInput2.sprint();
        } catch (Throwable throwable) {
            throw new MatchException(throwable.toString(), throwable);
        }
        boolean backwardForwardFlag7 = bl;
        keys = new KeyInputSimulation.Keys(backwardForwardFlag, backwardForwardFlag2, backwardForwardFlag3, backwardForwardFlag4, backwardForwardFlag5, backwardForwardFlag6, backwardForwardFlag7);
        return keys;
    }

    private static int getSprintWindow(GameOptions gameOptions) {
        SimpleOption sprintWindow = gameOptions.getSprintWindow();
        Integer integer = sprintWindow != null ? (Integer)sprintWindow.getValue() : null;
        return integer != null ? Math.max(0, integer) : 7;
    }

    static {
        INPUT_DWELL = new KeyInputSimulation.Dwell(new Random());
        SPRINT_GUARD = new KeyInputSimulation.SprintGuard();
        TELEPORT_FREEZE = new TeleportFreeze();
        lastPlayerRef = new WeakReference<>(null);
        lastDirection = ZERO_DIRECTION;
        lastInputTick = Long.MIN_VALUE;
        lastAppliedKeys = KeyInputSimulation.Keys.INSTANCE;
    }

    static final class TeleportFreeze {
        private long freezeStartMs = Long.MIN_VALUE;
        private long lastSeenTime = -1L;

        boolean isFrozen(long teleportFreezeLimit, long time, long teleportFreezeLimit2) {
            if (time < 0L) {
                return false;
            }
            if (time != this.lastSeenTime) {
                this.lastSeenTime = time;
                this.freezeStartMs = teleportFreezeLimit2 - time <= 1000L ? teleportFreezeLimit : Long.MIN_VALUE;
            }
            boolean teleportFreezeFlag = this.freezeStartMs != Long.MIN_VALUE && teleportFreezeLimit >= this.freezeStartMs && teleportFreezeLimit - this.freezeStartMs < 2L;
            boolean teleportFreezeFlag2 = teleportFreezeLimit2 >= time && teleportFreezeLimit2 - time < 120L;
            return teleportFreezeFlag || teleportFreezeFlag2;
        }

        TeleportFreeze() {
        }

        void reset() {
            this.lastSeenTime = -1L;
            this.freezeStartMs = Long.MIN_VALUE;
        }
    }

    private record Request(Object owner, Intent intent, int prio, long tick) {
    }

    public record Intent(boolean move, double dirX, double dirZ, Tri jump, Tri sneak, Tri sprint, boolean urgent) {
        public static Intent moveToward(double sprint, double dirX, boolean dirZ) {
            return new Intent(true, sprint, dirX, Tri.OFF, Tri.OFF, dirZ ? Tri.ON : Tri.OFF, false);
        }

        public Intent withJump(Tri t) {
            return new Intent(this.move, this.dirX, this.dirZ, t, this.sneak, this.sprint, this.urgent);
        }

        public Intent withSneak(Tri t) {
            return new Intent(this.move, this.dirX, this.dirZ, this.jump, t, this.sprint, this.urgent);
        }

        public static Intent idle() {
            return new Intent(false, 0.0, 0.0, Tri.OFF, Tri.OFF, Tri.OFF, false);
        }

        public Intent asUrgent() {
            return new Intent(this.move, this.dirX, this.dirZ, this.jump, this.sneak, this.sprint, true);
        }

        public Intent withoutMovement() {
            return new Intent(false, 0.0, 0.0, this.jump, Tri.OFF, this.sprint, false);
        }

        public Intent withSprint(Tri t) {
            return new Intent(this.move, this.dirX, this.dirZ, this.jump, this.sneak, t, this.urgent);
        }
    }

    public static enum Tri {
        PASS,
        ON,
        OFF;

    }
}

