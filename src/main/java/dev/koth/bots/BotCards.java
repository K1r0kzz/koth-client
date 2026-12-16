package dev.koth.bots;

import dev.koth.bots.BotSuite.Kind;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.item.Item;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * The bot dock: one glass card per running bot on the left of the screen, with its icon in a glowing orb, its state
 * in a breathing pill, what it is doing, a progress bar with a moving shine and its numbers in small chips. Cards
 * slide in and out. The Elytra Pilot also gets a destination pin (or an edge arrow when it is off screen).
 */
final class BotCards {
  private static final Identifier ICONS = Identifier.of("kothclient", "textures/gui/module-icons.png");
  private static final int TILE = 48;
  private static final int WIDTH = 188;

  static final int WORKING = 0, WAITING = 1, DONE = 2, ALERT = 3;

  record Stat(String label, String value) {}

  record Card(Kind kind, String state, String activity, int tone, float progress, String progressText, List<Stat> stats,
              Vec3d marker, String markerText) {}

  private static final Map<Kind, float[]> MOTION = new EnumMap<>(Kind.class);
  private static final Map<Kind, Card> LAST = new EnumMap<>(Kind.class);
  private static KothTypography type;
  private static KothPaint paint;
  private static long lastFrame;
  private static double clock;

  private BotCards() {}

  // ---- reading each bot ------------------------------------------------------------------------

  static Card read(Kind kind, Object bot) {
    return switch (kind) {
      case AREA_MINER -> miner(bot);
      case BUILDER -> builder(bot);
      case ELYTRA_FINDER -> finder(bot);
      case ELYTRA_PILOT -> pilot(bot);
      case AUCTION_FLIPPER -> auction(bot);
      case VILLAGER_TRADE -> villager(bot);
      case TPA_HERE -> tpa(bot);
      case RTP_ALERT -> rtp(bot);
      case SPAWNER_PROTECT -> spawner(bot);
    };
  }

  private static Card miner(Object bot) {
    List<Stat> stats = new ArrayList<>();
    if (!Peek.flag(bot, "areaDefined")) {
      stats.add(new Stat("Corners", "Not set"));
      return new Card(Kind.AREA_MINER, "Setup", "Set both corners to start mining", WAITING, -1, null, stats, null, null);
    }
    int minX = Peek.integer(bot, "areaMinX", 0), maxX = Peek.integer(bot, "areaMaxX", 0);
    int minY = Peek.integer(bot, "areaMinY", 0), maxY = Peek.integer(bot, "areaMaxY", 0);
    int minZ = Peek.integer(bot, "areaMinZ", 0), maxZ = Peek.integer(bot, "areaMaxZ", 0);
    int layer = Peek.integer(bot, "focusLayerY", Integer.MIN_VALUE);
    boolean mining = Peek.flag(bot, "wasMining");
    float progress = -1;
    if (layer >= minY && layer <= maxY && maxY >= minY) progress = (maxY - layer) / (float) (maxY - minY + 1);
    stats.add(new Stat("Layer", layer == Integer.MIN_VALUE ? "-" : "Y " + layer));
    stats.add(new Stat("Area", (maxX - minX + 1) + "×" + (maxY - minY + 1) + "×" + (maxZ - minZ + 1)));
    if (Peek.flag(bot, "blockSetMode")) stats.add(new Stat("Mode", "Block set"));
    return new Card(Kind.AREA_MINER, mining ? "Mining" : "Ready", mining ? "Clearing the area layer by layer" : "Walking to the next layer",
        mining ? WORKING : WAITING, progress, progress < 0 ? null : percent(progress), stats, null, null);
  }

