package dev.koth.combatengine.client.init;

import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.HudModule;
import dev.koth.combatengine.client.modules.hud.HudElement;
import dev.koth.combatengine.client.modules.impl.combat.AimAssist;
import dev.koth.combatengine.client.modules.impl.combat.AutoAnchor;
import dev.koth.combatengine.client.modules.impl.combat.AutoCart;
import dev.koth.combatengine.client.modules.impl.combat.AutoClicker;
import dev.koth.combatengine.client.modules.impl.combat.AutoCrystal;
import dev.koth.combatengine.client.modules.impl.combat.AutoMace;
import dev.koth.combatengine.client.modules.impl.combat.Backtrack;
import dev.koth.combatengine.client.modules.impl.combat.Criticals;
import dev.koth.combatengine.client.modules.impl.combat.CrystalOptimizer;
import dev.koth.combatengine.client.modules.impl.combat.Displace;
import dev.koth.combatengine.client.modules.impl.combat.Hitboxes;
import dev.koth.combatengine.client.modules.impl.combat.KnockbackDelay;
import dev.koth.combatengine.client.modules.impl.combat.MaceSwap;
import dev.koth.combatengine.client.modules.impl.combat.Piercing;
import dev.koth.combatengine.client.modules.impl.combat.ShieldBreaker;
import dev.koth.combatengine.client.modules.impl.combat.SpearAssist;
import dev.koth.combatengine.client.modules.impl.combat.SpearLunge;
import dev.koth.combatengine.client.modules.impl.combat.SpearReach;
import dev.koth.combatengine.client.modules.impl.combat.TotemHit;
import dev.koth.combatengine.client.modules.impl.combat.TriggerBot;
import dev.koth.combatengine.client.modules.impl.combat.XBow;
import dev.koth.combatengine.client.modules.impl.internals.Prevent;
import dev.koth.combatengine.client.modules.impl.internals.Protect;
import dev.koth.combatengine.client.modules.impl.internals.Transactions;
import dev.koth.combatengine.client.modules.impl.movement.AutoWalk;
import dev.koth.combatengine.client.modules.impl.movement.DiveBomb;
import dev.koth.combatengine.client.modules.impl.movement.FastStairs;
import dev.koth.combatengine.client.modules.impl.movement.GUIWalk;
import dev.koth.combatengine.client.modules.impl.movement.HighJump;
import dev.koth.combatengine.client.modules.impl.movement.JumpReset;
import dev.koth.combatengine.client.modules.impl.movement.KeepSprint;
import dev.koth.combatengine.client.modules.impl.movement.KeyCharge;
import dev.koth.combatengine.client.modules.impl.movement.NoJumpDelay;
import dev.koth.combatengine.client.modules.impl.movement.NoSlow;
import dev.koth.combatengine.client.modules.impl.movement.NullMove;
import dev.koth.combatengine.client.modules.impl.movement.Speed;
import dev.koth.combatengine.client.modules.impl.movement.Sprint;
import dev.koth.combatengine.client.modules.impl.movement.SprintReset;
import dev.koth.combatengine.client.modules.impl.movement.Step;
import dev.koth.combatengine.client.modules.impl.movement.Timer;
import dev.koth.combatengine.client.modules.impl.movement.Velocity;
import dev.koth.combatengine.client.modules.impl.render.AimVisualizer;
import dev.koth.combatengine.client.modules.impl.render.Ambience;
import dev.koth.combatengine.client.modules.impl.render.ArmorStatus;
import dev.koth.combatengine.client.modules.impl.render.ArrayList;
import dev.koth.combatengine.client.modules.impl.render.Chams;
import dev.koth.combatengine.client.modules.impl.render.ChinaHat;
import dev.koth.combatengine.client.modules.impl.render.Coordinates;
import dev.koth.combatengine.client.modules.impl.render.Freecam;
import dev.koth.combatengine.client.modules.impl.render.FullBright;
import dev.koth.combatengine.client.modules.impl.render.HandChams;
import dev.koth.combatengine.client.modules.impl.render.Hotbar;
import dev.koth.combatengine.client.modules.impl.render.InfoBar;
import dev.koth.combatengine.client.modules.impl.render.ItemESP;
import dev.koth.combatengine.client.modules.impl.render.Keybinds;
import dev.koth.combatengine.client.modules.impl.render.LightESP;
import dev.koth.combatengine.client.modules.impl.render.NoRender;
import dev.koth.combatengine.client.modules.impl.render.Notifications;
import dev.koth.combatengine.client.modules.impl.render.Offhand;
import dev.koth.combatengine.client.modules.impl.render.Particles;
import dev.koth.combatengine.client.modules.impl.render.PlayerESP;
import dev.koth.combatengine.client.modules.impl.render.PotionEffects;
import dev.koth.combatengine.client.modules.impl.render.SkyShaders;
import dev.koth.combatengine.client.modules.impl.render.SwingSpeed;
import dev.koth.combatengine.client.modules.impl.render.Target;
import dev.koth.combatengine.client.modules.impl.render.TargetESP;
import dev.koth.combatengine.client.modules.impl.render.Trails;
import dev.koth.combatengine.client.modules.impl.render.Trajectories;
import dev.koth.combatengine.client.modules.impl.render.ViewModel;
import dev.koth.combatengine.client.modules.impl.render.Xray;
import dev.koth.combatengine.client.modules.impl.utility.AntiTrap;
import dev.koth.combatengine.client.modules.impl.utility.AutoTotem;
import dev.koth.combatengine.client.modules.impl.utility.AutoTrap;
import dev.koth.combatengine.client.modules.impl.utility.ElytraSwap;
import dev.koth.combatengine.client.modules.impl.utility.FastUse;
import dev.koth.combatengine.client.modules.impl.utility.KeyPearl;
import dev.koth.combatengine.client.modules.impl.utility.MLG;
import dev.koth.combatengine.client.modules.impl.utility.MultiUse;
import dev.koth.combatengine.client.modules.impl.utility.PearlCatch;
import dev.koth.combatengine.client.modules.impl.utility.PearlGrapple;
import dev.koth.combatengine.client.modules.impl.utility.PotRefill;
import dev.koth.combatengine.client.modules.impl.utility.Replenish;
import dev.koth.combatengine.client.modules.impl.utility.SmartPot;
import dev.koth.combatengine.client.modules.impl.utility.Surround;
import dev.koth.combatengine.client.modules.impl.utility.TotemHand;
import dev.koth.combatengine.client.modules.impl.world.AttributeMine;
import dev.koth.combatengine.client.modules.impl.world.AutoTool;
import dev.koth.combatengine.client.modules.impl.world.BlockBruteforcer;
import dev.koth.combatengine.client.modules.impl.world.ChestStealer;
import dev.koth.combatengine.client.modules.impl.world.NoBreakDelay;
import dev.koth.combatengine.client.modules.impl.world.Scaffold;
import dev.koth.combatengine.client.modules.impl.world.Tunneler;
import dev.koth.combatengine.client.modules.internals.ClickGui;
import dev.koth.combatengine.client.modules.internals.SilentAim;
import dev.koth.combatengine.client.modules.internals.Targets;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.settings.TextSetting;
import dev.koth.combatengine.client.ui.ColorTheme;
import java.awt.Color;

public final class FeatureDefaults {
   private FeatureDefaults() {
   }

