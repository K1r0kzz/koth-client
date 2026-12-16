package dev.koth.combatengine.client.hud;

import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.config.AssignmentHistory;
import dev.koth.combatengine.client.config.BindSnapshot;
import dev.koth.combatengine.client.config.NameRegistry;
import dev.koth.combatengine.client.config.SnapshotEntry;
import dev.koth.combatengine.client.config.Snapshots;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.render.HudRenderEvent;
import dev.koth.combatengine.client.gfx.ImageDecoder;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.svg.SvgTextureCache;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gui.animations.AnimationRegistry;
import dev.koth.combatengine.client.gui.animations.SpringSpec;
import dev.koth.combatengine.client.gui.animations.TransitionSpec;
import dev.koth.combatengine.client.gui.notification.NotificationEntry;
import dev.koth.combatengine.client.gui.notification.NotificationMessage;
import dev.koth.combatengine.client.gui.notification.NotificationTiming;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleManager;
import dev.koth.combatengine.client.modules.hud.HudElement;
import dev.koth.combatengine.client.modules.impl.render.Keybinds;
import dev.koth.combatengine.client.modules.impl.render.Notifications;
import dev.koth.combatengine.client.render.bridge.GlTextureBridge;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.ui.UiId;
import dev.koth.combatengine.client.ui.UiSize;
import dev.koth.combatengine.client.utils.strings.Concat;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;

public final class HudRenderer {
   public static final HudRenderer INSTANCE = new HudRenderer();
   private static final SpringSpec ROW_SPRING = new SpringSpec(5.6F, 0.82F);
   private static final SpringSpec ENTRY_SPRING = new SpringSpec(4.8F, 0.86F);
   private static final SpringSpec TEXT_SPRING = new SpringSpec(16.0F, 0.88F);
   private static final SpringSpec SIZE_SPRING = new SpringSpec(11.5F, 0.92F);
   private static final TransitionSpec TARGET_TEXT_TRANSITION = TransitionSpec.DURATION_260_MS;
   private static final TransitionSpec HOTBAR_TRANSITION = TransitionSpec.DURATION_140_MS;
   private static final UiId TARGET_ID = UiId.ROOT.child("hud/overlay/target");
   public static final String[] HOTBAR_SLOT_LABELS = new String[]{"1", "2", "3", "4", "5", "6", "7", "8", "9"};
   private static final UiId HOTBAR_SELECTION_ID = UiId.ROOT.child("hud/overlay/hotbar/selection");
   private static final EquipmentSlot[] ARMOR_ORDER = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   public static final int PANEL_COLOR = -871428079;
   public static final int WHITE = -1;
   public static final int SECONDARY_TEXT_COLOR = -1711276033;
   public static final int MUTED_TEXT_COLOR = -1929379841;
   public static final int BORDER_COLOR = 1090519039;
   public static final int SHADOW_COLOR = Integer.MIN_VALUE;
   private RenderDevice renderDevice;
   private SvgTextureCache svgTextures;
   private TextureView targetHead;
   private long frameStartNanos = System.nanoTime();
   private long animationStartNanos = this.frameStartNanos;
   private long entryGeneration;
   private long secondaryEntryGeneration;
   private boolean animationsEnabled = true;
   private float notificationDurationSeconds = 1.5F;
   private List<KeybindRow> moduleRows = List.of();
   private List<KeybindRow> keybindRows = List.of();
   private Set<String> activeKeybindIds = Set.of();
   private boolean keybindHudEnabled;
   private final ArrayDeque<NotificationEntry> pendingNotifications = new ArrayDeque<>();
   private final List<NotificationEntry> visibleNotifications = new ArrayList<>();
   private final List<String> arrayRowOrder = new ArrayList<>();
   private final AnimationRegistry animations = new AnimationRegistry();
   private long lastPreparedFrame = -1L;
   private long previousFrameNanos = System.nanoTime();
   private long lastNotificationSequence;
   private long lastNotificationFrameNanos;
   private int framesPerSecond;
   private float frameTimeMillis;
   private String usernameFallback = "Player";
   private String targetName = "No target";
   private float targetHealth;
   private float targetMaximumHealth = 20.0F;
   private String coordinateX = "—";
   private String coordinateY = "—";
   private String coordinateZ = "—";
   private final EnumMap<HudElementType, UiSize> elementSizes = new EnumMap<>(HudElementType.class);
   private final ItemStack[] hotbar = new ItemStack[9];
   private final ItemStack[] armor = new ItemStack[4];
   private ItemStack offhand = ItemStack.EMPTY;
   private int selectedHotbarSlot;
   private float attackCooldown = 1.0F;
   private PlayerEntity inventoryPlayer;
   private float selectedSlotAnimation;
   private boolean hotbarReplacement;
   private LivingEntity target;
   private LivingEntity previousTarget;
   private long targetChangedAtNanos;
   private final ItemStack[] targetArmor = new ItemStack[4];
   private ItemStack targetMainHand = ItemStack.EMPTY;
   private final Map<GpuTextureView, TextureView> importedTextures = new HashMap<>();

   private HudRenderer() {
      this.clearInventory();

      for (HudElementType element : HudElementType.values()) {
         this.elementSizes.put(element, new UiSize(element.defaultWidth(), element.defaultHeight()));
      }
   }

