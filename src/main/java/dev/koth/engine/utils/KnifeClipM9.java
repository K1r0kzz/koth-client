/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.KnifeInspectClip;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

final class KnifeClipM9 {
    private static float[] getAmounts(int knifeClipValue) {
        int knifeClipLimit = 14 * knifeClipValue + 6;
        float[] floats = new float[knifeClipLimit + 6];
        floats[0] = 0.02f;
        floats[1] = 0.04f;
        floats[2] = 0.07f;
        floats[3] = 0.1f;
        for (int i = 1; i <= knifeClipLimit; ++i) {
            floats[3 + i] = 0.1f + 0.86f * (float)i / (float)(knifeClipLimit + 1);
        }
        floats[knifeClipLimit + 4] = 0.975f;
        floats[knifeClipLimit + 5] = 0.99f;
        return floats;
    }

    private static double[] getAmounts(double knifeClipFactor, float knifeClipValue, int knifeClipDivisor) {
        double[] doubles = new double[knifeClipDivisor + 1];
        double knifeClipFactor2 = 1.0 / (double)knifeClipDivisor;
        for (int i = 1; i <= knifeClipDivisor; ++i) {
            double knifeClipValue2 = ((double)i - 1.0) * knifeClipFactor2;
            double knifeClipValue3 = doubles[i - 1] + 0.5 * knifeClipFactor2 * knifeClipFactor * KnifeClipM9.getAmount(knifeClipValue2, (double)knifeClipValue - doubles[i - 1]);
            doubles[i] = doubles[i - 1] + knifeClipFactor2 * knifeClipFactor * KnifeClipM9.getAmount(knifeClipValue2 + 0.5 * knifeClipFactor2, (double)knifeClipValue - knifeClipValue3);
        }
        return doubles;
    }

