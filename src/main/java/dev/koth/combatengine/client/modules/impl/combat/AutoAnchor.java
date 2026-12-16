package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.input.SelectedSlotEvent;
import dev.koth.combatengine.client.event.interaction.ItemUseEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.event.network.PacketSendEvent;
import dev.koth.combatengine.client.event.render.WorldRenderEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationManager;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.keyboard.KeybindingCache;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.render.world.DepthTestedWorldGeometry;
import dev.koth.combatengine.client.render.world.WorldProjection;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.placement.AnchorController;
import dev.koth.combatengine.client.utils.placement.BlockPlacement;
import dev.koth.combatengine.client.utils.placement.PlacementTarget;
import dev.koth.combatengine.client.utils.targeting.BlockFaceSamples;
import dev.koth.combatengine.client.utils.targeting.BlockRaycasts;
import dev.koth.combatengine.client.utils.targeting.ExplosionDamage;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShapes;

public class AutoAnchor extends Module {
   private static final CharSequence styleOption = CatalogText.literal("KOTH");
   private static final CharSequence styleOption2 = CatalogText.literal("Classic");
   private static final CharSequence modeOption = CatalogText.literal("Hold");
   private static final CharSequence modeOption2 = CatalogText.literal("Click");
   private static final int USE_COOLDOWN_TICKS = 4;
   private static final int RETURN_DELAY_TICKS = 1;
   private static final int MAX_CHARGES = 4;
   private static final float ORIGINAL_RANGE_CONSTANT = 1.7F;
   private static final int EXPLODED_ANCHOR_TIMEOUT_TICKS = 20;
   private static final int PHASE_TIMEOUT_TICKS = 40;
   private static ChoiceSetting style;
   private static AnchorController anchorController = new AnchorController(ignored -> !isKOTHStyle());
   private static ChoiceSetting mode;
   private static KeybindSetting activateKey;
   private static BooleanSetting glowstoneStart;
   private static BooleanSetting repeat;
   private static BooleanSetting autoAim;
   private static BooleanSetting silentAim;
   private static FloatSetting rotationSpeed;
   private static BooleanSetting renderPosition;
   private static ColorSetting fillColor;
   private static ColorSetting outlineColor;
   private static BooleanSetting canPlaceLegit;
   private static BooleanSetting safeAnchor;
   private static IntSetting safetyTimeout;
   private static FloatSetting minDamage;
   private static FloatRangeSetting safeBlockDelay;
   private static FloatRangeSetting charges;
   private static FloatRangeSetting chargeDelay;
   private static IntSetting explodeSlot;
   private static FloatRangeSetting explodeDelay;
   private boolean sequenceRequested;
   private boolean activateWasPressed;
   private boolean restorePending;
   private boolean holdSequenceCompleted;
   private int useCooldownTicks;
   private AutoAnchor.Phase phase;
   private BlockPos anchorPosition;
   private BlockPos queuedAnchor;
   private int chargesRemaining;
   private int nextActionTick;
   private boolean glowstoneStartActive;
   private Vec3d anchorAimPoint;
   private long safetyStartMillis;
   private boolean interacting;
   private boolean suppressPacketFlush;
   private Vec3d lastSentPosition;
   private BlockPos recentlyExplodedAnchor;
   private int explodedAtTick;
   private int lastUseAttemptTick;
   private int lastUseCompletedTick;
   private static String renderSection;
   private static String colorSection;
   private static String chargesSection;
   private static String actionTimingSection;
   private static String classicChargeToggleSection;
   private static String classicChargeSection;
   private static String classicExplodeToggleSection;
   private static String classicExplodeSection;
   private static String classicSafetyToggleSection;
   private static String classicSafetySection;
   private static String itemConditionsSection;
   private static String hotbarConditionsSection;
   private static String switchDelaySection;
   private static String switchChanceSection;

   public AutoAnchor() {
      super(
         new ModuleInfo(
            CatalogText.literal("Auto Anchor"),
            CatalogText.literal("Automates anchor placement, charging, and detonation near your target"),
            ModuleCategory.COMBAT
         )
      );
   }

   private static boolean isKOTHStyle() {
      return style.isSelected(styleOption);
   }