   public void prepareHudFrame(UiRenderer renderer) {
      if (this.svgTextures != null && this.lastPreparedFrame != KothCombatClient.frameNumber) {
         this.lastPreparedFrame = KothCombatClient.frameNumber;
         long now = System.nanoTime();
         float deltaSeconds = Math.min(0.05F, Math.max(0.0F, (float)(now - this.previousFrameNanos) / 1.0E9F));
         this.previousFrameNanos = now;
         this.frameTimeMillis = this.frameTimeMillis + (deltaSeconds * 1000.0F - this.frameTimeMillis) * 0.1F;
         this.animations.beginFrame(now / 1.0E9, deltaSeconds);
         this.updatePlayerState();
         List<BindSnapshot> snapshots = NameRegistry.capture();
         this.moduleRows = buildModuleRows(snapshots);
         this.keybindRows = buildKeybindRows(snapshots);
         this.keybindHudEnabled = isFeatureEnabled(Keybinds.class);
         Set<String> ids = new HashSet<>();

         for (KeybindRow row : this.keybindRows) {
            ids.add(row.id());
         }

         this.activeKeybindIds = Set.copyOf(ids);
         if (isFeatureEnabled(Notifications.class)) {
            this.updateNotifications();
         } else {
            this.lastNotificationSequence = NameRegistry.latestChangeSequence();
            NameRegistry.acknowledgeChanges(this.lastNotificationSequence);
            this.pendingNotifications.clear();
            this.visibleNotifications.clear();
            this.lastNotificationFrameNanos = 0L;
         }

         HudElementLayout layout = new HudElementLayout(this, renderer, null, this.getCanvasScale(), 1.0F);

         for (Module Module : ModuleManager.allFeatures()) {
            if (Module instanceof HudElement element) {
               this.elementSizes.put(element.getElementType(), element.measure(layout));
            }
         }

         if (MinecraftRenderState.getScreen() == null && !MinecraftRenderState.isHudHidden()) {
            this.animations.prune(600L);
         }
      }
   }

   @Subscribe
   public void onHudRender(HudRenderEvent event) {
      if (!KothCombatClient.eventsDisabled && MinecraftClient.getInstance().player != null && this.isInitialized()) {
         this.prepareHudFrame(event.getRenderer());
         if (MinecraftRenderState.getScreen() == null && !MinecraftRenderState.isHudHidden()) {
            for (Module Module : ModuleManager.allFeatures()) {
               if (Module instanceof HudElement element && element.isEnabled()) {
                  element.render(this.createLayout(event.getRenderer(), event.getTexture(), element.getScale(), element.getOpacity()));
               }
            }
         }
      }
   }

   public void initialize(RenderDevice device) {
      if (this.renderDevice != device || this.svgTextures == null) {
         this.releaseRendererResources();
         this.renderDevice = device;
         this.svgTextures = new SvgTextureCache(device, KothCombatClient.LOGGER);
         this.targetHead = ImageDecoder.loadTexture(device, "gui/client/hud/target-head.png");
         this.preloadIcons();
      }
   }

   public void releaseRendererResources() {
      if (this.svgTextures != null) {
         this.svgTextures.close();
         this.svgTextures = null;
      }

      this.releaseTexture(this.targetHead);
      this.targetHead = null;
      this.renderDevice = null;
   }

   private void releaseTexture(TextureView texture) {
      if (this.renderDevice != null && texture != null) {
         this.renderDevice.release(texture.texture);
      }
   }

   private void preloadIcons() {
      float rasterScale = Math.max(0.01F, 2.0F);

      for (HudIcon icon : HudIcon.values()) {
         float size = icon == HudIcon.LOGO ? 20.0F : 16.0F;
         this.svgTextures.getOrSchedule(icon.path, Math.max(1, (int)Math.ceil(size * rasterScale)), Math.max(1, (int)Math.ceil(size * rasterScale)), icon.mode);
      }
   }

   public boolean isInitialized() {
      return this.svgTextures != null;
   }

   SvgTextureCache svgTextures() {
      return this.svgTextures;
   }

   PlayerEntity inventoryPlayer() {
      return this.inventoryPlayer;
   }

   boolean replacesVanillaHotbar() {
      return this.hotbarReplacement;
   }

   public boolean animationsEnabled() {
      return this.animationsEnabled;
   }

   public HudElementLayout createLayout(UiRenderer renderer, TextureView backdrop, float scale, float opacity) {
      return new HudElementLayout(this, renderer, backdrop, this.getCanvasScale() * scale, opacity);
   }

   public float getCanvasScale() {
      int width = (int)Math.ceil(MinecraftClient.getInstance().getWindow().getFramebufferWidth() / 2.0);
      int height = (int)Math.ceil(MinecraftClient.getInstance().getWindow().getFramebufferHeight() / 2.0);
      return Math.min(width / 1920.0F, height / 1080.0F);
   }

   private static boolean isFeatureEnabled(Class<?> type) {
      return ModuleManager.find(type).map(Module::isEnabled).orElse(false);
   }

   private static List<KeybindRow> buildModuleRows(List<BindSnapshot> snapshots) {
      List<KeybindRow> result = new ArrayList<>();
      dev.koth.combatengine.client.modules.impl.render.ArrayList display = ModuleManager.find(dev.koth.combatengine.client.modules.impl.render.ArrayList.class)
         .map(dev.koth.combatengine.client.modules.impl.render.ArrayList.class::cast)
         .orElse(null);

      for (BindSnapshot snapshot : snapshots) {
         if (snapshot.enabled() && (display == null || display.isFeatureVisible(snapshot.Module()))) {
            String key = snapshot.binding() == InputKey.NONE ? "" : snapshot.binding().displayLabel();
            CharSequence label = display == null ? snapshot.label() : display.normalizeLabel(snapshot.Module(), snapshot.label());
            CharSequence suffix = (CharSequence)(display == null ? "" : display.getFeatureSuffix(snapshot.Module()));
            result.add(new KeybindRow("live/" + snapshot.id(), label, suffix, key, iconForCategory(snapshot.Module().getCategory()), true));
         }
      }

      return List.copyOf(result);
   }

   private static List<KeybindRow> buildKeybindRows(List<BindSnapshot> snapshots) {
      List<KeybindRow> result = new ArrayList<>();

      for (SnapshotEntry entry : Snapshots.keybindRows(snapshots)) {
         result.add(new KeybindRow("live/" + entry.id(), entry.name(), "", entry.keyLabel(), iconForCategory(entry.moduleCategory()), entry.enabled()));
      }

      return List.copyOf(result);
   }

