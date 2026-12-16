/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.ProofSupportUtils;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

public final class FloorBuildPlanner {
    private static final int[][] NEIGHBOR_OFFSETS = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    public static List<Pick> pickBestStandCells(Deck deck, int standCellValue, int j, Set<Long> set, Predicate<Pick> predicate, BiPredicate<Long, Long> biPredicate) {
        Pick pick;
        int standCellLimit;
        Search candidatesCandidate = FloorBuildPlanner.searchDistancesFrom(deck, ProofSupportUtils.getTime(standCellValue, deck.layerY + 1, j), biPredicate);
        ArrayList<Pick> arrayList = new ArrayList<Pick>();
        for (List<Frontier> list : deck.frontiersByCell.values()) {
            for (Frontier frontier : list) {
                int orDefault = candidatesCandidate.getDistance(frontier.stand());
                if (orDefault <= 0 || set.contains(frontier.stand())) continue;
                arrayList.add(new Pick(frontier.cell(), frontier.stand(), frontier.pose(), orDefault, ProofSupportUtils.getValueInt(frontier.cell()) - standCellValue, ProofSupportUtils.getValueForLong(frontier.cell()) - j));
            }
        }
        arrayList.sort(Comparator.comparingInt(Pick::standDist).thenComparingLong(Pick::stand).thenComparingLong(Pick::cell).thenComparing(Pick::pose));
        ArrayList<Pick> arrayList2 = new ArrayList<Pick>();
        HashMap<Long, Set> hashMap = new HashMap<Long, Set>();
        int standCellBound = Integer.MAX_VALUE;
        HashSet<Long> hashSet = new HashSet<Long>();
        Iterator orDefault = arrayList.iterator();
        while (orDefault.hasNext() && ((standCellLimit = FloorBuildPlanner.bucketDistance((pick = (Pick)orDefault.next()).standDist())) <= 2 || standCellBound > 2)) {
            if (!hashSet.add(pick.cell() ^ Long.rotateLeft(pick.stand(), 29)) || !predicate.test(pick)) continue;
            standCellBound = Math.min(standCellBound, standCellLimit);
            arrayList2.add(pick);
            hashMap.computeIfAbsent(pick.stand(), long2 -> new HashSet()).add(pick.cell());
        }
        int standCellBound3 = standCellBound;
        arrayList2.removeIf(bestTier -> FloorBuildPlanner.bucketDistance(((Pick)bestTier).standDist()) != standCellBound3);
        arrayList2.sort(Comparator.<Pick>comparingDouble(pick2 -> (double)(-((Set)hashMap.get(pick2.stand())).size()) / (1.0 + (double)pick2.standDist())).thenComparingInt(Pick::standDist).thenComparingLong(Pick::stand).thenComparingLong(Pick::cell).thenComparing(Pick::pose));
        return arrayList2;
    }

    public static boolean isFloorCellBuildable(Probe probe, int remainingCandidatesValue, int deckSupersedesValue, int j) {
        return probe.isSchematicTargetAt(remainingCandidatesValue, deckSupersedesValue, j) && probe.isTargetBlockPlacedAt(remainingCandidatesValue, deckSupersedesValue, j) && probe.isCollidableAt(remainingCandidatesValue, deckSupersedesValue, j) && FloorBuildPlanner.hasHeadroom(probe, remainingCandidatesValue, deckSupersedesValue, j);
    }

    public static int bucketDistance(int remainingCandidatesValue) {
        return remainingCandidatesValue == 0 ? 0 : (remainingCandidatesValue <= 3 ? 1 : (remainingCandidatesValue <= 8 ? 2 : 3));
    }

