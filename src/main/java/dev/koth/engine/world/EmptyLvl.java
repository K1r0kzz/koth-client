/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.world;

import dev.koth.engine.utils.AmountConstTime;
import dev.koth.engine.utils.BlockHazardFlags;
import dev.koth.engine.utils.HeightDeltaMath;
import dev.koth.engine.world.StateBlockUtilsCenter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

public final class EmptyLvl {
    private long emptyTime = Long.MIN_VALUE;
    public static final double[] emptyRelTable = new double[]{2.0, 2.4, 2.8, 3.2, 1.5, 1.1};
    private static final int[] mutableHazardTable = new int[]{0, 0, -1, 1};
    private static final int[] reachHazardValues = new int[]{-1, 1, 0, 0};
    private String empty = "empty";
    private int emptyRelCount;
    public static final String NONE = "none";
    public static final String SEEK = "seek";
    private boolean emptyFlag;
    private int emptyValue;
    private Pick emptyRel;
    public static final String OK_TEXT = "ok";
    public static final String LVL = "lvl";
    private long emptyTime2Empty;
    private int emptyCount;
    private static final int SINGLE_STEP = 1;
    private int emptyTickCount;
    private double emptyAmount = Double.NaN;
    private static final String[] emptyThreatTexts = new String[]{"reach", "empty", "hazard", "shaft", "los", "threat"};

    public EmptyLvl() {
        this.emptyTime2Empty = Long.MIN_VALUE;
    }

    public static double getAmount(Cells cells, int emptyLvlValue, int constDeflectValue, int x3, double emptyLvlValue4, double groundY, double emptyLvlValue6) {
        if (cells != null && EmptyLvl.canFlagForDouble(emptyLvlValue4, groundY, emptyLvlValue6)) {
            double emptyLvlValue7 = (double)emptyLvlValue + 0.5;
            double emptyLvlValue8 = (double)x3 + 0.5;
            double emptyLvlTotal = 0.0;
            for (int i = -1; i <= 1; ++i) {
                int emptyLvlValue9 = constDeflectValue + i;
                double emptyLvlValue10 = (double)emptyLvlValue9 + 0.5;
                for (int j = -1; j <= 1; ++j) {
                    for (int k = -1; k <= 1; ++k) {
                        if (j == 0 && k == 0) continue;
                        double emptyLvlValue11 = emptyLvlValue7 + (double)j;
                        double emptyLvlValue12 = emptyLvlValue8 + (double)k;
                        if (EmptyLvl.getAmountForDouble(j) + EmptyLvl.getAmountForDouble(emptyLvlValue10 - (double)constDeflectValue) + EmptyLvl.getAmountForDouble(k) > 4.0 || EmptyLvl.getAmountForDouble(emptyLvlValue11 - emptyLvlValue4) + EmptyLvl.getAmountForDouble(emptyLvlValue10 - groundY) + EmptyLvl.getAmountForDouble(emptyLvlValue12 - emptyLvlValue6) > 20.25 || Math.abs(emptyLvlValue11 - emptyLvlValue4) < 0.8 && Math.abs(emptyLvlValue12 - emptyLvlValue6) < 0.8 && (double)emptyLvlValue9 + 1.0 > groundY && (double)emptyLvlValue9 < groundY + 1.8 || !cells.canMutableState(emptyLvlValue + j, emptyLvlValue9, x3 + k)) continue;
                        emptyLvlTotal += i > 0 ? 0.5 : 1.0;
                    }
                }
            }
            return emptyLvlTotal;
        }
        return 0.0;
    }

    public String getEmpty() {
        return this.empty;
    }

    public int getEmptyCount() {
        return this.emptyCount;
    }