   private static HudIcon iconForCategory(ModuleCategory moduleCategory) {
      return switch (moduleCategory) {
         case COMBAT -> HudIcon.DANGER;
         case MOVEMENT -> HudIcon.FLASH;
         case RENDER -> HudIcon.SCAN;
         case WORLD -> HudIcon.PLANET;
         case UTILITY -> HudIcon.SHIELD_TICK;
         case INTERNALS -> HudIcon.GLOBAL;
      };
   }

   public UiSize getElementSize(HudElementType type) {
      return this.elementSizes.get(type);
   }

   public UiSize measureElement(HudElementLayout layout, HudElementType type) {
      return switch (type) {
         case ARRAY_LIST -> this.measureArrayList();
         case NOTIFICATIONS -> new UiSize(this.measureNotificationsWidth(layout), HudElementType.NOTIFICATIONS.defaultHeight());
         default -> new UiSize(type.defaultWidth(), type.defaultHeight());
      };
   }

   private UiSize measureArrayList() {
      int count = 0;

      for (KeybindRow row : this.moduleRows) {
         if (row.enabled() || this.arrayRowOrder.contains(row.id())) {
            count++;
         }
      }

      HudElementType type = HudElementType.ARRAY_LIST;
      return count == 0 ? new UiSize(type.defaultWidth(), type.defaultHeight()) : new UiSize(type.defaultWidth(), 35.0F + (count - 1) * 39.5F);
   }

   private float measureNotificationsWidth(HudElementLayout layout) {
      float width = HudElementType.NOTIFICATIONS.defaultWidth();

      for (NotificationEntry entry : this.visibleNotifications) {
         width = Math.max(width, this.notificationWidth(layout, entry.message.text()));
      }

      for (NotificationEntry entry : this.pendingNotifications) {
         width = Math.max(width, this.notificationWidth(layout, entry.message.text()));
      }

      return roundWidth(width);
   }

   private float notificationWidth(HudElementLayout layout, CharSequence text) {
      float width = layout.textWidth(FontAsset.INTER_SEMI_BOLD, text, 13.0F);
      return roundWidth(45.0F + width + 14.0F);
   }

   private float measureKeybindsWidth(HudElementLayout layout, List<KeybindRow> rows) {
      float width = HudElementType.KEYBINDS.defaultWidth();

      for (KeybindRow row : rows) {
         width = Math.max(
            width, keybindRowWidth(layout.textWidth(FontAsset.INTER, row.name(), 12.5F), layout.textWidth(FontAsset.INTER, "[" + row.binding() + "]", 12.0F))
         );
      }

      return width;
   }

   public static float keybindRowWidth(float nameWidth, float bindingWidth) {
      return roundWidth(
         Math.max((float)HudElementType.KEYBINDS.defaultWidth(), 38.0F + Math.max(0.0F, nameWidth) + 12.0F + Math.max(0.0F, bindingWidth) + 16.0F)
      );
   }

   public void setNotificationDuration(float seconds) {
      this.notificationDurationSeconds = Math.max(0.25F, seconds);
   }

   public void updateHotbarReplacement(boolean enabled) {
      this.hotbarReplacement = enabled;
   }

   public String getCoordinateXText() {
      return this.coordinateX;
   }

   public String getCoordinateYText() {
      return this.coordinateY;
   }

   public String getCoordinateZText() {
      return this.coordinateZ;
   }

   public int getFramesPerSecond() {
      return this.framesPerSecond;
   }

   public float getFrameTimeMillis() {
      return this.frameTimeMillis;
   }

   public String getUsernameFallback() {
      return this.usernameFallback;
   }

   public String getTargetName() {
      return this.targetName;
   }

   public float getTargetHealth() {
      return this.targetHealth;
   }

   public float getTargetMaximumHealth() {
      return this.targetMaximumHealth;
   }

   public TextureView getFallbackTargetPortrait() {
      return this.targetHead;
   }

   public ItemStack getHotbarStack(int slot) {
      return this.hotbar[slot];
   }

   public ItemStack getEquippedArmor(int slot) {
      return this.armor[slot];
   }

   public ItemStack getOffhandStack() {
      return this.offhand;
   }

   public int getSelectedHotbarSlot() {
      return this.selectedHotbarSlot;
   }

   public float getHotbarIndicatorProgress() {
      return this.attackCooldown;
   }

   public List<KeybindRow> getArrayListRows() {
      return this.moduleRows;
   }

   public List<KeybindRow> getKeybindRows() {
      return this.keybindRows;
   }

   public float getHotbarIndicatorX(float left) {
      float destination = left + 6.0F + 39.0F * slotIndex(this.selectedHotbarSlot, 9) + 5.0F;
      if (!this.animationsEnabled) {
         this.animations.snap(HOTBAR_SELECTION_ID, "trail-x", destination);
         return this.animations.snap(HOTBAR_SELECTION_ID, "head-x", destination);
      } else {
         return this.animations.spring(HOTBAR_SELECTION_ID, "head-x", destination, destination, TEXT_SPRING);
      }
   }

   public float getHotbarIndicatorTargetX(float left) {
      float destination = left + 6.0F + 39.0F * slotIndex(this.selectedHotbarSlot, 9) + 5.0F;
      return !this.animationsEnabled
         ? this.animations.snap(HOTBAR_SELECTION_ID, "trail-x", destination)
         : this.animations.spring(HOTBAR_SELECTION_ID, "trail-x", destination, destination, SIZE_SPRING);
   }

   private static int slotIndex(int slot, int count) {
      return Math.max(0, Math.min(Math.max(0, count - 1), slot));
   }

