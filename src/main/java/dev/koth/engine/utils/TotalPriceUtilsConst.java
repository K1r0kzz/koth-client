/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.TotalPriceData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class TotalPriceUtilsConst {
    public static boolean canFlag(TotalPriceData totalPriceData) {
        return totalPriceData != null && totalPriceData.count() >= 16;
    }

    public static Plan getTotalPrice(List<TotalPriceData> list, int totalPriceLimit, long totalPriceLimit2, double totalPriceBound, int totalPriceValue) {
        ArrayList<TotalPriceData> arrayList = new ArrayList<TotalPriceData>();
        if (list != null) {
            for (TotalPriceData totalPriceData : list) {
                if (totalPriceData == null || totalPriceData.count() <= 0 || totalPriceData.totalPrice() < 0L || totalPriceLimit2 > 0L && totalPriceData.getTotalPrice() > totalPriceLimit2) continue;
                arrayList.add(totalPriceData);
            }
        }
        if (totalPriceLimit > 0 && !arrayList.isEmpty()) {
            long orElse = arrayList.stream().mapToLong(obj -> ((TotalPriceData)obj).getTotalPrice()).min().orElse(Long.MAX_VALUE);
            long totalPriceLimit3 = orElse + Math.round((double)orElse * Math.max(0.0, totalPriceBound));
            ArrayList<TotalPriceData> arrayList2 = new ArrayList<TotalPriceData>();
            for (TotalPriceData totalPriceData2 : arrayList) {
                if (totalPriceData2.getTotalPrice() > totalPriceLimit3) continue;
                arrayList2.add(totalPriceData2);
            }
            arrayList2.sort(Comparator.comparingInt(TotalPriceData::count).reversed().thenComparingLong(TotalPriceData::getTotalPrice).thenComparingInt(TotalPriceData::slot));
            ArrayList<TotalPriceData> arrayList3 = new ArrayList<TotalPriceData>();
            int totalPriceTotal = 0;
            long totalPriceTotal2 = 0L;
            int totalPriceValue2 = totalPriceValue < 0 ? 0 : totalPriceValue;
            for (TotalPriceData totalPriceData3 : arrayList2) {
                if (totalPriceTotal >= totalPriceLimit) break;
                if (totalPriceTotal + totalPriceData3.count() > totalPriceLimit + totalPriceValue2) continue;
                arrayList3.add(totalPriceData3);
                totalPriceTotal += totalPriceData3.count();
                totalPriceTotal2 += totalPriceData3.totalPrice();
            }
            if (totalPriceTotal < totalPriceLimit) {
                TotalPriceData downOffset4 = null;
                for (TotalPriceData downOffset : arrayList2) {
                    if (arrayList3.contains(downOffset) || totalPriceTotal + downOffset.count() < totalPriceLimit || downOffset4 != null && downOffset.count() >= downOffset4.count() && (downOffset.count() != downOffset4.count() || downOffset.getTotalPrice() >= downOffset4.getTotalPrice())) continue;
                    downOffset4 = downOffset;
                }
                if (downOffset4 != null) {
                    arrayList3.add(downOffset4);
                    totalPriceTotal += downOffset4.count();
                    totalPriceTotal2 += downOffset4.totalPrice();
                }
            }
            return new Plan(arrayList3, totalPriceTotal, arrayList3.size(), totalPriceTotal2, Math.max(0, totalPriceTotal - totalPriceLimit));
        }
        return new Plan(List.of(), 0, 0, 0L, 0);
    }

    private TotalPriceUtilsConst() {
    }

    public record Plan(List<TotalPriceData> listings, int items, int transactions, long price, int overbuy) {
        public String formatOverbuyTransactions() {
            return "transactions=" + this.transactions + " items=" + this.items + " price=" + this.price + " overbuy=" + this.overbuy;
        }

        public boolean isEmpty() {
            return this.listings.isEmpty();
        }
    }
}