    public static String formatLvlNone(double lvlNoneValue, Pick pick, boolean lvlNoneFlag, String lvlNoneText) {
        StringBuilder stringBuilder = new StringBuilder(24);
        stringBuilder.append(EmptyLvl.getAppend(lvlNoneValue)).append(':');
        if (pick == null) {
            stringBuilder.append("-:-:").append(NONE).append(':').append(lvlNoneText == null ? "empty" : lvlNoneText);
            return stringBuilder.toString();
        }
        stringBuilder.append(EmptyLvl.getAppend(pick.rel())).append(':').append(EmptyLvl.getAppend(pick.dist())).append(':');
        stringBuilder.append(lvlNoneFlag ? pick.state() : LVL);
        return stringBuilder.toString();
    }

    private static Pick getDataForPickDouble(Pick pick, double emptyLvlValue, double emptyLvlValue2, double emptyLvlValue3, double emptyLvlValue4, boolean emptyLvlFlag) {
        double hypot = Math.hypot(pick.getAmount2() - emptyLvlValue2, pick.getAmount() - emptyLvlValue4);
        double emptyLvlValue5 = EmptyLvl.getAmount(hypot, (double)pick.y() - emptyLvlValue3);
        return new Pick(pick.x(), pick.y(), pick.z(), (double)pick.y() - emptyLvlValue, pick.value(), hypot, emptyLvlValue5, EmptyLvl.formatSeek(pick.x(), pick.y(), pick.z(), emptyLvlValue2, emptyLvlValue3, emptyLvlValue4), emptyLvlFlag);
    }

    public static double getAmount(double emptyLvlValue) {
        return !Double.isFinite(emptyLvlValue) ? 0.0 : Math.max(0.0, emptyLvlValue - 2.7) * 3.6;
    }

    private static Cand getDataForListInt(List<Cand> list, int emptyLvlValue, int emptyLvlValue2, int emptyLvlValue3) {
        for (Cand cand : list) {
            if (cand.x() != emptyLvlValue || cand.y() != emptyLvlValue2 || cand.z() != emptyLvlValue3) continue;
            return cand;
        }
        return null;
    }

    public Pick getEmptyTime(long emptyTime, Cells cells, double emptyValue, double groundY, double emptyValue3, double emptyAmount, double emptyLvlValue, double emptyValue5, double emptyValue6, AmountConstTime.Spot spot, Threat threat, boolean emptyFlag, boolean lvlEmptyFlag) {
        if (cells != null && EmptyLvl.canFlagForDouble(emptyValue, groundY, emptyValue3) && EmptyLvl.canFlagForDouble(emptyLvlValue, emptyValue5, emptyValue6) && Double.isFinite(emptyAmount)) {
            boolean emptyFlag3;
            int x = EmptyLvl.getX(emptyLvlValue);
            int x2 = EmptyLvl.getX(emptyValue5 + 0.001);
            int x3 = EmptyLvl.getX(emptyValue6);
            long time2 = EmptyLvl.getTime(x, x2, x3);
            boolean bl = emptyFlag3 = emptyFlag || this.emptyTime == Long.MIN_VALUE || emptyTime < this.emptyTime || emptyTime - this.emptyTime >= 4L || Double.isNaN(this.emptyAmount) || Math.abs(emptyAmount - this.emptyAmount) >= 0.9 || time2 != this.emptyTime2Empty || lvlEmptyFlag != this.emptyFlag || this.emptyRel != null && !EmptyLvl.canFlag(cells, this.emptyRel, emptyValue, groundY, emptyValue3, emptyAmount, lvlEmptyFlag);
            if (emptyFlag3) {
                this.emptyTime = emptyTime;
                this.emptyAmount = emptyAmount;
                this.emptyTime2Empty = time2;
                this.emptyFlag = lvlEmptyFlag;
                ++this.emptyTickCount;
                this.emptyRel = this.getEmptyRel(cells, emptyValue, groundY, emptyValue3, emptyAmount, emptyLvlValue, emptyValue5, emptyValue6, x, x2, x3, spot, threat);
                return this.emptyRel;
            }
            if (this.emptyRel != null) {
                this.emptyRel = EmptyLvl.getDataForPickDouble(this.emptyRel, emptyAmount, emptyLvlValue, emptyValue5, emptyValue6, EmptyLvl.canFlag(emptyValue5, emptyAmount) && (cells.canWorld(x, x2, x3) || this.emptyRel.high()));
            }
            return this.emptyRel;
        }
        this.handleEmptyTime("empty");
        return null;
    }

