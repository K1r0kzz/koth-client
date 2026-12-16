package dev.koth.engine.categories.donutsmp;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.config.StringBase;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.render.QueueCommand;
import dev.koth.engine.utils.ChunkScanScheduler;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.kothsky.ChunkAreaOverlay;
import dev.koth.engine.utils.kothsky.TerrainScannerSession;
import java.util.Set;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.network.packet.Packet;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.ChunkPos;

public final class TerrainScanner extends Module {
   private final BooleanSetting advancedScanner = new BooleanSetting("Advanced Scanner", "Compare the world to terrain predicted from the seed.", false);
   private final StringBase seed = new StringBase("Seed", "World seed for the advanced scanner.", "");
   private final IntegerSetting sensitivity = new IntegerSetting("Sensitivity", "Minimum height of a matching terrain pattern.", 2, 2, 5);
   private final IntegerSetting spreadRadius = new IntegerSetting("Spread Radius", "Chunks around each finding used to cluster results.", 1, 0, 16);
   private final ColorSetting chunkColor = new ColorSetting("Chunk Color", "Color for marked chunks.", 1627389951);
   private final BooleanSetting tracers = new BooleanSetting("Tracers", "Draw a guide to detected areas.", true);
   private final BooleanSetting notifications = new BooleanSetting("Notifications", "Notify when new suspicious areas are detected.", true);
   private final BooleanSetting sound = new BooleanSetting("Sound", "Play a sound when new areas are found.", true);
   private final TerrainScannerSession session = new TerrainScannerSession();
   private Set<Long> visible = Set.of();
   private final ChunkAreaOverlay overlay = new ChunkAreaOverlay();

   public TerrainScanner() {
      super("Terrain Scanner", IconsPngType.DONUTSMP);
      this.addSettings(
         new ConfigSetting[]{
            this.advancedScanner, this.seed, this.sensitivity, this.spreadRadius, this.chunkColor, this.tracers, this.notifications, this.sound
         }
      );
   }

   @Override
   protected void onDisable() {
      this.session.reset();
      this.visible = Set.of();
      this.overlay.clear();
   }

   @Override
   protected void onReset() {
      if (mc.world != null && mc.player != null) {
         ChunkPos center = mc.player.getChunkPos();
         int radius = Math.max(2, Math.min(32, (Integer)mc.options.getViewDistance().getValue() + 1));
         this.session
            .tick(
               mc.world,
               center,
               radius,
               this.spreadRadius.getValue(),
               this.sensitivity.getValue(),
               this.advancedScanner.isEnabled(),
               this.seed.getCurrentText(),
               ChunkScanScheduler.getFpsScaledBudgetNanos(500)
            );

         for (String notice : this.session.drainNotices()) {
            mc.player.sendMessage(Text.literal("[Terrain Scanner] " + notice), false);
         }

         int fresh = this.session.drainFreshCount();
         if (this.notifications.isEnabled() && fresh > 0) {
            DisabledEnabled.getInstance().handleDisabledEnabled("Terrain Scanner", "Suspect chunk scanned", true);
            if (this.sound.isEnabled()) {
               mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F, 1.0F));
            }
         }

         this.visible = this.session.visible();
      } else {
         this.session.reset();
         this.visible = Set.of();
      }
   }

   @Override
   protected void onRender3D(QueueCommand event) {
      if (mc.world != null && mc.player != null) {
         this.overlay.draw(this.visible, this.chunkColor.getColor(), this.tracers.isEnabled());
      }
   }

   public Set<Long> getVisibleChunks() {
      return this.visible;
   }

   public static void onAppliedPacket(Packet<?> packet) {
      if (ModuleRegistry.getModule(TerrainScanner.class) instanceof TerrainScanner scanner && scanner.isEnabled()) {
         scanner.session.onPacket(packet);
      }
   }
}
