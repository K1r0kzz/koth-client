package dev.koth.donut;

import java.util.Map;
import java.util.Optional;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

/**
 * What the DonutSMP modules write in chat (and the reason they log you off with), in KOTH's look: a badge in the
 * module's own colours, then the message. Only the look changes. FakePay and FakeStats are left exactly as they are.
 */
public final class DonutNotice {
    private static final String DONUT = "dev.koth.engine.categories.donutsmp.";
    private static final StackWalker WALKER = StackWalker.getInstance();
    private static final int BODY = 0xE4E1EC, MUTED = 0x8E8A98;

    private record Look(String title, int color, int color2) {}

    private static final Map<String, Look> LOOKS = Map.ofEntries(
        Map.entry("Bloodhound", new Look("Stalker", 0xFF5A6E, 0xFFB15E)),
        Map.entry("NetheriteFinder", new Look("Netherite Finder", 0xFFB078, 0xB27CFF)),
        Map.entry("WanderingTraderFinder", new Look("Trader Finder", 0x5EC8FF, 0x6CF08F)),
        Map.entry("SeedAnalyzer", new Look("Seed Analyzer", 0x7CF29A, 0x58D6FF)),
        Map.entry("AutoSell", new Look("Auto Sell", 0xFFD86B, 0x7CF29A)),
        Map.entry("AutoSellChest", new Look("Auto Sell Chest", 0xFFC94A, 0xFF8A5B)),
        Map.entry("SpecialItemBuyer", new Look("Special Item Buyer", 0xFFD86B, 0xC28BFF)),
        Map.entry("BoneDropper", new Look("Bone Dropper", 0xEDE6D6, 0x9AA4B8)),
        Map.entry("AutoMine", new Look("Auto Mine", 0xFFB547, 0xFF6A3D)),
        Map.entry("GamblingRigger", new Look("Gambling Rigger", 0xFF5EA8, 0xFFD86B)),
        Map.entry("AntiVanish", new Look("Anti Vanish", 0x58D6FF, 0xA98BFF)),
        Map.entry("StaffList", new Look("Staff List", 0x6E8BFF, 0x58D6FF)),
        Map.entry("SilentHome", new Look("Silent Home", 0x5EF2C6, 0x4AA8FF)),
        Map.entry("Relog", new Look("Relog Method", 0xFF7AC8, 0xA78BFF)));

    private DonutNotice() {}

    /** The DonutSMP module whose code is running right now (somewhere up the call stack), or null. */
    private static Look caller() {
        Optional<String> found = WALKER.walk(frames -> frames.map(StackWalker.StackFrame::getClassName)
            .filter(name -> name.startsWith(DONUT)).findFirst());
        if (found.isEmpty()) return null;
        String name = found.get().substring(DONUT.length());
        int inner = name.indexOf('$');
        if (inner >= 0) name = name.substring(0, inner);
        return LOOKS.get(name);
    }

    public static Text chat(Text message) {
        if (message == null) return null;
        Look look = caller();
        if (look == null) return message;
        String raw = message.getString();
        String text = clean(raw);
        if (text.isEmpty()) return message;
        boolean warning = raw.contains("§e") || raw.contains("§c") || raw.contains("§4") || raw.contains("§6");
        return badge(look).append(Text.literal(text).setStyle(Style.EMPTY.withColor(warning ? mix(look.color, 0xFFFFFF, 0.55F) : BODY)));
    }

    public static Text logoff(Text reason) {
        if (reason == null) return null;
        Look look = caller();
        if (look == null) return reason;
        String text = clean(reason.getString());
        MutableText out = Text.empty()
            .append(Text.literal("KOTH").setStyle(Style.EMPTY.withColor(look.color).withBold(true)))
            .append(Text.literal("  ·  ").setStyle(Style.EMPTY.withColor(MUTED)))
            .append(Text.literal(look.title).setStyle(Style.EMPTY.withColor(look.color2).withBold(true)))
            .append(Text.literal("\n\n"));
        if (!text.isEmpty()) out.append(Text.literal(text).setStyle(Style.EMPTY.withColor(0xFFFFFF))).append(Text.literal("\n\n"));
        return out.append(Text.literal("Logged off by " + look.title).setStyle(Style.EMPTY.withColor(MUTED)));
    }

    private static MutableText badge(Look look) {
        return Text.empty()
            .append(Text.literal("◆ ").setStyle(Style.EMPTY.withColor(look.color2)))
            .append(Text.literal(look.title).setStyle(Style.EMPTY.withColor(look.color).withBold(true)))
            .append(Text.literal("  "));
    }

    /** The message without colour codes or the engine's "[Module]" tag in front. */
    private static String clean(String raw) {
        String text = raw.replaceAll("§.", "").replace("Bloodhound", "Stalker").trim();
        if (text.startsWith("[")) {
            int end = text.indexOf(']');
            if (end > 0 && end < 40) text = text.substring(end + 1).trim();
        }
        if (text.startsWith("- ") || text.startsWith("— ") || text.startsWith("» ")) text = text.substring(2).trim();
        return text;
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | bl;
    }
}