    public static double getAmount(double emptyLvlValue, double emptyLvlValue2, double emptyLvlValue3, boolean emptyLvlFlag, double emptyLvlValue4) {
        return EmptyLvl.getAmount(emptyLvlValue, emptyLvlValue2, emptyLvlValue3, emptyLvlFlag) - 0.5 * emptyLvlValue4;
    }

    private static String getAppend(double appendValue) {
        if (!Double.isFinite(appendValue)) {
            return "-";
        }
        long round = Math.round(appendValue * 10.0);
        StringBuilder stringBuilder = new StringBuilder(6);
        if (round < 0L) {
            stringBuilder.append('-');
            round = -round;
        }
        return stringBuilder.append(round / 10L).append('.').append(round % 10L).toString();
    }

    public void handleEmptyTime(String emptyText) {
        this.emptyRel = null;
        this.empty = emptyText == null ? "empty" : emptyText;
        this.emptyTime = Long.MIN_VALUE;
        this.emptyAmount = Double.NaN;
        this.emptyTime2Empty = Long.MIN_VALUE;
        this.emptyFlag = false;
    }

    public static boolean canRelHigh(Pick pick, double relHighValue, boolean relHighFlag) {
        if (pick != null && Double.isFinite(relHighValue)) {
            int relHighBound = EmptyLvl.getValue(pick.rel(), relHighFlag);
            if (pick.high() && pick.rel() <= 0.5 && pick.rel() >= -3.5) {
                relHighBound = Math.max(30, relHighBound);
            }
            return pick.dist() <= (pick.high() ? 10.0 : 8.0) && pick.eta() <= EmptyLvl.getAmount(relHighValue) + (double)relHighBound;
        }
        return false;
    }

    public Pick getDataForLongCells(long emptyLvlValue, Cells cells, double emptyLvlValue2, double groundY, double emptyLvlValue4, double y, double emptyLvlValue6, double emptyLvlValue7, double emptyLvlValue8, AmountConstTime.Spot spot, Threat threat, boolean emptyLvlFlag) {
        return this.getEmptyTime(emptyLvlValue, cells, emptyLvlValue2, groundY, emptyLvlValue4, y, emptyLvlValue6, emptyLvlValue7, emptyLvlValue8, spot, threat, emptyLvlFlag, false);
    }