    static Map<Long, List<Frontier>> computeFrontiers(Probe probe, int aboveDiagonalValue, Set<Long> set, Set<Long> set2) {
        HashMap<Long, List<Frontier>> hashMap = new HashMap<Long, List<Frontier>>();
        HashSet<Long> hashSet = new HashSet<Long>();
        for (long proofSupportValue : set) {
            int valueInt = ProofSupportUtils.getValueInt(proofSupportValue);
            int valueForLong = ProofSupportUtils.getValueForLong(proofSupportValue);
            for (int[] aboveDiagonalValues : NEIGHBOR_OFFSETS) {
                int aboveDiagonalValue5 = valueInt + aboveDiagonalValues[0];
                int aboveDiagonalValue6 = valueForLong + aboveDiagonalValues[1];
                long time7 = ProofSupportUtils.getTime(aboveDiagonalValue5, aboveDiagonalValue, aboveDiagonalValue6);
                if (set.contains(time7) || !hashSet.add(time7) || !probe.isSchematicTargetAt(aboveDiagonalValue5, aboveDiagonalValue, aboveDiagonalValue6) || !probe.isPlaceableMissingBlockAt(aboveDiagonalValue5, aboveDiagonalValue, aboveDiagonalValue6)) continue;
                ArrayList<Frontier> arrayList = new ArrayList<Frontier>(4);
                boolean collisionInstance = probe.isCollidableAt(aboveDiagonalValue5, aboveDiagonalValue - 1, aboveDiagonalValue6);
                for (int[] neighborOffsetsItem : NEIGHBOR_OFFSETS) {
                    int aboveDiagonalValue8 = aboveDiagonalValue5 + neighborOffsetsItem[0];
                    int aboveDiagonalValue9 = aboveDiagonalValue6 + neighborOffsetsItem[1];
                    if (!set.contains(ProofSupportUtils.getTime(aboveDiagonalValue8, aboveDiagonalValue, aboveDiagonalValue9))) continue;
                    int deltaVar = aboveDiagonalValue5 - aboveDiagonalValue8;
                    int deltaVar2 = aboveDiagonalValue6 - aboveDiagonalValue9;
                    arrayList.add(new Frontier(time7, ProofSupportUtils.getTime(aboveDiagonalValue8, aboveDiagonalValue + 1, aboveDiagonalValue9), Pose.EDGE, deltaVar, deltaVar2));
                    for (int i = aboveDiagonalValue5 - 2; i <= aboveDiagonalValue5 + 2; ++i) {
                        for (int j = aboveDiagonalValue6 - 2; j <= aboveDiagonalValue6 + 2; ++j) {
                            long goodsSlot;
                            if (i == aboveDiagonalValue8 && j == aboveDiagonalValue9 || i == aboveDiagonalValue5 && j == aboveDiagonalValue6 || !set2.contains(goodsSlot = ProofSupportUtils.getTime(i, aboveDiagonalValue + 1, j)) || (i - aboveDiagonalValue8) * deltaVar + (j - aboveDiagonalValue9) * deltaVar2 <= 0) continue;
                            arrayList.add(new Frontier(time7, goodsSlot, Pose.DIAGONAL, deltaVar, deltaVar2));
                        }
                    }
                }
                if (collisionInstance) {
                    for (int k = aboveDiagonalValue5 - 2; k <= aboveDiagonalValue5 + 2; ++k) {
                        for (int m = aboveDiagonalValue6 - 2; m <= aboveDiagonalValue6 + 2; ++m) {
                            long time11 = ProofSupportUtils.getTime(k, aboveDiagonalValue + 1, m);
                            if (!set2.contains(time11)) continue;
                            arrayList.add(new Frontier(time7, time11, Pose.FROM_ABOVE, aboveDiagonalValue5 - k, aboveDiagonalValue6 - m));
                        }
                    }
                }
                if (arrayList.isEmpty()) continue;
                hashMap.put(time7, arrayList);
            }
        }
        HashSet hashSet2 = new HashSet(hashMap.keySet());
        int[][] ints = new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (long aboveDiagonalValue12 : set) {
            int valueInt13 = ProofSupportUtils.getValueInt(aboveDiagonalValue12);
            int valueForLong14 = ProofSupportUtils.getValueForLong(aboveDiagonalValue12);
            for (int[] intsItem : ints) {
                int aboveDiagonalValue15 = valueInt13 + intsItem[0];
                int aboveDiagonalValue16 = valueForLong14 + intsItem[1];
                long time17 = ProofSupportUtils.getTime(aboveDiagonalValue15, aboveDiagonalValue, aboveDiagonalValue16);
                if (set.contains(time17) || !hashSet.add(time17) || !probe.isSchematicTargetAt(aboveDiagonalValue15, aboveDiagonalValue, aboveDiagonalValue16) || !probe.isPlaceableMissingBlockAt(aboveDiagonalValue15, aboveDiagonalValue, aboveDiagonalValue16) || !probe.isCollidableAt(aboveDiagonalValue15, aboveDiagonalValue - 1, aboveDiagonalValue16)) continue;
                boolean aboveDiagonalFlag = false;
                for (int[] aboveDiagonalValues4 : NEIGHBOR_OFFSETS) {
                    if (!hashSet2.contains(ProofSupportUtils.getTime(aboveDiagonalValue15 + aboveDiagonalValues4[0], aboveDiagonalValue, aboveDiagonalValue16 + aboveDiagonalValues4[1]))) continue;
                    aboveDiagonalFlag = true;
                    break;
                }
                if (aboveDiagonalFlag) continue;
                ArrayList<Frontier> finish = new ArrayList<Frontier>(4);
                for (int q = aboveDiagonalValue15 - 2; q <= aboveDiagonalValue15 + 2; ++q) {
                    for (int r = aboveDiagonalValue16 - 2; r <= aboveDiagonalValue16 + 2; ++r) {
                        long time18 = ProofSupportUtils.getTime(q, aboveDiagonalValue + 1, r);
                        if (!set2.contains(time18)) continue;
                        finish.add(new Frontier(time17, time18, Pose.FROM_ABOVE, aboveDiagonalValue15 - q, aboveDiagonalValue16 - r));
                    }
                }
                if (finish.isEmpty()) continue;
                hashMap.put(time17, finish);
            }
        }
        return hashMap;
    }

