package dev.koth.engine.core;

import dev.koth.engine.categories.bots.AnchorHunter;
import dev.koth.engine.categories.bots.AutoAreaMiner;
import dev.koth.engine.categories.bots.AutoAuctionFlipper;
import dev.koth.engine.categories.bots.AutoBuilder;
import dev.koth.engine.categories.bots.AutoElytraFinder;
import dev.koth.engine.categories.bots.AutoElytraPilot;
import dev.koth.engine.categories.bots.AutoTpaHere;
import dev.koth.engine.categories.bots.CrystalPvpBot;
import dev.koth.engine.categories.bots.RtpBaseAlert;
import dev.koth.engine.categories.bots.SpawnerProtect;
import dev.koth.engine.categories.bots.SwordPvpBot;
import dev.koth.engine.categories.bots.VillagerTradeBot;
import dev.koth.engine.categories.combat.AimAssist;
import dev.koth.engine.categories.combat.AnchorMacro;
import dev.koth.engine.categories.combat.AnchorMacroV2;
import dev.koth.engine.categories.combat.AutoAggroPearl;
import dev.koth.engine.categories.combat.AutoCart;
import dev.koth.engine.categories.combat.AutoClicker;
import dev.koth.engine.categories.combat.AutoHitCrystal;
import dev.koth.engine.categories.combat.AutoHitCrystalV2;
import dev.koth.engine.categories.combat.AutoHotbar;
import dev.koth.engine.categories.combat.AutoInventoryTotem;
import dev.koth.engine.categories.combat.AutoJumpReset;
import dev.koth.engine.categories.combat.AutoShieldBreaker;
import dev.koth.engine.categories.combat.AutoTotem;
import dev.koth.engine.categories.combat.AutoTrap;
import dev.koth.engine.categories.combat.AutoXP;
import dev.koth.engine.categories.combat.Criticals;
import dev.koth.engine.categories.combat.CrystalAura;
import dev.koth.engine.categories.combat.CrystalOptimizer;
import dev.koth.engine.categories.combat.HitBoxes;
import dev.koth.engine.categories.combat.HitSelect;
import dev.koth.engine.categories.combat.HitSwap;
import dev.koth.engine.categories.combat.KeyPearl;
import dev.koth.engine.categories.combat.MaceBomber;
import dev.koth.engine.categories.combat.ObsidianOptimizer;
import dev.koth.engine.categories.combat.PerfectWindCharge;
import dev.koth.engine.categories.combat.Reach;
import dev.koth.engine.categories.combat.SafeAnchor;
import dev.koth.engine.categories.combat.SilentAim;
import dev.koth.engine.categories.combat.TridentAssist;
import dev.koth.engine.categories.combat.TriggerBot;
import dev.koth.engine.categories.combat.WTap;
import dev.koth.engine.categories.configs.Configs;
import dev.koth.engine.categories.donutsmp.ActivityRadar;
import dev.koth.engine.categories.donutsmp.AntiVanish;
import dev.koth.engine.categories.donutsmp.AutoMine;
import dev.koth.engine.categories.donutsmp.AutoSell;
import dev.koth.engine.categories.donutsmp.AutoSellChest;
import dev.koth.engine.categories.donutsmp.Bloodhound;
import dev.koth.engine.categories.donutsmp.BoneDropper;
import dev.koth.engine.categories.donutsmp.ChunkFinder;
import dev.koth.engine.categories.donutsmp.ChunkFinderV2;
import dev.koth.engine.categories.donutsmp.DeepPlayerFinder;
import dev.koth.engine.categories.donutsmp.FakePay;
import dev.koth.engine.categories.donutsmp.FakeStats;
import dev.koth.engine.categories.donutsmp.GamblingRigger;
import dev.koth.engine.categories.donutsmp.NetheriteFinder;
import dev.koth.engine.categories.donutsmp.RegionMap;
import dev.koth.engine.categories.donutsmp.Relog;
import dev.koth.engine.categories.donutsmp.SeedAnalyzer;
import dev.koth.engine.categories.donutsmp.SilentHome;
import dev.koth.engine.categories.donutsmp.SpecialItemBuyer;
import dev.koth.engine.categories.donutsmp.StaffList;
import dev.koth.engine.categories.donutsmp.SusChunkFinder;
import dev.koth.engine.categories.donutsmp.SusChunkFinderV2;
import dev.koth.engine.categories.donutsmp.TerrainScanner;
import dev.koth.engine.categories.donutsmp.WanderingTraderFinder;
import dev.koth.engine.categories.misc.ACAlert;
import dev.koth.engine.categories.misc.AutoPot;
import dev.koth.engine.categories.misc.AutoPromo;
import dev.koth.engine.categories.misc.AutoTool;
import dev.koth.engine.categories.misc.BoatFly;
import dev.koth.engine.categories.misc.Capes;
import dev.koth.engine.categories.misc.CreamyKeys;
import dev.koth.engine.categories.misc.CustomCrosshair;
import dev.koth.engine.categories.misc.CustomSkin;
import dev.koth.engine.categories.misc.FOVSlider;
import dev.koth.engine.categories.misc.FakeCoordinates;
import dev.koth.engine.categories.misc.FakePlayer;
import dev.koth.engine.categories.misc.FastPlace;
import dev.koth.engine.categories.misc.Fastbreak;
import dev.koth.engine.categories.misc.InventoryCleaner;
import dev.koth.engine.categories.misc.KothRadio;
import dev.koth.engine.categories.misc.NameProtect;
import dev.koth.engine.categories.misc.PotionRefill;
import dev.koth.engine.categories.misc.SkinProtect;
import dev.koth.engine.categories.misc.TimeChanger;
import dev.koth.engine.categories.misc.WeatherChanger;
import dev.koth.engine.categories.misc.WeatherNotifier;
import dev.koth.engine.categories.misc.Zoom;
import dev.koth.engine.categories.movement.AutoSpear;
import dev.koth.engine.categories.movement.AutoWalk;
import dev.koth.engine.categories.movement.Flight;
import dev.koth.engine.categories.movement.Freecam;
import dev.koth.engine.categories.movement.KeepSprint;
import dev.koth.engine.categories.movement.PearlCatchAssist;
import dev.koth.engine.categories.movement.Scaffold;
import dev.koth.engine.categories.movement.SpeedHack;
import dev.koth.engine.categories.movement.Sprint;
import dev.koth.engine.categories.network.BackTrack;
import dev.koth.engine.categories.network.Blink;
import dev.koth.engine.categories.network.FakeLag;
import dev.koth.engine.categories.network.KnockbackDelay;
import dev.koth.engine.categories.settings.ClientSounds;
import dev.koth.engine.categories.settings.GUISettings;
import dev.koth.engine.categories.settings.License;
import dev.koth.engine.categories.settings.MiddleClickFriend;
import dev.koth.engine.categories.settings.Notifications;
import dev.koth.engine.categories.settings.Panic;
import dev.koth.engine.categories.settings.SelfDestruct;
import dev.koth.engine.categories.socials.Friends;
import dev.koth.engine.categories.theme.ThemeCustomizer;
import dev.koth.engine.categories.visuals.AngelWingsModule;
import dev.koth.engine.categories.visuals.Animations;
import dev.koth.engine.categories.visuals.AtmosphericParticles;
import dev.koth.engine.categories.visuals.BlockESP;
import dev.koth.engine.categories.visuals.BlockHighlight;
import dev.koth.engine.categories.visuals.BlockOverlay;
import dev.koth.engine.categories.visuals.ChinaHatModule;
import dev.koth.engine.categories.visuals.ConstellationsModule;
import dev.koth.engine.categories.visuals.CustomFlame;
import dev.koth.engine.categories.visuals.CustomSky;
import dev.koth.engine.categories.visuals.CustomWorld;
import dev.koth.engine.categories.visuals.DepthOfFieldModule;
import dev.koth.engine.categories.visuals.DynamicMistModule;
import dev.koth.engine.categories.visuals.DynamicReflectionsModule;
import dev.koth.engine.categories.visuals.FallingLeavesModule;
import dev.koth.engine.categories.visuals.FireFly;
import dev.koth.engine.categories.visuals.FootstepsModule;
import dev.koth.engine.categories.visuals.Freelook;
import dev.koth.engine.categories.visuals.Fullbright;
import dev.koth.engine.categories.visuals.HaloModule;
import dev.koth.engine.categories.visuals.HandCustomer;
import dev.koth.engine.categories.visuals.HandShader;
import dev.koth.engine.categories.visuals.HeatColor;
import dev.koth.engine.categories.visuals.HoleESP;
import dev.koth.engine.categories.visuals.ItemPhysicsPlus;
import dev.koth.engine.categories.visuals.JumpCircles;
import dev.koth.engine.categories.visuals.LandingFXModule;
import dev.koth.engine.categories.visuals.LootESP;
import dev.koth.engine.categories.visuals.MeteorShowerModule;
import dev.koth.engine.categories.visuals.MobESP;
import dev.koth.engine.categories.visuals.MotionBlur;
import dev.koth.engine.categories.visuals.NameTags;
import dev.koth.engine.categories.visuals.NoExplosions;
import dev.koth.engine.categories.visuals.NoFarmLag;
import dev.koth.engine.categories.visuals.NoFlame;
import dev.koth.engine.categories.visuals.Particles;
import dev.koth.engine.categories.visuals.PearlCatch;
import dev.koth.engine.categories.visuals.PearlPrediction;
import dev.koth.engine.categories.visuals.PlayerESP;
import dev.koth.engine.categories.visuals.PollenDriftModule;
import dev.koth.engine.categories.visuals.RealisticWater;
import dev.koth.engine.categories.visuals.ShockwaveModule;
import dev.koth.engine.categories.visuals.ShowHUD;
import dev.koth.engine.categories.visuals.ShulkerPreview;
import dev.koth.engine.categories.visuals.SpawnerFinder;
import dev.koth.engine.categories.visuals.SpotifyHUD;
import dev.koth.engine.categories.visuals.StorageESP;
import dev.koth.engine.categories.visuals.SwordInspect;
import dev.koth.engine.categories.visuals.TargetESP;
import dev.koth.engine.categories.visuals.TotemCounter;
import dev.koth.engine.categories.visuals.Trails;
import dev.koth.engine.categories.visuals.VisualQualityModule;
import dev.koth.engine.categories.visuals.VolumetricLightModule;
import dev.koth.engine.categories.visuals.Waypoints;
import dev.koth.engine.categories.visuals.WindFXModule;
import dev.koth.engine.entity.ClientThreadUtils;
import dev.koth.engine.gui.Button;
import dev.koth.engine.gui.TickProgress;
import dev.koth.engine.gui.ZoomHud;
import dev.koth.engine.render.QueueCommand;
import dev.koth.engine.render.VertexBuilderUtils;
import dev.koth.engine.utils.AutoVanish;
import dev.koth.engine.utils.ConnectionTimeUtils;
import dev.koth.engine.utils.Cooldown;
import dev.koth.engine.utils.DeltaAngle;
import dev.koth.engine.utils.DirExtractionUtils;
import dev.koth.engine.utils.EntityDamageUtils;
import dev.koth.engine.utils.ExtUtils;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.InstanceTimeUtils;
import dev.koth.engine.utils.InventoryPlayer;
import dev.koth.engine.utils.PlayerInputOverride;
import dev.koth.engine.utils.PlayerScaffold;
import dev.koth.engine.utils.ScaffoldTrade;
import dev.koth.engine.utils.SwordBot;
import dev.koth.engine.world.MathClampUtils;
import dev.koth.engine.world.SilentRotationPose;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public class ModuleRegistry {
   private static final Map<Class<? extends Module>, Module> modulesByClass = new IdentityHashMap<>();
   private static final List<Module> modules = new ArrayList<>();
   private static final Map<IconsPngType, List<Module>> modulesByCategory = new EnumMap<>(IconsPngType.class);

   private static void registerModule(Module module) {
      modules.add(module);
      modulesByClass.putIfAbsent((Class<? extends Module>)module.getClass(), module);
      modulesByCategory.get(module.getPageType()).add(module);
   }

   public static Module getModule(Class<? extends Module> clazz) {
      return modulesByClass.get(clazz);
   }

   public static List<Module> getModules() {
      return modules;
   }

   public static List<Module> getModulesByCategory(IconsPngType category) {
      return modulesByCategory.getOrDefault(category, new ArrayList<>());
   }

   public static void registerAllModules() {
      IconsPngType[] categories = IconsPngType.values();

      for (int i = 0; i < categories.length; i++) {
         modulesByCategory.put(categories[i], new ArrayList<>());
      }

      registerModule(new ACAlert());
      registerModule(new AimAssist());
      registerModule(new AnchorHunter());
      registerModule(new AnchorMacro());
      registerModule(new AnchorMacroV2());
      registerModule(new AntiVanish());
      registerModule(new AtmosphericParticles());
      registerModule(new AutoAggroPearl());
      registerModule(new AutoAreaMiner());
      registerModule(new AutoAuctionFlipper());
      registerModule(new AutoBuilder());
      registerModule(new AutoCart());
      registerModule(new AutoClicker());
      registerModule(new AutoElytraFinder());
      registerModule(new AutoElytraPilot());
      registerModule(new AutoHitCrystal());
      registerModule(new AutoHitCrystalV2());
      registerModule(new AutoHotbar());
      registerModule(new AutoInventoryTotem());
      registerModule(new AutoJumpReset());
      registerModule(new AutoMine());
      registerModule(new AutoPot());
      registerModule(new AutoPromo());
      registerModule(new AutoSell());
      registerModule(new AutoSellChest());
      registerModule(new AutoShieldBreaker());
      registerModule(new AutoSpear());
      registerModule(new AutoTool());
      registerModule(new AutoTotem());
      registerModule(new AutoTpaHere());
      registerModule(new AutoTrap());
      registerModule(new AutoWalk());
      registerModule(new AutoXP());
      registerModule(new BackTrack());
      registerModule(new Blink());
      registerModule(new BlockESP());
      registerModule(new BlockHighlight());
      registerModule(new BlockOverlay());
      registerModule(new Bloodhound());
      registerModule(new BoatFly());
      registerModule(new BoneDropper());
      registerModule(new Capes());
      registerModule(new ChunkFinder());
      registerModule(new ChunkFinderV2());
      registerModule(new ClientSounds());
      registerModule(new Configs());
      registerModule(new KothRadio());
      registerModule(new CreamyKeys());
      registerModule(new Criticals());
      registerModule(new CrystalAura());
      registerModule(new CrystalOptimizer());
      registerModule(new CrystalPvpBot());
      registerModule(new CustomCrosshair());
      registerModule(new CustomFlame());
      registerModule(new CustomSkin());
      registerModule(new CustomSky());
      registerModule(new CustomWorld());
      registerModule(new DeepPlayerFinder());
      registerModule(new FakeCoordinates());
      registerModule(new FakeLag());
      registerModule(new FakePay());
      registerModule(new FakePlayer());
      registerModule(new FakeStats());
      registerModule(new Fastbreak());
      registerModule(new FastPlace());
      registerModule(new FireFly());
      registerModule(new Flight());
      registerModule(new FOVSlider());
      registerModule(new Freecam());
      registerModule(new Freelook());
      registerModule(new Friends());
      registerModule(new Fullbright());
      registerModule(new GamblingRigger());
      registerModule(new GUISettings());
      registerModule(new HandCustomer());
      registerModule(new HandShader());
      registerModule(new HeatColor());
      registerModule(new HitBoxes());
      registerModule(new HitSelect());
      registerModule(new HitSwap());
      registerModule(new HoleESP());
      registerModule(new InventoryCleaner());
      registerModule(new JumpCircles());
      registerModule(new KeepSprint());
      registerModule(new KeyPearl());
      registerModule(new KnockbackDelay());
      registerModule(new License());
      registerModule(new LootESP());
      registerModule(new MaceBomber());
      registerModule(new MiddleClickFriend());
      registerModule(new MobESP());
      registerModule(new MotionBlur());
      registerModule(new NameProtect());
      registerModule(new NameTags());
      registerModule(new NetheriteFinder());
      registerModule(new NoExplosions());
      registerModule(new NoFarmLag());
      registerModule(new NoFlame());
      registerModule(new Notifications());
      registerModule(new ObsidianOptimizer());
      registerModule(new Panic());
      registerModule(new Particles());
      registerModule(new PearlCatch());
      registerModule(new PearlCatchAssist());
      registerModule(new PearlPrediction());
      registerModule(new PerfectWindCharge());
      registerModule(new PlayerESP());
      registerModule(new PotionRefill());
      registerModule(new Reach());
      registerModule(new RealisticWater());
      registerModule(new RegionMap());
      registerModule(new Relog());
      registerModule(new RtpBaseAlert());
      registerModule(new SafeAnchor());
      registerModule(new Scaffold());
      registerModule(new SeedAnalyzer());
      registerModule(new SelfDestruct());
      registerModule(new Animations());
      registerModule(new ShowHUD());
      registerModule(new SilentAim());
      registerModule(new SilentHome());
      registerModule(new SkinProtect());
      registerModule(new SpawnerFinder());
      registerModule(new SpawnerProtect());
      registerModule(new SpecialItemBuyer());
      registerModule(new SpeedHack());
      registerModule(new SpotifyHUD());
      registerModule(new Sprint());
      registerModule(new StaffList());
      registerModule(new StorageESP());
      registerModule(new ShulkerPreview());
      registerModule(new ItemPhysicsPlus());
      registerModule(new MeteorShowerModule());
      registerModule(new ConstellationsModule());
      registerModule(new PollenDriftModule());
      registerModule(new LandingFXModule());
      registerModule(new VisualQualityModule());
      registerModule(new FootstepsModule());
      registerModule(new ShockwaveModule());
      registerModule(new ChinaHatModule());
      registerModule(new HaloModule());
      registerModule(new AngelWingsModule());
      registerModule(new FallingLeavesModule());
      registerModule(new WindFXModule());
      registerModule(new DynamicMistModule());
      registerModule(new DepthOfFieldModule());
      registerModule(new DynamicReflectionsModule());
      registerModule(new VolumetricLightModule());
      registerModule(new ActivityRadar());
      registerModule(new TerrainScanner());
      registerModule(new SusChunkFinder());
      registerModule(new SusChunkFinderV2());
      registerModule(new SwordInspect());
      registerModule(new SwordPvpBot());
      registerModule(new TargetESP());
      registerModule(new ThemeCustomizer());
      registerModule(new TimeChanger());
      registerModule(new TotemCounter());
      registerModule(new Trails());
      registerModule(new TridentAssist());
      registerModule(new TriggerBot());
      registerModule(new VillagerTradeBot());
      registerModule(new WanderingTraderFinder());
      registerModule(new Waypoints());
      registerModule(new WeatherChanger());
      registerModule(new WeatherNotifier());
      registerModule(new WTap());
      registerModule(new Zoom());
   }

   public static void onGameTick() {
      if (!DirExtractionUtils.isFlag()) {
         ExtUtils.updateFlagAction();
         ClientThreadUtils.updateOptionsTime();
         PlayerInputOverride.updateFlagTick();
         EntityDamageUtils.updateTimeInstance();
         ConnectionTimeUtils.update();
         AutoBuilder autoBuilder = getModule(AutoBuilder.class) instanceof AutoBuilder ab ? ab : null;
         if (autoBuilder != null) {
            autoBuilder.updateTeamLeaving();
         }

         for (Module module : modules) {
            if (module.isEnabled()) {
               module.onReset();
            }
         }

         if (autoBuilder != null) {
            autoBuilder.updateRestockDestroyed();
            autoBuilder.updateCancelledWorld();
         }

         if (getModule(VillagerTradeBot.class) instanceof VillagerTradeBot villagerTradeBot) {
            villagerTradeBot.updateVillagerTrader();
         }

         InstanceTimeUtils.updateDequeArray();
         MathClampUtils.updateFlagClamp();
         SilentRotationPose.tick();
      }
   }

   public static void onEndClientTick() {
   }

   public static void dispatchPacketSend(InventoryPlayer packetSendEvent) {
      if (!DirExtractionUtils.isFlag()) {
         for (Module module : modules) {
            if (module.isEnabled()) {
               module.onPacketSend(packetSendEvent);
            }
         }
      }
   }

   public static void dispatchPacketReceive(AutoVanish packetReceiveEvent) {
      if (!DirExtractionUtils.isFlag()) {
         for (Module module : modules) {
            if (module.isEnabled()) {
               module.onPacketReceive(packetReceiveEvent);
            }
         }
      }
   }

   public static void dispatchRender3D(QueueCommand render3DEvent) {
      if (!DirExtractionUtils.isFlag()) {
         VertexBuilderUtils.handleCameraMatrix(render3DEvent.matrices);

         for (Module module : modules) {
            if (module.isEnabled()) {
               module.onRender3D(render3DEvent);
            }
         }

         if (getModule(AutoBuilder.class) instanceof AutoBuilder autoBuilder) {
            autoBuilder.handleStateEnum(render3DEvent);
            autoBuilder.handleWriteCamera(render3DEvent);
         }

         if (getModule(AutoAreaMiner.class) instanceof AutoAreaMiner autoAreaMiner && !autoAreaMiner.isEnabled()) {
            autoAreaMiner.handleProgressTick(render3DEvent);
         }

         if (getModule(VillagerTradeBot.class) instanceof VillagerTradeBot villagerTradeBot) {
            villagerTradeBot.handlePickCamera(render3DEvent);
         }

         VertexBuilderUtils.updateDrawImmediate();
      }
   }

   public static void dispatchRender2D(TickProgress render2DEvent) {
      if (!DirExtractionUtils.isFlag()) {
         for (Module module : modules) {
            if (module.isEnabled()) {
               module.onRender2D(render2DEvent);
            }
         }

         if (getModule(AutoBuilder.class) instanceof AutoBuilder autoBuilder) {
            autoBuilder.handleChestPlayer(render2DEvent);
            autoBuilder.handleBaseLeaving(render2DEvent);
         }

         if (getModule(VillagerTradeBot.class) instanceof VillagerTradeBot villagerTradeBot) {
            villagerTradeBot.handlePickRight(render2DEvent);
         }
      }
   }

   public static void dispatchZoomHud(ZoomHud event) {
      if (!DirExtractionUtils.isFlag()) {
         for (Module module : modules) {
            if (module.isEnabled()) {
               module.onZoomHud(event);
            }
         }
      }
   }

   public static void dispatchPostItemUse(Cooldown postItemUseEvent) {
      if (!DirExtractionUtils.isFlag()) {
         for (Module module : modules) {
            if (module.isEnabled()) {
               module.onPostItemUse(postItemUseEvent);
            }
         }
      }
   }

   public static void dispatchPreItemUse(ScaffoldTrade preItemUseEvent) {
      if (!DirExtractionUtils.isFlag()) {
         for (Module module : modules) {
            if (module.isEnabled()) {
               module.onPreItemUse(preItemUseEvent);
            }
         }

         if (getModule(VillagerTradeBot.class) instanceof VillagerTradeBot villagerTradeBot) {
            villagerTradeBot.handleVillagerTrader(preItemUseEvent);
         }
      }
   }

   public static void dispatchButtonClick(Button event) {
      if (!DirExtractionUtils.isFlag()) {
         for (Module module : modules) {
            if (module.isEnabled()) {
               module.onButtonClick(event);
            }
         }

         if (getModule(AutoBuilder.class) instanceof AutoBuilder autoBuilder) {
            autoBuilder.handleKeybindScreen(event);
         }
      }
   }

   public static void dispatchSwordBot(SwordBot event) {
      if (!DirExtractionUtils.isFlag()) {
         for (Module module : modules) {
            if (module.isEnabled()) {
               module.onSwordBot(event);
            }
         }

         if (getModule(AutoBuilder.class) instanceof AutoBuilder autoBuilder) {
            autoBuilder.handleKeybindScreen(event);
         }

         if (getModule(VillagerTradeBot.class) instanceof VillagerTradeBot villagerTradeBot) {
            villagerTradeBot.handleKeybindScreen(event);
         }
      }
   }

   public static void dispatchCameraAngle(DeltaAngle cameraEvent) {
      if (!DirExtractionUtils.isFlag()) {
         for (Module module : modules) {
            if (module.isEnabled()) {
               module.onCameraAngle(cameraEvent);
            }
         }
      }
   }

   public static void dispatchPlayerScaffold(PlayerScaffold event) {
      if (!DirExtractionUtils.isFlag()) {
         for (Module module : modules) {
            if (module.isEnabled()) {
               module.onPlayerScaffold(event);
            }
         }
      }
   }
}
