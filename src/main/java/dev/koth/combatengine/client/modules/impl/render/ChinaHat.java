package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.world.DepthTestedWorldGeometry;
import dev.koth.combatengine.client.render.world.WorldRenderContext;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import java.awt.Color;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class ChinaHat extends Module {
   public static ChinaHat instance;
   private static final double FULL_CIRCLE = Math.PI * 2;
   private static final int SEGMENTS = 96;
   private static ChoiceSetting mode;
   private static ColorSetting color;
   private static FloatSetting opacity;
   private static FloatSetting spinSpeed;
   private static FloatSetting radius;
   private static FloatSetting height;
   private static BooleanSetting outline;

   public ChinaHat() {
      super(new ModuleInfo(CatalogText.literal("China Hat"), CatalogText.literal("Wears a translucent cone hat on your head"), ModuleCategory.RENDER));
   }

   @Override
   public void postInitialize() {
      instance = this;
      color.setVisibilityPredicate(ignored -> mode.isSelected("Static"));
      opacity.setVisibilityPredicate(ignored -> mode.isSelected("Rainbow"));
      spinSpeed.setVisibilityPredicate(ignored -> mode.isSelected("Rainbow"));
      color.tooltip("Appearance");
      opacity.tooltip("Appearance");
      spinSpeed.tooltip("Timing");
      outline.tooltip("Appearance");
   }

   public void render(Matrix4f transform) {
      WorldRenderContext context = KothCombatClient.worldRenderer;
      if (context != null) {
         DepthTestedWorldGeometry geometry = context.getDepthTestedGeometry();
         Vec3d camera = context.cameraPosition;
         float ringRadius = radius.getValue();
         float coneHeight = height.getValue();
         boolean rainbow = mode.isSelected("Rainbow");
         int alpha = rainbow ? Math.round(opacity.getValue() * 255.0F) : color.getAlpha();
         float hueOffset = rainbow ? (float)(System.currentTimeMillis() % 400000L / 1000.0 * spinSpeed.getValue()) : 0.0F;
         boolean drawOutline = outline.getValue();
         Vector3f transformed = new Vector3f();
         transform.transformPosition(0.0F, coneHeight, 0.0F, transformed);
         double tipX = camera.x + transformed.x;
         double tipY = camera.y + transformed.y;
         double tipZ = camera.z + transformed.z;
         double[] rimX = new double[97];
         double[] rimY = new double[97];
         double[] rimZ = new double[97];
         int[] rimColors = new int[97];

         for (int index = 0; index <= 96; index++) {
            float fraction = index / 96.0F;
            double angle = (Math.PI * 2) * fraction;
            transform.transformPosition((float)(-Math.sin(angle) * ringRadius), 0.0F, (float)(Math.cos(angle) * ringRadius), transformed);
            rimX[index] = camera.x + transformed.x;
            rimY[index] = camera.y + transformed.y;
            rimZ[index] = camera.z + transformed.z;
            rimColors[index] = vertexColor(rainbow, fraction, hueOffset, alpha);
         }

         for (int pass = 0; pass < 2; pass++) {
            boolean positiveFacingPass = pass == 0;

            for (int index = 1; index <= 96; index++) {
               double edgeX = rimX[index] - rimX[index - 1];
               double edgeY = rimY[index] - rimY[index - 1];
               double edgeZ = rimZ[index] - rimZ[index - 1];
               double apexX = tipX - rimX[index - 1];
               double apexY = tipY - rimY[index - 1];
               double apexZ = tipZ - rimZ[index - 1];
               double normalX = edgeY * apexZ - edgeZ * apexY;
               double normalY = edgeZ * apexX - edgeX * apexZ;
               double normalZ = edgeX * apexY - edgeY * apexX;
               double toCameraX = camera.x - (tipX + rimX[index - 1] + rimX[index]) / 3.0;
               double toCameraY = camera.y - (tipY + rimY[index - 1] + rimY[index]) / 3.0;
               double toCameraZ = camera.z - (tipZ + rimZ[index - 1] + rimZ[index]) / 3.0;
               boolean positiveFacing = normalX * toCameraX + normalY * toCameraY + normalZ * toCameraZ > 0.0;
               if (positiveFacing == positiveFacingPass) {
                  int tipColor = vertexColor(rainbow, (index - 0.5F) / 96.0F, hueOffset, alpha);
                  geometry.drawTriangle(
                     tipX,
                     tipY,
                     tipZ,
                     tipColor,
                     rimX[index - 1],
                     rimY[index - 1],
                     rimZ[index - 1],
                     rimColors[index - 1],
                     rimX[index],
                     rimY[index],
                     rimZ[index],
                     rimColors[index]
                  );
               }
            }
         }

         if (drawOutline) {
            for (int indexx = 1; indexx <= 96; indexx++) {
               geometry.drawLine(
                  rimX[indexx - 1], rimY[indexx - 1], rimZ[indexx - 1], rimX[indexx], rimY[indexx], rimZ[indexx], rimColors[indexx - 1] | 0xFF000000
               );
            }
         }
      }
   }

   private static int vertexColor(boolean rainbow, float fraction, float hueOffset, int alpha) {
      if (!rainbow) {
         return packArgb(color.getRed(), color.getGreen(), color.getBlue(), alpha);
      } else {
         int rgb = Color.HSBtoRGB(fraction + hueOffset, 1.0F, 1.0F);
         return alpha << 24 | rgb & 16777215;
      }
   }

   private static int packArgb(int red, int green, int blue, int alpha) {
      return (alpha & 0xFF) << 24 | (red & 0xFF) << 16 | (green & 0xFF) << 8 | blue & 0xFF;
   }

   public static void appendBootstrapSettings(ChinaHat Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, color);
      CatalogSettings.append(Module, opacity);
      CatalogSettings.append(Module, spinSpeed);
      CatalogSettings.append(Module, radius);
      CatalogSettings.append(Module, height);
      CatalogSettings.append(Module, outline);
   }

   public static void assignBootstrapSettings(
      ChinaHat Module,
      FloatSetting preparedHeight,
      ChoiceSetting preparedMode,
      FloatSetting preparedSpinSpeed,
      ColorSetting preparedColor,
      BooleanSetting preparedOutline,
      FloatSetting preparedRadius,
      FloatSetting preparedOpacity
   ) {
      height = preparedHeight;
      mode = preparedMode;
      spinSpeed = preparedSpinSpeed;
      color = preparedColor;
      outline = preparedOutline;
      radius = preparedRadius;
      opacity = preparedOpacity;
   }
}