    private Pick getEmptyRel(Cells cells, double emptyRelValue, double groundY, double emptyRelValue3, double emptyRelValue4, double emptyRelValue5, double emptyLvlValue, double emptyRelValue7, int emptyRelValue8, int constDeflectValue, int emptyRelValue10, AmountConstTime.Spot spot, Threat threat) {
        Cand tickx;
        double y;
        double x;
        Pick pick = this.emptyRel;
        this.emptyRelCount = 0;
        this.emptyCount = 0;
        this.emptyValue = 0;
        int[] ints = new int[]{-1};
        ArrayList<Cand> arrayList = new ArrayList<Cand>();
        HashSet<Long> hashSet = new HashSet<Long>();
        this.handleEmptyFlag(cells, emptyRelValue8, constDeflectValue, emptyRelValue10, emptyRelValue, groundY, emptyRelValue3, emptyRelValue4, emptyRelValue5, emptyLvlValue, emptyRelValue7, spot, pick, hashSet, arrayList, ints);
        if (pick != null) {
            this.handleEmptyFlag(cells, pick.x(), pick.y(), pick.z(), emptyRelValue, groundY, emptyRelValue3, emptyRelValue4, emptyRelValue5, emptyLvlValue, emptyRelValue7, spot, pick, hashSet, arrayList, ints);
        }
        double emptyRelValue11 = (x = emptyRelValue5 - emptyRelValue) * x + (y = emptyRelValue7 - emptyRelValue3) * y > 1.0E-6 ? Math.atan2(y, x) : (pick != null ? Math.atan2(pick.getAmount() - emptyRelValue3, pick.getAmount2() - emptyRelValue) : 0.0);
        int floor12 = (int)Math.floor(emptyRelValue4 + (this.emptyFlag ? 0.0 : 0.5) + 1.0E-9);
        int emptyRelValue13 = (int)Math.floor(emptyRelValue4 + 1.0E-9) - 3;
        HashSet<Long> hashSet2 = new HashSet<Long>();
        boolean emptyRelFlag = EmptyLvl.canFlag(emptyLvlValue, emptyRelValue4) && (cells.canWorld(emptyRelValue8, constDeflectValue, emptyRelValue10) || pick != null && pick.high());
        int emptyRelValue14 = (emptyRelFlag ? 180 : 90) / 15;
        for (int i = 0; i <= 2 * emptyRelValue14; ++i) {
            int degrees;
            degrees = i == 0 ? 0 : ((i + 1) / 2 * 15 * ((i & 1) == 1 ? 1 : -1));
            if (degrees <= -180) continue;
            double angle = emptyRelValue11 + Math.toRadians(degrees);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            for (double emptyRelFactor : emptyRelTable) {
                int x3;
                int x2 = EmptyLvl.getX(emptyRelValue + cos * emptyRelFactor);
                if (!hashSet2.add(EmptyLvl.getTime(x2, 0, x3 = EmptyLvl.getX(emptyRelValue3 + sin * emptyRelFactor)))) continue;
                for (int j = floor12; j >= emptyRelValue13; --j) {
                    this.handleEmptyFlag(cells, x2, j, x3, emptyRelValue, groundY, emptyRelValue3, emptyRelValue4, emptyRelValue5, emptyLvlValue, emptyRelValue7, spot, pick, hashSet, arrayList, ints);
                }
            }
        }
        if (arrayList.isEmpty()) {
            this.empty = ints[0] < 0 ? "empty" : emptyThreatTexts[Math.min(ints[0], 3)];
            return null;
        }
        arrayList.sort((obj, obj2) -> Double.compare(((Cand)obj2).score(), ((Cand)obj).score()));
        double emptyRelValue15 = groundY + (this.emptyFlag ? 1.3 : 0.45);
        Cand cand = null;
        HashSet<Cand> hashSet3 = new HashSet<Cand>();
        boolean emptyRelFlag2 = false;
        for (Cand blockPos : arrayList) {
            if (this.emptyRelCount >= 8 || emptyRelFlag2) break;
            ++this.emptyRelCount;
            if (!cells.canAbsentRaycast((double)blockPos.x() + 0.5, (double)blockPos.y() + 1.62, (double)blockPos.z() + 0.5, emptyRelValue, emptyRelValue15, emptyRelValue3)) {
                ints[0] = Math.max(ints[0], 4);
                hashSet3.add(blockPos);
                continue;
            }
            if (this.emptyFlag && blockPos.rel() > -0.5 && !this.canEmpty(cells, blockPos.x(), blockPos.y(), blockPos.z(), emptyRelValue, emptyRelValue3, emptyRelValue4)) {
                ints[0] = Math.max(ints[0], 4);
                hashSet3.add(blockPos);
                continue;
            }
            if (threat != null) {
                ++this.emptyCount;
                if (!threat.ok((double)blockPos.x() + 0.5, blockPos.y(), (double)blockPos.z() + 0.5)) {
                    ints[0] = Math.max(ints[0], 5);
                    hashSet3.add(blockPos);
                    if (this.emptyCount < 2) continue;
                    emptyRelFlag2 = true;
                    continue;
                }
            }
            cand = blockPos;
            break;
        }
        if (cand == null) {
            this.empty = ints[0] < 0 ? "empty" : emptyThreatTexts[Math.max(4, Math.min(ints[0], 5))];
            return null;
        }
        Cand cand2 = tickx = pick == null ? null : EmptyLvl.getDataForListInt(arrayList, pick.x(), pick.y(), pick.z());
        if (tickx != null && tickx != cand && !hashSet3.contains(tickx) && cand.score() - tickx.score() <= 0.5 && this.emptyRelCount < 8 && (threat == null || this.emptyCount < 2)) {
            ++this.emptyRelCount;
            boolean absentRaycast = cells.canAbsentRaycast((double)tickx.x() + 0.5, (double)tickx.y() + 1.62, (double)tickx.z() + 0.5, emptyRelValue, emptyRelValue15, emptyRelValue3);
            if (absentRaycast && this.emptyFlag && tickx.rel() > -0.5) {
                absentRaycast = this.canEmpty(cells, tickx.x(), tickx.y(), tickx.z(), emptyRelValue, emptyRelValue3, emptyRelValue4);
            }
            if (absentRaycast && threat != null) {
                ++this.emptyCount;
                absentRaycast = threat.ok((double)tickx.x() + 0.5, tickx.y(), (double)tickx.z() + 0.5);
            }
            if (absentRaycast) {
                cand = tickx;
            }
        }
        this.empty = "-";
        return new Pick(cand.x(), cand.y(), cand.z(), cand.rel(), cand.score(), cand.dist(), cand.eta(), EmptyLvl.formatSeek(cand.x(), cand.y(), cand.z(), emptyRelValue5, emptyLvlValue, emptyRelValue7), emptyRelFlag);
    }