    static void handle(KnifeInspectClip knifeInspectClip, float knifeClipBound, float wrapDegreesBound, int intersectsCenterBound) {
        int knifeClipFactor = Math.min(intersectsCenterBound, 3);
        float knifeClipValue = Math.min(knifeClipBound, 40.0f);
        float min2 = Math.min(wrapDegreesBound, 30.0f);
        float knifeClipValue3 = 0.06f * (float)(knifeClipFactor - 1);
        float knifeClipValue4 = -360.0f * (float)knifeClipFactor;
        float knifeClipValue5 = 1.0f - knifeClipValue3 / 0.6f;
        Keys keys = new Keys();
        float knifeClipValue6 = 0.035f * knifeClipValue5;
        float knifeClipValue7 = 0.095f * knifeClipValue5;
        float knifeClipValue8 = 0.15f * knifeClipValue5;
        float knifeClipValue9 = 0.3f * knifeClipValue5;
        float knifeClipValue10 = 0.33f * knifeClipValue5;
        float knifeClipValue11 = 0.385f * knifeClipValue5;
        float knifeClipValue12 = 0.41f * knifeClipValue5;
        float knifeClipValue13 = 0.44f * knifeClipValue5;
        float knifeClipValue14 = 0.57f * knifeClipValue5;
        float knifeClipValue15 = 0.6f - knifeClipValue3;
        float knifeClipValue16 = knifeClipValue15 + 0.05f;
        float knifeClipValue17 = knifeClipValue16 + 0.15f + knifeClipValue3;
        float knifeClipValue18 = knifeClipValue17 + 0.045f;
        float knifeClipValue19 = knifeClipValue18 + 0.025f;
        float knifeClipValue20 = knifeClipValue19 + 0.07f;
        float knifeClipValue21 = knifeClipValue20 + 0.03f;
        keys.getAmount(0.0f).getKeys(0, 1, 2, 3, 4, 5, 6, 7, 11, 12, 13, 10);
        keys.getAmount(knifeClipValue6).getAmount(0, 0.006f).getAmount(1, -0.012f).getAmount(2, -0.004f).getAmount(3, -knifeClipValue * 0.08f).getAmount(5, -knifeClipValue * 0.1f).getAmount(7, knifeClipValue * 0.3f).getAmount(11, knifeClipValue * 0.12f);
        keys.getAmount(knifeClipValue7).getAmount(0, -0.012f).getAmount(1, 0.03f).getAmount(2, -0.02f).getAmount(3, 2.0f).getAmount(5, 13.0f).getAmount(7, -12.0f - min2 * 0.2f).getAmount(11, -1.0f).getAmount(13, 3.0f);
        keys.getAmount(knifeClipValue8).getAmount(0, -0.012f).getAmount(1, 0.028f).getAmount(2, -0.02f).getAmount(3, 1.5f).getAmount(5, 12.0f).getAmount(7, -12.0f).getAmount(11, 0.0f).getAmount(13, 3.0f).getAmount(12, 0.0f).getAmount(10, 0.0f);
        float deltaVar = knifeClipValue9 - knifeClipValue8;
        keys.getAmount(knifeClipValue8 + deltaVar * 0.5f).getAmount(7, 5.0f).getAmount(5, 9.0f).getAmount(3, 0.0f).getAmount(4, -3.0f).getAmount(2, -0.026f).getAmount(13, 1.0f).getAmount(11, -3.0f);
        keys.getAmount(knifeClipValue9).getAmount(0, -0.01f).getAmount(1, 0.024f).getAmount(2, -0.014f).getAmount(3, 1.0f).getAmount(4, 0.0f).getAmount(5, 7.0f).getAmount(7, 18.0f + min2 * 0.2f).getAmount(12, 0.0f).getAmount(11, -6.0f).getAmount(13, 0.0f).getAmount(10, 0.0f).getAmount(6, 0.0f);
        keys.getAmount(knifeClipValue10).getAmount(7, 18.0f).getAmount(12, -knifeClipValue * 0.25f).getAmount(5, 7.0f).getAmount(3, 1.0f).getAmount(10, 0.72f).getAmount(6, -1.0f - knifeClipValue * 0.08f);
        keys.getAmount((knifeClipValue10 + knifeClipValue11) * 0.5f).getAmount(10, 1.2f).getAmount(6, 3.0f);
        keys.getAmount(knifeClipValue11).getAmount(7, 15.0f).getAmount(12, 180.0f + min2 * 0.6f).getAmount(5, 8.0f).getAmount(3, 3.0f).getAmount(10, 0.66f).getAmount(6, 1.0f);
        keys.getAmount(knifeClipValue12).getAmount(7, 17.0f).getAmount(12, 180.0f).getAmount(5, 7.0f).getAmount(3, 2.0f).getAmount(10, 0.3f).getAmount(6, 0.0f);
        keys.getAmount(knifeClipValue13).getAmount(7, 18.0f).getAmount(12, 180.0f).getAmount(5, 7.0f).getAmount(2, -0.014f).getAmount(13, 0.0f).getAmount(4, 0.0f).getAmount(3, 2.0f).getAmount(10, 0.0f).getAmount(11, -6.0f);
        float deltaVar2 = knifeClipValue14 - knifeClipValue13;
        keys.getAmount(knifeClipValue13 + deltaVar2 * 0.55f).getAmount(7, -24.0f).getAmount(5, 1.0f).getAmount(2, -0.02f).getAmount(4, -2.0f).getAmount(3, 0.0f).getAmount(11, -2.0f);
        keys.getAmount(knifeClipValue14).getAmount(7, -12.0f + min2 * 0.3f).getAmount(12, 180.0f).getAmount(5, 6.0f).getAmount(0, -0.01f).getAmount(1, 0.025f).getAmount(2, -0.016f).getAmount(13, 0.0f).getAmount(4, -1.0f).getAmount(3, 1.0f).getAmount(11, 0.0f);
        keys.getAmount(knifeClipValue15).getAmount(0, -0.01f).getAmount(1, 0.025f).getAmount(2, -0.012f).getAmount(12, 180.0f).getAmount(7, -10.0f).getAmount(11, 0.0f).getAmount(4, 0.0f).getAmount(5, 5.0f).getAmount(3, 2.0f).getAmount(6, 0.0f).getAmount(13, 0.0f).getAmount(10, 0.0f);
        float knifeClipValue22 = 8.0f + knifeClipValue * 0.3f;
        float knifeClipLimit = knifeClipValue22 - knifeClipValue4;
        float knifeClipValue23 = Math.min(min2 * 0.55f, 10.0f) * 1.3f;
        float deltaVar4 = knifeClipValue17 - knifeClipValue16;
        float knifeClipValue24 = knifeClipValue16 + deltaVar4 * 0.15f;
        keys.getAmount(knifeClipValue16).getAmount(11, knifeClipValue22).getAmount(7, -12.0f).getAmount(6, -knifeClipValue * 0.3f).getAmount(3, 3.0f).getAmount(10, 0.3f);
        float[] knifeClipValues = KnifeClipM9.getAmounts(knifeClipFactor);
        float[] amounts2 = KnifeClipM9.getAmounts(knifeClipValues, knifeClipValue22, knifeClipLimit);
        for (int i = 0; i < knifeClipValues.length; ++i) {
            keys.getAmount(knifeClipValue16 + deltaVar4 * knifeClipValues[i]).getAmount(11, knifeClipValue22 - knifeClipLimit * amounts2[i]);
        }
        keys.getAmount(knifeClipValue24).getAmount(1, 0.065f).getAmount(2, -0.08f);
        keys.getAmount(knifeClipValue16 + deltaVar4 * 0.3f).getAmount(6, 2.0f).getAmount(3, 2.0f).getAmount(7, -11.0f);
        keys.getAmount(knifeClipValue17 - 0.012f).getAmount(1, 0.065f).getAmount(2, -0.08f).getAmount(6, 1.0f).getAmount(3, 2.5f).getAmount(7, -10.0f).getAmount(10, 0.3f);
        keys.getAmount(knifeClipValue17).getAmount(11, knifeClipValue4).getAmount(6, knifeClipValue23 * 0.4f).getAmount(7, -12.0f).getAmount(3, 4.0f).getAmount(0, -0.01f);
        keys.getAmount(knifeClipValue17 + 0.014f).getAmount(6, knifeClipValue23);
        keys.getAmount(knifeClipValue18).getAmount(11, knifeClipValue4).getAmount(6, -2.0f).getAmount(7, -10.0f).getAmount(3, 2.5f).getAmount(1, 0.057000004f).getAmount(2, -0.064f).getAmount(10, 0.3f);
        keys.getAmount(knifeClipValue19).getAmount(12, 180.0f).getAmount(7, -10.0f).getAmount(11, knifeClipValue4).getAmount(6, 0.0f).getAmount(3, 2.0f).getAmount(4, 0.0f).getAmount(5, 5.0f).getAmount(0, -0.01f).getAmount(1, 0.049000002f).getAmount(2, -0.048f).getAmount(10, 0.72f);
        keys.getAmount((knifeClipValue19 + knifeClipValue20) * 0.5f).getAmount(10, 1.2f);
        keys.getAmount(knifeClipValue20).getAmount(12, -min2 * 0.3f).getAmount(7, 8.0f).getAmount(3, 1.0f).getAmount(5, 2.0f).getAmount(0, -0.004f).getAmount(1, 0.01f).getAmount(2, -0.005f).getAmount(10, 0.6f);
        keys.getAmount(knifeClipValue21).getAmount(12, 0.0f).getAmount(7, 2.0f).getAmount(3, 0.0f).getAmount(5, 0.5f).getAmount(0, -0.001f).getAmount(1, 0.002f).getAmount(2, -0.001f).getAmount(10, 0.120000005f);
        keys.getAmount(1.0f).getKeys(0, 1, 2, 3, 4, 5, 6, 7, 13, 12, 10).getAmount(11, knifeClipValue4);
        keys.handle(knifeInspectClip);
    }

