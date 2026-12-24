package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;

import dev.koth.visuals.render.zoom.ZoomLens;
public final class Zoom extends Module {
   public final ModeSetting activation;
   public final NumberSetting factor;
   public final NumberSetting duration;
   public final NumberSetting releaseDuration;
   public final NumberSetting scrollSpeed;
   public final NumberSetting sensitivity;
   public final BooleanSetting smooth;
   public final BooleanSetting scroll;
   public final BooleanSetting invertScroll;
   public final BooleanSetting remember;
   public final BooleanSetting autoSensitivity;
   public final BooleanSetting hideHand;
   public final BooleanSetting indicator;
   private final ZoomLens lens = new ZoomLens();
   private ClientWorld level;
   private long lastFrame;
   private int previousKey = -1;
   private String previousMode = "";

   public Zoom() {
      super("zoom", "Zoom", "A smooth lens, one key away", "zoom-in", ModuleCategory.RENDER);
      this.setKey(67);
      this.enabledByDefault();
      this.section("Controls");
      this.activation = this.mode("activation", "Activation", "Hold the key or click to toggle", "Hold", new String[]{"Hold", "Toggle"});
      this.factor = this.number("factor", "Zoom amount", "Starting magnification", 4.0, 1.25, 32.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
      this.section("Animation");
      this.smooth = this.bool("smooth", "Smooth zoom", "Ease gently into and out of focus", true);
      this.duration = this.number("duration", "Zoom in", "Time to settle into focus", 240.0, 80.0, 800.0, 10.0, NumberSetting.NumberFormat.unit(" ms"));
      this.duration.visibleWhen(this.smooth::enabled);
      this.releaseDuration = this.number(
         "release_duration", "Zoom out", "Time to return to your normal view", 180.0, 80.0, 800.0, 10.0, NumberSetting.NumberFormat.unit(" ms")
      );
      this.releaseDuration.visibleWhen(this.smooth::enabled);
      this.section("Scroll wheel");
      this.scroll = this.bool("scroll", "Scroll to adjust", "Fine-tune zoom without changing slots", true);
      this.scrollSpeed = this.number("scroll_speed", "Scroll step", "Magnification change per wheel notch", 0.15, 0.02, 0.5, 0.01, NumberSetting.NumberFormat.PERCENT);
      this.scrollSpeed.visibleWhen(this.scroll::enabled);
      this.invertScroll = this.bool("invert_scroll", "Reverse scroll", "Scroll down to move closer", false);
      this.invertScroll.visibleWhen(this.scroll::enabled);
      this.remember = this.bool("remember", "Remember zoom", "Keep your scrolled amount for next time", false);
      this.remember.visibleWhen(this.scroll::enabled);
      this.section("Camera & display");
      this.autoSensitivity = this.bool("auto_sensitivity", "Adaptive sensitivity", "Keep aiming precise at every distance", true);
      this.sensitivity = this.number("sensitivity", "Aim speed", "Fine-tune mouse speed while zoomed", 1.0, 0.1, 2.0, 0.05, NumberSetting.NumberFormat.PERCENT);
      this.sensitivity.visibleWhen(this.autoSensitivity::enabled);
      this.hideHand = this.bool("hide_hand", "Hide hand", "Keep held items out of the view", true);
      this.indicator = this.bool("indicator", "Zoom indicator", "A small magnification readout", true);
   }

   @Override
   public boolean keybindToggles() {
      return false;
   }

   @Override
   protected void onDisable() {
      this.lens.reset();
   }

   private boolean available(MinecraftClient client) {
      return this.enabled()
         && this.key() != -1
         && client.world != null
         && client.player != null
         && client.player.isAlive()
         && client.currentScreen == null
         && client.getOverlay() == null
         && client.isWindowFocused()
         && client.mouse.isCursorLocked();
   }

   private boolean syncContext(MinecraftClient client) {
      if (client.world != this.level || this.key() != this.previousKey || !this.activation.get().equals(this.previousMode)) {
         this.lens.reset();
         this.level = client.world;
         this.previousKey = this.key();
         this.previousMode = this.activation.get();
      }

      boolean available = this.available(client);
      if (!available) {
         this.lens.cancel();
      }

      if (client.world == null || client.player == null || !client.isWindowFocused()) {
         this.lens.reset();
      }

      return available;
   }

   public void onKey(int key, int action) {
      boolean syncContext = this.syncContext(MinecraftClient.getInstance());
      if (key == this.key() && key != -1) {
         if (action == 0) {
            this.lens.release(this.activation.is("Toggle"));
         } else if (action == 1 && syncContext) {
            this.lens.press(this.activation.is("Toggle"), this.factor.get());
         }
      }
   }

   public boolean onScroll(double value, double scrollValue) {
      if (this.syncContext(MinecraftClient.getInstance()) && this.lens.active() && this.scroll.enabled()) {
         double scrollClient = scrollValue == 0.0 ? -value : scrollValue;
         if (Double.isFinite(scrollClient) && scrollClient != 0.0) {
            this.lens.scroll(this.invertScroll.enabled() ? -scrollClient : scrollClient, this.scrollSpeed.get());
            if (this.remember.enabled()) {
               this.factor.set(this.lens.targetFactor());
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public void frame() {
      MinecraftClient client = MinecraftClient.getInstance();
      this.syncContext(client);
      long lastFrame = System.nanoTime();
      double deltaLastFrame = this.lastFrame == 0L ? 0.0 : Math.max(0.0, (lastFrame - this.lastFrame) / 1.0E9);
      this.lastFrame = lastFrame;
      double seconds = !this.smooth.enabled() ? 0.0 : (this.lens.active() ? this.duration.get() : this.releaseDuration.get()) / 1000.0;
      this.lens.advance(deltaLastFrame, seconds);
   }

   public double magnification() {
      return this.lens.factor();
   }

   public boolean active() {
      return this.lens.active();
   }

   public float presence() {
      return (float)Math.min(1.0, Math.log(this.magnification()) / Math.log(1.25));
   }

   public boolean hidesHand() {
      return this.hideHand.enabled() && this.magnification() > 1.01;
   }

   public double mouseScale() {
      return this.autoSensitivity.enabled() && !(this.magnification() <= 1.0)
         ? (1.0 + (this.sensitivity.get() - 1.0) * this.presence()) / this.magnification()
         : 1.0;
   }
}
