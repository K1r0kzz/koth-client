package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.interaction.AttackAttemptEvent;
import dev.koth.combatengine.client.event.interaction.BlockBreakingEvent;
import dev.koth.combatengine.client.event.interaction.BlockInteractEvent;
import dev.koth.combatengine.client.event.interaction.EntityAttackEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.RegistryListSetting;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;

public final class AntiTrap extends Module {
   private static BooleanSetting noInteract;
   private static BooleanSetting armorStands;
   private static BooleanSetting itemFrames;
   private static BooleanSetting glowFrames;
   private static BooleanSetting paintings;
   private static BooleanSetting chestMinecarts;
   private static BooleanSetting signs;
   private static BooleanSetting hangingSigns;
   private static RegistryListSetting<Block> blockedBlocks = new AntiTrapBlockSelectionSetting(CatalogText.literal("Blocks"), () -> Registries.BLOCK);

   public AntiTrap() {
      super(new ModuleInfo(CatalogText.literal("Anti Trap"), CatalogText.literal("Helps you to not get trapped"), ModuleCategory.UTILITY));
   }

   @Override
   public void postInitialize() {
      glowFrames.tooltip("Appearance");
   }

   @Subscribe
   private void onHandleInput(HandleInputEvent.Pre event) {
      if (noInteract.getValue() && !this.isOutsideWorld()) {
         if (client.crosshairTarget instanceof BlockHitResult hit) {
            if (this.isBlockedBlock(client.world.getBlockState(hit.getBlockPos()))) {
               HitResult replacement = AntiTrapTargeting.pickPastBlockedBlocks(client, this::isBlockedBlock, this::isBlockedEntityType);
               client.crosshairTarget = replacement;
               client.targetedEntity = replacement instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
            }
         }
      }
   }

   @Subscribe
   private void onAttackAttempt(AttackAttemptEvent event) {
      if (this.isCurrentBlockBlocked()) {
         event.cancel();
      }
   }

   @Subscribe
   private void onBlockBreaking(BlockBreakingEvent.Pre event) {
      if (this.isCurrentBlockBlocked()) {
         event.cancel();
      }
   }

   @Subscribe
   private void onBlockInteract(BlockInteractEvent.Pre event) {
      if (this.isBlockInteractionBlocked(event.getHit())) {
         event.cancel();
      }
   }

   @Subscribe
   private void onEntityAttack(EntityAttackEvent.Pre event) {
      if (this.isEntityInteractionBlocked(event.getTarget())) {
         event.cancel();
      }
   }

   private boolean isCurrentBlockBlocked() {
      if (noInteract.getValue() && !this.isOutsideWorld()) {
         return client.crosshairTarget instanceof BlockHitResult hit ? this.isBlockInteractionBlocked(hit) : false;
      } else {
         return false;
      }
   }

   private boolean isBlockInteractionBlocked(BlockHitResult hit) {
      if (noInteract.getValue() && !this.isOutsideWorld() && hit != null) {
         return hit.getType() != Type.BLOCK ? false : this.isBlockedBlock(client.world.getBlockState(hit.getBlockPos()));
      } else {
         return false;
      }
   }

   private boolean isEntityInteractionBlocked(Entity entity) {
      return noInteract.getValue() && entity != null ? this.isBlockedEntityType(entity.getType()) : false;
   }

   private boolean isBlockedEntityType(EntityType<?> type) {
      if (type == null) {
         return false;
      } else if (armorStands.getValue() && type == EntityType.ARMOR_STAND) {
         return true;
      } else if (itemFrames.getValue() && type == EntityType.ITEM_FRAME) {
         return true;
      } else if (glowFrames.getValue() && type == EntityType.GLOW_ITEM_FRAME) {
         return true;
      } else {
         return paintings.getValue() && type == EntityType.PAINTING ? true : chestMinecarts.getValue() && type == EntityType.CHEST_MINECART;
      }
   }

   public static boolean shouldIgnoreEntity(Entity entity) {
      if (!KothCombatClient.eventsDisabled && KothCombatClient.ModuleManager != null) {
         AntiTrap Module = (AntiTrap)KothCombatClient.ModuleManager.findFeature(AntiTrap.class);
         return Module != null && Module.isEnabled() && noInteract.getValue() ? entity != null && Module.isBlockedEntityType(entity.getType()) : false;
      } else {
         return false;
      }
   }

   private boolean isBlockedBlock(BlockState state) {
      if (state != null && !state.isAir()) {
         if (!signs.getValue() || !state.isIn(BlockTags.STANDING_SIGNS) && !state.isIn(BlockTags.WALL_SIGNS)) {
            return !hangingSigns.getValue() || !state.isIn(BlockTags.CEILING_HANGING_SIGNS) && !state.isIn(BlockTags.WALL_HANGING_SIGNS)
               ? blockedBlocks.isEntrySelected(state.getBlock())
               : true;
         } else {
            return true;
         }
      } else {
         return false;
      }
   }

   public static void appendBootstrapSettings(AntiTrap Module) {
      CatalogSettings.append(Module, noInteract);
      CatalogSettings.append(Module, armorStands);
      CatalogSettings.append(Module, itemFrames);
      CatalogSettings.append(Module, glowFrames);
      CatalogSettings.append(Module, paintings);
      CatalogSettings.append(Module, chestMinecarts);
      CatalogSettings.append(Module, signs);
      CatalogSettings.append(Module, hangingSigns);
      CatalogSettings.append(Module, blockedBlocks);
   }

   public static void assignBootstrapSettings(
      AntiTrap Module,
      BooleanSetting preparedSigns,
      BooleanSetting preparedHangingSigns,
      BooleanSetting preparedGlowFrames,
      BooleanSetting preparedPaintings,
      BooleanSetting preparedChestMinecarts,
      BooleanSetting preparedArmorStands,
      BooleanSetting preparedNoInteract,
      BooleanSetting preparedItemFrames
   ) {
      signs = preparedSigns;
      hangingSigns = preparedHangingSigns;
      glowFrames = preparedGlowFrames;
      paintings = preparedPaintings;
      chestMinecarts = preparedChestMinecarts;
      armorStands = preparedArmorStands;
      noInteract = preparedNoInteract;
      itemFrames = preparedItemFrames;
   }
}
