/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.CraftedExcavation;
import dev.koth.engine.utils.ExcavationCluster;
import dev.koth.engine.utils.ExcavationCraftedType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class DivPenUtilsConst {
    public static int getCraftedExcavation(List<CraftedExcavation> list) {
        ArrayList<CraftedExcavation> arrayList = new ArrayList<CraftedExcavation>();
        for (CraftedExcavation craftedExcavation : list) {
            if (craftedExcavation.excavationCraftedType != ExcavationCraftedType.CRAFTED) continue;
            arrayList.add(craftedExcavation);
        }
        return DivPenUtilsConst.getValueForList(arrayList) + DivPenUtilsConst.getMin(arrayList) + DivPenUtilsConst.getValue(list);
    }

    public static int getMin(List<CraftedExcavation> list) {
        if (list.size() < 3) {
            return 0;
        }
        HashSet<Long> hashSet = new HashSet<Long>();
        for (CraftedExcavation craftedExcavation : list) {
            hashSet.add(DivPenUtilsConst.getTime(craftedExcavation.posX, craftedExcavation.posY, craftedExcavation.posZ));
        }
        int divPenValue = 0;
        for (CraftedExcavation craftedExcavation2 : list) {
            int divPenValue2 = divPenValue + DivPenUtilsConst.getValue(hashSet, craftedExcavation2.posX, craftedExcavation2.posY, craftedExcavation2.posZ, 1, 0, 0);
            int divPenValue3 = divPenValue2 + DivPenUtilsConst.getValue(hashSet, craftedExcavation2.posX, craftedExcavation2.posY, craftedExcavation2.posZ, 0, 1, 0);
            divPenValue = divPenValue3 + DivPenUtilsConst.getValue(hashSet, craftedExcavation2.posX, craftedExcavation2.posY, craftedExcavation2.posZ, 0, 0, 1);
        }
        return Math.min(divPenValue * 3, 12);
    }

    public static int getValue(ExcavationCluster maxCrafted) {
        return DivPenUtilsConst.getCraftedExcavation(maxCrafted.getCells());
    }

    public static int getValue(List<CraftedExcavation> list) {
        int[] ints = new int[6];
        for (CraftedExcavation craftedExcavation : list) {
            if (craftedExcavation.faceIndex < 0 || craftedExcavation.faceIndex >= 6) continue;
            int n = craftedExcavation.faceIndex;
            ints[n] = ints[n] + 1;
        }
        int divPenLimit = 0;
        for (int intsItem : ints) {
            if (intsItem <= divPenLimit) continue;
            divPenLimit = intsItem;
        }
        return divPenLimit >= 3 ? Math.min(divPenLimit, 8) : 0;
    }

    public static int getValueForList(List<CraftedExcavation> list) {
        if (list.size() < 6) {
            return 0;
        }
        HashMap<Integer, Object> hashMap = new HashMap<Integer, Object>();
        int divPenLimit = 0;
        for (CraftedExcavation craftedExcavation : list) {
            int merge = (Integer)hashMap.merge(craftedExcavation.posY, 1, (obj, obj2) -> Integer.sum((Integer)obj, (Integer)obj2));
            if (merge <= divPenLimit) continue;
            divPenLimit = merge;
        }
        return divPenLimit >= 6 ? Math.min(divPenLimit, 12) : 0;
    }

    private DivPenUtilsConst() {
    }

    private static long getTime(int divPenValue, int divPenValue2, int divPenValue3) {
        return (long)divPenValue & 0x3FFFFFFL | ((long)divPenValue3 & 0x3FFFFFFL) << 26 | (long)(divPenValue2 & 0xFFF) << 52;
    }

    private static int getValue(Set<Long> hashSet, int divPenValue, int divPenValue2, int divPenValue3, int divPenFactor, int divPenFactor2, int divPenFactor3) {
        if (hashSet.contains(DivPenUtilsConst.getTime(divPenValue - divPenFactor, divPenValue2 - divPenFactor2, divPenValue3 - divPenFactor3))) {
            return 0;
        }
        int divPenFactor4 = 1;
        while (hashSet.contains(DivPenUtilsConst.getTime(divPenValue + divPenFactor * divPenFactor4, divPenValue2 + divPenFactor2 * divPenFactor4, divPenValue3 + divPenFactor3 * divPenFactor4))) {
            ++divPenFactor4;
        }
        return divPenFactor4 >= 3 ? 1 : 0;
    }
}

