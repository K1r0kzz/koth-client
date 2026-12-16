/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.ProofSupportUtils;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongPredicate;

public final class ChangedCapability {
    private int capabilityUpdateCount;
    private int capabilityChangedCount;
    private Reopen changedCapabilityType;
    private final EnumMap<Reopen, Integer> enumMap;
    private int changedCapabilityCount;
    private final HashMap<Integer, Capability> capAllowedCapabilityMap;
    private int columnChangedCount;
    private final LinkedHashMap<Integer, LinkedHashMap<Long, Proof>> columnChangedProofMap = new LinkedHashMap();
    private int capabilityChangedValue;
    private int entryFailuresRecordedCount;
    private int entryCapabilitySuppressionCount;
    private final HashSet<Integer> topologySurfaceIntegerSet;

    private void handle(int changedCapabilityValue, long immutablePosValue, Reopen reopen) {
        Map map = this.columnChangedProofMap.get(changedCapabilityValue);
        if (map != null) {
            map.remove(immutablePosValue);
        }
        this.handleCapabilityChanged(reopen);
    }

    public int getCapabilityChangedCount() {
        return this.capabilityChangedCount;
    }

    public Reopen getChangedCapabilityType() {
        return this.changedCapabilityType;
    }

    public void handle(int changedCapabilityValue, Capability capability) {
        this.capAllowedCapabilityMap.put(changedCapabilityValue, capability);
        ++this.entryCapabilitySuppressionCount;
    }

    public int getValue(int changedCapabilityValue) {
        Map map = this.columnChangedProofMap.get(changedCapabilityValue);
        return map == null ? 0 : map.size();
    }

    public void markStrategyChanged(int changedCapabilityValue) {
        this.columnChangedProofMap.remove(changedCapabilityValue);
        this.capAllowedCapabilityMap.remove(changedCapabilityValue);
        this.topologySurfaceIntegerSet.remove(changedCapabilityValue);
    }

    public void handleTopologySurface(int topologySurfaceValue) {
        if (this.topologySurfaceIntegerSet.remove(topologySurfaceValue)) {
            this.handleCapabilityChanged(Reopen.SURFACE_TOPOLOGY_CHANGED);
        }
    }

    public int getChangedTotal() {
        int changedCapabilityTotal = 0;
        for (Map map : this.columnChangedProofMap.values()) {
            changedCapabilityTotal += map.size();
        }
        return changedCapabilityTotal;
    }

    public String getFormat() {
        return String.format(Locale.ROOT, "entryFailuresRecorded=%d entryActivationsSuppressed=%d entryFailureMemoryHits=%d entryProofRevalidations=%d live=%d entryZeroCandidateSuppressions=%d entryCapabilitySuppressions=%d entryReachabilityReopens=%d entryReopenByReason=%s", this.entryFailuresRecordedCount, this.capabilityUpdateCount, this.capabilityChangedCount, this.columnChangedCount, this.getChangedTotal(), this.changedCapabilityCount, this.entryCapabilitySuppressionCount, this.getOrDefault(Reopen.ENTRY_BASE_REACHABLE), this.getAppend());
    }

    public ChangedCapability() {
        this.capAllowedCapabilityMap = new HashMap();
        this.topologySurfaceIntegerSet = new HashSet();
        this.enumMap = new EnumMap(Reopen.class);
    }

    public Proof getProofFor(int changedCapabilityValue, long botCrystalText) {
        Map map = this.columnChangedProofMap.get(changedCapabilityValue);
        return map == null ? null : (Proof)map.get(botCrystalText);
    }

    public int getUpdateCount() {
        return this.entryFailuresRecordedCount;
    }

    public int getEntryFailureCount() {
        return this.changedCapabilityCount;
    }

    public Proof getValidProofFor(int changedCapabilityValue, long columnReaderValue, Context context) {
        Proof proof = this.getProofFor(changedCapabilityValue, columnReaderValue);
        if (proof == null) {
            return null;
        }
        Reopen columnChanged = this.getColumnChanged(changedCapabilityValue, columnReaderValue, proof, context, true);
        if (columnChanged == null) {
            ++this.capabilityChangedCount;
            return this.getProofFor(changedCapabilityValue, columnReaderValue);
        }
        this.handle(changedCapabilityValue, columnReaderValue, columnChanged);
        return null;
    }