    public static boolean areCellsConnected(Deck deck, long candidatesValue, long candidatesValue2) {
        if (deck.floorCells.contains(candidatesValue) && deck.floorCells.contains(candidatesValue2)) {
            if (candidatesValue == candidatesValue2) {
                return true;
            }
            HashSet<Long> hashSet = new HashSet<Long>();
            ArrayDeque<Long> arrayDeque = new ArrayDeque<Long>();
            hashSet.add(candidatesValue);
            arrayDeque.add(candidatesValue);
            while (!arrayDeque.isEmpty()) {
                long proofSupportValue = (Long)arrayDeque.poll();
                int valueInt = ProofSupportUtils.getValueInt(proofSupportValue);
                int valueForLong = ProofSupportUtils.getValueForLong(proofSupportValue);
                for (int[] candidatesValues : NEIGHBOR_OFFSETS) {
                    long goodsSlot = ProofSupportUtils.getTime(valueInt + candidatesValues[0], deck.layerY + 1, valueForLong + candidatesValues[1]);
                    if (goodsSlot == candidatesValue2) {
                        return true;
                    }
                    if (!deck.floorCells.contains(goodsSlot) || !hashSet.add(goodsSlot)) continue;
                    arrayDeque.add(goodsSlot);
                }
            }
            return false;
        }
        return false;
    }

    public static ProbeResult scanLayerForBestDeck(Probe probe, int remainingValue, int remainingMomentsValue, int remainingValue3, int remainingLimit, int remainingValue4) {
        int remainingCounter = 0;
        int remainingCounter2 = 0;
        Deck deck = null;
        HashSet<Long> hashSet = new HashSet<Long>();
        for (int i = -remainingLimit; i <= remainingLimit; ++i) {
            for (int j = -remainingLimit; j <= remainingLimit; ++j) {
                Deck remaining;
                int autoBuilderValue = remainingMomentsValue + i;
                int remainingValue6 = remainingValue3 + j;
                if (!probe.isSchematicTargetAt(autoBuilderValue, remainingValue, remainingValue6) || !probe.isTargetBlockPlacedAt(autoBuilderValue, remainingValue, remainingValue6) || !probe.isCollidableAt(autoBuilderValue, remainingValue, remainingValue6)) continue;
                ++remainingCounter;
                if (!FloorBuildPlanner.hasHeadroom(probe, autoBuilderValue, remainingValue, remainingValue6)) continue;
                ++remainingCounter2;
                long tickx = ProofSupportUtils.getTime(autoBuilderValue, remainingValue, remainingValue6);
                if (hashSet.contains(tickx) || (remaining = FloorBuildPlanner.floodFillDeck(probe, remainingValue, autoBuilderValue, remainingValue6, remainingValue4)) == null) continue;
                for (long proofSupportValue : remaining.floorCells) {
                    hashSet.add(ProofSupportUtils.getTime(ProofSupportUtils.getValueInt(proofSupportValue), remainingValue, ProofSupportUtils.getValueForLong(proofSupportValue)));
                }
                if (deck != null && remaining.getCellCount() <= deck.getCellCount()) continue;
                deck = remaining;
            }
        }
        return new ProbeResult(remainingValue, remainingCounter, remainingCounter2, deck == null ? 0 : deck.getCellCount(), deck == null ? 0 : deck.getFrontierCount(), deck == null ? 0 : deck.connectedExtraCount, deck == null ? 0 : FloorBuildPlanner.findOpenNeighborPairs(probe, deck).size(), deck);
    }

