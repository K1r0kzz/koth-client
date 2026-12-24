package dev.koth.visuals.module.impl.christmas.christmas;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.ColorUtil;
import dev.koth.visuals.gui.ClickGuiScreen;
import dev.koth.visuals.render.Renderer;
import dev.koth.ui.screen.DashboardBase;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import dev.koth.visuals.module.impl.christmas.SnowyMenus;
public final class SnowfallRenderer {
   private static final float COLUMN = 2.4F;
   private static final int MAX_FLAKES = 560;
   private static final int MAX_CLUMPS = 700;
   private static final float[] LAYER_ALPHA = new float[]{0.42F, 0.74F, 0.95F, 0.13F};
   public static final float[] MARK_TOP = new float[]{
      1.0F,
      0.566F,
      0.536F,
      0.507F,
      0.489F,
      0.458F,
      0.439F,
      0.377F,
      0.236F,
      0.179F,
      0.165F,
      0.152F,
      0.141F,
      0.128F,
      0.119F,
      0.107F,
      0.099F,
      0.091F,
      0.085F,
      0.078F,
      0.073F,
      0.067F,
      0.061F,
      0.057F,
      0.052F,
      0.045F,
      0.039F,
      0.035F,
      0.034F,
      0.031F,
      0.029F,
      0.027F,
      0.026F,
      0.024F,
      0.024F,
      0.024F,
      0.024F,
      0.024F,
      0.024F,
      0.026F,
      0.028F,
      0.03F,
      0.032F,
      0.034F,
      0.038F,
      0.041F,
      0.046F,
      0.051F,
      0.06F,
      0.066F,
      0.073F,
      0.079F,
      0.084F,
      0.093F,
      0.106F,
      0.122F,
      0.144F,
      0.277F,
      0.283F,
      0.289F,
      0.303F,
      0.439F,
      0.556F,
      1.0F
   };
   private static final float[] X = new float[560];
   private static final float[] Y = new float[560];
   private static final float[] KX = new float[560];
   private static final float[] KY = new float[560];
   private static final float[] SIZE = new float[560];
   private static final float[] SPEED = new float[560];
   private static final float[] PHASE = new float[560];
   private static final byte[] LAYER = new byte[560];
   private static final boolean[] CRYSTAL = new boolean[560];
   private static int flakes;
   private static final float[] CX = new float[700];
   private static final float[] CY = new float[700];
   private static final float[] CVX = new float[700];
   private static final float[] CVY = new float[700];
   private static final float[] CR = new float[700];
   private static final float[] CAGE = new float[700];
   private static final float[] CG = new float[700];
   private static int clumps;
   private static final Map<Object, SnowfallRenderer.SnowPile> PILES = new HashMap<>();
   private static final ArrayList<SnowfallRenderer.SnowPile> SEEN = new ArrayList<>();
   private static final Random RANDOM = new Random();
   private static final float[] CLIP = new float[4];
   private static boolean active;
   private static boolean lying;
   private static boolean settling;
   private static float fade;
   private static long frame;
   private static float time;
   private static long lastNanos;
   private static float dt = 0.016F;
   @Nullable
   private static Screen screen;
   private static float width = 1920.0F;
   private static float height = 1080.0F;
   private static float mouseX = Float.NaN;
   private static float mouseY = Float.NaN;
   private static float mouseVX;
   private static float mouseVY;
   private static boolean mouseDown;
   private static final float LIFE = 1.7F;
   /** The panels of the KOTH menu this frame, as x0, y0, x1, y1, alpha in framebuffer pixels. The far flakes pass behind them. */
   private static final float[] PANELS = new float[4 * 5];
   private static int panels;

   private SnowfallRenderer() {
   }

   public static boolean active() {
      return active;
   }

   public static void beginFrame() {
      long now = System.nanoTime();
      dt = lastNanos == 0L ? 0.016F : Math.max(0.0F, Math.min(0.1F, (float)(now - lastNanos) / 1.0E9F));
      lastNanos = now;
      frame++;
      MinecraftClient client = MinecraftClient.getInstance();
      boolean shouldRender = wanted(client);
      fade = shouldRender ? Math.min(1.0F, fade + dt * 2.2F) : Math.max(0.0F, fade - dt * 3.0F);
      active = fade > 0.002F;
      lying = active && ModuleManager.SNOWY_MENUS.settle.enabled();
      settling = lying && shouldRender;
      if (shouldRender && client.currentScreen != screen) {
         screen = client.currentScreen;
      }

      SEEN.clear();
      panels = 0;
   }

   /**
    * One panel of the KOTH menu, in framebuffer pixels. Snow lies along its top edge, comes loose when the panel moves, and the
    * far flakes pass behind it, so the text stays readable.
    */
   public static void panel(Object item, float x, float y, float width, float height, float radius, float alpha) {
      if (active && !(width < 6.0F)) {
         if (panels < PANELS.length / 5) {
            int slot = panels++ * 5;
            PANELS[slot] = x;
            PANELS[slot + 1] = y;
            PANELS[slot + 2] = x + width;
            PANELS[slot + 3] = y + height;
            PANELS[slot + 4] = alpha;
         }

         Canvas canvas = Renderer.get().canvas();
         float pixelScale = canvas.pixelScale();
         canvas.pushAlpha(alpha);
         register(canvas, item, x / pixelScale, y / pixelScale, width / pixelScale, height / pixelScale, radius / pixelScale, SnowfallRenderer.PileShape.FLAT, null);
         canvas.popAlpha();
      }
   }

