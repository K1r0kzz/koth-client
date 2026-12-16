package dev.koth.combatengine.client.modules.internals;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.config.NameRegistry;
import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.AttackKeyEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.handlers.AttackCooldownTracker;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.utils.interaction.EntityInteractions;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.strings.Concat;
import dev.koth.combatengine.client.utils.targeting.EntityPredicates;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import java.util.Optional;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Style;
import net.minecraft.text.TextColor;
import net.minecraft.util.hit.EntityHitResult;

public class Targets extends Module {
   private static final CharSequence SCOREBOARD = CatalogText.literal("Scoreboard");
   private static final CharSequence COLOR = CatalogText.literal("Color");
   public static final CharSequence NAME = CatalogText.literal("Name");
   public static final CharSequence PLAYERS = CatalogText.literal("Players");
   public static final CharSequence HOSTILE = CatalogText.literal("Hostile");
   public static final CharSequence PASSIVE = CatalogText.literal("Passive");
   public static final CharSequence NEUTRAL = CatalogText.literal("Neutral");
   public static final CharSequence ARMOR_STANDS = CatalogText.literal("Armor Stands");
   public static final CharSequence INVISIBLE = CatalogText.literal("Invisible");
   public static final CharSequence NAKED = CatalogText.literal("Naked");
   public static final CharSequence MOVEMENT = CatalogText.literal("Movement");
   public static final CharSequence TAB_LIST = CatalogText.literal("Tab List");
   public static final CharSequence SCALE = CatalogText.literal("Scale");
   public static final CharSequence BLISS = CatalogText.literal("Bliss");
   public static final CharSequence ZETA_MMC = CatalogText.literal("Zeta / MMC");
   private static final CharSequence SHIELD_TICK = CatalogText.literal("Tick");
   private static final CharSequence SHIELD_VANILLA = CatalogText.literal("Vanilla");
   public static MultiChoiceSetting entityTypes;
   public static BooleanSetting ignoreTeams;
   public static MultiChoiceSetting teamChecks;
   public static BooleanSetting ignoreFriends;
   public static BooleanSetting antiBot;
   public static MultiChoiceSetting antiBotChecks;
   public static BooleanSetting keepTarget;
   public static BooleanSetting lastAttacked;
   public static FloatSetting keepTargetRange;
   public static KeybindSetting manualTargetSelect;
   public static KeybindSetting friendBind;
   public static ChoiceSetting shieldDetection;
   public static IntSetting shieldTicks;
   public static BooleanSetting pingCompensation;
   public static LivingEntity currentTarget = null;
   public static boolean shieldBreakActive = false;
   private boolean manualSelectWasPressed;
   private boolean friendBindWasPressed;

   public Targets() {
      this(new ModuleInfo(CatalogText.literal("Targets"), CatalogText.literal("Global target settings for combat modules"), ModuleCategory.INTERNALS));
   }

   public Targets(ModuleInfo info) {
      super(info);
   }

   public static void assignBootstrapSettings(
      Targets Module,
      BooleanSetting preparedAntiBot,
      FloatSetting preparedKeepTargetRange,
      BooleanSetting preparedIgnoreFriends,
      BooleanSetting preparedLastAttacked,
      IntSetting preparedShieldTicks,
      MultiChoiceSetting preparedAntiBotChecks,
      KeybindSetting preparedManualTargetSelect,
      ChoiceSetting preparedShieldDetection,
      BooleanSetting preparedIgnoreTeams,
      MultiChoiceSetting preparedEntityTypes,
      MultiChoiceSetting preparedTeamChecks,
      BooleanSetting preparedKeepTarget,
      KeybindSetting preparedFriendBind,
      BooleanSetting preparedPingCompensation
   ) {
      antiBot = preparedAntiBot;
      keepTargetRange = preparedKeepTargetRange;
      ignoreFriends = preparedIgnoreFriends;
      lastAttacked = preparedLastAttacked;
      shieldTicks = preparedShieldTicks;
      antiBotChecks = preparedAntiBotChecks;
      manualTargetSelect = preparedManualTargetSelect;
      shieldDetection = preparedShieldDetection;
      ignoreTeams = preparedIgnoreTeams;
      entityTypes = preparedEntityTypes;
      teamChecks = preparedTeamChecks;
      keepTarget = preparedKeepTarget;
      friendBind = preparedFriendBind;
      pingCompensation = preparedPingCompensation;
   }

