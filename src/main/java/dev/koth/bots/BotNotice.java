package dev.koth.bots;

import dev.koth.bots.BotSuite.Kind;
import java.util.Optional;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

/**
 * What the bots write in chat and the reason they show when they log you off, in KOTH's look. Only the look changes:
 * the bots still send the same messages and log off exactly when they did before.
 */
public final class BotNotice {
  private static final String BOTS = "dev.koth.engine.categories.bots.";
  private static final StackWalker WALKER = StackWalker.getInstance();
  private static final int BODY = 0xE4E1EC, MUTED = 0x8E8A98;

  private BotNotice() {}

  /** The bot whose code is running right now (somewhere up the call stack), or null. */
  private static Kind caller() {
    Optional<String> found = WALKER.walk(frames -> frames.map(StackWalker.StackFrame::getClassName)
        .filter(name -> name.startsWith(BOTS)).findFirst());
    if (found.isEmpty()) return null;
    String name = found.get().substring(BOTS.length());
    int inner = name.indexOf('$');
    if (inner >= 0) name = name.substring(0, inner);
    for (Kind kind : Kind.values()) if (kind.type.equals(name)) return kind;
    return null;
  }

  /** A bot's chat line: its KOTH badge, then the message. */
  public static Text chat(Text message) {
    if (message == null) return null;
    Kind kind = caller();
    if (kind == null) return dev.koth.donut.DonutNotice.chat(message);
    String text = clean(message.getString());
    if (text.isEmpty()) return message;
    boolean warning = message.getString().contains("§e") || message.getString().contains("§c");
    return badge(kind).append(Text.literal(text).setStyle(Style.EMPTY.withColor(warning ? mix(kind.color, 0xFFFFFF, 0.55F) : BODY)));
  }

  /** The reason a bot logs you off with, laid out for the disconnect screen. */
  public static Text logoff(Text reason) {
    if (reason == null) return null;
    Kind kind = caller();
    if (kind == null) return dev.koth.donut.DonutNotice.logoff(reason);
    String text = clean(reason.getString());
    MutableText out = Text.empty()
        .append(Text.literal("KOTH").setStyle(Style.EMPTY.withColor(kind.color).withBold(true)))
        .append(Text.literal("  ·  ").setStyle(Style.EMPTY.withColor(MUTED)))
        .append(Text.literal(kind.title).setStyle(Style.EMPTY.withColor(kind.color2).withBold(true)))
        .append(Text.literal("\n\n"));
    if (!text.isEmpty()) out.append(Text.literal(text).setStyle(Style.EMPTY.withColor(0xFFFFFF))).append(Text.literal("\n\n"));
    return out.append(Text.literal("Logged off by " + kind.title).setStyle(Style.EMPTY.withColor(MUTED)));
  }

  private static MutableText badge(Kind kind) {
    return Text.empty()
        .append(Text.literal("◆ ").setStyle(Style.EMPTY.withColor(kind.color2)))
        .append(Text.literal(kind.title).setStyle(Style.EMPTY.withColor(kind.color).withBold(true)))
        .append(Text.literal("  ").setStyle(Style.EMPTY));
  }

  /** The message without colour codes or the engine's "[Bot Name]" tag in front. */
  private static String clean(String raw) {
    String text = raw.replaceAll("§.", "").trim();
    if (text.startsWith("[")) {
      int end = text.indexOf(']');
      if (end > 0 && end < 40) text = text.substring(end + 1).trim();
    }
    if (text.startsWith("- ") || text.startsWith("— ")) text = text.substring(2).trim();
    return text;
  }

  private static int mix(int a, int b, float t) {
    int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
    int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
    int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
    return r << 16 | g << 8 | bl;
  }
}
