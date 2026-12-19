package dev.koth.addon.fx.module.impl.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.koth.addon.fx.module.ClientModule;
import dev.koth.addon.fx.module.ModuleCategory;
import dev.koth.addon.fx.module.setting.BooleanSetting;
import dev.koth.addon.fx.module.setting.ColorSetting;
import dev.koth.addon.fx.module.setting.ModeSetting;
import dev.koth.addon.fx.module.setting.NumberSetting;
import dev.koth.render.Colorway;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.math.Vec3d;

@Environment(EnvType.CLIENT)
public final class HandAuraModule extends ClientModule {
   public static volatile HandAuraModule active;
   /** Seconds between two copies of the silhouette in the trail. */
   private static final float COPY_SECONDS = 0.045F;
   /** Below this speed, in screen heights per second, copies would lie on top of each other; every frame leaves one. */
   private static final float COPY_SPEED = 0.9F;
   private static final String THEME = "Client Theme", CUSTOM = "Custom";
   /** The colour itself and the pale one right at the outline. */
   private static final Map<String, int[]> COLORS = new LinkedHashMap<>();

   static {
      COLORS.put("Ice Blue", new int[]{0x58A6FF, 0xB0FFFA});
      COLORS.put("Purple", new int[]{0x9657FF, 0xE4D2FF});
      COLORS.put("Red", new int[]{0xFF3D4F, 0xFFD2CA});
      COLORS.put("Green", new int[]{0x35DC7A, 0xD4FFDD});
      COLORS.put("Gold", new int[]{0xFFB02E, 0xFFF1C4});
      COLORS.put("White", new int[]{0xC4D2E6, 0xFFFFFF});
   }

   private final ModeSetting color = this.addSetting("color", new ModeSetting("Color", "Ice Blue", "Ice Blue", "Purple", "Red", "Green", "Gold", "White", THEME, CUSTOM));
   private final ColorSetting customColor = this.addSetting("custom-color", new ColorSetting("Custom Color", 0xFF58A6FF));
   private final BooleanSetting glow = this.addSetting("glow", new BooleanSetting("Glow", true));
   private final NumberSetting thickness = this.addSetting("thickness", new NumberSetting("Thickness", 8.0F, 2.0F, 20.0F).step(1.0F));
   private final NumberSetting intensity = this.addSetting("intensity", new NumberSetting("Intensity", 100.0F, 10.0F, 150.0F).step(5.0F));
   private final BooleanSetting smoke = this.addSetting("smoke", new BooleanSetting("Smoke", true));
   private final NumberSetting speed = this.addSetting("speed", new NumberSetting("Speed", 100.0F, 25.0F, 200.0F).step(5.0F));
   private final BooleanSetting trails = this.addSetting("trails", new BooleanSetting("Trails", true));
   private final NumberSetting trailLength = this.addSetting("trail-length", new NumberSetting("Trail Length", 50.0F, 0.0F, 100.0F).step(5.0F));
   private final BooleanSetting inner = this.addSetting("inner-light", new BooleanSetting("Inner Light", true));
   private final HandAuraMotion motion = new HandAuraMotion();
   private long lastFrame;
   /** Seconds of smoke movement; runs with the speed setting, so moving the slider never makes the smoke jump. */
   private double clock;
   private float sinceCopy;

   public HandAuraModule() {
      super("hand-aura", "Hand Aura", "A soft glow around your hand and item, with cold smoke rising from it and light trailing behind as you move.", ModuleCategory.VISUALS);
      this.customColor.visibleWhen(() -> this.color.is(CUSTOM));
      this.thickness.visibleWhen(() -> this.glow.get() || this.smoke.get());
      this.speed.visibleWhen(() -> this.smoke.get() || this.inner.get());
      this.trailLength.visibleWhen(this.trails::get);
   }

   @Override
   protected void onEnable() {
      HandAuraPass.resetFailure();
      this.lastFrame = 0L;
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
      try {
         if (RenderSystem.isOnRenderThread()) {
            HandAuraPass.release();
         } else {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null) {
               mc.execute(HandAuraModule::releaseIfOff);
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private static void releaseIfOff() {
      if (active == null) {
         HandAuraPass.release();
      }
   }

   public static boolean beginCapture() {
      try {
         HandAuraModule module = active;
         return module != null && module.shows() && HandAuraPass.begin();
      } catch (Throwable ignored) {
         return false;
      }
   }

   public static void endCapture(boolean drawn) {
      if (HandAuraPass.end() && drawn) {
         try {
            HandAuraModule module = active;
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc == null || mc.getFramebuffer() == null) {
               return;
            }
            HandAuraPass.compose(module == null ? HandAuraPass.Look.PLAIN : module.look(mc));
         } catch (Throwable ignored) {
         }
      }
   }

   private HandAuraPass.Look look(MinecraftClient mc) {
      long now = System.nanoTime();
      float dt = this.lastFrame == 0L ? 1.0F : (now - this.lastFrame) / 1.0E9F;
      this.lastFrame = now;
      int height = mc.getFramebuffer().textureHeight;
      ClientPlayerEntity player = mc.player;
      if (player != null) {
         float delta = mc.getRenderTickCounter().getTickProgress(false);
         Vec3d velocity = player.getVelocity();
         boolean left = player.getMainArm() == Arm.LEFT;
         this.motion.step(dt, player.getYaw(delta), player.getPitch(delta), player.getHandSwingProgress(delta), 0.0F,
            player.isOnGround() ? velocity.horizontalLength() : 0.0, player.isOnGround() ? 0.0 : velocity.y, player.isSprinting(), left);
      }
      float pace = this.speed.get() / 100.0F;
      this.clock = (this.clock + Math.min(dt, 0.1F) * pace) % 3600.0;
      this.sinceCopy += dt;
      boolean copy = this.sinceCopy >= COPY_SECONDS || Math.hypot(this.motion.velocityX(), this.motion.velocityY()) < COPY_SPEED;
      if (copy) {
         this.sinceCopy = 0.0F;
      }
      int[] tones = this.tones();
      return new HandAuraPass.Look(
         tones[0], tones[1], this.intensity.get() / 100.0F, this.thickness.get() * Math.max(1.0F, height / 1080.0F),
         this.motion.velocityX(), this.motion.velocityY(), this.motion.energy(), (float)this.clock,
         this.trails.get() ? 0.02F + 0.14F * this.trailLength.get() / 100.0F : 0.0F, pace, dt, copy,
         this.glow.get(), this.smoke.get(), this.inner.get()
      );
   }

   private boolean shows() {
      return this.glow.get() || this.trails.get() || this.smoke.get() || this.inner.get();
   }

   private int[] tones() {
      int[] preset = COLORS.get(this.color.get());
      if (preset != null) {
         return preset;
      }
      if (this.color.is(CUSTOM)) {
         int main = this.customColor.argb();
         return new int[]{main, Colorway.mix(main, 0xFFFFFFFF, 0.72F)};
      }
      Colorway theme = Colorway.theme();
      return new int[]{theme.main(), theme.light()};
   }
}
