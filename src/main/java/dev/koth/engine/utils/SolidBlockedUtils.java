/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.FacingSingleUtils;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public final class SolidBlockedUtils {
    private SolidBlockedUtils() {
    }

    public static List<long[]> getItems(List<long[]> list, int solidBlockedValue, Solid solid, Blocked blocked) {
        LinkedHashSet<Long> linkedHashSet = new LinkedHashSet<Long>();
        ArrayList<long[]> arrayList = new ArrayList<long[]>();
        for (long[] solidBlockedValues : list) {
            List<long[]> solidBlocked = SolidBlockedUtils.getSolidBlocked((int)solidBlockedValues[0], (int)solidBlockedValues[1], (int)solidBlockedValues[2], solidBlockedValue, solid, blocked);
            if (solidBlocked == null) continue;
            for (long[] totalPriceData : solidBlocked) {
                long packCellPosition = FacingSingleUtils.packCellPosition((int)totalPriceData[0], (int)totalPriceData[1], (int)totalPriceData[2]);
                if (!linkedHashSet.add(packCellPosition)) continue;
                arrayList.add(totalPriceData);
            }
        }
        arrayList.sort((obj, obj2) -> Long.compare(((long[])obj)[1], ((long[])obj2)[1]));
        return arrayList;
    }

    public static List<long[]> getSolidBlocked(int solidBlockedValue, int solidBlockedLimit, int solidBlockedValue2, int supportIslandValue, Solid solid, Blocked blocked) {
        if (solid.isSolid(solidBlockedValue, solidBlockedLimit, solidBlockedValue2)) {
            return List.of();
        }
        for (int i = 1; i <= supportIslandValue; ++i) {
            int solidBlockedValue3 = solidBlockedLimit - i;
            if (!solid.isSolid(solidBlockedValue, solidBlockedValue3, solidBlockedValue2)) continue;
            ArrayList<long[]> arrayList = new ArrayList<long[]>();
            for (int j = solidBlockedValue3 + 1; j <= solidBlockedLimit; ++j) {
                if (blocked != null && blocked.isBlocked(solidBlockedValue, j, solidBlockedValue2)) {
                    return null;
                }
                arrayList.add(new long[]{solidBlockedValue, j, solidBlockedValue2});
            }
            return arrayList;
        }
        return null;
    }

    public static long[] getTimes(int solidBlockedValue, int solidBlockedLimit, int solidBlockedValue3, int searchRadius, Solid solid, Blocked blocked) {
        List<long[]> solidBlocked = SolidBlockedUtils.getSolidBlocked(solidBlockedValue, solidBlockedLimit, solidBlockedValue3, searchRadius, solid, blocked);
        return solidBlocked != null && !solidBlocked.isEmpty() ? solidBlocked.get(0) : null;
    }

    public static interface Solid {
        public boolean isSolid(int var1, int var2, int var3);
    }

    public static interface Blocked {
        public boolean isBlocked(int var1, int var2, int var3);
    }
}