   /** How much of a flake is seen at a point: the far ones are hidden behind the panels, the near ones only dim over them. */
   private static float seenAt(float x, float y, int layer) {
      float seen = 1.0F;

      for (int slot = 0; slot < panels * 5; slot += 5) {
         float inside = Math.min(Math.min(x - PANELS[slot], PANELS[slot + 2] - x), Math.min(y - PANELS[slot + 1], PANELS[slot + 3] - y));
         if (inside > 0.0F) {
            float hidden = layer < 2 ? 1.0F : (layer == 2 ? 0.5F : 0.75F);
            seen = Math.min(seen, 1.0F - hidden * PANELS[slot + 4] * Math.min(1.0F, inside / 3.0F));
         }
      }

      return seen;
   }

   private static boolean wanted(MinecraftClient client) {
      SnowyMenus snowyMenus = ModuleManager.SNOWY_MENUS;
      Screen currentScreen = client.currentScreen;
      if (currentScreen == null || client.getOverlay() != null) {
         return false;
      } else if (currentScreen instanceof ClickGuiScreen || currentScreen instanceof DashboardBase) {
         return snowyMenus.enabled();
      } else {
         return !snowyMenus.enabled() || !snowyMenus.everywhere()
            ? false
            : client.world == null || currentScreen instanceof GameMenuScreen || currentScreen instanceof OptionsScreen || currentScreen instanceof GameOptionsScreen;
      }
   }

   public static void endFrame(Canvas canvas) {
      if (active) {
         time = time + dt;
         MinecraftClient client = MinecraftClient.getInstance();
         width = Math.max(1, client.getWindow().getFramebufferWidth());
         height = Math.max(1, client.getWindow().getFramebufferHeight());
         float scale = height / 1080.0F;
         pointer(client);
         seed(scale);
         flakes(scale);
         piles(scale);
         clumps(scale);
         draw(canvas, scale);
      }
   }

   private static void pointer(MinecraftClient client) {
      float scaleX = width / Math.max(1, client.getWindow().getWidth());
      float scaleY = height / Math.max(1, client.getWindow().getHeight());
      float cursorX = (float)client.mouse.getX() * scaleX;
      float cursorY = (float)client.mouse.getY() * scaleY;
      if (!Float.isNaN(mouseX) && dt > 0.0F) {
         float smoothing = Math.min(1.0F, dt * 14.0F);
         mouseVX = mouseVX + ((cursorX - mouseX) / dt - mouseVX) * smoothing;
         mouseVY = mouseVY + ((cursorY - mouseY) / dt - mouseVY) * smoothing;
      }

      mouseX = cursorX;
      mouseY = cursorY;
      boolean pressed = GLFW.glfwGetMouseButton(client.getWindow().getHandle(), 0) == 1;
      if (pressed && !mouseDown && settling) {
         shake(cursorX, cursorY);
      }

      mouseDown = pressed;
   }

   private static void seed(float scale) {
      int target = (int)(230.0F * ModuleManager.SNOWY_MENUS.density() * width * height / 2073600.0F);
      target = Math.max(40, Math.min(560, target));

      while (flakes < target) {
         spawn(flakes++, scale, true);
      }

      if (flakes > target) {
         flakes = target;
      }
   }

   private static void spawn(int index, float scale, boolean anywhere) {
      float roll = RANDOM.nextFloat();
      byte layer = (byte)(roll < 0.46F ? 0 : (roll < 0.81F ? 1 : (roll < 0.955F ? 2 : 3)));
      LAYER[index] = layer;
      float variation = RANDOM.nextFloat();

      SIZE[index] = scale * switch (layer) {
         case 0 -> 1.0F + 0.7F * variation;
         case 1 -> 1.8F + 1.2F * variation;
         case 3 -> 6.5F + 6.5F * variation;
         default -> 2.8F + 1.9F * variation;
      };

      SPEED[index] = scale * switch (layer) {
         case 0 -> 20.0F + 12.0F * variation;
         case 1 -> 34.0F + 18.0F * variation;
         case 3 -> 92.0F + 34.0F * variation;
         default -> 56.0F + 26.0F * variation;
      };
      PHASE[index] = RANDOM.nextFloat() * 100.0F;
      CRYSTAL[index] = layer == 2 && RANDOM.nextFloat() < 0.4F;
      X[index] = RANDOM.nextFloat() * width;
      Y[index] = anywhere ? RANDOM.nextFloat() * height : -SIZE[index] * 4.0F - RANDOM.nextFloat() * 60.0F * scale;
      KX[index] = 0.0F;
      KY[index] = 0.0F;
   }

