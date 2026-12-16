/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.C2Model;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class C2Cues {
    static final String[] bladeDownTexts = new String[]{"up", "down", "blade2"};
    private static final Map<String, List<Contact>> INSPECT_BLADE_MAP = new HashMap<String, List<Contact>>();
    private static C2Model c2Model;

    static float getAmount(float c2CuesValue, float c2CuesValue2, float c2CuesFactor) {
        return c2CuesValue + (c2CuesValue2 - c2CuesValue) * c2CuesFactor;
    }

    private static void handleClackCatch(float[] clackCatchValues, float[] clackCatchValues2, float[] c2CuesValues3, float[] c2CuesValues2, boolean clackCatchFlag, int index, int c2CuesValue4, float clackCatchLimit, boolean c2CuesFlag2, List<Event> list) {
        float clackCatchValue = c2CuesValues2[c2CuesValue4];
        int intersectsCenterBound = c2CuesValue4;
        int clackCatchBound = c2CuesValue4;
        for (int i = index + 1; i <= c2CuesValue4; ++i) {
            if (!(Math.abs(c2CuesValues2[i] - clackCatchValue) <= 3.0f)) continue;
            intersectsCenterBound = i;
            break;
        }
        int peakOffset = index + 1;
        for (int j = index + 1; j <= c2CuesValue4; ++j) {
            if (!(C2Cues.getAmount(clackCatchValues, c2CuesValues2, j) >= clackCatchLimit)) continue;
            peakOffset = j;
            break;
        }
        for (int k = peakOffset; k < c2CuesValue4; ++k) {
            if (!(C2Cues.getAmount(clackCatchValues, c2CuesValues2, k + 1) < 0.15f * clackCatchLimit)) continue;
            clackCatchBound = k;
            break;
        }
        int min4 = Math.min(intersectsCenterBound, clackCatchBound);
        if (clackCatchFlag) {
            if (Math.abs(C2Cues.getAmount(clackCatchValue)) <= 4.0f) {
                list.add(new Event(clackCatchValues[intersectsCenterBound], Kind.CLACK, clackCatchLimit));
            } else if (clackCatchLimit >= 450.0f && Math.abs(C2Cues.getAmount(clackCatchValues2[intersectsCenterBound] - c2CuesValues3[intersectsCenterBound] - 180.0f)) <= 15.0f) {
                list.add(new Event(clackCatchValues[intersectsCenterBound], Kind.STRIKE, clackCatchLimit));
            } else if (clackCatchLimit >= 450.0f && c2CuesFlag2) {
                list.add(new Event(clackCatchValues[min4], Kind.CATCH, clackCatchLimit));
            }
            if (clackCatchLimit >= 450.0f && Math.abs(clackCatchValue - c2CuesValues2[index]) >= 90.0f) {
                for (int m = index + 1; m <= c2CuesValue4; ++m) {
                    if (!(C2Cues.getAmount(clackCatchValues, c2CuesValues2, m) >= 450.0f)) continue;
                    list.add(new Event(clackCatchValues[m - 1], Kind.FLIP, clackCatchLimit));
                    break;
                }
            }
        } else if (clackCatchLimit >= 450.0f) {
            list.add(new Event(clackCatchValues[min4], Kind.RING, clackCatchLimit));
        }
    }

    public static float[] getTracksLength(C2Model c2Model, C2Model.Clip clip) {
        ArrayList<Float> arrayList = new ArrayList<Float>();
        for (String tracksLengthText : bladeDownTexts) {
            int bonesMesh = c2Model.getBonesMesh(tracksLengthText);
            if (bonesMesh < 0 || bonesMesh >= clip.tracks().length || clip.tracks()[bonesMesh][1] == null) continue;
            for (float tracksLengthLimit : clip.tracks()[bonesMesh][1].getArrayTime()) {
                if (!(tracksLengthLimit >= 0.0f) || !(tracksLengthLimit <= clip.length())) continue;
                arrayList.add(Float.valueOf(tracksLengthLimit));
            }
        }
        arrayList.add(Float.valueOf(0.0f));
        arrayList.add(Float.valueOf(clip.length()));
        arrayList.sort(Float::compare);
        ArrayList<Float> arrayList2 = new ArrayList<Float>();
        Iterator iterator = arrayList.iterator();
        while (iterator.hasNext()) {
            float tracksLengthValue = ((Float)iterator.next()).floatValue();
            if (!arrayList2.isEmpty() && !(tracksLengthValue - ((Float)arrayList2.get(arrayList2.size() - 1)).floatValue() > 1.0E-4f)) continue;
            arrayList2.add(Float.valueOf(tracksLengthValue));
        }
        float[] floats = new float[arrayList2.size()];
        for (int i = 0; i < floats.length; ++i) {
            floats[i] = ((Float)arrayList2.get(i)).floatValue();
        }
        return floats;
    }

    public static List<Contact> getKindTime(List<Event> list, float kindValue) {
        ArrayList<Event> arrayList = new ArrayList<Event>();
        for (Event event : list) {
            Event event2;
            if (event.time() < 0.0f || event.time() > kindValue - 0.06f) continue;
            Event event3 = event2 = arrayList.isEmpty() ? null : (Event)arrayList.get(arrayList.size() - 1);
            if (event2 != null && event.time() - event2.time() < 0.035f) {
                Event event32 = event.kind().kindPriority > event2.kind().kindPriority ? event : event2;
                arrayList.set(arrayList.size() - 1, new Event(event32.time(), event32.kind(), Math.max(event.speed(), event2.speed())));
                continue;
            }
            arrayList.add(event);
        }
        ArrayList<Event> arrayList2 = new ArrayList<Event>();
        Iterator iterator = arrayList.iterator();
        while (true) {
            Event event9;
            if (!iterator.hasNext()) {
                while (arrayList2.size() > 16) {
                    Event event5 = null;
                    for (Event event6 : arrayList2) {
                        if (event5 != null && !(C2Cues.getSpeedKind(event6) < C2Cues.getSpeedKind(event5))) continue;
                        event5 = event6;
                    }
                    arrayList2.remove(event5);
                }
                ArrayList arrayList3 = new ArrayList(arrayList2.size());
                for (Event event7 : arrayList2) {
                    arrayList3.add(C2Cues.getKindSpeed(event7));
                }
                return List.copyOf(arrayList3);
            }
            Event totalPriceData = (Event)iterator.next();
            if (totalPriceData.kind() == Kind.FLIP) {
                boolean kindFlag = false;
                for (Event event8 : arrayList) {
                    float deltaTime;
                    if (event8.kind() == Kind.FLIP || !((deltaTime = totalPriceData.time() - event8.time()) >= 0.0f) || !(deltaTime < 0.07f)) continue;
                    kindFlag = true;
                }
                if (kindFlag) continue;
            }
            Event event = event9 = arrayList2.isEmpty() ? null : (Event)arrayList2.get(arrayList2.size() - 1);
            if (event9 == null || !(totalPriceData.time() - event9.time() < 0.04f)) {
                arrayList2.add(totalPriceData);
                continue;
            }
            if (totalPriceData.kind().kindPriority <= event9.kind().kindPriority) continue;
            arrayList2.set(arrayList2.size() - 1, totalPriceData);
        }
    }

    static float getAmount(float[] c2CuesValues, float[] c2CuesValues2, int index) {
        float c2CuesDivisor = c2CuesValues[index] - c2CuesValues[index - 1];
        return c2CuesDivisor <= 0.0f ? 0.0f : Math.abs(c2CuesValues2[index] - c2CuesValues2[index - 1]) / c2CuesDivisor;
    }

    public static Contact getKindSpeed(Event event) {
        float clamp = Math.clamp((event.speed() - 450.0f) / 1950.0f, 0.0f, 1.0f);
        float kindSpeedValue = switch (event.kind().ordinal()) {
            default -> throw new MatchException(null, null);
            case 0 -> C2Cues.getAmount(0.3f, 0.46f, clamp);
            case 1 -> C2Cues.getAmount(0.24f, 0.34f, clamp);
            case 2 -> C2Cues.getAmount(0.3f, 0.48f, clamp);
            case 3 -> C2Cues.getAmount(0.4f, 0.62f, clamp * 0.85f);
            case 4 -> C2Cues.getAmount(0.4f, 0.62f, Math.clamp((event.speed() - 300.0f) / 2100.0f, 0.0f, 1.0f));
            case 5 -> 0.46f;
        };
        float kindSpeedValue2 = switch (event.kind().ordinal()) {
            case 1 -> C2Cues.getAmount(0.94f, 1.0f, clamp);
            case 5 -> 1.0f;
            default -> C2Cues.getAmount(0.97f, 1.04f, clamp);
        };
        return new Contact(event.time(), event.kind().kindSpeedText, kindSpeedValue, kindSpeedValue2);
    }

    static float getAmount(float c2CuesValue) {
        float c2CuesTotal = c2CuesValue % 360.0f;
        if (c2CuesTotal > 180.0f) {
            c2CuesTotal -= 360.0f;
        }
        if (c2CuesTotal < -180.0f) {
            c2CuesTotal += 360.0f;
        }
        return c2CuesTotal;
    }

    static List<Contact> getCuesLength(C2Model c2Model, C2Model.Clip clip) {
        List<Event> bladeDown = C2Cues.getBladeDown(c2Model, clip);
        if (bladeDown.isEmpty() && !clip.cues().isEmpty()) {
            bladeDown = C2Cues.getCuesEffect(clip);
        }
        return C2Cues.getKindTime(bladeDown, clip.length());
    }

    static float getSpeedKind(Event event) {
        return (float)event.kind().kindPriority + Math.min(1.0f, event.speed() / 2400.0f) * 0.5f;
    }

    public static List<Event> getBladeDown(C2Model c2Model, C2Model.Clip clip) {
        float[] tracksLength = C2Cues.getTracksLength(c2Model, clip);
        int bonesMesh = c2Model.getBonesMesh("up");
        int bonesMesh2 = c2Model.getBonesMesh("down");
        int bonesMesh3 = c2Model.getBonesMesh("blade2");
        if (bonesMesh >= 0 && bonesMesh2 >= 0 && bonesMesh3 >= 0 && tracksLength.length >= 2) {
            float[] bonesMeshMeshModelBones = c2Model.getBonesMeshMeshModelBones();
            float[] floats = new float[tracksLength.length];
            float[] c2CuesValues3 = new float[tracksLength.length];
            for (int i = 0; i < tracksLength.length; ++i) {
                Arrays.fill(bonesMeshMeshModelBones, 0.0f);
                clip.handleTracks(tracksLength[i], bonesMeshMeshModelBones);
                float bladeDownValue = bonesMeshMeshModelBones[bonesMesh * 9 + 3];
                floats[i] = bonesMeshMeshModelBones[bonesMesh2 * 9 + 3] - bladeDownValue;
                c2CuesValues3[i] = bonesMeshMeshModelBones[bonesMesh3 * 9 + 3] - bladeDownValue;
            }
            return C2Cues.getLatchClack(tracksLength, floats, c2CuesValues3);
        }
        return List.of();
    }

    static Kind getFlipBknife(String flipBknifeText) {
        String lowerCase = flipBknifeText.toLowerCase(Locale.ROOT);
        if (lowerCase.contains("bknife") || lowerCase.contains("flip") || lowerCase.contains("rotate") || lowerCase.contains("spin")) {
            return Kind.FLIP;
        }
        return !lowerCase.contains("end") && !lowerCase.contains("close") && !lowerCase.contains("lock") && !lowerCase.endsWith("_b") ? Kind.CATCH : Kind.CLACK;
    }

    public static synchronized List<Contact> getInspectBlade(C2Model c2Model2, C2Model.Clip clip) {
        if (c2Model2 != null && clip != null && clip.name().startsWith("inspect")) {
            if (c2Model != c2Model2) {
                INSPECT_BLADE_MAP.clear();
                c2Model = c2Model2;
            }
            return INSPECT_BLADE_MAP.computeIfAbsent(clip.name(), clipx -> C2Cues.getCuesLength(c2Model2, clip));
        }
        return List.of();
    }

    static List<Event> getCuesEffect(C2Model.Clip clip) {
        ArrayList<Event> arrayList = new ArrayList<Event>();
        float cuesEffectValue = 1230.0f;
        for (C2Model.Cue cue : clip.cues()) {
            arrayList.add(new Event(cue.time(), C2Cues.getFlipBknife(cue.effect()), cuesEffectValue));
        }
        arrayList.sort(Comparator.comparingDouble(Event::time));
        return arrayList;
    }

    public static List<Event> getLatchClack(float[] latchClackValues, float[] c2CuesValues2, float[] c2CuesValues3) {
        ArrayList<Event> arrayList = new ArrayList<Event>();
        C2Cues.handle(latchClackValues, c2CuesValues2, c2CuesValues3, true, arrayList);
        C2Cues.handle(latchClackValues, c2CuesValues2, c2CuesValues3, false, arrayList);
        arrayList.sort(Comparator.comparingDouble(Event::time));
        int latchClackLimit = -1;
        for (int i = 0; i < arrayList.size(); ++i) {
            if (arrayList.get(i).kind() != Kind.CLACK) continue;
            latchClackLimit = i;
        }
        if (latchClackLimit >= 0) {
            boolean latchClackFlag = false;
            for (int j = latchClackLimit + 1; j < arrayList.size(); ++j) {
                if (arrayList.get(j).kind() == Kind.FLIP) continue;
                latchClackFlag = true;
            }
            Event event = arrayList.get(latchClackLimit);
            if (!latchClackFlag) {
                arrayList.set(latchClackLimit, new Event(event.time(), Kind.LATCH, event.speed()));
            }
        }
        return arrayList;
    }

    private C2Cues() {
    }

    private static void handle(float[] c2CuesValues, float[] c2CuesValues2, float[] c2CuesValues3, boolean c2CuesFlag, List<Event> list) {
        float[] c2CuesValues4 = c2CuesFlag ? c2CuesValues2 : c2CuesValues3;
        int c2CuesLimit = c2CuesValues.length;
        int index = 1;
        while (index < c2CuesLimit) {
            boolean c2CuesFlag2;
            int c2CuesValue3;
            float c2CuesValue = c2CuesValues4[index] - c2CuesValues4[index - 1];
            float c2CuesValue2 = C2Cues.getAmount(c2CuesValues, c2CuesValues4, index);
            if (c2CuesValue2 < 30.0f) {
                ++index;
                continue;
            }
            float signum = Math.signum(c2CuesValue);
            float c2CuesBound = 0.0f;
            int c2CuesValue4 = c2CuesValue3 = index - 1;
            int i = index;
            while (i < c2CuesLimit) {
                float c2CuesValue5 = c2CuesValues4[i] - c2CuesValues4[i - 1];
                float c2CuesBound2 = C2Cues.getAmount(c2CuesValues, c2CuesValues4, i);
                if (Math.signum(c2CuesValue5) != signum || c2CuesBound2 < 60.0f) break;
                c2CuesBound = Math.max(c2CuesBound, c2CuesBound2);
                c2CuesValue4 = i++;
            }
            if (c2CuesValue4 == c2CuesValue3) {
                ++index;
                continue;
            }
            boolean bl = c2CuesFlag2 = c2CuesValue4 + 1 < c2CuesLimit && C2Cues.getAmount(c2CuesValues, c2CuesValues4, c2CuesValue4 + 1) < 60.0f;
            if (c2CuesBound >= 300.0f) {
                C2Cues.handleClackCatch(c2CuesValues, c2CuesValues2, c2CuesValues3, c2CuesValues4, c2CuesFlag, c2CuesValue3, c2CuesValue4, c2CuesBound, c2CuesFlag2, list);
            }
            index = c2CuesValue4 + 1;
        }
    }

    public record Event(float time, Kind kind, float speed) {
    }

    public static enum Kind {
        FLIP(1, "keys"),
        CATCH(2, "tick"),
        RING(3, "ring"),
        STRIKE(4, "keys_land"),
        CLACK(5, "keys_land"),
        LATCH(6, "lock");

        public final int kindPriority;
        public final String kindSpeedText;

        private Kind(int value, String text) {
            this.kindPriority = value;
            this.kindSpeedText = text;
        }
    }

    public record Contact(float time, String sound, float volume, float pitch) {
    }
}

