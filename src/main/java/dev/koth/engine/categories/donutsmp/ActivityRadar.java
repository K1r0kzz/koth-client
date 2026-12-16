package dev.koth.engine.categories.donutsmp;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.render.QueueCommand;
import dev.koth.engine.utils.ChunkScanScheduler;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.kothsky.ActivityRadarSession;
import dev.koth.engine.utils.kothsky.ChunkAreaOverlay;
import java.util.Set;
import net.minecraft.network.packet.Packet;

public final class ActivityRadar extends Module {
   private final EnumSetting method = new EnumSetting("Method", "Choose the detection method.", "Classic", "Classic", "ANBS+ Scan");
   private final IntegerSetting simulation = new IntegerSetting("Simulation Distance", "Evidence propagation radius in chunks.", 5, 2, 16);
   private final IntegerSetting sensitivity = new IntegerSetting("Sensitivity", "Minimum evidence for a detection.", 6, 1, 20);
   private final BooleanSetting kelp = new BooleanSetting("Kelp", "Use kelp growth evidence.", true);
   private final BooleanSetting caveVines = new BooleanSetting("Cave Vines", "Use cave vine growth evidence.", true);
   private final BooleanSetting vines = new BooleanSetting("Vines", "Use vine growth evidence.", true);
   private final BooleanSetting bamboo = new BooleanSetting("Bamboo", "Use bamboo growth evidence.", true);
   private final BooleanSetting cocoa = new BooleanSetting("Cocoa", "Use cocoa growth evidence.", true);
   private final BooleanSetting nests = new BooleanSetting("Bee Nests", "Use bee nest growth evidence.", true);
   private final ColorSetting color = new ColorSetting("Chunk Color", "Color for activity detections.", 1627325444);
   private final BooleanSetting tracers = new BooleanSetting("Tracers", "Draw a guide to detected areas.", true);
   private final BooleanSetting detectMined = new BooleanSetting("Detect Mined Clusters", "Detect mined amethyst geodes.", false);
   private final ColorSetting minedColor = new ColorSetting("Mined Color", "Color for mined geodes.", 1621511679);
   private final ActivityRadarSession session = new ActivityRadarSession();
   private final ChunkAreaOverlay overlay = new ChunkAreaOverlay();
   private final ChunkAreaOverlay minedOverlay = new ChunkAreaOverlay();

   public ActivityRadar() {
      super("Activity Radar", IconsPngType.DONUTSMP);
      this.addSettings(
         new ConfigSetting[]{
            this.method,
            this.simulation,
            this.sensitivity,
            this.kelp,
            this.caveVines,
            this.vines,
            this.bamboo,
            this.cocoa,
            this.nests,
            this.color,
            this.tracers,
            this.detectMined,
            this.minedColor
         }
      );
   }

   @Override
   protected void onDisable() {
      this.session.reset();
      this.overlay.clear();
      this.minedOverlay.clear();
   }

   @Override
   protected void onReset() {
      if (mc.world != null && mc.player != null) {
         int mask = 1
            | (this.kelp.isEnabled() ? 2 : 0)
            | (this.caveVines.isEnabled() ? 4 : 0)
            | (this.vines.isEnabled() ? 8 : 0)
            | (this.bamboo.isEnabled() ? 16 : 0)
            | (this.cocoa.isEnabled() ? 32 : 0)
            | (this.nests.isEnabled() ? 64 : 0);
         this.session
            .tick(
               mc.world,
               mc.player.getChunkPos(),
               mc.options.getClampedViewDistance() + 1,
               this.simulation.getValue(),
               mask,
               this.method.getCurrentOption().equals("ANBS+ Scan"),
               this.detectMined.isEnabled(),
               this.sensitivity.getValue(),
               ChunkScanScheduler.getFpsScaledBudgetNanos(500)
            );
      } else {
         this.session.reset();
      }
   }

   @Override
   protected void onRender3D(QueueCommand event) {
      if (mc.world != null && mc.player != null) {
         this.overlay.draw(this.session.visible().keySet(), this.color.getColor(), this.tracers.isEnabled());
         this.minedOverlay
            .draw((Set<Long>)(this.detectMined.isEnabled() ? this.session.mined() : Set.of()), this.minedColor.getColor(), this.tracers.isEnabled());
      }
   }

   public static void onAppliedPacket(Packet<?> packet) {
      if (ModuleRegistry.getModule(ActivityRadar.class) instanceof ActivityRadar radar && radar.isEnabled()) {
         radar.session.onPacket(mc.world, packet);
      }
   }
}