   private static void flakes(float scale) {
      boolean windEnabled = ModuleManager.SNOWY_MENUS.wind.enabled() && !Float.isNaN(mouseX);
      float windOffset = scale * (9.0F * (float)Math.sin(time * 0.071F) + 5.0F * (float)Math.sin(time * 0.13F + 1.3F));
      float cursorRadius = 150.0F * scale;
      float mouseSpeed = (float)Math.hypot(mouseVX, mouseVY);
      float damping = (float)Math.exp(-dt * 1.6F);

      for (int i = 0; i < flakes; i++) {
         float sway = (float)Math.sin(time * (0.6F + LAYER[i] * 0.25F) + PHASE[i]) * scale * (10 + 6 * LAYER[i]);
         if (windEnabled && mouseSpeed > 30.0F * scale) {
            float dx = X[i] - mouseX;
            float dy = Y[i] - mouseY;
            float distSq = dx * dx + dy * dy;
            if (distSq < cursorRadius * cursorRadius) {
               float falloff = 1.0F - (float)Math.sqrt(distSq) / cursorRadius;
               float push = falloff * falloff * dt * (1.4F + 0.5F * LAYER[i]);
               KX[i] = KX[i] + (mouseVX * push * 0.9F + dx * push * 1.5F);
               KY[i] = KY[i] + (mouseVY * push * 0.6F + dy * push * 1.5F);
            }
         }

         KX[i] = KX[i] * damping;
         KY[i] = KY[i] * damping;
         float maxKick = 900.0F * scale;
         KX[i] = Math.max(-maxKick, Math.min(maxKick, KX[i]));
         KY[i] = Math.max(-maxKick, Math.min(maxKick, KY[i]));
         float windFactor = 0.55F + 0.25F * LAYER[i];
         float driftX = windOffset * windFactor + sway + KX[i];
         float fallSpeed = SPEED[i] + KY[i];
         float prevX = X[i];
         float prevY = Y[i];
         X[i] = X[i] + driftX * dt;
         Y[i] = Y[i] + fallSpeed * dt;
         if (LAYER[i] > 0 && LAYER[i] < 3 && settling && land(i, prevX, prevY)) {
            spawn(i, scale, false);
         } else if (Y[i] > height + 20.0F * scale || Y[i] < -400.0F * scale) {
            spawn(i, scale, false);
         } else if (X[i] < -30.0F * scale) {
            X[i] = X[i] + (width + 60.0F * scale);
         } else if (X[i] > width + 30.0F * scale) {
            X[i] = X[i] - (width + 60.0F * scale);
         }
      }
   }

   private static boolean land(int index, float previousX, float previousY) {
      float x = X[index];
      float y = Y[index];
      if (y <= previousY) {
         return false;
      } else {
         for (int pileIndex = SEEN.size() - 1; pileIndex >= 0; pileIndex--) {
            SnowfallRenderer.SnowPile snowPile = SEEN.get(pileIndex);
            if (!(snowPile.alpha < 0.6F) && !(x < snowPile.dx0) && !(x >= snowPile.dx0 + snowPile.dw) && !(snowPile.dw < 4.0F)) {
               int length = snowPile.h.length;
               int column = Math.min(length - 1, (int)((x - snowPile.dx0) / snowPile.dw * length));
               if (!(snowPile.hold[column] <= 0.05F)) {
                  float surfaceY = snowPile.dy0 + (snowPile.surface[column] - snowPile.h[column]) * snowPile.ds;
                  if (previousY <= surfaceY && y >= surfaceY && x >= snowPile.clip[0] && x <= snowPile.clip[2] && surfaceY >= snowPile.clip[1] - 2.0F && surfaceY <= snowPile.clip[3]) {
                     if (covered(pileIndex, x, surfaceY)) {
                        return false;
                     }

                     snowPile.add(column, SIZE[index] / snowPile.ds * 1.9F);
                     return true;
                  }
               }
            }
         }

         return false;
      }
   }

   private static boolean covered(int startIndex, float x, float y) {
      for (int pileIndex = startIndex + 1; pileIndex < SEEN.size(); pileIndex++) {
         SnowfallRenderer.SnowPile snowPile = SEEN.get(pileIndex);
         if (snowPile.alpha > 0.5F && x >= snowPile.dx0 && x <= snowPile.dx0 + snowPile.dw && y >= snowPile.dy0 && y <= snowPile.dy0 + snowPile.dh) {
            return true;
         }
      }

      return false;
   }

   private static void piles(float scale) {
      if (settling) {
         Iterator iterator = PILES.values().iterator();

         while (iterator.hasNext()) {
            SnowfallRenderer.SnowPile pile = (SnowfallRenderer.SnowPile)iterator.next();
            if (pile.seen == frame) {
               boolean settled = pile.alpha > 0.6F && pile.upright;
               if (settled) {
                  pile.solid = true;
               }

               if (!pile.solid || !(pile.alpha < 0.25F) && pile.upright) {
                  if (settled) {
                     pile.powder();
                     pile.relax();
                  }
               } else {
                  pile.drop(scale, false);
                  pile.solid = false;
               }
            } else if (pile.screen == screen && pile.seen == frame - 1L) {
               if (pile.solid) {
                  pile.drop(scale, false);
               }

               iterator.remove();
            } else if (frame - pile.seen > (pile.keep ? 20000 : 900)) {
               iterator.remove();
            }
         }

         float mouseSpeed = (float)Math.hypot(mouseVX, mouseVY);
         if (mouseSpeed > 700.0F * scale && !Float.isNaN(mouseX)) {
            for (int seenIndex = SEEN.size() - 1; seenIndex >= 0; seenIndex--) {
               SnowfallRenderer.SnowPile hitPile = SEEN.get(seenIndex);
               if (!(mouseX < hitPile.dx0) && !(mouseX > hitPile.dx0 + hitPile.dw)) {
                  int length = hitPile.h.length;
                  int column = Math.min(length - 1, (int)((mouseX - hitPile.dx0) / hitPile.dw * length));
                  float surfaceY = hitPile.dy0 + (hitPile.surface[column] - hitPile.h[column]) * hitPile.ds;
                  float baseY = hitPile.dy0 + hitPile.surface[column] * hitPile.ds;
                  if (hitPile.h[column] > 0.3F && mouseY >= surfaceY - 4.0F * scale && mouseY <= baseY + 3.0F * scale) {
                     int columnRadius = Math.max(1, (int)(9.0F * scale / (hitPile.dw / length)));
                     hitPile.knock(column - columnRadius, column + columnRadius, scale, mouseVX * 0.25F, Math.min(0.0F, mouseVY * 0.25F) - 60.0F * scale, 0.03F);
                  }
                  break;
               }
            }
         }
      }
   }

