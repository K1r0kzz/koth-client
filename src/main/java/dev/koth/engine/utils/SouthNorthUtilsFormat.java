/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.PistonStickyUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class SouthNorthUtilsFormat {
    public static final List<String> ATTACHED_EAST_ITEMS = List.of("down", "up", "north", "south", "west", "east");

    public static int getValue(int southNorthLimit, boolean southNorthFlag) {
        if (southNorthLimit >= 0 && !PistonStickyUtils.canFlag(southNorthLimit)) {
            return southNorthFlag ? PistonStickyUtils.getValue(southNorthLimit) : southNorthLimit;
        }
        return -1;
    }

    public static boolean canFlag(boolean southNorthFlag, boolean southNorthFlag2) {
        return southNorthFlag && !southNorthFlag2;
    }

    private static float getAmount(float southNorthValue) {
        float southNorthTotal = southNorthValue % 360.0f;
        if (southNorthTotal >= 180.0f) {
            southNorthTotal -= 360.0f;
        }
        if (southNorthTotal < -180.0f) {
            southNorthTotal += 360.0f;
        }
        return southNorthTotal;
    }

    public static boolean canAttachedEast(Map<String, String> map, Map<String, String> map2) {
        for (String attachedEastText : ATTACHED_EAST_ITEMS) {
            if (Boolean.parseBoolean(map.getOrDefault(attachedEastText, "false")) || !Boolean.parseBoolean(map2.getOrDefault(attachedEastText, "false"))) continue;
            return true;
        }
        return false;
    }

    public static boolean canFlag(int southNorthValue, String southNorthText) {
        boolean southNorthFlag2;
        if (southNorthText == null) {
            return true;
        }
        boolean southNorthFlag = southNorthValue == 5 || southNorthValue == 4;
        boolean bl = southNorthFlag2 = southNorthValue == 2 || southNorthValue == 3;
        return "x".equals(southNorthText) ? southNorthFlag : ("z".equals(southNorthText) ? southNorthFlag2 : false);
    }

    public static boolean canSingle(String singleText, String moneyEnoughText, boolean singleFlag) {
        return !singleFlag && !"single".equals(singleText) && "single".equals(moneyEnoughText);
    }

    private SouthNorthUtilsFormat() {
    }

    public static boolean canSingle(String singleText, String leftRightText, String singleText3, String moneyEnoughText) {
        if (singleText == null || leftRightText == null || singleText3 == null || moneyEnoughText == null) {
            return false;
        }
        return !"single".equals(leftRightText) && !"single".equals(moneyEnoughText) ? SouthNorthUtilsFormat.formatSouthNorth(singleText).equals(singleText3) && SouthNorthUtilsFormat.formatLeftRight(leftRightText).equals(moneyEnoughText) : false;
    }

    public static int getValue(SignMount signMount, int southNorthValue) {
        return switch (signMount.ordinal()) {
            default -> throw new MatchException(null, null);
            case 0 -> 0;
            case 1 -> PistonStickyUtils.getValue(southNorthValue);
            case 2 -> 1;
        };
    }

    private static String formatLeftRight(String leftRightText) {
        return switch (leftRightText) {
            case "left" -> "right";
            case "right" -> "left";
            default -> "";
        };
    }

    public static int getFloorMod(float floorModValue) {
        return Math.floorMod((int)Math.floor((floorModValue + 180.0f) / 22.5f + 0.5f), 16);
    }

    public static float getAmount(int southNorthValue) {
        int floorMod = Math.floorMod(southNorthValue, 16);
        return SouthNorthUtilsFormat.getAmount((float)floorMod * 22.5f - 180.0f);
    }

    private static String formatSouthNorth(String southNorthText) {
        return switch (southNorthText) {
            case "north" -> "south";
            case "south" -> "north";
            case "east" -> "west";
            case "west" -> "east";
            default -> "";
        };
    }

    public static List<String> getAttachedEast(Map<String, String> map, Map<String, String> map2) {
        ArrayList<String> arrayList = new ArrayList<String>();
        for (String attachedEastText : ATTACHED_EAST_ITEMS) {
            if (!Boolean.parseBoolean(map.getOrDefault(attachedEastText, "false")) || Boolean.parseBoolean(map2.getOrDefault(attachedEastText, "false"))) continue;
            arrayList.add(attachedEastText);
        }
        return arrayList;
    }

    public static String formatAscendingSouth(String ascendingSouthText) {
        if (ascendingSouthText == null) {
            return null;
        }
        return switch (ascendingSouthText) {
            case "north_south", "ascending_north", "ascending_south" -> "z";
            case "east_west", "ascending_east", "ascending_west" -> "x";
            default -> null;
        };
    }

    public static boolean canFlag(int southNorthValue, int southNorthBound) {
        return southNorthValue < Math.max(0, southNorthBound);
    }

    public static boolean canFlag(String southNorthText, String moneyEnoughText, boolean southNorthFlag) {
        if (southNorthText == null || moneyEnoughText == null) {
            return false;
        }
        if (southNorthText.equals(moneyEnoughText)) {
            return true;
        }
        if (!southNorthFlag && SouthNorthUtilsFormat.canSouthNorth(moneyEnoughText)) {
            String formatAscendingSouth2 = SouthNorthUtilsFormat.formatAscendingSouth(southNorthText);
            return formatAscendingSouth2 == null || formatAscendingSouth2.equals(SouthNorthUtilsFormat.formatAscendingSouth(moneyEnoughText));
        }
        return false;
    }

    private static boolean canSouthNorth(String southNorthText) {
        return "north_south".equals(southNorthText) || "east_west".equals(southNorthText);
    }

    public static boolean canFlag(boolean southNorthFlag, boolean southNorthFlag2, boolean southNorthFlag3, boolean southNorthFlag4, boolean southNorthFlag5) {
        return !southNorthFlag && !southNorthFlag2 && southNorthFlag3 && southNorthFlag4 && southNorthFlag5;
    }

    public static enum SignMount {
        STANDING,
        WALL,
        HANGING;

    }

    public static final class StableMismatch {
        private String stableMismatchText;
        private final int mismatchLimit;
        private int consecutiveMismatchCount;

        public void updateText() {
            this.stableMismatchText = null;
            this.consecutiveMismatchCount = 0;
        }

        public boolean canTextMax(String text, boolean stableMismatchFlag, boolean stableMismatchFlag2) {
            if (text != null && !text.isBlank() && !stableMismatchFlag2 && stableMismatchFlag) {
                if (!text.equals(this.stableMismatchText)) {
                    this.stableMismatchText = text;
                    this.consecutiveMismatchCount = 1;
                } else {
                    ++this.consecutiveMismatchCount;
                }
                return this.consecutiveMismatchCount >= this.mismatchLimit;
            }
            this.updateText();
            return false;
        }

        public StableMismatch(int stableMismatchBound) {
            this.mismatchLimit = Math.max(2, stableMismatchBound);
        }

        public int getValue() {
            return this.consecutiveMismatchCount;
        }
    }

    public static final class RailOrder {
        private static final int[] curvesTable = new int[]{0, 0, -1, 1};
        private static final int[] shapeCurvesTable = new int[]{-1, 1, 0, 0};
        private static final int ORDER_CODE_ASCENDING = 1;
        private static final int[][] shapeInts = new int[][]{{0, 1}, {2, 3}, {3, 1}, {2, 1}, {2, 0}, {3, 0}};

        private static int getShape(Rail rail, boolean shapeFlag) {
            return rail.shape() != 0 && rail.shape() != 1 ? (shapeFlag ? 1 : 0) : rail.shape();
        }

        private static List<Rail> getItems(List<Rail> list, Map<Long, Rail> map, List<Rail> list2) {
            HashMap<Long, Integer> hashMap = new HashMap<Long, Integer>();
            ArrayList<long[]> arrayList = new ArrayList<long[]>();
            ArrayList<Rail> arrayList2 = new ArrayList<Rail>(list2);
            ArrayList<Rail> arrayList3 = new ArrayList<Rail>(list2.size());
            while (!arrayList2.isEmpty()) {
                int railOrderValue = -1;
                for (int i = 0; i < arrayList2.size(); ++i) {
                    if (!RailOrder.canShapeCurves(hashMap, map, arrayList2.get(i), arrayList)) continue;
                    railOrderValue = i;
                    break;
                }
                if (railOrderValue < 0) {
                    return null;
                }
                arrayList3.add(arrayList2.remove(railOrderValue));
            }
            return RailOrder.canShape(hashMap, list) ? arrayList3 : null;
        }

        private RailOrder() {
        }

        private static int getValue(boolean railOrderFlag, boolean railOrderFlag2, boolean railOrderFlag3, boolean railOrderFlag4, boolean railOrderFlag5, int railOrderValue) {
            int railOrderValue2 = -1;
            if (railOrderFlag2 || railOrderFlag3) {
                railOrderValue2 = 0;
            }
            if (railOrderFlag4 || railOrderFlag5) {
                railOrderValue2 = 1;
            }
            if (railOrderFlag) {
                if (railOrderFlag3 && railOrderFlag5 && !railOrderFlag2 && !railOrderFlag4) {
                    railOrderValue2 = 2;
                }
                if (railOrderFlag3 && railOrderFlag4 && !railOrderFlag2 && !railOrderFlag5) {
                    railOrderValue2 = 3;
                }
                if (railOrderFlag2 && railOrderFlag4 && !railOrderFlag3 && !railOrderFlag5) {
                    railOrderValue2 = 4;
                }
                if (railOrderFlag2 && railOrderFlag5 && !railOrderFlag3 && !railOrderFlag4) {
                    railOrderValue2 = 5;
                }
            }
            return railOrderValue2 < 0 ? railOrderValue : railOrderValue2;
        }

        private static long getTime(int railOrderValue, int railOrderValue2) {
            return (long)railOrderValue << 32 | (long)railOrderValue2 & 0xFFFFFFFFL;
        }

        public static Map<Long, long[]> getMap(List<Rail> list) {
            HashMap<Long, long[]> hashMap = new HashMap<Long, long[]>();
            HashSet<Long> hashSet = new HashSet<Long>();
            TreeMap<Integer, List> treeMap = new TreeMap<Integer, List>();
            for (Rail rail : list) {
                hashSet.add(RailOrder.getTime(rail.x(), rail.y(), rail.z()));
                treeMap.computeIfAbsent(rail.y(), integer -> new ArrayList()).add(rail);
            }
            for (List list2 : treeMap.values()) {
                RailOrder.handle(list2, hashSet, hashMap);
            }
            return hashMap;
        }

        static Map<Long, Integer> getCurves(List<Rail> list, boolean curvesFlag) {
            HashMap<Long, Rail> hashMap = new HashMap<Long, Rail>();
            for (Rail rail : list) {
                hashMap.put(RailOrder.getTime(rail.x(), rail.z()), rail);
            }
            HashMap<Long, Integer> hashMap2 = new HashMap<Long, Integer>();
            for (Rail rail2 : list) {
                RailOrder.handleCurves(hashMap2, hashMap, rail2.x(), rail2.z(), rail2.curves(), RailOrder.getShape(rail2, curvesFlag), null);
            }
            HashMap<Long, Integer> hashMap3 = new HashMap<Long, Integer>();
            for (Rail rail3 : list) {
                hashMap3.put(rail3.id(), hashMap2.get(RailOrder.getTime(rail3.x(), rail3.z())));
            }
            return hashMap3;
        }

        private static boolean canShape(Map<Long, Integer> map, List<Rail> list) {
            for (Rail rail : list) {
                Integer integer = map.get(RailOrder.getTime(rail.x(), rail.z()));
                if (integer != null && integer.intValue() == rail.shape()) continue;
                return false;
            }
            return true;
        }

        private static void handle(List<Rail> list, Set<Long> set, Map<Long, long[]> map) {
            LinkedHashMap<Long, Rail> linkedHashMap = new LinkedHashMap<Long, Rail>();
            for (Rail rail : list) {
                linkedHashMap.put(RailOrder.getTime(rail.x(), rail.z()), rail);
            }
            HashSet<Long> hashSet = new HashSet<Long>();
            for (Rail rail2 : list) {
                if (!hashSet.add(RailOrder.getTime(rail2.x(), rail2.z()))) continue;
                ArrayList<Rail> arrayList = new ArrayList<Rail>();
                ArrayList<Rail> arrayList2 = new ArrayList<Rail>();
                arrayList.add(rail2);
                arrayList2.add(rail2);
                while (!arrayList2.isEmpty()) {
                    Rail rail3 = (Rail)arrayList2.remove(arrayList2.size() - 1);
                    for (int i = 0; i < 4; ++i) {
                        long railOrderValue = RailOrder.getTime(rail3.x() + curvesTable[i], rail3.z() + shapeCurvesTable[i]);
                        Rail totalPriceData = linkedHashMap.get(railOrderValue);
                        if (totalPriceData == null || !hashSet.add(railOrderValue)) continue;
                        arrayList.add(totalPriceData);
                        arrayList2.add(totalPriceData);
                    }
                }
                RailOrder.handleCurvesShape(arrayList, linkedHashMap, set, map);
            }
        }

        private static boolean canFlag(Map<Long, Integer> map, int railOrderValue, int railOrderValue2, int index) {
            int railOrderValue3 = railOrderValue + curvesTable[index];
            int railOrderValue4 = railOrderValue2 + shapeCurvesTable[index];
            if (!map.containsKey(RailOrder.getTime(railOrderValue3, railOrderValue4))) {
                return false;
            }
            int railOrderValue5 = RailOrder.getValue(map, railOrderValue3, railOrderValue4);
            return (railOrderValue5 & 1 << (index ^ 1)) != 0 || Integer.bitCount(railOrderValue5) != 2;
        }

        private static boolean canShapeCurves(Map<Long, Integer> map, Map<Long, Rail> hashMap, Rail rail, List<long[]> list) {
            int[] nArray;
            if (rail.shape() != 0 && rail.shape() != 1) {
                int[] nArray2 = new int[2];
                nArray2[0] = 0;
                nArray = nArray2;
                nArray2[1] = 1;
            } else {
                int[] nArray3 = new int[1];
                nArray = nArray3;
                nArray3[0] = rail.shape();
            }
            int[] shapeCurvesValues = nArray;
            int[] restartedClimbValues2 = null;
            for (int i = 0; i < shapeCurvesValues.length; ++i) {
                RailOrder.handleCurves(map, hashMap, rail.x(), rail.z(), rail.curves(), shapeCurvesValues[i], list);
                boolean shape = RailOrder.canShape(map, hashMap, rail.x(), rail.z());
                for (int j = 0; j < 4; ++j) {
                    shape = shape && RailOrder.canShape(map, hashMap, rail.x() + curvesTable[j], rail.z() + shapeCurvesTable[j]);
                }
                int[] restartedClimbValues = RailOrder.getValues(map, rail);
                if (!shape || restartedClimbValues2 != null && !Arrays.equals(restartedClimbValues, restartedClimbValues2)) {
                    RailOrder.handle(map, list);
                    return false;
                }
                restartedClimbValues2 = restartedClimbValues;
                if (i >= shapeCurvesValues.length - 1) continue;
                RailOrder.handle(map, list);
            }
            list.clear();
            return true;
        }

        private static int getValue(Map<Long, Integer> map, int railOrderValue, int railOrderValue2) {
            Integer index = map.get(RailOrder.getTime(railOrderValue, railOrderValue2));
            if (index == null) {
                return 0;
            }
            int railOrderValue3 = 0;
            for (int index2 : shapeInts[index]) {
                Integer integer = map.get(RailOrder.getTime(railOrderValue + curvesTable[index2], railOrderValue2 + shapeCurvesTable[index2]));
                if (integer == null || shapeInts[integer][0] != (index2 ^ 1) && shapeInts[integer][1] != (index2 ^ 1)) continue;
                railOrderValue3 |= 1 << index2;
            }
            return railOrderValue3;
        }

        private static int[] getValues(Map<Long, Integer> map, Rail rail) {
            int[] ints = new int[5];
            ints[0] = RailOrder.getValue(map, rail.x(), rail.z()) == 0 ? -2 : map.get(RailOrder.getTime(rail.x(), rail.z()));
            for (int i = 0; i < 4; ++i) {
                Integer integer = map.get(RailOrder.getTime(rail.x() + curvesTable[i], rail.z() + shapeCurvesTable[i]));
                ints[i + 1] = integer == null ? -1 : integer;
            }
            return ints;
        }

        private static boolean canShapeCurves(List<Rail> list, List<Rail> list2, Map<Long, Rail> map) {
            boolean shapeCurvesFlag = false;
            for (Rail rail : list) {
                if (rail.shape() == 0 || rail.shape() == 1) continue;
                shapeCurvesFlag = true;
            }
            for (int i = 0; i < (shapeCurvesFlag ? 2 : 1); ++i) {
                HashMap<Long, Integer> hashMap = new HashMap<Long, Integer>();
                for (Rail rail2 : list2) {
                    RailOrder.handleCurves(hashMap, map, rail2.x(), rail2.z(), rail2.curves(), RailOrder.getShape(rail2, i == 1), null);
                }
                if (RailOrder.canShape(hashMap, list)) continue;
                return false;
            }
            return true;
        }

        private static void handleCurvesShape(List<Rail> list, Map<Long, Rail> map, Set<Long> set, Map<Long, long[]> map2) {
            if (list.size() >= 2 && list.size() <= 1024) {
                for (Rail rail : list) {
                    if (rail.shape() < 0) {
                        return;
                    }
                    for (int i = 0; i < 4; ++i) {
                        for (int j = -1; j <= 1; j += 2) {
                            if (!set.contains(RailOrder.getTime(rail.x() + curvesTable[i], rail.y() + j, rail.z() + shapeCurvesTable[i]))) continue;
                            return;
                        }
                    }
                }
                boolean curvesShapeFlag = false;
                for (Rail rail2 : list) {
                    if (!rail2.curves()) continue;
                    curvesShapeFlag = true;
                    break;
                }
                if (curvesShapeFlag) {
                    ArrayList<Rail> arrayList = new ArrayList<Rail>(list);
                    ArrayList<Rail> totalPriceData = new ArrayList<Rail>(list);
                    arrayList.sort((obj, obj2) -> ((Rail)obj).x() != ((Rail)obj2).x() ? Integer.compare(((Rail)obj).x(), ((Rail)obj2).x()) : Integer.compare(((Rail)obj).z(), ((Rail)obj2).z()));
                    totalPriceData.sort((obj3, obj4) -> ((Rail)obj3).z() != ((Rail)obj4).z() ? Integer.compare(((Rail)obj3).z(), ((Rail)obj4).z()) : Integer.compare(((Rail)obj3).x(), ((Rail)obj4).x()));
                    ArrayList<Rail> arrayList3 = new ArrayList<Rail>(arrayList);
                    ArrayList<Rail> arrayList4 = new ArrayList<Rail>(totalPriceData);
                    Collections.reverse(arrayList3);
                    Collections.reverse(arrayList4);
                    ArrayList<List<Rail>> arrayList5 = new ArrayList<List<Rail>>();
                    arrayList5.add(list);
                    arrayList5.add(arrayList);
                    arrayList5.add(totalPriceData);
                    arrayList5.add(arrayList3);
                    arrayList5.add(arrayList4);
                    for (int k = 1; k <= 8; ++k) {
                        arrayList5.add(RailOrder.getItems(list, k * 7919));
                    }
                    boolean curvesShapeFlag2 = false;
                    for (List list2 : arrayList5) {
                        if (RailOrder.canShapeCurves(list, list2, map)) continue;
                        curvesShapeFlag2 = true;
                        break;
                    }
                    if (curvesShapeFlag2) {
                        List list4;
                        List<Rail> items3 = null;
                        Iterator<ArrayList<Rail>> iterator = List.of(arrayList, totalPriceData, arrayList3, arrayList4).iterator();
                        while (iterator.hasNext() && (items3 = RailOrder.getItems(list, map, list4 = (List)iterator.next())) == null) {
                        }
                        if (items3 != null) {
                            HashMap<Long, Integer> hashMap = new HashMap<Long, Integer>();
                            for (int m = 0; m < items3.size(); ++m) {
                                hashMap.put(RailOrder.getTime(items3.get(m).x(), items3.get(m).z()), m);
                            }
                            for (int p = 0; p < items3.size(); ++p) {
                                Rail rail3 = items3.get(p);
                                ArrayList<Long> arrayList6 = new ArrayList<Long>();
                                for (int q = -3; q <= 3; ++q) {
                                    for (int r = -3; r <= 3; ++r) {
                                        Integer index;
                                        if (Math.abs(q) + Math.abs(r) > 3 || q == 0 && r == 0 || (index = (Integer)hashMap.get(RailOrder.getTime(rail3.x() + q, rail3.z() + r))) == null || index >= p) continue;
                                        arrayList6.add(items3.get(index).id());
                                    }
                                }
                                long[] longs = new long[arrayList6.size()];
                                for (int s = 0; s < longs.length; ++s) {
                                    longs[s] = (Long)arrayList6.get(s);
                                }
                                map2.put(rail3.id(), longs);
                            }
                        }
                    }
                }
            }
        }

        private static boolean canShape(Map<Long, Integer> map, Map<Long, Rail> hashMap, int shapeValue, int shapeValue2) {
            Rail rail = hashMap.get(RailOrder.getTime(shapeValue, shapeValue2));
            Integer integer = map.get(RailOrder.getTime(shapeValue, shapeValue2));
            if (rail != null && integer != null) {
                int shapeValue4;
                int shapeValue3 = RailOrder.getValue(map, shapeValue, shapeValue2);
                return (shapeValue3 & ~(shapeValue4 = 1 << shapeInts[rail.shape()][0] | 1 << shapeInts[rail.shape()][1])) != 0 ? false : Integer.bitCount(shapeValue3) < 2 || integer.intValue() == rail.shape();
            }
            return true;
        }

        private static long getTime(int railOrderValue, int railOrderValue2, int railOrderValue3) {
            return (long)(railOrderValue & 0x3FFFFFF) << 38 | (long)(railOrderValue3 & 0x3FFFFFF) << 12 | (long)(railOrderValue2 & 0xFFF);
        }

        private static void handle(Map<Long, Integer> map, List<long[]> list) {
            for (int i = list.size() - 1; i >= 0; --i) {
                long[] log2 = list.get(i);
                if (log2[1] == Long.MIN_VALUE) {
                    map.remove(log2[0]);
                    continue;
                }
                map.put(log2[0], (int)log2[1]);
            }
            list.clear();
        }

        private static List<Rail> getItems(List<Rail> list, int railOrderValue) {
            ArrayList<Rail> arrayList = new ArrayList<Rail>(list);
            int comp2 = railOrderValue;
            for (int i = arrayList.size() - 1; i > 0; --i) {
                comp2 = comp2 * 1103515245 + 12345;
                int railOrderValue2 = (int)(((long)comp2 & 0xFFFFFFFFL) % (long)(i + 1));
                Rail rail = arrayList.get(i);
                arrayList.set(i, arrayList.get(railOrderValue2));
                arrayList.set(railOrderValue2, rail);
            }
            return arrayList;
        }

        private static void handleCurves(Map<Long, Integer> map, Map<Long, Rail> hashMap, int curvesValue, int curvesValue2, boolean curvesFlag, int botCrystalValue, List<long[]> list) {
            boolean curvesFlag11;
            boolean curvesFlag7;
            long obsidianIdleValue = RailOrder.getTime(curvesValue, curvesValue2);
            if (list != null) {
                list.add(new long[]{obsidianIdleValue, map.containsKey(obsidianIdleValue) ? (long)map.get(obsidianIdleValue).intValue() : Long.MIN_VALUE});
            }
            map.put(obsidianIdleValue, botCrystalValue);
            boolean canFlag2 = RailOrder.canFlag(map, curvesValue, curvesValue2, 0);
            boolean canFlag3 = RailOrder.canFlag(map, curvesValue, curvesValue2, 1);
            boolean canFlag4 = RailOrder.canFlag(map, curvesValue, curvesValue2, 2);
            boolean canFlag5 = RailOrder.canFlag(map, curvesValue, curvesValue2, 3);
            int index = -1;
            boolean curvesFlag6 = canFlag2 || canFlag3;
            boolean bl = curvesFlag7 = canFlag4 || canFlag5;
            if (curvesFlag6 && !curvesFlag7) {
                index = 0;
            }
            if (curvesFlag7 && !curvesFlag6) {
                index = 1;
            }
            boolean curvesFlag8 = canFlag3 && canFlag5;
            boolean curvesFlag9 = canFlag3 && canFlag4;
            boolean curvesFlag10 = canFlag2 && canFlag5;
            boolean bl2 = curvesFlag11 = canFlag2 && canFlag4;
            if (curvesFlag) {
                if (curvesFlag8 && !canFlag2 && !canFlag4) {
                    index = 2;
                }
                if (curvesFlag9 && !canFlag2 && !canFlag5) {
                    index = 3;
                }
                if (curvesFlag11 && !canFlag3 && !canFlag5) {
                    index = 4;
                }
                if (curvesFlag10 && !canFlag3 && !canFlag4) {
                    index = 5;
                }
            }
            if (index < 0) {
                if (curvesFlag6 && curvesFlag7) {
                    index = botCrystalValue;
                } else if (curvesFlag6) {
                    index = 0;
                } else if (curvesFlag7) {
                    index = 1;
                }
                if (curvesFlag) {
                    if (curvesFlag11) {
                        index = 4;
                    }
                    if (curvesFlag10) {
                        index = 5;
                    }
                    if (curvesFlag9) {
                        index = 3;
                    }
                    if (curvesFlag8) {
                        index = 2;
                    }
                }
            }
            if (index < 0) {
                index = botCrystalValue;
            }
            map.put(obsidianIdleValue, index);
            for (int index2 : shapeInts[index]) {
                int curvesValue6;
                long botCrystalText = RailOrder.getTime(curvesValue + curvesTable[index2], curvesValue2 + shapeCurvesTable[index2]);
                Integer integer = map.get(botCrystalText);
                if (integer == null || ((curvesValue6 = RailOrder.getValue(map, curvesValue + curvesTable[index2], curvesValue2 + shapeCurvesTable[index2])) & 1 << (index2 ^ 1)) == 0 && Integer.bitCount(curvesValue6) == 2) continue;
                int curvesValue7 = curvesValue6 | 1 << (index2 ^ 1);
                Rail rail = hashMap.get(botCrystalText);
                int curvesValue8 = RailOrder.getValue(rail != null && rail.curves(), (curvesValue7 & 1) != 0, (curvesValue7 & 2) != 0, (curvesValue7 & 4) != 0, (curvesValue7 & 8) != 0, integer);
                if (list != null) {
                    list.add(new long[]{botCrystalText, integer.intValue()});
                }
                map.put(botCrystalText, curvesValue8);
            }
        }

        public static int getSouthNorth(String southNorthText) {
            return switch (southNorthText) {
                case "north_south" -> 0;
                case "east_west" -> 1;
                case "south_east" -> 2;
                case "south_west" -> 3;
                case "north_west" -> 4;
                case "north_east" -> 5;
                default -> -1;
            };
        }

        public record Rail(long id, int x, int y, int z, boolean curves, int shape) {
        }
    }
}