   public static void appendBootstrapSettings(Targets Module) {
      CatalogSettings.append(Module, entityTypes);
      CatalogSettings.append(Module, ignoreTeams);
      CatalogSettings.append(Module, teamChecks);
      CatalogSettings.append(Module, ignoreFriends);
      CatalogSettings.append(Module, antiBot);
      CatalogSettings.append(Module, antiBotChecks);
      CatalogSettings.append(Module, keepTarget);
      CatalogSettings.append(Module, lastAttacked);
      CatalogSettings.append(Module, keepTargetRange);
      CatalogSettings.append(Module, manualTargetSelect);
      CatalogSettings.append(Module, friendBind);
      CatalogSettings.append(Module, shieldDetection);
      CatalogSettings.append(Module, shieldTicks);
      CatalogSettings.append(Module, pingCompensation);
   }

   public static CharSequence bootstrapShieldDetectionOption() {
      return SHIELD_TICK;
   }

   public static CharSequence bootstrapShieldDetectionOption2() {
      return SHIELD_VANILLA;
   }

   @Override
   public void postInitialize() {
      antiBotChecks.setVisibilityPredicate(ignored -> antiBot.getValue());
      antiBotChecks.setSelected(CatalogText.literal("Name"), true);
      antiBotChecks.setSelected(CatalogText.literal("Movement"), true);
      antiBotChecks.setSelected(CatalogText.literal("Tab List"), true);
      antiBotChecks.setSelected(CatalogText.literal("Scale"), true);
      antiBotChecks.setSelected(CatalogText.literal("Bliss"), false);
      antiBotChecks.setSelected(ZETA_MMC, false);
      teamChecks.setVisibilityPredicate(ignored -> ignoreTeams.getValue());
      teamChecks.setSelected(CatalogText.literal("Color"), true);
      teamChecks.setSelected(CatalogText.literal("Name"), false);
      teamChecks.setSelected(CatalogText.literal("Scoreboard"), true);
      lastAttacked.setVisibilityPredicate(ignored -> keepTarget.getValue());
      shieldTicks.setVisibilityPredicate(ignored -> !usesVanillaShieldDetection());
      pingCompensation.setVisibilityPredicate(ignored -> !usesVanillaShieldDetection());
      keepTarget.onChange(Targets::onKeepTargetChanged);
      EventBus.register(this);
      entityTypes.tooltip(CatalogText.literal("Entity Types"));
      ignoreTeams.tooltip(CatalogText.literal("Teams"));
      teamChecks.tooltip(CatalogText.literal("Teams"));
      ignoreFriends.tooltip(CatalogText.literal("Friends"));
      antiBot.tooltip(CatalogText.literal("AntiBot"));
      antiBotChecks.tooltip(CatalogText.literal("AntiBot"));
      keepTarget.tooltip(CatalogText.literal("Keep Target"));
      lastAttacked.tooltip(CatalogText.literal("Keep Target"));
      keepTargetRange.tooltip(CatalogText.literal("Keep Target"));
      manualTargetSelect.tooltip(CatalogText.literal("Keep Target"));
      friendBind.tooltip(CatalogText.literal("Friends"));
      shieldDetection.tooltip(CatalogText.literal("Shield"));
      shieldTicks.tooltip(CatalogText.literal("Shield"));
      pingCompensation.tooltip(CatalogText.literal("Shield"));
   }

   @Override
   public void toggle() {
   }