    private KnifeClipM9() {
    }

    private static float[] getAmounts(float[] knifeClipValues, float knifeClipValue, float knifeClipLimit) {
        int index = 1000;
        double knifeClipFactor2 = 0.0;
        double knifeClipFactor3 = (double)knifeClipLimit * 4.0;
        for (int i = 0; i < 24; ++i) {
            double knifeClipFactor = (knifeClipFactor2 + knifeClipFactor3) * 0.5;
            if (KnifeClipM9.getAmounts(knifeClipFactor, knifeClipValue, index)[index] < (double)knifeClipLimit) {
                knifeClipFactor2 = knifeClipFactor;
                continue;
            }
            knifeClipFactor3 = knifeClipFactor;
        }
        double[] amounts2 = KnifeClipM9.getAmounts((knifeClipFactor2 + knifeClipFactor3) * 0.5, knifeClipValue, index);
        float[] floats = new float[knifeClipValues.length];
        for (int j = 0; j < knifeClipValues.length; ++j) {
            floats[j] = (float)(amounts2[Math.round(knifeClipValues[j] * (float)index)] / amounts2[index]);
        }
        return floats;
    }

    private static double getAmount(double knifeClipValue, double knifeClipValue2) {
        double cos = Math.cos(Math.toRadians(knifeClipValue2 - -196.0));
        double knifeClipFactor = (1.0 + cos) * 0.5;
        double knifeClipFactor2 = cos * cos;
        return KnifeClipM9.getAmount(knifeClipValue) * (1.0 + 0.3 * knifeClipFactor * knifeClipFactor + 1.0 * knifeClipFactor2 * knifeClipFactor2);
    }