   private static void shake(float cursorX, float cursorY) {
      for (int index = SEEN.size() - 1; index >= 0; index--) {
         SnowfallRenderer.SnowPile snowPile = SEEN.get(index);
         float topY = snowPile.dy0 - snowPile.max * snowPile.ds - 6.0F;
         if (cursorX >= snowPile.dx0 && cursorX <= snowPile.dx0 + snowPile.dw && cursorY >= topY && cursorY <= snowPile.dy0 + snowPile.dh) {
            float scale = height / 1080.0F;
            if (snowPile.wide) {
               float near = 1.0F - Math.min(1.0F, (cursorY - snowPile.dy0) / (420.0F * scale));
               int middle = (int)((cursorX - snowPile.dx0) / snowPile.dw * snowPile.h.length);
               int reach = (int)(110.0F * scale * near / (snowPile.dw / snowPile.h.length));
               if (reach > 2) {
                  snowPile.knock(middle - reach, middle + reach, scale, 0.0F, -70.0F * scale, 0.1F, 0.25F);
               }
            } else {
               snowPile.knock(0, snowPile.h.length - 1, scale, 0.0F, -95.0F * scale, 0.06F);
            }

            return;
         }
      }
   }

   private static void addClump(float x, float y, float radius, float velocityX, float velocityY, float gravity, float delay) {
      if (clumps < 700) {
         int index = clumps++;
         CX[index] = x;
         CY[index] = y;
         CR[index] = radius;
         CVX[index] = velocityX;
         CVY[index] = velocityY;
         CG[index] = gravity;
         CAGE[index] = -delay;
      }
   }

   private static void clumps(float scale) {
      float gravity = 900.0F * scale;
      float maxFallSpeed = 560.0F * scale;
      float damping = (float)Math.exp(-dt * 1.4F);

      for (int i = 0; i < clumps; i++) {
         CAGE[i] = CAGE[i] + dt;
         if (CAGE[i] > 0.0F) {
            CVY[i] = Math.min(maxFallSpeed * (0.35F + 0.65F * CG[i]), CVY[i] + gravity * CG[i] * dt);
            CVX[i] = CVX[i] * damping;
            CX[i] = CX[i] + CVX[i] * dt;
            CY[i] = CY[i] + CVY[i] * dt;
         }

         if (CY[i] > height + 30.0F * scale || CAGE[i] > 1.7F) {
            int lastIndex = --clumps;
            CX[i] = CX[lastIndex];
            CY[i] = CY[lastIndex];
            CR[i] = CR[lastIndex];
            CVX[i] = CVX[lastIndex];
            CVY[i] = CVY[lastIndex];
            CG[i] = CG[lastIndex];
            CAGE[i] = CAGE[lastIndex];
            i--;
         }
      }
   }

   private static void draw(Canvas canvas, float scale) {
      float pixelScale = canvas.pixelScale();
      int color = ClientBridge.themeTint(-197889);

      for (int i = 0; i < clumps; i++) {
         float clumpAlpha = fade * Math.min(1.0F, (1.7F - Math.max(0.0F, CAGE[i])) / 0.6F);
         canvas.circle(CX[i] / pixelScale, CY[i] / pixelScale, CR[i] / pixelScale, ColorUtil.withAlpha(color, (CG[i] < 0.5F ? 0.55F : 0.95F) * clumpAlpha));
      }

      for (int j = 0; j < flakes; j++) {
         byte layer = LAYER[j];
         float flakeAlpha = LAYER_ALPHA[layer] * fade * seenAt(X[j], Y[j], layer);
         if (flakeAlpha > 0.01F) {
            float x = X[j] / pixelScale;
            float y = Y[j] / pixelScale;
            float size = SIZE[j] / pixelScale;
            if (layer == 3) {
               canvas.softCircle(x, y, size, size * 0.9F, ColorUtil.withAlpha(color, flakeAlpha));
            } else if (CRYSTAL[j]) {
               crystal(canvas, x, y, size * 2.1F, time * (0.25F + 0.2F * (float)Math.sin(PHASE[j])) + PHASE[j], ColorUtil.withAlpha(color, flakeAlpha));
            } else {
               canvas.circle(x, y, size, ColorUtil.withAlpha(color, flakeAlpha));
            }

            if (layer == 2) {
               canvas.glowCircle(x, y, size, size * 3.2F, ColorUtil.withAlpha(color, 0.14F * flakeAlpha));
            }
         }
      }
   }

   /** A six-armed crystal: three long bars, and a pair of side needles on every arm. */
   private static void crystal(Canvas canvas, float x, float y, float radius, float rotation, int color) {
      float half = Math.max(0.24F, radius * 0.075F);
      canvas.push();
      canvas.translate(x, y);
      canvas.rotate(rotation);

      for (int arm = 0; arm < 6; arm++) {
         if (arm < 3) {
            canvas.roundRect(-radius, -half, radius * 2.0F, half * 2.0F, half, color);
         }

         for (int side = -1; side <= 1; side += 2) {
            canvas.push();
            canvas.translate(radius * 0.5F, 0.0F);
            canvas.rotate(side * (float)(Math.PI / 3.4));
            canvas.roundRect(0.0F, -half * 0.85F, radius * 0.4F, half * 1.7F, half * 0.85F, color);
            canvas.pop();
         }

         canvas.rotate((float)(Math.PI / 3));
      }

      canvas.pop();
      canvas.circle(x, y, half * 1.7F, color);
   }

