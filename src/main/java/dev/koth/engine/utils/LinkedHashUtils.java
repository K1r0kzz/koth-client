/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public final class LinkedHashUtils {
    private LinkedHashUtils() {
    }

    public static Assignment getInstance(Map<Long, ? extends List<Long>> map, Metrics metrics, int linkedHashLimit) {
        if (map != null && !map.isEmpty() && linkedHashLimit > 0) {
            LinkedHashMap<Object, Object> linkedHashMap = new LinkedHashMap<Object, Object>();
            ArrayList<Long> arrayList = new ArrayList<Long>(map.keySet());
            arrayList.sort(Long::compare);
            Iterator iterator = arrayList.iterator();
            while (iterator.hasNext()) {
                long linkedHashValue = (Long)iterator.next();
                List<Long> standsbytarget = map.get(linkedHashValue);
                if (standsbytarget == null) continue;
                ArrayList<Long> arrayList2 = new ArrayList<Long>(standsbytarget);
                arrayList2.sort(Long::compare);
                Iterator iterator2 = arrayList2.iterator();
                while (iterator2.hasNext()) {
                    long finisherOpenerType = (Long)iterator2.next();
                    ((LinkedHashSet)linkedHashMap.computeIfAbsent(finisherOpenerType, obj -> new LinkedHashSet())).add(linkedHashValue);
                }
            }
            if (linkedHashMap.isEmpty()) {
                return Assignment.INSTANCE;
            }
            LinkedHashSet<Long> linkedHashSet = new LinkedHashSet<Long>(arrayList);
            LinkedHashMap<Long, Long> linkedHashMap2 = new LinkedHashMap<Long, Long>();
            ArrayList<Long> arrayList3 = new ArrayList<Long>();
            LinkedHashMap<Long, Integer> linkedHashMap3 = new LinkedHashMap<Long, Integer>();
            long metricsValue = 0L;
            boolean linkedHashFlag = false;
            while (!linkedHashSet.isEmpty() && arrayList3.size() < linkedHashLimit) {
                long totalPriceData = 0L;
                int finish = 0;
                boolean linkedHashFlag2 = false;
                double maxValue = Double.MAX_VALUE;
                for (Map.Entry entry : linkedHashMap.entrySet()) {
                    long squaredDistanceValue = (Long)entry.getKey();
                    int linkedHashCounter = 0;
                    Iterator iterator3 = ((LinkedHashSet)entry.getValue()).iterator();
                    while (iterator3.hasNext()) {
                        long tickx = (Long)iterator3.next();
                        if (!linkedHashSet.contains(tickx)) continue;
                        ++linkedHashCounter;
                    }
                    if (linkedHashCounter == 0) continue;
                    boolean linkedHashFlag3 = linkedHashFlag && metrics.isWithinAnchorSpacing(metricsValue, squaredDistanceValue);
                    double squaredDistance = metrics.getSquaredDistanceToBuilder(squaredDistanceValue);
                    boolean linkedHashFlag4 = linkedHashCounter > finish || linkedHashCounter == finish && linkedHashFlag3 && !linkedHashFlag2 || linkedHashCounter == finish && linkedHashFlag3 == linkedHashFlag2 && squaredDistance < maxValue || linkedHashCounter == finish && linkedHashFlag3 == linkedHashFlag2 && squaredDistance == maxValue && Long.compare(squaredDistanceValue, totalPriceData) < 0;
                    if (!linkedHashFlag4) continue;
                    totalPriceData = squaredDistanceValue;
                    finish = linkedHashCounter;
                    linkedHashFlag2 = linkedHashFlag3;
                    maxValue = squaredDistance;
                }
                if (finish == 0) break;
                arrayList3.add(totalPriceData);
                linkedHashMap3.put(totalPriceData, finish);
                Iterator iterator4 = ((LinkedHashSet)linkedHashMap.get(totalPriceData)).iterator();
                while (iterator4.hasNext()) {
                    long l = (Long)iterator4.next();
                    if (!linkedHashSet.remove(l)) continue;
                    linkedHashMap2.put(l, totalPriceData);
                }
                metricsValue = totalPriceData;
                linkedHashFlag = true;
            }
            return new Assignment(linkedHashMap2, arrayList3, linkedHashMap3);
        }
        return Assignment.INSTANCE;
    }

    public record Assignment(Map<Long, Long> anchorByTarget, List<Long> anchors, Map<Long, Integer> coverage) {
        public static final Assignment INSTANCE = new Assignment(Map.of(), List.of(), Map.of());

        public Assignment {
            anchorByTarget = Map.copyOf(anchorByTarget == null ? Map.of() : anchorByTarget);
            anchors = List.copyOf(anchors == null ? List.of() : anchors);
            coverage = Map.copyOf(coverage == null ? Map.of() : coverage);
        }
    }

    public static interface Metrics {
        public boolean isWithinAnchorSpacing(long var1, long var3);

        public double getSquaredDistanceToBuilder(long var1);
    }
}