    public static List<Pick> pickStandPoses(Deck deck, int standPoseValue, int j, int standPoseValue3, int standPoseValue4, int standPoseFactor, int standPoseFactor2, Set<Long> set) {
        long time5 = ProofSupportUtils.getTime(standPoseValue, deck.layerY + 1, j);
        ArrayList<Pick> arrayList = new ArrayList<Pick>();
        for (Map.Entry<Long, List<Frontier>> entry : deck.frontiersByCell.entrySet()) {
            Frontier frontier = null;
            int standPoseLimit = Integer.MAX_VALUE;
            int standPoseLimit2 = 9;
            for (Frontier frontier2 : entry.getValue()) {
                int standPoseValue7;
                int standPoseValue6;
                if (set != null && set.contains(frontier2.stand())) continue;
                int n = standPoseValue6 = frontier2.stand() == time5 ? 0 : Math.max(Math.abs(ProofSupportUtils.getValueInt(frontier2.stand()) - standPoseValue), Math.abs(ProofSupportUtils.getValueForLong(frontier2.stand()) - j));
                standPoseValue7 = frontier2.pose() == Pose.FROM_ABOVE ? 0 : (frontier2.pose() == Pose.DIAGONAL ? 1 : 2);
                if (standPoseValue6 >= standPoseLimit && (standPoseValue6 != standPoseLimit || standPoseValue7 >= standPoseLimit2)) continue;
                frontier = frontier2;
                standPoseLimit = standPoseValue6;
                standPoseLimit2 = standPoseValue7;
            }
            if (frontier == null) continue;
            int valueInt = ProofSupportUtils.getValueInt(frontier.cell());
            int valueForLong = ProofSupportUtils.getValueForLong(frontier.cell());
            arrayList.add(new Pick(frontier.cell(), frontier.stand(), frontier.pose(), standPoseLimit, valueInt - standPoseValue, valueForLong - j));
        }
        boolean standPoseFlag = standPoseValue3 != Integer.MIN_VALUE;
        arrayList.sort((lastDirXx, obj) -> {
            int var12x;
            int var10x;
            int var8x;
            int maxAbs;
            if (((Pick)lastDirXx).standDist() != ((Pick)obj).standDist()) {
                return Integer.compare(((Pick)lastDirXx).standDist(), ((Pick)obj).standDist());
            }
            if (standPoseFlag && (maxAbs = Math.max(Math.abs(ProofSupportUtils.getValueInt(((Pick)lastDirXx).cell()) - standPoseValue3), Math.abs(ProofSupportUtils.getValueForLong(((Pick)lastDirXx).cell()) - standPoseValue4))) != (var8x = Math.max(Math.abs(ProofSupportUtils.getValueInt(((Pick)obj).cell()) - standPoseValue3), Math.abs(ProofSupportUtils.getValueForLong(((Pick)obj).cell()) - standPoseValue4)))) {
                return Integer.compare(maxAbs, var8x);
            }
            int standPoseValue10 = ((Pick)lastDirXx).dirX() * standPoseFactor + ((Pick)lastDirXx).dirZ() * standPoseFactor2;
            if (standPoseValue10 != (var10x = ((Pick)obj).dirX() * standPoseFactor + ((Pick)obj).dirZ() * standPoseFactor2)) {
                return Integer.compare(var10x, standPoseValue10);
            }
            int standPoseValue11 = Math.abs(((Pick)lastDirXx).dirX()) + Math.abs(((Pick)lastDirXx).dirZ());
            if (standPoseValue11 != (var12x = Math.abs(((Pick)obj).dirX()) + Math.abs(((Pick)obj).dirZ()))) {
                return Integer.compare(standPoseValue11, var12x);
            }
            int var13x = Integer.compare(ProofSupportUtils.getValueInt(((Pick)lastDirXx).cell()), ProofSupportUtils.getValueInt(((Pick)obj).cell()));
            return var13x != 0 ? var13x : Integer.compare(ProofSupportUtils.getValueForLong(((Pick)lastDirXx).cell()), ProofSupportUtils.getValueForLong(((Pick)obj).cell()));
        });
        return arrayList;
    }

