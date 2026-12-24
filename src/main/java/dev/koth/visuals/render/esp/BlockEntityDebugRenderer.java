package dev.koth.visuals.render.esp;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.ColorUtil;
import dev.koth.visuals.render.FontManager;
import dev.koth.visuals.render.TextAlign;
import dev.koth.visuals.render.TextBaseline;
import dev.koth.visuals.gui.ThemePalette;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map.Entry;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.nbt.AbstractNbtList;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.shape.VoxelShape;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.impl.render.BlockEntityDebug;
final class BlockEntityDebugRenderer {
   private static final int GHOST = -34148;
   private static final int CARD_LINES = 9;
   private static final Long2ObjectOpenHashMap<EspMark> MARKS = new Long2ObjectOpenHashMap();
   private static final EspStyle LOOK = new EspStyle();
   private static final List<EspMark> DRAW = new ArrayList<>();
   private static final float[] projectedPos = new float[3];
   @Nullable
   private static EspMark aimed;
   @Nullable
   private static ClientWorld lastLevel;
   private static boolean wasOn;

   private BlockEntityDebugRenderer() {
   }

   /** The marks of the last frame, for the ESP card of the HUD. */
   static List<EspMark> shown() {
      return DRAW;
   }

   static boolean active() {
      return ModuleManager.BLOCK_ENTITY_DEBUG.enabled() || !MARKS.isEmpty();
   }

   static void ping(BlockEntityPackets.Record recordValue) {
      EspMark espMark = MARKS.get(recordValue.pos);
      if (espMark != null && ModuleManager.BLOCK_ENTITY_DEBUG.pings.enabled()) {
         espMark.flash = 1.0F;
      }
   }

