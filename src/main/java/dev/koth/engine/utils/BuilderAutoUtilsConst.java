/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

public final class BuilderAutoUtilsConst {
    public static <K> boolean isDeficitEmpty(Map<K, Integer> map, Map<K, Integer> map2) {
        return BuilderAutoUtilsConst.getPositiveDifference(map, map2).isEmpty();
    }

    public static <K> int mergeMaxCounts(Map<K, Integer> map, Map<K, Integer> map2) {
        int builderAutoCounter = 0;
        for (Map.Entry<K, Integer> entry : map2.entrySet()) {
            Integer integer = map.get(entry.getKey());
            if (integer != null && integer >= entry.getValue()) continue;
            map.put(entry.getKey(), entry.getValue());
            ++builderAutoCounter;
        }
        return builderAutoCounter;
    }

    private BuilderAutoUtilsConst() {
    }

    public static <K> int fillCountsWithinStackBudget(Map<K, Integer> map, Map<K, Integer> map2, int builderAutoBound, ToIntFunction<K> toIntFunction) {
        int builderAutoCounter = 0;
        int maxMaxStack = Math.max(0, builderAutoBound);
        for (Map.Entry<K, Integer> entry : map2.entrySet()) {
            int builderAutoValue;
            int builderAutoLimit;
            int orDefault = map.getOrDefault(entry.getKey(), 0);
            if (orDefault >= (builderAutoLimit = entry.getValue().intValue())) continue;
            int maxApplyAsInt = Math.max(1, toIntFunction.applyAsInt(entry.getKey()));
            int builderAutoValue2 = (builderAutoLimit + maxApplyAsInt - 1) / maxApplyAsInt;
            int deltaVar = builderAutoValue2 - (builderAutoValue = (orDefault + maxApplyAsInt - 1) / maxApplyAsInt);
            if (deltaVar <= maxMaxStack) {
                map.put(entry.getKey(), builderAutoLimit);
                maxMaxStack -= deltaVar;
                ++builderAutoCounter;
            } else {
                int spotBound = (builderAutoValue + maxMaxStack) * maxApplyAsInt;
                if (spotBound > orDefault) {
                    map.put(entry.getKey(), Math.min(builderAutoLimit, spotBound));
                    ++builderAutoCounter;
                }
                maxMaxStack = 0;
            }
            if (maxMaxStack != 0 || deltaVar <= 0 || map.getOrDefault(entry.getKey(), 0) >= builderAutoLimit) continue;
            break;
        }
        return builderAutoCounter;
    }

    public static <K> LinkedHashMap<K, Integer> countFirstElements(List<K> list, int builderAutoBound) {
        LinkedHashMap<K, Object> linkedHashMap = new LinkedHashMap<K, Object>();
        int builderAutoLimit = Math.max(0, Math.min(builderAutoBound, list == null ? 0 : list.size()));
        for (int i = 0; i < builderAutoLimit; ++i) {
            K ownerKey = list.get(i);
            if (ownerKey == null) continue;
            linkedHashMap.merge(ownerKey, 1, (obj, obj2) -> Integer.sum((Integer)obj, (Integer)obj2));
        }
        return (LinkedHashMap)linkedHashMap;
    }

    public static <K> LinkedHashMap<K, Integer> getPositiveDifference(Map<K, Integer> map, Map<K, Integer> map2) {
        LinkedHashMap<K, Integer> linkedHashMap = new LinkedHashMap<K, Integer>();
        for (Map.Entry<K, Integer> entry : map.entrySet()) {
            int builderAutoLimit = entry.getValue() - map2.getOrDefault(entry.getKey(), 0);
            if (builderAutoLimit <= 0) continue;
            linkedHashMap.put(entry.getKey(), builderAutoLimit);
        }
        return linkedHashMap;
    }
}