   public static void ledge(Canvas canvas, Object item, float x, float y, float width, float height, float radius) {
      if (active) {
         register(canvas, item, x, y, width, height, radius, SnowfallRenderer.PileShape.FLAT, null);
      }
   }

   public static void dome(Canvas canvas, Object item, float x, float y, float radius) {
      if (active) {
         register(canvas, item, x - radius, y - radius, radius * 2.0F, radius * 2.0F, radius, SnowfallRenderer.PileShape.DOME, null);
      }
   }

   public static void contour(Canvas canvas, Object item, float x, float y, float width, float height, float[] profile) {
      if (active) {
         register(canvas, item, x, y, width, height, 0.0F, SnowfallRenderer.PileShape.CONTOUR, profile);
      }
   }

   private static void register(
      Canvas canvas, Object item, float x, float y, float width, float height, float radius, SnowfallRenderer.PileShape pileShape, @Nullable float[] profile
   ) {
      if (!(width < 6.0F) && !(height < 4.0F) && lying) {
         SnowfallRenderer.SnowPile pile = PILES.get(item);
         int columns = Math.max(4, Math.min(440, Math.round(width / (width > 200.0F ? 1.7F : COLUMN))));
         if (!settling) {
            if (pile != null && pile.h.length == columns && pile.shape == pileShape) {
               pile.draw(canvas, x, y, width);
            }
         } else {
            if (pile == null) {
               pile = new SnowfallRenderer.SnowPile();
               pile.seed = item.hashCode() * 31 + 7 & 0xFFFF;
               PILES.put(item, pile);
               pile.shape(columns, pileShape, width, height, radius, profile);
               pile.dust();
               pile.keep = !(item instanceof ClickableWidget);
               pile.wide = width > 200.0F;
            } else if (pile.h.length != columns || pile.shape != pileShape || Math.abs(pile.w - width) > 0.5F || Math.abs(pile.ht - height) > 0.5F || pile.radius != radius
               )
             {
               pile.reshape(columns, pileShape, width, height, radius, profile);
            }

            if (pile.seen != frame) {
               SEEN.add(pile);
            }

            boolean stale = pile.seen < frame - 1L;
            pile.seen = frame;
            pile.screen = screen;
            pile.alpha = canvas.alpha();
            pile.upright = canvas.upright();
            pile.dx0 = canvas.deviceX(x, y);
            pile.dy0 = canvas.deviceY(x, y);
            pile.dw = canvas.deviceX(x + width, y) - pile.dx0;
            pile.dh = canvas.deviceY(x, y + height) - pile.dy0;
            pile.ds = canvas.deviceScale();
            pile.move();
            canvas.deviceClip(CLIP);
            System.arraycopy(CLIP, 0, pile.clip, 0, 4);
            if (stale && pile.empty() && pile.alpha > 0.6F) {
               pile.dust();
            }

            pile.draw(canvas, x, y, width);
         }
      }
   }

   static enum PileShape {
      FLAT,
      DOME,
      CONTOUR;
   }

   private static final class SnowPile {
      SnowfallRenderer.PileShape shape = SnowfallRenderer.PileShape.FLAT;
      float[] h = new float[0];
      float[] surface = new float[0];
      float[] hold = new float[0];
      float w;
      float ht;
      float radius;
      float max;
      int seed;
      long seen = Long.MIN_VALUE;
      boolean keep = true;
      boolean solid;
      @Nullable
      Screen screen;
      float alpha;
      boolean upright;
      float dx0;
      float dy0;
      float dw;
      float dh;
      float ds = 1.0F;
      final float[] clip = new float[4];
      /** The way the snow likes to lie, 0..1 of the greatest depth in every column, and how far the lip hangs over the edge. */
      float[] lie = new float[0];
      float[] lip = new float[0];
      /** The heights as drawn: the same snow with its corners rounded off. */
      float[] soft = new float[0];
      boolean wide;
      private float lastX = Float.NaN;
      private float lastY;

      /** Snow comes loose while the panel slides, and flies on in the direction the panel was going. */
      void move() {
         float dt = SnowfallRenderer.dt;
         if (!Float.isNaN(this.lastX) && dt > 0.0F && this.alpha > 0.9F) {
            float scale = SnowfallRenderer.height / 1080.0F;
            float speedX = (this.dx0 - this.lastX) / dt;
            float speed = Math.abs(speedX) + Math.abs(this.dy0 - this.lastY) / dt;
            if (speed > 70.0F * scale && speed < 9000.0F * scale) {
               float loose = Math.min(1.0F, speed / (650.0F * scale)) * dt * 7.0F;
               int chunks = Math.max(1, this.h.length / 14);

               for (int chunk = 0; chunk < chunks; chunk++) {
                  if (SnowfallRenderer.RANDOM.nextFloat() < loose) {
                     int at = SnowfallRenderer.RANDOM.nextInt(this.h.length);
                     this.knock(at - 5, at + 5, scale, speedX * 0.22F, -34.0F * scale, 0.05F, 0.3F);
                  }
               }
            }
         }

         this.lastX = this.dx0;
         this.lastY = this.dy0;
      }

      private static float grain(int cell, int seed) {
         int mixed = cell * 374761393 + seed * 668265263;
         mixed = (mixed ^ mixed >>> 13) * 1274126177;
         return ((mixed ^ mixed >>> 16) & 65535) / 65535.0F;
      }

