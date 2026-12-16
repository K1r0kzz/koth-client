/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import java.util.Arrays;
import java.util.Random;

public final class KeyInputSimulation {
    private static final double DIAGONAL_INPUT_FACTOR = 1.0 / Math.sqrt(2.0);

    private static float getAxisValue(boolean inputForwardFlag, boolean inputForwardFlag2) {
        return inputForwardFlag == inputForwardFlag2 ? 0.0f : (inputForwardFlag ? 1.0f : -1.0f);
    }

    private static boolean isValidDirection(int[] inputForwardValues) {
        if (inputForwardValues != null && inputForwardValues.length >= 2) {
            int inputForwardLimit = inputForwardValues[0];
            int inputForwardLimit2 = inputForwardValues[1];
            return inputForwardLimit >= -1 && inputForwardLimit <= 1 && inputForwardLimit2 >= -1 && inputForwardLimit2 <= 1 && (inputForwardLimit != 0 || inputForwardLimit2 != 0);
        }
        return false;
    }

    private static double scoreDirection(int inputForwardFactor, int i, double inputForwardFactor3, double inputForwardFactor4) {
        double inputForwardFactor5 = inputForwardFactor != 0 && i != 0 ? DIAGONAL_INPUT_FACTOR : 1.0;
        return ((double)inputForwardFactor * inputForwardFactor3 + (double)i * inputForwardFactor4) * inputForwardFactor5;
    }

    public static float[] getMovementVector(Keys keys) {
        float[] fArray;
        float axisValue;
        if (keys == null) {
            return new float[]{0.0f, 0.0f};
        }
        float forwardBackFactor = KeyInputSimulation.getAxisValue(keys.left(), keys.right());
        float distance = (float)Math.sqrt(forwardBackFactor * forwardBackFactor + (axisValue = KeyInputSimulation.getAxisValue(keys.forward(), keys.back())) * axisValue);
        if (distance < 1.0E-4f) {
            float[] fArray2 = new float[2];
            fArray2[0] = 0.0f;
            fArray = fArray2;
            fArray2[1] = 0.0f;
        } else {
            float[] fArray3 = new float[2];
            fArray3[0] = forwardBackFactor / distance;
            fArray = fArray3;
            fArray3[1] = axisValue / distance;
        }
        return fArray;
    }

    public static int[] chooseKeyDirection(double inputForwardFactor, double inputForwardFactor2, float degrees, int[] inputForwardValues) {
        double inputForwardValue;
        double angle = Math.toRadians(degrees);
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        double deltaX = inputForwardFactor * cos + inputForwardFactor2 * sin;
        double hypot = Math.hypot(deltaX, inputForwardValue = -inputForwardFactor * sin + inputForwardFactor2 * cos);
        if (hypot >= 1.0E-6 && !Double.isInfinite(hypot)) {
            int[] nArray;
            double inputForwardValue3 = deltaX / hypot;
            double inputForwardValue4 = inputForwardValue / hypot;
            int inputForwardValue5 = 0;
            int inputForwardValue6 = 0;
            double maxValue7 = -1.7976931348623157E308;
            for (int i = -1; i <= 1; ++i) {
                for (int j = -1; j <= 1; ++j) {
                    double inputForwardLimit;
                    if (i == 0 && j == 0 || !((inputForwardLimit = KeyInputSimulation.scoreDirection(j, i, inputForwardValue3, inputForwardValue4)) > maxValue7)) continue;
                    maxValue7 = inputForwardLimit;
                    inputForwardValue5 = j;
                    inputForwardValue6 = i;
                }
            }
            if (KeyInputSimulation.isValidDirection(inputForwardValues) && KeyInputSimulation.scoreDirection(inputForwardValues[0], inputForwardValues[1], inputForwardValue3, inputForwardValue4) >= maxValue7 - 0.05) {
                int[] nArray2 = new int[2];
                nArray2[0] = inputForwardValues[0];
                nArray = nArray2;
                nArray2[1] = inputForwardValues[1];
            } else {
                int[] nArray3 = new int[2];
                nArray3[0] = inputForwardValue5;
                nArray = nArray3;
                nArray3[1] = inputForwardValue6;
            }
            return nArray;
        }
        return new int[]{0, 0};
    }

    private KeyInputSimulation() {
    }

    public record Keys(boolean forward, boolean back, boolean left, boolean right, boolean jump, boolean sneak, boolean sprint) {
        public static final Keys INSTANCE = new Keys(false, false, false, false, false, false, false);
    }

