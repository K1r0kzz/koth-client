package dev.koth.engine.categories.combat;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.config.KeybindSetting;
import dev.koth.engine.config.RangeSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.entity.ClientThreadUtils;
import dev.koth.engine.inventory.SelectedInventoryUtils;
import dev.koth.engine.mixins.AccessorClientPlayerInteractionManager;
import dev.koth.engine.utils.AnchorMacroUtils;
import dev.koth.engine.utils.AutoVanish;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.InventoryPlayer;
import dev.koth.engine.utils.PageRaltUtils;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

public final class AnchorMacroV2 extends Module {
   private final BooleanSetting onlyOwn = new BooleanSetting("Only Own Anchors", "Use only anchors you placed.", false);
   private final RangeSetting delay = new RangeSetting("Delay", "Random time between action cycles (ms).", 30.0, 50.0, 0.0, 200.0, 1.0);
   private final BooleanSetting place = new BooleanSetting("Place", "Place anchors with the place bind.", true);
   private final KeybindSetting placeBind = new KeybindSetting("Place Bind", "Press to place an anchor.");
   private final EnumSetting placeSwap = new EnumSetting("Place Swap", "How to select an anchor.", "Swap", "None", "Swap", "Silent");
   private final BooleanSetting placeBack = new BooleanSetting("Place Swap Back", "Restore the previous slot.", false);
   private final BooleanSetting charge = new BooleanSetting("Glowstone", "Charge anchors.", true);
   private final EnumSetting chargeSwap = new EnumSetting("Glowstone Swap", "How to select glowstone.", "Swap", "None", "Swap", "Silent");
   private final BooleanSetting chargeBack = new BooleanSetting("Glowstone Swap Back", "Restore the previous slot.", false);
   private final BooleanSetting onlyPlaceBind = new BooleanSetting("Only On Place Bind", "Charge only anchors placed with Place Bind.", false);
   private final BooleanSetting explode = new BooleanSetting("Explode", "Explode charged anchors.", true);
   private final EnumSetting explodeSwap = new EnumSetting("Explode Swap", "How to select the explosion slot.", "Swap", "None", "Swap", "Silent");
   private final IntegerSetting explodeSlot = new IntegerSetting("Explode Slot", "Hotbar slot used to explode anchors.", 1, 1, 9);
   private final BooleanSetting explodeBack = new BooleanSetting("Explode Swap Back", "Restore the previous slot.", false);
   private final KothAnchorTiming timing = new KothAnchorTiming();
   private final Set<BlockPos> own = new HashSet<>();
   private final Set<BlockPos> placedByBind = new HashSet<>();
   private ClientWorld world;
   private boolean placeWasDown;
   private boolean startOnEnable;
   private boolean triggerQueued;
   private long triggerQueuedAt;
   private BlockPos sequenceBase;
   private int sequencePhase;
   private long sequenceStartedMs;
   private AnchorMacroV2.Pending pending;

   public AnchorMacroV2() {
      super("Anchor Macro V2", IconsPngType.COMBAT);
      this.addSettings(
         new ConfigSetting[]{
            this.onlyOwn,
            this.delay,
            this.place,
            this.placeBind,
            this.placeSwap,
            this.placeBack,
            this.charge,
            this.chargeSwap,
            this.chargeBack,
            this.onlyPlaceBind,
            this.explode,
            this.explodeSwap,
            this.explodeSlot,
            this.explodeBack
         }
      );
   }

   public boolean isSequenceActive() {
      return this.isEnabled() && (this.sequencePhase != 0 || this.triggerQueued || this.pending != null);
   }

   @Override
   protected void onEnable() {
      this.own.clear();
      this.placedByBind.clear();
      this.pending = null;
      this.placeWasDown = false;
      this.world = mc.world;
      this.sequenceBase = null;
      this.sequencePhase = 0;
      this.triggerQueued = false;
      this.startOnEnable = !this.placeBind.isBound();
      this.timing.reset(System.currentTimeMillis(), this.delay.getMin());
   }

