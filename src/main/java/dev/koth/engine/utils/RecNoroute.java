/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.DepsReasonData;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongPredicate;
import java.util.function.LongUnaryOperator;

public final class RecNoroute {
    private int totalDependencyCount;
    private final int[] recBoundaryValues;
    private final Map<DepsReasonData.Kind, LinkedHashMap<Long, DepsReasonData>> ifAbsentDepsReasonDataMap = new LinkedHashMap<DepsReasonData.Kind, LinkedHashMap<Long, DepsReasonData>>();
    private final int[] recBoundaryTable;
    private int recBoundaryCount;
    private final int[] semanticDependencyTable = new int[DepsReasonData.Kind.values().length];

    public int getValue(LongUnaryOperator longUnaryOperator) {
        int recNorouteTotal = 0;
        for (DepsReasonData.Kind kind : DepsReasonData.Kind.values()) {
            recNorouteTotal += this.getValue(kind, longUnaryOperator);
        }
        return recNorouteTotal;
    }

    public int getTarget(DepsReasonData.Kind kind, LongPredicate longPredicate) {
        LinkedHashMap<Long, DepsReasonData> ifAbsent = this.getIfAbsent(kind);
        ArrayList<Long> arrayList = new ArrayList<Long>();
        for (Map.Entry entry : ifAbsent.entrySet()) {
            if (!longPredicate.test(((DepsReasonData)entry.getValue()).target())) continue;
            arrayList.add((Long)entry.getKey());
        }
        Iterator iterator = arrayList.iterator();
        while (iterator.hasNext()) {
            long l = (Long)iterator.next();
            ifAbsent.remove(l);
        }
        this.totalDependencyCount += arrayList.size();
        return arrayList.size();
    }

    private LinkedHashMap<Long, DepsReasonData> getIfAbsent(DepsReasonData.Kind kind) {
        return this.ifAbsentDepsReasonDataMap.computeIfAbsent(kind, kind2 -> new LinkedHashMap());
    }

    public int getValue(DepsReasonData.Kind kind) {
        int ifabsentSize = this.getIfAbsent(kind).size();
        this.getIfAbsent(kind).clear();
        this.totalDependencyCount += ifabsentSize;
        return ifabsentSize;
    }

    public List<Long> getItems(DepsReasonData.Kind kind) {
        return new ArrayList<Long>(this.getIfAbsent(kind).keySet());
    }

    public boolean canFlag(DepsReasonData.Kind kind, long recNorouteValue, LongUnaryOperator longUnaryOperator, DepsReasonData.Use use) {
        return this.getRecBoundary(kind, recNorouteValue, longUnaryOperator, use) != null;
    }

    private static String formatNoroutePose(DepsReasonData.Kind kind) {
        return switch (kind) {
            default -> throw new MatchException(null, null);
            case DepsReasonData.Kind.EXECUTOR_POSE_FORBIDDEN -> "pose";
            case DepsReasonData.Kind.ROUTE_EDGE_FORBIDDEN -> "edge";
            case DepsReasonData.Kind.ACCESS_FAMILY_BLOCKED -> "access";
            case DepsReasonData.Kind.INTERACTION_CERTIFICATE_FORBIDDEN -> "click";
            case DepsReasonData.Kind.EGRESS_TRANSITION_FORBIDDEN -> "egress";
            case DepsReasonData.Kind.MISSION_STAND_UNREACHABLE -> "noroute";
        };
    }

    public String getFormat() {
        StringBuilder stringBuilder = new StringBuilder();
        for (DepsReasonData.Kind kind : DepsReasonData.Kind.values()) {
            if (this.semanticDependencyTable[kind.ordinal()] == 0 && this.recBoundaryValues[kind.ordinal()] == 0 && this.recBoundaryTable[kind.ordinal()] == 0) continue;
            if (stringBuilder.length() > 0) {
                stringBuilder.append(' ');
            }
            stringBuilder.append(String.format(Locale.ROOT, "%s{rec=%d search=%d boundary=%d live=%d}", RecNoroute.formatNoroutePose(kind), this.semanticDependencyTable[kind.ordinal()], this.recBoundaryValues[kind.ordinal()], this.recBoundaryTable[kind.ordinal()], this.getValueForKind(kind)));
        }
        return String.format(Locale.ROOT, "constraintsRecorded=%d constraintsUsedDuringSearch=%d constraintsUsedAtFinalBoundary=%d constraintSearchShare=%.3f constraintReopens=%d constraintResproofs=%d %s", this.getRecBoundary(), this.getRecBoundaryRecBoundaryValues(), this.getRecBoundaryRecBoundaryTable(), this.getAmount(), this.totalDependencyCount, this.recBoundaryCount, stringBuilder);
    }

    public int getRecBoundary(DepsReasonData.Kind kind) {
        return this.recBoundaryTable[kind.ordinal()];
    }

