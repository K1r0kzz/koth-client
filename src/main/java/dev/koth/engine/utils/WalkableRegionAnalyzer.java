/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.ProofSupportUtils;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

public final class WalkableRegionAnalyzer {
    public static Terrain withStrictDiagonals(final Terrain terrain) {
        return new Terrain(){

            @Override
            public boolean isThinCollision(int mutableValue, int mutableValue2, int z) {
                return terrain.isThinCollision(mutableValue, mutableValue2, z);
            }

            @Override
            public boolean canStandOn(int mutableValue, int y, int mutableValue6) {
                return terrain.canStandOn(mutableValue, y, mutableValue6);
            }

            @Override
            public boolean isHoneyBlock(int mutableValue, int mutableValue8, int mutableValue9) {
                return terrain.isHoneyBlock(mutableValue, mutableValue8, mutableValue9);
            }

            @Override
            public boolean solid(int solidValue, int candidateY, int candidateZ) {
                return terrain.solid(solidValue, candidateY, candidateZ);
            }

            @Override
            public boolean isStrictDiagonals() {
                return true;
            }
        };
    }

    public static int countReachableCells(Terrain terrain, int allowedValue, int n2, int n3, int reachabilityThreshold) {
        return WalkableRegionAnalyzer.getValue(terrain, allowedValue, n2, n3, reachabilityThreshold, new HashSet<Long>());
    }

    private static long packPosKey(int allowedValue, int builderAutoValue, int j) {
        return ProofSupportUtils.getTime(allowedValue, builderAutoValue, j);
    }

    static boolean hasStandableWithinTwoBelow(Terrain terrain, int allowedValue, int y, int z) {
        for (int i = 0; i <= 2; ++i) {
            if (!WalkableRegionAnalyzer.isWalkableCell(terrain, allowedValue, y - i, z)) continue;
            return true;
        }
        return false;
    }

    public static boolean isLowerPositionConfined(Terrain terrain, int solidValue, int n2, int candidateZ, int allowedValue, int solidLimit, int n3) {
        if (solidLimit >= n2) {
            return false;
        }
        int countReachableCells2 = WalkableRegionAnalyzer.countReachableCells(terrain, solidValue, n2, candidateZ, 40);
        if (countReachableCells2 == 0 && terrain.solid(solidValue, n2 - 1, candidateZ) && !terrain.canStandOn(solidValue, n2 - 1, candidateZ)) {
            countReachableCells2 = WalkableRegionAnalyzer.countBestNeighborRegion(terrain, solidValue, n2, candidateZ);
        }
        int countReachableCells3 = WalkableRegionAnalyzer.countReachableCells(terrain, allowedValue, solidLimit, n3, 40);
        if (countReachableCells2 == 0 && countReachableCells3 > 0 && !terrain.solid(solidValue, n2 - 1, candidateZ)) {
            countReachableCells2 = WalkableRegionAnalyzer.countBestNeighborRegion(terrain, solidValue, n2, candidateZ);
        }
        return countReachableCells2 >= 40 ? countReachableCells3 < 40 : countReachableCells3 < countReachableCells2 && countReachableCells3 <= 12;
    }

    public static Result evaluatePocketSealing(Terrain terrain, int sealsPocketValue, int y, int z, int allowedValue, int candidateY, int candidateZ, boolean sealsPocketFlag) {
        int sealsPocketLimit3;
        if (!WalkableRegionAnalyzer.isWalkableCell(terrain, sealsPocketValue, y, z)) {
            return new Result(Verdict.UNKNOWN, -1, -1);
        }
        int sealsPocketLimit = WalkableRegionAnalyzer.countReachableCells(terrain, sealsPocketValue, y, z, 40);
        int countReachableCells2 = WalkableRegionAnalyzer.countReachableCells(WalkableRegionAnalyzer.getHandlerForTerrainInt(terrain, allowedValue, candidateY, candidateZ, sealsPocketFlag), sealsPocketValue, y, z, 40);
        int n = sealsPocketLimit3 = WalkableRegionAnalyzer.isWalkableCell(terrain, allowedValue, candidateY, candidateZ) ? 1 : 0;
        return sealsPocketLimit >= 40 ? new Result(countReachableCells2 >= 40 ? Verdict.SAFE : Verdict.SEALS, sealsPocketLimit, countReachableCells2) : new Result(sealsPocketLimit - countReachableCells2 <= sealsPocketLimit3 && countReachableCells2 > 1 ? Verdict.ALREADY_POCKET : Verdict.SEALS, sealsPocketLimit, countReachableCells2);
    }