    public static Deck floodFillDeck(Probe probe, int remainingValue, int remainingCandidatesValue, int j, int remainingLimit) {
        if (!FloorBuildPlanner.isFloorCellBuildable(probe, remainingCandidatesValue, remainingValue, j)) {
            return null;
        }
        HashSet<Long> hashSet = new HashSet<Long>();
        ArrayDeque<long[]> arrayDeque = new ArrayDeque<long[]>();
        hashSet.add(ProofSupportUtils.getTime(remainingCandidatesValue, remainingValue, j));
        arrayDeque.add(new long[]{remainingCandidatesValue, j});
        while (!arrayDeque.isEmpty() && hashSet.size() < remainingLimit) {
            long[] remainingValues = (long[])arrayDeque.poll();
            for (int[] neighborOffsetsItem : NEIGHBOR_OFFSETS) {
                int proofSupportValue = (int)remainingValues[0] + neighborOffsetsItem[0];
                int remainingValue5 = (int)remainingValues[1] + neighborOffsetsItem[1];
                long tickx = ProofSupportUtils.getTime(proofSupportValue, remainingValue, remainingValue5);
                if (hashSet.contains(tickx) || !FloorBuildPlanner.isFloorCellBuildable(probe, proofSupportValue, remainingValue, remainingValue5)) continue;
                hashSet.add(tickx);
                arrayDeque.add(new long[]{proofSupportValue, remainingValue5});
            }
        }
        HashSet<Long> hashSet2 = new HashSet<Long>(hashSet.size() * 2);
        java.util.Iterator<Long> object = hashSet.iterator();
        while (object.hasNext()) {
            long remainingValue7 = (Long)object.next();
            hashSet2.add(ProofSupportUtils.getTime(ProofSupportUtils.getValueInt(remainingValue7), remainingValue + 1, ProofSupportUtils.getValueForLong(remainingValue7)));
        }
        return new Deck(remainingValue, hashSet2, FloorBuildPlanner.computeFrontiers(probe, remainingValue, hashSet, hashSet2), FloorBuildPlanner.countExtendableCells(probe, remainingValue, hashSet, remainingLimit));
    }

    public static List<Long> getPathBetweenCells(Deck deck, long remainingCandidatesValue, long cell, BiPredicate<Long, Long> biPredicate) {
        return FloorBuildPlanner.searchDistancesFrom(deck, remainingCandidatesValue, biPredicate).getPathTo(cell);
    }

