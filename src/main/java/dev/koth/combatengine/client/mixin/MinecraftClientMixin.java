package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.input.InputPacketEvent;
import dev.koth.combatengine.client.event.input.UsingItemQueryEvent;
import dev.koth.combatengine.client.event.interaction.AttackAttemptEvent;
import dev.koth.combatengine.client.event.interaction.BlockBreakingEvent;
import dev.koth.combatengine.client.event.interaction.ItemUseEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.lifecycle.FrameStartEvent;
import dev.koth.combatengine.client.event.lifecycle.RenderTickEvent;
import dev.koth.combatengine.client.event.lifecycle.ScreenChangeEvent;
import dev.koth.combatengine.client.event.lifecycle.WorldTickContextEvent;
import dev.koth.combatengine.client.event.render.EntityOutlineEvent;
import dev.koth.combatengine.client.keyboard.KeybindingEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({MinecraftClient.class})
public class MinecraftClientMixin {
   @Shadow
   @Nullable
   public ClientWorld world;
   @Shadow
   public HitResult crosshairTarget;
   @Shadow
   public ClientPlayerEntity player;
   @Shadow
   @Final
   public GameOptions options;
   @Shadow
   @Nullable
   public ClientPlayerInteractionManager interactionManager;
   @Unique
   private ClientWorld kothc$lastNotifiedWorld;

