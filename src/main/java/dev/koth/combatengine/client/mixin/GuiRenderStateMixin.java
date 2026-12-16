package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.platform.Platform;
import java.util.List;
import net.minecraft.client.gui.render.state.GuiRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GuiRenderState.class})
public class GuiRenderStateMixin implements Platform.GuiState {
   @Shadow
   @Final
   private List<?> rootLayers;
   @Shadow
   private int blurLayer;
   @Unique
   private int screenLayerStart = -1;
   @Unique
   private boolean screenBlurLayerInstalled;

   @Inject(
      method = {"clear"},
      at = {@At("TAIL")}
   )
   private void onClearTail(CallbackInfo callback) {
      this.screenLayerStart = -1;
      this.screenBlurLayerInstalled = false;
   }

   @Override
   public void markScreenLayerStart() {
      if (this.screenLayerStart == -1) {
         this.screenLayerStart = this.rootLayers.size();
      }
   }

   @Override
   public boolean prepareScreenBlurLayer() {
      if (this.screenLayerStart != -1 && this.screenLayerStart < this.rootLayers.size()) {
         if (this.blurLayer == Integer.MAX_VALUE) {
            this.blurLayer = this.screenLayerStart;
            this.screenBlurLayerInstalled = true;
         }

         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean isScreenBlurLayerInstalled() {
      return this.screenBlurLayerInstalled;
   }
}
