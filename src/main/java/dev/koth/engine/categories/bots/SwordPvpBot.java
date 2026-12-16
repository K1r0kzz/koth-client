package dev.koth.engine.categories.bots;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.gui.Button;
import dev.koth.engine.gui.ZoomHud;
import dev.koth.engine.utils.AutoVanish;
import dev.koth.engine.utils.DeltaAngle;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.InventoryPlayer;
import dev.koth.engine.utils.PlayerScaffold;
import dev.koth.engine.utils.ScissorTgtHandler;
import dev.koth.engine.utils.SwordBot;
import dev.koth.engine.utils.SwordBotConfig;
import dev.koth.engine.utils.SwordPlayer;
import dev.koth.engine.utils.WeaknessGodApi;
import dev.koth.engine.world.ThreadClientHandlerHandle;
import net.minecraft.util.math.Vec3d;

public class SwordPvpBot extends Module implements WeaknessGodApi, ThreadClientHandlerHandle, ScissorTgtHandler {
   private final SwordPlayer swordPlayer;
   private final BooleanSetting strafeSetting;
   private final BooleanSetting jumpResetSetting;
   private final IntegerSetting fightRangeSetting;
   private final BooleanSetting critHitsSetting;
   private final EnumSetting playstyleSetting = new EnumSetting(
      "Playstyle",
      "Untouchable keeps just outside the enemy's reach and only steps in to hit first. Aggressive stands closer and crits more.",
      "Untouchable",
      "Untouchable",
      "Aggressive"
   );
   private final EnumSetting turnSpeedSetting;

   public SwordPvpBot() {
      super("Sword PvP Bot", IconsPngType.BOTS);
      this.fightRangeSetting = new IntegerSetting(
         "Fight Range", "How far away the bot looks for a player to fight. It keeps chasing a player it is already fighting.", 16, 6, 32, 1
      );
      this.turnSpeedSetting = new EnumSetting(
         "Turn Speed", "How fast the bot turns your view. Smooth looks the most human.", "Normal", "Smooth", "Normal", "Fast"
      );
      this.strafeSetting = new BooleanSetting("Strafe", "Circles left and right around the enemy so their hits miss.", true);
      this.jumpResetSetting = new BooleanSetting("Jump Reset", "Jumps the moment you get hit so you take less knockback.", true);
      this.critHitsSetting = new BooleanSetting("Crit Hits", "Jump-crits an enemy who runs away or turns their back. Never when they can hit you.", true);
      this.addSettings(
         new ConfigSetting[]{
            this.playstyleSetting, this.fightRangeSetting, this.turnSpeedSetting, this.strafeSetting, this.jumpResetSetting, this.critHitsSetting
         }
      );
      this.swordPlayer = new SwordPlayer(this);
   }

   @Override
   protected void onPlayerScaffold(PlayerScaffold playerScaffold) {
      this.swordPlayer.onMouseMove(playerScaffold);
   }

   public static float getTurnSpeedMultiplier(String fastSmoothText) {
      if ("Smooth".equalsIgnoreCase(fastSmoothText)) {
         return 0.75F;
      } else {
         return "Fast".equalsIgnoreCase(fastSmoothText) ? 1.15F : 1.0F;
      }
   }

   @Override
   protected void onSwordBot(SwordBot swordBot) {
      this.swordPlayer.onKeyInput(swordBot);
   }

   public static boolean isSwordBotActive() {
      return ModuleRegistry.getModule(SwordPvpBot.class) instanceof SwordPvpBot swordPvpBot
         && swordPvpBot.isEnabled()
         && swordPvpBot.swordPlayer.isBotControlling();
   }

   @Override
   protected void onPacketReceive(AutoVanish autoVanish) {
      this.swordPlayer.onIncomingPacket(autoVanish);
   }

   @Override
   protected void onCameraAngle(DeltaAngle deltaAngle) {
      this.swordPlayer.onMouseDelta(deltaAngle);
   }

   public SwordBotConfig buildSettings() {
      return new SwordBotConfig(
         "Aggressive".equalsIgnoreCase(this.playstyleSetting.getCurrentOption()),
         this.fightRangeSetting.getValue(),
         getTurnSpeedMultiplier(this.turnSpeedSetting.getCurrentOption()),
         this.strafeSetting.isEnabled(),
         this.jumpResetSetting.isEnabled(),
         this.critHitsSetting.isEnabled()
      );
   }

   @Override
   protected void onEnable() {
      this.swordPlayer.resetAndShowWaiting();
   }

   @Override
   public boolean isGodWeaknessWaitingPlayer() {
      return this.isEnabled() && this.swordPlayer.isTargetLocked();
   }

   @Override
   protected void onZoomHud(ZoomHud zoomHud) {
      this.swordPlayer.onZoomInput(zoomHud);
   }

   @Override
   protected void onReset() {
      this.swordPlayer.onClientTick();
   }

   @Override
   protected void onButtonClick(Button button) {
      this.swordPlayer.onMouseButtonInput(button);
   }

   @Override
   protected void onPacketSend(InventoryPlayer inventoryPlayer) {
      this.swordPlayer.trackOutgoingPacket(inventoryPlayer);
   }

   @Override
   public ScissorTgtHandler.Snapshot getStatusSnapshot() {
      if (!this.isEnabled()) {
         return ScissorTgtHandler.Snapshot.INSTANCE;
      } else {
         ScissorTgtHandler.Snapshot menuTurnData = this.swordPlayer.getUiSnapshot();
         return menuTurnData == null ? ScissorTgtHandler.Snapshot.INSTANCE : menuTurnData;
      }
   }

   @Override
   protected void onDisable() {
      this.swordPlayer.onBotDisabled();
   }

   @Override
   public void handlePlayerReduction(Vec3d vec, boolean playerReductionFlag) {
      if (this.isEnabled()) {
         this.swordPlayer.recordHookTimeFromVec(vec, playerReductionFlag);
      }
   }
}