   @Inject(
      method = {"tick"},
      at = {@At("HEAD")},
      cancellable = true
   )
   public void beforeClientTick(CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         if (!KothCombatClient.eventsDisabled && this.world != null && this.player != null && this.world != this.kothc$lastNotifiedWorld) {
            this.kothc$lastNotifiedWorld = this.world;
            new WorldTickContextEvent().post();
         }

         ClientTickEvent event = new ClientTickEvent();
         event.post();
         if (event.cancelled) {
            callback.cancel();
         }
      }
   }

   @Inject(
      method = {"render"},
      at = {@At("HEAD")}
   )
   private void beforeFrame(boolean tick, CallbackInfo callback) {
      if (MinecraftClient.getInstance().world != null) {
         EventBus.post(new FrameStartEvent());
      }
   }

   @Inject(
      method = {"render"},
      at = {@At("TAIL")}
   )
   private void presentRenderBackend(boolean tick, CallbackInfo callback) {
      if (KothCombatClient.externalRenderer != null) {
         KothCombatClient.externalRenderer.endFrame();
      }
   }

   @Inject(
      method = {"close"},
      at = {@At("HEAD")}
   )
   private void closeRenderBackend(CallbackInfo callback) {
      if (KothCombatClient.externalRenderer != null) {
         KothCombatClient.externalRenderer.close();
         KothCombatClient.externalRenderer = null;
      }
   }

   @Inject(
      method = {"render"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/MinecraftClient;runTasks()V",
         shift = Shift.BEFORE
      )}
   )
   private void beforeRenderTasks(boolean tick, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         new RenderTickEvent().post();
      }
   }

   @Inject(
      method = {"doAttack"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void beforeAttackAttempt(CallbackInfoReturnable<Boolean> callback) {
      if (!KothCombatClient.eventsDisabled) {
         if (this.player != null) {
            Entity target = this.crosshairTarget != null && this.crosshairTarget.getType() == Type.ENTITY
               ? ((EntityHitResult)(Object)this.crosshairTarget).getEntity()
               : null;
            AttackAttemptEvent event = new AttackAttemptEvent(this.player, target);
            event.post();
            if (event.cancelled) {
               callback.setReturnValue(false);
               callback.cancel();
            }
         }
      }
   }

   @Inject(
      method = {"handleBlockBreaking"},
      at = {@At("HEAD")},
      cancellable = true
   )
   public void beforeBlockBreaking(CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         BlockBreakingEvent.Pre event = new BlockBreakingEvent.Pre();
         event.post();
         if (event.cancelled) {
            callback.cancel();
         }
      }
   }

   @Redirect(
      method = {"handleInputEvents"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/network/ClientPlayerEntity;isUsingItem()Z",
         ordinal = 0
      )
   )
   private boolean queryUsingItem(ClientPlayerEntity queriedPlayer) {
      boolean usingItem = queriedPlayer.isUsingItem();
      if (KothCombatClient.eventsDisabled) {
         return usingItem;
      } else {
         UsingItemQueryEvent event = new UsingItemQueryEvent(usingItem);
         event.post();
         if (usingItem && !event.isUsingItem() && !this.options.useKey.isPressed()) {
            this.interactionManager.stopUsingItem(queriedPlayer);
         }

         return event.isUsingItem();
      }
   }

   @Inject(
      method = {"doItemUse"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void beforeItemUse(CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         if (this.player != null) {
            ItemUseEvent.Pre event = new ItemUseEvent.Pre(this.player, Hand.MAIN_HAND, this.player.getMainHandStack(), this.crosshairTarget);
            event.post();
            if (event.cancelled) {
               callback.cancel();
            }
         }
      }
   }

   @Inject(
      method = {"doItemUse"},
      at = {@At("RETURN")}
   )
   private void afterItemUse(CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         if (this.player != null) {
            new ItemUseEvent.Post(this.player, Hand.MAIN_HAND, this.player.getMainHandStack(), this.crosshairTarget).post();
         }
      }
   }

   @Inject(
      method = {"stop"},
      at = {@At("HEAD")}
   )
   private void autosaveFeatureConfig(CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled && KothCombatClient.ModuleConfig != null) {
         KothCombatClient.ModuleConfig.save("_autosave");
      }
   }

   @Inject(
      method = {"setScreen"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void beforeScreenChange(Screen screen, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         ScreenChangeEvent event = new ScreenChangeEvent(screen);
         event.post();
         if (event.cancelled) {
            callback.cancel();
         }
      }
   }

   @Inject(
      method = {"tick"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/MinecraftClient;handleInputEvents()V",
         shift = Shift.BEFORE
      )}
   )
   private void beforeInputEvents(CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         new HandleInputEvent.Pre().post();
      }
   }

   @Inject(
      method = {"handleInputEvents"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void resetKeybindingEvents(CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         KeybindingEvents.beginInputCycle();
      }
   }

   @Inject(
      method = {"handleInputEvents"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/option/KeyBinding;wasPressed()Z",
         ordinal = 2
      )}
   )
   private void beforeHotbarKey(CallbackInfo callback) {
      KeybindingEvents.onHotbarSlot();
   }

   @Inject(
      method = {"handleInputEvents"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/option/KeyBinding;wasPressed()Z",
         ordinal = 7
      )}
   )
   private void beforeSwapHandsKey(CallbackInfo callback) {
      KeybindingEvents.onSwapHands();
   }

   @Inject(
      method = {"handleInputEvents"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/option/KeyBinding;wasPressed()Z",
         ordinal = 8
      )}
   )
   private void beforeDropKey(CallbackInfo callback) {
      KeybindingEvents.onDrop();
   }

   @Inject(
      method = {"handleInputEvents"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/option/KeyBinding;wasPressed()Z",
         ordinal = 14
      )}
   )
   private void beforeAttackKey(CallbackInfo callback) {
      KeybindingEvents.onAttack();
   }

   @Inject(
      method = {"handleInputEvents"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/option/KeyBinding;wasPressed()Z",
         ordinal = 15
      )}
   )
   private void beforeUseKey(CallbackInfo callback) {
      KeybindingEvents.onUse();
   }

   @Inject(
      method = {"handleInputEvents"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/option/KeyBinding;wasPressed()Z",
         ordinal = 16
      )}
   )
   private void beforePickBlockKey(CallbackInfo callback) {
      KeybindingEvents.onPickBlock();
   }

   @Inject(
      method = {"handleInputEvents"},
      at = {@At("RETURN")}
   )
   private void afterInputEvents(CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         new HandleInputEvent.Post().post();
      }
   }

   @Redirect(
      method = {"handleInputEvents"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/network/ClientPlayNetworkHandler;sendPacket(Lnet/minecraft/network/packet/Packet;)V"
      )
   )
   private void sendInputPacket(ClientPlayNetworkHandler network, Packet<?> packet) {
      if (KothCombatClient.eventsDisabled) {
         network.sendPacket(packet);
      } else {
         if (packet instanceof PlayerActionC2SPacket action && action.getAction() == Action.SWAP_ITEM_WITH_OFFHAND) {
            InputPacketEvent event = new InputPacketEvent();
            event.post();
            if (event.cancelled) {
               return;
            }
         }

         network.sendPacket(packet);
      }
   }

   @Inject(
      method = {"joinWorld"},
      at = {@At("TAIL")}
   )
   public void afterWorldJoin(@Nullable ClientWorld joinedWorld, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         if (joinedWorld != null && this.player != null && joinedWorld != this.kothc$lastNotifiedWorld) {
            this.kothc$lastNotifiedWorld = joinedWorld;
            new WorldTickContextEvent().post();
         } else if (joinedWorld == null) {
            this.kothc$lastNotifiedWorld = null;
         }
      }
   }

   @Inject(
      method = {"hasOutline"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void queryEntityOutline(Entity entity, CallbackInfoReturnable<Boolean> callback) {
      EntityOutlineEvent event = new EntityOutlineEvent(entity, callback.getReturnValueZ());
      event.post();
      if (event.isOutlined() != callback.getReturnValueZ()) {
         callback.setReturnValue(event.isOutlined());
      }
   }
}
