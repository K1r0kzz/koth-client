package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.render.HudRenderEvent;
import dev.koth.combatengine.client.event.render.TextTransformEvent;
import dev.koth.combatengine.client.event.render.WorldRenderEvent;
import dev.koth.combatengine.client.event.world.EntityHitboxEvent;
import dev.koth.combatengine.client.hud.ItemHudLayout;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.internals.Targets;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.render.world.ProjectedBounds;
import dev.koth.combatengine.client.render.world.WorldGeometry;
import dev.koth.combatengine.client.render.world.WorldProjection;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.CustomWidgetSetting;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import dev.koth.combatengine.client.ui.ColorMath;
import dev.koth.combatengine.client.ui.UiBounds;
import dev.koth.combatengine.client.utils.MathRng;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import java.util.ArrayDeque;
import java.util.Queue;
import net.minecraft.client.render.Frustum;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.TextColor;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public class PlayerESP extends Module {
   private static final CharSequence NONE = CatalogText.literal("None");
   private static final CharSequence DYNAMIC = CatalogText.literal("Dynamic");
   private static final CharSequence BOX = CatalogText.literal("Box");
   private static final CharSequence TWO_DIMENSIONAL = CatalogText.literal("2D");
   private static final CharSequence LEFT = CatalogText.literal("Left");
   private static final CharSequence RIGHT = CatalogText.literal("Right");
   private static final CharSequence BOTTOM = CatalogText.literal("Bottom");
   private static final CharSequence STATIC = CatalogText.literal("Static");
   private static MultiChoiceSetting modes;
   private static BooleanSetting fill;
   private static BooleanSetting renderSelf;
   private static ChoiceSetting healthBar;
   private static ChoiceSetting healthColor;
   private static ColorSetting fullHealthColor;
   private static ColorSetting lowHealthColor;
   private static ColorSetting healthBarColor;
   private static BooleanSetting showName;
   private static BooleanSetting showHeldItem;
   private static BooleanSetting tracers;
   private static ColorSetting color;
   private static BooleanSetting teamColor;
   private static CustomWidgetSetting playerEspWidget = new CustomWidgetSetting(CatalogText.literal("Preview"), 320.0F, PlayerESP::renderPreview);
   private static final float TEXT_SIZE = 7.0F;
   private static final float PREVIEW_HEALTH = 0.65F;
   private Queue<Runnable> overlayCalls;

   public PlayerESP() {
      super(new ModuleInfo(CatalogText.literal("Player ESP"), CatalogText.literal("Highlights players"), ModuleCategory.RENDER));
   }

   @Override
   public void postInitialize() {
      this.overlayCalls = new ArrayDeque<>();
      super.postInitialize();
      healthColor.setVisibilityPredicate(ignored -> !healthBar.isSelected(NONE));
      fullHealthColor.setVisibilityPredicate(ignored -> !healthBar.isSelected(NONE) && healthColor.isSelected(DYNAMIC));
      lowHealthColor.setVisibilityPredicate(ignored -> !healthBar.isSelected(NONE) && healthColor.isSelected(DYNAMIC));
      healthBarColor.setVisibilityPredicate(ignored -> !healthBar.isSelected(NONE) && healthColor.isSelected(STATIC));
      fill.tooltip("Appearance");
      renderSelf.tooltip("Appearance");
      healthColor.tooltip("Appearance");
      fullHealthColor.tooltip("Appearance");
      lowHealthColor.tooltip("Appearance");
      healthBarColor.tooltip("Appearance");
      tracers.tooltip("Appearance");
      color.tooltip("Appearance");
      teamColor.tooltip("Appearance");
      playerEspWidget.tooltip("Preview");
   }

   @Subscribe
   public void onWorldRender(WorldRenderEvent event) {
      if (client.world != null) {
         WorldGeometry geometry = event.getRenderContext().getOverlayGeometry();
         UiRenderer renderer = KothCombatClient.uiRenderer;
         float tickDelta = event.getTickProgress();
         Vec3d camera = MinecraftRenderState.getCamera(client).getCameraPos();
         Frustum frustum = new Frustum(event.getViewMatrix(), event.getProjectionMatrix());
         frustum.setPosition(camera.x, camera.y, camera.z);
         boolean boxMode = modes.isSelected(BOX);
         boolean screenMode = modes.isSelected(TWO_DIMENSIONAL);
         boolean leftHealth = healthBar.isSelected(LEFT);
         boolean rightHealth = healthBar.isSelected(RIGHT);
         boolean bottomHealth = healthBar.isSelected(BOTTOM);
         boolean drawHealth = leftHealth || rightHealth || bottomHealth;
         int borderColor = -16777216;
         float stroke = 0.5F;

         for (Entity entity : client.world.getEntities()) {
            if (entity instanceof PlayerEntity player) {
               boolean self = player == client.player;
               if ((!self || renderSelf.getValue() && !client.options.getPerspective().isFirstPerson())
                  && (self || !Targets.antiBot.getValue() || !TargetSelection.isBot(player))) {
                  int argb = playerColor(player);
                  int opaqueColor = argb | 0xFF000000;
                  Vec3d position = player.getLerpedPos(tickDelta);
                  EntityHitboxEvent hitbox = new EntityHitboxEvent(player, player.getBoundingBox().expand(player.getTargetingMargin()));
                  hitbox.post();
                  Box box = hitbox.getBoundingBox().offset(position.x - player.getX(), position.y - player.getY(), position.z - player.getZ());
                  if (boxMode) {
                     geometry.drawBox(box.minX, box.minY, box.minZ, box.getLengthX(), box.getLengthY(), box.getLengthZ(), argb);
                     WorldProjection.drawBoxOutline(geometry, box, opaqueColor);
                  }

                  if (tracers.getValue() && !self) {
                     geometry.drawTracer(position.x, position.y + player.getStandingEyeHeight(), position.z, opaqueColor);
                  }

                  if ((screenMode || drawHealth || showName.getValue() || showHeldItem.getValue()) && (self || frustum.isVisible(box))) {
                     ProjectedBounds projected = WorldProjection.projectBox(event, box);
                     if (projected.visible) {
                        float x = UiRenderer.snapPixel((float)projected.minX);
                        float y = UiRenderer.snapPixel((float)projected.minY);
                        float width = UiRenderer.snapPixel((float)projected.maxX) - x;
                        float height = UiRenderer.snapPixel((float)projected.maxY) - y;
                        if (screenMode) {
                           if (fill.getValue()) {
                              this.overlayCalls.add(() -> renderer.drawRoundedRect(x, y, width, height, 0.0F, argb));
                           }

                           this.overlayCalls
                              .add(
                                 () -> {
                                    WorldProjection.drawRectangleBorder(
                                       renderer, x - stroke, y - stroke, width + stroke * 2.0F, height + stroke * 2.0F, stroke * 3.0F, borderColor
                                    );
                                    WorldProjection.drawRectangleBorder(renderer, x, y, width, height, stroke, opaqueColor);
                                 }
                              );
                        }

                        if (drawHealth) {
                           float health = healthFraction(player);
                           int healthArgb = healthColor(health);
                           float gap = 1.5F;
                           float thickness = MathRng.clamp(width * 0.06F, 0.75F, 2.0F);
                           if (bottomHealth) {
                              float length = Math.max(width * health, thickness);
                              float barY = y + height + gap;
                              this.overlayCalls
                                 .add(
                                    () -> {
                                       WorldProjection.drawRectangleBorder(
                                          renderer, x - stroke, barY - stroke, length + stroke * 2.0F, thickness + stroke * 2.0F, stroke, borderColor
                                       );
                                       renderer.drawRoundedRect(x, barY, length, thickness, 0.0F, healthArgb);
                                    }
                                 );
                           } else {
                              float length = Math.max(height * health, thickness);
                              float barX = rightHealth ? x + width + gap : x - thickness - gap;
                              float barY = y + height - length;
                              this.overlayCalls
                                 .add(
                                    () -> {
                                       WorldProjection.drawRectangleBorder(
                                          renderer, barX - stroke, barY - stroke, thickness + stroke * 2.0F, length + stroke * 2.0F, stroke, borderColor
                                       );
                                       renderer.drawRoundedRect(barX, barY, thickness, length, 0.0F, healthArgb);
                                    }
                                 );
                           }
                        }

                        if (showName.getValue()) {
                           String name = TextTransformEvent.transform(player.getName().getString());
                           float textWidth = FontAsset.INTER.measureText(name, 7.0F);
                           float textX = x + width / 2.0F - textWidth / 2.0F;
                           float textY = y - 7.0F - 2.0F;
                           this.overlayCalls.add(() -> renderer.drawTextWithShadow(FontAsset.INTER, name, textX, textY, 7.0F, -1));
                        }

                        if (showHeldItem.getValue()) {
                           ItemStack held = player.getMainHandStack();
                           if (!held.isEmpty()) {
                              String name = held.getName().getString();
                              float textWidth = FontAsset.INTER.measureText(name, 7.0F);
                              float textX = x + width / 2.0F - textWidth / 2.0F;
                              float textY = y + height + 2.0F + (bottomHealth ? 4.0F : 0.0F);
                              this.overlayCalls.add(() -> renderer.drawTextWithShadow(FontAsset.INTER, name, textX, textY, 7.0F, -1));
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Subscribe(
      priority = EventPriority.HIGHEST
   )
   public void onHudRender(HudRenderEvent event) {
      while (!this.overlayCalls.isEmpty()) {
         this.overlayCalls.poll().run();
      }
   }

   private static void renderPreview(ItemHudLayout context) {
      UiBounds bounds = context.getPlayerBounds();
      if (bounds == null) {
         context.drawPlayer();
      } else {
         boolean rightHealth = healthBar.isSelected(RIGHT);
         boolean bottomHealth = healthBar.isSelected(BOTTOM);
         boolean drawHealth = rightHealth || bottomHealth || healthBar.isSelected(LEFT);
         int argb = playerColor(client.player);
         float stroke = context.getLineWidth();
         if (tracers.getValue()) {
            context.drawLine(context.getWidth() * 0.12F, context.getHeight(), bounds.centerX(), context.getPlayerEyeY(), stroke, argb | 0xFF000000);
         }

         context.drawPlayer();
         context.drawPlayerEsp(bounds, argb, modes.isSelected(BOX), modes.isSelected(TWO_DIMENSIONAL), fill.getValue());
         if (drawHealth) {
            drawPreviewHealth(context, bounds, rightHealth, bottomHealth, stroke);
         }

         if (showName.getValue()) {
            float top = Math.min(bounds.y(), context.getPlayerTop());
            context.drawCenteredText(FontAsset.INTER, previewName(), bounds.centerX(), top - 16.0F, 12.0F, -1);
         }

         if (showHeldItem.getValue()) {
            context.drawCenteredText(FontAsset.INTER, previewHeldItem(), bounds.centerX(), bounds.bottom() + (bottomHealth ? 14 : 6), 12.0F, -1);
         }
      }
   }

   private static void drawPreviewHealth(ItemHudLayout context, UiBounds bounds, boolean right, boolean bottom, float stroke) {
      float scale = context.getAlignedLineWidth();
      float gap = scale * 3.0F;
      float thickness = MathRng.clamp(bounds.width() * 0.06F, scale * 1.5F, scale * 4.0F);
      float length = Math.max((bottom ? bounds.width() : bounds.height()) * 0.65F, thickness);
      UiBounds healthBounds = bottom
         ? new UiBounds(bounds.x(), bounds.bottom() + gap, length, thickness)
         : new UiBounds(right ? bounds.right() + gap : bounds.x() - thickness - gap, bounds.bottom() - length, thickness, length);
      context.drawRectOutline(healthBounds, stroke, -16777216);
      context.drawRect(healthBounds, healthColor(0.65F));
   }

   private static int playerColor(PlayerEntity player) {
      int argb = color.getArgb();
      TextColor nameColor = teamColor.getValue() && player != null ? Targets.getNameColor(player) : null;
      return nameColor == null ? argb : argb & 0xFF000000 | nameColor.getRgb() & 16777215;
   }

   private static String previewName() {
      String name = client.player == null ? "Player" : client.player.getName().getString();
      return TextTransformEvent.transform(name);
   }

   private static String previewHeldItem() {
      ItemStack held = client.player == null ? ItemStack.EMPTY : client.player.getMainHandStack();
      return held.isEmpty() ? "Diamond Sword" : held.getName().getString();
   }

   private static float healthFraction(PlayerEntity player) {
      float health = player.getHealth() + player.getAbsorptionAmount();
      return Math.clamp(health / player.getMaxHealth(), 0.0F, 1.0F);
   }

   private static int healthColor(float health) {
      return healthColor.isSelected(STATIC) ? healthBarColor.getArgb() : ColorMath.interpolate(lowHealthColor.getArgb(), fullHealthColor.getArgb(), health);
   }

   public static void appendBootstrapSettings(PlayerESP Module) {
      CatalogSettings.append(Module, modes);
      CatalogSettings.append(Module, fill);
      CatalogSettings.append(Module, renderSelf);
      CatalogSettings.append(Module, healthBar);
      CatalogSettings.append(Module, healthColor);
      CatalogSettings.append(Module, fullHealthColor);
      CatalogSettings.append(Module, lowHealthColor);
      CatalogSettings.append(Module, healthBarColor);
      CatalogSettings.append(Module, showName);
      CatalogSettings.append(Module, showHeldItem);
      CatalogSettings.append(Module, tracers);
      CatalogSettings.append(Module, color);
      CatalogSettings.append(Module, teamColor);
      CatalogSettings.append(Module, playerEspWidget);
   }

   public static void assignBootstrapSettings(
      PlayerESP Module,
      ChoiceSetting preparedHealthColor,
      ColorSetting preparedColor,
      BooleanSetting preparedTeamColor,
      ColorSetting preparedFullHealthColor,
      BooleanSetting preparedRenderSelf,
      BooleanSetting preparedShowName,
      ColorSetting preparedHealthBarColor,
      BooleanSetting preparedShowHeldItem,
      BooleanSetting preparedFill,
      BooleanSetting preparedTracers,
      ColorSetting preparedLowHealthColor,
      MultiChoiceSetting preparedModes,
      ChoiceSetting preparedHealthBar
   ) {
      healthColor = preparedHealthColor;
      color = preparedColor;
      teamColor = preparedTeamColor;
      fullHealthColor = preparedFullHealthColor;
      renderSelf = preparedRenderSelf;
      showName = preparedShowName;
      healthBarColor = preparedHealthBarColor;
      showHeldItem = preparedShowHeldItem;
      fill = preparedFill;
      tracers = preparedTracers;
      lowHealthColor = preparedLowHealthColor;
      modes = preparedModes;
      healthBar = preparedHealthBar;
   }
}
