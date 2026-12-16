/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.TotalPriceData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class TotalPriceUtilsOptional {
    private TotalPriceUtilsOptional() {
    }

    public static Optional<TotalPriceData> getOptional(List<TotalPriceData> list, int optionalValue, long optionalValue2, long l2, boolean optionalFlag, double totalPriceBound) {
        return TotalPriceUtilsOptional.getTotalPrice(list, optionalValue, optionalValue2, l2, optionalFlag, totalPriceBound, 0);
    }

    public static Optional<TotalPriceData> getTotalPrice(List<TotalPriceData> list, int totalPriceLimit, long totalPriceLimit2, long l2, boolean totalPriceFlag, double totalPriceBound, int totalPriceLimit4) {
        if (list != null && totalPriceLimit > 0) {
            ArrayList<TotalPriceData> arrayList = new ArrayList<TotalPriceData>();
            for (TotalPriceData totalPriceData : list) {
                if (totalPriceData == null || totalPriceData.count() <= 0 || totalPriceData.totalPrice() < 0L || totalPriceLimit2 > 0L && totalPriceData.getTotalPrice() > totalPriceLimit2 || l2 > 0L && totalPriceData.totalPrice() > l2) continue;
                arrayList.add(totalPriceData);
            }
            if (arrayList.isEmpty()) {
                return Optional.empty();
            }
            if (!totalPriceFlag) {
                return arrayList.stream().min(Comparator.comparingLong(TotalPriceData::getTotalPrice).thenComparing(Comparator.comparingInt(TotalPriceData::count).reversed()).thenComparingInt(TotalPriceData::slot));
            }
            long orElse = arrayList.stream().mapToLong(obj -> ((TotalPriceData)obj).getTotalPrice()).min().orElse(Long.MAX_VALUE);
            long totalPriceLimit5 = orElse + Math.round((double)orElse * Math.max(0.0, totalPriceBound));
            long totalPriceLimit6 = totalPriceLimit4 > 0 ? (long)totalPriceLimit + (long)totalPriceLimit4 : Long.MAX_VALUE;
            ArrayList<TotalPriceData> arrayList2 = new ArrayList<TotalPriceData>();
            for (TotalPriceData totalPriceData2 : arrayList) {
                if (totalPriceData2.getTotalPrice() > totalPriceLimit5) continue;
                arrayList2.add(totalPriceData2);
            }
            Optional<TotalPriceData> minThenComparingInt = arrayList2.stream().filter(obj2 -> ((TotalPriceData)obj2).count() >= totalPriceLimit && (long)((TotalPriceData)obj2).count() <= totalPriceLimit6).min(Comparator.comparingInt(TotalPriceData::count).thenComparingLong(TotalPriceData::getTotalPrice).thenComparingInt(TotalPriceData::slot));
            if (minThenComparingInt.isPresent()) {
                return minThenComparingInt;
            }
            Optional<TotalPriceData> min2 = arrayList2.stream().filter(obj3 -> ((TotalPriceData)obj3).count() < totalPriceLimit).min(Comparator.comparingInt(TotalPriceData::count).reversed().thenComparingLong(TotalPriceData::getTotalPrice).thenComparingInt(TotalPriceData::slot));
            return min2.isPresent() ? min2 : arrayList2.stream().filter(fneed -> ((TotalPriceData)fneed).count() >= totalPriceLimit).min(Comparator.comparingInt(TotalPriceData::count).thenComparingLong(TotalPriceData::getTotalPrice).thenComparingInt(TotalPriceData::slot));
        }
        return Optional.empty();
    }

    public static Optional<TotalPriceData> getTotalPrice(List<TotalPriceData> list, int totalPriceLimit, long totalPriceLimit2, long l2, double totalPriceBound, int minCap) {
        if (list != null && totalPriceLimit > 0) {
            int maxUnitPrice2 = totalPriceLimit;
            ArrayList<TotalPriceData> arrayList = new ArrayList<TotalPriceData>();
            double maxValue = Double.MAX_VALUE;
            for (TotalPriceData totalPriceData : list) {
                if (totalPriceData == null || totalPriceData.count() <= 0 || totalPriceData.totalPrice() < 0L || totalPriceLimit2 > 0L && totalPriceData.getTotalPrice() > totalPriceLimit2 || l2 > 0L && totalPriceData.totalPrice() > l2) continue;
                maxValue = Math.min(maxValue, TotalPriceUtilsOptional.getTotalPrice(totalPriceData, maxUnitPrice2));
                if (minCap > 0 && totalPriceData.count() > minCap) continue;
                arrayList.add(totalPriceData);
            }
            if (arrayList.isEmpty()) {
                return Optional.empty();
            }
            double totalPriceLimit5 = maxValue * (1.0 + Math.max(0.0, totalPriceBound));
            return ((java.util.stream.Stream<TotalPriceData>)arrayList.stream()).filter(fneed -> TotalPriceUtilsOptional.getTotalPrice((TotalPriceData)fneed, maxUnitPrice2) <= totalPriceLimit5).min(Comparator.comparingInt((TotalPriceData totalPriceData2) -> Math.min(totalPriceData2.count(), maxUnitPrice2)).reversed().thenComparingLong(TotalPriceData::totalPrice).thenComparingInt(TotalPriceData::count).thenComparingInt(TotalPriceData::slot));
        }
        return Optional.empty();
    }

    public static double getTotalPrice(TotalPriceData totalPriceData, int totalPriceBound) {
        return (double)totalPriceData.totalPrice() / (double)Math.max(1, Math.min(totalPriceData.count(), Math.max(1, totalPriceBound)));
    }
}

