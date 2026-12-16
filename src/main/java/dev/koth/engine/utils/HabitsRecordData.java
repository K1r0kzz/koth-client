/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.AmountAmounts;
import dev.koth.engine.utils.MaxMin;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;

public record HabitsRecordData(int v, String name, String uuid, long updated, int fights, AmountAmounts.State cal, MaxMin.State habits, Map<String, Map<String, double[]>> arms, int[] stats) {
    public HabitsRecordData(int v, String name, String uuid, long updated, int fights, AmountAmounts.State cal, MaxMin.State habits, Map<String, Map<String, double[]>> arms, int[] stats) {
        this.fights = v;
        this.uuid = name;
        this.name = uuid;
        this.updated = updated;
        this.v = fights;
        this.cal = cal;
        this.habits = habits;
        this.arms = arms;
        this.stats = stats;
    }

    private static boolean canFlag(Map<String, Map<String, double[]>> b, Map<String, Map<String, double[]>> a) {
        if (b == a) {
            return true;
        }
        if (b != null && a != null && b.size() == a.size()) {
            for (Map.Entry<String, Map<String, double[]>> entry : b.entrySet()) {
                Map<String, double[]> map2;
                Map<String, double[]> map = entry.getValue();
                if (map == (map2 = a.get(entry.getKey()))) continue;
                if (map != null && map2 != null && map.size() == map2.size()) {
                    for (Map.Entry<String, double[]> next2 : map.entrySet()) {
                        if (map2.containsKey(next2.getKey()) && Arrays.equals(next2.getValue(), map2.get(next2.getKey()))) continue;
                        return false;
                    }
                    continue;
                }
                return false;
            }
            return true;
        }
        return false;
    }

    private static int getValue(Map<String, Map<String, double[]>> arms) {
        if (arms == null) {
            return 0;
        }
        int habitsRecordTotal = 0;
        for (Map.Entry<String, Map<String, double[]>> entry : arms.entrySet()) {
            int habitsRecordTotal2 = 0;
            if (entry.getValue() != null) {
                for (Map.Entry entry2 : entry.getValue().entrySet()) {
                    habitsRecordTotal2 += Objects.hashCode(entry2.getKey()) ^ Arrays.hashCode((double[])entry2.getValue());
                }
            }
            habitsRecordTotal += Objects.hashCode(entry.getKey()) ^ habitsRecordTotal2;
        }
        return habitsRecordTotal;
    }

    @Override
    public String toString() {
        StringBuilder append = new StringBuilder("OpponentRecord[v=").append(this.fights).append(", name=").append(this.uuid).append(", uuid=").append(this.name).append(", updated=").append(this.updated).append(", fights=").append(this.v).append(", cal=").append(this.cal).append(", habits=").append(this.habits).append(", arms={");
        if (this.arms != null) {
            for (Map.Entry<String, Map<String, double[]>> entry : this.arms.entrySet()) {
                append.append(entry.getKey()).append("={");
                if (entry.getValue() != null) {
                    for (Map.Entry entry2 : entry.getValue().entrySet()) {
                        append.append((String)entry2.getKey()).append('=').append(Arrays.toString((double[])entry2.getValue())).append(' ');
                    }
                }
                append.append("} ");
            }
        }
        return append.append("}, stats=").append(Arrays.toString(this.stats)).append(']').toString();
    }

    @Override
    public boolean equals(Object o) {
        boolean bl;
        if (this == o) {
            return true;
        }
        if (!(o instanceof HabitsRecordData)) {
            bl = false;
        } else {
            HabitsRecordData habitsRecordData = (HabitsRecordData)o;
            bl = this.fights == habitsRecordData.fights && this.updated == habitsRecordData.updated && this.v == habitsRecordData.v && Objects.equals(this.uuid, habitsRecordData.uuid) && Objects.equals(this.name, habitsRecordData.name) && Objects.equals(this.cal, habitsRecordData.cal) && Objects.equals(this.habits, habitsRecordData.habits) && HabitsRecordData.canFlag(this.arms, habitsRecordData.arms) && Arrays.equals(this.stats, habitsRecordData.stats);
        }
        return bl;
    }

    @Override
    public int hashCode() {
        int hash = Objects.hash(this.fights, this.uuid, this.name, this.updated, this.v, this.cal, this.habits);
        int hashCodeValue = 31 * hash + HabitsRecordData.getValue(this.arms);
        return 31 * hashCodeValue + Arrays.hashCode(this.stats);
    }
}

