/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.HeavyBatchUtils;
import dev.koth.engine.utils.PistonStickyUtils;
import dev.koth.engine.utils.ProofSupportUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongPredicate;

public final class LaneRowUtils {
    private static final int[][] laneRowInts = new int[][]{{1, 0, 5}, {-1, 0, 4}, {0, 1, 3}, {0, -1, 2}};
    static final int LANE_ROW_STEP = 1;

    private static int getRowLane(Run run) {
        return run.laneY() == run.rowY() ? 0 : 1;
    }

    public static List<Long> getMembersLane(Run run) {
        ArrayList<Long> arrayList = new ArrayList<Long>();
        for (Member member : run.members()) {
            arrayList.add(member.laneCell());
        }
        return arrayList;
    }

    public static List<Run> getItems(long laneRowValue, World world, int laneRowValue2, int rowLimit, boolean laneRowFlag) {
        ArrayList<Run> arrayList = new ArrayList<Run>();
        if (!world.canAutoBuilder(laneRowValue)) {
            return arrayList;
        }
        int valueInt = ProofSupportUtils.getValueInt(laneRowValue);
        int builderAutoValue = ProofSupportUtils.getValue(laneRowValue);
        int valueForLong = ProofSupportUtils.getValueForLong(laneRowValue);
        for (int laneRowValue7 : new int[]{0, 2}) {
            for (int[] laneRowValues : laneRowInts) {
                if (laneRowValue7 == 0 && laneRowValues[0] != 0 || laneRowValue7 == 2 && laneRowValues[1] != 0) continue;
                for (int laneRowValue8 : new int[]{0}) {
                    Run run;
                    Run runRow = LaneRowUtils.getRunRow(valueInt, builderAutoValue, valueForLong, laneRowValue7, laneRowValues, laneRowValue8, world, rowLimit, laneRowFlag, 1);
                    Run runRow2 = LaneRowUtils.getRunRow(valueInt, builderAutoValue, valueForLong, laneRowValue7, laneRowValues, laneRowValue8, world, rowLimit, laneRowFlag, -1);
                    run = runRow == null ? runRow2 : (runRow2 == null ? runRow : (runRow2.getMembers() > runRow.getMembers() ? runRow2 : runRow));
                    if (run == null || run.getMembers() < laneRowValue2) continue;
                    arrayList.add(run);
                }
            }
        }
        arrayList.sort((run2, run3) -> {
            int compare = Integer.compare(run3.getMembers(), run2.getMembers());
            if (compare != 0) {
                return compare;
            }
            int compare2 = Integer.compare(LaneRowUtils.getRowLane(run2), LaneRowUtils.getRowLane(run3));
            return compare2 != 0 ? compare2 : Long.compare(run2.laneStart(), run3.laneStart());
        });
        return arrayList;
    }

    public static List<Run> getItems(long laneRowValue, World world, int laneRowValue2, int rowLimit) {
        return LaneRowUtils.getItems(laneRowValue, world, laneRowValue2, rowLimit, true);
    }

    private static long getTime(long laneRowValue, int autoBuilder, long laneRowValue3, boolean laneRowFlag, long laneRowValue4, World world) {
        int[] laneRowValues = PistonStickyUtils.getValues(autoBuilder);
        long replaceableCollisionValue = ProofSupportUtils.getTime(ProofSupportUtils.getValueInt(laneRowValue) + laneRowValues[0], ProofSupportUtils.getValue(laneRowValue) + laneRowValues[1], ProofSupportUtils.getValueForLong(laneRowValue) + laneRowValues[2]);
        if (replaceableCollisionValue == laneRowValue4) {
            return 0L;
        }
        if (world.canReplaceableCollision(replaceableCollisionValue)) {
            return replaceableCollisionValue;
        }
        return laneRowFlag && replaceableCollisionValue == laneRowValue3 ? replaceableCollisionValue : 0L;
    }

