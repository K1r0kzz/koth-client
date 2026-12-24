package dev.koth.addon.fx;

/** KOTH colours are #RRGGBBAA. */
final class KothColors {
    static String hex(int argb) {
        return String.format("#%06X%02X", argb & 0xFFFFFF, argb >>> 24);
    }

    static Integer parse(String value) {
        String text = value.replace("#", "");
        try {
            long parsed = Long.parseLong(text, 16);
            return text.length() <= 6 ? (int)(0xFF000000L | parsed) : (int)((parsed & 0xFF) << 24 | parsed >>> 8);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
