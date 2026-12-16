/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.AmountAmounts;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class CrystalPop {
    public static final List<String> OPENER_POP_ANCHOR_ITEMS = List.of("KB_HIT_CRYSTAL", "KB_POP_BUILD", "PUNCH_POP", "CRYSTAL_LAUNCH", "ANCHOR_BELOW");
    public static final List<String> ANCHOR_GROUND_ITEMS = List.of("AIR", "ANCHOR", "GROUND");
    private final EnumMap<Family, LinkedHashMap<String, LinkedHashMap<String, double[]>>> enumMap = new EnumMap(Family.class);
    public static final List<String> POP_ANCHOR_ITEMS = List.of("2.3", "2.6", "2.9");
    private final Random random;

    public void handleMeanEnum(Map<String, Map<String, Arm>> map) {
        this.updateEnum();
        if (map != null) {
            for (Map.Entry<String, Map<String, Arm>> entry : map.entrySet()) {
                int indexOf;
                String meanEnumText = entry.getKey();
                if (meanEnumText == null || entry.getValue() == null || (indexOf = meanEnumText.indexOf(124)) < 0) continue;
                Family finisherOpenerType = CrystalPop.getFinisherOpenerType(meanEnumText.substring(0, indexOf));
                String substring = meanEnumText.substring(indexOf + 1);
                if (finisherOpenerType == null || !CrystalPop.canFlag(substring)) continue;
                List<String> anchorPop = CrystalPop.getAnchorPop(finisherOpenerType);
                LinkedHashMap<String, double[]> linkedHashMap = new LinkedHashMap<String, double[]>();
                for (Map.Entry entry2 : entry.getValue().entrySet()) {
                    String up = (String)entry2.getKey();
                    Arm arm = (Arm)entry2.getValue();
                    if (up == null || arm == null || !anchorPop.contains(up) || linkedHashMap.size() >= 8) continue;
                    double meanEnumValue = Double.isNaN(arm.n()) ? 0.0 : AmountAmounts.getAmount(arm.n(), 0.0, 1000000.0);
                    double meanEnumValue2 = AmountAmounts.getAmount(arm.mean(), -1.0, 1.0, CrystalPop.getPopCrystal(finisherOpenerType, up));
                    linkedHashMap.put(up, new double[]{meanEnumValue, meanEnumValue2});
                }
                if (linkedHashMap.isEmpty()) continue;
                LinkedHashMap<String, LinkedHashMap<String, double[]>> enummap = this.enumMap.get((Object)finisherOpenerType);
                enummap.remove(substring);
                enummap.put(substring, linkedHashMap);
                CrystalPop.handleForLinkedHashMap(enummap);
            }
        }
    }

    private static boolean canFlag(char crystalPopLimit) {
        return crystalPopLimit >= 'a' && crystalPopLimit <= 'z' || crystalPopLimit >= 'A' && crystalPopLimit <= 'Z' || crystalPopLimit >= '0' && crystalPopLimit <= '9' || crystalPopLimit == '_' || crystalPopLimit == '.' || crystalPopLimit == '|' || crystalPopLimit == '-';
    }

    private static double getAmount(Map<String, Double> map, String crystalPopText) {
        Double double2;
        Double d = double2 = map == null ? null : map.get(crystalPopText);
        if (double2 == null) {
            return 0.0;
        }
        if (Double.isNaN(double2)) {
            return Double.NEGATIVE_INFINITY;
        }
        return double2 == Double.POSITIVE_INFINITY ? Double.MAX_VALUE : double2;
    }

    public void updateEnum() {
        for (LinkedHashMap<String, LinkedHashMap<String, double[]>> linkedHashMap : this.enumMap.values()) {
            linkedHashMap.clear();
        }
    }

    private static double getAmount(Map<String, double[]> map) {
        if (map == null) {
            return 0.0;
        }
        double crystalPopTotal = 0.0;
        for (double[] crystalPopValues : map.values()) {
            crystalPopTotal += crystalPopValues[0];
        }
        return crystalPopTotal;
    }

    public static List<String> getAnchorPop(Family family) {
        if (family == null) {
            return List.of();
        }
        return switch (family.ordinal()) {
            default -> throw new MatchException(null, null);
            case 0 -> OPENER_POP_ANCHOR_ITEMS;
            case 1 -> ANCHOR_GROUND_ITEMS;
            case 2 -> POP_ANCHOR_ITEMS;
        };
    }

    public CrystalPop(Random random) {
        this.random = random == null ? new Random() : random;
        for (Family family : Family.values()) {
            this.enumMap.put(family, new LinkedHashMap(32, 0.75f, true));
        }
    }

    public static String formatText(String crystalPopText) {
        if (crystalPopText == null) {
            return "";
        }
        int crystalPopLimit = Math.min(crystalPopText.length(), 48);
        StringBuilder stringBuilder = new StringBuilder(crystalPopLimit);
        for (int i = 0; i < crystalPopLimit; ++i) {
            char charAt = crystalPopText.charAt(i);
            stringBuilder.append(CrystalPop.canFlag(charAt) ? charAt : (char)'_');
        }
        return stringBuilder.toString();
    }

    public Map<String, Map<String, Arm>> getEnum() {
        LinkedHashMap<String, Map<String, Arm>> linkedHashMap = new LinkedHashMap<String, Map<String, Arm>>();
        for (Family family : Family.values()) {
            for (Map.Entry<String, LinkedHashMap<String, double[]>> entry : this.enumMap.get((Object)family).entrySet()) {
                LinkedHashMap<String, Arm> finish = new LinkedHashMap<String, Arm>();
                for (Map.Entry entry2 : entry.getValue().entrySet()) {
                    finish.put((String)entry2.getKey(), new Arm(((double[])entry2.getValue())[0], ((double[])entry2.getValue())[1]));
                }
                linkedHashMap.put(family.name() + "|" + entry.getKey(), finish);
            }
        }
        return linkedHashMap;
    }

    public static boolean canFlag(String crystalPopText) {
        if (crystalPopText != null && crystalPopText.length() <= 48) {
            for (int i = 0; i < crystalPopText.length(); ++i) {
                if (CrystalPop.canFlag(crystalPopText.charAt(i))) continue;
                return false;
            }
            return true;
        }
        return false;
    }

    public static Family getFinisherOpenerType(String finisherOpenerText) {
        if (finisherOpenerText == null) {
            return null;
        }
        for (Family finisherOpenerType : Family.values()) {
            if (!finisherOpenerType.name().equals(finisherOpenerText)) continue;
            return finisherOpenerType;
        }
        return null;
    }

    private static void handle(LinkedHashMap<String, double[]> linkedHashMap) {
        String crystalPopText = null;
        double crystalPopLimit = Double.POSITIVE_INFINITY;
        for (Map.Entry<String, double[]> entry : linkedHashMap.entrySet()) {
            if (!(entry.getValue()[0] < crystalPopLimit)) continue;
            crystalPopLimit = entry.getValue()[0];
            crystalPopText = entry.getKey();
        }
        if (crystalPopText == null) {
            linkedHashMap.clear();
        } else {
            linkedHashMap.remove(crystalPopText);
        }
    }

    private static void handleForLinkedHashMap(LinkedHashMap<String, LinkedHashMap<String, double[]>> linkedHashMap) {
        Iterator<String> iterator = linkedHashMap.keySet().iterator();
        while (linkedHashMap.size() > 16 && iterator.hasNext()) {
            iterator.next();
            iterator.remove();
        }
    }

    public static double getPopCrystal(Family family, String crystalText) {
        if (family == Family.OPENER && crystalText != null) {
            return switch (crystalText) {
                case "KB_HIT_CRYSTAL" -> 0.3;
                case "ANCHOR_BELOW", "PUNCH_POP" -> 0.25;
                case "CRYSTAL_LAUNCH" -> 0.2;
                case "KB_POP_BUILD" -> 0.15;
                default -> 0.0;
            };
        }
        return family == Family.SPACING && "2.6".equals(crystalText) ? 0.1 : 0.0;
    }

    public Arm getEnum(Family family, String enumText, String crystalText) {
        if (family == null) {
            return new Arm(0.0, 0.0);
        }
        LinkedHashMap<String, double[]> get = this.enumMap.get((Object)family).get(CrystalPop.formatText(enumText));
        double[] enumValues = get == null ? null : get.get(crystalText);
        return enumValues == null ? new Arm(0.0, CrystalPop.getPopCrystal(family, crystalText)) : new Arm(enumValues[0], enumValues[1]);
    }

   private LinkedHashMap<String, double[]> getEnum(CrystalPop.Family family, String enumText) {
      LinkedHashMap enummap = this.enumMap.get(family);
      LinkedHashMap linkedHashMap = (LinkedHashMap)enummap.get(enumText);
      if (linkedHashMap == null) {
         linkedHashMap = new LinkedHashMap();
         enummap.put(enumText, linkedHashMap);
         handleForLinkedHashMap(enummap);
      }

      return linkedHashMap;
   }

    public void handle(Family family, String crystalPopText, String crystalText, double crystalPopValue) {
        if (family != null && crystalText != null && CrystalPop.getAnchorPop(family).contains(crystalText)) {
            double crystalPopValue2 = Double.isNaN(crystalPopValue) ? 0.0 : AmountAmounts.getAmount(crystalPopValue, -1.0, 1.0);
            LinkedHashMap<String, double[]> linkedHashMap = this.getEnum(family, CrystalPop.formatText(crystalPopText));
            for (double[] crystalPopValues : linkedHashMap.values()) {
                crystalPopValues[0] = crystalPopValues[0] * 0.97;
            }
            double[] finish = linkedHashMap.get(crystalText);
            if (finish == null) {
                while (linkedHashMap.size() >= 8) {
                    CrystalPop.handle(linkedHashMap);
                }
                finish = new double[]{0.0, CrystalPop.getPopCrystal(family, crystalText)};
                linkedHashMap.put(crystalText, finish);
            }
            finish[0] = Math.min(1000000.0, finish[0] + 1.0);
            finish[1] = AmountAmounts.getAmount(finish[1] + (crystalPopValue2 - finish[1]) / (finish[0] + 2.0), -1.0, 1.0);
        }
    }

    public String formatRandomEnum(Family family, String randomEnumText, List<String> list, Map<String, Double> map, boolean randomEnumFlag) {
        if (family != null && list != null && !list.isEmpty()) {
            List<String> anchorPop = CrystalPop.getAnchorPop(family);
            ArrayList<String> arrayList = new ArrayList<String>();
            ArrayList<Double> arrayList2 = new ArrayList<Double>();
            for (String crystalPopText : list) {
                if (crystalPopText == null || !anchorPop.contains(crystalPopText) || arrayList.contains(crystalPopText)) continue;
                arrayList.add(crystalPopText);
                arrayList2.add(CrystalPop.getAmount(map, crystalPopText));
            }
            if (arrayList.isEmpty()) {
                return null;
            }
            double randomEnumBound = Double.NEGATIVE_INFINITY;
            Iterator iterator = arrayList2.iterator();
            while (iterator.hasNext()) {
                double apiPutBound = (Double)iterator.next();
                randomEnumBound = Math.max(randomEnumBound, apiPutBound);
            }
            ArrayList<String> arrayList3 = new ArrayList<String>();
            ArrayList<Double> arrayList4 = new ArrayList<Double>();
            for (int i = 0; i < arrayList.size(); ++i) {
                boolean randomEnumFlag2;
                double randomEnumLimit = (Double)arrayList2.get(i);
                randomEnumFlag2 = randomEnumBound > 0.0 ? randomEnumLimit >= 0.85 * randomEnumBound : (randomEnumLimit >= randomEnumBound - 0.5);
                if (!randomEnumFlag2) continue;
                arrayList3.add((String)arrayList.get(i));
                arrayList4.add(randomEnumLimit);
            }
            if (arrayList3.size() == 1) {
                return (String)arrayList3.get(0);
            }
            LinkedHashMap<String, double[]> get = this.enumMap.get((Object)family).get(CrystalPop.formatText(randomEnumText));
            double randomEnumValue = CrystalPop.getAmount(get);
            if (randomEnumFlag) {
                double max2 = Math.max(0.05, 3.0 / (20.0 + randomEnumValue));
                if (this.random.nextDouble() < max2) {
                    return (String)arrayList3.get(this.random.nextInt(arrayList3.size()));
                }
            }
            double log = Math.log(1.0 + randomEnumValue);
            String formatRandomEnum = null;
            double negativeInfinity = Double.NEGATIVE_INFINITY;
            double negativeInfinity3 = Double.NEGATIVE_INFINITY;
            for (int j = 0; j < arrayList3.size(); ++j) {
                String lowerCase = (String)arrayList3.get(j);
                double[] randomEnumValues = get == null ? null : get.get(lowerCase);
                double randomEnumValue4 = randomEnumValues == null ? 0.0 : randomEnumValues[0];
                double limit = randomEnumValues == null ? CrystalPop.getPopCrystal(family, lowerCase) : randomEnumValues[1];
                double randomEnumTotal = AmountAmounts.getAmount(limit, -0.8, 1.0);
                if (randomEnumFlag) {
                    randomEnumTotal += 0.4 * Math.sqrt(log / (randomEnumValue4 + 2.0));
                }
                double randomEnumLimit3 = (Double)arrayList4.get(j);
                if (formatRandomEnum != null && !(randomEnumTotal > negativeInfinity) && (randomEnumTotal != negativeInfinity || !(randomEnumLimit3 > negativeInfinity3))) continue;
                formatRandomEnum = lowerCase;
                negativeInfinity = randomEnumTotal;
                negativeInfinity3 = randomEnumLimit3;
            }
            return formatRandomEnum;
        }
        return null;
    }

    public static enum Family {
        OPENER,
        FINISHER,
        SPACING;

    }

    public record Arm(double n, double mean) {
    }
}

