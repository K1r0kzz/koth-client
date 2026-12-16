/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CleanerInventoryUtils {
    public static List<Integer> getJunkKind(List<Entry> list, boolean junkKindFlag) {
        ArrayList<Integer> arrayList = new ArrayList<Integer>();
        for (Entry entry : list) {
            if (!entry.junk() || !CleanerInventoryUtils.canSlotKeep(entry)) continue;
            CleanerInventoryUtils.handle(arrayList, entry.slot());
        }
        if (junkKindFlag) {
            LinkedHashMap<Object, Object> linkedHashMap = new LinkedHashMap<Object, Object>();
            for (Entry groupParseData : list) {
                if (groupParseData.kind() < 0 || groupParseData.junk()) continue;
                ((List)linkedHashMap.computeIfAbsent(groupParseData.kind(), obj -> new ArrayList())).add(groupParseData);
            }
            for (List list2 : (Iterable<List>)(Object)(linkedHashMap.values())) {
                list2.sort(Comparator.comparingDouble(Entry::score).reversed());
                ArrayList<Entry> arrayList2 = new ArrayList<Entry>(list2.size());
                for (Entry entry3 : (Iterable<Entry>)(Object)(list2)) {
                    if (CleanerInventoryUtils.canSlotKeep(entry3) && CleanerInventoryUtils.canDurability(entry3, arrayList2)) {
                        CleanerInventoryUtils.handle(arrayList, entry3.slot());
                        continue;
                    }
                    arrayList2.add(entry3);
                }
            }
        }
        arrayList.sort(Comparator.comparingInt(CleanerInventoryUtils::getValue));
        return arrayList;
    }

    private static boolean canSlotKeep(Entry entry) {
        return !entry.keep() && entry.slot() >= 0 && entry.slot() < 36;
    }

    private static void handle(List<Integer> list, int cleanerInventoryValue) {
        if (!list.contains(cleanerInventoryValue)) {
            list.add(cleanerInventoryValue);
        }
    }

    public static int getValue(int cleanerInventoryValue) {
        return cleanerInventoryValue < 9 ? 100 + cleanerInventoryValue : cleanerInventoryValue;
    }

    public static boolean canEnchantsCurses(Entry entry, Entry entry2) {
        if (entry.base() < entry2.base() - 1.0E-6) {
            return false;
        }
        for (Map.Entry<String, Integer> entryItem : entry2.enchants().entrySet()) {
            if (entry.enchants().getOrDefault(entryItem.getKey(), 0) >= entryItem.getValue()) continue;
            return false;
        }
        for (Map.Entry<String, Integer> entry4 : entry.curses().entrySet()) {
            if (entry2.curses().getOrDefault(entry4.getKey(), 0) >= entry4.getValue()) continue;
            return false;
        }
        return true;
    }

    private static boolean canDurability(Entry entry, List<Entry> list) {
        for (Entry entry2 : list) {
            if (!(entry2.durability() >= 0.1) || !CleanerInventoryUtils.canEnchantsCurses(entry2, entry)) continue;
            return true;
        }
        return false;
    }

    private CleanerInventoryUtils() {
    }

    public record Entry(int slot, int kind, double score, boolean keep, boolean junk, double durability, double base, Map<String, Integer> enchants, Map<String, Integer> curses) {
        public Entry(int kind, int junk, double slot, boolean keep, boolean durability, double score) {
            this(kind, junk, slot, keep, durability, score, slot, Map.of(), Map.of());
        }
    }
}

