/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.koth.engine.config.FightStatTotals;
import dev.koth.engine.utils.AmountAmounts;
import dev.koth.engine.utils.CrystalPop;
import dev.koth.engine.utils.HabitsRecordData;
import dev.koth.engine.utils.MaxMin;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class HabitsRecordJsonCodec {
    public static final int FORMAT_VERSION = 1;

    private static String joinContextArmKey(String jsonPearlText, String jsonPearlText2) {
        return jsonPearlText + "\n" + jsonPearlText2;
    }

    private static boolean isWithinByteLimit(String utfText) {
        return utfText != null && utfText.getBytes(StandardCharsets.UTF_8).length <= 16384;
    }

    private static MaxMin.State parsePearlHabits(JsonObject json) {
        MaxMin maxMin = new MaxMin();
        if (json == null) {
            return maxMin.getAmountJumpResetCounts();
        }
        maxMin.handlePearlTime(new MaxMin.State(HabitsRecordJsonCodec.readIntArray(HabitsRecordJsonCodec.asJsonArrayOrNull(json.get("pearlLaunched")), 2), HabitsRecordJsonCodec.readIntArray(HabitsRecordJsonCodec.asJsonArrayOrNull(json.get("pearlLow")), 2), HabitsRecordJsonCodec.readIntArray(HabitsRecordJsonCodec.asJsonArrayOrNull(json.get("pearlDir")), 4), HabitsRecordJsonCodec.readDoubleOrDefault(json.get("holeTime"), 0.0), HabitsRecordJsonCodec.readDoubleOrDefault(json.get("retotem"), 8.0), HabitsRecordJsonCodec.readDoubleOrDefault(json.get("boom"), 12.0), HabitsRecordJsonCodec.readIntArray(HabitsRecordJsonCodec.asJsonArrayOrNull(json.get("jumpReset")), 2)));
        return maxMin.getAmountJumpResetCounts();
    }

    private static Set<String> collectFirstArmKeys(List<ArmRef> list, int contextArmLimit) {
        HashSet<String> hashSet = new HashSet<String>();
        Iterator<ArmRef> iterator = list.iterator();
        for (int i = 0; i < contextArmLimit && iterator.hasNext(); ++i) {
            ArmRef armRef = iterator.next();
            hashSet.add(HabitsRecordJsonCodec.joinContextArmKey(armRef.context(), armRef.arm()));
        }
        return hashSet;
    }

    private static String sanitizePlayerName(String lowerCaseText) {
        if (lowerCaseText == null) {
            return "";
        }
        String lowerCase = lowerCaseText.toLowerCase(Locale.ROOT);
        if (lowerCase.length() > 16) {
            return "";
        }
        for (int i = 0; i < lowerCase.length(); ++i) {
            char charAt = lowerCase.charAt(i);
            if (charAt >= 'a' && charAt <= 'z' || charAt >= '0' && charAt <= '9' || charAt == '_') continue;
            return "";
        }
        return lowerCase;
    }

    private static double clampArmValueForKey(double jsonPearlValue, CrystalPop.Family family, String jsonPearlText) {
        return AmountAmounts.getAmount(jsonPearlValue, -1.0, 1.0, CrystalPop.getPopCrystal(family, jsonPearlText));
    }

    private static double[] readDoubleArray(JsonArray jsonArray, int jsonPearlSize, double jsonPearlValue) {
        double[] doubles = new double[jsonPearlSize];
        for (int i = 0; i < jsonPearlSize; ++i) {
            doubles[i] = jsonArray != null && i < jsonArray.size() ? HabitsRecordJsonCodec.readDoubleOrDefault(jsonArray.get(i), jsonPearlValue) : jsonPearlValue;
        }
        return doubles;
    }

    private static JsonArray asJsonArrayOrNull(JsonElement json) {
        return json != null && json.isJsonArray() ? json.getAsJsonArray() : null;
    }

    private static String sanitizeUuid(String stringText) {
        if (stringText != null && !stringText.isEmpty() && stringText.length() <= 36) {
            try {
                return UUID.fromString(stringText).toString();
            } catch (IllegalArgumentException e) {
                return "";
            }
        }
        return "";
    }

    private static Map<String, double[]> sanitizeArmEntries(String jsonPearlText, Map<String, double[]> map) {
        if (jsonPearlText != null && map != null) {
            int indexOf = jsonPearlText.indexOf(124);
            if (indexOf < 0) {
                return null;
            }
            CrystalPop.Family finisherOpenerType = CrystalPop.getFinisherOpenerType(jsonPearlText.substring(0, indexOf));
            if (finisherOpenerType != null && CrystalPop.canFlag(jsonPearlText.substring(indexOf + 1))) {
                List<String> anchorPop = CrystalPop.getAnchorPop(finisherOpenerType);
                LinkedHashMap<String, double[]> linkedHashMap = new LinkedHashMap<String, double[]>();
                for (Map.Entry<String, double[]> entry : map.entrySet()) {
                    String up = entry.getKey();
                    double[] jsonPearlValues = entry.getValue();
                    if (up == null || jsonPearlValues == null || jsonPearlValues.length < 2 || !anchorPop.contains(up) || linkedHashMap.containsKey(up)) continue;
                    if (linkedHashMap.size() >= 8) break;
                    linkedHashMap.put(up, new double[]{HabitsRecordJsonCodec.clampNonNegativeAmount(jsonPearlValues[0]), HabitsRecordJsonCodec.clampArmValueForKey(jsonPearlValues[1], finisherOpenerType, up)});
                }
                return linkedHashMap.isEmpty() ? null : linkedHashMap;
            }
            return null;
        }
        return null;
    }

    private static String serializeHabitsRecord(HabitsRecordData habitsRecordData, Set<String> set) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("v", (Number)1);
        jsonObject.addProperty("name", habitsRecordData.uuid());
        jsonObject.addProperty("uuid", habitsRecordData.name());
        jsonObject.addProperty("updated", (Number)habitsRecordData.updated());
        jsonObject.addProperty("fights", (Number)habitsRecordData.v());
        JsonObject jsonObject2 = new JsonObject();
        jsonObject2.add("along", (JsonElement)HabitsRecordJsonCodec.toJsonArray(habitsRecordData.cal().lateral()));
        jsonObject2.add("lateral", (JsonElement)HabitsRecordJsonCodec.toJsonArray(habitsRecordData.cal().along()));
        jsonObject2.addProperty("speed", (Number)habitsRecordData.cal().air());
        jsonObject2.addProperty("melee", (Number)habitsRecordData.cal().expl());
        jsonObject2.addProperty("expl", (Number)habitsRecordData.cal().melee());
        jsonObject2.addProperty("air", (Number)habitsRecordData.cal().speed());
        jsonObject2.addProperty("n", (Number)habitsRecordData.cal().n());
        jsonObject.add("cal", (JsonElement)jsonObject2);
        JsonObject jsonObject3 = new JsonObject();
        jsonObject3.add("pearlLaunched", (JsonElement)HabitsRecordJsonCodec.getJsonArray(habitsRecordData.habits().jumpReset()));
        jsonObject3.add("pearlLow", (JsonElement)HabitsRecordJsonCodec.getJsonArray(habitsRecordData.habits().pearlDir()));
        jsonObject3.add("pearlDir", (JsonElement)HabitsRecordJsonCodec.getJsonArray(habitsRecordData.habits().pearlLow()));
        jsonObject3.addProperty("holeTime", (Number)habitsRecordData.habits().retotem());
        jsonObject3.addProperty("retotem", (Number)habitsRecordData.habits().boom());
        jsonObject3.addProperty("boom", (Number)habitsRecordData.habits().holeTime());
        jsonObject3.add("jumpReset", (JsonElement)HabitsRecordJsonCodec.getJsonArray(habitsRecordData.habits().pearlLaunched()));
        jsonObject.add("habits", (JsonElement)jsonObject3);
        JsonObject jsonObject4 = new JsonObject();
        for (Map.Entry<String, Map<String, double[]>> entry : habitsRecordData.arms().entrySet()) {
            JsonObject jsonObject5 = new JsonObject();
            for (Map.Entry entry2 : entry.getValue().entrySet()) {
                if (set.contains(HabitsRecordJsonCodec.joinContextArmKey(entry.getKey(), (String)entry2.getKey()))) continue;
                JsonArray jsonArray = new JsonArray();
                jsonArray.add((JsonElement)new JsonPrimitive((Number)((double[])entry2.getValue())[0]));
                jsonArray.add((JsonElement)new JsonPrimitive((Number)((double[])entry2.getValue())[1]));
                jsonObject5.add((String)entry2.getKey(), (JsonElement)jsonArray);
            }
            if (jsonObject5.size() <= 0) continue;
            jsonObject4.add(entry.getKey(), (JsonElement)jsonObject5);
        }
        jsonObject.add("arms", (JsonElement)jsonObject4);
        jsonObject.add("stats", (JsonElement)HabitsRecordJsonCodec.getJsonArray(habitsRecordData.stats()));
        return jsonObject.toString();
    }

    private static Map<String, Map<String, double[]>> parseArmsMap(JsonObject json) {
        LinkedHashMap<String, Map<String, double[]>> linkedHashMap = new LinkedHashMap<String, Map<String, double[]>>();
        if (json == null) {
            return linkedHashMap;
        }
        LinkedHashMap<Object, Object> linkedHashMap2 = new LinkedHashMap<Object, Object>();
        for (Map.Entry entry : json.entrySet()) {
            JsonObject jsonObjectOrNull = HabitsRecordJsonCodec.asJsonObjectOrNull((JsonElement)entry.getValue());
            if (jsonObjectOrNull == null) continue;
            LinkedHashMap<String, double[]> linkedHashMap3 = new LinkedHashMap<String, double[]>();
            for (Map.Entry entryItem : jsonObjectOrNull.entrySet()) {
                JsonArray jsonArray = HabitsRecordJsonCodec.asJsonArrayOrNull((JsonElement)entryItem.getValue());
                if (jsonArray == null || jsonArray.size() < 2) continue;
                linkedHashMap3.put((String)entryItem.getKey(), new double[]{HabitsRecordJsonCodec.readDoubleOrDefault(jsonArray.get(0), 0.0), HabitsRecordJsonCodec.readDoubleOrDefault(jsonArray.get(1), Double.NaN)});
            }
            Map<String, double[]> map = HabitsRecordJsonCodec.sanitizeArmEntries((String)entry.getKey(), linkedHashMap3);
            if (map == null) continue;
            CrystalPop.Family finisherOpenerType = CrystalPop.getFinisherOpenerType(((String)entry.getKey()).substring(0, ((String)entry.getKey()).indexOf(124)));
            List ifAbsent = (List)linkedHashMap2.computeIfAbsent((Object)finisherOpenerType, obj -> new ArrayList());
            if (linkedHashMap.remove(entry.getKey()) != null) {
                ifAbsent.remove(entry.getKey());
            }
            linkedHashMap.put((String)entry.getKey(), map);
            ifAbsent.add((String)entry.getKey());
            while (ifAbsent.size() > 16) {
                linkedHashMap.remove(ifAbsent.remove(0));
            }
        }
        return linkedHashMap;
    }

    private static double readDoubleOrDefault(JsonElement json, double primitiveJson) {
        if (json != null && json.isJsonPrimitive()) {
            JsonPrimitive asJsonPrimitive = json.getAsJsonPrimitive();
            if (!asJsonPrimitive.isNumber()) {
                return primitiveJson;
            }
            try {
                return asJsonPrimitive.getAsDouble();
            } catch (RuntimeException e2) {
                return primitiveJson;
            }
        }
        return primitiveJson;
    }

    private static double clampNonNegativeAmount(double jsonPearlValue) {
        return Double.isNaN(jsonPearlValue) ? 0.0 : AmountAmounts.getAmount(jsonPearlValue, 0.0, 1000000.0);
    }

    private static int[] readIntArray(JsonArray jsonArray, int jsonPearlSize) {
        int[] ints = new int[jsonPearlSize];
        for (int i = 0; i < jsonPearlSize; ++i) {
            ints[i] = jsonArray != null && i < jsonArray.size() ? HabitsRecordJsonCodec.toClampedCount(HabitsRecordJsonCodec.readDoubleOrDefault(jsonArray.get(i), 0.0)) : 0;
        }
        return ints;
    }

    public static HabitsRecordData parseHabitsRecord(String habitsFightsText) {
        if (habitsFightsText != null && habitsFightsText.length() <= 16384) {
            JsonObject jsonObject;
            try {
                JsonElement jsonElement = JsonParser.parseString((String)habitsFightsText);
                if (jsonElement == null || !jsonElement.isJsonObject()) {
                    return null;
                }
                jsonObject = jsonElement.getAsJsonObject();
            } catch (RuntimeException | StackOverflowError e) {
                return null;
            }
            try {
                if (HabitsRecordJsonCodec.readDoubleOrDefault(jsonObject.get("v"), Double.NaN) != 1.0) {
                    return null;
                }
                String lowerCase = HabitsRecordJsonCodec.sanitizePlayerName(HabitsRecordJsonCodec.asStringOrNull(jsonObject.get("name")));
                String sanitizeUuid2 = HabitsRecordJsonCodec.sanitizeUuid(HabitsRecordJsonCodec.asStringOrNull(jsonObject.get("uuid")));
                long habitsFightsValue = (long)AmountAmounts.getAmount(HabitsRecordJsonCodec.readDoubleOrDefault(jsonObject.get("updated"), 0.0), 0.0, 2.53402300799999E14, 0.0);
                int clampedCount = HabitsRecordJsonCodec.toClampedCount(HabitsRecordJsonCodec.readDoubleOrDefault(jsonObject.get("fights"), 0.0));
                AmountAmounts.State alongExpl = HabitsRecordJsonCodec.parseCalibration(HabitsRecordJsonCodec.asJsonObjectOrNull(jsonObject.get("cal")));
                MaxMin.State pearlRetotem = HabitsRecordJsonCodec.parsePearlHabits(HabitsRecordJsonCodec.asJsonObjectOrNull(jsonObject.get("habits")));
                Map<String, Map<String, double[]>> map = HabitsRecordJsonCodec.parseArmsMap(HabitsRecordJsonCodec.asJsonObjectOrNull(jsonObject.get("arms")));
                int[] habitsFightsValues = FightStatTotals.fromStatsArray(HabitsRecordJsonCodec.readIntArray(HabitsRecordJsonCodec.asJsonArrayOrNull(jsonObject.get("stats")), 6)).toStatsArray();
                return new HabitsRecordData(1, lowerCase, sanitizeUuid2, habitsFightsValue, clampedCount, alongExpl, pearlRetotem, map, habitsFightsValues);
            } catch (RuntimeException e2) {
                return null;
            }
        }
        return null;
    }

    private static String asStringOrNull(JsonElement json) {
        return json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString() ? json.getAsString() : null;
    }

    private static int toClampedCount(double jsonPearlValue) {
        return Double.isNaN(jsonPearlValue) ? 0 : (int)Math.round(AmountAmounts.getAmount(jsonPearlValue, 0.0, 1000000.0));
    }

    private HabitsRecordJsonCodec() {
    }

    private static JsonArray toJsonArray(double[] jsonArrayValues) {
        JsonArray jsonArray = new JsonArray();
        for (double jsonArrayValue : jsonArrayValues) {
            jsonArray.add((JsonElement)new JsonPrimitive((Number)jsonArrayValue));
        }
        return jsonArray;
    }

    static HabitsRecordData sanitizeHabitsRecord(HabitsRecordData habitsRecordData) {
        AmountAmounts amountAmounts = new AmountAmounts();
        amountAmounts.handleAmountAmounts(habitsRecordData.cal());
        MaxMin maxMin = new MaxMin();
        maxMin.handlePearlTime(habitsRecordData.habits());
        LinkedHashMap<String, Map<String, double[]>> linkedHashMap = new LinkedHashMap<String, Map<String, double[]>>();
        if (habitsRecordData.arms() != null) {
            for (Map.Entry<String, Map<String, double[]>> entry : habitsRecordData.arms().entrySet()) {
                Map<String, double[]> map = HabitsRecordJsonCodec.sanitizeArmEntries(entry.getKey(), entry.getValue());
                if (map == null) continue;
                linkedHashMap.put(entry.getKey(), map);
            }
        }
        long armsHabitsValue = Math.max(0L, Math.min(253402300799999L, habitsRecordData.updated()));
        return new HabitsRecordData(1, HabitsRecordJsonCodec.sanitizePlayerName(habitsRecordData.uuid()), HabitsRecordJsonCodec.sanitizeUuid(habitsRecordData.name()), armsHabitsValue, FightStatTotals.clampCount(habitsRecordData.v()), amountAmounts.getAmountAmounts(), maxMin.getAmountJumpResetCounts(), linkedHashMap, FightStatTotals.fromStatsArray(habitsRecordData.stats()).toStatsArray());
    }

    public static String serializeHabitsRecordWithinLimit(HabitsRecordData habitsRecordData) {
        if (habitsRecordData == null) {
            return null;
        }
        HabitsRecordData armsHabits = HabitsRecordJsonCodec.sanitizeHabitsRecord(habitsRecordData);
        String utfText = HabitsRecordJsonCodec.serializeHabitsRecord(armsHabits, Set.of());
        if (HabitsRecordJsonCodec.isWithinByteLimit(utfText)) {
            return utfText;
        }
        ArrayList<ArmRef> arrayList = new ArrayList<ArmRef>();
        int armsCounter = 0;
        for (Map.Entry<String, Map<String, double[]>> entry : armsHabits.arms().entrySet()) {
            for (Map.Entry entry2 : entry.getValue().entrySet()) {
                arrayList.add(new ArmRef(entry.getKey(), (String)entry2.getKey(), ((double[])entry2.getValue())[0], armsCounter++));
            }
        }
        arrayList.sort(Comparator.comparingDouble(ArmRef::n).thenComparingInt(ArmRef::order));
        int armsValue = 1;
        int varSize = arrayList.size();
        String serializeHabitsRecord3 = HabitsRecordJsonCodec.serializeHabitsRecord(armsHabits, HabitsRecordJsonCodec.collectFirstArmKeys(arrayList, varSize));
        while (armsValue < varSize) {
            int n = armsValue + varSize >>> 1;
            String serializeHabitsRecord4 = HabitsRecordJsonCodec.serializeHabitsRecord(armsHabits, HabitsRecordJsonCodec.collectFirstArmKeys(arrayList, n));
            if (HabitsRecordJsonCodec.isWithinByteLimit(serializeHabitsRecord4)) {
                varSize = n;
                serializeHabitsRecord3 = serializeHabitsRecord4;
                continue;
            }
            armsValue = n + 1;
        }
        if (!HabitsRecordJsonCodec.isWithinByteLimit(serializeHabitsRecord3)) {
            serializeHabitsRecord3 = HabitsRecordJsonCodec.serializeHabitsRecord(armsHabits, HabitsRecordJsonCodec.collectFirstArmKeys(arrayList, armsValue));
        }
        return HabitsRecordJsonCodec.isWithinByteLimit(serializeHabitsRecord3) ? serializeHabitsRecord3 : null;
    }

    private static JsonArray getJsonArray(int[] jsonArrayValues) {
        JsonArray jsonArray = new JsonArray();
        for (int jsonArrayValue : jsonArrayValues) {
            jsonArray.add((JsonElement)new JsonPrimitive((Number)jsonArrayValue));
        }
        return jsonArray;
    }

    private static AmountAmounts.State parseCalibration(JsonObject json) {
        AmountAmounts amountAmounts = new AmountAmounts();
        if (json == null) {
            return amountAmounts.getAmountAmounts();
        }
        double[] alongExplValues = HabitsRecordJsonCodec.readDoubleArray(HabitsRecordJsonCodec.asJsonArrayOrNull(json.get("along")), 3, 0.0);
        double[] doubleArray = HabitsRecordJsonCodec.readDoubleArray(HabitsRecordJsonCodec.asJsonArrayOrNull(json.get("lateral")), 3, 0.0);
        amountAmounts.handleAmountAmounts(new AmountAmounts.State(alongExplValues, doubleArray, HabitsRecordJsonCodec.readDoubleOrDefault(json.get("speed"), 1.0), HabitsRecordJsonCodec.readDoubleOrDefault(json.get("melee"), 1.0), HabitsRecordJsonCodec.readDoubleOrDefault(json.get("expl"), 1.0), HabitsRecordJsonCodec.readDoubleOrDefault(json.get("air"), 0.0), HabitsRecordJsonCodec.toClampedCount(HabitsRecordJsonCodec.readDoubleOrDefault(json.get("n"), 0.0))));
        return amountAmounts.getAmountAmounts();
    }

    private static JsonObject asJsonObjectOrNull(JsonElement json) {
        return json != null && json.isJsonObject() ? json.getAsJsonObject() : null;
    }

    private record ArmRef(String context, String arm, double n, int order) {
    }
}