    static int countExtendableCells(Probe probe, int remainingCandidatesValue, Set<Long> set, int remainingCandidatesLimit) {
        HashSet<Long> hashSet = new HashSet<Long>(set);
        ArrayDeque<Long> arrayDeque = new ArrayDeque<Long>(set);
        int remainingCandidatesCounter = 0;
        while (!arrayDeque.isEmpty() && remainingCandidatesCounter < remainingCandidatesLimit) {
            long proofSupportValue = arrayDeque.poll();
            int valueInt = ProofSupportUtils.getValueInt(proofSupportValue);
            int valueForLong = ProofSupportUtils.getValueForLong(proofSupportValue);
            for (int[] remainingCandidatesValues : NEIGHBOR_OFFSETS) {
                boolean remainingCandidatesFlag;
                int remainingCandidatesValue5 = valueInt + remainingCandidatesValues[0];
                int j = valueForLong + remainingCandidatesValues[1];
                long tickx = ProofSupportUtils.getTime(remainingCandidatesValue5, remainingCandidatesValue, j);
                if (hashSet.contains(tickx) || !probe.isSchematicTargetAt(remainingCandidatesValue5, remainingCandidatesValue, j)) continue;
                boolean blockAuto = probe.isTargetBlockPlacedAt(remainingCandidatesValue5, remainingCandidatesValue, j);
                boolean bl = remainingCandidatesFlag = !blockAuto && probe.isPlaceableMissingBlockAt(remainingCandidatesValue5, remainingCandidatesValue, j);
                if (!blockAuto && !remainingCandidatesFlag) continue;
                hashSet.add(tickx);
                arrayDeque.add(tickx);
                if (!remainingCandidatesFlag) continue;
                ++remainingCandidatesCounter;
            }
        }
        return remainingCandidatesCounter;
    }

    public static List<Long> sortCellKeys(Set<Long> set) {
        ArrayList<Long> arrayList = new ArrayList<Long>(set);
        Collections.sort(arrayList);
        return arrayList;
    }

    public static Deck findNearbyDeck(Probe probe, int remainingValue, int remainingCandidatesValue, int remainingValue3, int remainingLimit, int remainingValue4) {
        if (FloorBuildPlanner.isFloorCellBuildable(probe, remainingCandidatesValue, remainingValue, remainingValue3)) {
            return FloorBuildPlanner.floodFillDeck(probe, remainingValue, remainingCandidatesValue, remainingValue3, remainingValue4);
        }
        for (int i = 1; i <= remainingLimit; ++i) {
            for (int j = -i; j <= i; ++j) {
                for (int k = -i; k <= i; ++k) {
                    int remainingValue6;
                    int remainingValue5;
                    if (Math.max(Math.abs(j), Math.abs(k)) != i || !FloorBuildPlanner.isFloorCellBuildable(probe, remainingValue5 = remainingCandidatesValue + j, remainingValue, remainingValue6 = remainingValue3 + k)) continue;
                    return FloorBuildPlanner.floodFillDeck(probe, remainingValue, remainingValue5, remainingValue6, remainingValue4);
                }
            }
        }
        return null;
    }

    public static List<long[]> findOpenNeighborPairs(Probe probe, Deck deck) {
        ArrayList<long[]> arrayList = new ArrayList<long[]>();
        HashSet<Long> hashSet = new HashSet<Long>();
        for (long candidatesCandidateValue : deck.floorCells) {
            int valueInt = ProofSupportUtils.getValueInt(candidatesCandidateValue);
            int valueForLong = ProofSupportUtils.getValueForLong(candidatesCandidateValue);
            for (int[] candidatesCandidateValues : NEIGHBOR_OFFSETS) {
                int proofSupportValue = valueInt + candidatesCandidateValues[0];
                int j = valueForLong + candidatesCandidateValues[1];
                long blockPos = ProofSupportUtils.getTime(proofSupportValue, deck.layerY, j);
                if (!hashSet.add(blockPos) || probe.isSchematicTargetAt(proofSupportValue, deck.layerY, j) || probe.isCollidableAt(proofSupportValue, deck.layerY, j) || probe.isCollidableAt(proofSupportValue, deck.layerY + 1, j) || probe.isCollidableAt(proofSupportValue, deck.layerY + 2, j)) continue;
                arrayList.add(new long[]{candidatesCandidateValue, blockPos});
            }
        }
        return arrayList;
    }

    public static List<Pick> pickAllStandCells(Deck deck, int remainingCandidatesValue, int j, Set<Long> set, Predicate<Pick> predicate) {
        return FloorBuildPlanner.pickBestStandCells(deck, remainingCandidatesValue, j, set, predicate, (long2, long3) -> true);
    }