   static void collect(VertexBatch batch, EspFrame frame, MinecraftClient client) {
      BlockEntityDebug blockEntityDebug = ModuleManager.BLOCK_ENTITY_DEBUG;
      if (client.world != lastLevel) {
         lastLevel = client.world;
         MARKS.clear();
         BlockEntityPackets.clear();
         if (blockEntityDebug.enabled()) {
            BlockEntityPackets.seed();
         }
      }

      boolean enabled = blockEntityDebug.enabled();
      if (!enabled && wasOn) {
         BlockEntityPackets.clear();
      }

      wasOn = enabled;
      float range = blockEntityDebug.range.floatValue();
      double rangeSq = (double)range * range;
      ObjectIterator markIterator = MARKS.values().iterator();

      while (markIterator.hasNext()) {
         EspMark staleMark = (EspMark)markIterator.next();
         staleMark.present = false;
      }

      ClientWorld world = client.world;
      if (enabled && world != null) {
         Mutable mutable = new Mutable();
         ObjectIterator recordIterator = BlockEntityPackets.RECORDS.values().iterator();

         while (recordIterator.hasNext()) {
            BlockEntityPackets.Record record = (BlockEntityPackets.Record)recordIterator.next();
            if (blockEntityDebug.types.has(BlockEntityCatalog.id(record.type))) {
               double centerX = BlockPos.unpackLongX(record.pos) + 0.5;
               double centerY = BlockPos.unpackLongY(record.pos) + 0.5;
               double centerZ = BlockPos.unpackLongZ(record.pos) + 0.5;
               double dx = centerX - frame.camX;
               double dy = centerY - frame.camY;
               double dz = centerZ - frame.camZ;
               double distSq = dx * dx + dy * dy + dz * dz;
               if (!(distSq > rangeSq)) {
                  mutable.set(record.pos);
                  BlockState blockState = world.getBlockState(mutable);
                  boolean ghost = !record.type.supports(blockState);
                  if (!ghost || blockEntityDebug.ghosts.enabled()) {
                     EspMark mark = MARKS.get(record.pos);
                     BlockEntityDebugRenderer.Card card;
                     if (mark == null) {
                        mark = new EspMark();
                        card = new BlockEntityDebugRenderer.Card();
                        mark.data = card;
                        MARKS.put(record.pos, mark);
                     } else {
                        card = (BlockEntityDebugRenderer.Card)mark.data;
                     }

                     card.record = record;
                     card.ghost = ghost;
                     Box box = ghost ? null : bounds(world, mutable, blockState);
                     if (box == null) {
                        mark.box(
                           BlockPos.unpackLongX(record.pos),
                           BlockPos.unpackLongY(record.pos),
                           BlockPos.unpackLongZ(record.pos),
                           BlockPos.unpackLongX(record.pos) + 1,
                           BlockPos.unpackLongY(record.pos) + 1,
                           BlockPos.unpackLongZ(record.pos) + 1
                        );
                     } else {
                        mark.box(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
                     }

                     int customColor = blockEntityDebug.types.customColor(BlockEntityCatalog.id(record.type));
                     int color = EspColors.of(
                        blockEntityDebug.colours,
                        blockEntityDebug.color,
                        customColor == -1 ? BlockEntityCatalog.color(record.type) : customColor & 16777215,
                        Registries.BLOCK_ENTITY_TYPE.getRawId(record.type)
                     );
                     mark.color = ghost ? ColorUtil.lerp(color, -34148, 0.75F) : color;
                     mark.strength = ghost ? 0.6F : 1.0F;
                     mark.present = true;
                  }
               }
            }
         }
      }

      DRAW.clear();
      ObjectIterator drawIterator = MARKS.values().iterator();

      while (drawIterator.hasNext()) {
         EspMark drawMark = (EspMark)drawIterator.next();
         drawMark.step(frame.dt);
         ((BlockEntityDebugRenderer.Card)drawMark.data).placed = false;
         if (drawMark.present) {
            double markDx = drawMark.tx - frame.camX;
            double markDy = drawMark.ty - frame.camY;
            double markDz = drawMark.tz - frame.camZ;
            drawMark.distance = Math.sqrt(markDx * markDx + markDy * markDy + markDz * markDz);
            DRAW.add(drawMark);
         }
      }

      MARKS.values().removeIf(EspMark::gone);
      aimed = null;
      if (!DRAW.isEmpty()) {
         LOOK.boxes(blockEntityDebug);
         EspMarkRenderer.marks(batch, frame, LOOK, DRAW, range);
         aimed = aim(frame);
         place(frame, blockEntityDebug);
      }
   }

   @Nullable
   private static Box bounds(ClientWorld world, BlockPos pos, BlockState state) {
      VoxelShape outlineShape = state.getOutlineShape(world, pos);
      return outlineShape.isEmpty() ? null : outlineShape.getBoundingBox().offset(pos);
   }

   @Nullable
   private static EspMark aim(EspFrame frame) {
      float dirX = frame.forward.x;
      float dirY = frame.forward.y;
      float dirZ = frame.forward.z;
      EspMark best = null;
      double bestT = Double.MAX_VALUE;

      for (EspMark mark : DRAW) {
         if (mark.present) {
            double minBestT = enter(
               dirX,
               dirY,
               dirZ,
               mark.minX - frame.camX,
               mark.minY - frame.camY,
               mark.minZ - frame.camZ,
               mark.maxX - frame.camX,
               mark.maxY - frame.camY,
               mark.maxZ - frame.camZ
            );
            if (minBestT >= 0.0 && minBestT < bestT) {
               bestT = minBestT;
               best = mark;
            }
         }
      }

      if (best != null) {
         return best;
      } else {
         double cosLimit = Math.cos(Math.toRadians(4.0));

         for (EspMark espMark : DRAW) {
            if (espMark.present && !(espMark.distance < 0.001)) {
               double dot = ((espMark.tx - frame.camX) * dirX + (espMark.ty - frame.camY) * dirY + (espMark.tz - frame.camZ) * dirZ) / espMark.distance;
               if (dot > cosLimit) {
                  cosLimit = dot;
                  best = espMark;
               }
            }
         }

         return best;
      }
   }

   private static double enter(double dirX, double dirY, double dirZ, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
      double tMin = 0.0;
      double tMax = Double.MAX_VALUE;
      double[] dirs = new double[]{dirX, dirY, dirZ};
      double[] mins = new double[]{minX, minY, minZ};
      double[] maxs = new double[]{maxX, maxY, maxZ};

      for (int i = 0; i < 3; i++) {
         if (Math.abs(dirs[i]) < 1.0E-9) {
            if (mins[i] > 0.0 || maxs[i] < 0.0) {
               return -1.0;
            }
         } else {
            double min = mins[i] / dirs[i];
            double max = maxs[i] / dirs[i];
            tMin = Math.max(tMin, Math.min(min, max));
            tMax = Math.min(tMax, Math.max(min, max));
         }
      }

      return tMax >= tMin ? tMin : -1.0;
   }

   private static void place(EspFrame frame, BlockEntityDebug blockEntityDebug) {
      for (EspMark espMark : DRAW) {
         BlockEntityDebugRenderer.Card card = (BlockEntityDebugRenderer.Card)espMark.data;
         boolean show = espMark == aimed || blockEntityDebug.card.is("Always") || blockEntityDebug.card.is("Nearby") && espMark.distance < 10.0;
         if (show && !(espMark.appear <= 0.01F)) {
            double centerX = (espMark.minX + espMark.maxX) * 0.5;
            double centerZ = (espMark.minZ + espMark.maxZ) * 0.5;
            if (frame.project((float)(centerX - frame.camX), (float)(espMark.maxY + 0.12 - frame.camY), (float)(centerZ - frame.camZ), projectedPos)) {
               card.placed = true;
               card.x = projectedPos[0];
               card.y = projectedPos[1];
            }
         }
      }
   }

   static boolean anyCards() {
      for (EspMark espMark : DRAW) {
         if (((BlockEntityDebugRenderer.Card)espMark.data).placed) {
            return true;
         }
      }

      return false;
   }

   static void cards(Canvas worldCanvas) {
      float scale = worldCanvas.pixelScale();
      long now = System.nanoTime();

      for (int index = DRAW.size() - 1; index >= 0; index--) {
         EspMark espMark = DRAW.get(index);
         BlockEntityDebugRenderer.Card card = (BlockEntityDebugRenderer.Card)espMark.data;
         if (card.placed) {
            float appear = EspGeometry.smoothstep(0.3F, 1.0F, espMark.appear);
            if (espMark == aimed) {
               card(worldCanvas, card, espMark, card.x / scale, card.y / scale, appear, now);
            } else {
               BlockEntityPackets.Record record = card.record;
               int packets = record.chunkPackets + record.updates + record.events;
               PlayerLabels.pill(
                  worldCanvas, card.x / scale, card.y / scale - 22.0F, BlockEntityCatalog.name(record.type), packets > 0 ? "×" + packets : null, espMark.color, appear * 0.92F
               );
            }
         }
      }
   }

   private static void card(Canvas worldCanvas, BlockEntityDebugRenderer.Card card, EspMark espMark, float anchorX, float anchorY, float alpha, long now) {
      BlockEntityPackets.Record record = card.record;
      NbtCompound tag = record.tag;
      ArrayList<String[]> results = new ArrayList<>();
      int extraKeys = 0;
      if (tag != null) {
         for (var entry : tag.entrySet()) {
            if (results.size() >= 9) {
               extraKeys++;
            } else {
               results.add(new String[]{entry.getKey(), summary(entry.getValue())});
            }
         }
      }

      float panelWidth = 248.0F;
      float pad = 11.0F;
      float lineHeight = 15.0F;
      float panelHeight = pad + 18.0F + 15.0F + (results.isEmpty() ? 16.0F : 8.0F + results.size() * lineHeight + (extraKeys > 0 ? lineHeight : 0.0F)) + pad;
      float panelX = anchorX - panelWidth / 2.0F;
      float panelY = anchorY - panelHeight - 6.0F;
      float cornerRadius = 12.0F;
      worldCanvas.push();
      worldCanvas.translate(panelX, panelY);
      worldCanvas.pushAlpha(alpha);
      worldCanvas.glass(0.0F, 0.0F, panelWidth, panelHeight, cornerRadius, ColorUtil.withAlpha(ClientBridge.themeTint(-16119788), 0.7F), 1.0F, 1.15F, 0.012F);
      worldCanvas.roundRectCorners(0.0F, 0.0F, panelWidth, panelHeight, cornerRadius, 352321535, 184549375, 16777215, 16777215);
      worldCanvas.roundRectOutlineGradient(0.0F, 0.0F, panelWidth, panelHeight, cornerRadius, 1.0F, 90.0F, ColorUtil.withAlpha(espMark.color, 0.55F), 218103807);
      if (espMark.flash > 0.01F) {
         worldCanvas.glow(0.0F, 0.0F, panelWidth, panelHeight, cornerRadius, 14.0F, ColorUtil.withAlpha(espMark.color, 0.25F * espMark.flash));
      }

      float cursorY = pad + 9.0F;
      worldCanvas.glowCircle(pad + 4.0F, cursorY, 3.0F, 7.0F, ColorUtil.withAlpha(espMark.color, 0.5F));
      worldCanvas.circle(pad + 4.0F, cursorY, 3.0F, ColorUtil.withAlpha(espMark.color, 1.0F));
      worldCanvas.text(FontManager.SEMIBOLD, BlockEntityCatalog.name(record.type), pad + 14.0F, cursorY, 12.5F, ThemePalette.TEXT, TextAlign.LEFT, TextBaseline.MIDDLE);
      String sourceText;
      if (card.ghost) {
         sourceText = "Ghost";
      } else {
         switch (record.source) {
            case WORLD:
               sourceText = "World";
               break;
            case CHUNK:
               sourceText = "Chunk";
               break;
            case UPDATE:
               sourceText = "Update";
               break;
            default:
               throw new MatchException(null, null);
         }
      }

      String sourceLabel = sourceText;
      chip(worldCanvas, panelWidth - pad, cursorY, sourceLabel.toUpperCase(Locale.ROOT), card.ghost ? -34148 : espMark.color);
      cursorY += 17.0F;
      BlockPos fromLong = BlockPos.fromLong(record.pos);
      int packetCount = record.chunkPackets + record.updates + record.events;
      String infoLine = fromLong.getX()
         + ", "
         + fromLong.getY()
         + ", "
         + fromLong.getZ()
         + "  ·  "
         + size(record.bytes)
         + "  ·  "
         + packetCount
         + " "
         + ClientBridge.translationsPlural(packetCount, "packet", "packets")
         + "  ·  "
         + ago(now - record.last);
      ClientBridge.translationsPause();
      worldCanvas.text(
         FontManager.MEDIUM,
         ClientBridge.textLayoutEllipsize(FontManager.MEDIUM, infoLine, 10.5F, panelWidth - pad * 2.0F, 0.0F),
         pad,
         cursorY,
         10.5F,
         ThemePalette.TEXT_2,
         TextAlign.LEFT,
         TextBaseline.MIDDLE
      );
      ClientBridge.translationsResume();
      cursorY += 9.0F;
      worldCanvas.rect(pad, cursorY, panelWidth - pad * 2.0F, 1.0F, 352321535);
      cursorY += 4.0F;
      if (results.isEmpty()) {
         cursorY += 8.0F;
         worldCanvas.text(
            FontManager.REGULAR, tag == null ? "No data was sent" : "Empty", pad, cursorY, 10.5F, ThemePalette.TEXT_3, TextAlign.LEFT, TextBaseline.MIDDLE
         );
      } else {
         float keyWidth = 0.0F;
         ClientBridge.translationsPause();

         for (String[] texts : results) {
            keyWidth = Math.max(keyWidth, worldCanvas.textWidth(FontManager.MEDIUM, texts[0], 10.5F));
         }

         keyWidth = Math.min(keyWidth, (panelWidth - pad * 2.0F) * 0.45F);

         for (String[] result : results) {
            cursorY += lineHeight;
            float rowCenterY = cursorY - lineHeight / 2.0F;
            worldCanvas.text(
               FontManager.MEDIUM,
               ClientBridge.textLayoutEllipsize(FontManager.MEDIUM, result[0], 10.5F, keyWidth, 0.0F),
               pad,
               rowCenterY,
               10.5F,
               ThemePalette.TEXT_3,
               TextAlign.LEFT,
               TextBaseline.MIDDLE
            );
            worldCanvas.text(
               FontManager.REGULAR,
               ClientBridge.textLayoutEllipsize(FontManager.REGULAR, result[1], 10.5F, panelWidth - pad * 2.0F - keyWidth - 10.0F, 0.0F),
               pad + keyWidth + 10.0F,
               rowCenterY,
               10.5F,
               ThemePalette.TEXT,
               TextAlign.LEFT,
               TextBaseline.MIDDLE
            );
         }

         ClientBridge.translationsResume();
         if (extraKeys > 0) {
            cursorY += lineHeight;
            ClientBridge.translationsPause();
            worldCanvas.text(
               FontManager.MEDIUM,
               "+ " + extraKeys + " " + ClientBridge.translationsPlural(extraKeys, "more key", "more keys"),
               pad,
               cursorY - lineHeight / 2.0F,
               10.5F,
               ThemePalette.TEXT_3,
               TextAlign.LEFT,
               TextBaseline.MIDDLE
            );
            ClientBridge.translationsResume();
         }
      }

      worldCanvas.popAlpha();
      worldCanvas.pop();
   }

   private static void chip(Canvas worldCanvas, float x, float y, String upperCase, int color) {
      float labelWidth = worldCanvas.textWidth(FontManager.SEMIBOLD, upperCase, 9.0F, 0.08F);
      float width = labelWidth + 14.0F;
      float height = 16.0F;
      worldCanvas.roundRect(x - width, y - height / 2.0F, width, height, height / 2.0F, ColorUtil.withAlpha(color, 0.18F));
      worldCanvas.roundRectOutline(x - width, y - height / 2.0F, width, height, height / 2.0F, 1.0F, ColorUtil.withAlpha(color, 0.55F));
      worldCanvas.text(FontManager.SEMIBOLD, upperCase, x - width / 2.0F, y, 9.0F, ThemePalette.TEXT, TextAlign.CENTER, TextBaseline.MIDDLE, 0.08F);
   }

   static String summary(NbtElement nbtElement) {
      if (nbtElement instanceof NbtCompound nbtCompound) {
         return "{ " + nbtCompound.getSize() + " " + ClientBridge.translationsPlural(nbtCompound.getSize(), "key", "keys") + " }";
      } else if (nbtElement instanceof AbstractNbtList abstractNbtList) {
         return "[ " + abstractNbtList.size() + " " + ClientBridge.translationsPlural(abstractNbtList.size(), "entry", "entries") + " ]";
      } else {
         String nbtElementText = nbtElement.toString();
         return nbtElementText.length() > 40 ? nbtElementText.substring(0, 39) + "…" : nbtElementText;
      }
   }

   private static String size(int bytes) {
      return bytes < 1024 ? bytes + " B" : String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
   }

   private static String ago(long nanos) {
      long seconds = nanos / 1000000000L;
      if (seconds < 1L) {
         return ClientBridge.translationsTr("just now");
      } else {
         return seconds < 60L ? seconds + "s" : seconds / 60L + "m";
      }
   }

   static String describe() {
      return MARKS.size()
         + " marks, aimed "
         + (aimed == null ? "none" : BlockEntityCatalog.name(((BlockEntityDebugRenderer.Card)aimed.data).record.type))
         + "; "
         + BlockEntityPackets.describe();
   }

   static final class Card {
      BlockEntityPackets.Record record;
      boolean ghost;
      long pinged;
      boolean placed;
      float x;
      float y;
   }
}