      private static float noise(float x, int seed) {
         int cell = (int)Math.floor(x);
         float part = x - cell;
         float ease = part * part * (3.0F - 2.0F * part);
         return grain(cell, seed) + (grain(cell + 1, seed) - grain(cell, seed)) * ease;
      }

      void shape(int columns, SnowfallRenderer.PileShape pileShape, float width, float height, float radius, @Nullable float[] profile) {
         this.shape = pileShape;
         this.w = width;
         this.ht = height;
         this.radius = radius;
         this.h = new float[columns];
         this.surface = new float[columns];
         this.hold = new float[columns];
         this.lie = new float[columns];
         this.lip = new float[columns];
         this.soft = new float[columns];
         this.max = Math.max(2.4F, Math.min(width > 200.0F ? 17.0F : 8.0F, Math.min(width * 0.045F, height * 0.18F)));

         for (int column = 0; column < columns; column++) {
            float fraction = (column + 0.5F) / columns;
            float x = fraction * width;
            switch (pileShape) {
               case FLAT:
                  float effectiveRadius = Math.min(radius, Math.min(width, height) / 2.0F);
                  float edgeDistance = Math.min(x, width - x);
                  float falloff = effectiveRadius <= 0.0F ? 1.0F : Math.max(0.0F, Math.min(1.0F, (edgeDistance - effectiveRadius * 0.28F) / (effectiveRadius * 1.1F)));
                  this.surface[column] = !(effectiveRadius <= 0.0F) && !(edgeDistance >= effectiveRadius)
                     ? effectiveRadius - (float)Math.sqrt(Math.max(0.0F, effectiveRadius * effectiveRadius - (effectiveRadius - edgeDistance) * (effectiveRadius - edgeDistance)))
                     : 0.0F;
                  this.hold[column] = falloff * falloff * (3.0F - 2.0F * falloff);
                  break;
               case DOME:
                  float halfWidth = width / 2.0F;
                  float offsetX = x - halfWidth;
                  float circleY = (float)Math.sqrt(Math.max(0.0F, halfWidth * halfWidth - offsetX * offsetX));
                  this.surface[column] = halfWidth - circleY;
                  float slope = Math.abs(offsetX) / Math.max(0.001F, circleY);
                  this.hold[column] = Math.max(0.0F, Math.min(1.0F, 1.25F - slope * 1.35F));
                  this.max = Math.max(1.8F, Math.min(6.0F, halfWidth * 0.16F));
                  break;
               case CONTOUR:
                  float[] samples = profile == null ? new float[]{0.0F} : profile;
                  float sampleHeight = sample(samples, fraction);
                  float step = 1.0F / columns;
                  float steepness = Math.abs(sample(samples, Math.min(1.0F, fraction + step)) - sample(samples, Math.max(0.0F, fraction - step)))
                     * height
                     / (2.0F * step * width);
                  this.surface[column] = sampleHeight * height;
                  this.hold[column] = sampleHeight >= 0.999F ? 0.0F : Math.max(0.0F, Math.min(1.0F, 1.3F - steepness * 1.6F));
                  this.max = Math.max(2.0F, Math.min(9.0F, width * 0.06F));
            }
         }

         for (int column = 0; column < columns; column++) {
            float x = (column + 0.5F) / columns * width;
            // Long drifts, smaller mounds on them, and a deeper heap towards one end.
            float drift = 0.58F * noise(x / 74.0F, this.seed) + 0.29F * noise(x / 27.0F, this.seed + 11) + 0.13F * noise(x / 10.0F, this.seed + 23);
            float end = (this.seed & 1) == 0 ? x : width - x;
            float heap = pileShape == SnowfallRenderer.PileShape.FLAT ? 0.2F * (float)Math.exp(-end * end / (0.05F * width * width)) : 0.0F;
            this.lie[column] = Math.min(1.0F, 0.2F + 0.68F * drift + heap);
            float hang = noise(x / 19.0F, this.seed + 41);
            this.lip[column] = this.max * this.hold[column] * (0.06F + 0.34F * hang * hang * hang + 0.05F * noise(x / 6.0F, this.seed + 57));
         }
      }

      private static float sample(float[] samples, float fraction) {
         float position = fraction * (samples.length - 1);
         int index = Math.max(0, Math.min(samples.length - 1, (int)position));
         int nextIndex = Math.min(samples.length - 1, index + 1);
         return samples[index] + (samples[nextIndex] - samples[index]) * (position - index);
      }

      void reshape(int columns, SnowfallRenderer.PileShape pileShape, float width, float height, float radius, @Nullable float[] profile) {
         float[] oldHeights = this.h;
         float oldMax = this.max;
         this.shape(columns, pileShape, width, height, radius, profile);
         float scale = oldMax > 0.0F ? this.max / oldMax : 1.0F;
         if (oldHeights.length > 0) {
            for (int column = 0; column < columns; column++) {
               float sourcePos = (column + 0.5F) / columns * oldHeights.length - 0.5F;
               int lowerIndex = Math.max(0, Math.min(oldHeights.length - 1, (int)Math.floor(sourcePos)));
               int upperIndex = Math.min(oldHeights.length - 1, lowerIndex + 1);
               float interpolated = oldHeights[lowerIndex] + (oldHeights[upperIndex] - oldHeights[lowerIndex]) * Math.max(0.0F, Math.min(1.0F, sourcePos - lowerIndex));
               this.h[column] = Math.min(interpolated * scale, this.max * this.hold[column]);
            }
         }
      }