    private WalkableRegionAnalyzer() {
    }

    static int countBestNeighborRegion(Terrain terrain, int allowedValue, int n2, int n3) {
        int[][] ints;
        int allowedBound = 0;
        block0: for (int[] allowedValues : ints = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int solidValue = allowedValue + allowedValues[0];
            int z = n3 + allowedValues[1];
            if (!WalkableRegionAnalyzer.isPassable(terrain, solidValue, n2 + 1, z)) continue;
            for (int i = 0; i <= 2; ++i) {
                if (WalkableRegionAnalyzer.isWalkableCell(terrain, solidValue, n2 - i, z)) {
                    allowedBound = Math.max(allowedBound, WalkableRegionAnalyzer.countReachableCells(terrain, solidValue, n2 - i, z, 40));
                    continue block0;
                }
                if (!WalkableRegionAnalyzer.isPassable(terrain, solidValue, n2 - i, z)) continue block0;
            }
        }
        return allowedBound;
    }

    public static Result evaluatePocketSealingStandable(Terrain terrain, int allowedValue, int y, int z, int allowedValue4, int candidateY, int candidateZ) {
        return WalkableRegionAnalyzer.evaluatePocketSealing(terrain, allowedValue, y, z, allowedValue4, candidateY, candidateZ, true);
    }

    public static boolean canStandAt(Terrain terrain, int allowedValue, int y, int z) {
        return WalkableRegionAnalyzer.isWalkableCell(terrain, allowedValue, y, z);
    }

    public static Terrain withBlockOverlay(Terrain terrain, int allowedValue, int candidateY, int candidateZ) {
        return WalkableRegionAnalyzer.getHandlerForTerrainInt(terrain, allowedValue, candidateY, candidateZ, true);
    }

    public static int getPillarHeightToEscape(Terrain terrain, int allowedValue, int y, int z, int allowedLimit, PillarPlacementCheck pillarBase) {
        if (!WalkableRegionAnalyzer.isWalkableCell(terrain, allowedValue, y, z)) {
            return 0;
        }
        Terrain terrain2 = terrain;
        for (int i = 1; i <= allowedLimit; ++i) {
            if (!WalkableRegionAnalyzer.isPassable(terrain, allowedValue, y + i + 1, z) || !pillarBase.isPlacementAllowed(allowedValue, y + i - 1, z)) {
                return 0;
            }
            if (WalkableRegionAnalyzer.countReachableCells(terrain2 = WalkableRegionAnalyzer.withBlockOverlay(terrain2, allowedValue, y + i - 1, z), allowedValue, y + i, z, 40) < 40) continue;
            return i;
        }
        return 0;
    }

    public static boolean doesOverlayShrinkRegion(Terrain terrain, Terrain terrainAfterRemoval, int allowedValue, int n2, int n3) {
        return WalkableRegionAnalyzer.countReachableCells(terrainAfterRemoval, allowedValue, n2, n3, 160) < 158 && WalkableRegionAnalyzer.countReachableCells(terrain, allowedValue, n2, n3, 160) >= 160;
    }

    private static void enqueueIfNew(Terrain terrain, Set<Long> set, ArrayDeque<long[]> arrayDeque, int allowedValue, int builderAutoValue, int j) {
        if (set.add(WalkableRegionAnalyzer.packPosKey(allowedValue, builderAutoValue, j))) {
            arrayDeque.add(new long[]{allowedValue, builderAutoValue, j});
        }
    }

