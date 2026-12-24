package dev.koth.visuals.render.esp;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.friends.FriendManager;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.client.nickhider.TextProcessor;
import dev.koth.visuals.render.ColorUtil;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.render.PlayerEsp;
public final class PlayerEspRenderer {
   private static final int LOW = 16740230;
   private static final double PAD = 0.12;
   private static final Int2ObjectOpenHashMap<EspMark> MARKS = new Int2ObjectOpenHashMap();
   private static final EspStyle LOOK = new EspStyle();
   private static final List<EspMark> DRAW = new ArrayList<>();
   private static final float[] projectedPos = new float[3];
   private static float[] arrowWays = new float[16];
   private static float[] arrowRings = new float[16];
   private static float[] arrowShown = new float[16];
   private static int arrows;
   private static final float[] REACH = new float[1];
   @Nullable
   private static ClientWorld lastLevel;
   private static long frames;

   private PlayerEspRenderer() {
   }

   /** The marks of the last frame, for the ESP card of the HUD. */
   static List<EspMark> shown() {
      return DRAW;
   }

   static boolean active() {
      return ModuleManager.PLAYER_ESP.enabled() || !MARKS.isEmpty();
   }

   public static void letGo() {
   }

   static void collect(VertexBatch batch, EspFrame espFrame, MinecraftClient client) {
      PlayerEsp playerEsp = ModuleManager.PLAYER_ESP;
      if (client.world != lastLevel) {
         lastLevel = client.world;
         MARKS.clear();
      }

      boolean enabled = playerEsp.enabled();
      float range = playerEsp.range.floatValue();
      frames++;
      ObjectIterator iterator = MARKS.values().iterator();

      while (iterator.hasNext()) {
         EspMark mark = (EspMark)iterator.next();
         mark.present = false;
      }

      if (enabled && client.world != null && client.player != null) {
         float partialTick = espFrame.partialTick;
         Entity cameraEntity = client.getCameraEntity();

         for (Entity entity : client.world.getEntities()) {
            if (entity instanceof PlayerLikeEntity playerLikeEntity
               && entity != client.player
               && entity != cameraEntity
               && playerLikeEntity.isAlive()
               && !playerLikeEntity.isSpectator()
               && !playerLikeEntity.isRemoved()
               && (!playerLikeEntity.isInvisible() || playerEsp.invisible.enabled())) {
               boolean friend = FriendManager.is(playerLikeEntity);
               if (!friend || !playerEsp.friends.is("Hide")) {
                  double x = MathHelper.lerp(partialTick, playerLikeEntity.lastRenderX, playerLikeEntity.getX());
                  double y = MathHelper.lerp(partialTick, playerLikeEntity.lastRenderY, playerLikeEntity.getY());
                  double z = MathHelper.lerp(partialTick, playerLikeEntity.lastRenderZ, playerLikeEntity.getZ());
                  double dx = x - espFrame.camX;
                  double dy = y + playerLikeEntity.getHeight() * 0.5 - espFrame.camY;
                  double dz = z - espFrame.camZ;
                  double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                  if (!(distance > range)) {
                     EspMark mark = MARKS.get(playerLikeEntity.getId());
                     PlayerEspRenderer.PlayerState state;
                     if (mark == null) {
                        mark = new EspMark();
                        state = new PlayerEspRenderer.PlayerState();
                        mark.data = state;
                        state.health = health(playerLikeEntity);
                        state.hurtTime = playerLikeEntity.hurtTime;
                        MARKS.put(playerLikeEntity.getId(), mark);
                     } else {
                        state = (PlayerEspRenderer.PlayerState)mark.data;
                     }

                     Box offset = playerLikeEntity.getBoundingBox().offset(x - playerLikeEntity.getX(), y - playerLikeEntity.getY(), z - playerLikeEntity.getZ());
                     mark.box(offset.minX, offset.minY, offset.minZ, offset.maxX, offset.maxY, offset.maxZ);
                     mark.present = true;
                     state.friend = friend;
                     state.name = TextProcessor.plain(playerLikeEntity.getName().getString());
                     state.away = (float)distance;
                     if (playerLikeEntity.hurtTime > state.hurtTime) {
                        mark.flash = 1.0F;
                     }

                     state.hurtTime = playerLikeEntity.hurtTime;
                     state.health = state.health + (health(playerLikeEntity) - state.health) * (1.0F - (float)Math.exp(-espFrame.dt / 0.12F));
                     if ((frames + playerLikeEntity.getId()) % 4L == 0L) {
                        state.visible = inSight(client, cameraEntity, espFrame, offset);
                     }

                     state.sight = state.sight + ((state.visible ? 1.0F : 0.0F) - state.sight) * (1.0F - (float)Math.exp(-espFrame.dt / 0.1F));
                     mark.color = color(playerEsp, playerLikeEntity, state);
                  }
               }
            }
         }
      }

      DRAW.clear();
      iterator = MARKS.values().iterator();

      while (iterator.hasNext()) {
         EspMark mark = (EspMark)iterator.next();
         mark.step(espFrame.dt);
         if (mark.present) {
            double dx = mark.tx - espFrame.camX;
            double dy = mark.ty - espFrame.camY;
            double dz = mark.tz - espFrame.camZ;
            mark.distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            DRAW.add(mark);
         }

         ((PlayerEspRenderer.PlayerState)mark.data).framed = false;
         ((PlayerEspRenderer.PlayerState)mark.data).labelled = false;
      }

      MARKS.values().removeIf(EspMark::gone);
      if (!DRAW.isEmpty()) {
         LOOK.set(playerEsp.style, playerEsp.width, playerEsp.glow, playerEsp.fill, playerEsp.walls, playerEsp.tracers);
         LOOK.arrows(playerEsp.arrows(), playerEsp.arrowDistance.floatValue(), playerEsp.arrowSize.floatValue(), playerEsp.glow.floatValue());
         boolean frameStyle = playerEsp.style.is("Frame");
         LOOK.style = playerEsp.style.is("Corners") ? "Corners" : "Outline";
         DRAW.sort(Comparator.comparingDouble(mark -> mark.distance));
         arrows = 0;

         for (EspMark mark : DRAW) {
            PlayerEspRenderer.PlayerState state = (PlayerEspRenderer.PlayerState)mark.data;
            float fade = 1.0F - EspGeometry.smoothstep(range * 0.85F, range, (float)mark.distance);
            if (!(fade <= 0.001F)) {
               int color = ColorUtil.withAlpha(mark.color, fade);
               if (frameStyle) {
                  frame(batch, espFrame, playerEsp, mark, state, color);
               } else {
                  EspGeometry.box(batch, espFrame, LOOK, mark.minX, mark.minY, mark.minZ, mark.maxX, mark.maxY, mark.maxZ, color, mark.appear, mark.flash);
                  label(espFrame, mark, state);
               }

               if (LOOK.arrows) {
                  EspGeometry.arrow(batch, espFrame, LOOK, mark.tx, mark.ty, mark.tz, color, arrowRing(espFrame, mark, state), 1.0F);
               } else {
                  state.arrowRing = -1.0F;
                  if (LOOK.tracers) {
                     EspGeometry.tracer(batch, espFrame, LOOK, mark.tx, mark.ty, mark.tz, color, 1.0F);
                  }
               }
            }
         }
      }
   }