   public List<String> orderArrayListRows(HudElementLayout layout) {
      List<String> allIds = new ArrayList<>(this.moduleRows.size());
      List<String> enabledIds = new ArrayList<>(this.moduleRows.size());
      Map<String, Float> widths = new HashMap<>();

      for (KeybindRow row : this.moduleRows) {
         allIds.add(row.id());
         if (row.enabled()) {
            enabledIds.add(row.id());
         }

         widths.put(row.id(), this.measureArrayListRow(layout, row));
      }

      List<String> sorted = sortArrayRows(this.arrayRowOrder, allIds, enabledIds, widths);
      this.arrayRowOrder.clear();
      this.arrayRowOrder.addAll(sorted);
      return List.copyOf(this.arrayRowOrder);
   }

   static List<String> sortArrayRows(List<String> previous, List<String> current, List<String> enabled, Map<String, Float> widths) {
      List<String> result = new ArrayList<>();

      for (String id : previous) {
         if (current.contains(id) && !result.contains(id)) {
            result.add(id);
         }
      }

      for (String idx : enabled) {
         if (current.contains(idx) && !result.contains(idx)) {
            result.add(idx);
         }
      }

      result.sort((first, second) -> Float.compare(widths.getOrDefault(second, 0.0F), widths.getOrDefault(first, 0.0F)));
      return List.copyOf(result);
   }

   public void removeCompletedArrayRows(List<String> ids) {
      this.arrayRowOrder.removeAll(ids);
   }

   public String formatArrayRowBinding(KeybindRow row) {
      String binding = row.binding();
      if (binding != null && !binding.isEmpty()) {
         return this.keybindHudEnabled && this.activeKeybindIds.contains(row.id()) ? "" : binding;
      } else {
         return "";
      }
   }

   public float measureArrayListRow(HudElementLayout layout, KeybindRow row) {
      return this.measureArrayListRow(layout, row, this.formatArrayRowBinding(row));
   }

   private float measureArrayListRow(HudElementLayout layout, KeybindRow row, String binding) {
      float nameWidth = layout.textWidth(FontAsset.INTER_SEMI_BOLD, row.name(), 13.0F);
      if (!row.detail().isEmpty()) {
         nameWidth += 5.0F + layout.textWidth(FontAsset.INTER_SEMI_BOLD, row.detail(), 13.0F);
      }

      float bindingWidth = binding.isEmpty() ? 0.0F : layout.textWidth(FontAsset.INTER, "[" + binding + "]", 12.0F);
      float width = 36.0F + nameWidth + 14.0F;
      if (!binding.isEmpty()) {
         width += 17.0F + bindingWidth;
      }

      return roundWidth(width);
   }

   public float arrayRowY(UiId identity, float y) {
      return this.animationsEnabled ? this.animations.spring(identity, "y", y, y, ENTRY_SPRING) : this.animations.snap(identity, "y", y);
   }

   public float arrayRowOpacity(UiId identity, boolean enabled) {
      return this.rowVisibility(this.animations, identity, enabled);
   }

   private float rowVisibility(AnimationRegistry registry, UiId identity, boolean enabled) {
      float targetValue = enabled ? 1.0F : 0.0F;
      return !this.animationsEnabled
         ? registry.snap(identity, "visibility", targetValue)
         : registry.tween(identity, "visibility", 0.0F, targetValue, TransitionSpec.easeOut(0.22F));
   }

   public float arrayRowHorizontalOffset(UiId identity, boolean enabled, boolean rightAligned) {
      return !this.animationsEnabled
         ? this.animations.snap(identity, "slide-x", 0.0F)
         : this.animations
            .spring(identity, "slide-x", rowHorizontalOffset(false, false, rightAligned), rowHorizontalOffset(enabled, false, rightAligned), ROW_SPRING);
   }

   static float rowHorizontalOffset(boolean enabled, boolean stationary, boolean rightAligned) {
      if (!enabled && !stationary) {
         return rightAligned ? 32.0F : -32.0F;
      } else {
         return 0.0F;
      }
   }

   public float entryProgress(String identity, long delayMillis, boolean secondaryClock) {
      return this.entryProgress(this.animations, identity, delayMillis, secondaryClock, true);
   }

   private float entryProgress(AnimationRegistry registry, String identity, long delayMillis, boolean secondaryClock, boolean visible) {
      if (!this.animationsEnabled) {
         return visible ? 1.0F : 0.0F;
      } else {
         long startedAt = secondaryClock ? this.animationStartNanos : this.frameStartNanos;
         long elapsedMillis = Math.max(0L, (System.nanoTime() - startedAt) / 1000000L);
         float targetValue = visible && elapsedMillis >= delayMillis ? 1.0F : 0.0F;
         long generation = secondaryClock ? this.secondaryEntryGeneration : this.entryGeneration;
         UiId key = UiId.ROOT.child("hud/overlay/" + generation + "/" + identity);
         return registry.tween(key, "presence", 0.0F, targetValue, TransitionSpec.easeOut(0.22F));
      }
   }

   public static float roundWidth(float width) {
      return (float)Math.ceil(Math.max(0.0F, width) / 5.0F) * 5.0F;
   }

   public static float clampFraction(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }

   public static int multiplyAlpha(int color, float opacity) {
      int alpha = Math.round((color >>> 24 & 0xFF) * clampFraction(opacity));
      return color & 16777215 | alpha << 24;
   }

   public static String formatTargetHealth(float health) {
      float value = Float.isFinite(health) ? Math.max(0.0F, health) : 0.0F;
      return Math.round(value) + "hp";
   }

   public float pulse(float periodSeconds) {
      if (!this.animationsEnabled) {
         return 0.5F;
      } else {
         double elapsed = (System.nanoTime() - this.frameStartNanos) / 1.0E9;
         return (float)(0.5 + 0.5 * Math.sin(elapsed * Math.PI * 2.0 / Math.max(0.2, (double)periodSeconds)));
      }
   }

