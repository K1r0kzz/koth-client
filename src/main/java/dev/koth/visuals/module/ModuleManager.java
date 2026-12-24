package dev.koth.visuals.module;

import java.util.List;
import dev.koth.visuals.module.impl.player.Freecam;
import dev.koth.visuals.module.impl.render.AfterglowModule;
import dev.koth.visuals.module.impl.render.AmbienceModule;
import dev.koth.visuals.module.impl.cosmetics.AuraModule;
import dev.koth.visuals.module.impl.render.Bokeh;
import dev.koth.visuals.module.impl.christmas.ChristmasHat;
import dev.koth.visuals.module.impl.christmas.SnowyMenus;
import dev.koth.visuals.module.impl.render.ChromaModule;
import dev.koth.visuals.module.impl.render.CustomCrosshair;
import dev.koth.visuals.module.impl.render.BlockEntityDebug;
import dev.koth.visuals.module.impl.render.BlockEsp;
import dev.koth.visuals.module.impl.render.PlayerEsp;
import dev.koth.visuals.module.impl.render.StorageEsp;
import dev.koth.visuals.module.impl.render.Freelook;
import dev.koth.visuals.module.impl.render.FullbrightModule;
import dev.koth.visuals.module.impl.render.GlassModule;
import dev.koth.visuals.module.impl.cosmetics.HaloModule;
import dev.koth.visuals.module.impl.player.HandMovementModule;
import dev.koth.visuals.module.impl.render.Haze;
import dev.koth.visuals.module.impl.cosmetics.JumpCirclesModule;
import dev.koth.visuals.module.impl.cosmetics.KnivesModule;
import dev.koth.visuals.module.impl.render.NameTagsModule;
import dev.koth.visuals.module.impl.player.NickHider;
import dev.koth.visuals.module.impl.render.PlaceAnimationModule;
import dev.koth.visuals.module.impl.render.BlockOutline;
import dev.koth.visuals.module.impl.render.CuteWorld;
import dev.koth.visuals.module.impl.render.Cyberspace;
import dev.koth.visuals.module.impl.player.LowFire;
import dev.koth.visuals.module.impl.render.Mist;
import dev.koth.visuals.module.impl.render.Radiance;
import dev.koth.visuals.module.impl.render.TimeChangerModule;
import dev.koth.visuals.module.impl.cosmetics.CapeModule;
import dev.koth.visuals.module.impl.render.Shockwave;
import dev.koth.visuals.module.impl.cosmetics.Skins3DModule;
import dev.koth.visuals.module.impl.render.SkyModule;
import dev.koth.visuals.module.impl.render.TargetEsp;
import dev.koth.visuals.module.impl.cosmetics.TrailModule;
import dev.koth.visuals.module.impl.cosmetics.WingsModule;
import dev.koth.visuals.module.impl.render.XRayModule;
import dev.koth.visuals.module.impl.render.Zoom;
import dev.koth.visuals.module.impl.client.InterfaceSettings;
import dev.koth.visuals.module.impl.client.MotionSettings;
import dev.koth.visuals.module.impl.player.Roles;
import dev.koth.visuals.module.impl.client.SoundSettings;
import dev.koth.visuals.module.impl.render.Weather;

/** Copia recortada: solo los visuales portados a KOTH. */
public final class ModuleManager {
   public static final SkyModule SKY = new SkyModule();
   public static final AmbienceModule AMBIENCE = new AmbienceModule();
   public static final Mist MIST = new Mist();
   public static final Haze HAZE = new Haze();
   public static final Weather WEATHER = new Weather();
   public static final AfterglowModule AFTERGLOW = new AfterglowModule();
   public static final Radiance RADIANCE = new Radiance();
   public static final TargetEsp TARGET_ESP = new TargetEsp();
   public static final PlayerEsp PLAYER_ESP = new PlayerEsp();
   public static final StorageEsp STORAGE_ESP = new StorageEsp();
   public static final BlockEsp BLOCK_ESP = new BlockEsp();
   public static final BlockEntityDebug BLOCK_ENTITY_DEBUG = new BlockEntityDebug();
   public static final Shockwave SHOCKWAVE = new Shockwave();
   public static final GlassModule GLASS = new GlassModule();
   public static final XRayModule XRAY = new XRayModule();
   public static final Bokeh BOKEH = new Bokeh();
   public static final CustomCrosshair CUSTOM_CROSSHAIR = new CustomCrosshair();
   public static final CuteWorld CUTE_WORLD = new CuteWorld();
   public static final Cyberspace CYBERSPACE = new Cyberspace();
   public static final ChromaModule CHROMA = new ChromaModule();
   public static final Zoom ZOOM = new Zoom();
   public static final Freelook FREELOOK = new Freelook();
   public static final TimeChangerModule TIME = new TimeChangerModule();
   public static final FullbrightModule FULLBRIGHT = new FullbrightModule();
   public static final KnivesModule KNIVES = new KnivesModule();
   public static final BlockOutline BLOCK_OUTLINE = new BlockOutline();
   public static final PlaceAnimationModule PLACE_ANIMATION = new PlaceAnimationModule();
   public static final LowFire LOW_FIRE = new LowFire();
   public static final NickHider NICK_HIDER = new NickHider();
   public static final Roles ROLES = new Roles();
   public static final NameTagsModule NAME_TAGS = new NameTagsModule();
   public static final HandMovementModule HAND_MOVEMENT = new HandMovementModule();
   public static final JumpCirclesModule JUMP_CIRCLES = new JumpCirclesModule();
   public static final CapeModule CAPE = new CapeModule();
   public static final WingsModule WINGS = new WingsModule();
   public static final HaloModule HALO = new HaloModule();
   public static final Skins3DModule SKINS_3D = new Skins3DModule();
   public static final TrailModule TRAIL = new TrailModule();
   public static final AuraModule AURA = new AuraModule();
   public static final InterfaceSettings INTERFACE = new InterfaceSettings();
   public static final MotionSettings MOTION = new MotionSettings();
   public static final SoundSettings SOUND = new SoundSettings();
   public static final SnowyMenus SNOWY_MENUS = new SnowyMenus();
   public static final ChristmasHat CHRISTMAS_HAT = new ChristmasHat();

   public static final Freecam FREECAM = new Freecam();

   private ModuleManager() {
   }

   public static List<Module> all() {
      return List.of(SKY, AMBIENCE, MIST, HAZE, WEATHER, AFTERGLOW, RADIANCE, TARGET_ESP, PLAYER_ESP, STORAGE_ESP, BLOCK_ESP, BLOCK_ENTITY_DEBUG, SHOCKWAVE, GLASS, XRAY, BOKEH, CUSTOM_CROSSHAIR, CUTE_WORLD, CYBERSPACE, CHROMA, ZOOM, FREELOOK, TIME, FULLBRIGHT, KNIVES, BLOCK_OUTLINE, PLACE_ANIMATION, LOW_FIRE, NICK_HIDER, ROLES, NAME_TAGS, HAND_MOVEMENT, JUMP_CIRCLES, CAPE, WINGS, HALO, SKINS_3D, TRAIL, AURA, INTERFACE, MOTION, SOUND, SNOWY_MENUS, CHRISTMAS_HAT);
   }

   public static Module byId(String id) {
      for (Module module : all()) {
         if (module.id().equals(id)) {
            return module;
         }
      }

      return null;
   }
}
