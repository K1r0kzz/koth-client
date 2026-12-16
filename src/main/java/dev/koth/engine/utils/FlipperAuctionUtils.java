/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.TotalPriceData;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public final class FlipperAuctionUtils {
    private static long clampPercent(int flipperAuctionLimit) {
        if (flipperAuctionLimit < 0) {
            return 0L;
        }
        return flipperAuctionLimit > 100 ? 100L : (long)flipperAuctionLimit;
    }

    public static Result findFlipCandidates(List<TotalPriceData> list, Params params) {
        ArrayList<TotalPriceData> arrayList = new ArrayList<TotalPriceData>();
        if (list != null) {
            for (TotalPriceData totalPriceData : list) {
                if (totalPriceData == null || totalPriceData.count() <= 0 || totalPriceData.totalPrice() < 0L) continue;
                arrayList.add(totalPriceData);
            }
        }
        if (arrayList.isEmpty()) {
            return new Result(0L, 0L, 0, List.of());
        }
        long[] longs = new long[arrayList.size()];
        for (int i = 0; i < arrayList.size(); ++i) {
            longs[i] = ((TotalPriceData)arrayList.get(i)).getTotalPrice();
        }
        long[] clone = (long[])longs.clone();
        Arrays.sort(clone);
        long pricePercentLimit = FlipperAuctionUtils.getPercentileValue(clone, params.referencePercentile());
        long pricePercentValue = clone[0];
        if (arrayList.size() >= Math.max(1, params.minListings()) && pricePercentLimit > 0L) {
            long pricePercentFactor = pricePercentLimit * (long)Math.max(0, params.resellPercent()) / 100L;
            long pricePercentValue2 = pricePercentFactor * (100L - FlipperAuctionUtils.clampPercent(params.salesTaxPercent())) / 100L;
            int maxMinReturnPercent = Math.max(0, params.minReturnPercent());
            ArrayList<Candidate> arrayList2 = new ArrayList<Candidate>();
            for (TotalPriceData totalPriceData2 : arrayList) {
                long deltaVar;
                long totalPrice = totalPriceData2.getTotalPrice();
                if (totalPrice <= 0L || params.maxUnitPrice() > 0L && totalPrice > params.maxUnitPrice() || params.budgetLeft() > 0L && totalPriceData2.totalPrice() > params.budgetLeft() || (deltaVar = pricePercentValue2 - totalPrice) <= 0L || deltaVar < params.minProfitPerItem() || deltaVar * 100L < (long)maxMinReturnPercent * totalPrice) continue;
                arrayList2.add(new Candidate(totalPriceData2.slot(), totalPriceData2.count(), totalPrice, totalPriceData2.totalPrice(), pricePercentLimit, pricePercentFactor, deltaVar, deltaVar * (long)totalPriceData2.count()));
            }
            arrayList2.sort(Comparator.comparingLong(Candidate::totalProfit).reversed().thenComparingLong(Candidate::unitPrice).thenComparingInt(Candidate::slot));
            return new Result(pricePercentLimit, pricePercentValue, arrayList.size(), arrayList2);
        }
        return new Result(pricePercentLimit, pricePercentValue, arrayList.size(), List.of());
    }

    static long getPercentileValue(long[] flipperAuctionValues, double flipperAuctionBound) {
        if (flipperAuctionValues != null && flipperAuctionValues.length != 0) {
            double flipperAuctionValue = Math.max(0.0, Math.min(100.0, flipperAuctionBound));
            int index = (int)Math.round(flipperAuctionValue / 100.0 * (double)(flipperAuctionValues.length - 1));
            if (index < 0) {
                index = 0;
            }
            if (index >= flipperAuctionValues.length) {
                index = flipperAuctionValues.length - 1;
            }
            return flipperAuctionValues[index];
        }
        return 0L;
    }

    private FlipperAuctionUtils() {
    }

    public record Result(long referenceUnit, long floorUnit, int pricedListings, List<Candidate> candidates) {
        public Candidate getBestCandidate() {
            return this.candidates.isEmpty() ? null : this.candidates.get(0);
        }

        public boolean hasCandidates() {
            return !this.candidates.isEmpty();
        }
    }

    public record Params(double referencePercentile, int minListings, int minReturnPercent, long maxUnitPrice, long budgetLeft, int resellPercent, long minProfitPerItem, int salesTaxPercent) {
    }

    public record Candidate(int slot, int count, long unitPrice, long totalPrice, long referenceUnit, long resellUnit, long profitPerItem, long totalProfit) {
    }
}