    public int getSuppressionCount() {
        return this.columnChangedCount;
    }

    public int getColumnChangeCount() {
        return this.capabilityUpdateCount;
    }

    public void handleInstance(int changedCapabilityValue, long formatGroundAir, FailureClass failureClass, long changedCapabilityValue3, long proofsCommittedValue, Column column, int changedCapabilityValue5, int changedCapabilityBound) {
        LinkedHashMap<Long, Proof> linkedHashMap = this.columnChangedProofMap.get(changedCapabilityValue);
        if (linkedHashMap == null) {
            linkedHashMap = new LinkedHashMap();
            this.columnChangedProofMap.put(changedCapabilityValue, linkedHashMap);
            while (this.columnChangedProofMap.size() > 8) {
                Iterator<Integer> iterator = this.columnChangedProofMap.keySet().iterator();
                iterator.next();
                iterator.remove();
            }
        }
        if (linkedHashMap.put(formatGroundAir, new Proof(failureClass, changedCapabilityValue3, proofsCommittedValue, column == null ? Column.INSTANCE : column, changedCapabilityValue5, Math.max(0, changedCapabilityBound))) == null) {
            ++this.entryFailuresRecordedCount;
        }
        while (linkedHashMap.size() > 4096) {
            Iterator<Long> iterator2 = linkedHashMap.keySet().iterator();
            iterator2.next();
            iterator2.remove();
        }
    }

    public int getOrDefault(Reopen reopen) {
        return this.enumMap.getOrDefault((Object)reopen, 0);
    }

    public void handleCapabilityChanged(Reopen changedCapabilityType) {
        this.enumMap.merge(changedCapabilityType, 1, Integer::sum);
        this.changedCapabilityType = changedCapabilityType;
    }

    public void resetState() {
        ++this.capabilityUpdateCount;
    }

    public Capability getCapAllowedData(int capAllowedValue) {
        return this.capAllowedCapabilityMap.get(capAllowedValue);
    }

    private boolean canSectionColumn(Proof proof, Context context) {
        if (proof.why() == FailureClass.COLUMN_INTERSECTS_SCHEMATIC) {
            return false;
        }
        Column column = proof.column();
        for (int i = 0; i < column.sectionKeys().length; ++i) {
            if (context.clock().contentHash(column.sectionKeys()[i]) == column.sectionHashes()[i]) continue;
            return true;
        }
        return false;
    }

    public void removeStrategy(int changedCapabilityValue) {
        this.topologySurfaceIntegerSet.add(changedCapabilityValue);
        ++this.changedCapabilityCount;
    }

    public boolean isContains(int containsValue) {
        return this.topologySurfaceIntegerSet.contains(containsValue);
    }

    public void handleStrategyChanged(int strategyChangedValue, Capability capability) {
        Capability capability2 = this.capAllowedCapabilityMap.remove(strategyChangedValue);
        if (capability2 != null) {
            this.handleCapabilityChanged(capability2.strategyAllowed() != capability.strategyAllowed() ? Reopen.STRATEGY_CHANGED : Reopen.MATERIAL_CAPABILITY_CHANGED);
        }
    }

