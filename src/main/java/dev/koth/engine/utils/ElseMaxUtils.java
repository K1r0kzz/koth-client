/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.ComparingUtils;
import dev.koth.engine.utils.ElseMaxData;
import dev.koth.engine.utils.FormatFakesUtils;
import dev.koth.engine.utils.MaxDataOver;
import dev.koth.engine.utils.ShardAxeType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;

public final class ElseMaxUtils {
    private static final ComparingUtils.Rules EMPTY_RULES = new ComparingUtils.Rules(0L, 0L, 0L);

    public static boolean canFlag(MaxDataOver maxDataOver, ElseMaxData elseMaxData, ComparingUtils.Rules rules, long elseValue) {
        return maxDataOver != null && elseMaxData != null ? elseMaxData.equals(ElseMaxUtils.getLeftSeconds(maxDataOver, rules, elseValue).getRanked()) : false;
    }

    private static ElseMaxData getDurabilitySeconds(ElseMaxData elseMaxData, long durabilitySecondsValue, long timeMillis) {
        long secondsLeft = FormatFakesUtils.getSecondsLeft(elseMaxData, durabilitySecondsValue, timeMillis);
        return secondsLeft == elseMaxData.secondsLeft() ? elseMaxData : new ElseMaxData(elseMaxData.kind(), elseMaxData.page(), elseMaxData.slot(), elseMaxData.name(), elseMaxData.price(), elseMaxData.maxCharge(), secondsLeft, elseMaxData.durability(), elseMaxData.fingerprint());
    }

    public static boolean canScanned(MaxDataOver maxDataOver, long scannedValue) {
        return maxDataOver == null || scannedValue - maxDataOver.scannedAtMs() > 600000L;
    }

    public static ElseMaxData getScannedAll(MaxDataOver maxDataOver, ElseMaxData elseMaxData, long scannedValue) {
        return maxDataOver != null && elseMaxData != null && maxDataOver.all().contains(elseMaxData) ? ElseMaxUtils.getDurabilitySeconds(elseMaxData, maxDataOver.scannedAtMs(), scannedValue) : elseMaxData;
    }

    public static MaxDataOver getLeftSeconds(MaxDataOver maxDataOver, ComparingUtils.Rules rules, long leftSecondsValue) {
        if (maxDataOver == null) {
            return null;
        }
        ComparingUtils.Rules rules3 = rules == null ? EMPTY_RULES : rules;
        List<ElseMaxData> all = maxDataOver.all();
        IdentityHashMap<ElseMaxData, ElseMaxData> identityHashMap = new IdentityHashMap<ElseMaxData, ElseMaxData>(all.size() * 2);
        ArrayList<ElseMaxData> arrayList = new ArrayList<ElseMaxData>(all.size());
        int leftSecondsCounter = 0;
        int leftSecondsCounter2 = 0;
        int leftSecondsCounter3 = 0;
        for (ElseMaxData elseMaxData : all) {
            ElseMaxData durabilitySeconds = ElseMaxUtils.getDurabilitySeconds(elseMaxData, maxDataOver.scannedAtMs(), leftSecondsValue);
            identityHashMap.put(durabilitySeconds, elseMaxData);
            arrayList.add(durabilitySeconds);
            if (durabilitySeconds.secondsLeft() <= 0L || durabilitySeconds.secondsLeft() < rules3.minSecondsLeft()) {
                ++leftSecondsCounter;
            }
            if (rules3.maxPrice() > 0L && durabilitySeconds.maxCharge() > rules3.maxPrice()) {
                ++leftSecondsCounter2;
            }
            if (rules3.budgetLeft() <= 0L || durabilitySeconds.maxCharge() <= rules3.budgetLeft()) continue;
            ++leftSecondsCounter3;
        }
        List<ElseMaxData> comparingMax = ComparingUtils.getComparingMax(arrayList, rules3);
        int leftSecondsLimit = Math.min(50, comparingMax.size());
        ArrayList<ElseMaxData> arrayList2 = new ArrayList<ElseMaxData>(leftSecondsLimit);
        for (int i = 0; i < leftSecondsLimit; ++i) {
            arrayList2.add((ElseMaxData)identityHashMap.get(comparingMax.get(i)));
        }
        return new MaxDataOver(maxDataOver.kind(), arrayList2, all, maxDataOver.listings(), maxDataOver.fakes(), maxDataOver.unread(), leftSecondsCounter, leftSecondsCounter2, leftSecondsCounter3, maxDataOver.pages(), maxDataOver.opened(), maxDataOver.scannedAtMs());
    }

