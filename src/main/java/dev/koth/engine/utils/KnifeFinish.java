/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.KnifeFinishBake;
import dev.koth.engine.utils.KnifeFinishFades;
import dev.koth.engine.utils.KnifeFinishGems;
import dev.koth.engine.utils.KnifeFinishPaints;
import dev.koth.engine.utils.KnifeFinishReference;
import dev.koth.engine.utils.KnifeFinishSteels;
import dev.koth.engine.utils.KnifeRig;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class KnifeFinish {
    static final byte CELL_EMPTY = 0;
    public static final int CELL_FILLED = 1;
    public static final String[] fittingHandleTexts = new String[]{"blade", "edge", "spine", "handle", "handle-inner", "accent", "fitting", "pin"};
    public static final int fadeSapphireValue = KnifeFinish.getValue(0) | KnifeFinish.getValue(1) | KnifeFinish.getValue(2);
    public static final int fittingValue = KnifeFinish.getValue(3) | KnifeFinish.getValue(4) | KnifeFinish.getValue(5);
    private static volatile Map<String, Finish> paintsSteelsFinishMap;
    public static final String VANILLA = "Vanilla";
    private static volatile String[] paintsSteelsTexts;
    private static volatile List<Finish> unmodifiableList;
    public static final int PAINT_STEEL_MASK;
    public static final int painterValue;
    static final byte CELL_EDGE = 2;
    public static final int[] knifeFinishTable;

    public static int getFittingSapphire(int fittingSapphireValue) {
        int knifeFinishValue = fittingSapphireValue & 0xFF;
        return (fadeSapphireValue & KnifeFinish.getValue(knifeFinishValue)) != 0 ? fadeSapphireValue : ((fittingValue & KnifeFinish.getValue(knifeFinishValue)) != 0 ? fittingValue : PAINT_STEEL_MASK);
    }

    public static int getValue(int knifeFinishValue, float knifeFinishLimit, float knifeFinishLimit2) {
        int knifeFinishValue2 = knifeFinishValue & 0xFFFFFF;
        for (int i = 0; i < knifeFinishTable.length; ++i) {
            if (knifeFinishTable[i] != knifeFinishValue2) continue;
            return i;
        }
        if (knifeFinishLimit >= 0.5f && knifeFinishLimit2 >= 0.5f) {
            return 9;
        }
        int knifeFinishValue3 = 0;
        long maxValue = Long.MAX_VALUE;
        for (int j = 0; j < 16; ++j) {
            int knifeFinishFactor = (knifeFinishTable[j] >> 16 & 0xFF) - (knifeFinishValue2 >> 16 & 0xFF);
            int knifeFinishFactor2 = (knifeFinishTable[j] >> 8 & 0xFF) - (knifeFinishValue2 >> 8 & 0xFF);
            int knifeFinishFactor3 = (knifeFinishTable[j] & 0xFF) - (knifeFinishValue2 & 0xFF);
            long knifeFinishValue4 = (long)knifeFinishFactor * (long)knifeFinishFactor + (long)knifeFinishFactor2 * (long)knifeFinishFactor2 + (long)knifeFinishFactor3 * (long)knifeFinishFactor3;
            if (knifeFinishValue4 >= maxValue) continue;
            maxValue = knifeFinishValue4;
            knifeFinishValue3 = j;
        }
        return knifeFinishValue3;
    }

    public static float[] getClone(KnifeRig knifeRig) {
        KnifeFinishBake.Geometry geometry = KnifeFinishBake.getGeometry(knifeRig);
        return geometry == null ? null : (float[])geometry.cloneTable.clone();
    }

    public static int getValue(int knifeFinishValue) {
        return 1 << knifeFinishValue;
    }

    public static Finish getFinish(String knifeFinishText) {
        KnifeFinish.getPaintsSteels();
        return knifeFinishText == null ? null : paintsSteelsFinishMap.get(knifeFinishText);
    }

    private static void handleErr(List<Finish> list, String errText, Supplier<List<Finish>> supplier) {
        try {
            List<Finish> wordListed = supplier.get();
            if (wordListed != null) {
                list.addAll(wordListed);
            }
        } catch (Throwable e) {
            System.err.println("[C" + errText + " failed to load: " + String.valueOf(e));
        }
    }

    public static String[] getClone() {
        KnifeFinish.getPaintsSteels();
        return (String[])paintsSteelsTexts.clone();
    }

    public static int getInstance(KnifeRig knifeRig, int knifeFinishValue, int knifeFinishValue2, float knifeFinishValue3, float knifeFinishLimit, float knifeFinishValue4, float knifeFinishValue5, float knifeFinishValue6, float knifeFinishFactor) {
        float abs2 = Math.abs(knifeFinishFactor);
        return switch (knifeFinishValue2) {
            case 0, 1 -> 0;
            case 2 -> 1;
            case 3 -> {
                if (abs2 > 0.85f) {
                    yield 256;
                }
                yield 2;
            }
            case 4 -> {
                if (knifeRig == KnifeRig.M9_BAYONET_TP && knifeFinishLimit > 6.26f) {
                    yield 0;
                }
                if (knifeRig == KnifeRig.STILETTO_TP && knifeFinishValue == 0 && abs2 < 0.3f && knifeFinishLimit > -3.05f && knifeFinishLimit < 5.0f) {
                    if (Math.abs(knifeFinishValue4 - 8.0f) < 0.3f) {
                        yield 4;
                    }
                    yield 5;
                }
                yield 6;
            }
            default -> 6;
            case 6, 9, 10 -> 3;
            case 7 -> {
                if (knifeRig == KnifeRig.M9_BAYONET_TP) {
                    yield 5;
                }
                yield 3;
            }
            case 12 -> {
                if ((knifeFinishValue4 - 8.0f) * knifeFinishFactor < 0.0f) {
                    yield 4;
                }
                yield 3;
            }
            case 13 -> 5;
            case 14 -> 7;
            case 16 -> abs2 > 0.5f ? 4 : 5;
        };
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static List<Finish> getPaintsSteels() {
        List<Finish> unmodifiableList2 = unmodifiableList;
        if (unmodifiableList2 != null) {
            return unmodifiableList2;
        }
        Class<KnifeFinish> clazz = KnifeFinish.class;
        synchronized (KnifeFinish.class) {
            if (unmodifiableList != null) {
                // ** MonitorExit[var1_1] (shouldn't be in output)
                return unmodifiableList;
            }
            ArrayList<Finish> arrayList = new ArrayList<Finish>();
            arrayList.add(KnifeFinish.getBuilder(VANILLA).build());
            KnifeFinish.handleErr(arrayList, "Reference", KnifeFinishReference::getItems);
            KnifeFinish.handleErr(arrayList, "Gems", KnifeFinishGems::getItems);
            KnifeFinish.handleErr(arrayList, "Fades", KnifeFinishFades::getItems);
            KnifeFinish.handleErr(arrayList, "Steels", KnifeFinishSteels::getItems);
            KnifeFinish.handleErr(arrayList, "Paints", KnifeFinishPaints::getItems);
            HashMap<String, Finish> hashMap = new HashMap<String, Finish>();
            ArrayList<Finish> arrayList2 = new ArrayList<Finish>();
            for (Finish finish : arrayList) {
                if (finish == null || finish.paintsSteelsValue >= 0 || hashMap.putIfAbsent(finish.kothengineLoadingText, finish) != null) continue;
                finish.paintsSteelsValue = arrayList2.size();
                arrayList2.add(finish);
            }
            String[] texts2 = new String[arrayList2.size()];
            for (int i = 0; i < texts2.length; ++i) {
                texts2[i] = ((Finish)arrayList2.get((int)i)).kothengineLoadingText;
            }
            paintsSteelsFinishMap = hashMap;
            paintsSteelsTexts = texts2;
            unmodifiableList = Collections.unmodifiableList(arrayList2);
            // ** MonitorExit[var1_1] (shouldn't be in output)
            return unmodifiableList;
        }
    }

    public static Builder getBuilder(String builderText) {
        return new Builder(builderText);
    }

    public static int[] getValues(KnifeRig knifeRig, Finish finish) {
        int[] nArray;
        KnifeFinishBake.Layout compact = KnifeFinishBake.getCompact(knifeRig, finish);
        if (compact == null) {
            nArray = null;
        } else {
            int[] nArray2 = new int[4];
            nArray2[0] = compact.compactValue;
            nArray2[1] = compact.atlasHeight;
            nArray2[2] = compact.compactAtlasWidth;
            nArray = nArray2;
            nArray2[3] = compact.meshsFinishValue;
        }
        return nArray;
    }

    public static Baked getBaked(KnifeRig knifeRig, Finish finish) {
        return KnifeFinishBake.getMeshsFinish(knifeRig, finish);
    }

    public static int[] getValues(KnifeRig knifeRig, Finish finish, int knifeFinishValue, int compactLimit) {
        KnifeFinishBake.Layout layout = KnifeFinishBake.getLayout(knifeRig, finish, knifeFinishValue, compactLimit);
        return layout == null ? null : KnifeFinishBake.getAmount(knifeRig, finish, layout, false);
    }

    static {
        PAINT_STEEL_MASK = KnifeFinish.getValue(6) | KnifeFinish.getValue(7);
        painterValue = fadeSapphireValue | fittingValue | PAINT_STEEL_MASK;
        knifeFinishTable = new int[]{12239049, 14081252, 15922682, 8423057, 10660018, 6054251, 2500395, 3684928, 1579292, 5126188, 7361602, 13150308, 5527650, 11054778, 14607081, 13938522, 8097188};
    }

    public static final class Finish {
        final int finishSeed;
        final int[] clone;
        final Page[] compact;
        final int[] table;
        int paintsSteelsValue = -1;
        final Page[] compactPages;
        public final String kothengineLoadingText;
        final int[] cloneRemap;
        final byte[] cloneCompact;

        public boolean isCompact() {
            return this.compact.length > 0;
        }

        private Finish(String kothengineLoadingText, int value, byte[] clone, int[] clone2, int[] clone3, int[] clone4, Page[] compact, Page[] compact2) {
            this.kothengineLoadingText = kothengineLoadingText;
            this.finishSeed = value;
            this.cloneCompact = clone;
            this.table = clone2;
            this.cloneRemap = clone3;
            this.clone = clone4;
            this.compactPages = compact;
            this.compact = compact2;
        }

        public String toString() {
            return this.kothengineLoadingText;
        }

        public boolean canFlag(int knifeFinishValue) {
            return this.cloneCompact[knifeFinishValue & 0xFF] == 2;
        }

        public int getPaintsSteelsValue() {
            return this.paintsSteelsValue;
        }

        public boolean isCompactFlag() {
            if (this.compact.length > 0) {
                return false;
            }
            for (byte compactValue : this.cloneCompact) {
                if (compactValue == 0) continue;
                return false;
            }
            return true;
        }

        public boolean canFlagForInt(int knifeFinishValue) {
            return this.clone[knifeFinishValue & 0xFF] >= 0;
        }
    }

    public static final class Builder {
        private final String finishText;
        private final List<Page> painter;
        private final List<Page> finishItems;
        private int finishValue;
        private final int[] finishValues;
        private final int[] recolorTable;
        private final int[] builderTable;
        private final byte[] paintTable = new byte[8];

        public Builder recolor(int recolorValue, int recolorValue2) {
            for (int i = 0; i < 8; ++i) {
                if ((recolorValue & KnifeFinish.getValue(i)) == 0) continue;
                this.paintTable[i] = 1;
                this.builderTable[i] = 0xFF000000 | recolorValue2;
                this.recolorTable[i] = -1;
            }
            return this;
        }

        public Builder glow(int glowValue, Painter painter) {
            int finishitemsSize = this.finishItems.size();
            this.finishItems.add(new Page(glowValue & painterValue, painter));
            for (int i = 0; i < 8; ++i) {
                if ((glowValue & KnifeFinish.getValue(i)) == 0) continue;
                this.finishValues[i] = painter == null ? -1 : finishitemsSize;
            }
            return this;
        }

        public Builder paint(int paintValue, Painter painter) {
            if (painter == null) {
                throw new IllegalArgumentException("painter");
            }
            int painterSize = this.painter.size();
            this.painter.add(new Page(paintValue & painterValue, painter));
            for (int i = 0; i < 8; ++i) {
                if ((paintValue & KnifeFinish.getValue(i)) == 0) continue;
                this.paintTable[i] = 2;
                this.recolorTable[i] = painterSize;
            }
            return this;
        }

        private static Page[] compact(List<Page> list, int[] compactValues) {
            ArrayList<Page> arrayList = new ArrayList<Page>();
            int[] ints = new int[list.size()];
            Arrays.fill(ints, -1);
            for (int i = 0; i < 8; ++i) {
                int index = compactValues[i];
                if (index < 0) continue;
                if (ints[index] < 0) {
                    ints[index] = arrayList.size();
                    arrayList.add(new Page(0, list.get(index).painter()));
                }
                compactValues[i] = ints[index];
            }
            for (int j = 0; j < 8; ++j) {
                if (compactValues[j] < 0) continue;
                Page page = (Page)arrayList.get(compactValues[j]);
                arrayList.set(compactValues[j], new Page(page.classes() | KnifeFinish.getValue(j), page.painter()));
            }
            return arrayList.toArray(new Page[0]);
        }

        private Builder(String finishText) {
            this.builderTable = new int[8];
            this.recolorTable = new int[8];
            this.finishValues = new int[8];
            this.painter = new ArrayList<Page>();
            this.finishItems = new ArrayList<Page>();
            if (finishText == null || finishText.isBlank()) {
                throw new IllegalArgumentException("finish name");
            }
            this.finishText = finishText;
            this.finishValue = finishText.hashCode() * -1640531535;
            Arrays.fill(this.recolorTable, -1);
            Arrays.fill(this.finishValues, -1);
        }

        public Builder seed(int finishValue) {
            this.finishValue = finishValue;
            return this;
        }

        public Builder keep(int keepValue) {
            for (int i = 0; i < 8; ++i) {
                if ((keepValue & KnifeFinish.getValue(i)) == 0) continue;
                this.paintTable[i] = 0;
                this.recolorTable[i] = -1;
            }
            return this;
        }

        public Finish build() {
            int[] clone = (int[])this.recolorTable.clone();
            int[] compactValues = (int[])this.finishValues.clone();
            return new Finish(this.finishText, this.finishValue, (byte[])this.paintTable.clone(), (int[])this.builderTable.clone(), clone, compactValues, Builder.compact(this.painter, clone), Builder.compact(this.finishItems, compactValues));
        }
    }

    public static final class Baked {
        public final int textureWidth;
        public final Skin[] skins;
        public final KnifeRig knifeRig;
        public final int kothengineFinishValue;
        public final int bakedValue;
        public final int[][] kothengineFinishInts;
        public final Finish finish;
        public final int[][] bakedInts;
        public final int textureHeight;

        public boolean isFlag() {
            return this.bakedInts != null;
        }

        Baked(KnifeRig knifeRig, Finish finish2, int value, int value2, int value3, int value4, int[][] values, int[][] values2, Skin[] skins) {
            this.knifeRig = knifeRig;
            this.finish = finish2;
            this.textureWidth = value;
            this.textureHeight = value2;
            this.bakedValue = value3;
            this.kothengineFinishValue = value4;
            this.kothengineFinishInts = values;
            this.bakedInts = values2;
            this.skins = skins;
        }
    }

    public static final class Texel {
        public float texelY;
        public float rampAmount;
        public float rigAmount;
        public int texelSeed;
        public float texelAmount;
        public float edgeDistance = 1.0E20f;
        public float normalizedV;
        public float texelSize;
        public float rigKnifeAmount = 1.0f;
        public float outlineDistance = 1.0E20f;
        public int rigKnifeValue = -1;
        public KnifeRig knifeRig;
        public float rigEdgeDistance;
        public float glowRecolorAmount;
        public float normalizedU;
        public float fieldY;
        public float edgePosition = 0.5f;
        public int sheenValue = -1;
        public float fieldX;
    }

    public static final class Skin {
        public final int[] skinTable;
        public final int[] lightTable;
        public final float[] table;
        public final float[] skinVertexData;

        public boolean isFlag() {
            return this.skinTable.length > 0;
        }

        Skin(float[] amounts, int[] values, int[] values2, float[] amounts2) {
            this.table = amounts;
            this.lightTable = values;
            this.skinTable = values2;
            this.skinVertexData = amounts2;
        }
    }

    @FunctionalInterface
    public static interface Painter {
        public int paint(Texel var1);
    }

    record Page(int classes, Painter painter) {
    }
}