    private Reopen getColumnChanged(int columnChangedValue, long columnReaderValue, Proof proof, Context context, boolean columnChangedFlag) {
        switch (proof.why().ordinal()) {
            case 0: {
                return null;
            }
            default: {
                break;
            }
            case 4: {
                if (!context.component().test(proof.base())) break;
                return Reopen.ENTRY_BASE_REACHABLE;
            }
            case 5: 
            case 6: {
                if (!(context.componentExact() ? !context.component().test(proof.originFeet()) : Math.abs(ProofSupportUtils.getValue(proof.originFeet()) - context.feetY()) >= 2)) break;
                return Reopen.PLAYER_COMPONENT_CHANGED;
            }
        }
        if (proof.validUntil() > 0 && context.tick() >= proof.validUntil()) {
            return Reopen.ACCESS_ASSET_CHANGED;
        }
        if (!this.canSectionColumn(proof, context)) {
            return null;
        }
        if (!columnChangedFlag) {
            return Reopen.OTHER;
        }
        Column read = context.columnNow().read(columnReaderValue, proof.base());
        ++this.columnChangedCount;
        if (read == null) {
            return Reopen.OTHER;
        }
        if (read.foreignHash() != proof.column().foreignHash()) {
            return Reopen.ENTRY_GEOMETRY_CHANGED;
        }
        if (read.ownHash() != proof.column().ownHash()) {
            return Reopen.ACCESS_ASSET_CHANGED;
        }
        long[] longs = new long[proof.column().sectionKeys().length];
        for (int i = 0; i < longs.length; ++i) {
            longs[i] = context.clock().contentHash(proof.column().sectionKeys()[i]);
        }
        this.columnChangedProofMap.get(columnChangedValue).put(columnReaderValue, new Proof(proof.why(), proof.base(), proof.originFeet(), proof.column().getHashForeign(longs), proof.tick(), proof.validUntil()));
        return null;
    }

    public void handle(int changedCapabilityValue, long changedCapabilityValue2, FailureClass failureClass, long formatGroundAir, long proofsCommittedValue, Column column, int changedCapabilityValue5) {
        this.handleInstance(changedCapabilityValue, changedCapabilityValue2, failureClass, formatGroundAir, proofsCommittedValue, column, changedCapabilityValue5, 0);
    }

    public String getAppend() {
        StringBuilder stringBuilder = new StringBuilder("{");
        for (Reopen reopen : Reopen.values()) {
            if (stringBuilder.length() > 1) {
                stringBuilder.append(", ");
            }
            stringBuilder.append((Object)reopen).append('=').append(this.enumMap.getOrDefault((Object)reopen, 0));
        }
        return stringBuilder.append('}').toString();
    }

    public static long getTime(long changedCapabilityValue) {
        changedCapabilityValue ^= changedCapabilityValue >>> 33;
        changedCapabilityValue *= -49064778989728563L;
        changedCapabilityValue ^= changedCapabilityValue >>> 33;
        return (changedCapabilityValue *= -4265267296055464877L) ^ changedCapabilityValue >>> 33;
    }

    public int getEnum() {
        int enumTotal = 0;
        for (int enumValue : this.enumMap.values()) {
            enumTotal += enumValue;
        }
        return enumTotal;
    }

    public void updateCapabilityChanged() {
        this.columnChangedProofMap.clear();
        this.capAllowedCapabilityMap.clear();
        this.topologySurfaceIntegerSet.clear();
        this.enumMap.clear();
        this.capabilityChangedValue = 0;
        this.entryCapabilitySuppressionCount = 0;
        this.changedCapabilityCount = 0;
        this.capabilityUpdateCount = 0;
        this.columnChangedCount = 0;
        this.capabilityChangedCount = 0;
        this.entryFailuresRecordedCount = 0;
        this.changedCapabilityType = null;
    }

    public List<Long> getItems(int changedCapabilityValue, List<Long> list, Context context, int changedCapabilityValue2) {
        ArrayList<Long> arrayList = new ArrayList<Long>();
        Map map = this.columnChangedProofMap.get(changedCapabilityValue);
        if (map != null && !list.isEmpty()) {
            int deckySize = list.size();
            int changedCapabilityValue3 = this.capabilityChangedValue % deckySize;
            int changedCapabilityCounter = 0;
            for (int i = 0; i < deckySize; ++i) {
                Reopen columnChanged;
                int value = (changedCapabilityValue3 + i) % deckySize;
                long decky = list.get(value);
                Proof proof = (Proof)map.get(decky);
                if (proof == null) continue;
                if (this.canSectionColumn(proof, context)) {
                    if (changedCapabilityCounter >= changedCapabilityValue2) {
                        this.capabilityChangedValue = value;
                        return arrayList;
                    }
                    ++changedCapabilityCounter;
                }
                if ((columnChanged = this.getColumnChanged(changedCapabilityValue, decky, proof, context, true)) == null) continue;
                this.handle(changedCapabilityValue, decky, columnChanged);
                arrayList.add(decky);
            }
            this.capabilityChangedValue = 0;
            return arrayList;
        }
        return arrayList;
    }

