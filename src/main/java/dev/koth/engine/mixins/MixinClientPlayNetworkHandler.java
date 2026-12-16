package dev.koth.engine.mixins;

import dev.koth.engine.categories.donutsmp.ActivityRadar;
import dev.koth.engine.categories.donutsmp.FakePay;
import dev.koth.engine.categories.donutsmp.FakeStats;
import dev.koth.engine.categories.donutsmp.TerrainScanner;
import dev.koth.engine.categories.visuals.SpawnerFinder;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.utils.SusLiveBlockHook;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.LightUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPlayNetworkHandler.class})
public class MixinClientPlayNetworkHandler {
   @Inject(
      method = {"method_45730(Ljava/lang/String;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothFakePay(String kothFakeText, CallbackInfo callbackInfo) {
      FakePay fakePay = (FakePay)ModuleRegistry.getModule(FakePay.class);
      if (fakePay != null && fakePay.isEnabled() && fakePay.interceptPayCommand(kothFakeText)) {
         callbackInfo.cancel();
      } else {
         FakeStats fakeStats = (FakeStats)ModuleRegistry.getModule(FakeStats.class);
         if (fakeStats != null && fakeStats.isEnabled() && fakeStats.interceptBalanceCommand(kothFakeText)) {
            callbackInfo.cancel();
         }
      }
   }

   @Inject(
      method = {"method_11094(Lnet/minecraft/class_2622;)V"},
      at = {@At("TAIL")}
   )
   private void kothSpawnerFinderBlockEntity(BlockEntityUpdateS2CPacket blockEntityUpdateS2CPacket, CallbackInfo callbackInfo) {
      SpawnerFinder.handleInstance(blockEntityUpdateS2CPacket.getPos());
   }

   @Inject(
      method = {"onChunkData"},
      at = {@At("TAIL")}
   )
   private void kothTerrainChunkApplied(ChunkDataS2CPacket packet, CallbackInfo ci) {
      TerrainScanner.onAppliedPacket(packet);
      ActivityRadar.onAppliedPacket(packet);
   }

   @Inject(
      method = {"onBlockUpdate"},
      at = {@At("TAIL")}
   )
   private void kothTerrainBlockApplied(BlockUpdateS2CPacket packet, CallbackInfo ci) {
      TerrainScanner.onAppliedPacket(packet);
      ActivityRadar.onAppliedPacket(packet);
   }

   @Inject(
      method = {"onChunkDeltaUpdate"},
      at = {@At("TAIL")}
   )
   private void kothTerrainDeltaApplied(ChunkDeltaUpdateS2CPacket packet, CallbackInfo ci) {
      TerrainScanner.onAppliedPacket(packet);
      ActivityRadar.onAppliedPacket(packet);
   }

   @Inject(
      method = {"onLightUpdate"},
      at = {@At("TAIL")}
   )
   private void kothActivityLightApplied(LightUpdateS2CPacket packet, CallbackInfo ci) {
      ActivityRadar.onAppliedPacket(packet);
   }

   @Inject(
      method = {"onPlayerRespawn"},
      at = {@At("TAIL")}
   )
   private void kothSusRespawnApplied(PlayerRespawnS2CPacket packet, CallbackInfo ci) {
      ClientPlayNetworkHandler self = (ClientPlayNetworkHandler)(Object)this;
      SusLiveBlockHook.onRespawnApplied(self.getConnection(), packet, MinecraftClient.getInstance().world);
   }
}
