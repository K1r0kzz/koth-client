package dev.koth.combatengine.client.init;

import dev.koth.combatengine.client.modules.ModuleCategory;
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
import dev.koth.combatengine.client.modules.impl.internals.SelfDestruct;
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
import java.util.List;

public final class FeatureCatalog {
   private FeatureCatalog() {
   }

   public static List<FeatureDefinition> definitions() {
      return List.of(
         new FeatureDefinition("Array List", ModuleCategory.RENDER, ArrayList::new, Module -> FeatureDefaults.initialize((ArrayList)Module)),
         new FeatureDefinition("Timer", ModuleCategory.MOVEMENT, Timer::new, Module -> FeatureDefaults.initialize((Timer)Module)),
         new FeatureDefinition("Auto Tool", ModuleCategory.WORLD, AutoTool::new, Module -> FeatureDefaults.initialize((AutoTool)Module)),
         new FeatureDefinition("Replenish", ModuleCategory.UTILITY, Replenish::new, Module -> FeatureDefaults.initialize((Replenish)Module)),
         new FeatureDefinition("Hitboxes", ModuleCategory.COMBAT, Hitboxes::new, Module -> FeatureDefaults.initialize((Hitboxes)Module)),
         new FeatureDefinition("Backtrack", ModuleCategory.COMBAT, Backtrack::new, Module -> FeatureDefaults.initialize((Backtrack)Module)),
         new FeatureDefinition("Trigger Bot", ModuleCategory.COMBAT, TriggerBot::new, Module -> FeatureDefaults.initialize((TriggerBot)Module)),
         new FeatureDefinition("Totem Hit", ModuleCategory.COMBAT, TotemHit::new, Module -> FeatureDefaults.initialize((TotemHit)Module)),
         new FeatureDefinition("Trajectories", ModuleCategory.RENDER, Trajectories::new, Module -> FeatureDefaults.initialize((Trajectories)Module)),
         new FeatureDefinition("Targets", ModuleCategory.INTERNALS, Targets::new, Module -> FeatureDefaults.initialize((Targets)Module)),
         new FeatureDefinition("Multi Use", ModuleCategory.UTILITY, MultiUse::new, Module -> FeatureDefaults.initialize((MultiUse)Module)),
         new FeatureDefinition("Self Destruct", ModuleCategory.INTERNALS, SelfDestruct::new, Module -> FeatureDefaults.initialize((SelfDestruct)Module)),
         new FeatureDefinition("Potion Effects", ModuleCategory.RENDER, PotionEffects::new, Module -> FeatureDefaults.initialize((PotionEffects)Module)),
         new FeatureDefinition("Prevent", ModuleCategory.INTERNALS, Prevent::new, Module -> FeatureDefaults.initialize((Prevent)Module)),
         new FeatureDefinition("Shield Breaker", ModuleCategory.COMBAT, ShieldBreaker::new, Module -> FeatureDefaults.initialize((ShieldBreaker)Module)),
         new FeatureDefinition("Player ESP", ModuleCategory.RENDER, PlayerESP::new, Module -> FeatureDefaults.initialize((PlayerESP)Module)),
         new FeatureDefinition("Dive Bomb", ModuleCategory.MOVEMENT, DiveBomb::new, Module -> FeatureDefaults.initialize((DiveBomb)Module)),
         new FeatureDefinition("China Hat", ModuleCategory.RENDER, ChinaHat::new, Module -> FeatureDefaults.initialize((ChinaHat)Module)),
         new FeatureDefinition("Target ESP", ModuleCategory.RENDER, TargetESP::new, Module -> FeatureDefaults.initialize((TargetESP)Module)),
         new FeatureDefinition("Auto Totem", ModuleCategory.UTILITY, AutoTotem::new, Module -> FeatureDefaults.initialize((AutoTotem)Module)),
         new FeatureDefinition("Fast Stairs", ModuleCategory.MOVEMENT, FastStairs::new, Module -> FeatureDefaults.initialize((FastStairs)Module)),
         new FeatureDefinition("View Model", ModuleCategory.RENDER, ViewModel::new, Module -> FeatureDefaults.initialize((ViewModel)Module)),
         new FeatureDefinition("Auto Mace", ModuleCategory.COMBAT, AutoMace::new, Module -> FeatureDefaults.initialize((AutoMace)Module)),
         new FeatureDefinition("Elytra Swap", ModuleCategory.UTILITY, ElytraSwap::new, Module -> FeatureDefaults.initialize((ElytraSwap)Module)),
         new FeatureDefinition("Pearl Catch", ModuleCategory.UTILITY, PearlCatch::new, Module -> FeatureDefaults.initialize((PearlCatch)Module)),
         new FeatureDefinition("Ambience", ModuleCategory.RENDER, Ambience::new, Module -> FeatureDefaults.initialize((Ambience)Module)),
         new FeatureDefinition("MLG", ModuleCategory.UTILITY, MLG::new, Module -> FeatureDefaults.initialize((MLG)Module)),
         new FeatureDefinition("Armor Status", ModuleCategory.RENDER, ArmorStatus::new, Module -> FeatureDefaults.initialize((ArmorStatus)Module)),
         new FeatureDefinition("Chams", ModuleCategory.RENDER, Chams::new, Module -> FeatureDefaults.initialize((Chams)Module)),
         new FeatureDefinition("Spear Reach", ModuleCategory.COMBAT, SpearReach::new, Module -> FeatureDefaults.initialize((SpearReach)Module)),
         new FeatureDefinition("Hand Chams", ModuleCategory.RENDER, HandChams::new, Module -> FeatureDefaults.initialize((HandChams)Module)),
         new FeatureDefinition("Key Pearl", ModuleCategory.UTILITY, KeyPearl::new, Module -> FeatureDefaults.initialize((KeyPearl)Module)),
         new FeatureDefinition("No Slow", ModuleCategory.MOVEMENT, NoSlow::new, Module -> FeatureDefaults.initialize((NoSlow)Module)),
         new FeatureDefinition("Protect", ModuleCategory.INTERNALS, Protect::new, Module -> FeatureDefaults.initialize((Protect)Module)),
         new FeatureDefinition("Mace Swap", ModuleCategory.COMBAT, MaceSwap::new, Module -> FeatureDefaults.initialize((MaceSwap)Module)),
         new FeatureDefinition("Chest Stealer", ModuleCategory.WORLD, ChestStealer::new, Module -> FeatureDefaults.initialize((ChestStealer)Module)),
         new FeatureDefinition("Criticals", ModuleCategory.COMBAT, Criticals::new, Module -> FeatureDefaults.initialize((Criticals)Module)),
         new FeatureDefinition("Auto Cart", ModuleCategory.COMBAT, AutoCart::new, Module -> FeatureDefaults.initialize((AutoCart)Module)),
         new FeatureDefinition("Anti Trap", ModuleCategory.UTILITY, AntiTrap::new, Module -> FeatureDefaults.initialize((AntiTrap)Module)),
         new FeatureDefinition("Speed", ModuleCategory.MOVEMENT, Speed::new, Module -> FeatureDefaults.initialize((Speed)Module)),
         new FeatureDefinition("Sprint", ModuleCategory.MOVEMENT, Sprint::new, Module -> FeatureDefaults.initialize((Sprint)Module)),
         new FeatureDefinition("Aim Visualizer", ModuleCategory.RENDER, AimVisualizer::new, Module -> FeatureDefaults.initialize((AimVisualizer)Module)),
         new FeatureDefinition("High Jump", ModuleCategory.MOVEMENT, HighJump::new, Module -> FeatureDefaults.initialize((HighJump)Module)),
         new FeatureDefinition("Coordinates", ModuleCategory.RENDER, Coordinates::new, Module -> FeatureDefaults.initialize((Coordinates)Module)),
         new FeatureDefinition("Smart Pot", ModuleCategory.UTILITY, SmartPot::new, Module -> FeatureDefaults.initialize((SmartPot)Module)),
         new FeatureDefinition("Knockback Delay", ModuleCategory.COMBAT, KnockbackDelay::new, Module -> FeatureDefaults.initialize((KnockbackDelay)Module)),
         new FeatureDefinition("Xray", ModuleCategory.RENDER, Xray::new, Module -> FeatureDefaults.initialize((Xray)Module)),
         new FeatureDefinition("Step", ModuleCategory.MOVEMENT, Step::new, Module -> FeatureDefaults.initialize((Step)Module)),
         new FeatureDefinition("Auto Crystal", ModuleCategory.COMBAT, AutoCrystal::new, Module -> FeatureDefaults.initialize((AutoCrystal)Module)),
         new FeatureDefinition("Transactions", ModuleCategory.INTERNALS, Transactions::new, Module -> FeatureDefaults.initialize((Transactions)Module)),
         new FeatureDefinition("Offhand", ModuleCategory.RENDER, Offhand::new, Module -> FeatureDefaults.initialize((Offhand)Module)),
         new FeatureDefinition("Totem Hand", ModuleCategory.UTILITY, TotemHand::new, Module -> FeatureDefaults.initialize((TotemHand)Module)),
         new FeatureDefinition("Aim Assist", ModuleCategory.COMBAT, AimAssist::new, Module -> FeatureDefaults.initialize((AimAssist)Module)),
         new FeatureDefinition("Auto Trap", ModuleCategory.UTILITY, AutoTrap::new, Module -> FeatureDefaults.initialize((AutoTrap)Module)),
         new FeatureDefinition("Auto Clicker", ModuleCategory.COMBAT, AutoClicker::new, Module -> FeatureDefaults.initialize((AutoClicker)Module)),
         new FeatureDefinition("Info Bar", ModuleCategory.RENDER, InfoBar::new, Module -> FeatureDefaults.initialize((InfoBar)Module)),
         new FeatureDefinition("Jump Reset", ModuleCategory.MOVEMENT, JumpReset::new, Module -> FeatureDefaults.initialize((JumpReset)Module)),
         new FeatureDefinition("Swing Speed", ModuleCategory.RENDER, SwingSpeed::new, Module -> FeatureDefaults.initialize((SwingSpeed)Module)),
         new FeatureDefinition("No Break Delay", ModuleCategory.WORLD, NoBreakDelay::new, Module -> FeatureDefaults.initialize((NoBreakDelay)Module)),
         new FeatureDefinition("Notifications", ModuleCategory.RENDER, Notifications::new, Module -> FeatureDefaults.initialize((Notifications)Module)),
         new FeatureDefinition("XBow", ModuleCategory.COMBAT, XBow::new, Module -> FeatureDefaults.initialize((XBow)Module)),
         new FeatureDefinition("Tunneler", ModuleCategory.WORLD, Tunneler::new, Module -> FeatureDefaults.initialize((Tunneler)Module)),
         new FeatureDefinition("Silent Aim", ModuleCategory.INTERNALS, SilentAim::new, Module -> FeatureDefaults.initialize((SilentAim)Module)),
         new FeatureDefinition("Trails", ModuleCategory.RENDER, Trails::new, Module -> FeatureDefaults.initialize((Trails)Module)),
         new FeatureDefinition("Velocity", ModuleCategory.MOVEMENT, Velocity::new, Module -> FeatureDefaults.initialize((Velocity)Module)),
         new FeatureDefinition("Key Charge", ModuleCategory.MOVEMENT, KeyCharge::new, Module -> FeatureDefaults.initialize((KeyCharge)Module)),
         new FeatureDefinition(
            "Crystal Optimizer", ModuleCategory.COMBAT, CrystalOptimizer::new, Module -> FeatureDefaults.initialize((CrystalOptimizer)Module)
         ),
         new FeatureDefinition("Displace", ModuleCategory.COMBAT, Displace::new, Module -> FeatureDefaults.initialize((Displace)Module)),
         new FeatureDefinition("Block Bruteforcer", ModuleCategory.WORLD, BlockBruteforcer::new, Module -> FeatureDefaults.initialize((BlockBruteforcer)Module)),
         new FeatureDefinition("Keep Sprint", ModuleCategory.MOVEMENT, KeepSprint::new, Module -> FeatureDefaults.initialize((KeepSprint)Module)),
         new FeatureDefinition("Particles", ModuleCategory.RENDER, Particles::new, Module -> FeatureDefaults.initialize((Particles)Module)),
         new FeatureDefinition("Attribute Mine", ModuleCategory.WORLD, AttributeMine::new, Module -> FeatureDefaults.initialize((AttributeMine)Module)),
         new FeatureDefinition("Null Move", ModuleCategory.MOVEMENT, NullMove::new, Module -> FeatureDefaults.initialize((NullMove)Module)),
         new FeatureDefinition("Freecam", ModuleCategory.RENDER, Freecam::new, Module -> FeatureDefaults.initialize((Freecam)Module)),
         new FeatureDefinition("Pot Refill", ModuleCategory.UTILITY, PotRefill::new, Module -> FeatureDefaults.initialize((PotRefill)Module)),
         new FeatureDefinition("Auto Anchor", ModuleCategory.COMBAT, AutoAnchor::new, Module -> FeatureDefaults.initialize((AutoAnchor)Module)),
         new FeatureDefinition("Spear Assist", ModuleCategory.COMBAT, SpearAssist::new, Module -> FeatureDefaults.initialize((SpearAssist)Module)),
         new FeatureDefinition("Keybinds", ModuleCategory.RENDER, Keybinds::new, Module -> FeatureDefaults.initialize((Keybinds)Module)),
         new FeatureDefinition("Fast Use", ModuleCategory.UTILITY, FastUse::new, Module -> FeatureDefaults.initialize((FastUse)Module)),
         new FeatureDefinition("Click GUI", ModuleCategory.INTERNALS, ClickGui::new, Module -> FeatureDefaults.initialize((ClickGui)Module)),
         new FeatureDefinition("Scaffold", ModuleCategory.WORLD, Scaffold::new, Module -> FeatureDefaults.initialize((Scaffold)Module)),
         new FeatureDefinition("Auto Walk", ModuleCategory.MOVEMENT, AutoWalk::new, Module -> FeatureDefaults.initialize((AutoWalk)Module)),
         new FeatureDefinition("Full Bright", ModuleCategory.RENDER, FullBright::new, Module -> FeatureDefaults.initialize((FullBright)Module)),
         new FeatureDefinition("Sprint Reset", ModuleCategory.MOVEMENT, SprintReset::new, Module -> FeatureDefaults.initialize((SprintReset)Module)),
         new FeatureDefinition("Light ESP", ModuleCategory.RENDER, LightESP::new, Module -> FeatureDefaults.initialize((LightESP)Module)),
         new FeatureDefinition("Sky Shaders", ModuleCategory.RENDER, SkyShaders::new, Module -> FeatureDefaults.initialize((SkyShaders)Module)),
         new FeatureDefinition("No Jump Delay", ModuleCategory.MOVEMENT, NoJumpDelay::new, Module -> FeatureDefaults.initialize((NoJumpDelay)Module)),
         new FeatureDefinition("Pearl Grapple", ModuleCategory.UTILITY, PearlGrapple::new, Module -> FeatureDefaults.initialize((PearlGrapple)Module)),
         new FeatureDefinition("GUI Walk", ModuleCategory.MOVEMENT, GUIWalk::new, Module -> FeatureDefaults.initialize((GUIWalk)Module)),
         new FeatureDefinition("Spear Lunge", ModuleCategory.COMBAT, SpearLunge::new, Module -> FeatureDefaults.initialize((SpearLunge)Module)),
         new FeatureDefinition("Hotbar", ModuleCategory.RENDER, Hotbar::new, Module -> FeatureDefaults.initialize((Hotbar)Module)),
         new FeatureDefinition("Piercing", ModuleCategory.COMBAT, Piercing::new, Module -> FeatureDefaults.initialize((Piercing)Module)),
         new FeatureDefinition("Item ESP", ModuleCategory.RENDER, ItemESP::new, Module -> FeatureDefaults.initialize((ItemESP)Module)),
         new FeatureDefinition("No Render", ModuleCategory.RENDER, NoRender::new, Module -> FeatureDefaults.initialize((NoRender)Module)),
         new FeatureDefinition("Target", ModuleCategory.RENDER, Target::new, Module -> FeatureDefaults.initialize((Target)Module))
      );
   }
}
