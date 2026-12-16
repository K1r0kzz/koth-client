/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.DepsReasonData;
import dev.koth.engine.utils.ProofSupportUtils;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.function.LongPredicate;
import java.util.function.LongUnaryOperator;

public record ScopeAssetsData(long target, long[] workspaceCells, long[] assetCells) {
    public ScopeAssetsData {
        workspaceCells = workspaceCells == null ? new long[]{} : (long[])workspaceCells.clone();
        assetCells = assetCells == null ? new long[]{} : (long[])assetCells.clone();
    }

    private static long getTime(long packed) {
        return ProofSupportUtils.getTime(ProofSupportUtils.getValueInt(packed), ProofSupportUtils.getValue(packed) - 1, ProofSupportUtils.getValueForLong(packed));
    }

    private static long getTimeForLong(long packed) {
        return ProofSupportUtils.getTime(ProofSupportUtils.getValueInt(packed), ProofSupportUtils.getValue(packed) + 1, ProofSupportUtils.getValueForLong(packed));
    }

    public static ScopeAssetsData getScopeAssetsData(long target, Collection<Long> candidateStands, LongPredicate ownedTemp) {
        LinkedHashSet<Long> linkedHashSet = new LinkedHashSet<Long>();
        linkedHashSet.add(target);
        if (candidateStands != null) {
            for (long scopeAssetsValue : candidateStands) {
                linkedHashSet.add(scopeAssetsValue);
                linkedHashSet.add(ScopeAssetsData.getTimeForLong(scopeAssetsValue));
            }
        }
        LinkedHashSet<Long> in = new LinkedHashSet<Long>();
        Iterator iterator = linkedHashSet.iterator();
        while (iterator.hasNext()) {
            long packed = (Long)iterator.next();
            in.add(ScopeAssetsData.getTime(packed));
            if (ownedTemp == null || !ownedTemp.test(packed)) continue;
            in.add(packed);
        }
        return new ScopeAssetsData(target, ScopeAssetsData.getTimes(linkedHashSet), ScopeAssetsData.getTimes(in));
    }

    private static long[] getTimes(Collection<Long> in) {
        long[] longs = new long[in.size()];
        int scopeAssetsCounter = 0;
        for (long scopeAssetsValue : in) {
            longs[scopeAssetsCounter++] = scopeAssetsValue;
        }
        return longs;
    }

    public boolean canWorkspaceCells(long cell) {
        for (long workspaceCellsValue : this.workspaceCells) {
            if (workspaceCellsValue != cell) continue;
            return true;
        }
        return false;
    }

    public int getWorkspaceCells() {
        return this.workspaceCells.length;
    }

    public String getFormat() {
        return String.format(Locale.ROOT, "scopeCells=%d scopeAssets=%d", this.workspaceCells.length, this.assetCells.length);
    }

    public long getAssetCells(LongUnaryOperator stateOf) {
        return DepsReasonData.packStateKey(this.assetCells, stateOf);
    }
}