      void dust() {
         for (int column = 0; column < this.h.length; column++) {
            this.h[column] = this.max * this.hold[column] * this.lie[column] * 0.62F;
         }
      }

      boolean empty() {
         for (float depthHeight : this.h) {
            if (depthHeight > 0.2F) {
               return false;
            }
         }

         return true;
      }

      void add(int column, float ds) {
         int length = this.h.length;
         this.h[column] = this.h[column] + ds * 0.5F * this.hold[column];
         if (column > 0) {
            this.h[column - 1] = this.h[column - 1] + ds * 0.25F * this.hold[column - 1];
         }

         if (column < length - 1) {
            this.h[column + 1] = this.h[column + 1] + ds * 0.25F * this.hold[column + 1];
         }
      }

      void powder() {
         int length = this.h.length;
         float rate = this.max * 0.035F * SnowfallRenderer.dt;

         for (int column = 0; column < length; column++) {
            float target = this.max * this.hold[column] * this.lie[column];
            if (this.h[column] < target) {
               this.h[column] = Math.min(target, this.h[column] + rate * this.hold[column] * (0.5F + this.lie[column]));
            }
         }
      }

      void relax() {
         int length = this.h.length;
         float threshold = this.wide ? 0.95F : 0.5F;

         for (int pass = 0; pass < 2; pass++) {
            for (int column = 0; column < length - 1; column++) {
               float leftHeight = this.h[column];
               float rightHeight = this.h[column + 1];
               float leftGap = this.surface[column] - leftHeight;
               float rightGap = this.surface[column + 1] - rightHeight;
               float difference = rightGap - leftGap;
               if (difference > threshold && leftHeight > 0.0F) {
                  float transfer = Math.min(leftHeight, (difference - threshold) * 0.5F);
                  this.h[column] = this.h[column] - transfer;
                  this.h[column + 1] = this.h[column + 1] + transfer * this.hold[column + 1];
               } else if (difference < -threshold && rightHeight > 0.0F) {
                  float transferBack = Math.min(rightHeight, (-difference - threshold) * 0.5F);
                  this.h[column + 1] = this.h[column + 1] - transferBack;
                  this.h[column] = this.h[column] + transferBack * this.hold[column];
               }
            }
         }

         for (int index = 0; index < length; index++) {
            this.h[index] = Math.max(0.0F, Math.min(this.h[index], this.max * this.hold[index]));
         }
      }

      void knock(int startColumn, int endColumn, float scale, float velocityX, float velocityY, float spread) {
         this.knock(startColumn, endColumn, scale, velocityX, velocityY, spread, 0.0F);
      }

      /** Throws the snow of these columns off; {@code rest} is the part that stays. */
      void knock(int startColumn, int endColumn, float scale, float velocityX, float velocityY, float spread, float rest) {
         int length = this.h.length;
         float columnWidth = this.dw / length;
         int lastColumn = Math.min(length - 1, endColumn);
         int column = Math.max(0, startColumn);

         while (column <= lastColumn) {
            int chunkSize = Math.min(lastColumn - column + 1, 1 + SnowfallRenderer.RANDOM.nextInt(this.wide ? 5 : 3));
            float total = 0.0F;

            for (int offset = 0; offset < chunkSize; offset++) {
               float stays = Math.min(this.h[column + offset], this.max * this.hold[column + offset] * this.lie[column + offset] * rest);
               total += this.h[column + offset] - stays;
               this.h[column + offset] = stays;
            }

            float averageHeight = total / chunkSize;
            if (averageHeight > 0.3F) {
               float clumpX = this.dx0 + (column + chunkSize * 0.5F) * columnWidth;
               float clumpY = this.dy0 + (this.surface[column] - averageHeight * 0.5F) * this.ds;
               float area = averageHeight * this.ds * chunkSize * columnWidth;
               float clumpRadius = Math.max(0.8F * scale, Math.min(5.5F * scale, (float)Math.sqrt(area / Math.PI) * 0.9F));
               float delay = SnowfallRenderer.RANDOM.nextFloat() * spread;
               SnowfallRenderer.addClump(
                  clumpX,
                  clumpY,
                  clumpRadius,
                  velocityX + (SnowfallRenderer.RANDOM.nextFloat() - 0.5F) * 90.0F * scale,
                  velocityY * (0.5F + SnowfallRenderer.RANDOM.nextFloat()),
                  0.75F + 0.25F * SnowfallRenderer.RANDOM.nextFloat(),
                  delay
               );
               if (SnowfallRenderer.RANDOM.nextFloat() < 0.45F) {
                  SnowfallRenderer.addClump(
                     clumpX + (SnowfallRenderer.RANDOM.nextFloat() - 0.5F) * columnWidth * chunkSize,
                     clumpY,
                     clumpRadius * (0.35F + 0.2F * SnowfallRenderer.RANDOM.nextFloat()),
                     velocityX + (SnowfallRenderer.RANDOM.nextFloat() - 0.5F) * 60.0F * scale,
                     velocityY * 0.4F - 20.0F * scale,
                     0.12F + 0.1F * SnowfallRenderer.RANDOM.nextFloat(),
                     delay
                  );
               }
            }

            column += chunkSize;
         }
      }

