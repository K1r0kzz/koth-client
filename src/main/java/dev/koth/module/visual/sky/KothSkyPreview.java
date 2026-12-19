package dev.koth.module.visual.sky;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;

// The thumbnail paintings follow KOTH's SkyAppearancePicker.
public final class KothSkyPreview implements AutoCloseable {
    private static final int WIDTH = 320, HEIGHT = 132;
    private static final Identifier TEXTURE = Identifier.of("kothclient", "preview/sky");
    private final SkyAppearanceTransition transition = new SkyAppearanceTransition();
    private final BufferedImage raster = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
    private final TextureManager textures;
    private KothUiTexture texture;
    private long sample = Long.MIN_VALUE;

    public KothSkyPreview(TextureManager textures) { this.textures = textures; }

    public void draw(DrawContext graphics, int x, int y, int width, int height, boolean motion) {
        int index = KothSky.index("Sky style", KothRuntimeModules.choice(KothSky.NAME, "Sky style", "Galaxy"));
        var style = SkyAppearancePreset.values()[index];
        var colour = KothSky.colours(style);
        long tick = motion ? System.nanoTime() / 83_333_333L : 0;
        long token = 31 * (31 * tick + index) + colour.hashCode();
        if (style == SkyAppearancePreset.COLORWAY) token = 31 * token + KothSky.colorway().hashCode();
        if (sample != token) {
            transition.followPicture(style, 1);
            var canvas = new Canvas(raster.createGraphics());
            try { paint(canvas, index, 0, 0, WIDTH, HEIGHT, (float)(tick % 1800) / 12, transition); }
            finally { canvas.g.dispose(); }
            updateTexture();
            sample = token;
        }
        int sourceWidth = Math.min(WIDTH, Math.max(1, Math.round((float) HEIGHT * width / height)));
        int sourceHeight = Math.min(HEIGHT, Math.max(1, Math.round((float) WIDTH * height / width)));
        graphics.drawTexture(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y,
            (WIDTH - sourceWidth) / 2f, (HEIGHT - sourceHeight) / 2f, width, height,
            sourceWidth, sourceHeight, WIDTH, HEIGHT, -1);
    }

    private void updateTexture() {
        boolean create = texture == null;
        var image = create ? new NativeImage(WIDTH, HEIGHT, false) : texture.getImage();
        int[] pixels = ((DataBufferInt) raster.getRaster().getDataBuffer()).getData();
        for (int y = 0; y < HEIGHT; y++) for (int x = 0; x < WIDTH; x++) {
            image.setColorArgb(x, y, pixels[y * WIDTH + x]);
        }
        if (create) {
            texture = new KothUiTexture(() -> "KOTH sky preview", image);
            textures.registerTexture(TEXTURE, texture);
        } else texture.upload();
    }

    @Override public void close() {
        if (texture != null) textures.destroyTexture(TEXTURE);
    }

    private static final class Canvas {
        public final Graphics2D g;
        public Canvas(Graphics2D g) {
            this.g = g;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        }

        public void circle(float x, float y, float radius, int color) {
            g.setColor(new Color(color, true));
            g.fill(new Ellipse2D.Float(x-radius, y-radius, radius*2, radius*2));
        }

        public void softCircle(float x, float y, float inner, float outer, int color) {
            if (outer <= 0) return;
            float center = Math.clamp(inner / outer, .001f, .999f);
            var tint = new Color(color, true);
            g.setPaint(new RadialGradientPaint(x, y, outer, new float[]{0, center, 1},
                new Color[]{tint, tint, new Color(color & 0xffffff, true)}));
            g.fill(new Ellipse2D.Float(x-outer, y-outer, outer*2, outer*2));
        }

        public void line(float x, float y, float toX, float toY, float width, int color) {
            g.setColor(new Color(color, true));
            g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Float(x, y, toX, toY));
        }