    public void updateEmpty() {
        this.handleEmptyTime("empty");
        this.emptyRelCount = 0;
        this.emptyCount = 0;
        this.emptyValue = 0;
    }

    public static double getAmount(double emptyLvlValue, double emptyLvlBound) {
        return emptyLvlValue * 3.6 + Math.max(0.0, -emptyLvlBound) * 0.8 + Math.max(0.0, emptyLvlBound) * 4.0;
    }

    public int getEmptyValue() {
        return this.emptyValue;
    }

    public int getValue() {
        return this.emptyTickCount;
    }

    public static Cells getApiForWorld(World world) {
        return world == null ? null : new Mc(world);
    }

    private static double getAmountForDouble(double emptyLvlFactor) {
        return emptyLvlFactor * emptyLvlFactor;
    }

    public static boolean canFlag(double emptyLvlValue, double emptyLvlValue2) {
        return Double.isFinite(emptyLvlValue) && Double.isFinite(emptyLvlValue2) && emptyLvlValue - emptyLvlValue2 > 0.5;
    }

    public static boolean canFlag(double emptyLvlValue, double emptyLvlLimit, double groundY) {
        if (Double.isNaN(emptyLvlValue)) {
            return false;
        }
        return emptyLvlValue < emptyLvlLimit ? true : Double.isFinite(groundY) && emptyLvlValue <= groundY;
    }

    private static long getTime(int emptyLvlValue, int x2, int x3) {
        return (long)(emptyLvlValue & 0x3FFFFFF) << 38 | (long)(x3 & 0x3FFFFFF) << 12 | (long)(x2 & 0xFFF);
    }

    public int getEmptyRelCount() {
        return this.emptyRelCount;
    }

