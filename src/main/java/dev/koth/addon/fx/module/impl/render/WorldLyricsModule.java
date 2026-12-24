package dev.koth.addon.fx.module.impl.render;

import dev.koth.addon.fx.module.ClientModule;
import dev.koth.addon.fx.module.ModuleCategory;
import dev.koth.addon.fx.module.setting.BooleanSetting;
import dev.koth.addon.fx.module.setting.ColorSetting;
import dev.koth.addon.fx.module.setting.ModeSetting;
import dev.koth.addon.fx.module.setting.NumberSetting;
import dev.koth.engine.skylyrics.WorldLyricsPage;
import dev.koth.engine.skylyrics.WorldLyricsRenderer;
import dev.koth.engine.skylyrics.WorldLyricsText;
import dev.koth.module.KothLyrics;
import dev.koth.module.KothSpotifyBridge;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The song's lyrics, standing in the world. Each line appears ahead of you a moment before it is sung, stays where it
 * appeared, and fades as you walk past it. The faster you go, the farther ahead it appears, so that you reach it when its
 * last word is sung. With Follow View a line that is still being sung keeps ahead of you instead, and turns up in front of
 * you again when you lose sight of it. Lines take turns on your left and right and keep clear of walls and of each other.
 * Needs time-synced lyrics.
 */