   @Override
   protected void onDisable() {
      this.restorePending();
      this.own.clear();
      this.placedByBind.clear();
      this.sequenceBase = null;
      this.sequencePhase = 0;
      this.world = null;
   }

   private boolean down(int key) {
      if (key >= 0 && mc.isWindowFocused()) {
         return PageRaltUtils.canFlag(key)
            ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), PageRaltUtils.getValue(key)) == 1
            : InputUtil.isKeyPressed(mc.getWindow(), key);
      } else {
         return false;
      }
   }

   private void syncSlot(int slot) {
      mc.player.getInventory().setSelectedSlot(slot);
      ((AccessorClientPlayerInteractionManager)mc.interactionManager).kothSyncSelectedSlot();
   }

   private void restorePending() {
      if (this.pending != null
         && this.pending.restore() >= 0
         && mc.player != null
         && mc.interactionManager != null
         && mc.player.getInventory().getSelectedSlot() == this.pending.selected()) {
         this.syncSlot(this.pending.restore());
      }

      this.pending = null;
   }

   private BlockPos placementPos(BlockHitResult hit) {
      BlockState state = mc.world.getBlockState(hit.getBlockPos());
      return !state.isOf(Blocks.FIRE) && !state.isOf(Blocks.SHORT_GRASS) ? hit.getBlockPos().offset(hit.getSide()) : hit.getBlockPos();
   }

   @Override
   protected void onPacketSend(InventoryPlayer event) {
      if (mc.isOnThread() && mc.player != null && mc.world != null && event.packet instanceof PlayerInteractBlockC2SPacket packet) {
         if (mc.isOnThread() && !event.isOpenedByClient()) {
            AnchorMacroUtils.recordInteractTime(ClientThreadUtils.getTime());
         }

         if (mc.player.getStackInHand(packet.getHand()).isOf(Items.RESPAWN_ANCHOR)) {
            BlockHitResult hit = packet.getBlockHitResult();
            BlockPos pos = mc.world.getBlockState(hit.getBlockPos()).isOf(Blocks.RESPAWN_ANCHOR) ? hit.getBlockPos() : this.placementPos(hit);
            this.own.add(pos.toImmutable());
         }
      }
   }

   private boolean interact(BlockHitResult hit, Item item, int fixedSlot, String mode, boolean swapBack, boolean markPlaced, boolean bindAction) {
      int current = mc.player.getInventory().getSelectedSlot();
      int wanted = fixedSlot >= 0 ? fixedSlot : SelectedInventoryUtils.getValue(item);
      if (!"None".equals(mode)) {
         if (wanted < 0) {
            return false;
         } else if ("Silent".equals(mode)) {
            if (wanted == current) {
               return this.perform(hit, markPlaced, this.placementPos(hit));
            } else {
               mc.player.getInventory().setSelectedSlot(wanted);

               boolean var17;
               try {
                  var17 = this.perform(hit, markPlaced, this.placementPos(hit));
               } finally {
                  mc.player.getInventory().setSelectedSlot(current);
               }

               return var17;
            }
         } else if (wanted == current) {
            return this.perform(hit, markPlaced, this.placementPos(hit));
         } else {
            BlockPos predicted = this.placementPos(hit).toImmutable();
            mc.player.getInventory().setSelectedSlot(wanted);

            boolean accepted;
            try {
               accepted = this.perform(hit, markPlaced, predicted);
            } catch (RuntimeException var16) {
               mc.player.getInventory().setSelectedSlot(current);
               throw var16;
            }

            if (swapBack) {
               this.pending = new AnchorMacroV2.Pending(hit, wanted, current, markPlaced, predicted, true, -1, item, bindAction);
            }

            return accepted;
         }
      } else {
         return (fixedSlot >= 0 ? current == fixedSlot : mc.player.getMainHandStack().isOf(item))
            ? this.perform(hit, markPlaced, this.placementPos(hit))
            : false;
      }
   }

   @Override
   protected void onPacketReceive(AutoVanish event) {
      if (event.packet instanceof BlockUpdateS2CPacket update && !update.getState().isOf(Blocks.RESPAWN_ANCHOR)) {
         ClientWorld receivedWorld = mc.world;
         BlockPos pos = update.getPos().toImmutable();
         mc.execute(() -> {
            if (this.isEnabled() && receivedWorld != null && mc.world == receivedWorld && this.world == receivedWorld) {
               this.own.remove(pos);
               this.placedByBind.remove(pos);
            }
         });
      }
   }

   private boolean perform(BlockHitResult hit, boolean mark, BlockPos predicted) {
      AnchorMacroUtils.recordInteractTime(ClientThreadUtils.getTime());
      ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
      if (result.isAccepted()) {
         mc.player.swingHand(Hand.MAIN_HAND);
         if (mark) {
            this.placedByBind.add(predicted.toImmutable());
         }
      }

      return result.isAccepted();
   }

   @Override
   protected void onReset() {
      if (mc.player != null && mc.world != null && mc.interactionManager != null) {
         if (this.world != mc.world) {
            this.own.clear();
            this.placedByBind.clear();
            this.pending = null;
            this.sequenceBase = null;
            this.sequencePhase = 0;
            this.triggerQueued = false;
            this.startOnEnable = false;
            this.world = mc.world;
         }

         if (mc.currentScreen == null && mc.isWindowFocused() && !mc.player.isUsingItem()) {
            boolean pressed = this.down(this.placeBind.getKeyCode());
            if (pressed && !this.placeWasDown) {
               SafeAnchor safeForKey = (SafeAnchor)ModuleRegistry.getModule(SafeAnchor.class);
               boolean requestingCover = this.sequencePhase != 0 && safeForKey != null && safeForKey.isKothProtecting(this.sequenceBase);
               if (!requestingCover) {
                  this.triggerQueued = true;
                  this.triggerQueuedAt = System.currentTimeMillis();
                  this.sequencePhase = 0;
                  this.sequenceBase = null;
               }
            }

            this.placeWasDown = pressed;
            if (this.triggerQueued && System.currentTimeMillis() - this.triggerQueuedAt > 750L) {
               this.triggerQueued = false;
            }

            if (!ClientThreadUtils.isEntityActive() && AnchorMacroUtils.canInteractAt(ClientThreadUtils.getTime())) {
               if (this.pending != null) {
                  AnchorMacroV2.Pending action = this.pending;
                  if (mc.player.getInventory().getSelectedSlot() != action.selected()) {
                     this.pending = null;
                  } else if (!action.acted() && action.expectedItem() != null && !mc.player.getMainHandStack().isOf(action.expectedItem())) {
                     this.restorePending();
                  } else if (action.acted()) {
                     this.restorePending();
                  } else {
                     if (mc.crosshairTarget instanceof BlockHitResult hit
                        && hit.getType() == Type.BLOCK
                        && hit.getBlockPos().equals(action.hit().getBlockPos())
                        && hit.getSide() == action.hit().getSide()) {
                        BlockState state = mc.world.getBlockState(hit.getBlockPos());
                        int charges = state.isOf(Blocks.RESPAWN_ANCHOR) ? (Integer)state.get(RespawnAnchorBlock.CHARGES) : -1;
                        SafeAnchor safe = (SafeAnchor)ModuleRegistry.getModule(SafeAnchor.class);
                        if (charges != action.charges() || charges >= 0 && safe != null && safe.isKothProtecting(hit.getBlockPos())) {
                           this.restorePending();
                           return;
                        }

                        boolean accepted = this.perform(hit, action.markPlaced(), action.placed());
                        this.pending = new AnchorMacroV2.Pending(
                           action.hit(),
                           action.selected(),
                           action.restore(),
                           action.markPlaced(),
                           action.placed(),
                           true,
                           action.charges(),
                           action.expectedItem(),
                           action.bindAction()
                        );
                     } else {
                        this.restorePending();
                     }
                  }
               } else {
                  boolean trigger = this.startOnEnable || this.triggerQueued;
                  if (trigger && this.sequencePhase == 0) {
                     if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK) {
                        BlockState state = mc.world.getBlockState(hit.getBlockPos());
                        if (state.isOf(Blocks.RESPAWN_ANCHOR)) {
                           this.sequenceBase = hit.getBlockPos().toImmutable();
                           this.sequencePhase = 1;
                        } else {
                           if (!this.place.isEnabled()
                              || state.isReplaceable()
                                 && !state.isOf(Blocks.FIRE)
                                 && !state.isOf(Blocks.SHORT_GRASS)
                                 && (!state.isOf(Blocks.SNOW) || (Integer)state.get(Properties.LAYERS) != 1)) {
                              return;
                           }

                           if (!this.timing
                              .beginCycle(System.currentTimeMillis(), this.delay.getMin(), this.delay.getMax(), ThreadLocalRandom.current().nextDouble())) {
                              return;
                           }

                           BlockPos predicted = this.placementPos(hit).toImmutable();
                           if (!this.interact(hit, Items.RESPAWN_ANCHOR, -1, this.placeSwap.getCurrentOption(), this.placeBack.isEnabled(), true, true)) {
                              return;
                           }

                           this.sequenceBase = predicted;
                           this.sequencePhase = 1;
                        }

                        this.sequenceStartedMs = System.currentTimeMillis();
                        this.startOnEnable = false;
                        this.triggerQueued = false;
                     }
                  } else if (this.sequencePhase != 0) {
                     SafeAnchor safe = (SafeAnchor)ModuleRegistry.getModule(SafeAnchor.class);
                     if (safe != null && safe.isKothProtecting(this.sequenceBase)) {
                        this.sequenceStartedMs = System.currentTimeMillis();
                     } else if (System.currentTimeMillis() - this.sequenceStartedMs > 5000L) {
                        this.sequencePhase = 0;
                        this.sequenceBase = null;
                     } else if (!mc.world.getBlockState(this.sequenceBase).isOf(Blocks.RESPAWN_ANCHOR)) {
                        if (this.sequencePhase == 2) {
                           this.sequencePhase = 0;
                           this.sequenceBase = null;
                        }
                     } else if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK && hit.getBlockPos().equals(this.sequenceBase)) {
                        if (!mc.player.isSneaking() && (!this.onlyOwn.isEnabled() || this.own.contains(this.sequenceBase))) {
                           int charges = (Integer)mc.world.getBlockState(this.sequenceBase).get(RespawnAnchorBlock.CHARGES);
                           if (this.sequencePhase == 1 && charges > 0) {
                              this.sequencePhase = 2;
                           }

                           if (this.timing
                              .beginCycle(System.currentTimeMillis(), this.delay.getMin(), this.delay.getMax(), ThreadLocalRandom.current().nextDouble())) {
                              if (this.sequencePhase == 1 && charges == 0 && this.charge.isEnabled()) {
                                 if ((!this.onlyPlaceBind.isEnabled() || this.placedByBind.contains(this.sequenceBase))
                                    && this.interact(hit, Items.GLOWSTONE, -1, this.chargeSwap.getCurrentOption(), this.chargeBack.isEnabled(), false, false)) {
                                    this.sequencePhase = 2;
                                 }
                              } else {
                                 if (this.sequencePhase == 2 && charges > 0 && this.explode.isEnabled()) {
                                    int slot = this.explodeSlot.getValue() - 1;
                                    if (!mc.player.getInventory().getStack(slot).isOf(Items.TOTEM_OF_UNDYING)) {
                                       return;
                                    }

                                    if (this.interact(hit, null, slot, this.explodeSwap.getCurrentOption(), this.explodeBack.isEnabled(), false, false)) {
                                       this.sequencePhase = 0;
                                       this.sequenceBase = null;
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         } else {
            this.restorePending();
         }
      } else {
         this.pending = null;
      }
   }

   private record Pending(
      BlockHitResult hit, int selected, int restore, boolean markPlaced, BlockPos placed, boolean acted, int charges, Item expectedItem, boolean bindAction
   ) {
   }
}