   @Override
   public void setEnabled(boolean requested) {
   }

   @Override
   public boolean isEnabled() {
      return false;
   }

   @Override
   public boolean isKeybindable() {
      return false;
   }

   public static boolean usesVanillaShieldDetection() {
      return shieldDetection.isSelected(SHIELD_VANILLA);
   }

   private static void onKeepTargetChanged() {
      if (!keepTarget.getValue()) {
         TargetSelection.clearTargets();
      }
   }

   @Subscribe
   public void onFriendBind(ClientTickEvent event) {
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         boolean pressed = friendBind.getKey().isPressed();
         boolean justPressed = pressed && !this.friendBindWasPressed;
         this.friendBindWasPressed = pressed;
         if (justPressed && KothCombatClient.friendManager != null) {
            if (EntityInteractions.getManualSelectTarget() instanceof PlayerEntity player) {
               String name = player.getName().getString();
               if (KothCombatClient.friendManager.remove(name)) {
                  NameRegistry.postNotification(this, Concat.strings("Removed ", name, " from friends"));
               } else {
                  KothCombatClient.friendManager.add(name);
                  NameRegistry.postNotification(this, Concat.strings("Added ", name, " to friends"));
               }
            }
         }
      }
   }

   @Subscribe(
      priority = EventPriority.HIGH
   )
   public void onManualTargetSelect(AttackKeyEvent event) {
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() == null) {
         if (!manualTargetSelect.getKey().isPressed()) {
            this.manualSelectWasPressed = false;
         } else if (!this.manualSelectWasPressed) {
            this.manualSelectWasPressed = true;
            if (keepTarget.getValue()) {
               LivingEntity target = EntityInteractions.getManualSelectTarget();
               if (target != null && TargetSelection.isValidTarget(target)) {
                  TargetSelection.selectTarget(target);
               }
            }
         }
      }
   }

   @Subscribe(
      priority = EventPriority.LOWEST
   )
   public void onShieldTarget(AttackKeyEvent event) {
      if (!this.isOutsideWorld() && event.hasClicks()) {
         if (client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof PlayerEntity player) {
            if (EntityPredicates.isBlocking(player)
               && !EntityPredicates.isOutsideBlockingArc(player)
               && !AttackCooldownTracker.hasNonFireHurtWindow(player)
               && TargetSelection.isValidTarget(player)) {
               if (InventoryItems.isAxe(client.player.getMainHandStack())) {
                  currentTarget = player;
               }
            }
         }
      }
   }

   public boolean isSameTeam(Entity entity) {
      if (entity instanceof PlayerEntity player && client.player != null && client.world != null) {
         if (teamChecks.isSelected(SCOREBOARD)) {
            Team other = client.world.getScoreboard().getTeam(player.getNameForScoreboard());
            Team local = client.world.getScoreboard().getTeam(client.player.getNameForScoreboard());
            if (other != null && other == local) {
               return true;
            }
         }

         if (teamChecks.isSelected(COLOR)) {
            TextColor other = getNameColor(player);
            TextColor local = getNameColor(client.player);
            if (other != null && other.equals(local)) {
               return true;
            }
         }

         if (teamChecks.isSelected(NAME)) {
            String other = bracketedNameTag(player.getDisplayName().getString());
            String local = bracketedNameTag(client.player.getDisplayName().getString());
            if (other != null && other.equals(local)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static TextColor getNameColor(PlayerEntity player) {
      String name = player.getNameForScoreboard();
      return (TextColor)player.getDisplayName()
         .visit((style, segment) -> style.getColor() != null && segment.contains(name) ? Optional.of(style.getColor()) : Optional.empty(), Style.EMPTY)
         .orElse(null);
   }

   private static String bracketedNameTag(String text) {
      int start = text.indexOf(91);
      if (start == -1) {
         return null;
      } else {
         int end = text.indexOf(93, start);
         return end == -1 ? null : text.substring(start, end + 1);
      }
   }
}