    public static Search searchDistancesFrom(Deck deck, long candidatesCandidateValue, BiPredicate<Long, Long> biPredicate) {
        HashMap<Long, Integer> hashMap = new HashMap<Long, Integer>();
        HashMap<Long, Long> linkedHashMap = new HashMap<Long, Long>();
        if (deck != null && deck.containsCell(candidatesCandidateValue)) {
            ArrayDeque<Long> arrayDeque = new ArrayDeque<Long>();
            arrayDeque.add(candidatesCandidateValue);
            hashMap.put(candidatesCandidateValue, 0);
            while (!arrayDeque.isEmpty()) {
                long proofSupportValue = (Long)arrayDeque.remove();
                int valueInt = ProofSupportUtils.getValueInt(proofSupportValue);
                int valueForLong = ProofSupportUtils.getValueForLong(proofSupportValue);
                for (int[] candidatesCandidateValues : NEIGHBOR_OFFSETS) {
                    long containsValue = ProofSupportUtils.getTime(valueInt + candidatesCandidateValues[0], deck.layerY + 1, valueForLong + candidatesCandidateValues[1]);
                    if (!deck.containsCell(containsValue) || hashMap.containsKey(containsValue) || !biPredicate.test(proofSupportValue, containsValue)) continue;
                    hashMap.put(containsValue, hashMap.get(proofSupportValue) + 1);
                    linkedHashMap.put(containsValue, proofSupportValue);
                    arrayDeque.add(containsValue);
                }
            }
            return new Search(candidatesCandidateValue, Map.copyOf(hashMap), Map.copyOf(linkedHashMap));
        }
        return new Search(candidatesCandidateValue, hashMap, linkedHashMap);
    }

    static boolean hasHeadroom(Probe probe, int remainingCandidatesValue, int deckSupersedesValue, int j) {
        return !probe.isCollidableAt(remainingCandidatesValue, deckSupersedesValue + 1, j) && !probe.isCollidableAt(remainingCandidatesValue, deckSupersedesValue + 2, j);
    }

    public static List<Long> getShortAdjacentPath(Deck deck, long candidatesCandidateValue, long containsValue) {
        if (deck != null && deck.containsCell(candidatesCandidateValue) && deck.containsCell(containsValue) && candidatesCandidateValue != containsValue) {
            int valueInt = ProofSupportUtils.getValueInt(candidatesCandidateValue);
            int valueForLong = ProofSupportUtils.getValueForLong(candidatesCandidateValue);
            for (int[] candidatesCandidateValues : NEIGHBOR_OFFSETS) {
                long time5 = ProofSupportUtils.getTime(valueInt + candidatesCandidateValues[0], deck.layerY + 1, valueForLong + candidatesCandidateValues[1]);
                if (!deck.containsCell(time5)) continue;
                if (time5 == containsValue) {
                    return List.of(Long.valueOf(candidatesCandidateValue), Long.valueOf(containsValue));
                }
                if (Math.abs(ProofSupportUtils.getValueInt(time5) - ProofSupportUtils.getValueInt(containsValue)) + Math.abs(ProofSupportUtils.getValueForLong(time5) - ProofSupportUtils.getValueForLong(containsValue)) != 1) continue;
                return List.of(Long.valueOf(candidatesCandidateValue), Long.valueOf(time5), Long.valueOf(containsValue));
            }
            return List.of();
        }
        return List.of();
    }

    public static List<Long> getCellsWithOpenAbove(Probe probe, Deck deck) {
        ArrayList<Long> arrayList = new ArrayList<Long>();
        for (long candidatesCandidateValue : deck.floorCells) {
            int valueForLong;
            int valueInt = ProofSupportUtils.getValueInt(candidatesCandidateValue);
            if (!probe.isSchematicTargetAt(valueInt, deck.layerY + 1, valueForLong = ProofSupportUtils.getValueForLong(candidatesCandidateValue)) && !probe.isSchematicTargetAt(valueInt, deck.layerY + 2, valueForLong)) continue;
            arrayList.add(candidatesCandidateValue);
        }
        return arrayList;
    }

    private FloorBuildPlanner() {
    }

    public static final class Deck {
        public final int connectedExtraCount;
        public final Map<Long, List<Frontier>> frontiersByCell;
        public final int layerY;
        public final Set<Long> floorCells;