   public static void initialize(AimAssist Module) {
      ChoiceSetting preparedFovMode = new ChoiceSetting(
         CatalogText.literal("FOV Mode"), CatalogText.literal("Single"), CatalogText.literal("Single"), CatalogText.literal("Split")
      );
      FloatSetting preparedRange = new FloatSetting(CatalogText.literal("Range"), 6.0F, 1.0F, 50.0F, 0.1F, CatalogText.literal(" blocks"));
      FloatSetting preparedPitchFOV = new FloatSetting(CatalogText.literal("Pitch FOV"), 90.0F, 0.0F, 180.0F, 1.0F, CatalogText.literal(" deg"));
      ItemListSetting preparedItemWhitelist = new ItemListSetting(CatalogText.literal("Item Whitelist"));
      BooleanSetting preparedRandom = new BooleanSetting(CatalogText.literal("Random"), false);
      BooleanSetting preparedSilentRotations = new BooleanSetting(CatalogText.literal("Silent Rotations"), false);
      FloatSetting preparedMultipoint = new FloatSetting(CatalogText.literal("Multipoint"), 50.0F, 0.0F, 100.0F, 1.0F, CatalogText.literal("%"));
      BooleanSetting preparedOnClick = new BooleanSetting(CatalogText.literal("On Click"), false);
      ChoiceSetting preparedTargetPriority = new ChoiceSetting(
         CatalogText.literal("Target Priority"),
         CatalogText.literal("Nearest"),
         CatalogText.literal("Nearest"),
         CatalogText.literal("FOV"),
         CatalogText.literal("HurtTick")
      );
      BooleanSetting preparedThroughWalls = new BooleanSetting(CatalogText.literal("Through Walls"), false);
      FloatSetting preparedVerticalSpeed = new FloatSetting(CatalogText.literal("Vertical Speed"), 2.0F, 0.0F, 10.0F, 0.1F);
      HotbarSlotsSetting preparedHotbarWhitelist = new HotbarSlotsSetting(CatalogText.literal("Hotbar Whitelist"));
      FloatSetting preparedHorizontalSpeed = new FloatSetting(CatalogText.literal("Horizontal Speed"), 5.0F, 0.0F, 10.0F, 0.1F);
      ChoiceSetting preparedAimMath = new ChoiceSetting(
         CatalogText.literal("Aim Math"),
         CatalogText.literal("Smooth"),
         CatalogText.literal("Smooth"),
         CatalogText.literal("Natural"),
         CatalogText.literal("Blatant")
      );
      ChoiceSetting preparedAimVector = new ChoiceSetting(
         CatalogText.literal("Aim Vector"), CatalogText.literal("Straight"), CatalogText.literal("Straight"), CatalogText.literal("Closest")
      );
      FloatSetting preparedFov = new FloatSetting(CatalogText.literal("FOV"), 90.0F, 0.0F, 360.0F, 1.0F, CatalogText.literal(" deg"));
      FloatSetting preparedYawFOV = new FloatSetting(CatalogText.literal("Yaw FOV"), 90.0F, 0.0F, 360.0F, 1.0F, CatalogText.literal(" deg"));
      AimAssist.assignBootstrapSettings(
         Module,
         preparedFovMode,
         preparedRange,
         preparedPitchFOV,
         preparedItemWhitelist,
         preparedRandom,
         preparedSilentRotations,
         preparedMultipoint,
         preparedOnClick,
         preparedTargetPriority,
         preparedThroughWalls,
         preparedVerticalSpeed,
         preparedHotbarWhitelist,
         preparedHorizontalSpeed,
         preparedAimMath,
         preparedAimVector,
         preparedFov,
         preparedYawFOV
      );
      Module.settings.clear();
      AimAssist.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(AimVisualizer Module) {
      FloatSetting preparedSize = new FloatSetting(CatalogText.literal("Size"), 0.15F, 0.05F, 0.5F, 0.01F, CatalogText.literal(" blocks"));
      ColorSetting preparedServerColor = new ColorSetting(CatalogText.literal("Server Color"), 255, 0, 0, 200);
      ColorSetting preparedClientColor = new ColorSetting(CatalogText.literal("Client Color"), 0, 0, 255, 200);
      AimVisualizer.assignBootstrapSettings(Module, preparedSize, preparedServerColor, preparedClientColor);
      Module.settings.clear();
      AimVisualizer.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Ambience Module) {
      ColorSetting preparedGradientColor = new ColorSetting(CatalogText.literal("Gradient color"), ColorTheme.bootstrapSecondaryColor(), false);
      ColorSetting preparedFogColorColor = new ColorSetting(CatalogText.literal("Fog color"), ColorTheme.bootstrapPrimaryColor(), false);
      IntSetting preparedTime = new IntSetting(CatalogText.literal("Time"), 18000, 0, 24000, CatalogText.literal(" ticks"));
      BooleanSetting preparedFogColorBoolean = new BooleanSetting(CatalogText.literal("Fog color"), false);
      BooleanSetting preparedGradient = new BooleanSetting(CatalogText.literal("Gradient"), true);
      ChoiceSetting preparedWeather = new ChoiceSetting(
         CatalogText.literal("Weather"),
         CatalogText.literal("Clear"),
         CatalogText.literal("Clear"),
         CatalogText.literal("Rain"),
         CatalogText.literal("Thunder")
      );
      IntSetting preparedFogDistance = new IntSetting(CatalogText.literal("Fog distance"), 16, 0, 48, CatalogText.literal(" chunks"));
      BooleanSetting preparedCustomTime = new BooleanSetting(CatalogText.literal("Custom time"), false);
      BooleanSetting preparedModifyWeather = new BooleanSetting(CatalogText.literal("Modify weather"), false);
      Ambience.assignBootstrapSettings(
         Module,
         preparedGradientColor,
         preparedFogColorColor,
         preparedTime,
         preparedFogColorBoolean,
         preparedGradient,
         preparedWeather,
         preparedFogDistance,
         preparedCustomTime,
         preparedModifyWeather
      );
      Module.settings.clear();
      Ambience.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(AntiTrap Module) {
      BooleanSetting preparedSigns = new BooleanSetting(CatalogText.literal("Signs"), true);
      BooleanSetting preparedHangingSigns = new BooleanSetting(CatalogText.literal("Hanging Signs"), true);
      BooleanSetting preparedGlowFrames = new BooleanSetting(CatalogText.literal("Glow Frames"), true);
      BooleanSetting preparedPaintings = new BooleanSetting(CatalogText.literal("Paintings"), true);
      BooleanSetting preparedChestMinecarts = new BooleanSetting(CatalogText.literal("Chest Minecarts"), true);
      BooleanSetting preparedArmorStands = new BooleanSetting(CatalogText.literal("Armor Stands"), true);
      BooleanSetting preparedNoInteract = new BooleanSetting(CatalogText.literal("No Interact"), true);
      BooleanSetting preparedItemFrames = new BooleanSetting(CatalogText.literal("Item Frames"), true);
      AntiTrap.assignBootstrapSettings(
         Module,
         preparedSigns,
         preparedHangingSigns,
         preparedGlowFrames,
         preparedPaintings,
         preparedChestMinecarts,
         preparedArmorStands,
         preparedNoInteract,
         preparedItemFrames
      );
      Module.settings.clear();
      AntiTrap.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(ArmorStatus Module) {
      Module.settings.clear();
      HudElement.appendBootstrapSettings(Module);
      HudModule.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(ArrayList Module) {
      ChoiceSetting preparedVisibilityFilter = new ChoiceSetting(
         CatalogText.literal("Visibility filter"), CatalogText.literal("Blacklist"), CatalogText.literal("Blacklist"), CatalogText.literal("Whitelist")
      );
      BooleanSetting preparedLowercase = new BooleanSetting(CatalogText.literal("Lowercase"), false);
      BooleanSetting preparedSuffixEnabled = new BooleanSetting(CatalogText.literal("Suffix Enabled"), true);
      ArrayList.assignBootstrapSettings(Module, preparedVisibilityFilter, preparedLowercase, preparedSuffixEnabled);
      Module.settings.clear();
      ArrayList.appendBootstrapSettings(Module);
      HudElement.appendBootstrapSettings(Module);
      HudModule.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(AttributeMine Module) {
      Module.settings.clear();
      Module.postInitialize();
   }

   public static void initialize(AutoAnchor Module) {
      FloatSetting preparedMinDamage = new FloatSetting(CatalogText.literal("Min Damage"), 1.0F, 0.0F, 20.0F, 0.5F, CatalogText.literal(" dmg"));
      BooleanSetting preparedCanPlaceLegit = new BooleanSetting(CatalogText.literal("Can Place Legit"), true);
      FloatRangeSetting preparedSafeBlockDelay = new FloatRangeSetting(
         CatalogText.literal("Safe block delay"), 0.0F, 1.0F, 0.0F, 10.0F, 1.0F, CatalogText.literal(" ticks")
      );
      ColorSetting preparedOutlineColor = new ColorSetting(CatalogText.literal("Outline Color"), Color.WHITE.getRGB(), true);
      IntSetting preparedSafetyTimeout = new IntSetting(CatalogText.literal("Safety Timeout"), 200, 0, 1000, CatalogText.literal(" ms"));
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"), AutoAnchor.bootstrapModeOption(), AutoAnchor.bootstrapModeOption2(), AutoAnchor.bootstrapModeOption(), AutoAnchor.bootstrapModeOption3()
      );
      BooleanSetting preparedGlowstoneStart = new BooleanSetting(CatalogText.literal("Glowstone Start"), false);
      FloatRangeSetting preparedChargeDelay = new FloatRangeSetting(
         CatalogText.literal("Charge Delay"), 1.0F, 1.0F, 0.0F, 20.0F, 1.0F, CatalogText.literal(" ticks")
      );
      BooleanSetting preparedRenderPosition = new BooleanSetting(CatalogText.literal("Render Position"), true);
      BooleanSetting preparedSafeAnchor = new BooleanSetting(CatalogText.literal("Safe Anchor"), false);
      IntSetting preparedExplodeSlot = new IntSetting(CatalogText.literal("Explode Slot"), 1, 1, 9);
      BooleanSetting preparedRepeat = new BooleanSetting(CatalogText.literal("Repeat"), true);
      ChoiceSetting preparedStyle = new ChoiceSetting(
         CatalogText.literal("Style"), AutoAnchor.bootstrapStyleOption(), AutoAnchor.bootstrapStyleOption(), AutoAnchor.bootstrapStyleOption2()
      );
      FloatRangeSetting preparedCharges = new FloatRangeSetting(CatalogText.literal("Charges"), 1.0F, 1.0F, 1.0F, 4.0F, 1.0F, CatalogText.literal(" charges"));
      FloatRangeSetting preparedExplodeDelay = new FloatRangeSetting(
         CatalogText.literal("Explode Delay"), 1.0F, 1.0F, 0.0F, 20.0F, 1.0F, CatalogText.literal(" ticks")
      );
      BooleanSetting preparedAutoAim = new BooleanSetting(CatalogText.literal("Auto Aim"), true);
      FloatSetting preparedRotationSpeed = new FloatSetting(CatalogText.literal("Rotation Speed"), 6.0F, 1.0F, 10.0F, 0.1F);
      ColorSetting preparedFillColor = new ColorSetting(CatalogText.literal("Fill Color"), ColorTheme.bootstrapForegroundColor().getRGB(), true);
      KeybindSetting preparedActivateKey = new KeybindSetting(CatalogText.literal("Activate Key"), InputKey.NONE);
      BooleanSetting preparedSilentAim = new BooleanSetting(CatalogText.literal("Silent Aim"), false);
      AutoAnchor.assignBootstrapSettings(
         Module,
         preparedMinDamage,
         preparedCanPlaceLegit,
         preparedSafeBlockDelay,
         preparedOutlineColor,
         preparedSafetyTimeout,
         preparedMode,
         preparedGlowstoneStart,
         preparedChargeDelay,
         preparedRenderPosition,
         preparedSafeAnchor,
         preparedExplodeSlot,
         preparedRepeat,
         preparedStyle,
         preparedCharges,
         preparedExplodeDelay,
         preparedAutoAim,
         preparedRotationSpeed,
         preparedFillColor,
         preparedActivateKey,
         preparedSilentAim
      );
      Module.settings.clear();
      AutoAnchor.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(AutoCart Module) {
      ItemListSetting preparedReturnItems = new ItemListSetting(CatalogText.literal("Return Items"));
      ChoiceSetting preparedReturnTo = new ChoiceSetting(
         CatalogText.literal("Return To"),
         AutoCart.bootstrapReturnToOption3(),
         AutoCart.bootstrapReturnToOption3(),
         AutoCart.bootstrapReturnToOption2(),
         AutoCart.bootstrapReturnToOption()
      );
      BooleanSetting preparedSilentRotations = new BooleanSetting(CatalogText.literal("Silent Rotations"), true);
      BooleanSetting preparedFreshArrowsOnly = new BooleanSetting(CatalogText.literal("Fresh Arrows Only"), true);
      HotbarSlotsSetting preparedReturnSlots = new HotbarSlotsSetting(CatalogText.literal("Return Slots"));
      MultiChoiceSetting preparedPlace = new MultiChoiceSetting(
         CatalogText.literal("Place"), AutoCart.bootstrapPlaceOption(), AutoCart.bootstrapPlaceOption2(), AutoCart.bootstrapPlaceOption3()
      );
      AutoCart.assignBootstrapSettings(
         Module, preparedReturnItems, preparedReturnTo, preparedSilentRotations, preparedFreshArrowsOnly, preparedReturnSlots, preparedPlace
      );
      Module.settings.clear();
      AutoCart.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(AutoClicker Module) {
      HotbarSlotsSetting preparedHotbarWhitelist = new HotbarSlotsSetting(CatalogText.literal("Hotbar Whitelist"));
      BooleanSetting preparedBreakBlocks = new BooleanSetting(CatalogText.literal("Break Blocks"), false);
      ItemListSetting preparedItemWhitelist = new ItemListSetting(CatalogText.literal("Item Whitelist"));
      BooleanSetting preparedRequireClick = new BooleanSetting(CatalogText.literal("Require Click"), true);
      FloatRangeSetting preparedCps = new FloatRangeSetting(CatalogText.literal("CPS"), 9.0F, 13.0F, 1.0F, 20.0F, 0.5F);
      ChoiceSetting preparedRandomization = new ChoiceSetting(
         CatalogText.literal("Randomization"),
         AutoClicker.bootstrapRandomizationOption(),
         AutoClicker.bootstrapRandomizationOption2(),
         AutoClicker.bootstrapRandomizationOption()
      );
      AutoClicker.assignBootstrapSettings(
         Module, preparedHotbarWhitelist, preparedBreakBlocks, preparedItemWhitelist, preparedRequireClick, preparedCps, preparedRandomization
      );
      Module.settings.clear();
      AutoClicker.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(AutoCrystal Module) {
      FloatRangeSetting preparedPlaceDelay = new FloatRangeSetting(
         CatalogText.literal("Place Delay"), 1.0F, 1.0F, 0.0F, 20.0F, 1.0F, CatalogText.literal(" ticks")
      );
      FloatRangeSetting preparedPlaceObsidianDelay = new FloatRangeSetting(
         CatalogText.literal("Place Obsidian Delay"), 1.0F, 1.0F, 0.0F, 10.0F, 1.0F, CatalogText.literal(" ticks")
      );
      BooleanSetting preparedSwitchBack = new BooleanSetting(CatalogText.literal("Switch Back"), true);
      BooleanSetting preparedFakePunch = new BooleanSetting(CatalogText.literal("Fake Punch"), false);
      FloatRangeSetting preparedBreakDelay = new FloatRangeSetting(
         CatalogText.literal("Break Delay"), 1.0F, 1.0F, 0.0F, 20.0F, 1.0F, CatalogText.literal(" ticks")
      );
      FloatRangeSetting preparedSwitchDelay = new FloatRangeSetting(
         CatalogText.literal("Switch Delay"), 1.0F, 1.0F, 0.0F, 10.0F, 1.0F, CatalogText.literal(" ticks")
      );
      BooleanSetting preparedPlaceObsidian = new BooleanSetting(CatalogText.literal("Place Obsidian"), false);
      HotbarSlotsSetting preparedHotbarWhitelist = new HotbarSlotsSetting(CatalogText.literal("Hotbar Whitelist"));
      ItemListSetting preparedItemWhitelist = new ItemListSetting(CatalogText.literal("Item Whitelist"));
      HotbarSlotsSetting preparedReturnSlots = new HotbarSlotsSetting(CatalogText.literal("Return Slots"));
      IntSetting preparedFailChance = new IntSetting(CatalogText.literal("Fail Chance"), 0, 0, 100, CatalogText.literal("%"));
      ChoiceSetting preparedReturnTo = new ChoiceSetting(
         CatalogText.literal("Return To"),
         AutoCrystal.bootstrapReturnToOption3(),
         AutoCrystal.bootstrapReturnToOption3(),
         AutoCrystal.bootstrapReturnToOption(),
         AutoCrystal.bootstrapReturnToOption2()
      );
      KeybindSetting preparedActivateKey = new KeybindSetting(CatalogText.literal("Activate Key"), InputKey.MOUSE_RIGHT);
      ItemListSetting preparedReturnItems = new ItemListSetting(CatalogText.literal("Return Items"));
      BooleanSetting preparedStopOnKill = new BooleanSetting(CatalogText.literal("Stop on kill"), false);
      AutoCrystal.assignBootstrapSettings(
         Module,
         preparedPlaceDelay,
         preparedPlaceObsidianDelay,
         preparedSwitchBack,
         preparedFakePunch,
         preparedBreakDelay,
         preparedSwitchDelay,
         preparedPlaceObsidian,
         preparedHotbarWhitelist,
         preparedItemWhitelist,
         preparedReturnSlots,
         preparedFailChance,
         preparedReturnTo,
         preparedActivateKey,
         preparedReturnItems,
         preparedStopOnKill
      );
      Module.settings.clear();
      AutoCrystal.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(AutoMace Module) {
      FloatRangeSetting preparedCps = new FloatRangeSetting(CatalogText.literal("CPS"), 6.0F, 12.0F, 1.0F, 20.0F, 0.5F);
      BooleanSetting preparedWorkWithMaceSwap = new BooleanSetting(CatalogText.literal("Work With Mace Swap"), false);
      FloatSetting preparedMultipoint = new FloatSetting(CatalogText.literal("Multipoint"), 50.0F, 0.0F, 100.0F, 1.0F, CatalogText.literal("%"));
      FloatSetting preparedPitchFOV = new FloatSetting(CatalogText.literal("Pitch FOV"), 90.0F, 0.0F, 180.0F, 1.0F, CatalogText.literal(" deg"));
      ChoiceSetting preparedTargetPriority = new ChoiceSetting(
         CatalogText.literal("Target Priority"),
         CatalogText.literal("Nearest"),
         CatalogText.literal("Nearest"),
         CatalogText.literal("FOV"),
         CatalogText.literal("HurtTick")
      );
      FloatSetting preparedRange = new FloatSetting(CatalogText.literal("Range"), 6.0F, 1.0F, 50.0F, 0.1F, CatalogText.literal(" blocks"));
      BooleanSetting preparedReEquipElytra = new BooleanSetting(CatalogText.literal("Re-Equip Elytra"), false);
      BooleanSetting preparedSilentRotations = new BooleanSetting(CatalogText.literal("Silent Rotations"), false);
      FloatSetting preparedFallDistance = new FloatSetting(CatalogText.literal("Fall Distance"), 1.5F, 0.5F, 9.0F, 0.1F, CatalogText.literal(" blocks"));
      BooleanSetting preparedAutomaticallyUnequipElytra = new BooleanSetting(CatalogText.literal("Automatically Unequip Elytra"), false);
      BooleanSetting preparedAutoAim = new BooleanSetting(CatalogText.literal("Auto Aim"), false);
      BooleanSetting preparedRandom = new BooleanSetting(CatalogText.literal("Random"), false);
      FloatSetting preparedVerticalSpeed = new FloatSetting(CatalogText.literal("Vertical Speed"), 2.0F, 0.0F, 10.0F, 0.1F);
      BooleanSetting preparedThroughWalls = new BooleanSetting(CatalogText.literal("Through Walls"), false);
      FloatSetting preparedYawFOV = new FloatSetting(CatalogText.literal("Yaw FOV"), 90.0F, 0.0F, 360.0F, 1.0F, CatalogText.literal(" deg"));
      ChoiceSetting preparedUnequipTiming = new ChoiceSetting(
         CatalogText.literal("Unequip Timing"), CatalogText.literal("Late"), CatalogText.literal("Normal"), CatalogText.literal("Late")
      );
      FloatSetting preparedHorizontalSpeed = new FloatSetting(CatalogText.literal("Horizontal Speed"), 2.0F, 0.0F, 10.0F, 0.1F);
      FloatSetting preparedLateWindow = new FloatSetting(CatalogText.literal("Late Window"), 6.0F, 5.0F, 12.0F, 1.0F, CatalogText.literal(" ticks"));
      ChoiceSetting preparedAimMath = new ChoiceSetting(
         CatalogText.literal("Aim Math"),
         CatalogText.literal("Smooth"),
         CatalogText.literal("Smooth"),
         CatalogText.literal("Natural"),
         CatalogText.literal("Blatant")
      );
      ChoiceSetting preparedAimVector = new ChoiceSetting(
         CatalogText.literal("Aim Vector"), CatalogText.literal("Straight"), CatalogText.literal("Straight"), CatalogText.literal("Closest")
      );
      AutoMace.assignBootstrapSettings(
         Module,
         preparedCps,
         preparedWorkWithMaceSwap,
         preparedMultipoint,
         preparedPitchFOV,
         preparedTargetPriority,
         preparedRange,
         preparedReEquipElytra,
         preparedSilentRotations,
         preparedFallDistance,
         preparedAutomaticallyUnequipElytra,
         preparedAutoAim,
         preparedRandom,
         preparedVerticalSpeed,
         preparedThroughWalls,
         preparedYawFOV,
         preparedUnequipTiming,
         preparedHorizontalSpeed,
         preparedLateWindow,
         preparedAimMath,
         preparedAimVector
      );
      Module.settings.clear();
      AutoMace.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(AutoTool Module) {
      BooleanSetting preparedRequireClick = new BooleanSetting(CatalogText.literal("Require click"), true);
      BooleanSetting preparedSwitchBack = new BooleanSetting(CatalogText.literal("Switch back"), true);
      BooleanSetting preparedRequireShift = new BooleanSetting(CatalogText.literal("Require shift"), true);
      AutoTool.assignBootstrapSettings(Module, preparedRequireClick, preparedSwitchBack, preparedRequireShift);
      Module.settings.clear();
      AutoTool.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(AutoTotem Module) {
      BooleanSetting preparedHealthSwap = new BooleanSetting(CatalogText.literal("Health Swap"), false);
      ChoiceSetting preparedRestoreItem = new ChoiceSetting(
         CatalogText.literal("Restore Item"),
         AutoTotem.bootstrapRestoreItemOption(),
         AutoTotem.bootstrapRestoreItemOption(),
         AutoTotem.bootstrapRestoreItemOption2()
      );
      IntSetting preparedSlotToRefillTotem = new IntSetting(CatalogText.literal("Slot to Refill Totem"), 9, 1, 9);
      IntSetting preparedRestoreAbove = new IntSetting(CatalogText.literal("Restore Above"), 12, 1, 20, CatalogText.literal(" hp"));
      IntSetting preparedEquipBelow = new IntSetting(CatalogText.literal("Equip Below"), 8, 1, 19, CatalogText.literal(" hp"));
      BooleanSetting preparedRefillHotbar = new BooleanSetting(CatalogText.literal("Refill Hotbar"), false);
      AutoTotem.assignBootstrapSettings(
         Module, preparedHealthSwap, preparedRestoreItem, preparedSlotToRefillTotem, preparedRestoreAbove, preparedEquipBelow, preparedRefillHotbar
      );
      Module.settings.clear();
      AutoTotem.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(AutoTrap Module) {
      BooleanSetting preparedSilentRotations = new BooleanSetting(CatalogText.literal("Silent Rotations"), true);
      IntSetting preparedPlaceDelay = new IntSetting(CatalogText.literal("Place Delay"), 1, 0, 4, CatalogText.literal(" ticks"));
      BooleanSetting preparedOnlyStationary = new BooleanSetting(CatalogText.literal("Only Stationary"), true);
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"), AutoTrap.bootstrapModeOption2(), AutoTrap.bootstrapModeOption2(), AutoTrap.bootstrapModeOption()
      );
      AutoTrap.assignBootstrapSettings(Module, preparedSilentRotations, preparedPlaceDelay, preparedOnlyStationary, preparedMode);
      Module.settings.clear();
      AutoTrap.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Surround Module) {
      Surround.assignBootstrapSettings(
         new BooleanSetting(CatalogText.literal("Silent Aim"), true),
         new FloatSetting(CatalogText.literal("Rotation Speed"), 10.0F, 1.0F, 10.0F, 0.1F),
         new IntSetting(CatalogText.literal("Place Delay"), 0, 0, 5, CatalogText.literal(" ticks")),
         new BooleanSetting(CatalogText.literal("Blast Proof Only"), false),
         new BooleanSetting(CatalogText.literal("Center"), true)
      );
      Module.settings.clear();
      Surround.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(AutoWalk Module) {
      Module.settings.clear();
      Module.postInitialize();
   }

   public static void initialize(Backtrack Module) {
      HotbarSlotsSetting preparedHotbarWhitelist = new HotbarSlotsSetting(CatalogText.literal("Hotbar Whitelist"));
      ColorSetting preparedOutlineColor = new ColorSetting(CatalogText.literal("Outline Color"), Color.WHITE.getRGB(), true);
      IntSetting preparedMaximumHurtTime = new IntSetting(CatalogText.literal("Maximum Hurt Time"), 10, 0, 10, CatalogText.literal(" ticks"));
      FloatRangeSetting preparedHoldTime = new FloatRangeSetting(
         CatalogText.literal("Hold Time"), 100.0F, 100.0F, 0.0F, 500.0F, 5.0F, CatalogText.literal(" ms")
      );
      ItemListSetting preparedItemWhitelist = new ItemListSetting(CatalogText.literal("Item Whitelist"));
      ColorSetting preparedFillColor = new ColorSetting(CatalogText.literal("Fill Color"), ColorTheme.bootstrapForegroundColor().getRGB(), true);
      Backtrack.assignBootstrapSettings(
         Module, preparedHotbarWhitelist, preparedOutlineColor, preparedMaximumHurtTime, preparedHoldTime, preparedItemWhitelist, preparedFillColor
      );
      Module.settings.clear();
      Backtrack.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(BlockBruteforcer Module) {
      IntSetting preparedRadius = new IntSetting(CatalogText.literal("Radius"), 5, 1, 8, CatalogText.literal(" blocks"));
      IntSetting preparedUp = new IntSetting(CatalogText.literal("Up"), 3, 0, 64, CatalogText.literal(" blocks"));
      IntSetting preparedDelay = new IntSetting(CatalogText.literal("Delay"), 0, 0, 10, CatalogText.literal(" ticks"));
      IntSetting preparedDown = new IntSetting(CatalogText.literal("Down"), 3, 0, 64, CatalogText.literal(" blocks"));
      IntSetting preparedBlocksPerTick = new IntSetting(CatalogText.literal("Blocks Per Tick"), 4, 1, 5, CatalogText.literal(" blocks"));
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"), CatalogText.literal("Abort"), CatalogText.literal("Abort"), CatalogText.literal("Start")
      );
      BooleanSetting preparedFreezeMovement = new BooleanSetting(CatalogText.literal("Freeze Movement"), true);
      BlockBruteforcer.assignBootstrapSettings(
         Module, preparedRadius, preparedUp, preparedDelay, preparedDown, preparedBlocksPerTick, preparedMode, preparedFreezeMovement
      );
      Module.settings.clear();
      BlockBruteforcer.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Chams Module) {
      FloatSetting preparedSpeed = new FloatSetting(CatalogText.literal("Speed"), 0.5F, 0.0F, 3.0F, 0.1F, CatalogText.literal("x"));
      ColorSetting preparedColor1 = new ColorSetting(CatalogText.literal("Color 1"), ColorTheme.bootstrapPrimaryColor());
      BooleanSetting preparedRenderSelf = new BooleanSetting(CatalogText.literal("Render Self"), false);
      FloatSetting preparedGradientScale = new FloatSetting(CatalogText.literal("Gradient Scale"), 1.0F, 0.25F, 4.0F, 0.25F, CatalogText.literal("x"));
      FloatSetting preparedGlowRadius = new FloatSetting(CatalogText.literal("Glow Radius"), 12.0F, 0.0F, 32.0F, 1.0F);
      FloatSetting preparedLineWidth = new FloatSetting(CatalogText.literal("Line Width"), 2.0F, 1.0F, 8.0F, 0.5F);
      ColorSetting preparedColor2 = new ColorSetting(CatalogText.literal("Color 2"), ColorTheme.bootstrapSecondaryColor());
      FloatSetting preparedOutlineOpacity = new FloatSetting(CatalogText.literal("Outline Opacity"), 1.0F, 0.0F, 1.0F, 0.05F);
      BooleanSetting preparedTeamColors = new BooleanSetting(CatalogText.literal("Team Colors"), false);
      FloatSetting preparedFillOpacity = new FloatSetting(CatalogText.literal("Fill Opacity"), 0.25F, 0.0F, 1.0F, 0.05F);
      FloatSetting preparedGlowIntensity = new FloatSetting(CatalogText.literal("Glow Intensity"), 0.75F, 0.0F, 1.0F, 0.05F);
      Chams.assignBootstrapSettings(
         Module,
         preparedSpeed,
         preparedColor1,
         preparedRenderSelf,
         preparedGradientScale,
         preparedGlowRadius,
         preparedLineWidth,
         preparedColor2,
         preparedOutlineOpacity,
         preparedTeamColors,
         preparedFillOpacity,
         preparedGlowIntensity
      );
      Module.settings.clear();
      Chams.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(ChestStealer Module) {
      IntSetting preparedInitialDelay = new IntSetting(CatalogText.literal("Initial Delay"), 150, 1, 1000, CatalogText.literal(" ms"));
      IntSetting preparedTakeDelay = new IntSetting(CatalogText.literal("Take Delay"), 70, 1, 1000, CatalogText.literal(" ms"));
      IntSetting preparedCloseDelay = new IntSetting(CatalogText.literal("Close Delay"), 50, 1, 1000, CatalogText.literal(" ms"));
      BooleanSetting preparedOnlyImportant = new BooleanSetting(CatalogText.literal("Only Important"), false);
      ChestStealer.initialDelay = preparedInitialDelay;
      ChestStealer.takeDelay = preparedTakeDelay;
      ChestStealer.closeDelay = preparedCloseDelay;
      ChestStealer.onlyImportant = preparedOnlyImportant;
      Module.settings.clear();
      CatalogSettings.append(Module, ChestStealer.initialDelay);
      CatalogSettings.append(Module, ChestStealer.takeDelay);
      CatalogSettings.append(Module, ChestStealer.closeDelay);
      CatalogSettings.append(Module, ChestStealer.onlyImportant);
      Module.postInitialize();
   }

   public static void initialize(ChinaHat Module) {
      FloatSetting preparedHeight = new FloatSetting(CatalogText.literal("Height"), 0.31F, 0.1F, 0.8F, 0.01F, CatalogText.literal(" blocks"));
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"), CatalogText.literal("Rainbow"), CatalogText.literal("Static"), CatalogText.literal("Rainbow")
      );
      FloatSetting preparedSpinSpeed = new FloatSetting(CatalogText.literal("Spin Speed"), 0.25F, 0.0F, 2.0F, 0.05F);
      ColorSetting preparedColor = new ColorSetting(CatalogText.literal("Color"), 235, 160, 220, 185);
      BooleanSetting preparedOutline = new BooleanSetting(CatalogText.literal("Outline"), false);
      FloatSetting preparedRadius = new FloatSetting(CatalogText.literal("Radius"), 0.55F, 0.3F, 1.2F, 0.05F, CatalogText.literal(" blocks"));
      FloatSetting preparedOpacity = new FloatSetting(CatalogText.literal("Opacity"), 0.9F, 0.0F, 1.0F, 0.05F);
      ChinaHat.assignBootstrapSettings(Module, preparedHeight, preparedMode, preparedSpinSpeed, preparedColor, preparedOutline, preparedRadius, preparedOpacity);
      Module.settings.clear();
      ChinaHat.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(ClickGui Module) {
      FloatSetting preparedScrollSpeed = new FloatSetting(CatalogText.literal("Scroll Speed"), 50.0F, 1.0F, 50.0F, 1.0F);
      BooleanSetting preparedStreamProof = new BooleanSetting(CatalogText.literal("Stream proof"), false);
      ClickGui.scrollSpeed = preparedScrollSpeed;
      ClickGui.streamProof = preparedStreamProof;
      Module.settings.clear();
      CatalogSettings.append(Module, ClickGui.scrollSpeed);
      CatalogSettings.append(Module, ClickGui.streamProof);
      Module.postInitialize();
   }

   public static void initialize(Coordinates Module) {
      Module.settings.clear();
      HudElement.appendBootstrapSettings(Module);
      HudModule.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Criticals Module) {
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"),
         CatalogText.literal("Unsprint"),
         CatalogText.literal("Vanilla"),
         CatalogText.literal("Unsprint"),
         CatalogText.literal("Release")
      );
      ChoiceSetting preparedResume = new ChoiceSetting(
         CatalogText.literal("Resume"),
         CatalogText.literal("Instant"),
         CatalogText.literal("Instant"),
         CatalogText.literal("Delay"),
         CatalogText.literal("Ground")
      );
      FloatRangeSetting preparedResumeDelay = new FloatRangeSetting(
         CatalogText.literal("Resume Delay"), 1.0F, 3.0F, 1.0F, 10.0F, 1.0F, CatalogText.literal("t")
      );
      Criticals.assignBootstrapSettings(Module, preparedMode, preparedResume, preparedResumeDelay);
      Module.settings.clear();
      Criticals.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(CrystalOptimizer Module) {
      Module.settings.clear();
      Module.postInitialize();
   }

   public static void initialize(Displace Module) {
      FloatSetting preparedYawOffset = new FloatSetting(CatalogText.literal("Yaw Offset"), 90.0F, 0.0F, 180.0F, 5.0F, CatalogText.literal(" deg"));
      ChoiceSetting preparedDirection = new ChoiceSetting(
         CatalogText.literal("Direction"),
         Displace.bootstrapDirectionOption(),
         Displace.bootstrapDirectionOption3(),
         Displace.bootstrapDirectionOption2(),
         Displace.bootstrapDirectionOption()
      );
      BooleanSetting preparedDynamic = new BooleanSetting(CatalogText.literal("Dynamic"), false);
      BooleanSetting preparedKnockbackEnchant = new BooleanSetting(CatalogText.literal("Knockback Enchant"), true);
      Displace.assignBootstrapSettings(Module, preparedYawOffset, preparedDirection, preparedDynamic, preparedKnockbackEnchant);
      Module.settings.clear();
      Displace.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(DiveBomb Module) {
      IntSetting preparedTickDelay = new IntSetting(CatalogText.literal("Tick Delay"), 2, 0, 6, CatalogText.literal(" ticks"));
      BooleanSetting preparedAutoJump = new BooleanSetting(CatalogText.literal("Auto Jump"), true);
      KeybindSetting preparedInstantDiveBomb = new KeybindSetting(CatalogText.literal("Instant Dive Bomb"), InputKey.NONE);
      BooleanSetting preparedSilentAim = new BooleanSetting(CatalogText.literal("Silent Aim"), true);
      KeybindSetting preparedDiveBomb = new KeybindSetting(CatalogText.literal("Dive Bomb"), InputKey.NONE);
      BooleanSetting preparedSwitchback = new BooleanSetting(CatalogText.literal("Switchback"), true);
      DiveBomb.assignBootstrapSettings(
         Module, preparedTickDelay, preparedAutoJump, preparedInstantDiveBomb, preparedSilentAim, preparedDiveBomb, preparedSwitchback
      );
      Module.settings.clear();
      DiveBomb.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(ElytraSwap Module) {
      BooleanSetting preparedSwitchBack = new BooleanSetting(CatalogText.literal("Switch Back"), true);
      KeybindSetting preparedActivateKey = new KeybindSetting(CatalogText.literal("Activate Key"), InputKey.NONE);
      ElytraSwap.assignBootstrapSettings(Module, preparedSwitchBack, preparedActivateKey);
      Module.settings.clear();
      ElytraSwap.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(FastStairs Module) {
      Module.settings.clear();
      Module.postInitialize();
   }

   public static void initialize(FastUse Module) {
      FloatRangeSetting preparedDelay = new FloatRangeSetting(CatalogText.literal("Delay"), 0.0F, 0.0F, 0.0F, 4.0F, 1.0F, CatalogText.literal(" ticks"));
      FastUse.delay = preparedDelay;
      Module.settings.clear();
      CatalogSettings.append(Module, FastUse.delay);
      CatalogSettings.append(Module, FastUse.items);
      Module.postInitialize();
   }

   public static void initialize(Freecam Module) {
      FloatSetting preparedSpeed = new FloatSetting(CatalogText.literal("Speed"), 1.0F, 1.0F, 5.0F, 0.1F);
      Freecam.assignBootstrapSettings(Module, preparedSpeed);
      Module.settings.clear();
      Freecam.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(FullBright Module) {
      Module.settings.clear();
      Module.postInitialize();
   }

   public static void initialize(GUIWalk Module) {
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"), CatalogText.literal("Vanilla"), CatalogText.literal("Vanilla"), CatalogText.literal("Grim")
      );
      GUIWalk.assignBootstrapSettings(Module, preparedMode);
      Module.settings.clear();
      GUIWalk.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(HandChams Module) {
      FloatSetting preparedLineWidth = new FloatSetting(CatalogText.literal("Line Width"), 2.0F, 1.0F, 8.0F, 0.5F);
      FloatSetting preparedGlowRadius = new FloatSetting(CatalogText.literal("Glow Radius"), 12.0F, 0.0F, 32.0F, 1.0F);
      FloatSetting preparedOutlineOpacity = new FloatSetting(CatalogText.literal("Outline Opacity"), 1.0F, 0.0F, 1.0F, 0.05F);
      FloatSetting preparedFillOpacity = new FloatSetting(CatalogText.literal("Fill Opacity"), 0.25F, 0.0F, 1.0F, 0.05F);
      ColorSetting preparedColor2 = new ColorSetting(CatalogText.literal("Color 2"), ColorTheme.bootstrapSecondaryColor());
      ColorSetting preparedColor1 = new ColorSetting(CatalogText.literal("Color 1"), ColorTheme.bootstrapPrimaryColor());
      FloatSetting preparedGradientScale = new FloatSetting(CatalogText.literal("Gradient Scale"), 1.0F, 0.25F, 4.0F, 0.25F, CatalogText.literal("x"));
      FloatSetting preparedGlowIntensity = new FloatSetting(CatalogText.literal("Glow Intensity"), 0.75F, 0.0F, 1.0F, 0.05F);
      FloatSetting preparedSpeed = new FloatSetting(CatalogText.literal("Speed"), 0.5F, 0.0F, 3.0F, 0.1F, CatalogText.literal("x"));
      HandChams.assignBootstrapSettings(
         Module,
         preparedLineWidth,
         preparedGlowRadius,
         preparedOutlineOpacity,
         preparedFillOpacity,
         preparedColor2,
         preparedColor1,
         preparedGradientScale,
         preparedGlowIntensity,
         preparedSpeed
      );
      Module.settings.clear();
      HandChams.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(HighJump Module) {
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"), CatalogText.literal("Normal"), CatalogText.literal("Normal"), CatalogText.literal("Shulker")
      );
      IntSetting preparedTicks = new IntSetting(CatalogText.literal("Ticks"), 6, 1, 20, CatalogText.literal(" ticks"));
      FloatSetting preparedLift = new FloatSetting(CatalogText.literal("Lift"), 0.51F, 0.1F, 1.85F, 0.01F);
      HighJump.assignBootstrapSettings(Module, preparedMode, preparedTicks, preparedLift);
      Module.settings.clear();
      HighJump.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Hitboxes Module) {
      BooleanSetting preparedStaticHitbox = new BooleanSetting(CatalogText.literal("Static Hitbox"), false);
      FloatSetting preparedExpandX = new FloatSetting(CatalogText.literal("Expand X"), 0.0F, 0.0F, 2.0F, 0.1F, CatalogText.literal(" blocks"));
      BooleanSetting preparedUniform = new BooleanSetting(CatalogText.literal("Uniform"), true);
      FloatSetting preparedExpandYUp = new FloatSetting(CatalogText.literal("Expand Y Up"), 0.0F, 0.0F, 2.0F, 0.1F, CatalogText.literal(" blocks"));
      FloatSetting preparedExpandZ = new FloatSetting(CatalogText.literal("Expand Z"), 0.0F, 0.0F, 2.0F, 0.1F, CatalogText.literal(" blocks"));
      FloatSetting preparedExpandSize = new FloatSetting(CatalogText.literal("Expand Size"), 0.0F, 0.0F, 2.0F, 0.1F, CatalogText.literal(" blocks"));
      FloatSetting preparedExpandYDown = new FloatSetting(CatalogText.literal("Expand Y Down"), 0.0F, 0.0F, 2.0F, 0.1F, CatalogText.literal(" blocks"));
      Hitboxes.assignBootstrapSettings(
         Module, preparedStaticHitbox, preparedExpandX, preparedUniform, preparedExpandYUp, preparedExpandZ, preparedExpandSize, preparedExpandYDown
      );
      Module.settings.clear();
      Hitboxes.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Hotbar Module) {
      Module.settings.clear();
      HudElement.appendBootstrapSettings(Module);
      HudModule.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(InfoBar Module) {
      BooleanSetting preparedShowFrameTime = new BooleanSetting(CatalogText.literal("Show Frame Time"), false);
      BooleanSetting preparedShowFPS = new BooleanSetting(CatalogText.literal("Show FPS"), true);
      BooleanSetting preparedShowPing = new BooleanSetting(CatalogText.literal("Show Ping"), false);
      BooleanSetting preparedShowUsername = new BooleanSetting(CatalogText.literal("Show Username"), true);
      InfoBar.assignBootstrapSettings(Module, preparedShowFrameTime, preparedShowFPS, preparedShowPing, preparedShowUsername);
      Module.settings.clear();
      InfoBar.appendBootstrapSettings(Module);
      HudElement.appendBootstrapSettings(Module);
      HudModule.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(ItemESP Module) {
      ItemListSetting preparedWhitelist = new ItemListSetting(CatalogText.literal("Whitelist"));
      BooleanSetting preparedFill = new BooleanSetting(CatalogText.literal("Fill"), false);
      MultiChoiceSetting preparedModes = new MultiChoiceSetting(CatalogText.literal("Modes"), CatalogText.literal("Box"), CatalogText.literal("2D"));
      BooleanSetting preparedShowName = new BooleanSetting(CatalogText.literal("Show Name"), true);
      BooleanSetting preparedTracers = new BooleanSetting(CatalogText.literal("Tracers"), false);
      ColorSetting preparedColor = new ColorSetting(CatalogText.literal("Color"), 2145955883);
      ItemESP.assignBootstrapSettings(Module, preparedWhitelist, preparedFill, preparedModes, preparedShowName, preparedTracers, preparedColor);
      Module.settings.clear();
      ItemESP.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(JumpReset Module) {
      MultiChoiceSetting preparedDamageSources = new MultiChoiceSetting(
         CatalogText.literal("Damage Sources"),
         CatalogText.literal("Player"),
         CatalogText.literal("Mob"),
         CatalogText.literal("Projectile"),
         CatalogText.literal("Explosion"),
         CatalogText.literal("Fall"),
         CatalogText.literal("Fire"),
         CatalogText.literal("Magic"),
         CatalogText.literal("Other")
      );
      FloatSetting preparedChance = new FloatSetting(CatalogText.literal("Chance"), 100.0F, 0.0F, 100.0F, 1.0F, CatalogText.literal("%"));
      BooleanSetting preparedWebCheck = new BooleanSetting(CatalogText.literal("Web Check"), true);
      BooleanSetting preparedLiquidCheck = new BooleanSetting(CatalogText.literal("Liquid Check"), true);
      JumpReset.assignBootstrapSettings(Module, preparedDamageSources, preparedChance, preparedWebCheck, preparedLiquidCheck);
      Module.settings.clear();
      JumpReset.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(KeepSprint Module) {
      MultiChoiceSetting preparedSprintCondition = new MultiChoiceSetting(
         CatalogText.literal("Sprint Condition"), CatalogText.literal("Air"), CatalogText.literal("Ground")
      );
      FloatSetting preparedSpeedKeptVelocity = new FloatSetting(CatalogText.literal("Speed Kept Velocity"), 0.6F, 0.6F, 1.0F, 0.1F);
      BooleanSetting preparedShouldSprint = new BooleanSetting(CatalogText.literal("Should Sprint"), true);
      KeepSprint.assignBootstrapSettings(Module, preparedSprintCondition, preparedSpeedKeptVelocity, preparedShouldSprint);
      Module.settings.clear();
      KeepSprint.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Keybinds Module) {
      Module.settings.clear();
      HudElement.appendBootstrapSettings(Module);
      HudModule.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(KeyCharge Module) {
      BooleanSetting preparedSwitchback = new BooleanSetting(CatalogText.literal("Switchback"), true);
      KeybindSetting preparedActivateKey = new KeybindSetting(CatalogText.literal("Activate Key"), InputKey.NONE);
      BooleanSetting preparedSilentSwap = new BooleanSetting(CatalogText.literal("Silent Swap"), true);
      BooleanSetting preparedAutoJump = new BooleanSetting(CatalogText.literal("Auto Jump"), true);
      BooleanSetting preparedSilentAim = new BooleanSetting(CatalogText.literal("Silent Aim"), true);
      BooleanSetting preparedAutoAim = new BooleanSetting(CatalogText.literal("Auto Aim"), true);
      KeyCharge.assignBootstrapSettings(
         Module, preparedSwitchback, preparedActivateKey, preparedSilentSwap, preparedAutoJump, preparedSilentAim, preparedAutoAim
      );
      Module.settings.clear();
      KeyCharge.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(KeyPearl Module) {
      BooleanSetting preparedSyncToClient = new BooleanSetting(CatalogText.literal("Sync to Client"), true);
      FloatRangeSetting preparedThrowDelay = new FloatRangeSetting(
         CatalogText.literal("Throw Delay"), 0.0F, 0.0F, 0.0F, 10.0F, 1.0F, CatalogText.literal(" ticks")
      );
      KeybindSetting preparedActivateKey = new KeybindSetting(CatalogText.literal("Activate Key"), InputKey.NONE);
      BooleanSetting preparedSwapBack = new BooleanSetting(CatalogText.literal("Swap Back"), true);
      FloatRangeSetting preparedSwapDelay = new FloatRangeSetting(
         CatalogText.literal("Swap Delay"), 1.0F, 1.0F, 0.0F, 10.0F, 1.0F, CatalogText.literal(" ticks")
      );
      KeyPearl.assignBootstrapSettings(Module, preparedSyncToClient, preparedThrowDelay, preparedActivateKey, preparedSwapBack, preparedSwapDelay);
      Module.settings.clear();
      KeyPearl.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(KnockbackDelay Module) {
      FloatRangeSetting preparedGroundDelay = new FloatRangeSetting(
         CatalogText.literal("Ground Delay"), 50.0F, 150.0F, 0.0F, 5000.0F, 1.0F, KnockbackDelay.bootstrapGroundDelayOption()
      );
      FloatRangeSetting preparedAirDelay = new FloatRangeSetting(
         CatalogText.literal("Air Delay"), 100.0F, 250.0F, 0.0F, 5000.0F, 1.0F, KnockbackDelay.bootstrapGroundDelayOption()
      );
      IntSetting preparedChance = new IntSetting(CatalogText.literal("Chance"), 100, 0, 100, KnockbackDelay.bootstrapChanceOption());
      KnockbackDelay.assignBootstrapSettings(Module, preparedGroundDelay, preparedAirDelay, preparedChance);
      Module.settings.clear();
      KnockbackDelay.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(LightESP Module) {
      IntSetting preparedMaxY = new IntSetting(CatalogText.literal("Max Y"), 0, -64, 319, CatalogText.literal(""));
      IntSetting preparedMinLight = new IntSetting(CatalogText.literal("Min Light"), 5, 0, 15, CatalogText.literal(""));
      BooleanSetting preparedTracers = new BooleanSetting(CatalogText.literal("Tracers"), false);
      BooleanSetting preparedOutline = new BooleanSetting(CatalogText.literal("Outline"), true);
      ColorSetting preparedColor = new ColorSetting(CatalogText.literal("Color"), 255, 128, 0, 200, false);
      LightESP.assignBootstrapSettings(Module, preparedMaxY, preparedMinLight, preparedTracers, preparedOutline, preparedColor);
      Module.settings.clear();
      LightESP.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(MaceSwap Module) {
      BooleanSetting preparedSpearDTap = new BooleanSetting(CatalogText.literal("Spear D-tap"), true);
      HotbarSlotsSetting preparedHotbarWhitelist = new HotbarSlotsSetting(CatalogText.literal("Hotbar Whitelist"));
      FloatRangeSetting preparedStunSwitchDelay = new FloatRangeSetting(
         CatalogText.literal("Stun Switch Delay"), 1.0F, 1.0F, 1.0F, 20.0F, 1.0F, CatalogText.literal(" Ticks")
      );
      ItemListSetting preparedReturnItems = new ItemListSetting(CatalogText.literal("Return Items"));
      FloatSetting preparedMinimumDamage = new FloatSetting(CatalogText.literal("Minimum Damage"), 10.0F, 0.0F, 35.0F, 1.0F, CatalogText.literal(" Dmg"));
      ChoiceSetting preparedReturnTo = new ChoiceSetting(
         CatalogText.literal("Return To"),
         CatalogText.literal("Original"),
         CatalogText.literal("Original"),
         CatalogText.literal("Slot"),
         CatalogText.literal("Item")
      );
      HotbarSlotsSetting preparedReturnSlots = new HotbarSlotsSetting(CatalogText.literal("Return Slots"));
      ItemListSetting preparedItemWhitelist = new ItemListSetting(CatalogText.literal("Item Whitelist"));
      BooleanSetting preparedStunSlam = new BooleanSetting(CatalogText.literal("Stun Slam"), true);
      FloatRangeSetting preparedDelay = new FloatRangeSetting(CatalogText.literal("Delay"), 1.0F, 1.0F, 0.0F, 20.0F, 1.0F, CatalogText.literal(" Ticks"));
      MaceSwap.assignBootstrapSettings(
         Module,
         preparedSpearDTap,
         preparedHotbarWhitelist,
         preparedStunSwitchDelay,
         preparedReturnItems,
         preparedMinimumDamage,
         preparedReturnTo,
         preparedReturnSlots,
         preparedItemWhitelist,
         preparedStunSlam,
         preparedDelay
      );
      Module.settings.clear();
      MaceSwap.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(MLG Module) {
      IntSetting preparedDistanceToGround = new IntSetting(CatalogText.literal("Distance To Ground"), 24, 1, 24, CatalogText.literal(" blocks"));
      MultiChoiceSetting preparedItems = new MultiChoiceSetting(CatalogText.literal("Items"), MLG.bootstrapItemsOptionSet());
      IntSetting preparedFallDistanceThreshold = new IntSetting(CatalogText.literal("Fall Distance Threshold"), 5, 0, 20, CatalogText.literal(" blocks"));
      BooleanSetting preparedAutoAim = new BooleanSetting(CatalogText.literal("Auto Aim"), true);
      BooleanSetting preparedSilent = new BooleanSetting(CatalogText.literal("Silent"), true);
      MLG.assignBootstrapSettings(Module, preparedDistanceToGround, preparedItems, preparedFallDistanceThreshold, preparedAutoAim, preparedSilent);
      Module.settings.clear();
      MLG.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(MultiUse Module) {
      Module.settings.clear();
      Module.postInitialize();
   }

   public static void initialize(NoBreakDelay Module) {
      Module.settings.clear();
      Module.postInitialize();
   }

   public static void initialize(NoJumpDelay Module) {
      Module.settings.clear();
      Module.postInitialize();
   }

   public static void initialize(NoRender Module) {
      BooleanSetting preparedNoSpyglassOverlay = new BooleanSetting(CatalogText.literal("No Spyglass Overlay"), false);
      BooleanSetting preparedNoNausea = new BooleanSetting(CatalogText.literal("No Nausea"), false);
      BooleanSetting preparedNoPortalOverlay = new BooleanSetting(CatalogText.literal("No Portal Overlay"), false);
      BooleanSetting preparedNoFireOverlay = new BooleanSetting(CatalogText.literal("No Fire Overlay"), false);
      BooleanSetting preparedNoFloatingItem = new BooleanSetting(CatalogText.literal("No Floating Item"), false);
      BooleanSetting preparedNoVignette = new BooleanSetting(CatalogText.literal("No Vignette"), false);
      BooleanSetting preparedNoCrystalBounce = new BooleanSetting(CatalogText.literal("No Crystal Bounce"), false);
      NoRender.noSpyglassOverlay = preparedNoSpyglassOverlay;
      NoRender.noNausea = preparedNoNausea;
      NoRender.noPortalOverlay = preparedNoPortalOverlay;
      NoRender.noFireOverlay = preparedNoFireOverlay;
      NoRender.noFloatingItem = preparedNoFloatingItem;
      NoRender.noVignette = preparedNoVignette;
      NoRender.noCrystalBounce = preparedNoCrystalBounce;
      Module.settings.clear();
      CatalogSettings.append(Module, NoRender.noFireOverlay);
      CatalogSettings.append(Module, NoRender.noNausea);
      CatalogSettings.append(Module, NoRender.noVignette);
      CatalogSettings.append(Module, NoRender.noFloatingItem);
      CatalogSettings.append(Module, NoRender.noSpyglassOverlay);
      CatalogSettings.append(Module, NoRender.noPortalOverlay);
      CatalogSettings.append(Module, NoRender.noCrystalBounce);
      Module.postInitialize();
   }

   public static void initialize(NoSlow Module) {
      IntSetting preparedDelayTicks = new IntSetting(CatalogText.literal("Delay Ticks"), 2, 0, 10);
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"), CatalogText.literal("vanilla"), CatalogText.literal("vanilla"), CatalogText.literal("Grim")
      );
      BooleanSetting preparedEnableSneak = new BooleanSetting(CatalogText.literal("Enable Sneak"), false);
      NoSlow.assignBootstrapSettings(Module, preparedDelayTicks, preparedMode, preparedEnableSneak);
      Module.settings.clear();
      NoSlow.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Notifications Module) {
      FloatSetting preparedDuration = new FloatSetting(CatalogText.literal("Duration"), 1.5F, 0.5F, 8.0F, 0.1F, "s");
      Notifications.assignBootstrapSettings(Module, preparedDuration);
      Module.settings.clear();
      Notifications.appendBootstrapSettings(Module);
      HudElement.appendBootstrapSettings(Module);
      HudModule.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(NullMove Module) {
      Module.settings.clear();
      Module.postInitialize();
   }

   public static void initialize(Offhand Module) {
      Module.settings.clear();
      HudElement.appendBootstrapSettings(Module);
      HudModule.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Particles Module) {
      ColorSetting preparedColor = new ColorSetting(CatalogText.literal("Color"), 255, 92, 20, 220);
      IntSetting preparedRadius = new IntSetting(CatalogText.literal("Radius"), 24, 8, 64, CatalogText.literal(" blocks"));
      FloatSetting preparedSpeed = new FloatSetting(CatalogText.literal("Speed"), 1.0F, 0.1F, 3.0F, 0.1F, CatalogText.literal("x"));
      IntSetting preparedDensity = new IntSetting(CatalogText.literal("Density"), 120, 10, 400, CatalogText.literal(" particles"));
      BooleanSetting preparedTwinkle = new BooleanSetting(CatalogText.literal("Twinkle"), true);
      FloatSetting preparedSize = new FloatSetting(CatalogText.literal("Size"), 1.0F, 0.2F, 3.0F, 0.1F, CatalogText.literal("x"));
      Particles.assignBootstrapSettings(Module, preparedColor, preparedRadius, preparedSpeed, preparedDensity, preparedTwinkle, preparedSize);
      Module.settings.clear();
      Particles.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(PearlCatch Module) {
      KeybindSetting preparedLowPearlCatch = new KeybindSetting(CatalogText.literal("Low Pearl Catch"), InputKey.NONE);
      BooleanSetting preparedAutoAim = new BooleanSetting(CatalogText.literal("Auto Aim"), true);
      KeybindSetting preparedInstantPearlCatch = new KeybindSetting(CatalogText.literal("Instant Pearl Catch"), InputKey.NONE);
      FloatRangeSetting preparedHighDelay = new FloatRangeSetting(
         CatalogText.literal("High Delay"), 2.0F, 2.0F, 0.0F, 10.0F, 1.0F, CatalogText.literal(" ticks")
      );
      BooleanSetting preparedSwitchBack = new BooleanSetting(CatalogText.literal("Switch Back"), true);
      BooleanSetting preparedRetry = new BooleanSetting(CatalogText.literal("Retry"), true);
      KeybindSetting preparedHighPearlCatch = new KeybindSetting(CatalogText.literal("High Pearl Catch"), InputKey.NONE);
      BooleanSetting preparedSilentAim = new BooleanSetting(CatalogText.literal("Silent Aim"), true);
      BooleanSetting preparedSmoothLook = new BooleanSetting(CatalogText.literal("Smooth Look"), false);
      FloatSetting preparedLookTime = new FloatSetting(CatalogText.literal("Look Time"), 10.0F, 3.0F, 20.0F, 1.0F, CatalogText.literal(" ticks"));
      FloatSetting preparedLookAngle = new FloatSetting(CatalogText.literal("Look Angle"), 76.0F, 45.0F, 88.0F, 1.0F, CatalogText.literal(" deg"));
      PearlCatch.assignBootstrapSettings(
         Module,
         preparedLowPearlCatch,
         preparedAutoAim,
         preparedInstantPearlCatch,
         preparedHighDelay,
         preparedSwitchBack,
         preparedRetry,
         preparedHighPearlCatch,
         preparedSilentAim,
         preparedSmoothLook,
         preparedLookTime,
         preparedLookAngle
      );
      Module.settings.clear();
      PearlCatch.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(PearlGrapple Module) {
      IntSetting preparedMaxPredictTicks = new IntSetting(CatalogText.literal("Max Predict Ticks"), 60, 5, 80, CatalogText.literal(" ticks"));
      FloatSetting preparedDistance = new FloatSetting(CatalogText.literal("Distance"), 48.0F, 3.0F, 48.0F, 1.0F, CatalogText.literal(" blocks"));
      BooleanSetting preparedSilentRotations = new BooleanSetting(CatalogText.literal("Silent Rotations"), true);
      PearlGrapple.assignBootstrapSettings(Module, preparedMaxPredictTicks, preparedDistance, preparedSilentRotations);
      Module.settings.clear();
      PearlGrapple.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Piercing Module) {
      ChoiceSetting preparedSortTargetsBy = new ChoiceSetting(
         CatalogText.literal("Sort Targets By"), CatalogText.literal("Hurt Time"), CatalogText.literal("Hurt Time"), CatalogText.literal("Health")
      );
      BooleanSetting preparedBlocks = new BooleanSetting(CatalogText.literal("Blocks"), true);
      BooleanSetting preparedInteract = new BooleanSetting(CatalogText.literal("Interact"), false);
      Piercing.sortTargetsBy = preparedSortTargetsBy;
      Piercing.blocks = preparedBlocks;
      Piercing.interact = preparedInteract;
      Module.settings.clear();
      CatalogSettings.append(Module, Piercing.blocks);
      CatalogSettings.append(Module, Piercing.interact);
      CatalogSettings.append(Module, Piercing.sortTargetsBy);
      CatalogSettings.append(Module, Piercing.holdingBlock);
      Module.postInitialize();
   }

   public static void initialize(PlayerESP Module) {
      ChoiceSetting preparedHealthColor = new ChoiceSetting(
         CatalogText.literal("Health Color"), CatalogText.literal("Dynamic"), CatalogText.literal("Dynamic"), CatalogText.literal("Static")
      );
      ColorSetting preparedColor = new ColorSetting(CatalogText.literal("Color"), 2139881472);
      BooleanSetting preparedTeamColor = new BooleanSetting(CatalogText.literal("Team Color"), false);
      ColorSetting preparedFullHealthColor = new ColorSetting(CatalogText.literal("Full Health Color"), -13899678);
      BooleanSetting preparedRenderSelf = new BooleanSetting(CatalogText.literal("Render Self"), true);
      BooleanSetting preparedShowName = new BooleanSetting(CatalogText.literal("Show Name"), false);
      ColorSetting preparedHealthBarColor = new ColorSetting(CatalogText.literal("Health Bar Color"), -13899678);
      BooleanSetting preparedShowHeldItem = new BooleanSetting(CatalogText.literal("Show Held Item"), false);
      BooleanSetting preparedFill = new BooleanSetting(CatalogText.literal("Fill"), false);
      BooleanSetting preparedTracers = new BooleanSetting(CatalogText.literal("Tracers"), true);
      ColorSetting preparedLowHealthColor = new ColorSetting(CatalogText.literal("Low Health Color"), -1692114);
      MultiChoiceSetting preparedModes = new MultiChoiceSetting(CatalogText.literal("Modes"), CatalogText.literal("Box"), CatalogText.literal("2D"));
      ChoiceSetting preparedHealthBar = new ChoiceSetting(
         CatalogText.literal("Health Bar"),
         CatalogText.literal("Left"),
         CatalogText.literal("None"),
         CatalogText.literal("Left"),
         CatalogText.literal("Right"),
         CatalogText.literal("Bottom")
      );
      PlayerESP.assignBootstrapSettings(
         Module,
         preparedHealthColor,
         preparedColor,
         preparedTeamColor,
         preparedFullHealthColor,
         preparedRenderSelf,
         preparedShowName,
         preparedHealthBarColor,
         preparedShowHeldItem,
         preparedFill,
         preparedTracers,
         preparedLowHealthColor,
         preparedModes,
         preparedHealthBar
      );
      Module.settings.clear();
      PlayerESP.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(PotionEffects Module) {
      Module.settings.clear();
      HudElement.appendBootstrapSettings(Module);
      HudModule.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(PotRefill Module) {
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"),
         PotRefill.bootstrapModeOption3(),
         PotRefill.bootstrapModeOption3(),
         PotRefill.bootstrapModeOption(),
         PotRefill.bootstrapModeOption2()
      );
      BooleanSetting preparedRefillBuffPotions = new BooleanSetting(CatalogText.literal("Refill Buff Potions"), true);
      FloatRangeSetting preparedDelay = new FloatRangeSetting(CatalogText.literal("Delay"), 10.0F, 50.0F, 0.0F, 400.0F, 5.0F, CatalogText.literal("ms"));
      PotRefill.assignBootstrapSettings(Module, preparedMode, preparedRefillBuffPotions, preparedDelay);
      Module.settings.clear();
      PotRefill.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Prevent Module) {
      ItemListSetting preparedPreventWithItemList = new ItemListSetting(CatalogText.literal("Prevent With"));
      BooleanSetting preparedNoAirHits = new BooleanSetting(CatalogText.literal("No Air Hits"), false);
      BooleanSetting preparedNoShieldWithBlocks = new BooleanSetting(CatalogText.literal("No Shield With Blocks"), false);
      BooleanSetting preparedInHotbar = new BooleanSetting(CatalogText.literal("In Hotbar"), false);
      BooleanSetting preparedUntotem = new BooleanSetting(CatalogText.literal("Untotem"), false);
      BooleanSetting preparedOnObsidian = new BooleanSetting(CatalogText.literal("On Obsidian"), true);
      ItemListSetting preparedPreventWithItemList2 = new ItemListSetting(CatalogText.literal("Prevent With"));
      BooleanSetting preparedNoMining = new BooleanSetting(CatalogText.literal("No Mining"), false);
      BooleanSetting preparedEChestOpen = new BooleanSetting(CatalogText.literal("EChest Open"), false);
      BooleanSetting preparedInInventory = new BooleanSetting(CatalogText.literal("In Inventory"), true);
      BooleanSetting preparedAnchorCharge = new BooleanSetting(CatalogText.literal("Anchor Charge"), true);
      Prevent.assignBootstrapSettings(
         Module,
         preparedPreventWithItemList,
         preparedNoAirHits,
         preparedNoShieldWithBlocks,
         preparedInHotbar,
         preparedUntotem,
         preparedOnObsidian,
         preparedPreventWithItemList2,
         preparedNoMining,
         preparedEChestOpen,
         preparedInInventory,
         preparedAnchorCharge
      );
      Module.settings.clear();
      Prevent.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Protect Module) {
      TextSetting preparedSkin = new TextSetting(CatalogText.literal("Skin"), "Notch");
      TextSetting preparedNickname = new TextSetting(CatalogText.literal("Nickname"), "Player");
      Protect.skin = preparedSkin;
      Protect.nickname = preparedNickname;
      Module.settings.clear();
      CatalogSettings.append(Module, Protect.nickname);
      CatalogSettings.append(Module, Protect.skin);
      Module.postInitialize();
   }

   public static void initialize(Replenish Module) {
      FloatSetting preparedMinPercent = new FloatSetting(CatalogText.literal("Min %"), 25.0F, 0.0F, 100.0F, 1.0F);
      IntSetting preparedCursorSpeed = new IntSetting(CatalogText.literal("Cursor Speed"), 20, 1, 100);
      Replenish.assignBootstrapSettings(Module, preparedMinPercent, preparedCursorSpeed);
      Module.settings.clear();
      Replenish.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Scaffold Module) {
      BooleanSetting preparedPitchCheck = new BooleanSetting(CatalogText.literal("Pitch Check"), true);
      ChoiceSetting preparedMode = new ChoiceSetting(CatalogText.literal("Mode"), Scaffold.bootstrapModeOption(), Scaffold.bootstrapModeOption());
      ChoiceSetting preparedListType = new ChoiceSetting(
         CatalogText.literal("List Type"), Scaffold.bootstrapListTypeOption(), Scaffold.bootstrapListTypeOption(), Scaffold.bootstrapListTypeOption2()
      );
      Scaffold.assignBootstrapSettings(Module, preparedPitchCheck, preparedMode, preparedListType);
      Module.settings.clear();
      Scaffold.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(ShieldBreaker Module) {
      BooleanSetting preparedUnblockOwnShield = new BooleanSetting(CatalogText.literal("Unblock Own Shield"), true);
      HotbarSlotsSetting preparedHotbarWhitelist = new HotbarSlotsSetting(CatalogText.literal("Hotbar Whitelist"));
      HotbarSlotsSetting preparedReturnSlots = new HotbarSlotsSetting(CatalogText.literal("Return Slots"));
      BooleanSetting preparedSwapBack = new BooleanSetting(CatalogText.literal("Swap Back"), false);
      ChoiceSetting preparedReturnTo = new ChoiceSetting(
         CatalogText.literal("Return To"),
         ShieldBreaker.bootstrapReturnToOption3(),
         ShieldBreaker.bootstrapReturnToOption3(),
         ShieldBreaker.bootstrapReturnToOption2(),
         ShieldBreaker.bootstrapReturnToOption()
      );
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"), ShieldBreaker.bootstrapModeOption2(), ShieldBreaker.bootstrapModeOption2(), ShieldBreaker.bootstrapModeOption()
      );
      FloatRangeSetting preparedAttackDelay = new FloatRangeSetting(
         CatalogText.literal("Attack Delay"), 0.0F, 0.0F, 0.0F, 500.0F, 1.0F, CatalogText.literal("ms")
      );
      BooleanSetting preparedAutoSwap = new BooleanSetting(CatalogText.literal("Auto Swap"), true);
      FloatRangeSetting preparedReactionDelay = new FloatRangeSetting(
         CatalogText.literal("Reaction Delay"), 0.0F, 0.0F, 0.0F, 500.0F, 1.0F, CatalogText.literal("ms")
      );
      ItemListSetting preparedReturnItems = new ItemListSetting(CatalogText.literal("Return Items"));
      BooleanSetting preparedStun = new BooleanSetting(CatalogText.literal("Stun"), false);
      FloatRangeSetting preparedSwapBackDelay = new FloatRangeSetting(
         CatalogText.literal("Swap Back Delay"), 1.0F, 1.0F, 0.0F, 20.0F, 1.0F, CatalogText.literal(" ticks")
      );
      ItemListSetting preparedItemWhitelist = new ItemListSetting(CatalogText.literal("Item Whitelist"));
      ShieldBreaker.assignBootstrapSettings(
         Module,
         preparedUnblockOwnShield,
         preparedHotbarWhitelist,
         preparedReturnSlots,
         preparedSwapBack,
         preparedReturnTo,
         preparedMode,
         preparedAttackDelay,
         preparedAutoSwap,
         preparedReactionDelay,
         preparedReturnItems,
         preparedStun,
         preparedSwapBackDelay,
         preparedItemWhitelist
      );
      Module.settings.clear();
      ShieldBreaker.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(SilentAim Module) {
      BooleanSetting preparedRenderRotations = new BooleanSetting(CatalogText.literal("Render Rotations"), true);
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"),
         SilentAim.bootstrapSilentMode(),
         SilentAim.bootstrapNoneMode(),
         SilentAim.bootstrapSilentMode(),
         SilentAim.bootstrapStrictMode()
      );
      SilentAim.assignBootstrapSettings(Module, preparedRenderRotations, preparedMode);
      Module.settings.clear();
      SilentAim.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(SkyShaders Module) {
      FloatSetting preparedStars = new FloatSetting(CatalogText.literal("Stars"), 1.0F, 0.0F, 2.0F, 0.05F, CatalogText.literal("x"));
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"),
         CatalogText.literal("Nebula"),
         CatalogText.literal("Nebula"),
         CatalogText.literal("Aurora"),
         CatalogText.literal("Twilight")
      );
      ColorSetting preparedSecondaryColor = new ColorSetting(CatalogText.literal("Secondary color"), ColorTheme.bootstrapSecondaryColor(), false);
      BooleanSetting preparedEndDimension = new BooleanSetting(CatalogText.literal("End dimension"), false);
      FloatSetting preparedBrightness = new FloatSetting(CatalogText.literal("Brightness"), 1.0F, 0.1F, 2.0F, 0.05F, CatalogText.literal("x"));
      BooleanSetting preparedCustomColors = new BooleanSetting(CatalogText.literal("Custom colors"), false);
      BooleanSetting preparedSunAndMoon = new BooleanSetting(CatalogText.literal("Sun & moon"), true);
      FloatSetting preparedSpeed = new FloatSetting(CatalogText.literal("Speed"), 1.0F, 0.0F, 3.0F, 0.05F, CatalogText.literal("x"));
      ColorSetting preparedPrimaryColor = new ColorSetting(CatalogText.literal("Primary color"), ColorTheme.bootstrapPrimaryColor(), false);
      SkyShaders.assignBootstrapSettings(
         Module,
         preparedStars,
         preparedMode,
         preparedSecondaryColor,
         preparedEndDimension,
         preparedBrightness,
         preparedCustomColors,
         preparedSunAndMoon,
         preparedSpeed,
         preparedPrimaryColor
      );
      Module.settings.clear();
      SkyShaders.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(SmartPot Module) {
      BooleanSetting preparedAutoBuff = new BooleanSetting(CatalogText.literal("Auto Buff"), true);
      FloatRangeSetting preparedThrowDelay = new FloatRangeSetting(CatalogText.literal("Throw Delay"), 150.0F, 250.0F, 0.0F, 450.0F, 5.0F);
      BooleanSetting preparedThrowPotion = new BooleanSetting(CatalogText.literal("Throw Potion"), false);
      FloatRangeSetting preparedSwapBackDelay = new FloatRangeSetting(CatalogText.literal("Swap Back Delay"), 50.0F, 100.0F, 0.0F, 500.0F, 5.0F);
      BooleanSetting preparedSwapBack = new BooleanSetting(CatalogText.literal("Swap Back"), false);
      BooleanSetting preparedSilentAim = new BooleanSetting(CatalogText.literal("Silent Aim"), true);
      BooleanSetting preparedAngleCheck = new BooleanSetting(CatalogText.literal("Angle Check"), true);
      FloatRangeSetting preparedFov = new FloatRangeSetting(CatalogText.literal("FOV"), 0.0F, 20.0F, 0.0F, 90.0F, 1.0F);
      FloatRangeSetting preparedMinHealth = new FloatRangeSetting(CatalogText.literal("Min Health"), 16.0F, 16.0F, 0.0F, 20.0F, 1.0F);
      BooleanSetting preparedAutoAim = new BooleanSetting(CatalogText.literal("Auto Aim"), false);
      SmartPot.assignBootstrapSettings(
         Module,
         preparedAutoBuff,
         preparedThrowDelay,
         preparedThrowPotion,
         preparedSwapBackDelay,
         preparedSwapBack,
         preparedSilentAim,
         preparedAngleCheck,
         preparedFov,
         preparedMinHealth,
         preparedAutoAim
      );
      Module.settings.clear();
      SmartPot.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(SpearAssist Module) {
      ChoiceSetting preparedAimMath = new ChoiceSetting(
         CatalogText.literal("Aim Math"),
         CatalogText.literal("Smooth"),
         CatalogText.literal("Smooth"),
         CatalogText.literal("Natural"),
         CatalogText.literal("Blatant")
      );
      BooleanSetting preparedThroughWalls = new BooleanSetting(CatalogText.literal("Through Walls"), false);
      ChoiceSetting preparedAimVector = new ChoiceSetting(
         CatalogText.literal("Aim Vector"), CatalogText.literal("Straight"), CatalogText.literal("Straight"), CatalogText.literal("Closest")
      );
      FloatSetting preparedMultipoint = new FloatSetting(CatalogText.literal("Multipoint"), 50.0F, 0.0F, 100.0F, 1.0F, CatalogText.literal("%"));
      FloatSetting preparedVerticalSpeed = new FloatSetting(CatalogText.literal("Vertical Speed"), 2.0F, 0.0F, 10.0F, 0.1F);
      ChoiceSetting preparedTargetPriority = new ChoiceSetting(
         CatalogText.literal("Target Priority"),
         CatalogText.literal("Nearest"),
         CatalogText.literal("Nearest"),
         CatalogText.literal("FOV"),
         CatalogText.literal("HurtTick")
      );
      FloatSetting preparedRange = new FloatSetting(CatalogText.literal("Range"), 28.0F, 1.0F, 128.0F, 0.1F, CatalogText.literal(" blocks"));
      FloatSetting preparedHorizontalSpeed = new FloatSetting(CatalogText.literal("Horizontal Speed"), 2.0F, 0.0F, 10.0F, 0.1F);
      FloatSetting preparedFov = new FloatSetting(CatalogText.literal("FOV"), 90.0F, 0.0F, 360.0F, 1.0F, CatalogText.literal(" deg"));
      BooleanSetting preparedRandom = new BooleanSetting(CatalogText.literal("Random"), false);
      BooleanSetting preparedSilentRotations = new BooleanSetting(CatalogText.literal("Silent Rotations"), false);
      SpearAssist.assignBootstrapSettings(
         Module,
         preparedAimMath,
         preparedThroughWalls,
         preparedAimVector,
         preparedMultipoint,
         preparedVerticalSpeed,
         preparedTargetPriority,
         preparedRange,
         preparedHorizontalSpeed,
         preparedFov,
         preparedRandom,
         preparedSilentRotations
      );
      Module.settings.clear();
      SpearAssist.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(SpearLunge Module) {
      ChoiceSetting preparedCooldown = new ChoiceSetting(
         CatalogText.literal("Cooldown"), CatalogText.literal("Vanilla"), CatalogText.literal("Vanilla"), CatalogText.literal("Paper")
      );
      KeybindSetting preparedActivateKey = new KeybindSetting(CatalogText.literal("Activate Key"), InputKey.NONE);
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"), CatalogText.literal("Attack"), CatalogText.literal("Attack"), CatalogText.literal("Keypress")
      );
      ItemListSetting preparedReturnItems = new ItemListSetting(CatalogText.literal("Return Items"));
      IntSetting preparedCooldownPercent = new IntSetting(CatalogText.literal("Cooldown %"), 85, 0, 100);
      HotbarSlotsSetting preparedHotbarWhitelist = new HotbarSlotsSetting(CatalogText.literal("Hotbar Whitelist"));
      ItemListSetting preparedItemWhitelist = new ItemListSetting(CatalogText.literal("Item Whitelist"));
      BooleanSetting preparedSilent = new BooleanSetting(CatalogText.literal("Silent"), false);
      HotbarSlotsSetting preparedReturnSlots = new HotbarSlotsSetting(CatalogText.literal("Return Slots"));
      ChoiceSetting preparedReturnTo = new ChoiceSetting(
         CatalogText.literal("Return To"),
         CatalogText.literal("Original"),
         CatalogText.literal("Original"),
         CatalogText.literal("Slot"),
         CatalogText.literal("Item")
      );
      SpearLunge.assignBootstrapSettings(
         Module,
         preparedCooldown,
         preparedActivateKey,
         preparedMode,
         preparedReturnItems,
         preparedCooldownPercent,
         preparedHotbarWhitelist,
         preparedItemWhitelist,
         preparedSilent,
         preparedReturnSlots,
         preparedReturnTo
      );
      Module.settings.clear();
      SpearLunge.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(SpearReach Module) {
      BooleanSetting preparedPaperMCSupport = new BooleanSetting(CatalogText.literal("PaperMC support"), false);
      HotbarSlotsSetting preparedHotbarWhitelist = new HotbarSlotsSetting(CatalogText.literal("Hotbar Whitelist"));
      ItemListSetting preparedItemWhitelist = new ItemListSetting(CatalogText.literal("Item Whitelist"));
      SpearReach.assignBootstrapSettings(Module, preparedPaperMCSupport, preparedHotbarWhitelist, preparedItemWhitelist);
      Module.settings.clear();
      SpearReach.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Speed Module) {
      FloatSetting preparedStrafe = new FloatSetting(CatalogText.literal("Strafe"), 1.0F, 0.01F, 10.0F, 0.01F);
      FloatSetting preparedBoatBoost = new FloatSetting(CatalogText.literal("Boat Boost"), 0.5F, 0.01F, 0.75F, 0.01F);
      FloatSetting preparedMotion = new FloatSetting(CatalogText.literal("Motion"), 1.0F, 0.01F, 10.0F, 0.01F);
      FloatSetting preparedBoost = new FloatSetting(CatalogText.literal("Boost"), 0.1F, 0.01F, 0.5F, 0.01F);
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"),
         CatalogText.literal("MinemenClub"),
         CatalogText.literal("MinemenClub"),
         CatalogText.literal("Legit"),
         CatalogText.literal("Grim Entity"),
         CatalogText.literal("Motion"),
         CatalogText.literal("Strafe")
      );
      Speed.assignBootstrapSettings(Module, preparedStrafe, preparedBoatBoost, preparedMotion, preparedBoost, preparedMode);
      Module.settings.clear();
      Speed.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Sprint Module) {
      BooleanSetting preparedOmni = new BooleanSetting(CatalogText.literal("Omni"), false);
      Sprint.assignBootstrapSettings(Module, preparedOmni);
      Module.settings.clear();
      Sprint.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(SprintReset Module) {
      IntSetting preparedDurationBetweenReset = new IntSetting(CatalogText.literal("Duration Between Reset"), 0, 0, 20, CatalogText.literal(" Ticks"));
      IntSetting preparedDuration = new IntSetting(CatalogText.literal("Duration"), 3, 1, 20, CatalogText.literal(" Ticks"));
      BooleanSetting preparedGroundOnly = new BooleanSetting(CatalogText.literal("Ground Only"), false);
      IntSetting preparedReactionTime = new IntSetting(CatalogText.literal("Reaction Time"), 0, 0, 20, CatalogText.literal(" Ticks"));
      SprintReset.assignBootstrapSettings(Module, preparedDurationBetweenReset, preparedDuration, preparedGroundOnly, preparedReactionTime);
      Module.settings.clear();
      SprintReset.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Step Module) {
      BooleanSetting preparedDisableOnSneak = new BooleanSetting(CatalogText.literal("Disable on sneak"), false);
      FloatSetting preparedHeight = new FloatSetting(CatalogText.literal("Height"), 1.0F, 1.0F, 3.0F, 0.1F, CatalogText.literal(" blocks"));
      Step.assignBootstrapSettings(Module, preparedDisableOnSneak, preparedHeight);
      Module.settings.clear();
      Step.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(SwingSpeed Module) {
      IntSetting preparedSwingSpeed = new IntSetting(CatalogText.literal("Swing Speed"), 7, 1, 20, CatalogText.literal(" ticks"));
      SwingSpeed.swingSpeed = preparedSwingSpeed;
      Module.settings.clear();
      CatalogSettings.append(Module, SwingSpeed.swingSpeed);
      Module.postInitialize();
   }

   public static void initialize(Target Module) {
      Module.settings.clear();
      HudElement.appendBootstrapSettings(Module);
      HudModule.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(TargetESP Module) {
      ColorSetting preparedColor = new ColorSetting(
         CatalogText.literal("Color"),
         ColorTheme.bootstrapPrimaryColor().getRed(),
         ColorTheme.bootstrapPrimaryColor().getGreen(),
         ColorTheme.bootstrapPrimaryColor().getBlue(),
         200,
         true
      );
      ChoiceSetting preparedMode = new ChoiceSetting(CatalogText.literal("Mode"), TargetESP.bootstrapModeOption(), TargetESP.bootstrapModeOption());
      TargetESP.assignBootstrapSettings(Module, preparedColor, preparedMode);
      Module.settings.clear();
      TargetESP.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Targets Module) {
      BooleanSetting preparedAntiBot = new BooleanSetting(CatalogText.literal("AntiBot"), false);
      FloatSetting preparedKeepTargetRange = new FloatSetting(
         CatalogText.literal("Keep Target Range"), 16.0F, 1.0F, 50.0F, 0.5F, CatalogText.literal(" blocks")
      );
      BooleanSetting preparedIgnoreFriends = new BooleanSetting(CatalogText.literal("Ignore Friends"), true);
      BooleanSetting preparedLastAttacked = new BooleanSetting(CatalogText.literal("Last Attacked"), false);
      IntSetting preparedShieldTicks = new IntSetting(CatalogText.literal("Shield Ticks"), 5, 1, 10, CatalogText.literal(" ticks"));
      MultiChoiceSetting preparedAntiBotChecks = new MultiChoiceSetting(
         CatalogText.literal("AntiBot Checks"),
         CatalogText.literal("Name"),
         CatalogText.literal("Movement"),
         CatalogText.literal("Tab List"),
         CatalogText.literal("Scale"),
         CatalogText.literal("Bliss"),
         CatalogText.literal("Zeta / MMC")
      );
      KeybindSetting preparedManualTargetSelect = new KeybindSetting(CatalogText.literal("Manual Target Select"), InputKey.NONE);
      ChoiceSetting preparedShieldDetection = new ChoiceSetting(
         CatalogText.literal("Shield Detection"),
         Targets.bootstrapShieldDetectionOption(),
         Targets.bootstrapShieldDetectionOption(),
         Targets.bootstrapShieldDetectionOption2()
      );
      BooleanSetting preparedIgnoreTeams = new BooleanSetting(CatalogText.literal("Ignore Teams"), false);
      MultiChoiceSetting preparedEntityTypes = new MultiChoiceSetting(
         CatalogText.literal("Entity Types"),
         CatalogText.literal("Players"),
         CatalogText.literal("Hostile"),
         CatalogText.literal("Passive"),
         CatalogText.literal("Neutral"),
         CatalogText.literal("Armor Stands"),
         CatalogText.literal("Invisible"),
         CatalogText.literal("Naked")
      );
      MultiChoiceSetting preparedTeamChecks = new MultiChoiceSetting(
         CatalogText.literal("Team Checks"), CatalogText.literal("Color"), CatalogText.literal("Name"), CatalogText.literal("Scoreboard")
      );
      BooleanSetting preparedKeepTarget = new BooleanSetting(CatalogText.literal("Keep Target"), true);
      KeybindSetting preparedFriendBind = new KeybindSetting(CatalogText.literal("Friend Bind"), InputKey.NONE);
      BooleanSetting preparedPingCompensation = new BooleanSetting(CatalogText.literal("Ping Compensation"), false);
      Targets.assignBootstrapSettings(
         Module,
         preparedAntiBot,
         preparedKeepTargetRange,
         preparedIgnoreFriends,
         preparedLastAttacked,
         preparedShieldTicks,
         preparedAntiBotChecks,
         preparedManualTargetSelect,
         preparedShieldDetection,
         preparedIgnoreTeams,
         preparedEntityTypes,
         preparedTeamChecks,
         preparedKeepTarget,
         preparedFriendBind,
         preparedPingCompensation
      );
      Module.settings.clear();
      Targets.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Timer Module) {
      FloatSetting preparedTimer = new FloatSetting(CatalogText.literal("Timer"), 1.0F, 0.5F, 10.0F, 0.05F, CatalogText.literal("x"));
      Timer.assignBootstrapSettings(Module, preparedTimer);
      Module.settings.clear();
      Timer.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(TotemHand Module) {
      BooleanSetting preparedSwapBackOnClose = new BooleanSetting(CatalogText.literal("Swap back on close"), false);
      BooleanSetting preparedAnchors = new BooleanSetting(CatalogText.literal("Anchors"), true);
      IntSetting preparedInventoryChance = new IntSetting(CatalogText.literal("Inventory chance"), 100, 0, 100, CatalogText.literal("%"));
      BooleanSetting preparedPredictive = new BooleanSetting(CatalogText.literal("Predictive"), false);
      BooleanSetting preparedKillable = new BooleanSetting(CatalogText.literal("Killable"), false);
      IntSetting preparedMinDamage = new IntSetting(CatalogText.literal("Min damage"), 10, 1, 30, CatalogText.literal(" dmg"));
      BooleanSetting preparedCrystals = new BooleanSetting(CatalogText.literal("Crystals"), true);
      BooleanSetting preparedOnPop = new BooleanSetting(CatalogText.literal("On pop"), true);
      BooleanSetting preparedSwapBackOnSafe = new BooleanSetting(CatalogText.literal("Swap back on safe"), true);
      BooleanSetting preparedOnInventoryOpen = new BooleanSetting(CatalogText.literal("On inventory open"), false);
      TotemHand.assignBootstrapSettings(
         Module,
         preparedSwapBackOnClose,
         preparedAnchors,
         preparedInventoryChance,
         preparedPredictive,
         preparedKillable,
         preparedMinDamage,
         preparedCrystals,
         preparedOnPop,
         preparedSwapBackOnSafe,
         preparedOnInventoryOpen
      );
      Module.settings.clear();
      TotemHand.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(TotemHit Module) {
      FloatRangeSetting preparedDelay = new FloatRangeSetting(CatalogText.literal("Delay"), 1.0F, 1.0F, 1.0F, 20.0F, 1.0F);
      BooleanSetting preparedSilentSwap = new BooleanSetting(CatalogText.literal("Silent Swap"), false);
      TotemHit.assignBootstrapSettings(Module, preparedDelay, preparedSilentSwap);
      Module.settings.clear();
      TotemHit.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Trails Module) {
      BooleanSetting preparedGradient = new BooleanSetting(CatalogText.literal("Gradient"), true);
      FloatSetting preparedHeight = new FloatSetting(CatalogText.literal("Height"), 1.0F, 0.2F, 2.5F, 0.1F, CatalogText.literal(" blocks"));
      FloatSetting preparedLifetime = new FloatSetting(CatalogText.literal("Lifetime"), 3.0F, 0.5F, 10.0F, 0.5F, CatalogText.literal("s"));
      ColorSetting preparedColor = new ColorSetting(CatalogText.literal("Color"), 235, 160, 220, 160);
      Trails.assignBootstrapSettings(Module, preparedGradient, preparedHeight, preparedLifetime, preparedColor);
      Module.settings.clear();
      Trails.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Trajectories Module) {
      ColorSetting preparedArrowColor = new ColorSetting(CatalogText.literal("Arrow Color"), 255, 128, 128, 200, true);
      ColorSetting preparedPearlColor = new ColorSetting(CatalogText.literal("Pearl Color"), 102, 179, 255, 200, true);
      ColorSetting preparedWindChargeColor = new ColorSetting(CatalogText.literal("Wind Charge Color"), 255, 209, 102, 200, true);
      ColorSetting preparedPotionColor = new ColorSetting(CatalogText.literal("Potion Color"), 124, 192, 255, 200, true);
      ColorSetting preparedFireworkColor = new ColorSetting(CatalogText.literal("Firework Color"), 255, 196, 130, 200, true);
      ColorSetting preparedBowColor = new ColorSetting(CatalogText.literal("Bow Color"), 148, 114, 255, 200, true);
      ColorSetting preparedCrossbowColor = new ColorSetting(CatalogText.literal("Crossbow Color"), 114, 216, 180, 200, true);
      MultiChoiceSetting preparedTrajectories = new MultiChoiceSetting(
         CatalogText.literal("Trajectories"),
         Trajectories.bootstrapTrajectoriesOption2(),
         Trajectories.bootstrapTrajectoriesOption5(),
         Trajectories.bootstrapTrajectoriesOption(),
         Trajectories.bootstrapTrajectoriesOption3(),
         Trajectories.bootstrapTrajectoriesOption4(),
         Trajectories.bootstrapTrajectoriesOption7(),
         Trajectories.bootstrapTrajectoriesOption6()
      );
      Trajectories.assignBootstrapSettings(
         Module,
         preparedArrowColor,
         preparedPearlColor,
         preparedWindChargeColor,
         preparedPotionColor,
         preparedFireworkColor,
         preparedBowColor,
         preparedCrossbowColor,
         preparedTrajectories
      );
      Module.settings.clear();
      Trajectories.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Transactions Module) {
      Module.settings.clear();
      Module.postInitialize();
   }

   public static void initialize(TriggerBot Module) {
      FloatRangeSetting preparedCooldown = new FloatRangeSetting(CatalogText.literal("Cooldown"), 90.0F, 95.0F, 0.0F, 100.0F, 1.0F);
      ChoiceSetting preparedCritMode = new ChoiceSetting(
         CatalogText.literal("Crit Mode"),
         CatalogText.literal("pCrit"),
         CatalogText.literal("pCrit"),
         CatalogText.literal("Normal"),
         CatalogText.literal("None")
      );
      FloatRangeSetting preparedReactionDelay = new FloatRangeSetting(CatalogText.literal("Reaction Delay"), 0.0F, 0.0F, 0.0F, 500.0F, 1.0F);
      BooleanSetting preparedCritOnlyOnSpace = new BooleanSetting(CatalogText.literal("Crit only on space"), false);
      FloatRangeSetting preparedAttackDelay = new FloatRangeSetting(CatalogText.literal("Attack Delay"), 0.0F, 0.0F, 0.0F, 800.0F, 1.0F);
      ItemListSetting preparedItemWhitelist = new ItemListSetting(CatalogText.literal("Item Whitelist"));
      FloatSetting preparedAttackDistance = new FloatSetting(CatalogText.literal("Attack Distance"), 0.0F, 0.0F, 6.0F, 0.01F, CatalogText.literal(" blocks"));
      BooleanSetting preparedNoSweepOrPickHits = new BooleanSetting(CatalogText.literal("No Sweep or Pick Hits"), false);
      HotbarSlotsSetting preparedHotbarWhitelist = new HotbarSlotsSetting(CatalogText.literal("Hotbar Whitelist"));
      BooleanSetting preparedHurtTimeCheck = new BooleanSetting(CatalogText.literal("HurtTime Check"), true);
      BooleanSetting preparedAttackShields = new BooleanSetting(CatalogText.literal("Attack Shields"), true);
      FloatRangeSetting preparedCritRange = new FloatRangeSetting(CatalogText.literal("Crit Range"), 0.0F, 6.0F, 0.0F, 6.0F, 0.1F);
      FloatRangeSetting preparedCritCooldown = new FloatRangeSetting(CatalogText.literal("Crit Cooldown"), 90.0F, 100.0F, 0.0F, 100.0F, 1.0F);
      TriggerBot.assignBootstrapSettings(
         Module,
         preparedCooldown,
         preparedCritMode,
         preparedReactionDelay,
         preparedCritOnlyOnSpace,
         preparedAttackDelay,
         preparedItemWhitelist,
         preparedAttackDistance,
         preparedNoSweepOrPickHits,
         preparedHotbarWhitelist,
         preparedHurtTimeCheck,
         preparedAttackShields,
         preparedCritRange,
         preparedCritCooldown
      );
      Module.settings.clear();
      TriggerBot.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Tunneler Module) {
      BooleanSetting preparedSilent = new BooleanSetting(CatalogText.literal("Silent"), true);
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"), CatalogText.literal("2x1"), CatalogText.literal("2x1"), CatalogText.literal("1x1")
      );
      Tunneler.assignBootstrapSettings(Module, preparedSilent, preparedMode);
      Module.settings.clear();
      Tunneler.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Velocity Module) {
      FloatSetting preparedAmount = new FloatSetting(CatalogText.literal("Amount"), 0.0F, 0.0F, 1.0F, 0.01F);
      ChoiceSetting preparedMode = new ChoiceSetting(
         CatalogText.literal("Mode"), CatalogText.literal("Cancel"), CatalogText.literal("Cancel"), CatalogText.literal("MinemenClub")
      );
      MultiChoiceSetting preparedSources = new MultiChoiceSetting(
         CatalogText.literal("Sources"), CatalogText.literal("Hits"), CatalogText.literal("Explosions")
      );
      Velocity.assignBootstrapSettings(Module, preparedAmount, preparedMode, preparedSources);
      Module.settings.clear();
      Velocity.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(ViewModel Module) {
      FloatSetting preparedPosXOff = new FloatSetting(CatalogText.literal("PosX Off"), 0.0F, -3.0F, 3.0F, 0.2F);
      FloatSetting preparedRotXMain = new FloatSetting(CatalogText.literal("RotX Main"), 0.0F, -180.0F, 180.0F, 1.0F, CatalogText.literal(" deg"));
      FloatSetting preparedEatingBob = new FloatSetting(CatalogText.literal("EatingBob"), 1.0F, 0.0F, 1.0F, 0.1F);
      FloatSetting preparedRotYMain = new FloatSetting(CatalogText.literal("RotY Main"), 0.0F, -180.0F, 180.0F, 1.0F, CatalogText.literal(" deg"));
      ChoiceSetting preparedStyles = new ChoiceSetting(
         CatalogText.literal("Styles"),
         CatalogText.literal("Default"),
         CatalogText.literal("Default"),
         CatalogText.literal("None"),
         CatalogText.literal("Custom"),
         CatalogText.literal("Smooth"),
         CatalogText.literal("Bounce"),
         CatalogText.literal("Slash"),
         CatalogText.literal("Punch"),
         CatalogText.literal("Swipe"),
         CatalogText.literal("Spin360"),
         CatalogText.literal("Scale"),
         CatalogText.literal("Spin"),
         CatalogText.literal("Katana"),
         CatalogText.literal("Sigma"),
         CatalogText.literal("Push"),
         CatalogText.literal("Stab"),
         CatalogText.literal("Slice"),
         CatalogText.literal("Exhibition")
      );
      FloatSetting preparedStrengthOff = new FloatSetting(CatalogText.literal("Strength Off"), 1.0F, 0.0F, 2.0F, 0.1F, CatalogText.literal("x"));
      FloatSetting preparedStrengthMain = new FloatSetting(CatalogText.literal("Strength Main"), 1.0F, 0.0F, 2.0F, 0.1F, CatalogText.literal("x"));
      FloatSetting preparedScaleOff = new FloatSetting(CatalogText.literal("Scale Off"), 1.0F, 0.1F, 2.0F, 0.2F, CatalogText.literal("x"));
      FloatSetting preparedRotYOff = new FloatSetting(CatalogText.literal("RotY Off"), 0.0F, -180.0F, 180.0F, 1.0F, CatalogText.literal(" deg"));
      FloatSetting preparedPosXMain = new FloatSetting(CatalogText.literal("PosX Main"), 0.0F, -3.0F, 3.0F, 0.2F);
      FloatSetting preparedRotZMain = new FloatSetting(CatalogText.literal("RotZ Main"), 0.0F, -180.0F, 180.0F, 1.0F, CatalogText.literal(" deg"));
      FloatSetting preparedScaleMain = new FloatSetting(CatalogText.literal("Scale Main"), 1.0F, 0.1F, 2.0F, 0.2F, CatalogText.literal("x"));
      FloatSetting preparedPosYOff = new FloatSetting(CatalogText.literal("PosY Off"), 0.0F, -3.0F, 3.0F, 0.2F);
      FloatSetting preparedRotZOff = new FloatSetting(CatalogText.literal("RotZ Off"), 0.0F, -180.0F, 180.0F, 1.0F, CatalogText.literal(" deg"));
      BooleanSetting preparedEatingAnimation = new BooleanSetting(CatalogText.literal("Eating Animation"), true);
      FloatSetting preparedPosZMain = new FloatSetting(CatalogText.literal("PosZ Main"), 0.0F, -3.0F, 3.0F, 0.2F);
      FloatSetting preparedPosZOff = new FloatSetting(CatalogText.literal("PosZ Off"), 0.0F, -3.0F, 3.0F, 0.2F);
      FloatSetting preparedRotXOff = new FloatSetting(CatalogText.literal("RotX Off"), 0.0F, -180.0F, 180.0F, 1.0F, CatalogText.literal(" deg"));
      FloatSetting preparedPosYMain = new FloatSetting(CatalogText.literal("PosY Main"), 0.0F, -3.0F, 3.0F, 0.2F);
      ViewModel.posXOff = preparedPosXOff;
      ViewModel.rotXMain = preparedRotXMain;
      ViewModel.eatingBob = preparedEatingBob;
      ViewModel.rotYMain = preparedRotYMain;
      ViewModel.styles = preparedStyles;
      ViewModel.strengthOff = preparedStrengthOff;
      ViewModel.strengthMain = preparedStrengthMain;
      ViewModel.scaleOff = preparedScaleOff;
      ViewModel.rotYOff = preparedRotYOff;
      ViewModel.posXMain = preparedPosXMain;
      ViewModel.rotZMain = preparedRotZMain;
      ViewModel.scaleMain = preparedScaleMain;
      ViewModel.posYOff = preparedPosYOff;
      ViewModel.rotZOff = preparedRotZOff;
      ViewModel.eatingAnimation = preparedEatingAnimation;
      ViewModel.posZMain = preparedPosZMain;
      ViewModel.posZOff = preparedPosZOff;
      ViewModel.rotXOff = preparedRotXOff;
      ViewModel.posYMain = preparedPosYMain;
      Module.settings.clear();
      CatalogSettings.append(Module, ViewModel.eatingAnimation);
      CatalogSettings.append(Module, ViewModel.eatingBob);
      CatalogSettings.append(Module, ViewModel.styles);
      CatalogSettings.append(Module, ViewModel.strengthMain);
      CatalogSettings.append(Module, ViewModel.strengthOff);
      CatalogSettings.append(Module, ViewModel.scaleMain);
      CatalogSettings.append(Module, ViewModel.scaleOff);
      CatalogSettings.append(Module, ViewModel.posXMain);
      CatalogSettings.append(Module, ViewModel.posYMain);
      CatalogSettings.append(Module, ViewModel.posZMain);
      CatalogSettings.append(Module, ViewModel.posXOff);
      CatalogSettings.append(Module, ViewModel.posYOff);
      CatalogSettings.append(Module, ViewModel.posZOff);
      CatalogSettings.append(Module, ViewModel.rotXMain);
      CatalogSettings.append(Module, ViewModel.rotYMain);
      CatalogSettings.append(Module, ViewModel.rotZMain);
      CatalogSettings.append(Module, ViewModel.rotXOff);
      CatalogSettings.append(Module, ViewModel.rotYOff);
      CatalogSettings.append(Module, ViewModel.rotZOff);
      Module.postInitialize();
   }

   public static void initialize(XBow Module) {
      MultiChoiceSetting preparedPlace = new MultiChoiceSetting(
         CatalogText.literal("Place"), XBow.bootstrapPlaceOption2(), XBow.bootstrapPlaceOption4(), XBow.bootstrapPlaceOption3(), XBow.bootstrapPlaceOption()
      );
      KeybindSetting preparedActivateKey = new KeybindSetting(CatalogText.literal("Activate Key"), InputKey.NONE);
      BooleanSetting preparedAutoAim = new BooleanSetting(CatalogText.literal("Auto Aim"), true);
      BooleanSetting preparedSilentRotations = new BooleanSetting(CatalogText.literal("Silent Rotations"), true);
      XBow.assignBootstrapSettings(Module, preparedPlace, preparedActivateKey, preparedAutoAim, preparedSilentRotations);
      Module.settings.clear();
      XBow.appendBootstrapSettings(Module);
      Module.postInitialize();
   }

   public static void initialize(Xray Module) {
      BooleanSetting preparedThroughLiquids = new BooleanSetting(CatalogText.literal("Through Liquids"), true);
      BooleanSetting preparedExposedToAir = new BooleanSetting(CatalogText.literal("Exposed to Air"), false);
      Xray.throughLiquids = preparedThroughLiquids;
      Xray.exposedToAir = preparedExposedToAir;
      Module.settings.clear();
      CatalogSettings.append(Module, Xray.throughLiquids);
      CatalogSettings.append(Module, Xray.exposedToAir);
      CatalogSettings.append(Module, Xray.blocks);
      Module.postInitialize();
   }
}
