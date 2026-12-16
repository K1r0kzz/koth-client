package dev.koth.engine.categories.combat;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.config.RangeSetting;
import dev.koth.engine.entity.ClientThreadUtils;
import dev.koth.engine.inventory.BlockEntityUtils;
import dev.koth.engine.inventory.SelectedInventoryUtils;
import dev.koth.engine.mixins.AccessorClientPlayerInteractionManager;
import dev.koth.engine.utils.AnchorMacroUtils;
import dev.koth.engine.world.BoxLengthUtils;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

final class KothSafeAnchorLegit {
   private static final MinecraftClient mc = MinecraftClient.getInstance();
   final BooleanSetting onlyOwn = new BooleanSetting("Legit Only Own", "Cover only your own anchors.", true);
   final DoubleSetting minDamage = new DoubleSetting("Legit Min Damage", "Minimum estimated anchor damage before covering.", 5.0, 0.0, 30.0, 0.5);
   final DoubleSetting maxDamage = new DoubleSetting("Legit Max Damage", "Maximum estimated damage with the cover.", 5.0, 0.0, 30.0, 0.5);
   final EnumSetting when = new EnumSetting("Legit When", "Place cover before or after charging.", "Before Charge", "Before Charge", "After Charge");
   final RangeSetting delay = new RangeSetting("Legit Delay", "Random delay before placing cover (ms).", 20.0, 100.0, 0.0, 500.0, 1.0);
   final EnumSetting swap = new EnumSetting("Legit Swap", "How to select the cover block.", "None", "None", "Normal", "Silent");
   final EnumSetting block = new EnumSetting("Legit Block", "Cover material.", "Glowstone", "Glowstone", "Obsidian");
   final IntegerSetting limit = new IntegerSetting("Legit Limit", "Maximum cover blocks per anchor.", 1, 1, 5);
   private final Set<BlockPos> own = new HashSet<>();
   private final Map<BlockPos, Integer> placements = new HashMap<>();
   private final KothAnchorTiming timer = new KothAnchorTiming();
   private BlockPos anchor;
   private ClientWorld world;
   private int originalSlot = -1;
   private int selectedSlot = -1;
   private BlockHitResult pending;
   private BlockPos pendingAnchor;
   private Item pendingItem;
   private boolean interacted;
   private int previousCharges;
   private BlockPos lastAttemptCover;
   private long lastAttemptMs;

   ConfigSetting[] settings() {
      return new ConfigSetting[]{this.onlyOwn, this.minDamage, this.maxDamage, this.when, this.delay, this.swap, this.block, this.limit};
   }

   void stop() {
      this.restore();
      this.reset();
   }

   void reset() {
      this.own.clear();
      this.placements.clear();
      this.anchor = null;
      this.pending = null;
      this.originalSlot = this.selectedSlot = -1;
      this.interacted = false;
      this.previousCharges = 0;
      this.lastAttemptCover = null;
      this.lastAttemptMs = 0L;
      this.world = mc.world;
   }

   void blockUpdate(BlockUpdateS2CPacket update) {
      if (!update.getState().isOf(Blocks.RESPAWN_ANCHOR)) {
         this.own.remove(update.getPos());
         this.placements.remove(update.getPos());
         if (update.getPos().equals(this.anchor)) {
            this.anchor = null;
            this.previousCharges = 0;
         }
      }
   }

   void packet(PlayerInteractBlockC2SPacket packet) {
      if (mc.player != null && mc.world != null && mc.player.getStackInHand(packet.getHand()).isOf(Items.RESPAWN_ANCHOR)) {
         BlockHitResult hit = packet.getBlockHitResult();
         BlockPos clicked = hit.getBlockPos();
         BlockState state = mc.world.getBlockState(clicked);
         BlockPos pos = (!state.isOf(Blocks.RESPAWN_ANCHOR) && !state.isOf(Blocks.FIRE) && !state.isOf(Blocks.SHORT_GRASS)
               ? clicked.offset(hit.getSide())
               : clicked)
            .toImmutable();
         if (!state.isOf(Blocks.RESPAWN_ANCHOR)) {
            this.placements.remove(pos);
         }

         if (!pos.equals(this.anchor) || !state.isOf(Blocks.RESPAWN_ANCHOR)) {
            this.lastAttemptCover = null;
         }

         this.own.add(pos);
         this.anchor = pos;
         this.previousCharges = 0;
         this.armTimer();
      }
   }

   private void armTimer() {
      this.timer.arm(System.currentTimeMillis(), this.delay.getMin(), this.delay.getMax(), ThreadLocalRandom.current().nextDouble());
   }

   private void updateChargeClock(int charges) {
      if (charges > 0 && this.previousCharges == 0) {
         this.armTimer();
      }

      this.previousCharges = charges;
   }

