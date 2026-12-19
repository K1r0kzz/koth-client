package dev.koth.bots;

import dev.koth.hud.pill.PillModules;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

/**
 * The utility bots of the module engine that KOTH shows (the PvP bots stay hidden). The bots run exactly as before;
 * KOTH only draws them: a card on the HUD and its own look in the world, in place of the engine's.
 */
public final class BotSuite {
  /** The bots KOTH shows, with their KOTH colours and icon (a tile of the menu's icon sheet). */
  public enum Kind {
    AREA_MINER("AutoAreaMiner", "Area Miner", 0xFFB547, 0xFF6A3D, 10),
    BUILDER("AutoBuilder", "Builder", 0x5EF2C6, 0x4AA8FF, 7),
    ELYTRA_FINDER("AutoElytraFinder", "Elytra Finder", 0xB78CFF, 0x6E8BFF, 8),
    ELYTRA_PILOT("AutoElytraPilot", "Elytra Pilot", 0x58D6FF, 0xA98BFF, 14),
    AUCTION_FLIPPER("AutoAuctionFlipper", "Auction Flipper", 0xFFD86B, 0x7CF29A, 2),
    VILLAGER_TRADE("VillagerTradeBot", "Villager Trade", 0x6CF08F, 0x37D2C8, 5),
    TPA_HERE("AutoTpaHere", "TPA Here", 0xFF7AC8, 0xA78BFF, 13),
    RTP_ALERT("RtpBaseAlert", "RTP Base Alert", 0xFF6B6B, 0xFFB15E, 3),
    SPAWNER_PROTECT("SpawnerProtect", "Spawner Protect", 0xFF4D6D, 0xC25BFF, 0);

    final String type;
    final String title;
    final int color, color2, icon;

    Kind(String type, String title, int color, int color2, int icon) {
      this.type = type;
      this.title = title;
      this.color = color;
      this.color2 = color2;
      this.icon = icon;
    }
  }

  private static final Map<String, Kind> BY_TYPE = new HashMap<>();
  static {
    for (Kind kind : Kind.values()) BY_TYPE.put(kind.type, kind);
  }

  private static final Map<Kind, Object> INSTANCES = new EnumMap<>(Kind.class);
  private static final Map<Kind, BotCards.Card> CARDS = new EnumMap<>(Kind.class);
  private static final long[] HUD_OK = new long[Kind.values().length];
  private static final long[] WORLD_OK = new long[Kind.values().length];
  private static boolean registered;
  private static long lastLookup;

  private BotSuite() {}

  /** A bot KOTH shows (and lets you switch on). */
  public static boolean allowed(Object module) {
    return module != null && module.getClass().getName().startsWith("dev.koth.engine.categories.bots.")
        && BY_TYPE.containsKey(module.getClass().getSimpleName());
  }

  /** Menu name of a bot: "SpawnerProtect" reads "Spawner Protect". */
  public static String menuName(String name) {
    return name == null ? null : name.replaceAll("([a-z])([A-Z])", "$1 $2").trim();
  }

  public static void register() {
    if (registered) return;
    registered = true;
    ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
    HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.of("kothclient", "bot_dock"),
        (graphics, tick) -> { if (!dev.koth.hud.KothCapture.publicPass()) BotCards.render(graphics, tick.getTickProgress(true)); });
    WorldRenderEvents.END_MAIN.register(BotWorld::render);
  }

  /** The engine's instance of a bot, or null. */
  static Object instance(Kind kind) {
    if (INSTANCES.size() < Kind.values().length && System.currentTimeMillis() - lastLookup > 2000L) {
      lastLookup = System.currentTimeMillis();
      try {
        Class<?> registry = Class.forName("dev.koth.engine.core.ModuleRegistry");
        for (Object module : (List<?>) registry.getMethod("getModules").invoke(null)) {
          Kind found = allowed(module) ? BY_TYPE.get(module.getClass().getSimpleName()) : null;
          if (found != null) INSTANCES.put(found, module);
        }
      } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        // No module engine: no bots.
      }
    }
    return INSTANCES.get(kind);
  }

  static boolean enabled(Object module) {
    return Peek.call(module, "isEnabled") instanceof Boolean on && on;
  }

  /** The cards of the bots that are on, in a fixed order. */
  static List<BotCards.Card> cards() {
    List<BotCards.Card> list = new ArrayList<>();
    for (Kind kind : Kind.values()) {
      BotCards.Card card = CARDS.get(kind);
      if (card != null) list.add(card);
    }
    return list;
  }

  /** The same bots as rows of the pill HUD's Bots card. */
  public static List<PillModules.Row> rows() {
    List<PillModules.Row> rows = new ArrayList<>();
    for (BotCards.Card card : cards()) {
      var stats = new java.util.StringJoiner("  ·  ");
      for (BotCards.Stat stat : card.stats()) stats.add(stat.label() + " " + stat.value());
      rows.add(new PillModules.Row(card.kind().title, card.state(), card.tone(), card.activity() == null ? "" : card.activity(),
          card.progressText() == null ? "" : card.progressText(), stats.toString(), card.progress()));
    }
    return rows;
  }

  private static void tick() {
    MinecraftClient client = MinecraftClient.getInstance();
    long now = System.nanoTime();
    for (Kind kind : Kind.values()) {
      Object module = instance(kind);
      if (module == null || client.world == null || !enabled(module)) {
        CARDS.remove(kind);
        continue;
      }
      BotCards.Card card;
      try {
        card = BotCards.read(kind, module);
      } catch (RuntimeException error) {
        card = null;
      }
      if (card == null) CARDS.remove(kind);
      else {
        CARDS.put(kind, card);
        HUD_OK[kind.ordinal()] = now;
      }
    }
  }

  // ---- what KOTH draws in place of the engine (only while KOTH's own drawing works) -----------

  static void worldDrawn(Kind kind) {
    WORLD_OK[kind.ordinal()] = System.nanoTime();
  }

  private static boolean fresh(long[] stamps, Kind kind) {
    long at = stamps[kind.ordinal()];
    return at != 0 && System.nanoTime() - at < 1_500_000_000L;
  }

  /** KOTH draws this bot's HUD card: the engine's card is skipped. */
  public static boolean coversHud(String type) {
    Kind kind = BY_TYPE.get(type);
    return kind != null && fresh(HUD_OK, kind);
  }

  /** KOTH draws this bot in the world: the engine's world drawing is skipped. */
  public static boolean coversWorld(String type) {
    Kind kind = BY_TYPE.get(type);
    return kind != null && fresh(WORLD_OK, kind);
  }

  /** The Builder's hologram colours, in KOTH's look (the opacities you set stay as they are). */
  public static Object restyleBuild(Object settings) {
    return BotWorld.restyleBuild(settings);
  }
}