        public void roundRectGradient(float x, float y, float width, float height, float corner, float angle,
                               int start, int end) {
            float dx = (float) Math.cos(Math.toRadians(angle)) * width / 2;
            float dy = (float) Math.sin(Math.toRadians(angle)) * height / 2;
            float cx = x + width / 2, cy = y + height / 2;
            g.setPaint(new GradientPaint(cx-dx, cy-dy, new Color(start, true), cx+dx, cy+dy, new Color(end, true)));
            g.fillRect((int)x, (int)y, (int)width, (int)height);
        }
    }

   public static void paint(
      Canvas canvas,
      int appearanceIndex,
      float x,
      float y,
      float width,
      float height,
      float animationTime,
      SkyAppearanceTransition transition
   ) {
      switch (appearanceIndex) {
         case 0 -> paintGalaxyNebula(canvas, x, y, width, height, animationTime, transition);
         case 1 -> paintSilverCaustics(canvas, x, y, width, height, animationTime, transition);
         case 2 -> paintVioletClouds(canvas, x, y, width, height, animationTime, transition);
         case 3 -> paintCrystalCurtains(canvas, x, y, width, height, animationTime, transition);
         case 4 -> paintPearlescentFolds(canvas, x, y, width, height, animationTime, transition);
         case 5 -> paintRainClouds(canvas, x, y, width, height, animationTime, transition);
         case 6 -> paintWinterSky(canvas, x, y, width, height, animationTime, transition);
         case 7 -> paintFireSky(canvas, x, y, width, height, animationTime, transition);
         default -> SkyPictures.paint(canvas.g, SkyAppearancePreset.values()[appearanceIndex], (int)width, (int)height, animationTime, transition);
      }
   }

   private static void paintGalaxyNebula(
      Canvas canvas, float x, float y, float width, float height,
      float animationTime, SkyAppearanceTransition transition
   ) {
      canvas.roundRectGradient(x, y, width, height, 0.0F, 125.0F,
         transition.carry(-14937546), transition.carry(-16315880));
      for (int cloudIndex = 0; cloudIndex < 5; cloudIndex++) {
         float horizontalProgress = cloudIndex / 4.0F;
         float cloudX = x + width * horizontalProgress;
         float cloudY = y + height * (0.72F - 0.46F * horizontalProgress
            + 0.08F * wave(animationTime + cloudIndex));
         int cloudColor = cloudIndex % 2 == 0
            ? transition.carry(-2057489009)
            : transition.carry(2017805717);
         canvas.softCircle(cloudX, cloudY, height * 0.2F, height * 0.58F, cloudColor);
      }

      for (int starIndex = 0; starIndex < 21; starIndex++) {
         float starX = x + width * ((starIndex * 37 + 17) % 101) / 101.0F;
         float starY = y + height * ((starIndex * 61 + 11) % 97) / 97.0F;
         float starRadius = starIndex % 7 == 0 ? 0.8F : 0.45F;
         float starAlpha = 0.36F + 0.24F * wave(animationTime * 2.0F + starIndex);
         canvas.circle(starX, starY, starRadius,
            WingColor.withAlpha(transition.carry(-1187073), starAlpha));
      }
   }

   private static void paintSilverCaustics(
      Canvas canvas, float x, float y, float width, float height,
      float animationTime, SkyAppearanceTransition transition
   ) {
      canvas.roundRectGradient(x, y, width, height, 0.0F, 70.0F,
         transition.carry(-14473685), transition.carry(-15921131));
      for (int waveIndex = 0; waveIndex < 5; waveIndex++) {
         float previousX = x;
         float previousY = y;
         for (int segment = 0; segment <= 18; segment++) {
            float progress = segment / 18.0F;
            float pointX = x + width * progress;
            float pointY = y + height * (0.12F + waveIndex * 0.18F
               + 0.18F * wave(progress * 7.0F + waveIndex * 1.8F + animationTime)
               + 0.05F * wave(progress * 15.0F - waveIndex + animationTime * 0.7F));
            if (segment > 0) {
               canvas.line(previousX, previousY, pointX, pointY, 5.0F, transition.carry(198763247));
               canvas.line(previousX, previousY, pointX, pointY, 1.8F, transition.carry(601416431));
               canvas.line(previousX, previousY, pointX, pointY, 0.55F, transition.carry(-2099255570));
            }
            previousX = pointX;
            previousY = pointY;
         }
      }
   }

   private static void paintVioletClouds(
      Canvas canvas, float x, float y, float width, float height,
      float animationTime, SkyAppearanceTransition transition
   ) {
      canvas.roundRectGradient(x, y, width, height, 0.0F, 90.0F,
         transition.carry(-15265250), transition.carry(-15659496));
      for (int cloudLayer = 0; cloudLayer < 2; cloudLayer++) {
         for (int cloudIndex = 0; cloudIndex < 6; cloudIndex++) {
            float horizontalProgress = cloudIndex / 5.0F;
            float cloudX = x + width * horizontalProgress;
            float cloudY = y + height * (0.12F + cloudLayer * 0.78F
               + 0.16F * wave(horizontalProgress * 5.0F + animationTime + cloudLayer * 3));
            int cloudColor = cloudLayer == 0
               ? transition.carry(-2056957827)
               : transition.carry(-2140449914);
            canvas.softCircle(cloudX, cloudY, height * 0.22F, height * 0.58F, cloudColor);
         }
      }
      canvas.softCircle(x + width * 0.55F, y + height * 0.4F,
         height * 0.5F, height * 0.75F, transition.carry(-1441459940));
   }

   private static void paintCrystalCurtains(
      Canvas canvas, float x, float y, float width, float height,
      float animationTime, SkyAppearanceTransition transition
   ) {
      canvas.roundRectGradient(x, y, width, height, 0.0F, 90.0F,
         transition.carry(-16251367), transition.carry(-14282432));
      for (int curtainIndex = 0; curtainIndex < 3; curtainIndex++) {
         for (int sample = 0; sample <= 36; sample++) {
            float progress = sample / 36.0F;
            float curtainX = x + width * progress;
            float curtainY = y + height * (0.42F + curtainIndex * 0.19F
               + 0.12F * wave(progress * 5.0F + curtainIndex * 2 + animationTime * 0.7F)
               + 0.035F * wave(progress * 14.0F - animationTime + curtainIndex));
            float glowHeight = height * (0.16F + 0.13F * (0.5F
               + 0.5F * wave(progress * 27.0F + curtainIndex * 4 - animationTime * 2.0F)));
            int glowColor = WingColor.lerp(transition.carry(-6786822), transition.carry(-942121),
               0.5F + 0.5F * wave(progress * 6.0F - animationTime + curtainIndex));
            canvas.line(curtainX, curtainY - glowHeight, curtainX, curtainY,
               width * 0.035F, WingColor.withAlpha(glowColor, 0.045F));
            canvas.line(curtainX, curtainY - glowHeight * 0.65F, curtainX, curtainY,
               width * 0.013F, WingColor.withAlpha(glowColor, 0.13F));
            canvas.softCircle(curtainX, curtainY, 0.4F, 2.2F,
               WingColor.withAlpha(glowColor, 0.27F));
         }
      }

      for (int crystalIndex = 0; crystalIndex < 17; crystalIndex++) {
         float crystalXProgress = (crystalIndex * 37 + 11) % 101 / 101.0F;
         float crystalYProgress = (crystalIndex * 61 + 3) % 97 / 97.0F;
         float crystalX = x + width * crystalXProgress;
         float crystalY = y + height * crystalYProgress;
         float radius = crystalIndex % 5 == 0 ? 0.65F : 0.4F;
         float alpha = 0.42F + 0.2F * wave(animationTime * 2.0F + crystalIndex * 1.7F);
         canvas.circle(crystalX, crystalY, radius,
            WingColor.withAlpha(transition.carry(-1845505), alpha));
      }
   }

   private static void paintPearlescentFolds(
      Canvas canvas, float x, float y, float width, float height,
      float animationTime, SkyAppearanceTransition transition
   ) {
      canvas.roundRectGradient(x, y, width, height, 0.0F, 25.0F,
         transition.carry(-14671819), transition.carry(-15192005));
      for (int foldIndex = 0; foldIndex < 7; foldIndex++) {
         float previousX = x;
         float previousY = y;
         int foldColor = foldIndex % 2 == 0
            ? transition.carry(-3689235)
            : transition.carry(-5251616);
         for (int sample = 0; sample <= 12; sample++) {
            float progress = sample / 12.0F;
            float foldX = x + width * (-0.05F + foldIndex * 0.18F
               + 0.09F * wave(progress * 3.5F + foldIndex * 0.55F + animationTime));
            float foldY = y + height * progress;
            if (sample > 0) {
               canvas.line(previousX, previousY, foldX, foldY,
                  width * 0.085F, WingColor.withAlpha(foldColor, 0.05F));
               canvas.line(previousX, previousY, foldX, foldY,
                  width * 0.034F, WingColor.withAlpha(foldColor, 0.11F));
               canvas.line(previousX, previousY, foldX, foldY,
                  0.8F, WingColor.withAlpha(foldColor, 0.26F));
            }
            previousX = foldX;
            previousY = foldY;
         }
      }
   }

   private static void paintRainClouds(
      Canvas canvas, float x, float y, float width, float height,
      float animationTime, SkyAppearanceTransition transition
   ) {
      canvas.roundRectGradient(x, y, width, height, 0.0F, 90.0F,
         transition.carry(-14273473), transition.carry(-7101010));
      canvas.softCircle(x + width * 0.58F, y + height * 0.95F,
         width * 0.28F, width * 0.4F, transition.carry(1920636062));
      for (int cloudLayer = 0; cloudLayer < 3; cloudLayer++) {
         for (int cloudIndex = 0; cloudIndex < 6; cloudIndex++) {
            float horizontalProgress = cloudIndex / 5.0F;
            float cloudY = y + height * (0.05F + cloudLayer * 0.19F
               + 0.08F * wave(horizontalProgress * 7.0F + cloudLayer * 2 + animationTime * 0.5F));
            float cloudX = x + width * horizontalProgress;
            int cloudColor = switch (cloudLayer) {
               case 0 -> transition.carry(-753129166);
               case 1 -> transition.carry(-1388754347);
               default -> transition.carry(-2024446095);
            };
            canvas.softCircle(cloudX, cloudY, height * 0.19F, height * 0.4F, cloudColor);
         }
      }

      for (int dropIndex = 0; dropIndex < 16; dropIndex++) {
         float horizontalProgress = (dropIndex * 37 + 13) % 101 / 101.0F;
         float verticalProgress = ((dropIndex * 59 + 7) % 97 / 97.0F + animationTime * 0.3F) % 1.0F;
         float dropX = x + width * horizontalProgress;
         float dropY = y + height * (0.3F + verticalProgress * 0.7F);
         canvas.line(dropX, dropY, dropX - 1.4F, dropY + 5.0F,
            0.55F, transition.carry(1724702180));
      }
   }

   private static void paintWinterSky(
      Canvas canvas, float x, float y, float width, float height,
      float animationTime, SkyAppearanceTransition transition
   ) {
      canvas.roundRectGradient(x, y, width, height, 0.0F, 90.0F,
         transition.carry(-5522229), transition.carry(-985867));
      canvas.softCircle(x + width * 0.7F, y + height * 0.3F,
         height * 0.08F, height * 0.38F, transition.carry(-1073741833));
      for (int cloudLayer = 0; cloudLayer < 3; cloudLayer++) {
         for (int cloudIndex = 0; cloudIndex < 5; cloudIndex++) {
            float horizontalProgress = cloudIndex / 4.0F;
            float cloudY = y + height * (0.13F + cloudLayer * 0.33F
               + 0.09F * wave(horizontalProgress * 6.0F + cloudLayer + animationTime * 0.35F));
            float cloudX = x + width * horizontalProgress;
            int cloudColor = switch (cloudLayer) {
               case 0 -> transition.carry(-1832332323);
               case 1 -> transition.carry(-1243025935);
               default -> transition.carry(-1056964609);
            };
            canvas.softCircle(cloudX, cloudY, height * 0.22F, height * 0.45F, cloudColor);
         }
      }

      for (int snowflakeIndex = 0; snowflakeIndex < 15; snowflakeIndex++) {
         float horizontalProgress = (snowflakeIndex * 43 + 19) % 101 / 101.0F
            + 0.012F * wave(animationTime + snowflakeIndex);
         float verticalProgress = ((snowflakeIndex * 67 + 5) % 97 / 97.0F
            + animationTime * 0.13F) % 1.0F;
         float snowflakeX = x + width * horizontalProgress;
         float snowflakeY = y + height * verticalProgress;
         float radius = snowflakeIndex % 4 == 0 ? 1.1F : 0.6F;
         canvas.circle(snowflakeX, snowflakeY, radius, transition.carry(-570425345));
      }
   }

   private static void paintFireSky(
      Canvas canvas, float x, float y, float width, float height,
      float animationTime, SkyAppearanceTransition transition
   ) {
      canvas.roundRectGradient(x, y, width, height, 0.0F, 90.0F,
         transition.carry(-13299679), transition.carry(-1608666));
      canvas.softCircle(x + width * 0.5F, y + height,
         width * 0.3F, width * 0.5F, transition.carry(-1342194611));
      for (int flameIndex = 0; flameIndex < 6; flameIndex++) {
         float horizontalProgress = flameIndex / 5.0F;
         float flameX = x + width * horizontalProgress;
         float flameY = y + height * (0.1F
            + 0.1F * wave(flameIndex * 2 + animationTime * 0.5F));
         int flameColor = flameIndex % 2 == 0
            ? transition.carry(-1402331088)
            : transition.carry(-1372187356);
         canvas.softCircle(flameX, flameY, height * 0.18F, height * 0.38F, flameColor);
      }

      for (int flameColumn = 0; flameColumn < 7; flameColumn++) {
         float previousX = x;
         float previousY = y;
         for (int sample = 0; sample <= 10; sample++) {
            float progress = sample / 10.0F;
            float flameX = x + width * (0.03F + flameColumn * 0.16F
               + 0.06F * wave(progress * 5.0F + flameColumn * 1.7F + animationTime));
            float flameY = y + height * (1.15F - progress
               * (0.6F + 0.22F * wave(flameColumn * 2 + 0.5F)));
            if (sample > 0) {
               float taper = 1.0F - progress * 0.78F;
               canvas.line(previousX, previousY, flameX, flameY,
                  width * 0.11F * taper, transition.carry(1174366504));
               canvas.line(previousX, previousY, flameX, flameY,
                  width * 0.045F * taper, transition.carry(-1996512706));
               canvas.line(previousX, previousY, flameX, flameY,
                  width * 0.012F * taper, transition.carry(-1124080992));
            }
            previousX = flameX;
            previousY = flameY;
         }
      }

      for (int emberIndex = 0; emberIndex < 10; emberIndex++) {
         float horizontalProgress = (emberIndex * 41 + 23) % 101 / 101.0F;
         float verticalProgress = ((emberIndex * 61 + 11) % 97 / 97.0F
            + animationTime * 0.18F) % 1.0F;
         float emberX = x + width * (horizontalProgress
            + 0.015F * wave(animationTime + emberIndex));
         float emberY = y + height * (1.0F - verticalProgress);
         float alpha = 0.42F + 0.18F * wave(animationTime * 2.0F + emberIndex);
         canvas.circle(emberX, emberY, 0.6F,
            WingColor.withAlpha(transition.carry(-12160), alpha));
      }
   }

   private static float wave(float phase) { return (float)Math.sin(phase); }
}