  private static Card builder(Object bot) {
    List<Stat> stats = new ArrayList<>();
    Object schematic = Peek.call(Peek.get(bot, "schematicBuilder"), "getLoadedSchematic");
    String name = Peek.text(schematic, "orElse");
    if (name != null) {
      name = name.replace('\\', '/');
      name = name.substring(name.lastIndexOf('/') + 1).replaceAll("(?i)\\.litematic$", "");
      stats.add(new Stat("Schematic", name));
    }
    int a = Peek.integer(schematic, "orElse2BuilderElse", 0), b = Peek.integer(schematic, "orElse3BuilderElse", 0), c = Peek.integer(schematic, "orElse4BuilderElse", 0);
    if (a > 0 && b > 0 && c > 0) stats.add(new Stat("Size", a + "×" + b + "×" + c));
    String state = Peek.pretty(Peek.get(bot, "state"));
    if (schematic == null) return new Card(Kind.BUILDER, "Setup", "Pick a schematic to build", WAITING, -1, null, stats, null, null);
    return new Card(Kind.BUILDER, state == null ? "Building" : state, "Placing the schematic block by block", tone(state), -1, null, stats, null, null);
  }

  private static Card finder(Object bot) {
    Object status = Peek.get(bot, "elytraStatus");
    List<Stat> stats = new ArrayList<>();
    String state = Peek.pretty(Peek.get(bot, "currentState"));
    String activity = status == null ? null : (String) Peek.part(status, "activity");
    float progress = -1;
    String progressText = null;
    if (status != null) {
      stats.add(new Stat("Found", String.valueOf(number(Peek.part(status, "found")))));
      stats.add(new Stat("Checked", String.valueOf(number(Peek.part(status, "checked")))));
      stats.add(new Stat("Rockets", String.valueOf(number(Peek.part(status, "rockets")))));
      int durability = number(Peek.part(status, "durability")), max = number(Peek.part(status, "durabilityMax"));
      if (max > 0) {
        progress = MathHelper.clamp(durability / (float) max, 0, 1);
        progressText = "Elytra " + percent(progress);
      }
    }
    return new Card(Kind.ELYTRA_FINDER, state == null ? "Searching" : state, activity == null ? "Looking for End Cities" : activity,
        tone(state), progress, progressText, stats, target(bot), "Target");
  }

  private static Vec3d target(Object bot) {
    for (String name : new String[] {"landingSpot", "cityTargetVec", "nearestShipBlockCenter", "fallbackTargetPos"}) {
      if (Peek.get(bot, name) instanceof Vec3d vec) return vec;
    }
    return null;
  }

  private static Card pilot(Object bot) {
    Object status = Peek.get(bot, "pilotStatus");
    Object scene = Peek.get(bot, "scene");
    List<Stat> stats = new ArrayList<>();
    String state = Peek.pretty(Peek.get(bot, "flightState"));
    String activity = status == null ? null : (String) Peek.part(status, "activity");
    float progress = -1;
    String progressText = null;
    if (status != null) {
      double remaining = decimal(Peek.part(status, "remaining")), total = decimal(Peek.part(status, "total"));
      long eta = (long) decimal(Peek.part(status, "etaSeconds"));
      if (total > 1) {
        progress = (float) MathHelper.clamp(1 - remaining / total, 0, 1);
        progressText = eta > 0 ? "ETA " + time(eta) : percent(progress);
      }
      stats.add(new Stat("Left", distance(remaining)));
      stats.add(new Stat("Speed", Math.round(decimal(Peek.part(status, "speedBps"))) + " b/s"));
      stats.add(new Stat("Rockets", String.valueOf(number(Peek.part(status, "rockets")))));
    }
    Vec3d marker = null;
    String markerText = null;
    if (scene != null && Peek.flag(scene, "destinationActive")) {
      marker = new Vec3d(Peek.decimal(scene, "destinationX", 0), Peek.decimal(scene, "destinationY", 0), Peek.decimal(scene, "destinationZ", 0));
      String label = Peek.text(scene, "destinationLabel");
      markerText = label == null || label.isBlank() ? "Destination" : label;
    }
    return new Card(Kind.ELYTRA_PILOT, state == null ? "Flying" : state, activity == null ? "Flying to the destination" : activity,
        tone(state), progress, progressText, stats, marker, markerText);
  }