   public void drawPanel(HudElementLayout layout, float x, float y, float width, float height, float radius, float opacity, float shadowBlur) {
      layout.drawGlow(x, y + 6.0F, width, height, radius, Math.min(shadowBlur, 8.0F), Integer.MIN_VALUE, opacity);
      layout.drawBackdropRoundedRect(x, y, width, height, radius, -871428079, opacity);
   }

   private void drawNotificationBackground(HudElementLayout layout, float x, float y, float width, float height, float opacity, float shadowOffset) {
      layout.drawGlow(x, y + shadowOffset, width, height, 10.0F, 8.0F, Integer.MIN_VALUE, opacity);
      layout.drawBackdropRoundedRect(x, y, width, height, 10.0F, -871428079, opacity);
   }

   static String formatGroupedInteger(int value) {
      String digits = Long.toString(Math.abs((long)value));
      StringBuilder result = new StringBuilder(digits.length() + digits.length() / 3);
      int first = digits.length() % 3;
      if (first == 0) {
         first = 3;
      }

      result.append(digits, 0, first);

      for (int index = first; index < digits.length(); index += 3) {
         result.append('.').append(digits, index, index + 3);
      }

      return value < 0 ? "-" + result : result.toString();
   }

   static String formatSeconds(float seconds) {
      float value = Float.isFinite(seconds) ? Math.max(0.0F, seconds) : 0.0F;
      float tenths = Math.round(value * 10.0F) / 10.0F;
      int integer = Math.round(tenths);
      return Math.abs(tenths - integer) < 0.001F ? integer + "s" : String.format(Locale.ROOT, "%.1fs", tenths);
   }

   public static float hotbarSlotLeft(float left, int slot) {
      return left + 6.0F + 39.0F * slotIndex(slot, 9);
   }

   public static float hotbarItemX(float left, int slot) {
      return hotbarSlotLeft(left, slot) + 10.5F;
   }

   public static float hotbarCountRight(float left, int slot) {
      return left + 26.0F + 39.0F * slotIndex(slot, 9);
   }

   public static float armorSlotLeft(float left, int slot) {
      return left + 8.0F + 39.0F * slotIndex(slot, 4);
   }

   public static float armorSeparatorX(float left, int separator) {
      return left + 43.0F + 39.0F * slotIndex(separator, 3);
   }

   public static float armorItemX(float left, int slot) {
      return armorSlotLeft(left, slot) + 8.0F;
   }

   public static float targetEquipmentX(int slot) {
      return 932.0F + 18.0F * slotIndex(slot, 5);
   }

   private void captureInventory(PlayerEntity player) {
      this.inventoryPlayer = player;
      if (player == null) {
         this.clearInventory();
      } else {
         for (int slot = 0; slot < 9; slot++) {
            this.hotbar[slot] = player.getInventory().getStack(slot);
         }

         this.selectedHotbarSlot = Math.max(0, Math.min(8, dev.koth.module.combat.HitCrystalBind.shownSlot(player.getInventory().getSelectedSlot())));

         for (int slot = 0; slot < 4; slot++) {
            this.armor[slot] = player.getEquippedStack(ARMOR_ORDER[slot]);
         }

         this.offhand = player.getOffHandStack();
      }
   }

   private void updatePlayerState() {
      MinecraftClient client = MinecraftClient.getInstance();
      this.framesPerSecond = Math.max(0, client.getCurrentFps());
      String username = client.getSession().getUsername();
      this.usernameFallback = username != null && !username.isBlank() ? username : "Player";
      PlayerEntity player = client.player != null && !client.player.isSpectator() && client.getCameraEntity() instanceof PlayerEntity cameraPlayer
         ? cameraPlayer
         : null;
      this.captureInventory(player);
      this.attackCooldown = player != null && client.options.getAttackIndicator().getValue() == AttackIndicator.HOTBAR
         ? clampFraction(player.getAttackCooldownProgress(0.0F))
         : 1.0F;
      this.updateTargetState(client);
      if (client.world != null && client.player != null) {
         BlockPos position = client.player.getBlockPos();
         this.coordinateX = formatGroupedInteger(position.getX());
         this.coordinateY = formatGroupedInteger(position.getY());
         this.coordinateZ = formatGroupedInteger(position.getZ());
      } else {
         this.coordinateX = this.coordinateY = this.coordinateZ = "—";
      }
   }

   private void updateTargetState(MinecraftClient client) {
      long now = System.nanoTime();
      LivingEntity recent = TargetSelection.recentlyAttacked(20);
      if (recent != null && recent != client.player) {
         this.target = recent;
         this.targetChangedAtNanos = now;
      } else if (client.targetedEntity instanceof PlayerEntity hovered && hovered != client.player && TargetSelection.isValidTarget(hovered)) {
         this.target = hovered;
         this.targetChangedAtNanos = now;
      }

      boolean retained = this.target != null
         && this.target.isAlive()
         && this.target.getEntityWorld() == client.world
         && now - this.targetChangedAtNanos <= 2000000000L;
      if (!retained) {
         this.target = null;
         if (this.getTargetVisibility() <= 0.0F) {
            this.clearTargetData();
         }
      } else {
         if (this.target != this.previousTarget) {
            this.animations.snap(TARGET_ID, "text", 0.0F);
            this.previousTarget = this.target;
         }

         String name = this.target.getName().getString();
         this.targetName = name != null && !name.isBlank() ? name : "Player";
         this.targetHealth = Math.max(0.0F, this.target.getHealth());
         this.targetMaximumHealth = Math.max(1.0F, this.target.getMaxHealth());

         for (int slot = 0; slot < 4; slot++) {
            this.targetArmor[slot] = this.target.getEquippedStack(ARMOR_ORDER[slot]);
         }

         this.targetMainHand = this.target.getMainHandStack();
      }
   }

   private void clearTargetData() {
      this.previousTarget = null;
      this.targetName = "No target";
      this.targetHealth = 0.0F;
      this.targetMaximumHealth = 20.0F;
      Arrays.fill(this.targetArmor, ItemStack.EMPTY);
      this.targetMainHand = ItemStack.EMPTY;
   }