   private static float health(PlayerLikeEntity playerLikeEntity) {
      float maxHealth = Math.max(1.0F, playerLikeEntity.getMaxHealth());
      return MathHelper.clamp((playerLikeEntity.getHealth() + playerLikeEntity.getAbsorptionAmount() * 0.0F) / maxHealth, 0.0F, 1.0F);
   }

   private static boolean inSight(MinecraftClient client, @Nullable Entity cameraEntity, EspFrame espFrame, Box offset) {
      if (client.world != null && cameraEntity != null) {
         Vec3d camPos = new Vec3d(espFrame.camX, espFrame.camY, espFrame.camZ);
         double centerX = (offset.minX + offset.maxX) * 0.5;
         double centerZ = (offset.minZ + offset.maxZ) * 0.5;

         for (double y : new double[]{offset.maxY - 0.2, (offset.minY + offset.maxY) * 0.5}) {
            Vec3d position = new Vec3d(centerX, y, centerZ);
            if (client.world.raycast(new RaycastContext(camPos, position, ShapeType.VISUAL, FluidHandling.NONE, cameraEntity)).getType() == Type.MISS) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   private static int color(PlayerEsp playerEsp, PlayerLikeEntity playerLikeEntity, PlayerEspRenderer.PlayerState state) {
      if (state.friend && playerEsp.friends.is("Own colour")) {
         return 0xFF000000 | playerEsp.friendColor.argb();
      } else {
         String text = playerEsp.colours.get();
         Palette resolve = Palette.resolve(!text.equals("Health") && !text.equals("Team") ? text : "Accent", playerEsp.color.argb());
         int baseColor = 0xFF000000 | EspColors.along(resolve, 0.42F);
         if (text.equals("Health")) {
            return ColorUtil.lerp(-36986, baseColor, EspGeometry.smoothstep(0.15F, 0.85F, state.health));
         } else if (text.equals("Team")) {
            int teamColor = playerLikeEntity.getTeamColorValue();
            return teamColor == 16777215 ? baseColor : EspColors.readable(teamColor & 16777215);
         } else {
            return baseColor;
         }
      }
   }

   private static float arrowRing(EspFrame espFrame, EspMark mark, PlayerEspRenderer.PlayerState state) {
      float sharp = EspGeometry.sharp(espFrame);
      float ring = LOOK.arrowRing * sharp;
      float size = LOOK.arrowSize * sharp;
      float ringStep = size * 0.9F;
      float way = espFrame.way((float)(mark.tx - espFrame.camX), (float)(mark.ty - espFrame.camY), (float)(mark.tz - espFrame.camZ), REACH);
      float result = ring;

      for (int i = 0; i < arrows; i++) {
         float deltaWay = Math.abs(way - arrowWays[i]);
         if (deltaWay > Math.PI) {
            deltaWay = (float) (Math.PI * 2) - deltaWay;
         }

         float weight = 1.0F - EspGeometry.smoothstep(size * 0.6F, size * 1.15F, deltaWay * arrowRings[i]);
         result = Math.max(result, ring + (arrowRings[i] - ring + ringStep) * weight * arrowShown[i]);
      }

      result = Math.min(result, ring + 3.0F * ringStep);
      state.arrowRing = state.arrowRing < 0.0F ? result : state.arrowRing + (result - state.arrowRing) * (1.0F - (float)Math.exp(-espFrame.dt / 0.08F));
      float finalRing = state.arrowRing;
      float reach = REACH[0];
      float fade = reach < 0.0F ? 1.0F : EspGeometry.smoothstep(finalRing + size * 0.5F, finalRing + size * 2.5F, reach);
      if (arrows == arrowWays.length) {
         arrowWays = Arrays.copyOf(arrowWays, arrows * 2);
         arrowRings = Arrays.copyOf(arrowRings, arrows * 2);
         arrowShown = Arrays.copyOf(arrowShown, arrows * 2);
      }

      arrowWays[arrows] = way;
      arrowRings[arrows] = finalRing;
      arrowShown[arrows] = fade;
      arrows++;
      return finalRing;
   }

   private static void frame(VertexBatch batch, EspFrame espFrame, PlayerEsp playerEsp, EspMark mark, PlayerEspRenderer.PlayerState state, int color) {
      float minX = Float.MAX_VALUE;
      float minY = Float.MAX_VALUE;
      float maxX = -Float.MAX_VALUE;
      float maxY = -Float.MAX_VALUE;

      for (int i = 0; i < 8; i++) {
         double x = (i & 1) == 0 ? mark.minX - 0.12 : mark.maxX + 0.12;
         double y = (i & 2) == 0 ? mark.minY - 0.06 : mark.maxY + 0.12;
         double z = (i & 4) == 0 ? mark.minZ - 0.12 : mark.maxZ + 0.12;
         if (!espFrame.project((float)(x - espFrame.camX), (float)(y - espFrame.camY), (float)(z - espFrame.camZ), projectedPos)) {
            return;
         }

         minX = Math.min(minX, projectedPos[0]);
         minY = Math.min(minY, projectedPos[1]);
         maxX = Math.max(maxX, projectedPos[0]);
         maxY = Math.max(maxY, projectedPos[1]);
      }

      float appear = EspGeometry.easeOut(mark.appear);
      float scale = 1.0F + 0.16F * (1.0F - appear) + 0.05F * mark.flash;
      float centerX = (minX + maxX) * 0.5F;
      float centerY = (minY + maxY) * 0.5F;
      float halfW = (maxX - minX) * 0.5F * scale;
      float halfH = (maxY - minY) * 0.5F * scale;
      minX = centerX - halfW;
      maxX = centerX + halfW;
      minY = centerY - halfH;
      maxY = centerY + halfH;
      float height = espFrame.height;
      float alpha = ColorUtil.alpha(color) / 255.0F * (LOOK.hidden + (1.0F - LOOK.hidden) * state.sight) * (1.0F + 0.5F * mark.flash);
      int flashColor = ColorUtil.withAlpha(mark.flash > 0.01F ? ColorUtil.lerp(color, -1, mark.flash * 0.5F) : color, 1.0F);
      float radius = LOOK.radius * 1.05F;
      float reach = LOOK.reach;
      float bracketLen = MathHelper.clamp(Math.min(maxX - minX, maxY - minY) * 0.28F, 5.0F, 46.0F);
      bracket(batch, minX, height - minY, bracketLen, -bracketLen, flashColor, radius, reach, alpha, appear);
      bracket(batch, maxX, height - minY, -bracketLen, -bracketLen, flashColor, radius, reach, alpha, appear);
      bracket(batch, minX, height - maxY, bracketLen, bracketLen, flashColor, radius, reach, alpha, appear);
      bracket(batch, maxX, height - maxY, -bracketLen, bracketLen, flashColor, radius, reach, alpha, appear);
      if (playerEsp.health.enabled()) {
         float barX = minX - (radius * 2.0F + 4.0F);
         float top = height - minY;
         float bottom = height - maxY;
         float barHeight = (top - bottom) * appear;
         batch.line(barX, bottom, barX, bottom + barHeight, -1, radius * 0.9F, radius + 1.5F, alpha * 0.16F, 1.0F, true);
         float health = MathHelper.clamp(state.health, 0.0F, 1.0F);
         int healthColor = ColorUtil.lerp(-36986, flashColor, EspGeometry.smoothstep(0.15F, 0.85F, health));
         if (health > 0.001F) {
            batch.line(barX, bottom, barX, bottom + barHeight * health, healthColor, radius * 0.9F, reach * 0.8F, alpha, 1.0F, true);
         }
      }

      state.framed = true;
      state.x0 = minX;
      state.y0 = minY;
      state.x1 = maxX;
      state.y1 = maxY;
      state.labelled = true;
      state.labelX = centerX;
      state.labelY = maxY + 6.0F;
   }

   private static void bracket(VertexBatch batch, float x, float y, float dx, float dy, int color, float radius, float reach, float alpha, float softness) {
      batch.line(x, y, x + dx, y, color, radius, reach, alpha, softness, true);
      batch.line(x, y, x, y + dy, color, radius, reach, alpha, softness, true);
   }

   private static void label(EspFrame espFrame, EspMark mark, PlayerEspRenderer.PlayerState state) {
      double centerX = (mark.minX + mark.maxX) * 0.5;
      double centerZ = (mark.minZ + mark.maxZ) * 0.5;
      if (espFrame.project((float)(centerX - espFrame.camX), (float)(mark.minY - 0.15 - espFrame.camY), (float)(centerZ - espFrame.camZ), projectedPos)) {
         state.labelled = true;
         state.labelX = projectedPos[0];
         state.labelY = projectedPos[1] + 6.0F;
      }
   }

   static Iterable<EspMark> drawn() {
      return DRAW;
   }

   static String describe() {
      return MARKS.size() + " players";
   }

   static final class PlayerState {
      String name = "";
      float health = 1.0F;
      float sight = 1.0F;
      boolean visible = true;
      int hurtTime;
      boolean friend;
      boolean framed;
      float x0;
      float y0;
      float x1;
      float y1;
      boolean labelled;
      float labelX;
      float labelY;
      float away;
      float arrowRing = -1.0F;
   }
}