  private static Card auction(Object bot) {
    String state = Peek.pretty(Peek.get(bot, "flipState"));
    List<Stat> stats = new ArrayList<>();
    stats.add(new Stat("Flips", String.valueOf(Peek.integer(bot, "flipsThisSweep", 0))));
    stats.add(new Stat("Spent", compact(Peek.whole(bot, "totalSpent", 0))));
    stats.add(new Stat("Listed", compact(Peek.whole(bot, "listedRevenueTotal", 0))));
    String activity = "Scanning the auction house";
    if (Peek.get(bot, "targetFlipItem") instanceof Item item) activity = "Flipping " + item.getName().getString();
    float progress = -1;
    if (Peek.get(bot, "sweepItems") instanceof Collection<?> items && !items.isEmpty())
      progress = MathHelper.clamp(Peek.integer(bot, "sweepIndex", 0) / (float) items.size(), 0, 1);
    return new Card(Kind.AUCTION_FLIPPER, state == null ? "Running" : state, activity, tone(state), progress,
        progress < 0 ? null : "Sweep " + percent(progress), stats, null, null);
  }

  private static Card villager(Object bot) {
    String state = Peek.pretty(Peek.get(bot, "botState"));
    List<Stat> stats = new ArrayList<>();
    if (Peek.get(bot, "tradeTargets") instanceof Collection<?> targets) stats.add(new Stat("Trades", String.valueOf(targets.size())));
    if (Peek.get(bot, "markedStorages") instanceof Collection<?> storages) stats.add(new Stat("Storage", String.valueOf(storages.size())));
    stats.add(new Stat("Moved", String.valueOf(Peek.integer(bot, "movedItemCount", 0))));
    boolean trading = Peek.flag(bot, "tradeSessionActive");
    return new Card(Kind.VILLAGER_TRADE, state == null ? "Running" : state, trading ? "Trading with a villager" : "Managing trades and storage",
        tone(state), -1, null, stats, null, null);
  }

  private static Card tpa(Object bot) {
    Object snapshot = Peek.get(bot, "menuSnapshot");
    Object flow = Peek.get(bot, "tpaFlow");
    List<Stat> stats = new ArrayList<>();
    String state = snapshot == null ? null : (String) Peek.part(snapshot, "state");
    String target = snapshot == null ? null : (String) Peek.part(snapshot, "target");
    String hint = snapshot == null ? null : (String) Peek.part(snapshot, "hint");
    if (target == null || target.isBlank()) target = Peek.text(bot, "lastTpaTarget");
    stats.add(new Stat("Target", target == null || target.isBlank() ? "-" : target));
    stats.add(new Stat("Home", String.valueOf(Peek.integer(flow, "homeCount", 0))));
    stats.add(new Stat("Deaths", String.valueOf(Peek.integer(flow, "diedOnceCount", 0))));
    String shown = state == null || state.isBlank() ? "Waiting" : Peek.pretty(state);
    return new Card(Kind.TPA_HERE, shown, hint == null || hint.isBlank() ? "Sending /tpahere requests" : hint, tone(state), -1, null, stats, null, null);
  }

  private static Card rtp(Object bot) {
    boolean paused = Peek.flag(bot, "paused"), arriving = Peek.flag(bot, "awaitingRtpArrival");
    List<Stat> stats = new ArrayList<>();
    stats.add(new Stat("RTPs", String.valueOf(Peek.integer(bot, "rtpCount", 0))));
    stats.add(new Stat("Chunk", Peek.integer(bot, "lastChunkX", 0) + ", " + Peek.integer(bot, "lastChunkZ", 0)));
    float progress = -1;
    String progressText = null;
    long next = Peek.whole(bot, "nextRtpAtMs", 0), now = System.currentTimeMillis();
    double delay = Peek.setting(bot, "rtpDelaySetting", 0) * 1000;
    if (!paused && !arriving && next > now && delay > 0) {
      progress = (float) MathHelper.clamp(1 - (next - now) / delay, 0, 1);
      progressText = "Next in " + Math.max(0, (next - now + 999) / 1000) + "s";
    }
    String state = paused ? "Paused" : arriving ? "Teleporting" : "Scanning";
    String activity = paused ? "Base signs found: check them" : arriving ? "Waiting for the teleport" : "Checking the area for bases";
    return new Card(Kind.RTP_ALERT, state, activity, paused ? ALERT : arriving ? WAITING : WORKING, progress, progressText, stats, null, null);
  }