   public ItemStack getTargetArmor(int slot) {
      ItemStack stack = this.targetArmor[slot];
      return stack == null ? ItemStack.EMPTY : stack;
   }

   public ItemStack getTargetMainHand() {
      return this.targetMainHand;
   }

   public LivingEntity getTarget() {
      return this.target;
   }

   public TextureView getTargetSkin() {
      if (this.previousTarget instanceof PlayerEntity player) {
         GpuTextureView skin = MinecraftRenderState.playerSkin(player);
         return skin == null ? null : this.importedTextures.computeIfAbsent(skin, view -> GlTextureBridge.importColor(this.renderDevice, view));
      } else {
         return null;
      }
   }

   public float getTargetVisibility() {
      float present = this.target == null ? 0.0F : 1.0F;
      return !this.animationsEnabled
         ? this.animations.snap(TARGET_ID, "presence", present)
         : this.animations.tween(TARGET_ID, "presence", 0.0F, present, TransitionSpec.DURATION_220_MS);
   }

   public float getTargetTextOpacity() {
      boolean present = this.target != null;
      float targetValue = present ? 1.0F : 0.0F;
      return !this.animationsEnabled
         ? this.animations.snap(TARGET_ID, "text", targetValue)
         : this.animations.tween(TARGET_ID, "text", 0.0F, targetValue, present ? TARGET_TEXT_TRANSITION : TransitionSpec.DURATION_140_MS);
   }

   public List<StatusEffectRow> getEffectRows() {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      if (player == null) {
         return List.of();
      } else {
         List<StatusEffectRow> result = new ArrayList<>();

         for (StatusEffectInstance effect : player.getStatusEffects()) {
            String name = ((StatusEffect)effect.getEffectType().value()).getName().getString();
            int amplifier = effect.getAmplifier();
            String suffix = amplifier > 0 ? effectLevel(amplifier + 1) : "";
            int seconds = effect.getDuration() / 20;
            String duration = seconds / 60 + ":" + String.format(Locale.ROOT, "%02d", seconds % 60);
            float remaining = Math.min(1.0F, effect.getDuration() / 1200.0F);
            result.add(new StatusEffectRow(name, suffix, duration, remaining, iconForEffect(effect.getEffectType())));
         }

         return result;
      }
   }

   private static String effectLevel(int level) {
      return switch (level) {
         case 2 -> "II";
         case 3 -> "III";
         case 4 -> "IV";
         case 5 -> "V";
         default -> Integer.toString(level);
      };
   }

   private static HudIcon iconForEffect(RegistryEntry<StatusEffect> effect) {
      if (effect.matches(StatusEffects.SPEED) || effect.matches(StatusEffects.HASTE) || effect.matches(StatusEffects.JUMP_BOOST)) {
         return HudIcon.FLASH;
      } else if (effect.matches(StatusEffects.SLOWNESS) || effect.matches(StatusEffects.MINING_FATIGUE)) {
         return HudIcon.FLASH_SLASH;
      } else if (effect.matches(StatusEffects.INVISIBILITY)) {
         return HudIcon.EYE_SLASH;
      } else if (effect.matches(StatusEffects.NIGHT_VISION) || effect.matches(StatusEffects.GLOWING)) {
         return HudIcon.EYE;
      } else if (effect.matches(StatusEffects.REGENERATION) || effect.matches(StatusEffects.HEALTH_BOOST) || effect.matches(StatusEffects.ABSORPTION)) {
         return HudIcon.HEART;
      } else if (effect.matches(StatusEffects.RESISTANCE) || effect.matches(StatusEffects.FIRE_RESISTANCE)) {
         return HudIcon.SHIELD_TICK;
      } else if (effect.matches(StatusEffects.STRENGTH)) {
         return HudIcon.DANGER;
      } else {
         return switch (((StatusEffect)effect.value()).getCategory()) {
            case HARMFUL -> HudIcon.DANGER;
            case BENEFICIAL -> HudIcon.SHIELD_SECURITY;
            case NEUTRAL -> HudIcon.STAR;
            default -> throw new MatchException(null, null);
         };
      }
   }

   private void clearInventory() {
      for (int slot = 0; slot < 9; slot++) {
         this.hotbar[slot] = ItemStack.EMPTY;
      }

      for (int slot = 0; slot < 4; slot++) {
         this.armor[slot] = ItemStack.EMPTY;
      }

      this.offhand = ItemStack.EMPTY;
      this.selectedHotbarSlot = 0;
      this.attackCooldown = 1.0F;
      this.inventoryPlayer = null;
   }

   public void resetTransientState() {
      this.moduleRows = List.of();
      this.keybindRows = List.of();
      this.activeKeybindIds = Set.of();
      this.keybindHudEnabled = false;
      this.pendingNotifications.clear();
      this.visibleNotifications.clear();
      this.arrayRowOrder.clear();
      this.lastNotificationSequence = 0L;
      this.lastNotificationFrameNanos = 0L;
   }

   private void updateNotifications() {
      for (AssignmentHistory change : NameRegistry.changesAfter(this.lastNotificationSequence)) {
         this.lastNotificationSequence = Math.max(this.lastNotificationSequence, change.sequence());
         String state = change.enabled() ? "Enabled!" : "Disabled!";
         CharSequence text = (CharSequence)(change.suffix() != null ? change.suffix() : Concat.sequences(change.label(), " was ", state));
         NotificationMessage message = new NotificationMessage(change.sequence(), text, iconForCategory(change.Module().getCategory()));
         this.pendingNotifications.addLast(new NotificationEntry(message));
      }

      NameRegistry.acknowledgeChanges(this.lastNotificationSequence);
   }