    public void updateRecBoundary() {
        this.ifAbsentDepsReasonDataMap.clear();
        Arrays.fill(this.semanticDependencyTable, 0);
        Arrays.fill(this.recBoundaryValues, 0);
        Arrays.fill(this.recBoundaryTable, 0);
        this.recBoundaryCount = 0;
        this.totalDependencyCount = 0;
    }

    public int getValueForKind(DepsReasonData.Kind kind) {
        return this.getIfAbsent(kind).size();
    }

    public RecNoroute() {
        this.recBoundaryValues = new int[DepsReasonData.Kind.values().length];
        this.recBoundaryTable = new int[DepsReasonData.Kind.values().length];
    }

    public int getRecBoundaryForKind(DepsReasonData.Kind kind) {
        return this.recBoundaryValues[kind.ordinal()];
    }

    public void handleRecBoundary(DepsReasonData.Kind kind, int recBoundaryLimit) {
        if (recBoundaryLimit > 0) {
            int n = kind.ordinal();
            this.recBoundaryValues[n] = this.recBoundaryValues[n] + recBoundaryLimit;
        }
    }

    public int getRecBoundaryCount() {
        return this.recBoundaryCount;
    }

    public DepsReasonData getRecBoundary(DepsReasonData.Kind kind, long recBoundaryValue, LongUnaryOperator longUnaryOperator, DepsReasonData.Use use) {
        DepsReasonData ifabsent = this.getIfAbsent(kind).get(recBoundaryValue);
        if (ifabsent != null && ifabsent.canDependencyCells(longUnaryOperator)) {
            if (use == DepsReasonData.Use.DURING_SEARCH) {
                int n = kind.ordinal();
                this.recBoundaryValues[n] = this.recBoundaryValues[n] + 1;
            } else {
                int n = kind.ordinal();
                this.recBoundaryTable[n] = this.recBoundaryTable[n] + 1;
            }
            return ifabsent;
        }
        return null;
    }

    public double getAmount() {
        int recNorouteDivisor = this.getRecBoundaryRecBoundaryValues() + this.getRecBoundaryRecBoundaryTable();
        return recNorouteDivisor == 0 ? -1.0 : (double)this.getRecBoundaryRecBoundaryValues() / (double)recNorouteDivisor;
    }

    public int getRecBoundarySemanticDependencyTable(DepsReasonData.Kind kind) {
        return this.semanticDependencyTable[kind.ordinal()];
    }

    public int getRecBoundary() {
        int recBoundary = 0;
        for (int recBoundaryValue : this.semanticDependencyTable) {
            recBoundary += recBoundaryValue;
        }
        return recBoundary;
    }

    public int getValue() {
        return this.totalDependencyCount;
    }

    public int getValue(DepsReasonData.Kind kind, LongUnaryOperator longUnaryOperator) {
        LinkedHashMap<Long, DepsReasonData> ifAbsent = this.getIfAbsent(kind);
        ArrayList<Long> arrayList = new ArrayList<Long>();
        for (Map.Entry entry : ifAbsent.entrySet()) {
            if (((DepsReasonData)entry.getValue()).canDependencyCells(longUnaryOperator)) continue;
            arrayList.add((Long)entry.getKey());
        }
        Iterator iterator = arrayList.iterator();
        while (iterator.hasNext()) {
            long l = (Long)iterator.next();
            ifAbsent.remove(l);
        }
        this.totalDependencyCount += arrayList.size();
        return arrayList.size();
    }

    public boolean canSemanticDependency(DepsReasonData depsReasonData) {
        if (depsReasonData == null) {
            return false;
        }
        LinkedHashMap<Long, DepsReasonData> ifAbsent = this.getIfAbsent(depsReasonData.kind());
        DepsReasonData depsReasonData2 = ifAbsent.get(depsReasonData.semanticKey());
        if (depsReasonData2 != null && depsReasonData2.dependencyFingerprint() == depsReasonData.dependencyFingerprint()) {
            ++this.recBoundaryCount;
            return false;
        }
        if (depsReasonData2 == null && ifAbsent.size() >= 1024) {
            Iterator<Long> iterator = ifAbsent.keySet().iterator();
            iterator.next();
            iterator.remove();
        }
        ifAbsent.put(depsReasonData.semanticKey(), depsReasonData);
        int n = depsReasonData.kind().ordinal();
        this.semanticDependencyTable[n] = this.semanticDependencyTable[n] + 1;
        return true;
    }

    public int getRecBoundaryRecBoundaryValues() {
        int recBoundary = 0;
        for (int recBoundaryValue : this.recBoundaryValues) {
            recBoundary += recBoundaryValue;
        }
        return recBoundary;
    }

    public int getRecBoundaryRecBoundaryTable() {
        int recBoundary = 0;
        for (int recBoundaryValue : this.recBoundaryTable) {
            recBoundary += recBoundaryValue;
        }
        return recBoundary;
    }
}

