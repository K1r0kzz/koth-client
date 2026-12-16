/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.config.FightStatTotals;
import dev.koth.engine.config.OpponentProfileStore;
import dev.koth.engine.utils.AmountAmounts;
import dev.koth.engine.utils.CrystalPop;
import dev.koth.engine.utils.HabitsRecordData;
import dev.koth.engine.utils.MaxMin;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public final class MinVec {
    private final FightStatTotals classPearlJson;
    private final AmountAmounts armsAmountAmounts = new AmountAmounts();
    private final String vecText;
    private final String uidText;
    private boolean armsActive;
    private final UUID uUID;
    private int habitScore;
    private final MaxMin maxMin = new MaxMin();
    private boolean uidActive;
    private final CrystalPop crystalPop;

    public MaxMin getMaxMin() {
        return this.maxMin;
    }

    public String getText() {
        return this.vecText;
    }

    public boolean isFlag() {
        return this.armsActive;
    }

    public String getUidText() {
        return this.uidText;
    }

    public void updateMinFlag() {
        if (this.habitScore < 1000000) {
            ++this.habitScore;
        }
        this.uidActive = true;
    }

    public FightStatTotals getClassPearlJson() {
        return this.classPearlJson;
    }

    public MinVec(String vecText, UUID uUID, Random random) {
        this.classPearlJson = new FightStatTotals();
        this.uidText = vecText == null ? "" : vecText;
        this.uUID = uUID;
        this.vecText = OpponentProfileStore.toProfileKey(vecText);
        this.crystalPop = new CrystalPop(random);
    }

    public CrystalPop getCrystalPop() {
        return this.crystalPop;
    }

    public AmountAmounts getArmsAmountAmounts() {
        return this.armsAmountAmounts;
    }

    public void handleMinArms(HabitsRecordData habitsRecordData) {
        if (habitsRecordData != null) {
            this.armsAmountAmounts.handleAmountAmounts(habitsRecordData.cal());
            this.maxMin.handlePearlTime(habitsRecordData.habits());
            LinkedHashMap<String, Map<String, CrystalPop.Arm>> armsMap = new LinkedHashMap<String, Map<String, CrystalPop.Arm>>();
            if (habitsRecordData.arms() != null) {
                for (Map.Entry<String, Map<String, double[]>> outerEntry : habitsRecordData.arms().entrySet()) {
                    if (outerEntry.getValue() == null) continue;
                    LinkedHashMap<String, CrystalPop.Arm> armsForKey = new LinkedHashMap<String, CrystalPop.Arm>();
                    for (Map.Entry entry : outerEntry.getValue().entrySet()) {
                        double[] armsValues = (double[])entry.getValue();
                        if (armsValues == null || armsValues.length < 2) continue;
                        armsForKey.put((String)entry.getKey(), new CrystalPop.Arm(armsValues[0], armsValues[1]));
                    }
                    armsMap.put(outerEntry.getKey(), armsForKey);
                }
            }
            this.crystalPop.handleMeanEnum(armsMap);
            this.classPearlJson.addTotals(FightStatTotals.fromStatsArray(habitsRecordData.stats()));
            this.habitScore = (int)Math.min(1000000L, (long)this.habitScore + (long)FightStatTotals.clampCount(habitsRecordData.v()));
            this.armsActive = true;
        }
    }

    public boolean isUidActive() {
        return this.uidActive;
    }

    public HabitsRecordData getUidMin(long uidBound) {
        this.uidActive = false;
        LinkedHashMap<String, Map<String, double[]>> armsMap = new LinkedHashMap<String, Map<String, double[]>>();
        for (Map.Entry<String, Map<String, CrystalPop.Arm>> outerEntry : this.crystalPop.getEnum().entrySet()) {
            LinkedHashMap<String, double[]> armsForKey = new LinkedHashMap<String, double[]>();
            for (Map.Entry entry : outerEntry.getValue().entrySet()) {
                armsForKey.put((String)entry.getKey(), new double[]{((CrystalPop.Arm)entry.getValue()).n(), ((CrystalPop.Arm)entry.getValue()).mean()});
            }
            armsMap.put(outerEntry.getKey(), armsForKey);
        }
        return new HabitsRecordData(1, this.uidText.toLowerCase(Locale.ROOT), this.uUID == null ? "" : this.uUID.toString(), Math.max(0L, uidBound), this.habitScore, this.armsAmountAmounts.getAmountAmounts(), this.maxMin.getAmountJumpResetCounts(), armsMap, this.classPearlJson.toStatsArray());
    }

    public void updateFlag() {
        this.uidActive = true;
    }

    public int getMin() {
        return this.habitScore;
    }

    public UUID getUUID() {
        return this.uUID;
    }
}