    private static int getValue(Terrain terrain, int allowedValue, int n2, int n3, int reachabilityThreshold, Set<Long> set) {
        if (!WalkableRegionAnalyzer.isWalkableCell(terrain, allowedValue, n2, n3)) {
            return 0;
        }
        ArrayDeque<long[]> arrayDeque = new ArrayDeque<long[]>();
        set.add(WalkableRegionAnalyzer.packPosKey(allowedValue, n2, n3));
        arrayDeque.add(new long[]{allowedValue, n2, n3});
        int[][] ints = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int[][] ints2 = new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        while (!arrayDeque.isEmpty()) {
            if (set.size() >= reachabilityThreshold) {
                return set.size();
            }
            long[] allowedValues = (long[])arrayDeque.poll();
            int solidValue = (int)allowedValues[0];
            int y = (int)allowedValues[1];
            int allowedValue7 = (int)allowedValues[2];
            for (int[] allowedValues2 : ints2) {
                if (!WalkableRegionAnalyzer.isPassable(terrain, solidValue + allowedValues2[0], y, allowedValue7) || !WalkableRegionAnalyzer.isPassable(terrain, solidValue + allowedValues2[0], y + 1, allowedValue7) || !WalkableRegionAnalyzer.isPassable(terrain, solidValue, y, allowedValue7 + allowedValues2[1]) || !WalkableRegionAnalyzer.isPassable(terrain, solidValue, y + 1, allowedValue7 + allowedValues2[1]) || !WalkableRegionAnalyzer.isWalkableCell(terrain, solidValue + allowedValues2[0], y, allowedValue7 + allowedValues2[1]) || terrain.isStrictDiagonals() && (!WalkableRegionAnalyzer.hasStandableWithinTwoBelow(terrain, solidValue + allowedValues2[0], y, allowedValue7) || !WalkableRegionAnalyzer.hasStandableWithinTwoBelow(terrain, solidValue, y, allowedValue7 + allowedValues2[1]))) continue;
                WalkableRegionAnalyzer.enqueueIfNew(terrain, set, arrayDeque, solidValue + allowedValues2[0], y, allowedValue7 + allowedValues2[1]);
            }
            for (int[] intsItem : ints) {
                int allowedValue8 = solidValue + intsItem[0];
                int z = allowedValue7 + intsItem[1];
                if (WalkableRegionAnalyzer.isWalkableCell(terrain, allowedValue8, y, z)) {
                    WalkableRegionAnalyzer.enqueueIfNew(terrain, set, arrayDeque, allowedValue8, y, z);
                    continue;
                }
                if (!WalkableRegionAnalyzer.isPassable(terrain, solidValue, y + 2, allowedValue7) || !WalkableRegionAnalyzer.isWalkableCell(terrain, allowedValue8, y + 1, z) || terrain.isThinCollision(solidValue, y - 1, allowedValue7) && !terrain.isThinCollision(allowedValue8, y, z) || terrain.isHoneyBlock(solidValue, y - 1, allowedValue7) && !terrain.isThinCollision(allowedValue8, y, z)) {
                    boolean allowedFlag = false;
                    boolean solid = WalkableRegionAnalyzer.isPassable(terrain, allowedValue8, y + 1, z);
                    for (int i = 1; solid && i <= 3 && WalkableRegionAnalyzer.isPassable(terrain, allowedValue8, y - i + 1, z) && (i != 2 || terrain.isThinCollision(solidValue, y - 1, allowedValue7) || !terrain.isThinCollision(allowedValue8, y - i - 1, z) || !WalkableRegionAnalyzer.isWalkableCell(terrain, allowedValue8, y - i, z)); ++i) {
                        if (WalkableRegionAnalyzer.isWalkableCell(terrain, allowedValue8, y - i, z)) {
                            if (i > 2 && terrain.isThinCollision(allowedValue8, y - i - 1, z)) break;
                            WalkableRegionAnalyzer.enqueueIfNew(terrain, set, arrayDeque, allowedValue8, y - i, z);
                            allowedFlag = true;
                            break;
                        }
                        if (i == 2 && !terrain.isThinCollision(solidValue, y - 1, allowedValue7)) break;
                    }
                    if (allowedFlag || !WalkableRegionAnalyzer.isPassable(terrain, allowedValue8, y, z) || !WalkableRegionAnalyzer.isPassable(terrain, allowedValue8, y + 1, z) || !WalkableRegionAnalyzer.isPassable(terrain, solidValue, y + 2, allowedValue7)) continue;
                    boolean allowedFlag2 = false;
                    for (int j = 1; j <= 2; ++j) {
                        if (!WalkableRegionAnalyzer.isWalkableCell(terrain, allowedValue8, y - j, z)) continue;
                        allowedFlag2 = true;
                        break;
                    }
                    if (!allowedFlag2) continue;
                    int allowedValue10 = solidValue + 2 * intsItem[0];
                    int allowedValue11 = allowedValue7 + 2 * intsItem[1];
                    if (WalkableRegionAnalyzer.isWalkableCell(terrain, allowedValue10, y, allowedValue11)) {
                        WalkableRegionAnalyzer.enqueueIfNew(terrain, set, arrayDeque, allowedValue10, y, allowedValue11);
                        continue;
                    }
                    if (!WalkableRegionAnalyzer.isPassable(terrain, allowedValue10, y, allowedValue11) || !WalkableRegionAnalyzer.isWalkableCell(terrain, allowedValue10, y - 1, allowedValue11)) continue;
                    WalkableRegionAnalyzer.enqueueIfNew(terrain, set, arrayDeque, allowedValue10, y - 1, allowedValue11);
                    continue;
                }
                WalkableRegionAnalyzer.enqueueIfNew(terrain, set, arrayDeque, allowedValue8, y + 1, z);
            }
        }
        return set.size();
    }