   boolean protects(BlockPos pos) {
      if (pos != null
         && this.anchor != null
         && pos.equals(this.anchor)
         && mc.player != null
         && mc.world != null
         && mc.world.getBlockState(this.anchor).isOf(Blocks.RESPAWN_ANCHOR)
         && mc.player.isOnGround()
         && !mc.player.isUsingItem()
         && !(mc.player.getY() < this.anchor.getY())
         && !(mc.player.getEyePos().distanceTo(this.anchor.toCenterPos()) > mc.player.getBlockInteractionRange())
         && (!this.onlyOwn.isEnabled() || this.own.contains(this.anchor))
         && this.placements.getOrDefault(this.anchor, 0) < this.limit.getValue()) {
         this.updateChargeClock((Integer)mc.world.getBlockState(this.anchor).get(RespawnAnchorBlock.CHARGES));
         if ("After Charge".equals(this.when.getCurrentOption()) && (Integer)mc.world.getBlockState(this.anchor).get(RespawnAnchorBlock.CHARGES) == 0) {
            return false;
         } else {
            Item material = "Glowstone".equals(this.block.getCurrentOption()) ? Items.GLOWSTONE : Items.OBSIDIAN;
            if ("None".equals(this.swap.getCurrentOption()) ? mc.player.getMainHandStack().isOf(material) : SelectedInventoryUtils.getValue(material) >= 0) {
               return !this.timer.isWithin(System.currentTimeMillis(), 500.0)
                  ? false
                  : mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK && this.acceptableCover(hit, this.anchor);
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   private float damage(BlockPos at, BlockPos cover) {
      Vec3d source = at.toCenterPos();
      double distance = mc.player.getEntityPos().distanceTo(source);
      if (!(distance > 10.0) && !mc.player.isCreative() && !mc.player.isSpectator()) {
         float exposure = BlockEntityUtils.getLerpMin(source, mc.player.getBoundingBox(), mc.player, cover, at);
         float raw = (float)BoxLengthUtils.getAmount3(distance, exposure, 5.0);
         StatusEffectInstance resistance = mc.player.getStatusEffect(StatusEffects.RESISTANCE);
         float adjusted = BoxLengthUtils.getAmount(raw, mc.world.getDifficulty().getId());
         adjusted = BoxLengthUtils.getAmountForFloatInt(adjusted, resistance == null ? -1 : resistance.getAmplifier());
         adjusted = DamageUtil.getDamageLeft(
            mc.player,
            adjusted,
            mc.world.getDamageSources().explosion(null),
            (float)mc.player.getAttributeValue(EntityAttributes.ARMOR),
            (float)mc.player.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS)
         );
         return Math.max(BoxLengthUtils.getAmountFloat(adjusted, BlockEntityUtils.getRegistryLevel(mc.player)), 0.0F);
      } else {
         return 0.0F;
      }
   }

   private BlockPos coverForHit(BlockHitResult hit, BlockPos target) {
      BlockPos support = hit.getBlockPos();
      if (support.equals(target)) {
         return null;
      } else {
         BlockState state = mc.world.getBlockState(support);
         boolean replaceInPlace = state.isOf(Blocks.FIRE) || state.isOf(Blocks.SHORT_GRASS);
         if (support.getY() >= target.getY() - 1 && (replaceInPlace ? support.getY() <= target.getY() : support.getY() < target.getY())) {
            BlockPos cover = replaceInPlace ? support : support.offset(hit.getSide());
            return mc.world.getBlockState(cover).isReplaceable() ? cover : null;
         } else {
            return null;
         }
      }
   }

   private boolean acceptableCover(BlockHitResult hit, BlockPos target) {
      BlockPos cover = this.coverForHit(hit, target);
      return cover != null && this.damage(target, null) >= this.minDamage.getValue() && this.damage(target, cover) <= this.maxDamage.getValue();
   }

   private void select(int slot) {
      mc.player.getInventory().setSelectedSlot(slot);
      ((AccessorClientPlayerInteractionManager)mc.interactionManager).kothSyncSelectedSlot();
   }

   private void restore() {
      if (this.originalSlot >= 0 && mc.player != null && mc.interactionManager != null && mc.player.getInventory().getSelectedSlot() == this.selectedSlot) {
         this.select(this.originalSlot);
      }

      this.originalSlot = this.selectedSlot = -1;
      this.pending = null;
      this.pendingAnchor = null;
      this.pendingItem = null;
      this.interacted = false;
   }

   void tick(boolean requested) {
      if (mc.player == null || mc.world == null || mc.interactionManager == null) {
         this.reset();
      } else if (this.world != mc.world) {
         this.reset();
      } else if (mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem()) {
         this.restore();
      } else if (!requested) {
         this.restore();
      } else if (!ClientThreadUtils.isEntityActive() && AnchorMacroUtils.canInteractAt(ClientThreadUtils.getTime())) {
         if (this.pending != null) {
            if (this.interacted) {
               this.restore();
            } else if (this.pendingAnchor != null
               && this.pendingAnchor.equals(this.anchor)
               && mc.world.getBlockState(this.pendingAnchor).isOf(Blocks.RESPAWN_ANCHOR)
               && mc.player.getMainHandStack().isOf(this.pendingItem)
               && mc.player.getInventory().getSelectedSlot() == this.selectedSlot
               && mc.crosshairTarget instanceof BlockHitResult current
               && current.getBlockPos().equals(this.pending.getBlockPos())
               && current.getSide() == this.pending.getSide()
               && mc.player.isOnGround()
               && !(mc.player.getY() < this.pendingAnchor.getY())
               && !(mc.player.getEyePos().distanceTo(this.pendingAnchor.toCenterPos()) > mc.player.getBlockInteractionRange())
               && (
                  !"After Charge".equals(this.when.getCurrentOption())
                     || (Integer)mc.world.getBlockState(this.pendingAnchor).get(RespawnAnchorBlock.CHARGES) != 0
               )
               && this.placements.getOrDefault(this.pendingAnchor, 0) < this.limit.getValue()
               && this.acceptableCover(current, this.pendingAnchor)) {
               AnchorMacroUtils.recordInteractTime(ClientThreadUtils.getTime());
               if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, current).isAccepted()) {
                  mc.player.swingHand(Hand.MAIN_HAND);
                  this.placements.merge(this.anchor, 1, Integer::sum);
               }

               this.interacted = true;
            } else {
               this.restore();
            }
         } else if (this.anchor != null
            && mc.player.isOnGround()
            && mc.world.getBlockState(this.anchor).isOf(Blocks.RESPAWN_ANCHOR)
            && (!this.onlyOwn.isEnabled() || this.own.contains(this.anchor))
            && !(mc.player.getY() < this.anchor.getY())
            && !(mc.player.getEyePos().distanceTo(this.anchor.toCenterPos()) > mc.player.getBlockInteractionRange())
            && this.placements.getOrDefault(this.anchor, 0) < this.limit.getValue()) {
            int charges = (Integer)mc.world.getBlockState(this.anchor).get(RespawnAnchorBlock.CHARGES);
            this.updateChargeClock(charges);
            if (!"After Charge".equals(this.when.getCurrentOption()) || charges != 0) {
               if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK && !hit.getBlockPos().equals(this.anchor)) {
                  if (this.acceptableCover(hit, this.anchor)) {
                     BlockPos targetCover = this.coverForHit(hit, this.anchor);
                     if (!targetCover.equals(this.lastAttemptCover) || System.currentTimeMillis() - this.lastAttemptMs >= 1000L) {
                        Item item = "Glowstone".equals(this.block.getCurrentOption()) ? Items.GLOWSTONE : Items.OBSIDIAN;
                        int current = mc.player.getInventory().getSelectedSlot();
                        int slot = "None".equals(this.swap.getCurrentOption()) ? current : SelectedInventoryUtils.getValue(item);
                        if (slot >= 0 && (!"None".equals(this.swap.getCurrentOption()) || mc.player.getMainHandStack().isOf(item))) {
                           if (this.timer.isReady(System.currentTimeMillis())) {
                              this.lastAttemptCover = targetCover.toImmutable();
                              this.lastAttemptMs = System.currentTimeMillis();
                              if (slot != current && "Silent".equals(this.swap.getCurrentOption())) {
                                 mc.player.getInventory().setSelectedSlot(slot);

                                 try {
                                    AnchorMacroUtils.recordInteractTime(ClientThreadUtils.getTime());
                                    if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted()) {
                                       mc.player.swingHand(Hand.MAIN_HAND);
                                       this.placements.merge(this.anchor, 1, Integer::sum);
                                    }
                                 } finally {
                                    mc.player.getInventory().setSelectedSlot(current);
                                 }
                              } else if (slot != current) {
                                 mc.player.getInventory().setSelectedSlot(slot);
                                 AnchorMacroUtils.recordInteractTime(ClientThreadUtils.getTime());
                                 if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted()) {
                                    mc.player.swingHand(Hand.MAIN_HAND);
                                    this.placements.merge(this.anchor, 1, Integer::sum);
                                 }
                              } else {
                                 AnchorMacroUtils.recordInteractTime(ClientThreadUtils.getTime());
                                 if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted()) {
                                    mc.player.swingHand(Hand.MAIN_HAND);
                                    this.placements.merge(this.anchor, 1, Integer::sum);
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }
}