      void drop(float scale, boolean strong) {
         if (!this.empty()) {
            int length = this.h.length;
            float columnWidth = this.dw / length;

            for (int column = 0; column < length; column++) {
               float x = this.dx0 + (column + 0.5F) * columnWidth;
               if (x < this.clip[0] || x > this.clip[2]) {
                  this.h[column] = 0.0F;
               }
            }

            this.knock(0, length - 1, scale, 0.0F, strong ? -80.0F * scale : -10.0F * scale, strong ? 0.05F : 0.22F);
         }
      }

      private void soften() {
         int length = this.h.length;
         int reach = this.wide ? 5 : 1;
         float sum = 0.0F;

         for (int column = -reach; column < length + reach; column++) {
            if (column + reach < length) {
               sum += this.h[column + reach];
            }

            if (column - reach - 1 >= 0) {
               sum -= this.h[column - reach - 1];
            }

            if (column >= 0 && column < length) {
               float mean = sum / (Math.min(length - 1, column + reach) - Math.max(0, column - reach) + 1);
               this.soft[column] = this.h[column] < 0.05F ? 0.0F : mean * Math.min(1.0F, this.hold[column] * 3.0F);
            }
         }
      }

      void draw(Canvas canvas, float x, float y, float width) {
         this.soften();
         int length = this.h.length;
         float columnWidth = width / length;
         float half = columnWidth * 1.75F;

         // The shadow the lip throws on the panel, one soft strip under every unbroken stretch of snow.
         for (int from = 0; from < length; from++) {
            if (this.soft[from] > 0.5F) {
               int to = from;

               while (to < length - 1 && this.soft[to + 1] > 0.5F) {
                  to++;
               }

               if (to - from > 3) {
                  float inset = Math.min(3.0F, (to - from) * columnWidth * 0.2F);
                  float shadowY = y + this.surface[(from + to) / 2] + Math.min(1.5F, this.max * 0.1F);
                  canvas.shadow(x + from * columnWidth + inset, shadowY, (to - from + 1) * columnWidth - inset * 2.0F, this.max * 0.22F, 1.0F, this.max * 0.7F, 0x73050A14);
               }

               from = to;
            }
         }

         // Every column runs from lit snow at the top to blue shade at the lip; the side that faces the light is brighter.
         for (int column = 0; column < length; column++) {
            float snowHeight = this.soft[column];
            if (!(snowHeight < 0.3F)) {
               int before = Math.max(0, column - (this.wide ? 8 : 3));
               int after = Math.min(length - 1, column + (this.wide ? 8 : 3));
               float slope = (this.surface[after] - this.soft[after] - this.surface[before] + this.soft[before]) / Math.max(0.01F, (after - before) * columnWidth);
               float light = Math.max(0.0F, Math.min(1.0F, 0.76F - slope * 1.25F));
               float full = Math.min(1.0F, snowHeight / Math.max(0.01F, this.max * 0.35F));
               float hang = this.lip[column] * full;
               float columnX = x + (column + 0.5F) * columnWidth;
               float surfaceY = y + this.surface[column];
               float tall = snowHeight + hang + 0.6F;
               int top = ColorUtil.lerp(0xFFCDDBEC, 0xFFFFFFFF, light);
               int bottom = ColorUtil.lerp(0xFF9FB6D4, 0xFFCBDAEC, light);
               canvas.roundRectCorners(columnX - half, surfaceY - snowHeight, half * 2.0F, tall, Math.min(half, tall * 0.5F), top, top, bottom, bottom);
            }
         }

         // Grains: small dimples that keep a wide drift from looking like plastic.
         if (this.wide) {
            for (int grain = 0; grain < length / 9; grain++) {
               int column = (int)(grain(grain, this.seed + 71) * (length - 1));
               float snowHeight = this.soft[column];
               if (!(snowHeight < this.max * 0.25F)) {
                  float depth = 0.25F + 0.6F * grain(grain, this.seed + 83);
                  boolean bright = (grain & 1) == 0;
                  canvas.circle(x + (column + 0.5F) * columnWidth, y + this.surface[column] - snowHeight * (1.0F - depth), 0.35F + 0.35F * grain(grain, this.seed + 97),
                     bright ? 0x8CFFFFFF : 0x4D8AA4C6);
               }
            }
         }

         // Glints: four-pointed, each for a moment.
         int glints = Math.max(1, length / (this.wide ? 46 : 22));

         for (int glint = 0; glint < glints; glint++) {
            float turn = SnowfallRenderer.time * (0.23F + 0.05F * (glint % 5)) + glint * 0.37F;
            int round = (int)Math.floor(turn);
            float twinkle = (float)Math.sin(Math.min(1.0F, (turn - round) * 2.4F) * Math.PI);
            int column = (int)(grain(glint * 57 + round, this.seed + 113) * (length - 1));
            float snowHeight = this.soft[column];
            if (twinkle > 0.02F && !(snowHeight < 0.8F)) {
               float glintX = x + (column + 0.5F) * columnWidth;
               float glintY = y + this.surface[column] - snowHeight * (0.55F + 0.4F * grain(glint + round, this.seed + 131));
               float reach = (this.wide ? 3.4F : 1.8F) * twinkle;
               float thin = 0.14F + 0.22F * twinkle;
               int white = ColorUtil.withAlpha(-1, twinkle);
               canvas.glowCircle(glintX, glintY, 0.5F, reach * 1.5F, ColorUtil.withAlpha(-1, 0.5F * twinkle));
               canvas.roundRect(glintX - reach, glintY - thin, reach * 2.0F, thin * 2.0F, thin, white);
               canvas.roundRect(glintX - thin, glintY - reach, thin * 2.0F, reach * 2.0F, thin, white);
            }
         }
      }
   }
}