  private static Card spawner(Object bot) {
    String state = Peek.pretty(Peek.get(bot, "phase"));
    List<Stat> stats = new ArrayList<>();
    stats.add(new Stat("Collected", String.valueOf(Peek.integer(bot, "collected", 0))));
    stats.add(new Stat("Broken", String.valueOf(Peek.integer(bot, "brokenBlockCount", 0))));
    stats.add(new Stat("Range", Math.round(Peek.setting(bot, "detectRange", 0)) + " m"));
    Vec3d marker = Peek.get(bot, "targetSpawnerPos") instanceof BlockPos pos ? Vec3d.ofCenter(pos) : null;
    String activity = marker != null ? "Mining your spawners" : "Watching for players";
    return new Card(Kind.SPAWNER_PROTECT, state == null ? "Watching" : state, activity, marker != null ? ALERT : tone(state), -1, null, stats, null, null);
  }

  /** A colour mood from the bot's state name. */
  static int tone(String state) {
    if (state == null) return WORKING;
    String s = state.toUpperCase(Locale.ROOT);
    if (s.matches(".*(FAIL|ERROR|PANIC|DANGER|ALERT|FLEE|ABANDON|DEATH|DIED).*")) return ALERT;
    if (s.matches(".*(DONE|ARRIVED|FINISH|COMPLETE|SUCCESS|STOPPED).*")) return DONE;
    if (s.matches(".*(WAIT|PAUSE|IDLE|COOLDOWN|SERVICE|REST|HEAL|EAT|PREPARE|SETUP).*")) return WAITING;
    return WORKING;
  }

  // ---- drawing ---------------------------------------------------------------------------------

  static void render(DrawContext g, float tickDelta) {
    MinecraftClient client = MinecraftClient.getInstance();
    long now = System.nanoTime();
    float dt = lastFrame == 0 ? 0.016F : Math.min(0.1F, (now - lastFrame) / 1.0E9F);
    lastFrame = now;
    clock += dt;
    if (client.world == null || client.options.hudHidden) return;
    if (client.currentScreen != null && !(client.currentScreen instanceof ChatScreen)) return;
    // In the pill style the bots are a HUD card (PillModules); only the pins in the world are drawn here.
    boolean pinsOnly = dev.koth.hud.pill.PillHud.enabled();
    if (type == null) {
      type = new KothTypography(client.getTextureManager(), 3);
      paint = new KothPaint(client.getTextureManager(), 2);
    }
    paint.beginFrame();
    float t = (float) clock;

    List<Card> live = BotSuite.cards();
    for (Card card : live) LAST.put(card.kind(), card);
    int x = 10, y = (int) (g.getScaledWindowHeight() * 0.30);
    for (Kind kind : Kind.values()) {
      Card card = LAST.get(kind);
      if (card == null) continue;
      boolean on = live.stream().anyMatch(c -> c.kind() == kind);
      float[] m = MOTION.computeIfAbsent(kind, k -> new float[] {0, -1});
      m[0] = approach(m[0], on ? 1 : 0, dt * (on ? 4.5F : 6F));
      if (m[0] <= 0.003F && !on) {
        LAST.remove(kind);
        MOTION.remove(kind);
        continue;
      }
      int height = height(card);
      if (m[1] < 0) m[1] = y;
      m[1] += (y - m[1]) * Math.min(1, dt * 10);
      float appear = ease(m[0]);
      int slide = Math.round((1 - appear) * -26);
      if (!pinsOnly) drawCard(g, card, x + slide, Math.round(m[1]), height, appear, t);
      y += Math.round((height + 6) * appear);
      if (card.marker() != null && on) marker(g, card, tickDelta, appear, t);
    }
  }

  private static int height(Card card) {
    int h = 36;
    if (card.progress() >= 0) h += 14;
    if (!card.stats().isEmpty()) h += 26;
    return h + 6;
  }