    public static enum Reopen {
        ENTRY_BASE_REACHABLE,
        ENTRY_GEOMETRY_CHANGED,
        ACCESS_ASSET_CHANGED,
        STRATEGY_CHANGED,
        MATERIAL_CAPABILITY_CHANGED,
        PLAYER_COMPONENT_CHANGED,
        SURFACE_TOPOLOGY_CHANGED,
        OTHER;

    }

    public record Proof(FailureClass why, long base, long originFeet, Column column, int tick, int validUntil) {
        public Proof(FailureClass column, long why, long base, Column originFeet, int tick) {
            this(column, why, base, originFeet, tick, 0);
        }
    }

    public record Context(LongPredicate component, boolean componentExact, int feetY, int tick, ColumnReader columnNow, SectionClock clock) {
    }

    public record Column(long foreignHash, long ownHash, long[] sectionKeys, long[] sectionHashes) {
        public static final Column INSTANCE = new Column(0L, 0L, new long[0], new long[0]);

        public Column {
            sectionKeys = sectionKeys == null ? new long[]{} : sectionKeys;
            sectionHashes = sectionHashes != null && sectionHashes.length == sectionKeys.length ? sectionHashes : new long[sectionKeys.length];
        }

        private static int getValue(long[] a, long v) {
            for (int i = 0; i < a.length; ++i) {
                if (a[i] != v) continue;
                return i;
            }
            return -1;
        }

        public Column getSectionHash(long[] keys, SectionClock clock) {
            if (keys != null && keys.length != 0) {
                LinkedHashSet<Long> linkedHashSet = new LinkedHashSet<Long>();
                for (long sectionHashValue : this.sectionKeys) {
                    linkedHashSet.add(sectionHashValue);
                }
                for (long blockPos : keys) {
                    linkedHashSet.add(blockPos);
                }
                long[] longs = new long[linkedHashSet.size()];
                long[] longs2 = new long[linkedHashSet.size()];
                int index = 0;
                Iterator iterator = linkedHashSet.iterator();
                while (iterator.hasNext()) {
                    long contentHashValue;
                    longs[index] = contentHashValue = ((Long)iterator.next()).longValue();
                    int index2 = Column.getValue(this.sectionKeys, contentHashValue);
                    longs2[index] = index2 >= 0 ? this.sectionHashes[index2] : clock.contentHash(contentHashValue);
                    ++index;
                }
                return new Column(this.foreignHash, this.ownHash, longs, longs2);
            }
            return this;
        }

        public Column getHashForeign(long[] hashes) {
            return new Column(this.foreignHash, this.ownHash, this.sectionKeys, hashes);
        }
    }

    public static enum FailureClass {
        COLUMN_INTERSECTS_SCHEMATIC,
        NO_USABLE_GROUND,
        BASE_ABOVE_DECK,
        COLUMN_UNSAFE,
        BASE_NOT_REACHABLE,
        ROUTE_REFUSED,
        WALK_ON_REFUSED;

    }

    public record Capability(boolean strategyAllowed, boolean tempMaterial, boolean tempCapBlocked) {
        public boolean isAllowedCap() {
            return this.strategyAllowed && this.tempMaterial && !this.tempCapBlocked;
        }

        public String formatAllowedCap() {
            return "strategyAllowed=" + this.strategyAllowed + " tempMaterial=" + this.tempMaterial + " tempCapBlocked=" + this.tempCapBlocked;
        }
    }

    @FunctionalInterface
    public static interface SectionClock {
        public long contentHash(long var1);
    }

    @FunctionalInterface
    public static interface ColumnReader {
        public Column read(long var1, long var3);
    }
}

