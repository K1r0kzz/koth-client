/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

public final class TextMutableUtils {
    private static final String[] SUFFIX_LOWER = new String[]{"qt", "q", "t", "b", "m", "k"};
    private static final String[] SUFFIX_DISPLAY = new String[]{"QT", "Q", "T", "B", "M", "k"};
    private static final int[] SUFFIX_EXPONENTS = new int[]{18, 15, 12, 9, 6, 3};
    private static final Pattern NUMBER_WITH_SUFFIX_PATTERN = Pattern.compile("\\d[\\d.,]*(?:\\s?(?:[qQ][tT]|[kKmMbBtTqQ]))?");

    public static int[] findFirstDigitRange(String mutableText) {
        for (int i = 0; i < mutableText.length(); ++i) {
            if (!Character.isDigit(mutableText.charAt(i))) continue;
            return new int[]{i, mutableText.length()};
        }
        return null;
    }

    public static String formatAbbreviatedNumber(double mutableValue) {
        double mutableLimit = Math.abs(mutableValue);
        for (int i = 0; i < SUFFIX_EXPONENTS.length; ++i) {
            double pow = Math.pow(10.0, SUFFIX_EXPONENTS[i]);
            if (!(mutableLimit >= pow)) continue;
            double roundScaled = (double)Math.round(mutableValue / pow * 10.0) / 10.0;
            return TextMutableUtils.formatWholeOrDecimal(roundScaled) + SUFFIX_DISPLAY[i];
        }
        return Long.toString(Math.round(mutableValue));
    }

    private TextMutableUtils() {
    }

    private static Text replaceNumberInText(Text literalAppend, String literalAppendText, boolean literalAppendFlag) {
        int[] literalAppendValues;
        ArrayList arrayList = new ArrayList();
        ArrayList arrayList2 = new ArrayList();
        literalAppend.visit((style, str) -> {
            arrayList.add(style);
            arrayList2.add(str);
            return Optional.empty();
        }, Style.EMPTY);
        StringBuilder stringBuilder = new StringBuilder();
        for (String builderText : (Iterable<String>)(Object)(arrayList2)) {
            stringBuilder.append(builderText);
        }
        int[] nArray = literalAppendValues = literalAppendFlag ? TextMutableUtils.findFirstDigitRange(stringBuilder.toString()) : TextMutableUtils.findLastNumberRange(stringBuilder.toString());
        if (literalAppendValues == null) {
            return literalAppend;
        }
        int literalAppendBound = literalAppendValues[0];
        int rocketsBuyBound = literalAppendValues[1];
        MutableText empty = Text.empty();
        int aggroPreemptBound = 0;
        boolean literalAppendFlag2 = false;
        for (int i = 0; i < arrayList2.size(); ++i) {
            int literalAppendValue;
            String literalAppendText3 = (String)arrayList2.get(i);
            Style style2 = (Style)arrayList.get(i);
            int literalAppendLimit = aggroPreemptBound + literalAppendText3.length();
            int min2 = Math.min(literalAppendLimit, literalAppendBound);
            if (min2 > aggroPreemptBound) {
                empty.append((Text)Text.literal((String)literalAppendText3.substring(0, min2 - aggroPreemptBound)).setStyle(style2));
            }
            if (!literalAppendFlag2 && literalAppendBound >= aggroPreemptBound && literalAppendBound < literalAppendLimit) {
                empty.append((Text)Text.literal((String)literalAppendText).setStyle(style2));
                literalAppendFlag2 = true;
            }
            if (literalAppendLimit > (literalAppendValue = Math.max(aggroPreemptBound, rocketsBuyBound))) {
                empty.append((Text)Text.literal((String)literalAppendText3.substring(literalAppendValue - aggroPreemptBound)).setStyle(style2));
            }
            aggroPreemptBound = literalAppendLimit;
        }
        if (!literalAppendFlag2) {
            empty.append((Text)Text.literal((String)literalAppendText));
        }
        return empty;
    }

    private static String formatWholeOrDecimal(double mutableValue) {
        return mutableValue == Math.floor(mutableValue) && !Double.isInfinite(mutableValue) ? Long.toString((long)mutableValue) : String.valueOf(mutableValue);
    }

    public static String formatFlooredLong(double mutableValue) {
        return Long.toString((long)Math.floor(mutableValue));
    }

    public static Text replaceFromFirstDigit(Text text, String mutableText) {
        return TextMutableUtils.replaceNumberInText(text, mutableText, true);
    }

    public static double parseAbbreviatedNumber(String doubleText) {
        if (doubleText == null) {
            return Double.NaN;
        }
        String replaceAll = doubleText.trim().toLowerCase(Locale.ROOT).replaceAll("[,\\s_]", "");
        while (!(replaceAll.isEmpty() || replaceAll.charAt(0) != '$' && replaceAll.charAt(0) != '\u20ac' && replaceAll.charAt(0) != '\u00a3')) {
            replaceAll = replaceAll.substring(1);
        }
        if (replaceAll.isEmpty()) {
            return Double.NaN;
        }
        for (int i = 0; i < SUFFIX_LOWER.length; ++i) {
            if (!replaceAll.endsWith(SUFFIX_LOWER[i]) || replaceAll.length() <= SUFFIX_LOWER[i].length()) continue;
            String substring = replaceAll.substring(0, replaceAll.length() - SUFFIX_LOWER[i].length());
            try {
                return Double.parseDouble(substring) * Math.pow(10.0, SUFFIX_EXPONENTS[i]);
            } catch (NumberFormatException e) {
                return Double.NaN;
            }
        }
        try {
            return Double.parseDouble(replaceAll);
        } catch (NumberFormatException e2) {
            return Double.NaN;
        }
    }

    public static int[] findLastNumberRange(String compileText) {
        int[] nArray;
        Matcher matcher = NUMBER_WITH_SUFFIX_PATTERN.matcher(compileText);
        int compileValue = -1;
        int compileValue2 = -1;
        while (matcher.find()) {
            compileValue = matcher.start();
            compileValue2 = matcher.end();
        }
        if (compileValue < 0) {
            nArray = null;
        } else {
            int[] nArray2 = new int[2];
            nArray2[0] = compileValue;
            nArray = nArray2;
            nArray2[1] = compileValue2;
        }
        return nArray;
    }

    public static Text replaceLastNumber(Text text, String mutableText) {
        return TextMutableUtils.replaceNumberInText(text, mutableText, false);
    }
}