  private static void drawCard(DrawContext g, Card card, int x, int y, int h, float appear, float t) {
    int op = Math.round(255 * appear);
    if (op <= 2) return;
    Kind kind = card.kind();
    int c1 = kind.color, c2 = kind.color2;
    int tone = toneColor(card.tone(), c1);
    float breathe = 0.5F + 0.5F * MathHelper.sin(t * 2.4F);

    // Aura and body.
    paint.softGlow(g, x + 20, y + 20, 90, c1, Math.round(op * (0.16F + 0.08F * breathe)));
    paint.softGlow(g, x + WIDTH - 10, y + h - 8, 70, c2, Math.round(op * 0.08F));
    paint.glassCard(g, x, y, WIDTH, h, 11, 0xD60F121A, 0xC60F121A, withAlpha(c1, 0x70), op);
    // Lit left edge, colour flowing from c1 into c2.
    for (int i = 0; i < h - 20; i += 2) {
      float q = i / (float) Math.max(1, h - 20);
      float flow = 0.55F + 0.45F * MathHelper.sin(t * 2.2F - q * 6);
      g.fill(x + 1, y + 10 + i, x + 3, y + 12 + i, argb(mix(c1, c2, q), op * flow / 255F * 0.95F));
    }

    // Icon orb.
    int ox = x + 21, oy = y + 19;
    paint.softGlow(g, ox, oy, 40, c1, Math.round(op * (0.45F + 0.25F * breathe)));
    if (card.tone() == WORKING) {
      float wave = frac(t * 0.6F);
      paint.softRing(g, ox, oy, Math.round(22 + wave * 22), c1, Math.round(op * 0.55F * (1 - wave)));
    }
    paint.fadingPanel(g, ox - 12, oy - 12, 24, 24, 12, argb(mix(c1, 0x05060A, 0.72F), 0.95F), argb(mix(c1, 0xFFFFFF, 0.25F), 0.85F), op);
    paint.fadingPanel(g, ox - 9, oy - 11, 18, 7, 4, 0x22FFFFFF, 0, op);
    g.drawTexture(RenderPipelines.GUI_TEXTURED, ICONS, ox - 8, oy - 8, (kind.icon % 4) * TILE, (kind.icon / 4) * TILE, 16, 16,
        TILE, TILE, TILE * 4, TILE * 5, argb(mix(c1, 0xFFFFFF, 0.55F), op / 255F));

    // Title, state pill, activity.
    int tx = x + 40;
    String pill = type.fit(card.state(), 74, 8, true);
    int pw = type.width(pill, 8, true) + 17, px = x + WIDTH - 9 - pw, py = y + 8;
    type.draw(g, type.fit(kind.title, px - tx - 6, 10, true), tx, y + 9, 10, argb(0xF2F4FA, op / 255F), true);
    paint.fadingPanel(g, px, py, pw, 13, 6, argb(tone, 0.16F), argb(tone, 0.55F), op);
    paint.softGlow(g, px + 7, py + 6, 12, tone, Math.round(op * (0.5F + 0.5F * breathe)));
    paint.fadingPanel(g, px + 5, py + 4, 5, 5, 2, argb(mix(tone, 0xFFFFFF, 0.35F), 1), 0, Math.round(op * (0.65F + 0.35F * breathe)));
    type.draw(g, pill, px + 13, py + 2, 8, argb(mix(tone, 0xFFFFFF, 0.55F), op / 255F), true);
    if (card.activity() != null)
      type.draw(g, type.fit(card.activity(), WIDTH - 50, 8, false), tx, y + 23, 8, argb(0xA9B0C2, op / 255F), false);

    int cy = y + 38;
    if (card.progress() >= 0) {
      progress(g, x + 10, cy + 2, WIDTH - 20, card.progress(), c1, c2, op, t);
      if (card.progressText() != null) {
        String label = card.progressText();
        type.draw(g, label, x + WIDTH - 10 - type.width(label, 7, true), cy - 7, 7, argb(mix(c1, 0xFFFFFF, 0.5F), op / 255F * 0.9F), true);
      }
      cy += 14;
    }
    if (!card.stats().isEmpty()) chips(g, card.stats(), x + 10, cy, WIDTH - 20, c1, op);
  }

