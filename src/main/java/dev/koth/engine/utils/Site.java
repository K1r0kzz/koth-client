/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.BloodhoundEvidenceAggregation;
import dev.koth.engine.utils.BloodhoundSiteClassification;
import dev.koth.engine.utils.BloodhoundTrustGate;
import dev.koth.engine.utils.Clue;
import dev.koth.engine.utils.Sense;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public final class Site {
    final int[] clueJoinTable;
    boolean clueJoinActive;
    boolean rememberedActive;
    double averageBlockY;
    static final int[] siteTable = new int[]{0, 0, 10, 10, 10};
    final Map<String, Hit> clueHitMap = new HashMap<String, Hit>();
    boolean siteActive;
    long lastCheckTimeMs;
    double clueJoinAmount;
    long joinValue;
    double joinAmount;
    boolean joinActive = true;
    int clueHitCount;
    List<String> copyOf;
    int clueJoinValue;
    int maxClueStrength;
    long siteValue;
    boolean hasOnlySecondaryHit;
    List<String> copyOfClueJoin;
    int confidenceScore;
    private BloodhoundSiteClassification.Tier classificationTier = BloodhoundSiteClassification.Tier.NONE;
    private long firstDirectBaseAt;
    private long firstCorroboratedBaseAt;
    long earliestTimeMs;
    public final long joinTimeMs;

    BloodhoundSiteClassification.Tier getClassificationTier() {
        return this.classificationTier;
    }

    public boolean isClassificationSettled(long now) {
        long since;
        since = this.classificationTier == BloodhoundSiteClassification.Tier.DIRECT_BASE ? this.firstDirectBaseAt : (this.classificationTier == BloodhoundSiteClassification.Tier.CORROBORATED_BASE ? this.firstCorroboratedBaseAt : 0L);
        if (since <= 0L || now < since) {
            return false;
        }
        return now - since >= BloodhoundTrustGate.settleDelayMs(this.classificationTier == BloodhoundSiteClassification.Tier.DIRECT_BASE, false, false);
    }

    boolean canClue(Clue clue) {
        for (Hit hit : this.clueHitMap.values()) {
            if (hit.clue2ClueJoin != clue) continue;
            return true;
        }
        return false;
    }

    public int getValue(Sense sense) {
        return this.clueJoinTable[sense.ordinal()];
    }

    public int getMax() {
        return this.maxClueStrength;
    }

    double getAmount(double siteValue, double blockZ) {
        double siteFactor = this.joinAmount - siteValue;
        double siteFactor2 = this.clueJoinAmount - blockZ;
        return siteFactor * siteFactor + siteFactor2 * siteFactor2;
    }

    public List<String> getCopyOf() {
        return this.copyOf;
    }

    public void updateFlag() {
        this.rememberedActive = true;
    }

    public int getValue() {
        return this.clueHitMap.size();
    }

    public boolean canTime(long time, long siteValue) {
        if (this.siteValue == 0L || time - this.lastCheckTimeMs > 2000L) {
            this.siteValue = time;
        }
        this.lastCheckTimeMs = time;
        return time - this.siteValue >= siteValue;
    }

    public double getClueJoinAmount() {
        return this.clueJoinAmount;
    }

    public boolean isRememberedActive() {
        return this.rememberedActive;
    }

    public double getJoinAmount() {
        return this.joinAmount;
    }

    public boolean canFlagMax(int siteValue) {
        if (!this.siteActive && !this.joinActive && this.maxClueStrength >= siteValue) {
            this.siteActive = true;
            return true;
        }
        return false;
    }

    public int getClueJoinValue() {
        return this.clueJoinValue;
    }

    void handleClueJoin(long clueJoinValue, int classificationSensitivity) {
        String clueJoinText;
        int max;
        Hit hit4;
        this.clueHitMap.values().removeIf(nowx -> nowx.canClueTime(clueJoinValue));
        EnumMap<Clue, Object> enumMap = new EnumMap<Clue, Object>(Clue.class);
        EnumMap<Clue, String> enumMap2 = new EnumMap<Clue, String>(Clue.class);
        HashMap<Clue, Integer> hashMap = new HashMap<Clue, Integer>();
        Hit hit = null;
        Hit hit2 = null;
        double clueJoinTotal = 0.0;
        double clueJoinTotal2 = 0.0;
        double clueJoinTotal3 = 0.0;
        double clueJoinDivisor = 0.0;
        for (Hit hit3 : this.clueHitMap.values()) {
            if (hit3.clue2ClueJoin == Clue.REMEMBERED) {
                if (hit2 != null && hit3.hitStrength <= hit2.hitStrength) continue;
                hit2 = hit3;
                continue;
            }
            if (hit3.clue2ClueJoin.clueHostActive) {
                if (hit == null || hit3.hitStrength > hit.hitStrength) {
                    hit = hit3;
                }
            } else {
                enumMap.merge(hit3.clue2ClueJoin, hit3.hitStrength, (obj, obj2) -> Integer.sum((Integer)obj, (Integer)obj2));
                if (hit3.joinClueJoin != null && hit3.hitStrength > hashMap.getOrDefault((Object)hit3.clue2ClueJoin, -1)) {
                    hashMap.put(hit3.clue2ClueJoin, hit3.hitStrength);
                    enumMap2.put(hit3.clue2ClueJoin, hit3.joinClueJoin);
                }
            }
            double clueJoinFactor = Math.max(1, hit3.hitStrength);
            clueJoinTotal += (double)hit3.blockX * clueJoinFactor;
            clueJoinTotal2 += (double)hit3.blockY * clueJoinFactor;
            clueJoinTotal3 += (double)hit3.blockZ * clueJoinFactor;
            clueJoinDivisor += clueJoinFactor;
        }
        Hit hit3 = hit4 = hit != null ? hit : hit2;
        if (hit4 != null) {
            this.joinAmount = hit4.blockX;
            this.averageBlockY = hit4.blockY;
            this.clueJoinAmount = hit4.blockZ;
        } else if (clueJoinDivisor > 0.0) {
            this.joinAmount = clueJoinTotal / clueJoinDivisor;
            this.averageBlockY = clueJoinTotal2 / clueJoinDivisor;
            this.clueJoinAmount = clueJoinTotal3 / clueJoinDivisor;
        }
        int clueJoinBound = hit == null ? 0 : Math.min(100, hit.hitStrength);
        int value = hit2 == null ? 0 : hit2.hitStrength;
        Arrays.fill(this.clueJoinTable, 0);
        ArrayList<int[]> arrayList = new ArrayList<int[]>();
        for (Map.Entry entry : enumMap.entrySet()) {
            Clue clue = (Clue)entry.getKey();
            int min2 = Math.min(clue.clueJoinValue, (Integer)entry.getValue());
            int n = clue.sense.ordinal();
            this.clueJoinTable[n] = this.clueJoinTable[n] + min2;
            arrayList.add(new int[]{clue.ordinal(), min2});
        }
        int spotBound = 0;
        int clueJoinCounter = 0;
        for (int i = 0; i < this.clueJoinTable.length; ++i) {
            this.clueJoinTable[i] = Math.min(siteTable[i], this.clueJoinTable[i]);
            spotBound += this.clueJoinTable[i];
            if (this.clueJoinTable[i] <= 0) continue;
            ++clueJoinCounter;
        }
        this.clueJoinTable[Sense.STRUCTURE.ordinal()] = clueJoinBound;
        this.maxClueStrength = max = Math.max(clueJoinBound, value);
        ArrayList<BloodhoundEvidenceAggregation.Evidence> classificationEvidence = new ArrayList<BloodhoundEvidenceAggregation.Evidence>();
        for (Hit currentHit : this.clueHitMap.values()) {
            boolean strongStorage;
            Clue clue = currentHit.clue2ClueJoin;
            BloodhoundEvidenceAggregation.Sense sense = switch (clue.sense) {
                default -> throw new MatchException(null, null);
                case Sense.STRUCTURE -> BloodhoundEvidenceAggregation.Sense.BUILD;
                case Sense.LIGHT -> BloodhoundEvidenceAggregation.Sense.LIGHT;
                case Sense.LIFE -> BloodhoundEvidenceAggregation.Sense.THINGS;
                case Sense.ACTIVITY -> BloodhoundEvidenceAggregation.Sense.ACTIVITY;
                case Sense.PRESENCE -> BloodhoundEvidenceAggregation.Sense.PLAYERS;
            };
            boolean bl = strongStorage = clue == Clue.STORAGE_DOUBLE || clue == Clue.STORAGE_SHULKER || clue == Clue.STORAGE_REUSED;
            if (clue == Clue.STORAGE_OPENED || strongStorage) {
                sense = BloodhoundEvidenceAggregation.Sense.STORAGE;
            }
            BloodhoundEvidenceAggregation.EvidenceKind kind = clue == Clue.BLOCKS || clue == Clue.REMEMBERED ? BloodhoundEvidenceAggregation.EvidenceKind.DIRECT : (clue.clueHostActive ? BloodhoundEvidenceAggregation.EvidenceKind.REMEMBERED : BloodhoundEvidenceAggregation.EvidenceKind.SUPPORT);
            classificationEvidence.add(new BloodhoundEvidenceAggregation.Evidence(clue.name(), sense, kind, currentHit.hitStrength, clue.clueJoinValue, false, false));
        }
        BloodhoundSiteClassification.Result classification = BloodhoundEvidenceAggregation.aggregate(classificationEvidence).classify(classificationSensitivity);
        this.classificationTier = classification.tier();
        if (this.classificationTier == BloodhoundSiteClassification.Tier.DIRECT_BASE && this.firstDirectBaseAt == 0L) {
            this.firstDirectBaseAt = clueJoinValue;
        }
        if (this.classificationTier == BloodhoundSiteClassification.Tier.CORROBORATED_BASE && this.firstCorroboratedBaseAt == 0L) {
            this.firstCorroboratedBaseAt = clueJoinValue;
        }
        this.confidenceScore = classification.confidence();
        this.maxClueStrength = classification.tier() == BloodhoundSiteClassification.Tier.DIRECT_BASE || classification.tier() == BloodhoundSiteClassification.Tier.CORROBORATED_BASE ? classification.confidence() : Math.min(54, classification.confidence());
        this.clueJoinValue = value;
        this.hasOnlySecondaryHit = hit == null && hit2 != null;
        this.clueJoinActive = hit != null && hit.clue2ClueJoin == Clue.BLOCKS;
        this.clueHitCount = clueJoinCounter + (clueJoinBound > 0 ? 1 : 0);
        arrayList.sort((obj3, obj4) -> Integer.compare(((int[])obj4)[1], ((int[])obj3)[1]));
        ArrayList<String> arrayList2 = new ArrayList<String>(4);
        ArrayList<String> arrayList3 = new ArrayList<String>(3);
        clueJoinText = hit != null ? (hit.joinClueJoin != null && !hit.joinClueJoin.isBlank() ? hit.joinClueJoin : hit.clue2ClueJoin.clueJoinText) : (null);
        if (clueJoinText != null) {
            arrayList2.add(clueJoinText);
            arrayList3.add(clueJoinText);
        } else if (hit2 != null && hit2.joinClueJoin != null && !hit2.joinClueJoin.isBlank()) {
            for (String totalPriceData : hit2.joinClueJoin.split(Pattern.quote("|"))) {
                if (totalPriceData.isBlank() || arrayList2.size() >= 2) continue;
                arrayList2.add(totalPriceData);
                arrayList3.add(totalPriceData);
            }
        }
        if (arrayList2.isEmpty() && hit2 != null) {
            arrayList2.add(Clue.REMEMBERED.clueJoinText);
        }
        for (int[] clueJoinValues : arrayList) {
            if (arrayList2.size() >= 3 || clueJoinValues[1] <= 0) break;
            Clue clue2 = Clue.values()[clueJoinValues[0]];
            if (hit != null && clue2.sense == hit.clue2ClueJoin.sense) continue;
            String clueJoinText3 = (String)enumMap2.get((Object)clue2);
            arrayList2.add(clueJoinText3 != null && !clueJoinText3.isBlank() ? clueJoinText3 : clue2.clueJoinText);
        }
        this.copyOfClueJoin = List.copyOf(arrayList2);
        this.copyOf = List.copyOf(arrayList3);
        this.joinActive = false;
    }

    public Iterable<Hit> getValues() {
        return this.clueHitMap.values();
    }

    public double getAmount() {
        return this.averageBlockY;
    }

    public int getConfidenceScore() {
        return this.confidenceScore;
    }

    Site(long time, double amount, double amount2, double amount3, long min) {
        this.clueJoinTable = new int[Sense.values().length];
        this.copyOfClueJoin = List.of();
        this.copyOf = List.of();
        this.joinTimeMs = time;
        this.joinAmount = amount;
        this.averageBlockY = amount2;
        this.clueJoinAmount = amount3;
        this.earliestTimeMs = min;
        this.joinValue = min;
    }

    public long getMin() {
        return this.earliestTimeMs;
    }

    public List<String> getCopyOfClueJoin() {
        return this.copyOfClueJoin;
    }

    public int getClueHitCount() {
        return this.clueHitCount;
    }

    public static final class Hit {
        long hitTimeMs;
        public final String clueText;
        public final int blockY;
        public final int blockZ;
        public final int blockX;
        int hitStrength;
        String joinClueJoin;
        public final Clue clue2ClueJoin;
        public final long clueValue;
        final long hitValue;

        Hit(String text, Clue clue2, int blockX, int blockY, int blockZ, long time, int max, String join, long time2) {
            this.clueText = text;
            this.clue2ClueJoin = clue2;
            this.blockX = blockX;
            this.blockY = blockY;
            this.blockZ = blockZ;
            this.clueValue = time;
            this.hitStrength = max;
            this.joinClueJoin = join;
            this.hitValue = time2;
            this.hitTimeMs = time2;
        }

        public String getJoin() {
            return this.joinClueJoin;
        }

        public int getMax() {
            return this.hitStrength;
        }

        boolean canClueTime(long clueValue) {
            return this.clue2ClueJoin.isTime() && clueValue - this.hitTimeMs > this.clue2ClueJoin.cooldownMs;
        }
    }
}

