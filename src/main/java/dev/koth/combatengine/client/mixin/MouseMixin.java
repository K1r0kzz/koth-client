package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.keyboard.KeybindingCache;
import dev.koth.combatengine.client.render.RenderBackendManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Mouse.class})
public class MouseMixin {
   @Shadow
   private double cursorDeltaX;
   @Shadow
   private double cursorDeltaY;

   @ModifyVariable(
      method = {"onMouseButton"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private long normalizeButtonWindow(long window) {
      return kothc$normalizeWindow(window);
   }

   @Inject(
      method = {"onMouseButton"},
      at = {@At("HEAD")}
   )
   private void cacheMouseButton(long window, MouseInput input, int action, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         KeybindingCache.setMousePressed(input.button(), action == 1);
      }
   }

   @ModifyVariable(
      method = {"onCursorPos"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private long normalizeCursorWindow(long window) {
      return kothc$normalizeWindow(window);
   }

   @ModifyVariable(
      method = {"onMouseScroll"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private long normalizeScrollWindow(long window) {
      return kothc$normalizeWindow(window);
   }

   @Unique
   private static long kothc$normalizeWindow(long window) {
      RenderBackendManager backend = KothCombatClient.externalRenderer;
      return backend != null && window == backend.windowHandle() ? MinecraftClient.getInstance().getWindow().getHandle() : window;
   }

   @Inject(
      method = {"updateMouse"},
      at = {@At("HEAD")}
   )
   private void updateMouseDeltas(CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         MouseMovementEvent.Pre event = new MouseMovementEvent.Pre(this.cursorDeltaX, this.cursorDeltaY);
         event.post();
         this.cursorDeltaX = event.deltaX;
         this.cursorDeltaY = event.deltaY;
      }
   }

   @Inject(
      method = {"updateMouse"},
      at = {@At("TAIL")},
      cancellable = true
   )
   private void afterMouseUpdate(CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         MouseMovementEvent.Post event = new MouseMovementEvent.Post(this.cursorDeltaX, this.cursorDeltaY);
         event.post();
         if (event.cancelled) {
            callback.cancel();
         }
      }
   }
}