  private static void progress(DrawContext g, int x, int y, int w, float value, int c1, int c2, int op, float t) {
    paint.fadingPanel(g, x, y, w, 5, 2, 0x26FFFFFF, 0, op);
    int fill = Math.round(w * MathHelper.clamp(value, 0, 1));
    if (fill <= 0) return;
    for (int i = 0; i < fill; i += 2) {
      float q = i / (float) w;
      g.fill(x + i, y + 1, x + Math.min(fill, i + 2), y + 4, argb(mix(c1, c2, q), op / 255F));
    }
    // Shine running along the filled part, and a bright head.
    float run = frac(t * 0.45F);
    int sx = x + Math.round(run * fill);
    paint.softGlow(g, sx, y + 2, 16, 0xFFFFFF, Math.round(op * 0.35F * MathHelper.sin(run * MathHelper.PI)));
    paint.softGlow(g, x + fill, y + 2, 18, mix(c1, c2, fill / (float) w), Math.round(op * 0.8F));
    paint.fadingPanel(g, x + fill - 2, y, 3, 5, 1, argb(0xFFFFFF, 0.9F), 0, op);
  }

  private static void chips(DrawContext g, List<Stat> stats, int x, int y, int w, int c1, int op) {
    int n = Math.min(3, stats.size()), gap = 5;
    int cw = (w - gap * (n - 1)) / n;
    for (int i = 0; i < n; i++) {
      Stat stat = stats.get(i);
      int cx = x + i * (cw + gap);
      paint.fadingPanel(g, cx, y, cw, 22, 6, 0x16FFFFFF, argb(c1, 0.14F), op);
      type.draw(g, type.fit(stat.label().toUpperCase(Locale.ROOT), cw - 10, 6, true), cx + 6, y + 3, 6, argb(mix(c1, 0x9AA3B8, 0.55F), op / 255F), true);
      type.draw(g, type.fit(stat.value(), cw - 10, 9, true), cx + 6, y + 11, 9, argb(0xEEF1F8, op / 255F), true);
    }
  }

  /** The Pilot's destination on screen: a glowing pin, or an arrow on the screen edge when it is out of view. */
  private static void marker(DrawContext g, Card card, float tickDelta, float appear, float t) {
    MinecraftClient client = MinecraftClient.getInstance();
    if (client.player == null) return;
    Kind kind = card.kind();
    Vec3d point = card.marker();
    double dist = Math.sqrt(sq(point.x - client.player.getX()) + sq(point.z - client.player.getZ()));
    String text = card.markerText() + "  ·  " + distance(dist);
    int sw = g.getScaledWindowWidth(), sh = g.getScaledWindowHeight();
    Vec3d screen = dev.koth.combat.Render3D.toScreen(point, tickDelta);
    int op = Math.round(255 * appear);
    float breathe = 0.5F + 0.5F * MathHelper.sin(t * 3);
    boolean inside = screen != null && screen.x > 24 && screen.x < sw - 24 && screen.y > 24 && screen.y < sh - 24;
    if (inside) {
      int px = (int) Math.round(screen.x), py = (int) Math.round(screen.y);
      paint.softGlow(g, px, py, 46, kind.color, Math.round(op * (0.45F + 0.3F * breathe)));
      float wave = frac(t * 0.7F);
      paint.softRing(g, px, py, Math.round(10 + wave * 30), kind.color2, Math.round(op * 0.7F * (1 - wave)));
      paint.fadingPanel(g, px - 4, py - 4, 8, 8, 4, argb(mix(kind.color, 0xFFFFFF, 0.5F), 1), argb(kind.color, 0.9F), op);
      int w = type.width(text, 8, true) + 16;
      paint.fadingPanel(g, px - w / 2, py - 24, w, 14, 7, 0xC00D0F14, argb(kind.color, 0.5F), op);
      type.draw(g, text, px - w / 2 + 8, py - 21, 8, argb(0xEEF1F8, op / 255F), true);
      return;
    }
    // Off screen: an arrow on the edge pointing the way.
    double cx = sw / 2.0, cy = sh / 2.0;
    double dx, dy;
    if (screen != null) {
      dx = screen.x - cx;
      dy = screen.y - cy;
    } else {
      float yaw = client.player.getYaw() * MathHelper.RADIANS_PER_DEGREE;
      double wx = point.x - client.player.getX(), wz = point.z - client.player.getZ();
      double side = wx * -Math.cos(yaw) + wz * -Math.sin(yaw);
      dx = -side;
      dy = sh;
    }
    double len = Math.max(1.0E-4, Math.hypot(dx, dy));
    dx /= len;
    dy /= len;
    double reach = Math.min((sw / 2.0 - 34) / Math.max(1.0E-4, Math.abs(dx)), (sh / 2.0 - 34) / Math.max(1.0E-4, Math.abs(dy)));
    int ax = (int) Math.round(cx + dx * reach), ay = (int) Math.round(cy + dy * reach);
    paint.softGlow(g, ax, ay, 40, kind.color, Math.round(op * (0.4F + 0.3F * breathe)));
    for (int i = 0; i < 3; i++) {
      double back = 4 + i * 5 - frac(t * 1.4F) * 5;
      int bx = (int) Math.round(ax - dx * back), by = (int) Math.round(ay - dy * back);
      paint.fadingPanel(g, bx - 2, by - 2, 5, 5, 2, argb(mix(kind.color, kind.color2, i / 2F), 1), 0, Math.round(op * (1 - i * 0.28F)));
    }
    int w = type.width(text, 7, true) + 12;
    int lx = MathHelper.clamp(ax - w / 2, 4, sw - w - 4), ly = MathHelper.clamp(ay + (dy > 0 ? -22 : 10), 4, sh - 16);
    paint.fadingPanel(g, lx, ly, w, 12, 6, 0xC00D0F14, argb(kind.color, 0.45F), op);
    type.draw(g, text, lx + 6, ly + 2, 7, argb(0xEEF1F8, op / 255F), true);
  }

