/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.BonecaAmbalabu;
import dev.koth.engine.utils.ForeEar;
import dev.koth.engine.utils.ForeShinScale;
import dev.koth.engine.utils.ForeShinUtils;
import dev.koth.engine.utils.LatheLoft;
import dev.koth.engine.utils.LoftLatheFlag;
import dev.koth.engine.utils.PoseProgress;
import dev.koth.engine.utils.ShinBrr;
import dev.koth.engine.utils.WarmBrainrotBase;

public final class ForeShinConst
extends WarmBrainrotBase {
    private static final float[] shinFootTable = new float[]{3.5f, 3.55f, 3.86f, 3.98f, 3.84f, 3.2f, 1.5f};
    private static final float[] foreShinTable = new float[]{10.4f, 13.6f, 16.6f, 19.4f, 20.8f, 21.75f, 22.6f};
    private ForeEar classShinFoot;
    private ForeEar classShinProgress;
    private ForeEar foreR;
    private static final float[] table = new float[]{4.85f, 4.25f, 3.8f, 3.62f};
    private static final float[] ARM_PROFILE_HEIGHTS = new float[]{6.3f, 9.1f, 11.5f, 13.2f};
    private ForeEar shinR;
    private static final float[] BODY_PROFILE_RADII = new float[]{0.6f, 2.35f, 3.0f, 2.8f, 2.3f, 1.6f, 0.0f};
    private ForeEar shinL;
    private static final float[] BODY_PROFILE_HEIGHTS = new float[]{22.5f, 22.9f, 23.95f, 25.2f, 26.4f, 27.4f, 27.85f};
    private static final float[] CAP_PROFILE_RADII = new float[]{2.45f, 2.47f, 2.3f, 2.1f};
    private static final float[] CAP_PROFILE_HEIGHTS = new float[]{-0.15f, 0.8f, 1.6f, 2.02f};
    private static final float[] pointsSpline = LatheLoft.getPointsSpline(1, 0.0f, 6.2f, 1.7f, 0.0f, 4.4f, 3.2f, 0.0f, 2.6f, 4.9f, 0.0f, 1.2f, 6.8f, 0.0f, 0.6f, 8.6f, 0.0f, 0.52f, 10.0f, 0.0f, 0.5f, 10.5f, 0.0f, 0.5f, 10.75f);
    private static final float[] bonecaTable = new float[]{1.2f, 2.0f, 2.55f, 2.7f, 2.35f, 1.55f, 0.95f, 0.3f};
    private ForeEar shinFootForeEar;
    private ForeEar flash;
    private ForeEar body;
    private ForeEar shinProgressForeEar;
    private ForeEar foreShinForeEar;
    private ForeEar foreL;
    private static final float[] TAIL_RADII = new float[]{0.55f, 0.5f, 0.45f, 0.42f, 0.36f, 0.28f, 0.21f, 0.12f};
    private static final float[] shinProgressTable = ForeShinConst.getAmountsForFloat(0.0f, -0.1f, -5.0f);
    private ForeEar footR;
    private ForeEar foreEar;
    private static final float[] ARM_REST_OFFSET = ForeShinConst.getAmountsForFloat(-0.85f, -0.5f, -2.55f);
    private ForeEar tailSection;
    private static final float[] flashLegAmounts = ForeShinConst.getAmountsForFloat(0.0f, 1.05f, -9.75f);
    private ForeEar cigar;
    private ForeEar ember;
    private static final float[] SWING_AXIS = ForeShinConst.getAmounts(0.0f, 0.0f, -1.0f);
    private static final float[] cigarEmberAmounts = new float[]{1.0f, 22.95f, -3.3f};
    private ForeEar emberSection;
    private ForeEar footL;
    private ForeEar flashSection;
    private ForeEar[] shinFootForeEars;
    private static final float[] emberArmAmounts = new float[]{2.55f, 23.5f, -5.0f};
    private ForeEar foreRightSection;
    private static final float[] MAIN_OUTLINE_PAIRS = new float[]{0.0f, 14.8f, 2.142f, 22.45f, 2.9f, 22.55f, 3.2f, 20.95f, 2.68f, 20.5f, 3.4f, 19.9f, 0.85f, 14.62f};
    private static final float[] SECONDARY_OUTLINE_PAIRS = new float[]{0.3f, 22.3f, 1.25f, 22.5f, 0.62f, 21.15f};
    private ForeEar armL;

    private static void handleBonecaAmbalabu(BonecaAmbalabu bonecaAmbalabu, Wrap wrap, Area area) {
        float[] floats = new float[3];
        for (int i = 0; i < bonecaAmbalabu.bonecaValue; ++i) {
            for (int j = 0; j < bonecaAmbalabu.ambalabuBonecaValue; ++j) {
                wrap.handleAmountsAmount(bonecaAmbalabu, (float)j + 0.5f, (float)i + 0.5f, floats);
                if (!area.in(floats[0], floats[1], floats[2])) continue;
                bonecaAmbalabu.getBonecaAmbalabu(j, i, 0);
            }
        }
    }

    private static void handleAmountsBoneca(BonecaAmbalabu bonecaAmbalabu) {
        int bonecaSize = pointsSpline.length / 3;
        float[] floats = new float[bonecaSize];
        for (int i = 1; i < bonecaSize; ++i) {
            float bonecaFactor = pointsSpline[3 * i] - pointsSpline[3 * i - 3];
            float bonecaFactor2 = pointsSpline[3 * i + 1] - pointsSpline[3 * i - 2];
            float bonecaFactor3 = pointsSpline[3 * i + 2] - pointsSpline[3 * i - 1];
            floats[i] = floats[i - 1] + (float)Math.sqrt(bonecaFactor * bonecaFactor + bonecaFactor2 * bonecaFactor2 + bonecaFactor3 * bonecaFactor3);
        }
        float bonecaValue = floats[bonecaSize - 1];
        float bonecaDivisor = 0.62f;
        bonecaAmbalabu.getBonecaAmbalabu(ForeShinUtils.getValueForInt(4142641)).getBonecaAmbalabu(0.06f, 6.0f, 71);
        float[] foreShinValues = new float[4];
        for (int j = 0; j < bonecaAmbalabu.bonecaValue; ++j) {
            for (int k = 0; k < bonecaAmbalabu.ambalabuBonecaValue; ++k) {
                ForeShinConst.handleAmountsBoneca(bonecaAmbalabu, floats, bonecaValue, (float)k + 0.5f, (float)j + 0.5f, bonecaDivisor, foreShinValues);
                float foreShinFactor = 0.9f + 0.2f * ForeShinConst.getAmount((int)foreShinValues[2] * 31 + 7, (int)foreShinValues[3] + 101) - 0.12f * foreShinValues[1];
                bonecaAmbalabu.getBonecaAmbalabu(k, j, ForeShinUtils.getValue(bonecaAmbalabu.getBonecaAmbalabuForInt(k, j), foreShinFactor));
            }
        }
        bonecaAmbalabu.getBonecaAmbalabu(0.0f, 0.0f, bonecaAmbalabu.ambalabuBonecaValue, bonecaAmbalabu.bonecaValue, ForeShinUtils.getValueForIntFloat(5918535, 0.55f), (total, bonecaValue4) -> {
            ForeShinConst.handleAmountsBoneca(bonecaAmbalabu, floats, bonecaValue, total, bonecaValue4, bonecaDivisor, foreShinValues);
            float var7x = ForeShinConst.getAmount(foreShinValues);
            return var7x > 0.6f && var7x <= 0.84f && foreShinValues[1] > 0.5f;
        });
        bonecaAmbalabu.getBonecaAmbalabu(0.0f, 0.0f, bonecaAmbalabu.ambalabuBonecaValue, bonecaAmbalabu.bonecaValue, ForeShinUtils.getValueForIntFloat(0x2C2522, 0.7f), (total, bonecaValue5) -> {
            ForeShinConst.handleAmountsBoneca(bonecaAmbalabu, floats, bonecaValue, total, bonecaValue5, bonecaDivisor, foreShinValues);
            return ForeShinConst.getAmount(foreShinValues) > 0.84f;
        });
        bonecaAmbalabu.getBonecaAmbalabuForIntFloat(ForeShinUtils.getValueForIntFloat(0x2C2522, 0.35f), 0.4f, 0.8f, 72);
        bonecaAmbalabu.getClassBonecaAmbalabu(0.0f, 0.0f, bonecaAmbalabu.ambalabuBonecaValue, (float)bonecaAmbalabu.bonecaValue * 0.09f, ForeShinUtils.getValueForInt(4532759));
        for (int m = 0; m < 90; ++m) {
            float classBound = ForeShinConst.getAmount(m, 9) * (float)bonecaAmbalabu.ambalabuBonecaValue;
            float amountForFloat = ForeShinConst.getAmount(m, 10) * (float)bonecaAmbalabu.bonecaValue * 0.12f;
            bonecaAmbalabu.getClass02(classBound, amountForFloat, classBound + 1.0f, amountForFloat + 3.5f, 0.9f, ForeShinUtils.getValueForIntFloat(7029801, 0.6f));
        }
    }

    private static boolean canFlag(float foreShinValue, float foreShinLimit) {
        return foreShinLimit > 17.3f && Math.abs(foreShinValue) < (foreShinLimit - 17.3f) * 0.2f;
    }

    private static float getAmountForFloat(float angle, float foreShinValue, float foreShinValue2) {
        return 4.2000003f * (float)Math.cos(angle) + 3.55f * (float)Math.cos(angle + foreShinValue) - ForeShinConst.getAmount3(angle + foreShinValue + foreShinValue2);
    }

    private static boolean canFlagForFloat(float foreShinValue, float foreShinLimit) {
        return foreShinLimit > 14.8f && Math.abs(foreShinValue) < (foreShinLimit - 14.8f) * 0.28f;
    }

    private static float getAmount(float[] foreShinValues, float[] foreShinValues2, float foreShinFactor, float foreShinFactor2, float foreShinValue, float foreShinValue2) {
        float amountForFloatArrayFloat = ForeShinConst.getAmountForFloatArrayFloat(foreShinValues, foreShinValues2, foreShinFactor, foreShinFactor2, foreShinValue, foreShinValue2);
        float foreShinValue4 = foreShinValue / (foreShinFactor * foreShinFactor);
        float foreShinValue5 = amountForFloatArrayFloat / (foreShinFactor2 * foreShinFactor2);
        return (float)Math.toDegrees(Math.atan2(-foreShinValue4, -foreShinValue5));
    }

    private static void handleBonecaAmbalabu(BonecaAmbalabu bonecaAmbalabu, Wrap wrap) {
        bonecaAmbalabu.getBonecaAmbalabu(ForeShinUtils.getValueForInt(7029801)).getBonecaAmbalabu(0.08f, 5.0f, 41).getBonecaAmbalabu(ForeShinUtils.getValueForInt(4532759), 0.2f, 8.0f, 42);
        for (int i = 0; i < 320; ++i) {
            float bonecaAmbalabuValue = ForeShinConst.getAmount(i, 1) * (float)bonecaAmbalabu.ambalabuBonecaValue;
            float amountForFloat = ForeShinConst.getAmount(i, 2) * (float)bonecaAmbalabu.bonecaValue;
            float angle = (float)Math.toRadians(80.0f + 40.0f * ForeShinConst.getAmount(i, 3));
            float bonecaAmbalabuFactor = 2.5f + 3.0f * ForeShinConst.getAmount(i, 4);
            int bonecaAmbalabuValue3 = (i & 1) == 0 ? ForeShinUtils.getValueForIntFloat(9200195, 0.4f) : ForeShinUtils.getValueForIntFloat(4532759, 0.45f);
            bonecaAmbalabu.getClass02(bonecaAmbalabuValue, amountForFloat, bonecaAmbalabuValue + bonecaAmbalabuFactor * (float)Math.cos(angle), amountForFloat + bonecaAmbalabuFactor * (float)Math.sin(angle), 0.9f, bonecaAmbalabuValue3);
        }
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(9200195, 0.45f), (planValuesItem, bonecaAmbalabuValue5, bonecaAmbalabuValue6) -> bonecaAmbalabuValue6 < 0.0f && ForeShinConst.getAmount4((Math.abs(planValuesItem) - 1.45f) / 1.7f) + ForeShinConst.getAmount4((bonecaAmbalabuValue5 - 23.7f) / 1.2f) < 1.0f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(9200195, 0.8f), (bonecaAmbalabuValue7, bonecaAmbalabuValue8, bonecaAmbalabuValue9) -> bonecaAmbalabuValue9 < 0.0f && ForeShinConst.getAmount4((Math.abs(bonecaAmbalabuValue7) - 1.5f) / 1.25f) + ForeShinConst.getAmount4((bonecaAmbalabuValue8 - 23.65f) / 0.85f) < 1.0f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, (float bonecaAmbalabuValue10, float bonecaAmbalabuLimit, float bonecaAmbalabuValue11) -> {
            float var3x = 1.0f;
            if (bonecaAmbalabuValue11 < 0.0f && bonecaAmbalabuLimit > 25.0f) {
                var3x -= 0.4f * Math.min(1.0f, (bonecaAmbalabuLimit - 25.0f) / 1.3f);
            }
            if (bonecaAmbalabuValue11 < 0.0f && bonecaAmbalabuLimit > 25.7f) {
                var3x *= 0.75f;
            }
            float var4x = ForeShinConst.getAmount4((Math.abs(bonecaAmbalabuValue10) - 1.1f) / 0.75f) + ForeShinConst.getAmount4((bonecaAmbalabuLimit - 25.35f) / 0.55f);
            if (bonecaAmbalabuValue11 < 0.0f && var4x < 1.0f) {
                var3x -= 0.25f * (1.0f - var4x);
            }
            if (bonecaAmbalabuLimit < 23.1f) {
                var3x -= 0.2f * Math.min(1.0f, (23.1f - bonecaAmbalabuLimit) / 0.5f);
            }
            return Math.max(0.3f, var3x);
        });
    }

    private static void handleBonecaAmbalabu(BonecaAmbalabu bonecaAmbalabu, Wrap wrap, int bonecaAmbalabuValue, Area area) {
        float[] floats = new float[3];
        bonecaAmbalabu.getBonecaAmbalabu(0.0f, 0.0f, bonecaAmbalabu.ambalabuBonecaValue, bonecaAmbalabu.bonecaValue, bonecaAmbalabuValue, (wrapValue, bonecaAmbalabuValue3) -> {
            wrap.handleAmountsAmount(bonecaAmbalabu, wrapValue, bonecaAmbalabuValue3, floats);
            return area.in(floats[0], floats[1], floats[2]);
        });
    }

    private static void handle(float angle, float angle2, float angle3, float foreShinFactor, float foreShinFactor2, float foreShinFactor3, float[] foreShinValues) {
        float cos = (float)Math.cos(angle);
        float sin = (float)Math.sin(angle);
        float foreShinFactor4 = foreShinFactor2 * cos - foreShinFactor3 * sin;
        float foreShinFactor5 = foreShinFactor2 * sin + foreShinFactor3 * cos;
        float cos2 = (float)Math.cos(angle2);
        float sin2 = (float)Math.sin(angle2);
        float foreShinFactor6 = foreShinFactor * cos2 + foreShinFactor5 * sin2;
        float foreShinValue = -foreShinFactor * sin2 + foreShinFactor5 * cos2;
        float cos3 = (float)Math.cos(angle3);
        float sin3 = (float)Math.sin(angle3);
        foreShinValues[0] = foreShinFactor6 * cos3 - foreShinFactor4 * sin3;
        foreShinValues[1] = foreShinFactor6 * sin3 + foreShinFactor4 * cos3;
        foreShinValues[2] = foreShinValue;
    }

    private static void handleBonecaAmbalabu(BonecaAmbalabu bonecaAmbalabu, Wrap wrap, Shade shade) {
        float[] floats = new float[3];
        for (int i = 0; i < bonecaAmbalabu.bonecaValue; ++i) {
            for (int j = 0; j < bonecaAmbalabu.ambalabuBonecaValue; ++j) {
                wrap.handleAmountsAmount(bonecaAmbalabu, (float)j + 0.5f, (float)i + 0.5f, floats);
                float at = shade.at(floats[0], floats[1], floats[2]);
                if (at == 1.0f) continue;
                bonecaAmbalabu.getBonecaAmbalabu(j, i, ForeShinUtils.getValue(bonecaAmbalabu.getBonecaAmbalabuForInt(j, i), at));
            }
        }
    }

    private static void handleBonecaAmbalabu(BonecaAmbalabu bonecaAmbalabu) {
        bonecaAmbalabu.getBonecaAmbalabu(ForeShinUtils.getValueForInt(4866363)).getBonecaAmbalabu(0.07f, 5.0f, 63).getBonecaAmbalabu(ForeShinUtils.getValueForInt(2761761), 0.2f, 7.0f, 64);
        for (int i = 0; i < bonecaAmbalabu.ambalabuBonecaValue; ++i) {
            float bonecaAmbalabuTotal;
            float bonecaAmbalabuValue = ((float)i + 0.5f) / (float)bonecaAmbalabu.ambalabuBonecaValue;
            float abs2 = Math.abs(bonecaAmbalabuValue - 0.61f);
            float f = bonecaAmbalabuTotal = abs2 < 0.1f ? 0.6f + 0.4f * abs2 / 0.1f : 1.0f;
            if (Math.abs(bonecaAmbalabuValue - 0.5f) < 0.08f) {
                bonecaAmbalabuTotal += 0.08f * (1.0f - Math.abs(bonecaAmbalabuValue - 0.5f) / 0.08f);
            }
            for (int j = 0; j < bonecaAmbalabu.bonecaValue; ++j) {
                bonecaAmbalabu.getBonecaAmbalabu(i, j, ForeShinUtils.getValue(bonecaAmbalabu.getBonecaAmbalabuForInt(i, j), bonecaAmbalabuTotal));
            }
        }
    }

    private static float[] getEmberCigar(float emberCigarFactor, float emberCigarFactor2) {
        return new float[]{cigarEmberAmounts[0] + (emberArmAmounts[0] - cigarEmberAmounts[0]) * emberCigarFactor, cigarEmberAmounts[1] + (emberArmAmounts[1] - cigarEmberAmounts[1]) * emberCigarFactor, cigarEmberAmounts[2] + (emberArmAmounts[2] - cigarEmberAmounts[2]) * emberCigarFactor, cigarEmberAmounts[0] + (emberArmAmounts[0] - cigarEmberAmounts[0]) * emberCigarFactor2, cigarEmberAmounts[1] + (emberArmAmounts[1] - cigarEmberAmounts[1]) * emberCigarFactor2, cigarEmberAmounts[2] + (emberArmAmounts[2] - cigarEmberAmounts[2]) * emberCigarFactor2};
    }

    private static float getAmount(float foreShinValue, float foreShinValue2) {
        float foreShinBound = Float.MAX_VALUE;
        float abs3 = Math.abs(foreShinValue);
        for (int i = 0; i < 2; ++i) {
            for (int j = 0; j < 2; ++j) {
                float foreShinFactor = abs3 - (1.55f + (float)j * 0.85f + (float)i * 0.25f);
                float foreShinFactor2 = foreShinValue2 - (15.05f + (float)i * 1.3f);
                foreShinBound = Math.min(foreShinBound, foreShinFactor * foreShinFactor + foreShinFactor2 * foreShinFactor2);
            }
        }
        return (float)Math.sqrt(foreShinBound);
    }

    private static float getAmount(float foreShinValue) {
        return 0.08f + (13.2f - foreShinValue) * 0.2f;
    }

    private static void handleBonecaAmbalabuForBonecaAmbalabuWrap(BonecaAmbalabu bonecaAmbalabu, Wrap wrap) {
        bonecaAmbalabu.getBonecaAmbalabu(ForeShinUtils.getValueForInt(9200195)).getBonecaAmbalabu(0.06f, 4.0f, 51);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, (float bonecaAmbalabuValue, float bonecaAmbalabuValue2, float bonecaAmbalabuValue3) -> bonecaAmbalabuValue2 < 23.2f ? 0.85f : 1.0f);
        for (int i = -1; i <= 1; i += 2) {
            for (int j = 0; j < 3; ++j) {
                for (int k = 0; k < 3; ++k) {
                    float bonecaAmbalabuValue4 = (float)i * (0.84f + (float)k * 0.27f + (float)j * 0.1f);
                    float bonecaAmbalabuValue5 = 23.48f + (float)j * 0.25f;
                    float bonecaAmbalabuFactor = (bonecaAmbalabuValue5 - 23.75f) / 1.15f;
                    float sqrt = (float)Math.sqrt(Math.max(0.01f, 1.0f - bonecaAmbalabuFactor * bonecaAmbalabuFactor));
                    float max2 = Math.max(-0.95f, Math.min(0.95f, -bonecaAmbalabuValue4 / (1.75f * sqrt)));
                    float sqrt2 = (float)Math.sqrt(1.0f - max2 * max2);
                    float bonecaAmbalabuFactor3 = (float)Math.asin(max2) / ((float)Math.PI * 2) + 0.5f;
                    float bonecaAmbalabuFactor4 = (float)Math.acos(bonecaAmbalabuFactor) / (float)Math.PI;
                    float classDivisor = 0.095f * (float)(bonecaAmbalabu.ambalabuBonecaValue - 1) / (10.995575f * sqrt * sqrt2);
                    float bonecaAmbalabuValue7 = 0.095f * (float)(bonecaAmbalabu.bonecaValue - 1) / (3.6128316f * sqrt);
                    bonecaAmbalabu.getClass022(bonecaAmbalabuFactor3 * (float)(bonecaAmbalabu.ambalabuBonecaValue - 1) + 0.5f, bonecaAmbalabuFactor4 * (float)(bonecaAmbalabu.bonecaValue - 1) + 0.5f, classDivisor, bonecaAmbalabuValue7, ForeShinUtils.getValueForIntFloat(3810324, 0.8f));
                }
            }
        }
    }

    private static float getAmount(float[] foreShinValues, float foreShinValue, float foreShinValue2) {
        float foreShinBound = Float.MAX_VALUE;
        int foreShinLimit = foreShinValues.length / 2;
        int foreShinCounter = 0;
        int i = foreShinLimit - 1;
        while (foreShinCounter < foreShinLimit) {
            foreShinBound = Math.min(foreShinBound, ForeShinConst.getAmount(foreShinValue, foreShinValue2, foreShinValues[2 * i], foreShinValues[2 * i + 1], foreShinValues[2 * foreShinCounter], foreShinValues[2 * foreShinCounter + 1]));
            i = foreShinCounter++;
        }
        return foreShinBound;
    }

    private static boolean canFlag3(float foreShinValue, float foreShinLimit) {
        float abs2 = Math.abs(foreShinValue);
        if (!(abs2 < 2.2f) && !(abs2 > 3.45f)) {
            float foreShinValue2 = 9.55f + (abs2 - 2.2f) * 0.3f;
            return foreShinLimit > foreShinValue2 && foreShinLimit < foreShinValue2 + 0.7f;
        }
        return false;
    }

    private static void handle(ForeShinScale foreShinScale, ForeEar foreEar, float[] foreShinValues, float angle) {
        float cos = (float)Math.cos(angle);
        float sin = (float)Math.sin(angle);
        float foreShinFactor = 1.0f - cos;
        float x = foreShinFactor * foreShinValues[0] * foreShinValues[0] + cos;
        float y = foreShinFactor * foreShinValues[0] * foreShinValues[1] + sin * foreShinValues[2];
        float foreShinValue = foreShinFactor * foreShinValues[0] * foreShinValues[2] - sin * foreShinValues[1];
        float y2 = foreShinFactor * foreShinValues[1] * foreShinValues[2] + sin * foreShinValues[0];
        float x2 = foreShinFactor * foreShinValues[2] * foreShinValues[2] + cos;
        foreShinScale.getAmounts(foreEar, (float)Math.atan2(y2, x2), (float)Math.asin(ForeShinConst.getMax(-foreShinValue)), (float)Math.atan2(y, x));
    }

    @Override
    protected void handleShinFoot(LatheLoft latheLoft) {
        this.body = latheLoft.getClassForStringForeEar("hips", latheLoft.getClassForeEarList(), 0.0f, 8.8f, 0.0f);
        this.armL = latheLoft.getClassForStringForeEar("body", this.body, 0.0f, 8.8f, 0.0f);
        this.shinProgressForeEar = latheLoft.getClassForStringForeEar("skirt", this.armL, 0.0f, 13.0f, 0.0f);
        this.cigar = latheLoft.getClassForStringForeEar("head", this.armL, 0.0f, 22.5f, 0.0f);
        this.classShinProgress = latheLoft.getClassForStringForeEar("eyes", this.cigar, 0.0f, 25.35f, -2.4f);
        this.shinFootForeEar = latheLoft.getClassForStringForeEar("hat", this.cigar, 0.0f, 26.78f, 0.05f);
        this.ember = latheLoft.getClassForStringForeEar("cigar", this.cigar, cigarEmberAmounts[0], cigarEmberAmounts[1], cigarEmberAmounts[2]);
        this.emberSection = latheLoft.getClassForStringForeEar("ember", this.ember, emberArmAmounts[0], emberArmAmounts[1], emberArmAmounts[2]);
        this.shinFootForeEars = new ForeEar[3];
        for (int i = 0; i < this.shinFootForeEars.length; ++i) {
            this.shinFootForeEars[i] = latheLoft.getClassForStringForeEar("smoke" + i, this.cigar, emberArmAmounts[0], emberArmAmounts[1] + 0.3f, emberArmAmounts[2]);
        }
        this.foreR = latheLoft.getClassForStringForeEar("arm_r", this.armL, 3.85f, 20.9f, 0.1f);
        this.foreRightSection = latheLoft.getClassForStringForeEar("fore_r", this.foreR, 3.85f, 15.599999f, 0.1f);
        this.foreL = latheLoft.getClassForStringForeEar("arm_l", this.armL, -3.85f, 20.9f, 0.1f);
        this.foreEar = latheLoft.getClassForStringForeEar("fore_l", this.foreL, -3.85f, 15.599999f, 0.1f);
        this.flash = latheLoft.getClassForStringForeEar("gun", this.armL, 3.45f, 14.1f, -2.0f);
        this.flashSection = latheLoft.getClassForStringForeEar("flash", this.flash, flashLegAmounts[0], flashLegAmounts[1], flashLegAmounts[2]);
        this.shinR = latheLoft.getClassForStringForeEar("leg_r", this.body, 1.6f, 8.8f, 0.0f);
        this.footR = latheLoft.getClassForStringForeEar("shin_r", this.shinR, 1.6f, 4.6f, -0.05f);
        this.classShinFoot = latheLoft.getClassForStringForeEar("foot_r", this.footR, 1.6f, 1.05f, 0.02f);
        this.shinL = latheLoft.getClassForStringForeEar("leg_l", this.body, -1.6f, 8.8f, 0.0f);
        this.footL = latheLoft.getClassForStringForeEar("shin_l", this.shinL, -1.6f, 4.6f, -0.05f);
        this.foreShinForeEar = latheLoft.getClassForStringForeEar("foot_l", this.footL, -1.6f, 1.05f, 0.02f);
        this.tailSection = latheLoft.getClassForStringForeEar("tail", this.armL, 0.0f, 6.2f, 1.7f);
        latheLoft.getLatheLoft(this.foreR);
        LoftLatheFlag.Region region = latheLoft.getMax(256, 192);
        LoftLatheFlag.Region max2 = latheLoft.getMax(192, 112);
        LoftLatheFlag.Region max3 = latheLoft.getMax(128, 128);
        LoftLatheFlag.Region max4 = latheLoft.getMax(48, 48);
        LoftLatheFlag.Region max5 = latheLoft.getMax(256, 96);
        LoftLatheFlag.Region max6 = latheLoft.getMax(128, 64);
        LoftLatheFlag.Region max7 = latheLoft.getMax(32, 32);
        LoftLatheFlag.Region max8 = latheLoft.getMax(64, 96);
        LoftLatheFlag.Region max9 = latheLoft.getMax(160, 80);
        LoftLatheFlag.Region max10 = latheLoft.getMax(64, 64);
        LoftLatheFlag.Region max11 = latheLoft.getMax(128, 32);
        LoftLatheFlag.Region max12 = latheLoft.getMax(128, 32);
        LoftLatheFlag.Region max13 = latheLoft.getMax(64, 32);
        LoftLatheFlag.Region max14 = latheLoft.getMax(64, 32);
        LoftLatheFlag.Region max15 = latheLoft.getMax(32, 32);
        LoftLatheFlag.Region max16 = latheLoft.getMax(16, 32);
        ForeShinConst.handleForBonecaAmbalabuWrap(region.getClassBonecaAmbalabu(), new Wrap(shinFootTable, foreShinTable, 1.0f, 0.7f));
        ForeShinConst.handleBonecaAmbalabu(max2.getClassBonecaAmbalabu(), new Wrap(BODY_PROFILE_RADII, BODY_PROFILE_HEIGHTS, 1.08f, 0.86f));
        ForeShinConst.handleBonecaAmbalabu6(max4.getClassBonecaAmbalabu());
        ForeShinConst.handle(max5.getClassBonecaAmbalabu(), new Wrap(table, ARM_PROFILE_HEIGHTS, 1.0f, 0.74f));
        ForeShinConst.handleBonecaAmbalabuForBonecaAmbalabu(max6.getClassBonecaAmbalabu());
        ForeShinConst.handleBonecaAmbalabu(max14.getClassBonecaAmbalabu());
        ForeShinConst.handleAmountsBoneca(max3.getClassBonecaAmbalabu());
        ForeShinConst.handleBonecaAmbalabu5(max15.getClassBonecaAmbalabu());
        ForeShinConst.handleBonecaAmbalabu3(max16.getClassBonecaAmbalabu());
        max7.getClassBonecaAmbalabu().getBonecaAmbalabu(ForeShinUtils.getValueForInt(2763823)).getBonecaAmbalabu(ForeShinUtils.getValueForInt(1184532), 4.0f, 2.0f, 90.0f).getBonecaAmbalabu(0.05f, 4.0f, 81);
        max8.getClassBonecaAmbalabu().getBonecaAmbalabu(ForeShinUtils.getValueForInt(0x1B1B1E)).getBonecaAmbalabu(ForeShinUtils.getValueForIntFloat(0xD0D0D0, 0.42f), 8.0f, 0.9f, 0.0f).getBonecaAmbalabu(0.06f, 6.0f, 82);
        ForeShinConst.handleBonecaAmbalabuForBonecaAmbalabuWrap(max9.getClassBonecaAmbalabu(), new Wrap(23.75f, 1.75f, 1.15f, 1.45f));
        max10.getClassBonecaAmbalabu().getBonecaAmbalabu(ForeShinUtils.getValueForInt(11036986)).getBonecaAmbalabu(0.05f, 6.0f, 83).getBonecaAmbalabu(ForeShinUtils.getValueForInt(8342825), 0.18f, 6.0f, 84);
        BonecaAmbalabu classBonecaAmbalabu = max11.getClassBonecaAmbalabu();
        classBonecaAmbalabu.getBonecaAmbalabu(ForeShinUtils.getValueForInt(4866363)).getBonecaAmbalabu(0.06f, 6.0f, 85).getClassBonecaAmbalabu(0.0f, (float)classBonecaAmbalabu.bonecaValue * 0.42f, classBonecaAmbalabu.ambalabuBonecaValue, (float)classBonecaAmbalabu.bonecaValue * 0.58f, ForeShinUtils.getValueForIntFloat(2038296, 0.75f));
        classBonecaAmbalabu.getClassBonecaAmbalabu(0.0f, (float)classBonecaAmbalabu.bonecaValue * 0.58f, classBonecaAmbalabu.ambalabuBonecaValue, classBonecaAmbalabu.bonecaValue, ForeShinUtils.getValueForIntFloat(2761761, 0.35f));
        BonecaAmbalabu bonecaAmbalabu = max12.getClassBonecaAmbalabu();
        bonecaAmbalabu.getBonecaAmbalabu(ForeShinUtils.getValueForInt(11036986)).getBonecaAmbalabu(0.05f, 6.0f, 86).getClassBonecaAmbalabu(0.0f, 0.0f, bonecaAmbalabu.ambalabuBonecaValue, 3.0f, ForeShinUtils.getValueForInt(6173975)).getClassBonecaAmbalabu(0.0f, 3.0f, bonecaAmbalabu.ambalabuBonecaValue, 4.5f, ForeShinUtils.getValueForIntFloat(0xB77744, 0.7f));
        ForeShinConst.handleBonecaAmbalabu4(bonecaAmbalabu);
        max13.getClassBonecaAmbalabu().getBonecaAmbalabu(ForeShinUtils.getValueForInt(8276003)).getBonecaAmbalabu(ForeShinUtils.getValueForInt(4859920), 8.0f, 0.4f, 0.35f, 87).getBonecaAmbalabu(0.06f, 4.0f, 88);
        ShinBrr classForRegion = latheLoft.getClassForRegion(region);
        ShinBrr classForRegion5 = latheLoft.getClassForRegion(max5);
        ShinBrr classForRegion6 = latheLoft.getClassForRegion(max2);
        ShinBrr classForRegion7 = latheLoft.getClassForRegion(max9);
        ShinBrr classForRegion8 = latheLoft.getClassForRegion(max6);
        ShinBrr classForRegion9 = latheLoft.getClassForRegion(max14);
        ShinBrr classForRegion10 = latheLoft.getClassForRegion(max11);
        ShinBrr classForRegion11 = latheLoft.getClassForRegion(max12);
        ShinBrr classForRegion12 = latheLoft.getClassForRegion(max8);
        ShinBrr classForRegion13 = latheLoft.getClassForRegion(max10);
        ShinBrr classForRegion14 = latheLoft.getClassForRegion(max3);
        ShinBrr classForRegion15 = latheLoft.getClassForRegion(max13);
        ShinBrr classForRegion16 = latheLoft.getClassForRegion(max7);
        ShinBrr classForRegion17 = latheLoft.getClassForRegion(max4);
        ShinBrr classForRegion18 = latheLoft.getClassForRegion(max15);
        ShinBrr classForRegion19 = latheLoft.getClassForRegion(max16);
        ShinBrr shinBrr = latheLoft.getMax(11036986);
        ShinBrr shinBrr2 = latheLoft.getMax(8342825);
        ShinBrr shinBrr3 = latheLoft.getMax(9393712);
        ShinBrr shinBrr4 = latheLoft.getMax(12755290);
        ShinBrr shinBrr5 = latheLoft.getMax(3810324);
        ShinBrr shinBrr6 = latheLoft.getMax(4860951);
        ShinBrr shinBrr7 = latheLoft.getMax(7227950);
        ShinBrr shinBrr8 = latheLoft.getMax(2759956);
        ShinBrr shinBrr9 = latheLoft.getMax(0x141414);
        ShinBrr shinBrr10 = latheLoft.getMax(2759956);
        ShinBrr shinBrr11 = latheLoft.getMax(5912608);
        ShinBrr shinBrr12 = latheLoft.getMax(9793616);
        ShinBrr shinBrr13 = latheLoft.getMax(4532759);
        ShinBrr shinBrr14 = latheLoft.getMax(920072);
        ShinBrr shinBrr15 = latheLoft.getMax(0xFFFFFF);
        ShinBrr shinBrr16 = latheLoft.getMax(1840402);
        ShinBrr max17 = latheLoft.getMax(9200195);
        ShinBrr max18 = latheLoft.getMax(14270334);
        ShinBrr max19 = latheLoft.getMax(9073736);
        ShinBrr max20 = latheLoft.getMax(2757648);
        ShinBrr max21 = latheLoft.getMax(1971730);
        ShinBrr max22 = latheLoft.getMax(5978657);
        ShinBrr max23 = latheLoft.getMax(12071466);
        ShinBrr max24 = latheLoft.getMax(12170412);
        ShinBrr max25 = latheLoft.getMax(16738847);
        ShinBrr max26 = latheLoft.getMax(13618116);
        ShinBrr max27 = latheLoft.getMax(2763823);
        ShinBrr max28 = latheLoft.getMax(2303014);
        ShinBrr max29 = latheLoft.getMax(1971988);
        ShinBrr max30 = latheLoft.getMax(16770140);
        ShinBrr max31 = latheLoft.getMax(16747039);
        latheLoft.getLatheLoftForForeEar(this.body);
        latheLoft.getLatheProfile(new float[]{2.7f, 3.0f, 3.12f}, new float[]{7.6f, 9.4f, 12.4f}, 8, 1.0f, 0.76f, classForRegion12, null, null);
        latheLoft.getLatheLoftForForeEar(this.armL);
        latheLoft.getLatheProfile(shinFootTable, foreShinTable, 16, 1.0f, 0.7f, classForRegion, null, null);
        latheLoft.getLatheProfile(new float[]{3.73f, 3.73f}, new float[]{12.9f, 14.0f}, 16, 1.0f, 0.75f, shinBrr3, null, null);
        float shinFootValue = -2.7975001f;
        latheLoft.getLatheLoft(-0.55f, 12.88f, shinFootValue - 0.2f, 0.55f, 14.02f, shinFootValue + 0.12f, shinBrr4);
        latheLoft.getLatheLoft(-0.32f, 13.14f, shinFootValue - 0.22f, 0.32f, 13.76f, shinFootValue - 0.19f, shinBrr3);
        latheLoft.getLatheLoft(-0.04f, 13.3f, shinFootValue - 0.25f, 0.28f, 13.6f, shinFootValue - 0.21f, shinBrr4);
        for (int j = -1; j <= 1; j += 2) {
            float shinFootFactor = (float)j * 1.5f;
            latheLoft.getDequeArrayArrayDeque().getLatheLoft(shinFootFactor, 13.45f, 0.75f * (float)Math.sqrt(13.9129f - shinFootFactor * shinFootFactor) + 0.03f).getLatheLoft4(180.0f + (float)j * 18.0f);
            latheLoft.getLoftLathe(0.0f, 0.0f, 0.0f, 0.22f, 0.22f, 6, shinBrr5);
            latheLoft.getDequeArray();
            latheLoft.getLatheLoft((float)j * 3.55f, 21.35f, 0.1f, 1.3f, 0.5f, 1.2f, 8, classForRegion13);
            latheLoft.getLoftPath(new float[]{(float)j * 2.1f, 22.28f, 0.05f, (float)j * 2.95f, 22.12f, 0.05f, (float)j * 3.7f, 22.18f, 0.05f}, new float[]{0.62f, 0.6f, 0.58f}, new float[]{0.1f, 0.1f, 0.11f}, 8, shinBrr, null, shinBrr, 0.0f, 1.0f, 0.0f);
            latheLoft.getDequeArrayArrayDeque().getLatheLoft((float)j * 3.45f, 22.3f, 0.05f).getLatheLoftLatheLoftAmountLoft(90.0f);
            latheLoft.getLoftLathe(0.0f, 0.0f, 0.0f, 0.17f, 0.17f, 6, shinBrr5);
            latheLoft.getDequeArray();
        }
        latheLoft.getDequeArrayArrayDeque().getLatheLoft(0.0f, 22.2f, 0.35f).getLatheLoftLatheLoftAmountLoft(-10.0f);
        latheLoft.getLatheProfile(new float[]{2.4f, 2.75f, 3.2f}, new float[]{-0.6f, 0.2f, 0.55f}, 12, 1.0f, 0.8f, classForRegion11, null, null);
        latheLoft.getDequeArray();
        latheLoft.getLatheLoftForForeEar(this.shinProgressForeEar);
        latheLoft.getLatheProfile(table, ARM_PROFILE_HEIGHTS, 16, 1.0f, 0.74f, classForRegion5, null, null);
        for (int k = -1; k <= 1; k += 2) {
            float shinFootValue2 = (float)k * 1.6f;
            latheLoft.getLatheLoftForForeEar(k > 0 ? this.shinR : this.shinL);
            latheLoft.getLatheLoft(new float[]{shinFootValue2, 9.400001f, 0.0f, shinFootValue2, 4.6f, -0.05f}, new float[]{1.3f, 1.2f}, 12, classForRegion12, false);
            latheLoft.getLatheLoftForForeEar(k > 0 ? this.footR : this.footL);
            latheLoft.getLatheLoft(shinFootValue2, 4.6f, -0.05f, 1.2f, 8, classForRegion12);
            latheLoft.getLatheLoft(new float[]{shinFootValue2, 4.6f, -0.05f, shinFootValue2, 1.7f, 0.0f, shinFootValue2, 1.05f, 0.02f}, new float[]{1.2f, 1.18f, 1.25f}, 12, classForRegion12, false);
            latheLoft.getLatheLoftForForeEar(k > 0 ? this.classShinFoot : this.foreShinForeEar);
            float latheLoftValue = shinFootValue2 + (float)k * 0.05f;
            latheLoft.getLatheLoft(latheLoftValue, 0.66f, -0.72f, 0.98f, 0.64f, 1.75f, 8, shinBrr9);
            latheLoft.getLoftLathe(latheLoftValue, 0.2f, -0.72f, 1.04f, 0.2f, 1.83f, 8, 0.5f, 1.0f, shinBrr10);
        }
        for (int m = -1; m <= 1; m += 2) {
            float shinFootValue4 = (float)m * 3.85f;
            float shinFootValue5 = 15.599999f;
            float eyeValue = shinFootValue5 - 5.3f;
            latheLoft.getLatheLoftForForeEar(m > 0 ? this.foreR : this.foreL);
            latheLoft.getLatheLoft(shinFootValue4, 20.9f, 0.1f, 1.17f, 8, classForRegion13);
            latheLoft.getLatheLoft(new float[]{shinFootValue4, 20.9f, 0.1f, shinFootValue4, shinFootValue5, 0.1f}, new float[]{1.15f, 1.0f}, 12, classForRegion13, false);
            latheLoft.getLatheLoftForForeEar(m > 0 ? this.foreRightSection : this.foreEar);
            latheLoft.getLatheLoft(shinFootValue4, shinFootValue5, 0.1f, 1.0f, 8, classForRegion13);
            latheLoft.getLatheLoft(new float[]{shinFootValue4, shinFootValue5, 0.1f, shinFootValue4, eyeValue + 1.0f, 0.1f, shinFootValue4, eyeValue + 0.72f, 0.1f}, new float[]{0.98f, 1.08f, 1.12f}, 12, classForRegion13, false);
            latheLoft.getDequeArrayArrayDeque().getLatheLoft(shinFootValue4, eyeValue + 0.72f, 0.1f).getLatheLoftLatheLoftAmountLoft(-90.0f);
            latheLoft.getLoftLathe(0.0f, 0.0f, 0.0f, 1.1f, 1.1f, 12, shinBrr6);
            latheLoft.getDequeArray();
            latheLoft.getDequeArrayArrayDeque().getLatheLoft(shinFootValue4, 0.0f, 0.1f);
            latheLoft.getLatheLoft(1.09f, 1.09f, eyeValue + 1.3f, eyeValue + 1.62f, 12, shinBrr2, null);
            latheLoft.getDequeArray();
            latheLoft.getLatheLoft(shinFootValue4, eyeValue, 0.1f, 0.62f, 0.75f, 0.66f, 8, shinBrr7);
            latheLoft.getLatheLoft(new float[]{shinFootValue4 - 0.42f, eyeValue - 0.38f, -0.3f, shinFootValue4 + 0.42f, eyeValue - 0.38f, -0.3f}, new float[]{0.32f, 0.32f}, 6, shinBrr7, true);
            for (int p = 0; p < 4; ++p) {
                float shinFootValue7 = shinFootValue4 - 0.42f + (float)p * 0.28f;
                latheLoft.getLatheLoft(shinFootValue7 - 0.09f, eyeValue - 0.55f, -0.53f, shinFootValue7 + 0.09f, eyeValue - 0.55f, -0.53f, shinFootValue7, eyeValue - 0.88f, -0.32f, shinBrr8);
            }
        }
        latheLoft.getLatheLoftForForeEar(this.flash);
        latheLoft.getDequeArrayArrayDeque().getLatheLoft(3.45f, 14.1f, -2.0f).getLatheLoft4(45.0f).getLatheLoftLatheLoftAmountLoft(12.0f);
        latheLoft.getLatheLoft(-0.36f, 0.55f, -3.1f, 0.36f, 1.5f, 1.0f, max27);
        float[] floats = new float[]{0.0f, 1.08f, 0.85f, 0.0f, 0.86f, 2.55f, 0.0f, 0.47f, 3.92f, 0.0f, 0.39f, 4.22f};
        latheLoft.getLoftPath(floats, new float[]{0.3f, 0.34f, 0.38f, 0.38f}, new float[]{0.38f, 0.6f, 0.82f, 0.82f}, 6, classForRegion15, null, max29, 0.0f, 1.0f, 0.0f);
        latheLoft.getLoftPath(new float[]{0.0f, 0.65f, -0.15f, 0.0f, -0.2f, 0.08f, 0.0f, -0.95f, 0.32f}, new float[]{0.26f, 0.27f, 0.28f}, new float[]{0.34f, 0.37f, 0.36f}, 6, classForRegion15, null, classForRegion15, 0.0f, 0.0f, -1.0f);
        latheLoft.getLatheLoft(-0.05f, 0.0f, -1.1f, 0.05f, 0.6f, -0.36f, max27);
        latheLoft.getDequeArrayArrayDeque().getLatheLoft(0.0f, 1.05f, -3.05f).getLatheLoftLatheLoftAmountLoft(-90.0f);
        latheLoft.getLatheLoft(new float[]{0.42f, 0.42f}, new float[]{0.0f, 2.6f}, 6, classForRegion16, null, max27);
        latheLoft.getLatheLoft(new float[]{0.2f, 0.2f}, new float[]{2.6f, 5.75f}, 6, max27, null, null);
        latheLoft.getDequeArray();
        latheLoft.getLatheLoft(-0.27f, 0.8f, -9.75f, 0.27f, 1.36f, -8.8f, max27);
        latheLoft.getLatheLoft(-0.07f, 1.36f, -9.6f, 0.07f, 1.6f, -9.35f, max27);
        latheLoft.getLoftPath(new float[]{0.0f, 0.75f, -4.95f, 0.0f, 0.0f, -5.0f, 0.0f, -0.95f, -5.08f}, new float[]{0.27f, 0.25f, 0.28f}, new float[]{0.36f, 0.3f, 0.34f}, 6, classForRegion15, null, classForRegion15, 0.0f, 0.0f, -1.0f);
        latheLoft.getDequeArrayArrayDeque().getLatheLoft(-0.58f, -0.62f, -2.55f).getLatheLoft(-90.0f);
        latheLoft.getLatheLoft(1.45f, 1.45f, 0.0f, 1.16f, 16, max28, classForRegion17);
        latheLoft.getDequeArray();
        latheLoft.getDequeArray();
        latheLoft.getLatheLoftForForeEar(this.flashSection);
        latheLoft.getDequeArrayArrayDeque().getLatheLoft(3.45f, 14.1f, -2.0f).getLatheLoft4(45.0f).getLatheLoftLatheLoftAmountLoft(12.0f).getLatheLoft(0.0f, 1.08f, -9.8f);
        latheLoft.getPolygonExtrude(ForeShinConst.getAmounts(6, 1.7f, 0.62f), -0.22f, -0.22f, max31, null, null);
        latheLoft.getPolygonExtrude(ForeShinConst.getAmounts(6, 1.0f, 0.38f), -0.36f, -0.36f, max30, null, null);
        float[] polygonExtrudeValues = new float[]{0.0f, 0.45f, 1.2f, 0.9f, 2.6f, 0.0f, 1.2f, -0.9f, 0.0f, -0.45f};
        float[] floats3 = new float[]{0.0f, 0.3f, 0.8f, 0.5f, 1.8f, 0.0f, 0.8f, -0.5f, 0.0f, -0.3f};
        for (int q = 0; q < 2; ++q) {
            latheLoft.getDequeArrayArrayDeque().getLatheLoft(45.0f + (float)q * 90.0f).getLatheLoft4(90.0f);
            latheLoft.getPolygonExtrude(polygonExtrudeValues, 0.0f, 0.0f, max31, null, null);
            latheLoft.getPolygonExtrude(floats3, -0.05f, -0.05f, max30, null, null);
            latheLoft.getPolygonExtrude(floats3, 0.05f, 0.05f, max30, null, null);
            latheLoft.getDequeArray();
        }
        latheLoft.getDequeArray();
        latheLoft.getLatheLoftForForeEar(this.cigar);
        latheLoft.getDequeArrayArrayDeque().getLatheLoft(0.0f, 0.0f, -0.1f);
        latheLoft.getLatheProfile(BODY_PROFILE_RADII, BODY_PROFILE_HEIGHTS, 16, 1.08f, 0.86f, classForRegion6, null, null);
        latheLoft.getDequeArray();
        for (int r = -1; r <= 1; r += 2) {
            latheLoft.getLatheLoft((float)r * 1.7f, 23.6f, -1.8f, 1.15f, 0.95f, 1.05f, 8, classForRegion18);
        }
        latheLoft.getLatheLoft(0.0f, 23.75f, -2.7f, 1.75f, 1.15f, 1.45f, 10, classForRegion7);
        latheLoft.getLatheLoft(-0.6f, 23.32f, -3.35f, 0.75f, 0.58f, 0.6f, 8, shinBrr12);
        latheLoft.getDequeArrayArrayDeque().getLatheLoft(0.6f, 23.58f, -3.35f).getLatheLoft(12.0f);
        latheLoft.getLatheLoft(0.0f, 0.0f, 0.0f, 0.75f, 0.58f, 0.6f, 8, shinBrr12);
        latheLoft.getDequeArray();
        latheLoft.getLatheLoft(0.0f, 22.25f, -2.5f, 1.1f, 0.6f, 0.78f, 8, max17);
        latheLoft.getLatheLoft(0.0f, 22.78f, -3.35f, 1.0f, 0.2f, 0.3f, 6, max20);
        latheLoft.getLatheLoft(0.0f, 24.3f, -3.8f, 0.85f, 0.52f, 0.55f, 8, shinBrr16);
        latheLoft.getLatheLoft(new float[]{0.75f, 22.95f, -3.55f, 1.3f, 23.22f, -3.42f}, new float[]{0.06f, 0.05f}, 4, max20, false);
        for (int t = -1; t <= 1; t += 2) {
            float shinFootValue8 = (float)t * 0.37f;
            latheLoft.getLoftPath(new float[]{shinFootValue8, 23.62f, -3.63f, shinFootValue8, 22.0f, -3.98f}, new float[]{0.37f, 0.34f}, new float[]{0.22f, 0.21f}, 8, classForRegion19, null, max18, 0.0f, 0.0f, -1.0f);
        }
        latheLoft.getDequeArrayArrayDeque().getLatheLoft(0.0f, 22.75f, -3.83f).getLatheLoftLatheLoftAmountLoft(12.0f);
        latheLoft.getLatheLoft(-0.03f, -0.62f, -0.1f, 0.03f, 0.5f, 0.1f, max19);
        latheLoft.getDequeArray();
        for (int shinFootTotal = -1; shinFootTotal <= 1; shinFootTotal += 2) {
            float[] floats4 = new float[]{(float)shinFootTotal * 0.4f, (float)shinFootTotal * 1.15f, (float)shinFootTotal * 1.95f};
            float[] floats5 = new float[]{shinFootTotal < 0 ? 25.25f : 25.4f, 25.68f, shinFootTotal > 0 ? 26.07f : 25.95f};
            float[] floats6 = new float[9];
            for (int index = 0; index < 3; ++index) {
                floats6[3 * index] = floats4[index];
                floats6[3 * index + 1] = floats5[index];
                floats6[3 * index + 2] = -0.1f + ForeShinConst.getAmountForFloatArrayFloat(BODY_PROFILE_RADII, BODY_PROFILE_HEIGHTS, 1.08f, 0.86f, floats4[index], floats5[index]) - 0.28f;
            }
            latheLoft.getLoftPath(floats6, new float[]{0.13f, 0.22f, 0.1f}, new float[]{0.36f, 0.55f, 0.32f}, 6, shinBrr13, null, null, 0.0f, 0.0f, -1.0f);
            latheLoft.getLatheLoft((float)shinFootTotal * 2.45f, 26.3f, 0.35f, 0.3f, 0.5f, 0.48f, 6, shinBrr11);
            for (int shinFootCounter = 0; shinFootCounter < 3; ++shinFootCounter) {
                float shinFootValue9 = 23.55f + (float)shinFootCounter * 0.2f;
                latheLoft.getLatheLoft((float)shinFootTotal * 1.3f, shinFootValue9 + 0.06f, -3.55f, (float)shinFootTotal * 1.3f, shinFootValue9 - 0.06f, -3.55f, (float)shinFootTotal * 3.75f, 23.35f + (float)shinFootCounter * 0.5f, -2.6f, max21);
            }
        }
        latheLoft.getLatheLoftForForeEar(this.classShinProgress);
        for (int shinFootTotal2 = -1; shinFootTotal2 <= 1; shinFootTotal2 += 2) {
            float shinFootValue10 = (float)shinFootTotal2 * 1.1f;
            latheLoft.getDequeArrayArrayDeque().getLatheLoft(shinFootValue10, 25.35f, -0.1f + ForeShinConst.getAmountForFloatArrayFloat(BODY_PROFILE_RADII, BODY_PROFILE_HEIGHTS, 1.08f, 0.86f, shinFootValue10, 25.35f) - 0.1f).getLatheLoft4(ForeShinConst.getAmount(BODY_PROFILE_RADII, BODY_PROFILE_HEIGHTS, 1.08f, 0.86f, shinFootValue10, 25.35f));
            latheLoft.getLatheLoft(0.0f, 0.0f, 0.0f, 0.42f, 0.4f, 0.3f, 8, shinBrr14);
            latheLoft.getLoftLathe(0.1f * (float)shinFootTotal2, -0.04f, -0.302f, 0.075f, 0.075f, 6, shinBrr15);
            latheLoft.getDequeArrayArrayDeque().getLatheLoft((float)shinFootTotal2 * 16.0f);
            latheLoft.getLoftLathe(0.0f, 0.1f, -0.02f, 0.5f, 0.45f, 0.38f, 8, 0.0f, 0.5f, shinBrr13);
            latheLoft.getDequeArray();
            latheLoft.getDequeArray();
        }
        latheLoft.getLatheLoftForForeEar(this.shinFootForeEar);
        latheLoft.getDequeArrayArrayDeque().getLatheLoft(0.0f, 26.78f, 0.05f).getLatheLoftLatheLoftAmountLoft(-17.0f).getLatheLoft(-7.0f);
        latheLoft.getLatheProfile(CAP_PROFILE_RADII, CAP_PROFILE_HEIGHTS, 16, 1.0f, 1.1f, classForRegion8, null, classForRegion9);
        float foreShinValue = 1.78f;
        float shinFootFactor2 = ForeShinConst.getAmount(CAP_PROFILE_RADII, CAP_PROFILE_HEIGHTS, foreShinValue);
        for (int shinFootTotal3 = -1; shinFootTotal3 <= 1; shinFootTotal3 += 2) {
            float[] floats7 = new float[]{-2.32f, -2.0f, -1.1f, 0.2f, 1.3f, 2.05f, 2.35f};
            float[] floats8 = new float[]{0.25f, 0.55f, 0.9f, 1.0f, 0.8f, 0.5f, 0.25f};
            float[] floats9 = new float[]{1.98f, 2.26f, 2.48f, 2.58f, 2.52f, 2.28f, 1.98f};
            int shinFootSize = floats7.length;
            float[] loftPathValues = new float[3 * shinFootSize];
            float[] crownForeValues = new float[shinFootSize];
            float[] floats12 = new float[shinFootSize];
            for (int index2 = 0; index2 < shinFootSize; ++index2) {
                int index3 = shinFootTotal3 > 0 ? index2 : shinFootSize - 1 - index2;
                float shinFootValue12 = shinFootFactor2 * (float)Math.sqrt(Math.max(0.0f, 1.0f - ForeShinConst.getAmount4(floats7[index3] / (shinFootFactor2 * 1.1f))));
                float shinFootValue13 = CAP_PROFILE_RADII[3] * (float)Math.sqrt(Math.max(0.0f, 1.0f - ForeShinConst.getAmount4(floats7[index3] / (CAP_PROFILE_RADII[3] * 1.1f))));
                floats12[index2] = floats9[index3] - foreShinValue;
                float shinFootLimit = 1.0f - ForeShinConst.getAmount4((CAP_PROFILE_HEIGHTS[3] - foreShinValue) / floats12[index2]);
                float shinFootBound = shinFootLimit > 0.05f ? (shinFootValue13 - 0.03f - floats8[index3]) / (float)Math.sqrt(shinFootLimit) : shinFootValue12 - floats8[index3] - 0.1f;
                loftPathValues[3 * index2] = (float)shinFootTotal3 * floats8[index3];
                loftPathValues[3 * index2 + 1] = foreShinValue;
                loftPathValues[3 * index2 + 2] = floats7[index3];
                crownForeValues[index2] = Math.max(0.2f, Math.min(shinFootValue12 - floats8[index3] - 0.04f, shinFootBound));
            }
            latheLoft.getLoftPath(loftPathValues, crownForeValues, floats12, 8, classForRegion9, null, null, 0.0f, 1.0f, 0.0f);
        }
        latheLoft.getLatheProfile(new float[]{2.2f, 3.95f, 3.9f, 2.2f}, new float[]{-0.04f, 0.12f, 0.45f, 0.18f}, 16, 1.0f, 1.12f, classForRegion10, null, null);
        latheLoft.getDequeArray();
        latheLoft.getLatheLoftForForeEar(this.ember);
        latheLoft.getLoftPath(ForeShinConst.getEmberCigar(0.0f, 0.86f), new float[]{0.3f, 0.32f}, new float[]{0.3f, 0.32f}, 8, max22, null, null, 0.0f, 0.0f, -1.0f);
        latheLoft.getLatheLoft(ForeShinConst.getEmberCigar(0.24f, 0.33f), new float[]{0.345f, 0.345f}, 8, max23, false);
        latheLoft.getLatheLoftForForeEar(this.emberSection);
        latheLoft.getLoftPath(ForeShinConst.getEmberCigar(0.85f, 0.96f), new float[]{0.32f, 0.32f}, new float[]{0.32f, 0.32f}, 8, max24, null, null, 0.0f, 0.0f, -1.0f);
        latheLoft.getLoftPath(ForeShinConst.getEmberCigar(0.955f, 1.05f), new float[]{0.31f, 0.12f}, new float[]{0.31f, 0.12f}, 8, max25, null, max25, 0.0f, 0.0f, -1.0f);
        ShinBrr max32 = latheLoft.getMax(15000028);
        for (int index4 = 0; index4 < this.shinFootForeEars.length; ++index4) {
            ForeEar foreEar = this.shinFootForeEars[index4];
            latheLoft.getLatheLoftForForeEar(foreEar);
            if (index4 == 0) {
                latheLoft.getDequeArrayArrayDeque().getLatheLoft(foreEar.offsetX, foreEar.foreEarAmount, foreEar.shinFootAmount).getLatheLoftLatheLoftAmountLoft(20.0f);
                latheLoft.getLoftLathe(0.0f, 0.0f, 0.0f, 0.75f, 0.24f, 8, 4, max26);
                latheLoft.getDequeArray();
                continue;
            }
            latheLoft.getLatheLoft(foreEar.offsetX, foreEar.foreEarAmount, foreEar.shinFootAmount, 0.62f, 0.55f, 0.62f, 7, max26);
            latheLoft.getLatheLoft(foreEar.offsetX + 0.5f, foreEar.foreEarAmount + 0.3f, foreEar.shinFootAmount + 0.1f, 0.72f, 0.62f, 0.7f, 7, max32);
            latheLoft.getLatheLoft(foreEar.offsetX - 0.35f, foreEar.foreEarAmount + 0.48f, foreEar.shinFootAmount - 0.1f, 0.5f, 0.45f, 0.5f, 7, index4 == 1 ? max26 : max32);
        }
        latheLoft.getLatheLoftForForeEar(this.tailSection);
        latheLoft.getLoftPath(pointsSpline, bonecaTable, TAIL_RADII, 8, classForRegion14, null, classForRegion14, 0.0f, 1.0f, 0.0f);
    }

    private static float getAmountForFloatArrayFloat(float[] foreShinValues, float[] foreShinValues2, float foreShinDivisor, float foreShinValue, float foreShinValue2, float foreShinValue3) {
        float foreShinFactor = ForeShinConst.getAmount(foreShinValues, foreShinValues2, foreShinValue3);
        float foreShinFactor2 = foreShinValue2 / foreShinDivisor;
        return -foreShinValue * (float)Math.sqrt(Math.max(0.0f, foreShinFactor * foreShinFactor - foreShinFactor2 * foreShinFactor2));
    }

    private static void handleBonecaAmbalabuForBonecaAmbalabu(BonecaAmbalabu bonecaAmbalabu) {
        bonecaAmbalabu.getBonecaAmbalabu(ForeShinUtils.getValueForInt(4866363)).getBonecaAmbalabu(0.07f, 5.0f, 61).getBonecaAmbalabu(ForeShinUtils.getValueForInt(2761761), 0.2f, 7.0f, 62);
        for (int i = 0; i < bonecaAmbalabu.bonecaValue; ++i) {
            float bonecaAmbalabuValue = (float)i < (float)bonecaAmbalabu.bonecaValue * 0.22f ? 0.82f + 0.18f * (float)i / ((float)bonecaAmbalabu.bonecaValue * 0.22f) : 1.0f;
            for (int j = 0; j < bonecaAmbalabu.ambalabuBonecaValue; ++j) {
                bonecaAmbalabu.getBonecaAmbalabu(j, i, ForeShinUtils.getValue(bonecaAmbalabu.getBonecaAmbalabuForInt(j, i), bonecaAmbalabuValue));
            }
        }
        for (int k = -1; k <= 1; k += 2) {
            float bonecaAmbalabuValue2 = (float)bonecaAmbalabu.ambalabuBonecaValue * (0.5f + (float)k * 0.08f);
            for (int m = 0; m < 4; ++m) {
                float bonecaAmbalabuFactor = 1.0f - (float)m * 0.22f;
                bonecaAmbalabu.getClass022(bonecaAmbalabuValue2 - (float)(k * bonecaAmbalabu.ambalabuBonecaValue) * 0.004f * (float)m, (float)bonecaAmbalabu.bonecaValue * (0.375f - 0.005f * (float)m), (float)bonecaAmbalabu.ambalabuBonecaValue * 0.03f * bonecaAmbalabuFactor, (float)bonecaAmbalabu.bonecaValue * 0.18f * bonecaAmbalabuFactor, ForeShinUtils.getValueForIntFloat(1709331, 0.09f));
            }
            bonecaAmbalabu.getClass022(bonecaAmbalabuValue2 + (float)(k * bonecaAmbalabu.ambalabuBonecaValue) * 0.03f, (float)bonecaAmbalabu.bonecaValue * 0.37f, (float)bonecaAmbalabu.ambalabuBonecaValue * 0.008f, (float)bonecaAmbalabu.bonecaValue * 0.15f, ForeShinUtils.getValueForIntFloat(6970966, 0.22f));
        }
        bonecaAmbalabu.getClassBonecaAmbalabu(0.0f, (float)bonecaAmbalabu.bonecaValue * 0.665f, bonecaAmbalabu.ambalabuBonecaValue, (float)bonecaAmbalabu.bonecaValue * 0.894f, ForeShinUtils.getValueForInt(1381138));
        bonecaAmbalabu.getClassBonecaAmbalabu(0.0f, (float)bonecaAmbalabu.bonecaValue * 0.665f, bonecaAmbalabu.ambalabuBonecaValue, (float)bonecaAmbalabu.bonecaValue * 0.685f, ForeShinUtils.getValueForIntFloat(0x3A3330, 0.8f));
        bonecaAmbalabu.getClassBonecaAmbalabu((float)bonecaAmbalabu.ambalabuBonecaValue * 0.66f, (float)bonecaAmbalabu.bonecaValue * 0.68f, (float)bonecaAmbalabu.ambalabuBonecaValue * 0.7f, (float)bonecaAmbalabu.bonecaValue * 0.88f, ForeShinUtils.getValueForIntFloat(0x2A2522, 0.9f));
    }

    @Override
    public void handleShinProgress(PoseProgress poseProgress, ForeShinScale foreShinScale) {
        float shinProgressValue19;
        float angle = poseProgress.animationProgress * 0.6662f;
        float shinProgressFactor = poseProgress.limbSwingStrength;
        float animationProgress = poseProgress.getAnimationProgressForFloat(0.0f);
        float animationProgressForFloat = poseProgress.getAnimationProgressForFloat((float)Math.PI);
        float shinProgressFactor2 = 0.55f;
        float shinProgressValue = (float)Math.sin(angle) * shinProgressFactor;
        float shinProgressValue2 = Math.abs((float)Math.sin(angle)) * shinProgressFactor;
        float ageCode = poseProgress.getAgeCode(70.0f, 0.0f);
        float shinProgressFactor3 = poseProgress.swingProgress > 0.0f ? 0.0f : Math.max(0.0f, 1.0f - shinProgressFactor / 0.3f);
        float hashRegistryValue = angle / (float)Math.PI;
        float shinProgressValue4 = hashRegistryValue - (float)Math.floor(hashRegistryValue);
        float shinProgressValue5 = (shinProgressValue4 < 0.8f ? ForeShinConst.getAmount2(shinProgressValue4 / 0.8f) : 1.0f - ForeShinConst.getAmount2((shinProgressValue4 - 0.8f) / 0.2f)) * shinProgressFactor;
        float amount2 = ForeShinConst.getAmount2(animationProgress, poseProgress.getAnimationProgress((float)Math.PI));
        float shinProgressValue7 = ForeShinConst.getAmount2(animationProgressForFloat, poseProgress.getAnimationProgress(0.0f));
        float shinProgressValue8 = poseProgress.sneakingPose ? 0.5f : 0.0f;
        float shinProgressTotal = 0.0f;
        float dinForeValue = -0.12f * animationProgress;
        float shinProgressTotal3 = 0.18f * shinProgressValue;
        float shinProgressTotal4 = -0.03f * ageCode * shinProgressFactor3;
        float shinProgressTotal5 = 0.0f;
        float shinProgressTotal6 = 0.0f;
        float shinProgressTotal7 = 0.16f * shinProgressValue2;
        float shinProgressTotal8 = 0.04f * (float)Math.sin(2.0f * angle) * shinProgressFactor;
        float shinProgressTotal9 = 0.05f * animationProgress;
        float shinProgressValue9 = 0.0f;
        float shinProgressTotal10 = 0.0f;
        float shinProgressTotal11 = 0.12f * ageCode * shinProgressFactor3;
        float shinProgressTotal12 = 0.0f;
        float shinProgressLimit = 0.0f;
        float shinProgressFactor4 = 0.0f;
        float shinProgressTotal13 = 0.0f;
        if (poseProgress.swingProgress > 0.0f) {
            float sin = (float)Math.sin((double)poseProgress.swingProgress * Math.PI * 12.0);
            float shinProgressFactor5 = ForeShinConst.getAmount2(poseProgress.swingProgress / 0.08f) * (1.0f - ForeShinConst.getAmount2((poseProgress.swingProgress - 0.75f) / 0.25f));
            shinProgressFactor4 = Math.abs(sin) * shinProgressFactor5;
            shinProgressLimit = Math.max(0.0f, sin) * shinProgressFactor5;
            shinProgressTotal8 += 0.08f * shinProgressFactor4 + 0.1f * shinProgressFactor5;
            shinProgressTotal9 += 0.03f * sin * shinProgressFactor5 + 0.14f * (float)Math.sin((double)poseProgress.swingProgress * Math.PI * 2.0) * shinProgressFactor5 - 0.35f * shinProgressFactor5;
            shinProgressTotal10 -= 0.38f * SWING_AXIS[0] * shinProgressFactor4;
            shinProgressTotal11 -= 0.38f * SWING_AXIS[1] * shinProgressFactor4;
            shinProgressTotal12 -= 0.38f * SWING_AXIS[2] * shinProgressFactor4;
            shinProgressTotal3 += 0.02f * sin * shinProgressFactor5;
            shinProgressTotal += 0.08f * shinProgressFactor4;
            dinForeValue += 0.03f * sin * shinProgressFactor5;
            shinProgressTotal13 += 0.06f * sin * shinProgressFactor5;
            shinProgressTotal6 -= 0.09f * shinProgressFactor4;
            shinProgressTotal4 += 0.04f * shinProgressFactor4;
            shinProgressTotal5 += 0.03f * sin * shinProgressFactor5;
            foreShinScale.getAmountsForeShin2(this.shinFootForeEar, 0.0f, 0.5f * shinProgressFactor4, 0.0f);
        }
        if (poseProgress.sneakingPose) {
            shinProgressTotal -= 0.45f;
            shinProgressTotal7 += 0.2f;
            shinProgressTotal4 += 0.4f;
            shinProgressTotal6 += 0.58f;
            shinProgressTotal11 += 2.5f;
            shinProgressTotal8 += 0.75f;
        }
        float shinProgressValue10 = animationProgress * shinProgressFactor2 + shinProgressValue8;
        float shinProgressValue11 = animationProgressForFloat * shinProgressFactor2 + shinProgressValue8;
        float shinProgressValue12 = -amount2 - 2.0f * shinProgressValue8;
        float shinProgressValue13 = -shinProgressValue7 - 2.0f * shinProgressValue8;
        float shinProgressValue14 = shinProgressValue8 - 0.7f * (animationProgress * shinProgressFactor2 - amount2);
        float foreShinValue = shinProgressValue8 - 0.7f * (animationProgressForFloat * shinProgressFactor2 - shinProgressValue7);
        float max16 = Math.max(ForeShinConst.getAmountForFloat(shinProgressValue10, shinProgressValue12, shinProgressValue14), ForeShinConst.getAmountForFloat(shinProgressValue11, shinProgressValue13, foreShinValue));
        boolean shinProgressFlag = !poseProgress.vehicle && !poseProgress.gliding && !poseProgress.swimming;
        float shinProgressValue17 = shinProgressFlag ? 8.8f - max16 : 0.0f;
        float shinProgressDivisor = 1.0f + 0.006f * ageCode * shinProgressFactor3;
        foreShinScale.getAmountsForeShin2(this.body, 0.0f, -shinProgressValue17, 0.0f);
        foreShinScale.getAmounts(this.armL, shinProgressTotal, dinForeValue, shinProgressTotal3);
        if (poseProgress.shinProgressActive) {
            foreShinScale.getAmountsForForeEarFloat(this.armL, 1.06f, 0.94f * shinProgressDivisor, 1.06f);
        } else {
            foreShinScale.getAmountsForForeEarFloat(this.armL, 1.0f, shinProgressDivisor, 1.0f);
        }
        foreShinScale.getAmounts(this.shinR, shinProgressValue10, 0.0f, 0.0f);
        foreShinScale.getAmounts(this.shinL, shinProgressValue11, 0.0f, 0.0f);
        foreShinScale.getAmounts(this.footR, shinProgressValue12, 0.0f, 0.0f);
        foreShinScale.getAmounts(this.footL, shinProgressValue13, 0.0f, 0.0f);
        foreShinScale.getAmounts(this.classShinFoot, shinProgressValue14, 0.0f, 0.0f);
        foreShinScale.getAmounts(this.foreShinForeEar, foreShinValue, 0.0f, 0.0f);
        foreShinScale.getAmounts(this.shinProgressForeEar, shinProgressTotal7 + 0.12f * Math.abs(animationProgress) * shinProgressFactor, -0.13f * animationProgress, -0.15f * (float)Math.sin(angle - 1.0f) * shinProgressFactor + shinProgressTotal13);
        if (poseProgress.vehicle) {
            foreShinScale.getAmounts(this.shinR, 1.35f, 0.12f, 0.0f);
            foreShinScale.getAmounts(this.shinL, 1.35f, -0.12f, 0.0f);
            foreShinScale.getAmounts(this.footR, -0.2f, 0.0f, 0.0f);
            foreShinScale.getAmounts(this.footL, -0.2f, 0.0f, 0.0f);
            foreShinScale.getAmounts(this.classShinFoot, 0.0f, 0.0f, 0.0f);
            foreShinScale.getAmounts(this.foreShinForeEar, 0.0f, 0.0f, 0.0f);
            foreShinScale.getAmounts(this.shinProgressForeEar, 0.55f, 0.0f, 0.0f);
            shinProgressTotal6 -= 0.4f;
        }
        if (poseProgress.gliding || poseProgress.swimming) {
            foreShinScale.getAmounts(this.shinR, -0.15f + 0.2f * poseProgress.getAgeCode(12.0f, 0.0f), 0.0f, 0.0f);
            foreShinScale.getAmounts(this.shinL, -0.15f + 0.2f * poseProgress.getAgeCode(12.0f, (float)Math.PI), 0.0f, 0.0f);
            foreShinScale.getAmounts(this.classShinFoot, 0.3f, 0.0f, 0.0f);
            foreShinScale.getAmounts(this.foreShinForeEar, 0.3f, 0.0f, 0.0f);
            foreShinScale.getAmounts(this.shinProgressForeEar, -0.2f, 0.0f, 0.0f);
            shinProgressTotal6 -= 0.5f;
        }
        float shinProgressValue20 = (shinProgressValue19 = (poseProgress.age + (float)(poseProgress.hashCode & 0x7F) * 0.9f) % 120.0f) < 6.0f ? ForeShinConst.getAmount2(shinProgressValue19 / 6.0f) : (shinProgressValue19 < 8.0f ? 1.0f - (shinProgressValue19 - 6.0f) / 2.0f : 0.0f);
        float shinProgressValue21 = 0.15f * (shinProgressValue17 + 0.6f * shinProgressValue2) + 0.3f * shinProgressValue20 * shinProgressFactor3 + 0.22f * shinProgressValue5;
        foreShinScale.getAmounts(this.tailSection, shinProgressTotal6 - shinProgressValue21, 0.22f * (float)Math.sin(angle) * shinProgressFactor + 0.04f * poseProgress.getAgeCode(90.0f, 1.0f) * shinProgressFactor3, 0.0f);
        foreShinScale.getAmounts(this.cigar, shinProgressTotal4 + poseProgress.shinProgressAmount, -0.8f * dinForeValue + poseProgress.headYawRadians, -0.7f * shinProgressTotal3 + shinProgressTotal5);
        foreShinScale.getAmountsForeShin2(this.cigar, 0.0f, -0.3f * shinProgressFactor * (0.5f + 0.5f * (float)Math.cos(2.0f * angle)), 0.0f);
        foreShinScale.getAmounts(this.flash, shinProgressTotal8, shinProgressTotal9, shinProgressValue9);
        foreShinScale.getAmountsForeShin2(this.flash, shinProgressTotal10, shinProgressTotal11, shinProgressTotal12);
        foreShinScale.getClassForForeEarFloat(this.flashSection, shinProgressLimit > 0.2f ? 0.8f + 0.7f * shinProgressLimit : 0.01f);
        ForeShinConst.handle(foreShinScale, this.flashSection, SWING_AXIS, poseProgress.swingProgress * 9.0f);
        float[] floats = new float[3];
        float shinProgressTotal14 = shinProgressTable[0];
        float shinProgressTotal15 = shinProgressTable[1];
        float shinProgressTotal16 = shinProgressTable[2];
        float shinProgressLimit2 = (poseProgress.age + (float)(poseProgress.hashCode & 0x7F)) % 160.0f;
        if (shinProgressFactor3 > 0.0f && shinProgressLimit2 > 100.0f && shinProgressLimit2 < 136.0f) {
            float shinProgressFactor6 = (shinProgressLimit2 - 100.0f) / 36.0f;
            float shinProgressFactor7 = ForeShinConst.getAmount2(shinProgressFactor6 / 0.25f) * (1.0f - ForeShinConst.getAmount2((shinProgressFactor6 - 0.75f) / 0.25f)) * shinProgressFactor3;
            float shinProgressValue22 = 0.35f * Math.abs((float)Math.sin((double)shinProgressFactor6 * Math.PI * 4.0));
            shinProgressTotal14 += (ARM_REST_OFFSET[0] - 0.35f * shinProgressValue22 - shinProgressTotal14) * shinProgressFactor7;
            shinProgressTotal15 += (ARM_REST_OFFSET[1] - shinProgressTotal15) * shinProgressFactor7;
            shinProgressTotal16 += (ARM_REST_OFFSET[2] + 0.15f * shinProgressValue22 - shinProgressTotal16) * shinProgressFactor7;
        }
        ForeShinConst.handle(shinProgressTotal8, shinProgressTotal9, shinProgressValue9, shinProgressTotal14 - 3.45f, shinProgressTotal15 - 14.1f, shinProgressTotal16 - -2.0f, floats);
        ForeShinConst.handle(foreShinScale, this.foreL, this.foreEar, -3.85f, 20.9f, 0.1f, 3.45f + shinProgressTotal10 + floats[0], 14.1f + shinProgressTotal11 + floats[1], -2.0f + shinProgressTotal12 + floats[2], -0.35f, -0.85f, 0.35f);
        ForeShinConst.handle(foreShinScale, this.foreR, this.foreRightSection, 3.85f, 20.9f, 0.1f, 3.45f + shinProgressTotal10, 14.1f + shinProgressTotal11, -2.0f + shinProgressTotal12, 0.3f, -0.45f, 0.85f);
        float shinProgressValue23 = (poseProgress.age + (float)(poseProgress.hashCode & 0x3F)) % 140.0f;
        float shinProgressValue24 = shinProgressValue23 < 36.0f ? (float)Math.sin((double)(shinProgressValue23 / 36.0f) * Math.PI) : 0.0f;
        foreShinScale.getAmounts(this.ember, 0.3f * shinProgressValue24 * shinProgressFactor3 + 0.05f * poseProgress.getAgeCode(50.0f, 2.0f) + 0.2f * shinProgressFactor4, 0.0f, 0.0f);
        foreShinScale.getClassForForeEarFloat(this.emberSection, 1.0f + 0.45f * shinProgressValue24);
        for (int i = 0; i < this.shinFootForeEars.length; ++i) {
            float shinProgressFactor8 = (shinProgressValue23 - 24.0f - (float)i * 10.0f) / 44.0f;
            if (!(shinProgressFactor8 <= 0.0f) && !(shinProgressFactor8 >= 1.0f)) {
                float shinProgressBound = (0.3f + (i == 0 ? 0.9f : 0.6f) * shinProgressFactor8) * Math.min(1.0f, shinProgressFactor8 / 0.08f) * Math.min(1.0f, (1.0f - shinProgressFactor8) / 0.18f);
                foreShinScale.getAmountsForeShin2(this.shinFootForeEars[i], 1.6f * shinProgressFactor8 + 0.2f * (float)Math.sin(shinProgressFactor8 * 6.0f + (float)i), 3.5f * shinProgressFactor8, -0.45f * shinProgressFactor8);
                foreShinScale.getClassForForeEarFloat(this.shinFootForeEars[i], Math.max(0.01f, shinProgressBound));
                continue;
            }
            foreShinScale.getClassForForeEarFloat(this.shinFootForeEars[i], 0.01f);
        }
        float shinProgressLimit3 = (poseProgress.age + (float)(poseProgress.hashCode & 0xFF) * 0.37f) % 97.0f;
        if (shinProgressLimit3 > 92.0f) {
            foreShinScale.getAmountsForForeEarFloat(this.classShinProgress, 1.0f, 0.15f, 1.0f);
        }
    }

    private static void handle(ForeShinScale foreShinScale, ForeEar foreEar, ForeEar foreEar2, float foreShinValue, float foreShinValue2, float foreShinValue3, float foreShinValue4, float foreShinValue5, float foreShinValue6, float foreShinFactor, float foreShinFactor2, float foreShinFactor3) {
        float foreShinFactor4 = foreShinValue4 - foreShinValue;
        float foreShinFactor5 = foreShinValue5 - foreShinValue2;
        float foreShinFactor6 = foreShinValue6 - foreShinValue3;
        float distance = (float)Math.sqrt(foreShinFactor4 * foreShinFactor4 + foreShinFactor5 * foreShinFactor5 + foreShinFactor6 * foreShinFactor6);
        if (!(distance < 1.0E-4f)) {
            float foreShinFactor7 = foreShinFactor4 / distance;
            float foreShinFactor8 = foreShinFactor5 / distance;
            float foreShinFactor9 = foreShinFactor6 / distance;
            float max10 = Math.max(0.05f, Math.min(10.58f, distance));
            float foreShinFactor11 = (0.0f + max10 * max10) / (2.0f * max10);
            float sqrt = (float)Math.sqrt(Math.max(0.0f, 28.090002f - foreShinFactor11 * foreShinFactor11));
            float foreShinFactor12 = foreShinFactor * foreShinFactor7 + foreShinFactor2 * foreShinFactor8 + foreShinFactor3 * foreShinFactor9;
            float foreShinFactor13 = foreShinFactor - foreShinFactor12 * foreShinFactor7;
            float foreShinFactor14 = foreShinFactor2 - foreShinFactor12 * foreShinFactor8;
            float foreShinFactor15 = foreShinFactor3 - foreShinFactor12 * foreShinFactor9;
            float sqrt2 = (float)Math.sqrt(foreShinFactor13 * foreShinFactor13 + foreShinFactor14 * foreShinFactor14 + foreShinFactor15 * foreShinFactor15);
            if (sqrt2 < 1.0E-4f) {
                foreShinFactor13 = 0.0f;
                foreShinFactor14 = 0.0f;
                foreShinFactor15 = 1.0f;
                sqrt2 = 1.0f;
            }
            float foreShinFactor16 = foreShinFactor13 / sqrt2;
            float foreShinFactor17 = foreShinFactor14 / sqrt2;
            float foreShinFactor18 = foreShinFactor15 / sqrt2;
            float foreShinValue7 = foreShinFactor7 * foreShinFactor11 + foreShinFactor16 * sqrt;
            float foreShinValue8 = foreShinFactor8 * foreShinFactor11 + foreShinFactor17 * sqrt;
            float foreShinValue9 = foreShinFactor9 * foreShinFactor11 + foreShinFactor18 * sqrt;
            float angle = (float)Math.asin(ForeShinConst.getMax(-foreShinValue9 / 5.3f));
            float angle2 = (float)Math.atan2(foreShinValue7 / 5.3f, -foreShinValue8 / 5.3f);
            float foreShinFactor19 = foreShinFactor7 * max10 - foreShinValue7;
            float foreShinFactor20 = foreShinFactor8 * max10 - foreShinValue8;
            float foreShinFactor21 = foreShinFactor9 * max10 - foreShinValue9;
            float sqrt3 = (float)Math.sqrt(foreShinFactor19 * foreShinFactor19 + foreShinFactor20 * foreShinFactor20 + foreShinFactor21 * foreShinFactor21);
            float foreShinFactor22 = foreShinFactor19 / sqrt3;
            float foreShinFactor23 = foreShinFactor20 / sqrt3;
            float foreShinFactor24 = foreShinFactor21 / sqrt3;
            float cos = (float)Math.cos(angle2);
            float sin = (float)Math.sin(angle2);
            float y = foreShinFactor22 * cos + foreShinFactor23 * sin;
            float foreShinFactor25 = -foreShinFactor22 * sin + foreShinFactor23 * cos;
            float cos2 = (float)Math.cos(angle);
            float sin2 = (float)Math.sin(angle);
            float foreShinValue10 = foreShinFactor25 * cos2 + foreShinFactor24 * sin2;
            float foreShinValue11 = -foreShinFactor25 * sin2 + foreShinFactor24 * cos2;
            foreShinScale.getAmounts(foreEar, angle, 0.0f, angle2);
            foreShinScale.getAmounts(foreEar2, (float)Math.asin(ForeShinConst.getMax(-foreShinValue11)), 0.0f, (float)Math.atan2(y, -foreShinValue10));
        }
    }

    private static void handleBonecaAmbalabu3(BonecaAmbalabu bonecaAmbalabu) {
        for (int i = 0; i < bonecaAmbalabu.bonecaValue; ++i) {
            float bonecaAmbalabuValue = ((float)i + 0.5f) / (float)bonecaAmbalabu.bonecaValue;
            for (int j = 0; j < bonecaAmbalabu.ambalabuBonecaValue; ++j) {
                float bonecaAmbalabuValue2 = ((float)j + 0.5f) / (float)bonecaAmbalabu.ambalabuBonecaValue;
                float absScaled = Math.abs(bonecaAmbalabuValue2 - 0.5f) * 2.0f;
                int foreShinValue = ForeShinUtils.getValue2(ForeShinUtils.getValueForInt(15785896), ForeShinUtils.getValueForInt(14270334), ForeShinConst.getAmount2((bonecaAmbalabuValue - 0.75f) / 0.25f));
                float bonecaAmbalabuLimit = 1.0f - Math.abs(bonecaAmbalabuValue2 - 0.35f) / 0.07f;
                if (bonecaAmbalabuLimit > 0.0f) {
                    foreShinValue = ForeShinUtils.getValue2(foreShinValue, ForeShinUtils.getValueForInt(16774874), 0.6f * Math.min(1.0f, bonecaAmbalabuLimit * 2.5f) * (1.0f - 0.6f * ForeShinConst.getAmount2((bonecaAmbalabuValue - 0.7f) / 0.3f)));
                }
                bonecaAmbalabu.getBonecaAmbalabu(j, i, ForeShinUtils.getValue(foreShinValue, 1.0f - 0.18f * absScaled * absScaled));
            }
        }
    }

    private static float getAmount(float[] foreShinValues) {
        float foreShinFactor = Math.abs(2.0f * foreShinValues[0] - 1.0f);
        float abs2 = Math.abs(2.0f * foreShinValues[1] - 1.0f);
        float foreShinFactor3 = foreShinFactor * foreShinFactor;
        float foreShinFactor4 = abs2 * abs2;
        return (float)Math.sqrt(Math.sqrt(foreShinFactor3 * foreShinFactor3 + foreShinFactor4 * foreShinFactor4));
    }

    private static float getAmount2(float foreShinFactor) {
        foreShinFactor = foreShinFactor < 0.0f ? 0.0f : (foreShinFactor > 1.0f ? 1.0f : foreShinFactor);
        return foreShinFactor * foreShinFactor * (3.0f - 2.0f * foreShinFactor);
    }

    private static float[] getAmounts(int foreShinDivisor, float foreShinValue, float foreShinValue2) {
        float[] floats = new float[4 * foreShinDivisor];
        for (int i = 0; i < 2 * foreShinDivisor; ++i) {
            double angle = 1.5707963267948966 + Math.PI * (double)i / (double)foreShinDivisor;
            float foreShinFactor = (i & 1) == 0 ? foreShinValue : foreShinValue2;
            floats[2 * i] = foreShinFactor * (float)Math.cos(angle);
            floats[2 * i + 1] = foreShinFactor * (float)Math.sin(angle);
        }
        return floats;
    }

    private static void handleBonecaAmbalabu4(BonecaAmbalabu bonecaAmbalabu) {
        for (int i = 0; i < bonecaAmbalabu.bonecaValue; ++i) {
            float bonecaAmbalabuValue = (float)i / (float)(bonecaAmbalabu.bonecaValue - 1);
            float bonecaAmbalabuLimit = 0.13f + 0.07f * (1.0f - bonecaAmbalabuValue);
            for (int j = 0; j < bonecaAmbalabu.ambalabuBonecaValue; ++j) {
                float bonecaAmbalabuValue2 = ((float)j + 0.5f) / (float)bonecaAmbalabu.ambalabuBonecaValue;
                if (!(Math.abs(bonecaAmbalabuValue2 - 0.5f) < bonecaAmbalabuLimit)) continue;
                bonecaAmbalabu.getBonecaAmbalabu(j, i, 0);
            }
        }
    }

    private static boolean canFlag4(float foreShinValue, float foreShinLimit) {
        return foreShinLimit > 16.85f && Math.abs(foreShinValue) < Math.max(0.0f, (foreShinLimit - 17.3f) * 0.2f) + 0.3f && !ForeShinConst.canFlag(foreShinValue, foreShinLimit);
    }

    private static float[] getAmounts(float foreShinValue, float foreShinValue2, float foreShinValue3) {
        float[] floats = new float[3];
        ForeShinConst.handle((float)Math.toRadians(12.0), (float)Math.toRadians(45.0), 0.0f, foreShinValue, foreShinValue2, foreShinValue3, floats);
        return floats;
    }

    @Override
    public float getAmountFloat() {
        return 1.6f;
    }

    private static void handle(BonecaAmbalabu bonecaAmbalabu, Wrap wrap) {
        bonecaAmbalabu.getBonecaAmbalabu(ForeShinUtils.getValueForInt(11036986)).getBonecaAmbalabu(0.045f, 6.0f, 31).getBonecaAmbalabu(ForeShinUtils.getValueForInt(8342825), 0.16f, 9.0f, 32);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, (float foreShinValue, float foreShinLimit, float foreShinValue2) -> {
            float angle = (float)Math.atan2(-foreShinValue, -foreShinValue2);
            float max3 = Math.max(0.0f, (13.2f - foreShinLimit) / 6.9f);
            float foreShinTotal = 1.0f - 0.16f * max3 * (0.5f + 0.5f * (float)Math.sin(angle * 7.0f + 0.6f));
            if (foreShinLimit > 12.4f) {
                foreShinTotal -= 0.1f * (foreShinLimit - 12.4f) / 0.8f;
            }
            if (foreShinLimit < 6.7f) {
                foreShinTotal -= 0.12f;
            }
            return foreShinTotal;
        });
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(0xB77744, 0.9f), (foreShinValue4, foreShinValue5, foreShinValue6) -> foreShinValue6 < 0.0f && ForeShinConst.canFlag3(foreShinValue4, foreShinValue5));
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForInt(6173975), (foreShinValue7, foreShinValue8, foreShinValue9) -> foreShinValue9 < 0.0f && !ForeShinConst.canFlag3(foreShinValue7, foreShinValue8) && Math.abs(foreShinValue7) > 2.1f && Math.abs(foreShinValue7) < 3.55f && (ForeShinConst.canFlag3(foreShinValue7 + 0.06f, foreShinValue8) || ForeShinConst.canFlag3(foreShinValue7 - 0.06f, foreShinValue8) || ForeShinConst.canFlag3(foreShinValue7, foreShinValue8 + 0.06f) || ForeShinConst.canFlag3(foreShinValue7, foreShinValue8 - 0.06f)));
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForInt(6173975), (planValuesItem, foreShinValue11, foreShinValue12) -> foreShinValue12 < 0.0f && Math.abs(Math.abs(planValuesItem) - ForeShinConst.getAmount(foreShinValue11)) < 0.08f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(0xB77744, 0.85f), (foreShinValue13, foreShinValue14, foreShinValue15) -> foreShinValue15 < 0.0f && Math.abs(Math.abs(foreShinValue13) - ForeShinConst.getAmount(foreShinValue14) - 0.25f) < 0.03f && foreShinValue14 * 4.0f - (float)Math.floor(foreShinValue14 * 4.0f) < 0.6f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(0xB77744, 0.85f), (foreShinValue16, foreShinValue17, foreShinValue18) -> Math.abs(foreShinValue17 - 6.85f) < 0.03f && foreShinValue16 * 4.0f - (float)Math.floor(foreShinValue16 * 4.0f) < 0.6f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(6173975, 0.7f), (foreShinValue19, foreShinValue20, foreShinLimit2) -> foreShinLimit2 > 0.0f && Math.abs(foreShinValue19) < 0.045f && foreShinValue20 < 10.2f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, (float foreShinLimit3, float foreShinValue21, float foreShinLimit4) -> foreShinLimit4 > 0.0f && foreShinLimit3 > 0.0f && foreShinLimit3 < 0.35f && foreShinValue21 < 10.2f ? 0.84f : 1.0f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, (float foreShinValue22, float foreShinValue23, float foreShinValue24) -> foreShinValue24 < 0.0f && Math.abs(foreShinValue22) < ForeShinConst.getAmount(foreShinValue23));
    }

    private static float[] getAmountsForFloat(float foreShinValue, float foreShinValue2, float foreShinValue3) {
        float[] foreShinValues = ForeShinConst.getAmounts(foreShinValue, foreShinValue2, foreShinValue3);
        foreShinValues[0] = foreShinValues[0] + 3.45f;
        foreShinValues[1] = foreShinValues[1] + 14.1f;
        foreShinValues[2] = foreShinValues[2] + -2.0f;
        return foreShinValues;
    }

    private static boolean canFlag(float[] foreShinValues, float foreShinValue, float foreShinValue2) {
        boolean foreShinFlag = false;
        int foreShinLimit = foreShinValues.length / 2;
        int foreShinCounter = 0;
        int i = foreShinLimit - 1;
        while (foreShinCounter < foreShinLimit) {
            float foreShinLimit3;
            float foreShinValue3 = foreShinValues[2 * foreShinCounter];
            float foreShinLimit2 = foreShinValues[2 * foreShinCounter + 1];
            float foreShinValue4 = foreShinValues[2 * i];
            if (foreShinLimit2 > foreShinValue2 != (foreShinLimit3 = foreShinValues[2 * i + 1]) > foreShinValue2 && foreShinValue < (foreShinValue4 - foreShinValue3) * (foreShinValue2 - foreShinLimit2) / (foreShinLimit3 - foreShinLimit2) + foreShinValue3) {
                foreShinFlag = !foreShinFlag;
            }
            i = foreShinCounter++;
        }
        return foreShinFlag;
    }

    private static float getAmount(float[] foreShinValues, float[] foreShinValues2, float foreShinValue) {
        if (foreShinValue <= foreShinValues2[0]) {
            return foreShinValues[0];
        }
        for (int i = 1; i < foreShinValues2.length; ++i) {
            if (!(foreShinValue <= foreShinValues2[i])) continue;
            float foreShinFactor = (foreShinValue - foreShinValues2[i - 1]) / Math.max(1.0E-6f, foreShinValues2[i] - foreShinValues2[i - 1]);
            return foreShinValues[i - 1] + (foreShinValues[i] - foreShinValues[i - 1]) * foreShinFactor;
        }
        return foreShinValues[foreShinValues.length - 1];
    }

    private static float getAmount3(float angle) {
        float cos = (float)Math.cos(angle);
        float sin = (float)Math.sin(angle);
        return -0.85f * cos + 0.74f * sin - (float)Math.sqrt(0.04f * cos * cos + 3.35f * sin * sin);
    }

    @Override
    public String formatNoteBlock() {
        return "block.note_block.snare";
    }

    private static float getAmount4(float foreShinFactor) {
        return foreShinFactor * foreShinFactor;
    }

    private static float getMax(float foreShinBound) {
        return Math.max(-1.0f, Math.min(1.0f, foreShinBound));
    }

    private static float getAmount(float foreShinValue, float foreShinValue2, float foreShinValue3, float foreShinValue4, float foreShinValue5, float foreShinValue6) {
        float foreShinFactor = foreShinValue5 - foreShinValue3;
        float deltaY = foreShinValue6 - foreShinValue4;
        float foreShinLimit = foreShinFactor * foreShinFactor + deltaY * deltaY;
        float foreShinBound = foreShinLimit > 0.0f ? ((foreShinValue - foreShinValue3) * foreShinFactor + (foreShinValue2 - foreShinValue4) * deltaY) / foreShinLimit : 0.0f;
        float max2 = Math.max(0.0f, Math.min(1.0f, foreShinBound));
        float foreShinFactor3 = foreShinValue3 + max2 * foreShinFactor - foreShinValue;
        float foreShinFactor4 = foreShinValue4 + max2 * deltaY - foreShinValue2;
        return (float)Math.sqrt(foreShinFactor3 * foreShinFactor3 + foreShinFactor4 * foreShinFactor4);
    }

    @Override
    public String formatTungDin() {
        return "bobrito_bandito";
    }

    private static float getAmount5(float foreShinValue) {
        return 19.55f + 0.3f * ForeShinConst.getAmount4(foreShinValue / 3.9f);
    }

    private static boolean canFlag20(float foreShinValue, float foreShinDivisor, float foreShinLimit) {
        float hashRegistryValue = (foreShinValue + 50.0f) / foreShinDivisor;
        return hashRegistryValue - (float)Math.floor(hashRegistryValue) < foreShinLimit;
    }

    private static float getAmount2(float foreShinBound, float foreShinValue) {
        return Math.max(0.9f * foreShinValue * (1.0f - Math.max(0.0f, foreShinBound)), 0.65f * ForeShinConst.getAmount2(-foreShinBound / 0.35f));
    }

    @Override
    public int getValue() {
        return 6;
    }

    private static void handleAmountsBoneca(BonecaAmbalabu bonecaAmbalabu, float[] bonecaValues, float bonecaFactor, float bonecaValue, float bonecaValue2, float bonecaDivisor, float[] foreShinValues) {
        int index;
        float bonecaValue3 = bonecaValue / (float)bonecaAmbalabu.ambalabuBonecaValue;
        float bonecaFactor2 = bonecaValue2 / (float)bonecaAmbalabu.bonecaValue;
        float bonecaLimit = bonecaFactor2 * bonecaFactor;
        for (index = 0; index < bonecaValues.length - 2 && bonecaValues[index + 1] < bonecaLimit; ++index) {
        }
        float max3 = Math.max(0.0f, Math.min(1.0f, (bonecaLimit - bonecaValues[index]) / Math.max(1.0E-6f, bonecaValues[index + 1] - bonecaValues[index])));
        float bonecaFactor4 = bonecaTable[index] + (bonecaTable[index + 1] - bonecaTable[index]) * max3;
        float bonecaValue4 = bonecaFactor4 * (float)Math.sin((float)Math.PI * 2 * (bonecaValue3 - 0.5f));
        float hashRegistryValue = bonecaLimit / bonecaDivisor;
        float floor6 = (float)Math.floor(hashRegistryValue);
        float bonecaValue7 = bonecaValue4 / (bonecaDivisor * 1.15f) + (((int)floor6 & 1) == 0 ? 0.0f : 0.5f);
        float floor8 = (float)Math.floor(bonecaValue7);
        foreShinValues[0] = bonecaValue7 - floor8;
        foreShinValues[1] = hashRegistryValue - floor6;
        foreShinValues[2] = floor6;
        foreShinValues[3] = floor8;
    }

    private static void handleBonecaAmbalabu5(BonecaAmbalabu bonecaAmbalabu) {
        bonecaAmbalabu.getBonecaAmbalabu(ForeShinUtils.getValueForInt(7029801)).getBonecaAmbalabu(0.07f, 4.0f, 55);
        for (int i = 0; i < bonecaAmbalabu.bonecaValue; ++i) {
            float bonecaAmbalabuLimit = ((float)i + 0.5f) / (float)bonecaAmbalabu.bonecaValue;
            for (int j = 0; j < bonecaAmbalabu.ambalabuBonecaValue; ++j) {
                float cos = (float)Math.cos((float)Math.PI * 2 * (((float)j + 0.5f) / (float)bonecaAmbalabu.ambalabuBonecaValue - 0.5f));
                float bonecaAmbalabuValue = 0.75f * ForeShinConst.getAmount2((cos + 0.1f) / 0.8f);
                int foreShinValue = ForeShinUtils.getValue2(bonecaAmbalabu.getBonecaAmbalabuForInt(j, i), ForeShinUtils.getValueForInt(9200195), bonecaAmbalabuValue);
                bonecaAmbalabu.getBonecaAmbalabu(j, i, ForeShinUtils.getValue(foreShinValue, bonecaAmbalabuLimit > 0.62f ? 1.0f - 0.25f * ForeShinConst.getAmount2((bonecaAmbalabuLimit - 0.62f) / 0.3f) : 1.0f));
            }
        }
        bonecaAmbalabu.getBonecaAmbalabu(ForeShinUtils.getValueForInt(9200195), 0.12f, 5.0f, 56);
        for (int k = 0; k < 40; ++k) {
            float classBound = ForeShinConst.getAmount(k, 21) * (float)bonecaAmbalabu.ambalabuBonecaValue;
            float amountForFloat = ForeShinConst.getAmount(k, 22) * (float)bonecaAmbalabu.bonecaValue;
            int bonecaAmbalabuValue5 = (k & 1) == 0 ? ForeShinUtils.getValueForIntFloat(9200195, 0.45f) : ForeShinUtils.getValueForIntFloat(4532759, 0.4f);
            bonecaAmbalabu.getClass02(classBound, amountForFloat, classBound + 0.6f, amountForFloat + 2.5f, 0.8f, bonecaAmbalabuValue5);
        }
    }

    private static void handleBonecaAmbalabu6(BonecaAmbalabu bonecaAmbalabu) {
        bonecaAmbalabu.getBonecaAmbalabu(ForeShinUtils.getValueForInt(2303014)).getBonecaAmbalabu(0.05f, 4.0f, 91);
        float bonecaAmbalabuValue = (float)bonecaAmbalabu.ambalabuBonecaValue * 0.5f;
        float amountForFloat = (float)bonecaAmbalabu.bonecaValue * 0.5f;
        bonecaAmbalabu.getClass022(bonecaAmbalabuValue, amountForFloat, (float)bonecaAmbalabu.ambalabuBonecaValue * 0.47f, (float)bonecaAmbalabu.bonecaValue * 0.47f, 1.6f, ForeShinUtils.getValueForInt(3948099));
        bonecaAmbalabu.getClass022(bonecaAmbalabuValue, amountForFloat, (float)bonecaAmbalabu.ambalabuBonecaValue * 0.3f, (float)bonecaAmbalabu.bonecaValue * 0.3f, 1.2f, ForeShinUtils.getValueForInt(3421754));
        bonecaAmbalabu.getClass022(bonecaAmbalabuValue, amountForFloat, (float)bonecaAmbalabu.ambalabuBonecaValue * 0.1f, (float)bonecaAmbalabu.bonecaValue * 0.1f, ForeShinUtils.getValueForInt(4869201));
        for (int i = 0; i < 6; ++i) {
            double angle = Math.PI * 2 * (double)i / 6.0;
            bonecaAmbalabu.getClass022(bonecaAmbalabuValue + (float)Math.cos(angle) * (float)bonecaAmbalabu.ambalabuBonecaValue * 0.39f, amountForFloat + (float)Math.sin(angle) * (float)bonecaAmbalabu.bonecaValue * 0.39f, 1.3f, 1.3f, ForeShinUtils.getValueForInt(0x55575C));
        }
    }

    @Override
    public String formatTungDinString() {
        return "Bobrito Bandito";
    }

    private static void handleForBonecaAmbalabuWrap(BonecaAmbalabu bonecaAmbalabu, Wrap wrap) {
        bonecaAmbalabu.getBonecaAmbalabu(ForeShinUtils.getValueForInt(11036986)).getBonecaAmbalabu(0.045f, 6.0f, 21).getBonecaAmbalabu(ForeShinUtils.getValueForInt(8342825), 0.16f, 9.0f, 22);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, (float foreShinValue, float foreShinLimit, float foreShinLimit2) -> {
            float minAbs;
            float foreShinTotal = 1.0f;
            float absScaled = Math.abs(foreShinValue) / 3.9f;
            if (foreShinLimit < 20.6f && foreShinLimit > 14.5f && absScaled > 0.78f && Math.abs(foreShinLimit2) < 1.6f) {
                foreShinTotal -= 0.14f * Math.min(1.0f, (absScaled - 0.78f) / 0.2f);
            }
            if ((minAbs = Math.min(Math.abs(foreShinLimit - 14.05f), Math.abs(foreShinLimit - 12.85f))) < 0.8f) {
                foreShinTotal -= 0.12f * (1.0f - minAbs / 0.8f);
            }
            float foreShinTotal2 = foreShinTotal - 0.06f * (0.5f + 0.5f * (float)Math.sin(foreShinValue * 2.3f + foreShinLimit * 0.35f)) * (foreShinLimit2 > 0.0f ? 1.0f : 0.5f);
            if (foreShinLimit2 > 0.0f && foreShinLimit > 19.8f) {
                foreShinTotal2 += 0.05f;
            }
            return foreShinTotal2;
        });
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForInt(0x1B1B1E), (foreShinValue2, foreShinValue3, foreShinValue4) -> foreShinValue4 < 0.0f && ForeShinConst.canFlagForFloat(foreShinValue2, foreShinValue3));
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(0xD0D0D0, 0.8f), (foreShinValue5, foreShinValue6, foreShinValue7) -> foreShinValue7 < 0.0f && ForeShinConst.canFlagForFloat(foreShinValue5, foreShinValue6) && !ForeShinConst.canFlag4(foreShinValue5, foreShinValue6) && !ForeShinConst.canFlag(foreShinValue5, foreShinValue6) && ForeShinConst.canFlag20(foreShinValue5, 0.62f, 0.12f));
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForInt(3026485), (foreShinValue8, foreShinValue9, foreShinValue10) -> foreShinValue10 < 0.0f && ForeShinConst.canFlagForFloat(foreShinValue8, foreShinValue9) && ForeShinConst.canFlag4(foreShinValue8, foreShinValue9));
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForInt(15526370), (foreShinValue11, foreShinValue12, foreShinValue13) -> foreShinValue13 < 0.0f && ForeShinConst.canFlag(foreShinValue11, foreShinValue12));
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(11117464, 0.9f), (foreShinValue14, foreShinValue15, foreShinValue16) -> foreShinValue16 < 0.0f && ForeShinConst.canFlag(foreShinValue14, foreShinValue15) && ForeShinConst.getAmount(SECONDARY_OUTLINE_PAIRS, Math.abs(foreShinValue14), foreShinValue15) < 0.05f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForInt(0x111111), (foreShinValue17, foreShinLimit3, foreShinValue18) -> foreShinValue18 < 0.0f && ForeShinConst.canFlag(foreShinValue17, foreShinLimit3) && foreShinLimit3 > 21.4f && foreShinLimit3 < 22.25f && Math.abs(foreShinValue17) < 0.36f - (22.25f - foreShinLimit3) * 0.1f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForInt(0x111111), (foreShinValue19, foreShinValue20, foreShinValue21) -> foreShinValue21 < 0.0f && ForeShinConst.canFlag(foreShinValue19, foreShinValue20) && foreShinValue20 <= 21.4f && Math.abs(foreShinValue19) < 0.22f + (21.4f - foreShinValue20) * 0.05f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(3816000, 0.9f), (planValuesItem, foreShinValue23, foreShinValue24) -> foreShinValue24 < 0.0f && Math.abs(foreShinValue23 - 21.4f) < 0.035f && Math.abs(planValuesItem) < 0.27f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForInt(0x45454C), (foreShinFactor, foreShinValue25, foreShinValue26) -> foreShinValue26 < 0.0f && foreShinFactor * foreShinFactor + (foreShinValue25 - 16.35f) * (foreShinValue25 - 16.35f) < 0.0121f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForInt(0xB77744), (foreShinValue27, foreShinValue28, foreShinValue29) -> foreShinValue29 < 0.0f && !ForeShinConst.canFlagForFloat(foreShinValue27, foreShinValue28) && ForeShinConst.canFlag(MAIN_OUTLINE_PAIRS, Math.abs(foreShinValue27), foreShinValue28));
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, (float foreShinValue30, float foreShinValue31, float foreShinLimit4) -> {
            if (!(foreShinLimit4 >= 0.0f || ForeShinConst.canFlagForFloat(foreShinValue30, foreShinValue31) || ForeShinConst.canFlag(MAIN_OUTLINE_PAIRS, Math.abs(foreShinValue30), foreShinValue31))) {
                float foreShinValue32 = ForeShinConst.getAmount(MAIN_OUTLINE_PAIRS, Math.abs(foreShinValue30), foreShinValue31);
                return foreShinValue32 < 0.3f ? 0.8f + 0.2f * foreShinValue32 / 0.3f : 1.0f;
            }
            return 1.0f;
        });
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForInt(6173975), (foreShinValue33, foreShinLimit5, foreShinValue34) -> foreShinValue34 < 0.0f && ForeShinConst.getAmount(MAIN_OUTLINE_PAIRS, Math.abs(foreShinValue33), foreShinLimit5) < 0.065f && foreShinLimit5 > 14.7f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(2364940, 0.85f), (foreShinValue35, foreShinValue36, foreShinValue37) -> foreShinValue37 < 0.0f && ForeShinConst.getAmount(foreShinValue35, foreShinValue36) < 0.27f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForInt(3810324), (foreShinValue38, foreShinValue39, foreShinValue40) -> foreShinValue40 < 0.0f && ForeShinConst.getAmount(foreShinValue38, foreShinValue39) < 0.22f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(0xB77744, 0.85f), (foreShinValue41, foreShinValue42, foreShinValue43) -> foreShinValue43 < 0.0f && ForeShinConst.getAmount(foreShinValue41 + 0.07f, foreShinValue42 - 0.07f) < 0.075f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, (float foreShinValue44, float foreShinLimit6, float foreShinLimit7) -> foreShinLimit7 > 0.0f && foreShinLimit6 < ForeShinConst.getAmount5(foreShinValue44) && foreShinLimit6 > ForeShinConst.getAmount5(foreShinValue44) - 0.22f ? 0.84f + 0.16f * (ForeShinConst.getAmount5(foreShinValue44) - foreShinLimit6) / 0.22f : 1.0f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(0xB77744, 0.65f), (foreShinValue45, foreShinLimit8, foreShinLimit9) -> foreShinLimit9 > 0.3f && foreShinLimit8 >= ForeShinConst.getAmount5(foreShinValue45) && foreShinLimit8 < 21.8f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForInt(6173975), (foreShinValue46, foreShinValue47, foreShinLimit10) -> foreShinLimit10 > 0.3f && Math.abs(foreShinValue47 - ForeShinConst.getAmount5(foreShinValue46)) < 0.065f);
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(6173975, 0.55f), (foreShinValue48, foreShinValue49, foreShinLimit11) -> foreShinLimit11 > 0.0f && Math.abs(foreShinValue48) < 0.04f && foreShinValue49 < ForeShinConst.getAmount5(foreShinValue48));
        ForeShinConst.handleBonecaAmbalabu(bonecaAmbalabu, wrap, ForeShinUtils.getValueForIntFloat(8342825, 0.6f), (foreShinValue50, foreShinValue51, foreShinValue52) -> Math.abs(foreShinValue52) < 0.05f && foreShinValue51 < 20.0f);
    }

    private static float getAmount(int foreShinValue, int foreShinValue2) {
        int foreShinValue3 = foreShinValue * 374761393 + foreShinValue2 * 668265263 + 1442695041;
        int foreShinValue4 = (foreShinValue3 ^ foreShinValue3 >>> 13) * 1274126177;
        int foreShinValue5 = foreShinValue4 ^ foreShinValue4 >>> 16;
        return (float)(foreShinValue5 & 0xFFFFFF) / 1.6777215E7f;
    }

    private static final class Wrap {
        private final float totalLength;
        private final float[] wrapTable;
        private final float wrapAmount;
        private final boolean wrapActive;
        private final float[] table;
        private final float cosOffsetScale;
        private final float depthScale;
        private final float[] cumulativeLengths;
        private final float centerOffsetX;

        Wrap(float[] amounts, float[] amounts2, float amount, float amount2) {
            this.wrapTable = amounts;
            this.table = amounts2;
            this.wrapAmount = amount;
            this.depthScale = amount2;
            this.wrapActive = false;
            this.centerOffsetX = 0.0f;
            this.cosOffsetScale = 0.0f;
            this.cumulativeLengths = new float[amounts.length];
            float wrapFactor = 0.5f * (amount + amount2);
            for (int i = 1; i < amounts.length; ++i) {
                float wrapFactor2 = (amounts[i] - amounts[i - 1]) * wrapFactor;
                float wrapFactor3 = amounts2[i] - amounts2[i - 1];
                this.cumulativeLengths[i] = this.cumulativeLengths[i - 1] + (float)Math.sqrt(wrapFactor2 * wrapFactor2 + wrapFactor3 * wrapFactor3);
            }
            this.totalLength = this.cumulativeLengths[amounts.length - 1];
        }

        void handleAmountsAmount(BonecaAmbalabu bonecaAmbalabu, float wrapValue, float wrapValue2, float[] wrapValues) {
            float wrapValue5;
            float sin4;
            float max3 = Math.max(0.0f, Math.min(1.0f, (wrapValue - 0.5f) / (float)(bonecaAmbalabu.ambalabuBonecaValue - 1)));
            float wrapFactor = Math.max(0.0f, Math.min(1.0f, (wrapValue2 - 0.5f) / (float)(bonecaAmbalabu.bonecaValue - 1)));
            float angle = (float)Math.PI * 2 * (max3 - 0.5f);
            if (this.wrapActive) {
                float angle2 = (float)Math.PI * wrapFactor;
                sin4 = (float)Math.sin(angle2);
                wrapValue5 = this.centerOffsetX + this.cosOffsetScale * (float)Math.cos(angle2);
            } else {
                int index;
                float wrapLimit = (1.0f - wrapFactor) * this.totalLength;
                for (index = 0; index < this.cumulativeLengths.length - 2 && this.cumulativeLengths[index + 1] < wrapLimit; ++index) {
                }
                float wrapLimit2 = this.cumulativeLengths[index + 1] - this.cumulativeLengths[index];
                float wrapBound = wrapLimit2 > 1.0E-6f ? (wrapLimit - this.cumulativeLengths[index]) / wrapLimit2 : 0.0f;
                float max2 = Math.max(0.0f, Math.min(1.0f, wrapBound));
                sin4 = this.wrapTable[index] + (this.wrapTable[index + 1] - this.wrapTable[index]) * max2;
                wrapValue5 = this.table[index] + (this.table[index + 1] - this.table[index]) * max2;
            }
            wrapValues[0] = -sin4 * this.wrapAmount * (float)Math.sin(angle);
            wrapValues[1] = wrapValue5;
            wrapValues[2] = -sin4 * this.depthScale * (float)Math.cos(angle);
        }

        Wrap(float amount, float amount2, float amount3, float amount4) {
            this.wrapTable = null;
            this.table = null;
            this.cumulativeLengths = null;
            this.totalLength = 1.0f;
            this.wrapAmount = amount2;
            this.depthScale = amount4;
            this.centerOffsetX = amount;
            this.cosOffsetScale = amount3;
            this.wrapActive = true;
        }
    }

    private static interface Area {
        public boolean in(float var1, float var2, float var3);
    }

    private static interface Shade {
        public float at(float var1, float var2, float var3);
    }
}