   public void drawNotifications(HudElementLayout layout) {
      long now = System.nanoTime();
      long lifetimeNanos = Math.max(250000000L, Math.round(this.notificationDurationSeconds * 1.0E9));
      long exitNanos = this.animationsEnabled ? Math.round(0.22F * this.animations.durationScale() * 1.0E9) : 0L;
      long exitAtNanos = NotificationTiming.remainingMillis(lifetimeNanos / 1000000L, exitNanos / 1000000L) * 1000000L;
      long elapsed = this.lastNotificationFrameNanos == 0L ? 0L : Math.max(0L, now - this.lastNotificationFrameNanos);
      this.lastNotificationFrameNanos = now;
      Iterator<NotificationEntry> iterator = this.visibleNotifications.iterator();

      while (iterator.hasNext()) {
         NotificationEntry entry = iterator.next();
         entry.visibleNanos = Math.min(lifetimeNanos, entry.visibleNanos + elapsed);
         if (!entry.exiting && entry.visibleNanos >= exitAtNanos) {
            entry.exiting = true;
         }

         float presence = this.notificationPresence(this.animations, entry.message.id(), !entry.exiting);
         if (entry.exiting && presence <= 0.002F) {
            iterator.remove();
         }
      }

      drainNotifications(this.pendingNotifications, this.visibleNotifications);
      markOverflowNotifications(this.visibleNotifications);
      int total = this.visibleNotifications.size();
      int shown = Math.min(5, total);
      float baseline = notificationBaseline();

      for (int index = 0; index < total; index++) {
         NotificationEntry entryx = this.visibleNotifications.get(index);
         NotificationMessage message = entryx.message;
         float presence = this.notificationPresence(this.animations, message.id(), !entryx.exiting);
         if (entryx.dismissWhenVisible && presence >= 0.62F) {
            entryx.dismissWhenVisible = false;
            entryx.exiting = true;
            entryx.forcedExit = true;
            presence = this.notificationPresence(this.animations, message.id(), false);
         }

         if (!(presence <= 0.002F)) {
            int slot = notificationSlot(index, total);
            float textWidth = layout.textWidth(FontAsset.INTER_SEMI_BOLD, message.text(), 13.0F);
            float width = roundWidth(45.0F + textWidth + 14.0F);
            float x = HudElementType.NOTIFICATIONS.defaultX() + (float)Math.floor((layout.getWidth() - width) * 0.5F);
            UiId identity = UiId.ROOT.child("hud/overlay/live-notification/" + message.id());
            float desiredY = notificationRowY(slot, shown) + notificationOverflowOffset(index, total);
            float overlap = (baseline - desiredY) / 30.0F;
            float animatedOverlap = this.animationsEnabled
               ? this.animations.spring(identity, "overlap", overlap, overlap, ENTRY_SPRING)
               : this.animations.snap(identity, "overlap", overlap);
            float enterY = this.notificationEdgeOffset(this.animations, identity, !entryx.exiting, entryx.forcedExit);
            float y = baseline - 30.0F * animatedOverlap + enterY;
            float shadowOffset = notificationShadowOffset(slot, shown);
            float stackOpacity = NotificationTiming.stackOpacity(slot, shown) * notificationOverflowOpacity(index, total);
            float opacity = presence * this.notificationStackOpacity(this.animations, identity, stackOpacity);
            this.drawNotificationBackground(layout, x, y, width, 42.0F, opacity, shadowOffset);
            layout.drawIcon(message.icon(), x + 12.0F, y + 15.0F, 12.0F, 12.0F, -1, opacity);
            layout.drawSeparator(x + 34.0F, y + 16.5F, opacity);
            layout.drawText(FontAsset.INTER_SEMI_BOLD, message.text(), x + 45.0F, y + 13.5F, 13.0F, -1, opacity);
            long visibleMillis = entryx.visibleNanos / 1000000L;
            long lifetimeMillis = Math.max(1L, lifetimeNanos / 1000000L);
            float remainingWidth = NotificationTiming.fadeAfterHold(textWidth, visibleMillis, 0L, lifetimeMillis);
            layout.drawHeaderHighlight(x + 45.0F, y + 36.0F, remainingWidth, 2.0F, 1.0F, opacity);
         }
      }
   }

   private float notificationPresence(AnimationRegistry registry, long messageId, boolean visible) {
      UiId identity = UiId.ROOT.child("hud/overlay/live-notification/" + messageId);
      float targetValue = visible ? 1.0F : 0.0F;
      return !this.animationsEnabled
         ? registry.snap(identity, "presence", targetValue)
         : registry.tween(identity, "presence", 0.0F, targetValue, TransitionSpec.easeOut(0.22F));
   }

   private float notificationEdgeOffset(AnimationRegistry registry, UiId identity, boolean visible, boolean forcedExit) {
      if (!this.animationsEnabled) {
         return registry.snap(identity, "edge-y", 0.0F);
      } else {
         float targetValue = visible ? 0.0F : -3.0F;
         if (forcedExit) {
            targetValue = -3.0F;
         }

         return registry.spring(identity, "edge-y", 14.0F, targetValue, ROW_SPRING);
      }
   }

   private float notificationStackOpacity(AnimationRegistry registry, UiId identity, float opacity) {
      return !this.animationsEnabled
         ? registry.snap(identity, "stack-opacity", opacity)
         : registry.tween(identity, "stack-opacity", opacity, opacity, TransitionSpec.easeOut(0.18F));
   }

   private float notificationStackOpacity(AnimationRegistry registry, UiId identity, int slot, int count) {
      return this.notificationStackOpacity(registry, identity, NotificationTiming.stackOpacity(slot, count));
   }

   private SpringSpec rowSpring() {
      return ROW_SPRING;
   }

   private SpringSpec entrySpring() {
      return ENTRY_SPRING;
   }

   private SpringSpec textSpring() {
      return TEXT_SPRING;
   }

   private SpringSpec sizeSpring() {
      return SIZE_SPRING;
   }