  // ---- helpers -----------------------------------------------------------------------------------

  private static int toneColor(int tone, int accent) {
    return switch (tone) {
      case WAITING -> 0xFFC15E;
      case DONE -> 0x6EF0A0;
      case ALERT -> 0xFF5A6E;
      default -> accent;
    };
  }

  static String percent(float value) {
    return Math.round(value * 100) + "%";
  }

  static String distance(double blocks) {
    return blocks >= 1000 ? String.format(Locale.ROOT, "%.1f km", blocks / 1000) : Math.round(blocks) + " m";
  }

  static String time(long seconds) {
    if (seconds >= 3600) return seconds / 3600 + "h " + String.format(Locale.ROOT, "%02dm", seconds % 3600 / 60);
    return seconds / 60 + ":" + String.format(Locale.ROOT, "%02d", seconds % 60);
  }

  static String compact(long value) {
    long abs = Math.abs(value);
    if (abs >= 1_000_000_000L) return String.format(Locale.ROOT, "%.1fB", value / 1.0E9);
    if (abs >= 1_000_000L) return String.format(Locale.ROOT, "%.1fM", value / 1.0E6);
    if (abs >= 1_000L) return String.format(Locale.ROOT, "%.1fk", value / 1.0E3);
    return String.valueOf(value);
  }

  private static int number(Object value) {
    return value instanceof Number n ? n.intValue() : 0;
  }

  private static double decimal(Object value) {
    return value instanceof Number n ? n.doubleValue() : 0;
  }

  private static float approach(float value, float target, float step) {
    return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
  }

  private static float ease(float q) {
    q = MathHelper.clamp(q, 0, 1);
    return 1 - (1 - q) * (1 - q) * (1 - q);
  }

  private static float frac(float v) {
    return v - (float) Math.floor(v);
  }

  private static double sq(double v) {
    return v * v;
  }

  static int argb(int rgb, float alpha) {
    return (Math.round(255 * MathHelper.clamp(alpha, 0, 1)) << 24) | (rgb & 0xFFFFFF);
  }

  private static int withAlpha(int rgb, int alpha) {
    return (MathHelper.clamp(alpha, 0, 255) << 24) | (rgb & 0xFFFFFF);
  }

  static int mix(int a, int b, float t) {
    t = MathHelper.clamp(t, 0, 1);
    int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
    int br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
    return Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
  }
}
