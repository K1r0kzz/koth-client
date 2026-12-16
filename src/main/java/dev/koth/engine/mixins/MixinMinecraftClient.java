package dev.koth.engine.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.koth.engine.categories.bots.AnchorHunter;
import dev.koth.engine.categories.bots.AutoAreaMiner;
import dev.koth.engine.categories.bots.AutoBuilder;
import dev.koth.engine.categories.bots.AutoElytraFinder;
import dev.koth.engine.categories.bots.SpawnerProtect;
import dev.koth.engine.categories.combat.AutoHitCrystalV2;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.entity.ClientThreadUtils;
import dev.koth.engine.render.FramebufferSimpleUtils;
import dev.koth.engine.utils.Cooldown;
import dev.koth.engine.utils.LightPacketCache;
import dev.koth.engine.utils.ScaffoldTrade;
import dev.koth.engine.utils.SusLiveBlockHook;
import dev.koth.engine.utils.SusOwnCheck;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.world.ClientWorld;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({MinecraftClient.class})
public class MixinMinecraftClient {
   @Shadow
   @Nullable
   public ClientWorld field_1687;
   @Shadow
   private int field_1752;
   @Shadow
   protected int field_1771;

   @Inject(
      method = {"method_1583()V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onItemUseHead(CallbackInfo callbackInfo) {
      AutoHitCrystalV2 crystal = (AutoHitCrystalV2)ModuleRegistry.getModule(AutoHitCrystalV2.class);
      if (crystal != null && crystal.suppressActivationUse()) {
         callbackInfo.cancel();
      } else if (ClientThreadUtils.isDequeArray()) {
         ClientThreadUtils.update();
         callbackInfo.cancel();
      } else {
         ScaffoldTrade event = new ScaffoldTrade();
         ModuleRegistry.dispatchPreItemUse(event);
         if (event.isFlag()) {
            ClientThreadUtils.update();
            callbackInfo.cancel();
         }
      }
   }

   @Inject(
      method = {"method_1583()V"},
      at = {@At("RETURN")}
   )
   private void onItemUseReturn(CallbackInfo callbackInfo) {
      Cooldown event = new Cooldown(this.field_1752);
      ModuleRegistry.dispatchPostItemUse(event);
      this.field_1752 = event.useCooldown;
      ClientThreadUtils.update();
   }

   @Inject(
      method = {"method_1508()V"},
      at = {@At("RETURN")}
   )
   private void kothAfterInputEvents(CallbackInfo callbackInfo) {
      ClientThreadUtils.updateOptionsInstance();
   }

   @Inject(
      method = {"method_1574()V"},
      at = {@At("HEAD")}
   )
   private void onTick(CallbackInfo callbackInfo) {
      LightPacketCache.INSTANCE.processPendingLight();
      ClientPlayNetworkHandler handler = MinecraftClient.getInstance().getNetworkHandler();
      SusLiveBlockHook.bindSharedActions(this.field_1687, handler == null ? null : handler.getConnection());
      SusOwnCheck.tickClient(MinecraftClient.getInstance());
      if (this.field_1687 != null) {
         ModuleRegistry.onGameTick();
      }
   }

   @Inject(
      method = {"method_1574()V"},
      at = {@At("RETURN")}
   )
   private void kothAfterTick(CallbackInfo callbackInfo) {
      ClientThreadUtils.updateFlag();
   }

   @Inject(
      method = {"method_1590(Z)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothBotOwnsBreak(boolean kothBotFlag, CallbackInfo callbackInfo) {
      AutoBuilder builder = (AutoBuilder)ModuleRegistry.getModule(AutoBuilder.class);
      if (builder != null && builder.didBlockUpdateThisTick()) {
         callbackInfo.cancel();
      } else {
         SpawnerProtect spawnerProtect = (SpawnerProtect)ModuleRegistry.getModule(SpawnerProtect.class);
         if (spawnerProtect != null && spawnerProtect.isBreakingSpawner()) {
            callbackInfo.cancel();
         } else {
            AutoElytraFinder elytra = (AutoElytraFinder)ModuleRegistry.getModule(AutoElytraFinder.class);
            if (elytra != null && elytra.isBreakingBlock()) {
               callbackInfo.cancel();
            } else if (ClientThreadUtils.isFlag2()) {
               callbackInfo.cancel();
            }
         }
      }
   }

   @ModifyVariable(
      method = {"method_1590(Z)V"},
      at = {@At("HEAD")},
      argsOnly = true
   )
   private boolean kothMinerV2HoldsAttack(boolean kothMinerFlag) {
      if (kothMinerFlag) {
         return true;
      } else {
         AutoAreaMiner miner = (AutoAreaMiner)ModuleRegistry.getModule(AutoAreaMiner.class);
         if (miner == null || !miner.isEngineActive()) {
            AnchorHunter hunter = (AnchorHunter)ModuleRegistry.getModule(AnchorHunter.class);
            if (hunter == null || !hunter.isMiningAnchor()) {
               return false;
            }
         }

         this.field_1771 = 0;
         return true;
      }
   }

   @Inject(
      method = {"method_1536()Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothSilentAimAttack(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      Boolean result = ClientThreadUtils.getMaxDeque();
      if (result != null) {
         callbackInfoReturnable.setReturnValue(result);
      }
   }

   @Inject(
      method = {"method_1536()Z"},
      at = {@At("RETURN")}
   )
   private void kothAfterAttack(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      ClientThreadUtils.updateMax();
   }

   @ModifyReturnValue(
      method = {"method_1522()Lnet/minecraft/class_276;"},
      at = {@At("RETURN")}
   )
   private Framebuffer kothe$gui3dFramebuffer(Framebuffer framebuffer) {
      Framebuffer override = FramebufferSimpleUtils.getFramebuffer();
      return override != null ? override : framebuffer;
   }

   @WrapOperation(
      method = {"method_1523(Z)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_757;method_3192(Lnet/minecraft/class_9779;Z)V"
      )}
   )
   private void kothe$gui3dGuard(GameRenderer gameRenderer, RenderTickCounter renderTickCounter, boolean kothgui3dGuardFlag, Operation<Void> operation) {
      try {
         operation.call(new Object[]{gameRenderer, renderTickCounter, kothgui3dGuardFlag});
      } finally {
         FramebufferSimpleUtils.updateCompositeBegin();
      }
   }

   @Inject(
      method = {"method_15993()V"},
      at = {@At("HEAD")}
   )
   private void kothe$gui3dResize(CallbackInfo callbackInfo) {
      FramebufferSimpleUtils.updateCompositeBegin();
   }
}
