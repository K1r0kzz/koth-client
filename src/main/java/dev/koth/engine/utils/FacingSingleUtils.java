/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.SingleRightUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

public final class FacingSingleUtils {
    public static List<Bank> getFacing(List<Pair> list) {
        ArrayList<Bank> arrayList = new ArrayList<Bank>();
        HashMap<Long, List> hashMap = new HashMap<Long, List>();
        for (Pair pair : list) {
            hashMap.computeIfAbsent((long)pair.facing << 32 ^ (long)pair.nextFacing.y() & 0xFFFFFFFFL, long2 -> new ArrayList()).add(pair);
        }
        for (Map.Entry entry : hashMap.entrySet()) {
            List list2 = (List)entry.getValue();
            int facing = ((Pair)list2.get((int)0)).facing;
            char ch = FacingSingleUtils.getFacingChar(facing);
            int facingValue = ch == 'X' ? 90 : 88;
            int facingLimit = FacingSingleUtils.getPairListScore(list2, true);
            int pairListScore = FacingSingleUtils.getPairListScore(list2, false);
            char ch2 = facingLimit >= pairListScore ? (char)'X' : 'Z';
            ArrayList<Pair> arrayList2 = new ArrayList<Pair>(list2);
            boolean facingFlag = ch2 == 'X';
            arrayList2.sort(Comparator.comparingInt(pair2 -> FacingSingleUtils.getPairScore(pair2, facingFlag)));
            arrayList.add(new Bank(facing, ch2, ch, arrayList2));
        }
        arrayList.sort(Comparator.<Bank>comparingInt(bank -> -bank.getCellCount()).thenComparingInt(bank2 -> bank2.facingPairList.get((int)0).nextFacing.x()).thenComparingInt(bank3 -> bank3.facingPairList.get((int)0).nextFacing.z()));
        return arrayList;
    }

    public static List<Pair> getSingleFacing(List<Cell> list) {
        HashMap<Long, Cell> hashMap = new HashMap<Long, Cell>();
        for (Cell cell : list) {
            hashMap.put(cell.getPackedPosition(), cell);
        }
        ArrayList<Pair> arrayList = new ArrayList<Pair>();
        HashSet<Long> hashSet = new HashSet<Long>();
        ArrayList<Cell> arrayList2 = new ArrayList<Cell>(list);
        arrayList2.sort(Comparator.comparingInt(Cell::y).thenComparingInt(Cell::x).thenComparingInt(Cell::z));
        for (Cell cell2 : arrayList2) {
            Pair singleTrapped;
            Cell facingSingleUtilsCell;
            int[] singleFacingValues;
            if (cell2.type() == SingleRightUtils.Type.SINGLE || hashSet.contains(cell2.getPackedPosition()) || (singleFacingValues = SingleRightUtils.getValues(cell2.facing(), cell2.type())) == null || (facingSingleUtilsCell = (Cell)hashMap.get(FacingSingleUtils.packCellPosition(cell2.x() + singleFacingValues[0], cell2.y(), cell2.z() + singleFacingValues[1]))) == null || hashSet.contains(facingSingleUtilsCell.getPackedPosition()) || (singleTrapped = FacingSingleUtils.getSingleTrapped(cell2, facingSingleUtilsCell)) == null) continue;
            arrayList.add(singleTrapped);
            hashSet.add(cell2.getPackedPosition());
            hashSet.add(facingSingleUtilsCell.getPackedPosition());
        }
        return arrayList;
    }

    public static Pair getSingleTrapped(Cell cell, Cell facingSingleUtilsCell) {
        if (cell != null && facingSingleUtilsCell != null) {
            if (cell.trapped() != facingSingleUtilsCell.trapped()) {
                return null;
            }
            if (cell.facing() != facingSingleUtilsCell.facing()) {
                return null;
            }
            if (cell.type() == SingleRightUtils.Type.SINGLE || facingSingleUtilsCell.type() == SingleRightUtils.Type.SINGLE) {
                return null;
            }
            if (cell.type() == facingSingleUtilsCell.type()) {
                return null;
            }
            if (FacingSingleUtils.canFacing(cell, facingSingleUtilsCell) && FacingSingleUtils.canFacing(facingSingleUtilsCell, cell)) {
                return cell.type() == SingleRightUtils.Type.LEFT ? new Pair(cell, facingSingleUtilsCell) : new Pair(facingSingleUtilsCell, cell);
            }
            return null;
        }
        return null;
    }

    public static List<Cell> getBankCellsForward(Bank bank) {
        boolean facingSingleFlag;
        ArrayList<Cell> arrayList = new ArrayList<Cell>();
        for (Pair pair : bank.facingPairList) {
            arrayList.add(pair.nextFacing);
        }
        boolean bl = facingSingleFlag = bank.bankAmount == bank.bankTargetChar;
        if (!facingSingleFlag) {
            return arrayList;
        }
        ArrayList<Cell> arrayList2 = new ArrayList<Cell>();
        for (int i = 0; i < arrayList.size(); i += 2) {
            arrayList2.add(arrayList.get(i));
        }
        for (int j = 1; j < arrayList.size(); j += 2) {
            arrayList2.add(arrayList.get(j));
        }
        return arrayList2;
    }

