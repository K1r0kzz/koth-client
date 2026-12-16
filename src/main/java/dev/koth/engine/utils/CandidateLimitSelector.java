/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class CandidateLimitSelector {
    public static boolean isWithinWindow(long builderAutoValue, long builderAutoValue2, int builderAutoLimit) {
        return builderAutoLimit > 0 && builderAutoValue - builderAutoValue2 < (long)builderAutoLimit;
    }

    public static boolean hasEnoughLimit(boolean builderAutoFlag, int builderAutoLimit) {
        return builderAutoFlag && builderAutoLimit >= 2;
    }

    public static int getBonusForLimit(int builderAutoLimit) {
        return builderAutoLimit >= 3 ? 200 : 0;
    }

    private CandidateLimitSelector() {
    }

    public static List<Cand> selectNearestCandidates(List<Cand> list, Object obj, int builderAutoLimit) {
        ArrayList<Cand> arrayList = new ArrayList<Cand>();
        if (list != null && !list.isEmpty() && builderAutoLimit > 0) {
            ArrayList<Cand> arrayList2 = new ArrayList<Cand>(list);
            arrayList2.sort(Comparator.comparingDouble(Cand::dist2).thenComparingLong(Cand::key));
            Object obj2 = null;
            if (obj != null) {
                for (Cand cand : arrayList2) {
                    if (!obj.equals(cand.item())) continue;
                    obj2 = obj;
                    break;
                }
            }
            if (obj2 == null) {
                obj2 = arrayList2.get(0).item();
            }
            for (Cand totalPriceData : arrayList2) {
                if (arrayList.size() >= builderAutoLimit) break;
                if (!obj2.equals(totalPriceData.item())) continue;
                arrayList.add(totalPriceData);
            }
            return arrayList;
        }
        return arrayList;
    }

    public record Cand(long key, Object item, double dist2) {
    }
}