@Environment(EnvType.CLIENT)
public final class WorldLyricsModule extends ClientModule {
   public static final String NAME = "World Lyrics";
   private static final Logger LOGGER = LoggerFactory.getLogger("KOTH");
   /** A line starts to appear this long before it is sung, so its first word is there in time. */
   private static final long LEAD_MS = 450;
   private static final int MAX_PAGES = 4;
   private static final float LINGER = 6.0F;
   /** A line is put up again only while at least this much of it is left, and not more often than this. */
   private static final long WORTH_MS = 900;
   private static final double AGAIN = 0.8;
   /** The most blocks your speed adds to the distance. */
   private static final float FARTHER = 30.0F;
   /** It counts as out of sight at this angle from where you look, in degrees, or behind a block, for this long, in seconds. */
   private static final float SIGHT = 58.0F;
   private static final double LOST = 0.35;
   private final NumberSetting size = this.addSetting("size", new NumberSetting("Size", 1.0F, 0.5F, 2.0F).step(0.05F));
   private final NumberSetting distance = this.addSetting("distance", new NumberSetting("Distance", 6.0F, 4.0F, 16.0F).step(0.5F));
   private final NumberSetting height = this.addSetting("height", new NumberSetting("Height", 0.2F, -1.0F, 3.0F).step(0.1F));
   private final NumberSetting sideOffset = this.addSetting("side-offset", new NumberSetting("Side Offset", 0.8F, 0.3F, 3.0F).step(0.1F));
   private final NumberSetting opacity = this.addSetting("opacity", new NumberSetting("Opacity", 95.0F, 20.0F, 100.0F).step(5.0F));
   private final ColorSetting textColor = this.addSetting("text-color", new ColorSetting("Text Color", 0xFFFFFFFF));
   private final NumberSetting light = this.addSetting("light", new NumberSetting("Light", 60.0F, 0.0F, 100.0F).step(5.0F));
   private final ModeSetting lightColor = this.addSetting("light-color", new ModeSetting("Light Color", "Text", "Text", "Album Cover"));
   private final BooleanSetting wordReveal = this.addSetting("word-reveal", new BooleanSetting("Word Reveal", true));
   private final BooleanSetting throughWalls = this.addSetting("through-walls", new BooleanSetting("Through Walls", false));
   private final BooleanSetting followView = this.addSetting("follow-view", new BooleanSetting("Follow View", false));
   private final NumberSetting lyricsOffset = this.addSetting("lyrics-offset", new NumberSetting("Lyrics Offset", 0.0F, -3000.0F, 3000.0F).step(50.0F));
   private final BooleanSetting online = this.addSetting("online-lyrics", new BooleanSetting("Online Lyrics", true));
   private final ExecutorService setter = Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(task, "KOTH World Lyrics");
      thread.setDaemon(true);
      return thread;
   });
   private final WorldLyricsRenderer renderer = new WorldLyricsRenderer();
   /** Oldest first. */
   private final List<WorldLyricsPage> pages = new ArrayList<>();
   private final Map<Integer, CompletableFuture<Optional<WorldLyricsText>>> set = new HashMap<>();
   private KothLyrics.Doc doc;
   private String song = "";
   private int shown = -1;
   private int side = 1;
   private ClientWorld world;
   private Vec3d lastEye;
   private float speed;
   /** Blocks per second in each direction, smoothed. */
   private Vec3d motion = Vec3d.ZERO;
   private long lastFrame;
   /** Animation time in seconds; stands still while the game is paused. */
   private double clock;
   private KothSpotifyBridge.Song heard;
   private double position;
   private boolean broken;
   /** The song was moved to another place, or changed. */
   private boolean jumped;
   /** Seconds the player has reported nothing, and since the line being sung was last in sight. */
   private double silent, unseen;
   private double placedAt;

   public WorldLyricsModule() {
      super("world-lyrics", NAME, "Lyrics that appear in the world ahead of you, in time with the song.", ModuleCategory.VISUALS);
      WorldRenderEvents.END_MAIN.register(context -> this.onRender());
   }

   @Override
   protected void onEnable() {
      this.broken = false;
      this.lastFrame = 0L;
   }

   @Override
   protected void onDisable() {
      MinecraftClient.getInstance().execute(() -> {
         if (!this.isEnabled()) {
            this.clear();
            this.renderer.close();
         }
      });
   }

   private void clear() {
      this.pages.clear();
      this.renderer.keep(this.pages);
      this.set.clear();
      this.doc = null;
      this.song = "";
      this.shown = -1;
      this.heard = null;
      this.lastEye = null;
      this.speed = 0.0F;
      this.motion = Vec3d.ZERO;
   }

   private void onRender() {
      if (!this.isEnabled() || this.broken) {
         return;
      }
      MinecraftClient mc = MinecraftClient.getInstance();
      ClientPlayerEntity player = mc.player;
      if (mc.world != this.world) {
         this.world = mc.world;
         this.clear();
      }
      if (this.world == null || player == null) {
         return;
      }
      long nanos = System.nanoTime();
      double seconds = this.lastFrame == 0L ? 0.0 : (nanos - this.lastFrame) / 1.0E9;
      this.lastFrame = nanos;
      if (!mc.isPaused()) {
         this.clock += Math.min(seconds, 0.1);
      }
      try {
         Vec3d eye = player.getCameraPosVec(mc.getRenderTickCounter().getTickProgress(false));
         this.pace(eye, seconds);
         this.listen(seconds);
         this.follow(player, eye);
         this.stay(player, eye, Math.min(seconds, 0.1));
         Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
         if (!this.pages.isEmpty()) {
            List<WorldLyricsPage> order = new ArrayList<>(this.pages);
            order.sort(Comparator.comparingDouble((WorldLyricsPage page) -> page.squaredDistance(camera.x, camera.y, camera.z)).reversed());
            this.renderer.draw(order, camera, this.position, this.clock, LINGER, this.textColor.argb(), this.opacity.get() / 100.0F, this.lightRgb(), this.light.get() / 100.0F, this.throughWalls.get());
            if (this.pages.removeIf(WorldLyricsPage::gone)) {
               this.renderer.keep(this.pages);
            }
         }
      } catch (Throwable error) {
         this.broken = true;
         this.clear();
         LOGGER.warn("World Lyrics could not be drawn and stays off until the module is switched on again", error);
      }
   }

   /** What a word glows in while it is sung: the text's colour, or the album cover's when there is one. */
   private int lightRgb() {
      int cover = this.lightColor.is("Album Cover") ? KothSpotifyBridge.coverAccent() : 0;
      return cover == 0 ? this.textColor.argb() : cover;
   }

   /** Blocks per second, smoothed: a faster player gets the line farther ahead. */
   private void pace(Vec3d eye, double seconds) {
      if (this.lastEye != null && seconds > 1.0E-4) {
         double moved = eye.distanceTo(this.lastEye);
         // A teleport is not speed.
         float now = moved > 12.0 ? 0.0F : (float)Math.min(60.0, moved / seconds);
         double share = 1.0 - Math.exp(-seconds * 6.0);
         this.speed += (now - this.speed) * (float)share;
         this.motion = this.motion.lerp(moved > 12.0 ? Vec3d.ZERO : eye.subtract(this.lastEye).multiply(1.0 / seconds), share);
      }
      this.lastEye = eye;
   }

   /** Song time for this frame. The bridge reports it once per tick; in between it runs on by itself. */
   private void listen(double seconds) {
      KothSpotifyBridge.Song now = KothSpotifyBridge.snapshot();
      boolean gap = now.duration() <= 0 && this.heard != null && this.doc != null && (this.silent += seconds) < 1.5;
      if (KothSpotifyBridge.playing(gap ? this.heard.playing() : now.playing())) {
         this.position += seconds * 1000.0;
      }
      if (gap) {
         // Windows drops the session for a moment now and then: the song goes on.
         return;
      }
      this.silent = 0.0;
      boolean other = false;
      if (now != this.heard) {
         double real = now.position() + this.lyricsOffset.get(), off = real - this.position;
         other = this.heard == null || !now.title().equals(this.heard.title()) || !now.artist().equals(this.heard.artist());
         this.position += other || Math.abs(off) > 350.0 ? off : off * 0.12;
         this.jumped |= other || Math.abs(off) > 1500.0;
         this.heard = now;
      }
      KothLyrics.Doc found = now.duration() <= 0 ? null : KothLyrics.get(now.title(), now.artist(), now.duration(), this.online.get());
      if (found != null && found.state() == KothLyrics.State.LOADING && !other && this.doc != null && !this.jumped) {
         // The same song with a corrected length is looked up again; its lines stay up meanwhile.
         return;
      }
      this.doc = found != null && found.state() == KothLyrics.State.FOUND && found.synced() ? found : null;
      String key = this.doc == null ? "" : this.doc.key();
      if (!key.equals(this.song)) {
         this.song = key;
         this.shown = -1;
         this.set.clear();
         this.pages.forEach(page -> page.leave(this.clock));
      }
   }

   /** Puts up the next line when its time comes. */
   private void follow(ClientPlayerEntity player, Vec3d eye) {
      if (this.doc == null) {
         return;
      }
      int index = this.doc.index(Math.round(this.position) + LEAD_MS);
      if (this.jumped) {
         this.jumped = false;
         WorldLyricsPage current = this.current();
         this.pages.forEach(page -> {
            if (page != current) {
               page.leave(this.clock);
            }
         });
         this.shown = current == null ? -1 : this.doc.index(current.start());
      } else if (index < this.shown) {
         // The reported time is corrected by a little all the time: the line is up already.
         return;
      }
      this.prepare(index);
      this.prepare(index + 1);
      if (index == this.shown || index < 0) {
         return;
      }
      var ready = this.set.get(index);
      if (ready != null && !ready.isDone()) {
         // Asked for again next frame.
         return;
      }
      if (ready != null && ready.join().isPresent()) {
         long start = this.doc.lines().get(index).start();
         WorldLyricsPage page = this.place(ready.join().get(), player, eye, start, this.doc.end(index, this.heard.duration()));
         for (WorldLyricsPage old : this.pages) {
            if (!old.leaving() && this.position < Math.min(old.end() - 120, start) && old.overlaps(page, eye.x, eye.y, eye.z)) {
               // No room beside the line that is still being sung: wait for its last word.
               return;
            }
         }
         this.add(page, eye);
      }
      this.shown = index;
      this.set.keySet().removeIf(line -> line < index);
   }

   private void add(WorldLyricsPage page, Vec3d eye) {
      for (WorldLyricsPage old : this.pages) {
         if (old.overlaps(page, eye.x, eye.y, eye.z)) {
            old.leave(this.clock);
         }
      }
      this.pages.add(page);
      this.side = -this.side;
      this.placedAt = this.clock;
      this.unseen = 0.0;
      int staying = 0;
      for (int i = this.pages.size() - 1; i >= 0; i--) {
         if (!this.pages.get(i).leaving() && ++staying > MAX_PAGES) {
            this.pages.get(i).leave(this.clock);
         }
      }
   }

   /** The line being sung now, or null. */
   private WorldLyricsPage current() {
      for (int i = this.pages.size() - 1; i >= 0; i--) {
         WorldLyricsPage page = this.pages.get(i);
         if (!page.leaving() && this.position >= page.start() - LEAD_MS && this.position < page.end()) {
            return page;
         }
      }
      return null;
   }

   /** With Follow View: keeps the lines that are not sung to the end ahead of the player, and in sight. */
   private void stay(ClientPlayerEntity player, Vec3d eye, double seconds) {
      if (!this.followView.get()) {
         this.unseen = 0.0;
         return;
      }
      for (WorldLyricsPage page : this.pages) {
         double close = page.leaving() || this.position >= page.end() ? 0.0 : page.tooClose(eye.x, eye.y, eye.z);
         if (close > 0.0) {
            double move = close * (1.0 - Math.exp(-seconds * (10.0 + this.speed)));
            double[] middle = page.middle(), forward = page.forward();
            Vec3d from = new Vec3d(middle[0], middle[1], middle[2]);
            if (this.throughWalls.get() || this.open(from, from.add(forward[0] * (move + 0.3), forward[1] * (move + 0.3), forward[2] * (move + 0.3)), player)) {
               page.push(move);
            }
         }
      }
      WorldLyricsPage page = this.current();
      if (page == null) {
         this.unseen = 0.0;
         return;
      }
      double[] middle = page.middle();
      Vec3d at = new Vec3d(middle[0], middle[1], middle[2]);
      double turned = Math.toDegrees(Math.atan2(-(at.x - eye.x), at.z - eye.z)) - player.getYaw();
      boolean seen = Math.abs(Math.IEEEremainder(turned, 360.0)) < SIGHT && !page.passed(eye.x, eye.y, eye.z)
         && (this.throughWalls.get() || this.open(eye, at, player));
      this.unseen = seen ? 0.0 : this.unseen + seconds;
      if (this.unseen > LOST && this.clock - this.placedAt > AGAIN && this.position < page.end() - WORTH_MS) {
         page.leave(this.clock);
         this.add(this.place(page.text, player, eye, page.start(), page.end()), eye);
      }
   }

   /** Whether no block stands between the two points. */
   private boolean open(Vec3d from, Vec3d to, ClientPlayerEntity player) {
      return this.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player)).getType() == HitResult.Type.MISS;
   }

   private void prepare(int index) {
      if (index < 0 || index >= this.doc.lines().size() || this.set.containsKey(index)) {
         return;
      }
      String line = this.doc.lines().get(index).text();
      this.set.put(index, line.isBlank() ? CompletableFuture.completedFuture(Optional.empty()) : CompletableFuture.supplyAsync(() -> {
         try {
            return Optional.ofNullable(WorldLyricsText.of(line));
         } catch (RuntimeException | LinkageError error) {
            LOGGER.warn("World Lyrics could not set a line", error);
            return Optional.empty();
         }
      }, this.setter));
   }

   private WorldLyricsPage place(WorldLyricsText text, ClientPlayerEntity player, Vec3d eye, long start, long end) {
      boolean free = player.isGliding() || player.getAbilities().flying || player.isSwimming();
      float look = player.getPitch();
      // On foot it stands upright at eye level, unless you look so far up or down that you would not see it there.
      float pitch = free ? Math.max(-60.0F, Math.min(60.0F, look)) : Math.signum(look) * Math.min(32.0F, Math.max(0.0F, Math.abs(look) - 15.0F) * 0.7F);
      float away;
      if (this.followView.get()) {
         // Far enough that most of the line is sung before you reach it.
         away = this.distance.get() + Math.min(this.speed * Math.min(1.6F, (end - start + LEAD_MS) / 1000.0F), FARTHER);
      } else {
         // It will not move, so it goes where you are when its last word is sung.
         double left = Math.max(0.0, start + WorldLyricsPage.singingMs(text, start, end) - this.position) / 1000.0;
         double towards = Math.max(0.0, this.motion.dotProduct(Vec3d.fromPolar(pitch, player.getYaw())));
         away = Math.max(this.distance.get(), Math.min((float)(WorldLyricsPage.CLEAR + towards * left), this.distance.get() + FARTHER));
      }
      // Far lines of a fast flight grow a little, or they would be too small to read.
      float grown = this.size.get() * Math.max(1.0F, away / 12.0F);
      var wanted = new WorldLyricsPage.Place(eye.x, eye.y, eye.z, player.getYaw(), pitch, away, this.sideOffset.get() * Math.max(1.0F, away / 12.0F),
         this.height.get(), 0.52F * grown, this.side);
      if (!this.followView.get() && !free && away > this.distance.get()) {
         // A tall line far ahead would reach into the ground, and be brought closer than it should be.
         wanted = wanted.standing(text, 0.15F - player.getStandingEyeHeight());
      }
      float here = this.room(text, wanted, player, eye);
      boolean taken = this.taken(text, wanted, eye);
      if (here < 0.8F || taken) {
         float there = this.room(text, wanted.other(), player, eye);
         boolean otherTaken = this.taken(text, wanted.other(), eye);
         if (there - (otherTaken ? 0.5F : 0.0F) > here - (taken ? 0.5F : 0.0F) + 0.1F) {
            wanted = wanted.other();
            here = there;
            this.side = -this.side;
         }
      }
      return new WorldLyricsPage(text, here < 1.0F ? wanted.closer(Math.max(0.2F, here * 0.92F)) : wanted, start, end, this.clock, this.wordReveal.get());
   }

   /** Whether a line that is still being sung stands there. */
   private boolean taken(WorldLyricsText text, WorldLyricsPage.Place place, Vec3d eye) {
      WorldLyricsPage page = new WorldLyricsPage(text, place, 0L, 0L, 0.0, false);
      for (WorldLyricsPage old : this.pages) {
         if (!old.leaving() && this.position < old.end() && old.overlaps(page, eye.x, eye.y, eye.z)) {
            return true;
         }
      }
      return false;
   }

   /** How far along its lines of sight the page gets before a block is in the way, 0 to 1. */
   private float room(WorldLyricsText text, WorldLyricsPage.Place place, ClientPlayerEntity player, Vec3d eye) {
      if (this.throughWalls.get()) {
         return 1.0F;
      }
      double[] corners = new WorldLyricsPage(text, place, 0L, 0L, 0.0, false).corners();
      double least = 1.0;
      for (int i = 0; i < corners.length; i += 3) {
         Vec3d corner = new Vec3d(corners[i], corners[i + 1], corners[i + 2]);
         var hit = this.world.raycast(new RaycastContext(eye, corner, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
         if (hit.getType() != HitResult.Type.MISS) {
            least = Math.min(least, hit.getPos().distanceTo(eye) / Math.max(1.0E-3, corner.distanceTo(eye)));
         }
      }
      return (float)least;
   }
}