    public static boolean isWalkableCell(Terrain terrain, int allowedValue, int y, int z) {
        return terrain.canStandOn(allowedValue, y - 1, z) && WalkableRegionAnalyzer.isPassable(terrain, allowedValue, y, z) && WalkableRegionAnalyzer.isPassable(terrain, allowedValue, y + 1, z);
    }

    static boolean isPassable(Terrain terrain, int solidValue, int y, int z) {
        return !terrain.solid(solidValue, y, z);
    }

    public static boolean isLowerRegionEnclosed(Terrain terrain, int allowedValue, int allowedLimit, int n3, int allowedValue3, int n2, int allowedValue5, PillarPlacementCheck pillarBase) {
        if (n2 < allowedLimit && WalkableRegionAnalyzer.countReachableCells(terrain, allowedValue, allowedLimit, n3, 40) >= 40) {
            HashSet<Long> hashSet = new HashSet<Long>();
            int allowedLimit2 = WalkableRegionAnalyzer.getValue(terrain, allowedValue3, n2, allowedValue5, 160, hashSet);
            if (allowedLimit2 >= 40 && allowedLimit2 < 160 && !hashSet.contains(WalkableRegionAnalyzer.packPosKey(allowedValue, allowedLimit, n3))) {
                Iterator iterator = hashSet.iterator();
                while (iterator.hasNext()) {
                    int valueForLong;
                    int allowedValue8;
                    long proofSupportValue = (Long)iterator.next();
                    int valueInt = ProofSupportUtils.getValueInt(proofSupportValue);
                    if (!WalkableRegionAnalyzer.isPassable(terrain, valueInt, (allowedValue8 = ProofSupportUtils.getValue(proofSupportValue)) + 2, valueForLong = ProofSupportUtils.getValueForLong(proofSupportValue)) || !WalkableRegionAnalyzer.isPassable(terrain, valueInt, allowedValue8 + 3, valueForLong) || !pillarBase.isPlacementAllowed(valueInt, allowedValue8, valueForLong)) continue;
                    return false;
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public static boolean canEscapeToOpenArea(Terrain terrain, int allowedValue, int n2, int n3, PillarPlacementCheck pillarBase) {
        HashSet<Long> hashSet = new HashSet<Long>();
        if (WalkableRegionAnalyzer.getValue(terrain, allowedValue, n2, n3, 40, hashSet) >= 40) {
            return true;
        }
        Iterator iterator = hashSet.iterator();
        while (iterator.hasNext()) {
            int valueForLong;
            int allowedValue6;
            long proofSupportValue = (Long)iterator.next();
            int valueInt = ProofSupportUtils.getValueInt(proofSupportValue);
            if (!WalkableRegionAnalyzer.isPassable(terrain, valueInt, (allowedValue6 = ProofSupportUtils.getValue(proofSupportValue)) + 2, valueForLong = ProofSupportUtils.getValueForLong(proofSupportValue)) || !WalkableRegionAnalyzer.isPassable(terrain, valueInt, allowedValue6 + 3, valueForLong) || !pillarBase.isPlacementAllowed(valueInt, allowedValue6, valueForLong)) continue;
            return true;
        }
        return false;
    }

    public static Terrain getHandlerForTerrainInt(final Terrain terrain, final int allowedValue, final int allowedValue2, final int candidateZ, final boolean allowedFlag) {
        return new Terrain(){

            @Override
            public boolean isHoneyBlock(int mutableValue, int mutableValue2, int z) {
                return (mutableValue != allowedValue || mutableValue2 != allowedValue2 || z != candidateZ) && terrain.isHoneyBlock(mutableValue, mutableValue2, z);
            }

            @Override
            public boolean isThinCollision(int mutableValue, int y, int mutableValue6) {
                return (mutableValue != allowedValue || y != allowedValue2 || mutableValue6 != candidateZ) && terrain.isThinCollision(mutableValue, y, mutableValue6);
            }

            @Override
            public boolean solid(int solidValue, int candidateY, int solidValue3) {
                return solidValue == allowedValue && candidateY == allowedValue2 && solidValue3 == candidateZ || terrain.solid(solidValue, candidateY, solidValue3);
            }

            @Override
            public boolean canStandOn(int mutableValue, int mutableValue8, int mutableValue9) {
                return mutableValue == allowedValue && mutableValue8 == allowedValue2 && mutableValue9 == candidateZ ? allowedFlag : terrain.canStandOn(mutableValue, mutableValue8, mutableValue9);
            }
        };
    }

    public static boolean isRegionEnclosed(Terrain terrain, int allowedValue, int builderAutoValue, int j, int n2, int allowedLimit, int n3, PillarPlacementCheck pillarBase) {
        if (allowedLimit >= builderAutoValue) {
            return false;
        }
        HashSet<Long> hashSet = new HashSet<Long>();
        int allowedValue6 = WalkableRegionAnalyzer.getValue(terrain, n2, allowedLimit, n3, 160, hashSet);
        if (allowedValue6 != 0 && allowedValue6 < 160 && !hashSet.contains(WalkableRegionAnalyzer.packPosKey(allowedValue, builderAutoValue, j))) {
            Iterator iterator = hashSet.iterator();
            while (iterator.hasNext()) {
                int valueForLong;
                int allowedValue9;
                long proofSupportValue = (Long)iterator.next();
                int valueInt = ProofSupportUtils.getValueInt(proofSupportValue);
                if (!WalkableRegionAnalyzer.isPassable(terrain, valueInt, (allowedValue9 = ProofSupportUtils.getValue(proofSupportValue)) + 2, valueForLong = ProofSupportUtils.getValueForLong(proofSupportValue)) || !WalkableRegionAnalyzer.isPassable(terrain, valueInt, allowedValue9 + 3, valueForLong) || !pillarBase.isPlacementAllowed(valueInt, allowedValue9, valueForLong)) continue;
                return false;
            }
            return true;
        }
        return false;
    }

    public static interface Terrain {
        default public boolean isStrictDiagonals() {
            return false;
        }

        default public boolean isHoneyBlock(int mutableValue, int mutableValue2, int z) {
            return false;
        }

        default public boolean canStandOn(int mutableValue, int y, int candidateZ) {
            return this.solid(mutableValue, y, candidateZ);
        }

        default public boolean isThinCollision(int mutableValue, int y, int z) {
            return false;
        }

        public boolean solid(int var1, int var2, int var3);
    }

    public record Result(Verdict verdict, int componentBefore, int componentAfter) {
        public boolean isVerdictUnknown() {
            return this.verdict == Verdict.UNKNOWN;
        }

        public boolean isSealsVerdict() {
            return this.verdict == Verdict.SEALS;
        }
    }

    public static enum Verdict {
        SAFE,
        SEALS,
        ALREADY_POCKET,
        UNKNOWN;

    }

    public static interface PillarPlacementCheck {
        public boolean isPlacementAllowed(int var1, int var2, int var3);
    }
}