    private static List<Member> getTarget(List<Member> list, long targetValue, int targetValue2, int targetValue3) {
        int index;
        int targetValue4 = -1;
        for (int i = 0; i < list.size(); ++i) {
            if (list.get(i).target() != targetValue) continue;
            targetValue4 = i;
            break;
        }
        if (targetValue4 < 0) {
            return List.of();
        }
        int index2 = targetValue4;
        for (index = targetValue4; index > 0 && LaneRowUtils.canFlag(list.get(index - 1).target(), list.get(index).target(), targetValue2, targetValue3); --index) {
        }
        while (index2 + 1 < list.size() && LaneRowUtils.canFlag(list.get(index2).target(), list.get(index2 + 1).target(), targetValue2, targetValue3)) {
            ++index2;
        }
        return new ArrayList<Member>(list.subList(index, index2 + 1));
    }

    private static Run getRunRow(int rowValue, int builderAutoValue, int valueForLong, int rowValue4, int[] rowValues, int rowValue5, World world, int rowLimit, boolean rowFlag, int rowFactor) {
        int rowValue10;
        int laneRowValue;
        int rowValue8;
        int rowValue7;
        int rowFactor3;
        int rowValue6 = builderAutoValue + rowValue5;
        int rowFactor2 = rowValue4 == 0 ? 1 : 0;
        int n = rowFactor3 = rowValue4 == 2 ? 1 : 0;
        if (!LaneRowUtils.canFlag(rowValue, builderAutoValue, valueForLong, rowValues, rowValue6, world, false)) {
            return null;
        }
        ArrayList<int[]> arrayList = new ArrayList<int[]>();
        int rowCounter = 0;
        for (int i = 1; i <= rowLimit && LaneRowUtils.canFlag(rowValue7 = rowValue - rowFactor2 * i, builderAutoValue, rowValue8 = valueForLong - rowFactor3 * i, rowValues, rowValue6, world, true); ++i) {
            ++rowCounter;
        }
        int rowCounter2 = 0;
        for (int j = 1; j <= rowLimit && LaneRowUtils.canFlag(laneRowValue = rowValue + rowFactor2 * j, builderAutoValue, rowValue10 = valueForLong + rowFactor3 * j, rowValues, rowValue6, world, true); ++j) {
            ++rowCounter2;
        }
        int rowTotal = -rowCounter;
        int rowLimit2 = rowCounter2;
        if (rowCounter2 - rowTotal + 1 > rowLimit) {
            int rowBound = rowCounter2 - rowTotal + 1 - rowLimit;
            int min11 = Math.min(rowBound, rowCounter);
            rowTotal += min11;
            int deltaVar = rowBound - min11;
            rowLimit2 = rowCounter2 - deltaVar;
        }
        if (rowFactor > 0) {
            for (int k = rowTotal; k <= rowLimit2; ++k) {
                arrayList.add(new int[]{rowValue + rowFactor2 * k, builderAutoValue, valueForLong + rowFactor3 * k});
            }
        } else {
            for (int m = rowLimit2; m >= rowTotal; --m) {
                arrayList.add(new int[]{rowValue + rowFactor2 * m, builderAutoValue, valueForLong + rowFactor3 * m});
            }
        }
        ArrayList<Member> arrayList2 = new ArrayList<Member>();
        long autoBuilderValue12 = 0L;
        boolean laneRowFlag = false;
        for (int[] rowValues2 : arrayList) {
            long autoBuilderValue = ProofSupportUtils.getTime(rowValues2[0], rowValues2[1], rowValues2[2]);
            long time14 = ProofSupportUtils.getTime(rowValues2[0] + rowValues[0], rowValue6, rowValues2[2] + rowValues[1]);
            int autoBuilder = world.getAutoBuilder(autoBuilderValue);
            int autoBuilderForLong = world.getAutoBuilderForLong(autoBuilderValue);
            if (rowFlag || autoBuilder < 0 && (autoBuilderForLong < 0 || autoBuilderForLong == 0)) {
                long time16;
                boolean rowFlag3 = false;
                int autoBuilder15 = -1;
                if (autoBuilder >= 0) {
                    if (autoBuilder == 1 || autoBuilder == 0) {
                        laneRowFlag = false;
                        continue;
                    }
                    time16 = LaneRowUtils.getTime(autoBuilderValue, autoBuilder, autoBuilderValue12, laneRowFlag, time14, world);
                    rowFlag3 = true;
                    autoBuilder15 = autoBuilder;
                } else if (autoBuilderForLong >= 0) {
                    time16 = LaneRowUtils.getTime(autoBuilderValue, autoBuilderForLong, autoBuilderValue12, laneRowFlag, time14, world);
                } else {
                    long replaceableCollisionValue = ProofSupportUtils.getTime(rowValues2[0], rowValues2[1] - 1, rowValues2[2]);
                    time16 = world.canReplaceableCollision(replaceableCollisionValue) ? replaceableCollisionValue : (laneRowFlag ? autoBuilderValue12 : 0L);
                }
                if (time16 == 0L) {
                    laneRowFlag = false;
                    continue;
                }
                arrayList2.add(new Member(autoBuilderValue, time14, time16, LaneRowUtils.getValue(time16, autoBuilderValue), autoBuilder15, rowFlag3, world.canReplaceableAir(time16)));
                autoBuilderValue12 = autoBuilderValue;
                laneRowFlag = true;
                continue;
            }
            laneRowFlag = false;
        }
        if (arrayList2.isEmpty()) {
            return null;
        }
        List<Member> target = LaneRowUtils.getTarget(arrayList2, ProofSupportUtils.getTime(rowValue, builderAutoValue, valueForLong), rowFactor2 * rowFactor, rowFactor3 * rowFactor);
        if (target.isEmpty()) {
            return null;
        }
        List<Member> targetPulse = LaneRowUtils.getTargetPulse(target, rowValues, world);
        HeavyBatchUtils.Kind kind = HeavyBatchUtils.Kind.WALKING_SIDE_RUN;
        boolean rowFlag4 = false;
        boolean rowFlag5 = false;
        for (Member member : targetPulse) {
            if (member.directional()) {
                rowFlag4 = true;
            }
            if (!member.sneakPulse()) continue;
            rowFlag5 = true;
        }
        if (rowFlag5) {
            kind = HeavyBatchUtils.Kind.CONTAINER_ROW_RUN;
        } else if (rowFlag4) {
            kind = HeavyBatchUtils.Kind.DIRECTIONAL_ROW_RUN;
        }
        return new Run(kind, targetPulse, rowValue4, rowFactor, rowValue6, builderAutoValue, targetPulse.get(0).laneCell(), targetPulse.get(targetPulse.size() - 1).laneCell());
    }

