package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.lifecycle.FrameStartEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.mixin.accessor.KeyBindingAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.utils.CooldownTimer;
import dev.koth.combatengine.client.utils.MathRng;
import java.util.Objects;

public class AutoClicker extends Module {
   private static final CharSequence randomizationOption2 = CatalogText.literal("None");
   private static final CharSequence randomizationOption = CatalogText.literal("Normal");
   private static FloatRangeSetting cps;
   private static ChoiceSetting randomization;
   private static ItemListSetting itemWhitelist;
   private static HotbarSlotsSetting hotbarWhitelist;
   private static BooleanSetting requireClick;
   private static BooleanSetting breakBlocks;
   private CooldownTimer clickRateTimer;
   private CooldownTimer burstTimer;
   private int burstClickCount;
   private long nextClickMillis;
   private double intervalScale;
   private double currentClicksPerSecond;
   private double targetClicksPerSecond;
   private long nextRateChangeMillis;
   private double previousIntervalMillis;
   private int similarIntervalCount;

   public AutoClicker() {
      super(new ModuleInfo(CatalogText.literal("Auto Clicker"), CatalogText.literal("Clicks the attack button for you"), ModuleCategory.COMBAT, false));
   }

   public static void appendBootstrapSettings(AutoClicker Module) {
      CatalogSettings.append(Module, cps);
      CatalogSettings.append(Module, randomization);
      CatalogSettings.append(Module, itemWhitelist);
      CatalogSettings.append(Module, hotbarWhitelist);
      CatalogSettings.append(Module, requireClick);
      CatalogSettings.append(Module, breakBlocks);
   }

   public static CharSequence bootstrapRandomizationOption() {
      return randomizationOption;
   }

   public static CharSequence bootstrapRandomizationOption2() {
      return randomizationOption2;
   }

   public static void assignBootstrapSettings(
      AutoClicker Module,
      HotbarSlotsSetting preparedHotbarWhitelist,
      BooleanSetting preparedBreakBlocks,
      ItemListSetting preparedItemWhitelist,
      BooleanSetting preparedRequireClick,
      FloatRangeSetting preparedCps,
      ChoiceSetting preparedRandomization
   ) {
      hotbarWhitelist = preparedHotbarWhitelist;
      breakBlocks = preparedBreakBlocks;
      itemWhitelist = preparedItemWhitelist;
      requireClick = preparedRequireClick;
      cps = preparedCps;
      randomization = preparedRandomization;
   }

   @Override
   public void postInitialize() {
      this.clickRateTimer = new CooldownTimer();
      this.burstTimer = new CooldownTimer();
      this.intervalScale = 0.85;
      cps.setAllowOutOfRange(true);
      requireClick.description(CatalogText.literal("Only click while the attack button is held"));
      breakBlocks.description(CatalogText.literal("Keep clicking while breaking a block"));
      randomization.description(CatalogText.literal("None clicks at a fixed rate in the middle of the CPS range"));
      cps.tooltip(CatalogText.literal("Timing"));
      randomization.tooltip(CatalogText.literal("Timing"));
      itemWhitelist.tooltip(CatalogText.literal("Conditions"));
      hotbarWhitelist.tooltip(CatalogText.literal("Conditions"));
   }

   @Override
   public void onEnable() {
      super.onEnable();

      try {
         Class.forName(CooldownTimer.class.getName(), true, CooldownTimer.class.getClassLoader());
      } catch (ClassNotFoundException var5) {
         throw new IllegalStateException("Resolved class initialization failed", var5);
      }

      Objects.requireNonNull(this.clickRateTimer, "object reference is null").reset();

      try {
         Class.forName(FloatRangeSetting.class.getName(), true, FloatRangeSetting.class.getClassLoader());
      } catch (ClassNotFoundException var4) {
         throw new IllegalStateException("Resolved class initialization failed", var4);
      }

      float initialRate = Objects.requireNonNull(cps, "object reference is null").sampleGaussian();
      this.targetClicksPerSecond = initialRate;
      this.currentClicksPerSecond = initialRate;
      this.nextRateChangeMillis = 0L;
      this.nextClickMillis = 0L;

      try {
         Class.forName(CooldownTimer.class.getName(), true, CooldownTimer.class.getClassLoader());
      } catch (ClassNotFoundException var3) {
         throw new IllegalStateException("Resolved class initialization failed", var3);
      }

      Objects.requireNonNull(this.burstTimer, "object reference is null").reset();
      this.burstClickCount = 0;
   }

   @Subscribe
   private void onFrameStart(FrameStartEvent event) {
      long now = System.nanoTime() / 1000000L;
      if (this.shouldSuppressClick()) {
         this.nextClickMillis = Math.max(this.nextClickMillis, now);
      } else if (now >= this.nextClickMillis) {
         client.attackCooldown = 0;
         KeyBindingAccessor attack = (KeyBindingAccessor)client.options.attackKey;
         attack.setTimesPressed(attack.getTimesPressed() + 1);
         this.nextClickMillis = Math.max(this.nextClickMillis, now - 40L) + this.computeClickIntervalMillis();
      }
   }

   private boolean shouldSuppressClick() {
      return this.isOutsideWorld()
         || MinecraftRenderState.getScreen() != null
         || client.player.isUsingItem()
         || client.interactionManager == null
         || !breakBlocks.getValue() && client.interactionManager.isBreakingBlock()
         || requireClick.getValue() && !client.options.attackKey.isPressed()
         || !itemWhitelist.acceptsHeldItem()
         || !hotbarWhitelist.permitsCurrentSlot();
   }

   private long computeClickIntervalMillis() {
      if (randomization.isSelected(randomizationOption2)) {
         return (long)(2000.0 / (cps.getLower() + cps.getUpper()));
      } else {
         if (this.clickRateTimer.hasElapsedMillis((double)this.nextRateChangeMillis)) {
            this.targetClicksPerSecond = cps.sampleGaussian();
            this.nextRateChangeMillis = (long)(2500.0 + MathRng.random.nextDouble() * 3500.0);
            this.clickRateTimer.reset();
         }

         this.currentClicksPerSecond = this.currentClicksPerSecond + (this.targetClicksPerSecond - this.currentClicksPerSecond) * 0.05;
         this.currentClicksPerSecond = Math.max((double)cps.getLower(), Math.min((double)cps.getUpper(), this.currentClicksPerSecond));
         double nominalInterval = 1000.0 / this.currentClicksPerSecond;
         double scaledInterval = nominalInterval * this.intervalScale;
         double interval = scaledInterval
            + MathRng.random.nextGaussian() * scaledInterval * 0.2
            - Math.log(1.0 - MathRng.random.nextDouble()) * scaledInterval * 0.1;
         if (MathRng.random.nextDouble() < 0.04) {
            interval += 140.0 + MathRng.random.nextDouble() * 260.0;
         }

         interval = Math.max(scaledInterval * 0.55, interval);
         double similarityThreshold = scaledInterval * 0.3;
         if (Math.abs(interval - this.previousIntervalMillis) < similarityThreshold && ++this.similarIntervalCount >= 5) {
            interval += 60.0 + MathRng.random.nextDouble() * 100.0;
            this.similarIntervalCount = 0;
         } else if (Math.abs(interval - this.previousIntervalMillis) >= similarityThreshold) {
            this.similarIntervalCount = 0;
         }

         this.previousIntervalMillis = interval;
         this.intervalScale = Math.max(0.5, Math.min(1.1, this.intervalScale + (nominalInterval - interval) / nominalInterval * 0.03));
         return (long)interval;
      }
   }
}
