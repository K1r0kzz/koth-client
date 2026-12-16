package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.mixin.accessor.LivingEntityAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;

public class JumpReset extends Module {
   private static final CharSequence PLAYER_SOURCE = CatalogText.literal("Player");
   private static final CharSequence MOB_SOURCE = CatalogText.literal("Mob");
   private static final CharSequence PROJECTILE_SOURCE = CatalogText.literal("Projectile");
   private static final CharSequence EXPLOSION_SOURCE = CatalogText.literal("Explosion");
   private static final CharSequence FALL_SOURCE = CatalogText.literal("Fall");
   private static final CharSequence FIRE_SOURCE = CatalogText.literal("Fire");
   private static final CharSequence MAGIC_SOURCE = CatalogText.literal("Magic");
   private static final CharSequence OTHER_SOURCE = CatalogText.literal("Other");
   private static final String WEB_TRANSLATION_FRAGMENT = "web";
   private static FloatSetting chance;
   private static MultiChoiceSetting damageSources;
   private static BooleanSetting liquidCheck;
   private static BooleanSetting webCheck;
   private RegistryEntry<DamageType> lastDamageType;

   public JumpReset() {
      super(
         new ModuleInfo(
            CatalogText.literal("Jump Reset"), CatalogText.literal("Automatically jumps on knockback to reduce incoming velocity"), ModuleCategory.MOVEMENT
         )
      );
   }

   public static void appendBootstrapSettings(JumpReset Module) {
      CatalogSettings.append(Module, chance);
      CatalogSettings.append(Module, damageSources);
      CatalogSettings.append(Module, liquidCheck);
      CatalogSettings.append(Module, webCheck);
   }

   public static void assignBootstrapSettings(
      JumpReset Module,
      MultiChoiceSetting preparedDamageSources,
      FloatSetting preparedChance,
      BooleanSetting preparedWebCheck,
      BooleanSetting preparedLiquidCheck
   ) {
      damageSources = preparedDamageSources;
      chance = preparedChance;
      webCheck = preparedWebCheck;
      liquidCheck = preparedLiquidCheck;
   }

   @Override
   public void postInitialize() {
      damageSources.setSelected(CatalogText.literal("Player"), true);
      damageSources.setSelected(CatalogText.literal("Mob"), true);
      damageSources.setSelected(CatalogText.literal("Projectile"), false);
      damageSources.setSelected(CatalogText.literal("Explosion"), false);
   }

   @Subscribe
   public void onDamagePacket(PacketReceiveEvent event) {
      if (event.getPacket() instanceof EntityDamageS2CPacket damage) {
         if (client.player != null && damage.entityId() == client.player.getId()) {
            this.lastDamageType = damage.sourceType();
         }
      }
   }

   @Subscribe
   public void onPlayerInput(PlayerInputEvent event) {
      if (!this.isOutsideWorld() && client.player != null) {
         if (client.player.hurtTime == ((LivingEntityAccessor)client.player).getMaxHurtTime() - 1) {
            if (client.player.isOnGround()) {
               if (this.isDamageSourceAllowed()) {
                  if (this.passesJumpChecks()) {
                     event.jump = true;
                  }
               }
            }
         }
      }
   }

   private boolean isDamageSourceAllowed() {
      if (this.lastDamageType == null || !damageSources.getOptions().values().stream().anyMatch(selected -> selected)) {
         return true;
      } else if (this.lastDamageType.matchesKey(DamageTypes.PLAYER_ATTACK)) {
         return damageSources.isSelected(PLAYER_SOURCE);
      } else if (this.lastDamageType.matchesKey(DamageTypes.MOB_ATTACK) || this.lastDamageType.matchesKey(DamageTypes.MOB_ATTACK_NO_AGGRO)) {
         return damageSources.isSelected(MOB_SOURCE);
      } else if (this.lastDamageType.matchesKey(DamageTypes.ARROW)
         || this.lastDamageType.matchesKey(DamageTypes.TRIDENT)
         || this.lastDamageType.matchesKey(DamageTypes.MOB_PROJECTILE)
         || this.lastDamageType.matchesKey(DamageTypes.FIREBALL)
         || this.lastDamageType.matchesKey(DamageTypes.WITHER_SKULL)
         || this.lastDamageType.matchesKey(DamageTypes.WIND_CHARGE)
         || this.lastDamageType.matchesKey(DamageTypes.THROWN)
         || this.lastDamageType.matchesKey(DamageTypes.SPIT)
         || this.lastDamageType.matchesKey(DamageTypes.FIREWORKS)
         || this.lastDamageType.matchesKey(DamageTypes.UNATTRIBUTED_FIREBALL)
         || this.lastDamageType.matchesKey(DamageTypes.SPEAR)) {
         return damageSources.isSelected(PROJECTILE_SOURCE);
      } else if (this.lastDamageType.matchesKey(DamageTypes.EXPLOSION) || this.lastDamageType.matchesKey(DamageTypes.PLAYER_EXPLOSION)) {
         return damageSources.isSelected(EXPLOSION_SOURCE);
      } else if (this.lastDamageType.matchesKey(DamageTypes.FALL) || this.lastDamageType.matchesKey(DamageTypes.ENDER_PEARL)) {
         return damageSources.isSelected(FALL_SOURCE);
      } else if (this.lastDamageType.matchesKey(DamageTypes.IN_FIRE)
         || this.lastDamageType.matchesKey(DamageTypes.ON_FIRE)
         || this.lastDamageType.matchesKey(DamageTypes.LAVA)
         || this.lastDamageType.matchesKey(DamageTypes.HOT_FLOOR)
         || this.lastDamageType.matchesKey(DamageTypes.CAMPFIRE)) {
         return damageSources.isSelected(FIRE_SOURCE);
      } else {
         return !this.lastDamageType.matchesKey(DamageTypes.MAGIC)
               && !this.lastDamageType.matchesKey(DamageTypes.INDIRECT_MAGIC)
               && !this.lastDamageType.matchesKey(DamageTypes.WITHER)
            ? damageSources.isSelected(OTHER_SOURCE)
            : damageSources.isSelected(MAGIC_SOURCE);
      }
   }

   private boolean passesJumpChecks() {
      if (!(Math.random() * 100.0 <= chance.getValue())) {
         return false;
      } else {
         return !liquidCheck.getValue() || !client.player.isTouchingWater() && !client.player.isInLava()
            ? !webCheck.getValue() || !client.world.getBlockState(client.player.getBlockPos()).getBlock().getTranslationKey().contains("web")
            : false;
      }
   }
}