   @Override
   public void postInitialize() {
      this.lastUseAttemptTick = -1;
      this.lastUseCompletedTick = -1;
      activateKey.description(
         CatalogText.literal("If this matches your Use Key, start the sequence while holding a respawn anchor so vanilla use packets are not duplicated")
      );
      glowstoneStart.description(CatalogText.literal("Hold the activate key and right-click glowstone on a placed anchor to charge and detonate it"));
      autoAim.description(CatalogText.literal("Rotate for anchor placement, safety blocks, and charge or explode. Same-use-key placement stays manual"));
      canPlaceLegit.description(CatalogText.literal("Require the crosshair raycast to hit the correct block face for placements and anchor interactions"));
      safeAnchor.description(CatalogText.literal("Place a block between you and the anchor before charging, preferring the spot that reduces self-damage most"));
      safetyTimeout.description(
         CatalogText.literal("After this long, skip safety if placement still is not possible and you can interact with the anchor. 0 disables the timeout")
      );
      minDamage.description(CatalogText.literal("Skip the safety block if the anchor wouldn't deal at least this much damage to you"));
      safeBlockDelay.description(CatalogText.literal("Random delay before placing the safety block"));
      mode.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      activateKey.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      glowstoneStart.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      repeat.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.mode.isSelected(AutoAnchor.modeOption);
         }
      });
      autoAim.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      silentAim.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.autoAim.getValue();
         }
      });
      rotationSpeed.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.autoAim.getValue();
         }
      });
      renderPosition.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      fillColor.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.renderPosition.getValue();
         }
      });
      outlineColor.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.renderPosition.getValue();
         }
      });
      canPlaceLegit.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      safeAnchor.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      safetyTimeout.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.safeAnchor.getValue();
         }
      });
      minDamage.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.safeAnchor.getValue();
         }
      });
      safeBlockDelay.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle() && AutoAnchor.safeAnchor.getValue();
         }
      });
      charges.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      chargeDelay.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      explodeSlot.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      explodeDelay.setVisibilityPredicate(new Predicate<Object>() {
         @Override
         public boolean test(Object ignored) {
            return AutoAnchor.isKOTHStyle();
         }
      });
      this.settings.addAll(anchorController.getSettings());
      if (renderSection == null) {
         renderSection = "Appearance";
      }

      renderPosition.tooltip(renderSection);
      if (colorSection == null) {
         colorSection = "Appearance";
      }

      fillColor.tooltip(colorSection);
      outlineColor.tooltip(colorSection);
      if (chargesSection == null) {
         chargesSection = "Timing";
      }

      charges.tooltip(chargesSection);
      if (actionTimingSection == null) {
         actionTimingSection = "Timing";
      }

      chargeDelay.tooltip(actionTimingSection);
      explodeSlot.tooltip(actionTimingSection);
      explodeDelay.tooltip(actionTimingSection);
      if (classicChargeToggleSection == null) {
         classicChargeToggleSection = "Charge";
      }

      anchorController.autoCharge.tooltip(classicChargeToggleSection);
      if (classicChargeSection == null) {
         classicChargeSection = "Charge";
      }

      anchorController.chargeChance.tooltip(classicChargeSection);
      anchorController.charges.tooltip(classicChargeSection);
      anchorController.glowstoneDelay.tooltip(classicChargeSection);
      anchorController.glowstoneChance.tooltip(classicChargeSection);
      if (classicExplodeToggleSection == null) {
         classicExplodeToggleSection = "Explode";
      }

      anchorController.autoExplode.tooltip(classicExplodeToggleSection);
      if (classicExplodeSection == null) {
         classicExplodeSection = "Explode";
      }

      anchorController.explodeSlot.tooltip(classicExplodeSection);
      anchorController.explodeDelay.tooltip(classicExplodeSection);
      anchorController.explodeChance.tooltip(classicExplodeSection);
      if (classicSafetyToggleSection == null) {
         classicSafetyToggleSection = "Safe Anchor";
      }

      anchorController.safeAnchor.tooltip(classicSafetyToggleSection);
      if (classicSafetySection == null) {
         classicSafetySection = "Safe Anchor";
      }

      anchorController.safeBlockDelay.tooltip(classicSafetySection);
      if (itemConditionsSection == null) {
         itemConditionsSection = "Conditions";
      }

      anchorController.itemWhitelist.tooltip(itemConditionsSection);
      if (hotbarConditionsSection == null) {
         hotbarConditionsSection = "Conditions";
      }

      anchorController.hotbarWhitelist.tooltip(hotbarConditionsSection);
      if (switchDelaySection == null) {
         switchDelaySection = "Switch";
      }

      anchorController.switchDelay.tooltip(switchDelaySection);
      if (switchChanceSection == null) {
         switchChanceSection = "Switch";
      }

      anchorController.switchChance.tooltip(switchChanceSection);
   }

   @Override
   public CharSequence getSuffix() {
      return style.getValue();
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.sequenceRequested = false;
      this.activateWasPressed = false;
      this.restorePending = false;
      this.holdSequenceCompleted = false;
      this.useCooldownTicks = 0;
      this.resetSequence();
      initializeAnchorControllerType();
      AnchorController controller = anchorController;
      initializeAnchorControllerType();
      controller.reset();
   }

   @Override
   public void onDisable() {
      try {
         Class.forName(SpearReach.class.getName(), true, SpearReach.class.getClassLoader());
      } catch (ClassNotFoundException var3) {
         throw new IllegalStateException("Resolved class initialization failed", var3);
      }

      this.sequenceRequested = false;
      this.activateWasPressed = false;
      this.restorePending = false;
      this.holdSequenceCompleted = false;
      this.useCooldownTicks = 0;
      DeferredActionQueue.finish(this, !this.hasSequence());
      this.resetSequence();
      initializeRotationType();
      RotationManager rotations = this.rotations();
      initializeRotationType();
      if (rotations.isOwnedBy(this)) {
         initializeRotationType();
         RotationManager current = this.rotations();
         initializeRotationType();
         current.cancel(this);
      }

      super.onDisable();
   }

   @Subscribe
   private void onItemUse(ItemUseEvent.Pre event) {
      if (!isKOTHStyle()) {
         anchorController.onItemUse(event);
      } else if (event.getPlayer() == client.player && event.getHand() == Hand.MAIN_HAND) {
         if (MinecraftRenderState.getScreen() == null && !activateKey.isListeningForKey()) {
            if (this.lastUseAttemptTick == client.player.age) {
               event.cancel();
            } else if (!this.handleGlowstoneStart(event)) {
               if (event.getHit() instanceof BlockHitResult hit && this.isRecentlyExploded(hit.getBlockPos())) {
                  event.cancel();
               } else if (!this.activationUsesUseKey()) {
                  if (this.wantsSequence() || DeferredActionQueue.contains(this)) {
                     event.cancel();
                  }
               } else if (!mode.isSelected(modeOption) || activateKey.getKey().isPressed() || this.hasSequence()) {
                  if (this.isManualChargedAnchorUse(event)) {
                     this.sequenceRequested = false;
                     this.resetSequence();
                     this.finishWithoutRestore();
                     this.useCooldownTicks = 4;
                  } else {
                     boolean start = !this.hasSequence() && event.getStack().isOf(Items.RESPAWN_ANCHOR);
                     if (start && this.anchorFromHit(event.getHit()) == null && findGlowstoneSlot() == -1) {
                        this.sequenceRequested = false;
                     } else {
                        if (start) {
                           this.queuedAnchor = this.anchorFromHit(event.getHit());
                        }

                        if (start || this.hasSequence() || DeferredActionQueue.contains(this) || this.restorePending || this.useCooldownTicks > 0) {
                           if (!mode.isSelected(modeOption) && start) {
                              this.sequenceRequested = true;
                              if (!this.hasSequence()) {
                                 this.restorePending = false;
                                 this.useCooldownTicks = 0;
                              }
                           }

                           event.cancel();
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Subscribe
   private void onItemUseComplete(ItemUseEvent.Post event) {
      if (!isKOTHStyle()) {
         anchorController.onItemUseComplete(event);
      } else {
         if (client.player != null) {
            this.lastUseCompletedTick = client.player.age;
         }
      }
   }

   @Subscribe
   private void onSelectedSlot(SelectedSlotEvent event) {
   }

   @Subscribe
   private void onWorldRender(WorldRenderEvent event) {
      if (isKOTHStyle() && !this.isOutsideWorld() && renderPosition.getValue()) {
         boolean fill = fillColor.getAlpha() > 0;
         boolean outline = outlineColor.getAlpha() > 0;
         if (fill || outline) {
            PlacementTarget target = this.findAnchorPlacement(event.getTickProgress());
            if (target != null) {
               BlockPos position = target.position();
               DepthTestedWorldGeometry geometry = event.getRenderContext().getDepthTestedGeometry();
               if (fill) {
                  geometry.drawBox(position.getX(), position.getY(), position.getZ(), 1.0, 1.0, 1.0, fillColor.getArgb());
               }

               if (outline) {
                  WorldProjection.drawBoxOutline(geometry, new Box(position), outlineColor.getArgb());
               }
            }
         }
      }
   }

   @Subscribe
   private void onTick(ClientTickEvent event) {
      if (isKOTHStyle() && !this.isOutsideWorld()) {
         if (MinecraftRenderState.getScreen() != null || activateKey.isListeningForKey()) {
            this.sequenceRequested = false;
            this.cancelSequence();
            this.activateWasPressed = false;
         }
      }
   }

   @Subscribe
   private void onInputPre(HandleInputEvent.Pre event) {
      if (!isKOTHStyle()) {
         anchorController.onInputPre();
      }
   }

   @Subscribe
   private void onInputPost(HandleInputEvent.Post event) {
      if (!isKOTHStyle()) {
         anchorController.onInputPost();
      } else {
         if (this.useCooldownTicks > 0) {
            this.useCooldownTicks--;
         }

         if (!DeferredActionQueue.contains(this)) {
            this.restorePending = false;
         }

         if (this.recentlyExplodedAnchor != null) {
            this.isRecentlyExploded(this.recentlyExplodedAnchor);
         }

         if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null && !activateKey.isListeningForKey()) {
            boolean sameUseKey = this.activationUsesUseKey();
            boolean pressed = activateKey.getKey().isPressed();
            boolean hold = mode.isSelected(modeOption);
            if (hold && !pressed) {
               this.holdSequenceCompleted = false;
            }

            if (!hold && pressed && !this.activateWasPressed && (!sameUseKey || this.holdingAnchor())) {
               this.sequenceRequested = true;
               if (!this.hasSequence()) {
                  this.restorePending = false;
                  this.useCooldownTicks = 0;
               }
            }

            boolean active = hold ? pressed : this.sequenceRequested || this.hasSequence();
            if (this.glowstoneStartActive) {
               active = pressed;
            }

            if (!active) {
               this.cancelSequence();
               this.activateWasPressed = pressed;
            } else if (hold && !repeat.getValue() && this.holdSequenceCompleted && !this.hasSequence()) {
               this.cancelSequence();
               this.activateWasPressed = pressed;
            } else if (sameUseKey && !this.hasSequence() && !this.holdingAnchor()) {
               if (!hold) {
                  this.sequenceRequested = false;
               }

               if (!DeferredActionQueue.contains(this)) {
                  this.cancelSequence();
               }

               this.activateWasPressed = pressed;
            } else if (this.hasSequence()) {
               this.advanceSequence();
               this.activateWasPressed = pressed;
            } else if (!glowstoneStart.getValue() || !this.useKeyPressed() || sameUseKey && !client.player.getMainHandStack().isOf(Items.GLOWSTONE)) {
               BlockPos anchor = this.consumeQueuedAnchor();
               if (anchor == null) {
                  BlockHitResult hit = this.crosshairBlock();
                  if (hit != null && this.isAnchor(hit.getBlockPos())) {
                     anchor = hit.getBlockPos();
                  }
               }

               if (anchor != null) {
                  if (!this.canReach(anchor)) {
                     if (!hold) {
                        this.sequenceRequested = false;
                     }

                     this.cancelSequence();
                     this.activateWasPressed = pressed;
                  } else {
                     this.beginSequence(anchor, this.requestedCharges());
                     this.activateWasPressed = pressed;
                  }
               } else if (glowstoneStart.getValue() && client.player.getMainHandStack().isOf(Items.GLOWSTONE)) {
                  this.activateWasPressed = pressed;
               } else {
                  this.activateWasPressed = pressed;
                  this.placeFreshAnchor(hold, sameUseKey);
               }
            } else {
               this.activateWasPressed = pressed;
            }
         } else {
            this.sequenceRequested = false;
            this.cancelSequence();
            this.activateWasPressed = false;
         }
      }
   }

   private void placeFreshAnchor(boolean hold, boolean sameUseKey) {
      boolean useAim = autoAim.getValue() && !sameUseKey;
      PlacementTarget placement = null;
      BlockHitResult fallback = null;
      boolean aimed = false;
      if (useAim) {
         placement = this.findAnchorPlacement(this.tickDelta());
         if (placement != null) {
            aimed = true;
         } else {
            fallback = this.crosshairBlock();
         }

         if (fallback == null && !aimed) {
            if (!hold) {
               this.sequenceRequested = false;
            }

            this.cancelSequence();
            return;
         }
      } else {
         fallback = this.crosshairBlock();
         if (fallback == null) {
            if (!hold) {
               this.sequenceRequested = false;
            }

            this.cancelSequence();
            return;
         }
      }

      if (findGlowstoneSlot() == -1) {
         if (!hold) {
            this.sequenceRequested = false;
         }

         this.cancelSequence();
      } else {
         int slot = sameUseKey ? client.player.getInventory().getSelectedSlot() : InventoryItems.findStackInHotbar(stack -> stack.isOf(Items.RESPAWN_ANCHOR));
         if (slot == -1) {
            this.sequenceRequested = false;
            this.cancelSequence();
         } else {
            this.restorePending = false;
            if (sameUseKey || DeferredActionQueue.ensureSelected(this, slot, -1, false)) {
               if (this.useCooldownTicks <= 0 && client.player.getMainHandStack().isOf(Items.RESPAWN_ANCHOR)) {
                  BlockHitResult hit;
                  BlockPos position;
                  if (aimed) {
                     if (placement == null || !this.canUsePlacement(placement)) {
                        return;
                     }

                     hit = placement.hitResult();
                     position = placement.position();
                  } else {
                     hit = fallback;
                     position = BlockPlacement.placementPosition(fallback);
                     if (!this.isPlaceable(position)) {
                        if (!hold) {
                           this.sequenceRequested = false;
                        }

                        this.cancelSequence();
                        return;
                     }

                     if (!BlockRaycasts.intersectsBlock(this.effectiveYaw(), this.effectivePitch(), fallback.getBlockPos())) {
                        return;
                     }

                     if (!this.rotations().isRotationReady() || !this.sentRayHits(fallback.getBlockPos())) {
                        return;
                     }
                  }

                  if (!this.isRecentlyExploded(hit.getBlockPos()) && !this.usedItemThisTick()) {
                     ActionResult result = this.interact(hit);
                     this.useCooldownTicks = 4;
                     if (result.isAccepted()) {
                        this.rotations().acknowledgeRotation();
                     }

                     if (result.isAccepted() && position != null) {
                        this.beginSequence(position, this.requestedCharges());
                     } else if (!hold) {
                        this.finishSequence();
                     }

                     if (hold && !result.isAccepted()) {
                        this.useCooldownTicks = Math.max(this.useCooldownTicks, 1);
                     }
                  }
               }
            }
         }
      }
   }

   @Subscribe
   private void onMouseMovement(MouseMovementEvent.Post event) {
      if (isKOTHStyle()) {
         if (autoAim.getValue()
            && !this.isOutsideWorld()
            && MinecraftRenderState.getScreen() == null
            && this.wantsSequence()
            && (!this.activationUsesUseKey() || this.hasSequence())) {
            Vec3d point = this.aimPoint();
            if (point == null) {
               this.releaseAim();
            } else {
               RotationSettings settings = RotationSettings.uniform(
                  silentAim.getValue() ? RotationVisibility.SILENT : RotationVisibility.VISIBLE, AimTransition.EASED, rotationSpeed()
               );
               if (!this.rotations().aim(this, RotationPriority.HIGH, point, settings)) {
                  this.releaseAim();
               }
            }
         } else {
            this.releaseAim();
         }
      }
   }

   private void beginSequence(BlockPos position, int desiredCharges) {
      this.anchorPosition = position;
      this.chargesRemaining = Math.max(0, desiredCharges - this.chargeCount(position));
      FloatRangeSetting delay;
      if (safeAnchor.getValue() && this.needsSafety(this.rankedSafetyCandidates())) {
         this.phase = AutoAnchor.Phase.PLACE_SAFETY;
         delay = safeBlockDelay;
      } else if (this.chargesRemaining <= 0) {
         this.phase = AutoAnchor.Phase.EXPLODE;
         delay = explodeDelay;
      } else {
         this.phase = AutoAnchor.Phase.CHARGE;
         delay = chargeDelay;
      }

      this.nextActionTick = client.player.age + this.sampleDelay(delay);
      this.restorePending = false;
      this.anchorAimPoint = BlockFaceSamples.findClearAimPoint(position, 1.0F);
      this.safetyStartMillis = System.currentTimeMillis();
   }

   private void advanceSequence() {
      if (!this.isAnchor(this.anchorPosition) || !this.canReach(this.anchorPosition)) {
         this.finishSequence();
      } else if (client.player.age >= this.nextActionTick) {
         if (this.phase != AutoAnchor.Phase.PLACE_SAFETY && client.player.age - this.nextActionTick > 40) {
            this.finishSequence();
         } else {
            switch (this.phase) {
               case PLACE_SAFETY:
                  this.placeSafety();
                  break;
               case CHARGE:
                  this.chargeAnchor();
                  break;
               case EXPLODE:
                  this.explodeAnchor();
            }
         }
      }
   }

   private void finishSequence() {
      this.resetSequence();
      if (mode.isSelected(modeOption) && activateKey.getKey().isPressed()) {
         if (!repeat.getValue()) {
            this.holdSequenceCompleted = true;
            this.finishWithoutRestore();
            this.releaseAim();
         } else if (this.activationUsesUseKey()) {
            this.scheduleRestore(1);
         }
      } else {
         this.holdSequenceCompleted = false;
         this.sequenceRequested = false;
         this.finishWithoutRestore();
      }
   }

   private void resetSequence() {
      initializePhaseType();
      this.phase = null;
      initializePositionType();
      this.anchorPosition = null;
      initializePositionType();
      this.queuedAnchor = null;
      this.chargesRemaining = 0;
      this.nextActionTick = 0;
      this.glowstoneStartActive = false;
      initializeVectorType();
      this.anchorAimPoint = null;
   }

   private boolean hasSequence() {
      initializePhaseType();
      if (this.phase == null) {
         return false;
      } else {
         initializePositionType();
         return this.anchorPosition != null;
      }
   }

   private void enterChargePhase() {
      this.phase = AutoAnchor.Phase.CHARGE;
      this.nextActionTick = client.player.age + this.sampleDelay(chargeDelay);
   }

   private void enterExplodePhase() {
      if (this.chargeCount(this.anchorPosition) <= 0) {
         this.finishSequence();
      } else {
         this.phase = AutoAnchor.Phase.EXPLODE;
         this.nextActionTick = client.player.age + this.sampleDelay(explodeDelay);
      }
   }

   private void placeSafety() {
      List<BlockPos> candidates = this.rankedSafetyCandidates();
      if (!this.needsSafety(candidates)) {
         this.enterChargePhase();
      } else {
         PlacementTarget placement = this.safetyPlacement(candidates);
         if (placement != null) {
            this.useSafetyPlacement(placement);
         }

         if (this.phase == AutoAnchor.Phase.PLACE_SAFETY && this.safetyTimedOut() && this.anchorHit(this.anchorPosition) != null) {
            this.enterChargePhase();
         }
      }
   }

   private PlacementTarget safetyPlacement(List<BlockPos> candidates) {
      if (autoAim.getValue()) {
         PlacementTarget placement = this.firstSafetyPlacement(candidates);
         return placement != null && this.canUsePlacement(placement) ? placement : null;
      } else {
         BlockHitResult hit = this.crosshairBlock();
         if (hit == null) {
            return null;
         } else {
            BlockPos support = hit.getBlockPos();
            if (support.equals(this.anchorPosition)) {
               return null;
            } else if (!BlockRaycasts.intersectsBlock(this.effectiveYaw(), this.effectivePitch(), support)) {
               return null;
            } else if (this.rotations().isRotationReady() && this.sentRayHits(support)) {
               BlockPos position = support.offset(hit.getSide());
               return !position.equals(this.anchorPosition)
                     && BlockPlacement.isReplaceable(position)
                     && !BlockPlacement.intersectsPlayer(position)
                     && !BlockPlacement.hasBlockingEntity(position)
                  ? new PlacementTarget(position, hit)
                  : null;
            } else {
               return null;
            }
         }
      }
   }

   private boolean safetyTimedOut() {
      int timeout = safetyTimeout.getValue();
      return timeout > 0 && System.currentTimeMillis() - this.safetyStartMillis >= timeout;
   }

   private void useSafetyPlacement(PlacementTarget placement) {
      int slot = this.findSafetyBlockSlot();
      if (slot == -1) {
         this.enterChargePhase();
      } else if (DeferredActionQueue.ensureSelected(this, slot, -1, false)) {
         if (4 - this.useCooldownTicks >= 1) {
            if (client.player.getMainHandStack().getItem() instanceof BlockItem && !this.usedItemThisTick()) {
               ActionResult result = this.interact(placement.hitResult());
               this.useCooldownTicks = 4;
               if (result.isAccepted()) {
                  this.rotations().acknowledgeRotation();
                  if (this.isSolidSafetyBlock(placement.position())) {
                     this.enterChargePhase();
                  }
               }
            }
         }
      }
   }

   private boolean needsSafety(List<BlockPos> candidates) {
      if (safeAnchor.getValue() && client.player != null && client.world != null && this.anchorPosition != null) {
         float minimum = minDamage.getValue();
         if (minimum > 0.0F && ExplosionDamage.anchorDamage(client.player, this.anchorPosition, null) < minimum) {
            return false;
         } else {
            BlockPos best = candidates.isEmpty() ? null : candidates.get(0);
            return best == null || !this.isSolidSafetyBlock(best);
         }
      } else {
         return false;
      }
   }

   private List<BlockPos> rankedSafetyCandidates() {
      if (client.player != null && this.anchorPosition != null) {
         BlockPos playerBlock = BlockPos.ofFloored(client.player.getLerpedPos(this.tickDelta()));
         Vec3d anchorCenter = Vec3d.ofCenter(this.anchorPosition);
         Vec3d playerCenter = client.player.getBoundingBox().getCenter();
         Vec3d towardAnchor = anchorCenter.subtract(playerCenter);
         LinkedHashSet<BlockPos> candidates = new LinkedHashSet<>(20);
         this.addSafetyRayCandidates(candidates, playerBlock, playerCenter, anchorCenter, towardAnchor);
         int bottom = client.player.isOnGround() ? 0 : -1;

         for (int y = 0; y >= bottom; y--) {
            for (int x = -1; x <= 1; x++) {
               for (int z = -1; z <= 1; z++) {
                  if (x != 0 || z != 0) {
                     BlockPos position = playerBlock.add(x, y, z);
                     if (towardAnchor(position, playerCenter, towardAnchor)) {
                        candidates.add(position);
                     }
                  }
               }
            }
         }

         List<BlockPos> ranked = new ArrayList<>(candidates);
         ranked.sort(Comparator.comparingDouble(positionx -> ExplosionDamage.anchorDamage(client.player, this.anchorPosition, positionx)));
         return ranked;
      } else {
         return List.of();
      }
   }

   private void addSafetyRayCandidates(Set<BlockPos> candidates, BlockPos playerBlock, Vec3d playerCenter, Vec3d anchorCenter, Vec3d towardAnchor) {
      Vec3d displacement = anchorCenter.subtract(playerCenter);
      double length = displacement.length();
      if (!(length < 1.0E-4)) {
         Vec3d direction = displacement.multiply(1.0 / length);
         int steps = Math.min(MathHelper.ceil(length), 3);

         for (int step = 1; step <= steps; step++) {
            BlockPos position = BlockPos.ofFloored(playerCenter.add(direction.multiply(step * 0.95)));
            if (!position.equals(playerBlock)
               && !position.equals(this.anchorPosition)
               && Math.abs(position.getY() - playerBlock.getY()) <= 1
               && towardAnchor(position, playerCenter, towardAnchor)) {
               candidates.add(position);
            }
         }
      }
   }

   private static boolean towardAnchor(BlockPos position, Vec3d playerCenter, Vec3d direction) {
      Vec3d displacement = Vec3d.ofCenter(position).subtract(playerCenter);
      return displacement.x * direction.x + displacement.z * direction.z > 0.0;
   }

   private PlacementTarget firstSafetyPlacement(List<BlockPos> candidates) {
      for (BlockPos position : candidates) {
         PlacementTarget placement = this.findSafetyPlacement(position);
         if (placement != null) {
            return placement;
         }
      }

      return null;
   }

   private PlacementTarget findSafetyPlacement(BlockPos position) {
      if (position == null || client.world == null || client.player == null || position.equals(this.anchorPosition)) {
         return null;
      } else if (BlockPlacement.isReplaceable(position)
         && BlockPlacement.hasSupport(position)
         && !BlockPlacement.intersectsPlayer(position)
         && !BlockPlacement.hasBlockingEntity(position)) {
         PlacementTarget placement = BlockPlacement.find(position, canPlaceLegit.getValue());
         if (placement != null
            && !placement.hitResult().getBlockPos().equals(this.anchorPosition)
            && !this.isRecentlyExploded(placement.hitResult().getBlockPos())) {
            Vec3d eye = client.player.getCameraPosVec(1.0F);
            double reach = client.player.getBlockInteractionRange();
            return eye.squaredDistanceTo(placement.hitResult().getPos()) > reach * reach ? null : placement;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private boolean isSolidSafetyBlock(BlockPos position) {
      if (client.world != null && position != null) {
         BlockState state = client.world.getBlockState(position);
         return !state.isAir() && !state.isReplaceable();
      } else {
         return false;
      }
   }

   private static int findGlowstoneSlot() {
      return InventoryItems.findStackInHotbar(stack -> stack.isOf(Items.GLOWSTONE));
   }

   private int findSafetyBlockSlot() {
      int glowstone = InventoryItems.findStackInHotbar(stack -> stack.isOf(Items.GLOWSTONE));
      return glowstone != -1 ? glowstone : InventoryItems.findStackInHotbar(new Predicate<ItemStack>() {
         public boolean test(ItemStack stack) {
            return stack.getItem() instanceof BlockItem && !stack.isOf(Items.RESPAWN_ANCHOR);
         }
      });
   }

   private void chargeAnchor() {
      int existingCharges = this.chargeCount(this.anchorPosition);
      if (this.chargesRemaining > 0 && existingCharges < 4) {
         int slot = findGlowstoneSlot();
         if (slot == -1) {
            this.chargesRemaining = 0;
            this.enterExplodePhase();
         } else if (DeferredActionQueue.ensureSelected(this, slot, -1, false)) {
            if (client.player.getMainHandStack().isOf(Items.GLOWSTONE)) {
               BlockHitResult hit = this.anchorHit(this.anchorPosition);
               if (hit != null && !this.usedItemThisTick()) {
                  ActionResult result = this.interact(hit);
                  if (result.isAccepted()) {
                     this.rotations().acknowledgeRotation();
                     this.chargesRemaining--;
                     if (this.chargesRemaining <= 0) {
                        this.phase = AutoAnchor.Phase.EXPLODE;
                        this.nextActionTick = client.player.age + this.sampleDelay(explodeDelay);
                     } else {
                        this.nextActionTick = client.player.age + this.sampleDelay(chargeDelay);
                     }
                  }
               }
            }
         }
      } else {
         this.enterExplodePhase();
      }
   }

   private void explodeAnchor() {
      int existingCharges = this.chargeCount(this.anchorPosition);
      if (existingCharges <= 0) {
         if (!this.glowstoneStartActive) {
            this.finishSequence();
         }
      } else {
         int slot = explodeSlot.getValue() - 1;
         if (DeferredActionQueue.ensureSelected(this, slot, -1, false)) {
            if (client.player.getInventory().getStack(slot).isOf(Items.GLOWSTONE) && existingCharges < 4) {
               this.finishSequence();
            } else {
               BlockHitResult hit = this.anchorHit(this.anchorPosition);
               if (hit != null && !this.usedItemThisTick()) {
                  ActionResult result = this.interact(hit);
                  if (result.isAccepted()) {
                     this.rotations().acknowledgeRotation();
                     this.useCooldownTicks = 4;
                     this.recentlyExplodedAnchor = this.anchorPosition;
                     this.explodedAtTick = client.player.age;
                     this.finishSequence();
                  }
               }
            }
         }
      }
   }

   private Vec3d aimPoint() {
      if (this.hasSequence()) {
         if (this.phase == AutoAnchor.Phase.PLACE_SAFETY) {
            List<BlockPos> candidates = this.rankedSafetyCandidates();
            if (this.needsSafety(candidates)) {
               PlacementTarget placement = this.firstSafetyPlacement(candidates);
               if (placement != null) {
                  return placement.hitResult().getPos();
               }
            }
         }

         return this.anchorAimPoint(this.anchorPosition);
      } else {
         BlockHitResult hit = this.crosshairBlock();
         if (hit != null && this.isAnchor(hit.getBlockPos())) {
            return hit.getPos();
         } else {
            PlacementTarget placement = this.findAnchorPlacement(this.tickDelta());
            if (placement != null) {
               return placement.hitResult().getPos();
            } else {
               hit = this.crosshairBlock();
               return hit != null ? hit.getPos() : null;
            }
         }
      }
   }

   private Vec3d anchorAimPoint(BlockPos position) {
      if (position == null) {
         return null;
      } else if (client.player == null) {
         return Vec3d.ofCenter(position);
      } else if (this.anchorAimPoint != null && position.equals(this.anchorPosition)) {
         Vec3d eye = client.player.getCameraPosVec(1.0F);
         if (BlockFaceSamples.rayHitsBlock(eye, this.anchorAimPoint, position)) {
            return this.anchorAimPoint;
         } else {
            this.anchorAimPoint = BlockFaceSamples.findClearAimPoint(position, 1.0F);
            return this.anchorAimPoint != null ? this.anchorAimPoint : Vec3d.ofCenter(position);
         }
      } else {
         Vec3d point = BlockFaceSamples.findClearAimPoint(position, 1.0F);
         return point != null ? point : Vec3d.ofCenter(position);
      }
   }

   private boolean canUsePlacement(PlacementTarget placement) {
      float yaw = this.effectiveYaw();
      float pitch = this.effectivePitch();
      if (!this.rotations().isRotationReady() || !this.sentRayHits(placement.hitResult().getBlockPos())) {
         return false;
      } else if (!canPlaceLegit.getValue()) {
         BlockHitResult hit = placement.hitResult();
         return !BlockPlacement.facesEye(hit, client.player.getCameraPosVec(1.0F)) ? false : BlockRaycasts.intersectsBlock(yaw, pitch, hit.getBlockPos());
      } else {
         BlockHitResult hit = BlockRaycasts.raycast(yaw, pitch);
         if (hit == null || hit.getType() != Type.BLOCK) {
            return false;
         } else if (!hit.getBlockPos().equals(placement.hitResult().getBlockPos())) {
            return false;
         } else {
            return hit.getSide() != placement.hitResult().getSide() ? false : !this.rayHitsEntity(hit.getPos());
         }
      }
   }

   private BlockHitResult anchorHit(BlockPos position) {
      if (this.canReach(position) && this.rotations().isRotationReady() && this.sentRayHits(position)) {
         float yaw = this.effectiveYaw();
         float pitch = this.effectivePitch();
         if (!canPlaceLegit.getValue()) {
            Vec3d eye = client.player.getCameraPosVec(1.0F);
            Vec3d end = eye.add(client.player.getRotationVector(pitch, yaw).multiply(client.player.getBlockInteractionRange() + 1.0));
            return VoxelShapes.fullCube().raycast(eye, end, position);
         } else {
            BlockHitResult hit = BlockRaycasts.raycast(yaw, pitch);
            if (hit != null && hit.getType() == Type.BLOCK && hit.getBlockPos().equals(position)) {
               return this.rayHitsEntity(hit.getPos()) ? null : hit;
            } else {
               return null;
            }
         }
      } else {
         return null;
      }
   }

   private PlacementTarget findAnchorPlacement(float partialTick) {
      Vec3d eye = client.player.getCameraPosVec(partialTick);
      LivingEntity target = TargetSelection.findNearestTarget(eye, partialTick);
      if (target == null) {
         return null;
      } else {
         Vec3d currentEye = client.player.getCameraPosVec(1.0F);
         double reach = client.player.getBlockInteractionRange();
         double reachSquared = reach * reach;
         Vec3d targetPosition = target.getLerpedPos(partialTick);
         Vec3d displacement = targetPosition.subtract(target.getEntityPos());
         Box targetBox = target.getBoundingBox().offset(displacement);
         Vec3d feet = new Vec3d(targetPosition.x, targetBox.minY, targetPosition.z);
         int x = MathHelper.floor(feet.x);
         int y = MathHelper.floor(feet.y);
         int z = MathHelper.floor(feet.z);
         PlacementTarget best = null;
         double bestScore = Double.MAX_VALUE;

         for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
               for (int dy = -1; dy <= 2; dy++) {
                  BlockPos position = new BlockPos(x + dx, y + dy, z + dz);
                  if (BlockPlacement.isReplaceable(position) && BlockPlacement.hasSupport(position)) {
                     PlacementTarget placement = BlockPlacement.find(position, canPlaceLegit.getValue());
                     if (placement != null
                        && !this.isRecentlyExploded(placement.hitResult().getBlockPos())
                        && !BlockPlacement.intersectsPlayer(position)
                        && !BlockPlacement.hasBlockingEntity(new Box(position))
                        && !(currentEye.squaredDistanceTo(placement.hitResult().getPos()) > reachSquared)) {
                        Vec3d center = Vec3d.ofCenter(position);
                        float exposure = ExplosionDamage.exposure(center, targetBox, target, null, null);
                        double distanceSquared = feet.squaredDistanceTo(center);
                        double score = (1.0 - exposure) * 100.0 + distanceSquared * 0.01;
                        if (score < bestScore) {
                           bestScore = score;
                           best = placement;
                        }
                     }
                  }
               }
            }
         }

         return best;
      }
   }

   private boolean sentRayHits(BlockPos position) {
      if (this.lastSentPosition == null) {
         return true;
      } else {
         Box block = new Box(position);
         Vec3d eye = this.lastSentPosition.add(0.0, client.player.getStandingEyeHeight(), 0.0);
         if (block.contains(eye)) {
            return true;
         } else {
            Vec3d end = eye.add(client.player.getRotationVector(this.effectivePitch(), this.effectiveYaw()).multiply(client.player.getBlockInteractionRange()));
            return block.raycast(eye, end).isPresent();
         }
      }
   }

   private boolean usedItemThisTick() {
      return this.lastUseCompletedTick == client.player.age;
   }

   private ActionResult interact(BlockHitResult hit) {
      this.lastUseAttemptTick = client.player.age;
      this.interacting = true;

      ActionResult var2;
      try {
         var2 = BlockPlacement.interactMainHand(hit, true);
      } finally {
         this.interacting = false;
      }

      return var2;
   }

   @Subscribe
   private void onPacketReceive(PacketReceiveEvent event) {
      if (!isKOTHStyle() && event.getPacket() instanceof BlockUpdateS2CPacket update) {
         anchorController.onBlockUpdate(update);
      }

      if (!isKOTHStyle() && event.getPacket() instanceof ExplosionS2CPacket explosion) {
         anchorController.onExplosion(explosion.center());
      }
   }

   @Subscribe
   private void onPacketSend(PacketSendEvent event) {
      if (event.getPacket() instanceof PlayerMoveC2SPacket movement && movement.changesPosition()) {
         this.lastSentPosition = new Vec3d(movement.getX(0.0), movement.getY(0.0), movement.getZ(0.0));
      }

      if (!(event.getPacket() instanceof PlayerMoveC2SPacket) && !(event.getPacket() instanceof ClientTickEndC2SPacket)) {
         if (this.interacting || anchorController.isInteracting()) {
            this.suppressPacketFlush = true;
         }

         if (this.suppressPacketFlush) {
            event.setFlush(false);
         }
      } else {
         this.suppressPacketFlush = false;
      }
   }

   private boolean rayHitsEntity(Vec3d end) {
      Vec3d eye = client.player.getCameraPosVec(1.0F);
      return ProjectileUtil.raycast(client.player, eye, end, new Box(eye, end).expand(1.0), EntityPredicates.CAN_HIT, eye.squaredDistanceTo(end)) != null;
   }

   private float tickDelta() {
      return client.getRenderTickCounter().getTickProgress(false);
   }

   private float effectiveYaw() {
      return this.rotations().effectiveRotation().yaw();
   }

   private float effectivePitch() {
      return this.rotations().effectiveRotation().pitch();
   }

   private boolean wantsSequence() {
      if (mode.isSelected(modeOption)) {
         return !activateKey.getKey().isPressed() ? false : repeat.getValue() || !this.holdSequenceCompleted || this.hasSequence();
      } else {
         return this.sequenceRequested || this.hasSequence();
      }
   }

   private boolean activationUsesUseKey() {
      if (client != null && client.options != null && client.options.useKey != null) {
         return activateKey.getKey() == InputKey.NONE ? false : activateKey.getKey() == KeybindingCache.getKey(client.options.useKey);
      } else {
         return false;
      }
   }

   private boolean useKeyPressed() {
      return client.options != null && client.options.useKey != null && KeybindingCache.isPressed(client.options.useKey);
   }

   private boolean isManualChargedAnchorUse(ItemUseEvent.Pre event) {
      if (!this.hasSequence() && event.getStack().isOf(Items.RESPAWN_ANCHOR)) {
         BlockPos position = this.anchorFromHit(event.getHit());
         return position != null && this.chargeCount(position) > 0 && this.canReach(position);
      } else {
         return false;
      }
   }

   private boolean handleGlowstoneStart(ItemUseEvent.Pre event) {
      if (glowstoneStart.getValue() && event.getStack().isOf(Items.GLOWSTONE) && activateKey.getKey().isPressed()) {
         BlockPos position = this.anchorFromHit(event.getHit());
         if (position != null && this.canReach(position)) {
            if (!this.hasSequence()) {
               this.anchorPosition = position;
               this.phase = AutoAnchor.Phase.EXPLODE;
               this.chargesRemaining = 0;
               this.glowstoneStartActive = true;
               this.restorePending = false;
               this.nextActionTick = client.player.age;
               this.anchorAimPoint = BlockFaceSamples.findClearAimPoint(position, 1.0F);
               this.advanceSequence();
            }

            if (this.chargeCount(position) > 0) {
               event.cancel();
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private boolean holdingAnchor() {
      return client.player != null && client.player.getMainHandStack().isOf(Items.RESPAWN_ANCHOR);
   }

   private BlockHitResult crosshairBlock() {
      return client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK ? hit : null;
   }

   private BlockPos consumeQueuedAnchor() {
      BlockPos position = this.queuedAnchor;
      this.queuedAnchor = null;
      if (position == null) {
         return null;
      } else {
         return this.isAnchor(position) ? position : null;
      }
   }

   private BlockPos anchorFromHit(HitResult hitResult) {
      if (hitResult instanceof BlockHitResult hit && hit.getType() == Type.BLOCK) {
         return this.isAnchor(hit.getBlockPos()) ? hit.getBlockPos() : null;
      } else {
         return null;
      }
   }

   private boolean isPlaceable(BlockPos position) {
      return position != null
         && BlockPlacement.isReplaceable(position)
         && !BlockPlacement.intersectsPlayer(position)
         && !BlockPlacement.hasBlockingEntity(position);
   }

   private boolean isAnchor(BlockPos position) {
      return position != null && client.world != null && BlockPlacement.isBlock(position, Blocks.RESPAWN_ANCHOR) && !this.isRecentlyExploded(position);
   }

   private boolean isRecentlyExploded(BlockPos position) {
      if (this.recentlyExplodedAnchor != null && client.player != null && this.recentlyExplodedAnchor.equals(position)) {
         if (client.player.age - this.explodedAtTick <= 20 && BlockPlacement.isBlock(position, Blocks.RESPAWN_ANCHOR)) {
            return true;
         } else {
            this.recentlyExplodedAnchor = null;
            return false;
         }
      } else {
         return false;
      }
   }

   private int chargeCount(BlockPos position) {
      return !this.isAnchor(position) ? 0 : (Integer)client.world.getBlockState(position).get(RespawnAnchorBlock.CHARGES);
   }

   private boolean canReach(BlockPos position) {
      return client.player != null && position != null && client.player.canInteractWithBlockAt(position, 0.0);
   }

   private void cancelSequence() {
      boolean hadSequence = this.hasSequence();
      this.resetSequence();
      if (hadSequence) {
         this.finishWithoutRestore();
      } else if (DeferredActionQueue.contains(this) && !this.restorePending) {
         this.scheduleRestore(1);
      }

      this.releaseAim();
   }

   private void scheduleRestore(int delay) {
      if (DeferredActionQueue.contains(this)) {
         int slot = DeferredActionQueue.selectedSlot(this);
         if (slot == -1) {
            DeferredActionQueue.finish(this, true);
            this.restorePending = false;
         } else {
            DeferredActionQueue.ensureSelected(this, slot, delay, true);
            this.restorePending = true;
         }
      }
   }

   private void finishWithoutRestore() {
      DeferredActionQueue.finish(this, false);
      this.restorePending = false;
   }

   private void releaseAim() {
      if (this.rotations().isOwnedBy(this)) {
         if (!this.rotations().isSilentRotationActive() && !silentAim.getValue()) {
            this.rotations().cancel(this);
         } else {
            this.rotations().beginReturn(this);
         }
      }
   }

   private static float rotationSpeed() {
      return rotationSpeed.getValue() * 20.0F;
   }

   private int requestedCharges() {
      return MathHelper.clamp(Math.round(charges.sampleUniform()), 1, 4);
   }

   private int sampleDelay(FloatRangeSetting delay) {
      return Math.max(0, Math.round(delay.sampleGaussian()));
   }

   private static void initializeAnchorControllerType() {
      try {
         Class.forName(AnchorController.class.getName(), true, AnchorController.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializeRotationType() {
      try {
         Class.forName(RotationManager.class.getName(), true, RotationManager.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializePhaseType() {
      try {
         Class.forName(AutoAnchor.Phase.class.getName(), true, AutoAnchor.Phase.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializePositionType() {
      try {
         Class.forName(BlockPos.class.getName(), true, BlockPos.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializeVectorType() {
      try {
         Class.forName(Vec3d.class.getName(), true, Vec3d.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   public static void appendBootstrapSettings(AutoAnchor Module) {
      CatalogSettings.append(Module, style);
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, activateKey);
      CatalogSettings.append(Module, glowstoneStart);
      CatalogSettings.append(Module, repeat);
      CatalogSettings.append(Module, autoAim);
      CatalogSettings.append(Module, silentAim);
      CatalogSettings.append(Module, rotationSpeed);
      CatalogSettings.append(Module, renderPosition);
      CatalogSettings.append(Module, fillColor);
      CatalogSettings.append(Module, outlineColor);
      CatalogSettings.append(Module, canPlaceLegit);
      CatalogSettings.append(Module, safeAnchor);
      CatalogSettings.append(Module, safetyTimeout);
      CatalogSettings.append(Module, minDamage);
      CatalogSettings.append(Module, safeBlockDelay);
      CatalogSettings.append(Module, charges);
      CatalogSettings.append(Module, chargeDelay);
      CatalogSettings.append(Module, explodeSlot);
      CatalogSettings.append(Module, explodeDelay);
   }

   public static CharSequence bootstrapModeOption() {
      return modeOption;
   }

   public static CharSequence bootstrapModeOption2() {
      return modeOption2;
   }

   public static CharSequence bootstrapStyleOption() {
      return styleOption;
   }

   public static CharSequence bootstrapStyleOption2() {
      return styleOption2;
   }

   public static void assignBootstrapSettings(
      AutoAnchor Module,
      FloatSetting preparedMinDamage,
      BooleanSetting preparedCanPlaceLegit,
      FloatRangeSetting preparedSafeBlockDelay,
      ColorSetting preparedOutlineColor,
      IntSetting preparedSafetyTimeout,
      ChoiceSetting preparedMode,
      BooleanSetting preparedGlowstoneStart,
      FloatRangeSetting preparedChargeDelay,
      BooleanSetting preparedRenderPosition,
      BooleanSetting preparedSafeAnchor,
      IntSetting preparedExplodeSlot,
      BooleanSetting preparedRepeat,
      ChoiceSetting preparedStyle,
      FloatRangeSetting preparedCharges,
      FloatRangeSetting preparedExplodeDelay,
      BooleanSetting preparedAutoAim,
      FloatSetting preparedRotationSpeed,
      ColorSetting preparedFillColor,
      KeybindSetting preparedActivateKey,
      BooleanSetting preparedSilentAim
   ) {
      minDamage = preparedMinDamage;
      canPlaceLegit = preparedCanPlaceLegit;
      safeBlockDelay = preparedSafeBlockDelay;
      outlineColor = preparedOutlineColor;
      safetyTimeout = preparedSafetyTimeout;
      mode = preparedMode;
      glowstoneStart = preparedGlowstoneStart;
      chargeDelay = preparedChargeDelay;
      renderPosition = preparedRenderPosition;
      safeAnchor = preparedSafeAnchor;
      explodeSlot = preparedExplodeSlot;
      repeat = preparedRepeat;
      style = preparedStyle;
      charges = preparedCharges;
      explodeDelay = preparedExplodeDelay;
      autoAim = preparedAutoAim;
      rotationSpeed = preparedRotationSpeed;
      fillColor = preparedFillColor;
      activateKey = preparedActivateKey;
      silentAim = preparedSilentAim;
   }

   private static enum Phase {
      PLACE_SAFETY,
      CHARGE,
      EXPLODE;
   }
}
