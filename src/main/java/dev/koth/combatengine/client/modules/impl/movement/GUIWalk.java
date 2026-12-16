package dev.koth.combatengine.client.modules.impl.movement;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.network.PacketSendEvent;
import dev.koth.combatengine.client.event.render.WorldRenderEvent;
import dev.koth.combatengine.client.handlers.SprintOverrideHandler;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.keyboard.KeybindingCache;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedDeque;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ChatMessageC2SPacket;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.CommandExecutionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;

public class GUIWalk extends Module {
   private Queue<Packet<?>> queuedPackets;
   private boolean flushingPackets;
   private boolean packetDelayActive;
   private int packetDelayCounter;
   private KeyBinding[] movementKeys;
   private static ChoiceSetting mode;
   private static final String VANILLA_MODE = "Vanilla";

   public GUIWalk() {
      super(new ModuleInfo(CatalogText.literal("GUI Walk"), CatalogText.literal("Lets you walk inside a menu"), ModuleCategory.MOVEMENT));
   }

   @Override
   public void postInitialize() {
      this.queuedPackets = new ConcurrentLinkedDeque<>();
      this.flushingPackets = false;
      this.packetDelayActive = false;
      this.packetDelayCounter = 0;
      super.postInitialize();
   }

   @Override
   public void onEnable() {
      super.onEnable();
      Objects.requireNonNull(this.queuedPackets, "object reference is null").clear();
      this.packetDelayActive = false;
      this.packetDelayCounter = 0;
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.flushQueuedPackets();
      this.packetDelayActive = false;
      this.packetDelayCounter = 0;
      SprintOverrideHandler.setSuppressSprint(false);
   }

   private KeyBinding[] getMovementKeys() {
      if (this.movementKeys == null) {
         this.movementKeys = new KeyBinding[]{
            client.options.forwardKey, client.options.rightKey, client.options.leftKey, client.options.jumpKey, client.options.backKey
         };
      }

      return this.movementKeys;
   }

   public static boolean isPhysicallyPressed(KeyBinding key) {
      return KeybindingCache.isPressed(key);
   }

   @Subscribe
   private void onWorldRender(WorldRenderEvent event) {
      if (!this.isOutsideWorld()) {
         if (!(MinecraftRenderState.getScreen() instanceof ChatScreen)) {
            for (KeyBinding key : this.getMovementKeys()) {
               key.setPressed(isPhysicallyPressed(key));
            }
         }
      }
   }

   @Subscribe
   private void onPacketSend(PacketSendEvent event) {
      if (!this.isOutsideWorld() && !this.flushingPackets && !mode.isSelected("Vanilla")) {
         Packet<?> packet = event.getPacket();
         if (!(packet instanceof ClickSlotC2SPacket)
            && !(packet instanceof CloseHandledScreenC2SPacket)
            && !(packet instanceof ChatMessageC2SPacket)
            && !(packet instanceof CommandExecutionC2SPacket)) {
            if (this.packetDelayActive && packet instanceof PlayerMoveC2SPacket) {
               this.packetDelayCounter++;
               if (this.packetDelayCounter >= 1) {
                  this.flushQueuedPackets();
                  this.packetDelayActive = false;
                  this.packetDelayCounter = 0;
                  SprintOverrideHandler.setSuppressSprint(false);
               }
            }
         } else {
            this.queuedPackets.add(packet);
            event.cancel();
            this.packetDelayActive = true;
            this.packetDelayCounter = 0;
            SprintOverrideHandler.setSuppressSprint(true);
         }
      }
   }

   @Subscribe
   private void onClientTick(ClientTickEvent event) {
      if (!this.isOutsideWorld()) {
         if (!this.queuedPackets.isEmpty() && !this.packetDelayActive && !(MinecraftRenderState.getScreen() instanceof HandledScreen)) {
            this.packetDelayActive = true;
            this.packetDelayCounter = 0;
            SprintOverrideHandler.setSuppressSprint(true);
         }
      }
   }

   private void flushQueuedPackets() {
      ClientPlayNetworkHandler handler = client.getNetworkHandler();
      if (handler == null) {
         this.queuedPackets.clear();
      } else {
         this.flushingPackets = true;

         while (!this.queuedPackets.isEmpty()) {
            Packet<?> packet = this.queuedPackets.poll();
            if (packet != null) {
               handler.sendPacket(packet);
            }
         }

         this.flushingPackets = false;
      }
   }

   @Subscribe
   private void onPlayerInput(PlayerInputEvent event) {
      if (!this.isOutsideWorld() && this.packetDelayActive) {
         event.forward = false;
         event.backward = false;
         event.left = false;
         event.right = false;
         event.jump = false;
         event.sneak = false;
      }
   }

   public static void appendBootstrapSettings(GUIWalk Module) {
      CatalogSettings.append(Module, mode);
   }

   public static void assignBootstrapSettings(GUIWalk Module, ChoiceSetting preparedMode) {
      mode = preparedMode;
   }
}