    public static List<Cell> getBankCellsReversed(Bank bank) {
        HashMap<Long, Pair> hashMap = new HashMap<Long, Pair>();
        for (Pair pair : bank.facingPairList) {
            hashMap.put(pair.nextFacing.getPackedPosition(), pair);
        }
        ArrayList<Cell> arrayList = new ArrayList<Cell>();
        for (Cell cell : FacingSingleUtils.getBankCellsForward(bank)) {
            Pair facingSingleUtilsPair = (Pair)hashMap.get(cell.getPackedPosition());
            if (facingSingleUtilsPair == null) continue;
            arrayList.add(facingSingleUtilsPair.next);
        }
        return arrayList;
    }

    public static char getFacingChar(int facingSingleValue) {
        return (char)(facingSingleValue != 0 && facingSingleValue != 2 ? 90 : 88);
    }

    private FacingSingleUtils() {
    }

    public static List<long[]> getBankCellCoordinates(Bank bank) {
        LinkedHashSetLong linkedHashSetLong = new LinkedHashSetLong();
        ArrayList<long[]> arrayList = new ArrayList<long[]>();
        for (Pair pair : bank.facingPairList) {
            for (Cell cell : pair.getPairCells()) {
                long facingSingleValue = FacingSingleUtils.packCellPosition(cell.x(), cell.y() - 1, cell.z());
                if (!linkedHashSetLong.addIfAbsent(facingSingleValue)) continue;
                arrayList.add(new long[]{cell.x(), cell.y() - 1, cell.z()});
            }
        }
        return arrayList;
    }

    private static int getPairScore(Pair pair, boolean facingSingleFlag) {
        return facingSingleFlag ? pair.nextFacing.x() : pair.nextFacing.z();
    }

    private static boolean canFacing(Cell cell, Cell facingSingleUtilsCell) {
        int[] facingValues = SingleRightUtils.getValues(cell.facing(), cell.type());
        return facingValues == null ? false : facingSingleUtilsCell.x() == cell.x() + facingValues[0] && facingSingleUtilsCell.z() == cell.z() + facingValues[1] && facingSingleUtilsCell.y() == cell.y();
    }

    private static int getPairListScore(List<Pair> list, boolean facingSingleFlag) {
        int facingSingleBound = Integer.MAX_VALUE;
        int minValue = Integer.MIN_VALUE;
        for (Pair pair : list) {
            int spotBound = facingSingleFlag ? pair.nextFacing.x() : pair.nextFacing.z();
            facingSingleBound = Math.min(facingSingleBound, spotBound);
            minValue = Math.max(minValue, spotBound);
        }
        return minValue - facingSingleBound;
    }

    public static long packCellPosition(int facingSingleValue, int facingSingleValue2, int facingSingleValue3) {
        return (long)(facingSingleValue & 0x3FFFFFF) << 38 | (long)(facingSingleValue3 & 0x3FFFFFF) << 12 | (long)(facingSingleValue2 & 0xFFF);
    }

    public static final class Pair {
        public final Cell next;
        public final Cell nextFacing;
        public final int facing;

        public List<Cell> getPairCells() {
            return List.of(this.nextFacing, this.next);
        }

        public Pair(Cell next, Cell next2) {
            this.nextFacing = next;
            this.next = next2;
            this.facing = next.facing();
        }

        public String toString() {
            return "Pair{L=(" + this.nextFacing.x() + "," + this.nextFacing.y() + "," + this.nextFacing.z() + ") R=(" + this.next.x() + "," + this.next.y() + "," + this.next.z() + ") facing=" + this.facing + "}";
        }
    }

    public record Cell(int x, int y, int z, int facing, SingleRightUtils.Type type, boolean trapped) {
        public long getPackedPosition() {
            return FacingSingleUtils.packCellPosition(this.x, this.y, this.z);
        }
    }

    public static final class Bank {
        public final char bankAmount;
        public final List<Pair> facingPairList;
        public final char bankTargetChar;
        public final int bankSize;

        public Bank(int value, char ch, char ch2, List<Pair> items) {
            this.bankSize = value;
            this.bankAmount = ch;
            this.bankTargetChar = ch2;
            this.facingPairList = items;
        }

        public int getCellCount() {
            return this.facingPairList.size();
        }
    }

    private static final class LinkedHashSetLong {
        private final HashSet<Long> linkedHashPositionSet = new HashSet();

        private LinkedHashSetLong() {
        }

        boolean addIfAbsent(long linkedHashValue) {
            return this.linkedHashPositionSet.add(linkedHashValue);
        }
    }
}

