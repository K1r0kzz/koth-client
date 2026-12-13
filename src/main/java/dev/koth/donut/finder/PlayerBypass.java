package dev.koth.donut.finder;

import dev.koth.combat.PortModule;
import dev.koth.donut.SusFlagRenderer;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Player Bypass: remembers a fingerprint of every chunk you load (Y -16 to 127) and, when the chunk is sent again,
 * compares it. Changes that only happen while a chunk ticks (kelp and crops growing, grass spreading, leaves decaying,
 * fire, snow, vines) mean a player kept it loaded. Hits close together become a search area; three or more hits mark
 * the likely base with a beam. Passive compares when chunks are re-sent; Active re-checks the chunks around you.
 * Nothing is sent to the server.
 */
public final class PlayerBypass extends PortModule {
  public static final String NAME = "Player Bypass";
  private static PlayerBypass instance;

  private static final Map<Block, Set<Block>> TICK_MARKS = buildTickMarks();
  private static final SusFlagRenderer.Style BASE = new SusFlagRenderer.Style();

  static {
    BASE.ownsLabels = false;
    BASE.label = false;
    BASE.crystals = true;
    BASE.helix = true;
    BASE.crown = true;
    BASE.sunburst = false;
    BASE.streaks = true;
    BASE.orbiters = 3;
    BASE.beamWidth = 0.9F;
  }

  private final ShotStore archive = new ShotStore();
  private final Set<Long> inside = ConcurrentHashMap.newKeySet();
  private final ArrayBlockingQueue<JournalEntry> diskOps = new ArrayBlockingQueue<>(32768);
  private final AtomicBoolean halt = new AtomicBoolean();
  private final AtomicBoolean opsDropped = new AtomicBoolean();
  private volatile Thread saver;
  private boolean diskWanted;
  private volatile boolean diskDead;
  private String fileSessionHost = "";
  private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();
  private final Set<Long> hitChunks = ConcurrentHashMap.newKeySet();
  private volatile List<ZoneState> suspects = List.of();
  private final List<Long> strays = new ArrayList<>();
  private long fed;
  private volatile Set<Long> comparable = Set.of();
  private volatile long[] edgeKeys = new long[0];
  private volatile int[] edgeFaces = new int[0];
  private int edgeCount = -1;
  private int edgeTimer;
  private ChunkPos anchor;
  private World knownWorld;
  private String knownHost = "";
  private int crossings;
  private int sweptRadius = -1;
  private volatile ExecutorService[] pool;
  private final AtomicInteger queued = new AtomicInteger();
  private String lastMethod = "Passive";
  /** Read on the scan threads, so kept here instead of reading the setting there. */
  private volatile boolean passiveNow = true;
  private final Set<Long> announced = new HashSet<>();

  // Drawing.
  private final ZoneLayer hits = new ZoneLayer();
  private final Map<Long, Float> baseFade = new HashMap<>();
  private double floorY = 63;

  public PlayerBypass() {
    super(NAME);
    instance = this;
  }

  public static PlayerBypass get() {
    return instance;
  }

  private boolean passive() {
    return !is("Method", "Active");
  }

  private int usage() {
    return integer("Usage");
  }

  // ---- workers -------------------------------------------------------------------------------------------

  private void enqueue(long key, Runnable task) {
    ExecutorService[] shards = pool;
    if (shards == null) return;
    ExecutorService shard = shards[Math.floorMod(key, shards.length)];
    if (shard.isShutdown()) return;
    try {
      queued.incrementAndGet();
      shard.submit(() -> {
        try {
          if (mc.world != null) task.run();
        } catch (Throwable ignored) {
        } finally {
          queued.decrementAndGet();
        }
      });
    } catch (RejectedExecutionException rejected) {
      queued.decrementAndGet();
    }
  }