    private static boolean canFlag(long laneRowValue, long proofSupportValue, int laneRowValue3, int laneRowValue4) {
        return ProofSupportUtils.getValueInt(proofSupportValue) - ProofSupportUtils.getValueInt(laneRowValue) == laneRowValue3 && ProofSupportUtils.getValueForLong(proofSupportValue) - ProofSupportUtils.getValueForLong(laneRowValue) == laneRowValue4 && ProofSupportUtils.getValue(laneRowValue) == ProofSupportUtils.getValue(proofSupportValue);
    }

    public static int getValue(long laneRowValue, long proofSupportValue) {
        int deltaValue = ProofSupportUtils.getValueInt(proofSupportValue) - ProofSupportUtils.getValueInt(laneRowValue);
        int deltaValue2 = ProofSupportUtils.getValue(proofSupportValue) - ProofSupportUtils.getValue(laneRowValue);
        int deltaValue3 = ProofSupportUtils.getValueForLong(proofSupportValue) - ProofSupportUtils.getValueForLong(laneRowValue);
        if (deltaValue2 > 0) {
            return 1;
        }
        if (deltaValue2 < 0) {
            return 0;
        }
        if (deltaValue3 < 0) {
            return 2;
        }
        if (deltaValue3 > 0) {
            return 3;
        }
        return deltaValue < 0 ? 4 : 5;
    }

    private LaneRowUtils() {
    }