    private static double getAmount(double knifeClipLimit) {
        if (knifeClipLimit < 0.1) {
            double knifeClipFactor = knifeClipLimit / 0.1;
            return knifeClipFactor * knifeClipFactor * (3.0 - 2.0 * knifeClipFactor);
        }
        double knifeClipFactor2 = 0.9 + 0.2 * Math.exp(-(knifeClipLimit - 0.1) / 0.1);
        return knifeClipLimit > 0.985 ? knifeClipFactor2 * (1.0 - knifeClipLimit) / 0.015 : knifeClipFactor2;
    }

    private static final class Keys {
        private float keyframeTime;
        private final Map<Integer, TreeMap<Float, Float>> floatMap = new HashMap<Integer, TreeMap<Float, Float>>();

        private Keys() {
        }

        Keys getKeys(int ... knifeClipValues) {
            for (int knifeClipValue : knifeClipValues) {
                this.getAmount(knifeClipValue, 0.0f);
            }
            return this;
        }

        Keys getAmount(float amount) {
            this.keyframeTime = amount;
            return this;
        }

        void handle(KnifeInspectClip knifeInspectClip) {
            for (Map.Entry<Integer, TreeMap<Float, Float>> entry : this.floatMap.entrySet()) {
                ArrayList<Float> arrayList = new ArrayList<Float>();
                for (Map.Entry entry2 : entry.getValue().entrySet()) {
                    arrayList.add((Float)entry2.getKey());
                    arrayList.add((Float)entry2.getValue());
                }
                knifeInspectClip.getTracks((int)entry.getKey(), KnifeInspectClip.getAmounts(arrayList));
            }
        }

        Keys getAmount(int knifeClipValue, float knifeClipValue2) {
            this.floatMap.computeIfAbsent(knifeClipValue, integer -> new TreeMap()).put(Float.valueOf(this.keyframeTime), Float.valueOf(knifeClipValue2));
            return this;
        }
    }
}