    private static boolean canFlag(Cells cells, Pick pick, double emptyLvlValue, double groundY, double emptyLvlValue3, double emptyLvlValue4, boolean emptyLvlFlag) {
        if (!EmptyLvl.canFlag2(pick.getAmount2(), (double)pick.y() + 1.62, pick.getAmount(), emptyLvlValue, groundY, emptyLvlValue3)) {
            return false;
        }
        if (EmptyLvl.canFlag(pick.getAmount2(), pick.y(), pick.getAmount(), emptyLvlValue, groundY, emptyLvlValue3)) {
            return false;
        }
        if (!emptyLvlFlag || !((double)pick.y() - emptyLvlValue4 > 1.0E-9) && !EmptyLvl.canFlag((double)pick.y() - emptyLvlValue4, pick.getAmount2(), pick.getAmount(), emptyLvlValue, emptyLvlValue3)) {
            return !cells.canWorld(pick.x(), pick.y(), pick.z()) ? false : (cells.getTimeWorld(pick.x(), pick.y(), pick.z()) & 0x57F) == 0;
        }
        return false;
    }

    private boolean canEmpty(Cells cells, int emptyValue, int emptyValue2, int emptyValue3, double emptyRelValue, double emptyValue5, double emptyValue6) {
        if (this.emptyRelCount >= 8) {
            return false;
        }
        ++this.emptyRelCount;
        return !cells.canAbsentRaycast((double)emptyValue + 0.5, (double)emptyValue2 + 0.5, (double)emptyValue3 + 0.5, emptyRelValue, Math.floor(emptyValue6) + 0.5, emptyValue5);
    }

    private static boolean canFlag(double emptyLvlValue, double constDeflectValue, double levelOffset, double emptyLvlValue4, double groundY, double emptyLvlValue6) {
        return Math.abs(emptyLvlValue - emptyLvlValue4) < 0.6 && Math.abs(levelOffset - emptyLvlValue6) < 0.6 && constDeflectValue < groundY + 1.8 && constDeflectValue + 1.8 > groundY;
    }

    private static boolean canFlagForDouble(double emptyLvlValue, double groundY, double emptyLvlValue3) {
        return Double.isFinite(emptyLvlValue) && Double.isFinite(groundY) && Double.isFinite(emptyLvlValue3);
    }

    public static int getValue(double emptyLvlLimit, boolean emptyLvlFlag) {
        return emptyLvlFlag && emptyLvlLimit <= -0.5 && emptyLvlLimit >= -3.5 ? 14 : 6;
    }

    public static boolean canFlag2(double emptyLvlValue, double emptyLvlValue2, double posBlockValue, double emptyLvlValue4, double groundY, double emptyLvlValue6) {
        double max3;
        double max2;
        double emptyLvlFactor = Math.max(0.0, Math.max(emptyLvlValue4 - 0.3 - emptyLvlValue, emptyLvlValue - (emptyLvlValue4 + 0.3)));
        return Math.sqrt(emptyLvlFactor * emptyLvlFactor + (max2 = Math.max(0.0, Math.max(groundY - emptyLvlValue2, emptyLvlValue2 - (groundY + 1.8)))) * max2 + (max3 = Math.max(0.0, Math.max(emptyLvlValue6 - 0.3 - posBlockValue, posBlockValue - (emptyLvlValue6 + 0.3)))) * max3) <= 2.800000001;
    }

    public static boolean canFlag(Pick pick, double emptyLvlValue) {
        return EmptyLvl.canRelHigh(pick, emptyLvlValue, false);
    }

    private static int getX(double emptyLvlValue) {
        return (int)Math.floor(emptyLvlValue);
    }

    public Pick getDataEmptyRel() {
        return this.emptyRel;
    }

    public static double getAmount(double emptyLvlValue, double emptyLvlValue2, double emptyLvlValue3, boolean emptyLvlFlag) {
        return HeightDeltaMath.getHeightDeltaScore(emptyLvlValue, true) - 0.05 * emptyLvlValue2 - 4.0 * emptyLvlValue3 + (emptyLvlFlag ? 0.4 : 0.0);
    }

