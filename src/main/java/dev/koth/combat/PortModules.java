package dev.koth.combat;

import java.util.function.Consumer;

/** Every ported module. The names must match build-data/pvp-port-settings.json. */
final class PortModules {
    private PortModules() {}

    static void registerAll(Consumer<PortModule> register) {
        // Mace
        register.accept(new dev.koth.module.mace.BreachSwap());
        register.accept(new dev.koth.module.mace.KeyWindCharge());
        register.accept(new dev.koth.module.mace.ShieldDrain());
        register.accept(new dev.koth.module.mace.MacePot());
        register.accept(new dev.koth.module.mace.ElytraWindCharge());
        register.accept(new dev.koth.module.mace.PearlWindCharge());
        register.accept(new dev.koth.module.mace.WindChargeAura());
        register.accept(new dev.koth.module.mace.ShortWindCharge());
        register.accept(new dev.koth.module.mace.AutoReMace());
        register.accept(dev.koth.module.mace.EngineModule.pearlCatch());
        register.accept(new dev.koth.module.mace.FastPearlCatch());
        register.accept(new dev.koth.module.mace.DiagonalPearlCatch());
        register.accept(new dev.koth.module.mace.WindNoFall());
        register.accept(new dev.koth.module.mace.WindPearlLaunch());
        register.accept(new dev.koth.module.mace.TripleTap());
        register.accept(dev.koth.module.mace.EngineModule.speed());
        register.accept(dev.koth.module.mace.EngineModule.timer());
        register.accept(dev.koth.module.mace.EngineModule.noSlow());
        register.accept(dev.koth.module.mace.EngineModule.fastStairs());
        register.accept(dev.koth.module.mace.EngineModule.chestStealer());
        register.accept(new dev.koth.module.mace.MacePrediction());
        // Spear
        register.accept(new dev.koth.module.spear.ExtendedReach());
        register.accept(new dev.koth.module.spear.InstantLunge());
        register.accept(new dev.koth.module.spear.SpearMaceDoubleTap());
        register.accept(new dev.koth.module.spear.SpearDamageIndicator());
        // Combat
        register.accept(new dev.koth.module.combat.TotemHit());
        register.accept(new dev.koth.module.combat.NoMissDelay());
        register.accept(new dev.koth.module.combat.AntiAction());
        register.accept(new dev.koth.module.combat.GhostPlace());
        register.accept(new dev.koth.module.combat.HitFlick());
        register.accept(new dev.koth.module.combat.InstantShield());
        register.accept(new dev.koth.module.combat.InstantCrossbow());
        register.accept(new dev.koth.module.combat.AntiBot());
        register.accept(new dev.koth.module.combat.HitFix());
        register.accept(new dev.koth.module.combat.AutoShield());
        register.accept(new dev.koth.module.combat.KillAura());
        register.accept(new dev.koth.module.combat.SilentAura());
        register.accept(new dev.koth.module.combat.AutoElytra());
        register.accept(new dev.koth.module.combat.CartAura());
        register.accept(new dev.koth.module.combat.AnchorPlacer());
        register.accept(new dev.koth.module.combat.AnchorExploder());
        register.accept(new dev.koth.module.combat.AutoDrain());
        register.accept(new dev.koth.module.combat.AntiWeb());
        register.accept(new dev.koth.module.combat.XbowCart());
        register.accept(new dev.koth.module.combat.PearlFollow());
        register.accept(new dev.koth.module.combat.DoubleAnchor());
        register.accept(new dev.koth.module.combat.AutoSafeCart());
        register.accept(new dev.koth.module.combat.CobwebPlacer());
        register.accept(new dev.koth.module.combat.AutoAnchor());
        register.accept(new dev.koth.module.combat.AnchorPearlCatch());
        register.accept(new dev.koth.module.combat.CartPearlCatch());
        // Auto Mace: Vape V4 port (Density/Breach Auto Selection, Stun Slam, Elytra Unequip/Re-Equip, Aim & Attack).
        register.accept(new dev.koth.module.mace.AutoMace());
        register.accept(dev.koth.module.mace.EngineModule.maceSwap());
        register.accept(dev.koth.module.mace.EngineModule.targets());
        // Auto Shield Disabler runs the combat engine's original Shield Breaker (the Pvp port AutoShieldBreaker is no longer registered).
        register.accept(dev.koth.module.mace.EngineModule.shieldBreaker());
        // Crystal Aura: Vape V4 Auto & Manual port (KOTH's own Auto Crystal stays separate).
        register.accept(new dev.koth.module.combat.CrystalAura());
        // Anchor Aura runs the combat engine's original Auto Anchor (aura style); KOTH's own Auto Anchor stays as it is.
        register.accept(dev.koth.module.mace.EngineModule.anchorAura());
        // Displace runs the combat engine's original Displace.
        register.accept(dev.koth.module.mace.EngineModule.displace());
        // Surround: one press, a block on all four sides of your feet, with the engine's Silent Aim.
        register.accept(dev.koth.module.mace.EngineModule.surround());
        register.accept(new dev.koth.module.combat.SilentAim());
        register.accept(new dev.koth.module.combat.Triggerbot());
        // Safe Anchor: uses the unmodified engine Client module (KothPvpCombat.REPLACED no longer lists it).
        // register.accept(new dev.koth.module.combat.SafeAnchor());
        register.accept(new dev.koth.module.combat.AutoTotem());
        register.accept(new dev.koth.module.combat.AutoCart());
        // Movement (KOTH): High Jump, Long Jump, Step, Air Jump, Safe Walk, Parkour, No Fall, Trident Boost, Entity Speed, Entity Fly.
        dev.koth.module.movement.KothMovement.register(register);
        // Movement batch 2: Jesus, Bunny Hop, Spider, Fast Ladders, Liquid Speed, Elytra Boost, Elytra Fly, Wall Bounce, Phase.
        dev.koth.module.movement.MovementPlus.register(register);
        // Utilities batch 3: Pillar Up, Auto GG, Hotbar Presets, Auto Fish, Slot Lock, Auto Trade, Auto Armor, Anti Enderman, Armor ESP, Particle ESP.
        dev.koth.module.misc.UtilityPlus.register(register);
        register.accept(new dev.koth.module.misc.PlayerInfo());
        // Freecam and Freelook (replace the engine's versions of the same names).
        register.accept(new dev.koth.module.misc.KothFreecam());
        register.accept(new dev.koth.module.misc.KothFreelook());
        dev.koth.module.KothStreamer.register(register);
        dev.koth.module.KothPerformance.register(register);
        dev.koth.module.KothWaypoints.register(register);
        dev.koth.module.KothScreenshots.register(register);
        dev.koth.ui.KothClickSounds.register(register);
        // Visuals ported from KothVisuals's main client (Visuals category).
        dev.koth.FxVisuals.register(register);
        register.accept(new dev.koth.module.misc.ElytraHelper());
        // DonutSMP: Sus Chunk Scanner, Block Scanner and Deepscan Chunk Finder (copied from the old client).
        dev.koth.donut.DonutModules.register(register);
        // DonutSMP finders that only read what the server sent: Amethyst Bypass, Anti ESP Bypass, Player Bypass.
        dev.koth.donut.finder.FinderModules.register(register);
        dev.koth.bots.BotSuite.register();
    }
}