    private static boolean canFlag(int laneRowValue, int laneRowValue2, int valueForLong, int[] laneRowValues, int builderAutoValue, World world, boolean laneRowFlag) {
        long time5 = ProofSupportUtils.getTime(laneRowValue, laneRowValue2, valueForLong);
        if (laneRowFlag && !world.canAutoBuilder(time5)) {
            return false;
        }
        long time6 = ProofSupportUtils.getTime(laneRowValue + laneRowValues[0], builderAutoValue, valueForLong + laneRowValues[1]);
        if (!world.canAutoBuilderForLong(time6)) {
            return false;
        }
        long autoBuilderValue = ProofSupportUtils.getTime(laneRowValue + 2 * laneRowValues[0], builderAutoValue, valueForLong + 2 * laneRowValues[1]);
        return !world.canAutoBuilderForLong(autoBuilderValue) && !world.canReplaceableCollision(autoBuilderValue) ? false : builderAutoValue + 1 != laneRowValue2 || laneRowValues[0] != 0 || laneRowValues[1] != 0;
    }

    private static List<Member> getTargetPulse(List<Member> list, int[] targetPulseValues, World world) {
        ArrayList<Member> arrayList = new ArrayList<Member>(list.size() * 2);
        boolean targetPulseFlag = false;
        for (Member member : list) {
            arrayList.add(member);
            if (member.directional() || member.sneakPulse() || !world.canAutoBuilderFlag(member.target())) continue;
            long target = member.target();
            long targetPulseValue = ProofSupportUtils.getTime(ProofSupportUtils.getValueInt(target) - targetPulseValues[0], ProofSupportUtils.getValue(target), ProofSupportUtils.getValueForLong(target) - targetPulseValues[1]);
            long replaceableCollisionValue = ProofSupportUtils.getTime(ProofSupportUtils.getValueInt(targetPulseValue), ProofSupportUtils.getValue(targetPulseValue) - 1, ProofSupportUtils.getValueForLong(targetPulseValue));
            if (!world.canAutoBuilderFlag(targetPulseValue) || !world.canReplaceableCollision(replaceableCollisionValue) || world.canReplaceableAir(replaceableCollisionValue)) continue;
            arrayList.add(new Member(targetPulseValue, member.laneCell(), replaceableCollisionValue, LaneRowUtils.getValue(replaceableCollisionValue, targetPulseValue)));
            targetPulseFlag = true;
        }
        return targetPulseFlag ? arrayList : list;
    }

    public static boolean canTargetMembers(Run run, World world, LongPredicate longPredicate) {
        for (Member member : run.members()) {
            if (!world.canAutoBuilderForLong(member.laneCell())) {
                return false;
            }
            if (longPredicate.test(member.target()) || world.canAutoBuilder(member.target())) continue;
            return false;
        }
        return true;
    }

    public record Run(HeavyBatchUtils.Kind kind, List<Member> members, int axis, int direction, int laneY, int rowY, long laneStart, long laneEnd) {
        public int getMembers() {
            return this.members.size();
        }

        public long getMembersTarget() {
            return this.members.isEmpty() ? 0L : this.members.get(0).target() ^ Long.rotateLeft(this.members.get(this.members.size() - 1).target(), 31);
        }

        public int getMembersDirectional() {
            int membersDirectional = 0;
            for (Member member : this.members) {
                if (!member.directional()) continue;
                ++membersDirectional;
            }
            return membersDirectional;
        }

        public int getMembersPulse() {
            int membersPulse = 0;
            for (Member member : this.members) {
                if (!member.sneakPulse()) continue;
                ++membersPulse;
            }
            return membersPulse;
        }
    }

    public record Member(long target, long laneCell, long support, int supportFace, int lookDir, boolean directional, boolean sneakPulse) {
        public Member(long supportFace, long target, long support, int laneCell) {
            this(supportFace, target, support, laneCell, -1, false, false);
        }
    }

    public static interface World {
        public boolean canAutoBuilder(long var1);

        public boolean canCollisionInstance(long var1);

        public boolean canAutoBuilderForLong(long var1);

        default public boolean canReplaceableAir(long replaceableAirValue) {
            return false;
        }

        default public int getAutoBuilder(long autoBuilderValue) {
            return -1;
        }

        default public boolean canAutoBuilderFlag(long autoBuilderValue) {
            return false;
        }

        public boolean canReplaceableCollision(long var1);

        default public int getAutoBuilderForLong(long autoBuilderValue) {
            return -1;
        }
    }
}