    private void handleEmptyFlag(Cells cells, int emptyValue, int constDeflectValue, int x3, double emptyRelValue, double groundY, double emptyValue6, double emptyValue7, double emptyValue8, double emptyValue9, double emptyValue10, AmountConstTime.Spot spot, Pick pick, Set<Long> set, List<Cand> list, int[] emptyValues) {
        double emptyLimit;
        if (this.emptyValue < 72 && !((emptyLimit = (double)constDeflectValue - emptyValue7) < -3.5) && !(emptyLimit > (this.emptyFlag ? 1.0E-9 : 0.5)) && set.add(EmptyLvl.getTime(emptyValue, constDeflectValue, x3))) {
            double emptyLvlValue = (double)emptyValue + 0.5;
            double levelOffset = (double)x3 + 0.5;
            if (!EmptyLvl.canFlag2(emptyLvlValue, (double)constDeflectValue + 1.62, levelOffset, emptyRelValue, groundY, emptyValue6) || EmptyLvl.canFlag(emptyLvlValue, constDeflectValue, levelOffset, emptyRelValue, groundY, emptyValue6)) {
                emptyValues[0] = Math.max(emptyValues[0], 0);
            } else if (this.emptyFlag && EmptyLvl.canFlag(emptyLimit, emptyLvlValue, levelOffset, emptyRelValue, emptyValue6)) {
                emptyValues[0] = Math.max(emptyValues[0], 3);
            } else if (!cells.canWorld(emptyValue, constDeflectValue, x3)) {
                emptyValues[0] = Math.max(emptyValues[0], 1);
            } else if ((cells.getTimeWorld(emptyValue, constDeflectValue, x3) & 0x57F) != 0) {
                emptyValues[0] = Math.max(emptyValues[0], 2);
            } else if (emptyLimit <= -0.5 && cells.getMutableHazard(emptyValue, constDeflectValue, x3) < 2) {
                emptyValues[0] = Math.max(emptyValues[0], 3);
            } else {
                ++this.emptyValue;
                double hypot = Math.hypot(emptyLvlValue - emptyValue8, levelOffset - emptyValue10);
                double emptyValue12 = EmptyLvl.getAmount(hypot, (double)constDeflectValue - emptyValue9);
                double emptyValue13 = 0.0;
                if (spot != null) {
                    double sqrt = Math.sqrt(EmptyLvl.getAmountForDouble(emptyLvlValue - spot.getX()) + EmptyLvl.getAmountForDouble((double)constDeflectValue - spot.getY()) + EmptyLvl.getAmountForDouble(levelOffset - spot.getZ()));
                    emptyValue13 = HeightDeltaMath.getDistanceWeightedReachFraction(constDeflectValue, sqrt, spot.getAmount());
                }
                boolean emptyFlag = pick != null && pick.canFlag(emptyValue, constDeflectValue, x3);
                list.add(new Cand(emptyValue, constDeflectValue, x3, emptyLimit, EmptyLvl.getAmount(emptyLimit, emptyValue12, emptyValue13, emptyFlag, EmptyLvl.getAmount(cells, emptyValue, constDeflectValue, x3, emptyRelValue, groundY, emptyValue6)), hypot, emptyValue12));
            }
        }
    }

    private static boolean canFlag(double emptyLvlLimit, double emptyLvlValue, double levelOffset, double emptyLvlValue3, double emptyLvlValue4) {
        return emptyLvlLimit > -0.5 && Math.hypot(emptyLvlValue - emptyLvlValue3, levelOffset - emptyLvlValue4) < 2.0;
    }

    private static String formatSeek(int seekValue, int seekValue2, int seekValue3, double seekValue4, double emptyLvlValue, double seekValue6) {
        double hypot = Math.hypot((double)seekValue + 0.5 - seekValue4, (double)seekValue3 + 0.5 - seekValue6);
        return hypot <= 0.6 && Math.abs(emptyLvlValue - (double)seekValue2) <= 0.6 ? OK_TEXT : SEEK;
    }

    public static interface Cells {
        public boolean canWorld(int var1, int var2, int var3);

        default public boolean canMutableState(int mutableValue, int mutableValue2, int mutableValue3) {
            return false;
        }