  private static int shardCount() {
    return Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() - 2));
  }

  private void inspect(ChunkPos pos, Chunk chunk) {
    int[][] shot = photograph(chunk);
    if (archive.ticked(pos.x, pos.z, shot)) {
      hitChunks.add(pos.toLong());
      sight(pos);
    }
    persistOp(archive.put(pos.x, pos.z, shot), pos.toLong(), shot);
  }

  private void recheck(int x, int z, long key, Chunk chunk) {
    try {
      if (mc.world == null || !mc.world.isChunkLoaded(x, z)) return;
      int[][] shot = photograph(chunk);
      if (archive.ticked(x, z, shot)) {
        hitChunks.add(key);
        sight(new ChunkPos(x, z));
      }
      archive.put(x, z, shot);
    } catch (Throwable ignored) {
    }
  }

  // ---- events --------------------------------------------------------------------------------------------

  /** A chunk was sent (again): compare it with its fingerprint. */
  void chunkLoaded(WorldChunk chunk) {
    if (!passive() || wrongDimension() || chunk == null) return;
    ChunkPos pos = chunk.getPos();
    if (comparable.contains(pos.toLong())) enqueue(pos.toLong(), () -> inspect(pos, chunk));
  }

  void chunkUnloaded(ChunkPos pos) {
    if (passive() || wrongDimension()) return;
    long key = pos.toLong();
    inFlight.remove(key);
    inside.remove(key);
    archive.drop(key);
  }

  @Override
  public void onEnable() {
    String host = currentHost();
    if (!host.equals(knownHost)) {
      archive.wipe();
      diskOps.clear();
      knownHost = host;
    }
    inFlight.clear();
    hitChunks.clear();
    inside.clear();
    announced.clear();
    suspects = List.of();
    comparable = Set.of();
    edgeKeys = new long[0];
    edgeFaces = new int[0];
    edgeCount = -1;
    edgeTimer = 0;
    anchor = null;
    knownWorld = null;
    crossings = 0;
    sweptRadius = -1;
    queued.set(0);
    lastMethod = inGame() ? mode("Method") : "Passive";
    passiveNow = !lastMethod.equals("Active");
    ExecutorService[] shards = new ExecutorService[shardCount()];
    for (int i = 0; i < shards.length; i++) {
      int index = i;
      shards[i] = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "koth-player-activity-scan-" + index);
        thread.setDaemon(true);
        thread.setPriority(3);
        return thread;
      });
    }
    pool = shards;
    if (inGame() && bool("Save To Disk")) {
      diskWanted = true;
      diskDead = false;
      if (passive()) startSaver(host);
    }
    if (inGame() && !passive()) {
      archive.wipe();
      inside.clear();
      edgeCount = -1;
    }
  }

  /** Joined a world: another server forgets this one's fingerprints; the hits and areas always start over. */
  @Override
  public void onJoin() {
    String host = currentHost();
    if (!host.equals(knownHost)) {
      stopSaver();
      fileSessionHost = "";
      archive.wipe();
      diskOps.clear();
      knownHost = host;
    }
    inFlight.clear();
    inside.clear();
    hitChunks.clear();
    suspects = List.of();
    synchronized (this) {
      strays.clear();
    }
    announced.clear();
    comparable = Set.of();
    anchor = null;
    sweptRadius = -1;
    edgeCount = -1;
    hits.reset();
    baseFade.clear();
  }

  @Override
  public void onDisable() {
    stopSaver();
    ExecutorService[] shards = pool;
    pool = null;
    if (shards != null) for (ExecutorService shard : shards) shard.shutdownNow();
    queued.set(0);
    hits.reset();
    baseFade.clear();
  }

  @Override
  public void onTick() {
    if (wrongDimension()) return;
    String method = mode("Method");
    if (!method.equals(lastMethod)) {
      lastMethod = method;
      passiveNow = !method.equals("Active");
      if (!passive()) {
        if (bool("Save To Disk") && diskWanted) {
          stopSaver();
          fileSessionHost = "";
        }
        archive.wipe();
        inside.clear();
        inFlight.clear();
        hitChunks.clear();
        suspects = List.of();
        synchronized (this) {
          strays.clear();
        }
        fed = 0;
        edgeCount = -1;
        refreshEdges();
      } else {
        fileSessionHost = "";
      }
    }
    boolean disk = bool("Save To Disk");
    if (disk != diskWanted) {
      diskWanted = disk;
      if (disk) diskDead = false;
      else stopSaver();
    }
    if (disk && !diskDead && passive() && (saver == null || !saver.isAlive())) startSaver(currentHost());
    if (mc.world != knownWorld) {
      knownWorld = mc.world;
      inFlight.clear();
      inside.clear();
      comparable = Set.of();
      anchor = null;
      sweptRadius = -1;
      edgeCount = -1;
      edgeTimer = 0;
      refreshEdges();
    }
    ChunkPos here = mc.player.getChunkPos();
    int reach = Math.max(1, 32 - 2 * usage());
    if (passive() && (!here.equals(anchor) || reach != sweptRadius)) {
      comparable = buildComparable(here, reach);
      sweptRadius = reach;
      if (!here.equals(anchor)) crossings++;
      anchor = here;
    }
    if (++edgeTimer >= 20) {
      edgeTimer = 0;
      refreshEdges();
    }
    if (passive()) {
      if (usage() > 0 && crossings < usage()) return;
      crossings = 0;
    } else {
      recheckNearby();
    }
    int view = mc.options.getViewDistance().getValue() + 1;
    for (int dx = -view; dx <= view; dx++) {
      for (int dz = -view; dz <= view; dz++) {
        int x = here.x + dx, z = here.z + dz;
        long key = ChunkPos.toLong(x, z);
        if (archive.holds(key) || archive.exhausted(key) || inFlight.contains(key) || !mc.world.isChunkLoaded(x, z)) continue;
        WorldChunk chunk = mc.world.getChunk(x, z);
        if (chunk == null) continue;
        inFlight.add(key);
        enqueue(key, () -> {
          try {
            int[][] shot = photograph(chunk);
            persistOp(archive.put(x, z, shot), key, shot);
          } finally {
            inFlight.remove(key);
          }
        });
      }
    }
    // A KOTH notice once per likely base.
    if (bool("Notify")) {
      for (ZoneState zone : suspects) {
        if (zone.sightings().size() < 3) continue;
        ChunkBounds flags = zone.flags();
        int cx = (flags.minX() + flags.maxX()) / 2, cz = (flags.minZ() + flags.maxZ()) / 2;
        long key = ChunkPos.toLong(cx >> 2, cz >> 2);
        if (announced.add(key)) notice("Player activity around X " + (cx * 16 + 8) + " Z " + (cz * 16 + 8));
      }
    }
  }

  private boolean wrongDimension() {
    return mc.world == null || mc.player == null || mc.world.getRegistryKey() != World.OVERWORLD;
  }

  private String currentHost() {
    ServerInfo server = mc.getCurrentServerEntry();
    return server == null ? "singleplayer" : server.address;
  }

  private static Set<Long> buildComparable(ChunkPos center, int radius) {
    Set<Long> out = new HashSet<>();
    for (int dz = -radius; dz <= radius; dz++) {
      int cut = Math.max(0, 3 - (radius - Math.abs(dz)));
      int width = radius - cut;
      for (int dx = -width; dx <= width; dx++) out.add(ChunkPos.toLong(center.x + dx, center.z + dz));
    }
    return out;
  }

  private void refreshEdges() {
    Set<Long> covered = archive.covered();
    if (archive.revision() == edgeCount) return;
    edgeCount = archive.revision();
    long[] keys = new long[covered.size()];
    int[] faces = new int[keys.length];
    int n = 0;
    for (long key : covered) {
      if (n == keys.length) break;
      int x = ChunkPos.getPackedX(key), z = ChunkPos.getPackedZ(key);
      int mask = 0;
      if (covered.contains(ChunkPos.toLong(x, z - 1))) mask |= 8;
      if (covered.contains(ChunkPos.toLong(x, z + 1))) mask |= 16;
      if (covered.contains(ChunkPos.toLong(x - 1, z))) mask |= 32;
      if (covered.contains(ChunkPos.toLong(x + 1, z))) mask |= 64;
      if (mask != 120) {
        keys[n] = key;
        faces[n] = mask;
        n++;
      }
    }
    edgeKeys = Arrays.copyOf(keys, n);
    edgeFaces = Arrays.copyOf(faces, n);
  }

  private void recheckNearby() {
    if (archive.covered().isEmpty()) return;
    ChunkPos here = mc.player.getChunkPos();
    double px = mc.player.getX(), pz = mc.player.getZ();
    Set<Long> near = new HashSet<>();
    for (int dx = -8; dx <= 8; dx++) {
      for (int dz = -8; dz <= 8; dz++) {
        int x = here.x + dx, z = here.z + dz;
        double ox = x * 16.0 + 8.0 - px, oz = z * 16.0 + 8.0 - pz;
        if (ox * ox + oz * oz > 16384.0) continue;
        long key = ChunkPos.toLong(x, z);
        near.add(key);
        if (!inside.contains(key) && archive.holds(key) && !inFlight.contains(key) && mc.world.isChunkLoaded(x, z)) {
          WorldChunk chunk = mc.world.getChunk(x, z);
          if (chunk != null) {
            inside.add(key);
            enqueue(key, () -> recheck(x, z, key, chunk));
          }
        }
      }
    }
    inside.retainAll(near);
  }

  // ---- search areas --------------------------------------------------------------------------------------

  private synchronized void sight(ChunkPos pos) {
    ChunkBounds around = ChunkBounds.around(pos.x, pos.z, 12);
    long key = pos.toLong();
    List<ZoneState> next = new ArrayList<>();
    boolean joined = false;
    for (ZoneState zone : suspects) {
      ChunkBounds meet = joined ? null : zone.zone().meet(around);
      if (meet == null) {
        next.add(zone);
      } else {
        List<Long> sightings = new ArrayList<>(zone.sightings());
        sightings.add(key);
        while (sightings.size() > 32) sightings.remove(0);
        next.add(suspectOf(sightings, meet, ++fed));
        joined = true;
      }
    }
    if (joined) {
      strays.clear();
    } else {
      if (!strays.isEmpty()
          && ChunkBounds.around(ChunkPos.getPackedX(strays.get(0)), ChunkPos.getPackedZ(strays.get(0)), 12).meet(around) == null) {
        strays.clear();
      }
      strays.add(key);
      if (strays.size() >= 2) {
        ChunkBounds bounds = around;
        for (long stray : strays) {
          ChunkBounds meet = bounds.meet(ChunkBounds.around(ChunkPos.getPackedX(stray), ChunkPos.getPackedZ(stray), 12));
          if (meet != null) bounds = meet;
        }
        next.add(suspectOf(new ArrayList<>(strays), bounds, ++fed));
        strays.clear();
      }
    }
    while (next.size() > 6) {
      ZoneState oldest = next.get(0);
      for (ZoneState zone : next) if (zone.lastFed() < oldest.lastFed()) oldest = zone;
      next.remove(oldest);
    }
    suspects = List.copyOf(next);
  }

  private static ZoneState suspectOf(List<Long> sightings, ChunkBounds zone, long fed) {
    int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
    for (long key : sightings) {
      int x = ChunkPos.getPackedX(key), z = ChunkPos.getPackedZ(key);
      minX = Math.min(minX, x);
      maxX = Math.max(maxX, x);
      minZ = Math.min(minZ, z);
      maxZ = Math.max(maxZ, z);
    }
    return new ZoneState(sightings, zone, fed, new ChunkBounds(minX, minZ, maxX, maxZ));
  }

  // ---- fingerprints --------------------------------------------------------------------------------------

  private static int[][] photograph(Chunk chunk) {
    ChunkSection[] sections = chunk.getSectionArray();
    int[][] shot = new int[sections.length][];
    Reference2IntOpenHashMap<BlockState> ids = new Reference2IntOpenHashMap<>(64);
    ids.defaultReturnValue(-1);
    for (int i = 6; i <= 23 && i < sections.length; i++) {
      ChunkSection section = sections[i];
      if (section == null || section.isEmpty()) continue;
      int[] cells = new int[4096];
      int n = 0;
      for (int y = 0; y < 16; y++) {
        for (int z = 0; z < 16; z++) {
          for (int x = 0; x < 16; x++) {
            BlockState state = section.getBlockState(x, y, z);
            int id = ids.getInt(state);
            if (id == -1) {
              id = Block.getRawIdFromState(state);
              ids.put(state, id);
            }
            cells[n++] = id;
          }
        }
      }
      shot[i] = cells;
    }
    return shot;
  }

  /** True when going from block {@code before} to {@code after} only happens while the chunk ticks. */
  public static boolean isTickMark(int before, int after) {
    Block from = Block.getStateFromRawId(before).getBlock();
    Block to = Block.getStateFromRawId(after).getBlock();
    return TICK_MARKS.getOrDefault(from, Set.of()).contains(to);
  }

  private static void mark(Map<Block, Set<Block>> map, Block from, Block... to) {
    map.computeIfAbsent(from, ignored -> new HashSet<>()).addAll(Set.of(to));
  }

  private static Map<Block, Set<Block>> buildTickMarks() {
    Map<Block, Set<Block>> map = new HashMap<>();
    mark(map, Blocks.KELP_PLANT, Blocks.KELP);
    mark(map, Blocks.WATER, Blocks.KELP);
    mark(map, Blocks.DIRT, Blocks.GRASS_BLOCK);
    mark(map, Blocks.FIRE, Blocks.AIR);
    mark(map, Blocks.COCOA, Blocks.COCOA);
    mark(map, Blocks.SWEET_BERRY_BUSH, Blocks.SWEET_BERRY_BUSH);
    mark(map, Blocks.BEEHIVE, Blocks.BEEHIVE);
    mark(map, Blocks.BEE_NEST, Blocks.BEE_NEST);
    for (Block air : new Block[] {Blocks.AIR, Blocks.CAVE_AIR}) mark(map, air, Blocks.VINE, Blocks.SUGAR_CANE, Blocks.SNOW, Blocks.BAMBOO, Blocks.FIRE);
    for (Block leaves : new Block[] {Blocks.OAK_LEAVES, Blocks.SPRUCE_LEAVES, Blocks.BIRCH_LEAVES, Blocks.JUNGLE_LEAVES, Blocks.ACACIA_LEAVES,
        Blocks.DARK_OAK_LEAVES, Blocks.MANGROVE_LEAVES, Blocks.CHERRY_LEAVES, Blocks.PALE_OAK_LEAVES, Blocks.AZALEA_LEAVES,
        Blocks.FLOWERING_AZALEA_LEAVES}) {
      mark(map, leaves, Blocks.AIR);
    }
    return map;
  }

  // ---- save to disk --------------------------------------------------------------------------------------

  private static File dataFile() {
    File folder = FabricLoader.getInstance().getConfigDir().resolve("koth").toFile();
    folder.mkdirs();
    return new File(folder, "player-bypass.dat");
  }

  private void persistOp(int change, long key, int[][] shot) {
    if (change == 0 || !diskWanted || !passiveNow) return;
    if (!diskOps.offer(new JournalEntry((byte) (change > 0 ? 1 : 2), key, shot))) opsDropped.set(true);
  }

  private void startSaver(String host) {
    Thread running = saver;
    if (running != null && running.isAlive()) return;
    halt.set(false);
    Thread thread = new Thread(() -> runSaver(host), "koth-player-activity-save");
    saver = thread;
    thread.setDaemon(true);
    thread.start();
  }

  private void stopSaver() {
    Thread running = saver;
    if (running == null || !running.isAlive()) {
      saver = null;
      return;
    }
    halt.set(true);
    try {
      running.join(3000L);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
    }
    if (!running.isAlive()) saver = null;
  }

  private void appendOp(ShotJournal journal, JournalEntry op) throws IOException {
    if (op.kind() == 1) journal.appendPut(op.key(), op.shot());
    else if (op.kind() == 2) journal.appendDelete(op.key());
  }

  private void maybeCompact(ShotJournal journal) throws IOException {
    if (journal.size() > 50331648L) {
      journal.compact(archive);
    } else if (opsDropped.get() && diskOps.isEmpty()) {
      opsDropped.set(false);
      journal.compact(archive);
    }
  }

  private void runSaver(String host) {
    ShotJournal journal = null;
    try {
      journal = new ShotJournal(dataFile(), host);
      journal.deleteStaleTmp();
      if (!fileSessionHost.equals(host)) {
        journal.loadOrReset(archive);
        fileSessionHost = host;
      }
      journal.open();
      int written = 0;
      while (!halt.get()) {
        JournalEntry op;
        try {
          op = diskOps.poll(250L, TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
          break;
        }
        if (op == null) continue;
        do {
          appendOp(journal, op);
          if (++written >= 128) {
            journal.flush();
            written = 0;
            maybeCompact(journal);
          }
          op = diskOps.poll();
        } while (op != null);
        journal.flush();
        maybeCompact(journal);
      }
      JournalEntry op;
      while ((op = diskOps.poll()) != null) appendOp(journal, op);
      journal.flush();
      journal.compact(archive);
      journal.close();
    } catch (Throwable error) {
      diskDead = true;
      if (journal != null) {
        try {
          journal.close();
        } catch (Throwable ignored) {
        }
      }
      String reason = String.valueOf(error);
      mc.execute(() -> notice("Save To Disk failed (" + reason + "); fingerprints stay in memory only"));
    }
  }

  // ---- drawing -------------------------------------------------------------------------------------------

  /** Once per frame, before drawing. */
  void prepare() {
    if (wrongDimension()) {
      hits.update(Set.of());
      return;
    }
    hits.update(hitChunks);
    floorY = mc.player.getY() - 1.2;
  }

  void draw(boolean glow) {
    if (wrongDimension()) return;
    int c1 = color("Color") & 0xFFFFFF, c2 = color("Second Color") & 0xFFFFFF;
    int base = color("Base Color") & 0xFFFFFF;
    if (bool("Show Mapped Chunks") && !glow) {
      long[] keys = edgeKeys;
      int[] faces = edgeFaces;
      int edge = FinderRenderer.argb(FinderRenderer.mix(c1, 0xFFFFFF, 0.7F), 0.22F);
      for (int i = 0; i < keys.length && i < faces.length; i++) {
        double x0 = ChunkPos.getPackedX(keys[i]) * 16.0, z0 = ChunkPos.getPackedZ(keys[i]) * 16.0, x1 = x0 + 16, z1 = z0 + 16;
        int mask = faces[i];
        if ((mask & 8) == 0) FinderRenderer.line(x0, floorY, z0, x1, floorY, z0, edge, edge, 1.2F);
        if ((mask & 16) == 0) FinderRenderer.line(x0, floorY, z1, x1, floorY, z1, edge, edge, 1.2F);
        if ((mask & 32) == 0) FinderRenderer.line(x0, floorY, z0, x0, floorY, z1, edge, edge, 1.2F);
        if ((mask & 64) == 0) FinderRenderer.line(x1, floorY, z0, x1, floorY, z1, edge, edge, 1.2F);
      }
    }
    for (ZoneState zone : suspects) {
      ChunkBounds b = zone.zone();
      if (b != null) FinderRenderer.area(glow, b.minX(), b.minZ(), b.maxX(), b.maxZ(), floorY, c2, c1, 0.7F);
    }
    hits.draw(glow, c1, c2, bool("Chunk Walls"));
    if (!passive()) {
      FinderRenderer.ring(glow, mc.player.getX(), floorY + 0.1, mc.player.getZ(), 128, c1, c2, 0.9F);
      return;
    }
    for (ZoneState zone : suspects) {
      if (zone.sightings().size() < 3) continue;
      ChunkBounds f = zone.flags();
      FinderRenderer.area(glow, f.minX(), f.minZ(), f.maxX(), f.maxZ(), floorY + 0.05, base, FinderRenderer.mix(base, 0xFFFFFF, 0.4F), 1F);
    }
  }

  /** The likely bases: a beam in the Sus Chunk look on the centre of each group of three or more hits. */
  void drawBases(Immediate immediate, MatrixStack matrices, Vec3d camera) {
    Set<Long> wanted = new HashSet<>();
    if (!wrongDimension() && passive() && bool("Base Beam")) {
      for (ZoneState zone : suspects) {
        if (zone.sightings().size() < 3) continue;
        ChunkBounds f = zone.flags();
        wanted.add(ChunkPos.toLong((f.minX() + f.maxX()) / 2, (f.minZ() + f.maxZ()) / 2));
      }
    }
    float dt = FinderRenderer.delta();
    for (long key : wanted) baseFade.putIfAbsent(key, 0F);
    List<SusFlagRenderer.Flag> flags = new ArrayList<>();
    Iterator<Map.Entry<Long, Float>> iterator = baseFade.entrySet().iterator();
    while (iterator.hasNext()) {
      Map.Entry<Long, Float> entry = iterator.next();
      boolean on = wanted.contains(entry.getKey());
      float fade = Math.clamp(entry.getValue() + (on ? dt / 0.35F : -dt / 0.5F), 0F, 1F);
      if (!on && fade <= 0) {
        iterator.remove();
        continue;
      }
      entry.setValue(fade);
      long key = entry.getKey();
      flags.add(new SusFlagRenderer.Flag(ChunkPos.getPackedX(key) * 16.0 + 8, ChunkPos.getPackedZ(key) * 16.0 + 8, 8.0, 1.0F, fade, false));
    }
    if (flags.isEmpty()) return;
    int base = color("Base Color") & 0xFFFFFF;
    BASE.color = base;
    BASE.color2 = color("Second Color") & 0xFFFFFF;
    BASE.beamHeight = 70;
    BASE.walls = bool("Chunk Walls");
    SusFlagRenderer.render(immediate, matrices, camera, flags, BASE);
  }
}