   static void drainNotifications(ArrayDeque<NotificationEntry> pending, List<NotificationEntry> visible) {
      while (!pending.isEmpty()) {
         visible.add(pending.removeFirst());
      }
   }

   private static void markOverflowNotifications(List<NotificationEntry> entries) {
      List<Boolean> leaving = new ArrayList<>(entries.size());

      for (NotificationEntry entry : entries) {
         leaving.add(entry.exiting || entry.dismissWhenVisible);
      }

      for (int index : overflowNotificationIndices(leaving)) {
         entries.get(index).dismissWhenVisible = true;
      }
   }

   static List<Integer> overflowNotificationIndices(List<Boolean> leaving) {
      int active = 0;

      for (boolean value : leaving) {
         if (!value) {
            active++;
         }
      }

      int overflow = Math.max(0, active - 5);
      if (overflow == 0) {
         return List.of();
      } else {
         List<Integer> result = new ArrayList<>(overflow);

         for (int index = 0; index < leaving.size() && result.size() < overflow; index++) {
            if (!leaving.get(index)) {
               result.add(index);
            }
         }

         return List.copyOf(result);
      }
   }

   static int notificationSlot(int index, int count) {
      int size = Math.max(0, count);
      int shown = Math.min(5, size);
      if (shown == 0) {
         return 0;
      } else {
         int overflow = Math.max(0, size - shown);
         return Math.max(0, Math.min(shown - 1, Math.max(0, index) - overflow));
      }
   }

   static float notificationOverflowOffset(int index, int count) {
      int overflow = Math.max(0, Math.max(0, count) - 5);
      return index >= 0 && index < overflow ? -10.0F * (overflow - index) / overflow : 0.0F;
   }

   static float notificationOverflowOpacity(int index, int count) {
      int overflow = Math.max(0, Math.max(0, count) - 5);
      return index >= 0 && index < overflow ? Math.max(0.2F, (float)Math.pow(0.72F, overflow - index)) : 1.0F;
   }

   private static float notificationBaseline() {
      return HudElementType.NOTIFICATIONS.defaultY() + HudElementType.NOTIFICATIONS.defaultHeight() - 42.0F;
   }

   static float notificationRowY(int slot, int count) {
      int size = Math.max(1, count);
      int index = Math.max(0, Math.min(slot, size - 1));
      return notificationBaseline() - (size - 1 - index) * 30.0F;
   }

   static float notificationShadowOffset(int slot, int count) {
      int size = Math.max(1, count);
      int index = Math.max(0, Math.min(slot, size - 1));
      return index == size - 1 ? -11.0F : 6.0F;
   }

   public static float notificationOffset(float height) {
      float extra = Math.max(0.0F, Math.max(0.0F, height) - HudElementType.NOTIFICATIONS.defaultHeight());
      return extra <= 0.0F ? 0.0F : -extra;
   }

   private int visibleNotificationCount() {
      return Math.min(5, this.visibleNotifications.size() + this.pendingNotifications.size());
   }

   static float notificationHeight(int count) {
      return count <= 1
         ? HudElementType.NOTIFICATIONS.defaultHeight()
         : roundWidth(Math.max((float)HudElementType.NOTIFICATIONS.defaultHeight(), 42.0F + (count - 1) * 30.0F));
   }

   static float notificationOverflowPadding(int count) {
      return count > 5 ? 10.0F : 0.0F;
   }

   static float visibleNotificationHeight(float height) {
      return Math.max(0.0F, height + notificationOffset(height));
   }

   static long notificationCycleMillis(int count, long lifetimeMillis) {
      return count <= 0 ? 1L : NotificationTiming.staggerMillis(count - 1, lifetimeMillis) + Math.max(1L, lifetimeMillis) + 300L;
   }

   static long notificationCycle(long elapsedMillis, int count, long lifetimeMillis) {
      return elapsedMillis > 0L && count > 0 ? elapsedMillis / notificationCycleMillis(count, lifetimeMillis) : 0L;
   }

   static float centeredNotificationX(float width) {
      return HudElementType.NOTIFICATIONS.defaultX() + (float)Math.floor((HudElementType.NOTIFICATIONS.defaultWidth() - width) * 0.5F);
   }

   private static float centeredNotificationX(HudElementLayout layout, float width) {
      return HudElementType.NOTIFICATIONS.defaultX() + (float)Math.floor((layout.getWidth() - width) * 0.5F);
   }

   static ItemRenderPlacement itemPlacement(float x, float y, float size, float scale) {
      float physicalScale = Math.max(1.0E-4F, scale);
      float physicalSize = Math.max(0.0F, size) * physicalScale;
      boolean small = physicalSize < 16.0F;
      int integerScale = small ? 0 : Math.max(1, Math.round(physicalSize / 16.0F));
      float snappedSize = small ? nearestSmallItemSize(physicalSize) : 16.0F * integerScale;
      float logicalSize = snappedSize / physicalScale;
      float left = x + (size - logicalSize) * 0.5F;
      float top = y + (size - logicalSize) * 0.5F;
      float snappedX = Math.round(left * physicalScale) / physicalScale;
      float snappedY = Math.round(top * physicalScale) / physicalScale;
      return new ItemRenderPlacement(snappedX, snappedY, logicalSize, integerScale);
   }

   private static float nearestSmallItemSize(float size) {
      float lower = 16.0F;

      while (lower > size && lower > 1.0F) {
         lower *= 0.5F;
      }

      float upper = Math.min(16.0F, lower * 2.0F);
      return size - lower < upper - size ? lower : upper;
   }

   public void collectKeybindIds(Collection<String> result) {
      collectKeybindIds(this.moduleRows, result);
      collectKeybindIds(this.keybindRows, result);
   }

   private static void collectKeybindIds(List<KeybindRow> rows, Collection<String> result) {
      for (KeybindRow row : rows) {
         if (!row.id().isEmpty()) {
            result.add(row.id());
         }
      }
   }
}