    public static final class SprintGuard {
        private long lastForwardTick;
        private long latestSprintTick = Long.MIN_VALUE;

        public SprintGuard() {
            this.lastForwardTick = Long.MIN_VALUE;
        }

        public Keys computeGuardedKeys(Dwell dwell, long max, Keys keys, boolean forwardFlag, boolean forwardFlag2, boolean forwardFlag3, boolean forwardFlag4, int forwardValue) {
            Keys flagsTime;
            boolean forwardFlag7;
            boolean var48_u = false;
            boolean var46_u = false;
            boolean var44_u = false;
            boolean var42_u = false;
            boolean var40_u = false;
            boolean var38_u = false;
            if (this.lastForwardTick != max - 1L && forwardFlag4) {
                this.latestSprintTick = Math.max(this.latestSprintTick, max - 1L);
            }
            Keys keys2 = keys != null ? keys : Keys.INSTANCE;
            boolean forwardFlag5 = forwardFlag2 && forwardFlag3;
            boolean forwardFlag6 = forwardFlag2 && !forwardFlag4 && this.isWithinSprintWindow(max, forwardValue);
            boolean bl = forwardFlag7 = forwardFlag5 || forwardFlag6;
            if (forwardFlag2 && keys2 instanceof Keys) {
                Keys keys3 = keys2;
                try {
                    var38_u = keys3.forward();
                } catch (Throwable e) {
                    throw new MatchException(e.toString(), e);
                }
                boolean var38_u2 = var38_u;
                keys3 = keys2;
                try {
                    var40_u = keys3.back();
                } catch (Throwable e2) {
                    throw new MatchException(e2.toString(), e2);
                }
                boolean var40_u2 = var40_u;
                keys3 = keys2;
                try {
                    var42_u = keys3.left();
                } catch (Throwable e3) {
                    throw new MatchException(e3.toString(), e3);
                }
                boolean var42_u2 = var42_u;
                keys3 = keys2;
                try {
                    var44_u = keys3.right();
                } catch (Throwable e4) {
                    throw new MatchException(e4.toString(), e4);
                }
                boolean var44_u2 = var44_u;
                keys3 = keys2;
                try {
                    var46_u = keys3.jump();
                } catch (Throwable e5) {
                    throw new MatchException(e5.toString(), e5);
                }
                boolean var46_u2 = var46_u;
                keys3 = keys2;
                try {
                    var48_u = keys3.sneak();
                } catch (Throwable e6) {
                    throw new MatchException(e6.toString(), e6);
                }
                boolean var48_u2 = var48_u;
                keys3 = keys2;
                try {
                    keys3.sprint();
                } catch (Throwable e7) {
                    throw new MatchException(e7.toString(), e7);
                }
                keys2 = new Keys(var38_u2 && !forwardFlag7, var40_u2, var42_u2, var44_u2, var46_u2, var48_u2, false);
            }
            if ((flagsTime = dwell.applyDwell(keys2, forwardFlag, new Keys(forwardFlag7, false, false, false, false, false, forwardFlag2))).forward() && !flagsTime.back() && !forwardFlag4) {
                this.latestSprintTick = max;
            }
            this.lastForwardTick = max;
            return flagsTime;
        }

        public boolean isWithinSprintWindow(long sprintGuardValue, int sprintGuardLimit) {
            return this.latestSprintTick != Long.MIN_VALUE && sprintGuardValue - this.latestSprintTick < (long)sprintGuardLimit;
        }

        public void reset() {
            this.latestSprintTick = Long.MIN_VALUE;
            this.lastForwardTick = Long.MIN_VALUE;
        }
    }

    public static final class Dwell {
        private static final int DWELL_UNIT = 1;
        private final long[] keyPressTicks;
        private long currentTick;
        private final Random random;
        private final boolean[] keyStates = new boolean[7];
        private static final int[] DEFAULT_MIN_HOLD_TICKS = new int[]{2, 2, 3, 3, 1, 3, 2};
        private static final int[] MIN_RELEASE_TICKS = new int[]{1, 1, 1, 1, 1, 2, 1};
        private final long[] keyLastChangeTimes;
        private static final int[] KEY_ORDER_SPECIAL_FIRST = new int[]{6, 4, 5, 0, 1, 2, 3};
        private static final int[] KEY_ORDER_MOVEMENT_FIRST = new int[]{0, 1, 2, 3, 6, 4, 5};
        private final int[] minDwellTimes;
        private final int[] recentChangeBuckets;
        private final boolean[] previousKeyStates = new boolean[7];