        Deck(int candidatesCandidateValue, Set<Long> chooseSet, Map<Long, List<Frontier>> map, int remaining) {
            this.layerY = candidatesCandidateValue;
            this.floorCells = chooseSet;
            this.frontiersByCell = map;
            this.connectedExtraCount = remaining;
        }

        public boolean hasEnoughEdgeFrontiers() {
            int edgePose = this.countEdgeFrontiers();
            return edgePose > 0 && (edgePose >= 4 || this.connectedExtraCount >= 8);
        }

        public int countFrontiersForStand(long standValue) {
            int stand = 0;
            block0: for (List<Frontier> list : this.frontiersByCell.values()) {
                for (Frontier frontier : list) {
                    if (frontier.stand() != standValue) continue;
                    ++stand;
                    continue block0;
                }
            }
            return stand;
        }

        public boolean containsCell(long containsValue) {
            return this.floorCells.contains(containsValue);
        }

        public int countEdgeFrontiers() {
            int edgePose = 0;
            block0: for (List<Frontier> list : this.frontiersByCell.values()) {
                for (Frontier frontier : list) {
                    if (frontier.pose() != Pose.EDGE) continue;
                    ++edgePose;
                    continue block0;
                }
            }
            return edgePose;
        }

        public int getFrontierCount() {
            return this.frontiersByCell.size();
        }

        public int getCellCount() {
            return this.floorCells.size();
        }
    }

    public record Search(long source, Map<Long, Integer> distances, Map<Long, Long> parents) {
        public List<Long> getPathTo(long cell) {
            if (!this.distances.containsKey(cell)) {
                return List.of();
            }
            ArrayList<Long> arrayList = new ArrayList<Long>();
            long totalPriceData = cell;
            while (true) {
                arrayList.add(totalPriceData);
                if (totalPriceData == this.source) {
                    Collections.reverse(arrayList);
                    return List.copyOf(arrayList);
                }
                totalPriceData = this.parents.get(totalPriceData);
            }
        }

        public int getDistance(long cell) {
            return this.distances.getOrDefault(cell, -1);
        }

        public long getMinCellKey() {
            return this.distances.keySet().stream().mapToLong(Long::longValue).min().orElse(0L);
        }
    }

    public record Frontier(long cell, long stand, Pose pose, int dirX, int dirZ) {
    }

    public record Pick(long cell, long stand, Pose pose, int standDist, int dirX, int dirZ) {
    }

    public static enum Pose {
        EDGE,
        DIAGONAL,
        FROM_ABOVE;

    }

    public static interface Probe {
        public boolean isPlaceableMissingBlockAt(int var1, int var2, int var3);

        public boolean isSchematicTargetAt(int var1, int var2, int var3);

        public boolean isCollidableAt(int var1, int var2, int var3);

        public boolean isTargetBlockPlacedAt(int var1, int var2, int var3);
    }

    public static final class ProbeResult {
        public final Deck deck;
        public final int builtFloorCells;
        public final int layer;
        public final int connectedRemaining;
        public final int entryCandidates;
        public final int frontier;
        public final int largestBuiltComponent;
        public final int headroomFloorCells;

        public String formatBuiltFloor() {
            return "layer=" + this.layer + " builtFloorCells=" + this.builtFloorCells + " headroomFloorCells=" + this.headroomFloorCells + " largestBuiltComponent=" + this.largestBuiltComponent + " frontier=" + this.frontier + " connectedRemaining=" + this.connectedRemaining + " entryCandidates=" + this.entryCandidates;
        }

        ProbeResult(int layer, int builtFloorCells, int headroomFloorCells, int largestBuiltComponent, int frontier2, int connectedRemaining2, int entryCandidates2, Deck remaining) {
            this.layer = layer;
            this.builtFloorCells = builtFloorCells;
            this.headroomFloorCells = headroomFloorCells;
            this.largestBuiltComponent = largestBuiltComponent;
            this.frontier = frontier2;
            this.connectedRemaining = connectedRemaining2;
            this.entryCandidates = entryCandidates2;
            this.deck = remaining;
        }
    }
}

