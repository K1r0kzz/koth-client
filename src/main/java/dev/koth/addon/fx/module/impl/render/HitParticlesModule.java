package dev.koth.addon.fx.module.impl.render;

import dev.koth.addon.fx.event.EventPriority;
import dev.koth.addon.fx.event.Stage;
import dev.koth.addon.fx.event.impl.PlayerAttackEntityEvent;
import dev.koth.addon.fx.module.ClientModule;
import dev.koth.addon.fx.module.ModuleCategory;
import dev.koth.addon.fx.module.setting.BooleanSetting;
import dev.koth.addon.fx.module.setting.ColorSetting;
import dev.koth.addon.fx.module.setting.ModeSetting;
import dev.koth.addon.fx.module.setting.NumberSetting;
import dev.koth.addon.fx.util.MobilePerformance;
import dev.koth.render.Colorway;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public final class HitParticlesModule extends ClientModule {
   private static final Logger LOGGER = LoggerFactory.getLogger("KothVisuals");
   /** The module's own particles; the other types are Minecraft's. */
   private static final Set<String> OWN = Set.of("Points", "Stars", "Orbit", "Shards");
   private final ModeSetting type = this.addSetting(
      "type", new ModeSetting("Type", "Points", "Points", "Stars", "Orbit", "Shards", "Crit", "Magic Crit", "Spark", "Flame", "Soul Flame", "End Rod", "Totem", "Heart", "Dust")
   );
   private final NumberSetting amount = this.addSetting("amount", new NumberSetting("Amount", 110.0F, 1.0F, 300.0F).step(1.0F));
   private final ModeSetting colorway = this.addSetting("colorway", new ModeSetting("Colorway", Colorway.DEFAULT, Colorway.NAMES.toArray(String[]::new)));
   private final ColorSetting firstColor = this.addSetting("color-1", new ColorSetting("Colour 1", 0xFF8E45F7));
   private final ColorSetting secondColor = this.addSetting("color-2", new ColorSetting("Colour 2", 0xFF5A2BD8));
   private final ColorSetting lightColor = this.addSetting("color-3", new ColorSetting("Colour 3", 0xFFDCC9FF));
   private final NumberSetting size = this.addSetting("size", new NumberSetting("Size", 100.0F, 40.0F, 250.0F).step(5.0F));
   private final NumberSetting glow = this.addSetting("glow", new NumberSetting("Glow", 50.0F, 0.0F, 100.0F).step(5.0F));
   private final NumberSetting lifetime = this.addSetting("lifetime", new NumberSetting("Lifetime", 0.8F, 0.3F, 3.0F).step(0.1F));
   private final NumberSetting speed = this.addSetting("speed", new NumberSetting("Speed", 100.0F, 25.0F, 250.0F).step(5.0F));
   private final NumberSetting gravity = this.addSetting("gravity", new NumberSetting("Gravity", 2.0F, -4.0F, 12.0F).step(0.5F));
   private final NumberSetting critBoost = this.addSetting("crit-boost", new NumberSetting("Crit Boost", 60.0F, 0.0F, 150.0F).step(10.0F));
   private final BooleanSetting collide = this.addSetting("collide", new BooleanSetting("Collide With Blocks", true));
   private final BooleanSetting throughWalls = this.addSetting("through-walls", new BooleanSetting("Through Walls", false));
   private final NumberSetting spread = this.addSetting("spread", new NumberSetting("Spread", 1.0F, 0.25F, 3.0F).step(0.25F));
   private final ModeSetting origin = this.addSetting("origin", new ModeSetting("Origin", "Impact", "Impact", "Body"));
   private final BooleanSetting onlyCrits = this.addSetting("only-crits", new BooleanSetting("Only Crits", false));
   private final ModeSetting targets = this.addSetting("targets", new ModeSetting("Targets", "Living", "Living", "Players", "All"));
   private final ModeSetting dustColorMode = this.addSetting("dust-color-mode", new ModeSetting("Color", "Accent", "Custom", "Accent"));
   private final ColorSetting dustColor = this.addSetting("dust-color", new ColorSetting("Custom Color", -657929));
   private final NumberSetting dustSize = this.addSetting("dust-size", new NumberSetting("Dust Size", 1.0F, 0.5F, 2.0F).step(0.1F));
   private final Random random = Random.create();
   private final HitParticleField field = new HitParticleField();
   private final HitParticleField.Burst burst = new HitParticleField.Burst();
   private final HitParticleRenderer renderer = new HitParticleRenderer();
   private final BlockPos.Mutable block = new BlockPos.Mutable();
   /** Who the Orbit bursts turn around, by burst. */
   private final Map<Integer, Entity> followed = new HashMap<>();
   private ClientWorld world;
   private long lastFrame;
   private boolean broken;

   public HitParticlesModule() {
      super("hit-particles", "Hit Particles", "Bursts of glowing points where your hits land, in the colours you pick.", ModuleCategory.VISUALS);
      WorldRenderEvents.END_MAIN.register(context -> this.onRender());
      for (ColorSetting colour : new ColorSetting[]{this.firstColor, this.secondColor, this.lightColor}) {
         colour.visibleWhen(() -> this.own() && this.colorway.is(Colorway.CUSTOM));
      }
      for (var setting : new dev.koth.addon.fx.module.setting.Setting[]{this.colorway, this.size, this.glow, this.lifetime, this.speed, this.critBoost, this.throughWalls}) {
         setting.visibleWhen(this::own);
      }
      this.gravity.visibleWhen(() -> this.own() && !this.type.is("Orbit"));
      this.collide.visibleWhen(() -> this.own() && !this.type.is("Orbit"));
      this.origin.visibleWhen(() -> !this.type.is("Orbit"));
      this.dustColorMode.visibleWhen(() -> this.type.is("Dust"));
      this.dustColor.visibleWhen(() -> this.type.is("Dust") && this.dustColorMode.is("Custom"));
      this.dustSize.visibleWhen(() -> this.type.is("Dust"));
   }

   @Override
   protected void onEnable() {
      this.on(PlayerAttackEntityEvent.TYPE, Stage.PRE, EventPriority.LOWEST, this::onAttack);
      this.broken = false;
      this.lastFrame = 0L;
      this.field.seed(System.nanoTime());
   }

   @Override
   protected void onDisable() {
      MinecraftClient.getInstance().execute(() -> {
         this.clear();
         this.renderer.close();
      });
   }

   private boolean own() {
      return OWN.contains(this.type.get());
   }

   private void clear() {
      this.field.clear();
      this.followed.clear();
   }

   /** After the world's solid things are drawn. The visuals' own Render3DEvent comes before the game clears the screen. */
   private void onRender() {
      if (!this.isEnabled()) {
         return;
      }
      MinecraftClient mc = MinecraftClient.getInstance();
      long now = System.nanoTime();
      float seconds = this.lastFrame == 0L ? 0.0F : (now - this.lastFrame) / 1.0E9F;
      this.lastFrame = now;
      if (mc.world != this.world) {
         this.world = mc.world;
         this.clear();
      }
      if (this.broken || this.world == null || this.field.count() == 0) {
         return;
      }
      float partialTick = mc.getRenderTickCounter().getTickProgress(false);
      try {
         this.followed.entrySet().removeIf(entry -> {
            Entity target = entry.getValue();
            if (target.isRemoved()) {
               return true;
            }
            Vec3d at = target.getLerpedPos(partialTick);
            this.field.follow(entry.getKey(), at.x, at.y + target.getHeight() * 0.5, at.z);
            return false;
         });
         if (!mc.isPaused()) {
            this.field.advance(seconds, this.collide.get() ? this::solid : null);
         }
         if (this.field.count() == 0) {
            this.followed.clear();
         }
         this.renderer.draw(this.field, this.throughWalls.get());
      } catch (Throwable error) {
         this.broken = true;
         this.clear();
         LOGGER.warn("Hit Particles could not be drawn and stay off until the module is switched on again", error);
      }
   }

   private boolean solid(double x, double y, double z) {
      return this.world.getBlockState(this.block.set(x, y, z)).isSolidBlock(this.world, this.block);
   }

   private void spawnOwn(MinecraftClient mc, ClientPlayerEntity player, Entity target) {
      boolean critical = isCritical(player, target), body = this.origin.is("Body"), orbit = this.type.is("Orbit");
      Box box = target.getBoundingBox();
      Vec3d centre = box.getCenter(), impact = impactPoint(mc, player, target, box);
      Vec3d away = centre.subtract(player.getEyePos()).normalize();
      Vec3d from = orbit || body ? centre : impact.subtract(away.multiply(0.08));
      Colorway way = Colorway.of(this.colorway.get(), () -> new Colorway(this.firstColor.argb(), this.secondColor.argb(), this.lightColor.argb()));
      HitParticleField.Burst b = this.burst;
      b.type = this.type.get();
      b.amount = MobilePerformance.particles(Math.round(this.amount.get() * (critical ? 1 + this.critBoost.get() / 100.0F : 1)), 3);
      b.size = this.size.get() / 100.0F;
      b.spread = this.spread.get();
      b.lifetime = this.lifetime.get();
      b.speed = this.speed.get() / 100.0F;
      b.gravity = this.gravity.get();
      b.glow = this.glow.get() / 100.0F;
      b.crit = critical;
      b.light = way.light();
      b.ramp = ramp(way);
      b.x = from.x;
      b.y = from.y;
      b.z = from.z;
      b.awayX = (float)away.x;
      b.awayY = (float)away.y;
      b.awayZ = (float)away.z;
      b.boxX = body && !orbit ? (float)box.getLengthX() * 0.4F : 0;
      b.boxY = body && !orbit ? (float)box.getLengthY() * 0.4F : 0;
      b.boxZ = body && !orbit ? (float)box.getLengthZ() * 0.4F : 0;
      b.targetRadius = (float)box.getLengthX() * 0.5F;
      b.targetHeight = (float)box.getLengthY();
      b.impactAngle = (float)Math.atan2(impact.z - centre.z, impact.x - centre.x);
      int id = this.field.burst(b);
      this.followed.remove(id);
      if (orbit) {
         this.followed.put(id, target);
      }
   }

   /** Colours over a point's life: born in the light colour, most of its life in the main one, gone in the second. */
   private static int[] ramp(Colorway way) {
      int[] ramp = new int[HitParticleField.RAMP];
      for (int i = 0; i < ramp.length; i++) {
         float t = i / (ramp.length - 1.0F);
         ramp[i] = t < 0.16F ? Colorway.mix(Colorway.mix(way.light(), way.main(), 0.35F), way.main(), t / 0.16F) : Colorway.mix(way.main(), way.second(), Math.max(0.0F, (t - 0.38F) / 0.62F));
      }
      return ramp;
   }

   private void onAttack(PlayerAttackEntityEvent event) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.isOnThread()) {
         ClientPlayerEntity player = mc.player;
         ClientWorld level = mc.world;
         Entity target = event.target;
         if (player != null && level != null && target != null && target != player) {
            if (target.isAttackable() && this.accepts(target)) {
               if (!this.onlyCrits.get() || isCritical(player, target)) {
                  if (this.own()) {
                     this.spawnOwn(mc, player, target);
                  } else {
                     this.spawnBurst(mc, level, player, target);
                  }
               }
            }
         }
      }
   }

   private boolean accepts(Entity target) {
      return switch (this.targets.get()) {
         case "Players" -> target instanceof PlayerEntity;
         case "All" -> true;
         default -> target instanceof LivingEntity;
      };
   }

   static boolean isCritical(ClientPlayerEntity player, Entity target) {
      return player.getAttackCooldownProgress(0.5F) > 0.9F
         && player.fallDistance > 0.0
         && !player.isOnGround()
         && !player.isClimbing()
         && !player.isTouchingWater()
         && !player.hasBlindnessEffect()
         && !player.hasVehicle()
         && !player.isSprinting()
         && target instanceof LivingEntity;
   }

   private void spawnBurst(MinecraftClient mc, ClientWorld level, ClientPlayerEntity player, Entity target) {
      HitParticlesModule.Burst burst = this.burst();
      Box box = target.getBoundingBox();
      Vec3d center = box.getCenter();
      boolean body = this.origin.is("Body");
      Vec3d impact = body ? null : impactPoint(mc, player, target, box);
      Vec3d fallbackOut = player.getRotationVector().negate();
      double spreadScale = this.spread.get();
      double jitter = burst.jitter() * spreadScale;
      int count = MobilePerformance.particles(Math.min(this.amount.getInt(), 60), 3);

      for (int i = 0; i < count; i++) {
         Vec3d from = body ? this.randomPointIn(box) : impact;
         Vec3d out = from.subtract(center);
         out = out.lengthSquared() < 1.0E-6 ? fallbackOut : out.normalize();
         Vec3d dir = out.multiply(0.8).add(this.randomUnit()).add(0.0, 0.25, 0.0).normalize();
         double speed = burst.speed() * spreadScale * (0.6 + 0.4 * this.random.nextDouble());
         level.addParticleClient(
            burst.particle(),
            true,
            false,
            from.x + this.random.nextGaussian() * jitter,
            from.y + this.random.nextGaussian() * jitter,
            from.z + this.random.nextGaussian() * jitter,
            dir.x * speed,
            dir.y * speed,
            dir.z * speed
         );
      }
   }

   private HitParticlesModule.Burst burst() {
      return switch (this.type.get()) {
         case "Magic Crit" -> new HitParticlesModule.Burst(ParticleTypes.ENCHANTED_HIT, 0.8, 0.1);
         case "Spark" -> new HitParticlesModule.Burst(ParticleTypes.ELECTRIC_SPARK, 0.16, 0.1);
         case "Flame" -> new HitParticlesModule.Burst(ParticleTypes.FLAME, 0.035, 0.12);
         case "Soul Flame" -> new HitParticlesModule.Burst(ParticleTypes.SOUL_FIRE_FLAME, 0.035, 0.12);
         case "End Rod" -> new HitParticlesModule.Burst(ParticleTypes.END_ROD, 0.09, 0.1);
         case "Totem" -> new HitParticlesModule.Burst(ParticleTypes.TOTEM_OF_UNDYING, 0.45, 0.1);
         case "Heart" -> new HitParticlesModule.Burst(ParticleTypes.HEART, 0.0, 0.35);
         case "Dust" -> new HitParticlesModule.Burst(new DustParticleEffect(this.dustRgb(), this.dustSize.get()), 1.0, 0.3);
         default -> new HitParticlesModule.Burst(ParticleTypes.CRIT, 0.8, 0.1);
      };
   }

   private int dustRgb() {
      int argb = this.dustColorMode.is("Accent") ? CosmeticAccent.argb() : this.dustColor.argb();
      return argb & 16777215;
   }

   private static Vec3d impactPoint(MinecraftClient mc, ClientPlayerEntity player, Entity target, Box box) {
      if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() == target) {
         return hit.getPos();
      } else {
         Vec3d eye = player.getEyePos();
         return new Vec3d(
            MathHelper.clamp(eye.x, box.minX, box.maxX),
            MathHelper.clamp(eye.y, box.minY, box.maxY),
            MathHelper.clamp(eye.z, box.minZ, box.maxZ)
         );
      }
   }

   private Vec3d randomPointIn(Box box) {
      return new Vec3d(
         box.minX + box.getLengthX() * (0.1 + 0.8 * this.random.nextDouble()),
         box.minY + box.getLengthY() * (0.1 + 0.8 * this.random.nextDouble()),
         box.minZ + box.getLengthZ() * (0.1 + 0.8 * this.random.nextDouble())
      );
   }

   private Vec3d randomUnit() {
      Vec3d v = new Vec3d(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian());
      return v.lengthSquared() < 1.0E-9 ? new Vec3d(0.0, 1.0, 0.0) : v.normalize();
   }

   @Environment(EnvType.CLIENT)
   private record Burst(ParticleEffect particle, double speed, double jitter) {
   }
}