        public int getRecentChangeCount() {
            int dwellTotal = 0;
            for (int dwellValue : this.recentChangeBuckets) {
                dwellTotal += dwellValue;
            }
            return dwellTotal;
        }

        /*
         * Enabled aggressive block sorting
         * Enabled unnecessary exception pruning
         * Enabled aggressive exception aggregation
         */
        private static boolean[] toKeyArray(Keys keys) {
            boolean forwardSprintFlag6;
            boolean forwardSprintFlag5;
            boolean forwardSprintFlag4;
            boolean forwardSprintFlag3;
            boolean forwardSprintFlag2;
            boolean forwardSprintFlag;
            boolean bl;
            boolean[] blArray;
            if (!(keys instanceof Keys)) {
                blArray = new boolean[7];
                return blArray;
            }
            Keys keys2 = keys;
            try {
                boolean bl2 = bl = keys2.forward();
                forwardSprintFlag = bl;
                bl2 = bl = keys2.back();
                forwardSprintFlag2 = bl;
                bl2 = bl = keys2.left();
                forwardSprintFlag3 = bl;
                bl2 = bl = keys2.right();
                forwardSprintFlag4 = bl;
                bl2 = bl = keys2.jump();
                forwardSprintFlag5 = bl;
                bl2 = bl = keys2.sneak();
                forwardSprintFlag6 = bl;
                bl2 = bl = keys2.sprint();
            } catch (Throwable throwable) {
                throw new MatchException(throwable.toString(), throwable);
            }
            boolean forwardSprintFlag7 = bl;
            boolean[] blArray2 = new boolean[7];
            blArray2[0] = forwardSprintFlag;
            blArray2[1] = forwardSprintFlag2;
            blArray2[2] = forwardSprintFlag3;
            blArray2[3] = forwardSprintFlag4;
            blArray2[4] = forwardSprintFlag5;
            blArray2[5] = forwardSprintFlag6;
            blArray = blArray2;
            blArray2[6] = forwardSprintFlag7;
            return blArray;
        }

        public Keys applyDwell(Keys keys, boolean dwellFlag, Keys keys2) {
            ++this.currentTick;
            this.recentChangeBuckets[Dwell.getBucketIndex((long)this.currentTick)] = 0;
            boolean[] forwardSprint = Dwell.toKeyArray(keys);
            boolean[] keyArray = Dwell.toKeyArray(keys2);
            for (int i = 0; i < 7; ++i) {
                if (forwardSprint[i] && !this.previousKeyStates[i]) {
                    this.keyPressTicks[i] = this.currentTick;
                }
                this.previousKeyStates[i] = forwardSprint[i];
            }
            this.resolveOpposingKeys(forwardSprint, 0, 1);
            this.resolveOpposingKeys(forwardSprint, 2, 3);
            if (forwardSprint[6] && (!forwardSprint[0] || forwardSprint[1])) {
                forwardSprint[6] = false;
            }
            int dwellLimit = 12 + (dwellFlag ? 4 : 0);
            for (int index : KEY_ORDER_SPECIAL_FIRST) {
                boolean dwellFlag2;
                if (!this.keyStates[index] || forwardSprint[index]) continue;
                boolean bl = dwellFlag2 = dwellFlag || keyArray[index];
                if (!dwellFlag2 && this.getTicksSinceChange(index) < (long)this.minDwellTimes[index] || index == 0 && this.keyStates[6] || this.getRecentChangeCount() >= (dwellFlag2 ? 16 : dwellLimit)) continue;
                this.setKeyState(index, false);
            }
            for (int keyOrderMovementFirstItem : KEY_ORDER_MOVEMENT_FIRST) {
                int oppositeKey;
                if (this.keyStates[keyOrderMovementFirstItem] || !forwardSprint[keyOrderMovementFirstItem] || !dwellFlag && this.getTicksSinceChange(keyOrderMovementFirstItem) < (long)MIN_RELEASE_TICKS[keyOrderMovementFirstItem] || (oppositeKey = Dwell.getOppositeKey(keyOrderMovementFirstItem)) >= 0 && this.keyStates[oppositeKey] || keyOrderMovementFirstItem == 6 && (!this.keyStates[0] || this.keyStates[1]) || this.getRecentChangeCount() >= dwellLimit) continue;
                this.setKeyState(keyOrderMovementFirstItem, true);
                this.minDwellTimes[keyOrderMovementFirstItem] = this.rollMinHoldTicks(keyOrderMovementFirstItem);
            }
            return new Keys(this.keyStates[0], this.keyStates[1], this.keyStates[2], this.keyStates[3], this.keyStates[4], this.keyStates[5], this.keyStates[6]);
        }

