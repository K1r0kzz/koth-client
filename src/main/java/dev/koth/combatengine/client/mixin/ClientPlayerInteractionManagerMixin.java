package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.interaction.BlockInteractEvent;
import dev.koth.combatengine.client.event.interaction.EntityAttackEvent;
import dev.koth.combatengine.client.event.interaction.HandInteractEvent;
import dev.koth.combatengine.client.event.movement.RotationContext;
import dev.koth.combatengine.client.event.movement.RotationEvent;
import dev.koth.combatengine.client.modules.impl.internals.Prevent;
import dev.koth.combatengine.client.modules.impl.world.NoBreakDelay;
import dev.koth.combatengine.client.utils.inventory.InventoryActionScheduler;
import dev.koth.combatengine.client.utils.inventory.SlotAction;
import dev.koth.combatengine.client.utils.inventory.SlotPackets;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.network.SequencedPacketCreator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.listener.ServerPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ClientPlayerInteractionManager.class})
public abstract class ClientPlayerInteractionManagerMixin {
   @Inject(
      method = {"clickSlot", "clickSlot"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void protectOffhandTotem(int syncId, int slotId, int button, SlotActionType action, PlayerEntity player, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client.player != null && client.world != null && KothCombatClient.ModuleManager != null) {
            Prevent prevent = (Prevent)KothCombatClient.ModuleManager.findFeature(Prevent.class);
            if (prevent != null
               && prevent.isEnabled()
               && Prevent.untotem.getValue()
               && Prevent.inInventory.getValue()
               && !InventoryActionScheduler.isTransferring()) {
               boolean hasTotem = client.player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING;
               SlotAction slotAction = SlotPackets.fromEnum(action);
               if (slotId == 45 && hasTotem) {
                  callback.cancel();
               } else if (slotAction == SlotAction.SWAP && button == 40 && hasTotem) {
                  callback.cancel();
               }
            }
         }
      }
   }

   @Inject(
      method = {"interactItem"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void beforeItemInteraction(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> callback) {
      if (KothCombatClient.ModuleManager != null && !KothCombatClient.eventsDisabled) {
         HandInteractEvent.Pre event = new HandInteractEvent.Pre(player, hand);
         event.post();
         if (event.cancelled) {
            callback.setReturnValue(ActionResult.PASS);
         }
      }
   }

   @ModifyArg(
      method = {"interactItem"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;sendSequencedPacket(Lnet/minecraft/client/world/ClientWorld;Lnet/minecraft/client/network/SequencedPacketCreator;)V"
      ),
      index = 1
   )
   private SequencedPacketCreator rotateItemInteractionPacket(SequencedPacketCreator original) {
      return sequence -> {
         Packet<ServerPlayPacketListener> packet = original.predict(sequence);
         if (packet instanceof PlayerInteractItemC2SPacket interaction) {
            RotationEvent rotation = RotationEvent.dispatch(RotationContext.INTERACT, interaction.getYaw(), interaction.getPitch());
            return new PlayerInteractItemC2SPacket(interaction.getHand(), sequence, rotation.getYaw(), rotation.getPitch());
         } else {
            return packet;
         }
      };
   }

   @Inject(
      method = {"interactBlockInternal"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void beforeBlockInteraction(ClientPlayerEntity player, Hand hand, BlockHitResult hit, CallbackInfoReturnable<ActionResult> callback) {
      if (KothCombatClient.ModuleManager != null && !KothCombatClient.eventsDisabled) {
         BlockInteractEvent.Pre event = new BlockInteractEvent.Pre(player, hand, hit);
         event.post();
         if (event.cancelled) {
            callback.setReturnValue(ActionResult.PASS);
         }
      }
   }

   @Inject(
      method = {"interactBlockInternal"},
      at = {@At("RETURN")}
   )
   private void afterBlockInteraction(ClientPlayerEntity player, Hand hand, BlockHitResult hit, CallbackInfoReturnable<ActionResult> callback) {
      if (KothCombatClient.ModuleManager != null && !KothCombatClient.eventsDisabled) {
         new BlockInteractEvent.Post(player, hand, hit).post();
      }
   }

   @Inject(
      method = {"attackEntity"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void beforeEntityAttack(PlayerEntity player, Entity target, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled && KothCombatClient.ModuleManager != null) {
         EntityAttackEvent.Pre event = new EntityAttackEvent.Pre(player, target);
         event.post();
         if (event.cancelled) {
            callback.cancel();
         }
      }
   }

   @Inject(
      method = {"attackEntity"},
      at = {@At("TAIL")}
   )
   private void afterEntityAttack(PlayerEntity player, Entity target, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         TargetSelection.recordAttack(target);
         if (KothCombatClient.ModuleManager != null) {
            new EntityAttackEvent.Post(player, target).post();
         }
      }
   }

   @ModifyConstant(
      method = {"updateBlockBreakingProgress"},
      constant = {@Constant(
         intValue = 5
      )}
   )
   public int removeBlockBreakingDelay(int original) {
      if (KothCombatClient.eventsDisabled) {
         return original;
      } else if (KothCombatClient.ModuleManager == null) {
         return original;
      } else {
         return ((NoBreakDelay)KothCombatClient.ModuleManager.findFeature(NoBreakDelay.class)).isEnabled() ? 0 : original;
      }
   }
}