    public static MaxDataOver getMaxDataForShardAxeTypeCollection(ShardAxeType shardAxeType, Collection<ElseMaxData> collection, int elseValue, ComparingUtils.Rules rules, int elseValue2, boolean elseFlag, long kindValue) {
        return ElseMaxUtils.getKind(shardAxeType, collection, elseValue, 0, rules, elseValue2, elseFlag, kindValue);
    }

    public static MaxDataOver getRankedListings(MaxDataOver rankedListings, ElseMaxData elseMaxData) {
        if (rankedListings != null && elseMaxData != null) {
            List<ElseMaxData> list = ElseMaxUtils.getItems(rankedListings.ranked(), elseMaxData);
            List<ElseMaxData> items2 = ElseMaxUtils.getItems(rankedListings.all(), elseMaxData);
            return list == null && items2 == null ? rankedListings : new MaxDataOver(rankedListings.kind(), list == null ? rankedListings.ranked() : list, items2 == null ? rankedListings.all() : items2, items2 == null ? rankedListings.listings() : Math.max(0, rankedListings.listings() - 1), rankedListings.fakes(), rankedListings.unread(), rankedListings.tooShort(), rankedListings.overPrice(), rankedListings.overBudget(), rankedListings.pages(), rankedListings.opened(), rankedListings.scannedAtMs());
        }
        return rankedListings;
    }

    private static List<ElseMaxData> getItems(List<ElseMaxData> list2, ElseMaxData elseMaxData) {
        int indexOf = list2.indexOf(elseMaxData);
        for (int i = 0; indexOf < 0 && i < list2.size(); ++i) {
            if (!ElseMaxUtils.canFingerprintPage(list2.get(i), elseMaxData)) continue;
            indexOf = i;
        }
        if (indexOf < 0) {
            return null;
        }
        ArrayList<ElseMaxData> arrayList = new ArrayList<ElseMaxData>(list2);
        arrayList.remove(indexOf);
        return arrayList;
    }

    private static boolean canFingerprintPage(ElseMaxData elseMaxData, ElseMaxData elseMaxData2) {
        return elseMaxData.kind() == elseMaxData2.kind() && elseMaxData.page() == elseMaxData2.page() && elseMaxData.slot() == elseMaxData2.slot() && elseMaxData.fingerprint() != null && elseMaxData.fingerprint().equals(elseMaxData2.fingerprint());
    }

    private ElseMaxUtils() {
    }

    public static MaxDataOver getKind(ShardAxeType shardAxeType, Collection<ElseMaxData> collection, int kindBound, int rocketsBuyBound, ComparingUtils.Rules rules, int kindBound3, boolean kindFlag, long kindValue) {
        ArrayList<ElseMaxData> arrayList = new ArrayList<ElseMaxData>();
        if (collection != null) {
            for (ElseMaxData elseMaxData : collection) {
                if (elseMaxData == null || elseMaxData.kind() != shardAxeType) continue;
                arrayList.add(elseMaxData);
            }
        }
        MaxDataOver maxDataOver = new MaxDataOver(shardAxeType, List.of(), arrayList, arrayList.size(), Math.max(0, kindBound), Math.max(0, rocketsBuyBound), 0, 0, 0, Math.max(0, kindBound3), kindFlag, kindValue);
        return ElseMaxUtils.getLeftSeconds(maxDataOver, rules, kindValue);
    }
}