        private static boolean[] resolveConflicts(boolean[] flags) {
            if (flags[0] && flags[1]) {
                flags[0] = false;
                flags[1] = false;
            }
            if (flags[2] && flags[3]) {
                flags[2] = false;
                flags[3] = false;
            }
            if (flags[6] && (!flags[0] || flags[1])) {
                flags[6] = false;
            }
            return flags;
        }

        private void resolveOpposingKeys(boolean[] dwellFlags, int index, int index2) {
            if (dwellFlags[index] && dwellFlags[index2]) {
                if (this.keyPressTicks[index] > this.keyPressTicks[index2]) {
                    dwellFlags[index2] = false;
                } else if (this.keyPressTicks[index2] > this.keyPressTicks[index]) {
                    dwellFlags[index] = false;
                } else if (this.keyStates[index] && !this.keyStates[index2]) {
                    dwellFlags[index2] = false;
                } else if (this.keyStates[index2] && !this.keyStates[index]) {
                    dwellFlags[index] = false;
                } else {
                    dwellFlags[index] = false;
                    dwellFlags[index2] = false;
                }
            }
        }

        private static int getOppositeKey(int dwellValue) {
            return switch (dwellValue) {
                case 0 -> 1;
                case 1 -> 0;
                case 2 -> 3;
                case 3 -> 2;
                default -> -1;
            };
        }

        private int rollMinHoldTicks(int index) {
            if (index == 2 || index == 3) {
                return 3 + this.random.nextInt(4);
            }
            return index == 4 ? 1 + this.random.nextInt(3) : DEFAULT_MIN_HOLD_TICKS[index];
        }

        private void setKeyState(int index, boolean dwellFlag) {
            this.keyStates[index] = dwellFlag;
            this.keyLastChangeTimes[index] = this.currentTick;
            int n = Dwell.getBucketIndex(this.currentTick);
            this.recentChangeBuckets[n] = this.recentChangeBuckets[n] + 1;
        }

        public Dwell(Random random) {
            this.keyPressTicks = new long[7];
            this.keyLastChangeTimes = new long[7];
            this.minDwellTimes = new int[7];
            this.recentChangeBuckets = new int[20];
            this.random = random != null ? random : new Random();
            this.resetToKeys(Keys.INSTANCE);
        }

        private static int getBucketIndex(long floorModValue) {
            return (int)Math.floorMod(floorModValue, 20L);
        }

        private long getTicksSinceChange(int index) {
            return this.currentTick - this.keyLastChangeTimes[index];
        }

        public void resetToKeys(Keys keys) {
            Arrays.fill(this.recentChangeBuckets, 0);
            boolean[] flags = Dwell.resolveConflicts(Dwell.toKeyArray(keys));
            for (int i = 0; i < 7; ++i) {
                this.keyStates[i] = flags[i];
                this.previousKeyStates[i] = flags[i];
                this.keyPressTicks[i] = this.currentTick - 0x100000L;
                this.keyLastChangeTimes[i] = this.currentTick - 0x100000L;
                this.minDwellTimes[i] = DEFAULT_MIN_HOLD_TICKS[i];
            }
        }

        void syncChangedKeys(Keys keys) {
            boolean[] flags = Dwell.resolveConflicts(Dwell.toKeyArray(keys));
            for (int i = 0; i < 7; ++i) {
                if (this.keyStates[i] == flags[i]) continue;
                this.keyStates[i] = flags[i];
                this.previousKeyStates[i] = flags[i];
                this.keyPressTicks[i] = this.currentTick - 0x100000L;
                this.keyLastChangeTimes[i] = this.currentTick - 0x100000L;
                this.minDwellTimes[i] = DEFAULT_MIN_HOLD_TICKS[i];
            }
        }

        public Keys getDwelledKeys(Keys keys, boolean backwardForwardFlag) {
            return this.applyDwell(keys, backwardForwardFlag, null);
        }
    }
}

