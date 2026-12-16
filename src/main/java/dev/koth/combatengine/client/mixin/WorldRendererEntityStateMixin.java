package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.modules.impl.render.Freecam;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.world.tick.TickManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({WorldRenderer.class})
public abstract class WorldRendererEntityStateMixin {
   @Shadow
   protected abstract EntityRenderState getAndUpdateRenderState(Entity var1, float var2);

   @Inject(
      method = {"fillEntityRenderStates"},
      at = {@At("RETURN")}
   )
   private void onFillEntityRenderStatesReturn(Camera camera, Frustum frustum, RenderTickCounter ticks, WorldRenderState state, CallbackInfo callback) {
      if (MinecraftAccess.CLIENT.player != null
         && MinecraftAccess.CLIENT.world != null
         && !KothCombatClient.eventsDisabled
         && KothCombatClient.ModuleManager != null) {
         Freecam freecam = (Freecam)KothCombatClient.ModuleManager.findFeature(Freecam.class);
         if (freecam.isEnabled()) {
            ClientPlayerEntity player = MinecraftAccess.CLIENT.player;
            TickManager tickManager = MinecraftAccess.CLIENT.world.getTickManager();
            float tickProgress = ticks.getTickProgress(!tickManager.shouldSkipTick(player));
            EntityRenderState playerState = this.getAndUpdateRenderState(player, tickProgress);
            state.entityRenderStates.add(playerState);
         }
      }
   }
}
