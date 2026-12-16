/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.LongFunction;
import java.util.function.LongToDoubleFunction;

public final class GridAStarSearch {
    private static List<Long> reconstructPath(Map<Long, Long> map, long blockPosValue, long totalPriceData) {
        ArrayList<Long> arrayList = new ArrayList<Long>();
        long blockPosValue2 = blockPosValue;
        while (blockPosValue2 != totalPriceData) {
            arrayList.add(blockPosValue2);
            Long start2 = map.get(blockPosValue2);
            if (start2 == null) break;
            blockPosValue2 = start2;
        }
        arrayList.add(totalPriceData);
        Collections.reverse(arrayList);
        return arrayList;
    }

    private GridAStarSearch() {
    }

    public static Result searchPath(long costValue, Set<Long> set, int costLimit, double costFactor, LongFunction<long[]> longFunction, StepCost stepCost, LongToDoubleFunction longToDoubleFunction) {
        if (set.isEmpty()) {
            return new Result(0L, null, 0, false, 0);
        }
        if (set.contains(costValue)) {
            return new Result(costValue, List.of(Long.valueOf(costValue)), 0, false, 0);
        }
        HashMap<Long, Long> hashMap = new HashMap<Long, Long>();
        HashMap<Long, Double> hashMap2 = new HashMap<Long, Double>();
        HashSet<Long> hashSet = new HashSet<Long>();
        PriorityQueue<Object> priorityQueue = new PriorityQueue<Object>(Comparator.comparingDouble(obj -> Double.longBitsToDouble(((long[])obj)[1])));
        hashMap2.put(costValue, 0.0);
        priorityQueue.add(new long[]{costValue, Double.doubleToLongBits(costFactor * longToDoubleFunction.applyAsDouble(costValue))});
        int costCounter = 0;
        while (!priorityQueue.isEmpty() && costCounter++ < costLimit) {
            long blockPosValue = ((long[])priorityQueue.poll())[0];
            if (set.contains(blockPosValue)) {
                return new Result(blockPosValue, GridAStarSearch.reconstructPath(hashMap, blockPosValue, costValue), costCounter, false, priorityQueue.size());
            }
            if (!hashSet.add(blockPosValue)) continue;
            double orDefault = hashMap2.getOrDefault(blockPosValue, (Double)Double.MAX_VALUE);
            for (long tickx : longFunction.apply(blockPosValue)) {
                double finish;
                if (hashSet.contains(tickx) || !((finish = orDefault + stepCost.cost(blockPosValue, tickx)) < hashMap2.getOrDefault(tickx, (Double)Double.MAX_VALUE))) continue;
                hashMap.put(tickx, blockPosValue);
                hashMap2.put(tickx, finish);
                priorityQueue.add(new long[]{tickx, Double.doubleToLongBits(finish + costFactor * longToDoubleFunction.applyAsDouble(tickx))});
            }
        }
        long[] longs = new long[hashSet.size() + priorityQueue.size()];
        int costCounter2 = 0;
        Iterator iterator = hashSet.iterator();
        while (iterator.hasNext()) {
            long l = (Long)iterator.next();
            longs[costCounter2++] = l;
        }
        for (long[] lArray : (Iterable<long[]>)(Object)(priorityQueue)) {
            longs[costCounter2++] = lArray[0];
        }
        return new Result(0L, null, Math.min(costCounter, costLimit), !priorityQueue.isEmpty(), priorityQueue.size(), longs);
    }

    public record Result(long goal, List<Long> path, int expanded, boolean budgetExhausted, int openRemaining, long[] footprint) {
        public Result(long openRemaining, List<Long> goal, int budgetExhausted, boolean path, int expanded) {
            this(openRemaining, goal, budgetExhausted, path, expanded, null);
        }

        public boolean isPath() {
            return this.path != null;
        }
    }

    public static interface StepCost {
        public double cost(long var1, long var3);
    }
}