        public int getMutableHazard(int var1, int var2, int var3);

        public boolean canAbsentRaycast(double var1, double var3, double var5, double var7, double var9, double var11);

        public int getTimeWorld(int var1, int var2, int var3);
    }

    public record Pick(int x, int y, int z, double rel, double value, double dist, double eta, String state, boolean high) {
        public Pick(int state, int z, int y, double x, double value, double eta, double dist, String rel) {
            this(state, z, y, x, value, eta, dist, rel, false);
        }

        public boolean canFlag(int cx, int cy, int cz) {
            return this.x == cx && this.y == cy && this.z == cz;
        }

        public double getAmount() {
            return (double)this.z + 0.5;
        }

        public double getAmount2() {
            return (double)this.x + 0.5;
        }
    }

    private record Cand(int x, int y, int z, double rel, double score, double dist, double eta) {
    }

    public static interface Threat {
        public boolean ok(double var1, double var3, double var5);
    }

    private static final class Mc
    implements Cells {
        private int cachedBlockState;
        private final BlockPos.Mutable mutable = new BlockPos.Mutable();
        private long lastQueryTimeMs = Long.MIN_VALUE;
        private final World world;

        Mc(World world2) {
            this.world = world2;
        }

        @Override
        public boolean canMutableState(int mutableValue, int mutableValue2, int mutableValue3) {
            this.mutable.set(mutableValue, mutableValue2, mutableValue3);
            BlockState blockState = this.world.getBlockState((BlockPos)this.mutable);
            if ((blockState.isAir() || blockState.isReplaceable()) && blockState.getFluidState().isEmpty()) {
                this.mutable.set(mutableValue, mutableValue2 - 1, mutableValue3);
                return !this.world.getBlockState((BlockPos)this.mutable).isAir();
            }
            return false;
        }

        @Override
        public boolean canAbsentRaycast(double x, double y, double z, double x2, double y2, double z2) {
            Vec3d vec3d = new Vec3d(x, y, z);
            Vec3d vec3d2 = new Vec3d(x2, y2, z2);
            return vec3d.squaredDistanceTo(vec3d2) < 1.0E-8 ? true : this.world.raycast(new RaycastContext(vec3d, vec3d2, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, ShapeContext.absent())).getType() == HitResult.Type.MISS;
        }

        @Override
        public boolean canWorld(int x2, int y2, int z2) {
            BlockPos blockPos = new BlockPos(x2, y2, z2);
            return StateBlockUtilsCenter.canDown(this.world, blockPos) && (this.getTimeWorld(x2, y2, z2) & 0x11F) == 0;
        }

        @Override
        public int getMutableHazard(int mutableHazardValue, int mutableHazardValue2, int mutableHazardValue3) {
            int mutableHazard = 0;
            for (int i = 0; i < 4; ++i) {
                this.mutable.set(mutableHazardValue + mutableHazardTable[i], mutableHazardValue2, mutableHazardValue3 + reachHazardValues[i]);
                if (!StateBlockUtilsCenter.canCollisionShape(this.world, (BlockPos)this.mutable)) continue;
                this.mutable.set(mutableHazardValue + mutableHazardTable[i], mutableHazardValue2 + 1, mutableHazardValue3 + reachHazardValues[i]);
                if (!StateBlockUtilsCenter.canCollisionShape(this.world, (BlockPos)this.mutable)) continue;
                ++mutableHazard;
            }
            return mutableHazard;
        }

        @Override
        public int getTimeWorld(int x2, int y2, int z2) {
            long time = EmptyLvl.getTime(x2, y2, z2);
            if (time != this.lastQueryTimeMs) {
                this.cachedBlockState = BlockHazardFlags.getExtendedHazardFlags(this.world, new BlockPos(x2, y2, z2));
                this.lastQueryTimeMs = time;
            }
            return this.cachedBlockState;
        }
    }
}

