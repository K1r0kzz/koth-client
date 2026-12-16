/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.KnifeInspectClip;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class KnifeSoundCues {
    public static final String DEPLOY = "deploy";
    public static final String LAND = "keys_land";
    public static final Map<String, Vanilla> MINECRAFT_BLOCK_MAP = Map.of("deploy", new Vanilla("minecraft:item.flintandsteel.use", 1.5f, 0.8f), "deploy_butterfly", new Vanilla("minecraft:block.chain.place", 1.6f, 0.4f), "swish", new Vanilla("minecraft:item.brush.brushing.generic", 1.9f, 4.5f), "keys_land", new Vanilla("minecraft:item.flintandsteel.use", 1.8f, 0.75f), "tick", new Vanilla("minecraft:block.note_block.hat", 1.8f, 0.45f), "lock", new Vanilla("minecraft:block.note_block.hat", 1.3f, 0.65f), "keys", new Vanilla("minecraft:block.chain.place", 1.9f, 0.3f), "ring", new Vanilla("minecraft:block.amethyst_block.hit", 1.6f, 0.55f));
    public static final String SWISH = "swish";
    public static final String TICK = "tick";
    private static final Map<CueKey, List<Cue>> BLOCK_MINECRAFT_MAP = new ConcurrentHashMap<CueKey, List<Cue>>();
    public static final String DEPLOY_BUTTERFLY = "deploy_butterfly";
    public static final String KEYS_LABEL = "keys";
    static final int SINGLE_STEP = 1;
    public static final String RING = "ring";
    public static final String LOCK = "lock";

    static Cue getTick(float knifeSoundValue, double knifeSoundBound) {
        return new Cue(knifeSoundValue, TICK, (float)(0.3 + 0.12 * KnifeSoundCues.getAmount((knifeSoundBound - 200.0) / 1300.0, 0.0, 1.0)), (float)(1.0 + 0.05 * KnifeSoundCues.getAmount(knifeSoundBound / 2000.0, 0.0, 1.0)));
    }

    static void handle(List<Cue> list, float[] knifeSoundValues, float[] knifeSoundValues2, double knifeSoundDivisor) {
        int knifeSoundDivisor2 = knifeSoundValues.length - 1;
        int knifeSoundValue = Math.max(1, (int)Math.round(0.06 / knifeSoundDivisor));
        boolean knifeSoundFlag = false;
        for (int i = 1; i <= knifeSoundDivisor2; ++i) {
            double knifeSoundLimit = KnifeSoundCues.getMin(knifeSoundValues[i] + knifeSoundValues2[i]);
            if (knifeSoundLimit > 30.0) {
                knifeSoundFlag = true;
            }
            if (!knifeSoundFlag || !(knifeSoundLimit < 4.0)) continue;
            knifeSoundFlag = false;
            double knifeSoundBound = 0.0;
            for (int j = Math.max(1, i - knifeSoundValue); j <= i; ++j) {
                knifeSoundBound = Math.max(knifeSoundBound, (double)Math.abs(knifeSoundValues[j] + knifeSoundValues2[j] - (knifeSoundValues[j - 1] + knifeSoundValues2[j - 1])) / knifeSoundDivisor);
            }
            list.add(knifeSoundBound > 200.0 ? KnifeSoundCues.getLand((float)i / (float)knifeSoundDivisor2, knifeSoundBound) : KnifeSoundCues.getTick((float)i / (float)knifeSoundDivisor2, knifeSoundBound));
        }
        KnifeSoundCues.handle(list, knifeSoundValues, knifeSoundDivisor);
        KnifeSoundCues.handle(list, knifeSoundValues2, knifeSoundDivisor);
    }

    static List<Cue> getTick(float[] knifeSoundValues, double knifeSoundDivisor) {
        ArrayList<Cue> arrayList = new ArrayList<Cue>();
        int knifeSoundLimit = knifeSoundValues.length - 1;
        int max2 = Math.max(1, (int)Math.round(0.09 / knifeSoundDivisor));
        int knifeSoundLimit3 = -1;
        double knifeSoundBound = 0.0;
        for (int i = 1; i <= knifeSoundLimit; ++i) {
            double apiPutBound = KnifeSoundCues.getAmount(knifeSoundValues, i, knifeSoundDivisor);
            if (apiPutBound > 500.0) {
                knifeSoundLimit3 = i;
                knifeSoundBound = Math.max(knifeSoundBound, apiPutBound);
                continue;
            }
            if (!(apiPutBound < 80.0) || knifeSoundLimit3 < 0) continue;
            if (i - knifeSoundLimit3 <= max2) {
                arrayList.add(new Cue((float)i / (float)knifeSoundLimit, TICK, (float)(0.28 + 0.06 * KnifeSoundCues.getAmount(knifeSoundBound / 2000.0, 0.0, 1.0)), 0.92f));
            }
            knifeSoundLimit3 = -1;
            knifeSoundBound = 0.0;
        }
        return arrayList;
    }

    public static List<Cue> getMinecraftBlock(String minecraftBlockText, KnifeInspectClip knifeInspectClip, double minecraftBlockLimit) {
        if (knifeInspectClip != null && minecraftBlockLimit > 0.0) {
            List<Cue> putIfAbsent;
            CueKey cueKey = new CueKey(minecraftBlockText, knifeInspectClip, Double.doubleToLongBits(minecraftBlockLimit));
            List<Cue> block_minecraft_map = BLOCK_MINECRAFT_MAP.get(cueKey);
            if (block_minecraft_map != null) {
                return block_minecraft_map;
            }
            List<Cue> copyOf = List.copyOf(KnifeSoundCues.getStilettoButterfly(minecraftBlockText, knifeInspectClip, minecraftBlockLimit));
            if (BLOCK_MINECRAFT_MAP.size() > 64) {
                BLOCK_MINECRAFT_MAP.clear();
            }
            return (putIfAbsent = BLOCK_MINECRAFT_MAP.putIfAbsent(cueKey, copyOf)) != null ? putIfAbsent : copyOf;
        }
        return new ArrayList<Cue>();
    }

    public static float getAmount(double knifeSoundValue) {
        double knifeSoundValue2 = KnifeSoundCues.getAmount(knifeSoundValue, 0.0, 1.0);
        return knifeSoundValue2 <= 0.8 ? (float)(0.3 * knifeSoundValue2 / 0.8) : (float)(0.3 + 0.7 * (knifeSoundValue2 - 0.8) / 0.19999999999999996);
    }

    static double getAmount(double knifeSoundLimit, double knifeSoundLimit2, double knifeSoundValue) {
        return knifeSoundLimit < knifeSoundLimit2 ? knifeSoundLimit2 : (knifeSoundLimit > knifeSoundValue ? knifeSoundValue : knifeSoundLimit);
    }

    static List<Cue> getLandVolume(List<Cue> list, double landVolumeFactor) {
        ArrayList<Cue> arrayList = new ArrayList<Cue>(list.size());
        double landVolumeValue = Double.NEGATIVE_INFINITY;
        int landVolumeValue2 = 0;
        for (Cue cue : list) {
            if (!LAND.equals(cue.sound())) {
                arrayList.add(cue);
                continue;
            }
            double landVolumeValue3 = (double)cue.p() * landVolumeFactor;
            landVolumeValue2 = landVolumeValue3 - landVolumeValue < 0.3 ? landVolumeValue2 + 1 : 0;
            landVolumeValue = landVolumeValue3;
            double max4 = Math.max(Math.min(0.45, (double)cue.volume()), (double)cue.volume() * Math.pow(0.85, landVolumeValue2 / 2));
            arrayList.add(new Cue(cue.p(), cue.sound(), (float)max4, cue.pitch()));
        }
        return arrayList;
    }

    static void handle(List<Cue> list, float[] knifeSoundValues, double knifeSoundDivisor) {
        int knifeSoundLimit = knifeSoundValues.length - 1;
        int knifeSoundValue = Math.max(1, (int)Math.round(0.04 / knifeSoundDivisor));
        for (double knifeSoundValue2 : new double[]{0.0, 180.0}) {
            boolean knifeSoundFlag = false;
            for (int i = 1; i <= knifeSoundLimit; ++i) {
                double abs2 = Math.abs((double)knifeSoundValues[i] - knifeSoundValue2);
                if (abs2 > 25.0) {
                    knifeSoundFlag = true;
                }
                if (!knifeSoundFlag || !(abs2 < 3.0)) continue;
                knifeSoundFlag = false;
                double knifeSoundBound = 0.0;
                for (int j = Math.max(1, i - knifeSoundValue); j <= i; ++j) {
                    knifeSoundBound = Math.max(knifeSoundBound, KnifeSoundCues.getAmount(knifeSoundValues, j, knifeSoundDivisor));
                }
                if (!(knifeSoundBound >= 250.0)) continue;
                list.add(KnifeSoundCues.getTick((float)i / (float)knifeSoundLimit, knifeSoundBound));
            }
        }
    }

    static void handleTickLock(List<Cue> list, float[] lockValues, double lockDivisor) {
        boolean lockFlag = false;
        boolean lockFlag2 = false;
        boolean lockFlag3 = lockValues[0] >= 170.0f;
        boolean lockFlag4 = lockValues[0] < 1.0f;
        int lockLimit = lockValues.length - 1;
        int lockFactor = Math.max(1, (int)Math.round(0.03 / lockDivisor));
        for (int i = 1; i <= lockLimit; ++i) {
            float lockLimit2 = lockValues[i];
            float lockValue = (float)i / (float)lockLimit;
            if (lockFlag4 && lockLimit2 > 3.0f) {
                list.add(new Cue(lockValue, TICK, 0.36f, 1.04f));
                lockFlag4 = false;
            }
            if (lockLimit2 < 1.0f) {
                lockFlag4 = true;
            }
            if (lockLimit2 > 25.0f) {
                lockFlag = true;
            }
            if (lockLimit2 < 140.0f) {
                lockFlag2 = true;
            }
            if (lockFlag && lockLimit2 < 3.0f) {
                double lockValue2 = (double)Math.abs(lockValues[i] - lockValues[Math.max(0, i - lockFactor)]) / ((double)lockFactor * lockDivisor);
                list.add(new Cue(lockValue, LOCK, (float)(0.45 + 0.07 * KnifeSoundCues.getAmount(lockValue2 / 2500.0, 0.0, 1.0)), 1.0f));
                lockFlag = false;
            }
            if (lockFlag2 && lockLimit2 > 168.0f) {
                list.add(new Cue(lockValue, TICK, 0.4f, 0.94f));
                lockFlag2 = false;
                lockFlag3 = true;
            }
            if (!lockFlag3 || !(lockLimit2 < 166.0f)) continue;
            list.add(new Cue(lockValue, TICK, 0.36f, 1.04f));
            lockFlag3 = false;
        }
    }

    static double getAmount(float[] knifeSoundValues, int index, double knifeSoundDivisor) {
        return (double)Math.abs(knifeSoundValues[index] - knifeSoundValues[index - 1]) / knifeSoundDivisor;
    }

    static List<Cue> getItems(List<Cue> list, List<Cue> list2, double knifeSoundFactor) {
        ArrayList<Cue> arrayList = new ArrayList<Cue>();
        ArrayList<Cue> arrayList2 = new ArrayList<Cue>(list);
        arrayList2.sort(Comparator.<Cue>comparingDouble(cue -> -cue.volume()).thenComparingDouble(Cue::p));
        for (Cue totalPriceData : arrayList2) {
            if (arrayList.size() >= 1) break;
            boolean knifeSoundFlag = true;
            for (Cue cue3 : list2) {
                if (!((double)Math.abs(totalPriceData.p() - cue3.p()) * knifeSoundFactor < 0.18)) continue;
                knifeSoundFlag = false;
            }
            if (!knifeSoundFlag) continue;
            arrayList.add(totalPriceData);
        }
        return arrayList;
    }

    private KnifeSoundCues() {
    }

    static List<Cue> getItems(List<Cue> list, double knifeSoundDivisor, int knifeSoundValue) {
        ArrayList<Cue> arrayList = new ArrayList<Cue>(list);
        arrayList.sort(Comparator.<Cue>comparingDouble(cue -> -cue.volume()).thenComparingDouble(Cue::p));
        ArrayList<Cue> arrayList2 = new ArrayList<Cue>();
        double knifeSoundValue2 = 1.0 - 0.06 / knifeSoundDivisor;
        for (Cue totalPriceData : arrayList) {
            if (arrayList2.size() >= knifeSoundValue) break;
            if (totalPriceData.p() < 0.0f || (double)totalPriceData.p() > knifeSoundValue2) continue;
            boolean knifeSoundFlag = true;
            for (Cue cue3 : arrayList2) {
                if (!((double)Math.abs(totalPriceData.p() - cue3.p()) * knifeSoundDivisor < 0.12)) continue;
                knifeSoundFlag = false;
            }
            if (!knifeSoundFlag) continue;
            arrayList2.add(totalPriceData);
        }
        arrayList2.sort(Comparator.comparingDouble(Cue::p));
        return arrayList2;
    }

   private static List<KnifeSoundCues.Cue> getStilettoButterfly(String stilettoButterflyText, KnifeInspectClip knifeInspectClip, double stilettoButterflyLimit) {
      ArrayList arrayList = new ArrayList();
      if (knifeInspectClip != null && stilettoButterflyLimit > 0.0) {
         float[][] floats = new float[17][4001];

         for (int i = 0; i < 17; i++) {
            for (int j = 0; j <= 4000; j++) {
               floats[i][j] = knifeInspectClip.getTracks(i, j / 4000.0F);
            }
         }

         double styleScaled = stilettoButterflyLimit / 4000.0;
         if ("Butterfly".equals(stilettoButterflyText)) {
            int stilettoButterflyValue = Math.max(1, Math.min(10, (int)Math.floor(2.7 * stilettoButterflyLimit)));
            handle(arrayList, floats[15], floats[16], styleScaled);
            arrayList.sort(Comparator.comparingDouble(KnifeSoundCues.Cue::p));
            List list = getItems(getLandVolume(arrayList, stilettoButterflyLimit), stilettoButterflyLimit, stilettoButterflyValue);
            List items2 = getItems(floats[12], styleScaled);
            items2.addAll(getItems(floats[11], styleScaled));
            ArrayList arrayList2 = new ArrayList(list);
            arrayList2.addAll(getItems(items2, list, stilettoButterflyLimit));
            return getItems(arrayList2, stilettoButterflyLimit, stilettoButterflyValue);
         } else {
            List tick = getTick(floats[11], styleScaled);
            tick.addAll(getTick(floats[12], styleScaled));
            tick.sort(Comparator.<KnifeSoundCues.Cue>comparingDouble(cue -> -cue.volume()).thenComparingDouble(KnifeSoundCues.Cue::p));
            arrayList.addAll(tick.subList(0, Math.min(2, tick.size())));
            if ("Stiletto".equals(stilettoButterflyText)) {
               handleTickLock(arrayList, floats[14], styleScaled);
               return getItems(arrayList, stilettoButterflyLimit, 6);
            } else {
               return getItems(arrayList, stilettoButterflyLimit, 2);
            }
         }
      } else {
         return arrayList;
      }
   }

    static List<Cue> getItems(float[] knifeSoundValues, double knifeSoundFactor) {
        ArrayList<Cue> arrayList = new ArrayList<Cue>();
        int knifeSoundLimit = knifeSoundValues.length - 1;
        int knifeSoundCounter = 1;
        while (knifeSoundCounter <= knifeSoundLimit) {
            if (KnifeSoundCues.getAmount(knifeSoundValues, knifeSoundCounter, knifeSoundFactor) < 600.0) {
                ++knifeSoundCounter;
                continue;
            }
            int knifeSoundValue = knifeSoundCounter;
            double knifeSoundBound = 0.0;
            while (knifeSoundCounter <= knifeSoundLimit && KnifeSoundCues.getAmount(knifeSoundValues, knifeSoundCounter, knifeSoundFactor) >= 600.0) {
                knifeSoundBound = Math.max(knifeSoundBound, KnifeSoundCues.getAmount(knifeSoundValues, knifeSoundCounter++, knifeSoundFactor));
            }
            if (!((double)(knifeSoundCounter - knifeSoundValue) * knifeSoundFactor >= 0.12) || !((double)Math.abs(knifeSoundValues[knifeSoundCounter - 1] - knifeSoundValues[knifeSoundValue - 1]) >= 150.0)) continue;
            arrayList.add(new Cue((float)(knifeSoundValue + knifeSoundCounter - 1) * 0.5f / (float)knifeSoundLimit, KEYS_LABEL, (float)(0.32 + 0.04 * KnifeSoundCues.getAmount(knifeSoundBound / 2000.0, 0.0, 1.0)), 1.0f));
        }
        return arrayList;
    }

    public static double getDeployButterfly(String deployButterflyText) {
        return !KEYS_LABEL.equals(deployButterflyText) && !LAND.equals(deployButterflyText) && !DEPLOY_BUTTERFLY.equals(deployButterflyText) ? 0.05 : 0.09;
    }

    static double getMin(double knifeSoundValue) {
        double knifeSoundTotal = knifeSoundValue % 360.0;
        if (knifeSoundTotal < 0.0) {
            knifeSoundTotal += 360.0;
        }
        return Math.min(knifeSoundTotal, 360.0 - knifeSoundTotal);
    }

    static Cue getLand(float landValue, double knifeSoundBound) {
        return new Cue(landValue, LAND, (float)(0.45 + 0.2 * KnifeSoundCues.getAmount((knifeSoundBound - 600.0) / 2400.0, 0.0, 1.0)), (float)(0.97 + 0.08 * KnifeSoundCues.getAmount(knifeSoundBound / 3000.0, 0.0, 1.0)));
    }

    public static double getAmount(int knifeSoundValue, double knifeSoundValue2) {
        return knifeSoundValue == 4 ? knifeSoundValue2 : 0.8;
    }

    public record Cue(float p, String sound, float volume, float pitch) {
    }

    private record CueKey(String style, KnifeInspectClip clip, long secs) {
    }

    public record Vanilla(String id, float pitch, float volume) {
    }
}

